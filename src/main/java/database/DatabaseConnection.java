package database;

import java.io.FileReader;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Creates JDBC connections. Credentials are NEVER hard-coded:
 * they come from environment variables or a local db.properties file (git-ignored).
 */
public final class DatabaseConnection {

    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/notenest_db?createDatabaseIfNotExist=true"
            + "&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";

    private static String url;
    private static String user;
    private static String password;
    private static boolean loaded = false;

    private DatabaseConnection() { }

    private static synchronized void loadConfig() {
        if (loaded) return;
        Properties props = new Properties();
        try (FileReader reader = new FileReader("db.properties")) {
            props.load(reader);
        } catch (IOException e) {
            // No db.properties file: fall back to environment variables / defaults.
        }
        url = firstNonNull(System.getenv("NOTENEST_DB_URL"), props.getProperty("db.url"), DEFAULT_URL);
        user = firstNonNull(System.getenv("NOTENEST_DB_USER"), props.getProperty("db.user"), "root");
        password = firstNonNull(System.getenv("NOTENEST_DB_PASSWORD"), props.getProperty("db.password"), "");
        loaded = true;
    }

    private static String firstNonNull(String a, String b, String fallback) {
        if (a != null && !a.isEmpty()) return a;
        if (b != null && !b.isEmpty()) return b;
        return fallback;
    }

    /** Overrides the connection settings (used by the integration test to point at notenest_test). */
    public static synchronized void configure(String newUrl, String newUser, String newPassword) {
        url = newUrl;
        user = newUser;
        password = newPassword;
        loaded = true;
    }

    /** Callers must close the returned Connection (use try-with-resources). */
    public static Connection getConnection() throws SQLException {
        loadConfig();
        return DriverManager.getConnection(url, user, password);
    }
}
