package s2mp3.download;

import org.junit.jupiter.api.Test;
import s2mp3.config.AppConfig;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class SpotdlCommandTest {

    private final SpotdlCommand command =
            new SpotdlCommand("spotdl", new AppConfig("ID", "SECRET", Path.of("/lib"), Optional.empty()));

    @Test
    void saveWritesMetadataToTheGivenFile() {
        List<String> args = command.save("https://open.spotify.com/playlist/x", Path.of("/tmp/meta.spotdl"));

        assertEquals(List.of("spotdl", "save", "https://open.spotify.com/playlist/x",
                "--save-file", "/tmp/meta.spotdl"), args.subList(0, 5));
        assertCredentials(args);
    }

    @Test
    void downloadAcceptsSeveralTracksInOneCall() {
        List<String> args = command.download(List.of("https://open.spotify.com/track/a", "https://open.spotify.com/track/b"));

        assertEquals(List.of("spotdl", "download", "https://open.spotify.com/track/a", "https://open.spotify.com/track/b"),
                args.subList(0, 4));
    }

    @Test
    void downloadProduces320kMp3NamedAfterTheTrackId() {
        List<String> args = command.download(List.of("https://open.spotify.com/track/abc"));

        assertOption(args, "--output", "{track-id}.{output-ext}");
        assertOption(args, "--format", "mp3");
        assertOption(args, "--bitrate", "320k");
        assertOption(args, "--id3-separator", ", ");
        assertTrue(args.contains("--print-errors"));
        assertCredentials(args);
    }

    @Test
    void neverSearchesForLyrics() {
        // Buscar letras no Genius/Musixmatch toma 429/403 e deixa cada chamada ~45s mais lenta.
        assertNoLyricsProviders(command.save("https://open.spotify.com/album/x", Path.of("/tmp/meta.spotdl")));
        assertNoLyricsProviders(command.download(List.of("https://open.spotify.com/track/abc")));
    }

    private static void assertCredentials(List<String> args) {
        assertOption(args, "--client-id", "ID");
        assertOption(args, "--client-secret", "SECRET");
        assertTrue(args.contains("--simple-tui"), "sem barra de progresso animada no log");
    }

    /** {@code --lyrics} sem nenhum provedor depois = lista vazia = não busca letra. */
    private static void assertNoLyricsProviders(List<String> args) {
        int i = args.indexOf("--lyrics");
        assertTrue(i >= 0, "faltando --lyrics em " + args);
        assertTrue(i == args.size() - 1 || args.get(i + 1).startsWith("--"),
                "--lyrics não pode ser seguido de provedor: " + args);
    }

    private static void assertOption(List<String> args, String option, String value) {
        int i = args.indexOf(option);
        assertTrue(i >= 0, "faltando " + option + " em " + args);
        assertEquals(value, args.get(i + 1), option);
    }
}
