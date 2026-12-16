package io.ltr8.unicode.units;

import static io.ltr8.unicode.units.AllocationProbe.sink;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * What each entry point allocates: a measure, a bound, an index, a step, a judgement and a read with the caller's
 * functions nothing, whatever holds the text; a code point's name its {@code String} alone; a decode, a quotation and
 * an escape their {@code String} and what they drop beside it; a refusal thrown its exception. The README's table
 * states these figures, and this test holds each.
 *
 * <p>Every form is measured over a {@code String} and a {@code StringBuilder}, or a {@code byte[]}, a heap
 * {@code ByteBuffer} and a direct one, whole and over a range within a larger text.
 */
class UnitsParseAllocationTest {

    /** Keeps a count a call returns, unboxed, so that a box is not counted as the call's. */
    private static volatile long lsink;

    /** ASCII, Latin-1, a CJK character, U+20AC's three octets and a pair: every length of sequence. */
    private static final String TEXT = "naïve café, 日本 costs 5€ 😀 and more";
    private static final String IN_BUFFER = "x=" + TEXT + ";";
    private static final int FROM = 2;
    private static final int TO = FROM + TEXT.length();
    private static final StringBuilder BUILDER = new StringBuilder(TEXT);

    private static final byte[] OCTETS = TEXT.getBytes(StandardCharsets.UTF_8);
    private static final byte[] OCTETS_IN_BUFFER = IN_BUFFER.getBytes(StandardCharsets.UTF_8);
    private static final int OCTETS_TO = FROM + OCTETS.length;
    private static final ByteBuffer HEAP = ByteBuffer.wrap(OCTETS);
    private static final ByteBuffer DIRECT = direct(OCTETS);
    private static final ByteBuffer DIRECT_IN_BUFFER = direct(OCTETS_IN_BUFFER);

    /** The same octets with a surrogate's encoding, {@code ED A0 80}, in place of the euro sign's. */
    private static final byte[] REFUSED = refused(OCTETS);
    private static final ByteBuffer REFUSED_HEAP = ByteBuffer.wrap(REFUSED);
    private static final ByteBuffer REFUSED_DIRECT = direct(REFUSED);

    /** The same octets with U+FFFD's own encoding, {@code EF BF BD}, in place of the euro sign's. */
    private static final byte[] REPLACEMENT = TEXT.replace('€', '\uFFFD').getBytes(StandardCharsets.UTF_8);
    private static final ByteBuffer REPLACEMENT_HEAP = ByteBuffer.wrap(REPLACEMENT);
    private static final ByteBuffer REPLACEMENT_DIRECT = direct(REPLACEMENT);

    /** What the README states a thrown refusal of these octets costs, and a direct buffer's octets copied. */
    private static final long REFUSAL_BYTES = 2_920;
    private static final long COPY_BYTES = 64;

    /** A value function and a refusal that capture nothing and return what they hold. */
    private static final Object HELD = new Object();
    private static final Utf8Value<byte[], Object> VALUE = (octets, from, to) -> HELD;
    private static final Utf8Refusal<byte[], Object> REFUSAL = (octets, from, to, reason, index, length) -> HELD;
    private static final Utf8Value<ByteBuffer, Object> BUFFER_VALUE = (octets, from, to) -> HELD;
    private static final Utf8Refusal<ByteBuffer, Object> BUFFER_REFUSAL =
            (octets, from, to, reason, index, length) -> HELD;

    @BeforeAll
    static void measurable() {
        String needs = "needs HotSpot's per-thread allocation counter";
        if (Boolean.getBoolean("ltr8.allocation.required")) {
            assertTrue(AllocationProbe.supported(), needs);
        } else {
            assumeTrue(AllocationProbe.supported(), needs);
        }
    }

    @Test
    void codePoints() {
        AllocationProbe.Ledger ledger = ledger("CodePoints");
        ledger.none("length String", () -> lsink = CodePoints.length(TEXT));
        ledger.none("length String ranged", () -> lsink = CodePoints.length(IN_BUFFER, FROM, TO));
        ledger.none("length StringBuilder", () -> lsink = CodePoints.length(BUILDER));
        ledger.none("length byte[]", () -> lsink = CodePoints.length(OCTETS));
        ledger.none("length byte[] ranged", () -> lsink = CodePoints.length(OCTETS_IN_BUFFER, FROM, OCTETS_TO));
        ledger.none("length heap ByteBuffer", () -> lsink = CodePoints.length(HEAP));
        ledger.none("length direct ByteBuffer", () -> lsink = CodePoints.length(DIRECT));
        ledger.none("length direct ByteBuffer ranged",
                () -> lsink = CodePoints.length(DIRECT_IN_BUFFER, FROM, OCTETS_TO));
        // A bound of the length less one: the pairs must be counted to the end.
        int length = CodePoints.length(TEXT);
        ledger.none("isLongerThan String, read", () -> sink = CodePoints.isLongerThan(TEXT, length - 1));
        ledger.none("isLongerThan String ranged, read",
                () -> sink = CodePoints.isLongerThan(IN_BUFFER, FROM, TO, length - 1));
        ledger.none("isLongerThan StringBuilder, read", () -> sink = CodePoints.isLongerThan(BUILDER, length - 1));
        ledger.none("isShorterThan String, read", () -> sink = CodePoints.isShorterThan(TEXT, length + 1));
        ledger.none("isShorterThan StringBuilder, read", () -> sink = CodePoints.isShorterThan(BUILDER, length + 1));
        ledger.none("isLongerThan byte[], read", () -> sink = CodePoints.isLongerThan(OCTETS, length - 1));
        ledger.none("isShorterThan byte[] ranged, read",
                () -> sink = CodePoints.isShorterThan(OCTETS_IN_BUFFER, FROM, OCTETS_TO, length + 1));
        ledger.none("isLongerThan heap ByteBuffer, read", () -> sink = CodePoints.isLongerThan(HEAP, length - 1));
        ledger.none("isLongerThan direct ByteBuffer, read",
                () -> sink = CodePoints.isLongerThan(DIRECT, length - 1));
        ledger.none("isShorterThan direct ByteBuffer, read",
                () -> sink = CodePoints.isShorterThan(DIRECT, length + 1));
        ledger.none("at String", () -> lsink = CodePoints.at(TEXT, TEXT.length() - 11, TEXT.length()));
        ledger.none("at StringBuilder", () -> lsink = CodePoints.at(BUILDER, TEXT.length() - 11, TEXT.length()));
    }

    @Test
    void steps() {
        AllocationProbe.Ledger ledger = ledger("CodePoints, stepping");
        // At the pair and just after it, so that each step reads both halves.
        int pair = TEXT.indexOf('\uD83D');
        int after = pair + 2;
        ledger.none("at String", () -> lsink = CodePoints.at(TEXT, pair));
        ledger.none("at String ranged", () -> lsink = CodePoints.at(IN_BUFFER, FROM + pair, TO));
        ledger.none("at StringBuilder", () -> lsink = CodePoints.at(BUILDER, pair));
        ledger.none("next String", () -> lsink = CodePoints.next(TEXT, pair));
        ledger.none("next String ranged", () -> lsink = CodePoints.next(IN_BUFFER, FROM + pair, TO));
        ledger.none("next StringBuilder", () -> lsink = CodePoints.next(BUILDER, pair));
        ledger.none("before String", () -> lsink = CodePoints.before(TEXT, after));
        ledger.none("before String ranged", () -> lsink = CodePoints.before(IN_BUFFER, FROM, FROM + after));
        ledger.none("before StringBuilder", () -> lsink = CodePoints.before(BUILDER, after));
        ledger.none("previous String", () -> lsink = CodePoints.previous(TEXT, after));
        ledger.none("previous String ranged", () -> lsink = CodePoints.previous(IN_BUFFER, FROM, FROM + after));
        ledger.none("previous StringBuilder", () -> lsink = CodePoints.previous(BUILDER, after));
        // The value is built as the name is, by a concatenation, which allocates the String alone; a String made from
        // octets is not, and on JDK 26 and later costs more than the name does.
        ledger.noneBeyond("name, 4 digits", () -> sink = CodePoints.name(0x20AC), concatenated("20AC"));
        ledger.noneBeyond("name, 5 digits", () -> sink = CodePoints.name(0x1F600), concatenated("1F600"));
        ledger.noneBeyond("name, 6 digits", () -> sink = CodePoints.name(0x10FFFF), concatenated("10FFFF"));
    }

    private static Runnable concatenated(String digits) {
        String held = new String(digits);
        return () -> sink = "U+" + held;
    }

    @Test
    void utf8Lengths() {
        AllocationProbe.Ledger ledger = ledger("Utf8, the length of a text");
        ledger.none("length String", () -> lsink = Utf8.length(TEXT));
        ledger.none("length String ranged", () -> lsink = Utf8.length(IN_BUFFER, FROM, TO));
        ledger.none("length StringBuilder", () -> lsink = Utf8.length(BUILDER));
        long length = Utf8.length(TEXT);
        // The length in units settles a bound under it and one over three times it; between, the text is read.
        ledger.none("isLongerThan String, settled", () -> sink = Utf8.isLongerThan(TEXT, 3L * TEXT.length()));
        ledger.none("isLongerThan String, read", () -> sink = Utf8.isLongerThan(TEXT, length - 1));
        ledger.none("isLongerThan String ranged, read",
                () -> sink = Utf8.isLongerThan(IN_BUFFER, FROM, TO, length - 1));
        ledger.none("isLongerThan StringBuilder, read", () -> sink = Utf8.isLongerThan(BUILDER, length - 1));
        ledger.none("isShorterThan String, read", () -> sink = Utf8.isShorterThan(TEXT, length + 1));
        ledger.none("isShorterThan StringBuilder, read", () -> sink = Utf8.isShorterThan(BUILDER, length + 1));
    }

    @Test
    void utf8Judged() {
        AllocationProbe.Ledger ledger = ledger("Utf8, octets judged and decoded");
        ledger.none("isValid byte[]", () -> sink = Utf8.isValid(OCTETS));
        ledger.none("isValid byte[] ranged", () -> sink = Utf8.isValid(OCTETS_IN_BUFFER, FROM, OCTETS_TO));
        ledger.none("isValid heap ByteBuffer", () -> sink = Utf8.isValid(HEAP));
        ledger.none("isValid direct ByteBuffer", () -> sink = Utf8.isValid(DIRECT));
        ledger.none("isValid direct ByteBuffer ranged",
                () -> sink = Utf8.isValid(DIRECT_IN_BUFFER, FROM, OCTETS_TO));
        ledger.none("isValid byte[] refused", () -> sink = Utf8.isValid(REFUSED));
        ledger.none("isValid heap ByteBuffer refused", () -> sink = Utf8.isValid(REFUSED_HEAP));
        ledger.none("isValid direct ByteBuffer refused", () -> sink = Utf8.isValid(REFUSED_DIRECT));

        ledger.none("check byte[]", () -> Utf8.check(OCTETS));
        ledger.none("check byte[] ranged", () -> Utf8.check(OCTETS_IN_BUFFER, FROM, OCTETS_TO));
        ledger.none("check heap ByteBuffer", () -> Utf8.check(HEAP));
        ledger.none("check direct ByteBuffer", () -> Utf8.check(DIRECT));
        ledger.throwsAtMost("check byte[] refused", Utf8SyntaxException.class, () -> Utf8.check(REFUSED), REFUSAL_BYTES);
        ledger.throwsAtMost("check direct ByteBuffer refused", Utf8SyntaxException.class,
                () -> Utf8.check(REFUSED_DIRECT), REFUSAL_BYTES);

        // The value is the JDK's own String of the same octets, which is what a decode hands them to.
        Runnable text = () -> sink = new String(OCTETS, StandardCharsets.UTF_8);
        ledger.noneBeyond("decode byte[]", () -> sink = Utf8.decode(OCTETS), text);
        ledger.noneBeyond("decode byte[] ranged", () -> sink = Utf8.decode(OCTETS_IN_BUFFER, FROM, OCTETS_TO), text);
        ledger.noneBeyond("decode heap ByteBuffer", () -> sink = Utf8.decode(HEAP), text);
        // A direct buffer's octets are copied to an array for the JDK's decoder: 64 bytes for these 45.
        ledger.beyondAtMost("decode direct ByteBuffer", () -> sink = Utf8.decode(DIRECT), text, COPY_BYTES);
        ledger.beyondAtMost("decode direct ByteBuffer ranged", () -> sink = Utf8.decode(DIRECT_IN_BUFFER, FROM, OCTETS_TO),
                text, COPY_BYTES);
        // A U+FFFD in the JDK's text sends the octets to the scan, which allocates nothing.
        Runnable replacement = () -> sink = new String(REPLACEMENT, StandardCharsets.UTF_8);
        ledger.noneBeyond("decode byte[] holding U+FFFD", () -> sink = Utf8.decode(REPLACEMENT), replacement);
        ledger.noneBeyond("decode heap ByteBuffer holding U+FFFD", () -> sink = Utf8.decode(REPLACEMENT_HEAP),
                replacement);
        ledger.beyondAtMost("decode direct ByteBuffer holding U+FFFD", () -> sink = Utf8.decode(REPLACEMENT_DIRECT),
                replacement, COPY_BYTES);
        // A refused decode has built the JDK's text before the scan finds the refusal, and then throws what check
        // throws.
        Runnable substituted = () -> sink = new String(REFUSED, StandardCharsets.UTF_8);
        ledger.throwsBeyondAtMost("decode byte[] refused", Utf8SyntaxException.class, () -> sink = Utf8.decode(REFUSED),
                substituted, REFUSAL_BYTES);
        ledger.throwsBeyondAtMost("decode heap ByteBuffer refused", Utf8SyntaxException.class,
                () -> sink = Utf8.decode(REFUSED_HEAP), substituted, REFUSAL_BYTES);
        ledger.throwsBeyondAtMost("decode direct ByteBuffer refused", Utf8SyntaxException.class,
                () -> sink = Utf8.decode(REFUSED_DIRECT), substituted, COPY_BYTES + REFUSAL_BYTES);

        ledger.none("read byte[], the caller's functions", () -> sink = Utf8.read(OCTETS, VALUE, REFUSAL));
        ledger.none("read byte[] ranged, the caller's functions",
                () -> sink = Utf8.read(OCTETS_IN_BUFFER, FROM, OCTETS_TO, VALUE, REFUSAL));
        ledger.none("read heap ByteBuffer, the caller's functions",
                () -> sink = Utf8.read(HEAP, BUFFER_VALUE, BUFFER_REFUSAL));
        ledger.none("read direct ByteBuffer, the caller's functions",
                () -> sink = Utf8.read(DIRECT, BUFFER_VALUE, BUFFER_REFUSAL));
        ledger.none("read byte[] refused, the caller's functions", () -> sink = Utf8.read(REFUSED, VALUE, REFUSAL));
        ledger.none("read heap ByteBuffer refused, the caller's functions",
                () -> sink = Utf8.read(REFUSED_HEAP, BUFFER_VALUE, BUFFER_REFUSAL));
        ledger.none("read direct ByteBuffer refused, the caller's functions",
                () -> sink = Utf8.read(REFUSED_DIRECT, BUFFER_VALUE, BUFFER_REFUSAL));
        ledger.throwsAtMost("read byte[] refused, throwing()", Utf8SyntaxException.class,
                () -> sink = Utf8.read(REFUSED, VALUE, Utf8Refusal.throwing()), REFUSAL_BYTES);
        ledger.throwsAtMost("read direct ByteBuffer refused, throwing()", Utf8SyntaxException.class,
                () -> sink = Utf8.read(REFUSED_DIRECT, BUFFER_VALUE, Utf8Refusal.throwing()), REFUSAL_BYTES);
    }

    @Test
    void utf16() {
        AllocationProbe.Ledger ledger = ledger("Utf16");
        ledger.none("length byte[]", () -> lsink = Utf16.length(OCTETS));
        ledger.none("length byte[] ranged", () -> lsink = Utf16.length(OCTETS_IN_BUFFER, FROM, OCTETS_TO));
        ledger.none("length heap ByteBuffer", () -> lsink = Utf16.length(HEAP));
        ledger.none("length direct ByteBuffer", () -> lsink = Utf16.length(DIRECT));
        ledger.none("length byte[] refused", () -> lsink = Utf16.length(REFUSED));
        ledger.none("loneSurrogateIndex String", () -> lsink = Utf16.loneSurrogateIndex(TEXT));
        ledger.none("loneSurrogateIndex String ranged", () -> lsink = Utf16.loneSurrogateIndex(IN_BUFFER, FROM, TO));
        ledger.none("loneSurrogateIndex StringBuilder", () -> lsink = Utf16.loneSurrogateIndex(BUILDER));
    }

    @Test
    void indexes() {
        AllocationProbe.Ledger ledger = ledger("Indexes");
        // Past the pair, so that each scan reads every width of character.
        int codePoint = CodePoints.length(TEXT) - 3;
        int unit = TEXT.length() - 3;
        int octet = OCTETS.length - 3;
        int pair = TEXT.indexOf('\uD83D');
        int pairOctet = TEXT.substring(0, pair).getBytes(StandardCharsets.UTF_8).length;
        ledger.none("Utf16.index String", () -> lsink = Utf16.index(TEXT, codePoint));
        ledger.none("Utf16.index String ranged", () -> lsink = Utf16.index(IN_BUFFER, FROM, TO, codePoint));
        ledger.none("Utf16.index StringBuilder", () -> lsink = Utf16.index(BUILDER, codePoint));
        ledger.none("CodePoints.index String", () -> lsink = CodePoints.index(TEXT, unit));
        ledger.none("CodePoints.index String ranged", () -> lsink = CodePoints.index(IN_BUFFER, FROM, TO, FROM + unit));
        ledger.none("CodePoints.index StringBuilder", () -> lsink = CodePoints.index(BUILDER, unit));
        ledger.none("Utf8.index byte[]", () -> lsink = Utf8.index(OCTETS, codePoint));
        ledger.none("Utf8.index byte[] ranged", () -> lsink = Utf8.index(OCTETS_IN_BUFFER, FROM, OCTETS_TO, codePoint));
        ledger.none("Utf8.index heap ByteBuffer", () -> lsink = Utf8.index(HEAP, codePoint));
        ledger.none("Utf8.index direct ByteBuffer", () -> lsink = Utf8.index(DIRECT, codePoint));
        ledger.none("Utf8.index direct ByteBuffer ranged",
                () -> lsink = Utf8.index(DIRECT_IN_BUFFER, FROM, OCTETS_TO, codePoint));
        ledger.none("Utf8.index byte[] refused", () -> lsink = Utf8.index(REFUSED, codePoint));
        ledger.none("CodePoints.index byte[]", () -> lsink = CodePoints.index(OCTETS, octet));
        ledger.none("CodePoints.index byte[] ranged",
                () -> lsink = CodePoints.index(OCTETS_IN_BUFFER, FROM, OCTETS_TO, FROM + octet));
        ledger.none("CodePoints.index heap ByteBuffer", () -> lsink = CodePoints.index(HEAP, octet));
        ledger.none("CodePoints.index direct ByteBuffer", () -> lsink = CodePoints.index(DIRECT, octet));
        ledger.none("CodePoints.index direct ByteBuffer ranged",
                () -> lsink = CodePoints.index(DIRECT_IN_BUFFER, FROM, OCTETS_TO, FROM + octet));
        ledger.none("CodePoints.index byte[] refused", () -> lsink = CodePoints.index(REFUSED, octet));
        // Inside a character, its start: the pair's, or U+1F600's sequence's.
        ledger.none("CodePoints.index String, inside a pair", () -> lsink = CodePoints.index(TEXT, pair + 1));
        ledger.none("CodePoints.index StringBuilder, inside a pair", () -> lsink = CodePoints.index(BUILDER, pair + 1));
        ledger.none("CodePoints.index byte[], inside a sequence", () -> lsink = CodePoints.index(OCTETS, pairOctet + 1));
        ledger.none("CodePoints.index direct ByteBuffer, inside a sequence",
                () -> lsink = CodePoints.index(DIRECT, pairOctet + 1));
    }

    @Test
    void quote() {
        AllocationProbe.Ledger ledger = ledger("Quote");
        String plain = "café au lait";
        String escaped = "a\tb\u200Bc";
        String latin = "naïve café, " + "x".repeat(60);
        byte[] latinOctets = latin.getBytes(StandardCharsets.UTF_8);
        StringBuilder latinBuilder = new StringBuilder(latin);
        String latinInBuffer = "x=" + latin;
        ByteBuffer latinHeap = ByteBuffer.wrap(latinOctets);
        ByteBuffer latinDirect = direct(latinOctets);
        // Each value is the quotation copied into a new String, as its builder's is. Beyond it is the StringBuilder
        // the quotation is written in.
        ledger.beyondAtMost("of String, 12 code points", () -> sink = Quote.of(plain), value(plain), 64);
        ledger.beyondAtMost("of String, 2 of 5 code points escaped", () -> sink = Quote.of(escaped), value(escaped), 96);
        ledger.beyondAtMost("of String, 72 code points", () -> sink = Quote.of(latin), value(latin), 88);
        ledger.beyondAtMost("of String ranged, 72 code points",
                () -> sink = Quote.of(latinInBuffer, FROM, FROM + latin.length()), value(latin), 88);
        ledger.beyondAtMost("of StringBuilder, 72 code points", () -> sink = Quote.of(latinBuilder), value(latin), 88);
        ledger.beyondAtMost("of byte[], 72 code points", () -> sink = Quote.of(latinOctets), value(latin), 88);
        ledger.beyondAtMost("of heap ByteBuffer, 72 code points", () -> sink = Quote.of(latinHeap), value(latin), 88);
        ledger.beyondAtMost("of direct ByteBuffer, 72 code points", () -> sink = Quote.of(latinDirect), value(latin), 88);
        // An escape's value is built the same way; beyond it is the StringBuilder it is written in.
        ledger.beyondAtMost("escape String, 12 code points", () -> sink = Quote.escape(plain), escapeOf(plain), 72);
        ledger.beyondAtMost("escape String, 2 of 5 code points escaped", () -> sink = Quote.escape(escaped),
                escapeOf(escaped), 64);
        ledger.beyondAtMost("escape String, 72 code points", () -> sink = Quote.escape(latin), escapeOf(latin), 128);
        ledger.beyondAtMost("escape String ranged, 72 code points",
                () -> sink = Quote.escape(latinInBuffer, FROM, FROM + latin.length()), escapeOf(latin), 128);
        ledger.beyondAtMost("escape StringBuilder, 72 code points", () -> sink = Quote.escape(latinBuilder),
                escapeOf(latin), 128);
        ledger.beyondAtMost("escape byte[], 72 code points", () -> sink = Quote.escape(latinOctets), escapeOf(latin),
                136);
        ledger.beyondAtMost("escape heap ByteBuffer, 72 code points", () -> sink = Quote.escape(latinHeap),
                escapeOf(latin), 136);
        ledger.beyondAtMost("escape direct ByteBuffer, 72 code points", () -> sink = Quote.escape(latinDirect),
                escapeOf(latin), 136);
    }

    /** The quotation built from its characters, a copy into a new {@code String}, as its builder's is. */
    private static Runnable value(String text) {
        return copied(Quote.of(text));
    }

    private static Runnable escapeOf(String text) {
        return copied(Quote.escape(text));
    }

    /** The value copied into a new {@code String}, as a builder's is. */
    private static Runnable copied(String value) {
        char[] characters = value.toCharArray();
        return () -> sink = new String(characters);
    }

    private static AllocationProbe.Ledger ledger(String title) {
        return new AllocationProbe.Ledger(title + ", " + TEXT.length() + " units, " + OCTETS.length + " octets");
    }

    private static ByteBuffer direct(byte[] octets) {
        return ByteBuffer.allocateDirect(octets.length).put(octets).flip();
    }

    private static byte[] refused(byte[] octets) {
        byte[] refused = octets.clone();
        int euro = new String(octets, StandardCharsets.UTF_8).indexOf('€');
        int at = TEXT.substring(0, euro).getBytes(StandardCharsets.UTF_8).length;
        refused[at] = (byte) 0xED;
        refused[at + 1] = (byte) 0xA0;
        refused[at + 2] = (byte) 0x80;
        assertThrows(Utf8SyntaxException.class, () -> Utf8.check(refused));
        return refused;
    }
}
