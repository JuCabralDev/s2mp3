#!/usr/bin/env bash
# Instala o s2mp3 para o usuário atual: JAR, ícone e atalho no lançador do Omarchy.
#
#   ./install.sh               compila (rodando os testes) e instala
#   ./install.sh --uninstall   remove o app (configuração e músicas ficam)
set -euo pipefail

cd "$(dirname "$0")"

DATA="${XDG_DATA_HOME:-$HOME/.local/share}"
APP_DIR="$DATA/s2mp3"
ICON="$DATA/icons/hicolor/scalable/apps/s2mp3.svg"
DESKTOP="$DATA/applications/s2mp3.desktop"

if [[ "${1:-}" == "--uninstall" ]]; then
  rm -f "$DESKTOP" "$ICON"
  rm -rf "$APP_DIR"
  echo "s2mp3 removido. A configuração (~/.config/s2mp3) e as músicas não foram tocadas."
  exit 0
fi

missing=()
for cmd in java mvn spotdl ffprobe yt-dlp; do
  command -v "$cmd" >/dev/null || missing+=("$cmd")
done
if (( ${#missing[@]} )); then
  echo "Faltando no PATH: ${missing[*]} (veja os pré-requisitos no DESIGN.md)." >&2
  exit 1
fi

echo "Compilando e rodando os testes…"
mvn -q package

install -Dm644 target/s2mp3.jar "$APP_DIR/s2mp3.jar"
install -Dm644 packaging/s2mp3.svg "$ICON"

# Caminhos absolutos: o lançador não expande ~ nem garante o mesmo PATH do terminal.
JAVA="$(command -v java)"
mkdir -p "$(dirname "$DESKTOP")"
cat > "$DESKTOP" <<EOF
[Desktop Entry]
Version=1.0
Type=Application
Name=s2mp3
GenericName=Spotify para MP3
Comment=Baixa faixas, álbuns e playlists do Spotify como MP3 para o pendrive do carro
Keywords=spotify;mp3;musica;música;pendrive;carro;
Exec="$JAVA" -jar "$APP_DIR/s2mp3.jar"
Icon=s2mp3
Terminal=false
Categories=AudioVideo;Audio;
StartupWMClass=s2mp3
StartupNotify=true
EOF

if command -v update-desktop-database >/dev/null; then
  update-desktop-database -q "$DATA/applications" || true
fi

echo "Instalado: procure \"s2mp3\" no lançador (Super + Espaço)."
