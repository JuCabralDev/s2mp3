package s2mp3.usb;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Compara a biblioteca com o pendrive e decide o que copiar.
 *
 * <p>Muitos rádios tocam na ordem em que os arquivos foram gravados no FAT32, não pelo nome.
 * Por isso a cópia é sempre em ordem numérica e, se uma faixa vier preencher um buraco
 * (ex.: o 05 chega depois do 06 e do 07 já estarem lá), tudo dali em diante é apagado e
 * regravado. Nada que só existe no pendrive é apagado.
 */
public final class UsbPlanner {

    private UsbPlanner() {
    }

    public static UsbPlan plan(Path library, Path usb) {
        List<UsbPlan.Folder> folders = new ArrayList<>();
        for (Path folder : sorted(list(library).filter(Files::isDirectory).filter(p -> !hidden(p)))) {
            planFolder(folder, usb.resolve(folder.getFileName().toString())).ifPresent(folders::add);
        }
        return new UsbPlan(folders);
    }

    private static java.util.Optional<UsbPlan.Folder> planFolder(Path local, Path remote) {
        List<Path> mp3s = sorted(list(local).filter(UsbPlanner::isMp3));
        Map<String, Long> onUsb = new HashMap<>();
        if (Files.isDirectory(remote)) {
            // Fechar a listagem é obrigatório: pasta aberta impede de ejetar o pendrive.
            try (Stream<Path> files = list(remote)) {
                files.filter(UsbPlanner::isMp3).forEach(p -> onUsb.put(name(p), size(p)));
            }
        }

        // Primeira faixa que falta (ou está pela metade): daí em diante tudo é (re)gravado.
        int first = -1;
        for (int i = 0; i < mp3s.size(); i++) {
            Long sizeOnUsb = onUsb.get(name(mp3s.get(i)));
            if (sizeOnUsb == null || sizeOnUsb != size(mp3s.get(i))) {
                first = i;
                break;
            }
        }
        if (first < 0) {
            return java.util.Optional.empty();
        }

        List<Path> deletes = new ArrayList<>();
        List<UsbPlan.Copy> copies = new ArrayList<>();
        for (Path source : mp3s.subList(first, mp3s.size())) {
            Path target = remote.resolve(name(source));
            if (onUsb.containsKey(name(source))) {
                deletes.add(target);
            }
            copies.add(new UsbPlan.Copy(source, target, size(source)));
        }
        return java.util.Optional.of(new UsbPlan.Folder(name(local), deletes, copies));
    }

    private static boolean isMp3(Path p) {
        return Files.isRegularFile(p) && name(p).toLowerCase(Locale.ROOT).endsWith(".mp3");
    }

    /** Pastas ocultas: temporárias do download ({@code .s2mp3-…}), lixeira etc. */
    private static boolean hidden(Path p) {
        return name(p).startsWith(".");
    }

    private static String name(Path p) {
        return p.getFileName().toString();
    }

    /** Ordem pelo nome = ordem numérica, porque os números têm sempre os mesmos dígitos na pasta. */
    private static List<Path> sorted(Stream<Path> paths) {
        try (paths) {
            return paths.sorted((a, b) -> name(a).compareTo(name(b))).toList();
        }
    }

    private static Stream<Path> list(Path dir) {
        try {
            return Files.list(dir);
        } catch (IOException e) {
            throw new UncheckedIOException("Não consegui ler " + dir, e);
        }
    }

    private static long size(Path p) {
        try {
            return Files.size(p);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
