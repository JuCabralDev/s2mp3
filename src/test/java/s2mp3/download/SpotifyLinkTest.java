package s2mp3.download;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class SpotifyLinkTest {

    @Test
    void parsesPlaylistUrlIgnoringQueryString() {
        SpotifyLink link = SpotifyLink.parse("https://open.spotify.com/playlist/7H3omy2eCd1CFL5YUeAW3v?si=abc123");

        assertEquals(SpotifyLink.Kind.PLAYLIST, link.kind());
        assertEquals("7H3omy2eCd1CFL5YUeAW3v", link.id());
        assertEquals("https://open.spotify.com/playlist/7H3omy2eCd1CFL5YUeAW3v", link.url());
    }

    @Test
    void parsesInternationalizedAlbumUrl() {
        SpotifyLink link = SpotifyLink.parse("  https://open.spotify.com/intl-pt/album/3SE9n6EaVOJ81KA1KPLUWS  ");

        assertEquals(SpotifyLink.Kind.ALBUM, link.kind());
        assertEquals("https://open.spotify.com/album/3SE9n6EaVOJ81KA1KPLUWS", link.url());
    }

    @Test
    void parsesSpotifyUri() {
        SpotifyLink link = SpotifyLink.parse("spotify:track:15ouqiBsgL12olEwP3COsH");

        assertEquals(SpotifyLink.Kind.TRACK, link.kind());
        assertEquals("https://open.spotify.com/track/15ouqiBsgL12olEwP3COsH", link.url());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "https://open.spotify.com/artist/0yFvXd36g5sNKYDi0Kkvl8",
            "https://open.spotify.com/collection/tracks",
            "https://www.youtube.com/watch?v=3dVe9WiZa2c",
            "https://open.spotify.com/track/curto"})
    void rejectsUnsupportedLinks(String url) {
        assertThrows(IllegalArgumentException.class, () -> SpotifyLink.parse(url));
    }
}
