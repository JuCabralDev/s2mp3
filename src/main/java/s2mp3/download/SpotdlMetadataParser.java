package s2mp3.download;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** Lê o arquivo {@code .spotdl} gerado por {@code spotdl save}. */
final class SpotdlMetadataParser {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private SpotdlMetadataParser() {
    }

    static TrackList parse(String json) {
        List<SpotdlSong> songs;
        try {
            songs = MAPPER.readValue(json, new TypeReference<>() {
            });
        } catch (JsonProcessingException e) {
            throw new DownloadException("Não entendi os metadados devolvidos pelo spotdl", e);
        }

        String name = songs.stream().map(SpotdlSong::listName).filter(Objects::nonNull).findFirst().orElse(null);
        List<Track> tracks = sorted(songs).stream().map(SpotdlSong::toTrack).toList();
        return new TrackList(name, tracks);
    }

    /** O spotdl busca em paralelo e devolve a lista embaralhada; aqui ela volta à ordem original. */
    private static List<SpotdlSong> sorted(List<SpotdlSong> songs) {
        if (songs.stream().allMatch(s -> s.listPosition() != null)) {
            return songs.stream().sorted(Comparator.comparing(SpotdlSong::listPosition)).toList();
        }
        if (songs.stream().allMatch(s -> s.trackNumber() != null)) {
            return songs.stream()
                    .sorted(Comparator.comparing((SpotdlSong s) -> s.discNumber() == null ? 1 : s.discNumber())
                            .thenComparing(SpotdlSong::trackNumber))
                    .toList();
        }
        return songs;
    }

    /** Formato do spotdl; ignoramos os campos que não usamos. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    private record SpotdlSong(
            @JsonProperty("song_id") String songId,
            @JsonProperty("name") String name,
            @JsonProperty("artists") List<String> artists,
            @JsonProperty("duration") long durationSeconds,
            @JsonProperty("url") String url,
            @JsonProperty("album_name") String albumName,
            @JsonProperty("album_artist") String albumArtist,
            @JsonProperty("list_name") String listName,
            @JsonProperty("list_position") Integer listPosition,
            @JsonProperty("disc_number") Integer discNumber,
            @JsonProperty("track_number") Integer trackNumber) {

        Track toTrack() {
            return new Track(songId, name, artists == null ? List.of() : artists,
                    Duration.ofSeconds(durationSeconds), url, albumName, albumArtist);
        }
    }
}
