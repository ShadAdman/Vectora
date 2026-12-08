#!/bin/sh
# Xcode build phase: puts the all-MiniLM-L6-v2 files into the app bundle as `minilm/`, where the
# IosBundle defaults look for them. The 91 MB model is not in the repository; download it first
# (pinned revision and checksum: .github/workflows/test.yml) into VECTORA_MODEL_DIR, default ~/models/all-MiniLM-L6-v2.
set -eu

MODEL_DIR="${VECTORA_MODEL_DIR:-$HOME/models/all-MiniLM-L6-v2}"
RESOURCES="$SRCROOT/../vectora-engine-skainet/src/jvmTest/resources"
DEST="$TARGET_BUILD_DIR/$UNLOCALIZED_RESOURCES_FOLDER_PATH/minilm"

for f in model.safetensors config.json pooling_config.json; do
  if [ ! -f "$MODEL_DIR/$f" ]; then
    echo "error: $MODEL_DIR/$f not found. Download the model or set VECTORA_MODEL_DIR." >&2
    exit 1
  fi
done

mkdir -p "$DEST"
for f in model.safetensors config.json pooling_config.json; do
  cp -f "$MODEL_DIR/$f" "$DEST/$f"
done
# Optional Q8_0 GGUF of the same model, for the `-vectoraModel q8_0-packed|q8_0-expanded` launch argument.
rm -f "$DEST/model.q8_0.gguf"
if [ -f "$MODEL_DIR/model.q8_0.gguf" ]; then
  cp -f "$MODEL_DIR/model.q8_0.gguf" "$DEST/"
fi
# The vocabulary and the Python reference vectors used by the on-device check.
cp -f "$RESOURCES/vocab.txt" "$RESOURCES/embedding_reference.json" "$DEST/"
