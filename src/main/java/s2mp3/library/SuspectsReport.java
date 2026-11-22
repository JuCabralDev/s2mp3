package s2mp3.library;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** O {@code suspeitas.txt} de uma pasta, sempre gerado a partir do manifesto. */
final class SuspectsReport {

    static final String FILE_NAME = "suspeitas.txt";

    private SuspectsReport() {
    }

    /**
     * Reescreve o relatório: lista as suspeitas de todas as execuções, menos as de arquivos
     * que você já apagou. Sem suspeitas, o arquivo some.
     */
    static void write(Path folder, Manifest manifest) {
        List<Manifest.Entry> suspects = manifest.tracks().stream()
                .filter(e -> LibraryProblems.isSuspect(folder, e))
                .toList();
        Path report = folder.resolve(FILE_NAME);
        try {
            if (suspects.isEmpty()) {
                Files.deleteIfExists(report);
                return;
            }
            StringBuilder text = new StringBuilder(
                    "Faixas que podem ter vindo do vídeo errado (ao vivo, remix, cover...). Confira ouvindo.\n"
                            + "Para corrigir: botão \"Corrigir faixas\" no s2mp3.\n");
            for (Manifest.Entry e : suspects) {
                text.append('\n').append(e.file()).append('\n');
                e.suspicions().forEach(reason -> text.append("  - ").append(reason).append('\n'));
                if (e.video() != null) {
                    text.append("  vídeo: ").append(e.video()).append('\n');
                }
            }
            Files.writeString(report, text);
        } catch (IOException ex) {
            throw new UncheckedIOException("Não consegui gravar " + report, ex);
        }
    }
}
