package s2mp3.download;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Busca metadados e baixa áudio. Hoje é o {@link SpotdlDownloader}; se o spotdl quebrar,
 * dá para trocar por outra implementação sem mexer no resto do app.
 */
public interface Downloader {

    /** Faixas de um link de faixa, playlist ou álbum, na ordem da lista. */
    TrackList fetch(String spotifyUrl);

    /**
     * Baixa as faixas como MP3 dentro de {@code workDir}.
     *
     * @return id da faixa → arquivo baixado. Faixas que falharam simplesmente não aparecem.
     */
    Map<String, Path> downloadAll(List<Track> tracks, Path workDir);
}
