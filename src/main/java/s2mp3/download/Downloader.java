package s2mp3.download;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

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

    /**
     * Baixa uma faixa a partir de um vídeo escolhido à mão (correção de faixa suspeita ou que
     * falhou), com os metadados da faixa no Spotify.
     *
     * @return o MP3 dentro de {@code workDir}, ou vazio se não deu para baixar
     */
    Optional<Path> downloadFromVideo(String trackId, String videoUrl, Path workDir);
}
