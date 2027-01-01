# The redesign (December 2026)

Why: the app had too many features and a new user could feel lost. What the owner decided, round by round, with the reason.

## Rules

- The look comes from the machine: satin steel, black glass, one amber. Satin is matte: one soft light, no brush lines, no gloss band, no engraved text,
  no bevels (that read as "2007 iPhone").
- Amber means two things only: "touch this" and "listening".
- Dark, light or the phone's own (Settings, "Theme"; owner, 2026-12-26). Both have two grounds: a room where a drink is made, satin metal for your things.
- The main button is smooth alloy: silver on dark, graphite on light, with fine grain and a slow light passing over it. Never plain white.
- Never rotate or drag what can be tapped, above all on a dock.
- Each screen shows what is useful at that moment and nothing else.
- Glasses are clear and drawn from the layers of the drink, so a custom drink gets one too. They fill from the floor of the glass.

## Structure

- Menu (Drinks, Beans, Care, Settings) only in its own four places. A dot on Care when a job is due, on Drinks when a linked phone sent something new.
  On a phone it is a slim pill at the bottom that shrinks to its signs while you scroll down; on a dock it stands at the left, signs only, split by the notch.
- Everywhere else the page has the room to itself and one round button leads out, always at the same place: an arrow back, or a cross in a guide.
- First screen: the usual drink, the recent ones, and the way to everything else. A tap on a recent one moves it into the big spot; Start starts it.
- Beans holds the coffee and the shots (the old log).
- One guide for everybody. Every step has its whole instruction and a picture of the thing to touch; "Why?" explains; "Skip to ..." is for who knows.
  The line of steps is always in view: done ones fold into "✓ N" (a tap opens them), the current one is large, the next ones follow. A shot in progress locks it.
- The seconds roll, with tenths, over a bar that fills towards the expected window; the number turns amber inside it.
- Guests see the same guide without the settings of the host.

## Pictures

Painted, like the "Buy me a coffee" picture (owner, 2026-12-26: the 3D looked low quality and the flat cup did not belong beside it). No 3D in a guide.

- Machine, cup and coffee: one scene, `web/src/coffeescene.ts` and `CoffeeScene.kt`, ported line by line. Change both.
- The thing to touch in each step: `web/src/screens/painted.tsx`. The phone draws the same shapes from `app/src/main/assets/painted.json`, which
  `npm run companion` writes from the web's drawing; `PaintedStep.kt` only adds the motion.
- Another model gets Ninja's photo of itself for its controls, loaded from Ninja's server; Ninja's photos and films are never copied into this repository.
- Still 3D: the short films that explain weighing on the Bluetooth scale (`tools/scale-video`).
- One glass everywhere (owner, 2026-12-26: "the cups are different"): `DrinkGlass` is `CoffeeScene` in `bare` mode, so a list, a custom drink and the big picture show the
  same glass (twin: `glassart.tsx` over `coffeescene.ts`). `StagedGlass` is gone. A new drink's glass slides in, its name and figures follow.
- One portafilter in every step, drawn after the real parts: two-step body, short twin spouts, the clear funnel with tabs, and a basket in its own size (`basketsingle0`,
  `basket0`, `basketluxe0` in `painted.json`).
- During the shot the cup under the spouts fills with the seconds: first drops at 3.4 s, full in the middle of the window. A big number beside it turns amber inside the window.
  Rejected (owner, 2026-12-26): coffee rising over the whole screen. Nobody understood it, and nobody had asked for it.
- Lying down, the first screen has a row of up to 14 drinks that scrolls, "All drinks" pinned at its end. The menu is dark graphite in the dark theme.
- A screen opened comes in from the right and leaves that way; places of the menu only fade (`travel.ts` on the web, `NavHost` in `MainActivity`).

## Design audit, 2026-12-26

Every screen and state was looked at on the dock and on a phone. Rules that came out of it:

- A picture shows what its sentence names: the button on the panel (`size`, `dots`, `start`), the drink away from the machine
  (`cup`), or a steel jug that pours the milk layer (`pour`). `artsOf` in `guidesteps.ts` and `picsOf` in `GuideSteps.kt` are the
  same table. The espresso spouts appear only while the machine brews.
- A part that turns is drawn at each angle, never squeezed: the handle of the lock step is 30 frames (`Turning` in
  `painted.tsx`), shown one at a time.
- One way back at a time on a screen; inside a guide or an editor it is the same round arrow.
- Nothing stands over the button it talks about: on a phone the intensity sits under the panel's picture.
- Titles and counts are in the text colour. Amber stays for "touch this" and "listening".

## The grid, 2026-12-26

Second round of the audit (owner: "alignment, maximization of the space, respect of paddings, different phones with and without notch").
Measured on the web: 38 screens on 14 devices. Every page now follows these rules; a page never writes its own margin.

- **One side margin, 16.** Web: `--m`, with the notch and the rounded corners in `--ml` / `--mr` (`look.css`, "The grid"). Android: `PAGE`
  in `Look.kt`. On an upright tablet the web's `--m` grows, so the page stays 640 wide in the middle.
- **One way back, one place.** Upright: top left, with the page's title (or an editor's steps) beside it: `Leave(beside = …)` on Android.
  Lying down: the corner beside the content, on Android at x = 10 because the camera is lower down.
- **The guide's picture takes the room the words leave.** No fixed height: no empty band on a tall phone, no words on the picture on a short one.
- **What floats has a ground.** The menu and the actions that stay in reach fade out what scrolls under them (`--fade`).
- **Names wrap, they are not cut.** Two lines before an ellipsis.
- **44 is the smallest thing to tap** on a phone.
- **Two steps of one drink never share a name** ("Finish, Finish" became "Stir, Finish").

Check it: `AllScreensShots` draws every screen on six Android screens (`dock`, `turned`, `wide`, `phone`, `short`, `tall`):
`./gradlew testDebugUnitTest -Pshots -Pscreens=… --tests '*ShortShots*'`.

## One of each, 2026-12-26

What the owner picked from the 49 findings of the second round.

- **Eight text sizes:** 12, 14, 16, 18, 20, 24, 28, 34. There were 22. A figure of 40 and up is a picture of a number and free. A test on each
  side refuses any other size. A text may still shrink to fit its place (`minSize`).
- **One look for what is picked:** the whole tile turns light on the dark theme and dark on the light one, and what stands on it follows
  (`Pick` hands it the other theme's colours). A tile that holds a picture gets a rim in the same colour. Amber is for what to touch next and for listening.
- **One line of steps** (`StepLine`): the steps made fold into one tick, the open one is large, the next ones wait beside it, an amber line below.
  The guide, the drink editor, the first setup and the welcome all use it, and it holds the way out.
- **One page for every drink:** a search field and one row of tabs. "My kitchen" is the first (owner, 2026-12-30): your things on a shelf and the drinks they make. Few drinks in a kind = bigger tiles.
- **"How was it?"** exists once, with the guide's look.
- The dock (Mi A2 Lite) keeps using all of its low screen, by its own layout and not by sizes other phones inherit.

### The count (2026-12-27)

The running shot is one count from Start to Stop: it never goes back to zero. The extraction, which the 25 to 30 s window
is about, has its own line under it ("Extraction 12 s"), and the taste step names it too. Once the shot is over (owner,
2027-01-01) the two change places: the extraction is the big number, "35.8 s with the soak" the line. Only the drawing of a figure
rolls (`Wheel`, `.roll-d`): moving the figure itself carried the baseline, and the tenths beside it, along at every second.
Checks: `ShotCountTest` (tenths stand still), `npm run check:ear` (never back, heard and by hand).
