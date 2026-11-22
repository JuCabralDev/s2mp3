package s2mp3.download;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SpotdlMetadataParserTest {

    /** Trecho real do arquivo gerado por {@code spotdl save} (4.6.0), com campos irrelevantes removidos. */
    private static final String REAL_SAMPLE = """
            [
             {
              "name": "Águas De Março",
              "artists": ["Elis Regina", "Antônio Carlos Jobim"],
              "artist": "Elis Regina",
              "album_name": "Elis & Tom",
              "duration": 214,
              "song_id": "15ouqiBsgL12olEwP3COsH",
              "url": "https://open.spotify.com/track/15ouqiBsgL12olEwP3COsH",
              "isrc": "",
              "download_url": null,
              "list_name": null,
              "list_position": null
             }
            ]
            """;

    @Test
    void parsesTheFieldsWeNeed() {
        List<Track> tracks = SpotdlMetadataParser.parse(REAL_SAMPLE);

        assertEquals(List.of(new Track(
                "15ouqiBsgL12olEwP3COsH",
                "Águas De Março",
                List.of("Elis Regina", "Antônio Carlos Jobim"),
                Duration.ofSeconds(214),
                "https://open.spotify.com/track/15ouqiBsgL12olEwP3COsH")), tracks);
    }

    @Test
    void keepsTheOrderOfTheList() {
        String json = """
                [
                 {"name": "Um", "artists": ["A"], "duration": 1, "song_id": "id1", "url": "u1"},
                 {"name": "Dois", "artists": ["B"], "duration": 2, "song_id": "id2", "url": "u2"}
                ]
                """;

        assertEquals(List.of("id1", "id2"), SpotdlMetadataParser.parse(json).stream().map(Track::id).toList());
    }

    @Test
    void returnsEmptyListForEmptyArray() {
        assertEquals(List.of(), SpotdlMetadataParser.parse("[]"));
    }

    @Test
    void failsClearlyOnInvalidJson() {
        DownloadException e = assertThrows(DownloadException.class, () -> SpotdlMetadataParser.parse("{oops"));

        assertTrue(e.getMessage().contains("spotdl"), e.getMessage());
    }
}
