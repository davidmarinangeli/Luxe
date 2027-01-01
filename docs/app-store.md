# The App Store page

Version 1.0, prepared 2027-01-01. Words in eight languages: `ios/store/texts.py` (checks the lengths, writes `texts.json`).
Pictures: see `docs/iphone-app.md`.

| | |
|---|---|
| Bundle id | `dev.marinangeli.luxe` |
| Category | Food & Drink (second: Lifestyle) |
| Price | free |
| Privacy policy | https://davidmarinangeli.github.io/Luxe/privacy.html |
| Support | https://davidmarinangeli.github.io/Luxe/support.html |
| Marketing | https://davidmarinangeli.github.io/Luxe/ |

## What Apple asks, and the facts

- **Privacy label.** The app sends nothing to its maker. The one thing that collects is YouTube's player, when somebody opens a step's
  video: Google gets the device's details and what was played. Declared as *Usage Data: Product Interaction* and *Identifiers: Device
  ID*, for app functionality, not linked to the person, not tracking. A barcode's number goes to Open Food Facts to answer that one
  question. Linked phones send encrypted rows nobody else can read, which Apple does not count as collecting.
- **Encryption.** Only what iOS has built in (HTTPS and WebKit's `crypto.subtle`).
- **Age.** No accounts, chat, ads, purchases or open web. Three recipes have alcohol in them (espresso martini, Irish cream), so
  "alcohol, tobacco or drug use or references" is *infrequent*.
- **Other people's material.** Ninja's official video plays in YouTube's own player. The name Ninja stands only where it says which
  machines the app is for, next to the line that says the app is independent. Nothing of Ninja's in the icon, the pictures or the keywords.
- **Trader in the EU**, agreements, the name: David's own answers, never filled in for him.

## Notes for the reviewer

> Luxe is a guide, timer and log for people who own a Ninja Luxe Café espresso machine. No account is needed, and everything opens
> without a machine: choose any model on the first screen.
>
> To try it: tap Start on the first screen and go through the steps. On the Brew step the app can listen for the machine's pump
> (microphone, asked for there) to run the timer; without a machine, start and stop it by hand with the button. After the shot, pick how it tasted to see the
> advice. The sound is analysed on the phone and is never recorded or sent.
>
> The guide, recipes, log and advice are part of the app and work offline. The app uses the iPhone's microphone in measurement mode,
> haptics, camera (to photograph a bag of coffee or its barcode) and the share sheet.
>
> Settings → Dock links the phone to a second device running Luxe; it is optional and nothing else depends on it.
>
> Luxe is independent and not affiliated with SharkNinja. "Ninja Luxe Café" is mentioned only to say which machines the app is for.
