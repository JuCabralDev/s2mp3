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
- Pré-requisitos: `uv tool install spotdl`, `ffmpeg` (inclui o `ffprobe`) e `yt-dlp`.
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
- Faixa que você apagou à mão continua no manifesto e **não volta** a ser baixada.
- O número de cada faixa nova é reservado no manifesto **antes** do download (entrada
  sem `file`). Faixa que falhou fica pendente e é tentada de novo na próxima vez
  **com o mesmo número**, para o pendrive não sair da ordem da playlist.
- O download é feito em lotes de 10 faixas por chamada do spotdl (que demora para
  iniciar); o manifesto é salvo após cada lote.
- Cada lote vai para o spotdl como um arquivo `.spotdl` com os dados que o `spotdl save`
  já trouxe, e não como links: com links ele consulta o Spotify de novo (~25 s por lote).
  Faixa sem esses dados (não deveria acontecer) volta a ir pelo link.
- Consultar o Spotify é lento (~1 min por link no `save`): o caminho alternativo do
  spotdl 4.6 se autentica de novo a cada requisição. As letras ficam desligadas
  (`--lyrics` sem provedor), porque Genius/Musixmatch dão 429/403 e atrasam ainda mais.
- O número de dígitos é fixado no primeiro download (mínimo 2) e guardado no manifesto.

### Pastas

- Playlist: nome da playlist. Álbum: `Artista - Album`. Faixa solta: `Avulsas`.
- Nomes de pasta e arquivo perdem acentos **e emojis/símbolos** (rádios mostram lixo).
- Se o nome some inteiro (ex.: playlist chamada só `🍑`), a pasta vira
  `Playlist <6 primeiros caracteres do id>` (ou `Artista - Album <id>` para álbum).
- Se outra playlist com o mesmo nome já ocupa a pasta, a nova vai para
  `Nome - <6 primeiros caracteres do id>`.

### Ordem das faixas

O `spotdl save` devolve a lista embaralhada (busca em paralelo). O Java reordena:
playlists por `list_position`, álbuns por disco e número da faixa.

### Risco conhecido: playlists

Desde fevereiro de 2026, a API oficial devolve `403` para o conteúdo de playlists de
terceiros em apps no Development Mode. O spotdl 4.6 ainda consegue ler essas
playlists por outro caminho. Se isso parar de funcionar, a correção fica atrás
da interface `Downloader`.

## Correspondências suspeitas

Uma faixa é marcada como suspeita se:

1. a duração do MP3 difere da duração no Spotify em **mais de 5 segundos**; ou
2. o título do vídeo contém `live`, `ao vivo`, `remix`, `cover`, `karaoke` ou
   `sped up`, e o título original não contém.

Palavras-chave valem só como palavra inteira, sem diferenciar acento nem maiúsculas
(`live` não pega em "Oliveira").

De onde vêm os dados: o `ffprobe` lê a duração real do MP3 e o link do vídeo (o spotdl
grava o link na tag `comment`); o `yt-dlp` busca o título do vídeo, uma chamada por lote.
Se a conferência falhar, a faixa fica baixada normalmente e o log avisa.

As suspeitas aparecem em destaque no log e ficam guardadas no manifesto (junto com o
link do vídeo). O `suspeitas.txt` da pasta é reescrito a partir do manifesto a cada
execução: mostra as suspeitas de todas as execuções, menos as de arquivos já apagados,
e some quando não há nenhuma. A correção é manual: você cola o link certo do YouTube.

### Correção manual

O botão "Corrigir faixas (N)" lista as faixas suspeitas e as que falharam (ex.: vídeo com
restrição de idade), de todas as pastas. Para cada uma dá para abrir o vídeo atual,
procurar no YouTube (busca com artista e música) e:

- **Baixar deste vídeo:** o spotdl baixa com a consulta `"<vídeo>|<faixa no Spotify>"`
  (áudio do vídeo, tags e capa do Spotify). O arquivo é substituído com o **mesmo número
  e nome**; faixa que tinha falhado ganha o arquivo com o número que estava reservado.
  O vídeo escolhido à mão não é conferido de novo: a suspeita some.
- **Está certa:** tira a suspeita sem baixar nada (alarme falso).

Os dois atualizam o manifesto e o `suspeitas.txt`. Como o arquivo trocado tem outro
tamanho, a próxima cópia para o pendrive regrava a partir dele, mantendo a ordem.

## Pendrive

- FAT32. O caminho é escolhido uma vez (janela de seleção) e salvo na configuração.
- "Copiar pro pendrive" copia **só os arquivos novos, em ordem numérica**, para que
  a ordem de gravação no pendrive (que muitos rádios usam) bata com a numeração.
- O pendrive espelha a biblioteca (uma pasta por playlist/álbum). Só os `.mp3` vão;
  manifesto e `suspeitas.txt` ficam de fora. Nada que só existe no pendrive é apagado.
- Arquivo com tamanho diferente (cópia interrompida) é copiado de novo.
- **Buraco:** se uma faixa chega depois das seguintes já estarem no pendrive (ex.: o 05,
  que tinha falhado, chega depois do 06–08), tudo dali em diante é apagado e regravado
  em ordem. Os arquivos apagados liberam um bloco contínuo de entradas no diretório
  FAT32, e o Linux grava no primeiro espaço livre, então a ordem fica certa. Exceção:
  um buraco antigo, de arquivo apagado à mão no pendrive, pode receber uma faixa fora
  de ordem.
- Antes de começar confere o espaço livre; cada arquivo é forçado para o disco
  (`force`) e o log lembra de ejetar no fim.
- O botão "Trocar pendrive" escolhe outra pasta; a escolha abre em `/run/media/<usuário>`.

## Interface

Janela Swing no layout do design feito no Claude Designer ("Spotify to MP3, fila de
conversão", versão desktop): visual de terminal, fonte JetBrains Mono. Os downloads
rodam em segundo plano (`SwingWorker`) para a tela não travar.

- **Navegação** com a aba `fila` e a versão; **campo de link** com o prompt `~/música ❯`
  e o botão "Converter" (Enter também converte).
- **Fila:** nome e dados da lista, botões "Pausar fila", "Abrir pasta", "Corrigir faixas (N)"
  e "Copiar pro pendrive", barra de resumo em blocos e a **tabela de faixas** (#, faixa,
  tempo, progresso, status). O progresso é por etapa, sem porcentagem inventada
  (`[..] na fila`, `[>>] baixando`, `[ok] pronta`, `[ok] já tinha`, `[??] suspeita`,
  `[!!] falhou`); a onda de blocos (`▁▂▃▅▇`) é decorativa, a mesma para cada faixa, e
  anima enquanto a faixa baixa. A tabela é alimentada pelos eventos do `ImportListener`.
- **Painel "Saída"** só com o que o app usa: pasta das músicas e pendrive (os dois
  trocáveis, salvos na configuração); qualidade (320 kbps) e formato do nome aparecem
  só como informação, porque são fixos (numeração e FAT32).
- **Log** com horário; a saída comum do spotdl fica de fora, os erros dele aparecem.
- **Rodapé** com o que está acontecendo, prontas/total, MB salvos e tempo decorrido.
- **Cores fixas do design:** fundo `#1D2230`, destaque âmbar `#F0A93E`, verde `#7CC7B4`
  (pronta), vermelho `#EE7F6B` (erro) e lilás `#B9A4F2` (suspeita, que o design não tinha).
- **Pausar fila:** termina o lote atual e para; "Continuar fila" retoma o mesmo link (o
  download incremental continua de onde parou, com os números já reservados) e os
  links que faltavam.
- **Janela estreita** (tiling do Hyprland): "Saída" e Log descem para baixo da tabela, e
  a página rola na vertical em vez de esmagar a tabela.
- **Fila de links:** o campo aceita vários links separados por espaço, baixados um depois
  do outro. Repetidos são descartados e inválidos recusados antes de começar; um link
  que dá erro não interrompe os outros.
- Fechar no meio de uma tarefa pede confirmação e encerra o spotdl junto.
- Sem argumentos abre a janela; `s2mp3 <link>` baixa pela linha de comando.

## Testes

TDD com JUnit 5 na lógica central: nomes de arquivo, numeração, comparação com o
manifesto, critérios de suspeita, cópia para o pendrive e configuração. Os testes
usam um `Downloader` falso e nunca baixam nada de verdade. A interface Swing é
testada na mão.

## Entrega

JAR único (`java -jar s2mp3.jar`) + atalho `.desktop` no lançador do Omarchy.

- `./install.sh` compila (rodando os testes) e instala para o usuário atual:
  `~/.local/share/s2mp3/s2mp3.jar`, o ícone em `~/.local/share/icons/hicolor/scalable/apps/`
  e `~/.local/share/applications/s2mp3.desktop`, com caminhos absolutos.
  `./install.sh --uninstall` remove tudo isso (configuração e músicas ficam).
- O `maven-shade-plugin` põe o Jackson dentro do JAR (`mvn package` → `target/s2mp3.jar`).
- A janela se chama `s2mp3` no Hyprland (`StartupWMClass=s2mp3`), para o lançador associar
  janela e atalho. O Java não tem API pública para isso: o app muda o campo interno
  `awtAppClassName` do toolkit, liberado pelo `Add-Opens: java.desktop/sun.awt.X11` do
  manifesto. Rodando pelo Maven (`exec:java`) fica a classe padrão.
- Durante o desenvolvimento: `mvn -q compile exec:java` (janela) ou
  `mvn -q exec:java -Dexec.args="<link>"` (linha de comando).

## Ordem de construção

1. `git init`, projeto Maven e configuração.
2. Baixar uma faixa via `spotdl`, com o nome no padrão.
3. Playlist e álbum com manifesto e download incremental.
4. Relatório de suspeitas.
5. Interface Swing (com `SwingWorker`).
6. Cópia para o pendrive.
7. JAR único + `.desktop`.
