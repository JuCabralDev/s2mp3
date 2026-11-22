package s2mp3.ui;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LinkInputTest {

    static final String PLAYLIST = "https://open.spotify.com/playlist/1924rq9y0bTX7TBIaIvEup";
    static final String ALBUM = "https://open.spotify.com/album/3SE9n6EaVOJ81KA1KPLUWS";

    @Test
    void oneLinkPerLine() {
        LinkInput input = LinkInput.parse(PLAYLIST + "\n" + ALBUM);

        assertEquals(List.of(PLAYLIST, ALBUM), input.links());
        assertEquals(List.of(), input.invalid());
    }

    @Test
    void linksSeparatedBySpacesOrBlankLinesKeepingTheOrder() {
        LinkInput input = LinkInput.parse("  " + ALBUM + "   " + PLAYLIST + "\n\n\n");

        assertEquals(List.of(ALBUM, PLAYLIST), input.links());
    }

    @Test
    void linksAreCanonicalSoTheSameListIsNotDownloadedTwice() {
        LinkInput input = LinkInput.parse(PLAYLIST + "?si=1dd67f50933d49dd\n" + PLAYLIST);

        assertEquals(List.of(PLAYLIST), input.links());
    }

    @Test
    void invalidLinksAreReportedSeparately() {
        LinkInput input = LinkInput.parse(ALBUM + "\nhttps://youtube.com/watch?v=x\nbanana");

        assertEquals(List.of(ALBUM), input.links());
        assertEquals(List.of("https://youtube.com/watch?v=x", "banana"), input.invalid());
    }

    @Test
    void emptyInputHasNothing() {
        LinkInput input = LinkInput.parse("   \n ");

        assertTrue(input.links().isEmpty());
        assertTrue(input.invalid().isEmpty());
    }
}
