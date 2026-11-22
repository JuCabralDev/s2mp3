package s2mp3.ui;

import java.awt.Color;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Cores da janela. Vêm do tema atual do Omarchy ({@code colors.toml}), para a janela combinar
 * com o resto do desktop; sem o arquivo, um tema escuro de terminal.
 */
public record Theme(Color background, Color darkBackground, Color foreground, Color muted, Color accent,
                    Color selection, Color success, Color warning, Color error) {

    public static final Theme DEFAULT = new Theme(
            new Color(0x1a1b26), new Color(0x16161e), new Color(0xc0caf5), new Color(0x565f89),
            new Color(0x7aa2f7), new Color(0x33467c), new Color(0x9ece6a), new Color(0xe0af68),
            new Color(0xf7768e));

    /** {@code chave = "#rrggbb"}, com espaços e comentário opcionais. */
    private static final Pattern LINE = Pattern.compile("^\\s*([\\w-]+)\\s*=\\s*\"#([0-9a-fA-F]{6})\"");

    /** {@code $XDG_STATE_HOME/omarchy/current/theme/colors.toml}, ou {@code ~/.local/state/...}. */
    public static Path omarchyColorsFile(Map<String, String> env, Path home) {
        String xdg = env.get("XDG_STATE_HOME");
        Path base = (xdg == null || xdg.isBlank()) ? home.resolve(".local/state") : Path.of(xdg);
        return base.resolve("omarchy/current/theme/colors.toml");
    }

    /** Lê o arquivo; se não existir ou não der para ler, devolve {@link #DEFAULT}. */
    public static Theme load(Path colorsFile) {
        try {
            return Files.exists(colorsFile) ? parse(Files.readString(colorsFile)) : DEFAULT;
        } catch (IOException e) {
            return DEFAULT;
        }
    }

    static Theme parse(String toml) {
        Map<String, Color> colors = new HashMap<>();
        for (String line : toml.split("\n")) {
            Matcher m = LINE.matcher(line);
            if (m.find()) {
                colors.put(m.group(1), new Color(Integer.parseInt(m.group(2), 16)));
            }
        }
        Theme d = DEFAULT;
        return new Theme(
                colors.getOrDefault("background", d.background()),
                colors.getOrDefault("dark_background", d.darkBackground()),
                colors.getOrDefault("foreground", d.foreground()),
                colors.getOrDefault("muted", d.muted()),
                colors.getOrDefault("accent", d.accent()),
                colors.getOrDefault("selection", d.selection()),
                colors.getOrDefault("green", d.success()),
                colors.getOrDefault("yellow", d.warning()),
                colors.getOrDefault("red", d.error()));
    }
}
