package s2mp3.ui;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.List;

/** A tabela de faixas do design: #, faixa (título e artistas), tempo, progresso e status. */
final class TrackTable extends Ui.RoundedPanel {

    static final int WAVE_LENGTH = 24;
    private static final String[] COLUMNS = {"#", "faixa", "tempo", "progresso", "status"};
    private static final int[] WIDTHS = {56, 0, 80, 0, 170};

    private final Theme theme;
    private final Font font;
    private final Rows model = new Rows();
    private final JTable table;
    private final CardLayout cards = new CardLayout();
    private final JPanel body = new JPanel(cards);
    private boolean paused;
    private int phase;

    TrackTable(Theme theme, Font font) {
        super(new BorderLayout(), theme.table(), theme.border(), 8);
        this.theme = theme;
        this.font = font;

        table = new JTable(model);
        table.setFont(font);
        table.setRowHeight(58);
        table.setBackground(theme.table());
        table.setForeground(theme.foreground());
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(theme.rowBorder());
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setFocusable(false);
        table.setRowSelectionAllowed(false);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.setDefaultRenderer(Object.class, new CellRenderer());

        JTableHeader header = table.getTableHeader();
        header.setReorderingAllowed(false);
        header.setResizingAllowed(false);
        header.setDefaultRenderer(new HeaderRenderer());
        header.setBackground(theme.table());

        // #, tempo e status: largura fixa. Faixa e progresso dividem o resto; numa janela estreita
        // a onda encolhe (é cortada) antes do nome da faixa.
        int waveWidth = table.getFontMetrics(Ui.size(font, 18)).stringWidth("█".repeat(WAVE_LENGTH)) + 40;
        for (int i = 0; i < COLUMNS.length; i++) {
            TableColumn column = table.getColumnModel().getColumn(i);
            if (i == 1) {
                column.setMinWidth(180);
                column.setPreferredWidth(420);
            } else if (i == 3) {
                column.setMinWidth(60);
                column.setMaxWidth(waveWidth);
                column.setPreferredWidth(waveWidth);
            } else {
                column.setMinWidth(WIDTHS[i]);
                column.setMaxWidth(WIDTHS[i]);
                column.setPreferredWidth(WIDTHS[i]);
            }
        }

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder(1, 1, 1, 1));
        scroll.setOpaque(false);
        scroll.getViewport().setBackground(theme.table());
        DarkScrollBar.apply(scroll, theme);

        JLabel empty = Ui.label("Nenhuma faixa ainda. Cole um link acima e clique em Converter.", font, theme.muted());
        empty.setHorizontalAlignment(JLabel.CENTER);

        body.setOpaque(false);
        body.add(empty, "vazio");
        body.add(scroll, "tabela");
        add(body, BorderLayout.CENTER);
        setMinimumSize(new Dimension(200, 280)); // umas 4 faixas; abaixo disso a página rola
    }

    void update(QueueModel queue) {
        model.rows = queue.rows();
        paused = queue.paused();
        model.fireTableDataChanged();
        cards.show(body, model.rows.isEmpty() ? "vazio" : "tabela");
    }

    /** Avança a animação da onda das faixas que estão baixando. */
    boolean tick() {
        phase++;
        boolean animating = model.rows.stream().anyMatch(r -> r.state() == QueueModel.State.DOWNLOADING);
        if (animating) {
            table.repaint();
        }
        return animating;
    }

    private Color stateColor(QueueModel.State state) {
        return switch (state) {
            case ALREADY, DONE -> theme.success();
            case DOWNLOADING -> theme.accent();
            case QUEUED -> theme.muted();
            case FAILED -> theme.error();
            case SUSPECT -> theme.warning();
        };
    }

    private static final class Rows extends AbstractTableModel {
        List<QueueModel.TrackRow> rows = List.of();

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNS.length;
        }

        @Override
        public String getColumnName(int column) {
            return COLUMNS[column];
        }

        @Override
        public Object getValueAt(int row, int column) {
            return rows.get(row);
        }
    }

    private final class HeaderRenderer implements TableCellRenderer {
        private final JLabel label = Ui.label("", Ui.size(font, 13), theme.muted());

        HeaderRenderer() {
            label.setOpaque(true);
            label.setBackground(theme.table());
            label.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, theme.border()),
                    BorderFactory.createEmptyBorder(12, 20, 12, 8)));
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object value, boolean selected, boolean focus,
                                                       int row, int column) {
            label.setText(String.valueOf(value));
            return label;
        }
    }

    private final class CellRenderer implements TableCellRenderer {
        private final JLabel text = Ui.label("", Ui.size(font, 13), theme.muted());
        private final JPanel trackCell = new JPanel(new GridLayout(2, 1));
        private final JLabel title = Ui.label("", Ui.bold(font, 15), theme.foreground());
        private final JLabel artists = Ui.label("", Ui.size(font, 13), theme.muted());
        private final JPanel waveCell = new JPanel(new BorderLayout());
        private final ColorRuns wave = new ColorRuns(Ui.size(font, 18));

        CellRenderer() {
            text.setOpaque(true);
            trackCell.add(title);
            trackCell.add(artists);
            waveCell.add(wave, BorderLayout.CENTER);
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object value, boolean selected, boolean focus,
                                                       int row, int column) {
            QueueModel.TrackRow r = (QueueModel.TrackRow) value;
            Color bg = r.state() == QueueModel.State.DOWNLOADING ? theme.busyRow() : theme.table();
            switch (column) {
                case 1 -> {
                    title.setText(r.title());
                    artists.setText(r.artists());
                    trackCell.setBackground(bg);
                    trackCell.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
                    return trackCell;
                }
                case 3 -> {
                    wave.setRuns(waveRuns(r));
                    waveCell.setBackground(bg);
                    waveCell.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
                    return waveCell;
                }
                default -> {
                    text.setBackground(bg);
                    text.setBorder(BorderFactory.createEmptyBorder(0, column == 0 ? 20 : 8, 0, 8));
                    if (column == 0) {
                        text.setText(r.number());
                        text.setForeground(theme.muted());
                        text.setFont(Ui.size(font, 13));
                    } else if (column == 2) {
                        text.setText(r.duration());
                        text.setForeground(theme.muted());
                        text.setFont(Ui.size(font, 13));
                    } else {
                        text.setText(QueueModel.statusText(r.state(), paused));
                        text.setForeground(stateColor(r.state()));
                        text.setFont(font.deriveFont(Font.BOLD, 13f));
                    }
                    return text;
                }
            }
        }

        /** Pronta: onda cheia. Baixando: enchendo em loop. Na fila ou com erro: vazia. */
        private List<ColorRuns.Run> waveRuns(QueueModel.TrackRow r) {
            String w = Wave.of(r.seed() + 2, WAVE_LENGTH);
            int filled = switch (r.state()) {
                case ALREADY, DONE, SUSPECT -> WAVE_LENGTH;
                case DOWNLOADING -> phase % (WAVE_LENGTH + 1);
                case QUEUED, FAILED -> 0;
            };
            Color fill = r.state() == QueueModel.State.SUSPECT ? theme.warning()
                    : r.state() == QueueModel.State.DOWNLOADING ? theme.accent() : theme.success();
            return List.of(new ColorRuns.Run(w.substring(0, filled), fill),
                    new ColorRuns.Run(w.substring(filled), theme.empty()));
        }
    }
}
