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

/** Turned metal seen from the front: a disc whose light fans out from its middle. */
function Turned({ x, y, r }: { x: number; y: number; r: number }) {
  const fans = [20, 75, 130, 200, 255, 310];
  return (
    <g>
      <circle cx={x} cy={y} r={r + 1.5} fill="#2c3236" /><circle cx={x} cy={y} r={r} fill="#b3bbc0" />
      {fans.map((a, k) => { const p = (d: number) => `${x + Math.cos((a + d) * Math.PI / 180) * r} ${y + Math.sin((a + d) * Math.PI / 180) * r}`; return [22, 15, 8].map((w) => <path d={`M${x} ${y}L${p(-w)}A${r} ${r} 0 0 1 ${p(w)}Z`} fill={k % 2 ? '#fff' : '#69727a'} opacity={k % 2 ? .24 : .15} />); })}
      {r > 30 ? [.35, .5, .65, .8, .92].map((k) => <circle cx={x} cy={y} r={r * k} fill="none" stroke="#4a5258" stroke-opacity=".22" />) : null}
      <circle cx={x} cy={y} r={r - .8} fill="none" stroke="#fff" stroke-opacity=".55" />
    </g>
  );
}

const Ring = ({ x, y, r }: { x: number; y: number; r: number }) => <><circle cx={x} cy={y} r={r * 1.9} fill="url(#pm-glow)" opacity=".55" /><circle class="ring" cx={x} cy={y} r={r} fill="none" stroke="#ffb14a" stroke-width="5" /></>;

const LCD = ['M3 0h14l-3 4H6z', 'M20 3v15l-4-3V7z', 'M20 22v15l-4-4v-8z', 'M3 40h14l-3-4H6z', 'M0 22v15l4-4v-8z', 'M0 3v15l4-3V7z', 'M3 20l3-2h8l3 2-3 2H6z'];
const SEG = ['1111110', '0110000', '1101101', '1111001', '0110011', '1011011', '1011111', '1110000', '1111111', '1111011'];
const Lcd = ({ n, x }: { n: number | null; x: number }) => <g transform={`translate(${x} 182) scale(1.05)`}>{(n == null ? '--' : String(n).padStart(2, '0')).split('').map((c, k) => <g transform={`translate(${k * 29})`}>{LCD.map((q, i) => <path d={q} fill="#f4f7f8" opacity={(c === '-' ? i === 6 : SEG[+c][i] === '1') ? 1 : .07} />)}</g>)}</g>;

const SPOTS: Partial<Record<Art, [number, number, number]>> = { panel: [197, 356, 44], select: [620, 365, 66], froth: [949, 356, 44], frothgo: [1044, 350, 46] };
/** The machine's front, its controls where they are on an ES601, closer on the one to touch. */
function Front({ at, dots, low, mine, rec }: { at: Art; dots: boolean; low: boolean; mine: number; rec: number | null }) {
  const [fx, fy, fr] = dots ? [290, 356, 44] : SPOTS[at]!, w = low ? 560 : 760, h = low ? 650 : 500;
  const left = Math.max(-20, Math.min(1260 - w, fx - w * (low ? .5 : .56))), lit = (a: Art) => (at === a ? 1 : .5);
  return (
    <svg class="painted front" viewBox={`${left} ${fy - h * (low ? .58 : .5)} ${w} ${h}`} preserveAspectRatio="xMidYMid slice" aria-hidden="true">
      <Defs />
      <rect x="-400" y="-400" width="2000" height="1700" fill="var(--pw-room)" />
      <rect x="0" y="100" width="1200" height="1100" fill="url(#pm-body)" /><rect x="0" y="440" width="1200" height="130" fill="url(#pm-shade)" />
      <rect x="405" y="480" width="445" height="130" fill="url(#pm-body)" /><rect x="395" y="560" width="465" height="52" rx="8" fill="url(#pm-lip)" />
      <path d="M124 44h990a18 18 0 0 1 18 17l6 402a20 20 0 0 1-20 20H822l-16-34H432l-16 34H122a20 20 0 0 1-20-20l4-402a18 18 0 0 1 18-17z" fill="url(#pm-panel)" stroke="#fff" stroke-opacity=".5" stroke-width="2" />
      <path d="M124 48h990a14 14 0 0 1 14 14l4 254H107l3-254a14 14 0 0 1 14-14z" fill="url(#pm-glass)" /><path d="M250 48h260L330 316H107l1-60z" fill="#fff" opacity=".03" />
      <g fill="#f1f4f5" stroke="none" font-family="DM Sans" font-size="19" font-weight="600" text-anchor="middle">
        {([[254, 'grind', 'panel'], [465, 'espresso', 'select'], [776, 'coffee', 'x'], [988, 'froth', 'froth']] as [number, string, Art][]).map(([x, w, a]) => <g opacity={a === at || (a === 'froth' && at === 'frothgo') ? 1 : .5}><circle cx={x} cy="94" r="17" fill="none" stroke="#f1f4f5" stroke-width="2" /><circle cx={x} cy="94" r="6" /><text x={x} y="133">{w}</text></g>)}
        <g opacity={lit('panel')}><Lcd n={mine} x={166} /><Lcd n={rec} x={274} /><text x="194" y="250" font-size="15">current</text><text x="306" y="250" font-size="15">recommended</text><text x="197" y="303" font-size="16">start grind</text></g>
        <g opacity={dots ? 1 : .5}>{[272, 290, 308].map((x) => <circle cx={x} cy="277" r="4.500" />)}<text x="290" y="303" font-size="16">strength</text></g>
        <g opacity={lit('select')}><text x="465" y="166">espresso</text>{[0, 1, 2, 3, 4].map((k) => <rect x={535 + k * 37} y="156" width="28" height="8" rx="2" opacity={k < 3 ? 1 : .25} />)}<text x="620" y="284" font-size="16">start brew</text></g>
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
/** The portafilter from the side, its handle to the left. */
const Portafilter = ({ grounds }: { grounds?: boolean }) => (
  <g>
    <ellipse cx="215" cy="378" rx="120" ry="13" fill="url(#pm-drop)" />
    <rect x="30" y="276" width="128" height="30" rx="14" fill="url(#pm-grip)" /><rect x="22" y="273" width="26" height="36" rx="9" fill="url(#pm-rod)" /><rect x="130" y="281" width="34" height="20" rx="4" fill="url(#pm-rod)" />
    <path d="M206 330h48l-4 16h-14l-6-8-6 8h-14z" fill="url(#pm-body)" /><path d="M192 346h26l-3 26h-15zM242 346h26l-8 26h-15z" fill="url(#pm-lip)" />
    <path d="M160 268h140v40q0 24-34 26h-72q-34-2-34-26z" fill="url(#pm-body)" /><rect x="152" y="254" width="156" height="18" rx="5" fill="url(#pm-lip)" /><path d="M146 260h12v8h-12zM302 260h12v8h-12z" fill="#8d959b" />
    {grounds ? <ellipse cx="230" cy="255" rx="62" ry="7" fill="url(#pm-ground)" /> : null}
  </g>
);
const Basket = () => <g><path d="M170 250h120l-5 46q-1 8-9 8h-92q-8 0-9-8z" fill="url(#pm-lip)" />{[0, 1, 2, 3].map((r) => Array.from({ length: 12 }, (_, k) => <circle cx={186 + k * 8 + (r % 2) * 4} cy={280 + r * 6} r="1" fill="#3a4147" opacity=".7" />))}<ellipse cx="230" cy="250" rx="65" ry="8" fill="#1a1e21" /><ellipse cx="230" cy="250" rx="65" ry="8" fill="none" stroke="#f3f5f6" stroke-width="3" /></g>;
const Funnel = () => <g><path d="M160 178h140l-6 76H166z" fill="url(#pm-clear)" stroke="var(--pw-line)" stroke-width="1.200" /><ellipse cx="230" cy="178" rx="70" ry="9" fill="none" stroke="var(--pw-line)" stroke-width="2.500" /><rect x="160" y="236" width="140" height="18" rx="5" fill="url(#pm-dark)" /><path d="M174 188l4 44" stroke="#fff" stroke-opacity=".5" stroke-width="4" stroke-linecap="round" /></g>;

/** The grinder's chute with its cradle, above and around the portafilter. */
const Grinder = () => <g><rect x="120" y="-60" width="220" height="180" rx="14" fill="url(#pm-body)" /><rect x="112" y="112" width="236" height="36" rx="8" fill="url(#pm-dark)" /><path d="M186 148h88l-10 20h-68z" fill="#0b0d0e" /><path d="M328 148h18v168h-60v-14h42z" fill="url(#pm-dark)" /><path d="M226 122l6 10 6-10z" fill="#dfe3e5" /></g>;

export const PAINTED: Art[] = ['wheel', 'panel', 'select', 'froth', 'frothgo', 'basket', 'tamp', 'lock', 'jug'];
/** [beat] is the sentence that is lit, [low] a phone held upright, where a control may stand over the picture's top. */
export function PaintedStep({ art: a, beat, low, mine, rec }: { art: Art; beat: number; low: boolean; mine: number; rec: number | null }) {
  if (a === 'wheel') return <Crown low={low} />;
  if (SPOTS[a]) return <Front at={a} dots={a === 'select' && beat > 0} low={low} mine={mine} rec={rec} />;
  if (a === 'basket') return (
    <Room low={low}>
      {beat === 2 ? <g class="pw-in"><Grinder /></g> : null}
      <g class={beat === 2 ? 'pw-slide' : ''}>
        {beat === 0 ? <g class="pw-drop"><Basket /></g> : null}
        <Portafilter />
        {beat > 0 ? <g class={beat === 1 ? 'pw-drop' : ''}><Funnel /></g> : null}
      </g>
    </Room>
  );
  if (a === 'tamp') return (
    <Room low={low}>
      <Portafilter grounds />
      {beat < 2 ? <><path class="pw-heap" d="M172 254q4-26 58-30 54 4 58 30z" fill="url(#pm-ground)" />
        <g class={beat === 1 ? 'pw-press' : ''} style={beat ? undefined : { transform: 'translateY(-92px)' }}><rect x="221" y="132" width="18" height="92" fill="url(#pm-body)" /><rect x="172" y="222" width="116" height="24" rx="4" fill="url(#pm-lip)" /><rect x="152" y="160" width="156" height="15" rx="6" fill="url(#pm-lip)" /><path d="M196 160q-6-52 34-54 40 2 34 54z" fill="url(#pm-dark)" /></g></> : null}
      <g class={beat === 2 ? 'pw-lift' : ''}><Funnel /></g>
      {beat === 1 ? <path class="ring" d="M344 150v74m-15-16 15 17 15-17" fill="none" stroke="#ffb14a" stroke-width="5" stroke-linecap="round" stroke-linejoin="round" /> : null}
    </Room>
  );
  if (a === 'lock') return (
    <Room low={low}>
      <rect x="92" y="-60" width="216" height="190" fill="url(#pm-body)" /><rect x="66" y="126" width="268" height="58" rx="10" fill="url(#pm-lip)" /><rect x="66" y="126" width="268" height="58" rx="10" fill="url(#pm-shade)" opacity=".5" />
      <path d="M80 136h52l-4 38H84z" fill="#0b0d0e" /><circle cx="106" cy="162" r="5" fill="#ff6a2a" /><g font-family="DM Sans" font-size="13" font-weight="600"><text x="106" y="151" text-anchor="middle" fill="#fff" font-size="11">insert</text><text x="200" y="149" text-anchor="middle" fill="#16191c">lock</text></g><path d="M150 160h92m-9-6 10 6-10 6" stroke="#16191c" stroke-width="2.500" fill="none" />
      <g class={beat ? 'pw-seat' : 'pw-low'}>
        <path d="M118 186h164v40q0 22-30 24H148q-30-2-30-24z" fill="url(#pm-body)" /><path d="M158 250h34l-4 34h-20zM208 250h34l-10 34h-20z" fill="url(#pm-lip)" />
        <g class={beat ? 'pw-shaft' : 'pw-shaft0'}><rect x="70" y="206" width="130" height="34" rx="15" fill="url(#pm-grip)" /></g>
        <g class={beat ? 'pw-cap' : 'pw-cap0'}><Turned x={200} y={223} r={38} /><circle cx="200" cy="193" r="4.500" fill="#ff6a2a" /></g>
      </g>
      {beat ? <path class="ring" d="M78 316q122 46 244 0m-20-10 21 9-9 20" fill="none" stroke="#ffb14a" stroke-width="5" stroke-linecap="round" stroke-linejoin="round" /> : null}
    </Room>
  );
  return (
    <Room low={low}>
      <rect x="96" y="352" width="210" height="16" rx="7" fill="url(#pm-dark)" /><ellipse cx="200" cy="368" rx="130" ry="10" fill="url(#pm-drop)" />
      <rect x="192" y="-60" width="16" height="190" fill="url(#pm-lip)" /><rect x="184" y="112" width="32" height="70" rx="8" fill="url(#pm-dark)" /><rect x="193" y="180" width="14" height="110" rx="5" fill="url(#pm-lip)" />
      <g class="pw-set"><path d="M276 204q62-4 62 56t-58 58v-15q42-4 42-43t-46-40z" fill="url(#pm-dark)" /><path d="M118 176h164l8 168q0 8-9 8H119q-9 0-9-8z" fill="url(#pm-body)" /><path d="M116 172l-16-9q-4 0-3 5l20 24z" fill="#cdd3d7" /><ellipse cx="200" cy="176" rx="83" ry="9" fill="#15191b" /><ellipse cx="200" cy="176" rx="83" ry="9" fill="none" stroke="#f3f5f6" stroke-width="3" /><rect x="193" y="150" width="14" height="28" fill="url(#pm-lip)" /></g>
    </Room>
  );
}
