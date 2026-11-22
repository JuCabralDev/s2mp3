package s2mp3.library;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** Faixas que precisam de atenção: as que falharam e as suspeitas de vídeo errado. */
public final class LibraryProblems {

    /** @param folder pasta da playlist/álbum onde a faixa está */
    public record Problem(Path folder, Manifest.Entry entry) {

        /** Falhou no download (ainda não tem arquivo); senão, é suspeita. */
        public boolean failed() {
            return entry.pending();
        }
    }

    private LibraryProblems() {
    }

    /** Pasta por pasta (ordem alfabética), faixas na ordem dos números. */
    public static List<Problem> find(Path library) {
        if (!Files.isDirectory(library)) {
            return List.of();
        }
        List<Problem> problems = new ArrayList<>();
        try (Stream<Path> folders = Files.list(library)) {
            for (Path folder : folders.filter(Files::isDirectory)
                    .filter(p -> !p.getFileName().toString().startsWith("."))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                    .toList()) {
                Optional<Manifest> manifest = ManifestStore.load(folder);
                manifest.ifPresent(m -> m.tracks().stream()
                        .sorted(Comparator.comparingInt(Manifest.Entry::number))
                        .filter(e -> e.pending() || isSuspect(folder, e))
                        .forEach(e -> problems.add(new Problem(folder, e))));
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Não consegui ler " + library, e);
        }
        return problems;
    }

    /** Suspeita cujo arquivo você já apagou não conta mais. */
    static boolean isSuspect(Path folder, Manifest.Entry e) {
        return !e.pending() && !e.suspicions().isEmpty() && Files.exists(folder.resolve(e.file()));
    }
}
