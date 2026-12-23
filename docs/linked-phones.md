# Linked phones

A dock and the phones of the house show the same drinks and inventory (owner, 2026-12-23: everything in common, no
profiles, no accounts). Stage one shares `mydrink.*` and `inv.*`; beans and settings come next, then the shot log.

## Pieces

| | |
|---|---|
| `relay/` | Cloudflare Worker, two Durable Objects: `Room` (a dock and its phones), `Pair` (one typed code, ten minutes) |
| `app/…/data/link/` | the dock: `LinkSync` (network, storage), `LinkMerge` (who wins), `LinkCrypto`, `Linked` (what the screens show) |
| `web/src/linked.ts`, `linkmerge.ts`, `linkcrypto.ts` | the phone, the same three |
| `web/src/linkvectors.json` | shared cases: `LinkTest.kt` and `link.test.ts` must both get these answers |

`Linked.RELAY_URL` holds the relay's address (the web reads it from `machine.json`; `VITE_RELAY` overrides it in a build).
Blank = linking is hidden on both.

## What the relay can see

Rows of `{id, rev, blob}`. The id is an HMAC of the setting's name, the blob is AES-256-GCM of `{k, v, t, by}`, and both keys
come from a 32-byte secret made by the dock. The secret travels only in the QR (after `#`, which browsers do not send) or in
the answer to a typed code. The relay does see: addresses, times, sizes, how many phones and rows. Phone names are encrypted.

Each device has its own password, kept by the relay as a hash. Unlinking deletes it: that phone reads nothing new, and keeps
what it already had. The room's secret is not changed, so it protects against the relay, not against an unlinked phone that
also got hold of the relay's data.

## Linking

- **QR**: `…/Luxe/#pair=` + version, room, secret, invite. An invite works once, for ten minutes. The page asks before it links.
- **Typed code** (an iPhone opens the QR in Safari, whose storage is not the installed app's): 8 characters, no 0/O/1/I/L.
  Both sides stretch it (PBKDF2, 300,000 rounds); half of the result finds the offer, the other goes into the keys of a P-256
  exchange. The phone proves it knows the code, the dock answers with what the QR holds. A wrong proof burns the code. A
  hostile relay would have to guess the code within its ten minutes; afterwards it is worth nothing.
- The code works only while Settings → Phones is on screen.
- A phone's own drinks are added to the dock's. Same id but different: both stay, one as a copy. Inventory: the dock's, plus
  what only the phone had ticked.

## Staying in step

Nothing hooks into the places that save: each side compares its settings with what was last agreed (`link.items`), so edits
made offline are found too. A change is sent on top of the row number it was based on; if the relay has a newer row it hands
that back instead, and the latest edit wins (the higher device id on a tie). Deletions are rows with no value.

Dock: at once after a change, every 20 s in use, every minute on the shelf, every 30 min with no phone linked.
Phone: at once after a change, every 20 s while on screen, and when it comes back to the front.

`link.fresh` holds the drinks that came from elsewhere and were not opened on this device: the amber dot.
`link.state` holds the keys: it is left out of the web's backup file.

## Checks

- `cd relay && npm run dev`, then `npm test`.
- `cd web && npm run check:link`: relay, the dock's Kotlin code and three browsers together (JDK and Android SDK needed).

## Publishing

`.github/workflows/relay.yml` publishes from main when the secrets `CLOUDFLARE_API_TOKEN` ("Edit Cloudflare Workers") and
`CLOUDFLARE_ACCOUNT_ID` exist. Free plan: 100,000 requests a
day, about 5,000 for a dock in use all day. The limits are shared by every house on this relay: past them linking pauses for
everyone until 00:00 UTC, and nothing saved on the devices is touched. The Free plan cannot run up a bill.

A room is deleted after 400 days without a visit, or 30 days when no phone is linked to it.
