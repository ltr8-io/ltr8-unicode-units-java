package io.ltr8.unicode.units;

import io.ltr8.unicode.units.Utf8SyntaxException.Reason;
import io.ltr8.vectors.HubSuite;
import io.ltr8.vectors.HubSuite.Case;
import io.ltr8.vectors.HubSuite.Counts;
import io.ltr8.vectors.HubSuite.Format;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import java.util.function.Supplier;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The hub's conformance suite, which {@link HubSuite} reads, every case asked through each read of its question: a
 * text as a {@code String}, a {@code StringBuilder} and a {@code CharBuffer}, each whole and as a range of a larger
 * one; octets as a {@code byte[]} and as heap, read-only, direct and sliced {@code ByteBuffer}s, each whole and as a
 * range; and, for UTF-8 judged, every read: {@code decode}, {@code check}, {@code isValid}, and {@code read} with the
 * caller's functions and with the throwing refusal. A case's {@code input} is asked as a text where its question reads
 * one, and as its UTF-8 octets where its question reads octets and the input holds no lone surrogate. A code point's
 * name reads no text, and its case's empty {@code input} is passed to no read.
 *
 * <p>About each range stands what a read that strays past it would take for part of the text: a high surrogate before
 * a text and a low one after it, and before octets the first of a four-octet sequence and after them continuation
 * octets. A {@code ByteBuffer}'s whole form is its position to its limit, and its range form is read with the
 * position and the limit elsewhere; both are held to leave them as they were.
 *
 * <p>A step's range form takes only the end it reads toward, {@code (…, index, to)} or {@code (…, from, index)}, so an
 * index the case states below 0 or past the end is still inside the larger text about the range: the range read is
 * asked of the indexes from 0 to the end, where at either end it refuses as the case says, and the whole read of
 * every index. The range's start is added to the index, and to the index a step answers.
 */
class HubVectorsTest {

    private static final String BEFORE = "a\uD83D";
    private static final String AFTER = "\uDE00b";
    private static final byte[] OCTETS_BEFORE = {'a', (byte) 0xF0};
    private static final byte[] OCTETS_AFTER = {(byte) 0x80, (byte) 0x80, 'b'};

    private static final String CHECKED = "checked";
    private static final Format ANSWERS = new Format(Set.of(), Map.of(), Set.of()).writingNothing();
    private static final Format INDEXES = new Format(Set.of("index"), Map.of("OUT_OF_RANGE", false), Set.of())
            .writingNothing();
    private static final Map<String, Format> FORMATS = Map.ofEntries(
            Map.entry("code-points", ANSWERS),
            Map.entry("utf16-units", ANSWERS),
            Map.entry("utf8-octets", ANSWERS),
            Map.entry("code-points-more-than", Format.whether(Set.of("max"))),
            Map.entry("code-points-fewer-than", Format.whether(Set.of("min"))),
            Map.entry("utf8-octets-more-than", Format.whether(Set.of("max"))),
            Map.entry("utf8-octets-fewer-than", Format.whether(Set.of("min"))),
            Map.entry("first-lone-surrogate", ANSWERS),
            Map.entry("utf8-text", new Format(Set.of(),
                    Map.of("INVALID_START", true, "INVALID_CONTINUATION", true, "TRUNCATED", true), Set.of())
                    .writingNothing()),
            Map.entry("utf8-maximal-subpart", ANSWERS),
            Map.entry("quotation", ANSWERS),
            Map.entry("utf16-index-of-code-point", INDEXES),
            Map.entry("code-point-index-of-utf16", INDEXES),
            Map.entry("octet-index-of-code-point", INDEXES),
            Map.entry("code-point-index-of-octet", INDEXES),
            Map.entry("code-point-name", new Format(Set.of("code_point"), Map.of("OUT_OF_RANGE", false), Set.of())
                    .writingNothing()),
            Map.entry("code-point-at", INDEXES),
            Map.entry("code-point-before", INDEXES),
            Map.entry("next-code-point-index", INDEXES),
            Map.entry("previous-code-point-index", INDEXES),
            Map.entry("escape", ANSWERS));

    private static final Set<String> READS_TEXT = Set.of("code-points", "utf8-octets", "code-points-more-than",
            "code-points-fewer-than", "utf8-octets-more-than", "utf8-octets-fewer-than", "first-lone-surrogate",
            "quotation", "utf16-index-of-code-point", "code-point-index-of-utf16", "code-point-at",
            "code-point-before", "next-code-point-index", "previous-code-point-index", "escape");
    private static final Set<String> READS_OCTETS = Set.of("code-points", "utf16-units", "code-points-more-than",
            "code-points-fewer-than", "utf8-text", "utf8-maximal-subpart", "quotation", "octet-index-of-code-point",
            "code-point-index-of-octet", "escape");

    /** What the suite at {@code SUITE_PIN} comes to: the cases of each family, and none skipped. It changes with the pin. */
    private static final Counts COUNTS = new Counts(Map.ofEntries(
            Map.entry("bounds", 1050),
            Map.entry("choice-byte-order-mark", 35),
            Map.entry("choice-inside-character", 195),
            Map.entry("choice-lone-surrogate-octets", 228),
            Map.entry("choice-negative-limit", 110),
            Map.entry("choice-quotation", 306),
            Map.entry("choice-escape", 280),
            Map.entry("choice-step-inside-pair", 232),
            Map.entry("code-point-names", 33),
            Map.entry("f5-ff", 276),
            Map.entry("lengths", 92),
            Map.entry("lone-surrogates", 224),
            Map.entry("octet-indexes", 192),
            Map.entry("out-of-range-indexes", 88),
            Map.entry("out-of-range-steps", 180),
            Map.entry("overlong", 216),
            Map.entry("past-last", 96),
            Map.entry("positions", 380),
            Map.entry("replacement-character", 100),
            Map.entry("sampled", 2320),
            Map.entry("sampled-indexes", 592),
            Map.entry("sampled-steps", 836),
            Map.entry("steps", 304),
            Map.entry("surrogates", 128),
            Map.entry("table-3-7", 2180),
            Map.entry("truncation", 700),
            Map.entry("utf16-indexes", 162)), Map.of());

    @TestFactory
    List<DynamicTest> everyCaseOfTheHubsSuiteHolds() {
        return HubSuite.tests("ltr8-unicode-units", FORMATS, Set.of(), COUNTS, HubVectorsTest::judge);
    }

    @Test
    void theFamiliesComeToTheSuitesTotal() {
        assertEquals(11535, COUNTS.total());
    }

    private static List<String> judge(Case c) {
        List<String> differences = new ArrayList<>();
        if (c.format().equals("code-point-name")) {
            int codePoint = HubSuite.integer(c.option("code_point"));
            String answered;
            try {
                answered = shown(CodePoints.name(codePoint));
            } catch (RuntimeException e) {
                // The class itself: a Utf8SyntaxException is an IllegalArgumentException too.
                answered = e.getClass() == IllegalArgumentException.class ? "OUT_OF_RANGE" : "raised " + e;
            }
            if (!answered.equals(expected(c))) {
                differences.add("CodePoints.name answered " + answered + ", expected " + expected(c));
            }
            return differences;
        }
        if (c.octets() != null) {
            octets(c, c.octets(), index -> index, differences);
            return differences;
        }
        String text = c.input();
        boolean asked = false;
        if (READS_TEXT.contains(c.format())) {
            text(c, text, differences);
            asked = true;
        }
        if (READS_OCTETS.contains(c.format()) && StandardCharsets.UTF_8.newEncoder().canEncode(text)) {
            octets(c, text.getBytes(StandardCharsets.UTF_8), index -> Case.utf8(text, index), differences);
            asked = true;
        }
        if (!asked) {
            differences.add("no read of the port asks it: " + c.format() + " reads octets alone, and the input holds a"
                    + " lone surrogate");
        }
        return differences;
    }

    // A text

    private static void text(Case c, String text, List<String> differences) {
        String framed = BEFORE + text + AFTER;
        int from = BEFORE.length();
        int to = from + text.length();
        IntUnaryOperator utf16 = index -> Case.utf16(text, index);
        text(c, "String", text, framed, from, to, utf16, differences);
        text(c, "StringBuilder", new StringBuilder(text), new StringBuilder(framed), from, to, utf16, differences);
        text(c, "CharBuffer", CharBuffer.wrap(text), CharBuffer.wrap(framed), from, to, utf16, differences);
    }

    /** {@code whole} is the text, and {@code range}'s {@code [from, to)} holds it. */
    private static void text(Case c, String form, CharSequence whole, CharSequence range, int from, int to,
                             IntUnaryOperator utf16, List<String> differences) {
        String at = form + ", a range";
        switch (c.format()) {
            case "code-points" -> {
                ask(differences, c, "CodePoints.length(" + form + ")", () -> CodePoints.length(whole));
                ask(differences, c, "CodePoints.length(" + at + ")", () -> CodePoints.length(range, from, to));
            }
            case "utf8-octets" -> {
                ask(differences, c, "Utf8.length(" + form + ")", () -> Utf8.length(whole));
                ask(differences, c, "Utf8.length(" + at + ")", () -> Utf8.length(range, from, to));
            }
            case "code-points-more-than" -> {
                long max = HubSuite.longValue(c.option("max"));
                ask(differences, c, "CodePoints.isLongerThan(" + form + ")", () -> CodePoints.isLongerThan(whole, max));
                ask(differences, c, "CodePoints.isLongerThan(" + at + ")",
                        () -> CodePoints.isLongerThan(range, from, to, max));
            }
            case "code-points-fewer-than" -> {
                long min = HubSuite.longValue(c.option("min"));
                ask(differences, c, "CodePoints.isShorterThan(" + form + ")",
                        () -> CodePoints.isShorterThan(whole, min));
                ask(differences, c, "CodePoints.isShorterThan(" + at + ")",
                        () -> CodePoints.isShorterThan(range, from, to, min));
            }
            case "utf8-octets-more-than" -> {
                long max = HubSuite.longValue(c.option("max"));
                ask(differences, c, "Utf8.isLongerThan(" + form + ")", () -> Utf8.isLongerThan(whole, max));
                ask(differences, c, "Utf8.isLongerThan(" + at + ")", () -> Utf8.isLongerThan(range, from, to, max));
            }
            case "utf8-octets-fewer-than" -> {
                long min = HubSuite.longValue(c.option("min"));
                ask(differences, c, "Utf8.isShorterThan(" + form + ")", () -> Utf8.isShorterThan(whole, min));
                ask(differences, c, "Utf8.isShorterThan(" + at + ")",
                        () -> Utf8.isShorterThan(range, from, to, min));
            }
            case "first-lone-surrogate" -> {
                // The case's index counts code points, and Java's UTF-16 units; none is -1 in both.
                String expected = c.accepted() instanceof Map<?, ?> found && found.get("index") != null
                        ? String.valueOf(utf16.applyAsInt(HubSuite.integer(found.get("index")))) : "-1";
                same(differences, "Utf16.loneSurrogateIndex(" + form + ")", expected,
                        () -> Utf16.loneSurrogateIndex(whole));
                same(differences, "Utf16.loneSurrogateIndex(" + at + ")", expected, () -> {
                    int index = Utf16.loneSurrogateIndex(range, from, to);
                    return index < 0 ? index : index - from;
                });
            }
            case "quotation" -> {
                ask(differences, c, "Quote.of(" + form + ")", () -> Quote.of(whole));
                ask(differences, c, "Quote.of(" + at + ")", () -> Quote.of(range, from, to));
            }
            case "utf16-index-of-code-point" -> {
                int index = HubSuite.integer(c.option("index"));
                ask(differences, c, "Utf16.index(" + form + ")", () -> Utf16.index(whole, index));
                ask(differences, c, "Utf16.index(" + at + ")", () -> Utf16.index(range, from, to, index) - from);
            }
            case "code-point-index-of-utf16" -> {
                int index = HubSuite.integer(c.option("index"));
                ask(differences, c, "CodePoints.index(" + form + ")", () -> CodePoints.index(whole, index));
                if (fits(from, index)) {
                    ask(differences, c, "CodePoints.index(" + at + ")",
                            () -> CodePoints.index(range, from, to, from + index));
                }
            }
            case "code-point-at" -> {
                int index = HubSuite.integer(c.option("index"));
                ask(differences, c, "CodePoints.at(" + form + ")", () -> CodePoints.at(whole, index));
                if (within(from, to, index)) {
                    ask(differences, c, "CodePoints.at(" + at + ")", () -> CodePoints.at(range, from + index, to));
                }
            }
            case "next-code-point-index" -> {
                int index = HubSuite.integer(c.option("index"));
                ask(differences, c, "CodePoints.next(" + form + ")", () -> CodePoints.next(whole, index));
                if (within(from, to, index)) {
                    ask(differences, c, "CodePoints.next(" + at + ")",
                            () -> CodePoints.next(range, from + index, to) - from);
                }
            }
            case "code-point-before" -> {
                int index = HubSuite.integer(c.option("index"));
                ask(differences, c, "CodePoints.before(" + form + ")", () -> CodePoints.before(whole, index));
                if (within(from, to, index)) {
                    ask(differences, c, "CodePoints.before(" + at + ")",
                            () -> CodePoints.before(range, from, from + index));
                }
            }
            case "previous-code-point-index" -> {
                int index = HubSuite.integer(c.option("index"));
                ask(differences, c, "CodePoints.previous(" + form + ")", () -> CodePoints.previous(whole, index));
                if (within(from, to, index)) {
                    ask(differences, c, "CodePoints.previous(" + at + ")",
                            () -> CodePoints.previous(range, from, from + index) - from);
                }
            }
            case "escape" -> {
                ask(differences, c, "Quote.escape(" + form + ")", () -> Quote.escape(whole));
                ask(differences, c, "Quote.escape(" + at + ")", () -> Quote.escape(range, from, to));
            }
            default -> throw new IllegalArgumentException("a text is asked no " + c.format());
        }
    }

    // Octets

    /** {@code octets}, and {@code index}, which takes the case's index of a refusal to an index into them. */
    private static void octets(Case c, byte[] octets, IntUnaryOperator index, List<String> differences) {
        byte[] framed = new byte[OCTETS_BEFORE.length + octets.length + OCTETS_AFTER.length];
        System.arraycopy(OCTETS_BEFORE, 0, framed, 0, OCTETS_BEFORE.length);
        System.arraycopy(octets, 0, framed, OCTETS_BEFORE.length, octets.length);
        System.arraycopy(OCTETS_AFTER, 0, framed, OCTETS_BEFORE.length + octets.length, OCTETS_AFTER.length);
        int from = OCTETS_BEFORE.length;
        int to = from + octets.length;
        array(c, octets, framed, from, to, index, differences);
        for (Buffer buffer : buffers(framed, from, to)) {
            buffer(c, buffer, from, to, index, differences);
        }
    }

    private static void array(Case c, byte[] whole, byte[] range, int from, int to, IntUnaryOperator index,
                              List<String> differences) {
        String form = "byte[]";
        String at = "byte[], a range";
        switch (c.format()) {
            case "code-points" -> {
                ask(differences, c, "CodePoints.length(" + form + ")", () -> CodePoints.length(whole));
                ask(differences, c, "CodePoints.length(" + at + ")", () -> CodePoints.length(range, from, to));
            }
            case "utf16-units" -> {
                ask(differences, c, "Utf16.length(" + form + ")", () -> Utf16.length(whole));
                ask(differences, c, "Utf16.length(" + at + ")", () -> Utf16.length(range, from, to));
            }
            case "code-points-more-than" -> {
                long max = HubSuite.longValue(c.option("max"));
                ask(differences, c, "CodePoints.isLongerThan(" + form + ")", () -> CodePoints.isLongerThan(whole, max));
                ask(differences, c, "CodePoints.isLongerThan(" + at + ")",
                        () -> CodePoints.isLongerThan(range, from, to, max));
            }
            case "code-points-fewer-than" -> {
                long min = HubSuite.longValue(c.option("min"));
                ask(differences, c, "CodePoints.isShorterThan(" + form + ")",
                        () -> CodePoints.isShorterThan(whole, min));
                ask(differences, c, "CodePoints.isShorterThan(" + at + ")",
                        () -> CodePoints.isShorterThan(range, from, to, min));
            }
            case "utf8-text" -> {
                IntUnaryOperator none = i -> i;
                IntUnaryOperator shift = i -> i - from;
                judged(differences, c, index, "Utf8.decode(" + form + ")", none, () -> Utf8.decode(whole));
                judged(differences, c, index, "Utf8.decode(" + at + ")", shift, () -> Utf8.decode(range, from, to));
                judged(differences, c, index, "Utf8.check(" + form + ")", none, checked(() -> Utf8.check(whole)));
                judged(differences, c, index, "Utf8.check(" + at + ")", shift,
                        checked(() -> Utf8.check(range, from, to)));
                valid(differences, c, "Utf8.isValid(" + form + ")", () -> Utf8.isValid(whole));
                valid(differences, c, "Utf8.isValid(" + at + ")", () -> Utf8.isValid(range, from, to));
                judged(differences, c, index, "Utf8.read(" + form + ", value, refusal)", none,
                        () -> Utf8.read(whole, HubVectorsTest::decoded, HubVectorsTest::refusal));
                judged(differences, c, index, "Utf8.read(" + at + ", value, refusal)", shift,
                        () -> Utf8.read(range, from, to, HubVectorsTest::decoded, HubVectorsTest::refusal));
                judged(differences, c, index, "Utf8.read(" + form + ", value, throwing())", none,
                        () -> Utf8.read(whole, HubVectorsTest::decoded, Utf8Refusal.throwing()));
                judged(differences, c, index, "Utf8.read(" + at + ", value, throwing())", shift,
                        () -> Utf8.read(range, from, to, HubVectorsTest::decoded, Utf8Refusal.throwing()));
            }
            case "utf8-maximal-subpart" -> {
                ask(differences, c, "Utf8.check(" + form + ").length()", subpart(() -> Utf8.check(whole)));
                ask(differences, c, "Utf8.check(" + at + ").length()", subpart(() -> Utf8.check(range, from, to)));
                ask(differences, c, "Utf8.decode(" + form + ").length()", subpart(() -> Utf8.decode(whole)));
                ask(differences, c, "Utf8.read(" + form + ", value, refusal) length",
                        () -> Utf8.read(whole, (o, f, t) -> 0, (o, f, t, reason, i, length) -> length));
                ask(differences, c, "Utf8.read(" + at + ", value, refusal) length",
                        () -> Utf8.read(range, from, to, (o, f, t) -> 0, (o, f, t, reason, i, length) -> length));
            }
            case "quotation" -> {
                ask(differences, c, "Quote.of(" + form + ")", () -> Quote.of(whole));
                ask(differences, c, "Quote.of(" + at + ")", () -> Quote.of(range, from, to));
            }
            case "escape" -> {
                ask(differences, c, "Quote.escape(" + form + ")", () -> Quote.escape(whole));
                ask(differences, c, "Quote.escape(" + at + ")", () -> Quote.escape(range, from, to));
            }
            case "octet-index-of-code-point" -> {
                int i = HubSuite.integer(c.option("index"));
                ask(differences, c, "Utf8.index(" + form + ")", () -> Utf8.index(whole, i));
                ask(differences, c, "Utf8.index(" + at + ")", () -> Utf8.index(range, from, to, i) - from);
            }
            case "code-point-index-of-octet" -> {
                int i = HubSuite.integer(c.option("index"));
                ask(differences, c, "CodePoints.index(" + form + ")", () -> CodePoints.index(whole, i));
                if (fits(from, i)) {
                    ask(differences, c, "CodePoints.index(" + at + ")",
                            () -> CodePoints.index(range, from, to, from + i));
                }
            }
            default -> throw new IllegalArgumentException("octets are asked no " + c.format());
        }
    }

    /** A buffer of the octets framed, positioned on them, and another of the same octets positioned elsewhere. */
    private record Buffer(String form, ByteBuffer whole, ByteBuffer range) {
    }

    private static List<Buffer> buffers(byte[] framed, int from, int to) {
        List<Buffer> buffers = new ArrayList<>();
        buffers.add(new Buffer("a heap ByteBuffer", heap(framed).position(from).limit(to), heap(framed).position(1)));
        buffers.add(new Buffer("a read-only ByteBuffer", heap(framed).asReadOnlyBuffer().position(from).limit(to),
                heap(framed).asReadOnlyBuffer().position(1)));
        buffers.add(new Buffer("a direct ByteBuffer", direct(framed).position(from).limit(to),
                direct(framed).position(1)));
        buffers.add(new Buffer("a sliced ByteBuffer", sliced(framed).position(from).limit(to),
                sliced(framed).position(1)));
        return buffers;
    }

    private static ByteBuffer heap(byte[] framed) {
        return ByteBuffer.wrap(framed.clone());
    }

    private static ByteBuffer direct(byte[] framed) {
        return ByteBuffer.allocateDirect(framed.length).put(framed).clear();
    }

    /** A buffer whose array begins before its first octet, so that an index into it is not one into the array. */
    private static ByteBuffer sliced(byte[] framed) {
        return ByteBuffer.allocate(framed.length + 3).position(3).slice().put(framed).clear();
    }

    private static void buffer(Case c, Buffer buffer, int from, int to, IntUnaryOperator index,
                               List<String> differences) {
        ByteBuffer whole = buffer.whole();
        ByteBuffer range = buffer.range();
        int rangePosition = range.position();
        int rangeLimit = range.limit();
        String form = buffer.form();
        String at = buffer.form() + ", a range";
        switch (c.format()) {
            case "code-points" -> {
                ask(differences, c, "CodePoints.length(" + form + ")", () -> CodePoints.length(whole));
                ask(differences, c, "CodePoints.length(" + at + ")", () -> CodePoints.length(range, from, to));
            }
            case "utf16-units" -> {
                ask(differences, c, "Utf16.length(" + form + ")", () -> Utf16.length(whole));
                ask(differences, c, "Utf16.length(" + at + ")", () -> Utf16.length(range, from, to));
            }
            case "code-points-more-than" -> {
                long max = HubSuite.longValue(c.option("max"));
                ask(differences, c, "CodePoints.isLongerThan(" + form + ")", () -> CodePoints.isLongerThan(whole, max));
                ask(differences, c, "CodePoints.isLongerThan(" + at + ")",
                        () -> CodePoints.isLongerThan(range, from, to, max));
            }
            case "code-points-fewer-than" -> {
                long min = HubSuite.longValue(c.option("min"));
                ask(differences, c, "CodePoints.isShorterThan(" + form + ")",
                        () -> CodePoints.isShorterThan(whole, min));
                ask(differences, c, "CodePoints.isShorterThan(" + at + ")",
                        () -> CodePoints.isShorterThan(range, from, to, min));
            }
            case "utf8-text" -> {
                // A buffer's index is absolute, so its whole form's is shifted as a range's is.
                IntUnaryOperator shift = i -> i - from;
                judged(differences, c, index, "Utf8.decode(" + form + ")", shift, () -> Utf8.decode(whole));
                judged(differences, c, index, "Utf8.decode(" + at + ")", shift, () -> Utf8.decode(range, from, to));
                judged(differences, c, index, "Utf8.check(" + form + ")", shift, checked(() -> Utf8.check(whole)));
                judged(differences, c, index, "Utf8.check(" + at + ")", shift,
                        checked(() -> Utf8.check(range, from, to)));
                valid(differences, c, "Utf8.isValid(" + form + ")", () -> Utf8.isValid(whole));
                valid(differences, c, "Utf8.isValid(" + at + ")", () -> Utf8.isValid(range, from, to));
                judged(differences, c, index, "Utf8.read(" + form + ", value, refusal)", shift,
                        () -> Utf8.read(whole, HubVectorsTest::decoded, HubVectorsTest::refusal));
                judged(differences, c, index, "Utf8.read(" + at + ", value, refusal)", shift,
                        () -> Utf8.read(range, from, to, HubVectorsTest::decoded, HubVectorsTest::refusal));
                judged(differences, c, index, "Utf8.read(" + form + ", value, throwing())", shift,
                        () -> Utf8.read(whole, HubVectorsTest::decoded, Utf8Refusal.throwing()));
                judged(differences, c, index, "Utf8.read(" + at + ", value, throwing())", shift,
                        () -> Utf8.read(range, from, to, HubVectorsTest::decoded, Utf8Refusal.throwing()));
            }
            case "utf8-maximal-subpart" -> {
                ask(differences, c, "Utf8.check(" + form + ").length()", subpart(() -> Utf8.check(whole)));
                ask(differences, c, "Utf8.check(" + at + ").length()", subpart(() -> Utf8.check(range, from, to)));
                ask(differences, c, "Utf8.decode(" + form + ").length()", subpart(() -> Utf8.decode(whole)));
                ask(differences, c, "Utf8.read(" + form + ", value, refusal) length",
                        () -> Utf8.read(whole, (o, f, t) -> 0, (o, f, t, reason, i, length) -> length));
                ask(differences, c, "Utf8.read(" + at + ", value, refusal) length",
                        () -> Utf8.read(range, from, to, (o, f, t) -> 0, (o, f, t, reason, i, length) -> length));
            }
            case "quotation" -> {
                ask(differences, c, "Quote.of(" + form + ")", () -> Quote.of(whole));
                ask(differences, c, "Quote.of(" + at + ")", () -> Quote.of(range, from, to));
            }
            case "escape" -> {
                ask(differences, c, "Quote.escape(" + form + ")", () -> Quote.escape(whole));
                ask(differences, c, "Quote.escape(" + at + ")", () -> Quote.escape(range, from, to));
            }
            case "octet-index-of-code-point" -> {
                int i = HubSuite.integer(c.option("index"));
                ask(differences, c, "Utf8.index(" + form + ")", () -> Utf8.index(whole, i) - from);
                ask(differences, c, "Utf8.index(" + at + ")", () -> Utf8.index(range, from, to, i) - from);
            }
            case "code-point-index-of-octet" -> {
                int i = HubSuite.integer(c.option("index"));
                if (fits(from, i)) {
                    ask(differences, c, "CodePoints.index(" + form + ")", () -> CodePoints.index(whole, from + i));
                    ask(differences, c, "CodePoints.index(" + at + ")",
                            () -> CodePoints.index(range, from, to, from + i));
                }
            }
            default -> throw new IllegalArgumentException("octets are asked no " + c.format());
        }
        if (whole.position() != from || whole.limit() != to) {
            differences.add(form + " was left at position " + whole.position() + " and limit " + whole.limit()
                    + ", where it was at " + from + " and " + to);
        }
        if (range.position() != rangePosition || range.limit() != rangeLimit) {
            differences.add(at + " was left at position " + range.position() + " and limit " + range.limit()
                    + ", where it was at " + rangePosition + " and " + rangeLimit);
        }
    }

    // The caller's functions, and what a read answers

    /** A refusal the caller's function was handed, its index absolute; its length is utf8-maximal-subpart's to ask. */
    private record Refused(Reason reason, int index) {
    }

    private static Object decoded(byte[] octets, int from, int to) {
        return new String(octets, from, to - from, StandardCharsets.UTF_8);
    }

    private static Object decoded(ByteBuffer octets, int from, int to) {
        byte[] copy = new byte[to - from];
        octets.get(from, copy);
        return new String(copy, StandardCharsets.UTF_8);
    }

    private static Object refusal(byte[] octets, int from, int to, Reason reason, int index, int length) {
        return new Refused(reason, index);
    }

    private static Object refusal(ByteBuffer octets, int from, int to, Reason reason, int index, int length) {
        return new Refused(reason, index);
    }

    private static Supplier<Object> checked(Runnable check) {
        return () -> {
            check.run();
            return CHECKED;
        };
    }

    /** The maximal subpart's length a refusal states, or 0 where the octets are UTF-8. */
    private static Supplier<Object> subpart(Supplier<?> read) {
        return () -> {
            try {
                read.get();
                return 0;
            } catch (Utf8SyntaxException e) {
                return e.length();
            }
        };
    }

    private static Supplier<Object> subpart(Runnable check) {
        return subpart(() -> {
            check.run();
            return null;
        });
    }

    /**
     * Whether an index of the case, absolute in a range that begins at {@code from}, is an {@code int}. Only an index
     * the case states past the end of any text fails it, and a text's or an array's whole form asks that.
     */
    private static boolean fits(int from, int index) {
        return (long) from + index <= Integer.MAX_VALUE;
    }

    /** Whether a step's index is within the text {@code [from, to)} holds, its end included. */
    private static boolean within(int from, int to, int index) {
        return index >= 0 && index <= to - from;
    }

    /** Holds a read that answers a value, or refuses an index outside the text, to the case. */
    private static void ask(List<String> differences, Case c, String name, Supplier<Object> read) {
        same(differences, name, expected(c), read);
    }

    private static String expected(Case c) {
        if (c.accepted() != null) {
            return shown(c.accepted());
        }
        return c.refused().reason() + (c.refused().index() == null ? "" : " at " + c.refused().index());
    }

    private static void same(List<String> differences, String name, String expected, Supplier<Object> read) {
        String answered;
        try {
            answered = shown(read.get());
        } catch (RuntimeException | StackOverflowError e) {
            // The class itself: a subclass, as an array's own, is an index the library failed to check.
            answered = e.getClass() == IndexOutOfBoundsException.class ? "OUT_OF_RANGE" : "raised " + e;
        }
        if (!answered.equals(expected)) {
            differences.add(name + " answered " + answered + ", expected " + expected);
        }
    }

    /**
     * Holds a read of UTF-8 to the case: the text, or {@link #CHECKED} for a read that makes none, or the refusal,
     * thrown or handed to the caller's function, whose index {@code shift} makes one into the octets the case states
     * and {@code index} takes the case's to.
     */
    private static void judged(List<String> differences, Case c, IntUnaryOperator index, String name,
                               IntUnaryOperator shift, Supplier<Object> read) {
        boolean makesText = !name.startsWith("Utf8.check");
        String expected = c.accepted() != null ? (makesText ? shown(c.accepted()) : CHECKED)
                : c.refused().reason() + " at " + index.applyAsInt(c.refused().index());
        String answered;
        try {
            Object answer = read.get();
            answered = answer instanceof Refused r ? r.reason() + " at " + shift.applyAsInt(r.index())
                    : answer == CHECKED ? CHECKED : shown(answer);
        } catch (Utf8SyntaxException e) {
            answered = e.reason() + " at " + shift.applyAsInt(e.index());
        } catch (RuntimeException | StackOverflowError e) {
            answered = "raised " + e;
        }
        if (!answered.equals(expected)) {
            differences.add(name + " answered " + answered + ", expected " + expected);
        }
    }

    private static void valid(List<String> differences, Case c, String name, Supplier<Object> read) {
        same(differences, name, String.valueOf(c.accepted() != null), read);
    }

    private static String shown(Object value) {
        return value instanceof String s ? HubSuite.show(s) : String.valueOf(value);
    }
}
