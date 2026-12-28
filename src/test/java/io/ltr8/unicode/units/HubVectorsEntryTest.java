package io.ltr8.unicode.units;

import io.ltr8.vectors.HubSuite.Counts;
import io.ltr8.vectors.HubSuite.Judge;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opentest4j.AssertionFailedError;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The port's entry point into the suite, {@link HubVectorsTest#tests}, over a planted suite: that it judges each case
 * through the reader's own faults, holds the README's own sections, the entry points asked and the cases judged to
 * their figures, and refuses a suite of another version; and not only that each check, called alone, holds.
 */
class HubVectorsEntryTest {

    static final String README = """
            # A planted suite

            The cases are written to version 3 of the case format.

            ## The limits

            No refusal of this library is a limit.

            <!-- common: begin -->
            <!-- common: end -->

            ## The formats

            | Format | The question | Reads | `accepted` |
            |---|---|---|---|
            | `code-points` | a | a text, and octets | an integer |
            | `utf16-units` | a | octets alone | an integer |
            | `utf8-octets` | a | a text alone | an integer |
            | `code-points-more-than` | a | a text, and octets | a |
            | `code-points-fewer-than` | a | a text, and octets | a |
            | `utf8-octets-more-than` | a | a text alone | a |
            | `utf8-octets-fewer-than` | a | a text alone | a |
            | `first-lone-surrogate` | a | a text alone | a |
            | `utf8-text` | a | octets alone | a |
            | `utf8-maximal-subpart` | a | octets alone | a |
            | `quotation` | a | a text, and octets | a |
            | `utf16-index-of-code-point` | a | a text alone | a |
            | `code-point-index-of-utf16` | a | a text alone | a |
            | `octet-index-of-code-point` | a | octets alone | a |
            | `code-point-index-of-octet` | a | octets alone | a |
            | `code-point-name` | a | no text: the option alone | a |
            | `code-point-at` | a | a text alone | a |
            | `code-point-before` | a | a text alone | a |
            | `next-code-point-index` | a | a text alone | a |
            | `previous-code-point-index` | a | a text alone | a |
            | `escape` | a | a text, and octets | a |

            ## The reasons

            | Reason | What is wrong | `index` |
            |---|---|---|
            | `INVALID_START` | a | that octet |
            | `INVALID_CONTINUATION` | a | the first octet of the sequence |
            | `TRUNCATED` | a | the first octet of the sequence |
            | `OUT_OF_RANGE` | a | none: the reason names no position |

            ## The options

            | Option | Format | Counts | Where a case does not set it |
            |---|---|---|---|
            | `max` | `code-points-more-than` | code points | every case sets it |
            | `min` | `code-points-fewer-than` | code points | every case sets it |
            | `max` | `utf8-octets-more-than` | UTF-8 octets | every case sets it |
            | `min` | `utf8-octets-fewer-than` | UTF-8 octets | every case sets it |
            | `index` | `utf16-index-of-code-point` | code points | every case sets it |
            | `index` | `code-point-index-of-utf16` | UTF-16 units | every case sets it |
            | `index` | `octet-index-of-code-point` | code points | every case sets it |
            | `index` | `code-point-index-of-octet` | octets | every case sets it |
            | `index` | `code-point-at`, `code-point-before`, `next-code-point-index`, `previous-code-point-index` | a | a |
            | `code_point` | `code-point-name` | nothing | every case sets it |

            ## The writer's reasons

            No format of this library has a writer's reason.

            ## The writer's options

            No option of this library is a writer's.

            ## The capabilities

            | Capability | Cases it marks | A port lacks it where |
            |---|---:|---|
            | `octets` | 2 | a |
            | `lone_surrogates` | 0 | a |
            | `utf16_steps` | 5 | a |
            | `first_lone_surrogate` | 1 | a |
            | `negative_options` | 1 | a |
            | `write_reasons` | 0 | a |
            | `count` | 0 | a |
            """;

    /**
     * The README's own sections, each planted otherwise so that the README parts from the reader in one way: a
     * writer's reason, a writer's option, a limit, a format read otherwise, an option of another format, a reason that
     * names an index or none, a format the README lacks, a section of a write's bounds, a section the reader reads
     * given twice, the second with a row, and a section it reads absent.
     */
    static final List<String[]> SECTIONS = List.of(
            new String[] {"No format of this library has a writer's reason.\n",
                    "No format of this library has a writer's reason.\n\n| `TRUNCATED` | `utf8-text` | a |\n"},
            new String[] {"No format of this library has a writer's reason.\n", "| `TRUNCATED` | `utf8-text` | a |\n"},
            new String[] {"No option of this library is a writer's.\n",
                    "No option of this library is a writer's.\n\n| `max` | `code-points-more-than` |\n"},
            new String[] {"No refusal of this library is a limit.\n", "| `OUT_OF_RANGE` | `code-point-at` | 1 |\n"},
            new String[] {"| `utf16-units` | a | octets alone |", "| `utf16-units` | a | a text, and octets |"},
            new String[] {"| `utf8-octets` | a | a text alone |", "| `utf8-octets` | a | a text, and octets |"},
            new String[] {"| `escape` | a | a text, and octets | a |\n", ""},
            new String[] {"| `max` | `code-points-more-than` |", "| `max` | `code-points-fewer-than` |"},
            new String[] {"| `code_point` | `code-point-name` |", "| `index` | `code-point-name` |"},
            new String[] {"| `TRUNCATED` | a | the first octet of the sequence |", "| `TRUNCATED` | a | none |"},
            new String[] {"| `OUT_OF_RANGE` | a | none: the reason names no position |", "| `OUT_OF_RANGE` | a | an |"},
            new String[] {"## The writer's reasons\n",
                    "## The constraints no write breaks\n\na\n\n## The writer's reasons\n"},
            new String[] {"## The writer's reasons\n",
                    "## The bounds of a run of digits\n\na\n\n## The writer's reasons\n"},
            new String[] {"## The writer's reasons\n",
                    "## The bounds of a text's exact value\n\na\n\n## The writer's reasons\n"},
            new String[] {"| `count` | 0 | a |\n",
                    "| `count` | 0 | a |\n\n## The writer's reasons\n\n| `TOO_LONG` | `escape` | planted |\n"},
            new String[] {"| `count` | 0 | a |\n",
                    "| `count` | 0 | a |\n\n## The limits\n\n| `OUT_OF_RANGE` | `code-point-name` | x | 1 |\n"},
            new String[] {"| `count` | 0 | a |\n", "| `count` | 0 | a |\n\n## The capabilities\n\n"
                    + "| Capability | Cases it marks | What |\n|---|---:|---|\n| `octets` | 1 | a |\n"
                    + "| `write_reasons` | 7 | a |\n"},
            new String[] {"## The writer's options\n", ""});

    /**
     * A case of each format, each of whose forms the reader asks: the count of a text, which a test plants wrong; a
     * step refused at an index below 0, which marks two capabilities; octets refused, and their maximal subpart.
     */
    private static final String CASES = """
            {"family": "fam", "about": "A test.", "cases": [
            {"id": "fam.1", "format": "code-points", "input": "xy", "accepted": %s},
            {"id": "fam.2", "format": "utf16-units", "input": "xy", "accepted": 2},
            {"id": "fam.3", "format": "utf8-octets", "input": "xy", "accepted": 2},
            {"id": "fam.4", "format": "code-points-more-than", "options": {"max": 1}, "input": "xy", "accepted": true},
            {"id": "fam.5", "format": "code-points-fewer-than", "options": {"min": 1}, "input": "xy", "accepted": false},
            {"id": "fam.6", "format": "utf8-octets-more-than", "options": {"max": 2}, "input": "xy", "accepted": false},
            {"id": "fam.7", "format": "utf8-octets-fewer-than", "options": {"min": 3}, "input": "xy", "accepted": true},
            {"id": "fam.8", "format": "first-lone-surrogate", "input": "xy", "accepted": {}},
            {"id": "fam.9", "format": "utf8-text", "octets": "f09f", "refused": {"reason": "TRUNCATED", "index": 0}},
            {"id": "fam.10", "format": "utf8-maximal-subpart", "octets": "f09f", "accepted": 2},
            {"id": "fam.11", "format": "quotation", "input": "xy", "accepted": "\\"xy\\""},
            {"id": "fam.12", "format": "escape", "input": "xy", "accepted": "xy"},
            {"id": "fam.13", "format": "utf16-index-of-code-point", "options": {"index": 1}, "input": "xy", \
            "accepted": 1},
            {"id": "fam.14", "format": "code-point-index-of-utf16", "options": {"index": 1}, "input": "xy", \
            "accepted": 1},
            {"id": "fam.15", "format": "octet-index-of-code-point", "options": {"index": 1}, "input": "xy", \
            "accepted": 1},
            {"id": "fam.16", "format": "code-point-index-of-octet", "options": {"index": 1}, "input": "xy", \
            "accepted": 1},
            {"id": "fam.17", "format": "code-point-name", "options": {"code_point": 65}, "input": "", \
            "accepted": "U+0041"},
            {"id": "fam.18", "format": "code-point-at", "options": {"index": -1}, "input": "xy", \
            "refused": {"reason": "OUT_OF_RANGE"}},
            {"id": "fam.19", "format": "code-point-at", "options": {"index": 0}, "input": "xy", "accepted": 120},
            {"id": "fam.20", "format": "code-point-before", "options": {"index": 1}, "input": "xy", "accepted": 120},
            {"id": "fam.21", "format": "next-code-point-index", "options": {"index": 0}, "input": "xy", "accepted": 1},
            {"id": "fam.22", "format": "previous-code-point-index", "options": {"index": 1}, "input": "xy", \
            "accepted": 0}
            ]}
            """;

    private static final Counts COUNTS = new Counts(Map.of("fam", 22), Map.of());

    private static Path suite(Path dir, String accepted) throws IOException {
        return suite(dir, accepted, README);
    }

    static Path suite(Path dir, String accepted, String readme) throws IOException {
        Files.writeString(dir.resolve("README.md"), readme, StandardCharsets.UTF_8);
        Files.writeString(dir.resolve("fam.json"), CASES.formatted(accepted), StandardCharsets.UTF_8);
        return dir;
    }

    /** Runs every test the entry point makes, in order, and answers the first failure, or null. */
    static Throwable run(Path cases, Counts counts, Map<String, Integer> asked, Judge judge) throws Throwable {
        for (DynamicTest test : HubVectorsTest.tests(cases, counts, asked, judge)) {
            try {
                test.getExecutable().execute();
            } catch (AssertionFailedError e) {
                return e;
            }
        }
        return null;
    }

    private static boolean says(Throwable failed, String what) {
        return failed != null && failed.getMessage().contains(what);
    }

    @Test
    void thePlantedSuiteHoldsAndAWrongAnswerFailsIt(@TempDir Path dir) throws Throwable {
        assertNull(run(suite(dir, "2"), COUNTS, null, HubVectorsTest::judge));
        Throwable wrong = run(suite(dir, "3"), COUNTS, null, HubVectorsTest::judge);
        assertTrue(says(wrong, "fam.1"), String.valueOf(wrong));
    }

    /** A README of another version is refused by the entry point before any case is judged. */
    @Test
    void aSuiteOfAnotherVersionIsRefused(@TempDir Path dir) throws Throwable {
        for (String other : List.of("version 2", "version 4")) {
            Throwable refused = run(suite(dir, "2", README.replace("version 3 of", other + " of")), COUNTS, null,
                    HubVectorsTest::judge);
            assertTrue(says(refused, "this reader reads version 3"), String.valueOf(refused));
        }
    }

    /** A README whose own sections part from the reader's fails the entry point, each planted alone. */
    @Test
    void theEntryPointHoldsTheReadmesOwnSections(@TempDir Path dir) throws Throwable {
        for (String[] plant : SECTIONS) {
            assertTrue(README.contains(plant[0]), plant[0]);
            Throwable failed = run(suite(dir, "2", README.replace(plant[0], plant[1])), COUNTS, null,
                    HubVectorsTest::judge);
            assertTrue(says(failed, "README"), plant[0] + " as " + plant[1] + ": " + failed);
        }
    }

    /**
     * Each section the reader reads, absent, fails the entry point; and so does a row of the capabilities given twice,
     * and the version stated twice, as 3 and then as 2.
     */
    @Test
    void theEntryPointHoldsEachSectionToOneAndTheVersionToOneLine(@TempDir Path dir) throws Throwable {
        for (String heading : HubVectorsTest.HEADINGS) {
            String from = "\n## " + heading + "\n";
            assertEquals(1, README.split(java.util.regex.Pattern.quote(from), -1).length - 1, heading);
            Throwable failed = run(suite(dir, "2", README.replace(from, "\n")), COUNTS, null, HubVectorsTest::judge);
            assertTrue(says(failed, "has no section " + heading), heading + ": " + failed);
        }
        Throwable twice = run(suite(dir, "2", README.replace("| `octets` | 2 | a |\n",
                "| `octets` | 2 | a |\n| `octets` | 2 | a |\n")), COUNTS, null, HubVectorsTest::judge);
        assertTrue(says(twice, "its README's capabilities have a row of octets twice"), String.valueOf(twice));
        String line = "The cases are written to version 3 of the case format.\n";
        Throwable versions = run(suite(dir, "2", README.replace(line, line + "\n"
                + line.replace("version 3", "version 2"))), COUNTS, null, HubVectorsTest::judge);
        assertTrue(says(versions, "states the version of the case format more than once"), String.valueOf(versions));
    }

    /** A judge that does not pass each case through the reader's own faults is seen by the tally of cases judged. */
    @Test
    void aJudgeThatBypassesTheReadersOwnFaultsFails(@TempDir Path dir) throws Throwable {
        Throwable bypassed = run(suite(dir, "2"), COUNTS, null, c -> List.of());
        assertTrue(says(bypassed, "the cases judged through the reader's own faults"), String.valueOf(bypassed));
        Throwable counted = run(suite(dir, "2"), new Counts(Map.of("fam", 21), Map.of()), null,
                HubVectorsTest::judge);
        assertTrue(says(counted, "fault of the reader: it counts"), String.valueOf(counted));
    }

    /**
     * The entry point holds the count of each entry point asked over the suite to the figure it is given: one more
     * of any, or one less, fails it, and so does a figure of its own where an entry point was never asked.
     */
    @Test
    void theEntryPointHoldsTheEntryPointsAskedToTheirFigures(@TempDir Path dir) throws Throwable {
        Path cases = suite(dir, "2");
        assertNull(run(cases, COUNTS, null, HubVectorsTest::judge));
        Map<String, Integer> asked = Entries.counted();
        assertEquals(new TreeSet<>(Entries.NAMES), Entries.bases(asked.keySet()),
                "the planted suite asks every entry point");
        assertNull(run(cases, COUNTS, asked, HubVectorsTest::judge));
        for (String name : List.of("CodePoints.at(CharSequence, int, int)[Recording]",
                "Utf8.read(ByteBuffer, int, int, Utf8Value, Utf8Refusal)[sliced]@told", "CodePoints.name(int)")) {
            assertTrue(asked.containsKey(name), name);
            for (int by : new int[] {1, -1}) {
                Map<String, Integer> wrong = new TreeMap<>(asked);
                wrong.merge(name, by, Integer::sum);
                Throwable failed = run(cases, COUNTS, wrong, HubVectorsTest::judge);
                assertTrue(says(failed, "the count of each entry point"), name + " " + by + ": " + failed);
            }
        }
    }

    /**
     * An entry point the suite never asks fails the entry point, though its count, and every other, is the figure
     * given: the planted suite without its case of {@code escape} never asks {@code Quote.escape}.
     */
    @Test
    void anEntryPointNeverAskedFails(@TempDir Path dir) throws Throwable {
        Path cases = suite(dir, "2");
        String escape = "{\"id\": \"fam.12\", \"format\": \"escape\", \"input\": \"xy\", \"accepted\": \"xy\"},\n";
        String all = Files.readString(cases.resolve("fam.json"), StandardCharsets.UTF_8);
        assertTrue(all.contains(escape), escape);
        Files.writeString(cases.resolve("fam.json"), all.replace(escape, ""), StandardCharsets.UTF_8);
        Counts fewer = new Counts(Map.of("fam", 21), Map.of());
        assertNull(run(cases, fewer, null, HubVectorsTest::judge));
        Map<String, Integer> asked = Entries.counted();
        assertTrue(asked.keySet().stream().noneMatch(name -> name.startsWith("Quote.escape(")), asked::toString);
        Throwable failed = run(cases, fewer, asked, HubVectorsTest::judge);
        assertTrue(says(failed, "an entry point never asked"), String.valueOf(failed));
    }

    /** The hub's own capabilities, as a case's content marks them, are counted against the README's rows of them. */
    @Test
    void theEntryPointHoldsTheHubsCapabilitiesToTheReadme(@TempDir Path dir) throws Throwable {
        for (String row : List.of("`utf16_steps` | 5", "`first_lone_surrogate` | 1", "`negative_options` | 1")) {
            String other = row.replaceFirst("\\d$", "9");
            Throwable failed = run(suite(dir, "2", README.replace(row, other)), COUNTS, null, HubVectorsTest::judge);
            assertTrue(says(failed, "marks 9 cases"), row + ": " + failed);
        }
    }
}
