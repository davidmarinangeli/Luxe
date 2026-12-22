"""The scale guide's clips, modelled and rendered in Blender (Cycles): the portafilter empty, the portafilter full,
the cup, milk poured on the scale. Usage: python scene.py <empty|full|cup|pour> <outdir> [first last] (needs `pip install bpy`)."""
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


def brushed(name, color, rough):
    """Steel with fine streaks, like the machine's front."""
    m = mat(name, color, 1, rough)
    t = m.node_tree
    co, mp, no = (t.nodes.new(x) for x in ("ShaderNodeTexCoord", "ShaderNodeMapping", "ShaderNodeTexNoise"))
    mp.inputs["Scale"].default_value = (2, 160, 160)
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
COFFEE = mat("coffee", (.07, .028, .012), 0, .9)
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
def portafilter(full):
    parts = [
        lathe([(0, 0), (.40, 0), (.44, .03), (.46, .14), (.60, .20), (.62, .24), (.62, .55), (.66, .57), (.66, .64), (.62, .66),
               (.565, .66), (.55, .63), (.545, .34), (.50, .28), (0, .28)], STEEL, bevel=.008),
        tube([(.55, 0, .42), (.8, 0, .43), (.95, 0, .44)], .1, STEEL),
        tube([(.93, 0, .44), (1.1, 0, .445), (1.6, 0, .44), (2.2, 0, .41), (2.32, 0, .40)], .15, BLACK, [.86, 1, 1.08, 1.12, .9]),
        tube([(2.30, 0, .40), (2.36, 0, .397)], .115, STEEL),
    ]
    for a in (100, 260):
        lug = slab(.16, .3, .07, .03, .47, STEEL, .01)
        lug.location = (.66 * math.cos(math.radians(a)), .66 * math.sin(math.radians(a)), 0)
        lug.rotation_euler.z = math.radians(a)
        parts.append(lug)
    if full:
        bed = lathe([(.545, .52)] + [(.53 * (1 - i / 14), .53 + .12 * math.sin(i / 14 * math.pi / 2)) for i in range(14)] + [(.001, .65)], COFFEE)
        t = bpy.data.textures.new("grain", "CLOUDS")
        t.noise_scale = .035
        bed.modifiers.new("s", "SUBSURF").render_levels = 2
        d = bed.modifiers.new("d", "DISPLACE")
        d.texture, d.strength = t, .05
        parts.append(bed)
    g = group(parts)
    g.rotation_euler.z = math.radians(-32)
    return g


def cup():
    return group([
        lathe([(0, 0), (.30, 0), (.33, .03), (.34, .07), (.47, .30), (.53, .62), (.545, .78), (.53, .795), (.51, .78), (.49, .6),
               (.43, .32), (.30, .12), (0, .10)], CERAMIC),
        tube([(.50, 0, .66), (.74, 0, .70), (.82, 0, .48), (.66, 0, .28), (.44, 0, .27)], .05, CERAMIC),
    ])


def jug():
    return group([
        lathe([(0, 0), (.58, 0), (.63, .04), (.64, .3), (.60, .7), (.52, 1.02), (.55, 1.2), (.535, 1.21), (.50, 1.02), (.58, .7),
               (.615, .3), (.60, .06), (0, .05)], STEEL),
        tube([(.53, 0, 1.02), (.92, 0, 1.08), (1.0, 0, .7), (.9, 0, .32), (.62, 0, .3)], .055, STEEL),
    ])


def ease(t):
    t = max(0.0, min(1.0, t))
    return t * t * (3 - 2 * t)


thing = {"empty": lambda: portafilter(False), "full": lambda: portafilter(True), "cup": cup, "pour": jug}[CLIP]()
stream = level = None
if CLIP == "pour":
    thing.rotation_euler.z = math.radians(-28)
    stream = tube([(0, 0, 0), (0, 0, 3.4)], .045, MILK)
    level = lathe([(.001, 0), (.595, 0)], MILK)
FINAL = {"empty": 512.4, "full": 521.3, "cup": 214.0, "pour": 120.0}[CLIP]


def pose(f):
    """Comes down (0-16), lands, the number runs up and settles (16-28), rests, then lifts for the loop (54-64)."""
    if CLIP == "pour":
        thing.location = (0, .25, TOP)
        k = ease((f - 8) / 34)
        flowing = 6 <= f <= 42
        stream.hide_render = not flowing
        z = .10 + .62 * k
        level.hide_render = f < 8
        level.scale = (.98, .98, 1)
        level.location = (0, .25, TOP + z)
        # The stream falls from above the frame to the milk's surface.
        head = 1 if f > 8 else (f - 5) / 3
        tail = 1 if f < 40 else (43 - f) / 3
        stream.location = (0, .25, TOP + z + (1 - head) * 3)
        stream.scale = (tail, tail, 1)
        v = FINAL * k if f < 56 else FINAL * (1 - ease((f - 56) / 7))
        if f >= 56:
            level.location.z = TOP + .10 + .62 * (1 - ease((f - 56) / 7))
    else:
        down = ease(f / 15)
        up = ease((f - 53) / 10)
        off = max(1 - down, up)
        thing.location = (0, .25, TOP + 2.6 * off ** 1.4)
        thing.rotation_euler.y = math.radians(-9) * off
        v = FINAL * ease((f - 14) / 9) if f < 54 else FINAL * (1 - ease((f - 54) / 4))
    num.body = f"{v:.1f}"
    # The number swells while it moves, like the app's.
    moving = {"pour": 8 < f < 42}.get(CLIP, 14 < f < 23)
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
cam.lens = 82
co = bpy.data.objects.new("c", cam)
co.location = (-2.6, -7.0, 5.6)
co.rotation_euler = (__import__("mathutils").Vector((.16, -.05, .62)) - co.location).to_track_quat("-Z", "Y").to_euler()
S.collection.objects.link(co)
S.camera = co

S.render.engine = "CYCLES"
S.cycles.samples, S.cycles.use_denoising, S.cycles.max_bounces = SAMPLES, True, 6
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
