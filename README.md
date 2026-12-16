# ltr8-unicode-units

ltr8-unicode-units is what a parser needs to know about a text before it reads a format in it: how long the text is
in code points, UTF-8 octets or UTF-16 units, whether it is within a bound, whether octets are UTF-8 (and if not,
why and where), where a code point's index falls in UTF-16 units or octets and back, how to step through a text a
code point at a time, a code point's `U+` name, and how a caller quotes a text in a message of its own. It works
over UTF-16 (`CharSequence`) and UTF-8 (`byte[]`, `ByteBuffer`) alike, and it is built for the other `ltr8`
libraries to build on.

It is the Java port of the ltr8-unicode-units project, one library in several languages, whose hub is
[ltr8-io/ltr8-unicode-units](https://github.com/ltr8-io/ltr8-unicode-units). The documentation of the ltr8 libraries
is published at https://ltr8.io. The current release is 1.0.0.

## Requirements

- Java 21 or later: the jar is compiled with `--release 21`.
- JPMS module `io.ltr8.unicode.units`, exporting `io.ltr8.unicode.units`.
- No dependencies.

The coordinates are `io.ltr8:ltr8-unicode-units:1.0.0`, on Maven Central:

```kotlin
implementation("io.ltr8:ltr8-unicode-units:1.0.0")
```

```xml
<dependency>
    <groupId>io.ltr8</groupId>
    <artifactId>ltr8-unicode-units</artifactId>
    <version>1.0.0</version>
</dependency>
```

## Why not the JDK

`s.getBytes(UTF_8).length` allocates the whole encoding to learn one number, and writes `?`, one octet, for a lone
surrogate. `new String(bytes, UTF_8)` replaces what is not UTF-8 with U+FFFD and says nothing. A `CharsetDecoder` set
to `REPORT` refuses, and its input's position is where the refused sequence began, but it names no reason, and for a
surrogate's encoding, `ED A0 80`, it reports three octets malformed where Unicode's maximal subpart is one.

## What it holds

Each class but `Quote` is named by the unit it counts. Each takes a `CharSequence`, and where it means anything a
`byte[]` or a `ByteBuffer` read as UTF-8, whole or over a range `[from, to)`.

- `CodePoints`: a text's length in code points (`length`), whether it is longer or shorter than a bound
  (`isLongerThan`, `isShorterThan`), the code-point index of a UTF-16 or octet index (`index`), stepping by code
  points through a text's UTF-16 units: the code point at an index and the one that ends just before it (`at`,
  `before`), and the index just after the one and where the other starts (`next`, `previous`); and a code point's name,
  `U+` and at least four upper-case hexadecimal digits (`name`).
- `Utf8`: a text's length in UTF-8 octets (`length`) and its bounds (`isLongerThan`, `isShorterThan`), the octet index
  of a code-point index into octets (`index`); and RFC 3629's UTF-8 judged, checked and decoded (`isValid`, `check`,
  `decode`) from a `byte[]` or a `ByteBuffer`, and read to a value of the caller's or answered by the caller's refusal
  (`read`, with a `Utf8Value` and a `Utf8Refusal`).
- `Utf16`: the length in UTF-16 units of the text UTF-8 octets decode to (`length`), where a text's first lone
  surrogate is (`loneSurrogateIndex`), and the UTF-16 index of a code-point index (`index`).
- `Quote`: the quotation a caller's message gives a text (`of`), and its escapes alone, with no quotes and no bound
  (`escape`). It is the caller's tool: no refusal of this library quotes its input.

## The rules

- **Decoding never substitutes.** Octets that are not UTF-8 -- an octet that begins no sequence, a sequence not
  continued or cut short, an overlong form, a surrogate, a value past U+10FFFF -- are refused with a
  `Utf8SyntaxException`, the one kind of the sealed `Utf8Exception`, an `IllegalArgumentException`. Its `reason()`
  is which check of the Unicode Standard's Table 3-7 the sequence fails first, Python's three: `INVALID_START`,
  `INVALID_CONTINUATION` or `TRUNCATED`. Its `index()` is the first octet of the sequence refused, and its `length()`
  is the octets of that sequence's maximal subpart, so a caller can resume at `index() + length()`. All three are the
  contract; the message is worded from them alone, and may change. `Utf8.read` hands the same three to a
  `Utf8Refusal` in place of throwing, the form of refusal function the `ltr8` libraries are built to share, and
  nothing is caught; `Utf8Refusal.throwing()` is the one place the exception is built, and
  `Utf8Refusal.detail(reason, index, length)` words a refusal as its message does.
  A caller catches `Utf8Exception` and switches over its kinds, which the compiler checks are all there:

  ```java
  try {
      text = Utf8.decode(octets);
  } catch (Utf8Exception e) {
      switch (e) {
          case Utf8SyntaxException s -> report(s.reason(), s.index(), s.length());
      }
  }
  ```

  A minor version may add a reason; a caller that matches every reason keeps a default arm. A new kind of refusal,
  a class `Utf8Exception` permits, is a change a caller sees: it breaks a switch with no `default`.
- **A refusal holds nothing of the input, and is safe to log.** Its message states the reason, the index and a length
  or count, as `not UTF-8: the sequence of 2 octets at index 3 is not continued at index 5`, and holds no character
  and no octet of the text or octets refused, and no refusal has a cause. A caller that shows the input, where it may,
  quotes it with `Quote.of`. A refusal of an argument, an index or a value given as a code point, states the
  argument, which is the caller's own and not the input.
- **Measuring never refuses.** Over UTF-16 a lone surrogate counts as the one code point it is, and as U+FFFD's three
  octets in UTF-8: so `Utf8.length` is not `getBytes(UTF_8).length` where the text holds one, and a caller that must
  agree with what it writes refuses a lone surrogate first, with `Utf16.loneSurrogateIndex`. Over UTF-8 each maximal
  subpart of an ill-formed sequence (Unicode §3.9: the longest prefix of a well-formed sequence, and at least one
  octet) counts as one U+FFFD, as WHATWG's `TextDecoder`, Python and Rust substitute one. So `E2 82 41` is two code
  points and `ED A0 80` is three. The JDK agrees everywhere but a surrogate's encoding, `ED A0 80`, for which it
  writes one. A byte order mark is the U+FEFF it encodes, decoded and counted as any code point is: removing it is
  the caller's (RFC 3629 §6).
- **A bound reads as little as it can.** A UTF-16 unit is one to three octets, so the length in units alone can
  answer: `Utf8.isLongerThan(s, 255)` reads no character of a text under 86 units or over 255. Otherwise it reads only
  until the characters left cannot change the answer, but for a code-point bound over a `String`, which
  `String.codePointCount` counts faster than a scan reads it, and a Latin-1 `String` without reading at all. Over
  UTF-8 the code point bounds read as a scan does: n octets are between n / 4 and n code points, so
  `CodePoints.isLongerThan(octets, 255)` reads no octet of fewer than 256 or more than 1,020.
- **A quotation is bounded and escaped**, so that the text it quotes cannot break a log line or reorder how it displays,
  and a megabyte quoted is not a megabyte message. `Quote.of` writes the text in double quotes, its first 40 code
  points and then `...` where more follow, with a fixed set escaped as `\uXXXX`, or `\u{XXXXX}` beyond the Basic
  Multilingual Plane: the controls (U+0000 to U+001F, U+007F to U+009F), U+2028 and U+2029, surrogates, `"` and `\`,
  and the invisible characters: every format character (bidirectional controls, zero-width characters and tags
  among them) and every other default ignorable code point (the Hangul fillers, the variation selectors, the
  combining grapheme joiner), with the ranges Unicode reserves for invisible characters it has yet to assign. The
  set is frozen: it does not change with Unicode and is never asked of the runtime, so every runtime and port quotes
  a text alike. Octets are quoted as the text their UTF-8 encodes, each maximal subpart of an ill-formed sequence as
  one U+FFFD. A quotation is a contract between the ports at one `MAJOR.MINOR`, which the hub's conformance cases
  hold; a minor release may change it.
  `Quote.escape` writes what the quotation writes between its quotes, of the whole text, so a quotation of 40 code
  points or fewer is `"`, the escape and `"`. An escape has no bound, so a caller bounds the text it escapes: each
  UTF-16 unit or octet in is at most six characters out, `\uXXXX` for an ASCII control, `"` or `\`, and over a text
  for a lone surrogate or any other escaped character of the Basic Multilingual Plane. A pair, or four octets, is at
  most nine, `\u{XXXXX}`, since no code point escaped is past U+E0FFF.
- **An index converts both ways, and one inside a character answers that character.** A Java index counts UTF-16
  units, and one into octets counts octets, where what a person reads states code points: `Utf16.index` and
  `Utf8.index` turn a code-point index into the unit index its code point begins at, and `CodePoints.index` turns
  either back. Each counts as the lengths do, a lone surrogate or a maximal subpart one code point. The end is an index
  both ways. An index between a pair's halves, or after the first octet of a sequence or a maximal subpart, answers
  that character's code-point index: a conversion mostly words a position while a fault is reported, and refusing
  there would replace the fault with one of its own. So a fault at the very start answers 0. An index below 0 or past
  the end is an `IndexOutOfBoundsException`. Over a range `(…, from, to, index)` the UTF-16 or octet index is absolute
  and the code-point index counts from `from`.
- **A step reads from the index it is given.** `at` and `next` read the code point at an index, `before` and
  `previous` the one that ends just before it, as `Character.codePointAt`, `codePointBefore` and `offsetByCodePoints`
  do: a pair is one code point and a lone surrogate is itself. An index between a pair's halves reads the half it
  meets as itself, so `next` and `previous` always move. `at` and `next` refuse an index below 0 or at the end or past
  it, `before` and `previous` one of 0 or below or past the end, with an `IndexOutOfBoundsException`. A step's range
  is on the side it reads toward, `(…, index, to)` or `(…, from, index)`, its index absolute, and a pair is judged
  within it. `CodePoints.name` refuses a value below 0 or past U+10FFFF with an `IllegalArgumentException`.
- **A `ByteBuffer` is read by absolute index**, its position and limit untouched: the whole form reads
  `[position, limit)`, and a range is absolute within the limit.

## Use

```java
CodePoints.length("café");              // 4
Utf8.length("café");                    // 5
Utf8.isLongerThan(text, 255);           // reads no character of a text under 86 units or over 255
Utf16.loneSurrogateIndex("a\uD800");    // 1
Utf16.index("😀b", 1);                   // 2, where code point 1 begins
CodePoints.index("😀b", 2);              // 1; at 1, between the halves, 0
Quote.of("a\nb");                       // "a\u000Ab", quotes included
Quote.escape("a\nb");                   // a\u000Ab, every code point, no quotes
CodePoints.next("😀b", 0);               // 2, past the pair
CodePoints.before("😀b", 2);             // 0x1F600
CodePoints.name(0x1F600);               // "U+1F600"
Utf8.check(octets);                     // Utf8SyntaxException if they are not UTF-8
Utf8.decode(octets);                    // the same, or the text
Utf8.isValid(buffer);                   // from position to limit
Utf8.read(octets, (o, from, to) -> true, (o, from, to, reason, index, length) -> false);  // no exception
```

## What a call allocates

Bytes allocated per call, for `naïve café, 日本 costs 5€ 😀 and more`, 35 UTF-16 units and 45 octets of UTF-8, refused
with a surrogate's encoding, `ED A0 80`, in place of the euro sign's. **Beyond the value** is what a successful call
allocates and drops: its bytes less those of the value built directly, as the call builds it. A decode's value is the
JDK's `new String(octets, UTF_8)` of the same octets, which allocates 288 bytes here for a `String` of 112, and 312 on
JDK 27; a quotation's is its text copied into a new `String`, as its `StringBuilder` copies it. For a form that returns
a number or a `boolean`, the figure is everything it allocates. A thrown refusal is the exception, its message and its
stack trace, most of it the stack trace, which grows with the caller's stack: these were measured with the call made
from a frame 103 deep.

A text is read by index and never copied, so a whole text, a range `[from, to)`, a `StringBuilder`, a `byte[]` and a
`ByteBuffer` cost the same. A direct `ByteBuffer` is read in place too, but the JDK's decoder takes an array, so a
decode copies the octets it reads. A decode whose text holds U+FFFD scans the octets, which allocates nothing, to
tell their own U+FFFD from a substitute. A refused decode has built the JDK's text before the scan refuses it, so its
figure is what it allocates beyond that text: the exception `check` throws.

| Entry point | Returns | Beyond the value, on success | Refusal, throwing | Refusal, not throwing |
|---|---|---|---|---|
| `CodePoints.length`, `isLongerThan` and `isShorterThan`, of text or octets | `int`, `boolean` | 0 | | |
| `CodePoints.at`, `before`, `next` and `previous`, whole or ranged | `int` | 0 | | |
| `CodePoints.name` | `String` (48) | 0 | | |
| `Utf8.length`, `isLongerThan` and `isShorterThan` | `long`, `boolean` | 0 | | |
| `Utf16.length`, ill-formed octets among them, and `loneSurrogateIndex` | `int` | 0 | | |
| `Utf16.index`, `Utf8.index` and `CodePoints.index`, of text or octets, ill-formed octets and an index inside a character among them | `int` | 0 | | |
| `Utf8.isValid` | `boolean` | 0 | | 0 |
| `Utf8.check` | | 0 | 2,920 | |
| `Utf8.decode`: a `byte[]`, a range, a heap `ByteBuffer` | `String` (288) | 0 | 2,920 beyond the JDK's text, which it builds first | |
| the same, a direct `ByteBuffer`, whole or ranged | `String` (288) | 64: its octets, copied to an array | 2,984 beyond the JDK's text | |
| the same, octets that encode U+FFFD | `String` (288) | 0; 64 from a direct `ByteBuffer`, its octets copied | | |
| `Utf8.read` with the caller's functions | what they return | 0 | | 0 |
| the same with `Utf8Refusal.throwing()` | | | 2,920 | |
| `Quote.of`: a `String`, a range, a `StringBuilder`, a `byte[]`, a `ByteBuffer` | `String` (56 for 12 code points, 88 for 40 of 72 and `...`) | the `StringBuilder` it is written in: 64 for 12 code points, 88 for 72; 96 for 5 with 2 escaped, which grow it once | | |
| `Quote.escape`: a `String`, a range, a `StringBuilder` | `String` (56 for 12 code points, 112 for 72) | the `StringBuilder` it is written in, sized for 16 units more than the text: 72 for 12 code points, 128 for 72; 64 for 5 with 2 escaped | | |
| the same, a `byte[]` or a `ByteBuffer`, 72 code points in 74 octets | `String` (112) | 136: the builder, sized for the octets | | |

The caller's functions measured capture nothing and return a value they hold, as a function written once and bound
to a constant does; a lambda that captures allocates itself, 16 to 24 bytes, where escape analysis does not remove it.

Measured on JDK 25.0.2 (Oracle HotSpot, 64-bit, arm64), with compressed oops and class pointers and without compact
object headers, **in the interpreter** (`-Xint`). The interpreter allocates exactly what the bytecode does, the same
on every run; compiled code only allocates less. Under the JIT every figure measured the same, a thrown refusal's
apart, which follows the caller's stack. So each figure is the most a call allocates. Each is the same on JDK 21 and
JDK 27, whose default is compact object headers: the measurement turns them off, so that one layout is measured.

`UnitsParseAllocationTest` holds every figure, asserting each exactly. `./gradlew parseAllocation` runs it, and `test`
runs it.

## Speed

A scan of octets skips ASCII eight octets at a time and reads the rest a sequence at a time, and a bound stops as
soon as the rest cannot change its answer. Where the JDK answers the same question faster, it answers. `Utf8.decode`
is `new String(octets, UTF_8)`, whose text stands where it holds no U+FFFD; where it holds one, the octets are
scanned, which tells their own U+FFFD from a substitute and finds a refusal's reason and index. Over a `String`,
`CodePoints.length`, `CodePoints.index`, `Utf16.index` and the code-point bounds count with `String.codePointCount`.
Over ASCII the scans of octets run faster than the JDK's decoders; over mixed text each code point is a branch, and
from 256 octets each figure over a `String` or octets is within a fifth of the JDK's nearest.

A refused decode costs one JDK decode and a scan to the octet refused: no more than the dearest acceptance of the
same length, a text the JDK holds in UTF-16, as it holds any text with a character beyond Latin-1, U+FFFD among them.
A cheaper acceptance can cost less than a refusal: two-octet Latin-1 is held in one octet a character. Of
16 MiB, the median of 9 calls: refused at its first octet, 12 ms and 50 MB, all of it the JDK's text; refused at its
last, 8.7 ms and 50 MB; accepted with U+FFFD first, 15 ms and 84 MB, and with a euro sign first, 17 ms and 84 MB;
and accepted as ASCII, 4.4 ms and 17 MB. A caller with large untrusted input calls `Utf8.check` first, which stops at
the first octet it refuses and allocates only the exception.

Nanoseconds a call, and MB/s of the octets at 64 KiB, each cell ASCII / mixed text, median of 14 timed runs over two
JVMs, each entry in a JVM of its own, JIT warmed, JDK 25.0.2, Apple M3 Max, with the JDK's nearest call beneath. Each
run cycles through 1,024 distinct texts (64 of 64 KiB), sized by their UTF-8 octets. Mixed text is words of two to
eight code points, each in one script: ASCII, two-octet letters (Latin, Greek, Cyrillic), CJK or emoji, in the
proportions 60, 15, 20 and 5. Before it is warmed, an entry over a `CharSequence` is called with a `String`, a
`StringBuilder`, a `CharBuffer` and a `CharSequence` of the harness's own, as a library many callers share is. The
interquartile range is within a tenth of the median but where a cell gives it, and figures under 10 ns move by a third:

| | 16 octets, ns | 256, ns | 4 KiB, ns | 64 KiB, MB/s |
|---|---|---|---|---|
| `CodePoints.length`, a `String`: `String.codePointCount`, which it calls | 4.7 / 7.6 | 3.5 / 51 | 5.8 / 831 | 5.0 ns / 5,103 |
| `CodePoints.length`, a `StringBuilder` | 31 / 31 | 601 / 443 | 8,289 / 5,042 | 486 / 798 |
| the JDK: `Character.codePointCount(CharSequence, int, int)` | 31 / 36 | 433 / 394 | 7,105 (6,747-8,532) / 6,195 | 632 / 696 |
| `CodePoints.length`, a `byte[]` | 2.4 / 17 | 12 / 291 | 111 / 5,971 | 48,609 / 710 |
| `CodePoints.length`, a direct `ByteBuffer` | 4.0 / 17 | 12 / 297 | 97 / 6,044 | 47,748 / 709 |
| `Utf16.length`, a `byte[]` | 2.4 / 18 | 12 (10-12) / 305 | 126 (111-140) / 6,033 | 44,117 (37,716-48,607) / 701 |
| `Utf16.length`, a direct `ByteBuffer` | 4.0 / 18 | 12 / 305 | 98 / 5,895 | 45,641 / 685 |
| the JDK: `new String(octets, UTF_8).length()` | 6.3 / 26 | 15 / 257 | 172 / 5,420 | 31,420 / 797 |
| `Utf8.length`, a `String` | 7.4 / 14 | 54 / 230 | 680 / 4,610 | 6,305 / 874 |
| `Utf8.length`, a `StringBuilder` | 34 / 48 | 608 / 527 | 8,380 / 8,243 | 486 / 511 |
| the JDK: `getBytes(UTF_8).length` | 4.2 / 14 | 17 / 266 | 154 / 4,949 | 30,205 (27,368-32,888) / 850 |
| `Utf16.loneSurrogateIndex`, a `String` | 5.7 / 9.5 | 3.1 / 140 | 5.8 / 2,392 | 5.1 ns / 1,891 |
| `Utf16.loneSurrogateIndex`, a `StringBuilder` | 31 / 32 | 604 / 457 | 6,765 / 4,815 (4,638-5,875) | 494 / 696 |
| `Utf8.isValid`, a `byte[]` | 2.3 / 17 | 11 / 271 | 112 / 5,721 | 48,424 / 730 |
| `Utf8.isValid`, a direct `ByteBuffer` | 3.8 / 18 | 12 / 292 | 99 / 5,833 | 46,090 / 715 |
| `Utf8.check`, a `byte[]` | 2.2 / 17 | 13 (12-29) / 283 | 129 (111-185) / 5,781 | 47,813 / 729 |
| `Utf8.read`, a `byte[]`, with the caller's functions | 2.2 / 17 | 12 / 277 | 113 / 5,701 | 48,500 / 727 |
| the JDK: a `CharsetDecoder` set to `REPORT`, into a `CharBuffer` it reuses | 9.4 / 17 | 20 / 257 | 169 / 5,529 | 21,191 / 790 |
| `Utf8.decode`, a `byte[]` | 6.6 / 42 | 17 / 297 | 181 / 5,562 | 30,985 / 741 |
| `Utf8.decode`, a direct `ByteBuffer` | 12 / 58 | 28 / 303 | 317 / 5,562 | 16,727 / 747 |
| the JDK: `new String(octets, UTF_8)`, which substitutes | 6.3 / 26 | 15 / 257 | 172 / 5,420 | 31,420 / 797 |
| the JDK: a `CharsetDecoder` set to `REPORT`, `decode(ByteBuffer).toString()` | 18 / 29 | 40 / 282 | 537 / 5,798 | 8,633 / 763 |

A `String` is answered in its own loop, so the other types reaching the entry point cost it nothing. A
`StringBuilder` is read through a `charAt` the JIT no longer inlines once more than two types have reached it, as is
the JDK's own `Character.codePointCount`: in a JVM that had seen only `StringBuilder`s, `CodePoints.length` of 256
mixed octets is 129 ns, `Utf8.length` 230 and `Utf16.loneSurrogateIndex` 128. A Latin-1 `String` knows it holds
neither a pair nor a surrogate, so `CodePoints.length` and `Utf16.loneSurrogateIndex` answer it without reading.
`Utf8.length` has no such count in the JDK: `getBytes(UTF_8).length` is faster over ASCII, but slower over mixed text
once the lone surrogate it miscounts has been looked for, and it builds the octets to count them.

The bounds over mixed text, in nanoseconds. A bound of 255 is settled by the length alone as the rules above say:
`Utf8.isLongerThan` below 86 units and above 255, `CodePoints.isLongerThan` at 255 units or octets or fewer and
above 510 units or 1,020 octets. Between, and at the length less one, a code-point bound counts a `String` and reads
any other text:

| | 16 octets | 256 | 4 KiB |
|---|---|---|---|
| `Utf8.isLongerThan(text, 255)`, a `String` | 4.7 | 237 | 5.0 |
| `Utf8.isLongerThan(text, length - 1)`, a `String` | 14 | 232 | 4,869 |
| the same, a `StringBuilder` | 26 (23-29) | 641 | 8,591 |
| `Utf8.isShorterThan(text, length + 1)`, a `String` | 17 | 246 | 4,829 |
| the JDK: `getBytes(UTF_8).length` | 14 | 266 | 4,949 |
| `CodePoints.isLongerThan(text, 255)`, a `String` | 4.7 | 4.5 | 5.2 |
| `CodePoints.isLongerThan(text, length - 1)`, a `String` | 8.3 | 52 | 838 |
| the same, a `StringBuilder` | 35 | 422 (375-476) | 5,545 (5,442-6,404) |
| `CodePoints.isLongerThan(octets, 255)` | 0.5 | 7.9 | 1.0 |
| `CodePoints.isLongerThan(octets, length - 1)` | 14 | 294 | 5,972 |
| `CodePoints.length(octets)` | 17 | 291 | 5,971 |

The index conversions, each to the last code point, octet or unit, in nanoseconds, each cell ASCII / mixed text. Over
a `String` both count with `String.codePointCount`; `offsetByCodePoints`, a loop of its own, reads a Latin-1 `String`
not at all but mixed text slower than the count:

| | 16 octets | 256 | 4 KiB |
|---|---|---|---|
| `Utf16.index`, a `String` | 5.7 / 10 | 4.9 / 80 | 6.5 / 945 |
| `Utf16.index`, a `StringBuilder` | 34 / 38 | 630 / 339 (241-429) | 7,740 / 5,753 |
| the JDK: `String.offsetByCodePoints` | 2.2 / 24 | 2.2 / 459 | 2.9 / 6,846 (5,648-6,986) |
| `CodePoints.index`, a `String` | 6.4 / 9.0 | 3.6 / 53 | 6.2 / 872 |
| `CodePoints.index`, a `StringBuilder` | 31 (30-44) / 31 (22-32) | 609 (602-875) / 540 (450-826) | 8,623 (6,856-10,043) / 5,019 (4,919-5,863) |
| the JDK: `String.codePointCount` | 0.9 / 4.3 | 0.9 / 48 | 1.5 / 861 |
| `Utf8.index`, a `byte[]` | 5.1 / 18 | 14 / 293 | 113 / 5,944 |
| `Utf8.index`, a direct `ByteBuffer` | 6.7 / 19 | 16 / 308 | 101 / 6,273 |
| `CodePoints.index`, a `byte[]` | 4.9 / 18 | 14 / 291 | 117 / 6,028 |
| `CodePoints.index`, a direct `ByteBuffer` | 7.2 / 21 (19-27) | 16 / 300 | 114 (101-161) / 6,194 |

`Quote.of` reads at most 40 code points, so a long text costs it no more than that; most of what it costs is the
`StringBuilder` and the `String` it makes. `Quote.escape` writes the whole text, so its cost grows with the text. The
JDK has no call that quotes or escapes. In nanoseconds, over mixed text:

| | `Quote.of`, 16 octets | 4 KiB | `Quote.escape`, 16 octets | 4 KiB |
|---|---|---|---|---|
| a `String` | 100 | 260 | 94 | 14,479 |
| a `StringBuilder` | 122 | 340 | 110 | 18,496 |
| a `byte[]` | 97 | 318 | 102 | 16,919 |
| a direct `ByteBuffer` | 103 | 354 | 104 | 17,771 |

The steps, in nanoseconds, each asked at indexes spread through mixed text of 256 octets, beside the JDK's nearest.
The JDK's `Character` calls were measured over a `StringBuilder` reached by every type, as the steps were:

| | a `String` | a `StringBuilder` | the JDK |
|---|---|---|---|
| `CodePoints.at(text, index)` | 2.9 | 2.8 | `String.codePointAt` 2.7, `Character.codePointAt` 2.6 |
| `CodePoints.at(text, index, to)` | 2.9 | 2.8 | |
| `CodePoints.next` | 3.3 | 3.0 | `Character.offsetByCodePoints(text, index, 1)` 2.3 |
| `CodePoints.before` | 2.9 | 2.8 | `String.codePointBefore` 2.5, `Character.codePointBefore` 2.5 |
| `CodePoints.previous` | 3.0 | 2.9 | `Character.offsetByCodePoints(text, index, -1)` 2.5 |

`CodePoints.name` is 4.0 ns a call, against 80 for the JDK's `String.format("U+%04X", codePoint)`.

## Building

```
scripts/fetch-suite.sh           # fetches the project's conformance suite, which the tests read
./gradlew build                  # compiles, generates the Javadoc and runs the tests
./gradlew publishToMavenLocal    # installs io.ltr8:ltr8-unicode-units:1.0.1-SNAPSHOT in ~/.m2
```

The build compiles for Java 21 on whichever JDK runs it, 21 or later, and the tests run on that JDK. To test on
another, run the build with `JAVA_HOME` set to it.

The tests include the project's conformance suite, which `scripts/fetch-suite.sh` copies into `.suite/` at the hub
commit the file `SUITE_PIN` names: from a clone of the hub beside this repository, `../ltr8-unicode-units`, when it
holds that commit, and otherwise from GitHub. Without it the tests fail, saying to run the script.

## Issues and contributions

This library is the Java port of the ltr8-unicode-units project, whose hub is
[ltr8-io/ltr8-unicode-units](https://github.com/ltr8-io/ltr8-unicode-units). Every port of the project answers the
same questions, and the ports agree on a version's `MAJOR.MINOR`, which means the same answers in each. The patch is
each port's own: a fix to that port alone, which changes no answer the suite asks for and moves no other port's
number. The hub keeps the project's conformance suite, texts and octets and the answers every port must give, and this
library passes every case of it at the hub commit its file `SUITE_PIN` names; the suite at version `MAJOR.MINOR` is
the hub at the tag `vMAJOR.MINOR.0`. The hub's
[`docs/surface.md`](https://github.com/ltr8-io/ltr8-unicode-units/blob/main/docs/surface.md) gives each question's
name in each port. The project's documentation is published at https://ltr8.io.

A problem with this library, or with the project, is reported at the hub's
[issues](https://github.com/ltr8-io/ltr8-unicode-units/issues), whichever port it concerns. Pull requests are not
accepted here: the ports must answer alike, so a change is made by the project across every port at once, from an
issue at the hub, which a pull request to one port cannot do. The hub's
[CONTRIBUTING.md](https://github.com/ltr8-io/ltr8-unicode-units/blob/main/CONTRIBUTING.md) gives the policy in full.

## Origin

ltr8-unicode-units is written for [TSON](https://tson.io) (Typed Schema Object Notation), whose texts are bounded in
code points and UTF-8 octets. It knows nothing of TSON and is useful without it.

## Licence

Copyright (c) 2026, [Litterat Pty Ltd](https://litterat.io).

Apache License 2.0; see [LICENSE](LICENSE).
