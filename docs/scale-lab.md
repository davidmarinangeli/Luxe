# Scale lab ("Luxe Bilancia")

A small app of its own (`:scalelab`, `com.luxe.scalelab`, Android 7+) for learning how a Bluetooth scale speaks,
on any phone near it. It is not part of Luxe and must not be published as a GitHub release: the dock installs
whatever `releases/latest` holds.

It connects to the scale, subscribes to everything that notifies, reads everything readable, and walks through ten
tests (empty, coin, glass, full glass, heavy, tare, below zero, other unit, slow pour, off). At each one the number on
the scale's display is typed in, so the messages can be matched to real weights. A scale that refuses connections is
listened to through its advertisements instead.

## The file

"Esporta tutto" shares `bilancia_<date>.txt`: seconds since the app opened, event, details; bytes in hex.

| Event | Meaning |
|---|---|
| `ADV` | an advertisement: address, signal, name, raw bytes |
| `SERVICE`, `CHAR`, `READ` | what the scale offers, and the values it lets us read |
| `NOTIFY` | a message from the scale (`service/characteristic bytes`) |
| `WEIGHT` | the number typed from the display, with the last message of each kind |
| `FORMULA` | the app's own guess at where the weight sits (`Solver.kt`), a hint only |
| `NOTE pour start/end` | the slow pour, for update rate and lag |
| `WRITE`, `WRITTEN` | a command sent to the scale |
| `LINK`, `SILENT`, `LISTEN_ONLY` | connection changes; no message for 8 s; advertisements only |

"Comandi avanzati" on the last screen writes bytes without a new build, one per line: `fff1 fd0004…` or `mtu 185`.

## Build

    ./gradlew :scalelab:testDebugUnitTest            # -Pshots also renders every screen to scalelab/build/shots
    ./gradlew :scalelab:assembleRelease -Pscalelab.keystore=<keystore>

Use the same keystore each time, or the new version will not install over the old one.

## What the first recording said (2026-12-22)

The Huajun scale calls itself `NSCALE`. Decoder: `app/.../scale/NScale.kt`, checked by `NScaleTest` against the
recording (`app/src/test/resources/scale/nscale.tsv`): all 8 weights typed in grams match to 0.1 g, from -209.1 to 840.7 g.

- Service `ffb0`, notify `ffb2`, not encrypted, no command needed. 8 bytes about every 0.23 s:
  `ac 05 00 | tenths of a gram, big-endian | unit + sign | ca still / ce moving | unknown`.
- Unit (high digit of byte 5): 0 g, 1 ml, 2 oz (/10); 3 and 4 look like lb:oz and fl oz (/100), not confirmed.
- After a pour stops, "still" comes about 0.5 s later. On a very slow trickle the number can stick for around a second.
- Its advertisement carries a similar block (`ac 05 00 00 00 00 ce ce`), so the weight may also be readable
  without connecting. Only one was caught, at zero: VERIFY.
- No remote tare is known, so Luxe remembers containers and subtracts them.

## What else it can do

From Marek Lewandowski's [huajun-bluetooth-kitchen-scale-api](https://github.com/mlewand/huajun-bluetooth-kitchen-scale-api) (MIT), which
worked out the same model. VERIFY on ours: only the weight messages above were seen in our recording.

| | What | Bytes |
|---|---|---|
| Read | weight, unit, below zero, still / moving | `ac 05 00 …` (above) |
| Read | the +Plate or Total button was pressed | `ac 05 fe 1e 03` / `04` |
| Write | the four nutrition counters on its display | 20 bytes to `ffb1`: `ad 01` + six 24-bit numbers × 10 |

Nobody has found a remote tare, a sound, a light or the battery level. `ffb3`–`ffb6` and service `181d` are unexplored.

## In Luxe

`app/.../scale/`: `ScaleLink` (radio), `ScaleHub` (what screens see), `Weigher` + `CupMeter` (readings → settled, lifted, first drip; pure,
`WeigherTest`), `ScaleDemo` (a pretend scale, test build only). Screens: `ui/components/ScaleUi.kt`. Guide clips:
`tools/scale-video`.

Settings → App → "Is it supported?" opens `ScaleGuide` (rules `ScaleCheck`, `ScaleCheckTest`; radio `ScaleProbe`), the only way to pair a scale.
It lists what is nearby, connects to the one tapped, subscribes to every characteristic that notifies and only listens. Frames that
`NScale` reads are shown as a number to compare with the display; "Yes, the same" pairs it. Everything else (refused, silent, unknown
messages, wrong number) ends on a page that says which; the last three offer a report: a new public issue on this repository filled in
with the scale's name, its services and a few messages, never its Bluetooth address. Where there is no browser the link is a QR.
A new kind of scale is added from such a report: write its decoder beside `NScale` and let `ScaleCheck` try it.

## Other scales

- **Timemore Black Mirror Dot (TES017) and Basic 3 Link (TES016)**: decoder in `scale/Timemore.kt`, written from the maker's own
  document (https://github.com/TIMEMORE-COFFEE/open-scale-protocol). First heard from a real Dot through issue #56 (2026-12-28): the
  weight was right, then our own "weigh in grams" was answered, as that document
  says, with `a5 5a 03 06 00 01 01` (done), which Luxe took for "ounces". A reply to
  an order (opcode `03`) says done or failed, never a value. The scale talks only to the phone it remembers: hold its button until
  the light blinks fast to make it forget.
- **Bookoo Themis (`BOOKOO_SC …`) and Themis Ultra (`BOOKOO_SC_U …`)**: decoder in `scale/Bookoo.kt`, from the maker's own document
  (https://github.com/BooKooCode/OpenSource) and a report a user mailed from a real Ultra (2026-12-30, Luxe 0.2.10): twenty messages, all with a
  correct checksum, 429.5 to 432.8 g and back to 0 (`BookooTest`). Weight on `0ffe/ff11`, no pairing, no greeting. How often it speaks is
  not in the document, so the reader goes by the clock. VERIFY: the number against its display (the report left it blank), and a negative weight.
- **AVX K-112E-B**: protocol unknown; needs what the guide in Settings collects.
