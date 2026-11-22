package s2mp3.library;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class ManifestStoreTest {

    @TempDir
    Path folder;

    @Test
    void loadReturnsEmptyWhenThereIsNoManifest() {
        assertEquals(Optional.empty(), ManifestStore.load(folder));
    }

    @Test
    void saveThenLoadRoundTripsIncludingAccents() {
        Manifest manifest = new Manifest("https://open.spotify.com/album/x", "Elis & Tom", 2, List.of(
                new Manifest.Entry("15ou", 1, "01 - Elis Regina - Aguas De Marco.mp3", "Águas De Março",
                        List.of("Elis Regina", "Antônio Carlos Jobim"), "https://music.youtube.com/watch?v=abc",
                        List.of("título do vídeo tem \"ao vivo\": Águas De Março (Ao Vivo)"))));

        ManifestStore.save(folder, manifest);

        assertEquals(Optional.of(manifest), ManifestStore.load(folder));
    }

    @Test
    void loadsManifestsWrittenBeforeVideoAndSuspicionsExisted() throws IOException {
        Files.writeString(folder.resolve(ManifestStore.FILE_NAME), """
                {"source": "s", "name": "n", "digits": 2, "tracks": [
                  {"id": "a", "number": 1, "file": "01 - A - Um.mp3", "title": "Um", "artists": ["A"]}
                ]}""");

        Manifest.Entry entry = ManifestStore.load(folder).orElseThrow().tracks().getFirst();

        assertNull(entry.video());
        assertEquals(List.of(), entry.suspicions());
    }

    @Test
    void saveLeavesOnlyTheManifestFile() throws IOException {
        ManifestStore.save(folder, new Manifest("s", "n", 2, List.of()));
        ManifestStore.save(folder, new Manifest("s", "n", 2, List.of()));

        try (Stream<Path> files = Files.list(folder)) {
            assertEquals(List.of(folder.resolve(ManifestStore.FILE_NAME)), files.toList());
        }
    }

    @Test
    void manifestFileIsHiddenSoItIsEasyToSkip() {
        assertTrue(ManifestStore.FILE_NAME.startsWith("."));
    }
}
