#!/bin/sh
# Nexus2: renders the approved editor's sounds (tools/nexus_visual_compare/editor-inicio.html, its "SOM") into
# res/raw/nx_*.ogg. Needs node with node-web-audio-api (npm install node-web-audio-api) and ffmpeg with libvorbis.
# The rendering is seeded, so the same editor gives the same files.
set -e
HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$HERE/../..
TMP=$(mktemp -d)
node "$HERE/render.js" "$ROOT/tools/nexus_visual_compare/editor-inicio.html" "$TMP"
for f in "$TMP"/*.wav; do
  b=$(basename "$f" .wav)
  ffmpeg -loglevel error -y -i "$f" -c:a libvorbis -q:a 5 "$ROOT/platforms/android/app/src/main/res/raw/nx_$b.ogg"
done
cp "$TMP/meta.json" "$HERE/meta.json"
echo "$(ls "$TMP"/*.wav | wc -l) sounds"
