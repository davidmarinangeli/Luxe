// Twelve cups of pottery: six of bare or plainly glazed clay, six with a glaze that runs. Each has an outline and a skin: what colour the clay
// is at a place on its wall. The skin is worked out dot by dot once per cup, lit like the rest of the scene, and then bent around the cup.
type Ctx = CanvasRenderingContext2D;
type RGB = [number, number, number];
type Size = Record<'cup' | 'mug' | 'tall' | 'tumbler', [number, number]>;

export const POTS = ['terracotta', 'ribbed', 'speckled', 'fluted', 'twotone', 'dipped', 'dusk', 'bubble', 'lagoon', 'drip', 'mint', 'celadon'] as const;
export type Pot = (typeof POTS)[number];

const clamp = (v: number, a = 0, b = 1) => (v < a ? a : v > b ? b : v), ss = (a: number, b: number, v: number) => { const t = clamp((v - a) / (b - a)); return t * t * (3 - 2 * t); };
const hex = (s: string): RGB => [parseInt(s.slice(1, 3), 16), parseInt(s.slice(3, 5), 16), parseInt(s.slice(5, 7), 16)];
const mix = (a: RGB, b: RGB, t: number): RGB => { const k = clamp(t); return [a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k]; };
const lit = (a: RGB, k: number): RGB => [a[0] * k, a[1] * k, a[2] * k];
/** The same number for the same place, on every device: no random skins. */
const hash = (x: number, y: number) => { let n = Math.imul(x | 0, 374761393) + Math.imul(y | 0, 668265263); n = Math.imul(n ^ (n >>> 13), 1274126177); return ((n ^ (n >>> 16)) >>> 0) / 4294967295; };
function noise(x: number, y: number) { const i = Math.floor(x), j = Math.floor(y), a = x - i, b = y - j, u = a * a * (3 - 2 * a), v = b * b * (3 - 2 * b), p = hash(i, j), q = hash(i, j + 1); return (p + (hash(i + 1, j) - p) * u) * (1 - v) + (q + (hash(i + 1, j + 1) - q) * u) * v; }
const cloud = (x: number, y: number) => noise(x, y) * .55 + noise(x * 2.1 + 7, y * 2.1 + 3) * .3 + noise(x * 4.3 + 1, y * 4.3 + 9) * .15;
/** Round specks, [n] to a radian, each up to [r] of its square: 1 in the middle of one. */
function specks(a: number, u: number, n: number, r: number, some: number, seed: number) { const x = a * n + seed, y = u * n * 1.7 + seed, i = Math.floor(x), j = Math.floor(y); if (hash(i + 91, j + 17) > some) return 0; const q = r * (.35 + .65 * hash(i + 5, j + 53)), dx = x - i - .5 - (hash(i, j + 7) - .5) * (1 - 2 * q), dy = y - j - .5 - (hash(i + 3, j) - .5) * (1 - 2 * q); return 1 - ss(q * .65, q, Math.sqrt(dx * dx + dy * dy)); }

/** Narrower towards the foot, from [r] over it. */
const corner = (u: number, r: number) => (u <= 1 - r ? 0 : 1 - Math.sqrt(1 - Math.pow((u - 1 + r) / r * .86, 2)));
/** A glaze that ran: how far down it came at [a]; [drips] are the places where it ran further: [where, how wide, how far]. */
const run = (a: number, at: number, wave: number, drips: [number, number, number][] = []) => { let e = at + wave * (noise(a * 2.4 + 11, 3.3) - .5) * 2 + wave * .35 * (noise(a * 9 + 5, 8.1) - .5) * 2; for (const [w, b, l] of drips) e += b < .13 ? l * Math.pow(Math.max(0, 1 - Math.pow((a - w) / b, 2)), .42) : l * Math.exp(-Math.pow(Math.abs((a - w) / b), 3.4)); return e; };
/** The skin is made column by column: the two angles in use are kept. */
const kept = (f: (a: number) => number) => { let a0 = 9, v0 = 0, a1 = 9, v1 = 0; return (a: number) => { if (a === a0) return v0; if (a === a1) return v1; a1 = a0; v1 = v0; a0 = a; return (v0 = f(a)); }; };

interface Skin {
  size: Size; wall: number; deep: number; out: (u: number) => number;
  /** Colour at the angle [a] (0 in front, minus to the left) and the height [u] (0 rim, 1 foot). */
  tone: (a: number, u: number) => RGB;
  /** What stands out of the wall: read as slopes, so the light catches it. In halves of the width. */
  bump?: (a: number, u: number) => number;
  /** 0 bare clay to 1 wet glaze, at a place. */
  gloss: (a: number, u: number) => number;
  rim: [string, string]; inside: [string, string];
  /** The handle: where it leaves and meets the wall, how thick, and its colours from top to bottom. */
  handle?: { a: number; b: number; thick: number; tones: [number, string][] };
}
const LOW: Size = { cup: [.92, 1.12], mug: [.92, 1], tall: [.88, .92], tumbler: [.9, .9] }, BEAKER: Size = { cup: [1, 1.02], mug: [1, .88], tall: [.98, .72], tumbler: [.98, .76] }, HIGH: Size = { cup: [1.1, .86], mug: [1.12, .76], tall: [1.04, .66], tumbler: [1.04, .68] };
const C = Object.fromEntries(Object.entries({ ochreA: '#a87440', ochreB: '#c99560', bark: '#5b3826', cream: '#ece2c6', chalk: '#e2dcd2', sand: '#c6a783', bone: '#ebe4d6', ash: '#86817b', cocoa: '#80594e', wheat: '#cfb183', coal: '#2c2a29', snow: '#f3f0ed',
  amber: '#c08a68', rose: '#cc7f9f', lilac: '#bda6cc', sky: '#9ab4e0', deep: '#8597d8', plum: '#a368a8', pink: '#dc93b8', blush: '#eedbe5', tan: '#dcbf9f', sage: '#bfdcc6', sea: '#74c6cc', mist: '#b5cbe0', foam: '#8fe0c4', ice: '#c1e3ee',
  coral: '#cf8480', mint: '#c3e4cd', butter: '#f6e9c4', peony: '#e2919a', leaf: '#8bbf9b', moss: '#6fa985', honey: '#e3c47c', white: '#ffffff', night: '#1c1512' }).map(([k, v]) => [k, hex(v)])) as Record<string, RGB>;

/** A glaze over a base, with the seam between them: [seam] is its colour, [w] its width. */
function over(a: number, u: number, edge: number, glaze: RGB, base: RGB, seam: RGB, w: number): RGB { const d = edge - u; return d > 0 ? mix(seam, glaze, ss(0, w, d)) : mix(seam, base, ss(0, .006, -d)); }
/** The glaze stands a little proud of the clay, thickest where it stopped. */
const lip = (edge: number, u: number) => .016 * ss(0, .035, edge - u) - .008 * ss(.035, .14, edge - u);
/** Streaks that ran down: long upright strokes. */
const streak = (a: number, u: number, n: number) => noise(a * n + 40, u * 3.4) * .6 + noise(a * n * 2.7, u * 7 + 20) * .4;

const keep = <T extends string>(o: Record<T, (a: number) => number>) => { for (const k in o) o[k] = kept(o[k]); return o; };
const E = keep({
  speckled: (a) => run(a, .6, .018), dipped: (a) => .74 - .03 * Math.sin(a + .5), dusk: (a) => run(a, .62, .022),
  bubble: (a) => run(a, .5, .02) + .016 * (noise(a * 26, 2) - .5), lagoon: (a) => run(a, .53, .02, [[.62, .1, .05], [-.7, .07, .025]]) + .03 * (noise(a * 21, 5) - .5),
  drip: (a) => run(a, .6, .05, [[-.1, .115, .22], [-.66, .2, .1], [.36, .15, .07], [1, .09, .1]]), mint: (a) => run(a, .55, .03, [[-.28, .2, .13]]), celadon: (a) => run(a, .62, .02, [[-.3, .3, .05]]),
});
const bubbles = (u: number) => (u < .14 ? 1 - .085 * ss(.02, .14, u) : .915 + .085 * Math.pow(Math.abs(Math.sin(Math.PI * (u - .14) / .2867)), .62)) - .34 * corner(u, .1);

const SKINS: Record<Pot, Skin> = {
  terracotta: { size: BEAKER, wall: .075, deep: .19, out: (u) => 1 - .25 * u - .1 * corner(u, .06), gloss: () => .08, rim: ['#cf9a63', '#7c4f25'], inside: ['#5d3a1c', '#a87440'],
    tone: (a, u) => { let c = mix(C.ochreA, C.ochreB, cloud(a * 2.2, u * 3) * 1.5 - .25); c = lit(c, .86 + .28 * noise(a * 75, u * 80)); c = mix(c, C.butter, specks(a, u, 26, .3, .35, 3) * .6); return mix(c, C.bark, specks(a, u, 17, .22, .3, 9) * .6 + .5 * (1 - ss(.0, .05, u))); }, bump: (a, u) => .006 * noise(a * 40, u * 40) },
  ribbed: { size: { cup: [.88, 1.3], mug: [.86, 1.14], tall: [.82, 1.04], tumbler: [.84, 1.04] }, wall: .06, deep: .19, out: (u) => (u > .945 ? .56 : 1 - .06 * ss(0, .1, u) - .05 * u - .36 * Math.pow(u, 3)), gloss: () => .7, rim: ['#8a583a', '#4a2a1b'], inside: ['#a3987c', '#e6dcc0'],
    tone: (a, u) => { const c = mix(mix(C.cream, C.sand, .3 * cloud(a * 3, u * 4)), C.bark, specks(a, u, 13, .16, .4, 4) * .8); return mix(c, C.bark, Math.max(1 - ss(.02, .045, u + .012 * noise(a * 8, 1)), ss(.94, .95, u)) * .92); }, bump: (_, u) => .014 * Math.sin(u * 58) * ss(.13, .2, u) * (1 - ss(.66, .8, u)),
    handle: { a: .12, b: .7, thick: .085, tones: [[0, '#6b4029'], [.12, '#e8dec2'], [.8, '#d8cba9'], [1, '#6b4029']] } },
  speckled: { size: LOW, wall: .07, deep: .19, out: (u) => 1 + .02 * Math.sin(Math.PI * u) - .7 * corner(u, .46), gloss: () => .65, rim: ['#a98766', '#6f5039'], inside: ['#8b8176', '#d6cfc3'],
    tone: (a, u) => { const e = E.speckled(a); let g = mix(C.chalk, C.sand, .18 * cloud(a * 4, u * 4)); g = mix(g, C.bark, Math.max(specks(a, u, 11, .24, .6, 2), specks(a, u, 24, .24, .5, 8) * .85, specks(a, u, 6, .15, .5, 5))); return mix(over(a, u, e, g, lit(C.sand, .94 + .12 * noise(a * 30, u * 30)), mix(C.sand, C.chalk, .4), .02), C.bark, .55 * (1 - ss(.012, .03, u))); }, bump: (a, u) => lip(E.speckled(a), u) * .4,
    handle: { a: .14, b: .68, thick: .1, tones: [[0, '#d9d2c6'], [.55, '#cfc5b6'], [.75, '#c4a582'], [1, '#b0906d']] } },
  fluted: { size: { ...BEAKER, cup: [.98, 1.1] }, wall: .065, deep: .18, out: (u) => 1 - .17 * u - .12 * corner(u, .07), gloss: () => .45, rim: ['#b58e6b', '#7c573c'], inside: ['#8f8677', '#ddd5c6'],
    tone: (a, u) => { const f = .5 + .5 * Math.cos(a * 25), on = ss(.05, .09, u) * (1 - ss(.92, .95, u)); let c = mix(C.bone, C.sand, .22 * cloud(a * 4, u * 5)); c = lit(c, 1 - .2 * on * (1 - ss(.0, .5, f))); c = mix(c, C.sand, .35 * on * ss(.86, 1, f)); return mix(mix(c, C.bark, specks(a, u, 12, .15, .3, 6) * .75), C.bark, .6 * (1 - ss(.012, .035, u))); },
    bump: (a, u) => .016 * Math.pow(.5 + .5 * Math.cos(a * 25), .6) * ss(.05, .09, u) * (1 - ss(.92, .95, u)) },
  twotone: { size: { ...BEAKER, cup: [1.04, .92] }, wall: .08, deep: .18, out: (u) => 1 + .015 * Math.sin(Math.PI * u) - .3 * corner(u, .13), gloss: (_, u) => (u < .52 ? .06 : .18), rim: ['#9d9891', '#5a5651'], inside: ['#3f3c39', '#7d7872'],
    tone: (a, u) => { let g = lit(C.ash, .8 + .4 * noise(a * 60, u * 62)); g = mix(mix(g, C.night, specks(a, u, 30, .34, .5, 3) * .6), C.chalk, specks(a, u, 34, .3, .3, 12) * .55); const b = lit(mix(C.cocoa, C.coral, .16 * cloud(a * 3, u * 6)), .94 + .12 * noise(a * 50, u * 55)); return mix(g, b, ss(.515, .53, u + .006 * noise(a * 12, 4))); }, bump: (_, u) => -.01 * Math.exp(-Math.pow((u - .522) / .012, 2)) },
  dipped: { size: BEAKER, wall: .065, deep: .18, out: (u) => 1 - .05 * u + .012 * Math.sin(u * 27 + 1) * ss(.05, .15, u) * (1 - ss(.62, .72, u)) - .62 * corner(u, .34), gloss: (a, u) => (u < E.dipped(a) ? .75 : .12), rim: ['#8d7455', '#43372b'], inside: ['#6f5b3d', '#c0a274'],
    tone: (a, u) => { let g = mix(C.wheat, C.ochreB, .5 * cloud(a * 1.6, u * 9)); g = mix(g, C.bark, specks(a, u, 15, .15, .35, 7) * .7); return over(a, u, E.dipped(a), mix(g, C.coal, .75 * (1 - ss(.01, .032, u))), lit(C.coal, .86 + .3 * noise(a * 55, u * 60)), mix(C.wheat, C.coal, .45), .014); }, bump: (_, u) => .02 * Math.sin(u * 27 + 1) * ss(.05, .15, u) * (1 - ss(.62, .72, u)) },
  dusk: { size: LOW, wall: .075, deep: .2, out: (u) => 1 + .01 * Math.sin(Math.PI * u) - .5 * corner(u, .4), gloss: (a, u) => (u < E.dusk(a) ? 1 : .22), rim: ['#d9a07a', '#94553a'], inside: ['#7d3270', '#c36aa6'],
    tone: (a, u) => { const k = streak(a, u, 30), t = u + (k - .5) * .2; let g = mix(C.amber, C.rose, ss(.02, .1, t)); g = mix(g, C.lilac, ss(.1, .26, t)); g = mix(g, C.sky, ss(.2, .42, t)); g = mix(g, C.deep, ss(.46, .64, t)); g = lit(g, .93 + .16 * noise(a * 44, u * 26)); return over(a, u, E.dusk(a), g, lit(C.snow, .985 + .03 * noise(a * 50, u * 50)), C.plum, .02); }, bump: (a, u) => lip(E.dusk(a), u),
    handle: { a: .16, b: .66, thick: .115, tones: [[0, '#b9698f'], [.22, '#9a8fd6'], [.5, '#86a0e0'], [.72, '#a87bb4'], [.76, '#efebe8'], [1, '#dcd7d3']] } },
  bubble: { size: HIGH, wall: .07, deep: .19, out: bubbles, gloss: () => 1, rim: ['#eab596', '#b9705a'], inside: ['#8e2f7e', '#d777b4'],
    tone: (a, u) => { const k = streak(a, u, 34), dip = Math.exp(-Math.pow((u - .16) / .035, 2)); let g = mix(C.amber, C.pink, ss(.01, .05, u + (k - .5) * .02)); g = mix(g, C.plum, (.5 * ss(.56, .8, k) + .55 * dip * k) * ss(.02, .1, u)); g = mix(g, C.blush, .45 * ss(.24, .46, u + (k - .5) * .16)); return over(a, u, E.bubble(a), g, mix(C.blush, C.snow, .25 + .3 * cloud(a * 2, u * 4)), C.rose, .02); }, bump: (a, u) => lip(E.bubble(a), u) * .7 },
  lagoon: { size: HIGH, wall: .07, deep: .19, out: bubbles, gloss: () => 1, rim: ['#ead3b8', '#b89878'], inside: ['#2d9aa2', '#a6dccd'],
    tone: (a, u) => { const k = streak(a, u, 30), t = u + (k - .5) * .14; let g = mix(C.tan, C.sage, ss(.008, .04, u)); g = mix(g, C.sea, ss(.12, .18, t)); g = mix(g, C.mist, ss(.24, .4, t)); g = mix(g, C.honey, .5 * ss(.7, .86, k) * ss(.18, .26, u)); g = mix(g, C.foam, ss(.43, .5, t)); return over(a, u, E.lagoon(a), g, mix(C.ice, C.mist, .3 * cloud(a * 2, u * 5)), mix(C.foam, C.sea, .5), .018); }, bump: (a, u) => lip(E.lagoon(a), u) },
  drip: { size: { ...LOW, cup: [.96, 1.08] }, wall: .07, deep: .2, out: (u) => 1 + .01 * Math.sin(Math.PI * u) - .46 * corner(u, .36), gloss: (a, u) => (u < E.drip(a) ? 1 : .3), rim: ['#e2996c', '#a2552f'], inside: ['#6a2a68', '#b7609e'],
    tone: (a, u) => { const k = streak(a, u, 24), e = E.drip(a), t = u + (k - .5) * .3; let g = mix(C.amber, C.coral, .8 * ss(.02, .08, u)); g = mix(g, C.lilac, .85 * ss(.08, .28, t)); g = mix(g, C.sky, .85 * ss(.38, .62, cloud(a * 5 + 3, u * 4)) * ss(.14, .36, t)); g = mix(g, C.plum, .5 * ss(.66, .85, k) * ss(.3, .55, u)); g = mix(g, C.sky, .6 * ss(.07, .02, e - u)); return over(a, u, e, g, C.snow, mix(C.plum, C.coral, .45), .016); }, bump: (a, u) => lip(E.drip(a), u) * 1.6 },
  mint: { size: { ...LOW, cup: [.94, 1.08] }, wall: .085, deep: .2, out: (u) => 1 + .014 * Math.sin(u * 7) - .58 * corner(u, .44), gloss: (a, u) => (u < E.mint(a) ? .95 : .1), rim: ['#f2f3dc', '#a9cdb2'], inside: ['#6fb893', '#c3ead0'],
    tone: (a, u) => { const e = E.mint(a), d = e - u, g = mix(C.mint, C.sage, .7 * cloud(a * 1.8, u * 3)); let c = mix(C.butter, g, ss(.0, .07, d)); if (d < 0) c = mix(C.white, lit(C.peony, .94 + .12 * noise(a * 60, u * 62)), ss(0, .055, -d + .03 * (noise(a * 46, u * 50) - .5))); return c; }, bump: (a, u) => lip(E.mint(a), u) * .8 },
  celadon: { size: { ...LOW, cup: [.94, 1.08] }, wall: .085, deep: .2, out: (u) => 1 - .012 * Math.sin(u * 7) - .56 * corner(u, .42), gloss: (a, u) => (u < E.celadon(a) ? 1 : .12), rim: ['#b9dcc0', '#5b9a76'], inside: ['#3f7d5c', '#8fc7a2'],
    tone: (a, u) => { const e = E.celadon(a), k = streak(a, u, 26); let g = mix(C.moss, C.leaf, ss(.0, .16, u + (k - .5) * .12)); g = mix(g, C.sage, .5 * cloud(a * 2, u * 3) * ss(.1, .4, u)); g = mix(g, C.honey, .5 * ss(.14, .03, e - u) * noise(a * 3 + 2, 6)); return over(a, u, e, g, lit(C.snow, .96 + .05 * noise(a * 60, u * 60)), C.honey, .035); }, bump: (a, u) => lip(E.celadon(a), u) },
};
const isPot = (k: string): k is Pot => k in SKINS;
export const potLook = (k: string) => (isPot(k) ? SKINS[k] : null);

/** The wall laid flat: across, what is seen from the front (the sine of the angle), down, from rim to foot. Made once for each [size]: lists, the first screen, a cup up close. */
const flat = new Map<string, HTMLCanvasElement>();
export function skinOf(k: Pot, size: 0 | 1 | 2) {
  const key = k + size, had = flat.get(key); if (had) return had;
  const s = SKINS[k], W = [96, 200, 380][size], H = [92, 190, 360][size], c = document.createElement('canvas'); c.width = W; c.height = H;
  const x = c.getContext('2d')!, im = x.createImageData(W, H), d = im.data, tall = 2 / s.size.cup[1], e = [.014, .008, .004][size], bump = s.bump ?? (() => 0);
  const slope = Array.from({ length: H }, (_, j) => { const u = (j + .5) / H; return (s.out(Math.min(1, u + .006)) - s.out(Math.max(0, u - .006))) / (Math.min(1, u + .006) - Math.max(0, u - .006)) / tall; });
  // the light: a window up on the left, a weaker one on the right
  const lx = -.5, ly = -.42, lz = .76, hl = Math.hypot(lx, ly, lz + 1), hx = lx / hl, hy = ly / hl, hz = (lz + 1) / hl;
  for (let i = 0; i < W; i++) {
    const q = (i + .5) / W * 2 - 1, a = Math.asin(q), ca = Math.sqrt(1 - q * q);
    for (let j = 0; j < H; j++) {
      const u = (j + .5) / H, b0 = bump(a, u), bu = (bump(a, u + e) - b0) / e / tall, ba = (bump(a + e, u) - b0) / e, [r, g, b] = s.tone(a, u), gl = s.gloss(a, u);
      let nx = q - ba * ca, ny = -(clamp(slope[j], -1.6, 1.6) + bu), nz = ca + ba * q; const n = Math.hypot(nx, ny, nz); nx /= n; ny /= n; nz /= n;
      const face = nx * lx + ny * ly + nz * lz, side = Math.max(0, nx * .9 - ny * .1 + nz * .1), light = Math.min(1, .4 + .66 * ss(-.35, 1, face) + .1 * side * side - .16 * Math.pow(1 - ca, 3)), shine = nx * hx + ny * hy + nz * hz;
      const spark = gl * (.34 * ss(.94, .992, shine) * (.7 + .3 * noise(a * 3, u * 5)) + .2 * Math.pow(Math.max(0, shine), 12) + .16 * ss(.93, 1, side)), o = (j * W + i) * 4;
      d[o] = r * light + 255 * spark; d[o + 1] = g * Math.pow(light, 1.05) + 253 * spark; d[o + 2] = b * Math.pow(light, 1.12) + 250 * spark; d[o + 3] = 255;
    }
  }
  x.putImageData(im, 0, 0); flat.set(key, c); return c;
}

/** Bends the skin around a cup whose rim is at [top]: first every column sinks as the front of a round thing does, then every row takes the cup's width. */
const mid = { a: null as HTMLCanvasElement | null, b: null as HTMLCanvasElement | null, key: '' };
export function wrap(c: Ctx, k: Pot, f: { x: number; top: number; h: number; half: number; ry: number; bend: number; at: (u: number) => number; key: string }) {
  const r = Math.min(3, Math.max(1, c.getTransform().a)), wide = f.half * 1.12, W = Math.ceil(wide * 2 * r), H = Math.ceil((f.h + f.ry) * r), key = f.key && `${k}|${f.key}|${r}|${W}|${H}`;
  mid.a ??= document.createElement('canvas'); mid.b ??= document.createElement('canvas');
  if (!key || mid.key !== key) {
    const skin = skinOf(k, f.h * r > 240 ? 2 : f.h * r > 112 ? 1 : 0), A = mid.a, B = mid.b; [A, B].forEach((q) => { q.width = W; q.height = H; }); mid.key = key;
    const p = A.getContext('2d')!, q = B.getContext('2d')!, n = Math.min(120, Math.ceil(W / 3)), body = (f.h - f.bend) * r;
    for (let i = 0; i < n; i++) { const m = (i + .5) / n * 2 - 1, z = Math.sqrt(1 - m * m), y0 = f.ry * r * z, y1 = body + f.bend * r * z; p.drawImage(skin, i / n * skin.width, 0, skin.width / n, skin.height, Math.floor(i / n * W), y0, Math.ceil(W / n) + 1, y1 - y0); }
    const step = Math.max(2, Math.round(r * 1.5));
    for (let y = 0; y < H; y += step) { const g = f.at(clamp((y + step / 2) / body)) * r; q.drawImage(A, 0, y, W, step, W / 2 - g - .7, y, g * 2 + 1.4, step); }
  }
  c.drawImage(mid.b, 0, 0, W, H, f.x - W / r / 2, f.top, W / r, H / r);
}
