package s2mp3.check;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class MediaInspectorTest {

    /** Saída real do ffprobe para um MP3 baixado pelo spotdl (só os campos que importam). */
    static final String FFPROBE = """
            {
                "format": {
                    "filename": "05 - Anderson Neiff, Mano Cheffe - Tua Ex E uma Delicia.mp3",
                    "duration": "197.425813",
                    "tags": {
                        "title": "Tua Ex É uma Delícia",
                        "comment": "https://music.youtube.com/watch?v=FTv7pSNKVB8",
                        "encoder": "Lavf63.1.102"
                    }
                }
            }""";

    @Test
    void readsDurationAndVideoLinkFromFfprobe() {
        MediaInspector.Probe probe = MediaInspector.parseProbe(FFPROBE).orElseThrow();

        assertEquals(Duration.ofMillis(197_425), probe.duration());
        assertEquals("https://music.youtube.com/watch?v=FTv7pSNKVB8", probe.videoUrl());
    }

    @Test
    void mp3WithoutTheCommentTagStillHasADuration() {
        Optional<MediaInspector.Probe> probe = MediaInspector.parseProbe("""
                {"format": {"duration": "200.0", "tags": {"title": "X"}}}""");

        assertEquals(Duration.ofSeconds(200), probe.orElseThrow().duration());
        assertNull(probe.orElseThrow().videoUrl());
    }

    @Test
    void unreadableFfprobeOutputIsEmpty() {
        assertEquals(Optional.empty(), MediaInspector.parseProbe(""));
        assertEquals(Optional.empty(), MediaInspector.parseProbe("{\"format\": {}}"));
    }

    @Test
    void readsVideoTitlesPrintedByYtDlp() {
        Map<String, String> titles = MediaInspector.parseTitles("""
                FTv7pSNKVB8\tTua Ex É uma Delícia
                uq7djtFFK8I\tO Faixa Branca (Ao Vivo)
                """);

        assertEquals(Map.of("FTv7pSNKVB8", "Tua Ex É uma Delícia", "uq7djtFFK8I", "O Faixa Branca (Ao Vivo)"), titles);
    }

    @Test
    void extractsTheVideoIdFromYoutubeLinks() {
        assertEquals("FTv7pSNKVB8", MediaInspector.videoId("https://music.youtube.com/watch?v=FTv7pSNKVB8"));
        assertEquals("FTv7pSNKVB8", MediaInspector.videoId("https://www.youtube.com/watch?v=FTv7pSNKVB8&list=PL1"));
        assertEquals("FTv7pSNKVB8", MediaInspector.videoId("https://youtu.be/FTv7pSNKVB8"));
        assertNull(MediaInspector.videoId("https://example.com/whatever"));
        assertNull(MediaInspector.videoId(null));
    }

    @Test
    void ytDlpOnlyPrintsIdAndTitleWithoutDownloading() {
        List<String> args = MediaInspector.ytDlpCommand(List.of("https://music.youtube.com/watch?v=a",
                "https://music.youtube.com/watch?v=b"));

        assertEquals("yt-dlp", args.getFirst());
        assertTrue(args.contains("--skip-download"));
        int print = args.indexOf("--print");
        assertEquals("%(id)s\t%(title)s", args.get(print + 1));
        assertEquals(List.of("https://music.youtube.com/watch?v=a", "https://music.youtube.com/watch?v=b"),
                args.subList(args.size() - 2, args.size()));
    }
}
