package s2mp3.library;

import s2mp3.download.Track;

import java.nio.file.Path;
import java.util.List;

/**
 * Resumo de uma importação, para mostrar no log.
 *
 * @param paused {@code true} se parou no meio a pedido (o resto é baixado da próxima vez)
 */
public record ImportResult(Path folder, List<Track> downloaded, int alreadyDownloaded, List<Track> failed,
                           List<Manifest.Entry> removedFromList, boolean paused) {

    public ImportResult {
        downloaded = List.copyOf(downloaded);
        failed = List.copyOf(failed);
        removedFromList = List.copyOf(removedFromList);
    }
}
