package s2mp3.download;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import s2mp3.config.AppConfig;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/** Usa um "spotdl" falso (script shell) que anota os argumentos de cada chamada. */
class SpotdlDownloaderTest {

    static final String ALBUM = "https://open.spotify.com/album/3SE9n6EaVOJ81KA1KPLUWS";

    static final String SAVE_FILE = """
            [
             {"song_id": "a", "name": "Um", "artists": ["Banda"], "duration": 200, "track_number": 1,
              "url": "https://open.spotify.com/track/a", "album_name": "Album", "cover_url": "https://i/a.jpg"},
             {"song_id": "b", "name": "Dois", "artists": ["Banda"], "duration": 180, "track_number": 2,
              "url": "https://open.spotify.com/track/b", "album_name": "Album", "cover_url": "https://i/b.jpg"}
            ]""";

    /**
     * save: copia o meta.json para o --save-file.
     * download: guarda uma cópia de cada .spotdl recebido e "baixa" um MP3 por faixa dele.
     */
    static final String FAKE_SPOTDL = """
            #!/bin/sh
            dir=$(dirname "$0")
            echo "$@" >> "$dir/calls.txt"
            if [ "$1" = save ]; then cp "$dir/meta.json" "$4"; exit 0; fi
            shift
            for q in "$@"; do
              case "$q" in
                *"|"*)
                  id=${q##*/track/}
                  [ "$id" != falha ] && echo audio > "$id.mp3" ;;
                *.spotdl)
                  cp "$q" "$dir/batch.json"
                  for id in $(grep -o '"song_id":"[^"]*"' "$q" | cut -d'"' -f4); do echo audio > "$id.mp3"; done ;;
              esac
            done
            """;

    @TempDir
    Path tools;
    @TempDir
    Path workDir;

    SpotdlDownloader downloader;

    @BeforeEach
    void setUp() throws IOException {
        Path fake = tools.resolve("spotdl");
        Files.writeString(fake, FAKE_SPOTDL);
        Files.setPosixFilePermissions(fake, PosixFilePermissions.fromString("rwx------"));
        Files.writeString(tools.resolve("meta.json"), SAVE_FILE);

        AppConfig config = new AppConfig("ID", "SECRET", Path.of("/lib"), Optional.empty());
        downloader = new SpotdlDownloader(fake.toString(), config, new ArrayList<String>()::add);
    }

    @Test
    void downloadUsesWhatSaveAlreadyFetchedInsteadOfAskingSpotifyAgain() throws IOException {
        TrackList list = downloader.fetch(ALBUM);

        var files = downloader.downloadAll(list.tracks(), workDir);

        assertEquals(List.of("a", "b"), List.copyOf(files.keySet()));
        String downloadCall = Files.readAllLines(tools.resolve("calls.txt")).get(1);
        assertTrue(downloadCall.startsWith("download "), downloadCall);
        assertFalse(downloadCall.contains("open.spotify.com/track"), "não devia passar links: " + downloadCall);
        String batch = Files.readString(tools.resolve("batch.json"));
        assertTrue(batch.contains("\"cover_url\":\"https://i/b.jpg\""), "JSON original intacto: " + batch);
    }

    @Test
    void downloadFromAChosenVideoKeepsTheSpotifyMetadata() throws IOException {
        Optional<Path> file = downloader.downloadFromVideo("a", "https://www.youtube.com/watch?v=3dVe9WiZa2c", workDir);

        assertEquals(Optional.of(workDir.resolve("a.mp3")), file);
        String call = Files.readAllLines(tools.resolve("calls.txt")).getFirst();
        assertTrue(call.startsWith("download https://www.youtube.com/watch?v=3dVe9WiZa2c|https://open.spotify.com/track/a "),
                call);
        assertTrue(call.contains("--bitrate 320k"), "mesmas opções do download normal: " + call);
    }

    @Test
    void videoThatCouldNotBeDownloadedIsEmpty() {
        assertEquals(Optional.empty(),
                downloader.downloadFromVideo("falha", "https://www.youtube.com/watch?v=3dVe9WiZa2c", workDir));
    }

    @Test
    void batchFileDoesNotStayBehind() throws IOException {
        TrackList list = downloader.fetch(ALBUM);

        downloader.downloadAll(list.tracks(), workDir);

        try (var files = Files.list(workDir)) {
            assertEquals(List.of(), files.filter(p -> p.toString().endsWith(".spotdl")).toList());
        }
        String batchPath = Files.readAllLines(tools.resolve("calls.txt")).get(1).split(" ")[1];
        assertTrue(Files.notExists(Path.of(batchPath)), "arquivo do lote devia ser apagado: " + batchPath);
    }
}
