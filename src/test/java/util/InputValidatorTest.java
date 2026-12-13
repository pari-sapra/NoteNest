package util;

import exception.InvalidNoteException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InputValidatorTest {

    @Test
    void parseTagsRemovesDuplicatesAndNormalises() {
        assertEquals(List.of("java", "oop"), InputValidator.parseTags(" Java, OOP ,java,, "));
    }

    @Test
    void parseTagsBlankGivesEmptyList() {
        assertTrue(InputValidator.parseTags("   ").isEmpty());
    }

    @Test
    void invalidTagIsRejected() {
        assertThrows(InvalidNoteException.class, () -> InputValidator.parseTags("ok, bad@tag"));
    }

    @Test
    void emptyTitleOrContentIsRejected() {
        assertThrows(InvalidNoteException.class, () -> InputValidator.validateNote("  ", "text"));
        assertThrows(InvalidNoteException.class, () -> InputValidator.validateNote("Title", ""));
    }
}
