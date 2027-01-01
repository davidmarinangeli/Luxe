// Where Luxe is used, painted like the things of My kitchen: a phone in the hand, or one that stands on the machine. The Android app
// draws the same shapes from assets/things.json (`npm run companion`), so: plain shapes and gradients only, no transforms.

const INK = '#15181a', GLASS = '#0e1012';

/** The machine from the front, its middle at 100: hopper, panel, portafilter, cup, tray. */
const Machine = () => (
  <>
    <ellipse cx="100" cy="146" rx="74" ry="4" fill="#000" opacity=".28" />
    <path d="M44 44h36v12H44z" fill="#3a3027" /><path d="M42 40h40v5H42z" fill={INK} />
    <rect x="36" y="54" width="128" height="88" rx="8" fill="url(#pl-steel)" />
    <rect x="40" y="58" width="120" height="30" rx="5" fill={GLASS} />
    <rect x="52" y="67" width="26" height="12" rx="2.5" fill="#ffb14a" opacity=".9" />
    <circle cx="100" cy="73" r="10" fill="#c9ced1" /><circle cx="100" cy="73" r="7.5" fill="#8d959b" />
    <circle cx="130" cy="73" r="5" fill="#4a5157" /><circle cx="146" cy="73" r="5" fill="#4a5157" />
    <rect x="44" y="92" width="112" height="42" rx="4" fill="#1b1f22" />
    <rect x="86" y="92" width="28" height="9" rx="2" fill="#9ba2a7" /><rect x="60" y="95" width="30" height="5" rx="2.5" fill="#050607" />
    <rect x="96" y="101" width="2.5" height="17" fill="#7a4522" /><rect x="102" y="101" width="2.5" height="17" fill="#7a4522" />
    <path d="M88 116h25v11a6 6 0 0 1-6 6H94a6 6 0 0 1-6-6z" fill="#f1ece2" /><path d="M113 119h3a4 4 0 0 1 0 8h-3" stroke="#f1ece2" stroke-width="2.5" fill="none" />
    <rect x="40" y="134" width="120" height="8" rx="3" fill={INK} />
  </>
);

/** What Luxe shows: a cup that fills, its words, its button. */
const Screen = ({ x, y }: { x: number; y: number }) => (
  <>
    <path d={`M${x} ${y}h22v10a9 9 0 0 1-9 9h-4a9 9 0 0 1-9-9z`} fill="#d9dee1" /><path d={`M${x + 2} ${y + 6}h18v4a7 7 0 0 1-7 7h-4a7 7 0 0 1-7-7z`} fill="#8a4f27" />
  </>
);

export function PlaceArt({ kind, h = 120 }: { kind: 'hand' | 'dock'; h?: number }) {
  return (
    <svg class="place-art" width={h * 200 / 152} height={h} viewBox="0 0 200 152" aria-hidden="true">
      <defs>
        <linearGradient id="pl-steel" x1="0" x2="1" y1="0" y2="0"><stop offset="0" stop-color="#8b9297" /><stop offset=".3" stop-color="#e3e6e8" /><stop offset=".7" stop-color="#c3c8cb" /><stop offset="1" stop-color="#868d92" /></linearGradient>
        <linearGradient id="pl-skin" x1="0" x2="1" y1="0" y2="0"><stop offset="0" stop-color="#b98259" /><stop offset=".5" stop-color="#dba67c" /><stop offset="1" stop-color="#c48d64" /></linearGradient>
      </defs>
      {kind === 'dock' ? (
        <>
          <Machine />
          <rect x="62" y="12" width="84" height="43" rx="6" fill={INK} /><rect x="65" y="15" width="78" height="37" rx="3.5" fill="#2b3135" />
          <Screen x={72} y={24} /><rect x="102" y="24" width="32" height="4" rx="2" fill="#fff" /><rect x="102" y="32" width="22" height="3" rx="1.500" fill="#fff" opacity=".55" /><rect x="102" y="40" width="28" height="7" rx="3.500" fill="#ffb14a" />
        </>
      ) : (
        <>
          <g opacity=".45"><Machine /></g>
          <path d="M84 152c-4-22 0-44 12-52h42c12 10 16 30 12 52z" fill="url(#pl-skin)" />
          <rect x="82" y="14" width="62" height="116" rx="10" fill={INK} /><rect x="86" y="18" width="54" height="108" rx="7" fill="#2b3135" />
          <Screen x={102} y={42} /><rect x="94" y="74" width="38" height="5" rx="2.500" fill="#fff" /><rect x="94" y="84" width="26" height="4" rx="2" fill="#fff" opacity=".55" /><rect x="94" y="104" width="38" height="11" rx="5.500" fill="#ffb14a" />
          <rect x="139" y="52" width="13" height="17" rx="6.500" fill="url(#pl-skin)" /><rect x="139" y="71" width="14" height="17" rx="6.500" fill="url(#pl-skin)" /><rect x="139" y="90" width="13" height="17" rx="6.500" fill="url(#pl-skin)" />
          <rect x="73" y="72" width="17" height="44" rx="8.500" fill="url(#pl-skin)" />
        </>
      )}
    </svg>
  );
}
