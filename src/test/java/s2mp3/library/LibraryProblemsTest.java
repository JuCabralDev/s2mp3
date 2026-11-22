package s2mp3.library;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LibraryProblemsTest {

    @TempDir
    Path library;

    @Test
    void listsFailedAndSuspectTracksFolderByFolderInNumberOrder() throws IOException {
        save("Rock", ok("a", 1), suspect("b", 2), failed("c", 3));
        save("Elis", failed("x", 9), suspect("y", 4));

        List<LibraryProblems.Problem> problems = LibraryProblems.find(library);

        assertEquals(List.of("Elis/y", "Elis/x", "Rock/b", "Rock/c"), describe(problems));
        assertTrue(problems.get(1).failed());
        assertFalse(problems.get(2).failed());
        assertEquals(library.resolve("Rock"), problems.get(2).folder());
    }

    @Test
    void suspectYouDeletedByHandIsLeftOut() throws IOException {
        save("Rock", suspect("b", 2));
        Files.delete(library.resolve("Rock").resolve(suspect("b", 2).file()));

        assertEquals(List.of(), LibraryProblems.find(library));
    }

    @Test
    void ignoresFoldersWithoutManifestAndHiddenFolders() throws IOException {
        Files.createDirectories(library.resolve("Sem manifesto"));
        save(".s2mp3-temp", failed("z", 1));

        assertEquals(List.of(), LibraryProblems.find(library));
    }

    @Test
    void libraryThatDoesNotExistYetHasNoProblems() {
        assertEquals(List.of(), LibraryProblems.find(library.resolve("ainda-nao")));
    }

    private void save(String folder, Manifest.Entry... entries) throws IOException {
        Path dir = library.resolve(folder);
        Files.createDirectories(dir);
        for (Manifest.Entry e : entries) {
            if (e.file() != null) {
                Files.writeString(dir.resolve(e.file()), "audio");
            }
        }
        ManifestStore.save(dir, new Manifest("s", folder, 2, List.of(entries)));
    }

    private static Manifest.Entry ok(String id, int n) {
        return new Manifest.Entry(id, n, file(id, n), id, List.of("A"), "https://www.youtube.com/watch?v=" + id, List.of());
    }

    private static Manifest.Entry suspect(String id, int n) {
        return new Manifest.Entry(id, n, file(id, n), id, List.of("A"), "https://www.youtube.com/watch?v=" + id,
                List.of("duração diferente: Spotify 3:20, vídeo 4:00 (+40s)"));
    }

    private static Manifest.Entry failed(String id, int n) {
        return new Manifest.Entry(id, n, null, id, List.of("A"), null, List.of());
    }

    private static String file(String id, int n) {
        return "%02d - A - %s.mp3".formatted(n, id);
    }

    private static List<String> describe(List<LibraryProblems.Problem> problems) {
        return problems.stream().map(p -> p.folder().getFileName() + "/" + p.entry().id()).toList();
    }
}
