package s2mp3.ui;

import s2mp3.download.YouTubeLink;
import s2mp3.library.LibraryProblems;
import s2mp3.library.Manifest;
import s2mp3.library.TrackFixer;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.WindowConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Optional;

/** Lista as faixas suspeitas e as que falharam, e deixa corrigir uma de cada vez. */
final class FixDialog extends JDialog {

    /** Pedido para baixar a faixa de um vídeo escolhido (o download roda fora da janela). */
    record Request(LibraryProblems.Problem problem, String videoLink) {
    }

    private final Theme theme;
    private final Font font;
    private final Path library;
    private final TrackFixer fixer;
    private final DefaultListModel<LibraryProblems.Problem> model = new DefaultListModel<>();
    private final JList<LibraryProblems.Problem> list = new JList<>(model);
    private final JLabel title;
    private final JTextArea details;
    private final JTextField link = new JTextField();
    private final JLabel error;
    private final JButton openCurrent;
    private final JButton search;
    private final JButton accept;
    private final JButton download;
    private Request result;

    /** @param fixer só é usado aqui para "Está certa", que é instantâneo */
    FixDialog(JFrame owner, Theme theme, Font font, Path library, TrackFixer fixer) {
        super(owner, "s2mp3 — corrigir faixas", true);
        this.theme = theme;
        this.font = font;
        this.library = library;
        this.fixer = fixer;

        title = label("", font.deriveFont(Font.BOLD), theme.foreground());

        list.setFont(font);
        list.setBackground(theme.darkBackground());
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(new ProblemRenderer());
        list.addListSelectionListener(e -> showSelected());

        details = new JTextArea(4, 60);
        details.setEditable(false);
        details.setLineWrap(true);
        details.setWrapStyleWord(true);
        details.setFont(font);
        details.setBackground(theme.background());
        details.setForeground(theme.foreground());

        link.setFont(font);
        link.setBackground(theme.darkBackground());
        link.setForeground(theme.foreground());
        link.setCaretColor(theme.accent());
        link.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(theme.selection()), BorderFactory.createEmptyBorder(4, 6, 4, 6)));
        link.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                updateButtons();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                updateButtons();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                updateButtons();
            }
        });

        error = label(" ", font, theme.error());

        openCurrent = button("Abrir vídeo atual", theme.selection(), theme.foreground());
        openCurrent.addActionListener(e -> selected().map(p -> p.entry().video()).ifPresent(this::open));
        search = button("Procurar no YouTube", theme.selection(), theme.foreground());
        search.addActionListener(e -> selected().ifPresent(p -> open(searchUrl(p.entry()))));
        accept = button("Está certa", theme.selection(), theme.success());
        accept.addActionListener(e -> acceptSelected());
        download = button("Baixar deste vídeo", theme.accent(), theme.darkBackground());
        download.addActionListener(e -> downloadSelected());
        getRootPane().setDefaultButton(download);
        JButton close = button("Fechar", theme.background(), theme.muted());
        close.addActionListener(e -> dispose());

        JPanel linkRow = new JPanel(new BorderLayout(8, 0));
        linkRow.setOpaque(false);
        linkRow.add(label("Link do YouTube:", font, theme.foreground()), BorderLayout.WEST);
        linkRow.add(link, BorderLayout.CENTER);

        JPanel buttons = row(openCurrent, search, Box.createHorizontalGlue(), accept, download, close);

        JPanel bottom = new JPanel();
        bottom.setOpaque(false);
        bottom.setLayout(new BoxLayout(bottom, BoxLayout.Y_AXIS));
        for (JPanel p : new JPanel[]{wrap(details), linkRow, wrap(error), buttons}) {
            p.setAlignmentX(Component.LEFT_ALIGNMENT);
            bottom.add(p);
            bottom.add(Box.createVerticalStrut(8));
        }

        // Sem rolagem horizontal: nome comprido é cortado com "…" (o nome inteiro aparece no detalhe).
        JScrollPane listScroll = new JScrollPane(list, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        listScroll.setBorder(BorderFactory.createLineBorder(theme.selection()));
        listScroll.getViewport().setBackground(theme.darkBackground());

        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setBackground(theme.background());
        root.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        root.add(title, BorderLayout.NORTH);
        root.add(listScroll, BorderLayout.CENTER);
        root.add(bottom, BorderLayout.SOUTH);

        setContentPane(root);
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setSize(new Dimension(900, 560));
        setLocationRelativeTo(owner);
        reload();
    }

    /** Mostra a janela e espera. Vazio se fechou sem pedir download. */
    Optional<Request> ask() {
        setVisible(true);
        return Optional.ofNullable(result);
    }

    private void reload() {
        model.clear();
        LibraryProblems.find(library).forEach(model::addElement);
        title.setText(model.isEmpty()
                ? "Nenhuma faixa para corrigir."
                : "%d faixa(s) para conferir. Escolha uma, cole o link certo do YouTube e baixe.".formatted(model.size()));
        if (!model.isEmpty()) {
            list.setSelectedIndex(0);
        }
        showSelected();
    }

    private void showSelected() {
        error.setText(" ");
        link.setText("");
        Optional<LibraryProblems.Problem> problem = selected();
        if (problem.isEmpty()) {
            details.setText("");
        } else {
            Manifest.Entry e = problem.get().entry();
            StringBuilder text = new StringBuilder(describe(problem.get()).strip()).append('\n');
            if (problem.get().failed()) {
                text.append("Falhou no download (ex.: o vídeo escolhido pelo spotdl tem restrição de idade).\n");
            } else {
                e.suspicions().forEach(r -> text.append("• ").append(r).append('\n'));
            }
            text.append("Vídeo atual: ").append(e.video() == null ? "nenhum" : e.video());
            details.setText(text.toString());
            details.setCaretPosition(0);
        }
        updateButtons();
    }

    private void updateButtons() {
        Optional<LibraryProblems.Problem> problem = selected();
        openCurrent.setEnabled(problem.map(p -> p.entry().video() != null).orElse(false));
        search.setEnabled(problem.isPresent());
        accept.setEnabled(problem.map(p -> !p.failed()).orElse(false));
        download.setEnabled(problem.isPresent() && !link.getText().isBlank());
    }

    private void acceptSelected() {
        selected().ifPresent(p -> {
            fixer.accept(p.folder(), p.entry().id());
            reload();
        });
    }

    private void downloadSelected() {
        Optional<LibraryProblems.Problem> problem = selected();
        if (problem.isEmpty()) {
            return;
        }
        try {
            YouTubeLink.parse(link.getText()); // confere aqui para mostrar o erro sem fechar a janela
        } catch (IllegalArgumentException e) {
            error.setText(e.getMessage());
            return;
        }
        result = new Request(problem.get(), link.getText().strip());
        dispose();
    }

    private Optional<LibraryProblems.Problem> selected() {
        return Optional.ofNullable(list.getSelectedValue());
    }

    private static String searchUrl(Manifest.Entry e) {
        String query = String.join(" ", e.artists()) + " " + e.title();
        return "https://www.youtube.com/results?search_query=" + URLEncoder.encode(query, StandardCharsets.UTF_8);
    }

    /** No Linux, {@code java.awt.Desktop} costuma não funcionar fora do GNOME; o xdg-open sempre existe. */
    private void open(String url) {
        try {
            new ProcessBuilder("xdg-open", url).start();
        } catch (IOException e) {
            error.setText("Não consegui abrir o navegador: " + e.getMessage());
        }
    }

    private static String describe(LibraryProblems.Problem p) {
        Manifest.Entry e = p.entry();
        String name = e.file() != null
                ? e.file()
                : "%02d - %s - %s".formatted(e.number(), String.join(", ", e.artists()), e.title());
        return "%s  %s / %s".formatted(p.failed() ? "[falhou]  " : "[suspeita]", p.folder().getFileName(), name);
    }

    private final class ProblemRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                      boolean isSelected, boolean cellHasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            LibraryProblems.Problem p = (LibraryProblems.Problem) value;
            setText(describe(p));
            setFont(font);
            setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));
            setForeground(p.failed() ? theme.error() : theme.warning());
            setBackground(isSelected ? theme.selection() : theme.darkBackground());
            return this;
        }
    }

    private JPanel wrap(Component c) {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.add(c, BorderLayout.CENTER);
        return p;
    }

    private static JPanel row(Component... items) {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.X_AXIS));
        for (int i = 0; i < items.length; i++) {
            if (i > 0) {
                p.add(Box.createHorizontalStrut(6));
            }
            p.add(items[i]);
        }
        return p;
    }

    private JLabel label(String text, Font f, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(f);
        l.setForeground(color);
        return l;
    }

    private JButton button(String text, Color background, Color foreground) {
        JButton b = new JButton(text);
        b.setFont(font.deriveFont(Font.BOLD));
        b.setBackground(new Color(background.getRGB()));
        b.setForeground(new Color(foreground.getRGB()));
        b.setFocusPainted(false);
        b.setBorder(BorderFactory.createEmptyBorder(5, 12, 5, 12));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }
}
