# Luxe companion app

A personal Android app that lives permanently docked next to a Ninja Luxe Café Premier
**ES601EU** (bought on Amazon EU). It helps the owner pick a drink, remember and tune
settings per bean, check the puck before and after brewing, and follow recipes.
Single user, no backend, not for the Play Store.

Status (2026-11-11): first vertical slice built, nothing committed. Git repo initialised.
Kotlin + Jetpack Compose, single activity, min/target SDK 29, Room (AGP 8.13.2,
Kotlin 2.2.0, Gradle 8.13, JDK 17, compileSdk 36). `./gradlew assembleDebug` passes.
Done: theme (both palettes, bundled fonts, glass/steel/pills/rail/notch inset), home drink
picker, brew guide with grind dial, manual shot timer that saves shots to Room, Beans
section (2026-11-11: current bean, freshness ring, per-bean _h06, grind per drink, bean
list, new bag / switch / edit / delete with the manual's switching steps), shelf mode
(2026-11-12: clock overlay after 10 min idle, screen off after 12 h, light-sensor brightness).
Running on the Mi A2 Lite (release build, both themes, full timed shot checked;
`docs/screenshots/device_*.png`). The phone ships at 480 dpi (760 dp wide), so
`MainActivity` scales Compose density to keep the 829 dp design width. Install the
release build (`./gradlew assembleRelease`, R8 on, signed with the debug key): cold start
~1.2 s vs ~3.9 s debug; timer holds 60 fps (gfxinfo "janky" % is inflated by Android 10's
bogus input-latency flag; check "Frame deadline missed" instead). Phone has no screen
lock since the 2026-11-12 wipe (was a PIN).
2026-11-12 (afternoon): shot log + grind drift chart ("Andamento"), dial-in coach, recipes
(official card with double/single variant, community recipes under their own pill),
filter/froth/hot-water guides, Care with hidden-menu reference, puck check with the QR upload
server. All checked on the phone in both themes except the drift chart with real data (needs ≥ 2
shots) and the Gemini verdict (no key yet). Not built: microphone pump detection, recipe-mode
shots for café au lait / cold brew (no filter timer).
2026-11-12 (evening, owner feedback): puck screen shows one photo at a time with a dark floating
pill ("Aggiungi il dopo" / "Vedi il prima"); recipe steps fill the column (open step sized to its
text, others share the rest, bigger type when ≤ 5 steps); coach shows the lever as tiles (strength
ratios / LO-M-HI / grind arrow / kept settings) with shorter copy and taller taste buttons. Gemini
key can be built in: `gemini.key=…` in `local.properties` → `BuildConfig.GEMINI_KEY` (a key typed on
the dock overrides it; the field hides when one is built in). Pump-sound data collection started
(see Pump probe below); detection itself not built.
grind drift chart, filter/froth/hot-water guides, Gemini.
**Nothing below is final unless listed under "Decided".** The owner said explicitly that
everything is still open.

## Code map

**The redesign (2026-12-25, `docs/redesign.md`) comes before anything below that describes a screen's look.** On the phone app:
- `ui/components/Look.kt`: `AppFrame`, `MenuPill` (only on `MENU_ROUTES` in `MainActivity`), `Leave { }` (a page calls it: the menu goes, one round button leads
  out; never draw another back link at the top of a page), `Tone.now` (colours of the room, dark or light), `Modifier.alloy` (the metal of `Cta` and `SteelButton`).
  Theme setting `theme` = auto | light | dark. The app turns with the phone (`LocalPortrait`); a device-owner dock stays in landscape.
- Pictures are painted, no 3D (owner, 2026-12-26): `BrewScene.kt` over `CoffeeScene.kt` for machine, cup and coffee (twin: `coffeescene.ts`), `PaintedStep.kt` for the
  thing to touch. Its shapes come from the web: change `web/src/screens/painted.tsx`, then `npm run companion` writes `assets/painted.json`.
- `StartScreen.kt` is the first screen (`DrinksScreen.kt` behind its kinds), `GuideScreen.kt` + `GuideSteps.kt` the one guide for drinks, recipes, own drinks and froth, with the
  shot and the yield card inside it. `BrewParts.kt`, `RecipeSteps.kt`, `WeighParts.kt` hold what is left of the old BrewScreen, RecipeScreen and
  TimerScreen: notes below about those three describe rules and data that still hold, not the layout. The log is Beans → Shots.
- One sign for listening and weighing (2026-12-27): `SensePill` + `ListenBars` in `Vetrina.kt`, four amber bars like the web's `.ear-bars`; `EarRow` for the
  microphone, `ScaleRow` for the scale (bars while it waits, a tick and the number once saved). Lying down it stands bottom right, upright above the buttons.
- Cups (2026-12-29, owner: "i love it"): eighteen, one per drink or one for all (`cup.<drinkId>`, `cup`; `data/CupChoice.kt`, web `cupchoice.ts`). A tap on the cup of the
  first screen is the only way in, no button (owner refused three drawn ones); a hop and one line say so on the 1st, 3rd and 5th opening until the list was seen
  (`nudge.cup`). Nothing shows itself off or turns by itself. `CupScreen.kt` = `screens/cup.tsx` (shelves, flight), `Cups.kt` = `cups.ts`, `Pots.kt` = `pots.ts` + `potshader.ts`.
  Glazes are pictures in `web/src/cupskins` (`npm run cupskins`), the APK takes them from there. The web draws the pots with WebGL, Android on the CPU
  (`CupFilm` paints a turning cup beside the main thread and drops its size when slow), so tests draw what phones draw. Opaque cups turn clear while they fill.
  Single is smaller and quad bigger than double, in every cup. Checks `CupChoiceTest`, `cupchoice.test.ts`; renders `-Pscreens=start_nudge,cup,cup_drip -Pcup=drip`,
  the flight frame by frame `-Pfilm --tests '*CupTravel*'`. Speed on the Mi A2 Lite not measured.
- Pictures of every screen: `./gradlew testDebugUnitTest -Pshots -Pscreens=start,g_<drink>_<step>,care,onb_1 -Plang=de --tests '*DockShots*' --tests
  '*PhoneShots*'` → `app/build/shots/{dock,phone}_<screen>.png` (dark; `-Plight` for light). Look at both, and at German and French: they are the longest.

- `app/src/main/java/com/luxe/companion/data/machine/MachineFacts.kt`: every machine
  value (drinks, doses, outputs, ratios, grind 1–25, _h06). `CommunityAdvice.kt` holds the
  community 25–30 s window, kept separate on purpose.
- `data/db/LuxeDatabase.kt`: Room tables `bean`, `shot`, `setting` (key/value: theme,
  strength per drink, and the per-coffee keys below).
- `data/BrewPrefs.kt`: grind and _h06 temperature belong to the coffee, not the brew:
  "my grind" and the machine's RECOMMENDED per bean and drink, temperature per bean
  (scope = active bean id, "none" before any bean; first-slice keys read as fallback).
  The first bean added inherits the "none" grind values; `bag.<id>` marks when the
  current bag went in (settling: 3 espresso shots, not set for the first bean).
- `ui/screens/BeansScreen.kt`: overview + editor (New / Bag / Edit / Switch). Roast date
  may be "non indicata" (`roastEpochDay = -1`, supermarket bags). The 2026-11-12 wipe
  emptied the app: Mokador (no roast date, LO, single espresso 15, machine 9) must be
  re-entered.
- Shelf mode (`MainActivity` + `ui/screens/ShelfScreen.kt` + `kiosk/DockLight.kt`):
  `dispatchTouchEvent` stamps every touch; after 10 min the shelf (clock, date, bean,
  last shot, usual drink) fades in over the open screen and the first touch only wakes it
  (whole gesture swallowed). A running shot timer counts as use. Layout drifts ±14×±9 dp
  once a minute (LCD retention). After 12 h `Kiosk.sleep`: `lockNow()` is refused (the
  admin was provisioned with no policies; `force-lock` added to `device_admin.xml` only
  applies after re-provisioning), so it clears keep-screen-on and the system's 60 s
  timeout turns the screen off; power button wakes straight into the app.
  Brightness from the LTR579 light sensor, t = log10(lux+1)/3: in use 0.40→1.0, shelf
  0.03→0.30 (backlight 0–255; at ~1 lux: 137 in use, 23 on the shelf).
  Dock (device owner) only since 2026-12-29 (a user could not turn the brightness down): any other phone keeps its own brightness
  in use, and its shelf dims without ever going above it (`DockLightTest`).
  The shelf shows the phone's battery on every phone (`kiosk/Battery.kt`, issue #63): the app hides the status bar. Android only.
  Test: `am start … --ei shelf_s 15 --ei sleep_s 60` (until restart), `--ez shelf true`.
  Double-tap-to-wake: `/proc/tp_wakeup_gesture` exists (0 by default);
  `tools/dock/dt2w.sh` sets it to 1 at boot (installed 2026-11-12 as `/data/adb/service.d/luxe-dt2w.sh`; physical double tap not tested remotely).
- Room is at v7 (migrations: v2 `shot.recipeId`, v3 `puck` table, v4 `shot.mainStartS`, v5 `puck.issue`, v6 `shot.doseG`, v7 `shot.grindMax` for 25- vs 60-step grinders). Keep adding migrations, never
  destructive fallback: the owner's log lives there.
- Ninja Luxe Café Mini (`ES301`) & Mini Plus (`ES351`, `ES352` = EU/UK with hot water) support (2026-12-19; sources and
  VERIFY list in `docs/luxe-mini-facts.md`, checked against Ninja's ES301UK / ES350UK guides and product pages):
  three `MachineModel` entries, `grindMax = 60` (`grindNudgeClicks = 2`, `@60` BrewPrefs keys, Room v7 `shot.grindMax`).
  Baskets: EU/UK ES301 double only, EU/UK Mini Plus single + double, US/CA Minis double + Luxe (`hasLuxeBasket`), no
  quad. Filter: EU/UK 175 / 235 ml in the double basket (tamped), US 6–12 oz (10–12 oz Luxe); sizes shown as volumes.
  No americano on any Mini; hot water only on ES352. Brew temperature = TEMP/STRENGTH button; hidden menu shifts
  (_h06 froth temp, _h07 hardness, _h08 froth volume on Mini Plus): `MachineProfile.codes()` rewrites full-size texts,
  Care shows the Mini rows and how to open the menu (ES301: hold DESCALE; Plus: MENU). ES301 manual-wand steps follow
  IB301 (PRE-HEAT, STEAM/BREW valve, 5–7 / 8–12 s). Minis hide the setup guide and the water filter card (full-size
  procedures). Renders: `-Pscreens=m301eu_care,m352eu_froth_go,m301us_filter,…` (prefix `m<model><eu|us>_`).
- Americano and hot water (2027-01-02, issue #80): only the EU/UK ES601 and every ES701 have them; the US/CA ES601 and every ES501 have
  neither (table with sources in `docs/es601eu-manual-facts.md`). Never name the HOT WATER button in a text another machine shows.
- ES701 Pro temperatures (2026-12-22, Reddit report, `docs/es701-pro-facts.md`): like the Minis, brew temperature is the
  TEMP/STRENGTH button (hold 3 s), _h06 is froth temperature, _h07 hardness, no _h08. Key on `profile.hasTempButton`, not
  `isMini`, for anything about these codes. ES501 still VERIFY. Renders `-Pscreens=m701eu_care,…`.
- Drinks page (2026-12-26, owner: "perfect"; `DrinksScreen.kt`, `Pantry.kt`, web `screens/menu.tsx`, `pantry.ts`): one page for every
  drink, the machine's own too. A search field (name or ingredient, from the start of a word) and one row of tabs: My kitchen, All, then
  the kinds (`MenuKind`; every drink sits in exactly one). A kind with few drinks gets big tiles (`BigTiles`), else three rows lying down,
  one list upright. A recipe missing something is dimmed, names it and still opens. No "can make" badge.
- My kitchen (2026-12-30, owner chose "C: My kitchen tab"; users did not find the old switch and its clipboard button, both gone with
  `menu.all`): the tab has what is at home on a metal shelf (`Board`) and the drinks it makes, most ingredients first (`makeable`), then
  what one more thing adds. Tapping the shelf opens `KitchenScreen` (web `Inventory`), all 32 ingredients on shelves: a tap ticks, the pencil of
  a ticked one adds a brand, never a long press. Ways in: the tab, the wide tile on the first screen (upright), and `MissingBar`, which after "I
  have it" says "Added to My kitchen · Open". A label must name what it filters ("only these... what?").
  The things are painted once: `web/src/screens/things.tsx`, written by `npm run companion` to `assets/things.json`, drawn by `Thing.kt`. A
  new ingredient needs a vessel there (`PantryTest` checks). Keys stay `inv.*`. Checks: `PantryTest`, `pantry.test.ts`, `npm run check:menu`,
  `check:inventory`; renders `menu,menu_all,menu_end,find_espresso,find_sweet,unlock,inventory`.
- Log + coach (`LogScreen.kt`, `CoachScreen.kt`, rules in `data/Coach.kt`): timer → "Valuta il
  gusto" → coach for that shot; any log row reopens it. Coach order from the manual: match
  recommended grind → strength → _h06, one step at a time (it looks at earlier shots of the same
  bean+drink with the same taste); directions only in the labelled community tip. Grind step (2026-11-12 night): uses the machine's RECOMMENDED as last entered
  (for the newest shot of that bean+drink) and checks direction vs taste (1 fine–25 coarse; sour wants finer,
  bitter coarser): agreeing → "Vai a N, più grosso/fine", conflicting → "Il gusto dice l'opposto". Balanced saves
  `good.<scope>.<drink>` and makes that grind "my grind". Notes: settling, beans > 20 days,
  yield > 20 % off preset, swinging yields.
- Recipe screen "Si riempie" (2026-12-11, owner chose R3/R4 on https://claude.ai/artifact/4MxyAcZqQECTydGU9PdhFR): left a
  372 dp panel with the glass big (`StagedGlass` in Vetrina: per-layer fill, dashed outlines for layers still to pour,
  amber glow on the layer the open step pours, a pour stream while it fills). It opens full ("Ecco il risultato · tra N s
  si svuota", 5 s ring) until 5 s pass, the panel is tapped or a step is done; then it empties and each step pours its
  layers (`pourSteps` in RecipeScreen maps layer → step per recipe; unknown recipes pour at the last step). Tags above the
  glass: the steps still to pour ("2 · caffè, ora", "5 · latte"). Right: the steps as a list (done ticked, open card with
  Indietro + amber action inside, upcoming numbered), scrolls with a bottom fade when it runs over; no dots. Froth guides
  keep the jug. `RecipeScreen(startStep)` for screenshots (`aulait_fill`, `brownsugar_fill`).
- Recipe mode of the brew guide (2026-12-12, owner: "I cannot go back to the cappuccino"): a recipe's "Guida e timer" sets
  `vm.recipeFor`; the guide then lists steps 2–6 only (the recipe's own first step fitted the basket), shows "← <recipe>" in the
  header (pops back), and the timer's main action after the shot is "Torna: <recipe>" (taste moves to a Ghost; the puck check is
  not offered there). Back on the recipe (`vm.recipeBack`) it opens on the step after the espresso, no showcase. Renders
  `brew_recipe`, `timer_recipe`.
- Coach applies its step (2026-12-12, owner: it suggested intensity • and the next guide still showed ••): for the newest shot of a
  coffee+drink, "Salva e imposta" writes the lever to the settings the guide reads (grind → `grind.mine.<scope>.<drink>`, intensity →
  `strength.<drink>`, temperature → `temp.<scope>`) and says so above the button; an older shot reopened from the log only saves the taste.
- Recipes (`RecipeScreen.kt`): official card (double default, "Singolo" scales milk ×0.5); the jug
  lines are fixed at MIN 65 / MAX 235 ml (`MachineFacts.JUG_*`, owner-measured 2026-11-19): below
  MIN froth the minimum and pour only what the recipe needs, above MAX (double latte 240) stop at MAX.
  The old `jug.min` setting is ignored (a stale `200` may still sit in the DB);
  community recipes in `CommunityAdvice.RECIPES` (pill "Community"). Each carries a `CommunityRecipe` (base drink, milk
  for the double, tile tag, source label, URL); `espressoBase`/`baseMilk` read it, the "Singolo" toggle shows only for
  an espresso-double base (the manual has no single cold-pressed). 19 recipes since 2026-12-11: the owner's first batch
  of 13 from the Antigravity catalogue (`community-recipes-catalog.md`, Reddit, unverified): cortado, marocchino, mocha,
  latte miele e cannella, caramel macchiato, affogato, caffè shakerato, freddo cappuccino, spanish latte, espresso tonic,
  dirty chai (cold), London fog (HOT WATER tea, no coffee), plus Ninja's own "Silk iced oatmeal cookie latte" (sharkninja.com
  REC16130, cold-pressed double; labelled "Sito Ninja · non dal manuale"). Rule kept for them: flavourings go in the cup,
  only milk/cream in the jug. Deferred (second batch): cookie butter (spread in the cup), white mocha, pistachio, dirty
  matcha, proffee, espresso martini, maple latte/cappuccino, cheesecake foam, and the three Luxe-filter drinks (Vietnamese,
  salted caramel over ice, pumpkin cream: filter sizes per style still VERIFY). Second batch added 2026-12-21 (17, total 36):
  cookie butter, white mocha, iced pistachio, dirty matcha, proffee, espresso martini, maple sea salt, cheesecake foam,
  Vietnamese iced (Cold Brew base), salted caramel over ice (Over Ice base), pumpkin cream and sweet cream cold brew
  (Cold Brew base), lavender oat, cinnamon dolce, iced mocha, café flat white, Irish cream. Spreads/pudding/pumpkin/caramel
  stay out of the jug (in the cup, or folded into the foam in a cup after frothing). A filter base hides the recipe where
  `MachineProfile.supports` lacks the style; `espressoBase` ignores filter bases. `RecipeScreen.pourMap` and the glass's
  layer count go to machine.json (`pours`, `glassLayers`): the web reads its pours from there and `recipes.test.ts` checks
  its glasses against them; `CommunityRecipesTest` checks pours fit the steps on the phone. Shared custom drinks: a saved
  drink's summary has "Condividi" (QR + link `…/Luxe/#drink=<b64url {"v":1,…stored JSON}>`, `MyDrinks.shareCode` /
  `mine.ts shareCode`, shared vector in `MyDrinkShareTest` / `mine.test.ts`); the web opens the link on a preview
  (`ImportDrink`) with "Aggiungi alle mie bevande"; the phone app cannot open links (no deep link). Glasses in `recipeGlass` (`Layer.label`
  names a layer its colour does not: miele, tonica, chai…), layer → step in `pourSteps`. Home shows Community as a
  sideways row over the whole width (`CommunityRow`, owner chose C1 on the 4MxyAc… canvas): columns of two tiles,
  3.4 columns in view, both edges fade while there is more, a steel knob pages on, progress bar + "N ricette · scorri".
  Renders: `-Pscreens=home_community,rc_cr_cortado,…` (every new recipe at its third step). The same screen runs the
  filter / froth / hot-water guides (manual steps; filter has a "Dose misurata" stepper,
  `filter.dose.<drink>`). "Guida e timer" sets `vm.recipeFor` so the shot logs `recipeId`.
- Care (`CareScreen.kt`): keys `care.filter|clean|descale` (epoch day), `care.hd`, `care.h0N`;
  rows of the hidden menu tap to record what is set on the machine; _h06 follows the bean.
- Puck (`puck/PuckServer.kt`, `puck/PuckCheck.kt`, `PuckScreen.kt`): timer → "Controlla il
  puck". Server on port 8765 only while the screen is open; QR = `http://<wlan ip>:8765/p/<token>`,
  one-time token per stage, 15 min TTL, JPEG only ≤ 8 MB, page shrinks to 1600 px in the
  browser. Photos in `filesDir/pucks`, rows in `puck` (before-photo attached to the shot when the
  timer saves it). On-device checks = photo quality only (exposure, sharpness); Gemini
  (models tried in order with time limits: `gemini-3.1-flash-lite` 25 s, `gemini-3.5-flash` 45 s,
  `gemini-flash-latest` 45 s, two rounds, thinkingLevel low; measured on a real puck photo: lite ~2 s, 3.5 Flash
  12–200 s under load; `gemini-2.5-flash` is closed to new keys). Works end to end (2026-11-12, verdict in a few s) gives the puck verdict. Key built in from `local.properties`
  (present since 2026-11-12) or typed on the dock. A failed call adds a "Verdetto Gemini non disponibile:
  <reason>" line. After photos send the shot's time, first drip, yield and taste as context. Tested from
  the Mac with curl (upload, 410 on reuse). One test puck row from 2026-11-12 remains in the DB.
- Microphone timer (2026-11-12 night, `audio/PumpDetector.kt`): the pump hums at 50 Hz, ~40 dB over the
  room and clear of a podcast. Goertzel at 50 Hz vs 35/65 Hz and vs the room's 50 Hz floor, 100 ms hops,
  3 frames to switch. Tuned and unit-tested on the two recorded shots (`PumpDetectorTest`, reads
  `tools/dock/audio/`, skips if absent): edges within 0.1–0.3 s. Each shot: ~1.3 s pump pulse, ~9 s pause
  (pre-infusion), main run. The timer starts on the first pulse, a run ≥ 5 s that stops ends the shot,
  `shot.mainStartS` (Room v4) stores when the main run began; the coach and the 25–30 s window use the
  main run (hand-timed shots: total − 10 s, marked estimated). "Avvia a mano"/Stop remain. Americano (2026-12-18, owner: the timer stopped right after the water): the same pump pours the hot
  water first, so on an americano a long run before any pulse is the water (`pumpRun` → WATER, once); the next pump
  start restarts the clock ("Americano: prima l'acqua…") and the espresso after it ends the shot. Web mirrors it (`pump.ts`). Not yet tried
  live on the machine.
  Cold-pressed (2026-12-28, issue #46: the first burst, 5.3 s, ended the shot): pumped in bursts, so no run ends it by its length;
  silence does, and the time saved is where the last burst stopped. Measured on the reporter's recording (0.2.10, ES601, 60 Hz): 5.4 s on, 14.6 off,
  4.0 on, then at least 39.4 s off, of a brew of ~142 s, so silence counts only from 3 min on (`coldQuietMs`). Not known: whether the pump runs
  again after 66 s; if not, only a tap on Stop gives the machine's time. Don't lower the pump's thresholds: that kitchen's hum reaches 17.3 of 18 dB.
  Checks `ColdPressedShotTest`, `npm run check:ear`.
- Web mic on an iPhone (2026-12-30, a German user's shot was not heard): Safari forgets the permission after about a minute without
  listening and answers "prompt", so `audio.mic` = "yes" (this browser only, not in backups) remembers the visitor's own yes and the
  steps then listen without a tap. A shot started by hand offers the mic until the main run. Mic lost (call, other app) = button back,
  fresh start when it returns.
- Pump without its bass (2026-12-30, same report): iOS cuts bass outside its measurement mode, and with everything under 200 Hz gone the
  50 Hz ear heard none of the dock's recorded shots. `PumpDetector.kt` and `pump.ts` now also count the pump's overtones, 4 to 12 times
  the mains (two odd and two even ones: a voice has only a few): they start a run the hum does not show and hold one it shows badly.
  Replayed on those recordings with the bass cut: all shots, edges within 0.6 s of the uncut ones. Whether a real iPhone cuts that much is not measured.
  `npm run replay:pump -- <folder>` in web/ prints the runs with and without the bass; run it on any change.
  Check `npm run check:ear` (the `iphone:` lines).
- The soak is never extraction (2027-01-01, same user: "8 to 10 s too many"): one noise before the real pulse made that pulse the main run.
  `runStart()` (`LuxeViewModel.kt`, `pump.ts`): the main run is the last one after a soak of 3 s or more; after 30 s of silence a shot the ear
  began starts again. Recorded soaks: 8 to 22 s. Checks `PumpRunTest`, `ColdPressedShotTest`, `pump.test.ts`, `npm run check:ear`.
- Grinder ear (2026-12-09, untuned, backlog item "auto-advance Macina → Pressa"): `audio/GrindDetector.kt`.
  The grinder is loud steady broadband noise, unlike the 50 Hz pump and unlike speech. Every 100 ms: level of the
  sample-to-sample difference (treble; cuts 50 Hz ~34 dB) vs the room's floor (quieter fifth of the last 10 s).
  On: +15 dB with the last 6 frames within 6 dB (steady); off: under floor +7 dB for 5 frames; a run ≥ 2 s counts.
  Thresholds are guesses (synthetic tests only, `GrindDetectorTest`). Brew guide step 2 (Macina) opens the mic via
  `PumpProbe(prefix = "grind")` (now generic over a `MicDetector`): a row on the open card shows "In ascolto della
  macina" / "Macino… N s" and a level meter; a full grind heard ending moves to step 3 with a haptic. Tapping on
  still works and marks "next". Second way in since 2026-12-28 (issue #24, ES701): the 2 kHz tone gate lies inside a real grind's own
  1.6–2.9 kHz, so two level seconds at ≥ 1.4 kHz count too (`LONG_*`, back-dated); Kotlin, `grind.ts` and `grind_replay.py` go together.
  Checked on David's grinds with treble taken away, not yet on an ES701. Third (2026-12-30): a grinder already running when the step opens
  is its own floor, so a level noise there from the start counts once it drops by 15 dB (`OPEN_*`), start and end reported together; no "Grinding…" meanwhile.
  A tap or a hood switched off just then would count too. Recordings `grind_<ms>.wav` + `.json` (grind_on/off + next) kept when the grinder
  was heard or Next tapped; `tools/dock/pull-audio.sh` pulls them. Tune against them next.
- The shot beats the machine's number (2026-12-27, owner): when RECOMMENDED points against the taste, a time (flow) or a wet puck that
  backs the taste wins: one click the taste's way, or the next lever if that click was tried; `CoachAdvice.machineAside` keeps the
  machine's number for a small note. With only the taste against it, `CONFLICT` (follow the machine) stays. `CoachTrustTest`, web parity.
- Coach v2 (`data/Coach.kt`): reads main-run time (vs 25–30 s), yield and taste. Yield is weighed in
  grams (stored in `shot.yieldMl`, 1 g ≈ 1 ml) and judged ±15 % against "the usual": median of the last
  8 weighed shots of the same drink + strength, any coffee, once there are 3 (`Coach.usualYield`). Before
  that only a yield > 15 % under the preset is flagged (the owner's singles pour 27 g+ for 22.5 ml, so
  over the preset means nothing). The timer's yield card starts at the usual and "L'ho pesata" counts as
  weighed. Then then one step: match RECOMMENDED → (time agrees with taste: one grind click,
  community, unless that grind was already tried with the opposite taste) → strength toward the taste
  (skipped for sour + over-yield) → temperature → grind click. Notes (max 2): channeling when taste and
  time disagree, over/under-yield, stale beans, settling. Right panel scrolls.
  Puck in the evaluation (owner, 2026-12-09: "important"): Gemini also classes each puck photo in `puck.issue`
  (ok / channeling / uneven / wet / unclear; older rows have none). The coach reads the shot's after-brew puck:
  shown as a chip with the photo in the summary ("Puck: channeling", amber when off; "Puck non fotografato"
  otherwise) and in the reading sentence; channeling or uneven + a non-balanced taste → step PUCK_PREP first
  ("Prima sistema il puck": level, tamp until the tamper meets the funnel, clean rim; settings unchanged),
  since time and taste then say nothing about the grind; balanced + channeling/uneven → note; wet → note except
  the luxe basket (manual: water on a quad puck is normal); a good puck silences the "spesso è channeling" note.
  Wet puck = "too fine" evidence (2026-12-09, owner: Gemini said "too wet, too fine"): bitter + wet → one click
  coarser even with the time in the window (`Reason.PUCK_AND_TASTE`); sour + wet → never a finer click, note
  `PUCK_WET_SOUR` (underfilled basket / tamp); not on the luxe basket. Gemini's first "!" line shows under the
  chips; a photo with no `issue` gets "Rianalizza" (`vm.reanalyse`, context rebuilt from the saved shot).
  `PuckEntity.file(filesDir)` falls back to the file name under this app's `pucks/` (copied databases).
  Puck rules are community, labelled so. The advice updates live when the verdict arrives (`CoachPuckTest`,
  `CoachScreenShots` → `app/build/shots/coach_puck_*.png`).
- Coach is two steps (2026-12-09, owner chose proposal A "Tre manopole" from
  https://claude.ai/artifact/QzmsTbrJcd6LARQTXDk23p, with better taste choices): step 1 "Com'era?" alone, breathing
  amber glow, three glass cards (steel knob with a taste wave: sour jagged, balanced round, bitter a heavy dip; word;
  how it feels) over a citrus→roast strip. Tap → the card lifts, the others dim, 0.8 s later the evaluation slides in:
  left "Lo shot in breve" (tiles: main run on the 25–30 s bar, yield vs usual/preset, grind vs recommended,
  intensity · temp) + puck tile (photo, class, Gemini's first warning, Rianalizza) + delete; right the one next
  step and "Salva nel registro". "Cambia" goes back. A shot already rated opens on step 2.
  Screenshots `docs/screenshots/coach_ask_dark.png`, `coach_result_dark.png`.
- Brew guide layout F (2026-12-11, owner chose it on https://claude.ai/artifact/4MxyAcZqQECTydGU9PdhFR: "A, with the
  indicator glowing and sizes of B"): header = drink name + tags (basket, dose → output, intensity and temp tags that
  cycle on a tap); left a vertical step column (`StepColumn`, 6 dp bars, done half amber, open one amber with a breathing
  glow, short names, no numbers, tap to jump); the open card holds "← Indietro" and the amber Avanti / "Sono pronto"
  (`StepActions`) inside, bottom right. The settings column and the horizontal dots are gone. The step text takes the card's free height, so ear/extra/actions sit at the bottom on every step (owner 2026-12-11: they moved with the text). Owner chose on https://claude.ai/artifact/7xB5BBAqsMS6kUMbn3GNvP (2026-12-11): grind step G3 (no clip in the card,
  no auto-play: `MachineDisplay` shows "current · la tua" lit and "recommended" dimmed like the machine's display; "?" opens
  the clip over the whole screen at its own ratio, a tap closes it) and main action B "Anello liquido" (`Cta`: dark core,
  2 dp liquid-metal rim, sweep gradient turning every 5 s with a warm flash, drawn silver halo; no amber fill, no knob,
  label centred; `trailing` is ignored). C "Acciaio tornito" is kept aside as `CtaStyle.Turned` (owner likes it):
  `LocalCtaStyle` switches every Cta. The metal stays still for 8 s on screen, then turns (`CTA_STILL_MS`, owner 2026-12-12). Step guides (brew, recipes, setup) share `BackNext`: grey "← Indietro" link + the Cta filling the rest of the row; without a way back the Cta takes the whole row. Dial 176 dp on step 2.
- Brew guide steps (2026-12-10): 1 basket, 2 grind, 3 tamp, 4 lock, 5 "Display su espresso|americano|cold-pressed"
  (centre dial on the ESPRESSO menu; the machine keeps the last drink, owner brewed with a leftover americano), 6 brew.
  Opens on step 1 (it opened on 2 since the first slice). Video help (owner chose proposal C on
  https://claude.ai/artifact/YGE94sWDx3t3PpithDFuGz, 2026-12-10): the grind dial shows only on step 2; on every other step
  it slides away and the step card widens (text keeps the 290 dp column, the step's clip fills the rest of the card and
  fades in under the text, `CompositingStrategy.Offscreen` + DstIn gradient). Since 2026-12-12 the clip plays at once (no 5 s ring; owner); earlier it waited as a dim still with an
  amber ring that filled in 5 s; "?"/the ring plays it
  at once; a tap on the clip stops it and it stays stopped on that step. On step 2 the ring sits in the card's corner
  and the whole card turns into the clip (title + grinder ear over it, dark palette and a text shadow; after 1.8 s the
  words shrink 21→16 sp and the scrim lowers so the clip shows, owner 2026-12-10). Clips `res/raw/brew_01..06.mp4` (600×480,
  ~830 KB) + `drawable-nodpi/brew_poster_0N.jpg` from `tools/setup-video/brew_clips.py` (DIwZvdYx9jo: basket 143–151 s,
  grind 153.5–160.5, tamp 180–188, lock 199–204, display/centre dial 212–217, pour 218–222). `ui/components/Clip.kt`:
  `ClipView` (shared with the setup guide) and `Clip` (centre-crop, poster beneath, dim still). Renders:
  `-Pscreens=brew,brew_grind,brew_grind_video,brew_tamp_video,brew_select`. Not yet seen on the phone (the fade mask
  over a TextureView in particular).
- Brew guide: step 3 (tamp) has "Foto del puck · facoltativa" (before photo); step 6 (Eroga) holds the only
  forward action, "Sono pronto" → timer (no CTA in the right column). Step 6 listens for the pump (2026-12-11, owner): entering it arms the timer
  (`startTimerFor`) and opens the mic (`vm.startProbe("brew")`, holders counted so the timer route takes it over without a
  gap); the first pulse starts the shot and the guide jumps to the running timer. "In ascolto della pompa" row on the card. Timer while waiting: the ring face says
  "Premi sulla macchina / START / BREW" (second labels hidden), "In ascolto" below, "Avvia a mano" as
  fallback. Puck and taste buttons stay dim until the shot ends, then light up in turn (taste becomes the
  amber CTA with a breathing halo).
- Puck link "Impossibile raggiungere l'indirizzo" (2026-11-12): the Pixel sent nothing to the dock (iptables
  counters on the dock stayed at 0) while the dock pinged it fine; fixed on the owner's side by putting the Pixel on
  Wi-Fi only (airplane mode + Wi-Fi: mobile data / VPN routing was the cause). The dock answers a test page at
  `http://<dock>:8765/` while the puck screen is open.
- Pump probe (`audio/PumpProbe.kt`): while the timer screen is open, records the mic (16 kHz mono,
  UNPROCESSED source, 5 min cap) to `filesDir/audio/shot_<ms>.wav` plus a `.json` with the
  start/drip/stop taps as sample positions; files without a Start tap are deleted. RECORD_AUDIO
  granted with `adb shell pm grant` (2026-11-12). Pull with `tools/dock/pull-audio.sh`
  (→ `tools/dock/audio/`, git-ignored). Off with setting `probe.audio=off`. Purpose: tune a
  pump detector against real shots, quiet and noisy kitchen.
- Motion probe (2026-12-15, `audio/MotionLog.kt`, owner: "the accelerometer is pretty neat"): with "Save WAV and sensor
  debug clips" on, every kept shot/grind/froth recording also gets `<name>.motion.csv` (`t_s,s,x,y,z`: `a` accelerometer,
  `g` gyro, `m` compass, `p` proximity, `b` battery °C once a second; all sensors at FASTEST, same zero as the WAV, 5 min
  cap) and a `motion` block in its JSON (sensor names, minDelay, delivered Hz, clock skew, battery start/end). Plot with
  `tools/dock/plot_motion.py <dir|recording>` (mic 50 Hz vs accel vibration vs gyro/compass, dB contrast pump vs idle).
  Purpose: see whether the pump and grinder shake the phone clearly enough for a vibration detector. Ideas ranked in
  https://claude.ai/artifact/Gi9wskhuQyzJJgHwyuGHJ3 (hand wave dropped by owner; BLE scale: owner buying one, Bookoo
  Themis suggested for its open protocol). First run 2026-12-15 (twin build, 1 quiet + 1 noisy shot): BMI120 accel
  202 Hz (gyro same, AK09918 compass 50 Hz); pump vs idle +34–35 dB on the accelerometer, as much as the mic's 50 Hz;
  gyro +20, compass +3 (dropped); the grinder did not show (one grind only, unconfirmed). Proximity's first event is
  stale (on-change replay), so `clockSkewMs` now comes from the accelerometer. `audio/VibrationDetector.kt`: std dev
  of |a| per 100 ms frame in dB(mg) vs the floor (quieter tenth of 10 s), 3 frames over +15 dB AND tonal (last 200 ms:
  mains line ≥ 10 dB over ±15 Hz; the pump's vibration is one narrow 50 Hz line, +62 dB over the median bin, while
  handling jolts of 0.3–1 s, which fooled the level alone, are broadband). Level-only replay: edges within 0.04–0.18 s of
  the mic on both shots. Runs live inside
  MotionLog and marks `vibe_on`/`vibe_off` in the recording's JSON. Not wired to the timer yet; replay real files with
  `tools/dock/vibe_edges.py` (same maths, prints edges vs the mic's) and tune before it drives anything.
- Google Play edition (2027-01-01, `docs/play-store.md`): `-Pplay` → `Edition.PLAY`, id `dev.marinangeli.luxe`, installs beside the GitHub app. No own updates, no
  device admin, no Gemini or puck check, none of Ninja's photos: a feature that touches one of these asks `Edition.PLAY`, and its texts must not name what is missing.
  `tools/play/check.py` refuses a bundle with any of it (job `play` in android.yml). Page: `tools/play/frames.mjs` (pictures), `texts.py` (words, out of the App Store's).
  The upload key is never in the repo.
- Self-update (2026-12-09, `update/Updater.kt`, `UpdateReceiver.kt`, `.github/workflows/release.yml`,
  setup in `docs/updates.md`): "Run workflow" builds the release APK in GitHub Actions (signed with the Mac's
  debug keystore from secret `DEBUG_KEYSTORE`) and publishes release `build-<N>` with `luxe-<N>.apk`; versionCode
  = commit count (`git rev-list --count HEAD`, versionName `0.2.<N − 114>`, see `versionLine` in app/build.gradle.kts; notes for a version in `docs/releases/<name>.md`). The phone reads `releases/latest` with a
  fine-grained read token (`github.token` in `local.properties` → `BuildConfig.UPDATE_TOKEN`, secret `UPDATE_TOKEN`
  in CI) every 4 h from the idle loop and in Impostazioni → "Cerca aggiornamenti", downloads to `cacheDir/update`,
  installs with PackageInstaller (silent as device owner) only while the shelf shows and no shot runs, or on
  "Installa ora". Keys `update.checked|pending|done|failed|tokenExp`. Since 2026-12-19 (issue #20, Play Protect "harmful app"): no `REQUEST_INSTALL_PACKAGES`; only the device-owner dock
  downloads and installs (Android waives the permission for a device owner); any other phone gets "Download", which opens the
  APK in the browser. release.yml fails if an install permission comes back. A failed version is not auto-retried.
  First release build-25 (2026-12-11, workflow green): on 0.1.21 and 0.1.25, Care crashed as soon as the download was
  ready (the 40 dp "Installa ora" Cta got a negative end padding); fixed in the next build (`UpdateRowTest`). An auto check
  that lands while Care is closed still installs on the shelf, so 25 can reach 26 by itself. Build-31 was refused as
  "firma diversa": CI builds 25 and 31 had different certificates (2ef20567… vs c79f4990…). The workflow now
  signs with `-Pluxe.keystore=<decoded secret>` (`signingConfigs.dock` in app/build.gradle.kts), checks the
  keystore against `signing-sha256.txt` (the phone app's cert, to be added by the owner) and the APK against the
  keystore before publishing.
- First-time setup guide (`SetupScreen.kt`, route `setup`, 2026-12-07): 13 steps in the manual's
  "Getting started" order (printed pp. 68–75: place, unbox + accessory checklist, hand-wash, hardness
  strip, hd on the machine, water filter soak/rinse, date +2 months, reservoir, hopper, lock the
  portafilter, CLASSIC M+ flush, ready). Each step plays a short looping clip of real footage cut from
  Ninja's official "Getting started" video (YouTube DIwZvdYx9jo, owner downloaded it 2026-12-09; sources on
  branch `video-source`, `media/source/`). History of the art: flat line art → on-device Canvas "3D" ("PS2
  graphics") → three.js studio renders (direction A, 2026-12-08: "still looks like a 2008 videogame", removed,
  `tools/setup-art` is in git history) → real footage (direction C, 2026-12-09). Clips: `res/raw/setup_NN.mp4`
  (660×792 H.264, no audio, 1.4–10 s, ~2.7 MB in all) + `drawable-nodpi/setup_poster_NN.jpg`, made by
  `tools/setup-video/clips.py` (README there: time ranges and crops per step, 0.5 s dissolve loop). Played
  by `ClipView` (MediaPlayer on a TextureView, muted, looping, fades in on the first frame; poster beneath;
  under Robolectric only the poster). Ninja's video has no shot for placing the machine (step 2 shows a
  front close-up) nor for the water filter soak/date (steps 7–8 reuse the reservoir shot): own clips could
  replace them. The hd step shows the machine's own hd 05→03 (no overlay). The hardness picker writes `care.hd`; leaving the date step forward writes
  `care.filter` = today; finishing writes `setup.done`. Countdown timers (strip 10 s / 1 min,
  filter 5 min / 60 s) sit under the clip (the clip is lifted). Entry: "Prima configurazione" on Care (Home's "?" went
  with the Vetrina redesign), or Home's hero card offers it ("Inizia") while there are no shots and no `setup.done`. The intro step's QR (`QrCode` in
  Components, shared with the puck screen) opens the full Ninja video on YouTube (DIwZvdYx9jo; it was the owner's
  Vimeo link https://vimeo.com/1090531954 until 2026-12-09, a 37 s Spanish promo, not a tutorial): the dock has no browser in kiosk mode, so the Pixel opens it.
  Owner chose setup over a daily-use tour (2026-12-07). Clips not yet seen on the Mi A2 Lite.
- Gemini reads the shot (2026-12-12, owner approved G1–G4 + catalog on https://claude.ai/artifact/1iY2SK8zKJe6BPbGdMeuc7):
  `gemini/ShotReader.kt` (+ `ShotPrompt.kt`, UI in `ui/screens/GeminiParts.kt`). The rule coach answers first and stays; once the
  evaluation shows, `vm.readShot` looks the coffee up once with Google Search (`bean.info.<id>`: species, roast, origin, sources) and
  streams the reading (SSE, responseSchema, pieces drawn as each closes: agrees, reading, causes ≤ 3, change ≤ 1, compare, tip, puck).
  Gemini gets machine, drink, settings, times, yield/usual, taste, puck, coffee facts, last 3 shots and the coach's step; it agrees or
  offers ONE change, checked against the machine (grind 1–25, intensity 1–3, temp LO/M/HI; same as the coach's = agreement; anything
  else = failure). Disagreement shows "Coach" vs "Gemini" cards; "Salva e imposta" applies the selected one (`gem.<shotId>.pick`).
  Done readings kept in `gem.<shotId>` (with the taste/step signature). No key / timeout / bad answer: the coach as before plus
  "Gemini non disponibile: …" and "Riprova". Badge beside the panel label. Renders `coach_gem_{stream,agree,differ,fail}`
  (`vm.gemPreview`). Models as for the puck (lite 25 s, then 45 s). Not yet seen against the real API.
- Froth / recipe clips (V1, 2026-12-12): `RStep.video` (`RecipeClip`): froth guide MILK TYPE `froth_01`, START FROTH and every
  recipe froth step `froth_02`, a recipe's espresso step `brew_06`; the left panel plays it (tap stops), words forced light, the
  glass shrinks to a 104×118 corner inset; the jug drawing stays on the fill step. `tools/setup-video/froth_clips.py` (DIwZvdYx9jo
  280–282.6 s and 291–295.3 s; the video cuts to the presenter in between). Hot water and filter have no footage.
- Custom drinks ("Mine" category, `data/machine/MyDrinks.kt`, `ui/screens/MyDrinkScreen.kt`, 2026-12-15): one JSON row per
  drink in `setting` (`mydrink.<id>`), no schema change. Parts: coffee base, milk ml + froth (null = cold) + `plant`, ice,
  `cup`/`top` lists of `Extra` (preset `ExtraKind` with teaspoons, or OTHER with the owner's words; first-slice "cup"/"finish"
  text loads as OTHER). Editor layer by layer (owner chose row A of https://claude.ai/artifact/DKrjynYuowDqZncpA1HoDm): a new
  drink walks Coffee → Milk → In the glass → On top → Name, a saved one opens on a summary of rows; rail hidden while editing.
  Steps and glass are generated (`MyDrinks.steps/layers/pours`). Renders `mine_new,mine_edit,mine_milk,mine_glass,mine_top,mine_name`.
  2026-12-15 test feedback: cold milk (froth null) means no steam; the glass draws the toppings (`GlassSpec.toppings`: cream dome,
  drizzle, cocoa/cinnamon dust, shavings, pistachios) once every layer is in; extras tiles share the full height; Italian amounts
  read "2 cc di …". Empty "Mine" is one centred card with the Cta (`mine_empty`).
- Guest / Airbnb mode (2026-12-21, `data/Guest.kt`, `ui/screens/GuestScreen.kt`, web `guest.ts` + `screens/guest.tsx`):
  keys `guest.on|pin|drinks|note` (PIN 4 digits, default 0000; drinks CSV, defaults filtered by `MachineProfile.supports`).
  Settings → "Ospiti" tab (web: card in Settings) sets them and shows a QR menu: `https://davidmarinangeli.github.io/Luxe/#guest=<b64url JSON>`
  (v, model, region, lang, bean, grind per allowed drink, strength, temp, drinks, note); Android shares the link, web copies
  it or prints a card (`window.print`). Guest view: no rail, only the chosen drinks + bean (read-only) + note; grind/strength/
  temp/good/recipe.single writes are refused while on; shot/recipe end → guest home, no coach/puck; 2 min idle → guest home;
  the host leaves with the PIN pad. A `#guest=` visit on the web runs in an in-memory sandbox (`store.setSandbox`) and never
  writes the visitor's localStorage ("Esci dal menu ospiti" drops the hash). Codec vector shared by `GuestTest` / `guest.test.ts`;
  web QR encoder `qr.ts` (checked against ZXing, v1–40). Owner's first run on the phone (2026-12-21): the notch cut the guest
  home and the steps, and guides had no way back. Now guides get `GuestRail` (back + the host's menu, as wide as `NavRail`), the
  guest home starts past the cutout, and the PIN pad replaces the menu instead of floating over it. Renders
  `guest_home,guest_pin,guest_brew,guest_recipe` (web shots `guest_home,guest_pin`).
- Bean bag (2026-12-21, `data/BeanMeta.kt`, `gemini/BagScanner.kt`, `ui/screens/BeanBag.kt`, web `bagscan.ts`): setting
  `bean.meta.<id>` = JSON {roaster, roastLevel light|medium|dark, origin, notes, photo} (no schema change). Photo: phone
  `filesDir/beans/bag_<id>.jpg` (480 px thumb), web a data URL (≤ 400 px); either side reads the other's form. Bean editor
  (New / Edit) scrolls: name, roast date, roast level (sets _h06: light HI, medium M, dark LO, "Impostata dalla tostatura"),
  temperature (Edit too now), roaster, origin, notes; header has the bag (photo or a drawn bag in the roast's colour) and
  "Scansiona il sacchetto". It opens `BagPhotoPanel` (2026-12-22, owner: the dock had no way to use another phone), laid out
  like the puck check: always a QR to the companion page, stage `bag` on the puck server (port 8765, one-time token), plus
  "Use this phone's camera" (`TakePuckPhoto`) where there is one. The QR must never depend on `canUseCamera`: a dock that is
  not in lock task has a camera app too. Renders `beans_photo`, `beans_photo_dock`. Offline-first: no Gemini key = photo
  only + "with a key Luxe reads the label"; with a key the puck's model cascade reads the label (responseSchema, prompt in
  the app language), `BagScan.parse` / `parseScan` checks it (roast date only if printed as such, not future, ≤ 2 years)
  and fills the editor. Hero + list show photo/badge, roast pill, roaster · origin, notes. Tests `BeanMetaTest`,
  `bagscan.test.ts`; renders `beans_scan`, `beans_nokey`. Not yet tried against the real API or on the phone.
- Bag barcode (2026-12-22, `data/BagCode.kt`, web `bagcode.ts`: same rules, shared vectors `app/src/test/resources/openfoodfacts.json`):
  one photo for both, label or barcode. The dock (or the page) finds the EAN in the photo itself (ZXing, eight angles), so the
  QR companion page did not change. Order: a coffee of the owner's with that `ean` (in `bean.meta.<id>`) → "New bag" of it,
  no request; else Open Food Facts (no key, only the code is sent) beside Gemini's label reading; the label wins, the database
  fills gaps and gives the front picture. Why not barcode only: its export of 2026-12-22 has 1,911 bean products, 84 % with
  name and brand, 8 % origin, 8 % roast words, 29 % arabica/robusta, no Mokador. Roast is read only from explicit words
  ("dark roast"), never from "espresso". Checks: `BagCodeTest`, `bagcode.test.ts`, `npm run check:bag`; renders `beans_code`,
  `beans_code_unknown`, `beans_known`.
- Linked phones, stage one (2026-12-23, owner's choices: everything in common in stages, several phones, no accounts, encrypted
  relay; `docs/linked-phones.md`): `relay/` (Cloudflare Worker), dock `data/link/` (`LinkSync`, `LinkMerge`, `LinkCrypto`, `Linked`),
  web `linked.ts` / `linkmerge.ts` / `linkcrypto.ts`, shared cases `web/src/linkvectors.json`: change both sides together. Shares
  `mydrink.*` and `inv.*` only; next beans + settings, then the shot log (they use local ids: they need global ones first).
  Settings → Phones (`PhonesTab.kt`) offers a QR and a typed code; keys `link.state` (holds the secret: never export it),
  `link.items`, `link.fresh` (the amber dot), `link.sign` (signature: `by` in a shared drink, the first author stays).
  Relay live since 2026-12-23 (`Linked.RELAY_URL`; published by relay.yml from main); blank = linking hidden. Checks: `npm run check:link` in web/ (relay + dock Kotlin + browsers), `npm test`
  in relay/. Renders `link_none,link_phones,link_share_first,link_share,link_home,link_menu`; web `link_*` need a build with
  `VITE_RELAY=https://…`. Not yet on real devices. Only the web app can be a linked phone, the Android app is always the dock.
- Backup (2027-01-01, `data/Backup.kt`, `BackupScreen.kt`, web `store.ts`): one JSON file, the web's own format, so each app opens the other's (shared
  `web/src/backupvector.json`: change both sides together). Out of it: `gemini.key`, `link.*`, updates, the scale's address, puck photos, recordings. A restore
  replaces shots and coffees in one transaction (`LuxeDao.restore`), only after both counts were shown. The kiosk dock has no file picker: QR to the companion
  page (`/b/`, `/d/` on the puck server). Android's own backup takes only `files/copy/luxe.json` (`keepCopy`, written in onStop; an empty install reads it): never
  widen `backup_rules.xml`, the database holds the keys. New settings that belong to one install go into `Backup.OWN`, those of one coffee or shot into `SCOPED`.
- Android tests run on every pull request (`android.yml`) and before a release (2027-01-01).
- First opening, tips, "What Luxe can do" (2027-01-01, owner: find the sweet spot between explaining everything and explaining nothing). Decisions in
  `docs/onboarding.md`. Setup asks only what nobody can guess: Machine, Place, Microphone; a tap on a card is the answer. `app.place` = `hand` | `dock` | not set
  (someone from before: nothing changes); `setPlace` also sets `dock.shelf` and `dock.keep_on`; the kiosk is not asked. Only a `dock` Android app is told about
  linking a phone. Tips: rules `data/Tips.kt` = web `tips.ts`, shared cases `web/src/tipvectors.json` (change together); bubble `TipLayer.kt` = `screens/tip.tsx`;
  the thing itself carries `Modifier.tip(Tip.X)` / `data-tip="x"`. Two tips in the first coffee, then one a day at most and never about something already used;
  the cup's own hint waits for them. One page with everything: `CanScreen.kt` = `screens/can.tsx`: a new feature gets a row there. `STORE` (`Tips.kt`,
  `web/src/edition.ts`) takes Gemini out of both. `PlaceArt` is drawn once in `places.tsx`, `npm run companion` puts it in `things.json`. Checks `TipsTest`,
  `OnboardingMicTest`, `tips.test.ts`, `npm run check:tips -- <dir>` (walks the whole first day, `LANG_TAG=de-DE THEME=light`); renders
  `-Pscreens=onb_0,onb_lang,onb_1,onb_mic,onb_2,can,tip_start,tip_grind,tip_beans,tip_scale,tip_puck,tip_phone,tip_filter`.
- One way to draw things (2027-01-02, owner: consistent pictures, machines that look like the machines): an object is painted from the front with light from above
  left, never a flat sign and never 3D; line icons are only for buttons and the menu. Machines: `web/src/screens/machines.tsx`, all six models measured on Ninja's
  front photos (no wordmark, no photo in the repo), used by setup, Settings and `places.tsx`. What the app can do: `OBJECTS` (`o_*`) in `things.tsx`. `npm run companion`
  writes both to `assets/things.json`; Android draws them with `MachineArt`, `PlaceArt`, `Thing("o_scale", …)`. A new model or feature gets its picture there.
- "Buy me a coffee" (2026-12-21, owner chose A "Snow at the counter" on https://claude.ai/artifact/5js9D56b4rRxaeJHyfHUqS;
  `SupportScreen.kt` + `ui/components/CoffeeScene.kt`, web `screens/support.tsx` + `coffeescene.ts`, the same scene ported line
  by line: change both). No amounts in the app: one button to Ko-fi (`Support.URL`), the amount is chosen there. The dock (device
  owner, no browser), or a phone where none opens, gets the QR in place of the words. The shot pours by itself, a tap on the cup
  pours again, snow lies on the button and slides off when tapped. Snow December to February (`isSnowSeason`), a quiet counter
  the rest of the year. Static parts are bitmaps painted once off the main thread; motion stops under the shelf and with
  animations off. Owner's rules: copy confident, never needy; a low cup; the group drawn like the Ninja's own (two spouts, never
  bottomless). Renders `support,support_qr,support_july` (web `support,support_thanks,support_july`).
- What to buy (2026-12-22, `web/gear.html`, `web/src/gear.ts`, `data/Gear.kt`): a page of the site, outside the app, with the water
  filter, cleaning tablets, descaler (and the manual's vinegar) and the Huajun scale. Care's job pages link to it ("What to buy"; the
  dock shows a QR). Amazon allows affiliate links on a public web page but not in an app that is in no app store: never put a shop
  link in the APK. `LINKS` in `gear.ts` holds
  the owner's four SiteStripe short links (`link.amazon/…`, tag `davidmar22-21`): since Oct 2026 Amazon sends an Italian
  affiliate's SiteStripe link to the visitor's own store in ten countries and pays the owner there, so there is one link per
  item and no US account. Every link says "Ad · affiliate link" and the page carries Amazon's own sentence.
- What's new (2027-01-01, a Reddit user's request; `data/ReleaseNotes.kt`, `NewsPage.kt`, web `news.ts` + `screens/news.tsx`): the button beside the app's
  version in Settings opens the notes of every version, out of `docs/releases/<version>.md`, the files the Release workflow puts on GitHub (bundled, so no
  network). First line of a file: `<!-- 2026-12-30 -->`, or `<!-- 2026-12-30 android -->` when nothing changes on the web; a paragraph can have
  `<!-- android|web|github -->` above it. Each note starts with `**Its title.**`. Translations in `docs/releases/<lang>/`, English without one: write all
  seven with every new version. Until opened (`news.seen`) the row goes first in Settings and the menu has a dot; a new user sees neither. A waiting update
  shows its own notes on top. Checks `ReleaseNotesTest`, `news.test.ts`; renders `news,settings_1`, web `news,settings`.
- Scale lab (2026-12-22, module `:scalelab`, `docs/scale-lab.md`): "Luxe Bilancia" (`com.luxe.scalelab`), a separate APK that
  records everything a Bluetooth scale says next to the weights read off its display and exports one text file. The scale
  (Huajun, app SmartApple by Cannyscale, Bluetooth name `NSCALE`) went to the owner's sister; her recording gave the
  protocol (`scale/NScale.kt`, `NScaleTest`). Never published as a GitHub release
  (the dock updates from `releases/latest`); release.yml builds `:app:` only.
- Scale in Luxe (2026-12-22, owner chose A "live numbers" + "the number must be the only thing you see"; `scale/`, `ui/components/ScaleUi.kt`,
  protocol and functions in `docs/scale-lab.md`): one row in Settings → App opens "Does your scale work with Luxe?"
  (`ScaleGuide`, rules `ScaleCheck`, radio `ScaleProbe`; owner, 2026-12-23: wanted before the release): it finds the scale, listens, has one number
  compared with its display and only then pairs it (`scale.addr`). Any scale that speaks `NScale` passes, whatever its name; an unknown one ends
  in a filled-in public GitHub issue (never its address; a QR where there is no browser). Until paired nothing shows. While the app is
  in front `ScaleLink` waits for it (autoConnect + scan), on any screen. `ScaleStage` in `MainActivity` sits over everything: an
  island drops when it connects, then stays as an amber LED; while something is weighed the number fills the screen (swells on
  every change, tick when still), then goes back to the step's `ScaleRow`. A screen says what it wants with `Weighing(hub, WeighTask…)`.
  Scales are a `ScaleKind` (service, notify, write, hello, reader), chosen by the service found: Huajun (`NScale`), Timemore
  (`Timemore`, from the maker's published protocol: Dot, Basic 3 Link; bonded link, no display) and Bookoo Themis (`Bookoo`, 2026-12-30: maker's
  protocol + a user's emailed report of an Ultra; no pairing). The owner has only the Huajun. Never judge a byte nobody has seen: it ends in "set to grams".
  A scale nobody knows ends in an email to `Support.MAIL` (blank = the public GitHub issue), a QR of the mailto on the dock.
  The empty cup is asked for full screen before every shot, never remembered (owner, 2026-12-24: four espresso cups of different weights; a row
  of cups to choose from was "overengineering"). `ScaleHub.newShot` and the guide's earlier steps forget it.
  No tare button: `scale.empty.<basket>` keeps the empty portafilter, asked for once per basket (owner, 2026-12-23), up to two weights:
  with the funnel and without. A dose that fits neither is never shown: "Metti / Togli l'imbuto", and doing it teaches the other weight
  (`Weigher.learned`); `scale.again.<basket>` makes step 1 ask again after one that stayed unknown. The glass / jug is the first still weight. Brew step 1 empty portafilter,
  2 dose (lifting it after the tick goes on), 6 empty cup (this shot only). After the shot (owner, 2026-12-22: the scale
  does not fit under the machine) `WeighCard` (a plain glass card with the app's breathing amber halo; owner, 2026-12-24: the shaking clip was "not in the design system")
  takes the yield card's place until the full cup is weighed; "Scrivi i grammi" opens the manual stepper. A full-screen request says which moment it
  belongs to (`scale_w_*`). While pairing, 0 g is never compared: first "put something on", without buttons. More coffee than `WeighTask.Yield.maxG` = another cup, so no number. Where a scale does fit, coffee
  landing on it (`CupMeter.pouring`) switches the timer to live grams. Recipes: `RStep.weigh` / `weighOf`. A 3D clip (`tools/scale-video`, Blender, modelled after Ninja's ES601 photos, no wordmark) explains each kind once
  (`scale.taught.*`), a tap on the row shows it again. Never for guests. `-Ptwin` has a pretend scale in Settings (`scale.demo`).
  What was saved stays (2026-12-27, owner: the portafilter "weighed" 55 g, four times): a hand presses the thing down before lifting it, then every
  weight passes by. After `Stage.OK` only a weight that stands still for `Weigher.AGAIN` readings counts; a new `Weigher` is told what is still
  on the scale (`onIt`). Test any change against the recorded lift-offs in `WeigherTest`.
  Checks `WeigherTest`, `ScaleCheckTest`, renders `ScaleScreenShots`. First real test
  2026-12-23 (owner's phone, the Huajun): found, weight exact; the phone's Bluetooth had to be restarted once before the search ran, so the guide
  retries a refused scan, shares a scale another app holds and says when Bluetooth is stuck. Not yet tried at the machine; not on the web.
- Sounds (2026-12-22, owner chose the family "Acciaio" on https://claude.ai/artifact/HSSX8Qd6LHqJqoshuD2P9n; `audio/Chimes.kt`, web
  `sound.ts`): `vm.chime(Chime.X)`; on by default, setting `sound.on`, "Suoni dell'app" in Settings → App e audio, media volume. Wired:
  DIAL (each click of the grind crown), STEP (guide moved on by the grinder's or frother's ear, never on a tap), SHOT_START, SHOT_END,
  READY (last step of a recipe or guide). SCALE_ON, STEADY (once per settled weight), SCALE_OFF: the Bluetooth scale (`ScaleHub.onSound`). Synthesised by
  `tools/sounds/chimes.py` (four families kept there), encoded by `build.sh`. They play while the mic listens, so a new sound must
  pass `tools/sounds/mic-check.ts` (nothing under 200 Hz, no held 4065 Hz tone, no steady treble). Checked with simulated machine noise
  only, not on the machine. Web check: `npm run check:sound`.
- Typing the weight (2026-12-23, Reddit request): on the timer's yield card the yield and the dose sit in a field between −/+. A tap
  opens `WeightPad` (own keys, in place of the right column: the system keyboard would cover the dock's low screen; rules in
  `data/TypedWeight.kt`); −/+ held run up faster (`RoundButton(repeat = true)`). The web types into the field itself with the
  phone's decimal keyboard (`WeightField` in `timer.tsx`, `typedweight.ts`) and saves at every keystroke. `vm.yieldTouched` is
  what keeps the card open. Checks: `WeightEntryTest`, `TypedWeightTest`, `typedweight.test.ts`, `npm run check:weight`.
- Cloud builds: `./gradlew assembleRelease -Ptwin` makes "Luxe test" (`com.luxe.companion.test`), which installs
  next to the dock's app: a cloud build is signed with another debug key, so it cannot update the real app (the
  Mac's `~/.android/debug.keystore` signs that one). No Gemini key built in (type it on the dock), not device owner
  (no kiosk), RECORD_AUDIO needs `pm grant`.
- Screen map + design-system audit (2026-12-12): every render dark/light with notes on https://claude.ai/artifact/1GSvPXvghL3Kr9qrf24Cc7, audit in `docs/design-system.md` (no type/radius/spacing tokens in code yet; Care has three button heights; BackNext 48 vs 56).
- Design review 2026-12-09 (owner: tiles basic, chips/CTAs basic, text too small, log items small; "do it again from
  the ground up"): `AllScreensShots` renders every screen inside the rail with a lived-in DB (`app/build/shots/all_*.png`;
  `-Pscreens=beans,care` renders only those). Three proposals on https://claude.ai/artifact/G4GjLshMWVwfAHjd9eKxQd (A Vetrina,
  B Strumento, C Rivista). **Owner chose A "Vetrina" and it is applied to every screen** (2026-12-09, overview sheets
  `docs/screenshots/vetrina_{dark,light}.jpg`). Owner's comments on the canvas, both applied: log rows were "too tight,
  seems cramped" (rows ≥ 74 dp, 16 dp gaps); tiles must not differ by their text ("adapted to the worst case":
  `fitOneLine` picks one size for every name/spec of a grid, `TileName` keeps glass and spec at the same place).
  Rules of A: type scale display 40 / title 26 / head 20 / step 18 / body 16 / caption 14 (no sentence under 14 sp) /
  eyebrow 12; one `Cta` per screen, bottom right (steel "Anello liquido" since 2026-12-11), `Ghost` 52 dp for the rest, `LinkAction`
  for quiet ones; never truncate: action labels and long names shrink (`Txt`/`H` `minSize`, Compose auto-size) instead;
  a dimmed action says why (`DimReason`). Pieces in `ui/components/Vetrina.kt`: `DrinkGlass` (real layered glass per
  drink, pour + steam + amber floor glow, `glassOf(drink)`), `Tag`, `TasteChip` (sour/balanced/bitter colours in the
  theme), `NoteCard`, `NumberDisc`, `ProgressDots`, `Segmented`, `DayHeader`, `BigFigure`, `RoundIcon`, `fadeBottom`;
  icon chips are `Pill(icon = …)`. Screens: Home hero card holds the bean (ring, name, day) and "Prepara"; categories
  are icon chips (Community stays a chip); Log groups by day with a trend toggle; Beans shows grind as a drink × basket
  grid (big = my grind, dial glyph = machine) and the bean list with "Altro caffè" as its last row, "Nuovo sacchetto"
  bottom right; Care has status chips and the way into the setup guide; Puck keeps one photo at a time with the
  floating chip.
- Screenshot tests on the JVM (Robolectric, native graphics): `./gradlew testDebugUnitTest -Pshots`
  writes `app/build/shots/*.png` (`SetupScreenShots`, both themes); skipped without `-Pshots`. Overview
  sheets in `docs/screenshots/setup_guide_{dark,light}.png` (posters on the stage), animated preview
  `setup_guide_motion.gif` (from the clips). Cloud sessions can build:
  JDK 17 + Android SDK (platform 36, build-tools 36) install from dl.google.com, `sdk.dir` in
  `local.properties`.
- `ui/theme/LuxeTheme.kt`: tokens from `design/luxe.css`. `ui/components/Components.kt`:
  shared pieces. `ui/screens/`: Main, Brew, Timer, Beans, Soon (placeholder).
- No Material dependency and no real-time blur: glass is a translucent gradient.
- Layout departs from the design canvas on owner feedback (2026-11-11): no 40 dp notch
  spacer; the rail sits on the left edge with two icons above and two below the notch
  (notch is y 120–273 dp of 393); greeting moved into the "usual" card label; drink tiles
  show the drink's glass, name and dose → output, and animate in (stagger + pouring glass).
- Theme switch for now: long-press the "Buonasera · il tuo solito" label, or
  `adb shell am start -n com.luxe.companion/.MainActivity --es theme light|dark`.
- Brew guide: drag around the dial like the machine's crown (haptic tick per click).
  "La tua" / "Macchina" switch picks which value the crown sets; the open step is large,
  tap it to advance. Timer: drip button next to Stop, drip marker on the ring, phases
  card (first drop / flow / total); yield is optional (the machine pours a preset volume).

- Trustworthy evaluation (2026-12-15, owner: "I feel like I'm always wrong"; dock log: singles pour 27–40 g, median
  ~34 g, balanced shots run 15–22 s of main run): the taste is the verdict. A balanced shot is never amber (coach tiles,
  log) and Gemini may not change it; Gemini's change must go the taste's way (`ShotReader.towardTaste`, else the next
  model is asked). Time is judged against the owner's balanced shots of the same coffee + drink (`Coach.timeBand`:
  ≥ 2, range ± 3 s; timer ring, window line, coach bar, Gemini prompt), the 25–30 s window only before that. Gemini is
  told the manual's output is nominal and judges the yield only against the usual. Optional weighed dose per shot
  (timer yield card → "Ho pesato anche la dose", tare the empty portafilter, weigh after grinding) → ratio. The app
  logs its own intensity, not the machine's: the brew step calls out an intensity different from the last shot,
  and the coach's intensity tile cycles to correct a logged shot. `gemSig` carries `v2` so old readings are redone.
  Flow evaluator (2026-12-15, owner said "let's try this theory"; doc https://claude.ai/artifact/XV9P9E13h7sro48SpsWS1K):
  the Luxe is volumetric, so a weighed shot is judged on flow = cup g / main-run s (`Coach.flow`) against the balanced
  NEAT shots of the coffee + drink (`flowBand`, ≥ 2, ± 0.2 g/s; recipe shots were tasted in milk and stay out), else
  `REFERENCE_FLOW` 1.3–2.3 g/s; shown as seconds for that cup (`Reading.timeBand`, `bandKind`). Unweighed: seconds as
  above. `CoachAdvice.confidence`: flow backing the taste = HIGH (personal) / MEDIUM; flow against it = LOW →
  step `REPEAT` (same shot, careful prep, taste neat), once. Weighed dose > 0.5 g off nominal → note `DOSE_OFF`.
  Timer: `Coach.expectedSeconds` over the usual cup ("Previsto per 34 g: 15–26 s").
  Calmer evaluation (2026-12-16, owner chose "keep Gemini visible" on https://claude.ai/artifact/G9mNSFvtfKFQDy1GQDS9af):
  the coach's step 2 is `Verdict`: left one number (`Measure`: flow on a 1–3 g/s bar vs the band, or main-run seconds
  when unweighed; a balanced shot reads "counts toward your range") + one facts line; right "Next shot" + `GemBadge`,
  the head, only the lever that moves (`FromTo`, or the 3 prep/repeat steps), one why line (Gemini's sentence when it
  agrees, else the coach's short reason), Gemini's other idea in one amber line with "Use it", then "Details" + Cta.
  `Details` holds the 4 tiles, puck, delete, the coach's full reading, notes, next hint and Gemini's whole reading
  (causes, tip, retry). Renders `coach_bitter`, `coach_bitter_differ`, `coach_details`.
- Visit count, web only (2026-12-26, owner asked for analytics before the next posts; `web/src/count.ts`, `relay/src/tally.ts`): the browser sends
  one word a day (`new|back|week|month|known`, a source for `new`) and `shot` on a day with a shot; the relay keeps only totals per UTC day. No id,
  no cookie; off with `count.on` = "off" (Settings), DNT or GPC, and never sent off the real host or in a host's guest menu. Never add anything
  that could tell one visitor from another: the README promises it. The numbers: `<relay>/stats` (`relay/src/page.ts`), password = repository
  secret `STATS_KEY`, uploaded by relay.yml. Post links with `?r` (Reddit) / `?l` (LinkedIn), short for `?from=reddit` / `?from=linkedin`: apps often hide where a visitor came from.
- iPhone app (2027-01-01, `ios/`, `docs/iphone-app.md`): the web app in a small Swift shell, for TestFlight first. `web/src/shell.ts` and
  `ios/Luxe/WebController.swift` are two halves of one thing: change both. `npm run ios` builds the page into `ios/web`, `ios/check.sh` runs it in the
  simulator. The shell has the microphone (measurement mode), sounds, sharing, YouTube clips. No tips and no shop links in it. Never change `luxe://app/`:
  the shot log lives under it. Nothing goes to Apple without David.
- **New look and one guide, web** (owner approved the prototype 2026-12-25; decisions in `docs/redesign.md`). Web and phone app both have it, so
  the notes above on rail, light/dark switch, "Anello liquido" and on how the brew guide, recipe screen and timer look are history. Web:
  `src/look.css` (satin material, menu pill, first screen, guide; after `styles.css`), `screens/start.tsx` (usual big, recents: a tap moves one into the big spot,
  then Start), `screens/menubar.tsx` (Drinks, Beans, Care, Settings; stands on the dock, lies on a phone and shrinks to its signs on scroll),
  `screens/guide.tsx` + `guidesteps.ts` (one line of steps for the whole drink, basket to taste; replaces brew, recipe and timer), `shot.ts` (the live shot),
  `screens/painted.tsx` (the painted step pictures; another model gets Ninja's own photo of itself for the controls). Theme setting auto | light | dark. Old `brew|recipe|timer` links open the guide.
  Since 2026-12-26 (second round): one glass everywhere (`DrinkGlass` = `CoffeeScene` bare; `StagedGlass` is gone), during the shot the cup fills
  beside a big number (coffee rising over the whole screen was rejected), screens slide (`travel.ts` / `NavHost`). Change each pair together; details in `docs/redesign.md`.
  Grid 2026-12-26 (rules in `docs/redesign.md`): one 16 margin (`--m`/`--ml`/`--mr` web, `PAGE` Android), title beside the way back (`Leave(beside)`), the
  guide's picture takes the room the words leave, names wrap. `AllScreensShots` draws six screens: dock, turned, wide, phone, short, tall.
  Design audit 2026-12-26: a step's picture shows what its sentence names (`artsOf` / `picsOf`, same table; `hand` in the scene = the glass alone or a
  steel jug pouring), the lock step's handle is 30 drawn frames (`Turning`), one way back per screen, amber only for "touch this" and "listening".
  Owner's picks 2026-12-26: eight text sizes (12 14 16 18 20 24 28 34, figures from 40 free; `TypeScaleTest`, `typescale.test.ts` refuse others);
  one look for what is picked (`Pick`, `pickRim`, web `.choice.on` / `.machine.sel`: the tile turns light on dark, dark on light; amber never
  means "selected"); one line of steps, `StepLine` (`Leave(steps = …)`) in guide, drink editor, first setup and welcome. Care's jobs have worded buttons,
  the codes sit behind "Hidden menu", "Something wrong?" (`care_wrong`) goes from a light, a noise or the taste to what to do. Settings start
  with what changes most; language, machine and the app update come last. The puck page without a key says why and offers the key.
  Page scroll is `.scr`, not the window. Renders `npm run shots` (`SHOTS_SIZES=small,phone,tablet,desk,dock,iphone`).

## Read first

- `docs/es601eu-manual-facts.md`: machine facts from the official EU manual. **Engine
  source of truth.** Never contradict it; mark anything unconfirmed as VERIFY.
- `ninja_luxe_es601eu_reddit_guide.md`: community guide the owner compiled with Google
  Antigravity. AI-synthesized and wrong in places (see the disagreement table at the end
  of the manual facts file). Use it for optional tips and recipes only.

## Decided

- Engine starts from the ES601EU manual; community advice is a separate, clearly
  labelled layer.
- Puck photo analysis may use the Gemini API free tier over Wi-Fi (owner supplies the key).
- There will be a recipe mode for composed and non-coffee drinks (e.g. matcha latte).
- Puck photos are taken with the owner's **Pixel 10 Pro XL** and sent to the dock phone,
  which runs the analysis and stores the result. The dock phone's own camera is not used
  for pucks (too weak). Transfer mechanism is open (see Open questions).
- The lectern-style puck shelf is dropped. The dock is a plain upright stand that must
  look like part of the machine: no visibly DIY or "nerdy" shapes.
- The dock phone stays plugged in permanently with charge capped at about 80%.
  Mechanism is open (see Open questions).
- App language: **Italian**.
- Americano works with single, double and luxe baskets (owner confirmed on the unit).
- Recipes: keep the official double-based version as the default and offer a "single"
  variant, adapted sensibly rather than blindly halved: scale milk to keep the
  coffee-to-milk ratio (single is 9 g → 22.5 ml vs double 18 g → 45 ml), but respect the
  milk jug's minimum fill line (volume unknown, VERIFY): if the scaled milk is below it,
  froth the minimum and pour only what the recipe needs.
- Filter styles (Classic, Rich, Over Ice, Cold Brew) all need the luxe basket. The owner
  has not tried them, fearing a quad-sized caffeine hit. The manual does not state the
  grams ground per filter size/strength, so this is unknown, not confirmed. Keep filter
  drinks in the app but low priority; a useful feature is logging the real dose (weigh
  the portafilter before and after grinding) so the owner can see what each size uses.
- Bean freshness window: the owner accepts beans up to **90 days** from roast (2026-12-09,
  `BrewPrefs.BEAN_OK_DAYS`): rings, "giorno N di 90", the stale warning and the coach's stale note use it;
  the texts still quote the manual's "use within 20 days" (`MachineFacts.BEAN_FRESH_DAYS`). Roast-date
  −/+ buttons repeat while held.
- Owner's unit (confirmed by owner 2026-11-10): has single, double and luxe baskets and
  mostly uses the single; froth styles are steamed, thin, thick and cold foam (no
  Extra-Thick); all filter styles use the luxe basket.
- Visual design is chosen (owner approved 2026-11-11): dark graphite ground, brushed
  stainless bezels and knobs, frosted-glass cards, one crema-amber accent, plus a light
  Nordic theme of the same screens. Type follows the Ninja site: Plus Jakarta Sans Bold
  headings, DM Sans body, pill buttons. Sources are in `design/`: `luxe.css` holds the
  tokens for both themes and every shared component style; one `.dc.html` per screen
  (Main, Brew, Timer, Puck, Coach, Recipe, Beans, Log, Care, Idle; `*Light` files are
  thin wrappers). Canvas: https://claude.ai/artifact/DrWFxFxJu9R1bsRsqXWJWR. Screens are
  829×393 dp landscape with a 40 dp notch inset on the left. Design copy is English and
  sample data is placeholder; the app itself is Italian.
- Components follow proposal A "Vetrina" (owner, 2026-12-09): see the design-review note in the code map.
- Shot timer is manual: tap Start when pressing START BREW, optional "first drip" tap,
  tap Stop when the flow ends. Time is compared only to the community 25–30 s window.

## Target device

Xiaomi Mi A2 Lite, Android 10 (API 29), Snapdragon 625, 3–4 GB RAM, 5.84" 2280×1080
19:9 notched LCD, **micro-USB** (not USB-C), rear dual camera at the top-left of the back
with flash, 5 MP front camera. Build only for this device: full-screen, notch-aware,
kiosk-like (always on, dim when idle, start at boot). Keep it light: old SoC.
Permanently on charge next to a hot machine: consider battery-swelling mitigation
(timer plug) in the dock notes.

## The machine cannot talk to the app

No Wi-Fi/Bluetooth on the machine as far as we know. Every value is entered by the user
or measured by the phone (timer taps, possibly microphone pump detection, camera).

## Feature ideas (all open)

1. Drink picker: machine drinks (espresso single/double/quad, americano, cold-pressed,
   filter Classic/Rich/Over Ice/Cold Brew, hot water, five froth styles) and recipes.
   Each opens a step-by-step guide with the settings for the current bean.
2. Bean profiles: roast date, freshness countdown, last known-good settings per drink.
3. Shot log: grind used vs recommended, strength, temperature, time, yield, taste, notes.
4. Dial-in coach: turns taste/time/yield into one next step. Manual rules first
   (match recommended grind, ratio, _h06), community nudges as optional extras.
5. Shot timer: tap, or auto from pump sound. Time targets are community-only.
6. Yield check against the strength ratio; flag repeated large swings.
7. Puck check before and after brewing: guided photo on the shelf, on-device basic
   checks plus Gemini verdict, photo saved to the shot. The manual has no puck criteria,
   so the rules are ours.
8. New-bag workflow: switch beans per manual, _h04 reset, 2–3 settling shots.
9. Maintenance: clean/descale log, filter date, hidden menu reference (_h01–_h08).
10. Grind drift chart per bean over time.
11. Recipes from the community guide: matcha cloud, one-jug hot matcha, iced matcha,
    iced brown sugar oat espresso, vanilla sweet cream cold foam, coffee ice cubes.

## Phone position (decided by owner, photo supplied 2026-11-10)

No free space beside the machine. The phone sits **on top of the machine in landscape**,
standing on its long edge directly behind the top lip of the control panel, above the
Ninja logo, screen facing the user. So the UI is **landscape** (2280×1080, notch on a
short side). All that is needed is a small, discreet part that stops the phone sliding
or tipping: e.g. a black clip or wedge that hooks the panel's top edge, with a lip for
the phone's lower edge and a low back rest. Nothing glued to the machine. Micro-USB is
on a short edge, so the L-cable exits sideways.

Holder direction (2026-11-10): the top of the machine is a flat surface as deep as the
machine, so no clip on the panel is needed. Use a free-standing black bar with an
angled slot for the phone's long edge and non-slip feet, hidden behind the panel lip.
It needs no machine measurements, only the phone's thickness: 8.8 mm, no case (owner confirmed), so a slot of roughly
9.5 mm; test-fit before a final print.

Update (2026-11-12, owner photos + Amazon's 3D model viewed on the owner's Pixel): the top
deck is not flat. Bean hopper (clear lid) is front-left, ribbed cup-warmer tray front-right
(they meet near the middle, no free strip), black block with two slots at the rear. The
control panel's stainless top edge is **17 × 235 mm** (owner measured) and joins the body
with no gap. Owner decided: **shell A "twin caps"** sitting entirely ON that edge, centred
on the Ninja logo: base ≤ 15.6 mm deep with a 3 mm hook over the panel front, silicone
pads, chin under the phone, end caps both sides; the right cap hides a PAXO-style
right-angle micro-USB plug (head ≤ 40 mm out of the phone), cable pointing **down**
(not bought yet). Cable leaves the back of the shell, lies in the hopper/tray seam and
drops down behind the machine (no other power route). Preview:
https://claude.ai/artifact/XvQytJHifmWPqa8zSQvwvK (v4). Hopper lid is ~5 mm above the panel
edge and well behind (owner: not a concern). Printable model: `hardware/dock/shell_a.scad`
+ `README.md` (PETG, upright, supports only under the hook). Rendered with OpenSCAD
snapshot (`openscad` on PATH, manifold backend); STLs + test slices + renders in
`hardware/dock/out/`. Not printed yet. Cable changed to a Keple 90° micro-USB (TomTom
cable, compact head ~9 × 11.7 mm + 8.4 mm strain relief, 4.2 mm cable; scaled from the
product photo, VERIFY on arrival); the cavity is sized for it.

Heat: owner confirms the spot gets warm but the machine switches off after about
30 minutes and considers it a non-issue. Accepted; do not re-raise.

## Photo transfer (decided direction)

Dock phone runs a small HTTP server on the local Wi-Fi. For each puck check it shows a
**QR code** containing a URL with the dock phone's LAN address and a one-time token tied
to the current shot and stage (before/after). The owner scans it with the Pixel camera;
the browser opens a page served by the dock phone, takes a photo with the Pixel's rear
camera (file input with capture) and uploads it. No app on the Pixel. Note: a QR code
can only open a URL, so this is HTTP over a local socket, not a raw socket.

## Charge cap

Owner wants an 80% cap. Originally deferred (no root); on 2026-11-11 the owner asked
for a rooting plan: `docs/dock-phone-root-plan.md` (bootloader unlock + Magisk, debloat,
device-owner kiosk, charge-cap boot script). **Rooted 2026-11-12** (Magisk 31.1, slot b,
adb shell has root via `adb shell su -c …`). Phone wiped: no Google account, no screen
lock; Luxe app reinstalled (data empty). Debloated (`tools/dock/debloat.sh`, 39 apps).
**80 % charge cap live** (`tools/dock/charge-cap.sh` as a Magisk service.d script, holds
75–80 %; details in the plan doc). **Kiosk live**: the app is device owner, home app and
in lock task (`kiosk/Kiosk.kt`); boots straight into it. Hidden exit to Settings: 7 quick
taps on the empty middle of the left rail (beside the notch); Home returns to the kiosk.
Firmware, stock and patched boot images in `/Volumes/ExtremeSSD/daisy-root/`.

## Open questions

- Tech stack: built as native Kotlin/Compose; owner has not objected but not confirmed.
- How the owner switches theme (long-press is a stopgap), and whether strength other than
  the default should show an espresso output (manual gives none).
- Grams of coffee ground per filter size and strength (not in the manual; ask the
  community via Antigravity or measure).
- Milk jug minimum fill volume.
- Holder shape and measurements for the top-of-machine position; heat at that spot.
- How much of the community layer to show by default.

## Agent skills

Six of [Matt Pocock's skills](https://github.com/mattpocock/skills) are in `.claude/skills/` (source, version and licence:
`THIRD_PARTY.md` there). Where a skill and this section differ, this section wins. If the Skill tool does not know one of
them (a session started outside this folder), read its `SKILL.md` and follow it; the same goes for the skills it calls.

- **`grill-with-docs`**: before a new feature or a redesign, and whenever the owner says "grill me" about Luxe. It needs
  both `grilling` and `domain-modeling`: load both. Put a picture next to every question about looks, never text alone.
  Look facts up yourself instead of sending a sub-agent. Terms go to `GLOSSARY.md`, hard-to-reverse decisions to
  `docs/adr/` (both made when first needed); every other decision goes to the project's memory, or it is lost.
- **`prototype`**: for "what should this look like" and "does this logic feel right". Start with one rough screen, in the
  real app (web build or `-Pshots` render), and get a yes before drawing more; several variants only when the owner wants
  to choose. Prototypes never reach main.
- **`improve-codebase-architecture`** (uses `codebase-design`): only when the owner asks, and not before the redesign's
  direction is settled, or it cleans up screens about to be replaced. It fixes the code, not the number of features. Much
  logic exists twice, in Kotlin and in `web/`: a change to one side changes both. Give the report as a private artifact
  with everything inline, not as a file in `/tmp` with CDN scripts: the owner cannot open that from a cloud session.
- Read `GLOSSARY.md` and `docs/adr/`, once they exist, before naming things or reopening a decision.
- The repo is public: nothing private and no Ninja photo in a glossary, a decision record or a prototype branch.

## Working notes for Claude

- Reddit is blocked in every web tool available to Claude here. The owner fetches
  community material via Antigravity and drops it into this folder.
- A Mobbin-style screen/flow search connector was present in the planning session; use
  it for the design session if available.
- The official manual is readable page by page at the manualpdf.in URL in the facts file.
