package s2mp3.ui;

import s2mp3.check.MediaInspector;
import s2mp3.config.AppConfig;
import s2mp3.config.ConfigStore;
import s2mp3.config.InvalidConfigException;
import s2mp3.download.SpotdlDownloader;
import s2mp3.library.LibraryImporter;
import s2mp3.library.TrackFixer;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Abre a interface gráfica: tema, configuração (pedindo na primeira vez) e a janela principal. */
public final class App {

    /** Primeira que existir no sistema; a última é o monoespaçado genérico do Java. */
    private static final List<String> MONO_FONTS =
            List.of("JetBrainsMono Nerd Font", "JetBrains Mono", "Noto Sans Mono", "Liberation Mono", Font.MONOSPACED);
    private static final int FONT_SIZE = 14;

    private App() {
    }

    public static void start() {
        WindowClass.set("s2mp3");
        SwingUtilities.invokeLater(App::run);
    }

    private static void run() {
        Path home = Path.of(System.getProperty("user.home"));
        Theme theme = Theme.load(Theme.omarchyColorsFile(System.getenv(), home));
        Font font = monoFont();
        themeStandardDialogs(theme, font);

        ConfigStore store = ConfigStore.forCurrentUser();
        Optional<AppConfig> config;
        String problem = null;
        try {
            config = store.load();
        } catch (InvalidConfigException e) {
            config = Optional.empty();
            problem = e.getMessage();
        }
        if (config.isEmpty()) {
            config = new FirstRunDialog(theme, font, home, problem).ask();
            if (config.isEmpty()) {
                System.exit(0);
                return;
            }
            store.save(config.get());
        }

        AppConfig cfg = config.get();
        new MainWindow(theme, font, cfg, store,
                (appLog, toolLog) -> new LibraryImporter(
                        new SpotdlDownloader(cfg, toolLog), new MediaInspector(appLog), cfg.libraryDir(), appLog),
                (appLog, toolLog) -> new TrackFixer(new SpotdlDownloader(cfg, toolLog), appLog))
                .setVisible(true);
    }

    private static Font monoFont() {
        Set<String> installed = Set.of(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        String family = MONO_FONTS.stream().filter(installed::contains).findFirst().orElse(Font.MONOSPACED);
        return new Font(family, Font.PLAIN, FONT_SIZE);
    }

    /** Caixas de confirmação padrão (JOptionPane) com as cores do tema, em vez do cinza do Swing. */
    private static void themeStandardDialogs(Theme theme, Font font) {
        UIManager.put("OptionPane.background", theme.background());
        UIManager.put("Panel.background", theme.background());
        UIManager.put("OptionPane.messageForeground", theme.foreground());
        UIManager.put("OptionPane.messageFont", font);
        UIManager.put("OptionPane.buttonFont", font);
        UIManager.put("ToolTip.background", theme.darkBackground());
        UIManager.put("ToolTip.foreground", theme.foreground());
        UIManager.put("ToolTip.font", font);
    }
}
