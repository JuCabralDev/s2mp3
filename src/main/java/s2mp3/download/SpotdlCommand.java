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

    /** Deve ser executado com o diretório de trabalho apontando para onde o arquivo deve cair. */
    List<String> download(String trackUrl) {
        List<String> args = new ArrayList<>(List.of(executable, "download", trackUrl,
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
                "--client-id", config.clientId(),
                "--client-secret", config.clientSecret(),
                "--simple-tui"));
    }
}
