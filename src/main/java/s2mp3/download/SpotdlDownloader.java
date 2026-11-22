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
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/** {@link Downloader} que executa o spotdl como processo externo. */
public class SpotdlDownloader implements Downloader {

    private static final Pattern ANSI = Pattern.compile("\u001B\\[[;\\d?]*[A-Za-z]");
    private static final int TAIL_LINES = 15;

    private final SpotdlCommand command;
    private final Consumer<String> log;

    public SpotdlDownloader(AppConfig config, Consumer<String> log) {
        this("spotdl", config, log);
    }

    SpotdlDownloader(String executable, AppConfig config, Consumer<String> log) {
        this.command = new SpotdlCommand(executable, config);
        this.log = log;
    }

    @Override
    public List<Track> fetchTracks(String spotifyUrl) {
        Path tmpDir = null;
        try {
            tmpDir = Files.createTempDirectory("s2mp3-meta-");
            Path saveFile = tmpDir.resolve("tracks.spotdl");
            run(command.save(spotifyUrl, saveFile), tmpDir);
            if (Files.notExists(saveFile)) {
                throw new DownloadException("O spotdl não devolveu metadados para " + spotifyUrl);
            }
            return SpotdlMetadataParser.parse(Files.readString(saveFile));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            deleteQuietly(tmpDir);
        }
    }

    @Override
    public Path download(Track track, Path workDir) {
        run(command.download(track.url()), workDir);
        Path file = workDir.resolve(track.id() + ".mp3");
        if (Files.notExists(file)) {
            throw new DownloadException("O spotdl terminou mas não gerou o MP3 de \"%s\"".formatted(track.title()));
        }
        return file;
    }

    private void run(List<String> args, Path workDir) {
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
            int exit = process.waitFor();
            if (exit != 0) {
                throw new DownloadException("spotdl saiu com código %d:%n%s".formatted(exit, String.join("\n", tail)));
            }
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
        try (var files = Files.walk(dir)) {
            files.sorted(java.util.Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException ignored) {
            // pasta temporária; o sistema limpa depois
        }
    }
}
