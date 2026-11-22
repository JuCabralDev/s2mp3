package s2mp3.library;

import org.junit.jupiter.api.Test;
import s2mp3.download.Track;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class SyncPlannerTest {

    static final String SOURCE = "https://open.spotify.com/playlist/p";

    @Test
    void firstSyncNumbersEveryTrackInListOrder() {
        SyncPlanner.Plan plan = SyncPlanner.plan(Optional.empty(), SOURCE, "Rock", tracks("a", "b", "c"));

        assertEquals(List.of(1, 2, 3), numbers(plan));
        assertEquals(List.of("a", "b", "c"), plannedIds(plan));
        assertEquals(0, plan.alreadyDownloaded());
        assertEquals(2, plan.manifest().digits());
        assertEquals(SOURCE, plan.manifest().source());
        assertEquals("Rock", plan.manifest().name());
    }

    @Test
    void digitsGrowWithBigLists() {
        List<Track> many = java.util.stream.IntStream.range(0, 150).mapToObj(i -> track("t" + i)).toList();

        assertEquals(3, SyncPlanner.plan(Optional.empty(), SOURCE, "Big", many).manifest().digits());
    }

    @Test
    void laterSyncOnlyPlansNewTracksWithTheNextNumbers() {
        Manifest existing = manifest(entry("a", 1), entry("b", 2));

        SyncPlanner.Plan plan = SyncPlanner.plan(Optional.of(existing), SOURCE, "Rock", tracks("a", "b", "x", "y"));

        assertEquals(List.of("x", "y"), plannedIds(plan));
        assertEquals(List.of(3, 4), numbers(plan));
        assertEquals(2, plan.alreadyDownloaded());
    }

    @Test
    void numbersNeverChangeEvenWhenTracksAreRemovedFromTheMiddle() {
        Manifest existing = manifest(entry("a", 1), entry("b", 2), entry("c", 3));

        SyncPlanner.Plan plan = SyncPlanner.plan(Optional.of(existing), SOURCE, "Rock", tracks("a", "c", "new"));

        assertEquals(List.of(4), numbers(plan));
        assertEquals(List.of("b"), plan.removedFromList().stream().map(Manifest.Entry::id).toList());
    }

    @Test
    void keepsTheDigitsChosenOnTheFirstSync() {
        Manifest existing = new Manifest(SOURCE, "Rock", 3, List.of(entry("a", 1)));

        assertEquals(3, SyncPlanner.plan(Optional.of(existing), SOURCE, "Rock", tracks("a", "b")).manifest().digits());
    }

    @Test
    void newTracksAreReservedInTheManifestBeforeDownloading() {
        SyncPlanner.Plan plan = SyncPlanner.plan(Optional.empty(), SOURCE, "Rock", tracks("a", "b"));

        assertEquals(List.of("a", "b"), plan.manifest().tracks().stream().map(Manifest.Entry::id).toList());
        assertEquals(List.of(1, 2), plan.manifest().tracks().stream().map(Manifest.Entry::number).toList());
        assertTrue(plan.manifest().tracks().stream().allMatch(Manifest.Entry::pending));
    }

    @Test
    void pendingTrackIsRetriedWithTheNumberItAlreadyHad() {
        Manifest existing = manifest(entry("a", 1), pending("b", 2), entry("c", 3));

        SyncPlanner.Plan plan = SyncPlanner.plan(Optional.of(existing), SOURCE, "Rock", tracks("a", "b", "c", "x"));

        assertEquals(List.of("b", "x"), plannedIds(plan));
        assertEquals(List.of(2, 4), numbers(plan));
        assertEquals(2, plan.alreadyDownloaded());
    }

    @Test
    void pendingTrackThatLeftTheListIsNotReportedAsRemoved() {
        Manifest existing = manifest(entry("a", 1), pending("b", 2));

        SyncPlanner.Plan plan = SyncPlanner.plan(Optional.of(existing), SOURCE, "Rock", tracks("a"));

        assertEquals(List.of(), plan.removedFromList());
        assertEquals(List.of(), plannedIds(plan));
    }

    @Test
    void ignoresDuplicatesInsideTheList() {
        SyncPlanner.Plan plan = SyncPlanner.plan(Optional.empty(), SOURCE, "Rock", tracks("a", "b", "a"));

        assertEquals(List.of("a", "b"), plannedIds(plan));
    }

    private static List<Integer> numbers(SyncPlanner.Plan plan) {
        return plan.toDownload().stream().map(SyncPlanner.NumberedTrack::number).toList();
    }

    private static List<String> plannedIds(SyncPlanner.Plan plan) {
        return plan.toDownload().stream().map(n -> n.track().id()).toList();
    }

    private static Manifest manifest(Manifest.Entry... entries) {
        return new Manifest(SOURCE, "Rock", 2, List.of(entries));
    }

    private static Manifest.Entry entry(String id, int number) {
        return new Manifest.Entry(id, number, "%02d - A - %s.mp3".formatted(number, id), id, List.of("A"), null, List.of());
    }

    /** Falhou no download: número reservado, sem arquivo. */
    private static Manifest.Entry pending(String id, int number) {
        return new Manifest.Entry(id, number, null, id, List.of("A"), null, List.of());
    }

    private static List<Track> tracks(String... ids) {
        return java.util.Arrays.stream(ids).map(SyncPlannerTest::track).toList();
    }

    static Track track(String id) {
        return new Track(id, "Titulo " + id, List.of("A"), Duration.ofSeconds(100), "https://open.spotify.com/track/" + id,
                "Album", "A");
    }
}
