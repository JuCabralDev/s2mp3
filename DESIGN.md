# Design — `s2mp3`

App pessoal e local que recebe links do Spotify e gera MP3s organizados para o
pendrive do carro. Usa o `spotdl` por baixo e acrescenta a lógica de organização.

## Arquitetura

- O Spotify serve **só para metadados**. O áudio vem do YouTube
  (`spotdl` → `yt-dlp` → `ffmpeg`). Não mexemos no DRM do Spotify.
- **Java 21 + Maven.** O Java chama o `spotdl` por linha de comando, escondido
  atrás da interface `Downloader` — se o `spotdl` quebrar por mudanças na API do
  Spotify, dá para trocar por uma implementação própria (Spotify Web API +
  `yt-dlp` + `ffmpeg` + jaudiotagger) sem mexer no resto.
- Pré-requisito: `uv tool install spotdl`.
- **Credenciais próprias** do Spotify (app em developer.spotify.com). Desde
  11/02/2026, apps em Development Mode exigem que o dono tenha Spotify Premium.

## Configuração

`~/.config/s2mp3/config.properties` (respeita `$XDG_CONFIG_HOME`), fora do git:

| Chave                   | Obrigatória | Padrão          |
|-------------------------|-------------|-----------------|
| `spotify.client-id`     | sim         | —               |
| `spotify.client-secret` | sim         | —               |
| `library.dir`           | não         | `~/Music/carro` |
| `usb.dir`               | não         | —               |

Se o arquivo não existir, a janela pede os dados na primeira execução. O arquivo é
salvo com permissão `600`, porque contém o segredo.

## Entrada e saída

- **Entrada:** links de faixas, playlists e álbuns. Músicas Curtidas ficam de fora.
- **Saída:** MP3 320 kbps, tags ID3v2.3 com capa, uma pasta por playlist/álbum.
  Faixas soltas vão para a pasta `Avulsas`.
- Artistas na tag separados por `, ` (`--id3-separator`), em vez do `/` padrão do spotdl.
- O spotdl baixa para uma pasta temporária com o nome `{track-id}.mp3`, dentro da
  pasta de destino, e o Java renomeia para o padrão abaixo (move atômico, no mesmo disco).
- **Nome do arquivo:** `01 - Artista - Musica.mp3`
  - sem acentos e sem os caracteres proibidos no FAT32 (`: ? " * < > | /` …);
  - os acentos continuam nas tags ID3.

## Biblioteca e atualizações

- Biblioteca local em `~/Music/carro/`.
- Cada pasta tem um manifesto `.s2mp3.json`: ID da faixa no Spotify → número
  atribuído + arquivo. A numeração nunca muda depois de atribuída.
- Fluxo: `spotdl save` gera a lista da playlist (ID, duração…) → compara com o
  manifesto → baixa só o que falta, uma faixa por vez, com o próximo número livre.
- Ao rodar de novo, baixa **só as faixas novas**. Nada é apagado automaticamente.

## Correspondências suspeitas

Uma faixa é marcada como suspeita se:

1. a duração do MP3 difere da duração no Spotify em **mais de 5 segundos**; ou
2. o título do vídeo contém `live`, `ao vivo`, `remix`, `cover`, `karaoke` ou
   `sped up`, e o título original não contém.

As suspeitas aparecem em destaque no log e vão para `suspeitas.txt` na pasta da
playlist. A correção é manual: você cola o link certo do YouTube.

## Pendrive

- FAT32. O caminho é escolhido uma vez (janela de seleção) e salvo na configuração.
- "Copiar pro pendrive" copia **só os arquivos novos, em ordem numérica**, para que
  a ordem de gravação no pendrive (que muitos rádios usam) bata com a numeração.

## Interface

Janela Swing com visual de terminal: fundo escuro, fonte monoespaçada, campo para o
link, botões "Baixar" e "Copiar pro pendrive" e um log rolando. Os downloads rodam
em segundo plano (`SwingWorker`) para a tela não travar.

## Testes

TDD com JUnit 5 na lógica central: nomes de arquivo, numeração, comparação com o
manifesto, critérios de suspeita, cópia para o pendrive e configuração. Os testes
usam um `Downloader` falso e nunca baixam nada de verdade. A interface Swing é
testada na mão.

## Entrega

JAR único (`java -jar s2mp3.jar`) + atalho `.desktop` no lançador do Omarchy.

## Ordem de construção

1. `git init`, projeto Maven e configuração.
2. Baixar uma faixa via `spotdl`, com o nome no padrão.
3. Playlist e álbum com manifesto e download incremental.
4. Relatório de suspeitas.
5. Interface Swing (com `SwingWorker`).
6. Cópia para o pendrive.
7. JAR único + `.desktop`.
