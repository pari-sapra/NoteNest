package service;

import util.Pair;

import java.io.FileInputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.StreamTokenizer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Small, visible demonstration of Lecture 25:
 *   character streams (FileWriter / FileReader)  -> work with CHARACTERS (text, encoding aware)
 *   byte streams (FileInputStream / FileOutputStream) -> work with raw BYTES (any file type)
 *   StreamTokenizer -> splits text into word and number tokens.
 * One character can need several bytes in UTF-8 (the euro/rupee sign needs 3), so the counts differ.
 */
public class FileDemoService {

    /** Text with non-ASCII characters so that bytes and characters differ. */
    public static final String SAMPLE_TEXT =
            "NoteNest file demo\n"
          + "Caf\u00e9 notes cost \u20b9 250 for 3 notebooks.\n"
          + "Streams read 42 bytes or characters.\n";

    private final ExportService exportService = new ExportService();

    /** 1. Text-file creation with a character stream. */
    public Path writeSampleFile(Path file) throws IOException {
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        try (FileWriter writer = new FileWriter(file.toFile(), StandardCharsets.UTF_8)) {
            writer.write(SAMPLE_TEXT);
        }
        return file;
    }

    /** 2. Reading with a character stream: one read() call = one character. */
    public int countCharacters(Path file) throws IOException {
        int count = 0;
        try (Reader reader = new FileReader(file.toFile(), StandardCharsets.UTF_8)) {
            while (reader.read() != -1) {
                count++;
            }
        }
        return count;
    }

    /** 3. Reading with a byte stream: one read() call = one byte. */
    public int countBytes(Path file) throws IOException {
        int count = 0;
        try (InputStream in = new FileInputStream(file.toFile())) {
            while (in.read() != -1) {
                count++;
            }
        }
        return count;
    }

    /** 4. StreamTokenizer: returns (number of words, number of numbers). Default syntax parses numbers. */
    public Pair<Integer, Integer> countTokens(Path file) throws IOException {
        int words = 0;
        int numbers = 0;
        try (Reader reader = new FileReader(file.toFile(), StandardCharsets.UTF_8)) {
            StreamTokenizer st = new StreamTokenizer(reader);
            st.wordChars('\u00c0', '\u024f');        // treat accented letters (e.g. e-acute) as word characters
            while (st.nextToken() != StreamTokenizer.TT_EOF) {
                if (st.ttype == StreamTokenizer.TT_WORD) {
                    words++;
                } else if (st.ttype == StreamTokenizer.TT_NUMBER) {
                    numbers++;
                }
            }
        }
        return new Pair<>(words, numbers);
    }

    /** Runs all steps inside 'folder' and returns printable result lines. */
    public List<String> runDemo(Path folder) throws IOException {
        List<String> out = new ArrayList<>();
        Path original = writeSampleFile(folder.resolve("file_demo.txt"));
        out.add("1. Character stream (FileWriter) created : " + original);

        int chars = countCharacters(original);
        int bytes = countBytes(original);
        out.add("2. Read with FileReader (characters)     : " + chars);
        out.add("3. Read with FileInputStream (bytes)     : " + bytes);
        out.add("   -> " + (bytes - chars) + " extra byte(s): some characters need 2-3 bytes in UTF-8.");

        Path copy = folder.resolve("file_demo_copy.txt");
        exportService.copyFile(original, copy);                     // FileInputStream + FileOutputStream
        boolean same = Files.mismatch(original, copy) == -1;
        out.add("4. Byte-stream copy created              : " + copy + (same ? "  (identical)" : "  (DIFFERENT!)"));

        Pair<Integer, Integer> tokens = countTokens(original);
        out.add("5. StreamTokenizer found                 : " + tokens.getFirst() + " words, "
                + tokens.getSecond() + " numbers");
        return out;
    }
}
