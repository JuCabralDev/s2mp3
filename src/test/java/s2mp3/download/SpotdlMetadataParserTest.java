package s2mp3.download;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SpotdlMetadataParserTest {

    /** Trecho real do arquivo gerado por {@code spotdl save} (4.6.0) para uma faixa, sem campos irrelevantes. */
    private static final String SINGLE_TRACK = """
            [
             {
              "name": "Águas De Março",
              "artists": ["Elis Regina", "Antônio Carlos Jobim"],
              "artist": "Elis Regina",
              "album_name": "Elis & Tom",
              "album_artist": "Elis Regina",
              "duration": 214,
              "disc_number": 1,
              "track_number": 1,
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
        TrackList list = SpotdlMetadataParser.parse(SINGLE_TRACK);

        assertNull(list.name());
        assertEquals(List.of(new Track(
                "15ouqiBsgL12olEwP3COsH",
                "Águas De Março",
                List.of("Elis Regina", "Antônio Carlos Jobim"),
                Duration.ofSeconds(214),
                "https://open.spotify.com/track/15ouqiBsgL12olEwP3COsH",
                "Elis & Tom",
                "Elis Regina")), list.tracks());
    }

    @Test
    void sortsPlaylistsByListPositionBecauseSpotdlReturnsThemShuffled() {
        String json = """
                [
                 {"name": "Dois", "artists": ["B"], "duration": 2, "song_id": "id2", "url": "u2",
                  "list_name": "Rock BR", "list_position": 2, "disc_number": 1, "track_number": 9},
                 {"name": "Um", "artists": ["A"], "duration": 1, "song_id": "id1", "url": "u1",
                  "list_name": "Rock BR", "list_position": 1, "disc_number": 1, "track_number": 5}
                ]
                """;

        TrackList list = SpotdlMetadataParser.parse(json);

        assertEquals("Rock BR", list.name());
        assertEquals(List.of("id1", "id2"), ids(list));
    }

    @Test
    void sortsAlbumsByDiscThenTrackNumberWhenThereIsNoListPosition() {
        String json = """
                [
                 {"name": "c", "artists": ["A"], "duration": 1, "song_id": "d2t1", "url": "u",
                  "list_name": "Album", "list_position": null, "disc_number": 2, "track_number": 1},
                 {"name": "b", "artists": ["A"], "duration": 1, "song_id": "d1t4", "url": "u",
                  "list_name": "Album", "list_position": null, "disc_number": 1, "track_number": 4},
                 {"name": "a", "artists": ["A"], "duration": 1, "song_id": "d1t1", "url": "u",
                  "list_name": "Album", "list_position": null, "disc_number": 1, "track_number": 1}
                ]
                """;

        assertEquals(List.of("d1t1", "d1t4", "d2t1"), ids(SpotdlMetadataParser.parse(json)));
    }

    @Test
    void returnsEmptyListForEmptyArray() {
        assertEquals(List.of(), SpotdlMetadataParser.parse("[]").tracks());
    }

    @Test
    void failsClearlyOnInvalidJson() {
        DownloadException e = assertThrows(DownloadException.class, () -> SpotdlMetadataParser.parse("{oops"));

        assertTrue(e.getMessage().contains("spotdl"), e.getMessage());
    }

    private static List<String> ids(TrackList list) {
        return list.tracks().stream().map(Track::id).toList();
    }
}
