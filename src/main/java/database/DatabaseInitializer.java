package database;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/** On start-up: creates missing tables (schema.sql) and loads demo data if the DB is empty. */
public final class DatabaseInitializer {

    private DatabaseInitializer() { }

    /** @return true if demo data was inserted. */
    public static boolean initialize() throws SQLException, IOException {
        try (Connection con = DatabaseConnection.getConnection();
             Statement st = con.createStatement()) {
            runScript(st, "/schema.sql");
            if (isEmpty(st)) {
                runScript(st, "/sample_data.sql");
                return true;
            }
            return false;
        }
    }

    private static boolean isEmpty(Statement st) throws SQLException {
        try (ResultSet rs = st.executeQuery(
                "SELECT (SELECT COUNT(*) FROM notes) + (SELECT COUNT(*) FROM categories) + (SELECT COUNT(*) FROM tags)")) {
            return rs.next() && rs.getInt(1) == 0;
        }
    }

    private static void runScript(Statement st, String resource) throws SQLException, IOException {
        StringBuilder script = new StringBuilder();
        try (InputStream is = DatabaseInitializer.class.getResourceAsStream(resource)) {
            if (is == null) {
                throw new IOException("Resource not found on classpath: " + resource);
            }
            try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (!line.trim().startsWith("--")) {
                        script.append(line).append('\n');
                    }
                }
            }
        }
        for (String sql : script.toString().split(";")) {
            if (!sql.trim().isEmpty()) {
                st.execute(sql.trim());
            }
        }
    }
}
