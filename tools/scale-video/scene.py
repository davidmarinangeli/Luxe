"""The scale guide's clips, modelled and rendered in Blender (Cycles): the portafilter empty and full,
the cup empty and after the shot, milk poured on the scale. The portafilter (with basket and grinding funnel) and the milk jug are modelled
after Ninja's own photos of the ES601; its wordmark is left out. Usage: python scene.py <empty|full|cup|yield|pour|glass> <outdir> [first last] (needs `pip install bpy`)."""
import math
import os
import sys

import bpy

CLIP, OUT = sys.argv[1], sys.argv[2]
FPS, N = 20, 64
SIZE = int(os.environ.get("SIZE", 600))
SAMPLES = int(os.environ.get("SAMPLES", 40))
FONT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../app/src/main/res/font/plus_jakarta_sans.ttf")

bpy.ops.wm.read_factory_settings(use_empty=True)
S = bpy.context.scene


def mat(name, color, metal=0.0, rough=.4, **kw):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    b = m.node_tree.nodes["Principled BSDF"]
    b.inputs["Base Color"].default_value = (*color, 1)
    b.inputs["Metallic"].default_value = metal
    b.inputs["Roughness"].default_value = rough
    for k, v in kw.items():
        b.inputs[k.replace("_", " ")].default_value = v
    return m


def brushed(name, color, rough, scale=(2, 160, 160)):
    """Steel with fine streaks, like the machine's front. [scale]: small along the streak."""
    m = mat(name, color, 1, rough)
    t = m.node_tree
    co, mp, no = (t.nodes.new(x) for x in ("ShaderNodeTexCoord", "ShaderNodeMapping", "ShaderNodeTexNoise"))
    mp.inputs["Scale"].default_value = scale
    no.inputs["Scale"].default_value = 3
    bu = t.nodes.new("ShaderNodeBump")
    bu.inputs["Strength"].default_value = .05
    t.links.new(co.outputs["Object"], mp.inputs[0])
    t.links.new(mp.outputs[0], no.inputs["Vector"])
    t.links.new(no.outputs[0], bu.inputs["Height"])
    t.links.new(bu.outputs[0], t.nodes["Principled BSDF"].inputs["Normal"])
    return m


STEEL = mat("steel", (.72, .72, .73), 1, .16)
BRUSH = brushed("brushed", (.62, .63, .65), .3)
BLACK = mat("black", (.012, .012, .014), 0, .32, Coat_Weight=.4)
GLASSY = mat("panel", (.006, .006, .008), 0, .08, Coat_Weight=1.0)
CERAMIC = mat("ceramic", (.86, .84, .80), 0, .18, Coat_Weight=.6)
COFFEE = mat("coffee", (.12, .042, .014), 0, .9)
CHROME = mat("chrome", (.80, .80, .81), 1, .07)
JUGSTEEL = brushed("jugsteel", (.66, .66, .67), .27, (1.2, 1.2, 130))
SPUN = brushed("spun", (.74, .74, .75), .22, (90, 90, 90))
SATIN = mat("satin", (.010, .010, .012), 0, .38, Coat_Weight=.25)
CLEAR = mat("clear", (.93, .95, .97), 0, .05, Transmission_Weight=1.0, IOR=1.32)
ESPRESSO = mat("espresso", (.045, .016, .007), 0, .25)
CREMA = mat("crema", (.17, .055, .013), 0, .4)
MILK = mat("milk", (.93, .89, .82), 0, .22, Subsurface_Weight=.25)
LIT = mat("lit", (1, .62, .22), 0, .5)
LIT.node_tree.nodes["Principled BSDF"].inputs["Emission Color"].default_value = (1, .56, .17, 1)
LIT.node_tree.nodes["Principled BSDF"].inputs["Emission Strength"].default_value = 1.7


def finish(o, m, smooth=True, bevel=0.0):
    o.data.materials.append(m)
    if bevel:
        b = o.modifiers.new("b", "BEVEL")
        b.width, b.segments, b.limit_method = bevel, 5, "ANGLE"
    if smooth:
        for p in o.data.polygons:
            p.use_smooth = True
        o.modifiers.new("w", "WEIGHTED_NORMAL").keep_sharp = True
    return o


def slab(w, d, h, r, z, m, bevel, y=0.0):
    """A box with rounded corners seen from above."""
    pts = []
    for cx, cy, a0 in ((w / 2 - r, d / 2 - r, 0), (-w / 2 + r, d / 2 - r, 90), (-w / 2 + r, -d / 2 + r, 180), (w / 2 - r, -d / 2 + r, 270)):
        for i in range(13):
            a = math.radians(a0 + i * 7.5)
            pts.append((cx + r * math.cos(a), cy + r * math.sin(a) + y))
    n = len(pts)
    me = bpy.data.meshes.new("slab")
    me.from_pydata([(x, yy, z) for x, yy in pts] + [(x, yy, z + h) for x, yy in pts], [],
                   [tuple(range(n - 1, -1, -1)), tuple(range(n, 2 * n))] + [(i, (i + 1) % n, n + (i + 1) % n, n + i) for i in range(n)])
    o = bpy.data.objects.new("slab", me)
    S.collection.objects.link(o)
    return finish(o, m, bevel=bevel)


def lathe(profile, m, seg=96, bevel=0.0):
    """Turns (radius, height) points around the vertical axis."""
    v, f = [], []
    for r, z in profile:
        v += [(r * math.cos(2 * math.pi * i / seg), r * math.sin(2 * math.pi * i / seg), z) for i in range(seg)]
    for k in range(len(profile) - 1):
        for i in range(seg):
            j = (i + 1) % seg
            f.append((k * seg + i, k * seg + j, (k + 1) * seg + j, (k + 1) * seg + i))
    me = bpy.data.meshes.new("lathe")
    me.from_pydata(v, [], f)
    o = bpy.data.objects.new("lathe", me)
    S.collection.objects.link(o)
    return finish(o, m, bevel=bevel)


def tube(points, radius, m, taper=None):
    cu = bpy.data.curves.new("tube", "CURVE")
    cu.dimensions, cu.bevel_depth, cu.bevel_resolution, cu.use_fill_caps, cu.resolution_u = "3D", radius, 8, True, 24
    sp = cu.splines.new("NURBS")
    sp.points.add(len(points) - 1)
    for i, p in enumerate(points):
        sp.points[i].co = (*p, 1)
        sp.points[i].radius = taper[i] if taper else 1
    sp.use_endpoint_u, sp.order_u = True, 3
    o = bpy.data.objects.new("tube", cu)
    S.collection.objects.link(o)
    cu.materials.append(m)
    return o


def group(objs):
    e = bpy.data.objects.new("group", None)
    S.collection.objects.link(e)
    for o in objs:
        o.parent = e
    return e


# ---- the scale
TOP = .235
slab(2.5, 2.9, .13, .3, .03, BLACK, .03)
slab(2.5, 2.9, .07, .3, .165, BRUSH, .02)
slab(2.26, .56, .012, .12, TOP - .004, GLASSY, .004, y=-1.08)
for x in (-.9, .9):
    for y in (-1.1, 1.1):
        p = lathe([(0, 0), (.13, 0), (.13, .04), (0, .04)], BLACK)
        p.location = (x, y, 0)
font = bpy.data.fonts.load(FONT)
num = bpy.data.curves.new("num", "FONT")
num.font, num.size, num.align_x, num.align_y = font, .4, "RIGHT", "CENTER"
num.offset = .008
num.materials.append(LIT)
no = bpy.data.objects.new("num", num)
no.location = (.62, -1.08, TOP + .012)
S.collection.objects.link(no)
unit = bpy.data.curves.new("unit", "FONT")
unit.font, unit.size, unit.align_x, unit.align_y, unit.body = font, .24, "LEFT", "CENTER", "g"
unit.materials.append(LIT)
uo = bpy.data.objects.new("unit", unit)
uo.location = (.7, -1.11, TOP + .012)
S.collection.objects.link(uo)


# ---- what goes on it
def along(o, x, z):
    """Lays a lathed piece along the handle: its axis from vertical to +x, starting at (x, z)."""
    o.rotation_euler.y = math.pi / 2
    o.location = (x, 0, z)
    return o


def portafilter(full):
    """ES601: tall chrome cup with a groove round it, twin spouts, black-rimmed basket, clear funnel, satin handle that widens
    towards a chrome ring and a spun steel cap."""
    parts = [
        lathe([(0, .19), (.20, .19), (.34, .215), (.425, .28), (.455, .37), (.475, .60), (.462, .612), (.462, .632), (.478, .645),
               (.50, .93), (.515, .95), (.515, 1.01), (.46, 1.01), (.455, .95), (0, .95)], CHROME, bevel=.006),
        # The basket: black rim, steel wall going down.
        lathe([(.515, 1.012), (.545, 1.02), (.55, 1.05), (.54, 1.075), (.45, 1.075), (.44, 1.06)], BLACK, bevel=.006),
        lathe([(.445, 1.07), (.435, .75), (.40, .56), (0, .55)], STEEL),
        # Neck, handle, ring, cap.
        along(lathe([(.17, .40), (.125, .47), (.10, .56), (.105, .66), (.14, .74), (.143, .78)], CHROME), 0, .47),
        along(lathe([(.0, .775), (.135, .775), (.15, .80), (.158, 1.1), (.178, 1.7), (.198, 2.22), (.198, 2.26), (0, 2.26)], SATIN, bevel=.01), 0, .47),
        along(lathe([(.200, 2.255), (.207, 2.262), (.207, 2.33), (.196, 2.345), (.19, 2.345)], CHROME, bevel=.004), 0, .47),
        along(lathe([(.192, 2.343), (.18, 2.35), (0, 2.352)], SPUN), 0, .47),
    ]
    for side in (-1, 1):
        parts.append(tube([(0, 0, .25), (0, side * .13, .20), (0, side * .24, .15), (0, side * .285, .04), (0, side * .29, 0)], .075, CHROME, [1.2, 1.15, 1, .85, .8]))
    for a in (75, 195, 315):
        lug = slab(.13, .26, .06, .03, .955, CHROME, .01)
        t = math.radians(a)
        lug.location = (.53 * math.cos(t), .53 * math.sin(t), 0)
        lug.rotation_euler.z = t
        parts.append(lug)
    # The funnel: a clear wall with rings, and tabs at its foot.
    wall = [(.575, 1.06), (.60, 1.07), (.60, 1.12), (.572, 1.13), (.572, 1.20), (.592, 1.21), (.592, 1.235), (.572, 1.245), (.575, 1.33),
            (.595, 1.34), (.595, 1.365), (.577, 1.375), (.585, 1.50), (.60, 1.51), (.60, 1.545), (.565, 1.55), (.548, 1.50), (.535, 1.12), (.545, 1.06), (.575, 1.06)]
    parts.append(lathe(wall, CLEAR))
    for a in range(20, 380, 60):
        tab = slab(.09, .30, .05, .03, 1.055, CLEAR, .012)
        t = math.radians(a)
        tab.location = (.615 * math.cos(t), .615 * math.sin(t), 0)
        tab.rotation_euler.z = t
        parts.append(tab)
    if full:
        rows = 26
        bed = lathe([(.44, .90)] + [(.435 * (1 - i / rows), .93 + .17 * math.sin(i / rows * math.pi / 2)) for i in range(rows)] + [(.001, 1.10)], COFFEE)
        for scale, strength in ((.16, .05), (.035, .022)):
            t = bpy.data.textures.new("grain", "CLOUDS")
            t.noise_scale, t.noise_depth = scale, 4
            if scale == .16:
                bed.modifiers.new("s", "SUBSURF").render_levels = 2
            d = bed.modifiers.new("d", "DISPLACE")
            d.texture, d.strength, d.mid_level = t, strength, .5
        parts.append(bed)
    inner = group(parts)
    inner.rotation_euler.y = math.radians(5)  # the handle's weight: it leans on the plate's edge
    g = group([inner])
    g.rotation_euler.z = math.radians(-137)
    return g


def cup(full=False):
    parts = [
        lathe([(0, 0), (.30, 0), (.33, .03), (.34, .07), (.47, .30), (.53, .62), (.545, .78), (.53, .795), (.51, .78), (.49, .6),
               (.43, .32), (.30, .12), (0, .10)], CERAMIC),
        tube([(.50, 0, .66), (.74, 0, .70), (.82, 0, .48), (.66, 0, .28), (.44, 0, .27)], .05, CERAMIC),
    ]
    if full:
        parts.append(lathe([(.462, .50), (.44, .497), (.001, .495)], CREMA))
    return group(parts)


def jug():
    """ES601's milk jug: a straight brushed cylinder with grooves low down, a small pinched lip, and a fluted black bar for a handle."""
    H, R = 1.42, .60
    prof = [(0, 0), (.53, 0), (.545, .012), (.55, .05), (R - .01, .07), (R, .085)]
    for z in (.22, .38, .54):
        prof += [(R, z - .012), (R - .014, z - .006), (R - .014, z + .006), (R, z + .012)]
    prof += [(R, .8), (R, 1.1), (R, 1.25), (R, 1.34), (R, H - .004), (R - .008, H), (R - .02, H - .004), (R - .022, 1.34), (R - .022, 1.25), (R - .022, 1.0), (R - .022, .07), (0, .06)]
    body = lathe(prof, JUGSTEEL, seg=160)
    for v in body.data.vertices:  # the lip, opposite the handle
        x, y, z = v.co
        a = abs(math.atan2(y, -x))
        if z > 1.0 and a < .42 and math.hypot(x, y) > .5:
            k = (math.cos(a / .42 * math.pi) + 1) / 2 * ((z - 1.0) / .42) ** 2
            v.co.x -= .12 * k
            v.co.z += .035 * k
    X = R + .27
    flutes, n = 20, 160
    v, f = [], []
    for z in (.02, 1.30):
        for i in range(n):
            t = 2 * math.pi * i / n
            rr = .128 - .011 * (1 - abs(math.cos(t * flutes / 2)) ** .5)
            v.append((X + rr * math.cos(t), rr * math.sin(t), z))
    f = [(i, (i + 1) % n, n + (i + 1) % n, n + i) for i in range(n)] + [tuple(range(n - 1, -1, -1)), tuple(range(n, 2 * n))]
    me = bpy.data.meshes.new("bar")
    me.from_pydata(v, [], f)
    bar = bpy.data.objects.new("bar", me)
    S.collection.objects.link(bar)
    finish(bar, SATIN, smooth=False)
    ring = lathe([(0, 1.295), (.131, 1.295), (.134, 1.30), (.134, 1.35), (.126, 1.36), (.12, 1.36)], CHROME)
    cap = lathe([(.122, 1.359), (.115, 1.363), (0, 1.364)], SPUN)
    ring.location = cap.location = (X, 0, 0)
    arm = slab(.24, .13, .17, .03, 1.06, SATIN, .02)
    arm.location = (R + .10, 0, 0)
    return group([body, bar, ring, cap, arm])


def glass():
    """A tumbler with the espresso already in it: the milk goes on top."""
    wall = lathe([(0, 0), (.40, 0), (.43, .02), (.45, .10), (.53, 1.28), (.522, 1.30), (.505, 1.30), (.497, 1.28), (.425, .12), (.40, .09), (0, .085)], CLEAR)
    wall.visible_shadow = False  # else what is in the glass stays dark
    return group([
        wall,
        lathe([(0, .10), (.395, .10), (.418, .125), (.426, .24), (.433, .355), (.430, .36), (.42, .36), (0, .36)], ESPRESSO),
    ])


def ease(t):
    t = max(0.0, min(1.0, t))
    return t * t * (3 - 2 * t)


thing = {"empty": lambda: portafilter(False), "full": lambda: portafilter(True), "cup": cup, "yield": lambda: cup(True), "pour": jug, "glass": glass}[CLIP]()
stream = level = None
if CLIP in ("pour", "glass"):
    thing.rotation_euler.z = math.radians(-50)
    stream = tube([(0, 0, 0), (0, 0, 3.4)], .045, MILK)
    # In the glass the milk is seen from the side too, so there it is a body, stretched upwards.
    level = lathe([(.001, 0), (.577, 0)], MILK) if CLIP == "pour" else lathe([(0, 0), (.42, 0), (.430, .002), (.4335, .02), (.45, .5), (.470, .97), (.468, .99), (.455, 1), (.001, 1)], MILK)
LEVEL = .95  # how far up the jug the milk comes
FINAL = {"empty": 512.4, "full": 521.3, "cup": 214.0, "yield": 248.2, "pour": 120.0, "glass": 120.0}[CLIP]


AT = .34 if CLIP in ("empty", "full") else 0


def pose(f):
    """Comes down (0-16), lands, the number runs up and settles (16-28), rests, then lifts for the loop (54-64)."""
    if CLIP in ("pour", "glass"):
        thing.location = (0, .25, TOP)
        k = ease((f - 8) / 34)
        flowing = 6 <= f <= 42
        stream.hide_render = not flowing
        back = 1 - ease((f - 56) / 7)
        z = .10 + LEVEL * k * back if CLIP == "pour" else .361 + .58 * k * back
        level.hide_render = f < 8
        if CLIP == "pour":
            level.scale = (.98, .98, 1)
            level.location = (0, .25, TOP + z)
        else:
            level.scale = (1, 1, max(.001, z - .361))
            level.location = (0, .25, TOP + .361)
        # The stream falls from above the frame to the milk's surface.
        head = 1 if f > 8 else (f - 5) / 3
        tail = 1 if f < 40 else (43 - f) / 3
        stream.location = (0, .25, TOP + z + (1 - head) * 3)
        stream.scale = (tail, tail, 1)
        v = FINAL * k if f < 56 else FINAL * (1 - ease((f - 56) / 7))
    else:
        down = ease(f / 15)
        up = ease((f - 53) / 10)
        off = max(1 - down, up)
        thing.location = (AT, .25, TOP + 3.0 * off ** 1.4)
        thing.rotation_euler.y = math.radians(-9) * off
        v = FINAL * ease((f - 14) / 9) if f < 54 else FINAL * (1 - ease((f - 54) / 4))
    num.body = f"{v:.1f}"
    # The number swells while it moves, like the app's.
    moving = 8 < f < 42 if CLIP in ("pour", "glass") else 14 < f < 23
    s = 1.08 if moving else 1
    no.scale = (s, s, 1)


# ---- studio: dark, one warm rim, a big soft top light
floor = slab(60, 60, .01, 1, -.012, mat("floor", (.018, .020, .023), 0, .42), 0)
w = bpy.data.worlds.new("w")
S.world = w
w.use_nodes = True
w.node_tree.nodes["Background"].inputs[0].default_value = (.018, .021, .025, 1)


def area(loc, target, size, power, color, sy=None):
    li = bpy.data.lights.new("a", "AREA")
    li.energy, li.color, li.size = power, color, size
    if sy:
        li.shape, li.size_y = "RECTANGLE", sy
    o = bpy.data.objects.new("a", li)
    o.location = loc
    o.rotation_euler = (__import__("mathutils").Vector(target) - o.location).to_track_quat("-Z", "Y").to_euler()
    S.collection.objects.link(o)


area((-1.5, 1.5, 6), (0, 0, .3), 4, 330, (1, .97, .93), 2.4)
area((-5, -1.5, 3), (0, 0, .5), 1.2, 130, (.82, .9, 1), 4)
area((4.5, 3.5, 2.2), (0, 0, .5), 1.0, 150, (1, .66, .33), 3)
cam = bpy.data.cameras.new("c")
cam.lens = 74
co = bpy.data.objects.new("c", cam)
co.location = (-2.6, -7.0, 5.6)
co.rotation_euler = (__import__("mathutils").Vector((.20, -.05, .70)) - co.location).to_track_quat("-Z", "Y").to_euler()
S.collection.objects.link(co)
S.camera = co

S.render.engine = "CYCLES"
S.cycles.samples, S.cycles.use_denoising, S.cycles.max_bounces = SAMPLES, True, 10
S.cycles.transmission_bounces = 10
S.cycles.caustics_reflective = S.cycles.caustics_refractive = False
S.cycles.device = "CPU"
S.render.use_persistent_data = True
S.render.resolution_x = S.render.resolution_y = SIZE
S.view_settings.view_transform = "AgX"
S.view_settings.look = "AgX - Medium High Contrast"
S.view_settings.exposure = .35
S.render.image_settings.file_format = "PNG"
lo, hi = (int(sys.argv[3]), int(sys.argv[4])) if len(sys.argv) > 4 else (0, N - 1)
for f in range(lo, hi + 1):
    pose(f)
    bpy.context.view_layer.update()
    S.render.filepath = os.path.join(OUT, f"{CLIP}_{f:03d}.png")
    bpy.ops.render.render(write_still=True)
