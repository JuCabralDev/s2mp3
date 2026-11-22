package s2mp3.library;

import s2mp3.download.Track;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Compara a lista do Spotify com o manifesto e decide o que baixar e com qual número. Lógica pura. */
public final class SyncPlanner {

    private SyncPlanner() {
    }

    public record NumberedTrack(Track track, int number) {
    }

    /**
     * @param manifest          manifesto atualizado com source/name e as faixas novas já reservadas (pendentes)
     * @param toDownload        faixas novas, na ordem da lista, já com o número atribuído
     * @param alreadyDownloaded faixas da lista que já estavam no manifesto
     * @param removedFromList   faixas do manifesto que saíram da lista (não são apagadas)
     */
    public record Plan(Manifest manifest, List<NumberedTrack> toDownload, int alreadyDownloaded,
                       List<Manifest.Entry> removedFromList) {
    }

    public static Plan plan(Optional<Manifest> existing, String source, String name, List<Track> tracks) {
        Manifest manifest = existing
                .map(m -> new Manifest(source, name, m.digits(), m.tracks()))
                .orElseGet(() -> new Manifest(source, name, FileNamer.digitsFor(tracks.size()), List.of()));

        Map<String, Manifest.Entry> known = new HashMap<>();
        manifest.tracks().forEach(e -> known.put(e.id(), e));

        Set<String> seen = new HashSet<>();
        List<NumberedTrack> toDownload = new ArrayList<>();
        int already = 0;
        int next = manifest.lastNumber() + 1;
        for (Track track : tracks) {
            if (!seen.add(track.id())) {
                continue; // a mesma música duas vezes na playlist
            }
            Manifest.Entry entry = known.get(track.id());
            if (entry == null) {
                int number = next++;
                // Reserva o número já agora: se o download falhar, a próxima tentativa usa o mesmo.
                manifest = manifest.withEntry(
                        new Manifest.Entry(track.id(), number, null, track.title(), track.artists(), null, List.of()));
                toDownload.add(new NumberedTrack(track, number));
            } else if (entry.pending()) {
                toDownload.add(new NumberedTrack(track, entry.number()));
            } else {
                already++;
            }
        }

        // Só interessa avisar do que tem arquivo; uma reserva que saiu da lista não tem nada para apagar.
        List<Manifest.Entry> removed = manifest.tracks().stream()
                .filter(e -> !e.pending() && !seen.contains(e.id()))
                .toList();
        return new Plan(manifest, toDownload, already, removed);
    }
}
