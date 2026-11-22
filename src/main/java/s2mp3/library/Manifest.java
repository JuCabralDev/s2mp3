package s2mp3.library;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Conteúdo do {@code .s2mp3.json} de uma pasta: o que já foi baixado e com qual número.
 * Os números nunca mudam depois de atribuídos.
 *
 * @param source link canônico da playlist/álbum (ou {@code avulsas})
 * @param digits dígitos da numeração, fixados no primeiro download
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Manifest(String source, String name, int digits, List<Entry> tracks) {

    public Manifest {
        tracks = List.copyOf(tracks);
    }

    /**
     * @param file        nome do MP3, ou {@code null} se ainda não foi baixado (falhou): o número fica
     *                    reservado e a próxima tentativa usa o mesmo, para não bagunçar a ordem.
     * @param video       link do vídeo de onde o áudio veio, se conhecido
     * @param suspicions  motivos para desconfiar que veio o vídeo errado; vazio se está tudo certo
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Entry(String id, int number, String file, String title, List<String> artists,
                        String video, List<String> suspicions) {

        public Entry {
            artists = List.copyOf(artists);
            // Manifestos da etapa 3 não têm o campo.
            suspicions = suspicions == null ? List.of() : List.copyOf(suspicions);
        }

        @JsonIgnore
        public boolean pending() {
            return file == null;
        }
    }

    /** Acrescenta a faixa, ou substitui a entrada com o mesmo id (ex.: a reserva de uma faixa pendente). */
    public Manifest withEntry(Entry entry) {
        List<Entry> all = new ArrayList<>(tracks);
        all.removeIf(e -> e.id().equals(entry.id()));
        all.add(entry);
        all.sort(Comparator.comparingInt(Entry::number));
        return new Manifest(source, name, digits, all);
    }

    public int lastNumber() {
        return tracks.stream().mapToInt(Entry::number).max().orElse(0);
    }
}
