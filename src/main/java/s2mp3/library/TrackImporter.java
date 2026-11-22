package s2mp3.library;

import s2mp3.download.Downloader;
import s2mp3.download.Track;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

/** Baixa uma faixa e a coloca na biblioteca com o nome no padrão do app. */
public class TrackImporter {

    private final Downloader downloader;
    private final Consumer<String> log;

    public TrackImporter(Downloader downloader, Consumer<String> log) {
        this.downloader = downloader;
        this.log = log;
    }

    /**
     * @param trackUrl  link de uma única faixa
     * @param targetDir pasta de destino (criada se não existir)
     * @param number    número da faixa no nome do arquivo
     * @param total     total da lista, para o número de dígitos
     * @return o arquivo final na biblioteca
     */
    public Path importTrack(String trackUrl, Path targetDir, int number, int total) {
        List<Track> tracks = downloader.fetchTracks(trackUrl);
        if (tracks.size() != 1) {
            throw new IllegalArgumentException(
                    "Esperava o link de uma faixa, mas veio uma lista com %d músicas".formatted(tracks.size()));
        }
        Track track = tracks.getFirst();
        Path target = targetDir.resolve(FileNamer.fileName(number, total, track.artists(), track.title()));

        if (Files.exists(target)) {
            log.accept("Pulando, já existe: " + target.getFileName());
            return target;
        }

        log.accept("Baixando: %s - %s".formatted(String.join(", ", track.artists()), track.title()));
        Path workDir = null;
        try {
            Files.createDirectories(targetDir);
            // Temporário dentro do destino: o move final fica no mesmo disco, portanto atômico.
            workDir = Files.createTempDirectory(targetDir, ".s2mp3-");
            Path downloaded = downloader.download(track, workDir);
            Files.move(downloaded, target, StandardCopyOption.ATOMIC_MOVE);
            log.accept("Pronto: " + target.getFileName());
            return target;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            deleteRecursively(workDir);
        }
    }

    private static void deleteRecursively(Path dir) {
        if (dir == null || Files.notExists(dir)) {
            return;
        }
        try (Stream<Path> files = Files.walk(dir)) {
            for (Path p : files.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(p);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Não consegui limpar a pasta temporária " + dir, e);
        }
    }
}
