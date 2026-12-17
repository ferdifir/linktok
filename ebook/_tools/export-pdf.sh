#!/usr/bin/env bash
# Export ebook ke PDF.
# Pakai:  bash _tools/export-pdf.sh <slug>
#   bash _tools/export-pdf.sh linktok-scene
set -euo pipefail

TOOLS_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
EBOOKS_DIR="$(cd "$TOOLS_DIR/.." && pwd)"

if [[ $# -lt 1 ]]; then
    echo "Pakai: bash _tools/export-pdf.sh <slug>" >&2
    echo "Slug tersedia:" >&2
    for d in "$EBOOKS_DIR"/*/; do
        name="$(basename "$d")"
        [[ "$name" == _* ]] && continue
        echo "  - $name" >&2
    done
    exit 1
fi

SLUG="$1"
DIR="$EBOOKS_DIR/$SLUG"

if [[ ! -d "$DIR/src" ]]; then
    echo "Folder naskah tidak ditemukan: $DIR/src" >&2
    exit 1
fi

CHROME="${CHROME:-$(command -v google-chrome || command -v chromium || command -v chromium-browser || true)}"

if [[ -z "$CHROME" ]]; then
    echo "Chrome/Chromium tidak ditemukan. Set CHROME=/path/ke/chrome." >&2
    exit 1
fi

node "$TOOLS_DIR/render.mjs" "$SLUG"

"$CHROME" \
    --headless=new \
    --disable-gpu \
    --no-sandbox \
    --no-pdf-header-footer \
    --virtual-time-budget=5000 \
    --print-to-pdf="$DIR/ebook.pdf" \
    "file://$DIR/ebook.html" 2>&1 | tail -n 3

echo "PDF: $DIR/ebook.pdf"
