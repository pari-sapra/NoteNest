package service;

import exception.InvalidNoteException;
import model.CsvImportResult;
import model.Note;
import util.InputValidator;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * CSV export and import (Lectures 26-27).
 *
 * File format (UTF-8, RFC 4180 style):
 *   id,title,content,category,tags
 *   - a field containing a comma, a double quote or a line break is wrapped in "..."
 *   - a double quote inside a quoted field is written twice ("")
 *   - several tags are separated by ';'  (e.g.  java;oop)
 *
 * IMPORT PIPELINE:
 *   file -> parse() into rows -> validate each row -> valid rows become draft Note objects
 *        -> rows that already exist in the database are skipped -> NoteService.importNotes() inserts the
 *           rest in ONE transaction (rollback if anything fails).
 * Import only ADDS notes. The 'id' column is ignored, so an existing note can never be overwritten.
 */
public class CsvService {

    public static final String[] HEADER = {"id", "title", "content", "category", "tags"};

    // =============== EXPORT ===============

    /** Writes all notes to 'file' (UTF-8). try-with-resources closes the file even if writing fails. */
    public Path exportToFile(List<Note> notes, Path file) throws IOException {
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            write(notes, writer);
        }
        return file;
    }

    /** Writes the CSV text to any Writer (so it can be unit-tested without files). */
    public void write(List<Note> notes, Writer out) throws IOException {
        out.write(String.join(",", HEADER));
        out.write("\r\n");
        for (Note n : notes) {
            out.write(String.join(",",
                    String.valueOf(n.getId()),
                    escape(n.getTitle()),
                    escape(n.getContent()),
                    escape(n.getCategoryName() == null ? "" : n.getCategoryName()),
                    escape(String.join(";", n.getTags()))));
            out.write("\r\n");
        }
    }

    /** Quotes a field when needed; doubles any quote inside it. */
    static String escape(String field) {
        if (field == null) {
            return "";
        }
        boolean needsQuotes = field.indexOf(',') >= 0 || field.indexOf('"') >= 0
                || field.indexOf('\n') >= 0 || field.indexOf('\r') >= 0
                || !field.equals(field.trim());
        return needsQuotes ? "\"" + field.replace("\"", "\"\"") + "\"" : field;
    }

    // =============== IMPORT ===============

    /** Reads, validates and stores a CSV file. Returns the report (valid, rejected, imported counts). */
    public CsvImportResult importFromFile(Path file, NoteService noteService) throws IOException, SQLException {
        CsvImportResult result;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            result = parse(reader);
        }
        // Skip notes that already exist (same title + content) so importing twice never duplicates data.
        Set<String> existing = noteService.getAllNotes().stream()
                .map(n -> key(n.getTitle(), n.getContent()))
                .collect(Collectors.toSet());
        List<Note> toInsert = new ArrayList<>();
        for (Note n : result.getValid()) {
            if (existing.contains(key(n.getTitle(), n.getContent()))) {
                result.addRejected(0, "'" + n.getTitle() + "' already exists in the database - skipped.");
            } else {
                toInsert.add(n);
            }
        }
        if (!toInsert.isEmpty()) {
            result.setImported(noteService.importNotes(toInsert).size());   // one transaction
        }
        return result;
    }

    /** Pure parsing + validation (no database). */
    public CsvImportResult parse(Reader reader) throws IOException {
        List<CsvRow> rows = readRows(reader);
        CsvImportResult result = new CsvImportResult();
        if (rows.isEmpty()) {
            throw new InvalidNoteException("The CSV file is empty.");
        }
        Map<String, Integer> col = headerIndex(rows.get(0));
        if (!col.containsKey("title") || !col.containsKey("content")) {
            throw new InvalidNoteException("The first line must be a header containing at least 'title' and 'content'.");
        }
        Set<String> seen = new LinkedHashSet<>();
        for (CsvRow row : rows.subList(1, rows.size())) {
            result.countRow();
            try {
                if (row.error != null) {
                    throw new InvalidNoteException(row.error);
                }
                Note note = toNote(row, col);
                if (!seen.add(key(note.getTitle(), note.getContent()))) {
                    throw new InvalidNoteException("duplicate of an earlier row in this file.");
                }
                result.addValid(note);
            } catch (InvalidNoteException e) {
                result.addRejected(row.line, e.getMessage());
            }
        }
        return result;
    }

    private static Map<String, Integer> headerIndex(CsvRow header) {
        Map<String, Integer> col = new HashMap<>();
        for (int i = 0; i < header.fields.size(); i++) {
            col.putIfAbsent(header.fields.get(i).trim().toLowerCase(Locale.ROOT), i);
        }
        return col;
    }

    private static Note toNote(CsvRow row, Map<String, Integer> col) {
        int needed = Math.max(col.get("title"), col.get("content")) + 1;
        if (row.fields.size() < needed) {
            throw new InvalidNoteException("too few columns (" + row.fields.size() + ").");
        }
        String title = row.fields.get(col.get("title"));
        String content = row.fields.get(col.get("content"));
        InputValidator.validateNote(title, content);                         // empty / too long -> rejected

        String category = optional(row, col, "category");
        if (!category.isEmpty()) {
            category = InputValidator.validateCategoryName(category);
        }
        List<String> tags = InputValidator.parseTags(optional(row, col, "tags").replace(';', ','));
        return Note.draft(title.trim(), content.trim(), category.isEmpty() ? null : category, tags);
    }

    private static String optional(CsvRow row, Map<String, Integer> col, String name) {
        Integer i = col.get(name);
        return (i == null || i >= row.fields.size()) ? "" : row.fields.get(i).trim();
    }

    static String key(String title, String content) {
        return title.trim().toLowerCase(Locale.ROOT) + "\u0000" + content.trim();
    }

    // =============== low-level CSV reader (state machine) ===============

    private static final class CsvRow {
        final int line;                       // line number where the record STARTS
        final List<String> fields = new ArrayList<>();
        String error;                         // set when the record is malformed
        CsvRow(int line) { this.line = line; }
    }

    /** Reads characters one by one; handles quotes, doubled quotes, commas and line breaks inside quotes. */
    static List<CsvRow> readRows(Reader source) throws IOException {
        Reader reader = source.markSupported() ? source : new java.io.BufferedReader(source);
        List<CsvRow> rows = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        CsvRow row = new CsvRow(1);
        boolean inQuotes = false;
        boolean fieldWasQuoted = false;
        boolean rowHasData = false;
        int line = 1;
        int c = reader.read();
        if (c == '\uFEFF') {
            c = reader.read();                // skip a UTF-8 byte-order mark (Excel adds one)
        }
        while (c != -1) {
            char ch = (char) c;
            if (inQuotes) {
                if (ch == '"') {
                    reader.mark(1);
                    int next = reader.read();
                    if (next == '"') {
                        field.append('"');                   // "" -> one literal quote
                    } else {
                        inQuotes = false;                    // closing quote
                        if (next != -1) {
                            reader.reset();
                        }
                    }
                } else {
                    if (ch == '\n') line++;
                    field.append(ch);                        // commas / line breaks are DATA here
                }
            } else if (ch == '"') {
                if (field.length() == 0 && !fieldWasQuoted) {
                    inQuotes = true;
                    fieldWasQuoted = true;
                } else {
                    row.error = "unexpected quote inside an unquoted field.";
                    field.append(ch);
                }
                rowHasData = true;
            } else if (ch == ',') {
                row.fields.add(field.toString());
                field.setLength(0);
                fieldWasQuoted = false;
                rowHasData = true;
            } else if (ch == '\r' || ch == '\n') {
                if (ch == '\r') {
                    reader.mark(1);
                    int next = reader.read();
                    if (next != '\n' && next != -1) reader.reset();
                }
                if (rowHasData || field.length() > 0 || !row.fields.isEmpty()) {
                    row.fields.add(field.toString());
                    rows.add(row);
                }
                field.setLength(0);
                fieldWasQuoted = false;
                rowHasData = false;
                line++;
                row = new CsvRow(line);
            } else {
                field.append(ch);
                rowHasData = true;
            }
            c = reader.read();
        }
        if (inQuotes) {
            row.error = "a quoted field is never closed (missing closing quote).";
        }
        if (rowHasData || field.length() > 0 || !row.fields.isEmpty()) {
            row.fields.add(field.toString());
            rows.add(row);
        }
        return rows;
    }
}
