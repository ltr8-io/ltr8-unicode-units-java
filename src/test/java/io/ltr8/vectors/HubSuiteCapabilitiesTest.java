package io.ltr8.vectors;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * The reader's check of the README's table of capabilities against the cases it marks, judged by planted tables: a
 * count that differs either way, a row missing and a capability of an answer without a row each give a fault, and the
 * table that agrees none.
 */
class HubSuiteCapabilitiesTest {

    private static final String TABLE = """
            # The cases

            ## The capabilities

            | Capability | Cases it marks | A port lacks it where |
            |---|---:|---|
            | `octets` | 4,539 | its reads take a string |
            | `utf16_steps` | 9 | its string's index is no UTF-16 unit's |
            | `write_reasons` | 0 | its write's refusal carries no reason |
            | `count` | 0 | its refusal for a length carries no count |

            ## After
            """;

    private static Path readme(Path dir, String text) throws IOException {
        Files.writeString(dir.resolve("README.md"), text, StandardCharsets.UTF_8);
        return dir;
    }

    @Test
    void eachDifferenceOfTheTableAndTheMarksIsAFault(@TempDir Path dir) throws IOException {
        Path cases = readme(dir, TABLE);
        Map<String, Integer> marked = Map.of("octets", 4539, "utf16_steps", 9);
        assertEquals(List.of(), HubSuite.capabilities(cases, marked));
        assertFalse(HubSuite.capabilities(cases, Map.of("octets", 4538, "utf16_steps", 9)).isEmpty(),
                "a count the reader marks fewer of");
        assertFalse(HubSuite.capabilities(cases, Map.of("octets", 4539, "utf16_steps", 10)).isEmpty(),
                "a count the reader marks more of");
        assertFalse(HubSuite.capabilities(cases, Map.of("octets", 4539, "utf16_steps", 9, "count", 1)).isEmpty(),
                "an answer's capability the reader marks, of a row of 0");
        assertFalse(HubSuite.capabilities(cases, Map.of("octets", 4539, "utf16_steps", 9, "lone_surrogates", 4))
                .isEmpty(), "a mark with no row");
        String dropped = TABLE.replace("| `utf16_steps` | 9 | its string's index is no UTF-16 unit's |\n", "");
        assertFalse(HubSuite.capabilities(readme(dir, dropped), marked).isEmpty(), "a row dropped");
        String twice = TABLE.replace("| `octets` | 4,539 | its reads take a string |\n",
                "| `octets` | 4,539 | its reads take a string |\n| `octets` | 4,539 | again |\n");
        assertEquals(List.of("fault of the suite: its README's capabilities have a row of octets twice"),
                HubSuite.capabilities(readme(dir, twice), marked), "a row twice");
        String noCount = TABLE.replace("| `count` | 0 | its refusal for a length carries no count |\n", "");
        assertFalse(HubSuite.capabilities(readme(dir, noCount), marked).isEmpty(),
                "an answer's capability with no row");
    }
}
