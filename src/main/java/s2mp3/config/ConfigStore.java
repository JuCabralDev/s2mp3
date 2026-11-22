package s2mp3.config;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;

/** Lê e grava a {@link AppConfig} num arquivo {@code .properties}. */
public class ConfigStore {

    static final String CLIENT_ID = "spotify.client-id";
    static final String CLIENT_SECRET = "spotify.client-secret";
    static final String LIBRARY_DIR = "library.dir";
    static final String USB_DIR = "usb.dir";

    private static final Set<PosixFilePermission> OWNER_ONLY = PosixFilePermissions.fromString("rw-------");

    private final Path file;
    private final Path home;

    /**
     * @param file arquivo de configuração
     * @param home diretório home do usuário, usado para expandir {@code ~} e para o padrão da biblioteca
     */
    public ConfigStore(Path file, Path home) {
        this.file = file;
        this.home = home;
    }

    /** Store no local padrão, de acordo com o ambiente real. */
    public static ConfigStore forCurrentUser() {
        Path home = Path.of(System.getProperty("user.home"));
        return new ConfigStore(defaultLocation(System.getenv(), home), home);
    }

    /** {@code $XDG_CONFIG_HOME/s2mp3/config.properties}, ou {@code ~/.config/...} se a variável não existir. */
    public static Path defaultLocation(Map<String, String> env, Path home) {
        String xdg = env.get("XDG_CONFIG_HOME");
        Path base = (xdg == null || xdg.isBlank()) ? home.resolve(".config") : Path.of(xdg);
        return base.resolve("s2mp3").resolve("config.properties");
    }

    public Path file() {
        return file;
    }

    /**
     * @return vazio se o arquivo ainda não existe (primeira execução)
     * @throws InvalidConfigException se faltar alguma chave obrigatória
     */
    public Optional<AppConfig> load() {
        if (Files.notExists(file)) {
            return Optional.empty();
        }

        Properties props = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            props.load(reader);
        } catch (IOException e) {
            throw new InvalidConfigException("Não consegui ler " + file, e);
        }

        List<String> missing = new ArrayList<>();
        String clientId = required(props, CLIENT_ID, missing);
        String clientSecret = required(props, CLIENT_SECRET, missing);
        if (!missing.isEmpty()) {
            throw new InvalidConfigException("Faltando em %s: %s".formatted(file, String.join(", ", missing)));
        }

        Path libraryDir = optional(props, LIBRARY_DIR).map(p -> expand(p, home)).orElse(defaultLibrary(home));
        Optional<Path> usbDir = optional(props, USB_DIR).map(p -> expand(p, home));

        return Optional.of(new AppConfig(clientId, clientSecret, libraryDir, usbDir));
    }

    /** Grava a configuração com permissão {@code 600}, porque o arquivo contém o segredo do Spotify. */
    public void save(AppConfig config) {
        Properties props = new Properties();
        props.setProperty(CLIENT_ID, config.clientId());
        props.setProperty(CLIENT_SECRET, config.clientSecret());
        props.setProperty(LIBRARY_DIR, config.libraryDir().toString());
        config.usbDir().ifPresent(usb -> props.setProperty(USB_DIR, usb.toString()));

        try {
            Files.createDirectories(file.getParent());
            if (Files.notExists(file)) {
                Files.createFile(file, PosixFilePermissions.asFileAttribute(OWNER_ONLY));
            } else {
                Files.setPosixFilePermissions(file, OWNER_ONLY);
            }
            try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                props.store(writer, "s2mp3 - não versionar: contém o segredo do Spotify");
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Não consegui gravar " + file, e);
        }
    }

    private static String required(Properties props, String key, List<String> missing) {
        Optional<String> value = optional(props, key);
        if (value.isEmpty()) {
            missing.add(key);
        }
        return value.orElse(null);
    }

    private static Optional<String> optional(Properties props, String key) {
        return Optional.ofNullable(props.getProperty(key)).map(String::strip).filter(v -> !v.isEmpty());
    }

    static Path defaultLibrary(Path home) {
        return home.resolve("Music/carro");
    }

    /** Expande {@code ~} para o home do usuário. */
    static Path expand(String path, Path home) {
        if (path.equals("~")) {
            return home;
        }
        if (path.startsWith("~/")) {
            return home.resolve(path.substring(2));
        }
        return Path.of(path);
    }
}
