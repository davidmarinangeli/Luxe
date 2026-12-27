# Vetrina design system: as built (audit 2026-12-12)

**Out of date for type, selection and progress since 2026-12-26: `docs/redesign.md`, "One of each", comes first.**

This is the system as it exists in the code, not as it was designed. Token sources:
`ui/theme/LuxeTheme.kt` (mirrors `design/luxe.css`). Components: `ui/components/Components.kt`,
`ui/components/Vetrina.kt`, `ui/components/Clip.kt`. Counts are from `ui/screens` + `ui/components`.
Screen map with real renders (dark + light, one row per screen, with notes on differences):
https://claude.ai/artifact/1GSvPXvghL3Kr9qrf24Cc7. Regenerate the renders with
`./gradlew testDebugUnitTest -Pshots --tests '*AllScreensShots*'` (`app/build/shots/all_*.png`).

## Design System Audit

### Summary
**Components reviewed:** 45 | **Issues found:** 9 | **Score:** 64/100

The shared pieces are sound: one Cta per screen, Ghost and LinkAction for the rest, text that
shrinks instead of truncating. What leaks is everything that has no token: type sizes, radii,
spacing and button heights are typed by hand on each screen, so screens drift apart.

### Tokens

| Category | Defined | Hard-coded values found |
|----------|---------|-------------------------|
| Colours | 34 per theme (`LuxeColors`: ink, soft, mute, acc, fill, onFill, glass*, line, edge, hover, face*, cap*, well, track, tick, inv, bg0–2, sour/bal/bit/ok, chip) | 53 `Color(0x…)` outside the theme: Vetrina.kt 17, Components.kt 16, BrewScreen 15 (machine LCD, clip overlay), CoachScreen 3, Setup/Timer/Clip 1 each |
| Typography | Scale in the rules only: display 40 / title 26 / head 20 / step 18 / body 16 / caption 14 / eyebrow 12. Fonts: DM Sans 400–700, Plus Jakarta Sans 600–800. **No type tokens in code.** | 176 uses on the scale, 110 off it in 19 sizes: 15 sp ×26, 22 ×19, 13 ×14, 19 ×12, 17 ×10, 24 ×8, 34 ×3, 21 ×3, 28 ×2, 23 ×2, 11 ×2, 64/48/46/36/30/25/128 ×1 |
| Radii | none | 13 values: 18 ×7, 3 ×5, 14 ×5, 22 ×4, 16 ×4, 17 ×3, 26 ×2, 2 ×2, 12 ×2, 24, 21, 20, 19 |
| Spacing | none | Mostly 6, 8, 10, 12, 14, 16; also 2, 3, 4, 5, 7, 11, 18, 20, 22, 24, 28, 30, 44, 46, 84 |
| Button heights | Cta 56, Ghost 52 | Cta 40 (Care) and 48 (BackNext); Ghost 44, 46 ×2, 48 ×2 |

Per screen, distinct type sizes: Coach 16, Recipe 12, Timer 11, Brew 11, Beans 10, Setup 10,
Puck 9, Care 7, Main 7, Log 6, Shelf 6.

### Component completeness

| Component | Variants | States | Rules | Score |
|-----------|----------|--------|-------|-------|
| Cta | Ring (Anello liquido), Turned (Acciaio tornito, via `LocalCtaStyle`) | enabled, disabled; still 8 s then turning | one per screen, bottom right; label centred; `trailing` ignored | 9/10 |
| BackNext | with / without Indietro | — | the Cta fills the row; no floating Avanti | 7/10: 48 dp in guides, 56 in Setup |
| Ghost | with / without icon | enabled, disabled + `DimReason` | 52 dp default | 6/10: four other heights in use |
| LinkAction | with / without arrow | — | quiet actions | 9/10 |
| Pill | text, icon | selected | chips and filters | 8/10 |
| CtaKnob | — | — | only the Community pager now | 6/10: last full-amber control; doesn't match the steel Cta |
| Txt / H | `minSize` | — | never truncate, shrink | 8/10: sizes passed as literals |
| Tag, TasteChip, NoteCard, NumberDisc, BangDisc, BigFigure, InfoRow, ProgressDots, Segmented, DayHeader, CardHead, TileName | — | — | Vetrina pieces | 8/10 |
| DrinkGlass, StagedGlass | per drink / per layer | pouring, dashed (to pour), glowing (open step) | — | 9/10 |
| ClipView / Clip | full / centre-crop | poster, playing, stopped | muted, looping | 8/10 |
| glass, steel, core, luxeBackground, fadeBottom | — | — | surfaces; no real-time blur | 8/10 |

### Inconsistencies visible on screen

1. **Care** has three button heights on one screen (44 "Prima configurazione", 46 row actions,
   40 "Cerca aggiornamenti"/"Installa ora") and, when an update is ready, a second Cta (40 dp, 15 sp).
2. **BackNext** is 48 dp in the brew guide and recipes, 56 in Setup.
3. Secondary actions inside cards are 46–48 dp ("Foto del puck", "L'ho pesata", "Guida e timer")
   against the 52 dp Ghost elsewhere.
4. **Coach** uses 16 type sizes (11–48 sp); 11 sp is under the 14 sp floor for sentences.
5. Off-scale body sizes (15, 13, 17, 19 sp) make neighbouring screens read differently.
6. The machine LCD (`MachineDisplay`) and video overlay colours are literals, not tokens.
7. `CtaKnob` on the Community row is the only full-amber control left.

### Priority actions

1. Add type tokens (`LuxeType.display … eyebrow`) and move the 110 off-scale sizes onto them:
   15→14 or 16, 22→20 or 26, 13→12 or 14, 19→18 or 20, 17→16 or 18. Keep the shelf clock
   (128) and the timer figure (64) as named display exceptions.
2. Fix button heights: Ghost 52 everywhere and BackNext 52 everywhere (the Cta in BackNext follows).
   Start with Care.
3. One Cta per screen in Care too: "Installa ora" becomes the bottom-right Cta while an update waits.
4. Radii down to four tokens (8 · 14 · 18 · 26) plus the pill.
5. Spacing on a 4 dp step (4 · 8 · 12 · 16 · 24 · 32).
6. `lcd` and `scrim` colour tokens for the machine display and the video overlay; restyle `CtaKnob`
   in steel to match the Cta.
