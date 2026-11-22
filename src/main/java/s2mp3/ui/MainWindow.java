package s2mp3.ui;

import s2mp3.config.AppConfig;
import s2mp3.config.ConfigStore;
import s2mp3.library.LibraryImporter;
import s2mp3.library.LibraryProblems;
import s2mp3.library.TrackFixer;
import s2mp3.usb.UsbCopier;
import s2mp3.usb.UsbException;
import s2mp3.usb.UsbPlanner;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFileChooser;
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
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/** Janela principal: campo de links, botões e o log. */
final class MainWindow extends JFrame {

    /** Monta o importador com os dois logs: o do app e o (bem mais verboso) das ferramentas. */
    interface ImporterFactory {
        LibraryImporter create(Consumer<String> appLog, Consumer<String> toolLog);
    }

    /** Idem, para a correção manual de faixas. */
    interface FixerFactory {
        TrackFixer create(Consumer<String> appLog, Consumer<String> toolLog);
    }

    private final Theme theme;
    private final Font font;
    private final ConfigStore store;
    private final ImporterFactory importerFactory;
    private final FixerFactory fixerFactory;
    private final JTextArea links;
    private final JButton download;
    private final JButton fix;
    private final JButton copy;
    private final JButton changeUsb;
    private final JLabel usbLabel;
    private final LogPane log;
    private AppConfig config;
    private LogWorker running;

    MainWindow(Theme theme, Font font, AppConfig config, ConfigStore store,
               ImporterFactory importerFactory, FixerFactory fixerFactory) {
        super("s2mp3");
        this.theme = theme;
        this.font = font;
        this.config = config;
        this.store = store;
        this.importerFactory = importerFactory;
        this.fixerFactory = fixerFactory;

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
        fix = button("Corrigir faixas", font, theme.selection(), theme.foreground());
        fix.setToolTipText("Faixas suspeitas de vídeo errado e as que falharam");
        fix.addActionListener(e -> startFix());
        copy = button("Copiar pro pendrive", font, theme.selection(), theme.foreground());
        copy.addActionListener(e -> startCopy());
        changeUsb = button("Trocar pendrive", font.deriveFont(font.getSize2D() - 1f), theme.background(), theme.muted());
        changeUsb.addActionListener(e -> chooseUsb());

        usbLabel = label("", font.deriveFont(font.getSize2D() - 1f), theme.muted());
        usbLabel.setToolTipText("Biblioteca: " + config.libraryDir());
        updateUsbLabel();

        log = new LogPane(theme, font);

        // Curto: no tiling do Hyprland a janela pode ficar bem estreita.
        JLabel hint = label("Cole links do Spotify, um por linha (Ctrl+Enter baixa)", font, theme.foreground());
        hint.setToolTipText("Faixas, álbuns ou playlists. Vários links viram uma fila.");

        JPanel buttons = new JPanel();
        buttons.setOpaque(false);
        buttons.setLayout(new BoxLayout(buttons, BoxLayout.X_AXIS));
        buttons.add(download);
        buttons.add(Box.createHorizontalStrut(8));
        buttons.add(fix);
        buttons.add(Box.createHorizontalStrut(8));
        buttons.add(copy);
        buttons.add(Box.createHorizontalStrut(4));
        buttons.add(changeUsb);
        buttons.add(Box.createHorizontalGlue());

        // Linha própria: ao lado dos botões não cabe numa janela estreita.
        JPanel actions = new JPanel(new BorderLayout(0, 4));
        actions.setOpaque(false);
        actions.add(buttons, BorderLayout.NORTH);
        actions.add(usbLabel, BorderLayout.SOUTH);

        JPanel top = new JPanel(new BorderLayout(0, 8));
        top.setOpaque(false);
        top.add(hint, BorderLayout.NORTH);
        top.add(scroll(links), BorderLayout.CENTER);
        top.add(actions, BorderLayout.SOUTH);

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
        refreshFixCount();
    }

    private void startFix() {
        if (running != null) {
            return;
        }
        // "Está certa" roda direto na janela (é instantâneo), com o log escrevendo aqui mesmo.
        TrackFixer quick = fixerFactory.create(text -> log.append(text, LogLine.app(text)),
                text -> log.append(text, LogLine.tool(text)));
        Optional<FixDialog.Request> request = new FixDialog(this, theme, font, config.libraryDir(), quick).ask();
        refreshFixCount();
        request.ifPresent(r -> run("Corrigindo…", fix, (appLog, toolLog) -> {
            try {
                fixerFactory.create(appLog, toolLog).fix(r.problem().folder(), r.problem().entry().id(), r.videoLink());
            } catch (IllegalArgumentException e) {
                appLog.accept("Erro: " + e.getMessage());
            }
        }));
    }

    /** Mostra no botão quantas faixas precisam de atenção. */
    private void refreshFixCount() {
        int count;
        try {
            count = LibraryProblems.find(config.libraryDir()).size();
        } catch (RuntimeException e) {
            count = 0; // biblioteca ilegível: o botão só não mostra o número
        }
        fix.setText(count == 0 ? "Corrigir faixas" : "Corrigir faixas (%d)".formatted(count));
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
        run("Baixando…", download, (appLog, toolLog) -> downloadQueue(input.links(), appLog, toolLog));
    }

    /** Um link depois do outro; um link com problema não derruba o resto da fila. */
    private void downloadQueue(List<String> queue, Consumer<String> appLog, Consumer<String> toolLog) {
        LibraryImporter importer = importerFactory.create(appLog, toolLog);
        for (int i = 0; i < queue.size(); i++) {
            if (queue.size() > 1) {
                appLog.accept("── [%d/%d] %s".formatted(i + 1, queue.size(), queue.get(i)));
            }
            try {
                importer.importUrl(queue.get(i));
            } catch (RuntimeException e) {
                appLog.accept("Erro: " + e.getMessage());
            }
        }
    }

    private void startCopy() {
        if (running != null) {
            return;
        }
        Optional<Path> usb = config.usbDir().isPresent() ? config.usbDir() : chooseUsb();
        if (usb.isEmpty()) {
            return;
        }
        Path library = config.libraryDir();
        run("Copiando…", copy, (appLog, toolLog) -> {
            try {
                UsbCopier.forRealDisks().copy(usb.get(), UsbPlanner.plan(library, usb.get()), appLog);
            } catch (UsbException e) {
                appLog.accept("Erro: " + e.getMessage());
            }
        });
    }

    /** Escolhe a pasta do pendrive e salva na configuração. Vazio se cancelar. */
    private Optional<Path> chooseUsb() {
        if (running != null) {
            return Optional.empty();
        }
        JFileChooser chooser = new JFileChooser(usbStartDir());
        chooser.setDialogTitle("Escolha a pasta do pendrive");
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return Optional.empty();
        }
        Path usb = chooser.getSelectedFile().toPath().toAbsolutePath().normalize();
        Path library = config.libraryDir().toAbsolutePath().normalize();
        if (usb.startsWith(library) || library.startsWith(usb)) {
            log.append("Escolha o pendrive, não a pasta das músicas (" + library + ").", LogLine.Kind.ERROR);
            return Optional.empty();
        }
        config = new AppConfig(config.clientId(), config.clientSecret(), config.libraryDir(), Optional.of(usb));
        store.save(config);
        updateUsbLabel();
        log.append("Pendrive: " + usb, LogLine.Kind.NORMAL);
        return Optional.of(usb);
    }

    /** Onde o Linux monta pendrives ({@code /run/media/<usuário>}); senão, a pasta pessoal. */
    private static File usbStartDir() {
        Path media = Path.of("/run/media", System.getProperty("user.name"));
        return (Files.isDirectory(media) ? media : Path.of(System.getProperty("user.home"))).toFile();
    }

    private void updateUsbLabel() {
        usbLabel.setText("Pendrive: " + config.usbDir().map(Path::toString).orElse("não escolhido"));
    }

    private void run(String busyText, JButton busyButton, LogWorker.Job job) {
        String idleText = busyButton.getText();
        setBusy(true, busyButton, busyText);
        running = new LogWorker(job, lines -> lines.forEach(l -> log.append(l.text(), l.kind())), () -> {
            running = null;
            setBusy(false, busyButton, idleText);
            refreshFixCount(); // download e correção mudam a contagem
        });
        running.execute();
    }

    /** Uma tarefa por vez: copiar no meio de um download levaria arquivos pela metade. */
    private void setBusy(boolean busy, JButton busyButton, String text) {
        download.setEnabled(!busy);
        fix.setEnabled(!busy);
        copy.setEnabled(!busy);
        changeUsb.setEnabled(!busy);
        links.setEnabled(!busy);
        busyButton.setText(text);
        setCursor(busy ? Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR) : Cursor.getDefaultCursor());
    }

    /** Fechar no meio de uma tarefa: pergunta, e mata o spotdl junto (senão ele continua rodando sozinho). */
    private void close() {
        if (running != null) {
            int answer = JOptionPane.showConfirmDialog(this,
                    "Ainda está trabalhando. Sair mesmo assim?\n"
                            + "O que já terminou fica salvo; o resto é feito da próxima vez.",
                    "s2mp3", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (answer != JOptionPane.YES_OPTION) {
                return;
            }
            ProcessHandle.current().descendants().forEach(ProcessHandle::destroy);
        }
        dispose();
        System.exit(0);
    }

    private JScrollPane scroll(Component content) {
        JScrollPane pane = new JScrollPane(content);
        pane.setBorder(BorderFactory.createLineBorder(theme.selection()));
        pane.getViewport().setBackground(theme.darkBackground());
        return pane;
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
