package s2mp3.library;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import s2mp3.download.Downloader;
import s2mp3.download.Track;
import s2mp3.download.TrackList;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class TrackFixerTest {

    static final String VIDEO = "https://youtu.be/3dVe9WiZa2c?si=abc";
    static final String CANONICAL = "https://www.youtube.com/watch?v=3dVe9WiZa2c";

    @TempDir
    Path folder;

    FakeDownloader downloader;
    List<String> log;
    TrackFixer fixer;

    @BeforeEach
    void setUp() {
        downloader = new FakeDownloader();
        log = new ArrayList<>();
        fixer = new TrackFixer(downloader, log::add);
    }

    @Test
    void fixingASuspectReplacesTheFileKeepingNumberAndName() throws IOException {
        save(suspect("b", 2));

        assertTrue(fixer.fix(folder, "b", VIDEO));

        assertEquals("audio de b", Files.readString(folder.resolve("02 - A - b.mp3")));
        Manifest.Entry entry = entry("b");
        assertEquals(CANONICAL, entry.video());
        assertEquals(List.of(), entry.suspicions());
        assertEquals(List.of("b " + CANONICAL), downloader.calls);
        assertTrue(Files.notExists(folder.resolve(SuspectsReport.FILE_NAME)));
        assertTrue(log.contains("Corrigida: 02 - A - b.mp3"), log::toString);
    }

    @Test
    void fixingAFailedTrackCreatesItsFileWithTheReservedNumber() throws IOException {
        save(failed("c", 3));

        assertTrue(fixer.fix(folder, "c", VIDEO));

        assertEquals("audio de c", Files.readString(folder.resolve("03 - A - Titulo c.mp3")));
        assertEquals("03 - A - Titulo c.mp3", entry("c").file());
        assertFalse(entry("c").pending());
    }

    @Test
    void videoThatCouldNotBeDownloadedChangesNothing() throws IOException {
        save(suspect("b", 2));
        downloader.failing = true;

        assertFalse(fixer.fix(folder, "b", VIDEO));

        assertEquals("audio antigo", Files.readString(folder.resolve("02 - A - b.mp3")));
        assertEquals(suspect("b", 2), entry("b"));
        assertTrue(log.stream().anyMatch(l -> l.contains("Não consegui baixar")), log::toString);
    }

    @Test
    void invalidLinkIsRejectedBeforeDownloading() throws IOException {
        save(suspect("b", 2));

        assertThrows(IllegalArgumentException.class, () -> fixer.fix(folder, "b", "banana"));
        assertEquals(List.of(), downloader.calls);
    }

    @Test
    void unknownTrackIsRejected() throws IOException {
        save(suspect("b", 2));

        assertThrows(IllegalArgumentException.class, () -> fixer.fix(folder, "zzz", VIDEO));
    }

    @Test
    void otherSuspectsStayInTheReport() throws IOException {
        save(suspect("b", 2), suspect("d", 4));

        fixer.fix(folder, "b", VIDEO);

        String report = Files.readString(folder.resolve(SuspectsReport.FILE_NAME));
        assertTrue(report.contains("04 - A - d.mp3"), report);
        assertFalse(report.contains("02 - A - b.mp3"), report);
    }

    @Test
    void leavesNoTemporaryFolderBehind() throws IOException {
        save(suspect("b", 2));

        fixer.fix(folder, "b", VIDEO);

        try (Stream<Path> files = Files.list(folder)) {
            assertEquals(List.of(), files.filter(p -> p.getFileName().toString().startsWith(".s2mp3-")).toList());
        }
    }

    @Test
    void acceptingASuspectClearsItWithoutDownloading() throws IOException {
        save(suspect("b", 2));

        fixer.accept(folder, "b");

        assertEquals(List.of(), entry("b").suspicions());
        assertEquals("audio antigo", Files.readString(folder.resolve("02 - A - b.mp3")));
        assertEquals(List.of(), downloader.calls);
        assertTrue(Files.notExists(folder.resolve(SuspectsReport.FILE_NAME)));
        assertTrue(log.contains("Marcada como certa: 02 - A - b.mp3"), log::toString);
    }

    private void save(Manifest.Entry... entries) throws IOException {
        Manifest manifest = new Manifest("s", "Rock", 2, List.of(entries));
        for (Manifest.Entry e : entries) {
            if (e.file() != null) {
                Files.writeString(folder.resolve(e.file()), "audio antigo");
            }
        }
        ManifestStore.save(folder, manifest);
        SuspectsReport.write(folder, manifest);
    }

    private Manifest.Entry entry(String id) {
        return ManifestStore.load(folder).orElseThrow().tracks().stream()
                .filter(e -> e.id().equals(id)).findFirst().orElseThrow();
    }

    private static Manifest.Entry suspect(String id, int n) {
        return new Manifest.Entry(id, n, "%02d - A - %s.mp3".formatted(n, id), id, List.of("A"),
                "https://www.youtube.com/watch?v=antigoXXXXX", List.of("título do vídeo tem \"ao vivo\": X (Ao Vivo)"));
    }

    private static Manifest.Entry failed(String id, int n) {
        return new Manifest.Entry(id, n, null, "Titulo " + id, List.of("A"), null, List.of());
    }

    /** Só sabe "baixar" de um vídeo escolhido: grava um arquivo de texto com o id da faixa. */
    static class FakeDownloader implements Downloader {
        final List<String> calls = new ArrayList<>();
        boolean failing;

        @Override
        public Optional<Path> downloadFromVideo(String trackId, String videoUrl, Path workDir) {
            calls.add(trackId + " " + videoUrl);
            if (failing) {
                return Optional.empty();
            }
            try {
                return Optional.of(Files.writeString(workDir.resolve(trackId + ".mp3"), "audio de " + trackId));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        @Override
        public TrackList fetch(String spotifyUrl) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Map<String, Path> downloadAll(List<Track> tracks, Path workDir) {
            throw new UnsupportedOperationException();
        }
    }
}
