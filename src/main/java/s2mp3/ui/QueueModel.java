package s2mp3.ui;

import s2mp3.download.SpotifyLink;
import s2mp3.download.Track;
import s2mp3.library.ImportListener;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Estado da tabela de faixas da janela: o que está na fila, baixando, pronto ou com problema.
 * Alimentado pelos eventos do {@link ImportListener}. Só deve ser usado na thread do Swing.
 */
final class QueueModel {

    enum State { ALREADY, QUEUED, DOWNLOADING, DONE, SUSPECT, FAILED }

    /** Uma linha da tabela, já formatada para mostrar. */
    record TrackRow(String id, int seed, String number, String title, String artists, String duration, State state) {

        TrackRow withState(State newState) {
            return new TrackRow(id, seed, number, title, artists, duration, newState);
        }
    }

    /** @param ready faixas com arquivo (inclui as suspeitas, que também são contadas à parte) */
    record Counts(int ready, int downloading, int queued, int failed, int suspect) {
    }

    /** Um trecho da barra de resumo: {@code size} blocos da cor de {@code state}. */
    record Segment(State state, int size) {
    }

    /** Um pedaço do texto de resumo, com o estado que dá a cor dele. */
    record Part(State state, String text) {
    }

    private final List<TrackRow> rows = new ArrayList<>();
    private SpotifyLink.Kind kind;
    private String name = "";
    private Duration total = Duration.ZERO;
    private long savedBytes;
    private boolean paused;
    private int queuePosition;
    private int queueSize;

    void load(ImportListener.ListInfo info) {
        rows.clear();
        kind = info.kind();
        name = info.name() == null ? "" : info.name();
        total = Duration.ZERO;
        savedBytes = 0;
        paused = false;
        for (ImportListener.Row r : info.rows()) {
            Track t = r.track();
            State state = r.status() == ImportListener.Status.QUEUED ? State.QUEUED
                    : r.suspicions().isEmpty() ? State.ALREADY : State.SUSPECT;
            rows.add(new TrackRow(t.id(), r.number(), "%02d".formatted(r.number()), t.title(),
                    String.join(", ", t.artists()), minutesSeconds(t.duration()), state));
            total = total.plus(t.duration());
        }
    }

    void batchStarted(List<Track> tracks) {
        tracks.forEach(t -> set(t.id(), State.DOWNLOADING));
    }

    void trackDownloaded(Track track, String fileName, long bytes, List<String> suspicions) {
        set(track.id(), suspicions.isEmpty() ? State.DONE : State.SUSPECT);
        savedBytes += bytes;
    }

    void trackFailed(Track track) {
        set(track.id(), State.FAILED);
    }

    void setPaused(boolean paused) {
        this.paused = paused;
    }

    boolean paused() {
        return paused;
    }

    /** Posição na fila de links colados ({@code size} ≤ 1: não mostra). */
    void setQueuePosition(int position, int size) {
        this.queuePosition = position;
        this.queueSize = size;
    }

    List<TrackRow> rows() {
        return List.copyOf(rows);
    }

    String name() {
        return name;
    }

    /** Ex.: "playlist, 12 faixas, 47 min · link 2 de 3". */
    String meta() {
        if (kind == null) {
            return "";
        }
        long minutes = Math.round(total.toSeconds() / 60.0);
        String text = switch (kind) {
            case PLAYLIST -> "playlist, %s, %d min".formatted(plural(rows.size(), "faixa", "faixas"), minutes);
            case ALBUM -> "álbum, %s, %d min".formatted(plural(rows.size(), "faixa", "faixas"), minutes);
            case TRACK -> "faixa avulsa, %d min".formatted(minutes);
        };
        return queueSize > 1 ? text + " · link %d de %d".formatted(queuePosition, queueSize) : text;
    }

    Counts counts() {
        int ready = 0, downloading = 0, queued = 0, failed = 0, suspect = 0;
        for (TrackRow r : rows) {
            switch (r.state()) {
                case ALREADY, DONE -> ready++;
                case SUSPECT -> {
                    ready++;
                    suspect++;
                }
                case DOWNLOADING -> downloading++;
                case QUEUED -> queued++;
                case FAILED -> failed++;
            }
        }
        return new Counts(ready, downloading, queued, failed, suspect);
    }

    /** Ex.: "7 prontas, 1 baixando, 3 na fila, 1 com erro" (só o que não é zero). */
    String summary() {
        return String.join(", ", summaryParts().stream().map(Part::text).toList());
    }

    /** O resumo em pedaços, cada um com o estado que dá a cor dele na janela. */
    List<Part> summaryParts() {
        Counts c = counts();
        List<Part> parts = new ArrayList<>();
        parts.add(new Part(State.DONE, plural(c.ready(), "pronta", "prontas")));
        if (c.downloading() > 0) {
            parts.add(new Part(State.DOWNLOADING, c.downloading() + " baixando"));
        }
        if (c.queued() > 0) {
            parts.add(new Part(State.QUEUED, c.queued() + (paused ? " pausadas" : " na fila")));
        }
        if (c.failed() > 0) {
            parts.add(new Part(State.FAILED, c.failed() + " com erro"));
        }
        if (c.suspect() > 0) {
            parts.add(new Part(State.SUSPECT, plural(c.suspect(), "suspeita", "suspeitas")));
        }
        return parts;
    }

    /** Ex.: "7/12 prontas". */
    String progress() {
        return "%d/%d prontas".formatted(counts().ready(), rows.size());
    }

    /** Megabytes baixados nesta execução. */
    String saved() {
        return String.format(Locale.ROOT, "%.1f MB salvos", savedBytes / 1_000_000.0);
    }

    /**
     * Barra de resumo em {@code width} blocos, proporcional às contagens, na ordem prontas,
     * baixando, na fila, com erro, suspeitas. Soma sempre {@code width} (maiores restos).
     */
    List<Segment> blocks(int width) {
        Counts c = counts();
        State[] states = {State.DONE, State.DOWNLOADING, State.QUEUED, State.FAILED, State.SUSPECT};
        int[] counts = {c.ready() - c.suspect(), c.downloading(), c.queued(), c.failed(), c.suspect()};
        int total = rows.size();
        if (total == 0) {
            return List.of();
        }
        int[] sizes = new int[counts.length];
        double[] rest = new double[counts.length];
        int used = 0;
        for (int i = 0; i < counts.length; i++) {
            double exact = (double) counts[i] * width / total;
            sizes[i] = (int) exact;
            rest[i] = exact - sizes[i];
            used += sizes[i];
        }
        while (used < width) {
            int best = -1;
            for (int i = 0; i < counts.length; i++) {
                if (counts[i] > 0 && (best < 0 || rest[i] > rest[best])) {
                    best = i;
                }
            }
            sizes[best]++;
            rest[best] = -1;
            used++;
        }
        List<Segment> segments = new ArrayList<>();
        for (int i = 0; i < counts.length; i++) {
            if (sizes[i] > 0) {
                segments.add(new Segment(states[i], sizes[i]));
            }
        }
        return segments;
    }

    static String statusText(State state, boolean paused) {
        return switch (state) {
            case DONE -> "[ok] pronta";
            case ALREADY -> "[ok] já tinha";
            case DOWNLOADING -> "[>>] baixando";
            case QUEUED -> paused ? "[||] pausada" : "[..] na fila";
            case FAILED -> "[!!] falhou";
            case SUSPECT -> "[??] suspeita";
        };
    }

    private void set(String id, State state) {
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).id().equals(id)) {
                rows.set(i, rows.get(i).withState(state));
            }
        }
    }

    private static String plural(int n, String one, String many) {
        return n + " " + (n == 1 ? one : many);
    }

    private static String minutesSeconds(Duration d) {
        long s = d.toSeconds();
        return "%d:%02d".formatted(s / 60, s % 60);
    }
}
