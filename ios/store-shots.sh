#!/bin/bash
# The App Store pictures, straight from the simulator: seven screens in every language, with a tidy kitchen
# (web/scripts/store-seed.mjs). Run ios/check.sh first: it builds the app and makes the recording the timer hears.
#   ios/store-shots.sh [out/dir] [languages …]
# web/scripts/store-frames.mjs puts the words around them.
set -euo pipefail
cd "$(dirname "$0")"
out=${1:-build/store}; mkdir -p "$out"; out=$(cd "$out" && pwd); [ $# -gt 0 ] && shift
langs=${*:-en it de fr es pt cs sv}
app=dev.marinangeli.luxe wav=$PWD/build/check/shot.wav
# LUXE_PHONE=<simulator id> picks one; otherwise the first iPhone that is running.
phone=${LUXE_PHONE:-$(xcrun simctl list devices booted -j | node -e '
  const d = JSON.parse(require("fs").readFileSync(0)).devices; console.log(Object.values(d).flat().find((x) => /^iPhone/.test(x.name)).udid)')}
xcrun simctl install "$phone" build/dd/Build/Products/Debug-iphonesimulator/Luxe.app
xcrun simctl status_bar "$phone" override --batteryState discharging --batteryLevel 100 --wifiBars 3 --cellularBars 4
xcrun simctl ui "$phone" appearance dark
# see <language> <picture> <seconds to wait> <route> [NAME=value …]
see() {
  local lang=$1 name=$2 wait=$3 route=$4; shift 4
  xcrun simctl terminate "$phone" $app 2>/dev/null || true
  ( export SIMCTL_CHILD_LUXE_STORE="$(node ../web/scripts/store-seed.mjs "$lang")" SIMCTL_CHILD_LUXE_ROUTE="$route"
    for v in "$@"; do export "SIMCTL_CHILD_$v"; done
    exec xcrun simctl launch "$phone" $app ) > /dev/null
  # The clock on top agrees with the greeting and the shots: the real time, set again for every picture.
  xcrun simctl status_bar "$phone" override --time "$(date +%H:%M)"
  sleep "$wait"
  xcrun simctl io "$phone" screenshot --type=jpeg "$out/${lang}_$name.jpg" > /dev/null 2>&1
}
for l in $langs; do
  see "$l" home 6 '{"name":"home"}'
  see "$l" grind 5 '{"name":"guide","id":"espresso_double","step":1}'
  see "$l" coach 5 '{"name":"coach","shot":5}'
  see "$l" kitchen 5 '{"name":"home","cat":"kitchen"}'
  see "$l" beans 5 '{"name":"beans"}'
  see "$l" cup 6 '{"name":"cup","id":"espresso_double"}'
  see "$l" shot 27 '{"name":"guide","id":"espresso_double","step":5}' "LUXE_WAV=$wav"
  echo "$l done"
done
xcrun simctl status_bar "$phone" clear
xcrun simctl terminate "$phone" $app || true
