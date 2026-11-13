# Dock shell A ("twin caps")

Holds the Mi A2 Lite (no case) in landscape on the stainless top edge of the ES601EU
control panel, centred on the Ninja logo. The right cap hides a right-angle micro-USB
plug with the cable pointing down. 3D concept preview:
https://claude.ai/artifact/XvQytJHifmWPqa8zSQvwvK

Source: `shell_a.scad` (OpenSCAD, every measurement is a parameter at the top).
Rendered with OpenSCAD snapshot 2026.10.11 (`brew install --cask openscad@snapshot`;
the stable cask is disabled), manifold backend: valid closed solid, no errors.
**Not printed yet.** Do the two test prints before the full print.

Files in `out/`:
- `shell_a.stl`: the full part (~180 × 17 × 60 mm).
- `test_pocket.stl`: 30 mm slice through the middle, for the phone fit.
- `test_cap.stl`: the right 36 mm with the plug cavity and rear cable slot.
- `view_*.png`: renders with a ghost phone.

To re-export after changing a parameter:

```bash
openscad --backend=manifold -D 'part="shell"' -o out/shell_a.stl shell_a.scad
```

## Measurements used

| What | Value | Source |
| --- | --- | --- |
| Phone | 149.3 × 71.7 × 8.8 mm | Mi A2 Lite spec, no case (owner) |
| Panel top edge | 17 × 235 mm | owner, ruler |
| Hopper lid above panel edge | ~5 mm, well behind | owner |
| Cable | Keple 90° micro-USB (TomTom cable), 2 m | owner's choice |
| Plug head | 9 mm along the edge × 11.7 mm out, strain relief 8.4 × 7.4 mm, cable 4.2 mm | scaled from the product photo, **measure on arrival** |

Resulting part: 179.7 mm wide, 14 mm deep shell on a 16.5 mm base, phone reclined 12°,
pocket floor ~16 mm above the panel edge, closed back from cap to cap (40 mm tall),
caps 54 mm tall.

## Print settings

- Material: **PETG** (or ASA). The top of the machine gets warm; PLA can soften.
- Orientation: upright, on its flat bottom, as modelled. No rotation needed.
- Supports: **build plate only**, just under the front hook (3 mm drop). Everything
  else prints without support (12° lean, open-top plug cavity).
  Set `hook = false` to skip the hook and supports; the pads alone then hold it.
- 0.2 mm layers, 4 walls, 20–25% gyroid infill.
- Optional steel look: change filament to silk silver / metallic grey for the bottom
  and back to black at the Z printed in the console ("Colour-change Z"). The base and
  chin then echo the stainless panel trim, the caps stay black.
- Underside: stick thin silicone or rubber strips (≤ 1 mm) into the two 40 × 10 mm
  recesses. Nothing is glued to the machine.

## Test prints first (cheap, 10 minutes each)

1. **`test_pocket.stl`:** the phone should drop in with a little play and no rattle.
   Adjust `clear` (0.4 mm now).
2. **`test_cap.stl`:** plug the real cable into the phone and check the head fits the
   cavity and the cable bends out of the rear slot. Adjust `cav_x`, `plug_w`,
   `cav_below`, `slot_w`.

## Using it

1. Plug the cable into the phone (cable pointing down, screen towards you, notch left).
   If this cable points up instead, it still fits (the cavity is open full height), but
   the cable will show above the cap: flip which end the cap is on or get the other angle.
2. Lower the phone into the pocket from above: the plug head slides down the open-top
   cavity in the right cap and the cable into the rear slot.
3. Route the cable back along the seam between the hopper lid and the cup tray, then
   down behind the machine. To take the phone out, lift it straight up.
