package s2mp3.check;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Descobre de qual vídeo veio cada MP3 baixado, para conferir com {@link SuspicionRules}. */
public interface SourceInspector {

    /** @return arquivo → vídeo. Arquivos que não deu para conferir simplesmente não aparecem. */
    Map<Path, VideoInfo> inspectAll(List<Path> files);
}
