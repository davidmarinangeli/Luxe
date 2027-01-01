# Luxe

**A better coffee from your Ninja Luxe Café, one step at a time.**

I keep an old phone on top of my espresso machine. It shows me the next thing to do, starts the timer when it hears the pump, asks how the coffee tasted, and tells me the one thing to change next time. Now it does that on any phone.

**[Open the web app](https://davidmarinangeli.github.io/Luxe/)** on iPhone, Android or a computer · **[Download the Android app](https://github.com/davidmarinangeli/Luxe/releases/latest)** for a phone that lives on the machine

Free, no account, no ads, and it works offline.

<p align="center">
  <img src="docs/media/dock.jpg" alt="A phone running Luxe in a stand on top of a Ninja Luxe Café, showing a single espresso ready to start" width="100%" />
</p>

## From basket to taste

One guide for every drink. Each step shows the part to touch, and the next step is always in sight.

<p align="center">
  <img src="docs/media/espresso.webp" alt="A single espresso in Luxe: basket, grind, tamp, lock, display, the shot with its running seconds, the taste question and the next grind to try" width="100%" />
  <br /><sub>A whole espresso, with the shot itself sped up.</sub>
</p>

It works upright in your hand too, in light or dark.

<p align="center">
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/media/phone_dark.webp" /><img src="docs/media/phone_light.webp" alt="Five phone screens: the usual drink, locking the portafilter, the shot at 28 seconds, how did it taste, and the next grind to try" width="100%" /></picture>
</p>

## Your coffee, your cup

Tap the cup on the first screen and eighteen of them are waiting on the shelves: glass, porcelain, hand-glazed mugs, stoneware, paper, steel. Pick one for that drink or for every drink. From then on your shots pour into it, and a single comes in a smaller cup than a double.

<p align="center">
  <img src="docs/media/cups.webp" alt="Tapping the cup under the machine opens three shelves with eighteen cups; porcelain, steel and a mug with a dripping glaze are tried, and the mug ends up under the spouts" width="100%" />
</p>

## What it does

<table>
  <tr>
    <td width="50%" valign="top"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/media/coach_dark.webp" /><img src="docs/media/coach_light.webp" alt="The coach after a bitter shot: grind at 13, one coarser" width="100%" /></picture><br /><b>One change at a time.</b> Say if the shot was sour, balanced or bitter. The coach looks at your time, your weight and your last shots, and suggests a single change. It starts from Ninja's manual, and says so when a tip comes from the community.</td>
    <td width="50%" valign="top"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/media/beans_dark.webp" /><img src="docs/media/beans_light.webp" alt="A coffee with its roast date, temperature and grind for each drink" width="100%" /></picture><br /><b>Every coffee keeps its settings.</b> Grind, temperature and roast date stay with the bag. Change beans and they come back. You can scan the barcode of a new bag instead of typing.</td>
  </tr>
  <tr>
    <td valign="top"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/media/kitchen_dark.webp" /><img src="docs/media/kitchen_light.webp" alt="My kitchen: a shelf with ten ingredients at home, and the 36 drinks they make" width="100%" /></picture><br /><b>My kitchen.</b> Tick what you have at home from 32 ingredients, and see every drink you can make with it, plus what one more would add. There are 42 recipes from the manual, the community and café menus: cortado, espresso tonic, dirty chai, matcha cloud.</td>
    <td valign="top"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/media/glass_dark.webp" /><img src="docs/media/glass_light.webp" alt="Building an iced caramel latte: caramel sauce, ice and whipped cream in the glass" width="100%" /></picture><br /><b>Your own drinks.</b> Build one layer by layer, watch the glass fill, and share it with a link.</td>
  </tr>
  <tr>
    <td valign="top"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/media/pour_dark.webp" /><img src="docs/media/pour_light.webp" alt="The pour step of a flat white, with a steel jug over the glass" width="100%" /></picture><br /><b>Milk too.</b> Which froth to pick, how much to fill the jug, when to pour. A small drink never leaves you under the jug's MIN line.</td>
    <td valign="top"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/media/care_dark.webp" /><img src="docs/media/care_light.webp" alt="Care: water filter, clean cycle, descale cycle, something wrong, hidden menu" width="100%" /></picture><br /><b>Care.</b> When you last cleaned, what that light means, and the hidden menu in plain words.</td>
  </tr>
</table>

And also:

- **It listens.** The timer starts and stops with the pump, and the guide moves on when the grinder or the frother is done. It copes with phones whose microphone cuts deep sounds, and with a grinder that was already running. Cold-pressed goes quiet for long stretches, so there the timer keeps going for at least three minutes: tap Stop when the machine is done. The sound is worked out on the phone and goes nowhere, and every step has a button if you'd rather tap.
- **It weighs** (Android app). With a [supported Bluetooth scale](docs/scale-lab.md) the grams of coffee, espresso and milk show up by themselves, and the cup's weight comes off on its own. It's tested with a cheap Huajun scale (Bluetooth name `NSCALE`). The Timemore Dot and Basic 3 Link and the Bookoo Themis and Themis Ultra are in too. I don't own those, so tell me if a number looks off. **Settings → App & Audio → Bluetooth scale** tells you if yours works.
- **Puck check.** Take a photo of the puck and, with your own Gemini key, get a word on channeling, an uneven tamp or a soupy one.
- **Guest mode.** Pick a few drinks for guests or an Airbnb, and they get a simple menu with a QR code, without touching your settings.
- **A clock when nobody's brewing.** Leave it on the machine and it dims to the time, your beans and your last shot. The Android app shows the phone's battery there too.
- **Eight languages.** English, Italian, German, Czech, Spanish, Portuguese, French and Swedish.

## Try it

### Web app (iPhone, Android, desktop)

The fastest way to try Luxe, and the only one on an iPhone.

1. Open **[https://davidmarinangeli.github.io/Luxe/](https://davidmarinangeli.github.io/Luxe/)**.
2. Install it so it opens full screen and works offline:
   - **iPhone:** Safari → **Share** → **Add to Home Screen**.
   - **Android:** Chrome → tap the **Install** banner (or Chrome menu → **Install app**).
3. Pick your language, machine and region. Everything is stored locally on your phone, with a backup file under **Settings**, and updates land automatically via the service worker when you reopen it online.

### Android app (best for a dedicated dock)

The same app, plus what a phone that stays on the machine needs: the Bluetooth scale, the battery level on the clock, and a kiosk mode where the screen follows the light in the room. It runs on any phone or tablet with Android 10 or newer.

1. On that phone, open the [latest release](https://github.com/davidmarinangeli/Luxe/releases/latest) and download the `luxe-*.apk` file.
2. Open the downloaded file. Android will ask you to allow installs from your browser. Allow it and install. Play Protect may warn you because the app isn't from the Play Store. That's normal for any app installed this way.
3. Go through the short welcome setup, upright or sideways. You pick your language, your machine and your region, and you can let it use the microphone for the automatic timer.

That's it. Your shots, beans and settings stay on the phone.

The app looks for a new version every few hours, and **Settings → App & Audio** has "Check for updates". Coming from a version before 0.2.0, that button is still under Care. Your shot log is kept across updates.

### Link your phone to the dock (optional)

On the dock, open **Settings → Phones** and scan the code with your phone: it opens the web app, and your own drinks and your kitchen stay the same on both. On an iPhone with Luxe already on the Home Screen, type the short code shown beside the QR instead. You can link several phones and unlink them from the dock.

### Gemini is optional

Everything above works without it. If you want a second opinion on your shots and puck photos, get a free API key from [Google AI Studio](https://aistudio.google.com/apikey). On the web app (or a single Android phone), paste it in **Settings** (or straight from the puck check). On a docked phone, tap **"Scan QR from phone"** in Settings → AI & Dock, scan it with your everyday phone on the same Wi-Fi, and paste the key there.

With a key, the coach gets a Gemini reading next to its own advice (and you pick which change to apply), and puck photos get a verdict. Puck and coffee bag photos, shot details and the name of your coffee are sent to Google when you use these features. With a free key outside the EU, UK and Switzerland, Google may use them to improve its products and people may review them ([terms](https://ai.google.dev/gemini-api/terms)), so keep faces and private things out of the picture. Without a key nothing leaves the phone except, on the web app, one anonymous tick a day (see below), your own drinks and inventory if you link another phone (encrypted, see below), the update check, Ninja's public guide photos (cached once fetched), YouTube's player when you open a step's video in the web app and, when you scan a coffee bag, the number of its barcode, looked up in [Open Food Facts](https://world.openfoodfacts.org) (data under ODbL, pictures under CC BY-SA).

### Privacy and security

Here is what the app can do and when.

- **Microphone (optional).** Only open on three steps of a guide: grinding, brewing (with its timer) and frothing. It listens for the grinder, the pump's hum and the frother's beep, works out the sound on the phone in real time and keeps nothing. Leave the step and the mic closes. Turn the permission off and the timer works with the Start button. (There is a hidden developer setting that saves shot recordings, plus the phone's motion sensor readings and battery temperature, to the phone for tuning the detectors. It is off by default, and the files leave the phone only if you share them from Settings or pull them over USB.)
- **Bluetooth (optional, Android).** Only for the scale, and only asked for when you look for one in Settings. Android 11 and older also ask for location, because that's how those versions allow a Bluetooth search. The app never reads where you are.
- **Internet.** Used for six things only: the update check (GitHub's public releases page, every few hours and from Settings), the lookup of a coffee bag's barcode in Open Food Facts (only the number and your app's language are sent), Gemini if you added a key (see above), linked phones if you link any (see below), Ninja's public guide photos for your machine, and a small web page on your own Wi-Fi so your everyday phone can send a puck photo, paste a key or keep a backup. That page only runs while the puck, coffee bag, key, video or backup screen is open. A photo or key link takes one upload, the video link takes a set of clips, the backup link saves the file or takes one back, and each expires after 15 minutes. The page is plain HTTP, so use it on a Wi-Fi you trust. The app does not open anything to the internet: only devices on your Wi-Fi can reach that page.
- **Updates.** The app has no permission to install apps. On an ordinary phone "Download" opens the new APK in your browser. Only a dock set up as device owner installs updates by itself. Android refuses an update signed with any key other than the one you installed.

**Backup.** Settings → App & Audio → Backup saves your shots, coffees, own drinks and settings to one file, and takes it back. The web app and the Android app open each other's files. Puck photos, recordings, your Gemini key and the link to other phones are not in it. If you have Android's own backup switched on, the app gives it the same file and nothing else, so a new phone can start with your log.

**Linked phones.** Nothing is sent until you open Settings → Phones. From then on your own drinks, what is in your kitchen and the names of your devices are encrypted on the device and pass through a small relay on Cloudflare ([its code](relay/)). The key is only in the QR code or in the exchange behind the typed code, so the relay can't read them; it does see that devices are talking, when, and from which IP address. How it works: [docs/linked-phones.md](docs/linked-phones.md).

**Visit count (web app only).** To know whether people come back, the web app adds one to a daily total: a first visit or a return, and one more on a day you made a shot. On a first visit it also says which kind of place you came from (Reddit, LinkedIn, Google, GitHub, another site, or none). Your browser works this out from a few dates it keeps to itself and sends a single word, at most once a day for each. There is no cookie, no id and nothing about your coffee, and only the totals are stored, on the same small service as linked phones ([its code](relay/src/tally.ts), [what the app sends](web/src/count.ts)). Cloudflare, which runs it, sees the IP address like any web host; the count doesn't keep it. Switch it off in Settings → Count my visits. It is also off if your browser sends Do Not Track or Global Privacy Control. The Android app counts nothing.

There are no accounts, no ads and no tracking of who you are or what you do in the app. "What to buy" in Care opens a page on the Luxe site, where links to Amazon can be affiliate links and are marked as such. Your beans, shots, photos and settings live in the app's own storage on the phone. The code is all here if you want to check, and if you find a problem please [open an issue](https://github.com/davidmarinangeli/Luxe/issues).

## Supported machines

| Machine | Model | What's different in the app |
|---|---|---|
| Mini | ES301 | 60-step grinder, steps for the manual steam wand, filter sizes for your region |
| Mini Plus | ES351, ES352 | 60-step grinder, steamed, thin and thick froth, hot water on the ES352 |
| Essential | ES501 | Double and Luxe baskets, thin and thick froth |
| Premier | ES601 | Double and Luxe baskets (Single too in the EU and UK), cold brew and cold-pressed, four froth styles |
| Pro | ES701 | Ristretto and Lungo, built-in lever tamper, extra-thick froth, XL jug |

If you have an ES655, pick the Premier for now. It's the closest one, but not every extra of that model is in yet.

During setup you also pick EU/UK (50 Hz, ml) or US/CA (60 Hz, oz). The pump hums at your mains frequency, so this is what the automatic timer listens for.

To be upfront, I own an ES601EU and that's the only one I've used it with. The others come from Ninja's manuals and guides, and the 60 Hz detection has only been checked on one recording from a real machine. If something is off for your model, please [open an issue](https://github.com/davidmarinangeli/Luxe/issues).

## Making it a permanent kitchen dock

The app is happy on a phone you pick up now and then. But it really shines when a spare phone lives next to the machine, always on and always plugged in. Here's how mine is set up.

### The phone and the stand

The layout and the stand were both built around a **Xiaomi Mi A2 Lite** (Android 10, 2280×1080, notch on the left in landscape). It's cheap second hand and the screen is a good size for this.

Other Android 10+ phones and tablets work too. The app adapts to the screen, upright or lying down. Only a phone set up as a locked dock stays lying down.

The stand sits on the stainless top edge of the control panel, above the Ninja logo, with no glue and thin silicone pads underneath. The right end hides a 90° micro-USB plug so the cable goes down behind the machine. The model is [`hardware/dock/shell_a.scad`](hardware/dock/shell_a.scad) (OpenSCAD). Every measurement is a parameter at the top of the file, so for another phone you change the phone size and export again. Print it in PETG or ASA since the top of the machine gets warm and PLA can soften. Do the two 10 minute test prints for the phone fit and the plug first. Settings and measurements are in [`hardware/dock/README.md`](hardware/dock/README.md).

### Please look after the battery

A phone that sits at 100 percent around the clock, on top of a warm machine, will wear its battery out and can end up with a swollen one. If your dock phone stays plugged in all the time, cap the charge.

**What I did, and what I'd recommend for a dedicated spare phone, is root it.** I rooted my Mi A2 Lite with Claude walking me through every step, and a small boot script ([`tools/dock/charge-cap.sh`](tools/dock/charge-cap.sh)) now keeps the battery between 75 and 80 percent forever. The full write-up is in [`docs/dock-phone-root-plan.md`](docs/dock-phone-root-plan.md). Rooting wipes the phone and can go wrong, so only do it on a phone you don't need for anything else, and at your own risk.

If you'd rather not root:
- Many recent phones (Samsung, Pixel and others) have a battery setting that stops charging at 80 or 85 percent. Turn it on.
- Or put the charger on a smart plug or a plain timer plug that only gives it power for a few hours a day.

### Kiosk mode (optional)

- In Settings → AI & Dock, turn on "Enable as Home launcher" and the phone boots straight into Luxe.
- For a locked kiosk with silent updates, make Luxe the device owner. This only works on a freshly reset phone with no Google account on it. With USB debugging on, run
  ```bash
  adb shell dpm set-device-owner com.luxe.companion/.kiosk.DockAdminReceiver
  ```
- To get out of kiosk mode, tap the empty middle of the menu on the left (next to the notch) 7 times quickly. Android settings open.
- [`tools/dock/debloat.sh`](tools/dock/debloat.sh) removes apps a dock phone doesn't need, and [`tools/dock/dt2w.sh`](tools/dock/dt2w.sh) turns on double tap to wake where the kernel supports it. Both were written for the Mi A2 Lite.

---

## For developers and tinkerers

Nothing below is needed to use the app.

### Build it

You need JDK 17 and the Android SDK (platform 36, build tools 36).

```bash
git clone https://github.com/davidmarinangeli/Luxe.git
```

```bash
cd Luxe
```

```bash
./gradlew assembleRelease
```

No keys or secrets are needed to build, test or run it.

A build you make yourself is signed with your own debug key, so it can't update an install from this repo's releases. Android would make you uninstall first, and that deletes the shot log: save a backup in Settings before you do. To try a build next to the real app, add `-Ptwin` and you get a separate "Luxe test" app.

### `local.properties`

This file is git-ignored. Everything in it is optional apart from `sdk.dir`.

```properties
sdk.dir=/path/to/Android/sdk

# Build a Gemini key into the app (it can also be added on the phone)
gemini.key=YOUR_GEMINI_API_KEY

# Point the updater at your fork's releases (default davidmarinangeli/Luxe)
github.repo=your-username/Luxe

# Only for a private fork. Public repos are read without a token.
github.token=github_pat_with_contents_read_only
```

### Releases for your fork

[`.github/workflows/release.yml`](.github/workflows/release.yml) builds a signed APK and publishes it as release `build-<N>` with the file `luxe-<N>.apk`, where N is the commit count. People see the version instead (0.2.0 is build 114). That's what the app's updater looks for.

1. Base64 your signing keystore and add it as the Actions secret `DEBUG_KEYSTORE`. On a Mac, `base64 -i ~/.android/debug.keystore | pbcopy` copies it.
2. Put the keystore's SHA-256 fingerprint in [`signing-sha256.txt`](signing-sha256.txt). The workflow refuses to publish if the key doesn't match. [`docs/updates.md`](docs/updates.md) has the `keytool` line.
3. Run Actions → Release → Run workflow.
4. Set `github.repo` to your fork, install that build once, and from then on it updates from your releases.

### Tests

```bash
./gradlew testDebugUnitTest
```

That covers the pump and grinder detectors at 50 and 60 Hz, the coach, the machine profiles and the Gemini parsing. Screenshots of every screen render on the JVM with Robolectric and land in `app/build/shots/`.

```bash
./gradlew testDebugUnitTest -Pshots
```

### Step video clips

The guides can play short muted clips for each step. Ninja's official videos are copyrighted, so none are in this repo or in the APK. Out of the box the app draws its own picture for each step and shows a QR to Ninja's video for your model.

If you want clips on your own dock, `tools/setup-video/build_clips.py` cuts them from Ninja's video and sends them to the phone over Wi-Fi. You need Python 3, `ffmpeg` and `yt-dlp`.

1. On the dock, open Settings → Machine and tap "Receive over Wi-Fi". It shows a QR and a short address with a 4-digit code, like `192.168.1.42:8765/c/4821`.
2. Open that address in your computer's browser and tap "Copy Mac/PC command", or type the command yourself with your model (`es501`, `es601` or `es701`).
   ```bash
   python3 tools/setup-video/build_clips.py --model es601 --download --push http://192.168.1.42:8765/c/4821
   ```
3. Run it from the repo folder. It downloads the video, cuts the clips and uploads them to the dock. The code works for 15 minutes.

The clips are stored in the app's own storage, so they survive updates. Leave out `--push` to put them in `app/src/main/assets/clips/<model>/` for a local build instead (that folder is git-ignored). More in [`tools/setup-video/README.md`](tools/setup-video/README.md).

### Web app

The PWA lives in [`web/`](web/README.md) (Preact + TypeScript + Vite) and shares its strings and machine facts with the Android app.

```bash
cd web && npm install
npm test            # unit tests (coach, pump, grinder, viewport fit, repeat steppers)
npm run build       # static bundle for GitHub Pages (dist/)
npm run companion   # rebuilds the phone-to-dock companion page in app/src/main/assets/companion/
```

Every push to `main` touching `web/` or the string files deploys automatically to [https://davidmarinangeli.github.io/Luxe/](https://davidmarinangeli.github.io/Luxe/).

### Translations

Luxe currently ships in English, Italian, German, Czech, Spanish, Portuguese, French and Swedish. Both the Android app and the web app pull their copy from the same two places:

- [`app/src/main/res/values/strings.xml`](app/src/main/res/values/strings.xml) (shared app strings; translations live in `values-it/`, `values-de/`, `values-cs/`, `values-es/`, `values-pt/`, `values-fr/`, `values-sv/`)
- [`web/src/web-strings.ts`](web/src/web-strings.ts) (a handful of web-only labels like Install, dock mode and backup)

If you'd like to refine an existing translation or add another language (Dutch, Polish, Japanese, …), open an issue or PR with a translated copy of those two files.

### How it's put together

- Kotlin and Jetpack Compose, no Material components. The machine, the steel and every glass are painted in code, from the same shapes on Android and the web. The rules behind the look are in [`docs/redesign.md`](docs/redesign.md).
- Room for beans, shots, puck photos and settings, with every migration kept.
- Pump detection is a Goertzel filter at the mains frequency compared with the bands either side and the room's own hum (`audio/PumpDetector.kt`). Grinder and beep detectors sit next to it.
- The puck, key and clip QR codes all point at a tiny HTTP server on port 8765 that only runs while that screen is open, with one-time tokens (`puck/PuckServer.kt`).
- Machine facts come from the official manuals ([`docs/es601eu-manual-facts.md`](docs/es601eu-manual-facts.md)). Community advice is kept separate and labelled in the app.

---

## Support Luxe

Luxe is free, offline and open source, with no accounts, ads or paywalls. If it helped you dial in a good cup, you can **[buy me a coffee](https://ko-fi.com/davidmarinangeli)** (totally optional).

---

MIT licensed, see [LICENSE](LICENSE). Do what you like with the code.

Luxe is a personal project and has nothing to do with SharkNinja. Ninja and Ninja Luxe Café are their trademarks.
