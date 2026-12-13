package util;

/** Small helpers for a tidy, consistent console look. */
public final class ConsoleUI {

    public static final int WIDTH = 78;

    private ConsoleUI() { }

    public static String line(char c) {
        return String.valueOf(c).repeat(WIDTH);
    }

    public static void banner(String title) {
        System.out.println();
        System.out.println(line('='));
        System.out.println(center(title));
        System.out.println(line('='));
    }

    public static void section(String title) {
        System.out.println();
        System.out.println(line('-'));
        System.out.println(" " + title.toUpperCase());
        System.out.println(line('-'));
    }

    public static void success(String msg) { System.out.println("\n[SUCCESS] " + msg); }
    public static void error(String msg)   { System.out.println("[ERROR] " + msg); }
    public static void info(String msg)    { System.out.println("[INFO] " + msg); }

    public static String center(String text) {
        int pad = Math.max(0, (WIDTH - text.length()) / 2);
        return " ".repeat(pad) + text;
    }

    public static String truncate(String text, int max) {
        if (text == null) return "";
        String oneLine = text.replace('\n', ' ');
        return oneLine.length() <= max ? oneLine : oneLine.substring(0, max - 3) + "...";
    }

    public static void printWelcome() {
        System.out.println(line('='));
        System.out.println(center("WELCOME TO"));
        System.out.println();
        System.out.println(center("N O T E N E S T"));
        System.out.println(center("Personal Knowledge Base & Smart Notes"));
        System.out.println();
        System.out.println(center("Java 17 | JDBC | MySQL"));
        System.out.println(line('='));
    }
}
