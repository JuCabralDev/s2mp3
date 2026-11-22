package s2mp3.ui;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.RenderingHints;

/** Peças visuais do design (botões, painéis arredondados, rótulos) em Swing puro. */
final class Ui {

    private Ui() {
    }

    static JLabel label(String text, Font font, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(font);
        l.setForeground(color);
        return l;
    }

    static Font size(Font base, float px) {
        return base.deriveFont(px);
    }

    static Font bold(Font base, float px) {
        return base.deriveFont(Font.BOLD, px);
    }

    /** Painel transparente com espaçamento interno. */
    static JPanel padded(LayoutManager layout, int top, int left, int bottom, int right) {
        JPanel p = new JPanel(layout);
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(top, left, bottom, right));
        return p;
    }

    /** Painel de cantos arredondados, com fundo e borda de 1px. */
    static class RoundedPanel extends JPanel {
        private final Color fill;
        private final Color stroke;
        private final int radius;

        RoundedPanel(LayoutManager layout, Color fill, Color stroke, int radius) {
            super(layout);
            this.fill = fill;
            this.stroke = stroke;
            this.radius = radius;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(fill);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius * 2, radius * 2);
            if (stroke != null) {
                g2.setColor(stroke);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius * 2, radius * 2);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /**
     * Botão chapado de cantos arredondados: {@code primary} = fundo de destaque (ex.: "Converter"),
     * senão só contorno (ex.: "Pausar fila"). Mostra o anel de foco do design ao navegar pelo teclado.
     */
    static final class FlatButton extends JButton {
        private final Theme theme;
        private final boolean primary;
        private final int height;

        FlatButton(String text, Font font, Theme theme, boolean primary, int height) {
            super(text);
            this.theme = theme;
            this.primary = primary;
            this.height = height;
            setFont(font);
            setForeground(primary ? theme.background() : theme.foreground());
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(0, primary ? 28 : 16, 0, primary ? 28 : 16));
        }

        /** Largura pelo texto atual (ele muda: "Corrigir faixas (3)"), altura fixa do design. */
        @Override
        public Dimension getPreferredSize() {
            return new Dimension(super.getPreferredSize().width, height);
        }

        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, height);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth() - 1;
            int h = getHeight() - 1;
            boolean hover = getModel().isRollover() && isEnabled();
            if (primary) {
                Color fill = isEnabled() ? theme.accent() : theme.control();
                g2.setColor(hover ? fill.brighter() : fill);
                g2.fillRoundRect(0, 0, w, h, 12, 12);
            } else {
                if (hover) {
                    g2.setColor(theme.busyRow());
                    g2.fillRoundRect(0, 0, w, h, 12, 12);
                }
                g2.setColor(theme.control());
                g2.drawRoundRect(0, 0, w, h, 12, 12);
            }
            if (isFocusOwner()) {
                g2.setColor(theme.accent());
                g2.setStroke(new BasicStroke(2f));
                g2.drawRoundRect(1, 1, w - 2, h - 2, 12, 12);
            }
            g2.dispose();
            setForeground(isEnabled() ? (primary ? theme.background() : theme.foreground()) : theme.muted());
            super.paintComponent(g);
        }
    }

    /**
     * {@link FlowLayout} que quebra linha e informa a altura certa ao container (o FlowLayout
     * comum esconde o que não cabe numa linha só).
     */
    static final class WrapLayout extends FlowLayout {

        WrapLayout(int align, int hgap, int vgap) {
            super(align, hgap, vgap);
        }

        @Override
        public Dimension preferredLayoutSize(Container target) {
            return size(target, true);
        }

        @Override
        public Dimension minimumLayoutSize(Container target) {
            Dimension d = size(target, false);
            d.width -= getHgap() + 1;
            return d;
        }

        private Dimension size(Container target, boolean preferred) {
            synchronized (target.getTreeLock()) {
                int width = target.getSize().width;
                Container c = target;
                while (width == 0 && c.getParent() != null) {
                    c = c.getParent();
                    width = c.getSize().width;
                }
                if (width == 0) {
                    width = Integer.MAX_VALUE;
                }
                Insets in = target.getInsets();
                int maxWidth = width - (in.left + in.right + getHgap() * 2);
                Dimension dim = new Dimension(0, 0);
                int rowWidth = 0;
                int rowHeight = 0;
                for (Component m : target.getComponents()) {
                    if (!m.isVisible()) {
                        continue;
                    }
                    Dimension d = preferred ? m.getPreferredSize() : m.getMinimumSize();
                    if (rowWidth + d.width > maxWidth) {
                        dim.width = Math.max(dim.width, rowWidth);
                        dim.height += rowHeight + getVgap();
                        rowWidth = 0;
                        rowHeight = 0;
                    }
                    if (rowWidth != 0) {
                        rowWidth += getHgap();
                    }
                    rowWidth += d.width;
                    rowHeight = Math.max(rowHeight, d.height);
                }
                dim.width = Math.max(dim.width, rowWidth);
                dim.height += rowHeight;
                dim.width += in.left + in.right + getHgap() * 2;
                dim.height += in.top + in.bottom + getVgap() * 2;
                Container scroll = SwingUtilities.getAncestorOfClass(javax.swing.JScrollPane.class, target);
                if (scroll != null && target.isValid()) {
                    dim.width -= getHgap() + 1;
                }
                return dim;
            }
        }
    }

    /**
     * Conteúdo que acompanha a largura da janela e só rola na vertical quando não cabe
     * (abaixo da altura mínima); se couber, estica para ocupar a altura toda.
     */
    static class Page extends JPanel implements javax.swing.Scrollable {

        Page(LayoutManager layout) {
            super(layout);
            setOpaque(false);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(java.awt.Rectangle visible, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(java.awt.Rectangle visible, int orientation, int direction) {
            return visible.height - 32;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return getParent() instanceof javax.swing.JViewport v && v.getHeight() >= getMinimumSize().height;
        }
    }

    /** Linha fina na parte de baixo (ou de cima) de um componente. */
    static void line(JComponent c, Color color, boolean bottom) {
        c.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(bottom ? 0 : 1, 0, bottom ? 1 : 0, 0, color), c.getBorder()));
    }
}
