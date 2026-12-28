package io.ltr8.vectors;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opentest4j.AssertionFailedError;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The suite's entry point over a planted suite: that it calls each check of the whole suite, and not only that each
 * check, called alone, holds.
 */
class HubSuiteEntryTest {

    private static final Map<String, HubSuite.Format> FORMATS = Map.of("utf8-text",
            new HubSuite.Format(Set.of(), Map.of("TRUNCATED", true), Set.of()).writingNothing());

    private static final HubSuite.Counts ONE = new HubSuite.Counts(Map.of("fam", 1), Map.of());

    private static Path suite(Path dir, int octets) throws IOException {
        Files.writeString(dir.resolve("README.md"), """
                # A planted suite

                The cases are written to version 3 of the case format.

                <!-- common: begin -->
                <!-- common: end -->

                ## The capabilities

                | Capability | Cases | What |
                |---|---|---|
                | `octets` | %d | its read takes no octets |
                | `write_reasons` | 0 | its write's refusal carries no reason |
                | `count` | 0 | its length refusal carries no count |
                """.formatted(octets), StandardCharsets.UTF_8);
        Files.writeString(dir.resolve("fam.json"), "{\"family\": \"fam\", \"about\": \"A test.\", \"cases\": [\n"
                + "{\"id\": \"fam.1\", \"format\": \"utf8-text\", \"octets\": \"61f0\", \"refused\": {\"reason\":"
                + " \"TRUNCATED\", \"index\": 1}}\n]}\n", StandardCharsets.US_ASCII);
        return dir;
    }

    /** Runs every test the entry point makes, in order, and answers the last's failure, or null. */
    private static Throwable run(Path cases) throws Throwable {
        return run(cases, Set.of(), ONE);
    }

    private static Throwable run(Path cases, Set<String> lacks, HubSuite.Counts counts) throws Throwable {
        List<DynamicTest> tests = HubSuite.tests(cases, "planted", FORMATS, c -> List.of(), lacks, counts,
                c -> List.of());
        for (DynamicTest test : tests.subList(0, tests.size() - 1)) {
            test.getExecutable().execute();
        }
        try {
            tests.get(tests.size() - 1).getExecutable().execute();
            return null;
        } catch (AssertionFailedError e) {
            return e;
        }
    }

    /**
     * The reader reads version 3 alone: a README stating another version, or none before the contract, is refused,
     * and the entry point refuses that suite before any case is judged.
     */
    @Test
    void aSuiteOfAnotherVersionIsRefused(@TempDir Path dir) throws Throwable {
        Path cases = suite(dir, 1);
        assertNull(HubSuite.version(cases));
        String readme = Files.readString(cases.resolve("README.md"), StandardCharsets.UTF_8);
        for (String other : List.of("version 2", "version 4", "version 30")) {
            Files.writeString(cases.resolve("README.md"), readme.replace("version 3 of", other + " of"),
                    StandardCharsets.UTF_8);
            assertEquals("fault of the suite: it is written to " + other + " of the case format; this reader reads"
                    + " version 3", HubSuite.version(cases));
            Throwable refused = run(cases);
            assertTrue(refused != null && refused.getMessage().contains("written to " + other), other);
        }
        Files.writeString(cases.resolve("README.md"), readme.replace("The cases are written to version 3 of the case"
                + " format.\n", "").replace("<!-- common: end -->", "The cases are written to version 3 of the case"
                + " format.\n<!-- common: end -->"), StandardCharsets.UTF_8);
        assertTrue(HubSuite.version(cases).contains("states no version"), "a version quoted in the contract alone");
        assertEquals(Set.of(3), HubSuite.READS);
    }

    /** A README that states its version twice, as 3 and then as 2, is refused as the hub's checker refuses it. */
    @Test
    void aVersionStatedTwiceIsRefused(@TempDir Path dir) throws Throwable {
        Path cases = suite(dir, 1);
        String readme = Files.readString(cases.resolve("README.md"), StandardCharsets.UTF_8);
        String line = "The cases are written to version 3 of the case format.\n";
        Files.writeString(cases.resolve("README.md"), readme.replace(line, line + "\n"
                + line.replace("version 3", "version 2")), StandardCharsets.UTF_8);
        assertEquals("fault of the suite: its README states the version of the case format more than once, as version"
                + " 3 and as version 2; this reader reads version 3", HubSuite.version(cases));
        Throwable refused = run(cases);
        assertTrue(refused != null && refused.getMessage().contains("more than once"), String.valueOf(refused));
    }

    /**
     * A capability of an answer, {@code write_reasons} or {@code count}, declared where it marks no case, is no fault
     * of the reader: the port may lack it, and no case is skipped.
     */
    @Test
    void aCapabilityOfAnAnswerDeclaredWhereItMarksNoCaseIsNoFault(@TempDir Path dir) throws Throwable {
        Path cases = suite(dir, 1);
        for (Set<String> declared : List.of(Set.of("write_reasons"), Set.of("count"), Set.of("write_reasons", "count"))) {
            assertNull(run(cases, declared, ONE), declared::toString);
        }
    }

    /** A format whose rule of a length is no option, and which writes, so that a case can hold a count. */
    private static final Map<String, HubSuite.Format> LENGTHS = Map.of("planted", new HubSuite.Format(Set.of(),
            Map.of("LENGTH", true), Set.of("max_length")).writer(Set.of(), Set.of()));

    private static final String ANSWERS = """
            # A planted suite

            The cases are written to version 3 of the case format.

            <!-- common: begin -->
            <!-- common: end -->

            ## The capabilities

            | Capability | Cases | What |
            |---|---|---|
            | `write_reasons` | 1 | its write's refusal carries no reason |
            | `count` | 2 | its length refusal carries no count |
            """;

    /**
     * A declaration of a capability of an answer skips no case it marks: a value refused, which marks both, and a text
     * refused for a length, which marks {@code count}, are each judged, and every test passes.
     */
    @Test
    void aCapabilityOfAnAnswerDeclaredSkipsNoCase(@TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve("README.md"), ANSWERS, StandardCharsets.UTF_8);
        Files.writeString(dir.resolve("fam.json"), "{\"family\": \"fam\", \"about\": \"A test.\", \"cases\": [\n"
                + "{\"id\": \"fam.1\", \"format\": \"planted\", \"value\": {\"octets\": \"00\"}, \"refused\":"
                + " {\"constraint\": \"max_length\", \"count\": 40}},\n"
                + "{\"id\": \"fam.2\", \"format\": \"planted\", \"input\": \"0\", \"refused\":"
                + " {\"constraint\": \"max_length\", \"count\": 1}}\n]}\n", StandardCharsets.US_ASCII);
        for (Set<String> declared : List.of(Set.of("write_reasons"), Set.of("count"), Set.of("write_reasons", "count"))) {
            List<String> judged = new ArrayList<>();
            List<String> failures = new ArrayList<>();
            for (DynamicTest test : HubSuite.tests(dir, "planted", LENGTHS, c -> List.of(), declared,
                    new HubSuite.Counts(Map.of("fam", 2), Map.of()), c -> {
                        judged.add(c.id());
                        return List.of();
                    })) {
                try {
                    test.getExecutable().execute();
                    failures.add(null);
                } catch (Throwable e) {
                    failures.add(test.getDisplayName() + ": " + e.getMessage());
                }
            }
            assertEquals(Arrays.asList(null, null), failures, declared::toString);
            assertEquals(List.of("fam.1", "fam.2"), judged, declared + " skips no case");
        }
    }

    /** The entry point holds the README's table of capabilities to the cases it marks, either way. */
    @Test
    void theEntryPointHoldsTheReadmesCapabilitiesToTheMarks(@TempDir Path dir) throws Throwable {
        assertNull(run(suite(dir, 1)));
        Throwable more = run(suite(dir, 5));
        assertTrue(more != null && more.getMessage().contains("the README's capabilities say octets marks 5 cases"),
                String.valueOf(more));
        Throwable fewer = run(suite(dir, 0));
        assertTrue(fewer != null && fewer.getMessage().contains("the README's capabilities say octets marks 0 cases"),
                String.valueOf(fewer));
    }

    /** The entry point holds the cases of each family to the figure at the pin, and a declaration to a case it marks. */
    @Test
    void theEntryPointHoldsTheCountsAndTheDeclarations(@TempDir Path dir) throws Throwable {
        Path cases = suite(dir, 1);
        Throwable counted = run(cases, Set.of(), new HubSuite.Counts(Map.of("fam", 2), Map.of()));
        assertTrue(counted != null && counted.getMessage().contains("fam 1 cases, where the pin has 2"),
                String.valueOf(counted));
        Throwable other = run(cases, Set.of(), new HubSuite.Counts(Map.of("fam", 1, "other", 1), Map.of()));
        assertTrue(other != null && other.getMessage().contains("other not run"), String.valueOf(other));
        Throwable skipped = run(cases, Set.of("octets"), ONE);
        assertTrue(skipped != null && skipped.getMessage().contains("skipped {octets=1}"), String.valueOf(skipped));
        Throwable declared = run(cases, Set.of("lone_surrogates"), ONE);
        assertTrue(declared != null && declared.getMessage().contains("which marks no case of the suite"),
                String.valueOf(declared));
    }
}
