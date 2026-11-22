package s2mp3.download;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.List;

/** Lê o arquivo {@code .spotdl} gerado por {@code spotdl save}. */
final class SpotdlMetadataParser {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private SpotdlMetadataParser() {
    }

    static List<Track> parse(String json) {
        try {
            List<SpotdlSong> songs = MAPPER.readValue(json, new TypeReference<>() {
            });
            return songs.stream().map(SpotdlSong::toTrack).toList();
        } catch (JsonProcessingException e) {
            throw new DownloadException("Não entendi os metadados devolvidos pelo spotdl", e);
        }
    }

    /** Formato do spotdl; ignoramos os campos que não usamos. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    private record SpotdlSong(
            @JsonProperty("song_id") String songId,
            @JsonProperty("name") String name,
            @JsonProperty("artists") List<String> artists,
            @JsonProperty("duration") long durationSeconds,
            @JsonProperty("url") String url) {

        Track toTrack() {
            return new Track(songId, name, artists == null ? List.of() : artists,
                    Duration.ofSeconds(durationSeconds), url);
        }
    }
}
