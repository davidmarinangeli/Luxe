# The iPhone app (ios/)

Started 2027-01-01. The web app (`web/`) inside a small Swift app, to be tried through TestFlight before anyone decides
about the App Store.

## Why an app at all

- **The microphone.** In Safari the pump ear depends on how much bass iOS cuts, and Safari forgets the permission after
  about a minute without listening. The app opens the microphone itself in iOS's measurement mode (`Mic.swift`), which is
  the mode meant to leave the sound alone, and asks for permission once.
- **Bluetooth scales**, later: Safari has no Web Bluetooth, an app has Core Bluetooth.

Not measured yet: how much better a real iPhone hears the pump this way. Nobody has run the app on a real iPhone.

## How it is built

`npm ci && npm run ios` in `web/` builds the page into `ios/web` (git-ignored); Xcode copies that folder into the app.
Then open `ios/Luxe.xcodeproj`, or run `ios/check.sh` on a Mac with an iOS simulator: it builds the app, takes pictures of
a few screens and lets the app time a shot from a recording (it makes its own, or give it one from `tools/dock/audio`).

- `WebController.swift`: the web view, and the answers to what the page asks. `web/src/shell.ts` is the other half:
  change both together. In a browser `shell` is false and nothing there runs.
- `BundleFiles.swift`: serves the page from inside the app at `luxe://app/`. **Never change that address**: the shot log and
  the coffees are stored under it.
- `Mic.swift` (on a queue of its own: iOS can take many seconds over switching the audio on): 16 kHz samples for the detectors the web already has (`pump.ts`, `grind.ts`). Each piece says how old it is,
  so the timer's start is exact. Other apps' sound goes on. A call or another app takes the microphone: the button comes
  back, and listening starts again by itself afterwards.
- `ClipController.swift`: YouTube's player refuses a page without a web address (error 153), so Ninja's clips get a page of
  their own.
- The edges (`--home-bar`, `--menu-l`, `--ml`, `--mr` in `look.css`): the page runs under the clock, the camera and the home bar, so
  anything placed from the top or the bottom counts `--sa-t` / `--sa-b` in. A browser has neither, so look at
  `SHOTS_SIZES=app,app_se,app_side,app_side1 npm run shots` and run `npm run check:turn` after a change of layout. On its side the camera sits between the
  menu's upper and lower signs.
- `Rehearsal.swift`: debug builds only, what `check.sh` uses to open a screen or play a recording instead of the microphone.

## What differs from the web app

- No tip screen ("Buy me a coffee"): Apple lets an app take tips for its maker only through its own payments (App Review
  guideline 3.1.1).
- No Gemini: no key field, no puck check, no reading of labels or shots (`withGemini` in `web/src/shell.ts`). Its terms (23 March
  2026) allow only paid use in apps offered in the EU, the UK and Switzerland, and a user's own key is free by default. Apple
  also wants a yes before anything goes to an AI company (5.1.2). The coach and the barcode lookup stay.
- None of Ninja's product photos (`ninjaPhotos`): Apple asks for permission for other people's pictures (5.2.1). Machines other
  than the ES601 see the drink where the website shows a photo of their controls. The step videos stay, in YouTube's own player.
- No "What's new": the App Store shows its own.
- No visit count, no "install" card. "What to buy" opens the page on the website: the app carries no shop link.
- Backups go through the share sheet.

## Known gaps

- Links and QR codes (shared drinks, a guest menu, linking to a dock) open the website, not the app. The typed dock code
  works in the app.
- It looks for no updates: TestFlight and the App Store do that.
- iPhone only, iOS 18 or later. An iPad runs it as an iPhone app.

## The App Store

David asked on 2027-01-01 for the first public version (1.0), without a try on a real iPhone first. Texts, answers for Apple's
questions and where each comes from: `docs/app-store.md`. Pictures: `ios/check.sh`, then `ios/store-shots.sh` on a Mac, then
`node web/scripts/store-frames.mjs`. The privacy policy and the help page are `web/privacy.html` and `web/support.html`; they go
live with a merge to main, and the app links to them (Settings → About Luxe). Keep the policy true when something new leaves the phone.

## TestFlight

David said yes on 2027-01-01 to a first upload under his own Apple account. 0.1.0 (1), commit 4c66fd0, went up that evening, so
the bundle id `dev.marinangeli.luxe` can never change. Build 2 (3f534e1, the layout David corrected)
followed an hour later. Every upload needs a higher `CURRENT_PROJECT_VERSION`. Still his to decide:

1. Export compliance, asked in App Store Connect. The fact it turns on: linked phones' messages are encrypted with WebKit's
   `crypto.subtle`, which is part of iOS; the app brings no encryption of its own.
2. Who tests. People outside his Apple team need Apple's beta review of the first build.
3. The name, before any store: "Luxe" is Ninja's product name.
