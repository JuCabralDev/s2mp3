# s2mp3

App pessoal para Linux que recebe links do Spotify (faixas, álbuns e playlists) e gera
MP3s organizados para o pendrive do carro.

O Spotify serve **só para os metadados** (nome, artistas, capa, ordem). O áudio vem do
YouTube, via [spotdl](https://github.com/spotDL/spotify-downloader) → `yt-dlp` → `ffmpeg`.
O app não mexe no DRM do Spotify.

![Janela do s2mp3 baixando um álbum: tabela de faixas com status por etapa, painel Saída e log](docs/screenshots/janela.png)

## O que ele faz

- **Fila de links:** cole vários links (separados por espaço) e eles são baixados um depois
  do outro.
- **MP3 320 kbps** com tags ID3 e capa, uma pasta por playlist ou álbum
  (faixas soltas vão para `Avulsas`).
- **Nomes seguros para FAT32 e rádio de carro:** `01 - Artista - Musica.mp3`, sem acentos
  nem emojis no nome (os acentos continuam nas tags).
- **Download incremental:** rodar a mesma playlist de novo baixa só as faixas novas. A
  numeração nunca muda, e o que você apagou à mão não volta.
- **Faixas suspeitas:** avisa quando o vídeo baixado parece errado (duração diferente, ou
  título com "ao vivo", "remix", "cover"…) e grava um `suspeitas.txt` na pasta.
- **Correção manual:** para uma faixa suspeita ou que falhou, cole o link certo do YouTube.
  O arquivo é trocado com o mesmo número.
- **Cópia para o pendrive** em ordem numérica, só com o que é novo. Muitos rádios tocam
  na ordem de gravação, então a ordem no pendrive bate com a numeração.
- Janela com visual de terminal (feita a partir de um design do Claude Designer), com
  tabela de faixas, progresso por etapa, pausa da fila e log. Abre pelo lançador do
  [Omarchy](https://omarchy.org).

## Pré-requisitos

- Java 21 e Maven
- `ffmpeg` (inclui o `ffprobe`) e `yt-dlp`
- spotdl 4.6, instalado com `uv`

No Arch/Omarchy:

```bash
sudo pacman -S jdk21-openjdk maven ffmpeg yt-dlp
uv tool install spotdl
```

Você também precisa de **credenciais próprias do Spotify**:

1. Crie um app em [developer.spotify.com/dashboard](https://developer.spotify.com/dashboard),
   marcando *Web API*, com o Redirect URI `http://127.0.0.1:8888/callback`.
2. Copie o *Client ID* e o *Client Secret*. O app pede os dois na primeira vez que abre.

Desde fevereiro de 2026, apps do Spotify em *Development Mode* exigem que a conta dona
do app tenha **Spotify Premium**.

## Instalação

```bash
git clone https://github.com/JuCabralDev/s2mp3.git
cd s2mp3
./install.sh
```

O `install.sh` confere os pré-requisitos, compila (rodando os testes) e instala para o
usuário atual:

- `~/.local/share/s2mp3/s2mp3.jar`
- o ícone, em `~/.local/share/icons/hicolor/scalable/apps/s2mp3.svg`
- o atalho `~/.local/share/applications/s2mp3.desktop`

Depois disso, é só procurar **s2mp3** no lançador (Super + Espaço no Omarchy).

Para atualizar depois de mudar o código, rode `./install.sh` de novo. Para desinstalar,
use `./install.sh --uninstall`. A configuração e as músicas não são apagadas.

## Uso

1. Cole um ou mais links do Spotify no campo de cima e clique em **Converter** (ou Enter).
   A tabela mostra cada faixa: na fila, baixando, pronta, suspeita ou com erro.
   **Pausar fila** para depois do lote atual; **Continuar fila** retoma de onde parou.
2. As músicas vão para `~/Music/carro/<nome da playlist ou álbum>/`.
3. Se o botão **Corrigir faixas (N)** mostrar um número, confira as faixas listadas. Você
   pode baixar de outro vídeo ou marcar a faixa como certa.
4. Conecte o pendrive e clique em **Copiar pro pendrive**. Na primeira vez, escolha a pasta
   do pendrive (fica salva). Ejete o pendrive antes de tirar.

A correção de faixas lista as suspeitas e as que falharam. Para cada uma dá para abrir o
vídeo atual, procurar no YouTube, colar o link certo e baixar de novo (o arquivo mantém o
número), ou marcar como certa:

![Janela de correção com duas faixas suspeitas e uma que falhou](docs/screenshots/corrigir-faixas.png)

Numa janela estreita, como no tiling do Hyprland, o painel "Saída" e o log descem para
baixo da tabela e a página rola:

<img src="docs/screenshots/janela-estreita.png" alt="Janela do s2mp3 estreita, com a tabela de faixas ocupando a largura" width="380">

Também dá para baixar sem a janela, pela linha de comando:

```bash
java -jar ~/.local/share/s2mp3/s2mp3.jar "https://open.spotify.com/playlist/..."
```

### Configuração

Fica em `~/.config/s2mp3/config.properties` (ou `$XDG_CONFIG_HOME/s2mp3/`), com permissão
`600`, porque contém o segredo do Spotify. Nunca entra no git.

| Chave                   | Obrigatória | Padrão          |
|-------------------------|-------------|-----------------|
| `spotify.client-id`     | sim         | —               |
| `spotify.client-secret` | sim         | —               |
| `library.dir`           | não         | `~/Music/carro` |
| `usb.dir`               | não         | escolhido na janela |

## Limitações conhecidas

- **É lento:** cerca de 1 minuto para ler cada link no Spotify, mais uns 20 segundos por
  faixa. Ler o Spotify demora porque o spotdl 4.6 usa um caminho alternativo à API
  oficial, e baixar do YouTube também leva tempo.
- **Playlists de outras pessoas:** desde fevereiro de 2026, a API oficial do Spotify
  bloqueia o conteúdo dessas playlists para apps em *Development Mode*. O spotdl 4.6
  ainda consegue lê-las por outro caminho, mas isso pode parar de funcionar.
- **Vídeos com restrição de idade** não podem ser baixados. A faixa aparece em
  "Corrigir faixas", e você pode colar outro vídeo.

## Desenvolvimento

```bash
mvn test                                      # testes (JUnit 5)
mvn -q compile exec:java                      # abre a janela
mvn -q exec:java -Dexec.args="<link>"         # linha de comando
mvn package                                   # gera target/s2mp3.jar
```

O projeto foi feito com TDD na lógica central. Os testes usam versões falsas do spotdl e
nunca baixam nada de verdade. A interface Swing é testada na mão.

| Pacote     | O que tem |
|------------|-----------|
| `config`   | Leitura, gravação e validação da configuração |
| `download` | Interface `Downloader` e a implementação que chama o spotdl |
| `library`  | Manifesto por pasta, download incremental, numeração e correção manual |
| `check`    | Critérios de faixa suspeita (`ffprobe` + `yt-dlp`) |
| `usb`      | Planejamento e cópia para o pendrive |
| `ui`       | Janela Swing, tema e diálogos |

As decisões de projeto e as regras de cada parte estão no [DESIGN.md](DESIGN.md).

## Aviso

Projeto pessoal e educacional, sem vínculo com o Spotify, o YouTube ou o spotdl. O s2mp3
não quebra DRM nem hospeda música: ele só chama ferramentas de terceiros instaladas na sua
máquina.

Baixar áudio do YouTube pode violar os termos de uso do YouTube e do Spotify, e as músicas
são protegidas por direito autoral. Use só para uso pessoal, com conteúdo que você tem
direito de ouvir. Você é responsável pelo que baixa e por respeitar as leis do seu país.

## Licença

[MIT](LICENSE). O código pode ser usado, copiado e modificado livremente, sem garantia.
