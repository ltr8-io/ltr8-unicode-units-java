package io.ltr8.unicode.units;

import io.ltr8.unicode.units.Utf8SyntaxException.Reason;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Every public method of {@link CodePoints}, {@link Quote}, {@link Utf16} and {@link Utf8} that takes something, one
 * method of a nested class of this one for each, of the same name and parameters: the one place the reader calls the
 * library. Each call goes through the handle of the method whose signature names it, looked up by that signature, and
 * the name counted is that of the method the handle calls, as reflection gives it, with the host of what it reads, by
 * its class, and, for {@code Utf8.read}, the site, by the refusal it is handed: the library's throwing one, or the
 * reader's {@link HubVectorsTest#TOLD}. A call swapped for a sibling, or asked of another host or site, counts another
 * name, so a case's count of each name parts from what its shape asks, and the suite's from its figure at the pin.
 *
 * <p>A test may plant one entry point wrong ({@link #plant}), by the name it is asked under: its value, by one more, a
 * character more or a verdict turned over; its refusal, by an index one more, or an index refused as a subclass of
 * the exception; the length of a maximal subpart one more; the handle of another method of the same type called in
 * its place; its range read from 0, or to the end of what it is given, or, of a {@link HubVectorsTest.Recording}, one
 * character past each end as well; a read through the caller's refusal that throws, or one through the throwing
 * refusal that calls the reader's; the reader's functions handed a copy of the octets; and a buffer's position or
 * limit moved. The reader must see each.
 */
final class Entries {

    /** The signatures of every public method of the four classes that takes something. */
    static final List<String> NAMES = List.of(
            "CodePoints.length(CharSequence)", "CodePoints.length(CharSequence, int, int)", "CodePoints.length(byte[])",
            "CodePoints.length(byte[], int, int)", "CodePoints.length(ByteBuffer)",
            "CodePoints.length(ByteBuffer, int, int)", "CodePoints.isLongerThan(CharSequence, long)",
            "CodePoints.isLongerThan(CharSequence, int, int, long)", "CodePoints.isLongerThan(byte[], long)",
            "CodePoints.isLongerThan(byte[], int, int, long)", "CodePoints.isLongerThan(ByteBuffer, long)",
            "CodePoints.isLongerThan(ByteBuffer, int, int, long)", "CodePoints.isShorterThan(CharSequence, long)",
            "CodePoints.isShorterThan(CharSequence, int, int, long)", "CodePoints.isShorterThan(byte[], long)",
            "CodePoints.isShorterThan(byte[], int, int, long)", "CodePoints.isShorterThan(ByteBuffer, long)",
            "CodePoints.isShorterThan(ByteBuffer, int, int, long)", "CodePoints.at(CharSequence, int)",
            "CodePoints.at(CharSequence, int, int)", "CodePoints.before(CharSequence, int)",
            "CodePoints.before(CharSequence, int, int)", "CodePoints.next(CharSequence, int)",
            "CodePoints.next(CharSequence, int, int)", "CodePoints.previous(CharSequence, int)",
            "CodePoints.previous(CharSequence, int, int)", "CodePoints.name(int)",
            "CodePoints.index(CharSequence, int)", "CodePoints.index(CharSequence, int, int, int)",
            "CodePoints.index(byte[], int)", "CodePoints.index(byte[], int, int, int)",
            "CodePoints.index(ByteBuffer, int)", "CodePoints.index(ByteBuffer, int, int, int)",
            "Quote.of(CharSequence)", "Quote.of(CharSequence, int, int)", "Quote.of(byte[])",
            "Quote.of(byte[], int, int)", "Quote.of(ByteBuffer)", "Quote.of(ByteBuffer, int, int)",
            "Quote.escape(CharSequence)", "Quote.escape(CharSequence, int, int)", "Quote.escape(byte[])",
            "Quote.escape(byte[], int, int)", "Quote.escape(ByteBuffer)", "Quote.escape(ByteBuffer, int, int)",
            "Utf16.length(byte[])", "Utf16.length(byte[], int, int)", "Utf16.length(ByteBuffer)",
            "Utf16.length(ByteBuffer, int, int)", "Utf16.index(CharSequence, int)",
            "Utf16.index(CharSequence, int, int, int)", "Utf16.loneSurrogateIndex(CharSequence)",
            "Utf16.loneSurrogateIndex(CharSequence, int, int)", "Utf8.length(CharSequence)",
            "Utf8.length(CharSequence, int, int)", "Utf8.isLongerThan(CharSequence, long)",
            "Utf8.isLongerThan(CharSequence, int, int, long)", "Utf8.isShorterThan(CharSequence, long)",
            "Utf8.isShorterThan(CharSequence, int, int, long)", "Utf8.index(byte[], int)",
            "Utf8.index(byte[], int, int, int)", "Utf8.index(ByteBuffer, int)", "Utf8.index(ByteBuffer, int, int, int)",
            "Utf8.isValid(byte[])", "Utf8.isValid(byte[], int, int)", "Utf8.isValid(ByteBuffer)",
            "Utf8.isValid(ByteBuffer, int, int)", "Utf8.check(byte[])", "Utf8.check(byte[], int, int)",
            "Utf8.check(ByteBuffer)", "Utf8.check(ByteBuffer, int, int)", "Utf8.decode(byte[])",
            "Utf8.decode(byte[], int, int)", "Utf8.decode(ByteBuffer)", "Utf8.decode(ByteBuffer, int, int)",
            "Utf8.read(byte[], Utf8Value, Utf8Refusal)", "Utf8.read(byte[], int, int, Utf8Value, Utf8Refusal)",
            "Utf8.read(ByteBuffer, Utf8Value, Utf8Refusal)", "Utf8.read(ByteBuffer, int, int, Utf8Value, Utf8Refusal)");

    /** What a plant makes wrong. */
    enum Kind {
        VALUE, REFUSAL, SUBPART, SWAP, FROM_ZERO, TO_END, PEEK, THROWN, TOLD, HANDED, MOVED
    }

    /** Which entry point a test plants wrong, by the name it is asked under, and what of it. */
    record Plant(String name, Kind kind) {
    }

    /** What a planted text adds. */
    static final String WRONG = "A";

    private static volatile Plant plant;
    private static final ThreadLocal<Map<String, Integer>> CASE = new ThreadLocal<>();
    private static final Map<String, Integer> COUNTED = new TreeMap<>();

    private static final List<Class<?>> CLASSES = List.of(CodePoints.class, Quote.class, Utf16.class, Utf8.class);

    /** The handle of each public method of the four classes that takes something, by its signature. */
    private static final Map<String, MethodHandle> HANDLES = new TreeMap<>();

    /** The signature of the method each handle calls, by reflection of the handle itself. */
    private static final Map<MethodHandle, String> MADE = new IdentityHashMap<>();

    /**
     * The places, among a ranged method's arguments, of the start and of the end of its range, -1 where it takes none:
     * a step's range is only on the side it reads toward.
     */
    private static final Map<String, int[]> RANGED = new TreeMap<>();

    static {
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        for (Class<?> type : CLASSES) {
            for (Method m : methods(type)) {
                try {
                    MethodHandle handle = lookup.unreflect(m);
                    HANDLES.put(signature(m), handle);
                    MADE.put(handle, signature(MethodHandles.reflectAs(Method.class, handle)));
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
                Class<?>[] types = m.getParameterTypes();
                if (types.length >= 3 && types[0] != int.class && types[1] == int.class && types[2] == int.class) {
                    RANGED.put(signature(m), switch (m.getName()) {
                        case "at", "next" -> new int[] {-1, 2};
                        case "before", "previous" -> new int[] {1, -1};
                        default -> new int[] {1, 2};
                    });
                }
            }
        }
    }

    private Entries() {
    }

    /** Plants {@code plant}, or none where it is null, for the entry points asked from now on. */
    static void plant(Plant plant) {
        Entries.plant = plant;
    }

    /** Begins a case, whose entry points asked are counted until {@link #end}. */
    static void begin() {
        CASE.set(new TreeMap<>());
    }

    /** Ends the case {@link #begin} began, answering how often each entry point was asked in it. */
    static Map<String, Integer> end() {
        Map<String, Integer> asked = CASE.get();
        CASE.remove();
        return asked == null ? Map.of() : asked;
    }

    /** How often each entry point was asked since {@link #reset}, by the name counted. */
    static synchronized Map<String, Integer> counted() {
        return Map.copyOf(COUNTED);
    }

    static synchronized void reset() {
        COUNTED.clear();
    }

    private static synchronized void told(String name) {
        COUNTED.merge(name, 1, Integer::sum);
        Map<String, Integer> asked = CASE.get();
        if (asked != null) {
            asked.merge(name, 1, Integer::sum);
        }
    }

    /** The public methods {@code type} declares itself, static, that take something. */
    static List<Method> methods(Class<?> type) {
        return Stream.of(type.getMethods()).filter(m -> m.getDeclaringClass() == type
                && Modifier.isStatic(m.getModifiers()) && m.getParameterCount() > 0 && !m.isBridge()
                && !m.isSynthetic()).toList();
    }

    /** The signature of {@code m}: its class's, its name, and the simple names of its parameters' types. */
    static String signature(Method m) {
        return m.getDeclaringClass().getSimpleName() + "." + m.getName() + Arrays.stream(m.getParameterTypes())
                .map(Class::getSimpleName).collect(Collectors.joining(", ", "(", ")"));
    }

    /** The signatures of the handles found by reflection, which {@link #NAMES} must be. */
    static Set<String> reflected() {
        return Set.copyOf(HANDLES.keySet());
    }

    /** The signature of the method each handle calls, by the name it is looked up under. */
    static Map<String, String> handled() {
        Map<String, String> handled = new TreeMap<>();
        HANDLES.forEach((name, handle) -> handled.put(name, signature(MethodHandles.reflectAs(Method.class, handle))));
        return handled;
    }

    /** The entry points that read a range, which a plant may read from 0 or to the end. */
    static Map<String, int[]> ranged() {
        return Map.copyOf(RANGED);
    }

    /** The signatures of {@code counted}, names counted with their host and their site. */
    static Set<String> bases(Set<String> counted) {
        Set<String> bases = new TreeSet<>();
        // A signature ends in its parameters, and no host or site holds a parenthesis.
        counted.forEach(name -> bases.add(name.substring(0, name.lastIndexOf(')') + 1)));
        return bases;
    }

    /**
     * Another method of the same type as the one of {@code name}, its parameters and its answer, whose handle a planted
     * swap calls in its place: the first such in the order of signatures, or the method itself where it has none.
     */
    static String sibling(String name) {
        MethodHandle of = HANDLES.get(name);
        return HANDLES.entrySet().stream().filter(e -> !e.getKey().equals(name) && e.getValue().type().equals(of.type()))
                .map(Map.Entry::getKey).findFirst().orElse(name);
    }

    /**
     * What a method reads, by the class of what it is given: a text's, or a buffer's kind, which its own state tells
     * and not the caller; null of a code point.
     */
    static String host(Object first) {
        return switch (first) {
            case HubVectorsTest.Recording r -> "Recording";
            case String s -> "String";
            case StringBuilder s -> "StringBuilder";
            case CharBuffer b -> "CharBuffer";
            case byte[] a -> "byte[]";
            case ByteBuffer b -> b.isDirect() ? "direct" : b.isReadOnly() ? "read-only"
                    : b.arrayOffset() > 0 ? "sliced" : "heap";
            case Integer i -> null;
            default -> "unknown " + first.getClass().getName();
        };
    }

    /** The site of a read through a refusal: the library's throwing one, or the reader's; null of any other method. */
    private static String site(String name, Object[] args) {
        if (!name.startsWith("Utf8.read(")) {
            return null;
        }
        Object refusal = args[args.length - 1];
        return refusal == Utf8Refusal.throwing() ? "throwing" : refusal == HubVectorsTest.TOLD ? "told"
                : "unregistered";
    }

    /** The name counted of a method's signature, its host and its site. */
    static String named(String signature, String host, String site) {
        return signature + (host == null ? "" : "[" + host + "]") + (site == null ? "" : "@" + site);
    }

    /**
     * The method of the signature {@code name}, called with {@code args} through its handle, or what is planted in its
     * place. Answers what it answers, and throws what it throws.
     */
    @SuppressWarnings("unchecked")
    private static <T> T call(String name, Object... args) {
        String host = host(args[0]);
        String site = site(name, args);
        Plant p = plant;
        Kind kind = p != null && p.name().equals(named(name, host, site)) ? p.kind() : null;
        MethodHandle handle = HANDLES.get(kind == Kind.SWAP ? sibling(name) : name);
        if (handle == null) {
            throw new IllegalStateException("fault of the reader: no method " + name);
        }
        Object[] all = args.clone();
        int[] range = RANGED.get(name);
        if (range != null && kind != null) {
            switch (kind) {
                case FROM_ZERO -> {
                    if (range[0] >= 0) {
                        all[range[0]] = 0;
                    }
                }
                case TO_END -> {
                    if (range[1] >= 0) {
                        all[range[1]] = end(args[0]);
                    }
                }
                case PEEK -> {
                    // A read that looks one past each end of its range, which only a recording's judgement sees.
                    if (args[0] instanceof HubVectorsTest.Recording r) {
                        if (range[0] >= 0 && (int) args[range[0]] > 0) {
                            r.charAt((int) args[range[0]] - 1);
                        }
                        if (range[1] >= 0 && (int) args[range[1]] < r.length()) {
                            r.charAt((int) args[range[1]]);
                        }
                    }
                }
                default -> {
                }
            }
        }
        if (site != null && kind != null) {
            int last = all.length - 1;
            switch (kind) {
                case THROWN -> all[last] = site.equals("told") ? Utf8Refusal.throwing() : all[last];
                case TOLD -> all[last] = site.equals("throwing") ? HubVectorsTest.TOLD : all[last];
                case HANDED -> {
                    all[last - 1] = handed((Utf8Value<Object, Object>) all[last - 1]);
                    if (site.equals("told")) {
                        all[last] = handed((Utf8Refusal<Object, Object>) all[last]);
                    }
                }
                default -> {
                }
            }
        }
        // The name counted is that of the method the handle calls, as reflection gives it, and not the name asked: a
        // handle taken under another name counts that other name.
        told(named(MADE.get(handle), host, site));
        Object answer;
        try {
            answer = handle.invokeWithArguments(all);
        } catch (RuntimeException e) {
            throw kind == Kind.REFUSAL ? wrong(e) : kind == Kind.SUBPART ? longer(e) : e;
        } catch (Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        } finally {
            if (kind == Kind.MOVED && args[0] instanceof ByteBuffer b) {
                moved(b);
            }
        }
        if (kind == Kind.VALUE) {
            answer = wrong(name, answer);
        } else if (kind == Kind.REFUSAL && answer instanceof HubVectorsTest.Refused r) {
            answer = new HubVectorsTest.Refused(r.octets(), r.from(), r.to(), r.reason(), r.index() + 1, r.length());
        } else if (kind == Kind.SUBPART && answer instanceof HubVectorsTest.Refused r) {
            answer = new HubVectorsTest.Refused(r.octets(), r.from(), r.to(), r.reason(), r.index(), r.length() + 1);
        }
        return (T) answer;
    }

    /** The end of what a ranged method is given: a text's length, an array's, or a buffer's limit. */
    private static int end(Object first) {
        return switch (first) {
            case CharSequence s -> s.length();
            case byte[] a -> a.length;
            case ByteBuffer b -> b.limit();
            default -> throw new IllegalStateException("no range of " + first);
        };
    }

    /** A value made wrong in one part: a count one more, a verdict turned over, a text a character more. */
    private static Object wrong(String name, Object answer) {
        return switch (answer) {
            case null -> throw new Utf8SyntaxException(Reason.INVALID_START, 0, 1, "planted on " + name);
            case Integer i -> i + 1;
            case Long l -> l + 1;
            case Boolean b -> !b;
            case String s -> s + WRONG;
            case HubVectorsTest.Decoded d -> new HubVectorsTest.Decoded(d.octets(), d.from(), d.to(), d.text() + WRONG);
            default -> answer;
        };
    }

    /** A refusal other than {@code e} in one part: an index one more, or the exception's class a subclass of its own. */
    private static RuntimeException wrong(RuntimeException e) {
        if (e instanceof Utf8SyntaxException s) {
            return new Utf8SyntaxException(s.reason(), s.index() + 1, s.length(), s.getMessage());
        }
        if (e.getClass() == IndexOutOfBoundsException.class) {
            return new StringIndexOutOfBoundsException(e.getMessage());
        }
        if (e.getClass() == IllegalArgumentException.class) {
            return new NumberFormatException(e.getMessage());
        }
        return e;
    }

    /** A refusal of UTF-8 whose maximal subpart is one octet longer. */
    private static RuntimeException longer(RuntimeException e) {
        return e instanceof Utf8SyntaxException s
                ? new Utf8SyntaxException(s.reason(), s.index(), s.length() + 1, s.getMessage()) : e;
    }

    /** A buffer's position moved on by one, or, where it is at its limit, its limit. */
    private static void moved(ByteBuffer b) {
        if (b.position() < b.limit()) {
            b.position(b.position() + 1);
        } else if (b.limit() < b.capacity()) {
            b.limit(b.limit() + 1);
        } else {
            b.position(b.position() - 1);
        }
    }

    /** What a copy of octets is: another array of them, or another buffer over them. */
    private static Object copy(Object octets) {
        return octets instanceof byte[] a ? a.clone() : ((ByteBuffer) octets).duplicate();
    }

    private static Utf8Value<Object, Object> handed(Utf8Value<Object, Object> value) {
        return (octets, from, to) -> value.value(copy(octets), from, to);
    }

    private static Utf8Refusal<Object, Object> handed(Utf8Refusal<Object, Object> refusal) {
        return (octets, from, to, reason, index, length) -> refusal.refuse(copy(octets), from, to, reason, index,
                length);
    }

    // ---- The entry points, one for each public method of the four classes ----

    /** The entry points of {@link CodePoints}, each of its public methods' parameters. */
    static final class OfCodePoints {

        private OfCodePoints() {
        }

        static int length(CharSequence text) {
            return call("CodePoints.length(CharSequence)", text);
        }

        static int length(CharSequence text, int from, int to) {
            return call("CodePoints.length(CharSequence, int, int)", text, from, to);
        }

        static int length(byte[] octets) {
            return call("CodePoints.length(byte[])", octets);
        }

        static int length(byte[] octets, int from, int to) {
            return call("CodePoints.length(byte[], int, int)", octets, from, to);
        }

        static int length(ByteBuffer octets) {
            return call("CodePoints.length(ByteBuffer)", octets);
        }

        static int length(ByteBuffer octets, int from, int to) {
            return call("CodePoints.length(ByteBuffer, int, int)", octets, from, to);
        }

        static boolean isLongerThan(CharSequence text, long max) {
            return call("CodePoints.isLongerThan(CharSequence, long)", text, max);
        }

        static boolean isLongerThan(CharSequence text, int from, int to, long max) {
            return call("CodePoints.isLongerThan(CharSequence, int, int, long)", text, from, to, max);
        }

        static boolean isLongerThan(byte[] octets, long max) {
            return call("CodePoints.isLongerThan(byte[], long)", octets, max);
        }

        static boolean isLongerThan(byte[] octets, int from, int to, long max) {
            return call("CodePoints.isLongerThan(byte[], int, int, long)", octets, from, to, max);
        }

        static boolean isLongerThan(ByteBuffer octets, long max) {
            return call("CodePoints.isLongerThan(ByteBuffer, long)", octets, max);
        }

        static boolean isLongerThan(ByteBuffer octets, int from, int to, long max) {
            return call("CodePoints.isLongerThan(ByteBuffer, int, int, long)", octets, from, to, max);
        }

        static boolean isShorterThan(CharSequence text, long min) {
            return call("CodePoints.isShorterThan(CharSequence, long)", text, min);
        }

        static boolean isShorterThan(CharSequence text, int from, int to, long min) {
            return call("CodePoints.isShorterThan(CharSequence, int, int, long)", text, from, to, min);
        }

        static boolean isShorterThan(byte[] octets, long min) {
            return call("CodePoints.isShorterThan(byte[], long)", octets, min);
        }

        static boolean isShorterThan(byte[] octets, int from, int to, long min) {
            return call("CodePoints.isShorterThan(byte[], int, int, long)", octets, from, to, min);
        }

        static boolean isShorterThan(ByteBuffer octets, long min) {
            return call("CodePoints.isShorterThan(ByteBuffer, long)", octets, min);
        }

        static boolean isShorterThan(ByteBuffer octets, int from, int to, long min) {
            return call("CodePoints.isShorterThan(ByteBuffer, int, int, long)", octets, from, to, min);
        }

        static int at(CharSequence text, int index) {
            return call("CodePoints.at(CharSequence, int)", text, index);
        }

        static int at(CharSequence text, int index, int to) {
            return call("CodePoints.at(CharSequence, int, int)", text, index, to);
        }

        static int before(CharSequence text, int from) {
            return call("CodePoints.before(CharSequence, int)", text, from);
        }

        static int before(CharSequence text, int from, int index) {
            return call("CodePoints.before(CharSequence, int, int)", text, from, index);
        }

        static int next(CharSequence text, int index) {
            return call("CodePoints.next(CharSequence, int)", text, index);
        }

        static int next(CharSequence text, int index, int to) {
            return call("CodePoints.next(CharSequence, int, int)", text, index, to);
        }

        static int previous(CharSequence text, int from) {
            return call("CodePoints.previous(CharSequence, int)", text, from);
        }

        static int previous(CharSequence text, int from, int index) {
            return call("CodePoints.previous(CharSequence, int, int)", text, from, index);
        }

        static String name(int codePoint) {
            return call("CodePoints.name(int)", codePoint);
        }

        static int index(CharSequence text, int index) {
            return call("CodePoints.index(CharSequence, int)", text, index);
        }

        static int index(CharSequence text, int from, int to, int index) {
            return call("CodePoints.index(CharSequence, int, int, int)", text, from, to, index);
        }

        static int index(byte[] octets, int index) {
            return call("CodePoints.index(byte[], int)", octets, index);
        }

        static int index(byte[] octets, int from, int to, int index) {
            return call("CodePoints.index(byte[], int, int, int)", octets, from, to, index);
        }

        static int index(ByteBuffer octets, int index) {
            return call("CodePoints.index(ByteBuffer, int)", octets, index);
        }

        static int index(ByteBuffer octets, int from, int to, int index) {
            return call("CodePoints.index(ByteBuffer, int, int, int)", octets, from, to, index);
        }
    }

    /** The entry points of {@link Quote}, each of its public methods' parameters. */
    static final class OfQuote {

        private OfQuote() {
        }

        static String of(CharSequence text) {
            return call("Quote.of(CharSequence)", text);
        }

        static String of(CharSequence text, int from, int to) {
            return call("Quote.of(CharSequence, int, int)", text, from, to);
        }

        static String of(byte[] octets) {
            return call("Quote.of(byte[])", octets);
        }

        static String of(byte[] octets, int from, int to) {
            return call("Quote.of(byte[], int, int)", octets, from, to);
        }

        static String of(ByteBuffer octets) {
            return call("Quote.of(ByteBuffer)", octets);
        }

        static String of(ByteBuffer octets, int from, int to) {
            return call("Quote.of(ByteBuffer, int, int)", octets, from, to);
        }

        static String escape(CharSequence text) {
            return call("Quote.escape(CharSequence)", text);
        }

        static String escape(CharSequence text, int from, int to) {
            return call("Quote.escape(CharSequence, int, int)", text, from, to);
        }

        static String escape(byte[] octets) {
            return call("Quote.escape(byte[])", octets);
        }

        static String escape(byte[] octets, int from, int to) {
            return call("Quote.escape(byte[], int, int)", octets, from, to);
        }

        static String escape(ByteBuffer octets) {
            return call("Quote.escape(ByteBuffer)", octets);
        }

        static String escape(ByteBuffer octets, int from, int to) {
            return call("Quote.escape(ByteBuffer, int, int)", octets, from, to);
        }
    }

    /** The entry points of {@link Utf16}, each of its public methods' parameters. */
    static final class OfUtf16 {

        private OfUtf16() {
        }

        static int length(byte[] octets) {
            return call("Utf16.length(byte[])", octets);
        }

        static int length(byte[] octets, int from, int to) {
            return call("Utf16.length(byte[], int, int)", octets, from, to);
        }

        static int length(ByteBuffer octets) {
            return call("Utf16.length(ByteBuffer)", octets);
        }

        static int length(ByteBuffer octets, int from, int to) {
            return call("Utf16.length(ByteBuffer, int, int)", octets, from, to);
        }

        static int index(CharSequence text, int index) {
            return call("Utf16.index(CharSequence, int)", text, index);
        }

        static int index(CharSequence text, int from, int to, int index) {
            return call("Utf16.index(CharSequence, int, int, int)", text, from, to, index);
        }

        static int loneSurrogateIndex(CharSequence text) {
            return call("Utf16.loneSurrogateIndex(CharSequence)", text);
        }

        static int loneSurrogateIndex(CharSequence text, int from, int to) {
            return call("Utf16.loneSurrogateIndex(CharSequence, int, int)", text, from, to);
        }
    }

    /** The entry points of {@link Utf8}, each of its public methods' parameters. */
    static final class OfUtf8 {

        private OfUtf8() {
        }

        static long length(CharSequence text) {
            return call("Utf8.length(CharSequence)", text);
        }

        static long length(CharSequence text, int from, int to) {
            return call("Utf8.length(CharSequence, int, int)", text, from, to);
        }

        static boolean isLongerThan(CharSequence text, long max) {
            return call("Utf8.isLongerThan(CharSequence, long)", text, max);
        }

        static boolean isLongerThan(CharSequence text, int from, int to, long max) {
            return call("Utf8.isLongerThan(CharSequence, int, int, long)", text, from, to, max);
        }

        static boolean isShorterThan(CharSequence text, long min) {
            return call("Utf8.isShorterThan(CharSequence, long)", text, min);
        }

        static boolean isShorterThan(CharSequence text, int from, int to, long min) {
            return call("Utf8.isShorterThan(CharSequence, int, int, long)", text, from, to, min);
        }

        static int index(byte[] octets, int index) {
            return call("Utf8.index(byte[], int)", octets, index);
        }

        static int index(byte[] octets, int from, int to, int index) {
            return call("Utf8.index(byte[], int, int, int)", octets, from, to, index);
        }

        static int index(ByteBuffer octets, int index) {
            return call("Utf8.index(ByteBuffer, int)", octets, index);
        }

        static int index(ByteBuffer octets, int from, int to, int index) {
            return call("Utf8.index(ByteBuffer, int, int, int)", octets, from, to, index);
        }

        static boolean isValid(byte[] octets) {
            return call("Utf8.isValid(byte[])", octets);
        }

        static boolean isValid(byte[] octets, int from, int to) {
            return call("Utf8.isValid(byte[], int, int)", octets, from, to);
        }

        static boolean isValid(ByteBuffer octets) {
            return call("Utf8.isValid(ByteBuffer)", octets);
        }

        static boolean isValid(ByteBuffer octets, int from, int to) {
            return call("Utf8.isValid(ByteBuffer, int, int)", octets, from, to);
        }

        static void check(byte[] octets) {
            call("Utf8.check(byte[])", octets);
        }

        static void check(byte[] octets, int from, int to) {
            call("Utf8.check(byte[], int, int)", octets, from, to);
        }

        static void check(ByteBuffer octets) {
            call("Utf8.check(ByteBuffer)", octets);
        }

        static void check(ByteBuffer octets, int from, int to) {
            call("Utf8.check(ByteBuffer, int, int)", octets, from, to);
        }

        static String decode(byte[] octets) {
            return call("Utf8.decode(byte[])", octets);
        }

        static String decode(byte[] octets, int from, int to) {
            return call("Utf8.decode(byte[], int, int)", octets, from, to);
        }

        static String decode(ByteBuffer octets) {
            return call("Utf8.decode(ByteBuffer)", octets);
        }

        static String decode(ByteBuffer octets, int from, int to) {
            return call("Utf8.decode(ByteBuffer, int, int)", octets, from, to);
        }

        static <T> T read(byte[] octets, Utf8Value<byte[], T> value, Utf8Refusal<byte[], T> refusal) {
            return call("Utf8.read(byte[], Utf8Value, Utf8Refusal)", octets, value, refusal);
        }

        static <T> T read(byte[] octets, int from, int to, Utf8Value<byte[], T> value, Utf8Refusal<byte[], T> refusal) {
            return call("Utf8.read(byte[], int, int, Utf8Value, Utf8Refusal)", octets, from, to, value, refusal);
        }

        static <T> T read(ByteBuffer octets, Utf8Value<ByteBuffer, T> value, Utf8Refusal<ByteBuffer, T> refusal) {
            return call("Utf8.read(ByteBuffer, Utf8Value, Utf8Refusal)", octets, value, refusal);
        }

        static <T> T read(ByteBuffer octets, int from, int to, Utf8Value<ByteBuffer, T> value,
                          Utf8Refusal<ByteBuffer, T> refusal) {
            return call("Utf8.read(ByteBuffer, int, int, Utf8Value, Utf8Refusal)", octets, from, to, value, refusal);
        }
    }

}
