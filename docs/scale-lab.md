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
- Not known: how to tare from the app (`ffb1` / `ffb3` accept writes). Luxe can subtract a starting weight instead.
