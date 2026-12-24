# Build + pasang ke HP yang tersambung.
#
#   ./scripts/install.sh          # debug APK
#   ./scripts/install.sh release  # release (sign debug key, buat uji)
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

if [ ! -f app/libs/engine.aar ]; then
  echo "app/libs/engine.aar belum ada." >&2
  echo "Letakkan library engine internal di app/libs/engine.aar lalu jalankan ulang." >&2
  exit 1
fi

VARIANT="${1:-debug}"
case "$VARIANT" in
  debug)   TASK="assembleDebug";   APK="app/build/outputs/apk/debug/app-debug.apk" ;;
  release) TASK="assembleRelease"; APK="app/build/outputs/apk/release/app-release.apk" ;;
  *) echo "variant tidak dikenal: $VARIANT (pakai: debug | release)" >&2; exit 1 ;;
esac

./gradlew "$TASK"

if adb devices | grep -qw device; then
  adb install -r "$APK"
  adb shell am start -n com.ferdifir.linktok/.MainActivity
else
  echo "Tidak ada HP tersambung. APK ada di: $APK"
fi
