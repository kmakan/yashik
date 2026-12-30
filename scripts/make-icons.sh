#!/bin/bash
# Иконка приложения: один SVG → все размеры (desktop, Android, магазин).
# Запускать после правок src-tauri/icons/source-icon*.svg; затем android-sync.sh
# разложит готовые mipmap в gen/android.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ICONS="$ROOT/src-tauri/icons"

rsvg-convert -w 1024 -h 1024 "$ICONS/source-icon.svg" -o "$ICONS/icon-1024.png"
rsvg-convert -w 1024 -h 1024 "$ICONS/source-icon-fg.svg" -o "$ICONS/icon-fg-1024.png"
python3 "$ROOT/scripts/layout_icons.py"
echo "make-icons: ok"
