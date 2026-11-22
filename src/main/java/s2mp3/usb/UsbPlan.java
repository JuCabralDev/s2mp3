package s2mp3.usb;

import java.nio.file.Path;
import java.util.List;

/** O que fazer no pendrive, pasta por pasta, já na ordem de execução. */
public record UsbPlan(List<Folder> folders) {

    public UsbPlan {
        folders = List.copyOf(folders);
    }

    /**
     * @param deletes arquivos do pendrive a apagar antes de copiar (para regravar em ordem)
     * @param copies  cópias, em ordem numérica
     */
    public record Folder(String name, List<Path> deletes, List<Copy> copies) {

        public Folder {
            deletes = List.copyOf(deletes);
            copies = List.copyOf(copies);
        }
    }

    public record Copy(Path source, Path target, long bytes) {
    }

    public long bytes() {
        return folders.stream().flatMap(f -> f.copies().stream()).mapToLong(Copy::bytes).sum();
    }

    public int fileCount() {
        return folders.stream().mapToInt(f -> f.copies().size()).sum();
    }
}
