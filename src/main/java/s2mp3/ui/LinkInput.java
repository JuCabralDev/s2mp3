package s2mp3.ui;

import s2mp3.download.SpotifyLink;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * O que foi colado no campo de links: vários links separados por espaço ou quebra de linha.
 *
 * @param links   links válidos, na forma canônica, sem repetição e na ordem em que foram colados
 * @param invalid trechos que não são link de faixa, álbum ou playlist do Spotify
 */
public record LinkInput(List<String> links, List<String> invalid) {

    public LinkInput {
        links = List.copyOf(links);
        invalid = List.copyOf(invalid);
    }

    public static LinkInput parse(String text) {
        Set<String> links = new LinkedHashSet<>();
        List<String> invalid = new ArrayList<>();
        for (String token : text.strip().split("\\s+")) {
            if (token.isEmpty()) {
                continue;
            }
            try {
                links.add(SpotifyLink.parse(token).url());
            } catch (IllegalArgumentException e) {
                invalid.add(token);
            }
        }
        return new LinkInput(new ArrayList<>(links), invalid);
    }
}
