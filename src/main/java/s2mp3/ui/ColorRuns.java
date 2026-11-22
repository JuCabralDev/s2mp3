package s2mp3.ui;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;

/** Texto em trechos de cores diferentes, numa linha (barra de resumo e onda de progresso). */
final class ColorRuns extends JComponent {

    record Run(String text, Color color) {
    }

    private List<Run> runs = List.of();

    ColorRuns(Font font) {
        setFont(font);
        setOpaque(false);
    }

    void setRuns(List<Run> runs) {
        this.runs = new ArrayList<>(runs);
        revalidate();
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(getFont());
        int width = runs.stream().mapToInt(r -> fm.stringWidth(r.text())).sum();
        return new Dimension(width, fm.getHeight());
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setFont(getFont());
        FontMetrics fm = g2.getFontMetrics();
        int y = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
        int x = 0;
        for (Run run : runs) {
            if (x >= getWidth()) {
                break; // o que não cabe é cortado, como o overflow: hidden do design
            }
            g2.setColor(run.color());
            g2.drawString(run.text(), x, y);
            x += fm.stringWidth(run.text());
        }
        g2.dispose();
    }
}
