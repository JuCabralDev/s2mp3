package s2mp3.library;

import s2mp3.download.SpotifyLink;
import s2mp3.download.Track;

import java.nio.file.Path;
import java.util.List;

/**
 * Acompanha uma importação faixa a faixa (para a tabela da janela). Os métodos são chamados
 * na thread do download, não na do Swing.
 */
public interface ImportListener {

    ImportListener NONE = new ImportListener() {
    };

    enum Status { DONE, QUEUED }

    /**
     * Uma faixa da lista, já com o número dela.
     *
     * @param status     {@code DONE} se já estava baixada; {@code QUEUED} se vai ser baixada agora
     * @param suspicions suspeitas guardadas no manifesto (só para as já baixadas)
     */
    record Row(Track track, int number, Status status, List<String> suspicions) {

        public Row {
            suspicions = List.copyOf(suspicions);
        }
    }

    /** A lista lida e comparada com o manifesto, na ordem da playlist/álbum. */
    record ListInfo(SpotifyLink.Kind kind, String name, Path folder, List<Row> rows) {

        public ListInfo {
            rows = List.copyOf(rows);
        }
    }

    default void listReady(ListInfo info) {
    }

    default void batchStarted(List<Track> tracks) {
    }

    default void trackDownloaded(Track track, String fileName, long bytes, List<String> suspicions) {
    }

    default void trackFailed(Track track) {
    }

    /** Consultado entre um lote e outro: {@code true} pausa depois do lote atual. */
    default boolean stopRequested() {
        return false;
    }
}
