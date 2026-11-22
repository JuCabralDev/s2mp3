package s2mp3.download;

import java.time.Duration;
import java.util.List;

/** Uma faixa do Spotify — só os metadados de que o app precisa. */
public record Track(String id, String title, List<String> artists, Duration duration, String url) {

    public Track {
        artists = List.copyOf(artists);
    }
}
