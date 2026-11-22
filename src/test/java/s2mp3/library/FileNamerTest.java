package s2mp3.library;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FileNamerTest {

    @Test
    void buildsNumberedNameWithAllArtists() {
        assertEquals("01 - Elis Regina, Antonio Carlos Jobim - Aguas De Marco.mp3",
                FileNamer.fileName(1, 2, List.of("Elis Regina", "Antônio Carlos Jobim"), "Águas De Março"));
    }

    @Test
    void padsTheNumberToTheGivenDigits() {
        assertTrue(FileNamer.fileName(7, 3, List.of("A"), "B").startsWith("007 - "));
    }

    @Test
    void digitsForUsesAtLeastTwo() {
        assertEquals(2, FileNamer.digitsFor(0));
        assertEquals(2, FileNamer.digitsFor(9));
        assertEquals(2, FileNamer.digitsFor(99));
        assertEquals(3, FileNamer.digitsFor(100));
    }

    @Test
    void stripsAccentsAndCedilla() {
        assertEquals("Joao Gilberto Coracao", FileNamer.sanitize("João Gilberto Coração"));
    }

    @Test
    void stripsEmojiAndSymbolsBecauseCarRadiosShowGarbage() {
        assertEquals("O RAPPA SO AS MELHORES", FileNamer.sanitize("O RAPPA 🎸🔥 SÓ AS MELHORES "));
        assertEquals("Familia", FileNamer.sanitize("Família 👨‍👩‍👧"));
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
        assertEquals("01 - Desconhecido - Desconhecido.mp3", FileNamer.fileName(1, 2, List.of(), " "));
    }

    @Test
    void usesTheGivenFallbackWhenNothingIsLeft() {
        assertEquals("Playlist abc123", FileNamer.sanitizeOr("🍑", "Playlist abc123"));
        assertEquals("Praia", FileNamer.sanitizeOr("Praia 🌊", "Playlist abc123"));
    }

    @Test
    void truncatesVeryLongNamesKeepingTheExtension() {
        String name = FileNamer.fileName(1, 2, List.of("A".repeat(300)), "Title");

        assertTrue(name.length() <= FileNamer.MAX_BASE_LENGTH + ".mp3".length(), "tamanho " + name.length());
        assertTrue(name.endsWith(".mp3"));
        assertFalse(name.endsWith(" .mp3"));
    }
}
