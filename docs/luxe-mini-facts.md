# Ninja Luxe Café Mini (ES301) & Mini Plus (ES351 / ES352) machine facts

Status: Compiled on 2026-12-19 from official SharkNinja/Ninja product listings (`ninjakitchen.com`, `ninjakitchen.co.uk`, `ninjakitchen.ie`, `sharkninja.it`), hardware reviews, and `r/NinjaLuxeCafe` owner reports.

**IMPORTANT:** The full printed ES301 / ES351 / ES352 Owner's Guides have not yet been read page by page. Every figure below is tagged with its current verification status; items marked **VERIFY** must be checked against the official PDF manual or a real unit before removing the tag. Never invent or guess unconfirmed presets in `MachineFacts.kt`.

---

## Models & Regional SKUs

| Model in app | Hardware tier | US / CA code (120 V, 60 Hz) | EU / UK code (220–240 V, 50 Hz) | Frothing system |
| --- | --- | --- | --- | --- |
| `ES301` | Ninja Luxe Café Mini | `ES301` | `ES301EU` / `ES301UK` | **Manual steam wand only** (no AutoFroth presets, no magnetic whisk) |
| `ES351` | Ninja Luxe Café Mini Plus | `ES351` | `ES352EU` / `ES352UK` | **Hands-free AutoFroth** wand with tip temperature sensor (**no magnetic whisk**) |

*(Note: `ES655` / `ES655CO` is a retail/Costco variant of the full-size Premier `ES601` bundled with a single basket and minor wand-tip tweak — covered by `ES601` + single-basket override, not a Mini tier.)*

---

## Physical & Core Specs

- **Footprint:** ~30% more compact than full-size ES601 / ES701 (~34.1 cm H × 30.9 cm W × 26 cm D, ~8.8 kg).
- **Power:** 1650 W.
- **Water reservoir:** ~1.3 L (44 fl oz).
- **Bean hopper:** ~250 g.
- **Portafilter:** 53 mm (single-outlet centre spout).
- **Tamper:** Separate assisted tamper + dosing funnel (not an integrated lever tamper like ES701). **VERIFY** dosing funnel inclusion across all SKUs.

---

## Grinder (`1–60`)

- **Steps:** **60 stepped grind settings** (`1` finest – `60` coarsest), upgraded from the 25-step grinder on ES501 / ES601 / ES701. **VERIFY** exact range on both `ES301` and `ES351`/`ES352` printed manuals.
- **Barista Assist (Grind IQ):** Built-in scale in the grinding cradle doses by weight and displays `RECOMMENDED` beside the current grind.
- **Typical community ranges (`r/NinjaLuxeCafe`):** Espresso roughly `8–18`, filter/drip roughly `22–47+` (individual units vary due to factory burr shims — never copy absolute grind numbers across machines).
- **Coach nudge:** Because 1 click on a 60-step grinder is ~0.4× of a 25-step click, the coach nudges by **2 clicks** on 60-step profiles (`MachineProfile.grindNudgeClicks = 2`).
- **App key isolation:** Per-bean grind settings for 60-step models are stored with an `@60` suffix (`grind.mine.<scope>.<drink>@60`), and Room v7 stores `shot.grindMax` so switching between 25-step and 60-step machines never mixes or overwrites prior grind logs.

---

## Baskets

| Basket | Nominal dose | Availability | Notes |
| --- | --- | --- | --- |
| Single | ~9 g (7–9 g) | EU/UK default (`ES352EU`/`ES352UK`, **VERIFY** `ES301EU`/`ES301UK`); omitted in US/CA by default (`singleBasketOverride` available) | Espresso |
| Double | ~18 g (17–19 g) | All SKUs | Espresso (and Café Crema on EU `ES352`, **VERIFY**) |
| Luxe (Mini / Triple) | ~27 g max (**VERIFY**) | Filter / drip coffee up to 12 oz (~355 ml) | **NO 40 g Quad basket** (`hasQuadBasket = false`). **VERIFY** exact box inclusion on EU `ES352`, basket name, and whether a dial "Triple Espresso" exists (deferred from `MachineFacts` until confirmed). |

---

## Supported & Omitted Drinks

### Supported
- **Espresso:** Double espresso (all regions), Single espresso (EU/UK default / override).
- **Filter / Drip Coffee:** Classic, Rich, Over Ice — capped at **12 oz (~355 ml)** (`S` 175 ml, `S+` 235 ml, `M` 295 ml, `M+` 355 ml; **no `L / L+ / XL`**). **VERIFY** exact size codes shown on the Mini display and which sizes each style permits.
- **Americano & Hot Water (regional split — VERIFY):** Enabled for EU/UK (`ES301`/`ES352`), omitted on US/CA (`ES301`/`ES351`).

### Omitted on Mini / Mini Plus
- **NO Cold Brew** (`hasColdBrew = false`)
- **NO Cold-Pressed Espresso** (`hasColdPressed = false`)
- **NO Ristretto / Lungo** (`hasRistrettoLungo = false`, Pro ES701 only)
- **NO 40 g Quad Espresso** (`hasQuadBasket = false`)
- **NO Cold Foam** & **NO Extra-Thick Froth** & **NO magnetic jug whisk**

### Deferred Until Manual Confirms
- **Café Crema** (reported on EU `ES352`: ~18 g double basket → ~150 ml / ~5 oz) — **VERIFY** exact menu name, strength behaviour, and output volume.
- **Triple Espresso** (~27 g Luxe basket) — **VERIFY** whether it is an espresso dial mode and its preset volume.

---

## Milk Frothing & Jug

- **ES301 (Mini):** Manual steam wand only (`frothMode = MANUAL`, `frothPresets = emptySet()`, `frothChoices = {STEAMED, THIN, THICK}`). Hot milk recipes (Flat White, Cappuccino, Latte, Cortado, Mocha, Hot Cocoa, etc.) remain available using manual-wand steps; Cold Foam recipes are hidden. **VERIFY** whether a stainless steel milk jug ships in the `ES301` box.
- **ES351 / ES352 (Mini Plus):** Hands-free AutoFroth steam wand with tip temperature sensor (`frothMode = AUTO`, `frothPresets = {STEAMED, THIN, THICK}`). No magnetic whisk, no Cold Foam, no Extra-Thick.
- **Jug fill lines:** Currently uses standard `65–235 ml` (`MachineFacts.JUG_MIN_ML` / `JUG_MAX_ML`) — **VERIFY** exact engraved MIN / MAX volumes on the Mini Plus pitcher.

---

## Temperature, Strength & Hidden Menu

- **Strength:** Same 3 espresso levels (`•` 4:1, `••` 2.5:1 default, `•••` 2:1); filter adjusts ground dose (Mild / Default / Bold).
- **Brew Temperature (`LO / M / HI`):** Directly accessible via **long-press `TEMP/STRENGTH` for ~3 s** (except Over Ice) **VERIFY** on both `ES301` and `ES351`/`ES352`, in addition to hidden menu `_h06`.
- **Hidden Menu (`_h01`–`_h08`, VERIFY exact codes on Mini):** Hold `SIZE` for 3 s; `_h04` resets Barista Assist, `_h06` brew temp, `_h07` milk/froth temperature (`LO / M / HI`, AutoFroth models only).

---

## Community Notes & Disagreements (`r/NinjaLuxeCafe`)

| Topic | Marketing / generic summaries | Reddit (`r/NinjaLuxeCafe`) / owner findings | App handling |
| --- | --- | --- | --- |
| Grinder steps | Some listings confuse Mini with ES601's 25 steps | Confirmed **60 precision grind settings** (`1–60`) | `grindMax = 60`, `grindNudgeClicks = 2`, `@60` key namespace |
| Cold foam / whisk | Some third-party sites copy ES601's DualFroth text | **No magnetic whisk, no Cold Foam, no Cold Brew / Cold-Pressed** | Omitted in `MachineProfile`; `ES351` limited to 3 hot AutoFroth presets |
| Luxe basket | Often grouped with ES601's 40 g Quad basket | Smaller **~27 g** Luxe basket; no 40 g Quad; filter caps at 12 oz | `hasQuadBasket = false`, `filterSizes = [S, S+, M, M+]` |
| Lukewarm AutoFroth milk | Spec sheets do not mention temperature quirks | Owners recommend raising `_h07` to `HI` and wiping the wand tip sensor after every use | Community tip shown in Care (`care_h07_tip`) |
| Pump & grinder audio | No specs published | Pre-infusion timing & 60-step grinder acoustics unmeasured | `mainsHz` follows region; pump/grinder tuning marked **VERIFY** in backlog |
