#!/bin/bash
# Сборка release-APK Ящика (aarch64). Подпись — свой keystore
# ~/.local/share/yashik/yashik-release.keystore (пароль в keystore-pass.txt).
# Использование: bash scripts/build-apk.sh
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
export ANDROID_NDK_HOME="${ANDROID_NDK_HOME:-$HOME/Android/Sdk/ndk/27.0.12077973}"
export NDK_HOME="$ANDROID_NDK_HOME"
NDK_BIN="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin"
export CC_aarch64_linux_android="$NDK_BIN/aarch64-linux-android24-clang"
export CXX_aarch64_linux_android="$NDK_BIN/aarch64-linux-android24-clang++"
export AR_aarch64_linux_android="$NDK_BIN/llvm-ar"
export RANLIB_aarch64_linux_android="$NDK_BIN/llvm-ranlib"
export PATH="$NDK_BIN:$PATH"

export YASHIK_KEYSTORE="${YASHIK_KEYSTORE:-$HOME/.local/share/yashik/yashik-release.keystore}"
export YASHIK_KEYSTORE_PASS="${YASHIK_KEYSTORE_PASS:-$(cat "$HOME/.local/share/yashik/keystore-pass.txt")}"

[ -f "$YASHIK_KEYSTORE" ] || { echo "нет keystore: $YASHIK_KEYSTORE" >&2; exit 1; }

bash scripts/android-sync.sh
touch src-tauri/build.rs

npx tauri android build --apk --target aarch64

RELEASE_DIR="src-tauri/target/aarch64-linux-android/release"
ASSETS=$(ls -d "$RELEASE_DIR"/build/yashik-*/out/tauri-codegen-assets 2>/dev/null | head -1 || true)
if [ -z "$ASSETS" ] || [ -z "$(ls -A "$ASSETS" 2>/dev/null)" ]; then
  echo "ГЕЙТ: tauri-codegen-assets пуст — фронт не вшит, APK не выпускать" >&2
  exit 1
fi
echo "фронт в APK: $(ls "$ASSETS" | wc -l) ассетов"

BT=$(ls -d "$HOME"/Android/Sdk/build-tools/* | sort -V | tail -1)
OUT=$(find src-tauri/gen/android -name "app-universal-release.apk" -o -name "app-universal-release-unsigned.apk" | head -1)
[ -n "$OUT" ] || { echo "APK не найден" >&2; exit 1; }

VER=$(python3 -c "import json;print(json.load(open('src-tauri/tauri.conf.json'))['version'])")
mkdir -p "$HOME/Downloads"
FINAL="$HOME/Downloads/yashik-$VER.apk"

if "$BT/apksigner" verify "$OUT" >/dev/null 2>&1; then
  cp "$OUT" "$FINAL"
else
  "$BT/zipalign" -f 4 "$OUT" /tmp/yashik-aligned.apk
  "$BT/apksigner" sign --ks "$YASHIK_KEYSTORE" \
    --ks-pass "pass:$YASHIK_KEYSTORE_PASS" --key-pass "pass:$YASHIK_KEYSTORE_PASS" \
    /tmp/yashik-aligned.apk
  cp /tmp/yashik-aligned.apk "$FINAL"
fi

"$BT/aapt" dump badging "$FINAL" | grep -E "^package|launchable-activity" || true
"$BT/apksigner" verify --print-certs "$FINAL" | grep -E "DN|SHA-256" || true
echo "APK: $FINAL ($(du -h "$FINAL" | cut -f1))"
