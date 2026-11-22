package s2mp3.ui;

import javax.swing.JTextPane;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.Color;
import java.awt.Font;
import java.util.EnumMap;
import java.util.Map;

/** Log rolando, com uma cor por tipo de linha. Só deve ser usado na thread do Swing (EDT). */
final class LogPane extends JTextPane {

    private final Map<LogLine.Kind, SimpleAttributeSet> styles = new EnumMap<>(LogLine.Kind.class);

    LogPane(Theme theme, Font font) {
        setEditable(false);
        setFont(font);
        setBackground(theme.darkBackground());
        setForeground(theme.foreground());
        setCaretColor(theme.foreground());
        setSelectionColor(theme.selection());
        setSelectedTextColor(theme.foreground());

        styles.put(LogLine.Kind.NORMAL, style(theme.foreground(), false));
        styles.put(LogLine.Kind.MUTED, style(theme.muted(), false));
        styles.put(LogLine.Kind.HEADING, style(theme.accent(), true));
        styles.put(LogLine.Kind.SUCCESS, style(theme.success(), false));
        styles.put(LogLine.Kind.WARNING, style(theme.warning(), true));
        styles.put(LogLine.Kind.ERROR, style(theme.error(), true));
    }

    void append(String text, LogLine.Kind kind) {
        StyledDocument doc = getStyledDocument();
        try {
            doc.insertString(doc.getLength(), text + "\n", styles.get(kind));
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
