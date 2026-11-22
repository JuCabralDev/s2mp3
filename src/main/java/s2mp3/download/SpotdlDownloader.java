package s2mp3.download;

import s2mp3.config.AppConfig;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** {@link Downloader} que executa o spotdl como processo externo. */
public class SpotdlDownloader implements Downloader {

    private static final Pattern ANSI = Pattern.compile("\u001B\\[[;\\d?]*[A-Za-z]");
    private static final int TAIL_LINES = 15;

    private final SpotdlCommand command;
    private final Consumer<String> log;
    private final SpotdlSongCache cache = new SpotdlSongCache();

    public SpotdlDownloader(AppConfig config, Consumer<String> log) {
        this("spotdl", config, log);
    }

    SpotdlDownloader(String executable, AppConfig config, Consumer<String> log) {
        this.command = new SpotdlCommand(executable, config);
        this.log = log;
    }

    @Override
    public TrackList fetch(String spotifyUrl) {
        Path tmpDir = null;
        try {
            tmpDir = Files.createTempDirectory("s2mp3-meta-");
            Path saveFile = tmpDir.resolve("tracks.spotdl");
            Result result = run(command.save(spotifyUrl, saveFile), tmpDir);
            if (result.exitCode() != 0 || Files.notExists(saveFile)) {
                throw new DownloadException("O spotdl não conseguiu ler %s (código %d):%n%s"
                        .formatted(spotifyUrl, result.exitCode(), result.tail()));
            }
            String json = Files.readString(saveFile);
            TrackList list = SpotdlMetadataParser.parse(json);
            cache.remember(json);
            return list;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            deleteQuietly(tmpDir);
        }
    }

    @Override
    public Map<String, Path> downloadAll(List<Track> tracks, Path workDir) {
        SpotdlSongCache.Batch batch = cache.prepare(tracks);
        Path batchFile = null;
        Result result;
        try {
            // Fora da pasta de trabalho, para não se misturar com os MP3s.
            List<String> queries = new ArrayList<>();
            if (batch.saveFile() != null) {
                batchFile = Files.createTempFile("s2mp3-batch-", ".spotdl");
                Files.writeString(batchFile, batch.saveFile());
                queries.add(batchFile.toString());
            }
            queries.addAll(batch.urls());
            result = run(command.download(queries), workDir);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            deleteQuietly(batchFile);
        }
        if (result.exitCode() != 0) {
            log.accept("spotdl terminou com código %d; conferindo o que foi baixado".formatted(result.exitCode()));
        }
        // Mesmo com erro em algumas faixas, as outras podem ter sido baixadas.
        Map<String, Path> files = new LinkedHashMap<>();
        for (Track track : tracks) {
            Path file = workDir.resolve(track.id() + ".mp3");
            if (Files.exists(file)) {
                files.put(track.id(), file);
            }
        }
        return files;
    }

    @Override
    public Optional<Path> downloadFromVideo(String trackId, String videoUrl, Path workDir) {
        // Formato do spotdl: áudio do primeiro link, metadados (tags, capa) do segundo.
        String query = videoUrl + "|https://open.spotify.com/track/" + trackId;
        Result result = run(command.download(List.of(query)), workDir);
        Path file = workDir.resolve(trackId + ".mp3");
        if (Files.exists(file)) {
            return Optional.of(file);
        }
        log.accept("spotdl terminou com código %d sem baixar o vídeo".formatted(result.exitCode()));
        return Optional.empty();
    }

    private record Result(int exitCode, String tail) {
    }

    private Result run(List<String> args, Path workDir) {
        Deque<String> tail = new ArrayDeque<>();
        try {
            Process process = new ProcessBuilder(args)
                    .directory(workDir.toFile())
                    .redirectErrorStream(true)
                    .start();
            process.getOutputStream().close();
            try (BufferedReader out = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = out.readLine()) != null) {
                    String clean = ANSI.matcher(line).replaceAll("").strip();
                    if (clean.isEmpty()) {
                        continue;
                    }
                    log.accept(clean);
                    tail.addLast(clean);
                    if (tail.size() > TAIL_LINES) {
                        tail.removeFirst();
                    }
                }
            }
            return new Result(process.waitFor(), String.join("\n", tail));
        } catch (IOException e) {
            throw new DownloadException("Não consegui executar o spotdl. Ele está instalado? (uv tool install spotdl)", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new DownloadException("Download interrompido", e);
        }
    }

    private static void deleteQuietly(Path dir) {
        if (dir == null) {
            return;
        }
        try (Stream<Path> files = Files.walk(dir)) {
            files.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException ignored) {
            // pasta temporária; o sistema limpa depois
        }
    }
}
