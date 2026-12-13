package service;

import database.DatabaseConnection;
import exception.DuplicateEntryException;
import model.Category;
import model.Note;
import util.InputValidator;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class CategoryService {

    private final NoteService noteService;

    public CategoryService(NoteService noteService) {
        this.noteService = noteService;
    }

    /** Creates a category. Throws DuplicateEntryException if the name exists (case-insensitive). */
    public Category addCategory(String name) throws SQLException, DuplicateEntryException {
        String clean = InputValidator.validateCategoryName(name);
        try (Connection con = DatabaseConnection.getConnection()) {
            try (PreparedStatement check = con.prepareStatement(
                    "SELECT 1 FROM categories WHERE LOWER(category_name) = LOWER(?)")) {
                check.setString(1, clean);
                try (ResultSet rs = check.executeQuery()) {
                    if (rs.next()) {
                        throw new DuplicateEntryException("Category", clean);
                    }
                }
            }
            try (PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO categories (category_name) VALUES (?)", Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, clean);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        return new Category(keys.getInt(1), clean);
                    }
                    throw new SQLException("Could not read generated category ID.");
                }
            }
        }
    }

    /** Uses the caller's connection/transaction. Case-insensitive match; creates the category if missing. */
    static int findOrCreateCategoryId(Connection con, String cleanName) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT category_id FROM categories WHERE LOWER(category_name) = LOWER(?)")) {
            ps.setString(1, cleanName);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        }
        try (PreparedStatement ps = con.prepareStatement(
                "INSERT INTO categories (category_name) VALUES (?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, cleanName);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
                throw new SQLException("Could not read generated category ID.");
            }
        }
    }

    public List<Category> getAllCategories() throws SQLException {
        List<Category> list = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "SELECT category_id, category_name FROM categories ORDER BY category_name");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new Category(rs.getInt("category_id"), rs.getString("category_name")));
            }
        }
        return list;
    }

    /** All notes of one category (newest update first). */
    public List<Note> getNotesByCategory(int categoryId) throws SQLException {
        return noteService.getAllNotes().stream()
                .filter(n -> n.getCategoryId() != null && n.getCategoryId() == categoryId)
                .sorted()
                .collect(Collectors.toList());
    }
}
