package io.ltr8.unicode.units;

import io.ltr8.unicode.units.Entries.Kind;
import io.ltr8.unicode.units.Entries.Plant;
import io.ltr8.unicode.units.HubVectorsTest.Decoded;
import io.ltr8.unicode.units.HubVectorsTest.Handed;
import io.ltr8.unicode.units.HubVectorsTest.Judging;
import io.ltr8.unicode.units.HubVectorsTest.Recording;
import io.ltr8.unicode.units.HubVectorsTest.Refused;
import io.ltr8.unicode.units.Utf8SyntaxException.Reason;
import io.ltr8.vectors.HubSuite.Case;
import io.ltr8.vectors.HubSuite.Refusal;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The reader's own tests: each comparison {@link HubVectorsTest} makes, proved by an answer planted wrong in place of
 * the library's, and each of its entry points, proved to be the method it is named for and to be compared.
 */
class HubRunnerTest {

    /** A text whose range starts with a low surrogate and ends with a high one, which the text about it would pair. */
    private static final String EDGES = "\uDC00x\uD800";

    private static Case accepted(String id, String format, Map<String, Object> options, String input, Object value) {
        return new Case(id, format, options, input, null, null, null, value, null);
    }

    private static Case octets(String id, String format, Map<String, Object> options, String hex, Object value) {
        return new Case(id, format, options, null, HexFormat.of().parseHex(hex), null, null, value, null);
    }

    private static Case refused(String id, String format, Map<String, Object> options, String input, String hex,
                                String reason, Integer index) {
        return new Case(id, format, options, input, hex == null ? null : HexFormat.of().parseHex(hex), null,
                new Refusal(reason, index, null, false, null, null), null, null);
    }

    private static Map<String, Object> option(String name, long value) {
        return Map.of(name, BigInteger.valueOf(value));
    }

    /**
     * A case of each shape of each format: a text whose range a read from 0, or to the end, would pair with the text
     * about it, and so answer otherwise; an ASCII text, asked as a text and as octets; octets that end inside a
     * sequence the octets after the range would complete; each format that refuses, refused; and a maximal subpart.
     */
    static final List<Case> SHAPES = List.of(
            accepted("s.1", "code-points", null, EDGES, BigInteger.valueOf(3)),
            accepted("s.2", "code-points", null, "x", BigInteger.ONE),
            accepted("s.3", "utf8-octets", null, EDGES, BigInteger.valueOf(7)),
            accepted("s.4", "code-points-more-than", option("max", 3), EDGES, false),
            accepted("s.5", "code-points-more-than", option("max", 1), "x", false),
            accepted("s.6", "code-points-fewer-than", option("min", 4), EDGES, true),
            accepted("s.7", "code-points-fewer-than", option("min", 2), "x", true),
            accepted("s.8", "utf8-octets-more-than", option("max", 7), EDGES, false),
            accepted("s.9", "utf8-octets-fewer-than", option("min", 8), EDGES, true),
            accepted("s.10", "first-lone-surrogate", null, EDGES, Map.of("index", BigInteger.ZERO)),
            accepted("s.11", "first-lone-surrogate", null, "x\uD800", Map.of("index", BigInteger.ONE)),
            accepted("s.12", "quotation", null, EDGES, "\"\\uDC00x\\uD800\""),
            accepted("s.13", "quotation", null, "x", "\"x\""),
            accepted("s.14", "escape", null, EDGES, "\\uDC00x\\uD800"),
            accepted("s.15", "escape", null, "x", "x"),
            accepted("s.16", "utf16-index-of-code-point", option("index", 3), EDGES, BigInteger.valueOf(3)),
            refused("s.17", "utf16-index-of-code-point", option("index", -1), EDGES, null, "OUT_OF_RANGE", null),
            accepted("s.18", "code-point-index-of-utf16", option("index", 3), EDGES, BigInteger.valueOf(3)),
            refused("s.19", "code-point-index-of-utf16", option("index", 4), EDGES, null, "OUT_OF_RANGE", null),
            accepted("s.20", "code-point-at", option("index", 1), "x\uD800", BigInteger.valueOf(0xD800)),
            refused("s.21", "code-point-at", option("index", 2), "x\uD800", null, "OUT_OF_RANGE", null),
            accepted("s.22", "next-code-point-index", option("index", 1), "x\uD800", BigInteger.TWO),
            refused("s.23", "next-code-point-index", option("index", 2), "x\uD800", null, "OUT_OF_RANGE", null),
            accepted("s.24", "code-point-before", option("index", 1), "\uDC00x", BigInteger.valueOf(0xDC00)),
            refused("s.25", "code-point-before", option("index", 0), "\uDC00x", null, "OUT_OF_RANGE", null),
            accepted("s.26", "previous-code-point-index", option("index", 1), "\uDC00x", BigInteger.ZERO),
            refused("s.27", "previous-code-point-index", option("index", 0), "\uDC00x", null, "OUT_OF_RANGE", null),
            accepted("s.28", "code-point-name", option("code_point", 0x41), "", "U+0041"),
            refused("s.29", "code-point-name", option("code_point", -1), "", null, "OUT_OF_RANGE", null),
            accepted("s.30", "utf16-units", null, "x", BigInteger.ONE),
            accepted("s.31", "utf8-text", null, "x", "x"),
            refused("s.32", "utf8-text", null, null, "f09f", "TRUNCATED", 0),
            octets("s.33", "utf8-maximal-subpart", null, "f09f", BigInteger.TWO),
            accepted("s.34", "utf8-maximal-subpart", null, "x", BigInteger.ZERO),
            octets("s.35", "octet-index-of-code-point", option("index", 2), "78f09f", BigInteger.valueOf(3)),
            refused("s.36", "octet-index-of-code-point", option("index", 3), null, "78f09f", "OUT_OF_RANGE", null),
            octets("s.37", "code-point-index-of-octet", option("index", 3), "78f09f", BigInteger.TWO),
            refused("s.38", "code-point-index-of-octet", option("index", 4), null, "78f09f", "OUT_OF_RANGE", null));

    private static final Case TEXT = SHAPES.get(30);
    private static final Case REFUSED = SHAPES.get(31);
    private static final Case SUBPART = SHAPES.get(32);

    private static List<String> judgedShapes() {
        List<String> differences = new ArrayList<>();
        for (Case c : SHAPES) {
            differences.addAll(HubVectorsTest.judge(c));
        }
        return differences;
    }

    // ---- The entry points ----

    /**
     * The entry points are the public methods of the four classes that take something, each once: every method of a
     * nested class of {@link Entries} has the name and the parameters of exactly one public method of its class, the
     * names are those methods' signatures both ways, and each name's handle calls the method of it. The other public
     * methods of the package are set aside, each for a reason.
     */
    @Test
    void theEntryPointsAreThePublicMethodsOfTheFourClasses() {
        Map<Class<?>, Class<?>> of = Map.of(Entries.OfCodePoints.class, CodePoints.class, Entries.OfQuote.class,
                Quote.class, Entries.OfUtf16.class, Utf16.class, Entries.OfUtf8.class, Utf8.class);
        Set<String> all = new TreeSet<>();
        of.values().forEach(type -> Entries.methods(type).forEach(m -> all.add(Entries.signature(m))));
        assertEquals(all, new TreeSet<>(Entries.NAMES));
        assertEquals(79, all.size());
        assertEquals(Entries.NAMES.size(), new TreeSet<>(Entries.NAMES).size(), "a name twice");
        assertEquals(all, Entries.reflected());
        assertEquals(all, Entries.handled().keySet());
        Entries.handled().forEach((name, made) -> assertEquals(name, made, "the handle looked up under " + name));
        List<String> entries = new ArrayList<>();
        assertEquals(of.keySet(), Set.copyOf(List.of(Entries.class.getDeclaredClasses()).stream()
                .filter(c -> c.getSimpleName().startsWith("Of")).toList()));
        of.forEach((nested, type) -> {
            for (Method m : nested.getDeclaredMethods()) {
                if (m.isSynthetic()) {
                    continue;
                }
                assertTrue(Modifier.isStatic(m.getModifiers()), m::toString);
                Class<?>[] types = m.getParameterTypes();
                List<String> matched = Entries.methods(type).stream().filter(f -> f.getName().equals(m.getName())
                        && f.getParameterCount() == types.length && IntStream.range(0, types.length)
                        .allMatch(i -> f.getParameterTypes()[i] == types[i])).map(Entries::signature).toList();
                assertEquals(1, matched.size(), () -> m + " is of " + matched);
                entries.add(matched.get(0));
            }
        });
        assertEquals(all, new TreeSet<>(entries));
        assertEquals(all.size(), entries.size(), "an entry point twice");
        // Set aside: Utf8Refusal.detail words a refusal's message, which no case states and Utf8Test holds whole;
        // Utf8Refusal.throwing() takes nothing, and is the refusal a read is asked through at the site "throwing".
        Set<String> others = new TreeSet<>();
        for (Class<?> type : List.of(Utf8Refusal.class, Utf8Value.class, Utf8SyntaxException.class)) {
            Stream.of(type.getMethods()).filter(m -> m.getDeclaringClass() == type && Modifier.isStatic(m.getModifiers()))
                    .forEach(m -> others.add(Entries.signature(m)));
        }
        assertEquals(Set.of("Utf8Refusal.detail(Reason, int, int)", "Utf8Refusal.throwing()"), others);
        // The refusal's accessors are what the reader reads of a refusal of UTF-8: its reason, index and subpart.
        Set<String> accessors = new TreeSet<>();
        Stream.of(Utf8SyntaxException.class.getMethods()).filter(m -> m.getDeclaringClass()
                == Utf8SyntaxException.class).forEach(m -> accessors.add(m.getName()));
        assertEquals(Set.of("index", "length", "reason"), accessors);
    }

    /** The names an entry point is counted under over the suite, each host and site apart. */
    private static List<String> planted() {
        return List.copyOf(new TreeSet<>(HubVectorsTest.ASKED.keySet()));
    }

    private static String base(String name) {
        return name.substring(0, name.lastIndexOf(')') + 1);
    }

    /** Whether an entry point refuses some case of its question: an index, a step, a name, or octets that are no UTF-8. */
    private static boolean refuses(String base) {
        return base.contains(".index(") || base.contains(".at(") || base.contains(".before(")
                || base.contains(".next(") || base.contains(".previous(") || base.contains(".name(")
                || subpart(base);
    }

    /** Whether an entry point's refusal carries the length of a maximal subpart. */
    private static boolean subpart(String base) {
        return base.startsWith("Utf8.decode(") || base.startsWith("Utf8.check(") || base.startsWith("Utf8.read(");
    }

    private static List<Kind> kinds(String name) {
        List<Kind> kinds = new ArrayList<>(List.of(Kind.VALUE));
        String base = base(name);
        if (refuses(base)) {
            kinds.add(Kind.REFUSAL);
        }
        if (subpart(base)) {
            kinds.add(Kind.SUBPART);
        }
        if (name.endsWith("@told")) {
            kinds.addAll(List.of(Kind.THROWN, Kind.HANDED));
        }
        if (name.endsWith("@throwing")) {
            kinds.addAll(List.of(Kind.TOLD, Kind.HANDED));
        }
        if (HubVectorsTest.BUFFER_HOSTS.stream().anyMatch(host -> name.contains("[" + host + "]"))) {
            kinds.add(Kind.MOVED);
        }
        return kinds;
    }

    /**
     * Each entry point answering wrongly alone fails a case of some shape, and none planted fails none: its value, its
     * refusal, its maximal subpart, a read through a refusal of another site, the reader's functions handed a copy, and
     * a buffer's position or limit moved.
     */
    @Test
    void everyEntryPointAnsweringWronglyAloneFails() {
        assertEquals(List.of(), judgedShapes());
        List<String> names = planted();
        assertEquals(251, names.size(), names::toString);
        try {
            for (String name : names) {
                for (Kind kind : kinds(name)) {
                    Entries.plant(new Plant(name, kind));
                    assertFalse(judgedShapes().isEmpty(), () -> name + " answering a wrong " + kind);
                }
            }
        } finally {
            Entries.plant(null);
        }
        assertEquals(List.of(), judgedShapes());
    }

    /**
     * The name counted is that of the method called, taken from its handle: a call that takes the handle of another
     * method of the same type fails, since the case's count of each name moves. Each entry point that has such a
     * sibling, swapped so alone, fails a case of some shape.
     */
    @Test
    void aHandleTakenUnderAnotherNameIsCountedAsTheMethodItCalls() {
        assertEquals("CodePoints.isShorterThan(CharSequence, long)",
                Entries.sibling("CodePoints.isLongerThan(CharSequence, long)"));
        assertEquals("Quote.of(CharSequence)", Entries.sibling("Quote.escape(CharSequence)"));
        assertEquals(List.of(), judgedShapes());
        List<String> alone = new ArrayList<>();
        try {
            String swapped = "Quote.escape(CharSequence)[String]";
            Entries.plant(new Plant(swapped, Kind.SWAP));
            List<String> differences = judgedShapes();
            assertTrue(differences.stream().anyMatch(d -> d.startsWith("fault of the reader: it asked"
                    + " Quote.of(CharSequence)[String] ")), differences::toString);
            for (String name : planted()) {
                String base = base(name);
                if (Entries.sibling(base).equals(base)) {
                    alone.add(base);
                    continue;
                }
                Entries.plant(new Plant(name, Kind.SWAP));
                assertFalse(judgedShapes().isEmpty(), () -> name + " called through the handle of "
                        + Entries.sibling(base));
            }
        } finally {
            Entries.plant(null);
        }
        // A method with no other of its type has no handle to be swapped for: the type itself names it, and a handle
        // of another type is refused by the call.
        assertEquals(new TreeSet<>(List.of("CodePoints.name(int)", "Utf8.length(CharSequence)",
                "Utf8.length(CharSequence, int, int)", "Utf8.check(ByteBuffer)", "Utf8.check(ByteBuffer, int, int)",
                "Utf8.check(byte[])", "Utf8.check(byte[], int, int)", "Utf8.isValid(ByteBuffer)",
                "Utf8.isValid(ByteBuffer, int, int)", "Utf8.isValid(byte[])", "Utf8.isValid(byte[], int, int)",
                "Utf8.read(ByteBuffer, Utf8Value, Utf8Refusal)", "Utf8.read(ByteBuffer, int, int, Utf8Value, Utf8Refusal)",
                "Utf8.read(byte[], Utf8Value, Utf8Refusal)", "Utf8.read(byte[], int, int, Utf8Value, Utf8Refusal)")),
                new TreeSet<>(alone));
        assertEquals(List.of(), judgedShapes());
    }

    /**
     * Each ranged entry point read from 0, or to the end of what it is given, alone, fails a case of some shape, of
     * each host; and one that looks one past each end of its range fails of a recording. The text and the octets
     * before and after each range are not empty, and every ranged answer is compared.
     */
    @Test
    void everyRangedEntryPointReadingOutsideItsRangeAloneFails() {
        Map<String, int[]> ranges = Entries.ranged();
        List<String> ranged = planted().stream().filter(n -> ranges.containsKey(base(n))).toList();
        assertEquals(39, ranges.size(), () -> new TreeSet<>(ranges.keySet()).toString());
        assertEquals(125, ranged.size(), ranged::toString);
        assertEquals(List.of(), judgedShapes());
        try {
            for (String name : ranged) {
                int[] range = ranges.get(base(name));
                List<Kind> kinds = new ArrayList<>();
                if (range[0] >= 0) {
                    kinds.add(Kind.FROM_ZERO);
                }
                if (range[1] >= 0) {
                    kinds.add(Kind.TO_END);
                }
                if (name.contains("[Recording]")) {
                    kinds.add(Kind.PEEK);
                }
                for (Kind kind : kinds) {
                    Entries.plant(new Plant(name, kind));
                    assertFalse(judgedShapes().isEmpty(), () -> name + " read " + kind);
                }
            }
        } finally {
            Entries.plant(null);
        }
        assertFalse(HubVectorsTest.BEFORE.isEmpty() || HubVectorsTest.AFTER.isEmpty(), "the text about a range");
        assertFalse(HubVectorsTest.OCTETS_BEFORE.length == 0 || HubVectorsTest.OCTETS_AFTER.length == 0,
                "the octets about a range");
        // A step's range is on the side it reads toward alone.
        assertEquals(List.of(-1, 2), List.of(ranges.get("CodePoints.at(CharSequence, int, int)")[0],
                ranges.get("CodePoints.at(CharSequence, int, int)")[1]));
        assertEquals(List.of(1, -1), List.of(ranges.get("CodePoints.before(CharSequence, int, int)")[0],
                ranges.get("CodePoints.before(CharSequence, int, int)")[1]));
    }

    /**
     * Each shape asks its entry points as often as the shape says; a case asked nothing is a fault of each, one asked
     * once more is a fault of that one, and one asked of another host is a fault of both.
     */
    @Test
    void aCaseIsHeldToEveryEntryPointItsShapeAsks() {
        Map<String, Integer> sizes = new TreeMap<>();
        SHAPES.forEach(c -> sizes.put(c.id(), HubVectorsTest.required(c).size()));
        assertEquals(18, sizes.get("s.2"), "a text of four hosts and octets of an array and four buffers, each twice");
        assertEquals(8, sizes.get("s.1"), "a text of four hosts, each twice");
        assertEquals(50, sizes.get("s.31"), "a read of UTF-8: ten forms, of an array and four buffers");
        assertEquals(1, sizes.get("s.28"), "a code point's name");
        assertEquals(8, sizes.get("s.21"), "a step refused at the end, whose range form refuses it too");
        Map<String, Integer> required = HubVectorsTest.required(TEXT);
        List<String> unasked = HubVectorsTest.judge(TEXT, Judging::new);
        assertEquals(required.size(), unasked.size(), unasked::toString);
        required.forEach((name, times) -> assertTrue(unasked.contains("fault of the reader: it asked " + name
                + " 0 times, where the case's shape asks it " + times), name));
        List<String> twice = HubVectorsTest.judge(TEXT, () -> {
            Judging j = HubVectorsTest.judgeCase(TEXT);
            Entries.OfUtf8.isValid(new byte[] {'x'});
            return j;
        });
        assertEquals(List.of("fault of the reader: it asked Utf8.isValid(byte[])[byte[]] 2 times, where the case's"
                + " shape asks it 1"), twice);
        List<String> elsewhere = HubVectorsTest.judge(TEXT, () -> {
            Judging j = HubVectorsTest.judgeCase(TEXT);
            Entries.OfUtf8.read(new byte[] {'x'}, HubVectorsTest.decoded(), new Utf8Refusal<byte[], Object>() {
                @Override
                public Object refuse(byte[] octets, int from, int to, Reason reason, int index, int length) {
                    return null;
                }
            });
            return j;
        });
        assertEquals(List.of("fault of the reader: it asked Utf8.read(byte[], Utf8Value, Utf8Refusal)[byte[]]"
                + "@unregistered 1 times, where the case's shape asks it 0"), elsewhere);
    }

    // ---- Each kind of answer, planted wrong ----

    private static Supplier<Object> throwing(RuntimeException e) {
        return () -> {
            throw e;
        };
    }

    private static List<String> asked(Case c, Supplier<Object> read) {
        Judging j = new Judging();
        HubVectorsTest.ask(j, c, "q", read);
        return j.differences;
    }

    /**
     * A read that answers a value, or refuses an index, is held to the case's verdict, reason and value: an index
     * refused as a subclass of the exception, or as another exception, differs.
     */
    @Test
    void aReadSeesAWrongValueAndAWrongRefusal() {
        Case index = SHAPES.get(15);
        Case outside = SHAPES.get(16);
        assertEquals(List.of(), asked(index, () -> 3));
        assertEquals(List.of(), asked(outside, throwing(new IndexOutOfBoundsException())));
        assertFalse(asked(index, () -> 4).isEmpty(), "value");
        assertFalse(asked(index, throwing(new IndexOutOfBoundsException())).isEmpty(), "verdict");
        assertFalse(asked(outside, () -> 0).isEmpty(), "verdict");
        assertFalse(asked(outside, throwing(new StringIndexOutOfBoundsException())).isEmpty(), "kind");
        assertFalse(asked(outside, throwing(new IllegalArgumentException())).isEmpty(), "kind");
        assertFalse(asked(SHAPES.get(12), () -> "\"y\"").isEmpty(), "text");
        assertFalse(asked(SHAPES.get(3), () -> true).isEmpty(), "verdict of a bound");
    }

    private static List<String> judged(Case c, boolean told, Handed given, Supplier<Object> read) {
        Judging j = new Judging();
        HubVectorsTest.judged(j, c, i -> i, "q", told, given, i -> i, read);
        return j.differences;
    }

    /**
     * A read of UTF-8 is held to the text, the verdict, the reason, the index, and whether it threw or handed its
     * refusal to the reader's; and what the reader's functions are handed to the octets and the range it was given.
     */
    @Test
    void aReadOfUtf8SeesEveryWrongAnswer() {
        byte[] x = {'x'};
        byte[] cut = {(byte) 0xF0, (byte) 0x9F};
        Handed whole = new Handed(x, 0, 1);
        Handed refused = new Handed(cut, 0, 2);
        assertEquals(List.of(), judged(TEXT, false, whole, () -> "x"));
        assertEquals(List.of(), judged(TEXT, true, whole, () -> new Decoded(x, 0, 1, "x")));
        assertFalse(judged(TEXT, false, whole, () -> "y").isEmpty(), "text");
        assertFalse(judged(TEXT, true, whole, () -> new Decoded(x, 0, 1, "y")).isEmpty(), "text");
        assertFalse(judged(TEXT, true, whole, () -> new Decoded(x.clone(), 0, 1, "x")).isEmpty(), "other octets");
        assertFalse(judged(TEXT, true, whole, () -> new Decoded(x, 1, 1, "x")).isEmpty(), "another start");
        assertFalse(judged(TEXT, true, whole, () -> new Decoded(x, 0, 0, "x")).isEmpty(), "another end");
        assertFalse(judged(TEXT, false, whole, throwing(new Utf8SyntaxException(Reason.INVALID_START, 0, 1, "")))
                .isEmpty(), "verdict");
        Utf8SyntaxException truncated = new Utf8SyntaxException(Reason.TRUNCATED, 0, 2, "");
        assertEquals(List.of(), judged(REFUSED, false, refused, throwing(truncated)));
        assertEquals(List.of(), judged(REFUSED, true, refused, () -> new Refused(cut, 0, 2, Reason.TRUNCATED, 0, 2)));
        assertFalse(judged(REFUSED, true, refused, throwing(truncated)).isEmpty(), "thrown where told");
        assertFalse(judged(REFUSED, false, refused, () -> new Refused(cut, 0, 2, Reason.TRUNCATED, 0, 2)).isEmpty(),
                "told where thrown");
        assertFalse(judged(REFUSED, false, refused,
                throwing(new Utf8SyntaxException(Reason.INVALID_CONTINUATION, 0, 2, ""))).isEmpty(), "reason");
        assertFalse(judged(REFUSED, false, refused, throwing(new Utf8SyntaxException(Reason.TRUNCATED, 1, 2, "")))
                .isEmpty(), "index");
        assertFalse(judged(REFUSED, true, refused, () -> new Refused(cut, 0, 2, Reason.TRUNCATED, 1, 2)).isEmpty(),
                "index");
        assertFalse(judged(REFUSED, true, refused, () -> new Refused(cut.clone(), 0, 2, Reason.TRUNCATED, 0, 2))
                .isEmpty(), "other octets");
        assertFalse(judged(REFUSED, true, refused, () -> new Refused(cut, 0, 1, Reason.TRUNCATED, 0, 2)).isEmpty(),
                "another range");
        assertFalse(judged(REFUSED, false, refused, () -> "\uFFFD").isEmpty(), "a text where refused");
        assertFalse(judged(REFUSED, false, refused, throwing(new IllegalArgumentException())).isEmpty(), "kind");
        Case checked = TEXT;
        List<String> differences = new ArrayList<>();
        Judging j = new Judging();
        HubVectorsTest.judged(j, checked, i -> i, "Utf8.check(byte[])", false, whole, i -> i,
                HubVectorsTest.checked(() -> { }));
        differences.addAll(j.differences);
        assertEquals(List.of(), differences);
        HubVectorsTest.judged(j, checked, i -> i, "Utf8.check(byte[])", false, whole, i -> i, () -> "x");
        assertEquals(1, j.differences.size(), "a check that answers a text");
        Judging v = new Judging();
        HubVectorsTest.valid(v, TEXT, "q", () -> true);
        HubVectorsTest.valid(v, REFUSED, "q", () -> false);
        assertEquals(List.of(), v.differences);
        HubVectorsTest.valid(v, TEXT, "q", () -> false);
        HubVectorsTest.valid(v, REFUSED, "q", () -> true);
        assertEquals(2, v.differences.size(), "verdict");
    }

    private static List<String> subpart(Case c, boolean told, Handed given, Supplier<Object> read) {
        Judging j = new Judging();
        HubVectorsTest.subpart(j, c, "q", told, given, read);
        return j.differences;
    }

    /** The length of a maximal subpart is held to the case's, thrown or told as the read is, and 0 of UTF-8. */
    @Test
    void aMaximalSubpartSeesAWrongLength() {
        byte[] cut = {(byte) 0xF0, (byte) 0x9F};
        Handed given = new Handed(cut, 0, 2);
        assertEquals(List.of(), subpart(SUBPART, false, given, throwing(new Utf8SyntaxException(Reason.TRUNCATED, 0,
                2, ""))));
        assertEquals(List.of(), subpart(SUBPART, true, given, () -> new Refused(cut, 0, 2, Reason.TRUNCATED, 0, 2)));
        assertFalse(subpart(SUBPART, false, given, throwing(new Utf8SyntaxException(Reason.TRUNCATED, 0, 1, "")))
                .isEmpty(), "length");
        assertFalse(subpart(SUBPART, true, given, () -> new Refused(cut, 0, 2, Reason.TRUNCATED, 0, 3)).isEmpty(),
                "length");
        assertFalse(subpart(SUBPART, true, given, throwing(new Utf8SyntaxException(Reason.TRUNCATED, 0, 2, "")))
                .isEmpty(), "thrown where told");
        assertFalse(subpart(SUBPART, false, given, () -> new Refused(cut, 0, 2, Reason.TRUNCATED, 0, 2)).isEmpty(),
                "told where thrown");
        assertFalse(subpart(SUBPART, true, given, () -> new Refused(cut.clone(), 0, 2, Reason.TRUNCATED, 0, 2))
                .isEmpty(), "other octets");
        assertFalse(subpart(SUBPART, false, given, () -> "\uFFFD").isEmpty(), "a text where refused");
        Case none = SHAPES.get(33);
        byte[] x = {'x'};
        assertEquals(List.of(), subpart(none, false, new Handed(x, 0, 1), () -> "x"));
        assertFalse(subpart(none, false, new Handed(x, 0, 1), throwing(new Utf8SyntaxException(Reason.INVALID_START,
                0, 1, ""))).isEmpty(), "a refusal where none");
        assertFalse(subpart(none, true, new Handed(x, 0, 1), () -> new Decoded(x.clone(), 0, 1, "x")).isEmpty(),
                "other octets");
    }

    /**
     * A read through the reader's refusal is refused by it, and by no exception of the library's; one through a
     * caller's refusal that throws is refused by the caller's exception; and the quiet read, {@code isValid}, refuses
     * by its answer alone. Each, swapped for the throwing refusal or for the reader's, fails a case.
     */
    @Test
    void theCallersRefusalIsTheOneThatRefuses() {
        final class Told extends RuntimeException {
            Told() {
                super(null, null, false, false);
            }
        }
        Utf8Refusal<byte[], Object> array = (octets, from, to, reason, index, length) -> {
            throw new Told();
        };
        Utf8Refusal<ByteBuffer, Object> buffer = (octets, from, to, reason, index, length) -> {
            throw new Told();
        };
        byte[] cut = {'a', (byte) 0xF0, (byte) 0x9F};
        assertThrows(Told.class, () -> Utf8.read(cut, HubVectorsTest.decoded(), array));
        assertThrows(Told.class, () -> Utf8.read(cut, 1, 3, HubVectorsTest.decoded(), array));
        assertThrows(Told.class, () -> Utf8.read(ByteBuffer.wrap(cut), HubVectorsTest.decoded(), buffer));
        assertThrows(Told.class, () -> Utf8.read(ByteBuffer.wrap(cut), 1, 3, HubVectorsTest.decoded(), buffer));
        Object answered = assertDoesNotThrow(() -> Utf8.read(cut, HubVectorsTest.decoded(), HubVectorsTest.told()));
        assertEquals(new Refused(cut, 0, 3, Reason.TRUNCATED, 1, 2), answered);
        assertThrows(Utf8SyntaxException.class, () -> Utf8.read(cut, HubVectorsTest.decoded(), Utf8Refusal.throwing()));
        assertFalse(assertDoesNotThrow(() -> Utf8.isValid(cut)));
        assertInstanceOf(Decoded.class, Utf8.read(new byte[] {'x'}, HubVectorsTest.decoded(), array));
        try {
            for (Kind kind : List.of(Kind.THROWN, Kind.TOLD)) {
                String name = "Utf8.read(byte[], Utf8Value, Utf8Refusal)[byte[]]@"
                        + (kind == Kind.THROWN ? "told" : "throwing");
                Entries.plant(new Plant(name, kind));
                List<String> differences = HubVectorsTest.judge(REFUSED);
                assertTrue(differences.stream().anyMatch(d -> d.contains(kind == Kind.THROWN ? "answered thrown"
                        : "answered told")), differences::toString);
            }
        } finally {
            Entries.plant(null);
        }
    }

    /** A recording sees a read outside its range and the whole made a string. */
    @Test
    void aRecordingSeesAReadOutsideItsRange() {
        List<String> differences = new ArrayList<>();
        Recording r = new Recording("xaby");
        r.charAt(1);
        r.subSequence(1, 3);
        r.judge("q", 1, 3, differences);
        assertEquals(List.of(), differences);
        Recording before = new Recording("xaby");
        before.charAt(0);
        before.judge("q", 1, 3, differences);
        Recording after = new Recording("xaby");
        after.subSequence(1, 4);
        after.judge("q", 1, 3, differences);
        Recording whole = new Recording("xaby");
        whole.toString();
        whole.judge("q", 1, 3, differences);
        assertEquals(4, differences.size(), differences::toString);
        differences.clear();
        Recording all = new Recording("ab");
        all.toString();
        all.judge("q", 0, 2, differences);
        new Recording("xaby").judge("q", 1, 3, differences);
        assertEquals(List.of(), differences);
    }

    // ---- The README's own sections ----

    /** The README's own sections, as the planted one states them, hold; each planted otherwise is a fault named. */
    @Test
    void theReadmesOwnSectionsAreTheReaders() {
        String readme = HubVectorsEntryTest.README;
        assertEquals(List.of(), HubVectorsTest.readme(readme));
        for (String[] plant : HubVectorsEntryTest.SECTIONS) {
            assertTrue(readme.contains(plant[0]), plant[0]);
            assertEquals(1, HubVectorsTest.readme(readme.replace(plant[0], plant[1])).size(), plant[1]);
        }
    }

    /** The suite's own entry point ends with the README's own sections, the entry points asked and the tally. */
    @Test
    void theSuitesEntryPointHoldsTheReadmeTheEntryPointsAndTheTally() {
        List<String> names = new HubVectorsTest().everyCaseOfTheHubsSuiteHolds().stream()
                .map(DynamicTest::getDisplayName).toList();
        assertEquals(List.of("the README's own sections", "the entry points asked", "the reader's own tallies"),
                names.subList(names.size() - 3, names.size()));
        assertEquals(new TreeSet<>(Entries.NAMES), Entries.bases(HubVectorsTest.ASKED.keySet()));
        assertEquals(207_405, HubVectorsTest.ASKED.values().stream().mapToInt(Integer::intValue).sum());
    }
}
