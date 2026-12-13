package service;

import model.Note;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** File handling: character streams (FileWriter/FileReader) and byte streams (FileInput/OutputStream). */
public class ExportService {

    public static final Path EXPORT_DIR = Paths.get("exports");

    public Path exportNoteToTextFile(Note note) throws IOException {
        return exportNoteToTextFile(note, EXPORT_DIR);
    }

    /** Writes one note into a .txt file inside 'directory' (created if missing). */
    public Path exportNoteToTextFile(Note note, Path directory) throws IOException {
        if (note == null) {
            throw new IllegalArgumentException("Note must not be null.");
        }
        Files.createDirectories(directory);
        Path file = directory.resolve("note_" + note.getId() + "_" + slugify(note.getTitle()) + ".txt");
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file.toFile(), StandardCharsets.UTF_8))) {
            writer.write(buildText(note));
        }
        return file;
    }

    static String buildText(Note note) {
        StringBuilder sb = new StringBuilder();
        sb.append("================ NOTENEST NOTE EXPORT ================\n");
        sb.append("Title         : ").append(note.getTitle()).append('\n');
        sb.append("Category      : ").append(note.getCategoryLabel()).append('\n');
        sb.append("Tags          : ").append(note.getTagsText()).append('\n');
        sb.append("Created       : ").append(note.getCreatedAt() == null ? "-" : note.getCreatedAt().format(Note.DATE_FORMAT)).append('\n');
        sb.append("Last modified : ").append(note.getUpdatedAt() == null ? "-" : note.getUpdatedAt().format(Note.DATE_FORMAT)).append('\n');
        sb.append("------------------------------------------------------\n");
        sb.append(note.getContent()).append('\n');
        return sb.toString();
    }

    /** Reads a text file using a character stream (FileReader). */
    public String readTextFile(Path file) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new FileReader(file.toFile(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString();
    }

    /** Copies a file using BYTE streams. */
    public void copyFile(Path source, Path target) throws IOException {
        try (InputStream in = new FileInputStream(source.toFile());
             OutputStream out = new FileOutputStream(target.toFile())) {
            byte[] buffer = new byte[4096];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
        }
    }

    /** "Java Inheritance!" -> "java-inheritance" (safe for file names). */
    static String slugify(String title) {
        String slug = title.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (slug.length() > 40) {
            slug = slug.substring(0, 40);
        }
        return slug.isEmpty() ? "note" : slug;
    }
}
