package s2mp3.usb;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.ToLongFunction;

/** Executa um {@link UsbPlan}: confere o espaço, apaga o que vai ser regravado e copia em ordem. */
public class UsbCopier {

    private final ToLongFunction<Path> usableSpace;

    /** @param usableSpace espaço livre no disco de um caminho (trocável nos testes) */
    UsbCopier(ToLongFunction<Path> usableSpace) {
        this.usableSpace = usableSpace;
    }

    public static UsbCopier forRealDisks() {
        return new UsbCopier(path -> {
            try {
                return Files.getFileStore(path).getUsableSpace();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    /** @return quantos arquivos foram copiados */
    public int copy(Path usb, UsbPlan plan, Consumer<String> log) {
        if (!Files.isDirectory(usb)) {
            throw new UsbException("Pendrive não encontrado em %s. Ele está conectado?".formatted(usb));
        }
        if (plan.folders().isEmpty()) {
            log.accept("O pendrive já está em dia: nada novo para copiar.");
            return 0;
        }

        long freed = plan.folders().stream().flatMap(f -> f.deletes().stream()).mapToLong(UsbCopier::sizeOrZero).sum();
        long needed = plan.bytes() - freed;
        long free = usableSpace.applyAsLong(usb);
        if (needed > free) {
            throw new UsbException("Falta espaço no pendrive: precisa de %s e tem %s livres."
                    .formatted(megabytes(needed), megabytes(free)));
        }

        log.accept("Copiando %d arquivos (%s) para %s".formatted(plan.fileCount(), megabytes(plan.bytes()), usb));
        int copied = 0;
        for (UsbPlan.Folder folder : plan.folders()) {
            Path target = usb.resolve(folder.name());
            createDirectories(target);
            if (!folder.deletes().isEmpty()) {
                log.accept("%s: regravando a partir de %s para manter a ordem"
                        .formatted(folder.name(), folder.copies().getFirst().target().getFileName()));
                folder.deletes().forEach(UsbCopier::delete);
            }
            for (UsbPlan.Copy copy : folder.copies()) {
                copyFile(copy.source(), copy.target());
                copied++;
                log.accept("Copiado: %s/%s".formatted(folder.name(), copy.target().getFileName()));
            }
        }
        log.accept("Concluído: %d arquivos copiados. Lembre de ejetar o pendrive antes de tirar.".formatted(copied));
        return copied;
    }

    /** Força a gravação no disco a cada arquivo: o cache do Linux pode segurar dados por vários segundos. */
    private static void copyFile(Path source, Path target) {
        try (FileChannel in = FileChannel.open(source, StandardOpenOption.READ);
             FileChannel out = FileChannel.open(target, StandardOpenOption.CREATE,
                     StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
            long size = in.size();
            long position = 0;
            while (position < size) {
                position += in.transferTo(position, size - position, out);
            }
            out.force(true);
        } catch (IOException e) {
            try {
                Files.deleteIfExists(target); // não deixa arquivo pela metade
            } catch (IOException ignored) {
                // o pendrive provavelmente saiu; o planejador refaz este arquivo na próxima vez
            }
            throw new UsbException("Erro ao copiar %s: %s. O pendrive foi removido?"
                    .formatted(source.getFileName(), e.getMessage()), e);
        }
    }

    private static void createDirectories(Path dir) {
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new UsbException("Não consegui criar a pasta %s no pendrive: %s".formatted(dir, e.getMessage()), e);
        }
    }

    private static void delete(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            throw new UsbException("Não consegui apagar %s do pendrive: %s".formatted(file, e.getMessage()), e);
        }
    }

    private static long sizeOrZero(Path file) {
        try {
            return Files.exists(file) ? Files.size(file) : 0;
        } catch (IOException e) {
            return 0;
        }
    }

    private static String megabytes(long bytes) {
        return String.format(Locale.ROOT, "%.1f MB", bytes / 1_000_000.0);
    }
}
