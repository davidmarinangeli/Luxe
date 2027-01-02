#!/bin/bash
# Builds the iPhone app for the simulator, opens a few screens and lets it time a shot from a recording.
#   npm ci && npm run ios   (in web/, once)
#   ios/check.sh [out/dir] [shot.wav]
# Pictures and log.txt land in out/dir. Without a recording it makes one: room noise, a 1.3 s pulse at 3 s, 9 s of soak,
# 18 s of pump, so the shot it saves must be about 28.3 s long with the extraction from about 10.3 s.
set -euo pipefail
cd "$(dirname "$0")"
out=${1:-build/check}; mkdir -p "$out"; out=$(cd "$out" && pwd)
wav=${2:-}
app=dev.marinangeli.luxe
xcodebuild -project Luxe.xcodeproj -scheme Luxe -configuration Debug -sdk iphonesimulator -derivedDataPath build/dd \
  -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO build > "$out/build.txt" 2>&1 || { grep -E "error:|warning: unre" "$out/build.txt" | sort -u; tail -5 "$out/build.txt"; exit 1; }
grep -E "warning:" "$out/build.txt" | sort -u || true

phone=$(xcrun simctl list devices available -j | node -e '
  const d = JSON.parse(require("fs").readFileSync(0)).devices;
  const all = Object.entries(d).filter(([r]) => r.includes("iOS")).flatMap(([, l]) => l).filter((x) => /^iPhone/.test(x.name));
  console.log((all.find((x) => x.state === "Booted") ?? all.find((x) => / Pro$/.test(x.name)) ?? all[0]).udid)')
xcrun simctl bootstatus "$phone" -b > /dev/null
xcrun simctl uninstall "$phone" $app || true   # a first opening, and no shots from an earlier check
xcrun simctl install "$phone" build/dd/Build/Products/Debug-iphonesimulator/Luxe.app
if [ -z "$wav" ]; then wav=$out/shot.wav; node -e '
  const R = 48000, segs = [[0, 3], [1, 1.3], [0, 9], [1, 18], [0, 12]], n = segs.reduce((a, [, s]) => a + s * R, 0), b = Buffer.alloc(44 + n * 2);
  let i = 0; for (const [on, s] of segs) for (let k = 0; k < s * R; k++, i++)
    b.writeInt16LE(Math.round(32767 * (0.02 * (Math.random() * 2 - 1) + on * 0.25 * Math.sin(2 * Math.PI * 50 * i / R))), 44 + i * 2);
  b.write("RIFF", 0); b.writeUInt32LE(36 + n * 2, 4); b.write("WAVEfmt ", 8); b.writeUInt32LE(16, 16); b.writeUInt16LE(1, 20); b.writeUInt16LE(1, 22);
  b.writeUInt32LE(R, 24); b.writeUInt32LE(R * 2, 28); b.writeUInt16LE(2, 32); b.writeUInt16LE(16, 34); b.write("data", 36); b.writeUInt32LE(n * 2, 40);
  require("fs").writeFileSync(process.argv[1], b)' "$wav"; fi

store='{"machine.model":"es601","machine.region":"eu","app.lang":"en","news.seen":"99"}'
# see <picture> <seconds to wait> [NAME=value …]: starts the app afresh and takes a picture.
see() {
  local name=$1 wait=$2; shift 2
  xcrun simctl terminate "$phone" $app 2>/dev/null || true
  echo "== $name" >> "$out/log.txt"
  ( export SIMCTL_CHILD_LUXE_STORE="$store"; for v in "$@"; do export "SIMCTL_CHILD_$v"; done
    exec xcrun simctl launch --console-pty "$phone" $app ) >> "$out/log.txt" 2>&1 &
  sleep "$wait"
  xcrun simctl io "$phone" screenshot "$out/$name.png" > /dev/null 2>&1
}
: > "$out/log.txt"
brew='LUXE_ROUTE={"name":"guide","id":"espresso_double","step":5}'
saved='setTimeout(() => console.log("SHOT", JSON.parse(localStorage.shots ?? "[]").at(-1) ?? "none"), 38000)'

xcrun simctl ui "$phone" appearance dark
see first 6 LUXE_STORE='{}' LUXE_JS='
  const reach = async (u, o) => { try { return (await fetch(u, o)).status; } catch (e) { return String(e); } };
  console.log("PAGE", { origin: location.origin, secure: isSecureContext, subtle: !!crypto.subtle, lang: navigator.language,
    top: getComputedStyle(document.documentElement).getPropertyValue("--sa-t"), fonts: [...document.fonts].filter((f) => f.status === "loaded").length });
  console.log("NET", { photo: await reach("https://assets.sharkninja.com/", { mode: "no-cors" }),
    gemini: await reach("https://generativelanguage.googleapis.com/v1beta/models?key=none"),
    relay: await reach("https://luxe-relay.david-marinangeli.workers.dev/v1/none", { method: "POST", body: "{}" }) })'
see start 5
see grind 5 'LUXE_ROUTE={"name":"guide","id":"espresso_double","step":1}'
see settings 5 'LUXE_ROUTE={"name":"setup"}'
see turned 6 LUXE_TURNED=1
see clip 12 LUXE_JS='webkit.messageHandlers.luxe.postMessage({ do: "clip", video: "DIwZvdYx9jo", from: 143, to: 151, close: "Close", note: "Ninja’s official video on YouTube" })'
see backup 7 LUXE_JS='webkit.messageHandlers.luxe.postMessage({ do: "save", name: "luxe-backup.json", text: "{}" })'
see soak 11 "$brew" "LUXE_WAV=$wav" "LUXE_JS=$saved"
sleep 11; xcrun simctl io "$phone" screenshot "$out/pouring.png" > /dev/null 2>&1
sleep 22; xcrun simctl io "$phone" screenshot "$out/done.png" > /dev/null 2>&1
# iOS takes its time over the microphone: the app must go on answering the page (well under 100 ms, not seconds).
see slow 9 "$brew" "LUXE_WAV=$wav" LUXE_SLOW=6 'LUXE_JS=const from = performance.now(); await webkit.messageHandlers.luxe.postMessage({ do: "micAllowed" }); console.log("SLOW answered after ms", Math.round(performance.now() - from))'
xcrun simctl ui "$phone" appearance light
see light 5
xcrun simctl terminate "$phone" $app || true
xcrun simctl ui "$phone" appearance dark
grep -E "PAGE|NET|SHOT|SLOW|uncaught|rejected|error" "$out/log.txt" || true
