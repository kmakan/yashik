#!/bin/bash
# Нативная Android-часть Ящика (виджет, тонировка, JS-мост) живёт в android/ и
# накатывается в сгенерированный gen/android. Идемпотентно: запускать после
# `npx tauri android init` и перед каждой сборкой APK.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
GEN="$ROOT/src-tauri/gen/android"
APP="$GEN/app/src/main"

[ -d "$GEN" ] || { echo "нет $GEN — сначала: npx tauri android init" >&2; exit 1; }

mkdir -p "$APP/java/com/vault/yashik" "$APP/res/layout" "$APP/res/xml" "$APP/res/drawable" "$APP/res/values"

cp "$ROOT"/android/app/src/main/java/com/vault/yashik/*.kt "$APP/java/com/vault/yashik/"
cp "$ROOT"/android/app/src/main/res/layout/*.xml "$APP/res/layout/"
cp "$ROOT"/android/app/src/main/res/xml/*.xml "$APP/res/xml/"
cp "$ROOT"/android/app/src/main/res/drawable/*.xml "$APP/res/drawable/"
cp "$ROOT"/android/app/src/main/res/values/*.xml "$APP/res/values/"

# Иконка приложения: адаптивная (mipmap-anydpi-v26 + фg/bg) и растровые mipmap-*.
# Без этого `tauri android init` оставляет в gen/android дефолтную иконку Tauri.
ICONS="$ROOT/src-tauri/icons/android"
for d in "$ICONS"/mipmap-*; do
  name="$(basename "$d")"
  mkdir -p "$APP/res/$name"
  cp "$d"/* "$APP/res/$name/"
done
cp "$ICONS"/values/*.xml "$APP/res/values/"

python3 "$ROOT/scripts/patch_android_manifest.py" "$APP/AndroidManifest.xml"
python3 "$ROOT/scripts/patch_android_gradle.py" "$GEN/app/build.gradle.kts"
echo "android-sync: ok"
