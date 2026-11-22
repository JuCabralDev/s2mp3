package s2mp3.ui;

import s2mp3.library.LibraryImporter;

import javax.swing.SwingWorker;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

/**
 * Baixa a fila de links em segundo plano, para a janela não travar. As linhas de log saem
 * da thread de download via {@link #publish} e chegam na thread do Swing em {@link #process}.
 */
final class ImportWorker extends SwingWorker<Void, ImportWorker.Line> {

    record Line(String text, LogLine.Kind kind) {
    }

    /** Monta o importador com os dois logs: o do app e o (bem mais verboso) das ferramentas. */
    interface ImporterFactory {
        LibraryImporter create(Consumer<String> appLog, Consumer<String> toolLog);
    }

    private final List<String> links;
    private final ImporterFactory factory;
    private final Consumer<List<Line>> sink;
    private final Runnable onDone;

    ImportWorker(List<String> links, ImporterFactory factory, Consumer<List<Line>> sink, Runnable onDone) {
        this.links = List.copyOf(links);
        this.factory = factory;
        this.sink = sink;
        this.onDone = onDone;
    }

    @Override
    protected Void doInBackground() {
        LibraryImporter importer = factory.create(
                text -> publish(new Line(text, LogLine.app(text))),
                text -> publish(new Line(text, LogLine.tool(text))));

        for (int i = 0; i < links.size(); i++) {
            if (links.size() > 1) {
                publish(new Line("── [%d/%d] %s".formatted(i + 1, links.size(), links.get(i)), LogLine.Kind.HEADING));
            }
            try {
                importer.importUrl(links.get(i));
            } catch (RuntimeException e) {
                // Um link com problema não pode derrubar o resto da fila.
                publish(new Line("Erro: " + e.getMessage(), LogLine.Kind.ERROR));
            }
        }
        return null;
    }

    @Override
    protected void process(List<Line> lines) {
        sink.accept(lines);
    }

    @Override
    protected void done() {
        try {
            get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException e) {
            sink.accept(List.of(new Line("Erro inesperado: " + e.getCause(), LogLine.Kind.ERROR)));
        }
        onDone.run();
    }
}
