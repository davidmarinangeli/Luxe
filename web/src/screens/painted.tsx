// The guide's pictures, painted with the light and metal of the brew scene (coffeescene.ts), so machine, cup and steps are
// one picture. They follow the sentence that is lit ([beat]), stay sharp on any screen and have a dark and a light room.
// PaintedStep.kt on the phone is the same drawing: change both.
import type { ComponentChildren } from 'preact';
import type { Art } from '../guidesteps';

type Stop = [number, string];
const Lin = ({ id, down, stops }: { id: string; down?: boolean; stops: Stop[] }) => (
  <linearGradient id={id} x1="0" y1="0" x2={down ? 0 : 1} y2={down ? 1 : 0}>{stops.map(([o, c]) => <stop offset={o} stop-color={c} />)}</linearGradient>
);
const Defs = () => (
  <defs>
    <Lin id="pm-body" stops={[[0, '#343a3f'], [.2, '#7f888e'], [.42, '#d3d8db'], [.62, '#9ba3a9'], [1, '#4a5157']]} />
    <Lin id="pm-lip" stops={[[0, '#50575d'], [.25, '#eef1f3'], [.55, '#a9b1b6'], [.8, '#f3f5f6'], [1, '#5b6268']]} />
    <Lin id="pm-chrome" stops={[[0, '#3b4247'], [.07, '#aab2b7'], [.16, '#f4f6f7'], [.27, '#c3cacd'], [.38, '#5a6268'], [.5, '#8b9398'], [.63, '#dfe3e5'], [.76, '#fafbfb'], [.86, '#8d959b'], [.94, '#4a5157'], [1, '#2b3135']]} />
    <Lin id="pm-panel" down stops={[[0, '#d9dde0'], [.5, '#b4bbbf'], [1, '#878f95']]} />
    <Lin id="pm-dark" stops={[[0, '#08090a'], [.3, '#3a4146'], [.5, '#1c2023'], [1, '#060708']]} />
    <Lin id="pm-grip" down stops={[[0, '#4b5257'], [.25, '#23282b'], [1, '#050607']]} />
    <Lin id="pm-rod" down stops={[[0, '#f3f5f6'], [.35, '#aab2b7'], [1, '#555d63']]} />
    <Lin id="pm-glass" down stops={[[0, '#1d2225'], [.4, '#0d0f11'], [1, '#050607']]} />
    <Lin id="pm-roll" down stops={[[0, 'rgba(0,0,0,.75)'], [.32, 'rgba(255,255,255,.12)'], [.62, 'rgba(0,0,0,0)'], [1, 'rgba(0,0,0,.8)']]} />
    <Lin id="pm-shade" down stops={[[0, 'rgba(0,0,0,.45)'], [.3, 'rgba(0,0,0,0)'], [1, 'rgba(0,0,0,.5)']]} />
    <Lin id="pm-ground" down stops={[[0, '#8a5630'], [1, '#3a1e0d']]} />
    <Lin id="pm-clear" stops={[[0, 'rgba(210,222,230,.5)'], [.14, 'rgba(210,222,230,.1)'], [.5, 'rgba(210,222,230,.04)'], [.86, 'rgba(210,222,230,.12)'], [1, 'rgba(210,222,230,.5)']]} />
    <radialGradient id="pm-glow"><stop offset="0" stop-color="#ffb14a" stop-opacity=".5" /><stop offset="1" stop-color="#ffb14a" stop-opacity="0" /></radialGradient>
    <radialGradient id="pm-drop"><stop offset="0" stop-color="#000" stop-opacity=".7" /><stop offset="1" stop-color="#000" stop-opacity="0" /></radialGradient>
  </defs>
);

/** Turned metal seen from the front: a disc whose light fans out from its middle. [k]: how far it has turned towards you, 1 facing you. */
function Turned({ x, y, r, k = 1 }: { x: number; y: number; r: number; k?: number }) {
  const fans = [20, 75, 130, 200, 255, 310], disc = (q: number, p: object) => (k === 1 ? <circle cx={x} cy={y} r={q} {...p} /> : <ellipse cx={x} cy={y} rx={q * k} ry={q} {...p} />);
  return (
    <g>
      {disc(r + 1.5, { fill: '#2c3236' })}{disc(r, { fill: '#b3bbc0' })}
      {fans.map((a, i) => { const p = (d: number) => `${x + Math.cos((a + d) * Math.PI / 180) * r * k} ${y + Math.sin((a + d) * Math.PI / 180) * r}`; return (k === 1 ? [22, 15, 8] : [15]).map((w) => <path d={`M${x} ${y}L${p(-w)}A${r * k} ${r} 0 0 1 ${p(w)}Z`} fill={i % 2 ? '#fff' : '#69727a'} opacity={(i % 2 ? .24 : .15) * (k === 1 ? 1 : 1.8)} />); })}
      {k === 1 && r > 30 ? [.35, .5, .65, .8, .92].map((q) => disc(r * q, { fill: 'none', stroke: '#4a5258', 'stroke-opacity': '.22' })) : null}
      {disc(r - .8, { fill: 'none', stroke: '#fff', 'stroke-opacity': '.55' })}
    </g>
  );
}

const Ring = ({ x, y, r }: { x: number; y: number; r: number }) => <><circle cx={x} cy={y} r={r * 1.9} fill="url(#pm-glow)" opacity=".55" /><circle class="ring" cx={x} cy={y} r={r} fill="none" stroke="#ffb14a" stroke-width="5" /></>;

const LCD = ['M3 0h14l-3 4H6z', 'M20 3v15l-4-3V7z', 'M20 22v15l-4-4v-8z', 'M3 40h14l-3-4H6z', 'M0 22v15l4-4v-8z', 'M0 3v15l4-3V7z', 'M3 20l3-2h8l3 2-3 2H6z'];
const SEG = ['1111110', '0110000', '1101101', '1111001', '0110011', '1011011', '1011111', '1110000', '1111111', '1111011'];
const Lcd = ({ n, x }: { n: number | null; x: number }) => <g transform={`translate(${x} 182) scale(1.05)`}>{(n == null ? '--' : String(n).padStart(2, '0')).split('').map((c, k) => <g transform={`translate(${k * 29})`}>{LCD.map((q, i) => <path d={q} fill="#f4f7f8" opacity={(c === '-' ? i === 6 : SEG[+c][i] === '1') ? 1 : .07} />)}</g>)}</g>;

const SPOTS: Partial<Record<Art, [number, number, number]>> = { panel: [197, 356, 44], select: [620, 365, 66], froth: [949, 356, 44], frothgo: [1044, 350, 46], size: [776, 356, 44], dots: [290, 356, 44], start: [620, 365, 66] };
/** The machine's front, its controls where they are on an ES601, closer on the one to touch. */
function Front({ at, dots, low, mine, rec }: { at: Art; dots: boolean; low: boolean; mine: number; rec: number | null }) {
  if (at === 'dots') dots = true;
  const [fx, fy, fr] = dots ? [290, 356, 44] : SPOTS[at]!, w = low ? 560 : 760, h = low ? 650 : 500;
  const left = Math.max(-20, Math.min(1260 - w, fx - w * (low ? .5 : .56))), lit = (a: Art) => (at === a || (a === 'select' && at === 'start') ? 1 : .5);
  return (
    <svg class="painted front" viewBox={`${left} ${fy - h * (low ? .58 : .5)} ${w} ${h}`} preserveAspectRatio="xMidYMid slice" aria-hidden="true">
      <Defs />
      <rect x="-400" y="-400" width="2000" height="1700" fill="var(--pw-room)" />
      <rect x="0" y="100" width="1200" height="1100" fill="url(#pm-body)" /><rect x="0" y="440" width="1200" height="130" fill="url(#pm-shade)" />
      <rect x="405" y="480" width="445" height="130" fill="url(#pm-body)" /><rect x="395" y="560" width="465" height="52" rx="8" fill="url(#pm-lip)" />
      <path d="M124 44h990a18 18 0 0 1 18 17l6 402a20 20 0 0 1-20 20H822l-16-34H432l-16 34H122a20 20 0 0 1-20-20l4-402a18 18 0 0 1 18-17z" fill="url(#pm-panel)" stroke="#fff" stroke-opacity=".5" stroke-width="2" />
      <path d="M124 48h990a14 14 0 0 1 14 14l4 254H107l3-254a14 14 0 0 1 14-14z" fill="url(#pm-glass)" /><path d="M250 48h260L330 316H107l1-60z" fill="#fff" opacity=".03" />
      <g fill="#f1f4f5" stroke="none" font-family="DM Sans" font-size="19" font-weight="600" text-anchor="middle">
        {([[254, 'grind', 'panel'], [465, 'espresso', 'select'], [776, 'coffee', 'size'], [988, 'froth', 'froth']] as [number, string, Art][]).map(([x, w, a]) => <g opacity={a === at || (a === 'froth' && at === 'frothgo') ? 1 : .5}><circle cx={x} cy="94" r="17" fill="none" stroke="#f1f4f5" stroke-width="2" /><circle cx={x} cy="94" r="6" /><text x={x} y="133">{w}</text></g>)}
        <g opacity={lit('panel')}><Lcd n={mine} x={166} /><Lcd n={rec} x={274} /><text x="194" y="250" font-size="15">current</text><text x="306" y="250" font-size="15">recommended</text><text x="197" y="303" font-size="16">start grind</text></g>
        <g opacity={dots ? 1 : .5}>{[272, 290, 308].map((x) => <circle cx={x} cy="277" r="4.500" />)}<text x="290" y="303" font-size="16">strength</text></g>
        <g opacity={lit('select')}><text x="465" y="166">espresso</text>{[0, 1, 2, 3, 4].map((k) => <rect x={535 + k * 37} y="156" width="28" height="8" rx="2" opacity={k < 3 ? 1 : .25} />)}<text x="620" y="284" font-size="16">start brew</text></g>
        <g opacity={lit('size')}><path d="M762 192h28l-3 9h-22zM766 204h20l-3 34h-14z" /><text x="776" y="303" font-size="16">size</text></g>
        <g opacity={at === 'froth' || at === 'frothgo' ? 1 : .5}><path d="M936 192h26l-3 24h-20z" /><text x="949" y="282" font-size="15" opacity={at === 'froth' ? 1 : .6}>dairy</text><text x="949" y="303" font-size="16">milk type</text><text x="1050" y="303" font-size="16" opacity={at === 'frothgo' ? 1 : .5}>start froth</text></g>
        <rect x="375" y="150" width="1.500" height="100" opacity=".4" /><rect x="865" y="150" width="1.500" height="100" opacity=".4" />
      </g>
      {[[197, 356, 30], [290, 356, 30], [776, 356, 30], [949, 356, 30], [1044, 350, 32], [197, 418, 19], [290, 418, 19], [949, 418, 19], [1044, 418, 19]].map(([x, y, r]) => <><ellipse cx={x} cy={y + r * .5} rx={r * 1.15} ry={r} fill="url(#pm-drop)" opacity=".55" /><Turned x={x} y={y} r={r} /></>)}
      <ellipse cx="620" cy="396" rx="64" ry="42" fill="url(#pm-drop)" /><path d="M570 362v14a50 46 0 0 0 100 0v-14z" fill="url(#pm-lip)" /><Turned x={620} y={360} r={50} />
      <Ring x={fx} y={fy} r={fr} />
    </svg>
  );
}

/** The crown on the machine's side. */
function Crown({ low }: { low: boolean }) {
  const ribs: ComponentChildren[] = [];
  for (let k = 0; k < 23; k++) { const a = (k + .5) / 23 * Math.PI, x = 200 - Math.cos(a) * 92, w = Math.max(1, Math.sin(a) * 7.4); ribs.push(<g><rect x={x - w / 2} y={196} width={w} height={74} rx={w / 3} fill={`hsl(206 6% ${Math.round(26 + Math.sin(a) * 58)}%)`} /><rect x={x + w * .18} y={196} width={w * .34} height={74} fill="#000" opacity=".5" /></g>); }
  return (
    <svg class="painted" viewBox={low ? '20 0 360 380' : '-30 100 460 330'} preserveAspectRatio="xMidYMid slice" aria-hidden="true">
      <Defs />
      <rect x="-600" width="1600" height="460" fill="url(#pm-body)" /><rect x="-600" width="1600" height="460" fill="url(#pm-shade)" />
      <rect x="-600" width="1600" height="126" fill="url(#pm-glass)" /><path d="M-600 126h1600v7h-1600z" fill="url(#pm-lip)" />
      <ellipse cx="200" cy="233" rx="190" ry="92" fill="url(#pm-glow)" />
      <text x="200" y="172" text-anchor="middle" font-family="DM Sans" font-size="14" fill="#16191c">grind size</text>
      <rect x="92" y="186" width="216" height="94" rx="30" fill="#07090a" /><rect x="92.500" y="186.500" width="215" height="93" rx="29.500" fill="none" stroke="#fff" stroke-opacity=".35" />
      <clipPath id="pm-slot"><rect x="106" y="196" width="188" height="74" rx="20" /></clipPath>
      <g clip-path="url(#pm-slot)"><rect x="106" y="196" width="188" height="74" fill="#15181a" />{ribs}<rect x="106" y="196" width="188" height="74" fill="url(#pm-roll)" /></g>
      <g font-family="DM Sans" font-size="14" fill="#16191c"><text x="96" y="172">coarse</text><text x="304" y="172" text-anchor="end">fine</text></g>
      <rect class="ring" x="86" y="180" width="228" height="106" rx="36" fill="none" stroke="#ffb14a" stroke-width="3.500" />
    </svg>
  );
}

const Room = ({ low, children }: { low: boolean; children: ComponentChildren }) => (
  <svg class="painted things" viewBox={low ? '0 10 400 460' : '-40 60 520 340'} preserveAspectRatio="xMidYMid slice" aria-hidden="true">
    <Defs />
    <rect x="-900" y="-300" width="2200" height="1200" fill="var(--pw-room)" /><rect x="-900" y="350" width="2200" height="500" fill="var(--pw-counter)" /><rect x="-900" y="350" width="2200" height="1.200" fill="var(--pw-edge)" />
    <ellipse cx="220" cy="250" rx="210" ry="170" fill="url(#pm-glow)" opacity=".42" />
    {children}
  </svg>
);
// The ES601's own parts, all around x = 250 and always the same size: every step shows this one portafilter (seen from the
// side, or with its handle towards you), its clear ringed funnel, its black tamper and its three baskets.
const PfBack = () => <><ellipse cx="250" cy="372" rx="112" ry="11" fill="url(#pm-drop)" /><ellipse cx="250" cy="240" rx="63" ry="9" fill="#0c0e0f" /></>;
const PfBody = () => (
  <g>
    <path d="M241 326q-16 5-18 34l10 3q3-19 15-23zM259 326q16 5 18 34l-10 3q-3-19-15-23z" fill="url(#pm-lip)" /><path d="M226 318h48l-6 17q-18 7-36 0z" fill="url(#pm-body)" />
    <path d="M192 246a58 8 0 0 0 116 0v36a58 8 0 0 1-116 0z" fill="url(#pm-chrome)" />
    <path d="M194 283a56 8 0 0 0 112 0l-4 28q-3 13-52 14-49-1-52-14z" fill="url(#pm-chrome)" /><path d="M192 282a58 8 0 0 0 116 0" fill="none" stroke="#14181a" stroke-opacity=".6" stroke-width="1.600" /><path d="M192 284a58 8 0 0 0 116 0" fill="none" stroke="#fff" stroke-opacity=".5" />
    <path d="M176 244h14v8h-14zM310 244h14v8h-14z" fill="url(#pm-rod)" />
    <path d="M186 240a64 9 0 0 0 128 0v9a64 9 0 0 1-128 0z" fill="url(#pm-lip)" /><path d="M186 240a64 9 0 0 0 128 0" fill="none" stroke="#fff" stroke-opacity=".7" />
  </g>
);
/** The handle to the left: a chrome neck, a long black grip that gets thicker, a chrome end. */
const PfHandle = () => (
  <g>
    <path d="M198 286l-36 4v25l37-1z" fill="url(#pm-rod)" /><path d="M31 300q-13 1-13 10v17q0 8 13 9z" fill="url(#pm-rod)" />
    <path d="M166 288L38 299q-9 1-9 9v19q0 9 9 9l128-20z" fill="url(#pm-grip)" /><path d="M160 293L42 303" fill="none" stroke="#fff" stroke-opacity=".32" stroke-width="2.500" stroke-linecap="round" />
    <circle cx="180" cy="297" r="4.500" fill="#ff6a2a" />
  </g>
);
/** The handle's round end, when it points at you. */
const END = { x: 250, y: 307, r: 28 };
const PfEnd = () => <g><ellipse cx={END.x} cy={END.y + 6} rx="38" ry="36" fill="url(#pm-drop)" opacity=".8" /><Turned {...END} /></g>;
/** The same handle on its way round from the left to you, [k] from 0 to 1: every part is a rod seen in perspective. */
function PfTurn({ k }: { k: number }) {
  const a = k * Math.PI / 2, cos = Math.cos(a), sin = Math.sin(a);
  // A slice of the handle [r] from the middle, [h] thick on each side, [y] high in the side view.
  const at = (r: number, y: number, h: number) => { const s = 1 + .5 * sin * (r - 57) / 175, x = 250 - r * cos * (1 + .12 * sin); return { x, y: y + (END.y - 11 * (232 - r) / 175 - y) * sin, rx: h * s * sin, ry: h * s }; };
  type At = ReturnType<typeof at>;
  const rod = (f: At, n: At) => `M${f.x} ${f.y - f.ry}L${n.x} ${n.y - n.ry}A${n.rx} ${n.ry} 0 0 0 ${n.x} ${n.y + n.ry}L${f.x} ${f.y + f.ry}A${f.rx} ${f.ry} 0 0 0 ${f.x} ${f.y - f.ry}Z`;
  const root = at(55, 299, 13), neck = at(86, 302, 13), grip = at(84, 302, 14.5), end = at(221, 317.5, 18.5), cap = at(232, 318, 18.5), lamp = at(72, 299, 4.500);
  return (
    <g>
      <path d={rod(root, neck)} fill="url(#pm-rod)" />{cos > .35 ? <ellipse cx={lamp.x} cy={lamp.y} rx={4.500 * Math.max(.4, cos)} ry="4.500" fill="#ff6a2a" /> : null}
      <path d={rod(grip, end)} fill="url(#pm-grip)" /><path d={`M${grip.x} ${grip.y - grip.ry * .62}L${end.x} ${end.y - end.ry * .74}`} fill="none" stroke="#fff" stroke-opacity=".32" stroke-width="2.500" stroke-linecap="round" />
      <path d={rod(end, cap)} fill="url(#pm-rod)" /><Turned x={cap.x} y={cap.y} r={cap.ry} k={Math.max(.02, Math.min(.999, sin))} />
    </g>
  );
}
/** The turn as frames, one shown at a time: a drawing cannot turn by being squeezed. The time each is seen is in look.css (pw-turn). */
export const TURNS = 30;
const Turning = () => <>{Array.from({ length: TURNS }, (_, i) => { const t = i / (TURNS - 1); return <g class={`pw-turn${i}`} style={{ '--i': i }}><PfTurn k={t * t * (3 - 2 * t)} /></g>; })}</>;
const Bed = () => <><ellipse cx="250" cy="241" rx="56" ry="7.500" fill="#d5dadd" /><ellipse cx="250" cy="242" rx="53" ry="6.500" fill="url(#pm-ground)" /></>;

/** Same rim, different depth: the single narrows to a small bottom, the double is a plain cup, the luxe one is deep and round. */
const SHAPE: Record<string, string> = {
  single: 'M197 240a53 7 0 0 0 106 0v11q0 5-9 7-13 3-14 9l-2 9q-28 9-56 0l-2-9q-1-6-14-9-9-2-9-7z',
  double: 'M197 240a53 7 0 0 0 106 0l-3 39q-50 13-100 0z',
  luxe: 'M197 240a53 7 0 0 0 106 0l-2 40q-3 30-51 31-48-1-51-31z',
};
const LINES: Record<string, string> = { single: 'M197 251q53 13 106 0', double: 'M199 266q51 12 102 0', luxe: 'M198 262q52 12 104 0M199 284q51 12 102 0' };
const Basket = ({ kind }: { kind: string }) => (
  <g>
    <path d={SHAPE[kind]} fill="url(#pm-chrome)" stroke="#262c30" stroke-opacity=".6" /><path d={LINES[kind]} fill="none" stroke="#20262a" stroke-opacity=".5" stroke-width="1.400" />
    <ellipse cx="250" cy="241.500" rx="60" ry="8.500" fill="#69727a" /><ellipse cx="250" cy="240" rx="60" ry="8" fill="url(#pm-lip)" /><ellipse cx="250" cy="240.500" rx="53" ry="6" fill="url(#pm-dark)" />
  </g>
);
/** Clear plastic, ringed like a thread, wider at its foot where it grips the rim. */
const Funnel = () => (
  <g>
    <path d="M190 172a60 8 0 0 0 120 0v34q8 2 8 8v28a68 9 0 0 1-136 0v-28q0-6 8-8z" fill="url(#pm-clear)" stroke="var(--pw-line)" stroke-width="1.400" />
    <ellipse cx="250" cy="172" rx="60" ry="8" fill="none" stroke="var(--pw-line)" stroke-width="2.600" />
    <path d="M190 184a60 8 0 0 0 120 0M190 189a60 8 0 0 0 120 0M190 201a60 8 0 0 0 120 0M182 214a68 9 0 0 0 136 0M182 230a68 9 0 0 0 136 0" fill="none" stroke="var(--pw-line)" stroke-width="1.300" opacity=".7" />
    <path d="M174 226h12v14h-9zM326 226h-12v14h9z" fill="var(--pw-line)" opacity=".8" /><path d="M201 184v50" fill="none" stroke="#fff" stroke-opacity=".45" stroke-width="5" stroke-linecap="round" /><path d="M296 186v42" fill="none" stroke="#fff" stroke-opacity=".25" stroke-width="3" stroke-linecap="round" />
  </g>
);
/** Black, with a wide plate that stops on the funnel: down there the coffee is flat. */
const Tamper = () => (
  <g>
    <path d="M238 162h24v72h-24z" fill="url(#pm-body)" /><path d="M199 230h102v13a51 7 0 0 1-102 0z" fill="url(#pm-lip)" /><ellipse cx="250" cy="230" rx="51" ry="7" fill="#aeb6bb" />
    <path d="M176 151a74 9 0 0 0 148 0v7a74 9 0 0 1-148 0z" fill="#050607" /><ellipse cx="250" cy="151" rx="74" ry="9" fill="#2d3337" /><path d="M176 151a74 9 0 0 0 148 0" fill="none" stroke="#fff" stroke-opacity=".28" />
    <path d="M224 150q12-14 12-34 0-12-9-20h46q-9 8-9 20 0 20 12 34-26 8-52 0z" fill="url(#pm-dark)" /><path d="M222 85a28 5 0 0 0 56 0v9q-28 9-56 0z" fill="url(#pm-dark)" /><ellipse cx="250" cy="85" rx="28" ry="5" fill="#3b4246" /><path d="M243 103q1 26-5 40" fill="none" stroke="#fff" stroke-opacity=".22" stroke-width="3" stroke-linecap="round" />
  </g>
);
const Heap = () => <path d="M196 241q4-30 54-37 50 7 54 37a54 7 0 0 1-108 0z" fill="url(#pm-ground)" />;

/** The black mouth of the grinder and the fork that carries the funnel. */
const Grinder = () => (
  <g>
    <rect x="120" y="-80" width="260" height="190" fill="url(#pm-body)" /><rect x="112" y="98" width="276" height="54" rx="10" fill="url(#pm-dark)" /><path d="M196 152h108l-8 12h-92z" fill="#050607" />
    <text x="250" y="124" text-anchor="middle" font-family="DM Sans" font-size="15" font-weight="600" fill="#e8ecee">grind</text><path d="M244 131h12l-6 9z" fill="#e8ecee" />
  </g>
);
const Fork = () => <g><path d="M126 150h32v84h24v18h-46q-10 0-10-10zM374 150h-32v84h-24v18h46q10 0 10-10z" fill="url(#pm-dark)" /><path d="M160 156v76M340 156v76" fill="none" stroke="#fff" stroke-opacity=".16" /></g>;

export const PAINTED: Art[] = ['wheel', 'panel', 'select', 'froth', 'frothgo', 'basket', 'tamp', 'lock', 'jug', 'size', 'dots', 'start', 'turn'];
/** [beat] is the sentence that is lit, [low] a phone held upright, where a control may stand over the picture's top. */
export function PaintedStep({ art: a, beat, low, mine, rec, basket = 'double' }: { art: Art; beat: number; low: boolean; mine: number; rec: number | null; basket?: string }) {
  if (a === 'turn') return <PaintedStep art="lock" beat={1} low={low} mine={mine} rec={rec} />;
  if (a === 'wheel') return <Crown low={low} />;
  if (SPOTS[a]) return <Front at={a} dots={a === 'select' && beat > 0} low={low} mine={mine} rec={rec} />;
  if (a === 'basket') return (
    <Room low={low}>
      {beat === 2 ? <Grinder /> : null}
      <g class={beat === 2 ? 'pw-slide' : ''}>
        {beat < 2 ? <PfHandle /> : null}<PfBack />
        {beat === 0 ? <g class="pw-fit"><Basket kind={basket} /></g> : <ellipse cx="250" cy="240" rx="56" ry="7" fill="url(#pm-lip)" />}
        {beat ? <ellipse cx="250" cy="241" rx="51" ry="5.500" fill="url(#pm-dark)" /> : null}
        <PfBody />
        {beat === 2 ? <PfEnd /> : null}
        {beat ? <g class={beat === 1 ? 'pw-drop' : ''}><Funnel /></g> : null}
      </g>
      {beat === 2 ? <g class="pw-in"><Fork /></g> : null}
    </Room>
  );
  if (a === 'tamp') return (
    <Room low={low}>
      <PfHandle /><PfBack /><Bed /><PfBody />
      {beat < 2 ? <><g class={beat === 1 ? 'pw-heap' : ''}><Heap /></g><g class={beat === 1 ? 'pw-press' : ''} style={beat ? undefined : { transform: 'translateY(-62px)' }}><Tamper /></g></> : null}
      <g class={beat === 2 ? 'pw-lift' : ''}><Funnel /></g>
      {beat === 1 ? <path class="ring" d="M362 120v74m-15-16 15 17 15-17" fill="none" stroke="#ffb14a" stroke-width="5" stroke-linecap="round" stroke-linejoin="round" /> : null}
    </Room>
  );
  if (a === 'lock') return (
    <Room low={low}>
      <rect x="166" y="-80" width="168" height="200" fill="url(#pm-body)" />
      <g class={beat ? 'pw-seat' : 'pw-low'}><g style={{ transform: 'translateY(-72px)' }}>
        {beat ? null : <PfHandle />}<PfBody />
        {beat ? <Turning /> : null}
      </g></g>
      <rect x="146" y="112" width="208" height="66" rx="9" fill="url(#pm-lip)" /><rect x="146" y="112" width="208" height="66" rx="9" fill="url(#pm-shade)" opacity=".45" />
      <path d="M156 122h52l-4 44h-44z" fill="#0b0d0e" /><circle cx="182" cy="153" r="5.500" fill="#ff6a2a" /><g font-family="DM Sans" font-size="13" font-weight="600"><text x="182" y="138" text-anchor="middle" fill="#fff" font-size="12">insert</text><text x="278" y="138" text-anchor="middle" fill="#16191c" font-size="14">lock</text></g><path d="M226 152h100m-9-6 10 6-10 6" stroke="#16191c" stroke-width="2.500" fill="none" />
      {beat ? <path class="ring" d="M64 290q60 52 186 40m-19-14 20 14-17 17" fill="none" stroke="#ffb14a" stroke-width="5" stroke-linecap="round" stroke-linejoin="round" /> : null}
    </Room>
  );
  return (
    <Room low={low}>
      <ellipse cx="215" cy="374" rx="140" ry="11" fill="url(#pm-drop)" /><rect x="118" y="340" width="194" height="32" rx="7" fill="url(#pm-dark)" /><text x="215" y="361" text-anchor="middle" font-family="DM Sans" font-size="14" font-weight="600" fill="#c9cfd3">froth</text>
      <rect x="219" y="-80" width="13" height="150" fill="url(#pm-lip)" /><path d="M214 50h23l3 84-5 52h-14l-6-52zM236 84h44q9 1 9 10l-3 24q-1 8-10 8h-40z" fill="url(#pm-dark)" /><rect x="221" y="180" width="9" height="120" rx="4" fill="url(#pm-lip)" />
      <g class="pw-set">
        <path d="M136 170h158v164q0 6-7 6H143q-7 0-7-6z" fill="url(#pm-chrome)" /><path d="M138 168l-15-7q-4 0-2 5l16 20z" fill="#cdd3d7" />
        <path d="M136 282q79 13 158 0M136 300q79 13 158 0M136 318q79 13 158 0" fill="none" stroke="#1c2124" stroke-opacity=".5" stroke-width="1.600" /><path d="M136 284q79 13 158 0M136 302q79 13 158 0M136 320q79 13 158 0" fill="none" stroke="#fff" stroke-opacity=".45" />
        <ellipse cx="215" cy="170" rx="79" ry="10" fill="#15191b" /><ellipse cx="215" cy="170" rx="79" ry="10" fill="none" stroke="#f3f5f6" stroke-width="3" /><rect x="221" y="140" width="9" height="36" fill="url(#pm-lip)" />
        <rect x="146" y="196" width="40" height="136" rx="9" fill="url(#pm-dark)" /><path d="M155 208v116M163 208v118M171 208v118M179 208v116" fill="none" stroke="#fff" stroke-opacity=".17" stroke-width="2" /><rect x="146" y="188" width="40" height="13" rx="6" fill="url(#pm-lip)" />
      </g>
    </Room>
  );
}
