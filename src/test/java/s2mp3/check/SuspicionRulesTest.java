package s2mp3.check;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import s2mp3.download.Track;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SuspicionRulesTest {

    static final String URL = "https://music.youtube.com/watch?v=abc";

    @Test
    void matchingVideoIsNotSuspect() {
        assertEquals(List.of(), SuspicionRules.check(track("Corcovado", 200), video("Corcovado", 203)));
    }

    @Test
    void durationDifferenceOfUpToFiveSecondsIsFine() {
        assertEquals(List.of(), SuspicionRules.check(track("Corcovado", 200), video("Corcovado", 205)));
    }

    @Test
    void longerByMoreThanFiveSecondsIsSuspect() {
        List<String> reasons = SuspicionRules.check(track("Corcovado", 200), video("Corcovado", 206));

        assertEquals(List.of("duração diferente: Spotify 3:20, vídeo 3:26 (+6s)"), reasons);
    }

    @Test
    void shorterByMoreThanFiveSecondsIsSuspect() {
        List<String> reasons = SuspicionRules.check(track("Corcovado", 200), video("Corcovado", 150));

        assertEquals(List.of("duração diferente: Spotify 3:20, vídeo 2:30 (-50s)"), reasons);
    }

    @Test
    void ignoresFractionsOfASecondFromTheMp3() {
        Track track = track("Corcovado", 200);
        VideoInfo video = new VideoInfo(URL, "Corcovado", Duration.ofMillis(205_900));

        assertEquals(List.of(), SuspicionRules.check(track, video));
    }

    @ParameterizedTest
    @ValueSource(strings = {"live", "ao vivo", "remix", "cover", "karaoke", "sped up"})
    void keywordInTheVideoTitleIsSuspect(String keyword) {
        List<String> reasons = SuspicionRules.check(track("Corcovado", 200), video("Corcovado (" + keyword + ")", 200));

        assertEquals(List.of("título do vídeo tem \"%s\": Corcovado (%s)".formatted(keyword, keyword)), reasons);
    }

    @Test
    void keywordsIgnoreCaseAndAccents() {
        assertEquals(1, SuspicionRules.check(track("Corcovado", 200), video("Corcovado AO VIVO", 200)).size());
        assertEquals(1, SuspicionRules.check(track("Corcovado", 200), video("Corcovado - Karaokê", 200)).size());
    }

    @Test
    void keywordAlsoInTheSpotifyTitleIsExpected() {
        assertEquals(List.of(),
                SuspicionRules.check(track("Corcovado (Ao Vivo)", 200), video("Corcovado (Ao Vivo)", 200)));
    }

    @Test
    void keywordsMatchOnlyWholeWords() {
        assertEquals(List.of(), SuspicionRules.check(track("Alive", 200), video("Alive - Oliveira", 200)));
        assertEquals(List.of(), SuspicionRules.check(track("Discover", 200), video("Discovery", 200)));
    }

    @Test
    void reportsEveryReason() {
        List<String> reasons = SuspicionRules.check(track("Corcovado", 200), video("Corcovado (Live)", 260));

        assertEquals(2, reasons.size());
    }

    @Test
    void unknownVideoTitleOnlyChecksTheDuration() {
        VideoInfo noTitle = new VideoInfo(URL, null, Duration.ofSeconds(200));

        assertEquals(List.of(), SuspicionRules.check(track("Corcovado", 200), noTitle));
    }

    private static Track track(String title, int seconds) {
        return new Track("id", title, List.of("Elis Regina"), Duration.ofSeconds(seconds),
                "https://open.spotify.com/track/id", "Album", "Elis Regina");
    }

    private static VideoInfo video(String title, int seconds) {
        return new VideoInfo(URL, title, Duration.ofSeconds(seconds));
    }
}
