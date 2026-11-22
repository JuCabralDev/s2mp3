package s2mp3.library;

import s2mp3.check.SourceInspector;
import s2mp3.check.SuspicionRules;
import s2mp3.check.VideoInfo;
import s2mp3.download.Downloader;
import s2mp3.download.SpotifyLink;
import s2mp3.download.Track;
import s2mp3.download.TrackList;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Leva um link do Spotify para a biblioteca: escolhe a pasta, compara com o manifesto,
 * baixa só o que falta e dá a cada faixa nova o próximo número.
 */
public class LibraryImporter {

    static final String AVULSAS = "Avulsas";
    static final String AVULSAS_SOURCE = "avulsas";
    static final String SUSPECTS_FILE = SuspectsReport.FILE_NAME;
    static final String TEMP_PREFIX = ".s2mp3-";
    private static final int DEFAULT_BATCH_SIZE = 10;

    private final Downloader downloader;
    private final SourceInspector inspector;
    private final Path library;
    private final Consumer<String> log;
    private final int batchSize;

    public LibraryImporter(Downloader downloader, SourceInspector inspector, Path library, Consumer<String> log) {
        this(downloader, inspector, library, log, DEFAULT_BATCH_SIZE);
    }

    LibraryImporter(Downloader downloader, SourceInspector inspector, Path library, Consumer<String> log, int batchSize) {
        this.downloader = downloader;
        this.inspector = inspector;
        this.library = library;
        this.log = log;
        this.batchSize = batchSize;
    }

    public ImportResult importUrl(String url) {
        return importUrl(url, ImportListener.NONE);
    }

    /** Como {@link #importUrl(String)}, avisando o {@code listener} faixa a faixa. */
    public ImportResult importUrl(String url, ImportListener listener) {
        SpotifyLink link = SpotifyLink.parse(url);
        boolean single = link.kind() == SpotifyLink.Kind.TRACK;

        log.accept("Buscando no Spotify: " + link.url());
        TrackList list = downloader.fetch(link.url());

        Path folder = chooseFolder(link, list);
        String source = single ? AVULSAS_SOURCE : link.url();
        String name = single ? AVULSAS : list.name();
        SyncPlanner.Plan plan = SyncPlanner.plan(ManifestStore.load(folder), source, name, list.tracks());

        log.accept("%s: %d novas, %d já baixadas".formatted(
                folder.getFileName(), plan.toDownload().size(), plan.alreadyDownloaded()));
        List<Manifest.Entry> removed = single ? List.of() : plan.removedFromList();
        if (!removed.isEmpty()) {
            log.accept("%d saíram da lista no Spotify (não apaguei nada)".formatted(removed.size()));
        }

        createFolder(folder);
        cleanLeftovers(folder);
        Manifest manifest = plan.manifest();
        ManifestStore.save(folder, manifest);
        listener.listReady(new ImportListener.ListInfo(link.kind(), name, folder, rows(list, manifest)));

        List<Track> downloaded = new ArrayList<>();
        List<Track> failed = new ArrayList<>();
        List<SyncPlanner.NumberedTrack> pending = plan.toDownload();
        boolean paused = false;
        for (int start = 0; start < pending.size(); start += batchSize) {
            if (start > 0 && listener.stopRequested()) {
                // Os números já estão reservados: da próxima vez continua daqui, na mesma ordem.
                log.accept("Pausado: %d faixas ficaram para depois".formatted(pending.size() - start));
                paused = true;
                break;
            }
            List<SyncPlanner.NumberedTrack> batch = pending.subList(start, Math.min(start + batchSize, pending.size()));
            manifest = downloadBatch(batch, folder, manifest, downloaded, failed, listener);
            ManifestStore.save(folder, manifest); // progresso salvo: se cair no meio, recomeça daqui
        }

        SuspectsReport.write(folder, manifest);

        log.accept("Concluído: %d baixadas, %d falharam".formatted(downloaded.size(), failed.size()));
        failed.forEach(t -> log.accept("  falhou: %s - %s".formatted(String.join(", ", t.artists()), t.title())));
        return new ImportResult(folder, downloaded, plan.alreadyDownloaded(), failed, removed, paused);
    }

    /** A lista na ordem do Spotify, cada faixa com o número do manifesto (reservado ou já baixado). */
    private static List<ImportListener.Row> rows(TrackList list, Manifest manifest) {
        Map<String, Manifest.Entry> entries = new java.util.HashMap<>();
        manifest.tracks().forEach(e -> entries.put(e.id(), e));
        List<ImportListener.Row> rows = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (Track track : list.tracks()) {
            Manifest.Entry e = entries.get(track.id());
            if (e == null || !seen.add(track.id())) {
                continue;
            }
            rows.add(new ImportListener.Row(track, e.number(),
                    e.pending() ? ImportListener.Status.QUEUED : ImportListener.Status.DONE, e.suspicions()));
        }
        return rows;
    }

    private Manifest downloadBatch(List<SyncPlanner.NumberedTrack> batch, Path folder, Manifest manifest,
                                   List<Track> downloaded, List<Track> failed, ImportListener listener) {
        Path workDir = null;
        try {
            // Temporário dentro do destino: o move final fica no mesmo disco, portanto atômico.
            workDir = Files.createTempDirectory(folder, TEMP_PREFIX);
            List<Track> tracks = batch.stream().map(SyncPlanner.NumberedTrack::track).toList();
            listener.batchStarted(tracks);
            Map<String, Path> files = downloader.downloadAll(tracks, workDir);
            Map<Path, VideoInfo> videos = inspector.inspectAll(
                    files.values().stream().filter(Files::exists).toList());

            for (SyncPlanner.NumberedTrack item : batch) {
                Track track = item.track();
                Path file = files.get(track.id());
                if (file == null || Files.notExists(file)) {
                    failed.add(track);
                    listener.trackFailed(track);
                    continue;
                }
                String fileName = FileNamer.fileName(item.number(), manifest.digits(), track.artists(), track.title());
                VideoInfo video = videos.get(file);
                long bytes = Files.size(file);
                Files.move(file, folder.resolve(fileName), StandardCopyOption.ATOMIC_MOVE);

                List<String> suspicions = video == null ? List.of() : SuspicionRules.check(track, video);
                manifest = manifest.withEntry(new Manifest.Entry(track.id(), item.number(), fileName, track.title(),
                        track.artists(), video == null ? null : video.url(), suspicions));
                downloaded.add(track);
                listener.trackDownloaded(track, fileName, bytes, suspicions);

                if (video == null) {
                    log.accept("Pronto: %s (não consegui conferir se o vídeo é o certo)".formatted(fileName));
                } else if (suspicions.isEmpty()) {
                    log.accept("Pronto: " + fileName);
                } else {
                    log.accept("⚠ SUSPEITA: " + fileName);
                    suspicions.forEach(reason -> log.accept("    " + reason));
                }
            }
            return manifest;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            deleteRecursively(workDir);
        }
    }

    private Path chooseFolder(SpotifyLink link, TrackList list) {
        String shortId = link.id().substring(0, 6);
        String base = switch (link.kind()) {
            case TRACK -> AVULSAS;
            case PLAYLIST -> FileNamer.sanitizeOr(list.name(), "Playlist " + shortId);
            // Limpa o nome do álbum sozinho: se ele sumir (só emojis), não sobra "Artista -".
            case ALBUM -> albumArtist(list).map(a -> FileNamer.sanitize(a) + " - ").orElse("")
                    + FileNamer.sanitizeOr(list.name(), "Album " + shortId);
        };
        Path folder = library.resolve(base);
        if (link.kind() == SpotifyLink.Kind.TRACK) {
            return folder;
        }
        // Outra playlist com o mesmo nome já ocupa a pasta: não misturar.
        Optional<Manifest> existing = ManifestStore.load(folder);
        if (existing.isPresent() && !existing.get().source().equals(link.url())) {
            return library.resolve(base + " - " + shortId);
        }
        return folder;
    }

    private static Optional<String> albumArtist(TrackList list) {
        return list.tracks().stream().map(Track::albumArtist).filter(a -> a != null && !a.isBlank()).findFirst();
    }

    private static void createFolder(Path folder) {
        try {
            Files.createDirectories(folder);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Pastas temporárias de uma execução interrompida (app fechado no meio do download). */
    private static void cleanLeftovers(Path folder) {
        try (Stream<Path> files = Files.list(folder)) {
            for (Path p : files.filter(p -> p.getFileName().toString().startsWith(TEMP_PREFIX)).toList()) {
                deleteRecursively(p);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static void deleteRecursively(Path dir) {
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
