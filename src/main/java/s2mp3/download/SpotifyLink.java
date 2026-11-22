package s2mp3.download;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Link do Spotify já validado: faixa, álbum ou playlist. */
public record SpotifyLink(Kind kind, String id) {

    public enum Kind { TRACK, ALBUM, PLAYLIST }

    private static final Pattern WEB = Pattern.compile(
            "https?://open\\.spotify\\.com/(?:intl-[a-zA-Z-]+/)?(track|album|playlist)/([A-Za-z0-9]{22})(?:[/?#].*)?");
    private static final Pattern URI = Pattern.compile("spotify:(track|album|playlist):([A-Za-z0-9]{22})");

    /** @throws IllegalArgumentException se não for link de faixa, álbum ou playlist */
    public static SpotifyLink parse(String text) {
        String s = text == null ? "" : text.strip();
        for (Pattern p : new Pattern[]{WEB, URI}) {
            Matcher m = p.matcher(s);
            if (m.matches()) {
                return new SpotifyLink(Kind.valueOf(m.group(1).toUpperCase(Locale.ROOT)), m.group(2));
            }
        }
        throw new IllegalArgumentException(
                "Link não suportado: \"%s\". Use o link de uma faixa, álbum ou playlist do Spotify.".formatted(s));
    }

    /** Forma canônica, sem {@code ?si=...} nem prefixo de idioma. */
    public String url() {
        return "https://open.spotify.com/%s/%s".formatted(kind.name().toLowerCase(Locale.ROOT), id);
    }
}
