package io.ltr8.unicode.units;

import java.nio.ByteBuffer;
import java.util.Objects;

/**
 * The quotation a caller's own message gives a text, bounded and escaped by the rule {@link #of(CharSequence)}
 * states, and the escapes alone, unbounded and unquoted ({@link #escape(CharSequence)}). A refusal of this library
 * holds nothing of its input, so a caller that shows the input, where it may, quotes it with this.
 *
 * <p>Each method has a whole form and a range form, {@code [from, to)}, which throws
 * {@code IndexOutOfBoundsException} where the range is not within the text. A {@code byte[]} or {@code ByteBuffer} is
 * read as UTF-8; a {@code ByteBuffer} by absolute index, its position and limit untouched, its whole form reading
 * {@code [position, limit)} and its range form taking absolute indices within its limit.
 */
public final class Quote {

    /** How many code points {@link #of} writes before it writes {@code ...} instead of the rest. */
    static final int BOUND = 40;

    private Quote() {
    }

    /**
     * {@code text} as a message quotes text that a parse refused or a caller passed, and so may be anything: in double
     * quotes, its first 40 code points and then {@code ...} where more follow, so that a megabyte refused is not a
     * megabyte message. A fixed set of code points is escaped, so that no control, separator or invisible character
     * reaches a log as written: U+0000 to U+001F, U+007F to U+009F, U+2028, U+2029, every surrogate (a lone one is
     * the only kind a quotation meets), the invisible characters of {@code INVISIBLE}, and {@code "} and
     * <code>&#92;</code>, so that the quotation reads back as one. An escape is <code>&#92;uXXXX</code>, four
     * uppercase hexadecimal digits, or <code>&#92;u{XXXXX}</code> for a code point beyond the Basic Multilingual
     * Plane. Every other character is written as it is. It is the rule the {@code ltr8-*} libraries are built to
     * quote by.
     *
     * <p>The set does not change with Unicode, and no runtime is asked: a text is quoted alike by every runtime and
     * every port. An invisible character Unicode assigns later outside the ranges it reserves for them is written as
     * itself. The quotation is a contract between the ports at one version, which the hub's conformance cases hold;
     * a minor release may change it.
     *
     * @throws NullPointerException if {@code text} is null
     */
    public static String of(CharSequence text) {
        return of(text, 0, text.length());
    }

    /**
     * {@code text[from, to)} quoted as {@link #of(CharSequence)} quotes a whole text.
     *
     * @throws IndexOutOfBoundsException if the range is not within the text
     * @throws NullPointerException      if {@code text} is null
     */
    public static String of(CharSequence text, int from, int to) {
        Objects.checkFromToIndex(from, to, Objects.requireNonNull(text, "text").length());
        StringBuilder out = new StringBuilder(Math.min(to - from, BOUND) + 5).append('"');
        int end = text instanceof String s ? write(out, s, from, to, BOUND) : write(out, text, from, to, BOUND);
        return quoted(out, end < to);
    }

    /**
     * {@code octets} read as UTF-8 and quoted as {@link #of(CharSequence)} quotes a text, each maximal subpart of an
     * ill-formed sequence read as the one U+FFFD Unicode §3.9 substitutes for it.
     *
     * @throws NullPointerException if {@code octets} is null
     */
    public static String of(byte[] octets) {
        return of(octets, 0, octets.length);
    }

    /**
     * {@code octets[from, to)} quoted as {@link #of(byte[])} quotes a whole array.
     *
     * @throws IndexOutOfBoundsException if the range is not within the array
     * @throws NullPointerException      if {@code octets} is null
     */
    public static String of(byte[] octets, int from, int to) {
        Objects.checkFromToIndex(from, to, Objects.requireNonNull(octets, "octets").length);
        StringBuilder out = new StringBuilder(Math.min(to - from, BOUND) + 5).append('"');
        return quoted(out, write(out, octets, from, to, BOUND) < to);
    }

    /**
     * The buffer's octets from its position to its limit, quoted as {@link #of(byte[])} quotes an array.
     *
     * @throws NullPointerException if {@code octets} is null
     */
    public static String of(ByteBuffer octets) {
        return of(octets, octets.position(), octets.limit());
    }

    /**
     * The buffer's octets at absolute indices {@code [from, to)}, quoted as {@link #of(byte[])} quotes an array.
     *
     * @throws IndexOutOfBoundsException if the range is not within the buffer's limit
     * @throws NullPointerException      if {@code octets} is null
     */
    public static String of(ByteBuffer octets, int from, int to) {
        Objects.checkFromToIndex(from, to, Objects.requireNonNull(octets, "octets").limit());
        if (octets.hasArray()) {
            return of(octets.array(), octets.arrayOffset() + from, octets.arrayOffset() + to);
        }
        StringBuilder out = new StringBuilder(Math.min(to - from, BOUND) + 5).append('"');
        return quoted(out, write(out, octets, from, to, BOUND) < to);
    }

    private static String quoted(StringBuilder out, boolean more) {
        return out.append(more ? "...\"" : "\"").toString();
    }

    /**
     * What {@link #of(CharSequence)} writes of {@code text} between its quotes, of the whole text: each code point
     * escaped or written as itself by the same frozen set, with no {@code "} about it, no bound and no {@code ...}. So
     * the quotation of a text of 40 code points or fewer is {@code "}, its escape and {@code "}.
     *
     * <p>The escape is at most six characters for each unit of the text, or octet of UTF-8, and has no bound of its
     * own: a caller bounds the text it escapes.
     *
     * @throws NullPointerException if {@code text} is null
     */
    public static String escape(CharSequence text) {
        return escape(text, 0, text.length());
    }

    /**
     * {@code text[from, to)} escaped as {@link #escape(CharSequence)} escapes a whole text.
     *
     * @throws IndexOutOfBoundsException if the range is not within the text
     * @throws NullPointerException      if {@code text} is null
     */
    public static String escape(CharSequence text, int from, int to) {
        Objects.checkFromToIndex(from, to, Objects.requireNonNull(text, "text").length());
        StringBuilder out = new StringBuilder(capacity(to - from));
        if (text instanceof String s) {
            write(out, s, from, to, Integer.MAX_VALUE);
        } else {
            write(out, text, from, to, Integer.MAX_VALUE);
        }
        return out.toString();
    }

    /**
     * {@code octets} read as UTF-8 and escaped as {@link #escape(CharSequence)} escapes a text, each maximal subpart of
     * an ill-formed sequence read as one U+FFFD, which is written as itself.
     *
     * @throws NullPointerException if {@code octets} is null
     */
    public static String escape(byte[] octets) {
        return escape(octets, 0, octets.length);
    }

    /**
     * {@code octets[from, to)} escaped as {@link #escape(byte[])} escapes a whole array.
     *
     * @throws IndexOutOfBoundsException if the range is not within the array
     * @throws NullPointerException      if {@code octets} is null
     */
    public static String escape(byte[] octets, int from, int to) {
        Objects.checkFromToIndex(from, to, Objects.requireNonNull(octets, "octets").length);
        StringBuilder out = new StringBuilder(capacity(to - from));
        write(out, octets, from, to, Integer.MAX_VALUE);
        return out.toString();
    }

    /**
     * The buffer's octets from its position to its limit, escaped as {@link #escape(byte[])} escapes an array.
     *
     * @throws NullPointerException if {@code octets} is null
     */
    public static String escape(ByteBuffer octets) {
        return escape(octets, octets.position(), octets.limit());
    }

    /**
     * The buffer's octets at absolute indices {@code [from, to)}, escaped as {@link #escape(byte[])} escapes an array.
     *
     * @throws IndexOutOfBoundsException if the range is not within the buffer's limit
     * @throws NullPointerException      if {@code octets} is null
     */
    public static String escape(ByteBuffer octets, int from, int to) {
        Objects.checkFromToIndex(from, to, Objects.requireNonNull(octets, "octets").limit());
        if (octets.hasArray()) {
            return escape(octets.array(), octets.arrayOffset() + from, octets.arrayOffset() + to);
        }
        StringBuilder out = new StringBuilder(capacity(to - from));
        write(out, octets, from, to, Integer.MAX_VALUE);
        return out.toString();
    }

    /** Room for a few escapes beyond the text's own length, each at most eight units more than it replaces. */
    private static int capacity(int units) {
        return Math.min(units, Integer.MAX_VALUE - 16) + 16;
    }

    // The quotation and the escape share these writes: each writes the first `bound` code points of its range, escaped
    // by append, and answers the index after the last it read, so that a quotation knows whether more follow. Only a
    // String's write appends each run written as itself in one call, which copies it whole: the JDK reads any other
    // CharSequence through charAt a second time, measured slower than appending each code point, and StringBuilder
    // appends no octets. The run is scanned by a loop of its own, which compiles faster than one that also escapes.

    private static int write(StringBuilder out, String text, int from, int to, int bound) {
        int i = from;
        int n = 0;
        while (n < bound && i < to) {
            int run = i;
            int c = 0;
            while (n < bound && i < to && !escaped(c = Sequences.codePointAt(text, i, to))) {
                i += Character.charCount(c);
                n++;
            }
            out.append(text, run, i);
            if (n < bound && i < to) {
                escape(out, c);
                i += Character.charCount(c);
                n++;
            }
        }
        return i;
    }

    private static int write(StringBuilder out, CharSequence text, int from, int to, int bound) {
        int i = from;
        for (int n = 0; n < bound && i < to; n++) {
            int c = Sequences.codePointOf(text, i, to);
            i += Character.charCount(c);
            append(out, c);
        }
        return i;
    }

    private static int write(StringBuilder out, byte[] octets, int from, int to, int bound) {
        int i = from;
        for (int n = 0; n < bound && i < to; n++) {
            int length = octets[i] >= 0 ? 1 : Sequences.length(octets, i, to);
            int c = length > 0 ? Sequences.codePoint(octets, i, length) : 0xFFFD;
            i += length > 0 ? length : Sequences.subpart(octets, i, to);
            append(out, c);
        }
        return i;
    }

    private static int write(StringBuilder out, ByteBuffer octets, int from, int to, int bound) {
        int i = from;
        for (int n = 0; n < bound && i < to; n++) {
            int length = octets.get(i) >= 0 ? 1 : Sequences.length(octets, i, to);
            int c = length > 0 ? Sequences.codePoint(octets, i, length) : 0xFFFD;
            i += length > 0 ? length : Sequences.subpart(octets, i, to);
            append(out, c);
        }
        return i;
    }

    private static void append(StringBuilder out, int codePoint) {
        if (escaped(codePoint)) {
            escape(out, codePoint);
        } else {
            out.appendCodePoint(codePoint);
        }
    }

    /**
     * Never asked of the runtime's General_Category or Default_Ignorable_Code_Point, which grow with each Unicode
     * version: a text would be quoted one way on one JDK and another on the next, and differently in each port.
     */
    private static boolean escaped(int codePoint) {
        if (codePoint < 0x7F) {
            return codePoint < 0x20 || codePoint == '"' || codePoint == '\\';
        }
        return codePoint <= 0x9F || codePoint == 0x2028 || codePoint == 0x2029
                || codePoint >= 0xD800 && codePoint <= 0xDFFF || isInvisible(codePoint);
    }

    /**
     * The invisible characters escaped, as pairs of first and last code point, in order, and frozen: every format
     * character (General_Category Cf) and every other default ignorable code point of Unicode 16.0 to 18.0, and the
     * ranges Unicode reserves for default ignorable code points it has yet to assign (U+2065, U+FFF0 to U+FFF8,
     * U+E0000 to U+E0FFF), where an invisible character it assigns later will be.
     */
    private static final int[] INVISIBLE = {
            0x00AD, 0x00AD, 0x034F, 0x034F, 0x0600, 0x0605, 0x061C, 0x061C, 0x06DD, 0x06DD, 0x070F, 0x070F,
            0x0890, 0x0891, 0x08E2, 0x08E2, 0x115F, 0x1160, 0x17B4, 0x17B5, 0x180B, 0x180F, 0x200B, 0x200F,
            0x202A, 0x202E, 0x2060, 0x206F, 0x3164, 0x3164, 0xFE00, 0xFE0F, 0xFEFF, 0xFEFF, 0xFFA0, 0xFFA0,
            0xFFF0, 0xFFFB, 0x110BD, 0x110BD, 0x110CD, 0x110CD, 0x13430, 0x1343F, 0x1BCA0, 0x1BCA3, 0x1D173, 0x1D17A,
            0xE0000, 0xE0FFF};

    private static boolean isInvisible(int codePoint) {
        if (codePoint < 0xAD) {
            return false;
        }
        for (int i = 0; i < INVISIBLE.length && INVISIBLE[i] <= codePoint; i += 2) {
            if (codePoint <= INVISIBLE[i + 1]) {
                return true;
            }
        }
        return false;
    }

    private static void escape(StringBuilder out, int codePoint) {
        int digits = Sequences.hexDigits(codePoint);
        out.append(digits == 4 ? "\\u" : "\\u{");
        for (int place = digits - 1; place >= 0; place--) {
            out.append(Sequences.hexDigit(codePoint, place));
        }
        if (digits > 4) {
            out.append('}');
        }
    }
}
