// The ingredients of My kitchen as painted things: a few vessels, each in the colours of what is in it. The Android app draws the
// same shapes from assets/things.json, which `npm run companion` writes out of this file (scripts/painted.mjs).

/** Ingredient → its vessel, its own colour, and the colour of the lid or label. */
const VESSEL: Record<string, [string, string, string?]> = {
  milk: ['carton', '#7fb2dd'], oat: ['carton', '#d9b27a'], almond: ['carton', '#c08a5e'], soy: ['carton', '#a9bf78'], cream: ['smallcarton', '#e8c66f'], condensed: ['can', '#f1e2bf', '#5f86b5'],
  vanilla: ['pump', '#e3bd73'], caramel: ['squeeze', '#b9681f'], chocolate: ['squeeze', '#4d2717'], honey: ['jar', '#dd9420', '#e9c767'], brown_sugar: ['pump', '#8a4f22'], white_choc: ['squeeze', '#efe2c4'],
  maple: ['flask', '#8f4316'], lavender: ['pump', '#a68fc9'], cookie_butter: ['jar', '#a86a34', '#c43d32'], pistachio: ['jar', '#9caf57', '#e7e2d3'], irish_cream: ['spirit', '#c9a47c', '#5b3a28'],
  ice: ['ice', '#cfe2ec'], cocoa: ['tin', '#5a3222', '#8d5a3e'], hot_choc: ['tin', '#9c4a34', '#e8cfae'], cinnamon: ['spice', '#a8592a'], matcha: ['tin', '#6f9a4c', '#b9cf8d'], chai: ['carton', '#b0672f'], earl_grey: ['box', '#3e5f86'],
  tonic: ['bottle', '#cfe6ea', '#e2c23f'], gelato: ['tub', '#f3dfae'], coconut: ['carton', '#4fa08b'], protein: ['shake', '#6b4a8c'], pudding: ['box', '#d9a441'], pumpkin: ['can', '#d9772b', '#d9772b'], vodka: ['spirit', '#dfe9ec', '#8fa6b0'], coffee_liqueur: ['spirit', '#3a2015', '#c39a4b'],
};
/** An ice cube turned by [r] degrees around its middle. */
const cube = (x: number, y: number, r: number) => {
  const a = (r + 45) * Math.PI / 180, at = (k: number) => `${(x + 7.7 * Math.cos(a + k * Math.PI / 2)).toFixed(1)} ${(y + 7.7 * Math.sin(a + k * Math.PI / 2)).toFixed(1)}`;
  return `M${at(0)}L${at(1)}L${at(2)}L${at(3)}z`;
};

/** One ingredient, [h] high. */
export function Thing({ id, h }: { id: string; h: number }) {
  const [k, c, c2 = c] = VESSEL[id] ?? ['jar', '#999999'];
  const lab = '#f4efe4', cap = '#2b2f33';
  const shade = (d: string) => <path d={d} fill="url(#th-sh)" />;
  const P = (d: string, fill: string) => <><path d={d} fill={fill} />{shade(d)}</>;
  const art = {
    carton: () => <>{P('M14 26h32v54H14z', '#f3f1ec')}<path d="M14 26l5-13h22l5 13z" fill="#dedad1" /><path d="M18 8h24v6H18z" fill={c} /><path d="M14 48h32v32H14z" fill={c} />{shade('M14 26h32v54H14z')}<path d="M30 53c5 7 7 10 7 13.500a7 7 0 0 1-14 0C23 63 25 60 30 53z" fill="#fff" opacity=".85" /></>,
    smallcarton: () => <>{P('M15 42h30v38H15z', '#f3f1ec')}<path d="M15 42l5-10h20l5 10z" fill="#dedad1" /><path d="M19 27h22v6H19z" fill={c} /><path d="M15 58h30v22H15z" fill={c} />{shade('M15 42h30v38H15z')}</>,
    pump: () => <><path d="M28 14h4v14h-4z" fill={cap} /><path d="M18 9h16a3 3 0 0 1 3 3v3H27v-1h-9z" fill={cap} />{P('M23 24h14v7H23z', cap)}{P('M24 30h12c0 7 9 7 9 16v31a3 3 0 0 1-3 3H18a3 3 0 0 1-3-3V46c0-9 9-9 9-16z', c)}<path d="M15 52h30v18H15z" fill={lab} /><path d="M21 58h18M24 63h12" stroke={c} stroke-width="2.500" stroke-linecap="round" />{shade('M15 52h30v18H15z')}</>,
    squeeze: () => <>{P('M27.500 14l1-6h3l1 6 4 12H23.500z', cap)}{P('M20 26h20c5 3 6 8 6 14v36a4 4 0 0 1-4 4H18a4 4 0 0 1-4-4V40c0-6 1-11 6-14z', c)}<path d="M19 46c0-3 22-3 22 0v18c0 4-22 4-22 0z" fill={lab} /><path d="M24 56q3-5 6 0t6 0" stroke={c === '#efe2c4' ? '#b89d62' : c} stroke-width="2.500" fill="none" stroke-linecap="round" /></>,
    jar: () => <>{P('M17 32h26v9H17z', c2)}{P('M16 41h28c3 2 4 5 4 8v27a4 4 0 0 1-4 4H16a4 4 0 0 1-4-4V49c0-3 1-6 4-8z', c)}<path d="M12 53h36v16H12z" fill={lab} /><path d="M21 61h18" stroke={c} stroke-width="3" stroke-linecap="round" />{shade('M12 53h36v16H12z')}</>,
    flask: () => <>{P('M25 18h10v8H25z', cap)}{P('M26 26h8c0 9 14 13 14 32 0 14-6 22-9 22H21c-3 0-9-8-9-22 0-19 14-23 14-32z', c)}<circle cx="30" cy="59" r="10" fill={lab} /><path d="M30 52l2 4 4-1-2 4 3 2-5 2-2 4-2-4-5-2 3-2-2-4 4 1z" fill="#b5442a" /></>,
    spirit: () => <>{P('M25 6h10v10H25z', c2)}{P('M26 16h8v10c0 5 10 5 10 13v38a3 3 0 0 1-3 3H19a3 3 0 0 1-3-3V39c0-8 10-8 10-13z', c)}<path d="M16 46h28v22H16z" fill={lab} /><path d="M22 53h16M25 59h10" stroke={c2} stroke-width="2.500" stroke-linecap="round" />{shade('M16 46h28v22H16z')}</>,
    bottle: () => <>{P('M26 14h8v6h-8z', c2)}{P('M26.500 20h7c0 12 9 13 9 24v33a3 3 0 0 1-3 3h-19a3 3 0 0 1-3-3V44c0-11 9-12 9-24z', c)}<path d="M17.500 48h25v18h-25z" fill={c2} /><g fill="#fff" opacity=".8"><circle cx="25" cy="73" r="1.500" /><circle cx="33" cy="70" r="1.200" /><circle cx="35" cy="75" r="1.500" /></g>{shade('M17.500 48h25v18h-25z')}</>,
    tin: () => <>{P('M13 32h34v8H13z', c2)}{P('M15 40h30v40H15z', c)}<path d="M15 50h30v20H15z" fill={lab} /><circle cx="30" cy="60" r="6" fill={c} />{shade('M15 50h30v20H15z')}</>,
    spice: () => <>{P('M20 34h20v10H20z', cap)}{P('M19 44h22v33a3 3 0 0 1-3 3H22a3 3 0 0 1-3-3z', c)}<path d="M19 54h22v14H19z" fill={lab} /><path d="M24 61h12" stroke={c} stroke-width="3" stroke-linecap="round" />{shade('M19 54h22v14H19z')}</>,
    can: () => <>{P('M14 38h32v42H14z', c2)}<path d="M14 50h32v20H14z" fill={c === c2 ? lab : c} /><ellipse cx="30" cy="38" rx="16" ry="3.500" fill="#d3d7da" />{shade('M14 38h32v42H14z')}<circle cx="30" cy="60" r="6.500" fill={c2} /></>,
    box: () => <>{P('M13 36h34v44H13z', c)}<path d="M13 36l4-5h34l-4 5z" fill="#fff" opacity=".35" /><path d="M18 46h24v18H18z" fill={lab} /><path d="M23 53h14M26 58h8" stroke={c} stroke-width="2.500" stroke-linecap="round" /></>,
    tub: () => <>{P('M10 42h40v8H10z', '#efe9dd')}{P('M13 50h34l-4 30H17z', c)}<circle cx="30" cy="64" r="8" fill={lab} /><path d="M26 63a4 4 0 0 1 8 0l-4 7z" fill="#c98a4b" /></>,
    shake: () => <>{P('M20 24h20v10H20z', c)}{P('M18 34h24l2 43a3 3 0 0 1-3 3H19a3 3 0 0 1-3-3z', '#ece8f0')}<path d="M17.300 48h25.400l.8 18H16.500z" fill={c} />{shade('M18 34h24l2 43a3 3 0 0 1-3 3H19a3 3 0 0 1-3-3z')}</>,
    ice: () => <><path d="M9 46h42l-5 34H14z" fill="rgba(190,212,222,.28)" stroke="rgba(158,186,201,.9)" stroke-width="1.500" />{[[22, 54, -10], [36, 52, 12], [26, 68, 8], [39, 68, -8], [29, 42, 18]].map(([x, y, r]) => <path d={cube(x, y, r)} fill="rgba(228,241,248,.95)" stroke="#a5c0ce" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" />)}</>,
  }[k]!;
  return (
    <svg class="thing-art" width={h * 60 / 84} height={h} viewBox="0 0 60 84" aria-hidden="true">
      <defs><linearGradient id="th-sh" x1="0" x2="1" y1="0" y2="0"><stop offset="0" stop-color="#000" stop-opacity=".34" /><stop offset=".22" stop-color="#fff" stop-opacity=".26" /><stop offset=".4" stop-color="#fff" stop-opacity="0" /><stop offset="1" stop-color="#000" stop-opacity=".36" /></linearGradient></defs>
      <ellipse cx="30" cy="81" rx="21" ry="2.500" fill="#000" opacity=".28" />{art()}
    </svg>
  );
}
