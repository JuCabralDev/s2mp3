package s2mp3.download;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Link de um vídeo do YouTube (ou YouTube Music), já validado. */
public record YouTubeLink(String id) {

    /** O id do vídeo tem sempre 11 caracteres. */
    private static final Pattern WATCH = Pattern.compile(
            "https?://(?:www\\.|m\\.|music\\.)?youtube\\.com/watch\\?(?:.*&)?v=([\\w-]{11})(?:[&#].*)?");
    private static final Pattern SHORT = Pattern.compile("https?://youtu\\.be/([\\w-]{11})(?:[?#].*)?");

    /** @throws IllegalArgumentException se não for link de um vídeo do YouTube */
    public static YouTubeLink parse(String text) {
        String s = text == null ? "" : text.strip();
        for (Pattern p : new Pattern[]{WATCH, SHORT}) {
            Matcher m = p.matcher(s);
            if (m.matches()) {
                return new YouTubeLink(m.group(1));
            }
        }
        throw new IllegalArgumentException(
                "Link não suportado: \"%s\". Cole o link de um vídeo do YouTube.".formatted(s));
    }

    /** Forma canônica, sem playlist nem parâmetros de compartilhamento. */
    public String url() {
        return "https://www.youtube.com/watch?v=" + id;
    }
}
