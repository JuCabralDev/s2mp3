package s2mp3.library;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import s2mp3.download.Downloader;
import s2mp3.download.Track;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class TrackImporterTest {

    @TempDir
    Path library;

    static final Track AGUAS = new Track("15ou", "Águas De Março",
            List.of("Elis Regina", "Antônio Carlos Jobim"), Duration.ofSeconds(214), "https://open.spotify.com/track/15ou");

    @Test
    void downloadsTheTrackAndMovesItToTheFinalName() throws IOException {
        FakeDownloader downloader = new FakeDownloader(List.of(AGUAS));
        Path target = library.resolve("Avulsas");

        Path file = new TrackImporter(downloader, msg -> {}).importTrack(AGUAS.url(), target, 1, 1);

        assertEquals(target.resolve("01 - Elis Regina, Antonio Carlos Jobim - Aguas De Marco.mp3"), file);
        assertEquals("audio de 15ou", Files.readString(file));
        assertEquals(List.of(AGUAS), downloader.downloaded);
    }

    @Test
    void leavesNoTemporaryFilesBehind() throws IOException {
        Path target = library.resolve("Avulsas");

        new TrackImporter(new FakeDownloader(List.of(AGUAS)), msg -> {}).importTrack(AGUAS.url(), target, 1, 1);

        try (Stream<Path> files = Files.list(target)) {
            assertEquals(1, files.count());
        }
    }

    @Test
    void skipsDownloadWhenTheFileAlreadyExists() throws IOException {
        Path target = library.resolve("Avulsas");
        Files.createDirectories(target);
        Path existing = target.resolve("01 - Elis Regina, Antonio Carlos Jobim - Aguas De Marco.mp3");
        Files.writeString(existing, "antigo");
        FakeDownloader downloader = new FakeDownloader(List.of(AGUAS));
        List<String> log = new ArrayList<>();

        Path file = new TrackImporter(downloader, log::add).importTrack(AGUAS.url(), target, 1, 1);

        assertEquals(existing, file);
        assertEquals("antigo", Files.readString(file));
        assertEquals(List.of(), downloader.downloaded);
        assertTrue(log.stream().anyMatch(l -> l.contains("já existe")), log.toString());
    }

    @Test
    void rejectsUrlsThatAreNotASingleTrack() {
        Track other = new Track("x", "Outra", List.of("B"), Duration.ofSeconds(1), "u");
        TrackImporter importer = new TrackImporter(new FakeDownloader(List.of(AGUAS, other)), msg -> {});

        assertThrows(IllegalArgumentException.class,
                () -> importer.importTrack("https://open.spotify.com/album/y", library, 1, 1));
    }

    @Test
    void cleansUpTemporaryFolderWhenTheDownloadFails() throws IOException {
        Downloader failing = new FakeDownloader(List.of(AGUAS)) {
            @Override
            public Path download(Track track, Path workDir) {
                super.download(track, workDir);
                throw new IllegalStateException("youtube caiu");
            }
        };

        assertThrows(IllegalStateException.class,
                () -> new TrackImporter(failing, msg -> {}).importTrack(AGUAS.url(), library, 1, 1));

        try (Stream<Path> files = Files.list(library)) {
            assertEquals(List.of(), files.toList());
        }
    }

    /** Finge o spotdl: "baixa" um arquivo de texto com o nome do id da faixa. */
    static class FakeDownloader implements Downloader {
        final List<Track> tracks;
        final List<Track> downloaded = new ArrayList<>();

        FakeDownloader(List<Track> tracks) {
            this.tracks = tracks;
        }

        @Override
        public List<Track> fetchTracks(String spotifyUrl) {
            return tracks;
        }

        @Override
        public Path download(Track track, Path workDir) {
            downloaded.add(track);
            try {
                return Files.writeString(workDir.resolve(track.id() + ".mp3"), "audio de " + track.id());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }
}
