package io.ltr8.unicode.units;

import io.ltr8.unicode.units.Entries.OfCodePoints;
import io.ltr8.unicode.units.Entries.OfQuote;
import io.ltr8.unicode.units.Entries.OfUtf16;
import io.ltr8.unicode.units.Entries.OfUtf8;
import io.ltr8.unicode.units.Utf8SyntaxException.Reason;
import io.ltr8.vectors.HubSuite;
import io.ltr8.vectors.HubSuite.Case;
import io.ltr8.vectors.HubSuite.Counts;
import io.ltr8.vectors.HubSuite.Format;
import io.ltr8.vectors.HubSuite.Judge;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.IntUnaryOperator;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import static java.util.Map.entry;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The hub's conformance suite ({@code ltr8-unicode-units/conformance/cases/}, version 3 of the case format), which
 * {@link HubSuite} reads, every case asked through every public form of its question, through {@link Entries} alone: a
 * text as a {@code String}, a {@code StringBuilder}, a {@code CharBuffer} and a {@link Recording}, which holds a read to
 * its range, each whole and as a range of a larger one; octets as a {@code byte[]} and as heap, read-only, direct and
 * sliced {@code ByteBuffer}s, each whole and as a range; and, for UTF-8 judged, every read: {@code decode},
 * {@code check}, {@code isValid}, and {@code read} with the reader's own functions and with the throwing refusal. A
 * case's {@code input} is asked as a text where its question reads one, and as its UTF-8 octets where its question
 * reads octets and the input holds no lone surrogate. A code point's name reads no text, and its case's empty
 * {@code input} is passed to no read.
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
 *
 * <p>No format of this library writes, and none refuses for a length or a constraint: the cases state the verdict, the
 * reason, the index, the kind of the refusal and the value read, and the reader compares those. Each case is held to
 * the names its shape asks, and the suite to its tallies at the pin, inside the entry point {@link #tests} that every
 * test of the reader uses. {@code HubRunnerTest} proves each comparison by a planted answer.
 */
class HubVectorsTest {

    static final String HUB = "ltr8-unicode-units";

    static final String BEFORE = "a\uD83D";
    static final String AFTER = "\uDE00b";
    static final byte[] OCTETS_BEFORE = {'a', (byte) 0xF0};
    static final byte[] OCTETS_AFTER = {(byte) 0x80, (byte) 0x80, 'b'};

    static final List<String> TEXT_HOSTS = List.of("String", "StringBuilder", "CharBuffer", "Recording");
    static final List<String> BUFFER_HOSTS = List.of("heap", "read-only", "direct", "sliced");

    private static final Format ANSWERS = new Format(Set.of(), Map.of(), Set.of()).writingNothing();
    private static final Format INDEXES = new Format(Set.of("index"), Map.of("OUT_OF_RANGE", false), Set.of())
            .writingNothing();
    static final Map<String, Format> FORMATS = Map.ofEntries(
            entry("code-points", ANSWERS),
            entry("utf16-units", ANSWERS),
            entry("utf8-octets", ANSWERS),
            entry("code-points-more-than", Format.whether(Set.of("max"))),
            entry("code-points-fewer-than", Format.whether(Set.of("min"))),
            entry("utf8-octets-more-than", Format.whether(Set.of("max"))),
            entry("utf8-octets-fewer-than", Format.whether(Set.of("min"))),
            entry("first-lone-surrogate", ANSWERS),
            entry("utf8-text", new Format(Set.of(),
                    Map.of("INVALID_START", true, "INVALID_CONTINUATION", true, "TRUNCATED", true), Set.of())
                    .writingNothing()),
            entry("utf8-maximal-subpart", ANSWERS),
            entry("quotation", ANSWERS),
            entry("utf16-index-of-code-point", INDEXES),
            entry("code-point-index-of-utf16", INDEXES),
            entry("octet-index-of-code-point", INDEXES),
            entry("code-point-index-of-octet", INDEXES),
            entry("code-point-name", new Format(Set.of("code_point"), Map.of("OUT_OF_RANGE", false), Set.of())
                    .writingNothing()),
            entry("code-point-at", INDEXES),
            entry("code-point-before", INDEXES),
            entry("next-code-point-index", INDEXES),
            entry("previous-code-point-index", INDEXES),
            entry("escape", ANSWERS));

    static final Set<String> READS_TEXT = Set.of("code-points", "utf8-octets", "code-points-more-than",
            "code-points-fewer-than", "utf8-octets-more-than", "utf8-octets-fewer-than", "first-lone-surrogate",
            "quotation", "utf16-index-of-code-point", "code-point-index-of-utf16", "code-point-at",
            "code-point-before", "next-code-point-index", "previous-code-point-index", "escape");
    static final Set<String> READS_OCTETS = Set.of("code-points", "utf16-units", "code-points-more-than",
            "code-points-fewer-than", "utf8-text", "utf8-maximal-subpart", "quotation", "octet-index-of-code-point",
            "code-point-index-of-octet", "escape");

    private static final Set<String> STEPS = Set.of("code-point-at", "code-point-before", "next-code-point-index",
            "previous-code-point-index");

    /** The capabilities this port lacks, as the hub's {@code docs/differences.md} declares them: none. */
    static final Set<String> LACKS = Set.of();

    /** What the suite at {@code SUITE_PIN} comes to: the cases of each family, and none skipped. It changes with the pin. */
    static final Counts COUNTS = new Counts(Map.ofEntries(
            entry("bounds", 1050),
            entry("choice-byte-order-mark", 35),
            entry("choice-inside-character", 195),
            entry("choice-lone-surrogate-octets", 228),
            entry("choice-negative-limit", 110),
            entry("choice-quotation", 306),
            entry("choice-escape", 280),
            entry("choice-step-inside-pair", 232),
            entry("code-point-names", 33),
            entry("f5-ff", 276),
            entry("lengths", 92),
            entry("lone-surrogates", 224),
            entry("octet-indexes", 192),
            entry("out-of-range-indexes", 88),
            entry("out-of-range-steps", 180),
            entry("overlong", 216),
            entry("past-last", 96),
            entry("positions", 380),
            entry("replacement-character", 100),
            entry("sampled", 2320),
            entry("sampled-indexes", 592),
            entry("sampled-steps", 836),
            entry("steps", 304),
            entry("surrogates", 128),
            entry("table-3-7", 2180),
            entry("truncation", 700),
            entry("utf16-indexes", 162)), Map.of());

    /** How often the suite at the pin asks each entry point, by the name {@link Entries} counts. */
    static final Map<String, Integer> ASKED = Map.ofEntries(
            entry("CodePoints.at(CharSequence, int)[CharBuffer]", 388),
            entry("CodePoints.at(CharSequence, int)[Recording]", 388),
            entry("CodePoints.at(CharSequence, int)[StringBuilder]", 388),
            entry("CodePoints.at(CharSequence, int)[String]", 388),
            entry("CodePoints.at(CharSequence, int, int)[CharBuffer]", 352),
            entry("CodePoints.at(CharSequence, int, int)[Recording]", 352),
            entry("CodePoints.at(CharSequence, int, int)[StringBuilder]", 352),
            entry("CodePoints.at(CharSequence, int, int)[String]", 352),
            entry("CodePoints.before(CharSequence, int)[CharBuffer]", 388),
            entry("CodePoints.before(CharSequence, int)[Recording]", 388),
            entry("CodePoints.before(CharSequence, int)[StringBuilder]", 388),
            entry("CodePoints.before(CharSequence, int)[String]", 388),
            entry("CodePoints.before(CharSequence, int, int)[CharBuffer]", 352),
            entry("CodePoints.before(CharSequence, int, int)[Recording]", 352),
            entry("CodePoints.before(CharSequence, int, int)[StringBuilder]", 352),
            entry("CodePoints.before(CharSequence, int, int)[String]", 352),
            entry("CodePoints.index(ByteBuffer, int)[direct]", 427),
            entry("CodePoints.index(ByteBuffer, int)[heap]", 427),
            entry("CodePoints.index(ByteBuffer, int)[read-only]", 427),
            entry("CodePoints.index(ByteBuffer, int)[sliced]", 427),
            entry("CodePoints.index(ByteBuffer, int, int, int)[direct]", 427),
            entry("CodePoints.index(ByteBuffer, int, int, int)[heap]", 427),
            entry("CodePoints.index(ByteBuffer, int, int, int)[read-only]", 427),
            entry("CodePoints.index(ByteBuffer, int, int, int)[sliced]", 427),
            entry("CodePoints.index(CharSequence, int)[CharBuffer]", 279),
            entry("CodePoints.index(CharSequence, int)[Recording]", 279),
            entry("CodePoints.index(CharSequence, int)[StringBuilder]", 279),
            entry("CodePoints.index(CharSequence, int)[String]", 279),
            entry("CodePoints.index(CharSequence, int, int, int)[CharBuffer]", 274),
            entry("CodePoints.index(CharSequence, int, int, int)[Recording]", 274),
            entry("CodePoints.index(CharSequence, int, int, int)[StringBuilder]", 274),
            entry("CodePoints.index(CharSequence, int, int, int)[String]", 274),
            entry("CodePoints.index(byte[], int)[byte[]]", 433),
            entry("CodePoints.index(byte[], int, int, int)[byte[]]", 427),
            entry("CodePoints.isLongerThan(ByteBuffer, int, int, long)[direct]", 608),
            entry("CodePoints.isLongerThan(ByteBuffer, int, int, long)[heap]", 608),
            entry("CodePoints.isLongerThan(ByteBuffer, int, int, long)[read-only]", 608),
            entry("CodePoints.isLongerThan(ByteBuffer, int, int, long)[sliced]", 608),
            entry("CodePoints.isLongerThan(ByteBuffer, long)[direct]", 608),
            entry("CodePoints.isLongerThan(ByteBuffer, long)[heap]", 608),
            entry("CodePoints.isLongerThan(ByteBuffer, long)[read-only]", 608),
            entry("CodePoints.isLongerThan(ByteBuffer, long)[sliced]", 608),
            entry("CodePoints.isLongerThan(CharSequence, int, int, long)[CharBuffer]", 591),
            entry("CodePoints.isLongerThan(CharSequence, int, int, long)[Recording]", 591),
            entry("CodePoints.isLongerThan(CharSequence, int, int, long)[StringBuilder]", 591),
            entry("CodePoints.isLongerThan(CharSequence, int, int, long)[String]", 591),
            entry("CodePoints.isLongerThan(CharSequence, long)[CharBuffer]", 591),
            entry("CodePoints.isLongerThan(CharSequence, long)[Recording]", 591),
            entry("CodePoints.isLongerThan(CharSequence, long)[StringBuilder]", 591),
            entry("CodePoints.isLongerThan(CharSequence, long)[String]", 591),
            entry("CodePoints.isLongerThan(byte[], int, int, long)[byte[]]", 608),
            entry("CodePoints.isLongerThan(byte[], long)[byte[]]", 608),
            entry("CodePoints.isShorterThan(ByteBuffer, int, int, long)[direct]", 608),
            entry("CodePoints.isShorterThan(ByteBuffer, int, int, long)[heap]", 608),
            entry("CodePoints.isShorterThan(ByteBuffer, int, int, long)[read-only]", 608),
            entry("CodePoints.isShorterThan(ByteBuffer, int, int, long)[sliced]", 608),
            entry("CodePoints.isShorterThan(ByteBuffer, long)[direct]", 608),
            entry("CodePoints.isShorterThan(ByteBuffer, long)[heap]", 608),
            entry("CodePoints.isShorterThan(ByteBuffer, long)[read-only]", 608),
            entry("CodePoints.isShorterThan(ByteBuffer, long)[sliced]", 608),
            entry("CodePoints.isShorterThan(CharSequence, int, int, long)[CharBuffer]", 591),
            entry("CodePoints.isShorterThan(CharSequence, int, int, long)[Recording]", 591),
            entry("CodePoints.isShorterThan(CharSequence, int, int, long)[StringBuilder]", 591),
            entry("CodePoints.isShorterThan(CharSequence, int, int, long)[String]", 591),
            entry("CodePoints.isShorterThan(CharSequence, long)[CharBuffer]", 591),
            entry("CodePoints.isShorterThan(CharSequence, long)[Recording]", 591),
            entry("CodePoints.isShorterThan(CharSequence, long)[StringBuilder]", 591),
            entry("CodePoints.isShorterThan(CharSequence, long)[String]", 591),
            entry("CodePoints.isShorterThan(byte[], int, int, long)[byte[]]", 608),
            entry("CodePoints.isShorterThan(byte[], long)[byte[]]", 608),
            entry("CodePoints.length(ByteBuffer)[direct]", 1_297),
            entry("CodePoints.length(ByteBuffer)[heap]", 1_297),
            entry("CodePoints.length(ByteBuffer)[read-only]", 1_297),
            entry("CodePoints.length(ByteBuffer)[sliced]", 1_297),
            entry("CodePoints.length(ByteBuffer, int, int)[direct]", 1_297),
            entry("CodePoints.length(ByteBuffer, int, int)[heap]", 1_297),
            entry("CodePoints.length(ByteBuffer, int, int)[read-only]", 1_297),
            entry("CodePoints.length(ByteBuffer, int, int)[sliced]", 1_297),
            entry("CodePoints.length(CharSequence)[CharBuffer]", 533),
            entry("CodePoints.length(CharSequence)[Recording]", 533),
            entry("CodePoints.length(CharSequence)[StringBuilder]", 533),
            entry("CodePoints.length(CharSequence)[String]", 533),
            entry("CodePoints.length(CharSequence, int, int)[CharBuffer]", 533),
            entry("CodePoints.length(CharSequence, int, int)[Recording]", 533),
            entry("CodePoints.length(CharSequence, int, int)[StringBuilder]", 533),
            entry("CodePoints.length(CharSequence, int, int)[String]", 533),
            entry("CodePoints.length(byte[])[byte[]]", 1_297),
            entry("CodePoints.length(byte[], int, int)[byte[]]", 1_297),
            entry("CodePoints.name(int)", 33),
            entry("CodePoints.next(CharSequence, int)[CharBuffer]", 388),
            entry("CodePoints.next(CharSequence, int)[Recording]", 388),
            entry("CodePoints.next(CharSequence, int)[StringBuilder]", 388),
            entry("CodePoints.next(CharSequence, int)[String]", 388),
            entry("CodePoints.next(CharSequence, int, int)[CharBuffer]", 352),
            entry("CodePoints.next(CharSequence, int, int)[Recording]", 352),
            entry("CodePoints.next(CharSequence, int, int)[StringBuilder]", 352),
            entry("CodePoints.next(CharSequence, int, int)[String]", 352),
            entry("CodePoints.previous(CharSequence, int)[CharBuffer]", 388),
            entry("CodePoints.previous(CharSequence, int)[Recording]", 388),
            entry("CodePoints.previous(CharSequence, int)[StringBuilder]", 388),
            entry("CodePoints.previous(CharSequence, int)[String]", 388),
            entry("CodePoints.previous(CharSequence, int, int)[CharBuffer]", 352),
            entry("CodePoints.previous(CharSequence, int, int)[Recording]", 352),
            entry("CodePoints.previous(CharSequence, int, int)[StringBuilder]", 352),
            entry("CodePoints.previous(CharSequence, int, int)[String]", 352),
            entry("Quote.escape(ByteBuffer)[direct]", 234),
            entry("Quote.escape(ByteBuffer)[heap]", 234),
            entry("Quote.escape(ByteBuffer)[read-only]", 234),
            entry("Quote.escape(ByteBuffer)[sliced]", 234),
            entry("Quote.escape(ByteBuffer, int, int)[direct]", 234),
            entry("Quote.escape(ByteBuffer, int, int)[heap]", 234),
            entry("Quote.escape(ByteBuffer, int, int)[read-only]", 234),
            entry("Quote.escape(ByteBuffer, int, int)[sliced]", 234),
            entry("Quote.escape(CharSequence)[CharBuffer]", 235),
            entry("Quote.escape(CharSequence)[Recording]", 235),
            entry("Quote.escape(CharSequence)[StringBuilder]", 235),
            entry("Quote.escape(CharSequence)[String]", 235),
            entry("Quote.escape(CharSequence, int, int)[CharBuffer]", 235),
            entry("Quote.escape(CharSequence, int, int)[Recording]", 235),
            entry("Quote.escape(CharSequence, int, int)[StringBuilder]", 235),
            entry("Quote.escape(CharSequence, int, int)[String]", 235),
            entry("Quote.escape(byte[])[byte[]]", 234),
            entry("Quote.escape(byte[], int, int)[byte[]]", 234),
            entry("Quote.of(ByteBuffer)[direct]", 251),
            entry("Quote.of(ByteBuffer)[heap]", 251),
            entry("Quote.of(ByteBuffer)[read-only]", 251),
            entry("Quote.of(ByteBuffer)[sliced]", 251),
            entry("Quote.of(ByteBuffer, int, int)[direct]", 251),
            entry("Quote.of(ByteBuffer, int, int)[heap]", 251),
            entry("Quote.of(ByteBuffer, int, int)[read-only]", 251),
            entry("Quote.of(ByteBuffer, int, int)[sliced]", 251),
            entry("Quote.of(CharSequence)[CharBuffer]", 259),
            entry("Quote.of(CharSequence)[Recording]", 259),
            entry("Quote.of(CharSequence)[StringBuilder]", 259),
            entry("Quote.of(CharSequence)[String]", 259),
            entry("Quote.of(CharSequence, int, int)[CharBuffer]", 259),
            entry("Quote.of(CharSequence, int, int)[Recording]", 259),
            entry("Quote.of(CharSequence, int, int)[StringBuilder]", 259),
            entry("Quote.of(CharSequence, int, int)[String]", 259),
            entry("Quote.of(byte[])[byte[]]", 251),
            entry("Quote.of(byte[], int, int)[byte[]]", 251),
            entry("Utf16.index(CharSequence, int)[CharBuffer]", 245),
            entry("Utf16.index(CharSequence, int)[Recording]", 245),
            entry("Utf16.index(CharSequence, int)[StringBuilder]", 245),
            entry("Utf16.index(CharSequence, int)[String]", 245),
            entry("Utf16.index(CharSequence, int, int, int)[CharBuffer]", 245),
            entry("Utf16.index(CharSequence, int, int, int)[Recording]", 245),
            entry("Utf16.index(CharSequence, int, int, int)[StringBuilder]", 245),
            entry("Utf16.index(CharSequence, int, int, int)[String]", 245),
            entry("Utf16.length(ByteBuffer)[direct]", 1_298),
            entry("Utf16.length(ByteBuffer)[heap]", 1_298),
            entry("Utf16.length(ByteBuffer)[read-only]", 1_298),
            entry("Utf16.length(ByteBuffer)[sliced]", 1_298),
            entry("Utf16.length(ByteBuffer, int, int)[direct]", 1_298),
            entry("Utf16.length(ByteBuffer, int, int)[heap]", 1_298),
            entry("Utf16.length(ByteBuffer, int, int)[read-only]", 1_298),
            entry("Utf16.length(ByteBuffer, int, int)[sliced]", 1_298),
            entry("Utf16.length(byte[])[byte[]]", 1_298),
            entry("Utf16.length(byte[], int, int)[byte[]]", 1_298),
            entry("Utf16.loneSurrogateIndex(CharSequence)[CharBuffer]", 243),
            entry("Utf16.loneSurrogateIndex(CharSequence)[Recording]", 243),
            entry("Utf16.loneSurrogateIndex(CharSequence)[StringBuilder]", 243),
            entry("Utf16.loneSurrogateIndex(CharSequence)[String]", 243),
            entry("Utf16.loneSurrogateIndex(CharSequence, int, int)[CharBuffer]", 243),
            entry("Utf16.loneSurrogateIndex(CharSequence, int, int)[Recording]", 243),
            entry("Utf16.loneSurrogateIndex(CharSequence, int, int)[StringBuilder]", 243),
            entry("Utf16.loneSurrogateIndex(CharSequence, int, int)[String]", 243),
            entry("Utf8.check(ByteBuffer)[direct]", 2_516),
            entry("Utf8.check(ByteBuffer)[heap]", 2_516),
            entry("Utf8.check(ByteBuffer)[read-only]", 2_516),
            entry("Utf8.check(ByteBuffer)[sliced]", 2_516),
            entry("Utf8.check(ByteBuffer, int, int)[direct]", 2_516),
            entry("Utf8.check(ByteBuffer, int, int)[heap]", 2_516),
            entry("Utf8.check(ByteBuffer, int, int)[read-only]", 2_516),
            entry("Utf8.check(ByteBuffer, int, int)[sliced]", 2_516),
            entry("Utf8.check(byte[])[byte[]]", 2_516),
            entry("Utf8.check(byte[], int, int)[byte[]]", 2_516),
            entry("Utf8.decode(ByteBuffer)[direct]", 2_516),
            entry("Utf8.decode(ByteBuffer)[heap]", 2_516),
            entry("Utf8.decode(ByteBuffer)[read-only]", 2_516),
            entry("Utf8.decode(ByteBuffer)[sliced]", 2_516),
            entry("Utf8.decode(ByteBuffer, int, int)[direct]", 2_516),
            entry("Utf8.decode(ByteBuffer, int, int)[heap]", 2_516),
            entry("Utf8.decode(ByteBuffer, int, int)[read-only]", 2_516),
            entry("Utf8.decode(ByteBuffer, int, int)[sliced]", 2_516),
            entry("Utf8.decode(byte[])[byte[]]", 2_516),
            entry("Utf8.decode(byte[], int, int)[byte[]]", 2_516),
            entry("Utf8.index(ByteBuffer, int)[direct]", 272),
            entry("Utf8.index(ByteBuffer, int)[heap]", 272),
            entry("Utf8.index(ByteBuffer, int)[read-only]", 272),
            entry("Utf8.index(ByteBuffer, int)[sliced]", 272),
            entry("Utf8.index(ByteBuffer, int, int, int)[direct]", 272),
            entry("Utf8.index(ByteBuffer, int, int, int)[heap]", 272),
            entry("Utf8.index(ByteBuffer, int, int, int)[read-only]", 272),
            entry("Utf8.index(ByteBuffer, int, int, int)[sliced]", 272),
            entry("Utf8.index(byte[], int)[byte[]]", 272),
            entry("Utf8.index(byte[], int, int, int)[byte[]]", 272),
            entry("Utf8.isLongerThan(CharSequence, int, int, long)[CharBuffer]", 434),
            entry("Utf8.isLongerThan(CharSequence, int, int, long)[Recording]", 434),
            entry("Utf8.isLongerThan(CharSequence, int, int, long)[StringBuilder]", 434),
            entry("Utf8.isLongerThan(CharSequence, int, int, long)[String]", 434),
            entry("Utf8.isLongerThan(CharSequence, long)[CharBuffer]", 434),
            entry("Utf8.isLongerThan(CharSequence, long)[Recording]", 434),
            entry("Utf8.isLongerThan(CharSequence, long)[StringBuilder]", 434),
            entry("Utf8.isLongerThan(CharSequence, long)[String]", 434),
            entry("Utf8.isShorterThan(CharSequence, int, int, long)[CharBuffer]", 434),
            entry("Utf8.isShorterThan(CharSequence, int, int, long)[Recording]", 434),
            entry("Utf8.isShorterThan(CharSequence, int, int, long)[StringBuilder]", 434),
            entry("Utf8.isShorterThan(CharSequence, int, int, long)[String]", 434),
            entry("Utf8.isShorterThan(CharSequence, long)[CharBuffer]", 434),
            entry("Utf8.isShorterThan(CharSequence, long)[Recording]", 434),
            entry("Utf8.isShorterThan(CharSequence, long)[StringBuilder]", 434),
            entry("Utf8.isShorterThan(CharSequence, long)[String]", 434),
            entry("Utf8.isValid(ByteBuffer)[direct]", 1_322),
            entry("Utf8.isValid(ByteBuffer)[heap]", 1_322),
            entry("Utf8.isValid(ByteBuffer)[read-only]", 1_322),
            entry("Utf8.isValid(ByteBuffer)[sliced]", 1_322),
            entry("Utf8.isValid(ByteBuffer, int, int)[direct]", 1_322),
            entry("Utf8.isValid(ByteBuffer, int, int)[heap]", 1_322),
            entry("Utf8.isValid(ByteBuffer, int, int)[read-only]", 1_322),
            entry("Utf8.isValid(ByteBuffer, int, int)[sliced]", 1_322),
            entry("Utf8.isValid(byte[])[byte[]]", 1_322),
            entry("Utf8.isValid(byte[], int, int)[byte[]]", 1_322),
            entry("Utf8.length(CharSequence)[CharBuffer]", 123),
            entry("Utf8.length(CharSequence)[Recording]", 123),
            entry("Utf8.length(CharSequence)[StringBuilder]", 123),
            entry("Utf8.length(CharSequence)[String]", 123),
            entry("Utf8.length(CharSequence, int, int)[CharBuffer]", 123),
            entry("Utf8.length(CharSequence, int, int)[Recording]", 123),
            entry("Utf8.length(CharSequence, int, int)[StringBuilder]", 123),
            entry("Utf8.length(CharSequence, int, int)[String]", 123),
            entry("Utf8.read(ByteBuffer, Utf8Value, Utf8Refusal)[direct]@throwing", 2_516),
            entry("Utf8.read(ByteBuffer, Utf8Value, Utf8Refusal)[direct]@told", 2_516),
            entry("Utf8.read(ByteBuffer, Utf8Value, Utf8Refusal)[heap]@throwing", 2_516),
            entry("Utf8.read(ByteBuffer, Utf8Value, Utf8Refusal)[heap]@told", 2_516),
            entry("Utf8.read(ByteBuffer, Utf8Value, Utf8Refusal)[read-only]@throwing", 2_516),
            entry("Utf8.read(ByteBuffer, Utf8Value, Utf8Refusal)[read-only]@told", 2_516),
            entry("Utf8.read(ByteBuffer, Utf8Value, Utf8Refusal)[sliced]@throwing", 2_516),
            entry("Utf8.read(ByteBuffer, Utf8Value, Utf8Refusal)[sliced]@told", 2_516),
            entry("Utf8.read(ByteBuffer, int, int, Utf8Value, Utf8Refusal)[direct]@throwing", 2_516),
            entry("Utf8.read(ByteBuffer, int, int, Utf8Value, Utf8Refusal)[direct]@told", 2_516),
            entry("Utf8.read(ByteBuffer, int, int, Utf8Value, Utf8Refusal)[heap]@throwing", 2_516),
            entry("Utf8.read(ByteBuffer, int, int, Utf8Value, Utf8Refusal)[heap]@told", 2_516),
            entry("Utf8.read(ByteBuffer, int, int, Utf8Value, Utf8Refusal)[read-only]@throwing", 2_516),
            entry("Utf8.read(ByteBuffer, int, int, Utf8Value, Utf8Refusal)[read-only]@told", 2_516),
            entry("Utf8.read(ByteBuffer, int, int, Utf8Value, Utf8Refusal)[sliced]@throwing", 2_516),
            entry("Utf8.read(ByteBuffer, int, int, Utf8Value, Utf8Refusal)[sliced]@told", 2_516),
            entry("Utf8.read(byte[], Utf8Value, Utf8Refusal)[byte[]]@throwing", 2_516),
            entry("Utf8.read(byte[], Utf8Value, Utf8Refusal)[byte[]]@told", 2_516),
            entry("Utf8.read(byte[], int, int, Utf8Value, Utf8Refusal)[byte[]]@throwing", 2_516),
            entry("Utf8.read(byte[], int, int, Utf8Value, Utf8Refusal)[byte[]]@told", 2_516));

    @TestFactory
    List<DynamicTest> everyCaseOfTheHubsSuiteHolds() {
        return tests(HubSuite.casesDirectory(HUB), COUNTS, ASKED, HubVectorsTest::judge);
    }

    // ---- The entry point ----

    /**
     * The suite's tests, of the suite in {@code cases}, each case judged by {@code judge}, and last tests holding the
     * README's own sections to the reader's, the count of each entry point asked over the suite to {@code asked} where
     * it is given, and the cases judged through the reader's own faults to the cases run. The reader's own tests give
     * it a planted suite and a judge of their own.
     */
    static List<DynamicTest> tests(Path cases, Counts counts, Map<String, Integer> asked, Judge judge) {
        Tally.reset();
        Entries.reset();
        List<DynamicTest> tests = new ArrayList<>(HubSuite.tests(cases, HUB, FORMATS, HubVectorsTest::marks, LACKS,
                counts, judge));
        tests.add(DynamicTest.dynamicTest("the README's own sections", () -> {
            List<String> faults = readme(read(cases.resolve("README.md")));
            assertEquals(List.of(), faults, String.join("\n", faults));
        }));
        if (asked != null) {
            tests.add(DynamicTest.dynamicTest("the entry points asked", () -> asked(asked)));
        }
        tests.add(DynamicTest.dynamicTest("the reader's own tallies", () -> assertEquals(counts.total(),
                Tally.judged(), "fault of the reader: the cases judged through the reader's own faults, against the"
                        + " cases run")));
        return tests;
    }

    private static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Holds each entry point's count over the suite to {@code expected}: every one asked, each as often. */
    static void asked(Map<String, Integer> expected) {
        assertEquals(new TreeMap<>(expected), new TreeMap<>(Entries.counted()), "fault of the reader: the count of"
                + " each entry point asked over the suite, against the suite's at the pin");
        assertEquals(new TreeSet<>(Entries.NAMES), Entries.bases(expected.keySet()),
                "fault of the reader: an entry point never asked");
    }

    /** The cases judged through the reader's own faults, over the suite the entry point last began. */
    static final class Tally {
        private static int judged;

        private Tally() {
        }

        static synchronized void reset() {
            judged = 0;
        }

        static synchronized void add() {
            judged++;
        }

        static synchronized int judged() {
            return judged;
        }
    }

    /**
     * The capabilities of the hub's own a case marks, as the README's The capabilities states them: {@code utf16_steps}
     * of every case of the four steps, {@code first_lone_surrogate} of every case of {@code first-lone-surrogate}, and
     * {@code negative_options} of every case with an option below 0.
     */
    static List<String> marks(Case c) {
        List<String> marks = new ArrayList<>();
        if (STEPS.contains(c.format())) {
            marks.add("utf16_steps");
        }
        if (c.format().equals("first-lone-surrogate")) {
            marks.add("first_lone_surrogate");
        }
        if (c.options() != null && c.options().values().stream()
                .anyMatch(v -> v instanceof BigInteger n && n.signum() < 0)) {
            marks.add("negative_options");
        }
        return marks;
    }

    // ---- The README's own sections ----

    /** The sections of the README the reader reads, each of which stands exactly once. */
    static final List<String> HEADINGS = List.of("The formats", "The options", "The reasons", "The writer's reasons",
            "The writer's options", "The limits", "The capabilities");

    private static final Pattern ROW = Pattern.compile("(?m)^\\| `([A-Za-z0-9_-]+)` \\|(.*)\\|\\s*$");
    private static final Pattern QUOTED = Pattern.compile("`([a-z0-9-]+)`");

    /** The text of the README's section under {@code ## heading}, or null where it has none. */
    private static String section(String readme, String heading) {
        int from = readme.indexOf("\n## " + heading + "\n");
        if (from < 0) {
            return null;
        }
        int to = readme.indexOf("\n## ", from + 1);
        return readme.substring(from, to < 0 ? readme.length() : to);
    }

    /**
     * The rows of the section's tables whose first cell is in backquotes, in order, each its first cell and the cells
     * after: a first cell may stand in more than one row, as an option of several formats does.
     */
    private static List<Map.Entry<String, List<String>>> rows(String section) {
        List<Map.Entry<String, List<String>>> rows = new ArrayList<>();
        for (Matcher m = ROW.matcher(section == null ? "" : section); m.find(); ) {
            rows.add(entry(m.group(1), Stream.of(m.group(2).split("\\|")).map(String::strip).toList()));
        }
        return rows;
    }

    /**
     * Where the README's own sections part from this reader: its writer's reasons, writer's options and limits, which
     * are none, by the one sentence of each; the formats, and whether each reads a text and octets; each format's
     * options; each reason, and whether it names an index; and the sections of a write's bounds, which a library that
     * writes nothing has none of. Each section the reader reads stands exactly once, since a second of the same name
     * would go unread.
     */
    static List<String> readme(String readme) {
        List<String> faults = new ArrayList<>();
        for (String heading : HEADINGS) {
            int times = 0;
            for (int at = readme.indexOf("\n## " + heading + "\n"); at >= 0;
                 at = readme.indexOf("\n## " + heading + "\n", at + 1)) {
                times++;
            }
            if (times != 1) {
                faults.add("fault of the suite: its README " + (times == 0 ? "has no section " + heading
                        : "gives the section " + heading + " " + times + " times") + ", and the reader reads it once");
            }
        }
        for (String[] none : List.of(
                new String[] {"The writer's reasons", "No format of this library has a writer's reason."},
                new String[] {"The writer's options", "No option of this library is a writer's."},
                new String[] {"The limits", "No refusal of this library is a limit."})) {
            String text = section(readme, none[0]);
            // A section absent is the fault above.
            if (text != null && (!text.contains("\n" + none[1] + "\n") || ROW.matcher(text).find())) {
                faults.add("fault of the suite or of the reader: the README's " + none[0] + " are not \"" + none[1]
                        + "\", and the reader's are none");
            }
        }
        for (String heading : List.of("The bounds of a run of digits", "The bounds of a text's exact value",
                "The constraints no write breaks")) {
            if (section(readme, heading) != null) {
                faults.add("fault of the suite or of the reader: the README has a section " + heading + ", and no"
                        + " format of the reader writes");
            }
        }
        for (Map.Entry<String, Format> format : FORMATS.entrySet()) {
            Format f = format.getValue();
            if (f.writes() || !f.constraints().isEmpty() || !f.writerReasons().isEmpty()
                    || !f.writerOptions().isEmpty()) {
                faults.add("fault of the reader: its format " + format.getKey() + " writes, or is refused for a"
                        + " constraint, and the README's are none");
            }
        }
        Map<String, String> reads = new TreeMap<>();
        rows(section(readme, "The formats")).forEach(row -> reads.put(row.getKey(), row.getValue().size() < 2 ? ""
                : row.getValue().get(1)));
        Map<String, String> ours = new TreeMap<>();
        FORMATS.keySet().forEach(format -> ours.put(format, READS_TEXT.contains(format)
                ? READS_OCTETS.contains(format) ? "a text, and octets" : "a text alone"
                : READS_OCTETS.contains(format) ? "octets alone" : "no text: the option alone"));
        if (!reads.equals(ours)) {
            faults.add("fault of the suite or of the reader: the README's formats read " + reads + ", and the"
                    + " reader's " + ours);
        }
        Map<String, Set<String>> options = new TreeMap<>();
        rows(section(readme, "The options")).forEach(row -> {
            for (Matcher m = QUOTED.matcher(row.getValue().isEmpty() ? "" : row.getValue().get(0)); m.find(); ) {
                options.computeIfAbsent(m.group(1), k -> new TreeSet<>()).add(row.getKey());
            }
        });
        Map<String, Set<String>> taken = new TreeMap<>();
        FORMATS.forEach((format, f) -> {
            if (!f.options().isEmpty()) {
                taken.put(format, new TreeSet<>(f.options()));
            }
        });
        if (!options.equals(taken)) {
            faults.add("fault of the suite or of the reader: the README's options are " + options + ", and the"
                    + " reader's " + taken);
        }
        Map<String, Boolean> reasons = new TreeMap<>();
        rows(section(readme, "The reasons")).forEach(row -> reasons.put(row.getKey(), !row.getValue().isEmpty()
                && !row.getValue().get(row.getValue().size() - 1).startsWith("none")));
        Map<String, Boolean> named = new TreeMap<>();
        FORMATS.values().forEach(f -> named.putAll(f.reasons()));
        if (!reasons.equals(named)) {
            faults.add("fault of the suite or of the reader: the README's reasons, each whether it names an index,"
                    + " are " + reasons + ", and the reader's " + named);
        }
        return faults;
    }

    // ---- A case's judgement, held to the reader's own faults ----

    /** What the judgement of one case found. */
    static final class Judging {
        final List<String> differences = new ArrayList<>();
    }

    static List<String> judge(Case c) {
        return judge(c, () -> judgeCase(c));
    }

    /**
     * {@code judgement} of {@code c}, held to every entry point the port has for the case, each as often as the case's
     * shape asks it; and counted in the reader's tally.
     */
    static List<String> judge(Case c, Supplier<Judging> judgement) {
        Entries.begin();
        Judging j;
        Map<String, Integer> asked;
        try {
            j = judgement.get();
        } finally {
            asked = Entries.end();
        }
        List<String> differences = new ArrayList<>(j.differences);
        Map<String, Integer> required = required(c);
        Set<String> names = new TreeSet<>(required.keySet());
        names.addAll(asked.keySet());
        for (String name : names) {
            int times = asked.getOrDefault(name, 0);
            int wanted = required.getOrDefault(name, 0);
            if (times != wanted) {
                differences.add("fault of the reader: it asked " + name + " " + times + " times, where the case's shape"
                        + " asks it " + wanted);
            }
        }
        Tally.add();
        return differences;
    }

    /** The public forms each question that reads a text is asked through: whole, then of a range. */
    private static final Map<String, List<String>> OF_TEXT = Map.ofEntries(
            entry("code-points", forms("CodePoints.length", "CharSequence", "")),
            entry("utf8-octets", forms("Utf8.length", "CharSequence", "")),
            entry("code-points-more-than", forms("CodePoints.isLongerThan", "CharSequence", ", long")),
            entry("code-points-fewer-than", forms("CodePoints.isShorterThan", "CharSequence", ", long")),
            entry("utf8-octets-more-than", forms("Utf8.isLongerThan", "CharSequence", ", long")),
            entry("utf8-octets-fewer-than", forms("Utf8.isShorterThan", "CharSequence", ", long")),
            entry("first-lone-surrogate", forms("Utf16.loneSurrogateIndex", "CharSequence", "")),
            entry("quotation", forms("Quote.of", "CharSequence", "")),
            entry("escape", forms("Quote.escape", "CharSequence", "")),
            entry("utf16-index-of-code-point", forms("Utf16.index", "CharSequence", ", int")),
            entry("code-point-index-of-utf16", forms("CodePoints.index", "CharSequence", ", int")),
            entry("code-point-at", List.of("CodePoints.at(CharSequence, int)", "CodePoints.at(CharSequence, int, int)")),
            entry("code-point-before", List.of("CodePoints.before(CharSequence, int)",
                    "CodePoints.before(CharSequence, int, int)")),
            entry("next-code-point-index", List.of("CodePoints.next(CharSequence, int)",
                    "CodePoints.next(CharSequence, int, int)")),
            entry("previous-code-point-index", List.of("CodePoints.previous(CharSequence, int)",
                    "CodePoints.previous(CharSequence, int, int)")));

    /**
     * The public forms each question that reads octets is asked through, of {@code %s}, a {@code byte[]} or a
     * {@code ByteBuffer}: in pairs, whole then of a range, a read through a refusal with its site.
     */
    private static final Map<String, List<String>> OF_OCTETS = Map.ofEntries(
            entry("code-points", forms("CodePoints.length", "%s", "")),
            entry("utf16-units", forms("Utf16.length", "%s", "")),
            entry("code-points-more-than", forms("CodePoints.isLongerThan", "%s", ", long")),
            entry("code-points-fewer-than", forms("CodePoints.isShorterThan", "%s", ", long")),
            entry("utf8-text", Stream.of(forms("Utf8.decode", "%s", ""), forms("Utf8.check", "%s", ""),
                    forms("Utf8.isValid", "%s", ""), reads("told"), reads("throwing")).flatMap(List::stream).toList()),
            entry("utf8-maximal-subpart", Stream.of(forms("Utf8.decode", "%s", ""), forms("Utf8.check", "%s", ""),
                    reads("told"), reads("throwing")).flatMap(List::stream).toList()),
            entry("quotation", forms("Quote.of", "%s", "")),
            entry("escape", forms("Quote.escape", "%s", "")),
            entry("octet-index-of-code-point", forms("Utf8.index", "%s", ", int")),
            entry("code-point-index-of-octet", forms("CodePoints.index", "%s", ", int")));

    private static List<String> forms(String method, String of, String after) {
        return List.of(method + "(" + of + after + ")", method + "(" + of + ", int, int" + after + ")");
    }

    private static List<String> reads(String site) {
        return List.of("Utf8.read(%s, Utf8Value, Utf8Refusal)@" + site,
                "Utf8.read(%s, int, int, Utf8Value, Utf8Refusal)@" + site);
    }

    /**
     * How often the case's shape asks each entry point, by the name {@link Entries} counts: of a text, each form of its
     * question, whole and of a range, of each host; of octets, each form, whole and of a range, of an array and of
     * each kind of buffer. A range read is asked only of an index that is one inside the larger text: a step's from 0
     * to the text's end, and a code-point index's of a UTF-16 unit or octet that an {@code int} holds.
     */
    static Map<String, Integer> required(Case c) {
        Map<String, Integer> required = new TreeMap<>();
        if (c.format().equals("code-point-name")) {
            required.put("CodePoints.name(int)", 1);
            return required;
        }
        Object option = c.option("index");
        int index = option == null ? 0 : HubSuite.integer(option);
        if (c.input() != null && READS_TEXT.contains(c.format())) {
            List<String> forms = OF_TEXT.get(c.format());
            boolean ranged = STEPS.contains(c.format()) ? within(BEFORE.length(), BEFORE.length() + c.input().length(),
                    index) : !c.format().equals("code-point-index-of-utf16") || fits(BEFORE.length(), index);
            for (String host : TEXT_HOSTS) {
                required.merge(Entries.named(forms.get(0), host, null), 1, Integer::sum);
                if (ranged) {
                    required.merge(Entries.named(forms.get(1), host, null), 1, Integer::sum);
                }
            }
        }
        boolean octets = c.octets() != null || c.input() != null && READS_OCTETS.contains(c.format())
                && StandardCharsets.UTF_8.newEncoder().canEncode(c.input());
        if (octets && READS_OCTETS.contains(c.format())) {
            boolean fits = !c.format().equals("code-point-index-of-octet") || fits(OCTETS_BEFORE.length, index);
            List<String> forms = OF_OCTETS.get(c.format());
            for (int i = 0; i < forms.size(); i++) {
                String[] form = forms.get(i).split("@");
                String site = form.length > 1 ? form[1] : null;
                // Of an array the whole form is asked of any index; of a buffer, whose index is absolute, only one of
                // the larger buffer an int holds.
                if (i % 2 == 0 || fits) {
                    required.merge(Entries.named(form[0].formatted("byte[]"), "byte[]", site), 1, Integer::sum);
                }
                if (fits) {
                    for (String host : BUFFER_HOSTS) {
                        required.merge(Entries.named(form[0].formatted("ByteBuffer"), host, site), 1, Integer::sum);
                    }
                }
            }
        }
        return required;
    }

    // ---- What one case is asked ----

    static Judging judgeCase(Case c) {
        Judging j = new Judging();
        if (c.format().equals("code-point-name")) {
            name(c, j);
            return j;
        }
        if (c.octets() != null) {
            octets(c, c.octets(), index -> index, j);
            return j;
        }
        String text = c.input();
        if (text == null) {
            j.differences.add("the case holds no input, and its format reads one");
            return j;
        }
        boolean asked = false;
        if (READS_TEXT.contains(c.format())) {
            text(c, text, j);
            asked = true;
        }
        if (READS_OCTETS.contains(c.format()) && StandardCharsets.UTF_8.newEncoder().canEncode(text)) {
            octets(c, text.getBytes(StandardCharsets.UTF_8), index -> Case.utf8(text, index), j);
            asked = true;
        }
        if (!asked) {
            j.differences.add("no read of the port asks it: " + c.format() + " reads octets alone, and the input holds a"
                    + " lone surrogate");
        }
        return j;
    }

    private static void name(Case c, Judging j) {
        int codePoint = HubSuite.integer(c.option("code_point"));
        String answered;
        try {
            answered = shown(OfCodePoints.name(codePoint));
        } catch (RuntimeException e) {
            // The class itself: a Utf8SyntaxException is an IllegalArgumentException too.
            answered = e.getClass() == IllegalArgumentException.class ? "OUT_OF_RANGE" : "raised " + e;
        }
        if (!answered.equals(expected(c))) {
            j.differences.add("CodePoints.name(int) answered " + answered + ", expected " + expected(c));
        }
    }

    // A text

    /**
     * A recording of what a {@code CharSequence} was read at: the least and the most index read, and whether it was made
     * a {@code String} whole.
     */
    static final class Recording implements CharSequence {

        private final String text;
        private int least = Integer.MAX_VALUE;
        private int most = -1;
        private boolean whole;

        Recording(String text) {
            this.text = text;
        }

        private void note(int start, int end) {
            if (start < end) {
                least = Math.min(least, start);
                most = Math.max(most, end);
            }
        }

        @Override
        public int length() {
            return text.length();
        }

        @Override
        public char charAt(int index) {
            note(index, index + 1);
            return text.charAt(index);
        }

        @Override
        public CharSequence subSequence(int start, int end) {
            note(start, end);
            return text.substring(start, end);
        }

        @Override
        public String toString() {
            whole = true;
            note(0, text.length());
            return text;
        }

        /**
         * The faults of what was read, against the range {@code [from, to)} the case's text stands in: a read outside
         * it, and the whole made a {@code String} where the range is not the whole.
         */
        void judge(String question, int from, int to, List<String> differences) {
            if (most >= 0 && (least < from || most > to)) {
                differences.add(question + " read [" + least + ", " + most + "), outside its range [" + from + ", "
                        + to + ")");
            }
            if (whole && (from != 0 || to != text.length())) {
                differences.add(question + " made a String of the whole text, of a range [" + from + ", " + to + ")");
            }
        }
    }

    /** One text a question is asked of: the sequence, the range the case's text stands in, and its host. */
    record Given(CharSequence text, int from, int to, String host, boolean ranged) {

        /** The text {@code input}, whole or about {@link #BEFORE} and {@link #AFTER}, of {@code host}. */
        static Given of(String input, String host, boolean ranged) {
            String string = ranged ? BEFORE + input + AFTER : input;
            int from = ranged ? BEFORE.length() : 0;
            CharSequence text = switch (host) {
                case "String" -> string;
                case "StringBuilder" -> new StringBuilder(string);
                case "CharBuffer" -> CharBuffer.wrap(string);
                case "Recording" -> new Recording(string);
                default -> throw new IllegalArgumentException("no host " + host);
            };
            return new Given(text, from, from + input.length(), host, ranged);
        }

        String label(String method) {
            return method + "(" + host + (ranged ? ", a range" : "") + ")";
        }

        /** The faults of what a {@link Recording} read; none of another sequence. */
        void judge(String question, List<String> differences) {
            if (text instanceof Recording r) {
                r.judge(question, from, to, differences);
            }
        }
    }

    private static void text(Case c, String input, Judging j) {
        for (String host : TEXT_HOSTS) {
            Given whole = Given.of(input, host, false);
            Given range = Given.of(input, host, true);
            text(c, whole, range, j);
            whole.judge(whole.label(c.format()), j.differences);
            range.judge(range.label(c.format()), j.differences);
        }
    }

    private static void text(Case c, Given w, Given r, Judging j) {
        CharSequence whole = w.text();
        CharSequence range = r.text();
        int from = r.from();
        int to = r.to();
        switch (c.format()) {
            case "code-points" -> {
                ask(j, c, w.label("CodePoints.length"), () -> OfCodePoints.length(whole));
                ask(j, c, r.label("CodePoints.length"), () -> OfCodePoints.length(range, from, to));
            }
            case "utf8-octets" -> {
                ask(j, c, w.label("Utf8.length"), () -> OfUtf8.length(whole));
                ask(j, c, r.label("Utf8.length"), () -> OfUtf8.length(range, from, to));
            }
            case "code-points-more-than" -> {
                long max = HubSuite.longValue(c.option("max"));
                ask(j, c, w.label("CodePoints.isLongerThan"), () -> OfCodePoints.isLongerThan(whole, max));
                ask(j, c, r.label("CodePoints.isLongerThan"), () -> OfCodePoints.isLongerThan(range, from, to, max));
            }
            case "code-points-fewer-than" -> {
                long min = HubSuite.longValue(c.option("min"));
                ask(j, c, w.label("CodePoints.isShorterThan"), () -> OfCodePoints.isShorterThan(whole, min));
                ask(j, c, r.label("CodePoints.isShorterThan"), () -> OfCodePoints.isShorterThan(range, from, to, min));
            }
            case "utf8-octets-more-than" -> {
                long max = HubSuite.longValue(c.option("max"));
                ask(j, c, w.label("Utf8.isLongerThan"), () -> OfUtf8.isLongerThan(whole, max));
                ask(j, c, r.label("Utf8.isLongerThan"), () -> OfUtf8.isLongerThan(range, from, to, max));
            }
            case "utf8-octets-fewer-than" -> {
                long min = HubSuite.longValue(c.option("min"));
                ask(j, c, w.label("Utf8.isShorterThan"), () -> OfUtf8.isShorterThan(whole, min));
                ask(j, c, r.label("Utf8.isShorterThan"), () -> OfUtf8.isShorterThan(range, from, to, min));
            }
            case "first-lone-surrogate" -> {
                // The case's index counts code points, and Java's UTF-16 units; none is -1 in both.
                String text = c.input();
                String expected = c.accepted() instanceof Map<?, ?> found && found.get("index") != null
                        ? String.valueOf(Case.utf16(text, HubSuite.integer(found.get("index")))) : "-1";
                same(j, w.label("Utf16.loneSurrogateIndex"), expected, () -> OfUtf16.loneSurrogateIndex(whole));
                same(j, r.label("Utf16.loneSurrogateIndex"), expected, () -> {
                    int index = OfUtf16.loneSurrogateIndex(range, from, to);
                    return index < 0 ? index : index - from;
                });
            }
            case "quotation" -> {
                ask(j, c, w.label("Quote.of"), () -> OfQuote.of(whole));
                ask(j, c, r.label("Quote.of"), () -> OfQuote.of(range, from, to));
            }
            case "escape" -> {
                ask(j, c, w.label("Quote.escape"), () -> OfQuote.escape(whole));
                ask(j, c, r.label("Quote.escape"), () -> OfQuote.escape(range, from, to));
            }
            case "utf16-index-of-code-point" -> {
                int index = HubSuite.integer(c.option("index"));
                ask(j, c, w.label("Utf16.index"), () -> OfUtf16.index(whole, index));
                ask(j, c, r.label("Utf16.index"), () -> OfUtf16.index(range, from, to, index) - from);
            }
            case "code-point-index-of-utf16" -> {
                int index = HubSuite.integer(c.option("index"));
                ask(j, c, w.label("CodePoints.index"), () -> OfCodePoints.index(whole, index));
                if (fits(from, index)) {
                    ask(j, c, r.label("CodePoints.index"), () -> OfCodePoints.index(range, from, to, from + index));
                }
            }
            case "code-point-at" -> {
                int index = HubSuite.integer(c.option("index"));
                ask(j, c, w.label("CodePoints.at"), () -> OfCodePoints.at(whole, index));
                if (within(from, to, index)) {
                    ask(j, c, r.label("CodePoints.at"), () -> OfCodePoints.at(range, from + index, to));
                }
            }
            case "next-code-point-index" -> {
                int index = HubSuite.integer(c.option("index"));
                ask(j, c, w.label("CodePoints.next"), () -> OfCodePoints.next(whole, index));
                if (within(from, to, index)) {
                    ask(j, c, r.label("CodePoints.next"), () -> OfCodePoints.next(range, from + index, to) - from);
                }
            }
            case "code-point-before" -> {
                int index = HubSuite.integer(c.option("index"));
                ask(j, c, w.label("CodePoints.before"), () -> OfCodePoints.before(whole, index));
                if (within(from, to, index)) {
                    ask(j, c, r.label("CodePoints.before"), () -> OfCodePoints.before(range, from, from + index));
                }
            }
            case "previous-code-point-index" -> {
                int index = HubSuite.integer(c.option("index"));
                ask(j, c, w.label("CodePoints.previous"), () -> OfCodePoints.previous(whole, index));
                if (within(from, to, index)) {
                    ask(j, c, r.label("CodePoints.previous"),
                            () -> OfCodePoints.previous(range, from, from + index) - from);
                }
            }
            default -> throw new IllegalArgumentException("a text is asked no " + c.format());
        }
    }

    // Octets

    /** {@code octets} about {@link #OCTETS_BEFORE} and {@link #OCTETS_AFTER}. */
    static byte[] framed(byte[] octets) {
        byte[] framed = new byte[OCTETS_BEFORE.length + octets.length + OCTETS_AFTER.length];
        System.arraycopy(OCTETS_BEFORE, 0, framed, 0, OCTETS_BEFORE.length);
        System.arraycopy(octets, 0, framed, OCTETS_BEFORE.length, octets.length);
        System.arraycopy(OCTETS_AFTER, 0, framed, OCTETS_BEFORE.length + octets.length, OCTETS_AFTER.length);
        return framed;
    }

    /** {@code octets}, and {@code index}, which takes the case's index of a refusal to an index into them. */
    private static void octets(Case c, byte[] octets, IntUnaryOperator index, Judging j) {
        byte[] framed = framed(octets);
        int from = OCTETS_BEFORE.length;
        int to = from + octets.length;
        array(c, octets, framed, from, to, index, j);
        for (Buffer buffer : buffers(framed, from, to)) {
            buffer(c, buffer, from, to, index, j);
        }
    }

    private static void array(Case c, byte[] whole, byte[] range, int from, int to, IntUnaryOperator index,
                              Judging j) {
        String form = "byte[]";
        String at = "byte[], a range";
        int end = whole.length;
        switch (c.format()) {
            case "code-points" -> {
                ask(j, c, "CodePoints.length(" + form + ")", () -> OfCodePoints.length(whole));
                ask(j, c, "CodePoints.length(" + at + ")", () -> OfCodePoints.length(range, from, to));
            }
            case "utf16-units" -> {
                ask(j, c, "Utf16.length(" + form + ")", () -> OfUtf16.length(whole));
                ask(j, c, "Utf16.length(" + at + ")", () -> OfUtf16.length(range, from, to));
            }
            case "code-points-more-than" -> {
                long max = HubSuite.longValue(c.option("max"));
                ask(j, c, "CodePoints.isLongerThan(" + form + ")", () -> OfCodePoints.isLongerThan(whole, max));
                ask(j, c, "CodePoints.isLongerThan(" + at + ")",
                        () -> OfCodePoints.isLongerThan(range, from, to, max));
            }
            case "code-points-fewer-than" -> {
                long min = HubSuite.longValue(c.option("min"));
                ask(j, c, "CodePoints.isShorterThan(" + form + ")", () -> OfCodePoints.isShorterThan(whole, min));
                ask(j, c, "CodePoints.isShorterThan(" + at + ")",
                        () -> OfCodePoints.isShorterThan(range, from, to, min));
            }
            case "utf8-text" -> {
                IntUnaryOperator none = i -> i;
                IntUnaryOperator shift = i -> i - from;
                Handed all = new Handed(whole, 0, end);
                Handed part = new Handed(range, from, to);
                judged(j, c, index, "Utf8.decode(" + form + ")", false, all, none, () -> OfUtf8.decode(whole));
                judged(j, c, index, "Utf8.decode(" + at + ")", false, part, shift,
                        () -> OfUtf8.decode(range, from, to));
                judged(j, c, index, "Utf8.check(" + form + ")", false, all, none, checked(() -> OfUtf8.check(whole)));
                judged(j, c, index, "Utf8.check(" + at + ")", false, part, shift,
                        checked(() -> OfUtf8.check(range, from, to)));
                valid(j, c, "Utf8.isValid(" + form + ")", () -> OfUtf8.isValid(whole));
                valid(j, c, "Utf8.isValid(" + at + ")", () -> OfUtf8.isValid(range, from, to));
                judged(j, c, index, "Utf8.read(" + form + ", told)", true, all, none,
                        () -> OfUtf8.read(whole, decoded(), told()));
                judged(j, c, index, "Utf8.read(" + at + ", told)", true, part, shift,
                        () -> OfUtf8.read(range, from, to, decoded(), told()));
                judged(j, c, index, "Utf8.read(" + form + ", throwing)", false, all, none,
                        () -> OfUtf8.read(whole, decoded(), Utf8Refusal.throwing()));
                judged(j, c, index, "Utf8.read(" + at + ", throwing)", false, part, shift,
                        () -> OfUtf8.read(range, from, to, decoded(), Utf8Refusal.throwing()));
            }
            case "utf8-maximal-subpart" -> {
                Handed all = new Handed(whole, 0, end);
                Handed part = new Handed(range, from, to);
                subpart(j, c, "Utf8.decode(" + form + ")", false, all, () -> OfUtf8.decode(whole));
                subpart(j, c, "Utf8.decode(" + at + ")", false, part, () -> OfUtf8.decode(range, from, to));
                subpart(j, c, "Utf8.check(" + form + ")", false, all, checked(() -> OfUtf8.check(whole)));
                subpart(j, c, "Utf8.check(" + at + ")", false, part, checked(() -> OfUtf8.check(range, from, to)));
                subpart(j, c, "Utf8.read(" + form + ", told)", true, all, () -> OfUtf8.read(whole, decoded(), told()));
                subpart(j, c, "Utf8.read(" + at + ", told)", true, part,
                        () -> OfUtf8.read(range, from, to, decoded(), told()));
                subpart(j, c, "Utf8.read(" + form + ", throwing)", false, all,
                        () -> OfUtf8.read(whole, decoded(), Utf8Refusal.throwing()));
                subpart(j, c, "Utf8.read(" + at + ", throwing)", false, part,
                        () -> OfUtf8.read(range, from, to, decoded(), Utf8Refusal.throwing()));
            }
            case "quotation" -> {
                ask(j, c, "Quote.of(" + form + ")", () -> OfQuote.of(whole));
                ask(j, c, "Quote.of(" + at + ")", () -> OfQuote.of(range, from, to));
            }
            case "escape" -> {
                ask(j, c, "Quote.escape(" + form + ")", () -> OfQuote.escape(whole));
                ask(j, c, "Quote.escape(" + at + ")", () -> OfQuote.escape(range, from, to));
            }
            case "octet-index-of-code-point" -> {
                int i = HubSuite.integer(c.option("index"));
                ask(j, c, "Utf8.index(" + form + ")", () -> OfUtf8.index(whole, i));
                ask(j, c, "Utf8.index(" + at + ")", () -> OfUtf8.index(range, from, to, i) - from);
            }
            case "code-point-index-of-octet" -> {
                int i = HubSuite.integer(c.option("index"));
                ask(j, c, "CodePoints.index(" + form + ")", () -> OfCodePoints.index(whole, i));
                if (fits(from, i)) {
                    ask(j, c, "CodePoints.index(" + at + ")", () -> OfCodePoints.index(range, from, to, from + i));
                }
            }
            default -> throw new IllegalArgumentException("octets are asked no " + c.format());
        }
    }

    /** A buffer of the octets framed, positioned on them, and another of the same octets positioned elsewhere. */
    record Buffer(String form, ByteBuffer whole, ByteBuffer range) {
    }

    static List<Buffer> buffers(byte[] framed, int from, int to) {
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

    private static void buffer(Case c, Buffer buffer, int from, int to, IntUnaryOperator index, Judging j) {
        ByteBuffer whole = buffer.whole();
        ByteBuffer range = buffer.range();
        int rangePosition = range.position();
        int rangeLimit = range.limit();
        String form = buffer.form();
        String at = buffer.form() + ", a range";
        switch (c.format()) {
            case "code-points" -> {
                ask(j, c, "CodePoints.length(" + form + ")", () -> OfCodePoints.length(whole));
                ask(j, c, "CodePoints.length(" + at + ")", () -> OfCodePoints.length(range, from, to));
            }
            case "utf16-units" -> {
                ask(j, c, "Utf16.length(" + form + ")", () -> OfUtf16.length(whole));
                ask(j, c, "Utf16.length(" + at + ")", () -> OfUtf16.length(range, from, to));
            }
            case "code-points-more-than" -> {
                long max = HubSuite.longValue(c.option("max"));
                ask(j, c, "CodePoints.isLongerThan(" + form + ")", () -> OfCodePoints.isLongerThan(whole, max));
                ask(j, c, "CodePoints.isLongerThan(" + at + ")",
                        () -> OfCodePoints.isLongerThan(range, from, to, max));
            }
            case "code-points-fewer-than" -> {
                long min = HubSuite.longValue(c.option("min"));
                ask(j, c, "CodePoints.isShorterThan(" + form + ")", () -> OfCodePoints.isShorterThan(whole, min));
                ask(j, c, "CodePoints.isShorterThan(" + at + ")",
                        () -> OfCodePoints.isShorterThan(range, from, to, min));
            }
            case "utf8-text" -> {
                // A buffer's index is absolute, so its whole form's is shifted as a range's is.
                IntUnaryOperator shift = i -> i - from;
                Handed all = new Handed(whole, from, to);
                Handed part = new Handed(range, from, to);
                judged(j, c, index, "Utf8.decode(" + form + ")", false, all, shift, () -> OfUtf8.decode(whole));
                judged(j, c, index, "Utf8.decode(" + at + ")", false, part, shift,
                        () -> OfUtf8.decode(range, from, to));
                judged(j, c, index, "Utf8.check(" + form + ")", false, all, shift, checked(() -> OfUtf8.check(whole)));
                judged(j, c, index, "Utf8.check(" + at + ")", false, part, shift,
                        checked(() -> OfUtf8.check(range, from, to)));
                valid(j, c, "Utf8.isValid(" + form + ")", () -> OfUtf8.isValid(whole));
                valid(j, c, "Utf8.isValid(" + at + ")", () -> OfUtf8.isValid(range, from, to));
                judged(j, c, index, "Utf8.read(" + form + ", told)", true, all, shift,
                        () -> OfUtf8.read(whole, decoded(), told()));
                judged(j, c, index, "Utf8.read(" + at + ", told)", true, part, shift,
                        () -> OfUtf8.read(range, from, to, decoded(), told()));
                judged(j, c, index, "Utf8.read(" + form + ", throwing)", false, all, shift,
                        () -> OfUtf8.read(whole, decoded(), Utf8Refusal.throwing()));
                judged(j, c, index, "Utf8.read(" + at + ", throwing)", false, part, shift,
                        () -> OfUtf8.read(range, from, to, decoded(), Utf8Refusal.throwing()));
            }
            case "utf8-maximal-subpart" -> {
                Handed all = new Handed(whole, from, to);
                Handed part = new Handed(range, from, to);
                subpart(j, c, "Utf8.decode(" + form + ")", false, all, () -> OfUtf8.decode(whole));
                subpart(j, c, "Utf8.decode(" + at + ")", false, part, () -> OfUtf8.decode(range, from, to));
                subpart(j, c, "Utf8.check(" + form + ")", false, all, checked(() -> OfUtf8.check(whole)));
                subpart(j, c, "Utf8.check(" + at + ")", false, part, checked(() -> OfUtf8.check(range, from, to)));
                subpart(j, c, "Utf8.read(" + form + ", told)", true, all, () -> OfUtf8.read(whole, decoded(), told()));
                subpart(j, c, "Utf8.read(" + at + ", told)", true, part,
                        () -> OfUtf8.read(range, from, to, decoded(), told()));
                subpart(j, c, "Utf8.read(" + form + ", throwing)", false, all,
                        () -> OfUtf8.read(whole, decoded(), Utf8Refusal.throwing()));
                subpart(j, c, "Utf8.read(" + at + ", throwing)", false, part,
                        () -> OfUtf8.read(range, from, to, decoded(), Utf8Refusal.throwing()));
            }
            case "quotation" -> {
                ask(j, c, "Quote.of(" + form + ")", () -> OfQuote.of(whole));
                ask(j, c, "Quote.of(" + at + ")", () -> OfQuote.of(range, from, to));
            }
            case "escape" -> {
                ask(j, c, "Quote.escape(" + form + ")", () -> OfQuote.escape(whole));
                ask(j, c, "Quote.escape(" + at + ")", () -> OfQuote.escape(range, from, to));
            }
            case "octet-index-of-code-point" -> {
                int i = HubSuite.integer(c.option("index"));
                ask(j, c, "Utf8.index(" + form + ")", () -> OfUtf8.index(whole, i) - from);
                ask(j, c, "Utf8.index(" + at + ")", () -> OfUtf8.index(range, from, to, i) - from);
            }
            case "code-point-index-of-octet" -> {
                int i = HubSuite.integer(c.option("index"));
                if (fits(from, i)) {
                    ask(j, c, "CodePoints.index(" + form + ")", () -> OfCodePoints.index(whole, from + i));
                    ask(j, c, "CodePoints.index(" + at + ")", () -> OfCodePoints.index(range, from, to, from + i));
                }
            }
            default -> throw new IllegalArgumentException("octets are asked no " + c.format());
        }
        if (whole.position() != from || whole.limit() != to) {
            j.differences.add(form + " was left at position " + whole.position() + " and limit " + whole.limit()
                    + ", where it was at " + from + " and " + to);
        }
        if (range.position() != rangePosition || range.limit() != rangeLimit) {
            j.differences.add(at + " was left at position " + range.position() + " and limit " + range.limit()
                    + ", where it was at " + rangePosition + " and " + rangeLimit);
        }
    }

    // The reader's functions, and what a read answers

    /** What the reader's value function was handed, and the text the octets so handed decode to. */
    record Decoded(Object octets, int from, int to, String text) {
    }

    /** What the reader's refusal was handed, its index absolute. */
    record Refused(Object octets, int from, int to, Reason reason, int index, int length) {
    }

    /** The octets a read of UTF-8 was given, and the range it is to hand the reader's functions. */
    record Handed(Object octets, int from, int to) {
    }

    /** The reader's value function, which every read through {@code Utf8.read} is handed. */
    static final Utf8Value<Object, Object> DECODED = (octets, from, to) -> new Decoded(octets, from, to,
            octets instanceof byte[] a ? new String(a, from, to - from, StandardCharsets.UTF_8)
                    : decoded((ByteBuffer) octets, from, to));

    /** The caller's refusal, the reader's own, which {@link Entries} counts a read through as of the site "told". */
    static final Utf8Refusal<Object, Object> TOLD = Refused::new;

    private static String decoded(ByteBuffer octets, int from, int to) {
        byte[] copy = new byte[to - from];
        octets.get(from, copy);
        return new String(copy, StandardCharsets.UTF_8);
    }

    @SuppressWarnings("unchecked")
    static <S> Utf8Value<S, Object> decoded() {
        return (Utf8Value<S, Object>) (Utf8Value<?, ?>) DECODED;
    }

    @SuppressWarnings("unchecked")
    static <S> Utf8Refusal<S, Object> told() {
        return (Utf8Refusal<S, Object>) (Utf8Refusal<?, ?>) TOLD;
    }

    /** What a check that passes answers, which no read of the library does. */
    enum Passed {
        CHECKED
    }

    private static final String CHECKED = "checked";

    static Supplier<Object> checked(Runnable check) {
        return () -> {
            check.run();
            return Passed.CHECKED;
        };
    }

    /**
     * Whether an index of the case, absolute in a range that begins at {@code from}, is an {@code int}. Only an index
     * the case states past the end of any text fails it, and a text's or an array's whole form asks that.
     */
    static boolean fits(int from, int index) {
        return (long) from + index <= Integer.MAX_VALUE;
    }

    /** Whether a step's index is within the text {@code [from, to)} holds, its end included. */
    static boolean within(int from, int to, int index) {
        return index >= 0 && index <= to - from;
    }

    /** Holds a read that answers a value, or refuses an index outside the text, to the case. */
    static void ask(Judging j, Case c, String name, Supplier<Object> read) {
        same(j, name, expected(c), read);
    }

    static String expected(Case c) {
        if (c.accepted() != null) {
            return shown(c.accepted());
        }
        return c.refused().reason() + (c.refused().index() == null ? "" : " at " + c.refused().index());
    }

    static void same(Judging j, String name, String expected, Supplier<Object> read) {
        String answered;
        try {
            answered = shown(read.get());
        } catch (RuntimeException | StackOverflowError e) {
            // The class itself: a subclass, as an array's own, is an index the library failed to check.
            answered = e.getClass() == IndexOutOfBoundsException.class ? "OUT_OF_RANGE" : "raised " + e;
        }
        if (!answered.equals(expected)) {
            j.differences.add(name + " answered " + answered + ", expected " + expected);
        }
    }

    /** The faults of what a reader's function was handed, against the octets and the range the read was given. */
    private static void handed(Judging j, String name, Handed given, Object octets, int from, int to) {
        if (octets != given.octets() || from != given.from() || to != given.to()) {
            j.differences.add(name + " handed its function " + (octets == given.octets() ? "the octets" : "other octets")
                    + " over [" + from + ", " + to + "), where it was given [" + given.from() + ", " + given.to() + ")");
        }
    }

    /**
     * Holds a read of UTF-8 to the case: the text, or {@link #CHECKED} for a read that makes none, or the refusal,
     * thrown or handed to the reader's refusal as {@code told} says, whose index {@code shift} makes one into the octets
     * the case states and {@code index} takes the case's to; and what the reader's functions were handed to what the
     * read was given.
     */
    static void judged(Judging j, Case c, IntUnaryOperator index, String name, boolean told, Handed given,
                       IntUnaryOperator shift, Supplier<Object> read) {
        boolean makesText = !name.startsWith("Utf8.check");
        String expected = c.accepted() != null ? (makesText ? "the text " + shown(c.accepted()) : CHECKED)
                : (told ? "told " : "thrown ") + c.refused().reason() + " at " + index.applyAsInt(c.refused().index());
        String answered;
        try {
            answered = switch (read.get()) {
                case Decoded d -> {
                    handed(j, name, given, d.octets(), d.from(), d.to());
                    yield "the text " + shown(d.text());
                }
                case Refused r -> {
                    handed(j, name, given, r.octets(), r.from(), r.to());
                    yield "told " + r.reason() + " at " + shift.applyAsInt(r.index());
                }
                case String s -> "the text " + shown(s);
                case Passed p -> CHECKED;
                case Object o -> "the answer " + o;
            };
        } catch (Utf8SyntaxException e) {
            answered = "thrown " + e.reason() + " at " + shift.applyAsInt(e.index());
        } catch (RuntimeException | StackOverflowError e) {
            answered = "raised " + e;
        }
        if (!answered.equals(expected)) {
            j.differences.add(name + " answered " + answered + ", expected " + expected);
        }
    }

    /**
     * Holds a read of UTF-8 to the length of the maximal subpart the case states: 0 where it reads the octets, and
     * otherwise the length its refusal carries, thrown or handed to the reader's refusal as {@code told} says.
     */
    static void subpart(Judging j, Case c, String name, boolean told, Handed given, Supplier<Object> read) {
        int length = HubSuite.integer(c.accepted());
        String expected = length == 0 ? "0" : (told ? "told " : "thrown ") + length;
        String answered;
        try {
            answered = switch (read.get()) {
                case Decoded d -> {
                    handed(j, name, given, d.octets(), d.from(), d.to());
                    yield "0";
                }
                case Refused r -> {
                    handed(j, name, given, r.octets(), r.from(), r.to());
                    yield "told " + r.length();
                }
                case String s -> "0";
                case Passed p -> "0";
                case Object o -> "the answer " + o;
            };
        } catch (Utf8SyntaxException e) {
            answered = "thrown " + e.length();
        } catch (RuntimeException | StackOverflowError e) {
            answered = "raised " + e;
        }
        if (!answered.equals(expected)) {
            j.differences.add(name + " answered " + answered + ", expected " + expected);
        }
    }

    static void valid(Judging j, Case c, String name, Supplier<Object> read) {
        same(j, name, String.valueOf(c.accepted() != null), read);
    }

    static String shown(Object value) {
        return value instanceof String s ? HubSuite.show(s) : String.valueOf(value);
    }
}
