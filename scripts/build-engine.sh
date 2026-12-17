# Build "otak" Go menjadi engine.aar untuk aplikasi Android.
#
#   ./scripts/build-engine.sh            # arm64 saja (cepat, HP modern)
#   ./scripts/build-engine.sh all        # arm64 + armv7 + x86_64
#
# Hasil: app/libs/engine.aar
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
export ANDROID_NDK_HOME="${ANDROID_NDK_HOME:-$(ls -d "$ANDROID_HOME"/ndk/* 2>/dev/null | tail -1)}"
export PATH="$PATH:$(go env GOPATH)/bin"

TARGET="${1:-arm64}"
case "$TARGET" in
  arm64) TARGETS="android/arm64" ;;
  all)   TARGETS="android/arm64,android/arm,android/amd64" ;;
  *)     echo "target tidak dikenal: $TARGET (pakai: arm64 | all)" >&2; exit 1 ;;
esac

if ! command -v gomobile >/dev/null; then
  echo "gomobile belum ada. Pasang dulu:" >&2
  echo "  go install golang.org/x/mobile/cmd/gomobile@latest" >&2
  echo "  go install golang.org/x/mobile/cmd/gobind@latest" >&2
  exit 1
fi

mkdir -p "$ROOT/app/libs"
cd "$ROOT/engine"

# gobind wajib tercatat di go.mod (Go 1.24+ tool directive).
grep -q "tool golang.org/x/mobile/cmd/gobind" go.mod || \
  go get -tool golang.org/x/mobile/cmd/gobind

gomobile bind \
  -target "$TARGETS" \
  -androidapi 26 \
  -o "$ROOT/app/libs/engine.aar" \
  -javapkg com.ferdifir.linktok \
  .

echo "OK: app/libs/engine.aar ($TARGETS)"
