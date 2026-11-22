package s2mp3.library;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;

/** Lê e grava o manifesto {@code .s2mp3.json} de uma pasta da biblioteca. */
public final class ManifestStore {

    /** Começa com ponto: fica oculto e é fácil de pular na cópia para o pendrive. */
    public static final String FILE_NAME = ".s2mp3.json";

    private static final ObjectMapper MAPPER = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    private ManifestStore() {
    }

    public static Optional<Manifest> load(Path folder) {
        Path file = folder.resolve(FILE_NAME);
        if (Files.notExists(file)) {
            return Optional.empty();
        }
        try {
            return Optional.of(MAPPER.readValue(file.toFile(), Manifest.class));
        } catch (IOException e) {
            throw new UncheckedIOException("Manifesto corrompido: " + file, e);
        }
    }

    /** Grava num arquivo temporário e renomeia: um travamento no meio nunca deixa o manifesto pela metade. */
    public static void save(Path folder, Manifest manifest) {
        Path file = folder.resolve(FILE_NAME);
        Path tmp = folder.resolve(FILE_NAME + ".tmp");
        try {
            Files.createDirectories(folder);
            MAPPER.writeValue(tmp.toFile(), manifest);
            Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("Não consegui gravar " + file, e);
        }
    }
}
