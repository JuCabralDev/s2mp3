package s2mp3.ui;

/**
 * A "onda" de blocos ({@code ▁▂▃▄▅▆▇█}) da coluna de progresso, como no design: decorativa,
 * mas sempre a mesma para a mesma faixa (gerador pseudoaleatório com semente fixa), mais
 * alta no meio e baixa nas pontas.
 */
final class Wave {

    static final String BLOCKS = "▁▂▃▄▅▆▇█";

    private Wave() {
    }

    static String of(int seed, int length) {
        StringBuilder out = new StringBuilder(length);
        long s = seed * 7919L + 13;
        for (int i = 0; i < length; i++) {
            s = (s * 9301 + 49297) % 233280;
            double r = s / 233280.0;
            double envelope = 0.45 + 0.55 * Math.sin((double) i / (length - 1) * Math.PI);
            int v = (int) Math.max(0, Math.min(7, Math.floor((0.25 + 0.75 * r) * envelope * 8)));
            out.append(BLOCKS.charAt(v));
        }
        return out.toString();
    }
}
