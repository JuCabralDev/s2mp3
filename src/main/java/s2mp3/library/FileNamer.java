package s2mp3.library;

import java.text.Normalizer;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Nomes de arquivo e pasta seguros para pendrive FAT32 e rádio de carro:
 * {@code 01 - Artista, Outro - Musica.mp3}, sem acentos, emojis nem caracteres proibidos.
 * Os acentos continuam nas tags ID3 — só os nomes são simplificados.
 */
public final class FileNamer {

    /** Tamanho máximo do nome sem a extensão; folga bem abaixo dos 255 do FAT32. */
    static final int MAX_BASE_LENGTH = 120;

    private static final String PLACEHOLDER = "Desconhecido";
    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");
    /** Emojis e símbolos (So, Sk) e caracteres invisíveis de formatação, como o "joiner" dos emojis (Cf). */
    private static final Pattern SYMBOLS = Pattern.compile("[\\p{So}\\p{Sk}\\p{Cf}]+");
    private static final Pattern CONTROL = Pattern.compile("\\p{Cntrl}");
    private static final Pattern SEPARATORS = Pattern.compile("[/\\\\|]");
    private static final Pattern OTHER_FORBIDDEN = Pattern.compile("[?*\"<>]");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private FileNamer() {
    }

    /**
     * @param number posição da faixa (começa em 1)
     * @param digits quantos dígitos o número tem (veja {@link #digitsFor(int)})
     */
    public static String fileName(int number, int digits, List<String> artists, String title) {
        String name = ("%0" + digits + "d - %s - %s")
                .formatted(number, sanitize(String.join(", ", artists)), sanitize(title));
        return truncate(name) + ".mp3";
    }

    /** Dígitos para numerar uma lista de {@code total} faixas: no mínimo 2. */
    public static int digitsFor(int total) {
        return Math.max(2, String.valueOf(total).length());
    }

    /** Remove acentos, emojis e tudo que o FAT32 não aceita. Nunca devolve string vazia. */
    public static String sanitize(String text) {
        return sanitizeOr(text, PLACEHOLDER);
    }

    /** Como {@link #sanitize(String)}, mas usa {@code fallback} se não sobrar nada (ex.: nome só com emojis). */
    public static String sanitizeOr(String text, String fallback) {
        String s = Normalizer.normalize(text == null ? "" : text, Normalizer.Form.NFD);
        s = COMBINING_MARKS.matcher(s).replaceAll("");
        s = SYMBOLS.matcher(s).replaceAll("");
        s = CONTROL.matcher(s).replaceAll(" ");
        s = s.replace(":", " - ");
        s = SEPARATORS.matcher(s).replaceAll("-");
        s = OTHER_FORBIDDEN.matcher(s).replaceAll("");
        s = WHITESPACE.matcher(s).replaceAll(" ");
        s = stripTrailingDotsAndSpaces(s.strip());
        return s.isEmpty() ? fallback : truncate(s);
    }

    private static String truncate(String name) {
        if (name.length() <= MAX_BASE_LENGTH) {
            return name;
        }
        return stripTrailingDotsAndSpaces(name.substring(0, MAX_BASE_LENGTH));
    }

    private static String stripTrailingDotsAndSpaces(String s) {
        int end = s.length();
        while (end > 0 && (s.charAt(end - 1) == '.' || s.charAt(end - 1) == ' ')) {
            end--;
        }
        return s.substring(0, end);
    }
}
