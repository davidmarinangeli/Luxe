#!/bin/sh
# Copy the pump recordings (WAV + tap marks JSON) from the dock phone to tools/dock/audio/.
# Each file covers one visit to the timer screen that had a Start tap.
set -e
OUT="$(dirname "$0")/audio"
mkdir -p "$OUT"
n=0
for f in $(adb shell su -c "'ls /data/data/com.luxe.companion/files/audio/'" | tr -d '\r'); do
  adb exec-out su -c "cat /data/data/com.luxe.companion/files/audio/$f" > "$OUT/$f"
  echo "$OUT/$f"
  n=$((n + 1))
done
if [ "$n" -eq 0 ]; then
  echo "No recordings on the phone yet. One is saved each time a shot is timed (Avvia tapped on the timer screen)."
else
  echo "$n files copied to $OUT"
fi
