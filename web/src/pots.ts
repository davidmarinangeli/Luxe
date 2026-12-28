// Twelve cups of pottery: six of bare or plainly glazed clay, six with a glaze that runs. Each has an outline here; what its wall looks like is
// worked out dot by dot on the graphics chip (potshader.ts), at the size it is drawn, and lit like the rest of the scene.
import { BAKE, DRAW, VERT } from './potshader';

type Ctx = CanvasRenderingContext2D;
type Size = Record<'cup' | 'mug' | 'tall' | 'tumbler', [number, number]>;

/** The order is the shader's: add new ones at the end. */
export const POTS = ['terracotta', 'ribbed', 'speckled', 'fluted', 'twotone', 'dipped', 'dusk', 'bubble', 'lagoon', 'drip', 'mint', 'celadon'] as const;
export type Pot = (typeof POTS)[number];

const ss = (a: number, b: number, v: number) => { const t = Math.min(1, Math.max(0, (v - a) / (b - a))); return t * t * (3 - 2 * t); };
/** Narrower towards the foot, from [r] over it. */
const corner = (u: number, r: number) => (u <= 1 - r ? 0 : 1 - Math.sqrt(1 - Math.pow((u - 1 + r) / r * .86, 2)));
const bubbles = (u: number) => (u < .14 ? 1 - .085 * ss(.02, .14, u) : .915 + .085 * Math.pow(Math.abs(Math.sin(Math.PI * (u - .14) / .2867)), .62)) - .34 * corner(u, .1);

interface Shape {
  size: Size; wall: number; deep: number; out: (u: number) => number;
  /** Over and under, for a browser without a graphics chip to ask. */
  plain: [string, string];
  /** The handle: where it leaves and meets the wall, and how thick. */
  handle?: { a: number; b: number; thick: number };
}
const LOW: Size = { cup: [.92, 1.12], mug: [.92, 1], tall: [.88, .92], tumbler: [.9, .9] }, BEAKER: Size = { cup: [1, 1.02], mug: [1, .88], tall: [.98, .72], tumbler: [.98, .76] }, HIGH: Size = { cup: [1.1, .86], mug: [1.12, .76], tall: [1.04, .66], tumbler: [1.04, .68] };
const SHAPES: Record<Pot, Shape> = {
  terracotta: { size: BEAKER, wall: .075, deep: .19, out: (u) => 1 - .25 * u - .1 * corner(u, .06), plain: ['#b98350', '#a87440'] },
  ribbed: { size: { cup: [.88, 1.3], mug: [.86, 1.14], tall: [.82, 1.04], tumbler: [.84, 1.04] }, wall: .06, deep: .19, out: (u) => (u > .945 ? .56 : 1 - .06 * ss(0, .1, u) - .05 * u - .36 * Math.pow(u, 3)), plain: ['#e6dbbe', '#d5c49f'], handle: { a: .12, b: .7, thick: .085 } },
  speckled: { size: LOW, wall: .07, deep: .19, out: (u) => 1 + .02 * Math.sin(Math.PI * u) - .7 * corner(u, .46), plain: ['#ddd6cb', '#c6a783'], handle: { a: .14, b: .68, thick: .1 } },
  fluted: { size: { ...BEAKER, cup: [.98, 1.1] }, wall: .065, deep: .18, out: (u) => 1 - .17 * u - .12 * corner(u, .07), plain: ['#e6dfd0', '#d8ccb8'] },
  twotone: { size: { ...BEAKER, cup: [1.04, .92] }, wall: .08, deep: .18, out: (u) => 1 + .015 * Math.sin(Math.PI * u) - .3 * corner(u, .13), plain: ['#86817b', '#80594e'] },
  dipped: { size: BEAKER, wall: .065, deep: .18, out: (u) => 1 - .05 * u + .012 * Math.sin(u * 27 + 1) * ss(.05, .15, u) * (1 - ss(.62, .72, u)) - .62 * corner(u, .34), plain: ['#cfb183', '#2c2a29'] },
  dusk: { size: LOW, wall: .075, deep: .2, out: (u) => 1 + .01 * Math.sin(Math.PI * u) - .5 * corner(u, .4), plain: ['#9aa6d8', '#f0eeec'], handle: { a: .16, b: .66, thick: .115 } },
  bubble: { size: HIGH, wall: .07, deep: .19, out: bubbles, plain: ['#d58fae', '#dcc2cf'] },
  lagoon: { size: HIGH, wall: .07, deep: .19, out: bubbles, plain: ['#a6d6dc', '#b7dbe5'] },
  drip: { size: { ...LOW, cup: [.96, 1.08] }, wall: .07, deep: .2, out: (u) => 1 + .01 * Math.sin(Math.PI * u) - .46 * corner(u, .36), plain: ['#a99ccb', '#f3f1ee'] },
  mint: { size: { ...LOW, cup: [.94, 1.08] }, wall: .085, deep: .2, out: (u) => 1 + .014 * Math.sin(u * 7) - .58 * corner(u, .44), plain: ['#bfe3cb', '#df8b95'] },
  celadon: { size: { ...LOW, cup: [.94, 1.08] }, wall: .085, deep: .2, out: (u) => 1 - .012 * Math.sin(u * 7) - .56 * corner(u, .42), plain: ['#92c0a0', '#f3f0ec'] },
};
const isPot = (k: string): k is Pot => k in SHAPES;
export const potLook = (k: string) => (isPot(k) ? SHAPES[k] : null);

/** The graphics chip, asked for once. Null where there is none: the cups are then plainly coloured. */
interface Tool { on: () => void; at: (n: string) => WebGLUniformLocation | null }
interface Skin { colour: WebGLTexture; lean: WebGLTexture; W: number; H: number }
interface Chip { gl: WebGL2RenderingContext; tool: (frag: string) => Tool | null; bakes: Map<Pot, Tool>; draw: Tool; out: Float32Array; skins: Map<string, Skin> }
let chip: Chip | null | undefined;
function start(): Chip | null {
  if (chip !== undefined) return chip;
  const cv = document.createElement('canvas'), gl = cv.getContext('webgl2', { antialias: false, depth: false, premultipliedAlpha: true, preserveDrawingBuffer: true });
  if (!gl) return (chip = null);
  const tool = (frag: string): Tool | null => {
    const pr = gl.createProgram()!, known = new Map<string, WebGLUniformLocation | null>();
    for (const [t, s] of [[gl.VERTEX_SHADER, VERT], [gl.FRAGMENT_SHADER, frag]] as const) { const sh = gl.createShader(t)!; gl.shaderSource(sh, s); gl.compileShader(sh); gl.attachShader(pr, sh); if (import.meta.env.DEV && !gl.getShaderParameter(sh, gl.COMPILE_STATUS)) console.error(gl.getShaderInfoLog(sh)); }
    gl.linkProgram(pr); return gl.getProgramParameter(pr, gl.LINK_STATUS) ? { on: () => gl.useProgram(pr), at: (n) => { if (!known.has(n)) known.set(n, gl.getUniformLocation(pr, n)); return known.get(n)!; } } : null;
  };
  const draw = tool(DRAW); if (!draw) return (chip = null);
  gl.activeTexture(gl.TEXTURE0); gl.bindTexture(gl.TEXTURE_2D, gl.createTexture());
  for (const p of [gl.TEXTURE_MIN_FILTER, gl.TEXTURE_MAG_FILTER]) gl.texParameteri(gl.TEXTURE_2D, p, gl.NEAREST);
  // taken away (a phone short of memory): asked for again at the next cup
  cv.addEventListener('webglcontextlost', () => { chip = undefined; });
  return (chip = { gl, tool, bakes: new Map(), draw, out: new Float32Array(128), skins: new Map() });
}

/** How much of a skin's height is the wall; the rest is the inside. */
const SPLIT = .74, WIDTHS = [768, 2048, 3072] as const;
/** The skin of a cup laid flat, [W] dots all the way round. Lists share the small ones; of the large ones the last few are kept. */
function skinOf({ gl, tool, bakes, skins }: Chip, k: Pot, W: number): Skin {
  const key = `${k}|${W}`, had = skins.get(key); if (had) { skins.delete(key); skins.set(key, had); return had; }
  const bake = bakes.get(k) ?? tool(BAKE(POTS.indexOf(k)))!, tall = 2 / SHAPES[k].size.cup[1], H = Math.round(W / 2 / Math.PI * tall / SPLIT), made = [0, 1].map(() => {
    const t = gl.createTexture()!; gl.activeTexture(gl.TEXTURE1); gl.bindTexture(gl.TEXTURE_2D, t); gl.texStorage2D(gl.TEXTURE_2D, W > 1000 ? 4 : 6, gl.RGBA8, W, H);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR_MIPMAP_LINEAR); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE); return t;
  }), fb = gl.createFramebuffer();
  gl.bindFramebuffer(gl.FRAMEBUFFER, fb); made.forEach((t, i) => gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.COLOR_ATTACHMENT0 + i, gl.TEXTURE_2D, t, 0)); gl.drawBuffers([gl.COLOR_ATTACHMENT0, gl.COLOR_ATTACHMENT1]);
  bake.on(); gl.disable(gl.SCISSOR_TEST); gl.viewport(0, 0, W, H);
  gl.uniform1f(bake.at('uTall'), tall); gl.uniform1f(bake.at('uPx'), 2 * Math.PI / W); gl.uniform2f(bake.at('uSize'), W, H); gl.uniform1f(bake.at('uSplit'), SPLIT);
  gl.drawArrays(gl.TRIANGLES, 0, 3); gl.bindFramebuffer(gl.FRAMEBUFFER, null); gl.deleteFramebuffer(fb); bakes.set(k, bake);
  made.forEach((t) => { gl.bindTexture(gl.TEXTURE_2D, t); gl.generateMipmap(gl.TEXTURE_2D); });
  const skin = { colour: made[0], lean: made[1], W, H }; skins.set(key, skin);
  const large = [...skins].filter(([, s]) => s.W > 1000); if (large.length > 5) { const [old, s] = large[0]; gl.deleteTexture(s.colour); gl.deleteTexture(s.lean); skins.delete(old); }
  return skin;
}
/** Makes the skin of a cup before it is needed, for one drawn [half] a rim wide in dots. */
export function warm(k: string, half: number) { const g = start(); if (g && isPot(k)) skinOf(g, k, widthFor(half)); }
const widthFor = (half: number) => WIDTHS.find((w) => w >= half * 5) ?? WIDTHS[2];

/** A cup as it stands: its rim's middle ([x], [top]), [half] the rim's width, [body] from rim to foot along the middle, [ry] and [bend] half the depths of rim and foot. */
export interface Stand { x: number; top: number; half: number; body: number; h: number; ry: number; bend: number; wall: number; at: (u: number) => number; spin?: number; fast?: boolean }
export interface Bow { from: [number, number][]; thick: number }

/** Paints one part of a cup, 0 wall, 1 inside, 2 rim, 3 handle, into the box ([x], [y], [w], [h]); the caller cuts it to its shape. */
export function paintPot(c: Ctx, k: Pot, part: 0 | 1 | 2 | 3, f: Stand, box: { x: number; y: number; w: number; h: number }, bow?: Bow) {
  const g = start(), m = c.getTransform(), r = Math.hypot(m.a, m.b) || 1, W = Math.max(1, Math.ceil(box.w * r)), H = Math.max(1, Math.ceil(box.h * r));
  if (!g) { const [a, b] = SHAPES[k].plain, q = c.createLinearGradient(0, f.top, 0, f.top + f.h); q.addColorStop(.6, part === 1 ? b : a); q.addColorStop(.62, part ? a : b); if (part !== 3) { c.fillStyle = q; c.fillRect(box.x, box.y, box.w, box.h); } return; }
  const { gl, draw: { at, on }, out } = g, skin = skinOf(g, k, widthFor(f.half * r)), cv = gl.canvas as HTMLCanvasElement;
  if (cv.width < W + 2 || cv.height < H + 2) { cv.width = Math.max(cv.width, W + 2); cv.height = Math.max(cv.height, H + 2); }
  on(); gl.viewport(0, 0, W, H); gl.enable(gl.SCISSOR_TEST); gl.scissor(0, 0, W + 2, H + 2); gl.clear(gl.COLOR_BUFFER_BIT);
  for (let i = 0; i < 128; i++) out[i] = f.at(i / 127) / f.half;
  gl.activeTexture(gl.TEXTURE1); gl.bindTexture(gl.TEXTURE_2D, skin.colour); gl.activeTexture(gl.TEXTURE2); gl.bindTexture(gl.TEXTURE_2D, skin.lean);
  gl.activeTexture(gl.TEXTURE0); gl.texImage2D(gl.TEXTURE_2D, 0, gl.R32F, 128, 1, 0, gl.RED, gl.FLOAT, out);
  const one = 1 / f.half, F = (n: string, v: number) => gl.uniform1f(at(n), v), I = (n: string, v: number) => gl.uniform1i(at(n), v);
  I('uSkin', 1); I('uLean', 2); F('uSplit', SPLIT); gl.uniform2f(at('uSize'), skin.W, skin.H);
  I('uKind', POTS.indexOf(k)); I('uPart', part); I('uMany', f.fast ? 1 : 2);
  F('uWin', part === 2 ? 11 : part === 1 ? 6 : 4.2); F('uTall', f.body * one); F('uHigh', f.h * one); F('uBend', f.bend * one); F('uDeep', f.ry * one); F('uWall', f.wall); F('uPx', one / r); F('uSpin', f.spin ?? 0);
  gl.uniform2f(at('uZero'), (f.x - box.x) * r, H - (f.top - box.y) * r);
  if (bow) { gl.uniform2fv(at('uH'), bow.from.flatMap(([x, y]) => [(x - f.x) * one, (y - f.top) * one])); F('uThick', bow.thick * one); }
  gl.drawArrays(gl.TRIANGLES, 0, 3);
  c.drawImage(cv, 0, cv.height - H, W, H, box.x, box.y, W / r, H / r);
}
