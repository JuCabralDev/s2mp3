package s2mp3.download;

import s2mp3.config.AppConfig;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Monta as linhas de comando do spotdl. Separado da execução para poder ser testado. */
final class SpotdlCommand {

    /** O arquivo sai com o id do Spotify; o Java renomeia depois para o padrão do app. */
    static final String OUTPUT_TEMPLATE = "{track-id}.{output-ext}";

    private final String executable;
    private final AppConfig config;

    SpotdlCommand(String executable, AppConfig config) {
        this.executable = executable;
        this.config = config;
    }

    List<String> save(String spotifyUrl, Path saveFile) {
        List<String> args = new ArrayList<>(List.of(executable, "save", spotifyUrl, "--save-file", saveFile.toString()));
        addCommon(args);
        return args;
    }

    /**
     * Várias faixas numa chamada só: o spotdl leva vários segundos para iniciar.
     * Deve ser executado com o diretório de trabalho apontando para onde os arquivos devem cair.
     *
     * @param queries links de faixas e/ou caminhos de arquivos {@code .spotdl}
     */
    List<String> download(List<String> queries) {
        List<String> args = new ArrayList<>(List.of(executable, "download"));
        args.addAll(queries);
        args.addAll(List.of(
                "--output", OUTPUT_TEMPLATE,
                "--format", "mp3",
                "--bitrate", "320k",
                "--id3-separator", ", ",
                "--print-errors"));
        addCommon(args);
        return args;
    }

    private void addCommon(List<String> args) {
        args.addAll(List.of(
                // Sem provedor depois = não busca letra (Genius/Musixmatch dão 429/403 e atrasam tudo).
                "--lyrics",
                "--client-id", config.clientId(),
                "--client-secret", config.clientSecret(),
                "--simple-tui"));
    }
}
