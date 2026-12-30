#!/bin/sh
# Renders the chosen family and encodes it for both apps: OGG for Android's SoundPool, MP3 for the web (Safari has no OGG).
# Needs python3 + numpy and ffmpeg. Usage: tools/sounds/build.sh [family]
set -e
cd "$(dirname "$0")/../.."
fam=${1:-acciaio}
tmp=$(mktemp -d)
python3 tools/sounds/chimes.py "$tmp" > /dev/null
for pair in ghiera:dial passo:step partito:shot_start finito:shot_end connessa:scale_on stabile:steady persa:scale_off pronta:ready; do
  wav="$tmp/${fam}_${pair%%:*}.wav"; name=${pair##*:}
  ffmpeg -v error -y -i "$wav" -c:a libvorbis -q:a 5 -bitexact "app/src/main/res/raw/chime_$name.ogg"
  case $name in scale_*|steady) continue ;; esac # the web app has no scale
  ffmpeg -v error -y -i "$wav" -c:a libmp3lame -b:a 96k -bitexact "web/src/sounds/$name.mp3"
done
