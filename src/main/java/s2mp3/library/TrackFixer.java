package s2mp3.library;

import s2mp3.download.Downloader;
import s2mp3.download.YouTubeLink;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Correção manual de uma faixa: baixar de um vídeo escolhido por você (faixa suspeita ou que
 * falhou) ou dizer que a suspeita era alarme falso. O número e o nome do arquivo não mudam.
 */
public class TrackFixer {

    private final Downloader downloader;
    private final Consumer<String> log;

    public TrackFixer(Downloader downloader, Consumer<String> log) {
        this.downloader = downloader;
        this.log = log;
    }

    /**
     * @return {@code true} se baixou e substituiu; {@code false} se o vídeo não pôde ser baixado
     *         (nesse caso nada muda)
     * @throws IllegalArgumentException se o link não for do YouTube ou a faixa não estiver no manifesto
     */
    public boolean fix(Path folder, String trackId, String youtubeLink) {
        YouTubeLink video = YouTubeLink.parse(youtubeLink);
        Manifest manifest = ManifestStore.load(folder).orElseThrow(() -> noTrack(folder, trackId));
        Manifest.Entry entry = find(manifest, trackId).orElseThrow(() -> noTrack(folder, trackId));
        // Faixa que falhou ainda não tem arquivo: o nome sai do número reservado.
        String fileName = entry.pending()
                ? FileNamer.fileName(entry.number(), manifest.digits(), entry.artists(), entry.title())
                : entry.file();

        log.accept("Baixando %s de %s".formatted(fileName, video.url()));
        Path workDir = null;
        try {
            workDir = Files.createTempDirectory(folder, LibraryImporter.TEMP_PREFIX);
            Optional<Path> file = downloader.downloadFromVideo(trackId, video.url(), workDir);
            if (file.isEmpty()) {
                log.accept("Não consegui baixar deste vídeo. Tente outro link.");
                return false;
            }
            Files.move(file.get(), folder.resolve(fileName),
                    StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            LibraryImporter.deleteRecursively(workDir);
        }

        // Vídeo escolhido à mão: confiamos na escolha, sem conferir de novo.
        save(folder, manifest.withEntry(new Manifest.Entry(entry.id(), entry.number(), fileName, entry.title(),
                entry.artists(), video.url(), List.of())));
        log.accept("Corrigida: " + fileName);
        return true;
    }

    /** A faixa estava certa: tira a suspeita sem baixar nada. */
    public void accept(Path folder, String trackId) {
        Manifest manifest = ManifestStore.load(folder).orElseThrow(() -> noTrack(folder, trackId));
        Manifest.Entry entry = find(manifest, trackId).orElseThrow(() -> noTrack(folder, trackId));
        save(folder, manifest.withEntry(new Manifest.Entry(entry.id(), entry.number(), entry.file(), entry.title(),
                entry.artists(), entry.video(), List.of())));
        log.accept("Marcada como certa: " + entry.file());
    }

    private static void save(Path folder, Manifest manifest) {
        ManifestStore.save(folder, manifest);
        SuspectsReport.write(folder, manifest);
    }

    private static Optional<Manifest.Entry> find(Manifest manifest, String trackId) {
        return manifest.tracks().stream().filter(e -> e.id().equals(trackId)).findFirst();
    }

    private static IllegalArgumentException noTrack(Path folder, String trackId) {
        return new IllegalArgumentException("Faixa %s não encontrada em %s".formatted(trackId, folder));
    }
}
