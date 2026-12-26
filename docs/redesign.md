# The redesign (December 2026)

Why: the app had too many features and a new user could feel lost. What the owner decided, round by round, with the reason.

## Rules

- The look comes from the machine: satin steel, black glass, one amber. Satin is matte: one soft light, no brush lines, no gloss band, no engraved text,
  no bevels (that read as "2007 iPhone").
- Amber means two things only: "touch this" and "listening".
- Black glass and the 3D machine where a drink is made; light satin for your things (beans, shots, care, settings). So there is no light/dark switch.
- Never rotate or drag what can be tapped, above all on a dock.
- Each screen shows what is useful at that moment and nothing else.
- Glasses are clear and drawn from the layers of the drink, so a custom drink gets one too. They fill from the floor of the glass.

## Structure

- Menu always there, also during a guide: Drinks, Beans, Care, Settings. A dot on Care when a job is due, on Drinks when a linked phone sent something new.
  On a phone it is a pill at the bottom that shrinks to its signs while you scroll down; on a dock it stands at the left, two signs above the notch, two below.
- First screen: the usual drink, the recent ones, and the way to everything else. A tap on a recent one moves it into the big spot; Start starts it.
- Beans holds the coffee and the shots (the old log).
- One guide for everybody. Every step has its whole instruction and a picture of the thing to touch; "Why?" explains; "Skip to ..." is for who knows.
  The line of steps is always in view and each step can be tapped. A shot in progress locks it.
- Guests see the same guide without the settings of the host.

## Pictures

Our own 3D (Blender, no wordmark) for the ES601's controls and for parts that are the same on every model. Every frame is rendered; interpolated frames glitch.
Another model gets Ninja's photo of itself, loaded from Ninja's server; Ninja's photos and films are never copied into this repository.
The coffee is drawn over the picture: it starts at the two spout openings measured on `stage_l` / `stage_p` and stays inside the drawn glass
(`Spouts` in Look.kt, `spouts.ts` on the web; change both, and measure again when a stage picture is rendered anew).
