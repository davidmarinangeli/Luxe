// Where Luxe is used, painted like the machines and the things of My kitchen: a phone in the hand, or one that stands on the machine. The
// Android app draws the same shapes from assets/things.json (`npm run companion`), so: plain shapes and gradients only, no transforms.
import { Machine, MachineDefs } from './machines';

/** What Luxe shows, small: a glass that fills, its words, its button. */
const Glass = ({ x, y }: { x: number; y: number }) => (
  <>
    <path d={`M${x} ${y}C${x - .6} ${y + 10} ${x + 3} ${y + 17} ${x + 7} ${y + 17}L${x + 13} ${y + 17}C${x + 17} ${y + 17} ${x + 20.6} ${y + 10} ${x + 20} ${y}Z`} fill="#eef4f6" opacity=".55" />
    <path d={`M${x + 1.8} ${y + 5}C${x + 2} ${y + 11} ${x + 4.500} ${y + 15} ${x + 7.500} ${y + 15}L${x + 12.500} ${y + 15}C${x + 15.500} ${y + 15} ${x + 18} ${y + 11} ${x + 18.200} ${y + 5}Z`} fill="url(#mc-cof)" />
  </>
);

export function PlaceArt({ kind, h = 120 }: { kind: 'hand' | 'dock'; h?: number }) {
  return (
    <svg class="place-art" width={h * 200 / 152} height={h} viewBox="0 0 200 152" aria-hidden="true">
      <defs>
        <MachineDefs />
        <linearGradient id="pl-skin" x1="0" x2="1" y1="0" y2="0"><stop offset="0" stop-color="#a9714b" /><stop offset=".3" stop-color="#e0ad84" /><stop offset=".7" stop-color="#cf9870" /><stop offset="1" stop-color="#95603e" /></linearGradient>
        <linearGradient id="pl-tip" x1="0" x2="0" y1="0" y2="1"><stop offset="0" stop-color="#e9b991" /><stop offset=".6" stop-color="#cf9870" /><stop offset="1" stop-color="#9c6743" /></linearGradient>
        <linearGradient id="pl-screen" x1="0" x2="0" y1="0" y2="1"><stop offset="0" stop-color="#3a4247" /><stop offset="1" stop-color="#14181a" /></linearGradient>
        <linearGradient id="pl-frame" x1="0" x2="0" y1="0" y2="1"><stop offset="0" stop-color="#8f979c" /><stop offset=".2" stop-color="#2a2e31" /><stop offset="1" stop-color="#0e1011" /></linearGradient>
      </defs>
      {kind === 'dock' ? (
        <>
          <Machine id="es601" at={{ k: .0775, x0: 955, y0: 1712, x: 100, y: 148 }} />
          <rect x="62" y="2" width="76" height="35" rx="5" fill="url(#pl-frame)" /><rect x="64" y="4" width="72" height="31" rx="3.500" fill="url(#pl-screen)" />
          <Glass x={71} y={10} /><rect x="99" y="10" width="28" height="4" rx="2" fill="#fff" /><rect x="99" y="17" width="19" height="2.500" rx="1.200" fill="#fff" opacity=".5" /><rect x="99" y="23.500" width="25" height="6.500" rx="3.200" fill="#ffb14a" />
        </>
      ) : (
        <>
          <Machine id="es601" at={{ k: .0775, x0: 955, y0: 1712, x: 68, y: 148 }} />
          <path d="M117 152C114 140 114 128 120 116L178 106C187 116 190 130 185 144L182 152Z" fill="url(#pl-skin)" />
          <rect x="121" y="20" width="56" height="112" rx="9" fill="url(#pl-frame)" /><rect x="123.500" y="22.500" width="51" height="107" rx="7" fill="url(#pl-screen)" />
          <Glass x={139} y={44} /><rect x="131" y="74" width="34" height="5" rx="2.500" fill="#fff" /><rect x="131" y="84" width="23" height="3.500" rx="1.700" fill="#fff" opacity=".5" /><rect x="131" y="103" width="36" height="11" rx="5.500" fill="#ffb14a" />
          {[58, 75, 92, 108].map((y, i) => <><rect x={171 + (i === 3 ? 1 : 0)} y={y + 2} width="14" height="14.500" rx="7" fill="#000" opacity=".28" /><rect x={170 + (i === 3 ? 1 : 0)} y={y} width="15" height="14.500" rx="7" fill="url(#pl-tip)" /></>)}
          <path d="M117 152C106 134 107 98 114 82C117 74 127 75 127 84L126 112C127 126 126 140 130 152Z" fill="url(#pl-skin)" /><path d="M116.500 84C117.500 79.500 124 79.500 124 85L123.500 91C122 94 117 93.500 116 90Z" fill="#f0c9a8" opacity=".8" />
        </>
      )}
    </svg>
  );
}
