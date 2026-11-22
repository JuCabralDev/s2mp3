package s2mp3.ui;

import java.util.Locale;
import java.util.regex.Pattern;

/** Decide a cor de cada linha do log. */
public final class LogLine {

    public enum Kind { NORMAL, MUTED, HEADING, SUCCESS, WARNING, ERROR }

    private static final Pattern TOOL_ERROR = Pattern.compile("error", Pattern.CASE_INSENSITIVE);

    private LogLine() {
    }

    /** Mensagens do próprio app (veja {@code LibraryImporter}). */
    public static Kind app(String line) {
        String lower = line.toLowerCase(Locale.ROOT);
        if (line.startsWith("⚠") || line.startsWith("    ") || lower.contains("não consegui")) {
            return Kind.WARNING; // "    " = motivo de uma suspeita, logo abaixo do "⚠ SUSPEITA"
        }
        if (lower.contains("falhou:") || line.startsWith("Erro")) {
            return Kind.ERROR;
        }
        if (line.startsWith("Pronto:") || line.startsWith("Copiado:") || line.startsWith("Corrigida:")
                || line.startsWith("Marcada como certa:")) {
            return Kind.SUCCESS;
        }
        if (line.startsWith("Buscando no Spotify") || line.startsWith("Concluído") || line.startsWith("──")) {
            return Kind.HEADING;
        }
        return Kind.NORMAL;
    }

    /** Saída do spotdl: muito detalhe, então fica apagada — menos os erros. */
    public static Kind tool(String line) {
        return TOOL_ERROR.matcher(line).find() ? Kind.ERROR : Kind.MUTED;
    }
}
