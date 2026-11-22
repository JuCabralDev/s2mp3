package s2mp3;

import s2mp3.config.AppConfig;
import s2mp3.config.ConfigStore;
import s2mp3.download.SpotdlDownloader;
import s2mp3.library.TrackImporter;

import java.nio.file.Path;
import java.util.Optional;

/**
 * Ponto de entrada provisório (linha de comando) até a interface Swing da etapa 5.
 * Por enquanto baixa uma única faixa para {@code <biblioteca>/Avulsas}.
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        if (args.length != 1) {
            System.err.println("Uso: s2mp3 <link de uma faixa do Spotify>");
            System.exit(2);
        }

        ConfigStore store = ConfigStore.forCurrentUser();
        Optional<AppConfig> config = store.load();
        if (config.isEmpty()) {
            System.err.println("Configuração não encontrada. Crie " + store.file() + " (veja DESIGN.md).");
            System.exit(1);
        }

        TrackImporter importer = new TrackImporter(new SpotdlDownloader(config.get(), System.out::println),
                System.out::println);
        Path target = config.get().libraryDir().resolve("Avulsas");
        Path file = importer.importTrack(args[0], target, 1, 1);
        System.out.println("Salvo em: " + file);
    }
}
