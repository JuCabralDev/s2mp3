# ARCHITECTURE.md

Mapa rápido do **s2mp3**. As regras detalhadas de cada parte (nomes, numeração, suspeitas, pendrive, interface) estão no [`DESIGN.md`](DESIGN.md). Este arquivo mostra como as peças se encaixam.

## 1. Visão geral

App desktop para Linux (Omarchy/Hyprland) que recebe links do Spotify e gera MP3s numerados e organizados para o pendrive do carro. O Spotify fornece só os metadados. O áudio vem do YouTube via `spotdl` → `yt-dlp` → `ffmpeg`.

## 2. Stack

| Camada | Tecnologia |
|---|---|
| Linguagem | Java 21 (`maven.compiler.release=21`) |
| Build | Maven: compiler 3.13, surefire 3.5.2, exec 3.5.0, shade 3.6.0 |
| Interface | Swing (`SwingWorker` para não travar a tela), fonte JetBrains Mono |
| JSON | Jackson 2.18.2 (manifesto `.s2mp3.json`) |
| Ferramentas externas | spotdl 4.6 (via `uv`), yt-dlp, ffmpeg/ffprobe, xdg-open |
| Testes | JUnit 5 + params, com `Downloader` falso |
| Entrega | JAR único (`target/s2mp3.jar`) + `install.sh` + `.desktop` |

## 3. Diagrama

```
 Link(s) do Spotify
        │  (janela: LinkInput  |  CLI: Main <link>)
        ▼
 SpotifyLink (valida) ──▶ LibraryImporter ──────────────▶ ImportListener ──▶ UI (TrackTable, LogPane)
                              │   ▲
                 Manifest/    │   │ Track, TrackList
                 ManifestStore│   │
                              ▼   │
                         Downloader (interface)
                              │
                         SpotdlDownloader ──ProcessBuilder──▶ spotdl ─▶ yt-dlp ─▶ ffmpeg
                              │
                              ▼
         ~/Music/carro/<lista>/NN - Artista - Musica.mp3  (+ .s2mp3.json, suspeitas.txt)
                              │
              check/: MediaInspector (ffprobe) + SourceInspector (yt-dlp) + SuspicionRules
                              │
              usb/: UsbPlanner ─▶ UsbCopier ─▶ pendrive (em ordem numérica, só o que é novo;
                                                buraco na sequência → regrava dali em diante)
```

## 4. Pacotes (`src/main/java/s2mp3/`)

| Pacote | Responsabilidade | Classes principais |
|---|---|---|
| raiz | entrada: janela sem argumentos, CLI com link | `Main` |
| `config` | ler, validar e gravar a config (permissão 600) | `AppConfig`, `ConfigStore`, `ConfigForm` |
| `download` | falar com o spotdl atrás de uma interface | `Downloader`, `SpotdlDownloader`, `SpotdlCommand`, `SpotdlMetadataParser`, `SpotdlSongCache`, `SpotifyLink`, `YouTubeLink`, `Track`, `TrackList` |
| `library` | manifesto, download incremental, numeração, renomear, correção manual | `LibraryImporter`, `Manifest`, `ManifestStore`, `FileNamer`, `TrackFixer`, `SyncPlanner`, `SuspectsReport` |
| `check` | detectar faixa suspeita | `SuspicionRules`, `MediaInspector`, `SourceInspector`, `VideoInfo` |
| `usb` | planejar e copiar para o pendrive | `UsbPlanner`, `UsbPlan`, `UsbCopier` |
| `ui` | janela Swing, tema, diálogos | `App`, `MainWindow`, `TrackTable`, `QueueModel`, `LogPane`, `LogWorker`, `FixDialog`, `FirstRunDialog`, `Theme` |

**Regra de dependência:** `ui` depende do resto, e nada depende de `ui`. A lógica (`library`, `check`, `usb`, `config`) não conhece Swing, por isso dá para testá-la com JUnit e usá-la pela CLI.

## 5. Ponto de troca

`Downloader` é a costura principal. Se o spotdl quebrar por mudança na API do Spotify, uma nova implementação (Spotify Web API + yt-dlp + ffmpeg + jaudiotagger) entra no lugar do `SpotdlDownloader` sem mexer em `library`, `check`, `usb` nem `ui`. Nos testes, um `Downloader` falso cumpre esse papel.

## 6. Dados em disco

| O quê | Onde |
|---|---|
| Configuração | `~/.config/s2mp3/config.properties` (600) |
| Músicas | `library.dir` (padrão `~/Music/carro`), uma pasta por playlist/álbum, `Avulsas` para faixas soltas |
| Manifesto | `<pasta>/.s2mp3.json`: id da faixa → número e arquivo. Fonte da verdade da numeração. |
| Suspeitas | `<pasta>/suspeitas.txt` |
| App instalado | `~/.local/share/s2mp3/s2mp3.jar`, ícone em `~/.local/share/icons/...`, `~/.local/share/applications/s2mp3.desktop` |

## 7. Fluxo de um link

1. `SpotifyLink` valida e normaliza o link. Repetidos e inválidos saem antes de começar.
2. `SpotdlDownloader` lê os metadados (lento: cerca de 1 min por link) e devolve a `TrackList`.
3. `LibraryImporter` compara com o manifesto: faixa nova ganha o próximo número, e faixa já baixada ou apagada à mão é pulada.
4. Cada faixa nova é baixada para a pasta temporária e renomeada pelo `FileNamer` (move atômico).
5. `check/` compara a duração e o título do vídeo. Se parecer errada, a faixa vira suspeita e entra no `suspeitas.txt`.
6. Os eventos vão para o `ImportListener`, e a tabela atualiza por etapa.
7. Depois, `TrackFixer` troca uma faixa por outro vídeo mantendo o número, e `UsbPlanner`/`UsbCopier` copiam o que é novo para o pendrive.

## 8. Comandos

```bash
mvn test                               # testes
mvn -q compile exec:java               # janela
mvn -q exec:java -Dexec.args="<link>"  # CLI
mvn package                            # target/s2mp3.jar
./install.sh                           # testa, compila e instala
./install.sh --uninstall
```

## 9. Decisões

As principais estão no `DESIGN.md`. Resumo:
- spotdl atrás de `Downloader`, para poder trocar.
- Numeração estável via manifesto. O pendrive toca na ordem de gravação, então a cópia é feita em ordem numérica.
- Nomes compatíveis com FAT32, com os acentos preservados só nas tags.
- Progresso por etapa, sem porcentagem inventada.
- JAR único com shade e caminhos absolutos no `.desktop`.
