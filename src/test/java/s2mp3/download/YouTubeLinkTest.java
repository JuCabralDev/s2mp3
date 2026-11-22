package s2mp3.download;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class YouTubeLinkTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "https://www.youtube.com/watch?v=3dVe9WiZa2c",
            "https://youtube.com/watch?v=3dVe9WiZa2c&list=PL123&index=2",
            "https://music.youtube.com/watch?v=3dVe9WiZa2c&si=abc",
            "https://m.youtube.com/watch?v=3dVe9WiZa2c",
            "https://youtu.be/3dVe9WiZa2c?si=xyz",
            "  https://www.youtube.com/watch?feature=share&v=3dVe9WiZa2c  "})
    void acceptsTheUsualYoutubeLinks(String text) {
        YouTubeLink link = YouTubeLink.parse(text);

        assertEquals("3dVe9WiZa2c", link.id());
        assertEquals("https://www.youtube.com/watch?v=3dVe9WiZa2c", link.url());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "banana", "https://open.spotify.com/track/15ouqiBsgL12olEwP3COsH",
            "https://www.youtube.com/@elisregina", "https://www.youtube.com/watch?v=curto",
            "https://example.com/watch?v=3dVe9WiZa2c"})
    void rejectsAnythingElse(String text) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> YouTubeLink.parse(text));

        assertTrue(e.getMessage().contains("YouTube"), e.getMessage());
    }
}
