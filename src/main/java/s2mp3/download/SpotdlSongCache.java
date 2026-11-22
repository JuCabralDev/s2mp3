package s2mp3.download;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Guarda o que o {@code spotdl save} devolveu, faixa por faixa, para o download não precisar
 * consultar o Spotify de novo: passar links faz o spotdl refazer a consulta (~25 s por lote),
 * passar um arquivo {@code .spotdl} não.
 */
final class SpotdlSongCache {

    /**
     * @param saveFile conteúdo de um {@code .spotdl} com as faixas conhecidas, ou {@code null} se nenhuma
     * @param urls     links das faixas que não estavam guardadas (o spotdl consulta essas)
     */
    record Batch(String saveFile, List<String> urls) {

        Batch {
            urls = List.copyOf(urls);
        }
    }

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** id da faixa → objeto JSON original, com todos os campos (o spotdl usa vários nas tags). */
    private final Map<String, JsonNode> songs = new HashMap<>();

    void remember(String saveFileJson) {
        try {
            for (JsonNode song : MAPPER.readTree(saveFileJson)) {
                songs.put(song.path("song_id").asText(), song);
            }
        } catch (JsonProcessingException e) {
            throw new DownloadException("Não entendi os metadados devolvidos pelo spotdl", e);
        }
    }

    Batch prepare(List<Track> tracks) {
        ArrayNode known = MAPPER.createArrayNode();
        List<String> urls = new ArrayList<>();
        for (Track track : tracks) {
            JsonNode song = songs.get(track.id());
            if (song == null) {
                urls.add(track.url());
            } else {
                known.add(song);
            }
        }
        return new Batch(known.isEmpty() ? null : known.toString(), urls);
    }
}
