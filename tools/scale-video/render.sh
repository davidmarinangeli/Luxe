#!/bin/sh
# Renders the six clips and writes them to the app: PYTHON=<python with bpy> ./render.sh <workdir>
# Frames where nothing moves are rendered once and repeated.
set -e
cd "$(dirname "$0")"
W=$1; PY=${PYTHON:-python3}; OUT=../../app/src/main/assets/clips/shared
mkdir -p "$W" "$OUT"
for c in ${CLIPS:-empty full yield cup pour glass}; do
  if [ $c = pour ] || [ $c = glass ]; then a=43; b=56; else a=24; b=53; fi
  "$PY" scene.py $c "$W" 0 $a > /dev/null
  "$PY" scene.py $c "$W" $b 63 > /dev/null
  i=$((a + 1)); while [ $i -lt $b ]; do cp "$W/${c}_$(printf %03d $a).png" "$W/${c}_$(printf %03d $i).png"; i=$((i + 1)); done
  ffmpeg -v error -y -framerate 20 -i "$W/${c}_%03d.png" -c:v libx264 -profile:v main -pix_fmt yuv420p -crf 21 -preset slow -an -movflags +faststart "$OUT/scale_$c.mp4"
  ffmpeg -v error -y -i "$W/${c}_0$a.png" -q:v 3 "$OUT/scale_$c.jpg"
done
