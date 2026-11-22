package s2mp3.ui;

import org.junit.jupiter.api.Test;
import s2mp3.download.SpotifyLink;
import s2mp3.download.Track;
import s2mp3.library.ImportListener;
import s2mp3.library.ImportListener.Row;
import s2mp3.library.ImportListener.Status;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static s2mp3.ui.QueueModel.State.*;

class QueueModelTest {

    static final Track A = track("a", "Maré baixa", 222);
    static final Track B = track("b", "Café às seis", 245);
    static final Track C = track("c", "Dunas em loop", 177);
    static final Track D = track("d", "Rua sem saída", 252);

    @Test
    void startsEmpty() {
        QueueModel model = new QueueModel();

        assertTrue(model.rows().isEmpty());
        assertEquals("", model.meta());
    }

    @Test
    void loadedListShowsWhatWasAlreadyThereAndWhatIsQueued() {
        QueueModel model = loaded();

        assertEquals(List.of(ALREADY, SUSPECT, QUEUED, QUEUED), states(model));
        assertEquals("Rock", model.name());
        assertEquals("playlist, 4 faixas, 15 min", model.meta());
        assertEquals("01", model.rows().getFirst().number());
        assertEquals("3:42", model.rows().getFirst().duration());
        assertEquals("Vila Lunar, Ana Brisa", model.rows().getFirst().artists());
    }

    @Test
    void followsBatchesAndTracks() {
        QueueModel model = loaded();

        model.batchStarted(List.of(C, D));
        assertEquals(List.of(ALREADY, SUSPECT, DOWNLOADING, DOWNLOADING), states(model));

        model.trackDownloaded(C, "03 - x.mp3", 9_600_000, List.of());
        model.trackFailed(D);
        assertEquals(List.of(ALREADY, SUSPECT, DONE, FAILED), states(model));
    }

    @Test
    void downloadedTrackWithSuspicionsIsSuspect() {
        QueueModel model = loaded();

        model.trackDownloaded(C, "03 - x.mp3", 1, List.of("duração diferente"));

        assertEquals(SUSPECT, model.rows().get(2).state());
    }

    @Test
    void statusTextsFollowTheDesignStyle() {
        assertEquals("[ok] pronta", QueueModel.statusText(DONE, false));
        assertEquals("[ok] já tinha", QueueModel.statusText(ALREADY, false));
        assertEquals("[>>] baixando", QueueModel.statusText(DOWNLOADING, false));
        assertEquals("[..] na fila", QueueModel.statusText(QUEUED, false));
        assertEquals("[||] pausada", QueueModel.statusText(QUEUED, true));
        assertEquals("[!!] falhou", QueueModel.statusText(FAILED, false));
        assertEquals("[??] suspeita", QueueModel.statusText(SUSPECT, false));
    }

    @Test
    void summaryCountsAndSavedMegabytes() {
        QueueModel model = loaded();
        model.batchStarted(List.of(C, D));
        model.trackDownloaded(C, "03 - x.mp3", 9_600_000, List.of());

        assertEquals(new QueueModel.Counts(3, 1, 0, 0, 1), model.counts());
        assertEquals("3 prontas, 1 baixando, 1 suspeita", model.summary());
        assertEquals("3/4 prontas", model.progress());
        assertEquals("9.6 MB salvos", model.saved());
    }

    @Test
    void summaryPartsCarryTheirStateForColoring() {
        QueueModel model = loaded();
        model.trackFailed(D);

        assertEquals(List.of(new QueueModel.Part(DONE, "2 prontas"), new QueueModel.Part(QUEUED, "1 na fila"),
                new QueueModel.Part(FAILED, "1 com erro"), new QueueModel.Part(SUSPECT, "1 suspeita")),
                model.summaryParts());
    }

    @Test
    void summaryBlocksAreProportionalAndAlwaysFillTheWidth() {
        QueueModel model = loaded(); // 1 já tinha, 1 suspeita, 2 na fila
        model.trackFailed(D);

        List<QueueModel.Segment> blocks = model.blocks(24);

        assertEquals(24, blocks.stream().mapToInt(QueueModel.Segment::size).sum());
        assertEquals(List.of(new QueueModel.Segment(DONE, 6), new QueueModel.Segment(QUEUED, 6),
                new QueueModel.Segment(FAILED, 6), new QueueModel.Segment(SUSPECT, 6)), blocks);
    }

    @Test
    void albumAndSingleTrackMeta() {
        QueueModel model = new QueueModel();
        model.load(new ImportListener.ListInfo(SpotifyLink.Kind.ALBUM, "Elis & Tom", Path.of("/m/x"),
                List.of(new Row(A, 1, Status.QUEUED, List.of()))));
        assertEquals("álbum, 1 faixa, 4 min", model.meta());

        model.load(new ImportListener.ListInfo(SpotifyLink.Kind.TRACK, "Avulsas", Path.of("/m/Avulsas"),
                List.of(new Row(A, 7, Status.QUEUED, List.of()))));
        assertEquals("faixa avulsa, 4 min", model.meta());
    }

    @Test
    void positionInTheQueueOfLinksGoesInTheMeta() {
        QueueModel model = loaded();

        model.setQueuePosition(2, 3);

        assertEquals("playlist, 4 faixas, 15 min · link 2 de 3", model.meta());
    }

    private static QueueModel loaded() {
        QueueModel model = new QueueModel();
        model.load(new ImportListener.ListInfo(SpotifyLink.Kind.PLAYLIST, "Rock", Path.of("/m/Rock"), List.of(
                new Row(A, 1, Status.DONE, List.of()),
                new Row(B, 2, Status.DONE, List.of("título do vídeo tem \"ao vivo\"")),
                new Row(C, 3, Status.QUEUED, List.of()),
                new Row(D, 4, Status.QUEUED, List.of()))));
        return model;
    }

    private static List<QueueModel.State> states(QueueModel model) {
        return model.rows().stream().map(QueueModel.TrackRow::state).toList();
    }

    private static Track track(String id, String title, int seconds) {
        return new Track(id, title, List.of("Vila Lunar", "Ana Brisa"), Duration.ofSeconds(seconds),
                "https://open.spotify.com/track/" + id, "Album", "Vila Lunar");
    }
}
