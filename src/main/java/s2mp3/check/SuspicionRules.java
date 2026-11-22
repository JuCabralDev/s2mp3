package s2mp3.check;

import s2mp3.download.Track;

import java.text.Normalizer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Critérios para desconfiar que o spotdl pegou o vídeo errado (versão ao vivo, remix, cover…).
 * Lógica pura: só compara os metadados do Spotify com o que foi baixado.
 */
public final class SuspicionRules {

    static final long MAX_DIFFERENCE_SECONDS = 5;
    static final List<String> KEYWORDS = List.of("live", "ao vivo", "remix", "cover", "karaoke", "sped up");

    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private SuspicionRules() {
    }

    /** @return motivos da suspeita, prontos para mostrar; vazio se a faixa parece certa. */
    public static List<String> check(Track track, VideoInfo video) {
        List<String> reasons = new ArrayList<>();

        // Segundos inteiros: o MP3 vem com frações (205,9 s) e o Spotify em milissegundos.
        long expected = track.duration().toSeconds();
        long actual = video.duration().toSeconds();
        long difference = actual - expected;
        if (Math.abs(difference) > MAX_DIFFERENCE_SECONDS) {
            reasons.add("duração diferente: Spotify %s, vídeo %s (%+ds)"
                    .formatted(minutes(expected), minutes(actual), difference));
        }

        if (video.title() != null) {
            String videoTitle = normalize(video.title());
            String spotifyTitle = normalize(track.title());
            for (String keyword : KEYWORDS) {
                if (containsWord(videoTitle, keyword) && !containsWord(spotifyTitle, keyword)) {
                    reasons.add("título do vídeo tem \"%s\": %s".formatted(keyword, video.title()));
                }
            }
        }
        return reasons;
    }

    /** Palavra inteira: "live" não vale em "Oliveira" nem em "Alive". */
    private static boolean containsWord(String text, String word) {
        return Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(word) + "(?![\\p{L}\\p{N}])")
                .matcher(text)
                .find();
    }

    /** Minúsculas, sem acento e com espaços simples: "AO  VIVO", "Karaokê" → "ao vivo", "karaoke". */
    private static String normalize(String text) {
        String s = Normalizer.normalize(text, Normalizer.Form.NFD);
        s = COMBINING_MARKS.matcher(s).replaceAll("");
        return WHITESPACE.matcher(s).replaceAll(" ").toLowerCase(Locale.ROOT);
    }

    private static String minutes(long seconds) {
        return "%d:%02d".formatted(seconds / 60, seconds % 60);
    }
}
