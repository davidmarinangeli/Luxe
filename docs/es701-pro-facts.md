# Ninja Luxe Café Pro (ES701) machine facts

Checked 2026-12-22 against Ninja's ES700 series Owner's Guides, after an owner's report on Reddit. The UK and the US
guide agree on everything below. Anything not listed here was not checked.

| Ref | Document |
| --- | --- |
| IB701UK | ES700 Series Owner's Guide, `ES701UK_IB_M.pdf` (media.flixcar.com) |
| IB701US | ES700 Series Owner's Guide (nfm.com, `68756956-user-manual.pdf`) |

## Brew temperature

On the panel, **not** in the hidden menu: hold TEMP/STRENGTH 3 s until TEMP lights, then low (•), medium (••, default)
or high (•••). Holding it again goes back to STRENGTH. Not available for Over Ice, Cold Brew and cold-pressed (IB701US).

## Hidden menu ("additional settings")

Open: hold SIZE 3 s. Turn the centre dial, START BREW to select, SIZE to leave.

| Code | ES701 | ES601 |
| --- | --- | --- |
| _h01–_h05 | beeps, eco, recommended grind, Barista Assist reset, factory reset | same |
| _h06 | **froth temperature** LO / M (default) / HI | brew temperature |
| _h07 | **water hardness** hd 0–5 | froth temperature |
| _h08 | not in the guide | water hardness |

In the app: `MachineProfile.hasTempButton`, `frothTempCode`, `hardnessCode` and `codes()`.

**VERIFY:** the ES501. A third-party summary of its guide mentions a "Brew Temp" button, but no official ES500 guide
could be read, so the app still treats it like the ES601.
