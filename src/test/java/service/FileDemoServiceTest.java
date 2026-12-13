package service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import util.Pair;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FileDemoServiceTest {

    private final FileDemoService demo = new FileDemoService();
    @TempDir Path tmp;

    @Test
    void bytesAreMoreThanCharactersBecauseOfUtf8() throws IOException {
        Path f = demo.writeSampleFile(tmp.resolve("a.txt"));
        int chars = demo.countCharacters(f);
        int bytes = demo.countBytes(f);
        assertEquals(FileDemoService.SAMPLE_TEXT.length(), chars);
        assertEquals(chars + 1 + 2, bytes, "e-acute needs 2 bytes (+1) and the rupee sign 3 bytes (+2)");
    }

    @Test
    void streamTokenizerCountsWordsAndNumbers() throws IOException {
        Path f = demo.writeSampleFile(tmp.resolve("b.txt"));
        Pair<Integer, Integer> counts = demo.countTokens(f);
        assertEquals(3, counts.getSecond(), "250, 3 and 42");
    }

    @Test
    void runDemoProducesIdenticalByteCopy() throws IOException {
        List<String> lines = demo.runDemo(tmp.resolve("demo"));
        assertEquals(6, lines.size());
        assertTrue(lines.get(4).contains("identical"));
        assertEquals(-1, Files.mismatch(tmp.resolve("demo/file_demo.txt"), tmp.resolve("demo/file_demo_copy.txt")));
    }

    @Test
    void missingFileGivesIOException() {
        assertThrows(IOException.class, () -> demo.countBytes(tmp.resolve("nope.txt")));
        assertThrows(IOException.class, () -> demo.countCharacters(tmp.resolve("nope.txt")));
    }

    @Test
    void exportServiceCharacterAndByteStreamsRoundTrip() throws IOException {
        ExportService es = new ExportService();
        Path src = demo.writeSampleFile(tmp.resolve("src.txt"));
        Path dst = tmp.resolve("dst.txt");
        es.copyFile(src, dst);
        assertEquals(es.readTextFile(src), es.readTextFile(dst));
        assertEquals("note", ExportService.slugify("!!!"));
        assertEquals("java-inheritance", ExportService.slugify("Java Inheritance!"));
    }
}
