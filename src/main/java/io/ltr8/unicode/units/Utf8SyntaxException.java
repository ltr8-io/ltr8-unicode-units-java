package io.ltr8.unicode.units;

/**
 * Thrown when octets are not UTF-8, by {@link Utf8#decode}, {@link Utf8#check} and {@link Utf8Refusal#throwing()}.
 * {@link #reason()}, {@link #index()} and {@link #length()} say what was wrong and where, and are the contract; the
 * message is for reading, and may change. The message is worded from those three alone and holds nothing of the
 * octets, and the exception has no cause, so it is safe to log: a caller that shows the octets quotes them with
 * {@link Quote}.
 *
 * <p>The index is of the first octet of the sequence refused, whichever of its octets broke the rule, into the
 * caller's array, or the buffer's absolute index for a {@code ByteBuffer}. The length is of the sequence's maximal
 * subpart (Unicode §3.9): the longest prefix of a well-formed sequence at the index, and at least one octet, so a
 * caller that resynchronises at {@code index() + length()} skips the octets §3.9 replaces with one U+FFFD.
 */
public final class Utf8SyntaxException extends Utf8Exception {

    private static final long serialVersionUID = 1L;

    /**
     * Why a sequence is not RFC 3629's UTF-8: which of the three checks of the Unicode Standard's table of well-formed
     * byte sequences (§3.9, Table 3-7) it fails first, reading its octets in order. These are Python's three, and Rust's
     * {@code Utf8Error} tells the same three apart. An overlong form, a surrogate and a value past U+10FFFF are no
     * reason of their own: each is refused at the octet the table first refuses.
     * A minor version may add a reason; a caller that matches every reason keeps a default arm. A new kind of
     * refusal, a class {@link Utf8Exception} permits, is a change a caller sees: it breaks a switch with no default.
     */
    public enum Reason {

        /** The first octet begins no sequence: 0x80 to 0xBF, which only continue one, 0xC0, 0xC1, or 0xF5 to 0xFF. */
        INVALID_START,

        /**
         * An octet after the first is outside the range the table gives it there: not 0x80 to 0xBF, or after 0xE0,
         * 0xED, 0xF0 or 0xF4 outside that lead's narrower range for the second octet.
         */
        INVALID_CONTINUATION,

        /** The input ends inside a sequence whose octets so far are admitted. */
        TRUNCATED
    }

    private final Reason reason;
    private final int index;
    private final int length;

    Utf8SyntaxException(Reason reason, int index, int length, String detail) {
        super(detail);
        this.reason = reason;
        this.index = index;
        this.length = length;
    }

    /** Why the octets were refused. */
    public Reason reason() {
        return reason;
    }

    /** The index of the first octet of the sequence refused. */
    public int index() {
        return index;
    }

    /**
     * The octets of the maximal subpart refused, from {@link #index()}: for {@link Reason#TRUNCATED}, every octet to
     * the end of the range judged.
     */
    public int length() {
        return length;
    }
}
