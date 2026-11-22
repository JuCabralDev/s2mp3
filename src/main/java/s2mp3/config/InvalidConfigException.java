package s2mp3.config;

/** O arquivo de configuração existe, mas está incompleto ou ilegível. */
public class InvalidConfigException extends RuntimeException {

    public InvalidConfigException(String message) {
        super(message);
    }

    public InvalidConfigException(String message, Throwable cause) {
        super(message, cause);
    }
}
