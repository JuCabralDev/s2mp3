package s2mp3.check;

import java.time.Duration;

/**
 * O que de fato foi baixado para uma faixa.
 *
 * @param url      link do vídeo no YouTube
 * @param title    título do vídeo, ou {@code null} se não deu para descobrir
 * @param duration duração do MP3 baixado
 */
public record VideoInfo(String url, String title, Duration duration) {
}
