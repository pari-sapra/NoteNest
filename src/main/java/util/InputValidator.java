package util;

import exception.InvalidNoteException;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Scanner;
import java.util.Set;
import java.util.regex.Pattern;

/** All console input reading and validation lives here. */
public final class InputValidator {

    public static final int MAX_TITLE = 150;
    public static final int MAX_CONTENT = 20000;
    public static final int MAX_CATEGORY = 50;
    public static final int MAX_TAG = 30;

    private static final Pattern TAG_PATTERN = Pattern.compile("^[a-z0-9][a-z0-9 +#._-]*$");

    private InputValidator() { }

    // ---------- reading ----------

    public static String readLine(Scanner in, String prompt) {
        System.out.print(prompt);
        return in.nextLine();
    }

    /** Keeps asking until a non-empty value up to maxLen characters is entered. */
    public static String readRequired(Scanner in, String prompt, int maxLen) {
        while (true) {
            String value = readLine(in, prompt).trim();
            if (value.isEmpty()) {
                ConsoleUI.error("This field cannot be empty.");
            } else if (value.length() > maxLen) {
                ConsoleUI.error("Maximum " + maxLen + " characters allowed (you entered " + value.length() + ").");
            } else {
                return value;
            }
        }
    }

    /** Keeps asking until a whole number between min and max (inclusive) is entered. */
    public static int readInt(Scanner in, String prompt, int min, int max) {
        while (true) {
            String raw = readLine(in, prompt).trim();
            try {
                int value = Integer.parseInt(raw);
                if (value >= min && value <= max) {
                    return value;
                }
                ConsoleUI.error("Please enter a number between " + min + " and " + max + ".");
            } catch (NumberFormatException e) {
                ConsoleUI.error("'" + raw + "' is not a valid number.");
            }
        }
    }

    /** Reads several lines until the user types END on its own line. */
    public static String readMultiline(Scanner in, String prompt) {
        System.out.println(prompt + " (type END on a new line to finish)");
        StringBuilder sb = new StringBuilder();
        while (true) {
            String line = in.nextLine();
            if (line.trim().equalsIgnoreCase("END")) {
                break;
            }
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(line);
        }
        return sb.toString().trim();
    }

    public static boolean confirm(Scanner in, String prompt) {
        while (true) {
            String answer = readLine(in, prompt + " (y/n): ").trim().toLowerCase();
            if (answer.equals("y") || answer.equals("yes")) return true;
            if (answer.equals("n") || answer.equals("no")) return false;
            ConsoleUI.error("Please answer y or n.");
        }
    }

    // ---------- validating ----------

    /** Throws the unchecked InvalidNoteException if title/content are not acceptable. */
    public static void validateNote(String title, String content) {
        if (title == null || title.trim().isEmpty()) {
            throw new InvalidNoteException("Title cannot be empty.");
        }
        if (title.trim().length() > MAX_TITLE) {
            throw new InvalidNoteException("Title is too long (maximum " + MAX_TITLE + " characters).");
        }
        if (content == null || content.trim().isEmpty()) {
            throw new InvalidNoteException("Content cannot be empty.");
        }
        if (content.length() > MAX_CONTENT) {
            throw new InvalidNoteException("Content is too long (maximum " + MAX_CONTENT + " characters).");
        }
    }

    /** Validates a category name and returns it trimmed. */
    public static String validateCategoryName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new InvalidNoteException("Category name cannot be empty.");
        }
        String clean = name.trim();
        if (clean.length() > MAX_CATEGORY) {
            throw new InvalidNoteException("Category name is too long (maximum " + MAX_CATEGORY + " characters).");
        }
        return clean;
    }

    /** Validates one tag name and returns it normalised (trimmed, lower case). */
    public static String normalizeTag(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new InvalidNoteException("Tag name cannot be empty.");
        }
        String clean = name.trim().toLowerCase().replaceAll("\\s+", " ");
        if (clean.length() > MAX_TAG) {
            throw new InvalidNoteException("Tag '" + clean + "' is too long (maximum " + MAX_TAG + " characters).");
        }
        if (!TAG_PATTERN.matcher(clean).matches()) {
            throw new InvalidNoteException("Tag '" + clean + "' has invalid characters. "
                    + "Use letters, digits, space and + # . _ - only.");
        }
        return clean;
    }

    /** "Java, OOP, java" -> ["java", "oop"] (duplicates removed, order kept). */
    public static List<String> parseTags(String raw) {
        Set<String> unique = new LinkedHashSet<>();
        if (raw != null && !raw.trim().isEmpty()) {
            for (String part : raw.split(",")) {
                if (!part.trim().isEmpty()) {
                    unique.add(normalizeTag(part));
                }
            }
        }
        return new ArrayList<>(unique);
    }
}
