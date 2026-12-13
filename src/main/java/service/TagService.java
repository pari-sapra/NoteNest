package service;

import database.DatabaseConnection;
import exception.DuplicateEntryException;
import exception.InvalidNoteException;
import model.Note;
import model.Tag;
import util.InputValidator;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class TagService {

    private final NoteService noteService;

    public TagService(NoteService noteService) {
        this.noteService = noteService;
    }

    /** Creates a new tag. Throws DuplicateEntryException if it already exists (case-insensitive). */
    public Tag addTag(String tagName) throws SQLException, DuplicateEntryException {
        String name = InputValidator.normalizeTag(tagName);
        try (Connection con = DatabaseConnection.getConnection()) {
            if (findTagId(con, name) != -1) {
                throw new DuplicateEntryException("Tag", name);
            }
            return new Tag(insertTag(con, name), name);
        }
    }

    public List<Tag> getAllTags() throws SQLException {
        List<Tag> tags = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT tag_id, tag_name FROM tags ORDER BY tag_name");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                tags.add(new Tag(rs.getInt("tag_id"), rs.getString("tag_name")));
            }
        }
        return tags;
    }

    /** All notes carrying the given tag (case-insensitive), newest update first. */
    public List<Note> getNotesByTag(String tagName) throws SQLException {
        String wanted = tagName.trim().toLowerCase();
        return noteService.getAllNotes().stream()
                .filter(n -> n.getTags().stream().anyMatch(t -> t.equalsIgnoreCase(wanted)))
                .sorted()
                .collect(Collectors.toList());
    }

    // ---------- helpers shared with NoteService (use the caller's connection/transaction) ----------

    static int findTagId(Connection con, String normalizedName) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement("SELECT tag_id FROM tags WHERE LOWER(tag_name) = ?")) {
            ps.setString(1, normalizedName.toLowerCase());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : -1;
            }
        }
    }

    private static int insertTag(Connection con, String name) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "INSERT INTO tags (tag_name) VALUES (?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
                throw new SQLException("Could not read generated tag ID.");
            }
        }
    }

    static int findOrCreateTagId(Connection con, String normalizedName) throws SQLException {
        int id = findTagId(con, normalizedName);
        return id != -1 ? id : insertTag(con, normalizedName);
    }

    /** Replaces all tags of a note by the given (already normalised) tag names. */
    static void replaceNoteTags(Connection con, int noteId, List<String> tagNames) throws SQLException {
        try (PreparedStatement del = con.prepareStatement("DELETE FROM note_tags WHERE note_id = ?")) {
            del.setInt(1, noteId);
            del.executeUpdate();
        }
        try (PreparedStatement ins = con.prepareStatement("INSERT INTO note_tags (note_id, tag_id) VALUES (?, ?)")) {
            for (String name : tagNames) {
                ins.setInt(1, noteId);
                ins.setInt(2, findOrCreateTagId(con, name));
                ins.addBatch();
            }
            ins.executeBatch();
        }
    }
}
