package s2mp3.config;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/** Valida o que foi digitado na janela de primeira execução. */
public final class ConfigForm {

    /** Client ID e Client Secret do Spotify: 32 caracteres hexadecimais. */
    private static final Pattern CREDENTIAL = Pattern.compile("[0-9a-fA-F]{32}");

    /**
     * @param config a configuração pronta, ou {@code null} se houver erros
     * @param errors mensagens para mostrar na janela, na ordem dos campos
     */
    public record Result(AppConfig config, List<String> errors) {

        public Result {
            errors = List.copyOf(errors);
        }
    }

    private ConfigForm() {
    }

    public static Result check(String clientId, String clientSecret, String libraryDir, Path home) {
        String id = strip(clientId);
        String secret = strip(clientSecret);
        String library = strip(libraryDir);

        List<String> errors = new ArrayList<>();
        checkCredential(id, "Client ID", errors);
        checkCredential(secret, "Client Secret", errors);
        if (!errors.isEmpty()) {
            return new Result(null, errors);
        }

        Path dir = library.isEmpty() ? ConfigStore.defaultLibrary(home) : ConfigStore.expand(library, home);
        return new Result(new AppConfig(id, secret, dir, Optional.empty()), List.of());
    }

    private static void checkCredential(String value, String name, List<String> errors) {
        if (value.isEmpty()) {
            errors.add("Preencha o %s.".formatted(name));
        } else if (!CREDENTIAL.matcher(value).matches()) {
            errors.add("O %s deve ter 32 letras e números (0-9, a-f). Confira se copiou inteiro.".formatted(name));
        }
    }

    private static String strip(String s) {
        return s == null ? "" : s.strip();
    }
}
