package service;

import database.DatabaseConnection;
import model.Note;
import model.NoteVersion;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedList;
import java.util.List;

/** Edit history: stores the OLD title/content of a note every time it is updated. */
public class HistoryService {

    /** Used inside NoteService's transaction so note update + version save succeed or fail together. */
    public void saveVersion(Connection con, Note previous) throws SQLException {
        String sql = "INSERT INTO note_versions (note_id, previous_title, previous_content) VALUES (?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, previous.getId());
            ps.setString(2, previous.getTitle());
            ps.setString(3, previous.getContent());
            ps.executeUpdate();
        }
    }

    /** Stand-alone version (opens its own connection). */
    public void saveVersion(Note previous) throws SQLException {
        try (Connection con = DatabaseConnection.getConnection()) {
            saveVersion(con, previous);
        }
    }

    /** All previous versions of a note, newest first. */
    public List<NoteVersion> getEditHistory(int noteId) throws SQLException {
        String sql = "SELECT version_id, note_id, previous_title, previous_content, edited_at "
                   + "FROM note_versions WHERE note_id = ? ORDER BY edited_at DESC, version_id DESC";
        List<NoteVersion> versions = new LinkedList<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, noteId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    versions.add(new NoteVersion(
                            rs.getInt("version_id"),
                            rs.getInt("note_id"),
                            rs.getString("previous_title"),
                            rs.getString("previous_content"),
                            rs.getTimestamp("edited_at").toLocalDateTime()));
                }
            }
        }
        return versions;
    }
}
