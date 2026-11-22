package s2mp3.check;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * {@link SourceInspector} com ferramentas externas: o {@code ffprobe} lê a duração do MP3 e o link
 * do vídeo (o spotdl grava o link na tag {@code comment}); o {@code yt-dlp} busca o título do vídeo.
 */
public class MediaInspector implements SourceInspector {

    record Probe(Duration duration, String videoUrl) {
    }

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Pattern VIDEO_ID = Pattern.compile("(?:[?&]v=|youtu\\.be/)([\\w-]{11})");

    private final Consumer<String> log;

    public MediaInspector(Consumer<String> log) {
        this.log = log;
    }

    @Override
    public Map<Path, VideoInfo> inspectAll(List<Path> files) {
        Map<Path, Probe> probes = new LinkedHashMap<>();
        for (Path file : files) {
            probe(file).ifPresent(p -> probes.put(file, p));
        }

        List<String> urls = probes.values().stream().map(Probe::videoUrl).filter(u -> u != null).distinct().toList();
        Map<String, String> titles = urls.isEmpty() ? Map.of() : fetchTitles(urls);

        Map<Path, VideoInfo> result = new HashMap<>();
        probes.forEach((file, p) -> result.put(file,
                new VideoInfo(p.videoUrl(), titles.get(videoId(p.videoUrl())), p.duration())));
        return result;
    }

    private Optional<Probe> probe(Path file) {
        List<String> args = List.of("ffprobe", "-v", "quiet", "-print_format", "json", "-show_format", file.toString());
        return run(args).flatMap(MediaInspector::parseProbe);
    }

    /** Uma chamada só para o lote inteiro; vídeos que falharem (ex.: restrição de idade) ficam sem título. */
    private Map<String, String> fetchTitles(List<String> urls) {
        return run(ytDlpCommand(urls)).map(MediaInspector::parseTitles).orElse(Map.of());
    }

    static List<String> ytDlpCommand(List<String> urls) {
        List<String> args = new ArrayList<>(List.of(
                "yt-dlp", "--skip-download", "--no-warnings", "--ignore-errors", "--print", "%(id)s\t%(title)s"));
        args.addAll(urls);
        return args;
    }

    static Optional<Probe> parseProbe(String json) {
        try {
            JsonNode format = MAPPER.readTree(json).path("format");
            JsonNode duration = format.path("duration");
            if (!duration.isTextual() && !duration.isNumber()) {
                return Optional.empty();
            }
            long millis = (long) (Double.parseDouble(duration.asText()) * 1000);
            JsonNode comment = format.path("tags").path("comment");
            return Optional.of(new Probe(Duration.ofMillis(millis), comment.isTextual() ? comment.asText() : null));
        } catch (IOException | NumberFormatException e) {
            return Optional.empty();
        }
    }

    static Map<String, String> parseTitles(String output) {
        Map<String, String> titles = new HashMap<>();
        for (String line : output.split("\n")) {
            int tab = line.indexOf('\t');
            if (tab > 0) {
                titles.put(line.substring(0, tab), line.substring(tab + 1).strip());
            }
        }
        return titles;
    }

    static String videoId(String url) {
        if (url == null) {
            return null;
        }
        Matcher m = VIDEO_ID.matcher(url);
        return m.find() ? m.group(1) : null;
    }

    /** Executa e devolve a saída padrão, mesmo com código de erro (o yt-dlp falha se um vídeo do lote falhar). */
    private Optional<String> run(List<String> args) {
        try {
            Process process = new ProcessBuilder(args)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
            process.getOutputStream().close();
            String out = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            process.waitFor();
            return Optional.of(out);
        } catch (IOException e) {
            log.accept("Não consegui executar %s para conferir as faixas: %s".formatted(args.getFirst(), e.getMessage()));
            return Optional.empty();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        }
    }
}
