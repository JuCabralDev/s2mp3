package s2mp3;

import s2mp3.check.MediaInspector;
import s2mp3.config.AppConfig;
import s2mp3.config.ConfigStore;
import s2mp3.download.SpotdlDownloader;
import s2mp3.library.ImportResult;
import s2mp3.library.LibraryImporter;
import s2mp3.ui.App;

import java.util.Optional;

/**
 * Sem argumentos abre a janela. Com um link, baixa pela linha de comando (útil para testar
 * sem interface).
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        if (args.length == 0) {
            App.start();
            return;
        }
        if (args.length != 1) {
            System.err.println("Uso: s2mp3 [link de faixa, álbum ou playlist do Spotify]");
            System.exit(2);
        }

        ConfigStore store = ConfigStore.forCurrentUser();
        Optional<AppConfig> config = store.load();
        if (config.isEmpty()) {
            System.err.println("Configuração não encontrada. Crie " + store.file() + " (veja DESIGN.md).");
            System.exit(1);
        }

        LibraryImporter importer = new LibraryImporter(
                new SpotdlDownloader(config.get(), System.out::println),
                new MediaInspector(System.out::println),
                config.get().libraryDir(), System.out::println);
        try {
            ImportResult result = importer.importUrl(args[0]);
            System.out.println("Pasta: " + result.folder());
            System.exit(result.failed().isEmpty() ? 0 : 3);
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.exit(2);
        }
    }
}
