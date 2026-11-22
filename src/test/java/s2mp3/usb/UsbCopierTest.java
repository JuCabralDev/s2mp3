package s2mp3.usb;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class UsbCopierTest {

    @TempDir
    Path library;
    @TempDir
    Path usb;

    final List<String> log = new ArrayList<>();
    final UsbCopier copier = new UsbCopier(path -> Long.MAX_VALUE);

    @Test
    void copiesInOrderAndReportsEachFile() throws IOException {
        mp3(library, "Rock", "02 - B.mp3", "dois");
        mp3(library, "Rock", "01 - A.mp3", "um");

        int copied = copier.copy(usb, UsbPlanner.plan(library, usb), log::add);

        assertEquals(2, copied);
        assertEquals("um", Files.readString(usb.resolve("Rock/01 - A.mp3")));
        assertEquals("dois", Files.readString(usb.resolve("Rock/02 - B.mp3")));
        assertEquals(List.of("Copiado: Rock/01 - A.mp3", "Copiado: Rock/02 - B.mp3"),
                log.stream().filter(l -> l.startsWith("Copiado")).toList());
    }

    @Test
    void rewritesFromTheGap() throws IOException {
        mp3(library, "Rock", "01 - A.mp3", "um");
        mp3(library, "Rock", "02 - B.mp3", "dois");
        mp3(usb, "Rock", "02 - B.mp3", "dois");

        copier.copy(usb, UsbPlanner.plan(library, usb), log::add);

        assertEquals(List.of("Copiado: Rock/01 - A.mp3", "Copiado: Rock/02 - B.mp3"),
                log.stream().filter(l -> l.startsWith("Copiado")).toList());
        assertEquals("dois", Files.readString(usb.resolve("Rock/02 - B.mp3")));
    }

    @Test
    void nothingToCopySaysSo() {
        int copied = copier.copy(usb, UsbPlanner.plan(library, usb), log::add);

        assertEquals(0, copied);
        assertTrue(log.stream().anyMatch(l -> l.contains("já está em dia")), log::toString);
    }

    @Test
    void refusesToStartWithoutEnoughSpace() throws IOException {
        mp3(library, "Rock", "01 - A.mp3", "um pouco de audio");
        UsbCopier tight = new UsbCopier(path -> 5);

        UsbException e = assertThrows(UsbException.class,
                () -> tight.copy(usb, UsbPlanner.plan(library, usb), log::add));

        assertTrue(e.getMessage().contains("espaço"), e.getMessage());
        assertTrue(Files.notExists(usb.resolve("Rock")));
    }

    @Test
    void spaceFreedByRewritingCounts() throws IOException {
        mp3(library, "Rock", "01 - A.mp3", "1234567890");
        mp3(library, "Rock", "02 - B.mp3", "1234567890");
        mp3(usb, "Rock", "02 - B.mp3", "1234567890");
        UsbCopier exact = new UsbCopier(path -> 10); // 20 a copiar, 10 liberados ao apagar o 02

        assertEquals(2, exact.copy(usb, UsbPlanner.plan(library, usb), log::add));
    }

    @Test
    void missingUsbIsAClearError() {
        Path unplugged = usb.resolve("nao-montado");

        UsbException e = assertThrows(UsbException.class,
                () -> copier.copy(unplugged, UsbPlanner.plan(library, unplugged), log::add));

        assertTrue(e.getMessage().contains("Pendrive não encontrado"), e.getMessage());
    }

    @Test
    void endsRemindingToEject() throws IOException {
        mp3(library, "Rock", "01 - A.mp3", "um");

        copier.copy(usb, UsbPlanner.plan(library, usb), log::add);

        assertTrue(log.getLast().contains("ejet"), log::toString);
    }

    private static void mp3(Path root, String folder, String name, String content) throws IOException {
        Files.createDirectories(root.resolve(folder));
        Files.writeString(root.resolve(folder).resolve(name), content);
    }
}
