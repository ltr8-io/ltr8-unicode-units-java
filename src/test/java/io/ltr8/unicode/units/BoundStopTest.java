package io.ltr8.unicode.units;

import static io.ltr8.unicode.units.CodePointsTest.PAIR;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A bound reads only until what is left cannot change its answer: no answer shows a scan that reads on, so here the
 * reads are counted. A text counts each {@code charAt}; octets are a mapped file cut short under its mapping, whose
 * octets past the cut fault when read.
 *
 * <p>A {@code String} and a {@code byte[]} are read by copies of these scans that no probe can watch.
 */
class BoundStopTest {

    @Test
    void aCodePointBoundOverATextStopsOnceThePairsLeftCannotChangeIt() {
        Counting text = new Counting(PAIR.repeat(4) + "a".repeat(100));
        assertFalse(CodePoints.isLongerThan(text, 104));
        assertEquals(8, text.reads(), "the four pairs it wants, and no further");
        assertTrue(CodePoints.isShorterThan(text, 105));
        assertEquals(8, text.reads());

        text = new Counting("a".repeat(100) + PAIR.repeat(4));
        assertTrue(CodePoints.isLongerThan(text, 103));
        assertEquals(99, text.reads(), "until the nine units left cannot hold the five pairs it wants");
        assertFalse(CodePoints.isShorterThan(text, 104));
        assertEquals(99, text.reads());
    }

    @Test
    void anOctetBoundOverATextStopsOnceTheCharactersLeftCannotChangeIt() {
        Counting text = new Counting("é".repeat(10) + "a".repeat(90));
        assertTrue(Utf8.isLongerThan(text, 109));
        assertEquals(10, text.reads(), "until it is past the bound");
        assertFalse(Utf8.isLongerThan(text, 115));
        assertEquals(98, text.reads(), "until the two units left, at most four octets past them, cannot add six");
        assertFalse(Utf8.isShorterThan(text, 105));
        assertEquals(5, text.reads(), "until it has the octets the bound asks");

        text = new Counting("a".repeat(100));
        assertTrue(Utf8.isShorterThan(text, 105));
        assertEquals(98, text.reads(), "until the two units left cannot add the five octets missing");
    }

    /** Half a mapping of 128 KiB, cut where every page size divides it: a read of the other half faults. */
    private static final int READABLE = 64 * 1024;

    @Test
    void aCodePointBoundOverOctetsStopsOnceTheOctetsLeftCannotChangeIt(@TempDir Path dir) throws IOException {
        // Four-octet sequences, each saving three, then a long's octets of ASCII, which the skip may read with the
        // last sequence's.
        byte[] sequences = "a".repeat(READABLE).getBytes(StandardCharsets.US_ASCII);
        for (int i = 0; i < READABLE - Long.BYTES; i += 4) {
            System.arraycopy(PAIR.getBytes(StandardCharsets.UTF_8), 0, sequences, i, 4);
        }
        ByteBuffer octets = cutShort(dir.resolve("sequences"), sequences);
        // The 16,382 sequences in the readable half save the 49,146 octets the bound asks.
        assertFalse(CodePoints.isLongerThan(octets, 2 * READABLE - 49_146));
        assertTrue(CodePoints.isShorterThan(octets, 2 * READABLE - 49_145));

        ByteBuffer ascii = cutShort(dir.resolve("ascii"), "a".repeat(READABLE).getBytes(StandardCharsets.US_ASCII));
        // Saving 49,153 octets takes 65,538, at least, which the octets from the readable half's last on cannot hold.
        assertTrue(CodePoints.isLongerThan(ascii, 2 * READABLE - 49_153));
        assertFalse(CodePoints.isShorterThan(ascii, 2 * READABLE - 49_152));
    }

    /** Twice {@code readable}'s length mapped, the file then cut to {@code readable} alone. */
    private static ByteBuffer cutShort(Path file, byte[] readable) throws IOException {
        Files.write(file, readable);
        ByteBuffer octets;
        try (FileChannel channel = FileChannel.open(file, StandardOpenOption.READ, StandardOpenOption.WRITE)) {
            channel.write(ByteBuffer.wrap(new byte[readable.length]), readable.length);
            octets = channel.map(FileChannel.MapMode.READ_ONLY, 0, 2L * readable.length);
            channel.truncate(readable.length);
        }
        assertEquals(readable[readable.length - 1], octets.get(readable.length - 1));
        assertThrows(InternalError.class, () -> octets.get(readable.length), "the probe faults past the cut");
        return octets;
    }

    /** A text whose reads are counted, and which nothing reads but by {@code charAt}. */
    private static final class Counting implements CharSequence {

        private final String text;
        private int reads;

        Counting(String text) {
            this.text = text;
        }

        /** The reads since the last asked. */
        int reads() {
            int counted = reads;
            reads = 0;
            return counted;
        }

        @Override
        public int length() {
            return text.length();
        }

        @Override
        public char charAt(int index) {
            reads++;
            return text.charAt(index);
        }

        @Override
        public CharSequence subSequence(int start, int end) {
            throw new AssertionError();
        }

        @Override
        public String toString() {
            throw new AssertionError();
        }
    }
}
