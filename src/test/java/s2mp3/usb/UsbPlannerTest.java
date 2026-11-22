package s2mp3.usb;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class UsbPlannerTest {

    @TempDir
    Path library;
    @TempDir
    Path usb;

    @Test
    void emptyUsbGetsEveryFolderInOrder() throws IOException {
        mp3(library, "Rock", "02 - B - Dois.mp3");
        mp3(library, "Rock", "01 - A - Um.mp3");
        mp3(library, "Avulsas", "01 - C - Tres.mp3");

        UsbPlan plan = UsbPlanner.plan(library, usb);

        assertEquals(List.of("Avulsas", "Rock"), plan.folders().stream().map(UsbPlan.Folder::name).toList());
        assertEquals(List.of("01 - A - Um.mp3", "02 - B - Dois.mp3"), copied(plan.folders().get(1)));
        assertEquals(usb.resolve("Rock/01 - A - Um.mp3"), plan.folders().get(1).copies().getFirst().target());
    }

    @Test
    void onlyMp3sAreCopied() throws IOException {
        mp3(library, "Rock", "01 - A - Um.mp3");
        Files.writeString(library.resolve("Rock/.s2mp3.json"), "{}");
        Files.writeString(library.resolve("Rock/suspeitas.txt"), "x");

        assertEquals(List.of("01 - A - Um.mp3"), copied(UsbPlanner.plan(library, usb).folders().getFirst()));
    }

    @Test
    void skipsHiddenAndTemporaryFolders() throws IOException {
        mp3(library, ".s2mp3-123", "a.mp3");
        mp3(library, ".Trash", "b.mp3");

        assertEquals(List.of(), UsbPlanner.plan(library, usb).folders());
    }

    @Test
    void newTracksAtTheEndAreCopiedWithoutTouchingTheOthers() throws IOException {
        mp3(library, "Rock", "01 - A - Um.mp3");
        mp3(library, "Rock", "02 - B - Dois.mp3");
        mp3(library, "Rock", "03 - C - Tres.mp3");
        mp3(usb, "Rock", "01 - A - Um.mp3");
        mp3(usb, "Rock", "02 - B - Dois.mp3");

        UsbPlan.Folder rock = UsbPlanner.plan(library, usb).folders().getFirst();

        assertEquals(List.of("03 - C - Tres.mp3"), copied(rock));
        assertEquals(List.of(), rock.deletes());
    }

    @Test
    void folderAlreadyUpToDateIsLeftOut() throws IOException {
        mp3(library, "Rock", "01 - A - Um.mp3");
        mp3(usb, "Rock", "01 - A - Um.mp3");

        assertEquals(List.of(), UsbPlanner.plan(library, usb).folders());
    }

    @Test
    void trackThatFillsAGapRewritesEverythingAfterItSoTheWriteOrderStaysRight() throws IOException {
        for (String f : List.of("04 - D.mp3", "05 - E.mp3", "06 - F.mp3", "07 - G.mp3")) {
            mp3(library, "Rock", f);
        }
        mp3(usb, "Rock", "04 - D.mp3");
        mp3(usb, "Rock", "06 - F.mp3");
        mp3(usb, "Rock", "07 - G.mp3");

        UsbPlan.Folder rock = UsbPlanner.plan(library, usb).folders().getFirst();

        assertEquals(List.of(usb.resolve("Rock/06 - F.mp3"), usb.resolve("Rock/07 - G.mp3")), rock.deletes());
        assertEquals(List.of("05 - E.mp3", "06 - F.mp3", "07 - G.mp3"), copied(rock));
    }

    @Test
    void halfCopiedFileIsCopiedAgain() throws IOException {
        mp3(library, "Rock", "01 - A - Um.mp3");
        Files.createDirectories(usb.resolve("Rock"));
        Files.writeString(usb.resolve("Rock/01 - A - Um.mp3"), "aud"); // pendrive arrancado no meio

        UsbPlan.Folder rock = UsbPlanner.plan(library, usb).folders().getFirst();

        assertEquals(List.of(usb.resolve("Rock/01 - A - Um.mp3")), rock.deletes());
        assertEquals(List.of("01 - A - Um.mp3"), copied(rock));
    }

    @Test
    void neverDeletesWhatIsOnlyOnTheUsb() throws IOException {
        mp3(library, "Rock", "01 - A - Um.mp3");
        mp3(usb, "Rock", "05 - Minha - Extra.mp3");

        UsbPlan.Folder rock = UsbPlanner.plan(library, usb).folders().getFirst();

        assertEquals(List.of(), rock.deletes());
        assertEquals(List.of("01 - A - Um.mp3"), copied(rock));
    }

    @Test
    void totalBytesToCopy() throws IOException {
        mp3(library, "Rock", "01 - A - Um.mp3");
        mp3(library, "Pop", "01 - B - Dois.mp3");

        long expected = Files.size(library.resolve("Rock/01 - A - Um.mp3")) + Files.size(library.resolve("Pop/01 - B - Dois.mp3"));
        assertEquals(expected, UsbPlanner.plan(library, usb).bytes());
    }

    @Test
    void closesTheFoldersItReadsSoThePendriveCanBeEjected() throws IOException {
        mp3(library, "Rock", "01 - A - Um.mp3");
        mp3(usb, "Rock", "01 - A - Um.mp3");
        long before = openFiles();

        for (int i = 0; i < 20; i++) {
            UsbPlanner.plan(library, usb);
        }

        assertEquals(before, openFiles(), "pastas do pendrive ficaram abertas");
    }

    /** Arquivos abertos por este processo (Linux). */
    private static long openFiles() throws IOException {
        try (var fds = Files.list(Path.of("/proc/self/fd"))) {
            return fds.count();
        }
    }

    private static void mp3(Path root, String folder, String name) throws IOException {
        Files.createDirectories(root.resolve(folder));
        Files.writeString(root.resolve(folder).resolve(name), "audio de " + folder);
    }

    private static List<String> copied(UsbPlan.Folder folder) {
        return folder.copies().stream().map(c -> c.target().getFileName().toString()).toList();
    }
}
