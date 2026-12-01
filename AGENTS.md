# AGENTS.md

Instruções para agentes de IA (Claude Code, Cursor, Copilot, Codex) neste repositório. Leia antes de mexer.

## O projeto

**s2mp3**: app desktop pessoal (Java 21 + Swing) que transforma links do Spotify em MP3s numerados para o pendrive do carro, usando spotdl → yt-dlp → ffmpeg.

Leia conforme a tarefa:
- `DESIGN.md`: **as regras do app** (nomes, numeração, manifesto, suspeitas, pendrive, interface e cores). É a spec, então siga à risca.
- `ARCHITECTURE.md`: mapa dos pacotes e do fluxo
- `SECURITY.md`: segredo do Spotify, processos externos, arquivos (**obrigatório** se mexer em `config`, `download` ou em qualquer `ProcessBuilder`)

## Comandos

```bash
mvn test                               # testes (JUnit 5), nunca baixam nada de verdade
mvn -q compile exec:java               # abre a janela
mvn -q exec:java -Dexec.args="<link>"  # linha de comando
mvn package                            # target/s2mp3.jar
./install.sh                           # testa, compila e instala no lançador
```

Os pré-requisitos para rodar de verdade são `spotdl`, `yt-dlp`, `ffmpeg` e `ffprobe` no PATH, além de credenciais do Spotify em `~/.config/s2mp3/config.properties`. **Os testes não precisam de nada disso.**

## Regras de trabalho

1. **TDD na lógica central** (`config`, `download`, `library`, `check`, `usb`): escreva o teste antes. Use o `Downloader` falso, sem rede e sem spotdl de verdade.
2. **A interface Swing é testada na mão.** Ao mexer em `ui/`, diga o que conferir na janela, inclusive na janela estreita (tiling do Hyprland).
3. **Faça só o que foi pedido.** Mudanças pequenas e focadas.
4. **Não adicione dependência.** Hoje o runtime tem só o Jackson.
5. **Rode `mvn test` antes de dizer que terminou.** Se falhar, mostre a saída.
6. **Mudou uma regra do app? Atualize o `DESIGN.md` junto.**

## Padrões de código

- Pacote por responsabilidade (`config`, `download`, `library`, `check`, `usb`, `ui`). **Nada fora de `ui` importa Swing.**
- Classes `final` e records para dados (`Track`, `VideoInfo`, `AppConfig`).
- Código em inglês. Textos da interface, log e comentários em português.
- Processos externos: `new ProcessBuilder(listaDeArgs)`, nunca shell.
- Trabalho demorado fora da EDT (`SwingWorker` / `LogWorker`). Atualização de tela só na EDT.
- Cores e fonte só pelo `Theme` (valores no `DESIGN.md` → Interface).

## Regras do domínio que não podem quebrar

- O número de uma faixa **nunca muda**, e faixa apagada à mão não volta (manifesto `.s2mp3.json`).
- Nome do arquivo: `NN - Artista - Musica.mp3`, compatível com FAT32 e sem acentos no nome (os acentos ficam nas tags).
- A cópia para o pendrive é feita em ordem numérica e só do que é novo. Nada que só existe no pendrive é apagado. A única exclusão é a regravação de um "buraco" (ver `DESIGN.md` → Pendrive).
- Progresso por etapa, sem porcentagem inventada.
- O segredo do Spotify não aparece em log, teste nem screenshot.

## Git

- Commits pequenos, mensagem em português dizendo o que mudou.
- Não faça commit nem push sem pedido explícito.

## Pronto quando

- [ ] Faz o que foi pedido e respeita o `DESIGN.md`
- [ ] Teste novo cobrindo a regra (lógica central)
- [ ] `mvn test` verde
- [ ] Interface conferida na mão, se mexeu em `ui/` (diga o que conferir)
- [ ] `DESIGN.md` atualizado se uma regra mudou
