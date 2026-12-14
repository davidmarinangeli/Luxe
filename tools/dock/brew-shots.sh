#!/bin/sh
# Screenshots of the espresso brew guide on the dock phone, clips playing.
# Open the brew guide on the phone (Home → Espresso → Prepara), go to each step when asked,
# press Enter here. The script waits for the clip to fade in, then saves two frames a second
# apart (the clips move, so one may catch a better moment).
#   tools/dock/brew-shots.sh            dark theme as it is
#   tools/dock/brew-shots.sh light      switches the app to light first, back to dark at the end
# Output: docs/screenshots/device_brew_<step>_<theme>[_b].png
set -e
OUT="$(cd "$(dirname "$0")/../.." && pwd)/docs/screenshots"
mkdir -p "$OUT"
THEME="${1:-dark}"
APP=com.luxe.companion/.MainActivity

adb get-state >/dev/null 2>&1 || { echo "No phone on adb. Plug in the dock phone and allow USB debugging."; exit 1; }
STAYON=$(adb shell settings get global stay_on_while_plugged_in | tr -d '\r')
adb shell svc power stayon true
adb shell input keyevent KEYCODE_WAKEUP
[ "$THEME" = light ] && adb shell am start -n "$APP" --es theme light >/dev/null

grab() {
  adb exec-out screencap -p > "$OUT/$1.png"
  echo "  $OUT/$1.png"
}

for s in 1_cestello 2_macina 3_pressa 4_aggancia 5_display 6_eroga; do
  printf "Open step %s on the phone, then press Enter (s = skip, q = quit) " "$s"
  read -r a
  [ "$a" = q ] && break
  [ "$a" = s ] && continue
  sleep 2.5   # clip starts and fades in; on step 2 the words shrink after 1.8 s
  grab "device_brew_${s}_${THEME}"
  sleep 1
  grab "device_brew_${s}_${THEME}_b"
done

[ "$THEME" = light ] && adb shell am start -n "$APP" --es theme dark >/dev/null
adb shell settings put global stay_on_while_plugged_in "$STAYON"   # as it was: the 12 h sleep needs it off
echo "Done. Pick the better of each pair and delete the other."
