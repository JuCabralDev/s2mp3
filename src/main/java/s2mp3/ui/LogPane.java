package s2mp3.ui;

import javax.swing.BorderFactory;
import javax.swing.JTextPane;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.Color;
import java.awt.Font;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.Map;

/**
 * Log como no design: horário em cinza e a mensagem na cor do tipo de linha.
 * Só deve ser usado na thread do Swing (EDT).
 */
final class LogPane extends JTextPane {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final Map<LogLine.Kind, SimpleAttributeSet> styles = new EnumMap<>(LogLine.Kind.class);
    private final SimpleAttributeSet time;

    LogPane(Theme theme, Font font) {
        setEditable(false);
        setFont(font);
        setBackground(theme.darkBackground());
        setForeground(theme.foreground());
        setCaretColor(theme.darkBackground());
        setSelectionColor(theme.selection());
        setSelectedTextColor(theme.foreground());
        setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));

        time = style(theme.muted(), false);
        styles.put(LogLine.Kind.NORMAL, style(theme.foreground(), false));
        styles.put(LogLine.Kind.MUTED, style(theme.muted(), false));
        styles.put(LogLine.Kind.HEADING, style(theme.accent(), false));
        styles.put(LogLine.Kind.SUCCESS, style(theme.success(), false));
        styles.put(LogLine.Kind.WARNING, style(theme.warning(), false));
        styles.put(LogLine.Kind.ERROR, style(theme.error(), false));
    }

    /** Sempre na largura do painel: sem isso, um link comprido sem espaços desliga a quebra de linha. */
    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    void append(String text, LogLine.Kind kind) {
        StyledDocument doc = getStyledDocument();
        try {
            doc.insertString(doc.getLength(), LocalTime.now().format(TIME) + "  ", time);
            doc.insertString(doc.getLength(), text.strip() + "\n", styles.get(kind));
        } catch (BadLocationException e) {
            throw new IllegalStateException(e); // fim do documento é sempre válido
        }
        setCaretPosition(doc.getLength()); // rola para a última linha
    }

    private static SimpleAttributeSet style(Color color, boolean bold) {
        SimpleAttributeSet s = new SimpleAttributeSet();
        StyleConstants.setForeground(s, color);
        StyleConstants.setBold(s, bold);
        return s;
    }
}
