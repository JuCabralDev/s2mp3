package s2mp3.config;

import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

/** Configuração do app: credenciais do Spotify e onde ficam as músicas. */
public record AppConfig(String clientId, String clientSecret, Path libraryDir, Optional<Path> usbDir) {

    public AppConfig {
        Objects.requireNonNull(clientId, "clientId");
        Objects.requireNonNull(clientSecret, "clientSecret");
        Objects.requireNonNull(libraryDir, "libraryDir");
        Objects.requireNonNull(usbDir, "usbDir");
    }

    /** Não imprime o segredo em logs. */
    @Override
    public String toString() {
        return "AppConfig[clientId=%s, clientSecret=***, libraryDir=%s, usbDir=%s]"
                .formatted(clientId, libraryDir, usbDir.map(Path::toString).orElse("-"));
    }
}
