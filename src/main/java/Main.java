import database.DatabaseInitializer;
import ui.MenuController;
import util.ConsoleUI;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Scanner;

/** Entry point of NoteNest. */
public class Main {

    public static void main(String[] args) {
        ConsoleUI.printWelcome();
        try (Scanner scanner = new Scanner(System.in)) {
            try {
                boolean seeded = DatabaseInitializer.initialize();
                ConsoleUI.success("Connected to MySQL. Tables are ready."
                        + (seeded ? " Demo data was loaded." : ""));
            } catch (SQLException e) {
                ConsoleUI.error("Could not connect to the database: " + e.getMessage());
                System.out.println("Check that MySQL is running and that db.properties (or the NOTENEST_DB_* "
                        + "environment variables) contain the correct user and password. See README.md.");
                return;
            } catch (IOException e) {
                ConsoleUI.error("Could not read the SQL scripts: " + e.getMessage());
                return;
            }
            new MenuController(scanner).start();
        }
    }
}
