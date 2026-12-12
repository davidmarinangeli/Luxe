# Luxe — Touchscreen Companion for Ninja Luxe Café

An open-source, landscape-first Android companion app built in **Kotlin + Jetpack Compose** (with zero Material dependency) designed to live on a spare Android phone or tablet docked next to your **Ninja Luxe Café** espresso machine.

**Zero hardware mods. Zero cloud accounts. 100% local by default.**

<p align="center">
  <img src="docs/screenshots/vetrina_dark.jpg" alt="Luxe Companion App — Vetrina UI overview" width="100%" />
</p>

---

> [!NOTE]
> **Built specifically for a docked Xiaomi Mi A2 Lite (Android 10):** Both the app layout (829×390 dp landscape with a notch-split left navigation rail) and the 3D-printed dock (`hardware/dock/shell_a.scad`) were built and measured specifically for a **Xiaomi Mi A2 Lite**. Other Android 10+ phones and tablets work via automatic aspect-clamped scaling, and the OpenSCAD model is parameterized so you can adjust it to your own device's dimensions.

## Why This Exists

The Ninja Luxe Café makes great espresso out of the box, but day-to-day dialing in leaves a few gaps: remembering grind offsets per coffee bag, timing extractions without holding your phone, checking your puck, remembering the hidden `_h01`–`_h08` settings menu, and scaling milk recipes to the jug's real `MIN` / `MAX` lines.

Luxe turns any spare Android 10+ phone (or tablet) sitting in a drawer into a dedicated brushed-steel countertop console for your machine.

---

## Supported Machines

Choose your model and region during the 30-second first-launch onboarding (or switch anytime in **Settings → Machine**):

| Model | Tier | Baskets | Drinks & Workflow | Milk Froth & Jug | Mains / Pump |
|---|---|---|---|---|---|
| **ES501** *(EU/UK)* | Essential (2-in-1) | Double, Luxe | Espresso, Americano, Classic / Rich / Over Ice filter · handheld assisted tamper | 2 presets (Thin, Thick) · Standard jug (`65–235 ml`) | 50 Hz (EU/UK) |
| **ES601 / ES655** *(EU/UK & US/CA)* | Premier (3-in-1) | EU/UK: Single, Double, Luxe<br>US/CA: Double, Luxe *(Single toggleable)* | + Cold Brew & Cold-Pressed · EU/UK Hot Water · handheld assisted tamper | 4 presets (Steamed, Thin, Thick, Cold Foam) · Standard jug (`65–235 ml`) | 50 Hz (EU/UK) · 60 Hz (US/CA) |
| **ES701** *(EU/UK & US/CA)* | Pro (3-in-1 Flagship) | Single, Double, Luxe | + **Ristretto & Lungo** · **Integrated side-lever tamper** · Independent Hot Water tap | 5 presets (+ **Extra-Thick**) · **XL jug** (`65–355 ml`) | 50 Hz (EU/UK) · 60 Hz (US/CA) |

---

## Key Features

- **Hands-Free Acoustic Sensing (Zero Hardware Mods):**
  - **Pump Auto-Timer:** A Goertzel tone detector locked to your AC mains frequency (**50 Hz** EU/UK or **60 Hz** US/CA) vs. ±15 Hz sidebands listens through the phone microphone, ignores voices/podcasts, separates pre-infusion from the main extraction, and starts/stops the shot timer automatically.
  - **Grinder & Frother Ears:** Broadband treble detection + completion beep detection automatically advance the Brew and Froth guides when grinding or frothing finishes.
  - *Audio stays strictly on-device. Don't want mic access? Skip permission and use the manual timer.*
- **Per-Bean Memory & Grind Drift Chart:** Track active and past coffees, roast date freshness ring, per-bean `_h06` brew temperature, your grind vs. the machine's `RECOMMENDED` grind per drink/basket, and a grind drift chart over time.
- **Dial-In Coach + Optional Gemini AI:**
  - Deterministic rule engine follows the manual's exact lever order (grind → strength → `_h06` temperature) combined with your weighed yield and extraction time.
  - **Optional QR Puck Check:** Spins up a tiny local Wi-Fi server (`:8765`) with a one-time QR code. Scan it with your pocket phone, snap your puck in the browser, and get on-device sharpness/exposure checks — plus an optional **Gemini** diagnosis for channeling, uneven tamp, or wet pucks.
  - **Optional Gemini Shot Reader:** Streams a second opinion next to the Coach (and lets you pick which setting change to apply to your next shot).
- **Official & Community Recipes ("Fills As You Pour"):** Animated layered glass that previews the finished drink, empties, and pours each layer step by step — respecting your machine's milk jug `MIN` / `MAX` lines. Includes official recipes plus 19 community recipes.
- **Care & Hidden Menu Reference:** Log water filter swaps (2-month countdown), Clean/Descale cycles, and keep a tap-to-record cheat sheet for `_h01`–`_h08`.
- **Bilingual (English & Italian):** Switch live anytime in **Settings** (including AI prompts and the local QR puck upload page).
- **Standby Shelf Clock:** Dims into an ambient kitchen clock after idle time (with gentle pixel drift and ambient light-sensor brightness).

---

## Quick Start (Install the APK)

1. Download the latest `luxe-*.apk` from **GitHub Releases** and sideload it on any Android 10+ (`minSdk 29`) phone or tablet.
2. Complete the 4-step **Welcome Wizard**:
   - Pick **English** or **Italiano**
   - Select your **Ninja Luxe Café model** (`ES501` / `ES601` / `ES701`) and **Region** (`50 Hz EU/UK` or `60 Hz US/CA`)
   - Optionally grant **Microphone** access for hands-free pump/grinder/beep detection
   - Optionally add a free **Gemini API key** from [Google AI Studio](https://aistudio.google.com/apikey) by scanning the on-screen QR code from your pocket phone over local Wi-Fi *(no typing on the dock — and completely optional; everything works 100% offline without one)*
3. Everything above can be changed later under **Care → Settings**.

---

## Forking & Building From Source

### Prerequisites
- **JDK 17**
- **Android SDK** (Platform 36, Build Tools 36)
- Android Studio or command-line Gradle

### 1. Clone and Build (Zero Keys Required)
```bash
git clone https://github.com/davidmarinangeli/Luxe.git
cd Luxe
./gradlew assembleRelease
```
No API keys or secrets are needed to compile, test, or run the app.

### 2. Optional `local.properties` Configuration (For Forks)
Create or edit `local.properties` (git-ignored) to bake defaults into your build:

```properties
sdk.dir=/path/to/your/Android/sdk

# Optional: bake in a free Gemini API key (can also be entered in-app under Settings -> AI & Dock)
gemini.key=YOUR_GEMINI_API_KEY

# Optional: point the in-app updater at your own GitHub fork (leave empty to disable updates)
github.repo=your-username/Luxe

# Optional: only needed if your fork is PRIVATE (public repos work anonymously with no token)
github.token=github_pat_read_only_contents_token
```

### 3. Self-Updating Your Fork via GitHub Actions
The included workflow [`.github/workflows/release.yml`](.github/workflows/release.yml) builds a signed release APK (`luxe-<commitCount>.apk`) and publishes it to GitHub Releases. To use it on your fork:
1. Encode your signing keystore (`base64 -i ~/.android/debug.keystore | pbcopy`) and add it as a GitHub Actions secret named `DEBUG_KEYSTORE`.
2. Put your keystore's SHA-256 fingerprint in `signing-sha256.txt` (or update the workflow check).
3. Trigger **Actions → Release → Run workflow**.
4. In the app, tap **Care → Check for updates** (dedicated Device Owner docks install silently while in standby Shelf mode).

### 4. Running Tests
```bash
# Unit tests (audio DSP 50/60 Hz, dial-in coach, machine profiles, Gemini parser)
./gradlew testDebugUnitTest

# Visual Robolectric screenshot suite (writes PNGs to app/build/shots/)
./gradlew testDebugUnitTest -Pshots
```

---

## Adding Per-Model Video Clips Locally (Optional)

> **Why aren't videos bundled in the repo?** SharkNinja's official *"Getting Started"* videos are copyrighted, so public builds ship without embedded MP4s. Instead, the app shows clean built-in step visuals plus a QR code linking directly to SharkNinja's official video for your selected model (`ES501`, `ES601`, or `ES701`).

If you want short, muted looping clips inside the **Setup**, **Brew**, and **Froth** guides on your dock, you don't even need Android Studio or a USB cable:

1. On your dock, open **Care → Settings → Machine → Receive over Wi-Fi** (shows a local URL like `http://192.168.1.42:8765/c/<token>` + QR).
2. On your computer (requires `ffmpeg` and `yt-dlp`), run one command:
   ```bash
   # Premier ES601 (YouTube official guide) — slices & pushes over Wi-Fi in one step:
   python3 tools/setup-video/build_clips.py --model es601 --download --push http://<dock-ip>:8765/c/<token>

   # Pro ES701 (Vimeo official guide):
   python3 tools/setup-video/build_clips.py --model es701 --download --push http://<dock-ip>:8765/c/<token>

   # Essential ES501:
   python3 tools/setup-video/build_clips.py --model es501 --download --push http://<dock-ip>:8765/c/<token>
   ```
3. Clips are saved to persistent app storage (`filesDir/clips/<model>/`) so **they survive every future OTA app update** while keeping the public APK lean and copyright-clean. You can also omit `--push` to bundle them into a local source build (`app/src/main/assets/clips/<model>/`, git-ignored). See [`tools/setup-video/README.md`](tools/setup-video/README.md) for details.

---

## How We Built the Countertop Kitchen Dock (Strongly Recommended)

While Luxe now runs on any unrooted Android 10+ phone or tablet, **we strongly recommend dedicating an old spare phone and rooting it** if you plan to leave it plugged in next to your espresso machine 24/7.

> [!WARNING]
> **Battery safety & rooting disclaimer:** Leaving an unrooted phone plugged in at 100% charge 24/7 (especially on top of a warm espresso machine) can degrade or swell the battery over time. We rooted our dedicated **Xiaomi Mi A2 Lite** step-by-step with **Claude** specifically to run a boot-time charge cap (`75–80%`) and kiosk lockdown. Rooting and unlocking a bootloader always carry some risk — follow the notes in [`docs/dock-phone-root-plan.md`](docs/dock-phone-root-plan.md) at your own risk, or use a phone with a built-in 80% charge limiter / a smart plug timer if you prefer not to root.

### 1. 3D-Printed Top-Edge Dock (`hardware/dock/`)
We designed a parametric **OpenSCAD** twin-cap cradle ([`hardware/dock/shell_a.scad`](hardware/dock/shell_a.scad)) specifically measured for the **Xiaomi Mi A2 Lite (no case)** sitting on the stainless top edge of the ES601EU control panel (no glue, thin silicone pads underneath, hidden right-angle USB cable channel):
- **Adapting to another phone:** The STL files in `hardware/dock/out/` are sized for the Mi A2 Lite (`149.3 × 71.7 × 8.8 mm`). To fit a different phone, edit the dimensions at the top of `shell_a.scad` and re-export with OpenSCAD.
- **Material:** Print in **PETG or ASA** — the top of the espresso machine gets warm and PLA can soften or warp.
- **Test prints first:** Export `test_pocket.stl` and `test_cap.stl` (10-minute prints) to check phone fit and cable clearance before printing the full shell.
- Full measurements, print settings, and renders are in [`hardware/dock/README.md`](hardware/dock/README.md).

### 2. Rooting & Hardening a Spare Phone (`docs/dock-phone-root-plan.md`)
Everything we did on our **Xiaomi Mi A2 Lite (Android 10)** is documented in [`docs/dock-phone-root-plan.md`](docs/dock-phone-root-plan.md) and [`tools/dock/`](tools/dock/):

- **Battery Charge Cap (Main reason to root):** [`tools/dock/charge-cap.sh`](tools/dock/charge-cap.sh) runs as a Magisk boot script and holds the battery between **75% and 80%** (draining above 80%, holding at 80%, charging below 75%) so the lithium cell stays cool and healthy instead of sitting at 100% forever.
- **Opt-In Home Launcher & Kiosk Mode:**
  - In **Settings → AI & Dock**, toggle **Enable as Home launcher** if you want the phone to boot directly into Luxe (disabled by default so regular phones are never interrupted).
  - For full kiosk lock-task + silent background updates, provision Device Owner on a freshly wiped phone (with no Google accounts) via ADB:
    ```bash
    adb shell dpm set-device-owner com.luxe.companion/.kiosk.DockAdminReceiver
    ```
  - **Hidden kiosk exit:** 7 quick taps on the empty middle strip of the left navigation rail open Android Settings.
- **Debloat & Double-Tap-to-Wake:** [`tools/dock/debloat.sh`](tools/dock/debloat.sh) strips unneeded background packages; [`tools/dock/dt2w.sh`](tools/dock/dt2w.sh) enables kernel double-tap-to-wake on supported touch panels.

---

## Architecture Highlights

- **UI:** 100% Jetpack Compose with a bespoke brushed-steel & obsidian design system (`ui/theme/LuxeTheme.kt`, `ui/components/Vetrina.kt`, `ui/components/Components.kt`) — zero Material dependencies, custom Canvas gauges, layered translucent drink glasses, and aspect-clamped density scaling.
- **Local Persistence:** Room SQLite database (`data/db/LuxeDatabase.kt`) with schema migrations preserved across versions.
- **Audio DSP:** Pure Kotlin Goertzel pump detector (`audio/PumpDetector.kt`), treble-delta grinder detector (`audio/GrindDetector.kt`), and tone beep detector (`audio/BeepDetector.kt`).
- **Local Puck Server:** Lightweight embedded `ServerSocket` HTTP server (`puck/PuckServer.kt`) with 15-minute single-use tokens, JPEG header validation, and client-side canvas resizing.

---

## Disclaimer

Luxe is an independent, unaffiliated open-source community project. It is **not** affiliated with, endorsed by, or sponsored by SharkNinja Operating LLC. *Ninja* and *Ninja Luxe Café* are trademarks of their respective owners.
