package io.ltr8.unicode.units;

import static io.ltr8.unicode.units.Utf8Test.octets;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CodePointsTest {

    static final String PAIR = "😀";

    @Test
    void aLengthCountsALoneSurrogateOneInEveryCharSequence() {
        String text = "aé" + PAIR + "\uD800b\uDC00";
        for (CharSequence each : forms(text)) {
            assertEquals(6, CodePoints.length(each));
            assertEquals(1, CodePoints.length(each, 2, 4));
            // The range cuts the pair: its high half alone.
            assertEquals(2, CodePoints.length(each, 1, 3));
            assertEquals(0, CodePoints.length(each, 3, 3));
        }
    }

    @Test
    void eachMaximalSubpartOfAnIllFormedSequenceCountsOne() {
        // A, a cut three-octet sequence (one subpart), U+1F600 (one code point), a lone continuation, B.
        byte[] octets = octets("41 E2 82 F0 9F 98 80 80 42");
        assertEquals(5, CodePoints.length(octets));
        assertEquals(1, CodePoints.length(octets, 1, 3));
        // U+1F600 cut by the range: its first three octets are one subpart.
        assertEquals(1, CodePoints.length(octets, 3, 6));
        for (ByteBuffer buffer : Utf8Test.buffers(octets)) {
            buffer.position(1).limit(8);
            assertEquals(3, CodePoints.length(buffer));
            assertEquals(1, CodePoints.length(buffer, 3, 7));
            assertEquals(1, buffer.position());
            assertEquals(8, buffer.limit());
        }
    }

    @ParameterizedTest
    @CsvSource({
            "E2 82 41, 2", "F0 9F 98, 1", "F0 9F 98 41, 2", "ED A0 80, 3", "C0 80, 2", "E0 80 80, 3", "F4 90 80 80, 4",
            "F8 80 80 80, 4", "C2 C2 80, 2", "E1 80 E1 80 80, 2"
    })
    void aSubpartEndsAtTheFirstOctetTheTableDoesNotAllow(String hex, int codePoints) {
        assertEquals(codePoints, CodePoints.length(octets(hex)), hex);
    }

    @Test
    void aCodePointPairsOnlyWithinTheRange() {
        String text = "a" + PAIR + "\uDC00";
        for (CharSequence each : forms(text)) {
            assertEquals(0x1F600, CodePoints.at(each, 1, 3));
            assertEquals(0xD83D, CodePoints.at(each, 1, 2));
            assertEquals(0xDE00, CodePoints.at(each, 2, 4));
            assertEquals(0xDC00, CodePoints.at(each, 3, 4));
            assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.at(each, 2, 2));
            assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.at(each, 0, 5));
        }
    }

    /** Each step over a whole text answers as the JDK's {@code Character} does, at every index it reads from. */
    @Test
    void aStepAnswersAsTheJdksCharacterDoesAtEveryIndex() {
        String text = "\uDC00a" + PAIR + "\u00E9\uD800" + PAIR + "\uDC00\uD800";
        for (CharSequence each : forms(text)) {
            for (int i = 0; i < text.length(); i++) {
                assertEquals(Character.codePointAt(text, i), CodePoints.at(each, i), "at " + i);
                assertEquals(Character.offsetByCodePoints(text, i, 1), CodePoints.next(each, i), "next " + i);
            }
            for (int i = 1; i <= text.length(); i++) {
                assertEquals(Character.codePointBefore(text, i), CodePoints.before(each, i), "before " + i);
                assertEquals(Character.offsetByCodePoints(text, i, -1), CodePoints.previous(each, i), "previous " + i);
            }
        }
    }

    @Test
    void anIndexBetweenAPairsHalvesReadsTheHalfItMeets() {
        for (CharSequence each : forms("a" + PAIR + "b")) {
            assertEquals(0xDE00, CodePoints.at(each, 2));
            assertEquals(3, CodePoints.next(each, 2));
            assertEquals(0xD83D, CodePoints.before(each, 2));
            assertEquals(1, CodePoints.previous(each, 2));
            assertEquals(0x1F600, CodePoints.at(each, 1));
            assertEquals(3, CodePoints.next(each, 1));
            assertEquals(0x1F600, CodePoints.before(each, 3));
            assertEquals(1, CodePoints.previous(each, 3));
        }
    }

    @Test
    void aStepsRangeIsOnTheSideItReadsTowardAndPairsOnlyWithinIt() {
        String text = PAIR + "a" + PAIR;
        for (CharSequence each : forms(text)) {
            assertEquals(0xD83D, CodePoints.at(each, 0, 1));
            assertEquals(1, CodePoints.next(each, 0, 1));
            assertEquals(0x1F600, CodePoints.at(each, 3, 5));
            assertEquals(5, CodePoints.next(each, 3, 5));
            assertEquals(0xDE00, CodePoints.before(each, 4, 5));
            assertEquals(4, CodePoints.previous(each, 4, 5));
            assertEquals(0x1F600, CodePoints.before(each, 3, 5));
            assertEquals(3, CodePoints.previous(each, 3, 5));
            assertEquals('a', CodePoints.before(each, 1, 3));
            assertEquals(2, CodePoints.previous(each, 1, 3));
        }
    }

    @Test
    void aStepRefusesAnIndexItCannotReadFrom() {
        for (CharSequence each : forms("ab")) {
            for (int index : new int[] {-1, 2, 3, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
                assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.at(each, index), "at " + index);
                assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.next(each, index), "next " + index);
            }
            for (int index : new int[] {0, -1, 3, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
                assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.before(each, index), "before " + index);
                assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.previous(each, index),
                        "previous " + index);
            }
            assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.at(each, 1, 1));
            assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.next(each, 0, 3));
            assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.before(each, 1, 1));
            assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.previous(each, -1, 1));
        }
        assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.at("", 0));
        assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.before("", 0));
        assertThrows(NullPointerException.class, () -> CodePoints.at(null, 0, 0));
        assertThrows(NullPointerException.class, () -> CodePoints.before(null, 0, 1));
    }

    @Test
    void aCodePointIsNamedByAtLeastFourUpperCaseHexadecimalDigits() {
        assertEquals("U+0000", CodePoints.name(0));
        assertEquals("U+0041", CodePoints.name('A'));
        assertEquals("U+00E9", CodePoints.name(0xE9));
        assertEquals("U+D800", CodePoints.name(0xD800));
        assertEquals("U+FFFF", CodePoints.name(0xFFFF));
        assertEquals("U+10000", CodePoints.name(0x10000));
        assertEquals("U+1F600", CodePoints.name(0x1F600));
        assertEquals("U+FFFFF", CodePoints.name(0xFFFFF));
        assertEquals("U+100000", CodePoints.name(0x100000));
        assertEquals("U+10FFFF", CodePoints.name(Character.MAX_CODE_POINT));
        for (int codePoint = 0; codePoint <= Character.MAX_CODE_POINT; codePoint++) {
            String expected = String.format("U+%04X", codePoint);
            if (!expected.equals(CodePoints.name(codePoint))) {
                assertEquals(expected, CodePoints.name(codePoint));
            }
        }
        for (int codePoint : new int[] {-1, 0x110000, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
            assertThrows(IllegalArgumentException.class, () -> CodePoints.name(codePoint));
        }
    }

    @Test
    void theBoundsReadNoCharacterWhereTheLengthInUnitsSettlesThem() {
        CharSequence unreadable = new Unreadable(10);
        assertTrue(CodePoints.isLongerThan(unreadable, 4));
        assertFalse(CodePoints.isLongerThan(unreadable, 10));
        assertTrue(CodePoints.isShorterThan(unreadable, 11));
        assertFalse(CodePoints.isShorterThan(unreadable, 5));
    }

    @Test
    void aLimitPastEitherEndAnswersWithoutOverflow() {
        for (CharSequence each : forms("a" + PAIR)) {
            assertTrue(CodePoints.isLongerThan(each, -1));
            assertFalse(CodePoints.isLongerThan(each, Long.MAX_VALUE));
            assertFalse(CodePoints.isShorterThan(each, Long.MIN_VALUE));
            assertTrue(CodePoints.isShorterThan(each, Long.MAX_VALUE));
        }
        byte[] octets = ("a" + PAIR).getBytes(StandardCharsets.UTF_8);
        ByteBuffer direct = ByteBuffer.allocateDirect(octets.length).put(octets).flip();
        for (long max : new long[] {-1, Long.MIN_VALUE}) {
            assertTrue(CodePoints.isLongerThan(octets, max), "more than " + max);
            assertTrue(CodePoints.isLongerThan(ByteBuffer.wrap(octets), max), "more than " + max);
            assertTrue(CodePoints.isLongerThan(direct, max), "more than " + max);
        }
        assertFalse(CodePoints.isLongerThan(octets, Long.MAX_VALUE));
        assertFalse(CodePoints.isLongerThan(direct, Long.MAX_VALUE));
        assertFalse(CodePoints.isShorterThan(octets, Long.MIN_VALUE));
        assertFalse(CodePoints.isShorterThan(direct, Long.MIN_VALUE));
        assertTrue(CodePoints.isShorterThan(octets, Long.MAX_VALUE));
        assertTrue(CodePoints.isShorterThan(direct, Long.MAX_VALUE));
    }

    @Test
    void anIndexOutsideTheTextIsRefusedWithAMessageNamingItsUnitAndWhereItMayFall() {
        byte[] octets = "ab\u00E9".getBytes(StandardCharsets.UTF_8);
        ByteBuffer direct = ByteBuffer.allocateDirect(octets.length).put(octets).flip();
        assertOutside("UTF-16 index 4 is not within [0, 3]", () -> CodePoints.index("abc", 4));
        assertOutside("UTF-16 index 0 is not within [1, 3]", () -> CodePoints.index(new StringBuilder("abc"), 1, 3, 0));
        assertOutside("octet index 5 is not within [0, 4]", () -> CodePoints.index(octets, 5));
        assertOutside("octet index -1 is not within [1, 3]", () -> CodePoints.index(direct, 1, 3, -1));
        assertOutside("code point index 4 is not within the text", () -> Utf16.index("abc", 4));
        assertOutside("code point index -1 is not within the text", () -> Utf16.index("abc", 1, 3, -1));
        assertOutside("code point index 4 is not within the text", () -> Utf8.index(octets, 4));
        assertOutside("code point index 3 is not within the text", () -> Utf8.index(direct, 1, 4, 3));
    }

    /** The exception is the JDK's own class, not a subclass, and its message is whole. */
    private static void assertOutside(String message, org.junit.jupiter.api.function.Executable read) {
        IndexOutOfBoundsException e = assertThrows(IndexOutOfBoundsException.class, read);
        assertEquals(IndexOutOfBoundsException.class, e.getClass());
        assertEquals(message, e.getMessage());
    }

    @Test
    void aRangeOutsideTheTextIsRefusedAtEntry() {
        assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.length("abc", 1, 4));
        assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.length(new byte[2], 0, 3));
        assertThrows(NullPointerException.class, () -> CodePoints.isShorterThan((CharSequence) null, 0, 0, 1));
        assertThrows(NullPointerException.class, () -> CodePoints.isLongerThan((byte[]) null, 0, 0, 1));
        assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.isLongerThan(new byte[2], 1, 3, 0));
    }

    @Test
    void aUtf16IndexCountsTheCodePointsBeforeIt() {
        // a, é, a pair, a lone high surrogate, b, and the end; between the pair's halves, the pair's code point.
        String text = "aé" + PAIR + "\uD800b";
        int[] codePoints = {0, 1, 2, 2, 3, 4, 5};
        for (CharSequence each : forms(text)) {
            for (int i = 0; i < codePoints.length; i++) {
                assertEquals(codePoints[i], CodePoints.index(each, i), "unit " + i);
            }
            assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.index(each, -1));
            assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.index(each, 7));
            assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.index(each, Integer.MIN_VALUE));
            assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.index(each, Integer.MAX_VALUE));
        }
        assertEquals(0, CodePoints.index("", 0));
    }

    @Test
    void aRangesUtf16IndexIsAbsoluteAndPairsOnlyWithinIt() {
        for (CharSequence each : forms("xy" + PAIR + "b")) {
            assertEquals(0, CodePoints.index(each, 2, 5, 2));
            assertEquals(0, CodePoints.index(each, 2, 5, 3));
            assertEquals(1, CodePoints.index(each, 2, 5, 4));
            assertEquals(2, CodePoints.index(each, 2, 5, 5));
            // A range that cuts the pair leaves each half a code point of its own.
            assertEquals(1, CodePoints.index(each, 2, 3, 3));
            assertEquals(0, CodePoints.index(each, 3, 5, 3));
            assertEquals(1, CodePoints.index(each, 3, 5, 4));
            assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.index(each, 2, 5, 1));
            assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.index(each, 2, 5, 6));
            assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.index(each, 2, 6, 2));
        }
    }

    @Test
    void anOctetIndexCountsEachMaximalSubpartOneAndAnswersItsInsideWithItsStart() {
        // A, a cut three-octet sequence (one subpart), U+1F600, a lone continuation, B, and the end.
        byte[] octets = octets("41 E2 82 F0 9F 98 80 80 42");
        int[] codePoints = {0, 1, 1, 2, 2, 2, 2, 3, 4, 5};
        for (int i = 0; i < codePoints.length; i++) {
            assertEquals(codePoints[i], CodePoints.index(octets, i), "octet " + i);
        }
        assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.index(octets, -1));
        assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.index(octets, 10));
        // The range cuts U+1F600: its first three octets are one subpart, judged against the range's end.
        assertEquals(1, CodePoints.index(octets, 3, 6, 6));
        assertEquals(0, CodePoints.index(octets, 3, 6, 5));
        // The range starts after its first octet: each continuation is a subpart of its own.
        assertEquals(2, CodePoints.index(octets, 4, 9, 6));
        assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.index(octets, 4, 9, 3));
        for (ByteBuffer buffer : Utf8Test.buffers(octets)) {
            buffer.position(1).limit(8);
            assertEquals(0, CodePoints.index(buffer, 1));
            assertEquals(0, CodePoints.index(buffer, 2));
            assertEquals(1, CodePoints.index(buffer, 3));
            assertEquals(1, CodePoints.index(buffer, 5));
            assertEquals(2, CodePoints.index(buffer, 7));
            assertEquals(3, CodePoints.index(buffer, 8));
            assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.index(buffer, 0));
            assertThrows(IndexOutOfBoundsException.class, () -> CodePoints.index(buffer, 9));
            assertEquals(1, buffer.position());
            assertEquals(8, buffer.limit());
        }
        assertThrows(NullPointerException.class, () -> CodePoints.index((byte[]) null, 0));
    }

    /**
     * Octets that begin with a fault: index 0 and each index inside that first character answer 0, whole and over a
     * range starting on it. {@code C0 AF} and {@code ED A0 80} are a subpart an octet, so octet 1 begins the second.
     */
    @ParameterizedTest
    @CsvSource({"80, 1", "C0 AF, 1", "ED A0 80, 1", "F0 9F 98, 3", "E2 82 41, 2"})
    void anOctetIndexInTheFirstCharacterIsZeroWhereItIsAFault(String hex, int first) {
        byte[] octets = octets(hex);
        byte[] framed = octets("61 62 " + hex + " 63");
        for (int i = 0; i < first; i++) {
            assertEquals(0, CodePoints.index(octets, i), hex + " at " + i);
            assertEquals(0, CodePoints.index(framed, 2, framed.length - 1, 2 + i), hex + " ranged at " + i);
            for (ByteBuffer buffer : Utf8Test.buffers(framed)) {
                buffer.position(2).limit(framed.length - 1);
                assertEquals(0, CodePoints.index(buffer, 2 + i), hex + " in a buffer at " + i);
            }
        }
        assertEquals(1, CodePoints.index(octets, first), hex + " at " + first);
        assertEquals(0, Utf8.index(octets, 0));
        assertEquals(first, Utf8.index(octets, 1));
        assertEquals(2, Utf8.index(framed, 2, framed.length - 1, 0));
    }

    @Test
    void aUtf16IndexInTheFirstCharacterIsZeroWhereItIsALoneSurrogate() {
        for (String text : List.of("\uDC00ab", "\uD800ab")) {
            for (CharSequence each : forms(text)) {
                assertEquals(0, CodePoints.index(each, 0));
                assertEquals(1, CodePoints.index(each, 1));
                assertEquals(0, Utf16.index(each, 0));
                assertEquals(1, Utf16.index(each, 1));
            }
            for (CharSequence each : forms("xy" + text)) {
                assertEquals(0, CodePoints.index(each, 2, 5, 2));
                assertEquals(1, CodePoints.index(each, 2, 5, 3));
                assertEquals(2, Utf16.index(each, 2, 5, 0));
            }
        }
        // A range starting on a pair's low half: the half is a code point of its own, at 0.
        for (CharSequence each : forms("x" + PAIR + "a")) {
            assertEquals(0, CodePoints.index(each, 2, 4, 2));
            assertEquals(1, CodePoints.index(each, 2, 4, 3));
        }
    }

    static List<CharSequence> forms(String text) {
        return List.of(text, new StringBuilder(text), CharBuffer.wrap(text));
    }

    /** A text whose length is known and whose characters may not be read. */
    record Unreadable(int length) implements CharSequence {

        @Override
        public char charAt(int index) {
            throw new AssertionError("read " + index);
        }

        @Override
        public CharSequence subSequence(int start, int end) {
            throw new AssertionError();
        }

        @Override
        public String toString() {
            throw new AssertionError();
        }
    }
}
