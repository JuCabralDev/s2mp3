package s2mp3.library;

import s2mp3.download.Track;

import java.nio.file.Path;
import java.util.List;

/** Resumo de uma importação, para mostrar no log. */
public record ImportResult(Path folder, List<Track> downloaded, int alreadyDownloaded, List<Track> failed,
                           List<Manifest.Entry> removedFromList) {

    public ImportResult {
        downloaded = List.copyOf(downloaded);
        failed = List.copyOf(failed);
        removedFromList = List.copyOf(removedFromList);
    }
}
