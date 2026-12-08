# Setup guide clips

The 13 looping clips on the first-time setup guide's stage (`SetupScreen.kt`) are studio renders:
three.js scenes rendered in headless Chromium (software WebGL), then encoded as animated WebP.
The phone only plays them (`AnimatedImageDrawable`), so the old SoC does no 3D work.

- `studio.js`: the studio (seamless sweep, softbox environment, key/rim lights with soft shadows,
  light bloom) and materials (brushed and polished steel, black glass, glass, water, beans, ceramic).
  Two themes: `dark` (graphite sweep) and `light` (Nordic white sweep). Units are centimetres.
- `parts.js`: the ES601EU (body, control panel with display texture, knobs, group head with the
  insert → lock arrow, portafilter, hopper with beans, tray, wand, jug) and its parts.
- `scenes.js`: one scene per step, `build(S)` returns `update(t)` for t in [0, 1). A scene that
  does not end where it starts sets `fade: K` (frames dissolved into the start when encoding).
  The hd scene's `meta` gives where the app writes "hd N" (`HD_X/HD_Y/HD_H` in `SetupScreen.kt`).
- `order.mjs`: scene per step, in the app's order.

```sh
npm i                                  # three.js (Playwright comes with the cloud image)
node render.mjs all both               # out/<theme>/<scene>/NNN.png, 990×1188, 72 frames each (~2 s a frame)
node render.mjs lock dark 40           # one frame, to check a change
python3 encode.py both                 # → app/src/main/res/raw/setup_<theme>_<NN>.webp (660×792, 18 fps)
```

Rendering everything takes about 30 minutes per theme on 4 cores (run the themes in parallel).
