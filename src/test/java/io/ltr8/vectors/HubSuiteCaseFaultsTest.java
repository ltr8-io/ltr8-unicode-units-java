package io.ltr8.vectors;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The reader's faults of a case, judged by planted files: what it must find before any port is asked the case, of
 * formats of this library's shape, none of which writes or bounds a length.
 */
class HubSuiteCaseFaultsTest {

    private static final Map<String, HubSuite.Format> FORMATS = Map.of(
            "utf8-text", new HubSuite.Format(Set.of(), Map.of("TRUNCATED", true), Set.of()).writingNothing(),
            "code-point-at", new HubSuite.Format(Set.of("index"), Map.of("OUT_OF_RANGE", false), Set.of())
                    .writingNothing(),
            "code-points-more-than", HubSuite.Format.whether(Set.of("max")));

    /** The faults of a file of one case, of the keys after its id. */
    private static List<String> faults(Path dir, String keys) throws IOException {
        Path file = dir.resolve("fam.json");
        Files.writeString(file, "{\"family\": \"fam\", \"about\": \"A test.\", \"cases\": [\n"
                + "{\"id\": \"fam.1\", " + keys + "}\n"
                + "]}\n", StandardCharsets.US_ASCII);
        return HubSuite.read(file, FORMATS, c -> List.of(), new HashMap<>()).faults();
    }

    /** A format that writes nothing has no case of a value, and no case accepted with what it wrote. */
    @Test
    void aFormatThatWritesNothingHasNoValueAndNothingWritten(@TempDir Path dir) throws IOException {
        assertEquals(List.of(), faults(dir, "\"format\": \"utf8-text\", \"octets\": \"78\", \"accepted\": \"x\""));
        List<String> value = faults(dir, "\"format\": \"utf8-text\", \"value\": \"x\", \"written\": \"x\"");
        assertTrue(value.size() == 1 && value.get(0).contains("holds a value, and its format writes nothing"),
                value.toString());
        List<String> written = faults(dir, "\"format\": \"utf8-text\", \"octets\": \"78\", \"accepted\": \"x\","
                + " \"written\": \"x\"");
        assertTrue(written.size() == 1 && written.get(0).contains("holds written, and its format writes nothing"),
                written.toString());
    }

    /** A count stands beside a refusal for a length alone, and no format of this library refuses for one. */
    @Test
    void aCountBesideNoLengthIsAFault(@TempDir Path dir) throws IOException {
        String step = "\"format\": \"code-point-at\", \"options\": {\"index\": 2}, \"input\": \"xy\", \"refused\": ";
        assertEquals(List.of(), faults(dir, step + "{\"reason\": \"OUT_OF_RANGE\"}"));
        List<String> counted = faults(dir, step + "{\"reason\": \"OUT_OF_RANGE\", \"count\": 2}");
        assertTrue(counted.size() == 1 && counted.get(0).contains("count beside no constraint that bounds a length"),
                counted.toString());
        List<String> bound = faults(dir, "\"format\": \"code-points-more-than\", \"options\": {\"max\": 1},"
                + " \"input\": \"xy\", \"refused\": {\"constraint\": \"max\", \"count\": 2}");
        assertTrue(bound.stream().anyMatch(f -> f.contains("count beside no constraint that bounds a length")),
                bound.toString());
    }

    /** An index counts the octets, and their end is their length: an index past it is the case's fault. */
    @Test
    void anIndexPastTheEndOfItsOctetsIsAFaultOfTheCase(@TempDir Path dir) throws IOException {
        String cut = "\"format\": \"utf8-text\", \"octets\": \"f09f\", \"refused\": ";
        assertEquals(List.of(), faults(dir, cut + "{\"reason\": \"TRUNCATED\", \"index\": 2}"));
        List<String> past = faults(dir, cut + "{\"reason\": \"TRUNCATED\", \"index\": 3}");
        assertTrue(past.size() == 1 && past.get(0).contains("past the end of its text"), past.toString());
        List<String> none = faults(dir, "\"format\": \"code-point-at\", \"options\": {\"index\": 2}, \"input\": \"xy\","
                + " \"refused\": {\"reason\": \"OUT_OF_RANGE\", \"index\": 0}");
        assertEquals(1, none.size(), "an index beside a reason that names none: " + none);
    }
}
