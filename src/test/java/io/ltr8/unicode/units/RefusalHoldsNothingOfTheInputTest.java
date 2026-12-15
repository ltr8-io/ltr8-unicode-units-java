package io.ltr8.unicode.units;

import static io.ltr8.unicode.units.Utf8Test.octets;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.ltr8.unicode.units.Utf8SyntaxException.Reason;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

/**
 * A refusal holds nothing of the input, and is safe to log: its message states the reason, the index and a length or
 * count, and it has no cause and nothing suppressed, by every path that refuses, octets that are not UTF-8 and an
 * index or a code point outside what is given.
 */
class RefusalHoldsNothingOfTheInputTest {

    /**
     * Characters no message holds, of which every input refused is made: two letters no message's words use, a
     * character of each length of UTF-8 sequence, a line separator, and the U+FFFD a substituting decoder writes.
     */
    private static final String UNSAID = "QZé中😀 �";

    private static final byte[] AROUND = {'Q', 'Z'};

    /** The sequences refused, each the refusal of a reason and each form of it the table tells apart. */
    private static final List<String> REFUSED = List.of("80", "BF", "C0 AF", "C1 BF", "F5 80 80 80", "F8 88 80 80 80",
            "FF", "C2 51", "E2 82 5A", "F0 9F 98 51", "E2 C0 80", "E0 80 AF", "ED A0 80", "F0 80 80 80",
            "F4 90 80 80", "C2", "E2 82", "F0 9F 98");

    @Test
    void noRefusalOfOctetsHoldsAnOctetACharacterOrACause() {
        Set<Reason> reasons = EnumSet.noneOf(Reason.class);
        int refusals = 0;
        for (String hex : REFUSED) {
            byte[] sequence = octets(hex);
            boolean truncated = Utf8.read(concat(AROUND, sequence), (o, from, to) -> false,
                    (o, from, to, reason, index, length) -> reason == Reason.TRUNCATED);
            byte[] refused = truncated ? concat(AROUND, sequence) : concat(AROUND, sequence, AROUND);
            for (Function<byte[], Executable> path : paths()) {
                Utf8SyntaxException e = assertThrows(Utf8SyntaxException.class, path.apply(refused), hex);
                assertHoldsNothing(e, refused);
                reasons.add(e.reason());
                refusals++;
            }
        }
        assertEquals(EnumSet.allOf(Reason.class), reasons);
        assertEquals(324, refusals);
    }

    /**
     * Every public method of every class, given an index and a limit below 0 and then past any end, and a text and
     * octets of the unsaid characters, the octets not UTF-8: whatever it refuses, it refuses holding nothing of them.
     */
    @Test
    void noRefusalOfAnIndexOrACodePointHoldsTheInput() throws ReflectiveOperationException {
        String text = UNSAID.repeat(2);
        byte[] refused = concat(text.getBytes(StandardCharsets.UTF_8), octets("ED A0 80"));
        int refusals = 0;
        for (Class<?> type : List.of(CodePoints.class, Utf8.class, Utf16.class, Quote.class, Utf8Refusal.class)) {
            for (Method method : type.getDeclaredMethods()) {
                if (!Modifier.isPublic(method.getModifiers()) || !Modifier.isStatic(method.getModifiers())) {
                    continue;
                }
                for (int value : new int[] {-1, Integer.MAX_VALUE}) {
                    for (boolean heap : new boolean[] {true, false}) {
                        Object[] arguments = arguments(method, value, heap, text, refused);
                        try {
                            method.invoke(null, arguments);
                        } catch (InvocationTargetException thrown) {
                            assertFalse(thrown.getCause() instanceof NullPointerException, method::toString);
                            assertHoldsNothing(thrown.getCause(), refused);
                            refusals++;
                        }
                    }
                }
            }
        }
        assertEquals(224, refusals);
    }

    /**
     * Holds the refusal to nothing of {@code input}: no character of it, no escape, and no octet past ASCII as a
     * number, in hexadecimal or in decimal. Every number a message states is far below 0x80 or is a limit of
     * {@code int}, so no index is mistaken for an octet.
     */
    private static void assertHoldsNothing(Throwable refusal, byte[] input) {
        String message = refusal.getMessage();
        assertNull(refusal.getCause(), message);
        assertEquals(0, refusal.getSuppressed().length, message);
        for (int i = 0; i < message.length(); i++) {
            assertTrue(UNSAID.indexOf(message.charAt(i)) < 0, message);
        }
        assertFalse(message.toLowerCase(Locale.ROOT).contains("0x"), message);
        assertFalse(message.contains("\\"), message);
        for (byte b : input) {
            int octet = b & 0xFF;
            if (octet >= 0x80) {
                Pattern number = Pattern.compile("(?i)\\b(" + Integer.toHexString(octet) + "|" + octet + ")\\b");
                assertFalse(number.matcher(message).find(), () -> number + " in " + message);
            }
        }
    }

    /** A refusal of octets by every path: decoded, checked and read, whole and ranged, an array and each buffer. */
    private static List<Function<byte[], Executable>> paths() {
        List<Function<byte[], Executable>> paths = new ArrayList<>();
        paths.add(o -> () -> Utf8.decode(o));
        paths.add(o -> () -> Utf8.check(o));
        paths.add(o -> () -> Utf8.read(o, (s, from, to) -> null, Utf8Refusal.throwing()));
        paths.add(o -> () -> Utf8.decode(framed(o), 1, o.length + 1));
        paths.add(o -> () -> Utf8.check(framed(o), 1, o.length + 1));
        paths.add(o -> () -> Utf8.read(framed(o), 1, o.length + 1, (s, from, to) -> null, Utf8Refusal.throwing()));
        for (Function<byte[], ByteBuffer> buffer : List.<Function<byte[], ByteBuffer>>of(ByteBuffer::wrap,
                RefusalHoldsNothingOfTheInputTest::direct)) {
            paths.add(o -> () -> Utf8.decode(buffer.apply(o)));
            paths.add(o -> () -> Utf8.check(buffer.apply(o)));
            paths.add(o -> () -> Utf8.read(buffer.apply(o), (s, from, to) -> null, Utf8Refusal.throwing()));
            paths.add(o -> () -> Utf8.decode(buffer.apply(framed(o)), 1, o.length + 1));
            paths.add(o -> () -> Utf8.check(buffer.apply(framed(o)), 1, o.length + 1));
            paths.add(o -> () -> Utf8.read(buffer.apply(framed(o)), 1, o.length + 1, (s, from, to) -> null,
                    Utf8Refusal.throwing()));
        }
        return paths;
    }

    private static Object[] arguments(Method method, int value, boolean heap, String text, byte[] refused) {
        Class<?>[] types = method.getParameterTypes();
        Object[] arguments = new Object[types.length];
        for (int i = 0; i < types.length; i++) {
            Class<?> type = types[i];
            arguments[i] = type == int.class ? (Object) value
                    : type == long.class ? (Object) (long) value
                    : type == CharSequence.class ? (heap ? text : new StringBuilder(text))
                    : type == byte[].class ? refused
                    : type == ByteBuffer.class ? (heap ? ByteBuffer.wrap(refused) : direct(refused))
                    : type == Utf8Value.class ? (Utf8Value<Object, Object>) (o, from, to) -> null
                    : type == Utf8Refusal.class ? Utf8Refusal.throwing()
                    : type == Reason.class ? Reason.INVALID_START
                    : fail(method);
        }
        return arguments;
    }

    private static Object fail(Method method) {
        throw new AssertionError("no argument for " + method);
    }

    private static byte[] framed(byte[] octets) {
        return concat(new byte[] {'Z'}, octets, new byte[] {'Q'});
    }

    private static ByteBuffer direct(byte[] octets) {
        return ByteBuffer.allocateDirect(octets.length).put(octets).flip();
    }

    private static byte[] concat(byte[]... parts) {
        int length = 0;
        for (byte[] part : parts) {
            length += part.length;
        }
        byte[] all = new byte[length];
        int at = 0;
        for (byte[] part : parts) {
            System.arraycopy(part, 0, all, at, part.length);
            at += part.length;
        }
        return all;
    }
}
