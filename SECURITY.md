# SECURITY.md

Regras de segurança do **s2mp3**. É um app desktop local, sem servidor. Os riscos que importam são: vazar o segredo do Spotify, executar comando com texto vindo de fora, gravar arquivo fora da pasta certa e apagar música do pendrive por engano.

## 1. Segredo do Spotify

- `spotify.client-id` e `spotify.client-secret` ficam em `~/.config/s2mp3/config.properties` (ou `$XDG_CONFIG_HOME/s2mp3/`).
- O `ConfigStore` cria o arquivo já com permissão **`600`** (`rw-------`) e corrige a permissão se ela estiver diferente. **Não remova isso.**
- O arquivo de configuração **nunca** entra no Git, nem nos testes, nem em screenshots (`docs/screenshots/`).
- O segredo não vai para o log da janela nem para mensagens de erro.
- **Risco conhecido:** o `SpotdlCommand` passa `--client-id` e `--client-secret` como argumentos do spotdl, então quem estiver logado na mesma máquina consegue ver o segredo com `ps` enquanto o download roda. Num PC pessoal com um usuário só, o risco é baixo. Se isso mudar, passe o segredo pelo arquivo de config do próprio spotdl ou por variável de ambiente do processo.
- Se o segredo vazar: gere um novo em developer.spotify.com/dashboard e atualize a config.

## 2. Execução de processos externos

O app chama `spotdl`, `yt-dlp`, `ffprobe` e `xdg-open`.
- **Sempre `ProcessBuilder` com a lista de argumentos** (`new ProcessBuilder(args)`). **Nunca** `bash -c` / `sh -c` nem string concatenada. Assim, um título de música com `;`, `$()` ou aspas não vira comando.
- Links passam por validação antes de chegar a qualquer processo:
  - Spotify: `SpotifyLink` aceita só `open.spotify.com/{track|album|playlist}/<id de 22 caracteres>` ou `spotify:...:<id>`.
  - YouTube: `YouTubeLink` aceita só `youtube.com/watch?v=<11>` (também `www.`, `m.`, `music.`) ou `youtu.be/<11>`.
  - O que não casar é recusado antes de começar.
- Ao fechar no meio de uma tarefa, o processo do spotdl é encerrado junto. Não deixe processo órfão.
- `xdg-open` recebe só uma URL já validada ou uma pasta da biblioteca.

## 3. Sistema de arquivos

- Nomes de arquivo passam pelo `FileNamer`: sem acentos, sem os caracteres proibidos no FAT32 (`: ? " * < > | /` e `\`), no formato `NN - Artista - Musica.mp3`. Assim, um título não consegue gerar `../` nem caminho absoluto.
- O spotdl baixa para uma pasta temporária **dentro** da pasta de destino, e o Java faz um move atômico (mesmo disco).
- O manifesto `.s2mp3.json` de cada pasta é a fonte da verdade da numeração. Ao ler, trate-o como dado: JSON inválido não pode derrubar o app nem apagar arquivos.
- **Apagar arquivo é restrito a casos exatos.** Qualquer exclusão nova precisa estar justificada no `DESIGN.md`:
  - Biblioteca: só as pastas temporárias do próprio app (`deleteRecursively` no `LibraryImporter` e no `TrackFixer`, incluindo sobras de uma execução interrompida) e o `suspeitas.txt` quando não há mais suspeitas. MP3 baixado não é apagado, e faixa que você apagou à mão não volta.
  - Pendrive (`UsbPlanner`): **nada que só existe no pendrive é apagado.** A única exclusão é o "buraco": quando falta uma faixa no meio, as faixas do app dali em diante são apagadas e regravadas em ordem. O mesmo vale para arquivo com tamanho diferente (cópia interrompida).
  - Teste novo para qualquer mudança no `UsbPlanner`, porque um erro ali apaga música do pendrive.
- `./install.sh --uninstall` remove só o JAR, o ícone e o `.desktop`. A configuração e as músicas ficam.

## 4. Dependências

- Runtime: só o `jackson-databind` (2.18.2), embutido no JAR pelo shade. Atualize quando sair correção de segurança.
- Ferramentas externas (spotdl 4.6, yt-dlp, ffmpeg) vêm do sistema (`pacman`, `uv`). O `yt-dlp` precisa ser atualizado com frequência, porque o YouTube muda.
- Não adicione dependência sem necessidade.

## 5. Abertura de módulos

O manifesto do JAR tem `Add-Opens: java.desktop/sun.awt.X11`, usado **só** para definir o `WM_CLASS` da janela no Hyprland. Não use isso como desculpa para abrir outros módulos internos.

## 6. Uso e termos

Baixar áudio do YouTube pode violar os termos do YouTube e do Spotify. O app é para uso pessoal, com conteúdo que você tem direito de ouvir. Ele **não** contorna o DRM do Spotify, que serve só para os metadados.

## 7. Checklist antes de commitar

- [ ] Nenhum `config.properties`, Client ID ou segredo no diff nem em screenshots
- [ ] Processo novo usa `ProcessBuilder(lista)`, sem shell
- [ ] Texto vindo de fora (link, título, artista) é validado ou passa pelo `FileNamer` antes de virar caminho
- [ ] Nenhuma exclusão nova de arquivo fora dos casos do item 3 (e, se houver, coberta por teste e pelo `DESIGN.md`)
- [ ] `mvn test` verde
