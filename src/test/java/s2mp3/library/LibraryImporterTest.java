package s2mp3.library;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import s2mp3.check.SourceInspector;
import s2mp3.check.VideoInfo;
import s2mp3.download.Downloader;
import s2mp3.download.SpotifyLink;
import s2mp3.download.Track;
import s2mp3.download.TrackList;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class LibraryImporterTest {

    static final String PLAYLIST = "https://open.spotify.com/playlist/7H3omy2eCd1CFL5YUeAW3v";
    static final String ALBUM = "https://open.spotify.com/album/3SE9n6EaVOJ81KA1KPLUWS";

    @TempDir
    Path library;

    FakeDownloader downloader;
    FakeInspector inspector;
    List<String> log;
    LibraryImporter importer;

    @BeforeEach
    void setUp() {
        downloader = new FakeDownloader();
        inspector = new FakeInspector();
        log = new ArrayList<>();
        importer = new LibraryImporter(downloader, inspector, library, log::add, 2);
    }

    @Test
    void listenerHearsTheWholeListWithNumbersBeforeDownloading() {
        downloader.lists.put(PLAYLIST, new TrackList("Rock", List.of(track("a", "Um"))));
        inspector.titles.put("a", "Um (Ao Vivo)");
        importer.importUrl(PLAYLIST);
        downloader.lists.put(PLAYLIST, new TrackList("Rock", List.of(track("a", "Um"), track("b", "Dois"))));
        RecordingListener listener = new RecordingListener();

        importer.importUrl(PLAYLIST, listener);

        ImportListener.ListInfo info = listener.info;
        assertEquals(SpotifyLink.Kind.PLAYLIST, info.kind());
        assertEquals("Rock", info.name());
        assertEquals(library.resolve("Rock"), info.folder());
        assertEquals(List.of("1 a DONE", "2 b QUEUED"), info.rows().stream()
                .map(r -> r.number() + " " + r.track().id() + " " + r.status()).toList());
        assertEquals(List.of("título do vídeo tem \"ao vivo\": Um (Ao Vivo)"), info.rows().getFirst().suspicions());
    }

    @Test
    void listenerHearsEachBatchAndEachTrack() {
        downloader.lists.put(PLAYLIST, new TrackList("Rock",
                List.of(track("a", "Um"), track("b", "Dois"), track("c", "Tres"))));
        downloader.failing.add("b");
        inspector.titles.put("c", "Tres (Remix)");
        RecordingListener listener = new RecordingListener();

        importer.importUrl(PLAYLIST, listener);

        assertEquals(List.of(
                "lote [a, b]",
                "baixada a 01 - Banda - Um.mp3 10 []",
                "falhou b",
                "lote [c]",
                "baixada c 03 - Banda - Tres.mp3 10 [título do vídeo tem \"remix\": Tres (Remix)]"), listener.events);
    }

    @Test
    void pausingStopsAfterTheCurrentBatchAndTheNextRunPicksUpWhereItStopped() {
        downloader.lists.put(PLAYLIST, new TrackList("Rock",
                List.of(track("a", "Um"), track("b", "Dois"), track("c", "Tres"))));
        RecordingListener listener = new RecordingListener();
        listener.stopAfterBatches = 1;

        ImportResult first = importer.importUrl(PLAYLIST, listener);

        assertTrue(first.paused());
        assertEquals(List.of("01 - Banda - Um.mp3", "02 - Banda - Dois.mp3"), mp3s(library.resolve("Rock")));

        downloader.downloaded.clear();
        ImportResult second = importer.importUrl(PLAYLIST);

        assertFalse(second.paused());
        assertEquals(List.of("c"), downloader.downloaded);
        assertEquals(List.of("01 - Banda - Um.mp3", "02 - Banda - Dois.mp3", "03 - Banda - Tres.mp3"),
                mp3s(library.resolve("Rock")));
    }

    @Test
    void suspectTracksAreHighlightedInTheLogAndListedInSuspeitasTxt() throws IOException {
        downloader.lists.put(PLAYLIST, new TrackList("Rock", List.of(track("a", "Um"), track("b", "Dois"))));
        inspector.titles.put("b", "Dois (Ao Vivo)");

        importer.importUrl(PLAYLIST);

        assertTrue(log.stream().anyMatch(l -> l.contains("SUSPEITA") && l.contains("02 - Banda - Dois.mp3")), log::toString);
        String report = Files.readString(library.resolve("Rock").resolve(LibraryImporter.SUSPECTS_FILE));
        assertTrue(report.contains("02 - Banda - Dois.mp3"), report);
        assertTrue(report.contains("título do vídeo tem \"ao vivo\": Dois (Ao Vivo)"), report);
        assertTrue(report.contains(FakeInspector.url("b")), report);
        assertFalse(report.contains("01 - Banda - Um.mp3"), report);
    }

    @Test
    void manifestRemembersTheVideoAndTheSuspicions() {
        downloader.lists.put(PLAYLIST, new TrackList("Rock", List.of(track("a", "Um"))));
        inspector.titles.put("a", "Um (Remix)");

        importer.importUrl(PLAYLIST);

        Manifest.Entry entry = ManifestStore.load(library.resolve("Rock")).orElseThrow().tracks().getFirst();
        assertEquals(FakeInspector.url("a"), entry.video());
        assertEquals(List.of("título do vídeo tem \"remix\": Um (Remix)"), entry.suspicions());
    }

    @Test
    void suspeitasTxtKeepsSuspectsFromEarlierRuns() throws IOException {
        downloader.lists.put(PLAYLIST, new TrackList("Rock", List.of(track("a", "Um"))));
        inspector.titles.put("a", "Um (Cover)");
        importer.importUrl(PLAYLIST);

        downloader.lists.put(PLAYLIST, new TrackList("Rock", List.of(track("a", "Um"), track("b", "Dois"))));
        importer.importUrl(PLAYLIST);

        String report = Files.readString(library.resolve("Rock").resolve(LibraryImporter.SUSPECTS_FILE));
        assertTrue(report.contains("01 - Banda - Um.mp3"), report);
    }

    @Test
    void suspectFileYouDeletedByHandLeavesTheReport() throws IOException {
        downloader.lists.put(PLAYLIST, new TrackList("Rock", List.of(track("a", "Um"))));
        inspector.titles.put("a", "Um (Cover)");
        importer.importUrl(PLAYLIST);

        Files.delete(library.resolve("Rock").resolve("01 - Banda - Um.mp3"));
        importer.importUrl(PLAYLIST);

        assertTrue(Files.notExists(library.resolve("Rock").resolve(LibraryImporter.SUSPECTS_FILE)));
    }

    @Test
    void noSuspectsMeansNoSuspeitasTxt() {
        downloader.lists.put(PLAYLIST, new TrackList("Rock", List.of(track("a", "Um"))));

        importer.importUrl(PLAYLIST);

        assertTrue(Files.notExists(library.resolve("Rock").resolve(LibraryImporter.SUSPECTS_FILE)));
    }

    @Test
    void trackThatCouldNotBeCheckedIsKeptWithAWarning() {
        downloader.lists.put(PLAYLIST, new TrackList("Rock", List.of(track("a", "Um"))));
        inspector.broken.add("a");

        ImportResult result = importer.importUrl(PLAYLIST);

        assertEquals(1, result.downloaded().size());
        assertEquals(List.of("01 - Banda - Um.mp3"), mp3s(library.resolve("Rock")));
        assertTrue(log.stream().anyMatch(l -> l.contains("não consegui conferir")), log::toString);
    }

    @Test
    void playlistGoesToAFolderNamedAfterItWithTracksNumberedInOrder() {
        downloader.lists.put(PLAYLIST, new TrackList("Rock BR 🎸", List.of(track("a", "Um"), track("b", "Dois"))));

        ImportResult result = importer.importUrl(PLAYLIST);

        Path folder = library.resolve("Rock BR");
        assertEquals(folder, result.folder());
        assertEquals(List.of("01 - Banda - Um.mp3", "02 - Banda - Dois.mp3"), mp3s(folder));
        assertEquals(2, result.downloaded().size());
        assertTrue(Files.exists(folder.resolve(ManifestStore.FILE_NAME)));
    }

    @Test
    void albumFolderIsArtistDashAlbum() {
        downloader.lists.put(ALBUM, new TrackList("Elis & Tom", List.of(
                new Track("x", "Águas De Março", List.of("Elis Regina"), Duration.ofSeconds(214), "u", "Elis & Tom", "Elis Regina"))));

        assertEquals(library.resolve("Elis Regina - Elis & Tom"), importer.importUrl(ALBUM).folder());
    }

    @Test
    void singleTracksGoToAvulsasWithIncreasingNumbers() {
        downloader.lists.put("https://open.spotify.com/track/aaaaaaaaaaaaaaaaaaaaaa", new TrackList(null, List.of(track("a", "Um"))));
        downloader.lists.put("https://open.spotify.com/track/bbbbbbbbbbbbbbbbbbbbbb", new TrackList(null, List.of(track("b", "Dois"))));

        importer.importUrl("https://open.spotify.com/track/aaaaaaaaaaaaaaaaaaaaaa");
        importer.importUrl("https://open.spotify.com/track/bbbbbbbbbbbbbbbbbbbbbb");

        assertEquals(List.of("01 - Banda - Um.mp3", "02 - Banda - Dois.mp3"), mp3s(library.resolve("Avulsas")));
    }

    @Test
    void secondRunDownloadsOnlyNewTracksWithTheNextNumber() {
        downloader.lists.put(PLAYLIST, new TrackList("Rock", List.of(track("a", "Um"), track("b", "Dois"))));
        importer.importUrl(PLAYLIST);
        downloader.downloaded.clear();

        downloader.lists.put(PLAYLIST, new TrackList("Rock", List.of(track("a", "Um"), track("b", "Dois"), track("c", "Tres"))));
        ImportResult result = importer.importUrl(PLAYLIST);

        assertEquals(List.of("c"), downloader.downloaded);
        assertEquals(2, result.alreadyDownloaded());
        assertEquals(List.of("01 - Banda - Um.mp3", "02 - Banda - Dois.mp3", "03 - Banda - Tres.mp3"), mp3s(library.resolve("Rock")));
    }

    @Test
    void tracksRemovedFromThePlaylistAreReportedButNeverDeleted() {
        downloader.lists.put(PLAYLIST, new TrackList("Rock", List.of(track("a", "Um"), track("b", "Dois"))));
        importer.importUrl(PLAYLIST);

        downloader.lists.put(PLAYLIST, new TrackList("Rock", List.of(track("a", "Um"))));
        ImportResult result = importer.importUrl(PLAYLIST);

        assertEquals(1, result.removedFromList().size());
        assertTrue(Files.exists(library.resolve("Rock/02 - Banda - Dois.mp3")));
    }

    @Test
    void aFileYouDeletedByHandIsNotDownloadedAgain() throws IOException {
        downloader.lists.put(PLAYLIST, new TrackList("Rock", List.of(track("a", "Um"), track("b", "Dois"))));
        importer.importUrl(PLAYLIST);
        Files.delete(library.resolve("Rock/02 - Banda - Dois.mp3"));
        downloader.downloaded.clear();

        importer.importUrl(PLAYLIST);

        assertEquals(List.of(), downloader.downloaded);
    }

    @Test
    void failedTracksAreRetriedOnTheNextRunKeepingTheirPlaceInTheList() {
        downloader.lists.put(PLAYLIST, new TrackList("Rock",
                List.of(track("a", "Um"), track("b", "Dois"), track("c", "Tres"))));
        downloader.failing.add("b");

        ImportResult first = importer.importUrl(PLAYLIST);
        assertEquals(List.of("b"), first.failed().stream().map(Track::id).toList());
        assertEquals(List.of("01 - Banda - Um.mp3", "03 - Banda - Tres.mp3"), mp3s(library.resolve("Rock")));

        downloader.failing.clear();
        downloader.downloaded.clear();
        importer.importUrl(PLAYLIST);

        assertEquals(List.of("b"), downloader.downloaded);
        assertEquals(List.of("01 - Banda - Um.mp3", "02 - Banda - Dois.mp3", "03 - Banda - Tres.mp3"),
                mp3s(library.resolve("Rock")));
    }

    @Test
    void downloadsInBatchesAndSavesProgressAfterEachBatch() {
        downloader.lists.put(PLAYLIST, new TrackList("Rock", List.of(track("a", "1"), track("b", "2"), track("c", "3"))));

        importer.importUrl(PLAYLIST);

        assertEquals(List.of(2, 1), downloader.batchSizes);
    }

    @Test
    void playlistNamedOnlyWithEmojisFallsBackToPlaylistPlusId() {
        downloader.lists.put(PLAYLIST, new TrackList("🍑", List.of(track("a", "Um"))));

        assertEquals(library.resolve("Playlist 7H3omy"), importer.importUrl(PLAYLIST).folder());
    }

    @Test
    void albumNamedOnlyWithEmojisFallsBackToAlbumPlusId() {
        downloader.lists.put(ALBUM, new TrackList("🔥🔥", List.of(track("a", "Um"))));

        assertEquals(library.resolve("Banda - Album 3SE9n6"), importer.importUrl(ALBUM).folder());
    }

    @Test
    void anotherPlaylistWithTheSameNameGetsItsOwnFolder() {
        String other = "https://open.spotify.com/playlist/0000000000000000000000";
        downloader.lists.put(PLAYLIST, new TrackList("Rock", List.of(track("a", "Um"))));
        downloader.lists.put(other, new TrackList("Rock", List.of(track("z", "Outra"))));

        importer.importUrl(PLAYLIST);
        ImportResult second = importer.importUrl(other);

        assertEquals(library.resolve("Rock - 000000"), second.folder());
        assertEquals(List.of("01 - Banda - Um.mp3"), mp3s(library.resolve("Rock")));
    }

    @Test
    void cleansLeftoverTemporaryFoldersFromAnInterruptedRun() throws IOException {
        Files.createDirectories(library.resolve("Rock/.s2mp3-123/lixo"));
        downloader.lists.put(PLAYLIST, new TrackList("Rock", List.of(track("a", "Um"))));

        importer.importUrl(PLAYLIST);

        try (Stream<Path> files = Files.list(library.resolve("Rock"))) {
            assertEquals(Set.of("01 - Banda - Um.mp3", ManifestStore.FILE_NAME),
                    Set.copyOf(files.map(p -> p.getFileName().toString()).toList()));
        }
    }

    @Test
    void rejectsUnsupportedLinksBeforeCallingTheDownloader() {
        assertThrows(IllegalArgumentException.class, () -> importer.importUrl("https://open.spotify.com/artist/x"));
        assertEquals(List.of(), downloader.fetched);
    }

    private static Track track(String id, String title) {
        return new Track(id, title, List.of("Banda"), Duration.ofSeconds(200), "https://open.spotify.com/track/" + id,
                "Album", "Banda");
    }

    private static List<String> mp3s(Path folder) {
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".mp3")).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Anota os eventos do importador como texto, para comparar fácil. */
    static class RecordingListener implements ImportListener {
        ImportListener.ListInfo info;
        final List<String> events = new ArrayList<>();
        int stopAfterBatches = Integer.MAX_VALUE;
        private int batches;

        @Override
        public void listReady(ListInfo info) {
            this.info = info;
        }

        @Override
        public void batchStarted(List<Track> tracks) {
            batches++;
            events.add("lote " + tracks.stream().map(Track::id).toList());
        }

        @Override
        public void trackDownloaded(Track track, String fileName, long bytes, List<String> suspicions) {
            events.add("baixada %s %s %d %s".formatted(track.id(), fileName, bytes, suspicions));
        }

        @Override
        public void trackFailed(Track track) {
            events.add("falhou " + track.id());
        }

        @Override
        public boolean stopRequested() {
            return batches >= stopAfterBatches;
        }
    }

    /** Finge o ffprobe/yt-dlp: por padrão o vídeo bate com a faixa (200 s, título sem nada estranho). */
    static class FakeInspector implements SourceInspector {
        final Map<String, String> titles = new HashMap<>();
        final Set<String> broken = new HashSet<>();

        static String url(String trackId) {
            return "https://music.youtube.com/watch?v=" + trackId;
        }

        @Override
        public Map<Path, VideoInfo> inspectAll(List<Path> files) {
            Map<Path, VideoInfo> result = new HashMap<>();
            for (Path file : files) {
                String id = file.getFileName().toString().replace(".mp3", "");
                if (!broken.contains(id)) {
                    result.put(file, new VideoInfo(url(id), titles.getOrDefault(id, "Video " + id), Duration.ofSeconds(200)));
                }
            }
            return result;
        }
    }

    /** Finge o spotdl: "baixa" arquivos de texto com o nome do id da faixa. */
    static class FakeDownloader implements Downloader {
        final Map<String, TrackList> lists = new HashMap<>();
        final Set<String> failing = new HashSet<>();
        final List<String> fetched = new ArrayList<>();
        final List<String> downloaded = new ArrayList<>();
        final List<Integer> batchSizes = new ArrayList<>();

        @Override
        public Optional<Path> downloadFromVideo(String trackId, String videoUrl, Path workDir) {
            throw new UnsupportedOperationException("não usado pelo LibraryImporter");
        }

        @Override
        public TrackList fetch(String spotifyUrl) {
            fetched.add(spotifyUrl);
            return lists.get(spotifyUrl);
        }

        @Override
        public Map<String, Path> downloadAll(List<Track> tracks, Path workDir) {
            batchSizes.add(tracks.size());
            Map<String, Path> files = new HashMap<>();
            for (Track t : tracks) {
                if (failing.contains(t.id())) {
                    continue;
                }
                downloaded.add(t.id());
                try {
                    files.put(t.id(), Files.writeString(workDir.resolve(t.id() + ".mp3"), "audio de " + t.id()));
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
            return files;
        }
    }
}
