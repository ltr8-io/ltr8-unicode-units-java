package io.ltr8.unicode.units;

import java.nio.ByteBuffer;
import java.util.Objects;

/**
 * Code points: how many a text holds, or UTF-8 octets decode to, whether that is more or fewer than a bound, the
 * one at or before a UTF-16 index and the index a step by one reaches, the code-point index of a UTF-16 or octet
 * index, and a code point's name.
 *
 * <p>Each method that reads a text has a whole form and a range form, which throws
 * {@code IndexOutOfBoundsException} where the range is not within the text: {@code [from, to)}, or for a step, the
 * side it reads toward, {@code [index, to)} for {@link #at} and {@link #next} and {@code [from, index)} for
 * {@link #before} and {@link #previous}, its index absolute. A {@code byte[]} or {@code ByteBuffer} is read as UTF-8;
 * a {@code ByteBuffer} by absolute index, its position and limit untouched, its whole form reading
 * {@code [position, limit)} and its range form taking absolute indices within its limit.
 *
 * <p>Nothing here refuses ill-formed text: over UTF-16 a lone surrogate counts as the one code point it is; over UTF-8
 * each maximal subpart of an ill-formed sequence counts as the one U+FFFD Unicode §3.9 substitutes for it.
 * {@link Utf8} is the judge of whether octets are UTF-8.
 */
public final class CodePoints {

    private CodePoints() {
    }

    // Each scan over a CharSequence has a String copy, for the reason Sequences gives.

    /**
     * The code points in {@code text}, a lone surrogate counting one.
     *
     * @throws NullPointerException if {@code text} is null
     */
    public static int length(CharSequence text) {
        return length(text, 0, text.length());
    }

    /**
     * The code points in {@code text[from, to)}, a lone surrogate counting one, as does the half of a pair it cuts.
     *
     * @throws IndexOutOfBoundsException if the range is not within the text
     * @throws NullPointerException      if {@code text} is null
     */
    public static int length(CharSequence text, int from, int to) {
        Objects.checkFromToIndex(from, to, Objects.requireNonNull(text, "text").length());
        return text instanceof String s ? s.codePointCount(from, to) : (to - from) - pairs(text, from, to);
    }

    private static int pairs(CharSequence text, int from, int to) {
        int pairs = 0;
        for (int i = from; i < to - 1; i++) {
            if (Character.isHighSurrogate(text.charAt(i)) && Character.isLowSurrogate(text.charAt(i + 1))) {
                pairs++;
                i++;
            }
        }
        return pairs;
    }

    /**
     * The code points {@code octets} decode to, each maximal subpart of an ill-formed sequence counting one.
     *
     * @throws NullPointerException if {@code octets} is null
     */
    public static int length(byte[] octets) {
        return length(octets, 0, octets.length);
    }

    /**
     * The code points {@code octets[from, to)} decode to, each maximal subpart of an ill-formed sequence counting one.
     *
     * @throws IndexOutOfBoundsException if the range is not within the array
     * @throws NullPointerException      if {@code octets} is null
     */
    public static int length(byte[] octets, int from, int to) {
        Objects.checkFromToIndex(from, to, Objects.requireNonNull(octets, "octets").length);
        return Sequences.decoded(octets, from, to, 1);
    }

    /**
     * The code points the buffer's octets from its position to its limit decode to, each maximal subpart of an
     * ill-formed sequence counting one.
     *
     * @throws NullPointerException if {@code octets} is null
     */
    public static int length(ByteBuffer octets) {
        return length(octets, octets.position(), octets.limit());
    }

    /**
     * The code points the buffer's octets at absolute indices {@code [from, to)} decode to, each maximal subpart of
     * an ill-formed sequence counting one.
     *
     * @throws IndexOutOfBoundsException if the range is not within the buffer's limit
     * @throws NullPointerException      if {@code octets} is null
     */
    public static int length(ByteBuffer octets, int from, int to) {
        Objects.checkFromToIndex(from, to, Objects.requireNonNull(octets, "octets").limit());
        return octets.hasArray()
                ? Sequences.decoded(octets.array(), octets.arrayOffset() + from, octets.arrayOffset() + to, 1)
                : Sequences.decoded(octets, from, to, 1);
    }

    // A text of n units holds n code points less one per pair, so between ceil(n / 2) and n, and the length in units
    // alone settles a bound outside that. Otherwise a String is counted whole: String.codePointCount reads a Latin-1
    // String not at all, and any other faster than a scan of one unit at a time, which measured three times its cost
    // over a text it read to the end. Any other CharSequence is scanned: each pair read narrows the question, and the
    // scan ends once the pairs the units left could hold can no longer change the answer.

    /**
     * Whether {@code text} holds more than {@code max} code points, as {@link #length(CharSequence)} counts them.
     *
     * @throws NullPointerException if {@code text} is null
     */
    public static boolean isLongerThan(CharSequence text, long max) {
        return isLongerThan(text, 0, text.length(), max);
    }

    /**
     * Whether {@code text[from, to)} holds more than {@code max} code points, as
     * {@link #length(CharSequence, int, int)} counts them. It reads no character where the length in units settles
     * it; otherwise it counts a {@code String} with {@link String#codePointCount}, and reads any other text only until
     * the characters left can change nothing.
     *
     * @throws IndexOutOfBoundsException if the range is not within the text
     * @throws NullPointerException      if {@code text} is null
     */
    public static boolean isLongerThan(CharSequence text, int from, int to, long max) {
        Objects.checkFromToIndex(from, to, Objects.requireNonNull(text, "text").length());
        if (max < 0) {
            return true;
        }
        // Longer unless at least this many pairs are found.
        long pairs = (to - from) - max;
        return text instanceof String s
                ? pairs > 0 && (pairs > (to - from) / 2 || s.codePointCount(from, to) > max)
                : pairsShort(text, from, to, pairs) > 0;
    }

    /**
     * Whether {@code text} holds fewer than {@code min} code points, as {@link #length(CharSequence)} counts them.
     *
     * @throws NullPointerException if {@code text} is null
     */
    public static boolean isShorterThan(CharSequence text, long min) {
        return isShorterThan(text, 0, text.length(), min);
    }

    /**
     * Whether {@code text[from, to)} holds fewer than {@code min} code points, as
     * {@link #length(CharSequence, int, int)} counts them. It reads no character where the length in units settles
     * it; otherwise it counts a {@code String} with {@link String#codePointCount}, and reads any other text only until
     * the characters left can change nothing.
     *
     * @throws IndexOutOfBoundsException if the range is not within the text
     * @throws NullPointerException      if {@code text} is null
     */
    public static boolean isShorterThan(CharSequence text, int from, int to, long min) {
        Objects.checkFromToIndex(from, to, Objects.requireNonNull(text, "text").length());
        if (min <= 0) {
            return false;
        }
        // Shorter once this many pairs are found.
        long pairs = (to - from) - min + 1;
        return text instanceof String s
                ? pairs <= 0 || pairs <= (to - from) / 2 && s.codePointCount(from, to) < min
                : pairsShort(text, from, to, pairs) <= 0;
    }

    /**
     * {@code wanted} less the pairs found in {@code text[from, to)}, reading only while the outcome, whether that is
     * above zero, is open: while some are still wanted and the units left could hold them.
     */
    private static long pairsShort(CharSequence text, int from, int to, long wanted) {
        for (int i = from; wanted > 0 && wanted <= (to - i) / 2; i++) {
            if (Character.isHighSurrogate(text.charAt(i)) && Character.isLowSurrogate(text.charAt(i + 1))) {
                wanted--;
                i++;
            }
        }
        return wanted;
    }

    // Over UTF-8, n octets decode to n code points less what each sequence saves, three for four octets at most, so
    // between ceil(n / 4) and n: each sequence read narrows the question, as a pair does over UTF-16.

    /**
     * Whether {@code octets} decode to more than {@code max} code points, as {@link #length(byte[])} counts them.
     *
     * @throws NullPointerException if {@code octets} is null
     */
    public static boolean isLongerThan(byte[] octets, long max) {
        return isLongerThan(octets, 0, octets.length, max);
    }

    /**
     * Whether {@code octets[from, to)} decode to more than {@code max} code points, as
     * {@link #length(byte[], int, int)} counts them. It reads only until the octets left can change nothing, and none
     * where their number settles it.
     *
     * @throws IndexOutOfBoundsException if the range is not within the array
     * @throws NullPointerException      if {@code octets} is null
     */
    public static boolean isLongerThan(byte[] octets, int from, int to, long max) {
        Objects.checkFromToIndex(from, to, Objects.requireNonNull(octets, "octets").length);
        return max < 0 || savedShort(octets, from, to, (to - from) - max) > 0;
    }

    /**
     * Whether the buffer's octets from its position to its limit decode to more than {@code max} code points.
     *
     * @throws NullPointerException if {@code octets} is null
     */
    public static boolean isLongerThan(ByteBuffer octets, long max) {
        return isLongerThan(octets, octets.position(), octets.limit(), max);
    }

    /**
     * Whether the buffer's octets at absolute indices {@code [from, to)} decode to more than {@code max} code points,
     * reading as {@link #isLongerThan(byte[], int, int, long)} does.
     *
     * @throws IndexOutOfBoundsException if the range is not within the buffer's limit
     * @throws NullPointerException      if {@code octets} is null
     */
    public static boolean isLongerThan(ByteBuffer octets, int from, int to, long max) {
        Objects.checkFromToIndex(from, to, Objects.requireNonNull(octets, "octets").limit());
        return max < 0 || savedShort(octets, from, to, (to - from) - max) > 0;
    }

    /**
     * Whether {@code octets} decode to fewer than {@code min} code points, as {@link #length(byte[])} counts them.
     *
     * @throws NullPointerException if {@code octets} is null
     */
    public static boolean isShorterThan(byte[] octets, long min) {
        return isShorterThan(octets, 0, octets.length, min);
    }

    /**
     * Whether {@code octets[from, to)} decode to fewer than {@code min} code points, as
     * {@link #length(byte[], int, int)} counts them. It reads only until the octets left can change nothing, and none
     * where their number settles it.
     *
     * @throws IndexOutOfBoundsException if the range is not within the array
     * @throws NullPointerException      if {@code octets} is null
     */
    public static boolean isShorterThan(byte[] octets, int from, int to, long min) {
        Objects.checkFromToIndex(from, to, Objects.requireNonNull(octets, "octets").length);
        return min > 0 && savedShort(octets, from, to, (to - from) - min + 1) <= 0;
    }

    /**
     * Whether the buffer's octets from its position to its limit decode to fewer than {@code min} code points.
     *
     * @throws NullPointerException if {@code octets} is null
     */
    public static boolean isShorterThan(ByteBuffer octets, long min) {
        return isShorterThan(octets, octets.position(), octets.limit(), min);
    }

    /**
     * Whether the buffer's octets at absolute indices {@code [from, to)} decode to fewer than {@code min} code points,
     * reading as {@link #isShorterThan(byte[], int, int, long)} does.
     *
     * @throws IndexOutOfBoundsException if the range is not within the buffer's limit
     * @throws NullPointerException      if {@code octets} is null
     */
    public static boolean isShorterThan(ByteBuffer octets, int from, int to, long min) {
        Objects.checkFromToIndex(from, to, Objects.requireNonNull(octets, "octets").limit());
        return min > 0 && savedShort(octets, from, to, (to - from) - min + 1) <= 0;
    }

    /**
     * {@code wanted} less the octets the sequences of {@code octets[from, to)} save over one each, reading only while
     * the outcome, whether that is above zero, is open: while some are still wanted and the octets left could save
     * them, three in every four at most. ASCII saves nothing, so a run of it is skipped, but not past {@code last}, the
     * last index from which what is wanted could still be saved.
     */
    private static long savedShort(byte[] octets, int from, int to, long wanted) {
        for (int i = from; wanted > 0; ) {
            long last = to - (4 * wanted + 2) / 3;
            if (i > last || (i = Sequences.ascii(octets, i, (int) last + 1)) > last) {
                break;
            }
            int length = Sequences.length(octets, i, to);
            int step = length > 0 ? length : Sequences.subpart(octets, i, to);
            wanted -= step - 1;
            i += step;
        }
        return wanted;
    }

    private static long savedShort(ByteBuffer octets, int from, int to, long wanted) {
        if (octets.hasArray()) {
            int offset = octets.arrayOffset();
            return savedShort(octets.array(), offset + from, offset + to, wanted);
        }
        for (int i = from; wanted > 0; ) {
            long last = to - (4 * wanted + 2) / 3;
            if (i > last || (i = Sequences.ascii(octets, i, (int) last + 1)) > last) {
                break;
            }
            int length = Sequences.length(octets, i, to);
            int step = length > 0 ? length : Sequences.subpart(octets, i, to);
            wanted -= step - 1;
            i += step;
        }
        return wanted;
    }

    // A step reads from the index it is given, a half of a pair included, and is not the index conversion's rounding:
    // a loop that steps from wherever it stands must move, and answering the pair from its low half would step back.

    /**
     * The code point at the UTF-16 index {@code index}: a high surrogate and the low one after it are one code point,
     * and a surrogate that pairs with none, or a low one {@code index} stands on between a pair's halves, is itself.
     * {@link Character#codePointAt(CharSequence, int)} answers the same.
     *
     * @throws IndexOutOfBoundsException if {@code index} is below 0, or at or past the text's length
     * @throws NullPointerException      if {@code text} is null
     */
    public static int at(CharSequence text, int index) {
        return at(text, index, text.length());
    }

    /**
     * The code point at {@code index}, as {@link #at(CharSequence, int)} reads it from {@code text[index, to)}: a high
     * surrogate pairs with the low one after it only where that is before {@code to}.
     *
     * @throws IndexOutOfBoundsException if {@code index} is below 0 or not before {@code to}, or {@code to} is past
     *                                   the text
     * @throws NullPointerException      if {@code text} is null
     */
    public static int at(CharSequence text, int index, int to) {
        checkAt(Objects.requireNonNull(text, "text").length(), index, to);
        return text instanceof String s ? Sequences.codePointAt(s, index, to) : Sequences.codePointOf(text, index, to);
    }

    /**
     * The code point that ends just before the UTF-16 index {@code index}: a low surrogate and the high one before it
     * are one code point, and a surrogate that pairs with none, or a high one just before {@code index} between a
     * pair's halves, is itself. {@link Character#codePointBefore(CharSequence, int)} answers the same.
     *
     * @throws IndexOutOfBoundsException if {@code index} is 0 or below, or past the text's length
     * @throws NullPointerException      if {@code text} is null
     */
    public static int before(CharSequence text, int index) {
        return before(text, 0, index);
    }

    /**
     * The code point that ends just before {@code index}, as {@link #before(CharSequence, int)} reads it from
     * {@code text[from, index)}: a low surrogate pairs with the high one before it only where that is at or after
     * {@code from}.
     *
     * @throws IndexOutOfBoundsException if {@code from} is below 0, {@code index} is not after {@code from}, or
     *                                   {@code index} is past the text
     * @throws NullPointerException      if {@code text} is null
     */
    public static int before(CharSequence text, int from, int index) {
        checkBefore(Objects.requireNonNull(text, "text").length(), from, index);
        return text instanceof String s ? Sequences.codePointBefore(s, from, index)
                : Sequences.codePointBeforeOf(text, from, index);
    }

    /**
     * The UTF-16 index just after the code point at {@code index}, as {@link #at(CharSequence, int)} reads it:
     * {@code index + 2} where a pair starts at {@code index}, and {@code index + 1} otherwise.
     *
     * @throws IndexOutOfBoundsException if {@code index} is below 0, or at or past the text's length
     * @throws NullPointerException      if {@code text} is null
     */
    public static int next(CharSequence text, int index) {
        return next(text, index, text.length());
    }

    /**
     * The UTF-16 index just after the code point at {@code index}, as {@link #at(CharSequence, int, int)} reads it
     * from {@code text[index, to)}.
     *
     * @throws IndexOutOfBoundsException if {@code index} is below 0 or not before {@code to}, or {@code to} is past
     *                                   the text
     * @throws NullPointerException      if {@code text} is null
     */
    public static int next(CharSequence text, int index, int to) {
        checkAt(Objects.requireNonNull(text, "text").length(), index, to);
        return index + Character.charCount(text instanceof String s ? Sequences.codePointAt(s, index, to)
                : Sequences.codePointOf(text, index, to));
    }

    /**
     * The UTF-16 index at which the code point that ends just before {@code index} starts, as
     * {@link #before(CharSequence, int)} reads it: {@code index - 2} where a pair ends just before {@code index}, and
     * {@code index - 1} otherwise.
     *
     * @throws IndexOutOfBoundsException if {@code index} is 0 or below, or past the text's length
     * @throws NullPointerException      if {@code text} is null
     */
    public static int previous(CharSequence text, int index) {
        return previous(text, 0, index);
    }

    /**
     * The UTF-16 index at which the code point that ends just before {@code index} starts, as
     * {@link #before(CharSequence, int, int)} reads it from {@code text[from, index)}.
     *
     * @throws IndexOutOfBoundsException if {@code from} is below 0, {@code index} is not after {@code from}, or
     *                                   {@code index} is past the text
     * @throws NullPointerException      if {@code text} is null
     */
    public static int previous(CharSequence text, int from, int index) {
        checkBefore(Objects.requireNonNull(text, "text").length(), from, index);
        return index - Character.charCount(text instanceof String s ? Sequences.codePointBefore(s, from, index)
                : Sequences.codePointBeforeOf(text, from, index));
    }

    private static void checkAt(int length, int index, int to) {
        if (index < 0 || index >= to || to > length) {
            throw new IndexOutOfBoundsException("index " + index + " is not within [0, " + to + ") of a text of "
                    + length);
        }
    }

    private static void checkBefore(int length, int from, int index) {
        if (from < 0 || index <= from || index > length) {
            throw new IndexOutOfBoundsException("index " + index + " is not within (" + from + ", " + length + "]");
        }
    }

    /**
     * The name the Unicode Standard writes {@code codePoint} by: {@code U+} and its upper-case hexadecimal digits,
     * with leading zeros to four and none beyond, as {@code U+0041}, {@code U+1F600} and {@code U+10FFFF}. A
     * surrogate is named as any other code point is.
     *
     * @throws IllegalArgumentException if {@code codePoint} is below 0 or past U+10FFFF
     */
    public static String name(int codePoint) {
        if (codePoint < 0 || codePoint > Character.MAX_CODE_POINT) {
            throw new IllegalArgumentException("no code point is " + codePoint);
        }
        // One concatenation a width, so that the String is the one allocation.
        int digits = Sequences.hexDigits(codePoint);
        char a = Sequences.hexDigit(codePoint, 3);
        char b = Sequences.hexDigit(codePoint, 2);
        char c = Sequences.hexDigit(codePoint, 1);
        char d = Sequences.hexDigit(codePoint, 0);
        return digits == 4 ? "U+" + a + b + c + d
                : digits == 5 ? "U+" + Sequences.hexDigit(codePoint, 4) + a + b + c + d
                : "U+" + Sequences.hexDigit(codePoint, 5) + Sequences.hexDigit(codePoint, 4) + a + b + c + d;
    }

    // An index inside a character answers that character's code-point index rather than refusing: the conversion
    // mostly words a position for a person while a fault is being reported, and throwing there would replace that
    // fault with one of its own.

    /**
     * The code-point index of the UTF-16 index {@code utf16Index} into {@code text}: the code points before it, a lone
     * surrogate counting one, or, between a pair's halves, the pair's. The text's length is an index, of the code
     * point after the last.
     *
     * @throws IndexOutOfBoundsException if {@code utf16Index} is below 0 or past the text's length
     * @throws NullPointerException      if {@code text} is null
     */
    public static int index(CharSequence text, int utf16Index) {
        return index(text, 0, text.length(), utf16Index);
    }

    /**
     * The code-point index, counted from {@code from}, of the absolute UTF-16 index {@code utf16Index} into
     * {@code text[from, to)}, a pair counting one only where both halves are within the range, as
     * {@link #length(CharSequence, int, int)} counts.
     *
     * @throws IndexOutOfBoundsException if the range is not within the text, or {@code utf16Index} is not within
     *                                   {@code [from, to]}
     * @throws NullPointerException      if {@code text} is null
     */
    public static int index(CharSequence text, int from, int to, int utf16Index) {
        Objects.checkFromToIndex(from, to, Objects.requireNonNull(text, "text").length());
        checkUnitIndex("UTF-16", utf16Index, from, to);
        return text instanceof String s ? codePointIndex(s, from, to, utf16Index)
                : codePointIndex(text, from, to, utf16Index);
    }

    private static int codePointIndex(String text, int from, int to, int index) {
        if (index > from && index < to
                && Character.isLowSurrogate(text.charAt(index)) && Character.isHighSurrogate(text.charAt(index - 1))) {
            index--;
        }
        return text.codePointCount(from, index);
    }

    private static int codePointIndex(CharSequence text, int from, int to, int index) {
        if (index > from && index < to
                && Character.isLowSurrogate(text.charAt(index)) && Character.isHighSurrogate(text.charAt(index - 1))) {
            index--;
        }
        return (index - from) - pairs(text, from, index);
    }

    /**
     * The code-point index of the octet index {@code octetIndex} into {@code octets}: the code points the octets
     * before it decode to, each maximal subpart of an ill-formed sequence counting one, or, after the first octet of
     * a sequence or a maximal subpart, that character's. Their length is an index, of the code point after the last.
     *
     * @throws IndexOutOfBoundsException if {@code octetIndex} is below 0 or past the array's length
     * @throws NullPointerException      if {@code octets} is null
     */
    public static int index(byte[] octets, int octetIndex) {
        return index(octets, 0, octets.length, octetIndex);
    }

    /**
     * The code-point index, counted from {@code from}, of the octet index {@code octetIndex} into
     * {@code octets[from, to)}, an index into {@code octets}. A sequence is judged within the range, as
     * {@link #length(byte[], int, int)} judges it.
     *
     * @throws IndexOutOfBoundsException if the range is not within the array, or {@code octetIndex} is not within
     *                                   {@code [from, to]}
     * @throws NullPointerException      if {@code octets} is null
     */
    public static int index(byte[] octets, int from, int to, int octetIndex) {
        Objects.checkFromToIndex(from, to, Objects.requireNonNull(octets, "octets").length);
        checkUnitIndex("octet", octetIndex, from, to);
        return codePointsTo(octets, from, to, octetIndex);
    }

    /**
     * The code-point index of the buffer's absolute index {@code octetIndex} into its octets from its position to its
     * limit, the code points counted from its position.
     *
     * @throws IndexOutOfBoundsException if {@code octetIndex} is not within {@code [position, limit]}
     * @throws NullPointerException      if {@code octets} is null
     */
    public static int index(ByteBuffer octets, int octetIndex) {
        return index(octets, octets.position(), octets.limit(), octetIndex);
    }

    /**
     * The code-point index, counted from {@code from}, of the buffer's absolute index {@code octetIndex} into its
     * octets at absolute indices {@code [from, to)}.
     *
     * @throws IndexOutOfBoundsException if the range is not within the buffer's limit, or {@code octetIndex} is not
     *                                   within {@code [from, to]}
     * @throws NullPointerException      if {@code octets} is null
     */
    public static int index(ByteBuffer octets, int from, int to, int octetIndex) {
        Objects.checkFromToIndex(from, to, Objects.requireNonNull(octets, "octets").limit());
        checkUnitIndex("octet", octetIndex, from, to);
        if (octets.hasArray()) {
            int offset = octets.arrayOffset();
            return codePointsTo(octets.array(), offset + from, offset + to, offset + octetIndex);
        }
        return codePointsTo(octets, from, to, octetIndex);
    }

    /** Refuses a UTF-16 or octet {@code index} outside {@code [from, to]}: the end is an index, as a length is. */
    private static void checkUnitIndex(String unit, int index, int from, int to) {
        if (index < from || index > to) {
            throw new IndexOutOfBoundsException(unit + " index " + index + " is not within [" + from + ", " + to + "]");
        }
    }

    /**
     * The code points {@code octets[from, index)} decode to, a sequence or maximal subpart {@code index} stands inside
     * not among them. Each is judged against {@code to}, not {@code index}, so that a character the index cuts is
     * found rather than counted as the subpart the cut leaves.
     */
    private static int codePointsTo(byte[] octets, int from, int to, int index) {
        int count = 0;
        for (int i = from; ; count++) {
            int ascii = Sequences.ascii(octets, i, index);
            count += ascii - i;
            if (ascii == index) {
                return count;
            }
            int length = Sequences.length(octets, ascii, to);
            i = ascii + (length > 0 ? length : Sequences.subpart(octets, ascii, to));
            if (i > index) {
                return count;
            }
        }
    }

    private static int codePointsTo(ByteBuffer octets, int from, int to, int index) {
        int count = 0;
        for (int i = from; ; count++) {
            int ascii = Sequences.ascii(octets, i, index);
            count += ascii - i;
            if (ascii == index) {
                return count;
            }
            int length = Sequences.length(octets, ascii, to);
            i = ascii + (length > 0 ? length : Sequences.subpart(octets, ascii, to));
            if (i > index) {
                return count;
            }
        }
    }
}
