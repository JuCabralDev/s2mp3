package s2mp3.ui;

import s2mp3.config.AppConfig;
import s2mp3.config.ConfigForm;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.WindowConstants;
import java.awt.Color;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.nio.file.Path;
import java.util.Optional;

/** Pede as credenciais do Spotify e a pasta da biblioteca quando ainda não há configuração. */
final class FirstRunDialog extends JDialog {

    private final Theme theme;
    private final Font font;
    private final Path home;
    private final JTextField clientId = new JTextField(34);
    private final JPasswordField clientSecret = new JPasswordField(34);
    private final JTextField libraryDir = new JTextField(34);
    private final JLabel errors = new JLabel(" ");
    private AppConfig result;

    /** @param problem mensagem a mostrar no topo (ex.: arquivo de configuração inválido), ou {@code null} */
    FirstRunDialog(Theme theme, Font font, Path home, String problem) {
        super((java.awt.Frame) null, "s2mp3 — configuração", true);
        this.theme = theme;
        this.font = font;
        this.home = home;

        JPanel root = new JPanel(new GridBagLayout());
        root.setBackground(theme.background());
        root.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        int row = 0;
        if (problem != null) {
            root.add(text("<html>" + escape(problem) + "</html>", theme.error()), span(row++));
        }
        root.add(text("""
                <html>Crie um app em <b>developer.spotify.com/dashboard</b> (marque <i>Web API</i>;<br>
                Redirect URI: <code>http://127.0.0.1:8888/callback</code>) e copie o Client ID e o Client Secret.<br>
                A conta dona do app precisa ter Spotify Premium.</html>""", theme.foreground()), span(row++));

        field(root, row++, "Client ID", clientId);
        field(root, row++, "Client Secret", clientSecret);
        libraryDir.setText("~/Music/carro");
        JButton choose = button("Escolher…", theme.selection(), theme.foreground());
        choose.addActionListener(e -> chooseLibrary());
        field(root, row, "Pasta das músicas", libraryDir);
        root.add(choose, at(2, row++));

        errors.setFont(font);
        errors.setForeground(theme.error());
        root.add(errors, span(row++));

        JButton save = button("Salvar", theme.accent(), theme.darkBackground());
        save.addActionListener(e -> save());
        GridBagConstraints c = at(2, row);
        c.anchor = GridBagConstraints.EAST;
        root.add(save, c);
        getRootPane().setDefaultButton(save);

        setContentPane(root);
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        pack();
        setLocationRelativeTo(null);
    }

    /** Mostra a janela e espera. Vazio se a pessoa fechou sem salvar. */
    Optional<AppConfig> ask() {
        setVisible(true); // modal: bloqueia até fechar
        return Optional.ofNullable(result);
    }

    private void save() {
        ConfigForm.Result check = ConfigForm.check(
                clientId.getText(), new String(clientSecret.getPassword()), libraryDir.getText(), home);
        if (check.config() == null) {
            errors.setText("<html>" + String.join("<br>", check.errors().stream().map(FirstRunDialog::escape).toList()) + "</html>");
            pack();
            return;
        }
        result = check.config();
        dispose();
    }

    private void chooseLibrary() {
        JFileChooser chooser = new JFileChooser(home.toFile());
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            libraryDir.setText(chooser.getSelectedFile().getAbsolutePath());
        }
    }

    private void field(JPanel root, int row, String name, JTextField input) {
        root.add(text(name, theme.foreground()), at(0, row));
        input.setFont(font);
        input.setBackground(theme.darkBackground());
        input.setForeground(theme.foreground());
        input.setCaretColor(theme.accent());
        input.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(theme.selection()), BorderFactory.createEmptyBorder(4, 6, 4, 6)));
        GridBagConstraints c = at(1, row);
        c.fill = GridBagConstraints.HORIZONTAL;
        root.add(input, c);
    }

    private JLabel text(String text, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(font);
        label.setForeground(color);
        return label;
    }

    private JButton button(String text, Color background, Color foreground) {
        JButton b = new JButton(text);
        b.setFont(font.deriveFont(Font.BOLD));
        b.setBackground(new Color(background.getRGB()));
        b.setForeground(new Color(foreground.getRGB()));
        b.setFocusPainted(false);
        b.setBorder(BorderFactory.createEmptyBorder(5, 14, 5, 14));
        return b;
    }

    private static GridBagConstraints at(int x, int y) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = x;
        c.gridy = y;
        c.insets = new Insets(4, 4, 4, 4);
        c.anchor = GridBagConstraints.WEST;
        return c;
    }

    private static GridBagConstraints span(int y) {
        GridBagConstraints c = at(0, y);
        c.gridwidth = 3;
        c.insets = new Insets(4, 4, 10, 4);
        return c;
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
