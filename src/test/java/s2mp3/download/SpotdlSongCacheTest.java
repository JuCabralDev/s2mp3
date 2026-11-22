package s2mp3.download;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SpotdlSongCacheTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** Campos que não usamos (cover_url, isrc…) precisam ir intactos: o spotdl usa nas tags. */
    static final String SAVE_FILE = """
            [
             {"song_id": "a", "name": "Um", "url": "https://open.spotify.com/track/a", "cover_url": "https://i/a.jpg", "isrc": "X1"},
             {"song_id": "b", "name": "Dois", "url": "https://open.spotify.com/track/b", "cover_url": "https://i/b.jpg", "isrc": "X2"}
            ]""";

    @Test
    void knownTracksGoToASaveFileWithTheirOriginalJson() throws Exception {
        SpotdlSongCache cache = new SpotdlSongCache();
        cache.remember(SAVE_FILE);

        SpotdlSongCache.Batch batch = cache.prepare(List.of(track("b")));

        assertEquals(MAPPER.readTree(SAVE_FILE).get(1), MAPPER.readTree(batch.saveFile()).get(0));
        assertEquals(1, MAPPER.readTree(batch.saveFile()).size());
        assertEquals(List.of(), batch.urls());
    }

    @Test
    void keepsTheOrderOfTheBatch() throws Exception {
        SpotdlSongCache cache = new SpotdlSongCache();
        cache.remember(SAVE_FILE);

        JsonNode songs = MAPPER.readTree(cache.prepare(List.of(track("b"), track("a"))).saveFile());

        assertEquals("b", songs.get(0).get("song_id").asText());
        assertEquals("a", songs.get(1).get("song_id").asText());
    }

    @Test
    void unknownTracksFallBackToTheirLink() {
        SpotdlSongCache cache = new SpotdlSongCache();
        cache.remember(SAVE_FILE);

        SpotdlSongCache.Batch batch = cache.prepare(List.of(track("a"), track("z")));

        assertNotNull(batch.saveFile());
        assertEquals(List.of("https://open.spotify.com/track/z"), batch.urls());
    }

    @Test
    void withNothingKnownThereIsNoSaveFile() {
        SpotdlSongCache.Batch batch = new SpotdlSongCache().prepare(List.of(track("a")));

        assertNull(batch.saveFile());
        assertEquals(List.of("https://open.spotify.com/track/a"), batch.urls());
    }

    @Test
    void remembersEveryListOfTheQueue() {
        SpotdlSongCache cache = new SpotdlSongCache();
        cache.remember(SAVE_FILE);
        cache.remember("""
                [{"song_id": "c", "name": "Tres", "url": "https://open.spotify.com/track/c"}]""");

        assertEquals(List.of(), cache.prepare(List.of(track("a"), track("c"))).urls());
    }

    private static Track track(String id) {
        return new Track(id, "T" + id, List.of("Banda"), Duration.ofSeconds(200),
                "https://open.spotify.com/track/" + id, "Album", "Banda");
    }
}
