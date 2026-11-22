package s2mp3.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;
import static s2mp3.ui.LogLine.Kind.*;

class LogLineTest {

    @Test
    void downloadedTrackIsSuccess() {
        assertEquals(SUCCESS, LogLine.app("Pronto: 01 - Elis Regina - Aguas De Marco.mp3"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Copiado: Rock/01 - A - Um.mp3", "Corrigida: 02 - B - Dois.mp3",
            "Marcada como certa: 02 - B - Dois.mp3"})
    void copiedAndFixedTracksAreSuccess(String line) {
        assertEquals(SUCCESS, LogLine.app(line));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "⚠ SUSPEITA: 02 - Banda - Dois.mp3",
            "    título do vídeo tem \"ao vivo\": Dois (Ao Vivo)",
            "Pronto: 01 - A - B.mp3 (não consegui conferir se o vídeo é o certo)",
            "Não consegui executar yt-dlp para conferir as faixas: No such file"})
    void suspectsAndUncheckedTracksAreWarnings(String line) {
        assertEquals(WARNING, LogLine.app(line));
    }

    @ParameterizedTest
    @ValueSource(strings = {"  falhou: Danado do Recife - Xota, Agua, Xau, Bom Dia", "Erro: Link não suportado: \"banana\""})
    void failuresAreErrors(String line) {
        assertEquals(ERROR, LogLine.app(line));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Buscando no Spotify: https://open.spotify.com/album/x", "Concluído: 1 baixadas, 0 falharam",
            "── [1/2] https://open.spotify.com/album/x"})
    void milestonesAreHeadings(String line) {
        assertEquals(HEADING, LogLine.app(line));
    }

    @Test
    void anythingElseFromTheAppIsNormal() {
        assertEquals(NORMAL, LogLine.app("Rock: 2 novas, 7 já baixadas"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Processing query: https://open.spotify.com/track/x", "1/2 complete",
            "Elis Regina - Águas De Março: Downloading"})
    void toolOutputIsMuted(String line) {
        assertEquals(MUTED, LogLine.tool(line));
    }

    @ParameterizedTest
    @ValueSource(strings = {"AudioProviderError: YT-DLP download error -", "ERROR: [youtube] x: Sign in to confirm your age"})
    void toolErrorsStandOut(String line) {
        assertEquals(ERROR, LogLine.tool(line));
    }
}
