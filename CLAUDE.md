# ltr8-unicode-units — text measured in Unicode's units

A Java library, `io.ltr8.unicode.units`, for what a parser needs to know about a text before it reads a format in
it: its length in code points, UTF-8 octets and UTF-16 units, whether it is within a bound, whether octets are
UTF-8 and why not, the index of a code point in UTF-16 units or octets and back, a step by one code point and the
code point it passes, a code point's `U+` name, and the quotation a caller's message gives a text and its escapes
alone. It is the bottom of the ltr8 libraries: it depends on nothing, so that each of them,
`ltr8-unicode-identifier` included, can take it.

The values are the JDK's: an `int`, a `long`, a `boolean` or a `String`. `CodePoints`, `Utf8` and `Utf16` are named by
the unit each counts, and `Quote` quotes. What the library answers is settled at the hub.

`README.md` is the account a consumer reads. Outstanding work is the hub's issues, and this repository keeps no list
of its own.

This repository is the Java port of the ltr8-unicode-units project, one library in several languages, managed from its
hub, `../ltr8-unicode-units` (`ltr8-io/ltr8-unicode-units`). The hub holds what every port shares: the issues, the
conformance suite (`conformance/`) and each question's name in each language (`docs/surface.md`).

- **No port is the reference.** Two ports that differ are settled by the Unicode Standard, RFC 3629 and the hub's
  `conformance/cases/README.md`, and never by what another port answers.
- **The value's type is the host's.** A count, an index, a verdict and a text are the JDK's own types, and the library
  defines none beside them. The ports agree in their answers, not in their types.
- **A refusal is a typed exception** that carries a stable reason code and an index, and nothing returns null: octets
  that are not UTF-8 are a `Utf8SyntaxException`, and an index outside the text an `IndexOutOfBoundsException`. The
  reason, the index and the length of the maximal subpart are the contract between ports; the message is this port's
  own. A check that answers a boolean, with no exception, may stand beside a read.
- **A refusal holds nothing of the input, and is safe to log.** Its message, fields and cause hold no character and
  no octet of the text or octets refused, and no quotation of them: it states the reason, the index and a length or
  count. A caller that shows the input quotes it with `Quote`, which is the caller's tool. A refusal of an argument
  the caller gave, a code point or an index, may state it.
- **A change starts from an issue at the hub**, which commits and pull requests reference as
  `Refs ltr8-io/ltr8-unicode-units#N` and never close: an issue that names ports is closed at the hub, when its fix is
  released in every port it names. No issue is opened in this repository, and no pull request is taken from outside
  the project: a change is made across every port at once.
- **The ports agree on `MAJOR.MINOR`, and the patch is this port's own.** Every port at `X.Y` gives the answers of
  the conformance suite at `X.Y`, which is the hub at the tag `vX.Y.0`. A minor or major version changes what a caller
  sees, and is released in every port together. A patch fixes this port alone: a defect against the suite, the cost,
  the build, or packaging that Java alone needs and that breaks no dependent. It changes no answer the suite asks for,
  and moves no other port's number. A prerelease, `-SNAPSHOT`, is this port's own and claims no alignment.

The TSON implementation for Java is `litterat/ltr8-io-tson-java`, where the library is prepared as its module
`ltr8-unicode-units`. A commit imported from there carries an `Imported-from:` trailer naming the original, and an
issue or pull request such a message names is that repository's (`litterat/ltr8-io-tson-java#N`).

## Build

```
scripts/fetch-suite.sh           # the conformance suite at the hub commit SUITE_PIN names, into .suite/
./gradlew build                  # compiles, generates the Javadoc (doclint) and runs the tests
./gradlew test --tests "io.ltr8.unicode.units.<a test class>"
./gradlew parseAllocation        # the allocation figures, in the interpreter; `test` runs it
./gradlew publishToMavenLocal    # unsigned, and needs no key
scripts/check-line-length.sh     # lines this working tree adds over 125 characters
```

The build compiles for Java 21 on whichever JDK runs it. The tests run on that JDK, so a change is tested on Java 21
and on the latest by running the build under each (`JAVA_HOME`).

JDKs on the development machine are installed with SDKMAN, one directory a version under
`~/.sdkman/candidates/java/` (list it for what is there): `JAVA_HOME=~/.sdkman/candidates/java/<version> ./gradlew build`.

The module is `io.ltr8.unicode.units`, and exports the one package of that name.

The tests include the project's conformance suite, which `HubVectorsTest` reads through `io.ltr8.vectors.HubSuite` from
`.suite/cases/`: the hub's `conformance/cases/` at the commit `SUITE_PIN` names, whose `README.md` is the contract the
reader is written to. `scripts/fetch-suite.sh` fetches it, from the sibling `../ltr8-unicode-units` when that holds the
commit and otherwise from GitHub, replaces a `.suite/` at another commit and leaves one at the pin alone. CI runs it
before the build. Without `.suite/`, or with `.suite/PIN` other than `SUITE_PIN`, the reader fails and says to run the
script; it never skips. `.suite/` is ignored by git and is in no jar. Moving the pin is a change of its own, and the
report gives the count of cases run, which `HubVectorsTest` asserts for each family and in total.

The reader reads version 3 of the case format alone, and refuses a suite whose README states another. It asks every
case through `Entries`, which calls each public static method of `CodePoints`, `Quote`, `Utf16` and `Utf8` that takes
something by its handle, and counts each call under the signature of the method the handle calls, with the host it read
and, of a read through a refusal, the refusal's site. Each case is held to the names its shape asks, and the suite to
the count of each name at the pin (`HubVectorsTest.ASKED`), so a moved pin moves those figures too. `HubRunnerTest`
plants each entry point answering wrongly, reading outside its range and swapped for another of its type, and each
comparison by a planted answer; `HubVectorsEntryTest` plants a suite, a README of another version and README sections
that part from the reader.

## A change

All work goes through a pull request: a branch off `main`, a pull request against `main`, and nothing committed to
`main` directly. A commit to a branch waits for nothing.

A pull request of code is assessed by an agent that did not write it, one given this repository and the pull request
and nothing else, and its assessment is a comment on the pull request. Code is everything but prose: sources, tests,
the build, the workflow and the scripts. A pull request of documentation alone, the Markdown files, needs no
assessment. The hub's manager merges, as a merge commit, when the assessment is clean and CI is green for the head
commit. A finding goes back to the writer, and the pull request is assessed again.

Whoever writes a change does not assess it and does not merge it.

### Before a pull request

Run these and report the results; fix what fails.

1. **Tests for the area, then `./gradlew build`, on Java 21 and on the latest Java installed.** The build compiles for
   21 whichever JDK runs it, and the tests run on that JDK: `JAVA_HOME=<jdk> ./gradlew build` for each. `build` runs
   javadoc, so a dangling `{@link}` fails here. Count the tests that ran from `build/test-results`, not the last line.
2. **A fix's test fails without the fix.** Undo the main-code change in the working tree, rerun the new test, watch it
   fail, restore. Say in the report that you did. A test that passes either way guards nothing.
3. **`scripts/check-line-length.sh main`**: lines the branch adds over 125 *characters*. Long lines already in a
   touched file are not this change's to fix.
4. **Comments in every edited class say why, never what**: the ones the edit made untrue or unnecessary are deleted,
   and none was added to describe the change (Conventions).
5. **`README.md` says what the library now does.** A change a caller can see changes the README in the same pull
   request.
6. **This file's invariants are updated only if an invariant changed**, and each still names the test that holds it.
7. **Check the hub's open issues**, which are the outstanding work (`gh issue list -R ltr8-io/ltr8-unicode-units`). Ask of
   *each* "does this branch settle it, or make it false?", not only the issue the work started from, and name each
   one that it does in the report, for the manager. Closing an issue is the hub's.

### The pull request

1. The issue at the hub that the work starts from (`gh issue view <n> -R ltr8-io/ltr8-unicode-units`): the defect or
   the goal, with the reproduction, and the durable record of *why*. It exists before the work does. No issue is
   opened in this repository; where the work has none at the hub, say so and wait for it.
2. One commit, or the cadence the manager set; the message ends `Refs ltr8-io/ltr8-unicode-units#N`, then the co-author line.
   Never a closing keyword (`Closes`, `Fixes`), in the commit or in the pull request: it would close the hub issue at
   the merge, and an issue that names ports closes when its fix is released in every port it names.
3. `git push -u origin <branch>`, then `gh pr create --base main`.
4. CI, matched to the head commit: `gh pr checks --watch` can return at once with the *previous* commit's finished
   run.

   ```
   SHA=$(git rev-parse HEAD)
   gh run list --commit "$SHA" --json databaseId,status,conclusion
   gh run watch <id> --exit-status        # never piped: a pipe reports the last command's status
   ```

   Report the pull request's link and the conclusion for that SHA. Then stop: the assessment and the merge are not
   the writer's.

## Releasing

A release waits for the owner's word for that version, and it is the one thing here that does. It goes to Maven
Central as one signed archive, and once published it is permanent. A minor or major version is the project's: every
port releases it together, each by its own steps, and a port with nothing to change still releases the number. A patch
is this port's own: it is released here alone, by the same steps, and moves no other port's number. Only Gradle's own
plugins take part; the upload is `curl`.

1. A pull request sets `version` in `build.gradle.kts` to the release, and its merge commit is tagged `v<version>`.
2. `./gradlew centralBundle`, on that tag, makes `build/central/ltr8-unicode-units-<version>-central-bundle.zip`: the jars,
   the POM and the module metadata, each with its signature and checksums. It refuses a snapshot. The signer is the
   `gpg` on the path, with its default key or the one `signing.gnupg.keyName` names in `~/.gradle/gradle.properties`.
   A machine with no keyring passes the private key, ascii-armoured, in `ORG_GRADLE_PROJECT_signingKey` and its
   passphrase in `ORG_GRADLE_PROJECT_signingPassword`.
3. `scripts/upload-central-bundle.sh <the zip>` uploads it, with a Central Portal user token in
   `CENTRAL_TOKEN_USERNAME` and `CENTRAL_TOKEN_PASSWORD`. Maven Central validates the bundle and holds it.
4. The owner publishes the held deployment in the Central Portal. Nothing else publishes it.
5. A pull request sets `version` to the next snapshot, and the README's coordinates name the version released.

## Conventions

- Java 21, and no runtime dependency at all; JUnit (Jupiter) for tests only.
- **A comment says why, never what.** The code says what it does and a test's name says what must hold. A comment
  earns its place with the invariant a reader would break or the reason the obvious alternative is wrong. Present
  tense, current contract: no dates, no "used to", no "no longer". An edit deletes the comments it makes untrue.
- Public API (the exported package) is the one place a comment says what: what a caller may pass and what comes back.
  Javadoc and the README describe the Unicode Standard and RFC 3629 in words that read without them.
- A behaviour is pinned by a test that asserts results exactly, and a fix's test is shown to fail without the fix.
- Lines are at most 125 characters, comments and code.
- No literal control, BOM, NEL, LS or PS character and no lone surrogate in source or tests: `\uXXXX` escapes.
- Every jar carries `LICENSE` and `NOTICE` in its `META-INF`. `LICENSE` is the one every ltr8 repository carries.

## Invariants

Each is easy to break silently; the test that holds it is named.

- **Decoding never substitutes.** Octets that are not UTF-8 are refused for which check of Table 3-7 their sequence
  fails first, at the sequence's first octet, with the length of its maximal subpart; nothing is replaced with U+FFFD
  and a byte order mark is kept (`Utf8Test.eachRefusalNamesItsReasonTheSequencesFirstOctetAndItsSubpart`,
  `Utf8Test.checkRefusesWhatDecodeRefusesAndPassesWhatItDecodes`, `HubVectorsTest`).
- **`Utf8.decode`'s text stands only where it holds no U+FFFD or the scan finds the octets well-formed.**
  `new String(…, UTF_8)` substitutes U+FFFD for what it cannot decode, so returning its text unchecked substitutes.
  `Sequences` tells the two apart, and not the JDK's reporting decoder, which decodes the whole input again before
  the scan could name the reason and index: so a refusal costs one JDK decode and a scan, and allocates nothing beyond
  the JDK's text but the exception
  (`Utf8Test.aReplacementCharacterTheOctetsEncodeIsDecodedAndOneAfterItIsNotTheRefusal`,
  `AgreementTest.utf8AgreesWithTheJdksReportingDecoder`, `UnitsParseAllocationTest.utf8Judged`, the suite's
  `replacement-character` family).
- **Ill-formed octets count by Unicode §3.9's maximal subparts, and the JDK is not the oracle for a surrogate's
  encoding.** For `ED` then `A0`–`BF` the JDK writes one U+FFFD where §3.9, `TextDecoder` and Python write one per
  octet: `ED A0 80` is three here. `AgreementTest.lengthsOverUtf8AgreeWithTheJdksSubstitutingDecoders` rewrites that
  `ED` before asking the JDK; an oracle that does not is wrong there, not the count
  (`CodePointsTest.eachMaximalSubpartOfAnIllFormedSequenceCountsOne`,
  `Utf16Test.eachMaximalSubpartOfAnIllFormedSequenceCountsOne`).
- **Measuring never refuses.** A lone surrogate is one code point and U+FFFD's three octets, in every `CharSequence`
  (`CodePointsTest.aLengthCountsALoneSurrogateOneInEveryCharSequence`,
  `Utf8Test.aLengthCountsALoneSurrogateAndACutPairAsUFFFDsThreeOctets`,
  `Utf8Test.aLoneSurrogatesThreeOctetsAreNotWhatTheJdkWrites`).
- **A bound answers as the length does, at every limit**, from the length in units alone where that settles it,
  reading no further than its answer needs, and without overflow at either end
  (`AgreementTest.theBoundsAgreeWithTheLengthsAtEveryLimitAroundThem`, `BoundStopTest`, which counts the reads of a
  `CharSequence` and of a direct `ByteBuffer`, whose `String` and `byte[]` copies no probe can watch,
  `AgreementTest.theCodePointBoundsOverUtf8AgreeWithTheLengthAtEveryLimitAroundIt`,
  `CodePointsTest.theBoundsReadNoCharacterWhereTheLengthInUnitsSettlesThem`,
  `CodePointsTest.aLimitPastEitherEndAnswersWithoutOverflow`, and the same two of `Utf8Test`). Those copies are safe
  unwatched: each loop's condition stops it at the limit, so reading further could cost time but never change an
  answer.
- **An index inside a character answers that character's start**, both ways, and only an index outside the text is an
  `IndexOutOfBoundsException`; over a range the unit index is absolute and the code-point index counts from `from`
  (`CodePointsTest.anOctetIndexCountsEachMaximalSubpartOneAndAnswersItsInsideWithItsStart`,
  `Utf16Test.aRangesCodePointIndexCountsFromItsStartAndAnswersAbsolute`, `Utf8Test.aCodePointIndexIsTheOctetItBeginsAt`,
  `HubVectorsTest`).
- **A read of a range reads nothing outside it.** A pair the range cuts leaves its half lone, a sequence it cuts is
  `TRUNCATED`, and a refusal's index is into the caller's array (`CodePointsTest.aCodePointPairsOnlyWithinTheRange`,
  `Utf16Test.aPairTheRangeCutsLeavesItsHalfLone`, `Utf8Test.aRangeIsJudgedAloneAndItsIndexIsIntoTheArray`,
  `HubVectorsTest`, whose ranges stand between a surrogate pair's halves and inside a four-octet sequence).
- **Every octet scan skips ASCII through `Sequences.ascii`**, and a new one starts from it, bounded by the end of what
  it may read, never the array's: a `long` read past it counts octets outside the range (`AsciiRunTest`, which fences
  every range). `Quote`'s writes are not scans: they write every octet they read, so there is nothing to skip.
- **A step reads from the index it is given, and is not the index conversion's rounding.** An index between a pair's
  halves reads the half it meets as itself, as `Character.codePointAt` and `codePointBefore` do, so `next` and
  `previous` always move; a step's range is on the side it reads toward, and a pair is judged within it
  (`CodePointsTest.aStepAnswersAsTheJdksCharacterDoesAtEveryIndex`,
  `CodePointsTest.anIndexBetweenAPairsHalvesReadsTheHalfItMeets`,
  `CodePointsTest.aStepsRangeIsOnTheSideItReadsTowardAndPairsOnlyWithinIt`, the suite's `choice-step-inside-pair`
  family).
- **A `ByteBuffer` is read by absolute index**, its position and limit untouched, and a slice's index is its own, not
  its array's (`Utf8Test.aBufferIsReadByAbsoluteIndexWithItsPositionAndLimitUntouched`,
  `Utf8Test.aSlicedBuffersIndexIsItsOwnNotTheArrays`,
  `QuoteTest.aBufferIsQuotedByAbsoluteIndexWithItsPositionAndLimitUntouched`, `HubVectorsTest`).
- **The quotation's escaped set is frozen**, a list of code points, never asked of the runtime's Unicode data, so that
  a quotation is the same on every runtime, Unicode version and port; what changes with each Unicode version is
  `ltr8-unicode-identifier`'s (`QuoteTest.theEscapedSetIsFrozen`, the suite's `choice-quotation` family). It is bounded
  at 40 code points and cuts no pair (`QuoteTest.theBoundCountsCodePointsAndCutsNoPair`).
- **`Quote.of` and `Quote.escape` share one write per type of text**, so a quotation of 40 code points or fewer is
  `"`, the escape and `"`; a second escaping path would let the two drift apart
  (`QuoteTest.aQuotationOfFortyCodePointsOrFewerIsItsEscapeInQuotes`, the suite's `choice-escape` family).
- **A refusal is a packed `long` (reason ordinal, index) until `Utf8.read` hands it to a `Utf8Refusal`**, so `isValid`
  allocates nothing. `ThrowingRefusal`, `Utf8Refusal.throwing()`, is the one place a `Utf8SyntaxException` is built,
  and nothing here catches one
  (`Utf8Test.readAnswersARefusalWithWhatTheRefusalReturnsAndTheThrowingOneThrowsWhatCheckThrows`,
  `UnitsParseAllocationTest.utf8Judged`).
- **The allocation figures the README states hold**, measured in the interpreter, each as a ceiling and zero as zero
  (`UnitsParseAllocationTest`, run by `parseAllocation`): a figure guards against a regression, and a JDK that
  allocates less has made none. The value a call is measured against is built as the call
  builds it, so that what the JDK spends on it cancels. They are of one object layout, which `parseAllocation` sets,
  since JDK 27's default differs, and a thrown refusal's of a stack made up to a fixed depth, since the runner's is
  not. A refusal's message is built without `String.format`, whose `Formatter` allocates differently on each JDK.
- **A refusal holds nothing of the input**: a refusal of UTF-8 is worded by `Utf8Refusal.detail` from the reason,
  the index and the length alone, and every exception any public method throws holds no character or octet of its
  input and has no cause (`RefusalHoldsNothingOfTheInputTest`, which calls every public method with an index outside
  the text).
- **The public types and members are those of the hub's `docs/surface.md`** (`PublicSurfaceTest`).
- **Every case of the hub's suite runs and passes, skipping none**, the count of each family and of each entry point
  asked asserted (`HubVectorsTest`, `HubRunnerTest`). An index refused is an `IndexOutOfBoundsException` itself: a
  subclass, as an array's own, is an index the library did not check. A failing case is a defect of the library or of
  the case, and either is a hub issue; neither the reader nor the case is bent to pass.

## Speed

No answer shows these, so no test holds them; each was measured, and the README's figures are what breaking one costs.

- **Every scan over `CharSequence` has a `String` copy.** `text instanceof String s ? scan(s, …) : scan(text, …)`, each
  a private method typed for its argument. One shared loop goes megamorphic on `charAt` once callers pass more than one
  type: measured 85 ns against 8.5 ns for a 40-character `String`. Merging the copies, or routing the `CharSequence`
  copy through a public entry point (which dispatches again), undoes it. `Quote`'s writes have the copy too, since
  `escape` reads the whole text. A private scan two classes share sits in the package-private `Sequences`, never
  behind another class's public method.
- **Each hot method stays under 325 bytes of bytecode**, the JIT's inline limit (`javap -c -p`); the copies are
  separate small methods for that reason.
