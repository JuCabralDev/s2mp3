package s2mp3.ui;

import org.junit.jupiter.api.Test;

import java.awt.Color;

import static org.junit.jupiter.api.Assertions.*;

class ThemeTest {

    /** Trecho real de um colors.toml do Omarchy. */
    static final String OMARCHY = """
            mode = "dark"

            accent = "#f38d70"
            selection = "#403e41"
            muted = "#72696a"

            background = "#2c2525"
            dark_background = "#211b1b"

            foreground = "#e6d9db"

            red = "#fd6883"
            yellow = "#f9cc6c"
            green = "#adda78"
            """;

    @Test
    void readsTheColorsOfTheOmarchyTheme() {
        Theme theme = Theme.parse(OMARCHY);

        assertEquals(new Color(0x2c2525), theme.background());
        assertEquals(new Color(0x211b1b), theme.darkBackground());
        assertEquals(new Color(0xe6d9db), theme.foreground());
        assertEquals(new Color(0x72696a), theme.muted());
        assertEquals(new Color(0xf38d70), theme.accent());
        assertEquals(new Color(0x403e41), theme.selection());
        assertEquals(new Color(0xadda78), theme.success());
        assertEquals(new Color(0xf9cc6c), theme.warning());
        assertEquals(new Color(0xfd6883), theme.error());
    }

    @Test
    void missingKeysFallBackToTheDefaultTheme() {
        Theme theme = Theme.parse("accent = \"#123456\"");

        assertEquals(new Color(0x123456), theme.accent());
        assertEquals(Theme.DEFAULT.background(), theme.background());
        assertEquals(Theme.DEFAULT.error(), theme.error());
    }

    @Test
    void ignoresCommentsSpacesAndInvalidColors() {
        Theme theme = Theme.parse("""
                # comentário
                  background   =   "#000000"   # fim de linha
                foreground = "azul"
                [secao]
                """);

        assertEquals(new Color(0x000000), theme.background());
        assertEquals(Theme.DEFAULT.foreground(), theme.foreground());
    }

    @Test
    void emptyFileIsTheDefaultTheme() {
        assertEquals(Theme.DEFAULT, Theme.parse(""));
    }
}
