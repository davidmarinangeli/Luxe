// Luxe dock — shell A "twin caps"
// Holds a Xiaomi Mi A2 Lite (no case) in landscape on the stainless top edge of the
// Ninja Luxe Café Premier ES601EU control panel, centred on the logo.
// The right cap hides a right-angle micro-USB plug whose cable points DOWN.
//
// Units: mm. X = along the panel (phone length), Y = depth (0 = panel front face,
// +Y towards the back of the machine), Z = up (0 = panel top edge).
// One piece, prints upright on its flat bottom. See README.md for print notes.

/* [Phone] */
phone_len   = 149.3;   // Mi A2 Lite
phone_h     = 71.7;
phone_t     = 8.8;     // no case
clear       = 0.4;     // added to length and thickness of the pocket

/* [Machine] */
panel_depth = 17;      // stainless top edge, owner measured
panel_width = 235;     // owner measured (only used for the fit check)

/* [Shell] */
recline     = 12;      // degrees the phone leans back
wall        = 2.4;
base_t      = 3;       // flat plate that sits on the panel edge
chin_h      = 10;      // under the phone; sets how high the phone stands
lip_h       = 3;       // front lip over the long bezel (screen starts ~3.5 mm in)
lip_right   = 7;       // right cap covers this much of the front face (wide bezel side)
lip_left    = 2.5;     // left (notch) end: keep small, the screen is close to the edge
cap_w       = 15;      // how far each cap reaches past the phone's short edge
cap_h       = 44;      // cap height above the pocket floor
spine_h     = 40;      // back rest height above the chin bottom; runs cap to cap
r_outer     = 5;       // front-view corner rounding of caps and chin

/* [Plug] */
// Keple 90° micro-USB (TomTom cable), sizes scaled from the product photo using the
// 6.85 mm connector width: head 9 mm along the edge × 11.7 mm out from the phone,
// strain relief 8.4 mm long × 7.4 mm, cable 4.2 mm. VERIFY with calipers on arrival.
port_z      = 35.85;   // micro-USB centre above the phone's lower long edge (= phone_h/2)
plug_w      = 9;       // head size along the phone edge
plug_len    = 18;      // head + strain relief along the cable direction (9 + 8.4)
cav_x       = 12.5;    // cavity reach past the phone edge (head 11.7 + slack)
cav_below   = 6;       // cavity dips this far into the chin
slot_w      = 5;       // rear slot for the 4.2 mm cable

/* [Hook] */
hook        = true;    // lip that drops over the panel front so the shell can't slide back
hook_drop   = 3;
hook_t      = 2;
hook_w      = 120;

/* [Pads] */
pad_depth   = 0.6;     // recesses under the base for thin silicone strips
pad_len     = 40;
pad_wid     = 10;

$fn = 48;

// ---------------------------------------------------------------- derived
PL = phone_len + clear;            // pocket length
PT = phone_t + clear;              // pocket thickness
D  = PT + 2*wall;                  // shell depth (front to back)
W  = PL + 2*cap_w;                 // overall width
back_y = panel_depth - 0.5;        // shell back-bottom edge sits here
rise = D * sin(recline);           // front-bottom edge lifts this much when reclined

echo(str("Overall width ", W, " mm (panel ", panel_width, ")"));
echo(str("Shell depth ", D, " mm (panel edge ", panel_depth, ")"));
echo(str("Pocket floor above panel at the front: ", base_t + rise + chin_h, " mm"));
echo(str("Plug head bottom above pocket floor: ", port_z + plug_w/2 - plug_len,
         " mm (must be > ", -cav_below + 2, ")"));
echo(str("Colour-change Z for a steel-look base+chin: ", base_t + chin_h, " mm"));

assert(W <= panel_width, "Shell wider than the panel edge");
assert(D <= panel_depth, "Shell deeper than the panel edge");
assert(port_z + plug_w/2 - plug_len > -cav_below + 2, "Plug head too long for the cavity");

// ---------------------------------------------------------------- helpers
// box with the four edges parallel to Y rounded (rounded when seen from the front)
module rbox(sx, sy, sz, r) {
  rr = min(r, sx/2 - 0.01, sz/2 - 0.01);
  hull() for (i = [rr, sx - rr], k = [rr, sz - rr])
    translate([i, 0, k]) rotate([-90, 0, 0]) cylinder(r = rr, h = sy);
}

// recline about the shell's back-bottom edge, then seat it on the base
module seat() {
  translate([0, back_y, base_t])
    rotate([-recline, 0, 0])
      translate([0, -D, 0]) children();
}

// ---------------------------------------------------------------- solids (local frame:
// x centred on the phone, y = 0 front face of the shell, z = 0 bottom of the chin)
module chin()  { translate([-W/2, 0, 0]) rbox(W, D, chin_h, 3); }

module caps() {
  // right cap: from (pocket edge - lip_right) to the outer edge
  translate([PL/2 - lip_right, 0, 0]) rbox(cap_w + lip_right, D, chin_h + cap_h, r_outer);
  // left cap
  translate([-PL/2 - cap_w, 0, 0])   rbox(cap_w + lip_left, D, chin_h + cap_h, r_outer);
}

module front_lip() { translate([-PL/2, 0, 0]) cube([PL, wall, chin_h + lip_h]); }

module spine() {
  translate([-PL/2 - 1, D - wall, 0]) cube([PL + 2, wall, chin_h + spine_h]);
}

module body_local() { union() { chin(); caps(); front_lip(); spine(); } }

// ---------------------------------------------------------------- voids (local frame)
module pocket() { translate([-PL/2, wall, chin_h]) cube([PL, PT, 200]); }

module plug_cavity() {
  // open at the top so the phone lifts out with the plug still in it
  translate([PL/2 - 0.01, wall, chin_h - cav_below]) cube([cav_x, PT, 200]);
  // rear slot: the cable leaves backwards and slides up with the phone
  translate([PL/2 + cav_x/2 - slot_w/2, wall + PT - 0.5, chin_h - cav_below])
    cube([slot_w, wall + 2, 200]);
}

module voids_local() { pocket(); plug_cavity(); }

// ---------------------------------------------------------------- base
module base() {
  translate([-W/2, 0, 0]) rbox(W, back_y, base_t, 1.5);
  if (hook)
    hull() {
      translate([-hook_w/2, -hook_t, -hook_drop + 0.6]) cube([hook_w, hook_t, base_t + hook_drop - 0.6]);
      translate([-hook_w/2, -hook_t + 0.6, -hook_drop]) cube([hook_w, hook_t - 0.6, 0.6]);
    }
}

module pads() {
  for (sx = [-1, 1])
    translate([sx * 55 - pad_len/2, (back_y - pad_wid)/2, -0.01]) cube([pad_len, pad_wid, pad_depth]);
}

// ---------------------------------------------------------------- assembly
module shell_a() {
  difference() {
    union() {
      base();
      // fill the wedge between the flat base and the reclined chin
      hull() {
        translate([-W/2, 0, 0]) rbox(W, back_y, base_t, 1.5);
        seat() chin();
      }
      seat() body_local();
    }
    seat() voids_local();
    pads();
  }
}

// ---------------------------------------------------------------- parts
/* [Output] */
part = "shell";       // [shell, test_pocket, test_cap]
show_phone = false;   // ghost phone for previews (not exported)

module phone_ghost() {
  seat() translate([-phone_len/2, wall + clear/2, chin_h]) color("DimGray", 0.5)
    rbox(phone_len, phone_t, phone_h, 6);
}

// quick test prints: a 30 mm slice through the middle (pocket fit)
// and the right 36 mm (plug cap with cavity and rear slot)
module test_pocket() { intersection() { shell_a(); translate([-15, -10, -10]) cube([30, 60, 120]); } }
module test_cap()    { intersection() { shell_a(); translate([W/2 - 36, -10, -10]) cube([40, 60, 120]); } }

if (part == "shell") shell_a();
else if (part == "test_pocket") test_pocket();
else if (part == "test_cap") test_cap();
if (show_phone) %phone_ghost();
