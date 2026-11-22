package s2mp3.ui;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;
import java.util.List;

/** Janela principal: campo de links, botões e o log. */
final class MainWindow extends JFrame {

    private final Theme theme;
    private final ImportWorker.ImporterFactory importerFactory;
    private final JTextArea links;
    private final JButton download;
    private final LogPane log;
    private ImportWorker running;

    MainWindow(Theme theme, Font font, Path libraryDir, ImportWorker.ImporterFactory importerFactory) {
        super("s2mp3");
        this.theme = theme;
        this.importerFactory = importerFactory;

        links = new JTextArea(4, 60);
        links.setFont(font);
        links.setLineWrap(true);
        links.setBackground(theme.darkBackground());
        links.setForeground(theme.foreground());
        links.setCaretColor(theme.accent());
        links.setSelectionColor(theme.selection());
        links.setSelectedTextColor(theme.foreground());
        links.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        // Ctrl+Enter baixa sem tirar a mão do teclado (Enter sozinho quebra a linha, para colar vários links).
        links.getInputMap().put(KeyStroke.getKeyStroke("control ENTER"), "baixar");
        links.getActionMap().put("baixar", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                startDownload();
            }
        });

        download = button("Baixar", font, theme.accent(), theme.darkBackground());
        download.addActionListener(e -> startDownload());

        JButton usb = button("Copiar pro pendrive", font, theme.selection(), theme.muted());
        usb.setEnabled(false);
        usb.setToolTipText("Em breve (etapa 6)");

        log = new LogPane(theme, font);

        // Curto: no tiling do Hyprland a janela pode ficar bem estreita.
        JLabel hint = label("Cole links do Spotify, um por linha (Ctrl+Enter baixa)", font);
        hint.setToolTipText("Faixas, álbuns ou playlists. Vários links viram uma fila.");
        JPanel buttons = new JPanel();
        buttons.setOpaque(false);
        buttons.setLayout(new BoxLayout(buttons, BoxLayout.X_AXIS));
        buttons.add(download);
        buttons.add(Box.createHorizontalStrut(8));
        buttons.add(usb);
        buttons.add(Box.createHorizontalGlue());
        buttons.add(label("Biblioteca: " + libraryDir, font.deriveFont(font.getSize2D() - 1f), theme.muted()));

        JPanel top = new JPanel(new BorderLayout(0, 8));
        top.setOpaque(false);
        top.add(hint, BorderLayout.NORTH);
        top.add(scroll(links), BorderLayout.CENTER);
        top.add(buttons, BorderLayout.SOUTH);

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(theme.background());
        root.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        root.add(top, BorderLayout.NORTH);
        root.add(scroll(log), BorderLayout.CENTER);

        setContentPane(root);
        setMinimumSize(new Dimension(700, 450));
        setSize(1000, 700);
        setLocationRelativeTo(null);

        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                close();
            }
        });

        log.append("Pronto para baixar.", LogLine.Kind.MUTED);
    }

    private void startDownload() {
        if (running != null) {
            return;
        }
        LinkInput input = LinkInput.parse(links.getText());
        input.invalid().forEach(bad -> log.append("Ignorado (não é link do Spotify): " + bad, LogLine.Kind.ERROR));
        if (input.links().isEmpty()) {
            if (input.invalid().isEmpty()) {
                log.append("Cole pelo menos um link do Spotify.", LogLine.Kind.WARNING);
            }
            return;
        }

        links.setText("");
        setBusy(true);
        running = new ImportWorker(input.links(), importerFactory, this::appendAll, () -> {
            running = null;
            setBusy(false);
        });
        running.execute();
    }

    private void appendAll(List<ImportWorker.Line> lines) {
        lines.forEach(l -> log.append(l.text(), l.kind()));
    }

    private void setBusy(boolean busy) {
        download.setEnabled(!busy);
        download.setText(busy ? "Baixando…" : "Baixar");
        links.setEnabled(!busy);
        setCursor(busy ? Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR) : Cursor.getDefaultCursor());
    }

    /** Fechar no meio do download: pergunta, e mata o spotdl junto (senão ele continua rodando sozinho). */
    private void close() {
        if (running != null) {
            int answer = JOptionPane.showConfirmDialog(this,
                    "Ainda está baixando. Sair mesmo assim?\nO que já terminou fica salvo; o resto é baixado da próxima vez.",
                    "s2mp3", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (answer != JOptionPane.YES_OPTION) {
                return;
            }
            ProcessHandle.current().descendants().forEach(ProcessHandle::destroy);
        }
        dispose();
        System.exit(0);
    }

    private JScrollPane scroll(java.awt.Component content) {
        JScrollPane pane = new JScrollPane(content);
        pane.setBorder(BorderFactory.createLineBorder(theme.selection()));
        pane.getViewport().setBackground(theme.darkBackground());
        return pane;
    }

    private JLabel label(String text, Font font) {
        return label(text, font, theme.foreground());
    }

    private static JLabel label(String text, Font font, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(font);
        label.setForeground(color);
        return label;
    }

    /** Botão chapado; cor própria (não-UIResource) faz o Metal pular o degradê padrão. */
    private static JButton button(String text, Font font, Color background, Color foreground) {
        JButton b = new JButton(text);
        b.setFont(font.deriveFont(Font.BOLD));
        b.setBackground(new Color(background.getRGB()));
        b.setForeground(new Color(foreground.getRGB()));
        b.setFocusPainted(false);
        b.setBorder(BorderFactory.createEmptyBorder(6, 16, 6, 16));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }
}
