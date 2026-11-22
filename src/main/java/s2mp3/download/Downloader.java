package s2mp3.download;

import java.nio.file.Path;
import java.util.List;

/**
 * Busca metadados e baixa áudio. Hoje é o {@link SpotdlDownloader}; se o spotdl quebrar,
 * dá para trocar por outra implementação sem mexer no resto do app.
 */
public interface Downloader {

    /** Faixas de um link de faixa, playlist ou álbum, na ordem da lista. */
    List<Track> fetchTracks(String spotifyUrl);

    /**
     * Baixa a faixa como MP3 dentro de {@code workDir}.
     *
     * @return o arquivo baixado
     */
    Path download(Track track, Path workDir);
}
