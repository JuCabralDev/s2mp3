package s2mp3.ui;

import javax.swing.SwingWorker;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

/**
 * Roda uma tarefa demorada (baixar, copiar pro pendrive) em segundo plano, para a janela não
 * travar. As linhas de log saem da thread da tarefa via {@link #publish} e chegam na thread
 * do Swing em {@link #process}.
 */
final class LogWorker extends SwingWorker<Void, LogWorker.Line> {

    record Line(String text, LogLine.Kind kind) {
    }

    /** Uma tarefa que escreve em dois logs: o do app e o (bem mais verboso) das ferramentas. */
    interface Job {
        void run(Consumer<String> appLog, Consumer<String> toolLog);
    }

    private final Job job;
    private final Consumer<List<Line>> sink;
    private final Runnable onDone;

    LogWorker(Job job, Consumer<List<Line>> sink, Runnable onDone) {
        this.job = job;
        this.sink = sink;
        this.onDone = onDone;
    }

    @Override
    protected Void doInBackground() {
        job.run(text -> publish(new Line(text, LogLine.app(text))),
                text -> publish(new Line(text, LogLine.tool(text))));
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
            Throwable cause = e.getCause();
            String message = cause.getMessage() == null ? cause.toString() : cause.getMessage();
            sink.accept(List.of(new Line("Erro: " + message, LogLine.Kind.ERROR)));
        }
        onDone.run();
    }
}
