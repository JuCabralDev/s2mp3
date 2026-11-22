package s2mp3.ui;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;

/** Barra de rolagem fina e escura, sem setas (a padrão do Swing é clara e destoa do design). */
final class DarkScrollBar extends BasicScrollBarUI {

    private final Theme theme;

    private DarkScrollBar(Theme theme) {
        this.theme = theme;
    }

    static void apply(JScrollPane scroll, Theme theme) {
        scroll.getVerticalScrollBar().setUI(new DarkScrollBar(theme));
        scroll.getHorizontalScrollBar().setUI(new DarkScrollBar(theme));
        scroll.getVerticalScrollBar().setPreferredSize(new Dimension(10, 0));
        scroll.getHorizontalScrollBar().setPreferredSize(new Dimension(0, 10));
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        // Sem isso o Swing pinta o fundo da barra com o cinza claro padrão.
        scroll.getVerticalScrollBar().setOpaque(false);
        scroll.getHorizontalScrollBar().setOpaque(false);
        scroll.setBackground(scroll.getViewport().getBackground()); // o que aparece atrás da barra
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
    }

    @Override
    protected void paintTrack(Graphics g, JComponent c, Rectangle r) {
        // trilho invisível
    }

    @Override
    protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
        if (r.isEmpty()) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(isThumbRollover() ? theme.muted() : theme.control());
        g2.fillRoundRect(r.x + 2, r.y + 2, r.width - 4, r.height - 4, 6, 6);
        g2.dispose();
    }

    @Override
    protected JButton createDecreaseButton(int orientation) {
        return invisible();
    }

    @Override
    protected JButton createIncreaseButton(int orientation) {
        return invisible();
    }

    private static JButton invisible() {
        JButton b = new JButton();
        b.setPreferredSize(new Dimension(0, 0));
        b.setMinimumSize(new Dimension(0, 0));
        b.setMaximumSize(new Dimension(0, 0));
        return b;
    }
}
