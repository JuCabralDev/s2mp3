package s2mp3.download;

/** Falha ao buscar metadados ou baixar uma faixa. */
public class DownloadException extends RuntimeException {

    public DownloadException(String message) {
        super(message);
    }

    public DownloadException(String message, Throwable cause) {
        super(message, cause);
    }
}
