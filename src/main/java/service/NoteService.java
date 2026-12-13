package service;

import database.DatabaseConnection;
import exception.NoteNotFoundException;
import model.Note;
import util.InputValidator;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** CRUD for notes. Create/update/delete run inside JDBC transactions. */
public class NoteService {

    private static final String SELECT_NOTES =
            "SELECT n.note_id, n.title, n.content, n.category_id, c.category_name, "
          + "n.created_at, n.updated_at, n.view_count "
          + "FROM notes n LEFT JOIN categories c ON n.category_id = c.category_id ";

    private final HistoryService historyService;

    public NoteService(HistoryService historyService) {
        this.historyService = historyService;
    }

    /** Creates a note (with tags) and returns its new ID. */
    public int createNote(String title, String content, Integer categoryId, List<String> tagNames)
            throws SQLException {
        InputValidator.validateNote(title, content);          // may throw InvalidNoteException
        try (Connection con = DatabaseConnection.getConnection()) {
            con.setAutoCommit(false);
            try {
                String sql = "INSERT INTO notes (title, content, category_id) VALUES (?, ?, ?)";
                int newId;
                try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, title.trim());
                    ps.setString(2, content.trim());
                    setNullableInt(ps, 3, categoryId);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("Could not read generated note ID.");
                        }
                        newId = keys.getInt(1);
                    }
                }
                TagService.replaceNoteTags(con, newId, tagNames);
                con.commit();
                return newId;
            } catch (SQLException | RuntimeException e) {     // multi-catch, then undo and re-throw
                con.rollback();
                throw e;
            }
        }
    }

    /** Creates one note from a draft whose category is given by NAME (quick-note parser). Returns the new ID. */
    public int createNote(Note draft) throws SQLException {
        return importNotes(List.of(draft)).get(0);
    }

    /**
     * Inserts many draft notes in ONE transaction (CSV import, quick notes).
     * All-or-nothing: if any insert fails, rollback() undoes every insert, so a bad import can never
     * leave a half-imported state. Existing notes are never updated or deleted - only new rows are added.
     * @return the new note IDs, in the same order as the drafts
     */
    public List<Integer> importNotes(List<Note> drafts) throws SQLException {
        for (Note d : drafts) {
            InputValidator.validateNote(d.getTitle(), d.getContent());      // fail early, before any SQL
        }
        List<Integer> ids = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection()) {
            con.setAutoCommit(false);
            try {
                for (Note d : drafts) {
                    ids.add(insertDraft(con, d));
                }
                con.commit();
                return ids;
            } catch (SQLException | RuntimeException e) {
                con.rollback();
                throw e;
            }
        }
    }

    private int insertDraft(Connection con, Note d) throws SQLException {
        Integer categoryId = d.getCategoryId();
        String catName = d.getCategoryName();
        if (catName != null && !catName.trim().isEmpty()) {
            categoryId = CategoryService.findOrCreateCategoryId(con, InputValidator.validateCategoryName(catName));
        }
        String sql = "INSERT INTO notes (title, content, category_id) VALUES (?, ?, ?)";
        int newId;
        try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, d.getTitle().trim());
            ps.setString(2, d.getContent().trim());
            setNullableInt(ps, 3, categoryId);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Could not read generated note ID.");
                }
                newId = keys.getInt(1);
            }
        }
        List<String> cleanTags = d.getTags().stream()
                .map(InputValidator::normalizeTag)
                .distinct()
                .collect(java.util.stream.Collectors.toList());
        TagService.replaceNoteTags(con, newId, cleanTags);
        return newId;
    }

    public List<Note> getAllNotes() throws SQLException {
        try (Connection con = DatabaseConnection.getConnection()) {
            List<Note> notes = new ArrayList<>();
            try (PreparedStatement ps = con.prepareStatement(SELECT_NOTES + "ORDER BY n.note_id");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    notes.add(mapRow(rs));
                }
            }
            attachTags(con, notes);
            return notes;
        }
    }

    public Note getNoteById(int noteId) throws SQLException, NoteNotFoundException {
        try (Connection con = DatabaseConnection.getConnection()) {
            return findNote(con, noteId);
        }
    }

    /**
     * Updates a note. The OLD title/content are saved to note_versions in the SAME transaction,
     * so history can never be lost and an update can never happen without its history entry.
     */
    public void updateNote(int noteId, String newTitle, String newContent, Integer categoryId,
                           List<String> tagNames) throws SQLException, NoteNotFoundException {
        InputValidator.validateNote(newTitle, newContent);
        try (Connection con = DatabaseConnection.getConnection()) {
            con.setAutoCommit(false);
            try {
                Note current = findNote(con, noteId);              // throws NoteNotFoundException
                historyService.saveVersion(con, current);          // 1) keep old version

                String sql = "UPDATE notes SET title = ?, content = ?, category_id = ?, "
                           + "updated_at = CURRENT_TIMESTAMP WHERE note_id = ?";
                try (PreparedStatement ps = con.prepareStatement(sql)) {   // 2) overwrite current
                    ps.setString(1, newTitle.trim());
                    ps.setString(2, newContent.trim());
                    setNullableInt(ps, 3, categoryId);
                    ps.setInt(4, noteId);
                    ps.executeUpdate();
                }
                TagService.replaceNoteTags(con, noteId, tagNames);
                con.commit();
            } catch (SQLException | NoteNotFoundException | RuntimeException e) {
                con.rollback();
                throw e;
            }
        }
    }

    /** Deletes a note. Its tag links and edit history are removed by ON DELETE CASCADE. */
    public void deleteNote(int noteId) throws SQLException, NoteNotFoundException {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("DELETE FROM notes WHERE note_id = ?")) {
            ps.setInt(1, noteId);
            if (ps.executeUpdate() == 0) {
                throw new NoteNotFoundException(noteId);
            }
        }
    }

    public void incrementViewCount(int noteId) throws SQLException {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "UPDATE notes SET view_count = view_count + 1 WHERE note_id = ?")) {
            ps.setInt(1, noteId);
            ps.executeUpdate();
        }
    }

    // ---------- private helpers ----------

    private Note findNote(Connection con, int noteId) throws SQLException, NoteNotFoundException {
        try (PreparedStatement ps = con.prepareStatement(SELECT_NOTES + "WHERE n.note_id = ?")) {
            ps.setInt(1, noteId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new NoteNotFoundException(noteId);
                }
                Note note = mapRow(rs);
                List<Note> single = new ArrayList<>();
                single.add(note);
                attachTags(con, single);
                return note;
            }
        }
    }

    private Note mapRow(ResultSet rs) throws SQLException {
        int catId = rs.getInt("category_id");
        Integer categoryId = rs.wasNull() ? null : Integer.valueOf(catId);   // wrapper class
        return new Note(
                rs.getInt("note_id"),
                rs.getString("title"),
                rs.getString("content"),
                categoryId,
                rs.getString("category_name"),
                rs.getTimestamp("created_at").toLocalDateTime(),
                rs.getTimestamp("updated_at").toLocalDateTime(),
                rs.getInt("view_count"));
    }

    /** Loads tag names for the given notes with one query and fills each note's tag list. */
    private void attachTags(Connection con, List<Note> notes) throws SQLException {
        Map<Integer, Note> byId = new HashMap<>();
        for (Note n : notes) {
            byId.put(n.getId(), n);
        }
        String sql = "SELECT nt.note_id, t.tag_name FROM note_tags nt "
                   + "JOIN tags t ON nt.tag_id = t.tag_id ORDER BY t.tag_name";
        try (PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Note n = byId.get(rs.getInt("note_id"));
                if (n != null) {
                    n.getTags().add(rs.getString("tag_name"));
                }
            }
        }
    }

    private void setNullableInt(PreparedStatement ps, int index, Integer value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.INTEGER);
        } else {
            ps.setInt(index, value);
        }
    }
}
