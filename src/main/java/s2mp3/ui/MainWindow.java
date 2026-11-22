package s2mp3.ui;

import s2mp3.config.AppConfig;
import s2mp3.config.ConfigStore;
import s2mp3.download.Track;
import s2mp3.library.ImportListener;
import s2mp3.library.ImportResult;
import s2mp3.library.LibraryImporter;
import s2mp3.library.LibraryProblems;
import s2mp3.library.TrackFixer;
import s2mp3.usb.UsbCopier;
import s2mp3.usb.UsbException;
import s2mp3.usb.UsbPlanner;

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
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Janela principal, no layout do design "Spotify to MP3, fila de conversão": navegação, campo
 * de link, a fila (cabeçalho, resumo e tabela de faixas), painel "Saída", log e rodapé de status.
 */
final class MainWindow extends JFrame {

    /** Monta o importador com os dois logs: o do app e o (bem mais verboso) das ferramentas. */
    interface ImporterFactory {
        LibraryImporter create(AppConfig config, Consumer<String> appLog, Consumer<String> toolLog);
    }

    /** Idem, para a correção manual de faixas. */
    interface FixerFactory {
        TrackFixer create(AppConfig config, Consumer<String> appLog, Consumer<String> toolLog);
    }

    private final Theme theme;
    private final Font font;
    private final ConfigStore store;
    private final ImporterFactory importerFactory;
    private final FixerFactory fixerFactory;
    private final QueueModel queue = new QueueModel();
    private final TrackTable trackTable;
    private final JTextField linkField = new JTextField();
    private final JButton convert;
    private final JButton pause;
    private final JButton openFolder;
    private final JButton fix;
    private final JButton copy;
    private final JButton chooseLibrary;
    private final JButton changeUsb;
    private final JLabel libraryValue;
    private final JLabel usbValue;
    private final JLabel meta;
    private final JLabel title;
    private final ColorRuns summaryBar;
    private final ColorRuns summaryText;
    private final LogPane log;
    private final JLabel footActivity;
    private final JLabel footProgress;
    private final JLabel footSaved;
    private final JLabel footElapsed;
    private final AtomicBoolean pauseRequested = new AtomicBoolean();
    private JPanel main;
    private JPanel aside;
    private JPanel output;
    private JPanel logBox;
    private Boolean narrow;
    private AppConfig config;
    private LogWorker running;
    private List<String> pendingLinks = List.of();
    private Path currentFolder;
    private long startedAt;

    MainWindow(Theme theme, Font font, AppConfig config, ConfigStore store, String version,
               ImporterFactory importerFactory, FixerFactory fixerFactory) {
        super("s2mp3");
        this.theme = theme;
        this.font = font;
        this.config = config;
        this.store = store;
        this.importerFactory = importerFactory;
        this.fixerFactory = fixerFactory;

        convert = new Ui.FlatButton("Converter", Ui.bold(font, 16), theme, true, 56);
        convert.addActionListener(e -> startDownload());
        pause = outline("Pausar fila");
        pause.addActionListener(e -> togglePause());
        openFolder = outline("Abrir pasta");
        openFolder.addActionListener(e -> openFolder());
        fix = outline("Corrigir faixas");
        fix.setToolTipText("Faixas suspeitas de vídeo errado e as que falharam");
        fix.addActionListener(e -> startFix());
        copy = outline("Copiar pro pendrive");
        copy.addActionListener(e -> startCopy());
        chooseLibrary = small("Escolher…");
        chooseLibrary.addActionListener(e -> chooseLibrary());
        changeUsb = small("Trocar");
        changeUsb.addActionListener(e -> chooseUsb());

        libraryValue = Ui.label("", Ui.size(font, 15), theme.foreground());
        usbValue = Ui.label("", Ui.size(font, 15), theme.foreground());
        meta = Ui.label("", Ui.size(font, 13), theme.muted());
        title = Ui.label("", Ui.bold(font, 40), theme.foreground());
        summaryBar = new ColorRuns(Ui.size(font, 18));
        summaryText = new ColorRuns(Ui.size(font, 13));
        trackTable = new TrackTable(theme, font);
        log = new LogPane(theme, Ui.size(font, 13));
        footActivity = footer("fila", theme.accent(), theme.background(), true);
        footProgress = footer("", theme.darkBackground(), theme.foreground(), false);
        footSaved = footer("", theme.darkBackground(), theme.foreground(), false);
        footElapsed = footer("", theme.darkBackground(), theme.muted(), false);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(theme.background());
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(nav(version));
        top.add(linkSection());
        root.add(top, BorderLayout.NORTH);
        root.add(mainSection(), BorderLayout.CENTER);
        root.add(footerBar(), BorderLayout.SOUTH);

        setContentPane(root);
        setMinimumSize(new Dimension(760, 560));
        setSize(1440, 1000);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                close();
            }
        });

        // Anima a onda das faixas baixando e atualiza o tempo decorrido.
        new Timer(120, e -> {
            trackTable.tick();
            if (running != null) {
                footElapsed.setText(elapsed());
            }
        }).start();

        updateSettings();
        refreshQueue();
        refreshFixCount();
        setIdle();
        log.append("Pronto. Cole um link do Spotify e clique em Converter.", LogLine.Kind.MUTED);
    }

    // ---------------------------------------------------------------- layout

    private JPanel nav(String version) {
        JPanel nav = new JPanel(new BorderLayout());
        nav.setBackground(theme.darkBackground());
        nav.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, theme.border()),
                BorderFactory.createEmptyBorder(0, 24, 0, 24)));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        left.setOpaque(false);
        ColorRuns brand = new ColorRuns(Ui.bold(font, 15));
        brand.setRuns(List.of(new ColorRuns.Run("❯_ ", theme.accent()), new ColorRuns.Run("s2mp3", theme.foreground())));
        brand.setBorder(BorderFactory.createEmptyBorder(14, 0, 14, 24));
        brand.setPreferredSize(new Dimension(brand.getPreferredSize().width + 24, 50));
        left.add(brand);

        JLabel tab = Ui.label("fila", Ui.size(font, 15), theme.foreground());
        tab.setOpaque(true);
        tab.setBackground(theme.background());
        tab.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(2, 0, 0, 0, theme.accent()),
                        BorderFactory.createMatteBorder(0, 1, 0, 1, theme.border())),
                BorderFactory.createEmptyBorder(12, 20, 14, 20)));
        left.add(tab);
        nav.add(left, BorderLayout.WEST);
        nav.add(Ui.label(version, Ui.size(font, 13), theme.muted()), BorderLayout.EAST);
        return nav;
    }

    private JPanel linkSection() {
        JPanel section = Ui.padded(new BorderLayout(0, 12), 48, 48, 36, 48);
        Ui.line(section, theme.border(), true);

        ColorRuns prompt = new ColorRuns(Ui.bold(font, 22));
        prompt.setRuns(List.of(new ColorRuns.Run("~/música ", theme.muted()), new ColorRuns.Run("❯", theme.accent())));

        linkField.setFont(Ui.size(font, 18));
        linkField.setOpaque(false);
        linkField.setBorder(BorderFactory.createEmptyBorder());
        linkField.setForeground(theme.foreground());
        linkField.setCaretColor(theme.accent());
        linkField.setSelectionColor(theme.selection());
        linkField.setSelectedTextColor(theme.foreground());
        linkField.putClientProperty("caretWidth", 3);
        linkField.getAccessibleContext().setAccessibleName("Link do Spotify");
        linkField.addActionListener(e -> startDownload()); // Enter também converte

        Ui.RoundedPanel box = new Ui.RoundedPanel(new BorderLayout(), theme.surface(), theme.border(), 6);
        box.setBorder(BorderFactory.createEmptyBorder(0, 16, 0, 16));
        box.setPreferredSize(new Dimension(480, 56));
        box.add(linkField, BorderLayout.CENTER);

        JPanel row = new JPanel(new BorderLayout(16, 0));
        row.setOpaque(false);
        row.add(prompt, BorderLayout.WEST);
        row.add(box, BorderLayout.CENTER);
        row.add(convert, BorderLayout.EAST);

        section.add(row, BorderLayout.CENTER);
        section.add(Ui.label("Cole o link de uma música, álbum ou playlist (vários, separados por espaço, "
                + "viram uma fila). Enter também converte.", Ui.size(font, 13), theme.muted()), BorderLayout.SOUTH);
        return section;
    }

    private JScrollPane mainSection() {
        // Decide o layout a cada disposição (não espera o evento de redimensionar, que chega depois).
        main = new Ui.Page(new BorderLayout(40, 24)) {
            @Override
            public void doLayout() {
                adaptLayout();
                super.doLayout();
            }
        };
        main.add(queueSection(), BorderLayout.CENTER);
        buildAside();
        adaptLayout();
        // Janela baixa (tiling): a página rola em vez de esmagar a tabela.
        JScrollPane page = new JScrollPane(main);
        page.setBorder(BorderFactory.createEmptyBorder());
        page.setOpaque(false);
        page.getViewport().setBackground(theme.background());
        DarkScrollBar.apply(page, theme);
        return page;
    }

    /** Janela larga: "Saída" e Log à direita, como no design. Estreita (tiling): descem, lado a lado. */
    private void adaptLayout() {
        boolean nowNarrow = main.getWidth() > 0 && main.getWidth() < 1100;
        if (narrow != null && narrow == nowNarrow) {
            return;
        }
        narrow = nowNarrow;
        main.remove(aside);
        aside.removeAll();
        if (nowNarrow) {
            aside.setLayout(new java.awt.GridLayout(1, 2, 16, 0));
            aside.add(output);
            aside.add(logBox);
            aside.setPreferredSize(new Dimension(0, 320));
            aside.setMinimumSize(new Dimension(0, 320));
            main.setBorder(BorderFactory.createEmptyBorder(24, 16, 16, 16));
            main.add(aside, BorderLayout.SOUTH);
        } else {
            aside.setLayout(new BorderLayout(0, 24));
            aside.add(output, BorderLayout.NORTH);
            aside.add(logBox, BorderLayout.CENTER);
            aside.setPreferredSize(new Dimension(360, 0));
            aside.setMinimumSize(new Dimension(360, 0));
            main.setBorder(BorderFactory.createEmptyBorder(40, 48, 48, 48));
            main.add(aside, BorderLayout.EAST);
        }
        main.revalidate();
        main.repaint();
    }

    private JPanel queueSection() {
        JPanel titleBox = new JPanel();
        titleBox.setOpaque(false);
        titleBox.setLayout(new BoxLayout(titleBox, BoxLayout.Y_AXIS));
        titleBox.add(meta);
        titleBox.add(Box.createVerticalStrut(6));
        titleBox.add(title);

        // Linha própria embaixo do título: são 4 botões, e o nome da lista pode ser comprido.
        JPanel buttons = new JPanel(new Ui.WrapLayout(FlowLayout.LEFT, 0, 0));
        buttons.setOpaque(false);
        buttons.setBorder(BorderFactory.createEmptyBorder(16, 0, 0, 0));
        for (JButton b : new JButton[]{pause, openFolder, fix, copy}) {
            buttons.add(b);
            buttons.add(Box.createHorizontalStrut(12));
        }

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(titleBox, BorderLayout.NORTH);
        header.add(buttons, BorderLayout.CENTER);

        JPanel summary = new JPanel();
        summary.setOpaque(false);
        summary.setLayout(new BoxLayout(summary, BoxLayout.Y_AXIS));
        summary.setBorder(BorderFactory.createEmptyBorder(24, 0, 28, 0));
        summaryBar.setAlignmentX(Component.LEFT_ALIGNMENT);
        summaryText.setAlignmentX(Component.LEFT_ALIGNMENT);
        summary.add(summaryBar);
        summary.add(Box.createVerticalStrut(8));
        summary.add(summaryText);

        JPanel north = new JPanel(new BorderLayout());
        north.setOpaque(false);
        north.add(header, BorderLayout.NORTH);
        north.add(summary, BorderLayout.SOUTH);

        JPanel section = new JPanel(new BorderLayout());
        section.setOpaque(false);
        section.add(north, BorderLayout.NORTH);
        section.add(trackTable, BorderLayout.CENTER);
        return section;
    }

    private void buildAside() {
        Ui.RoundedPanel output = new Ui.RoundedPanel(null, theme.surface(), theme.border(), 8);
        output.setLayout(new BoxLayout(output, BoxLayout.Y_AXIS));
        output.setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));
        output.add(left(Ui.label("Saída", Ui.bold(font, 18), theme.foreground())));
        output.add(Box.createVerticalStrut(20));
        output.add(left(field("pasta das músicas", libraryValue, chooseLibrary)));
        output.add(Box.createVerticalStrut(18));
        output.add(left(field("pendrive", usbValue, changeUsb)));
        output.add(Box.createVerticalStrut(18));
        output.add(left(Ui.label("qualidade: 320 kbps, com capa e tags", Ui.size(font, 13), theme.muted())));
        output.add(Box.createVerticalStrut(6));
        output.add(left(Ui.label("nome: 01 - Artista - Música.mp3", Ui.size(font, 13), theme.muted())));

        JScrollPane logScroll = new JScrollPane(log);
        logScroll.setBorder(BorderFactory.createEmptyBorder());
        logScroll.getViewport().setBackground(theme.darkBackground());
        DarkScrollBar.apply(logScroll, theme);
        Ui.RoundedPanel logBox = new Ui.RoundedPanel(new BorderLayout(0, 14), theme.darkBackground(), theme.border(), 8);
        this.output = output;
        this.logBox = logBox;
        logBox.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
        logBox.add(Ui.label("Log", Ui.bold(font, 18), theme.foreground()), BorderLayout.NORTH);
        logBox.add(logScroll, BorderLayout.CENTER);

        aside = new JPanel(new BorderLayout(0, 24));
        aside.setOpaque(false);
    }

    /** Rótulo pequeno em cima, valor numa caixa e um botão ao lado (como os campos do design). */
    private JPanel field(String name, JLabel value, JButton action) {
        Ui.RoundedPanel box = new Ui.RoundedPanel(new BorderLayout(), theme.background(), theme.control(), 6);
        box.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
        box.setPreferredSize(new Dimension(200, 44));
        box.add(value, BorderLayout.CENTER);

        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        row.add(box, BorderLayout.CENTER);
        row.add(action, BorderLayout.EAST);

        JPanel group = new JPanel(new BorderLayout(0, 6));
        group.setOpaque(false);
        group.add(Ui.label(name, Ui.size(font, 13), theme.muted()), BorderLayout.NORTH);
        group.add(row, BorderLayout.CENTER);
        group.setMaximumSize(new Dimension(Integer.MAX_VALUE, 80));
        return group;
    }

    private JPanel footerBar() {
        JPanel bar = new JPanel();
        bar.setLayout(new BoxLayout(bar, BoxLayout.X_AXIS));
        bar.setBackground(theme.darkBackground());
        bar.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, theme.border()));
        footProgress.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, theme.border()), footProgress.getBorder()));
        footSaved.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, theme.border()), footSaved.getBorder()));
        bar.add(footActivity);
        bar.add(footProgress);
        bar.add(footSaved);
        bar.add(footElapsed);
        bar.add(Box.createHorizontalGlue());
        bar.add(footer("Projeto pessoal, sem vínculo com o Spotify.", theme.darkBackground(), theme.muted(), false));
        return bar;
    }

    private JButton outline(String text) {
        return new Ui.FlatButton(text, Ui.size(font, 14), theme, false, 44);
    }

    private JButton small(String text) {
        return new Ui.FlatButton(text, Ui.size(font, 13), theme, false, 44);
    }

    private JLabel footer(String text, Color background, Color foreground, boolean bold) {
        JLabel l = Ui.label(text, bold ? Ui.bold(font, 13) : Ui.size(font, 13), foreground);
        l.setOpaque(true);
        l.setBackground(background);
        l.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        return l;
    }

    private static <T extends Component> T left(T c) {
        if (c instanceof javax.swing.JComponent jc) {
            jc.setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        return c;
    }

    // ---------------------------------------------------------------- download e fila

    private void startDownload() {
        if (running != null) {
            return;
        }
        LinkInput input = LinkInput.parse(linkField.getText());
        input.invalid().forEach(bad -> log.append("Ignorado (não é link do Spotify): " + bad, LogLine.Kind.ERROR));
        if (input.links().isEmpty()) {
            if (input.invalid().isEmpty()) {
                log.append("Cole pelo menos um link do Spotify.", LogLine.Kind.WARNING);
            }
            return;
        }
        linkField.setText("");
        runQueue(input.links());
    }

    /** Baixa os links um depois do outro; pausar guarda o que falta para "Continuar fila". */
    private void runQueue(List<String> links) {
        pauseRequested.set(false);
        pendingLinks = List.of();
        queue.setPaused(false);
        AtomicReference<List<String>> remaining = new AtomicReference<>(List.of());
        run("baixando", (appLog, toolLog) -> {
            LibraryImporter importer = importerFactory.create(config, appLog, toolLog);
            for (int i = 0; i < links.size(); i++) {
                if (pauseRequested.get()) {
                    remaining.set(links.subList(i, links.size()));
                    break;
                }
                try {
                    ImportResult result = importer.importUrl(links.get(i), new WindowListener(i + 1, links.size()));
                    if (result.paused()) {
                        // O link atual volta para a fila: da próxima vez continua de onde parou.
                        remaining.set(links.subList(i, links.size()));
                        break;
                    }
                } catch (RuntimeException e) {
                    appLog.accept("Erro: " + e.getMessage());
                }
            }
        }, () -> {
            pendingLinks = List.copyOf(remaining.get());
            queue.setPaused(!pendingLinks.isEmpty());
            if (!pendingLinks.isEmpty()) {
                log.append("Fila pausada. Clique em Continuar fila para seguir.", LogLine.Kind.WARNING);
            }
            refreshQueue();
        });
        pause.setEnabled(true);
    }

    private void togglePause() {
        if (running != null) {
            pauseRequested.set(true);
            pause.setText("Pausando…");
            pause.setEnabled(false);
            log.append("Pausando: termina o lote atual e para.", LogLine.Kind.HEADING);
        } else if (!pendingLinks.isEmpty()) {
            runQueue(pendingLinks);
        }
    }

    /** Leva os eventos do importador (thread do download) para a tabela (thread do Swing). */
    private final class WindowListener implements ImportListener {
        private final int position;
        private final int size;

        WindowListener(int position, int size) {
            this.position = position;
            this.size = size;
        }

        @Override
        public void listReady(ListInfo info) {
            SwingUtilities.invokeLater(() -> {
                queue.load(info);
                queue.setQueuePosition(position, size);
                currentFolder = info.folder();
                refreshQueue();
            });
        }

        @Override
        public void batchStarted(List<Track> tracks) {
            SwingUtilities.invokeLater(() -> {
                queue.batchStarted(tracks);
                refreshQueue();
            });
        }

        @Override
        public void trackDownloaded(Track track, String fileName, long bytes, List<String> suspicions) {
            SwingUtilities.invokeLater(() -> {
                queue.trackDownloaded(track, fileName, bytes, suspicions);
                refreshQueue();
            });
        }

        @Override
        public void trackFailed(Track track) {
            SwingUtilities.invokeLater(() -> {
                queue.trackFailed(track);
                refreshQueue();
            });
        }

        @Override
        public boolean stopRequested() {
            return pauseRequested.get();
        }
    }

    private void refreshQueue() {
        title.setText(queue.name().isEmpty() ? "Nenhuma fila" : queue.name());
        meta.setText(queue.meta().isEmpty() ? "cole um link para começar" : queue.meta());
        List<ColorRuns.Run> blocks = new ArrayList<>();
        for (QueueModel.Segment s : queue.blocks(24)) {
            blocks.add(new ColorRuns.Run("█".repeat(s.size()), stateColor(s.state())));
        }
        summaryBar.setRuns(blocks);
        List<ColorRuns.Run> parts = new ArrayList<>();
        for (QueueModel.Part p : queue.rows().isEmpty() ? List.<QueueModel.Part>of() : queue.summaryParts()) {
            if (!parts.isEmpty()) {
                parts.add(new ColorRuns.Run(", ", theme.muted()));
            }
            parts.add(new ColorRuns.Run(p.text(), stateColor(p.state())));
        }
        summaryText.setRuns(parts);
        footProgress.setText(queue.rows().isEmpty() ? "0/0 prontas" : queue.progress());
        footSaved.setText(queue.saved());
        trackTable.update(queue);
    }

    private Color stateColor(QueueModel.State state) {
        return switch (state) {
            case ALREADY, DONE -> theme.success();
            case DOWNLOADING -> theme.accent();
            case QUEUED -> theme.control();
            case FAILED -> theme.error();
            case SUSPECT -> theme.warning();
        };
    }

    // ---------------------------------------------------------------- correção, pasta e pendrive

    private void startFix() {
        if (running != null) {
            return;
        }
        // "Está certa" roda direto na janela (é instantâneo), com o log escrevendo aqui mesmo.
        TrackFixer quick = fixerFactory.create(config, text -> log.append(text, LogLine.app(text)),
                text -> log.append(text, LogLine.tool(text)));
        Optional<FixDialog.Request> request = new FixDialog(this, theme, font, config.libraryDir(), quick).ask();
        refreshFixCount();
        request.ifPresent(r -> run("corrigindo", (appLog, toolLog) -> {
            try {
                fixerFactory.create(config, appLog, toolLog)
                        .fix(r.problem().folder(), r.problem().entry().id(), r.videoLink());
            } catch (IllegalArgumentException e) {
                appLog.accept("Erro: " + e.getMessage());
            }
        }, () -> {
        }));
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
        run("copiando", (appLog, toolLog) -> {
            try {
                UsbCopier.forRealDisks().copy(usb.get(), UsbPlanner.plan(library, usb.get()), appLog);
            } catch (UsbException e) {
                appLog.accept("Erro: " + e.getMessage());
            }
        }, () -> {
        });
    }

    /** Abre no gerenciador de arquivos a pasta da lista atual (ou a biblioteca). */
    private void openFolder() {
        Path folder = currentFolder != null && Files.isDirectory(currentFolder) ? currentFolder : config.libraryDir();
        try {
            Files.createDirectories(folder);
            new ProcessBuilder("xdg-open", folder.toString()).start();
        } catch (IOException e) {
            log.append("Não consegui abrir a pasta: " + e.getMessage(), LogLine.Kind.ERROR);
        }
    }

    private void chooseLibrary() {
        if (running != null) {
            return;
        }
        Optional<Path> dir = chooseDirectory("Escolha a pasta das músicas", config.libraryDir().toFile());
        if (dir.isEmpty()) {
            return;
        }
        if (config.usbDir().map(usb -> dir.get().startsWith(usb) || usb.startsWith(dir.get())).orElse(false)) {
            log.append("A pasta das músicas não pode ficar no pendrive.", LogLine.Kind.ERROR);
            return;
        }
        config = new AppConfig(config.clientId(), config.clientSecret(), dir.get(), config.usbDir());
        store.save(config);
        updateSettings();
        refreshFixCount();
        log.append("Pasta das músicas: " + dir.get(), LogLine.Kind.NORMAL);
    }

    /** Escolhe a pasta do pendrive e salva na configuração. Vazio se cancelar. */
    private Optional<Path> chooseUsb() {
        if (running != null) {
            return Optional.empty();
        }
        Optional<Path> chosen = chooseDirectory("Escolha a pasta do pendrive", usbStartDir());
        if (chosen.isEmpty()) {
            return Optional.empty();
        }
        Path usb = chosen.get();
        Path library = config.libraryDir().toAbsolutePath().normalize();
        if (usb.startsWith(library) || library.startsWith(usb)) {
            log.append("Escolha o pendrive, não a pasta das músicas (" + library + ").", LogLine.Kind.ERROR);
            return Optional.empty();
        }
        config = new AppConfig(config.clientId(), config.clientSecret(), config.libraryDir(), Optional.of(usb));
        store.save(config);
        updateSettings();
        log.append("Pendrive: " + usb, LogLine.Kind.NORMAL);
        return Optional.of(usb);
    }

    private Optional<Path> chooseDirectory(String dialogTitle, File start) {
        JFileChooser chooser = new JFileChooser(start);
        chooser.setDialogTitle(dialogTitle);
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return Optional.empty();
        }
        return Optional.of(chooser.getSelectedFile().toPath().toAbsolutePath().normalize());
    }

    /** Onde o Linux monta pendrives ({@code /run/media/<usuário>}); senão, a pasta pessoal. */
    private static File usbStartDir() {
        Path media = Path.of("/run/media", System.getProperty("user.name"));
        return (Files.isDirectory(media) ? media : Path.of(System.getProperty("user.home"))).toFile();
    }

    private void updateSettings() {
        libraryValue.setText(config.libraryDir().toString());
        libraryValue.setToolTipText(config.libraryDir().toString());
        String usb = config.usbDir().map(Path::toString).orElse("não escolhido");
        usbValue.setText(usb);
        usbValue.setToolTipText(usb);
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
        fix.revalidate();
    }

    // ---------------------------------------------------------------- tarefas em segundo plano

    /** Uma tarefa por vez: copiar no meio de um download levaria arquivos pela metade. */
    private void run(String activity, LogWorker.Job job, Runnable afterDone) {
        startedAt = System.currentTimeMillis();
        setBusy(activity);
        running = new LogWorker(job, lines -> lines.stream()
                .filter(l -> l.kind() != LogLine.Kind.MUTED) // saída comum do spotdl fica fora; erros aparecem
                .forEach(l -> log.append(l.text(), l.kind())), () -> {
            running = null;
            afterDone.run();
            setIdle();
            refreshFixCount(); // download e correção mudam a contagem
        });
        running.execute();
    }

    private void setBusy(String activity) {
        for (Component c : new Component[]{convert, linkField, fix, copy, chooseLibrary, changeUsb}) {
            c.setEnabled(false);
        }
        pause.setEnabled(false);
        convert.setText("Convertendo…");
        footActivity.setText(activity);
        footElapsed.setText(elapsed());
    }

    private void setIdle() {
        for (Component c : new Component[]{convert, linkField, fix, copy, chooseLibrary, changeUsb}) {
            c.setEnabled(true);
        }
        convert.setText("Converter");
        boolean canResume = !pendingLinks.isEmpty();
        pause.setText(canResume ? "Continuar fila" : "Pausar fila");
        pause.setEnabled(canResume);
        footActivity.setText(canResume ? "pausado" : "fila");
        linkField.requestFocusInWindow();
    }

    private String elapsed() {
        long s = (System.currentTimeMillis() - startedAt) / 1000;
        return "tempo %d:%02d".formatted(s / 60, s % 60);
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
}
