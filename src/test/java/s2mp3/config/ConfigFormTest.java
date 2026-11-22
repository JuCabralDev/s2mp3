package s2mp3.config;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ConfigFormTest {

    static final Path HOME = Path.of("/home/ju");
    static final String ID = "0123456789abcdef0123456789abcdef";
    static final String SECRET = "fedcba9876543210fedcba9876543210";

    @Test
    void validFormBecomesAConfig() {
        ConfigForm.Result result = ConfigForm.check(ID, SECRET, "/musicas", HOME);

        assertEquals(List.of(), result.errors());
        assertEquals(new AppConfig(ID, SECRET, Path.of("/musicas"), Optional.empty()), result.config());
    }

    @Test
    void stripsSpacesFromPastedValues() {
        ConfigForm.Result result = ConfigForm.check("  " + ID + "\n", " " + SECRET, " /musicas ", HOME);

        assertEquals(ID, result.config().clientId());
        assertEquals(SECRET, result.config().clientSecret());
        assertEquals(Path.of("/musicas"), result.config().libraryDir());
    }

    @Test
    void blankLibraryUsesTheDefaultAndTildeIsExpanded() {
        assertEquals(Path.of("/home/ju/Music/carro"), ConfigForm.check(ID, SECRET, " ", HOME).config().libraryDir());
        assertEquals(Path.of("/home/ju/Musicas"), ConfigForm.check(ID, SECRET, "~/Musicas", HOME).config().libraryDir());
    }

    @Test
    void credentialsAreRequired() {
        ConfigForm.Result result = ConfigForm.check("", " ", "", HOME);

        assertNull(result.config());
        assertEquals(List.of("Preencha o Client ID.", "Preencha o Client Secret."), result.errors());
    }

    @Test
    void credentialsMustLookLikeSpotifyOnes() {
        ConfigForm.Result result = ConfigForm.check("abc", SECRET + "x", "", HOME);

        assertNull(result.config());
        assertEquals(List.of(
                "O Client ID deve ter 32 letras e números (0-9, a-f). Confira se copiou inteiro.",
                "O Client Secret deve ter 32 letras e números (0-9, a-f). Confira se copiou inteiro."),
                result.errors());
    }
}
