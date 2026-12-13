package service;

import exception.InvalidNoteException;
import model.Note;
import util.InputValidator;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.io.StreamTokenizer;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Quick-note parser built on java.io.StreamTokenizer (Lecture 25).
 *
 * Input format (one or more notes; CATEGORY and TAGS are optional):
 *   NOTE "Java Collections"
 *   CATEGORY "Programming"
 *   TAGS "java" "collections"
 *   CONTENT "Collections store and manage groups of objects."
 *
 * How the tokenizer sees it:
 *   - keywords (NOTE, CATEGORY, ...) are WORD tokens   -> st.ttype == StreamTokenizer.TT_WORD, text in st.sval
 *   - "quoted text" is a QUOTE token                    -> st.ttype == '"', text (without quotes) in st.sval
 *   - anything else (digits, symbols, unquoted text) is invalid input.
 * Inside quotes, \n gives a new line, \" a quote and \\ a backslash (StreamTokenizer handles the escapes).
 * A quoted string must end on the same line it starts on, so use \n for multi-line content.
 */
public class QuickNoteParser {

    /** Convenience: read everything from a Reader, then parse. */
    public List<Note> parseAll(Reader reader) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(reader)) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        return parseAll(sb.toString());
    }

    /** Parses all notes in the text. Throws InvalidNoteException (with a line number) on bad input. */
    public List<Note> parseAll(String text) {
        if (text == null || text.trim().isEmpty()) {
            throw new InvalidNoteException("Nothing to parse. Start with: NOTE \"Your title\"");
        }
        checkQuotesBalanced(text);

        StreamTokenizer st = new StreamTokenizer(new StringReader(text));
        st.resetSyntax();                       // start from a clean slate
        st.wordChars('a', 'z');                 // keywords are letters only
        st.wordChars('A', 'Z');
        st.whitespaceChars(0, ' ');             // spaces, tabs and line breaks separate tokens
        st.quoteChar('"');                      // "..." is one string token
        st.eolIsSignificant(false);

        List<Note> notes = new ArrayList<>();
        Draft current = null;
        try {
            int token = st.nextToken();
            while (token != StreamTokenizer.TT_EOF) {
                if (token != StreamTokenizer.TT_WORD) {
                    throw error(st.lineno(), "expected a keyword (NOTE, CATEGORY, TAGS, CONTENT) but found "
                            + describe(st));
                }
                String keyword = st.sval.toUpperCase();
                int line = st.lineno();
                switch (keyword) {
                    case "NOTE":
                        if (current != null) {
                            notes.add(current.build());
                        }
                        current = new Draft(line);
                        current.title = readQuoted(st, "NOTE", current.title);
                        break;
                    case "CATEGORY":
                        requireNote(current, keyword, line);
                        current.category = readQuoted(st, "CATEGORY", current.category);
                        break;
                    case "CONTENT":
                        requireNote(current, keyword, line);
                        current.content = readQuoted(st, "CONTENT", current.content);
                        break;
                    case "TAGS":
                        requireNote(current, keyword, line);
                        if (current.tagsSeen) {
                            throw error(line, "TAGS appears twice in the same note.");
                        }
                        current.tagsSeen = true;
                        token = st.nextToken();
                        while (token == '"') {              // one or more quoted tags
                            current.tags.add(st.sval);
                            token = st.nextToken();
                        }
                        if (current.tags.isEmpty()) {
                            throw error(line, "TAGS must be followed by at least one quoted tag, e.g. TAGS \"java\" \"oop\".");
                        }
                        continue;                           // 'token' already holds the next keyword
                    default:
                        throw error(line, "unknown keyword '" + st.sval + "'. Use NOTE, CATEGORY, TAGS or CONTENT.");
                }
                token = st.nextToken();
            }
        } catch (IOException e) {
            throw new InvalidNoteException("Could not read the quick-note text: " + e.getMessage());
        }
        if (current == null) {
            throw new InvalidNoteException("No NOTE found. Every quick note must start with: NOTE \"title\"");
        }
        notes.add(current.build());
        return notes;
    }

    /** Parses exactly one note (the first one); convenient for tests and the demo. */
    public Note parseOne(String text) {
        return parseAll(text).get(0);
    }

    // ---------- helpers ----------

    private static String readQuoted(StreamTokenizer st, String keyword, String alreadySet) throws IOException {
        int line = st.lineno();
        if (alreadySet != null) {
            throw error(line, keyword + " appears twice in the same note.");
        }
        int token = st.nextToken();
        if (token != '"') {
            throw error(st.lineno(), keyword + " must be followed by text in double quotes, but found " + describe(st));
        }
        return st.sval;
    }

    private static void requireNote(Draft current, String keyword, int line) {
        if (current == null) {
            throw error(line, keyword + " found before any NOTE line.");
        }
    }

    private static String describe(StreamTokenizer st) {
        switch (st.ttype) {
            case StreamTokenizer.TT_EOF:  return "end of input";
            case StreamTokenizer.TT_WORD: return "the word '" + st.sval + "'";
            case '"':                     return "a quoted text";
            default:                      return "the character '" + (char) st.ttype + "'";
        }
    }

    /** StreamTokenizer cannot tell a missing closing quote from a normal one, so check each line first. */
    private static void checkQuotesBalanced(String text) {
        String[] lines = text.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            boolean inQuote = false;
            String line = lines[i];
            for (int j = 0; j < line.length(); j++) {
                char ch = line.charAt(j);
                if (inQuote && ch == '\\') {
                    j++;                                    // skip the escaped character
                } else if (ch == '"') {
                    inQuote = !inQuote;
                }
            }
            if (inQuote) {
                throw error(i + 1, "missing closing double quote.");
            }
        }
    }

    private static InvalidNoteException error(int line, String message) {
        return new InvalidNoteException("Quick note, line " + line + ": " + message);
    }

    /** Collects the fields of one note, then validates them and builds the Note object. */
    private static final class Draft {
        final int line;
        String title;
        String category;
        String content;
        boolean tagsSeen;
        final List<String> tags = new ArrayList<>();

        Draft(int line) { this.line = line; }

        Note build() {
            String where = "Note starting at line " + line + ": ";
            if (title == null) {
                throw new InvalidNoteException(where + "NOTE title is missing.");
            }
            if (content == null) {
                throw new InvalidNoteException(where + "CONTENT is missing.");
            }
            try {
                InputValidator.validateNote(title, content);
                String cat = null;
                if (category != null && !category.trim().isEmpty()) {
                    cat = InputValidator.validateCategoryName(category);
                }
                Set<String> clean = new LinkedHashSet<>();
                for (String t : tags) {
                    clean.add(InputValidator.normalizeTag(t));
                }
                return Note.draft(title.trim(), content.trim(), cat, new ArrayList<>(clean));
            } catch (InvalidNoteException e) {
                throw new InvalidNoteException(where + e.getMessage());
            }
        }
    }
}
