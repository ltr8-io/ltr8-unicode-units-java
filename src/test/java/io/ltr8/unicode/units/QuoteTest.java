package io.ltr8.unicode.units;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** {@link Quote#of}, the rule the {@code ltr8} libraries are built to quote refused text by, and {@link Quote#escape}. */
class QuoteTest {

    private static final String PAIR = "\uD83D\uDE00";

    /**
     * One character of each escaped category -- Cc (U+0007, U+0085), Cf (U+200B, U+E0001), Zl, Zp, and Cs (a lone
     * high and a lone low surrogate), the Hangul fillers, which are Lo and default ignorable -- then U+00E9.
     */
    private static final String MIXED = "\u0007\u0085\u200B\uDB40\uDC01\u2028\u2029\uD800\u115F\u3164\uFFA0"
            + "\uDC00\u00E9";

    private static final String QUOTED = "\"\\u0007\\u0085\\u200B\\u{E0001}\\u2028\\u2029\\uD800\\u115F\\u3164\\uFFA0"
            + "\\uDC00\u00E9\"";

    private static final String LONG = "\u0007" + "a".repeat(1 << 20);

    @Test
    void eachControlFormatSeparatorAndSurrogateIsEscaped() {
        String quoted = Quote.of(MIXED);
        assertEquals(QUOTED, quoted);
        assertEquals(QUOTED, Quote.of(new StringBuilder(MIXED)));
        assertEquals(QUOTED, Quote.of(CharBuffer.wrap(MIXED)));
    }

    @Test
    void aLongTextIsQuotedToItsBound() {
        String quoted = Quote.of(LONG);
        assertEquals("\"\\u0007" + "a".repeat(Quote.BOUND - 1) + "...\"", quoted);
    }

    @Test
    void theBoundCountsCodePointsAndCutsNoPair() {
        assertEquals("\"" + "a".repeat(40) + "\"", Quote.of("a".repeat(40)));
        assertEquals("\"" + "a".repeat(39) + "\uD83D\uDE00...\"", Quote.of("a".repeat(39) + "\uD83D\uDE00b"));
        assertEquals("\"\\u0022\\u005C'\"", Quote.of("\"\\'"));
    }

    @Test
    void aRangeIsQuotedAsTheTextItHolds() {
        assertEquals("\"bc\"", Quote.of("abcd", 1, 3));
        assertEquals("\"\"", Quote.of("abcd", 2, 2));
        // A pair the range cuts is a lone surrogate within it, and escaped as one.
        assertEquals("\"\\uD83D\"", Quote.of("a\uD83D\uDE00", 1, 2));
        assertEquals("\"" + "b".repeat(40) + "...\"", Quote.of("a" + "b".repeat(41) + "c", 1, 42));
        assertThrows(IndexOutOfBoundsException.class, () -> Quote.of("abc", 2, 4));
        assertThrows(NullPointerException.class, () -> Quote.of((CharSequence) null, 0, 0));
    }

    /** The escaped set, frozen: every code point it holds, and none beside, whatever the runtime's Unicode. */
    @Test
    void theEscapedSetIsFrozen() {
        int[] ranges = {0x0000, 0x001F, '"', '"', '\\', '\\', 0x007F, 0x009F, 0x00AD, 0x00AD, 0x034F, 0x034F,
                0x0600, 0x0605, 0x061C, 0x061C, 0x06DD, 0x06DD, 0x070F, 0x070F, 0x0890, 0x0891, 0x08E2, 0x08E2,
                0x115F, 0x1160, 0x17B4, 0x17B5, 0x180B, 0x180F, 0x200B, 0x200F, 0x2028, 0x202E, 0x2060, 0x206F,
                0x3164, 0x3164, 0xD800, 0xDFFF, 0xFE00, 0xFE0F, 0xFEFF, 0xFEFF, 0xFFA0, 0xFFA0, 0xFFF0, 0xFFFB,
                0x110BD, 0x110BD, 0x110CD, 0x110CD, 0x13430, 0x1343F, 0x1BCA0, 0x1BCA3, 0x1D173, 0x1D17A,
                0xE0000, 0xE0FFF};
        List<String> wrong = new ArrayList<>();
        for (int c = 0; c <= Character.MAX_CODE_POINT; c++) {
            boolean expected = false;
            for (int i = 0; i < ranges.length; i += 2) {
                expected |= c >= ranges[i] && c <= ranges[i + 1];
            }
            if (expected != Quote.of(Character.toString(c)).startsWith("\"\\u")) {
                wrong.add(String.format("U+%04X", c));
            }
        }
        assertTrue(wrong.isEmpty(), () -> "quoted otherwise than the frozen set: " + String.join(", ", wrong));
    }

    /** A character Unicode makes default ignorable but no format character is as invisible, and escaped. */
    @Test
    void theOtherInvisibleCharactersAreEscaped() {
        assertEquals("\"\\u3164\\uFFA0\\u115F\\u034F\\uFE0F\\u180B\\u17B4\"",
                Quote.of("\u3164\uFFA0\u115F\u034F\uFE0F\u180B\u17B4"));
    }

    /** Where Unicode reserves room for invisible format characters it has not yet assigned, they are escaped now. */
    @Test
    void theReservedRangesAreEscapedBeforeTheyAreAssigned() {
        assertEquals("\"\\u2065\\uFFF0\\u{E0FFF}\\u{E0100}\"", Quote.of("\u2065\uFFF0\uDB43\uDFFF\uDB40\uDD00"));
    }

    @Test
    void octetsAreQuotedAsTheTextTheyEncodeEachBrokenSequenceOneReplacement() {
        // The lone surrogates are replaced first: getBytes would write '?' for each.
        String encodable = MIXED.replace('\uD800', '\uFFFD').replace('\uDC00', '\uFFFD');
        assertEquals(Quote.of(encodable), Quote.of(encodable.getBytes(StandardCharsets.UTF_8)));
        assertEquals("\"ab\uFFFDc\"", Quote.of(new byte[] {'a', 'b', (byte) 0xFF, 'c'}));
        assertEquals("\"\uFFFD\uFFFD\uFFFD!\"", Quote.of(new byte[] {(byte) 0xED, (byte) 0xA0, (byte) 0x80, '!'}));
        assertEquals("\"\uFFFDA\"", Quote.of(new byte[] {(byte) 0xE2, (byte) 0x82, 'A'}));
        byte[] grins = "\uD83D\uDE00".repeat(41).getBytes(StandardCharsets.UTF_8);
        assertEquals("\"" + "\uD83D\uDE00".repeat(40) + "...\"", Quote.of(grins));
        assertEquals("\"bc\"", Quote.of("abcd".getBytes(StandardCharsets.US_ASCII), 1, 3));
        assertThrows(IndexOutOfBoundsException.class, () -> Quote.of(new byte[2], 1, 3));
        assertThrows(NullPointerException.class, () -> Quote.of((byte[]) null));
    }

    @Test
    void aBufferIsQuotedByAbsoluteIndexWithItsPositionAndLimitUntouched() {
        byte[] grins = ("x" + "\uD83D\uDE00".repeat(45)).getBytes(StandardCharsets.UTF_8);
        String expected = "\"" + "\uD83D\uDE00".repeat(40) + "...\"";
        ByteBuffer heap = ByteBuffer.allocate(grins.length + 2).position(2).slice().put(grins).flip();
        ByteBuffer direct = ByteBuffer.allocateDirect(grins.length).put(grins).flip();
        for (ByteBuffer buffer : new ByteBuffer[] {heap, direct, direct.asReadOnlyBuffer()}) {
            buffer.position(1);
            assertEquals(expected, Quote.of(buffer));
            assertEquals("\"x\"", Quote.of(buffer, 0, 1));
            assertEquals("\"\uD83D\uDE00\"", Quote.of(buffer, 1, 5));
            assertEquals(1, buffer.position());
            assertEquals(grins.length, buffer.limit());
        }
    }

    /** The quotation and the escape share their writes, so a text the bound does not cut is quoted as its escape. */
    @Test
    void aQuotationOfFortyCodePointsOrFewerIsItsEscapeInQuotes() {
        List<String> texts = List.of("", "a", MIXED, "\"\\'", "a".repeat(40), "a".repeat(39) + PAIR,
                "\uD83D", "\u2065\uFFF0\uDB43\uDFFF\uDB40\uDD00");
        for (String text : texts) {
            String quoted = "\"" + Quote.escape(text) + "\"";
            assertEquals(Quote.of(text), quoted, text);
            assertEquals(Quote.of(new StringBuilder(text)), "\"" + Quote.escape(CharBuffer.wrap(text)) + "\"", text);
            if (Utf16.loneSurrogateIndex(text) < 0) {
                byte[] octets = text.getBytes(StandardCharsets.UTF_8);
                assertEquals(Quote.of(octets), "\"" + Quote.escape(octets) + "\"", text);
                assertEquals(Quote.of(ByteBuffer.wrap(octets)), "\"" + Quote.escape(direct(octets)) + "\"", text);
            }
        }
        // Every code point, alone: the frozen set escaped alike by both.
        for (int c = 0; c <= Character.MAX_CODE_POINT; c++) {
            String text = Character.toString(c);
            if (!Quote.of(text).equals("\"" + Quote.escape(text) + "\"")) {
                assertEquals(Quote.of(text), "\"" + Quote.escape(text) + "\"", String.format("U+%04X", c));
            }
        }
    }

    @Test
    void anEscapeHasNoBoundAndNoQuotes() {
        assertEquals("\\u0007" + "a".repeat(1 << 20), Quote.escape(LONG));
        assertEquals("\\u0007" + "a".repeat(1 << 20), Quote.escape(new StringBuilder(LONG)));
        assertEquals(QUOTED.substring(1, QUOTED.length() - 1), Quote.escape(MIXED));
        assertEquals("", Quote.escape(""));
        assertEquals("bc", Quote.escape("abcd", 1, 3));
        assertEquals("\\uD83D", Quote.escape("a" + PAIR, 1, 2));
        assertThrows(IndexOutOfBoundsException.class, () -> Quote.escape("abc", 2, 4));
        assertThrows(NullPointerException.class, () -> Quote.escape((CharSequence) null));
    }

    @Test
    void octetsAreEscapedAsTheTextTheyEncodeEachBrokenSequenceOneReplacement() {
        byte[] grins = PAIR.repeat(41).getBytes(StandardCharsets.UTF_8);
        assertEquals(PAIR.repeat(41), Quote.escape(grins));
        assertEquals("ab\uFFFDc", Quote.escape(new byte[] {'a', 'b', (byte) 0xFF, 'c'}));
        assertEquals("\uFFFD\uFFFD\uFFFD!", Quote.escape(new byte[] {(byte) 0xED, (byte) 0xA0, (byte) 0x80, '!'}));
        assertEquals("\uFFFDA\\u0009", Quote.escape(new byte[] {(byte) 0xE2, (byte) 0x82, 'A', '\t'}));
        assertEquals("bc", Quote.escape("abcd".getBytes(StandardCharsets.US_ASCII), 1, 3));
        assertThrows(IndexOutOfBoundsException.class, () -> Quote.escape(new byte[2], 1, 3));
        assertThrows(NullPointerException.class, () -> Quote.escape((byte[]) null));
    }

    @Test
    void aBufferIsEscapedByAbsoluteIndexWithItsPositionAndLimitUntouched() {
        byte[] grins = ("x" + PAIR.repeat(45)).getBytes(StandardCharsets.UTF_8);
        ByteBuffer heap = ByteBuffer.allocate(grins.length + 2).position(2).slice().put(grins).flip();
        ByteBuffer direct = direct(grins);
        for (ByteBuffer buffer : new ByteBuffer[] {heap, direct, direct.asReadOnlyBuffer()}) {
            buffer.position(1);
            assertEquals(PAIR.repeat(45), Quote.escape(buffer));
            assertEquals("x", Quote.escape(buffer, 0, 1));
            assertEquals(PAIR, Quote.escape(buffer, 1, 5));
            assertEquals("\uFFFD", Quote.escape(buffer, 1, 4));
            assertEquals(1, buffer.position());
            assertEquals(grins.length, buffer.limit());
        }
    }

    private static ByteBuffer direct(byte[] octets) {
        return ByteBuffer.allocateDirect(octets.length).put(octets).flip();
    }
}
