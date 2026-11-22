package s2mp3.download;

import java.util.List;

/**
 * Faixas de um link, já na ordem da playlist ou do álbum.
 *
 * @param name nome da playlist ou do álbum; {@code null} para uma faixa solta
 */
public record TrackList(String name, List<Track> tracks) {

    public TrackList {
        tracks = List.copyOf(tracks);
    }
}
