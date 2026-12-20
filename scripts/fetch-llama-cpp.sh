#!/usr/bin/env bash
set -euo pipefail

# Keep the native dependency out of Git while making every build reproducible.
TAG="v1.2.0"
SHA256="37b7738ab4410424bc0534720c39b9cfd0157f2ee99f971b2428f512c386f895"
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEST_DIR="$ROOT_DIR/third_party/llama.cpp"
ARCHIVE="$ROOT_DIR/third_party/llama.cpp-$TAG.tar.gz"
TEMP_DIR="$(mktemp -d)"

cleanup() {
    rm -rf "$TEMP_DIR"
    rm -f "$ARCHIVE"
}
trap cleanup EXIT

if [[ -f "$DEST_DIR/CMakeLists.txt" ]]; then
    echo "llama.cpp $TAG is already available at $DEST_DIR"
    exit 0
fi

mkdir -p "$ROOT_DIR/third_party"
rm -rf "$DEST_DIR"

echo "Downloading llama.cpp $TAG..."
curl --fail --location --silent --show-error \
    "https://codeload.github.com/ggml-org/llama.cpp/tar.gz/refs/tags/$TAG" \
    --output "$ARCHIVE"

echo "$SHA256  $ARCHIVE" | sha256sum --check --strict -
mkdir -p "$TEMP_DIR/source"
tar -xzf "$ARCHIVE" -C "$TEMP_DIR/source" --strip-components=1
mv "$TEMP_DIR/source" "$DEST_DIR"

echo "llama.cpp $TAG is ready at $DEST_DIR"
