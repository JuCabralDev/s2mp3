package s2mp3.library;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FileNamerTest {

    @Test
    void buildsNumberedNameWithAllArtists() {
        assertEquals("01 - Elis Regina, Antonio Carlos Jobim - Aguas De Marco.mp3",
                FileNamer.fileName(1, 14, List.of("Elis Regina", "Antônio Carlos Jobim"), "Águas De Março"));
    }

    @Test
    void padsToAtLeastTwoDigits() {
        assertTrue(FileNamer.fileName(7, 9, List.of("A"), "B").startsWith("07 - "));
    }

    @Test
    void padsToTheDigitsOfTheTotalWhenLarger() {
        assertTrue(FileNamer.fileName(7, 150, List.of("A"), "B").startsWith("007 - "));
    }

    @Test
    void stripsAccentsAndCedilla() {
        assertEquals("Joao Gilberto Coracao", FileNamer.sanitize("João Gilberto Coração"));
    }

    @Test
    void replacesSeparatorsForbiddenInFat32WithDash() {
        assertEquals("AC-DC", FileNamer.sanitize("AC/DC"));
        assertEquals("A-B-C", FileNamer.sanitize("A\\B|C"));
    }

    @Test
    void turnsColonIntoSpacedDash() {
        assertEquals("Song - Remix", FileNamer.sanitize("Song: Remix"));
    }

    @Test
    void removesOtherForbiddenCharacters() {
        assertEquals("Who are you", FileNamer.sanitize("\"Who* are <you>?\""));
    }

    @Test
    void collapsesWhitespaceAndRemovesControlCharacters() {
        assertEquals("A B", FileNamer.sanitize("  A \t\n\u0007  B  "));
    }

    @Test
    void stripsTrailingDotsBecauseFat32DropsThem() {
        assertEquals("Etc", FileNamer.sanitize("Etc..."));
    }

    @Test
    void usesPlaceholderWhenNothingIsLeft() {
        assertEquals("Desconhecido", FileNamer.sanitize("???"));
        assertEquals("01 - Desconhecido - Desconhecido.mp3", FileNamer.fileName(1, 1, List.of(), " "));
    }

    @Test
    void truncatesVeryLongNamesKeepingTheExtension() {
        String name = FileNamer.fileName(1, 1, List.of("A".repeat(300)), "Title");

        assertTrue(name.length() <= FileNamer.MAX_BASE_LENGTH + ".mp3".length(), "tamanho " + name.length());
        assertTrue(name.endsWith(".mp3"));
        assertFalse(name.endsWith(" .mp3"));
    }
}
