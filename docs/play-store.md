# Luxe on Google Play

Prepared 2027-01-01. The App Store's side is `docs/app-store.md` and `docs/iphone-app.md`.

## The Play edition

One code, two editions. `-Pplay` builds the one for Google Play; `Edition.PLAY` is true in it. Without the flag nothing changes.

| | GitHub | Google Play |
|---|---|---|
| Application id | `com.luxe.companion` | `dev.marinangeli.luxe` (the iPhone app's; permanent after the first upload) |
| Updates | its own, from GitHub | only Google Play |
| Kiosk as device owner | yes | no device admin in the manifest |
| Gemini, and the puck check that needs it | with the owner's key | no: Google allows only its paid service in apps offered in the EEA, UK and Switzerland |
| Ninja's photos and clips | downloaded in the guide | painted pictures only |
| Icon | the cup | the ring of the web app and the iPhone app |
| Ko-fi | yes | yes: Play allows tips outside its own payments when all of it goes to the maker and nothing digital is given for it |

A new feature that touches one of these rows asks `Edition.PLAY`. `tools/play/check.py` refuses a bundle with any of it, in CI too.

**People with the GitHub app.** Another id, so Play installs beside it and never touches it: nobody loses a log, and nobody is moved
without wanting it. To move: Settings → Backup in the old app, restore the file in the new one, then uninstall the old one. The dock
stays on the GitHub app.

## Build

```bash
LUXE_UPLOAD_PASS=… ./gradlew :app:bundleRelease -Pplay -Pluxe.upload=<luxe-upload.keystore>
python3 tools/play/check.py app/build/outputs/bundle/release/app-release.aab
```

The upload key is not in this repository and never goes in it. It only proves who uploads: Google signs what people install with a key of
its own (Play App Signing), and a lost upload key can be reset in the console. The version code is the number of commits, so build from
`main`, in a full clone; Play refuses a code it has seen.

## The page

```bash
./gradlew :app:testDebugUnitTest -Pplay -Pshots -Pscreens=… -Plang=de --tests '*StoreShots*'     # the real screens, per language
NODE_PATH=$(npm root -g) node tools/play/frames.mjs ios/store/texts.json app/build/shots <out>    # framed, 1440 × 2560, and the 1024 × 500 picture
python3 tools/play/texts.py ios/store/texts.json <out>                                            # title, short and long description
```

Icon: `web/public/icon-512.png`. Category: Food & Drink. Free, no ads, no in-app purchases. Privacy policy:
https://davidmarinangeli.github.io/Luxe/privacy.html. Support: https://davidmarinangeli.github.io/Luxe/support.html.

## What the console asks, and the facts

- **App access**: everything opens without an account and without a machine.
- **Ads**: none. **Government, finance, health, news**: none.
- **Audience**: 18 and over. Nothing in it is for children.
- **Content rating**: a reference app, no violence, sex, gambling, chat or location sharing. Two recipes name alcohol (espresso martini,
  Irish cream latte), so the question about alcohol is a yes.
- **Data safety**. "Collected" means sent off the phone, for anybody.
  - The maker receives nothing: no account, no analytics, no crash reports.
  - Microphone: worked out on the phone. Not collected. A recording is kept, on the phone only, when the person switches that on.
  - Photos: a bag's photo stays on the phone; its barcode is read there.
  - A barcode's number goes to Open Food Facts, which answers and is asked nothing else. It names a product, not a person, and no type on
    Google's list fits it. If the form is ever read more strictly: *App activity, other user-generated content*, optional, for the app
    to work, not shared (the person started it).
  - Linked phones: own drinks and ingredients, end-to-end encrypted. Google leaves that out of "collected" when no one in between can read it.
  - So: **no data collected, no data shared**.
- **Permissions**: microphone (the pump, the grinder), Bluetooth (kitchen scales), and location only up to Android 11, where a
  Bluetooth search needs it. None of Google's sensitive declarations applies.
- **The owner's own answers, never filled in for them**: EU trader status, identity, payments, agreements, the name.

### Notes for the reviewer

> Luxe is a guide, timer and log for people who own a Ninja Luxe Café espresso machine. No account is needed, and everything opens
> without a machine: choose any model on the first screen.
>
> To try it: tap Start and go through the steps. On the Brew step the app can listen for the machine's pump (microphone, asked for there)
> to run the timer; without a machine, start and stop it by hand. After the shot, pick how it tasted to see the advice. The sound is
> analysed on the phone and never sent.
>
> Bluetooth is only for kitchen scales (Settings), optional. Luxe is independent and not affiliated with SharkNinja; "Ninja Luxe Café" is
> mentioned only to say which machines the app is for.

## The way to the public page

A personal account opened after 13 November 2023 has to run a closed test first: at least 12 people opted in for 14 days in a row. Then it
can ask for production, answering what the testers said and what changed, and Google reviews that.

1. The account (the owner): identity, $25 once, trader status.
2. The app in the console, the page, the forms above, the first bundle into *Closed testing*.
3. The testers' addresses go into a list in the console, or they join a Google Group; each opens the opt-in link and installs from Play.
   Fifteen to twenty, so that two who leave do not restart the count.
4. After 14 days: *Apply for production*.

## Not checked

- On a real phone: the Play edition has only been seen in rendered screens. The target level went from 35 to 36 for every edition.
- The Portuguese page is European Portuguese like the App Store's; the app itself mixes European and Brazilian.
