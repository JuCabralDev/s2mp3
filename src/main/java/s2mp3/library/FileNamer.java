package s2mp3.library;

import java.text.Normalizer;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Nomes de arquivo seguros para pendrive FAT32 e rádio de carro:
 * {@code 01 - Artista, Outro - Musica.mp3}, sem acentos e sem caracteres proibidos.
 * Os acentos continuam nas tags ID3 — só o nome do arquivo é simplificado.
 */
public final class FileNamer {

    /** Tamanho máximo do nome sem a extensão; folga bem abaixo dos 255 do FAT32. */
    static final int MAX_BASE_LENGTH = 120;

    private static final String PLACEHOLDER = "Desconhecido";
    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern CONTROL = Pattern.compile("\\p{Cntrl}");
    private static final Pattern SEPARATORS = Pattern.compile("[/\\\\|]");
    private static final Pattern OTHER_FORBIDDEN = Pattern.compile("[?*\"<>]");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private FileNamer() {
    }

    /**
     * @param number posição da faixa (começa em 1)
     * @param total  total de faixas da lista; define quantos dígitos o número tem (mínimo 2)
     */
    public static String fileName(int number, int total, List<String> artists, String title) {
        int width = Math.max(2, String.valueOf(total).length());
        String artistPart = sanitize(String.join(", ", artists));
        String base = "%0" + width + "d - %s - %s";
        String name = base.formatted(number, artistPart, sanitize(title));
        return truncate(name) + ".mp3";
    }

    /** Remove acentos e tudo que o FAT32 não aceita. Nunca devolve string vazia. */
    public static String sanitize(String text) {
        String s = Normalizer.normalize(text, Normalizer.Form.NFD);
        s = COMBINING_MARKS.matcher(s).replaceAll("");
        s = CONTROL.matcher(s).replaceAll(" ");
        s = s.replace(":", " - ");
        s = SEPARATORS.matcher(s).replaceAll("-");
        s = OTHER_FORBIDDEN.matcher(s).replaceAll("");
        s = WHITESPACE.matcher(s).replaceAll(" ");
        s = stripTrailingDotsAndSpaces(s.strip());
        return s.isEmpty() ? PLACEHOLDER : s;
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
