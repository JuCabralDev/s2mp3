package s2mp3.ui;

import java.awt.Color;

/**
 * Cores da janela, do design feito no Claude Designer ("Spotify to MP3, fila de conversão"):
 * azul-escuro de terminal, destaque âmbar, verde para pronto e vermelho para erro.
 *
 * @param background     fundo da janela
 * @param darkBackground barra de navegação, log e rodapé
 * @param surface        campo de link e painel "Saída"
 * @param table          fundo da tabela de faixas
 * @param border         bordas de seções e painéis
 * @param rowBorder      linha entre faixas
 * @param control        borda de botões e campos
 * @param empty          parte vazia da barra de progresso
 * @param busyRow        fundo da faixa sendo baixada
 * @param selection      seleção em listas e textos
 * @param warning        faixas suspeitas
 */
public record Theme(Color background, Color darkBackground, Color surface, Color table, Color border, Color rowBorder,
                    Color control, Color empty, Color busyRow, Color selection, Color foreground, Color muted,
                    Color accent, Color success, Color warning, Color error) {

    public static final Theme DEFAULT = new Theme(
            new Color(0x1D2230), new Color(0x171B26), new Color(0x252B3B), new Color(0x20263A),
            new Color(0x353C50), new Color(0x2C3345), new Color(0x4A5268), new Color(0x3E465C),
            new Color(0x262D42), new Color(0x353C50), new Color(0xE4DFD2), new Color(0x9AA0B4),
            new Color(0xF0A93E), new Color(0x7CC7B4), new Color(0xB9A4F2), new Color(0xEE7F6B));
}
