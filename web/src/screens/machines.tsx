// The machines themselves, painted from the front like everything else one can touch (painted.tsx, things.tsx): light from above left, steel
// that shines, black glass. The proportions are measured on Ninja's own front photos, point by point, so each model is recognised by what
// makes it that one. Painted by us: no photo and no name of Ninja's in it. The Android app draws the same shapes from assets/things.json
// (`npm run companion`), so: rectangles, circles and paths of M L Q C only, no transforms.

const INK = '#16191b', STEEL = 'url(#mc-steel)', DARK = 'url(#mc-dark)', CAN = 'url(#mc-can)';

export const MachineDefs = () => (
  <>
    <linearGradient id="mc-steel" x1="0" x2="1" y1="0" y2="0"><stop offset="0" stop-color="#8d9499" /><stop offset=".16" stop-color="#eef0f1" /><stop offset=".45" stop-color="#c2c7ca" /><stop offset=".78" stop-color="#d9dcde" /><stop offset="1" stop-color="#8f969b" /></linearGradient>
    <linearGradient id="mc-can" x1="0" x2="1" y1="0" y2="0"><stop offset="0" stop-color="#6f767b" /><stop offset=".14" stop-color="#f4f5f6" /><stop offset=".3" stop-color="#b4babe" /><stop offset=".62" stop-color="#d7dadc" /><stop offset=".84" stop-color="#f7f8f8" /><stop offset="1" stop-color="#686f74" /></linearGradient>
    <linearGradient id="mc-back" x1="0" x2="0" y1="0" y2="1"><stop offset="0" stop-color="#6c7378" /><stop offset=".3" stop-color="#a9afb3" /><stop offset="1" stop-color="#c6cacd" /></linearGradient>
    <linearGradient id="mc-dark" x1="0" x2="1" y1="0" y2="0"><stop offset="0" stop-color="#17191b" /><stop offset=".18" stop-color="#565c61" /><stop offset=".5" stop-color="#26292c" /><stop offset="1" stop-color="#131517" /></linearGradient>
    <linearGradient id="mc-glass" x1="0" x2="0" y1="0" y2="1"><stop offset="0" stop-color="#2e3336" /><stop offset=".22" stop-color="#15181a" /><stop offset="1" stop-color="#0b0d0e" /></linearGradient>
    <linearGradient id="mc-knob" x1="0" x2="0" y1="0" y2="1"><stop offset="0" stop-color="#fbfcfc" /><stop offset=".48" stop-color="#b3b9bd" /><stop offset=".54" stop-color="#dfe2e4" /><stop offset="1" stop-color="#7e868b" /></linearGradient>
    <linearGradient id="mc-tray" x1="0" x2="0" y1="0" y2="1"><stop offset="0" stop-color="#8b9297" /><stop offset="1" stop-color="#d4d8da" /></linearGradient>
    <linearGradient id="mc-cof" x1="0" x2="0" y1="0" y2="1"><stop offset="0" stop-color="#d99a4e" /><stop offset=".2" stop-color="#8a4f27" /><stop offset=".34" stop-color="#3a2015" /><stop offset="1" stop-color="#20110a" /></linearGradient>
  </>
);

/** Photo points to the picture: [k] the scale, [x0] [y0] the photo's point that lands on [x] [y]. */
type At = { k: number; x0: number; y0: number; x: number; y: number };
const r1 = (n: number) => Math.round(n * 100) / 100;

/** [id]: es301 | es351 | es352 | es501 | es601 | es701. [at] moves and scales it, for a machine inside another picture. */
export function Machine({ id, at }: { id: string; at: At }) {
  const X = (v: number) => r1((v - at.x0) * at.k + at.x), Y = (v: number) => r1((v - at.y0) * at.k + at.y), L = (v: number) => r1(v * at.k);
  const R = (x: number, y: number, x2: number, y2: number, r: number, fill: string, o?: number) => <rect x={X(x)} y={Y(y)} width={L(x2 - x)} height={L(y2 - y)} rx={L(r)} fill={fill} opacity={o} />;
  const P = (d: string, fill: string, o?: number) => { let n = 0; return <path d={d.replace(/-?[\d.]+/g, (v) => String(n++ % 2 ? Y(+v) : X(+v)))} fill={fill} opacity={o} />; };
  const line = (d: string, c: string, w: number, o?: number) => { let n = 0; return <path d={d.replace(/-?[\d.]+/g, (v) => String(n++ % 2 ? Y(+v) : X(+v)))} fill="none" stroke={c} stroke-width={L(w)} stroke-linecap="round" opacity={o} />; };
  const knob = (x: number, y: number, r: number) => <><circle cx={X(x)} cy={Y(y + r * .16)} r={L(r * 1.1)} fill="#000" opacity=".4" /><circle cx={X(x)} cy={Y(y)} r={L(r)} fill="url(#mc-knob)" /></>;
  const foot = (x: number, x2: number, y: number) => <ellipse cx={X((x + x2) / 2)} cy={Y(y)} rx={L((x2 - x) / 2 + 40)} ry={L(30)} fill="#000" opacity=".3" />;
  const slot = (x: number, y: number, w = 88, h = 40) => R(x, y, x + w, y + h, 9, '#1b1e20');
  const holes = (x: number, x2: number, y: number, n: number) => Array.from({ length: n * 2 }, (_, i) => { const w = (x2 - x) / n; return R(x + (i % n) * w + w * .24, y + (i < n ? 0 : 30), x + (i % n) * w + w * .78, y + (i < n ? 0 : 30) + 17, 7, '#25292c'); });
  /** The lit part of the display: two numbers, the basket's bars, the milk. */
  const digits = (x: number, y: number, s: number) => <>{[0, 1].map((i) => { const a = x + i * s * 1.25, h = s * 1.5; return <>{line(`M${a} ${y}L${a + s * .8} ${y}L${a + s * .8} ${y + h}L${a} ${y + h}L${a} ${y}`, '#fff', s * .2)}{i ? line(`M${a} ${y + h / 2}L${a + s * .8} ${y + h / 2}`, '#fff', s * .2) : null}</>; })}</>;
  const bars = (x: number, y: number) => <>{[0, 1, 2].map((i) => R(x + i * 36, y, x + i * 36 + 28, y + 11, 3, '#fff'))}</>;
  const shot = (x: number, top: number, cup: number, w = 250, h = 250, one = false) => (
    <>
      {one ? line(`M${x} ${top}L${x} ${cup + h * .5}`, '#8a4f27', 13) : <>{line(`M${x - 60} ${top}L${x - 52} ${cup + h * .5}`, '#8a4f27', 12)}{line(`M${x + 58} ${top}L${x + 52} ${cup + h * .5}`, '#8a4f27', 12)}</>}
      {P(`M${x - w / 2} ${cup}C${x - w / 2 - 8} ${cup + h * .6} ${x - w * .4} ${cup + h} ${x - w * .2} ${cup + h}L${x + w * .2} ${cup + h}C${x + w * .4} ${cup + h} ${x + w / 2 + 8} ${cup + h * .6} ${x + w / 2} ${cup}Z`, '#eef4f6', .55)}
      {P(`M${x - w * .41} ${cup + h * .3}C${x - w * .42} ${cup + h * .62} ${x - w * .3} ${cup + h * .88} ${x - w * .16} ${cup + h * .88}L${x + w * .16} ${cup + h * .88}C${x + w * .3} ${cup + h * .88} ${x + w * .42} ${cup + h * .62} ${x + w * .41} ${cup + h * .3}Z`, 'url(#mc-cof)')}
      {line(`M${x - w * .46} ${cup + 10}Q${x - w * .47} ${cup + h * .5} ${x - w * .34} ${cup + h * .78}`, '#fff', 9, .9)}
    </>
  );
  /** The group with the portafilter in it, seen from the front of its handle. */
  const group = (x: number, top: number, w: number, r: number, cy: number, dark: boolean) => (
    <>
      {R(x - w / 2 + 20, top, x + w / 2 - 20, top + 90, 8, dark ? DARK : CAN)}
      {R(x - w / 2, top + 72, x + w / 2, top + 146, 14, dark ? DARK : CAN)}{R(x - w / 2, top + 72, x + w / 2, top + 79, 3, '#000', .35)}
      {R(x - w / 2 + 22, top + 94, x - w / 2 + 62, top + 126, 6, INK)}<circle cx={X(x - w / 2 + 42)} cy={Y(top + 117)} r={L(7)} fill="#e2552c" />
      {R(x - r * 1.240, top + 140, x + r * 1.240, cy + r * .55, 10, CAN)}
      {!dark || id === 'es501' ? <>{P(`M${x - 92} ${cy + 50}L${x - 40} ${cy + 78}L${x - 52} ${cy + 104}L${x - 86} ${cy + 92}Z`, '#a9afb3')}{P(`M${x + 92} ${cy + 50}L${x + 40} ${cy + 78}L${x + 52} ${cy + 104}L${x + 86} ${cy + 92}Z`, '#a9afb3')}</> : null}
      <circle cx={X(x)} cy={Y(cy + 8)} r={L(r + 7)} fill="#000" opacity=".45" /><circle cx={X(x)} cy={Y(cy)} r={L(r + 3)} fill="#6d747a" /><circle cx={X(x)} cy={Y(cy)} r={L(r - 4)} fill="url(#mc-knob)" />
      {line(`M${x - r * .62} ${cy - r * .5}Q${x} ${cy - r * 1.050} ${x + r * .62} ${cy - r * .5}`, '#fff', 8, .9)}
    </>
  );
  const shelf = (x: number, x2: number, y: number) => <>{P(`M${x + 24} ${y}L${x2 - 24} ${y}L${x2} ${y + 62}L${x} ${y + 62}Z`, 'url(#mc-tray)')}{holes(x + 34, x2 - 34, y + 12, 6)}{R(x - 4, y + 58, x2 + 4, y + 84, 8, STEEL)}</>;
  /** The jug on its froth base, and the whisk's arm over it. */
  const jug = (x: number, x2: number, y: number, y2: number, arm: number, from: number) => (
    <>
      {R(arm - 12, from, arm + 12, y + 20, 4, CAN)}
      {P(`M${arm - 24} ${y - 210}L${arm + 24} ${y - 210}L${arm + 28} ${y - 130}L${arm + 100} ${y - 138}Q${arm + 126} ${y - 136} ${arm + 126} ${y - 106}L${arm + 120} ${y - 76}Q${arm + 112} ${y - 62} ${arm + 90} ${y - 62}L${arm + 46} ${y - 62}L${arm + 30} ${y - 6}L${arm - 10} ${y - 6}L${arm - 16} ${y - 90}Z`, DARK)}
      {P(`M${x} ${y2 - 4}L${x2} ${y2 - 4}L${x2 + 12} ${y2 + 106}L${x - 12} ${y2 + 106}Z`, DARK)}
      {R(x, y, x2, y2, 16, CAN)}<ellipse cx={X((x + x2) / 2)} cy={Y(y + 6)} rx={L((x2 - x) / 2)} ry={L(13)} fill="#5d6469" />
      {R(x, y2 - 128, x2, y2 - 120, 2, '#000', .28)}{R(x, y2 - 78, x2, y2 - 70, 2, '#000', .28)}
      {R((x + x2) / 2 - 14, y + 20, (x + x2) / 2 + 74, y2 + 6, 16, DARK)}{R((x + x2) / 2 - 10, y + 14, (x + x2) / 2 + 70, y + 32, 9, '#e8eaeb')}
    </>
  );
  /** Under the grinder: the cradle the portafilter slides into. */
  const cradle = (x: number, x2: number, y: number) => <>{P(`M${x + 36} ${y}L${x2} ${y}L${x2} ${y + 180}L${x2 - 60} ${y + 210}L${x2 - 76} ${y + 150}L${x + 86} ${y + 150}L${x + 54} ${y + 210}L${x + 10} ${y + 200}L${x + 10} ${y + 66}L${x + 36} ${y + 60}Z`, '#1a1d1f')}{line(`M${x + 90} ${y + 104}Q${(x + x2) / 2} ${y + 172} ${x2 - 90} ${y + 104}`, '#4a5055', 13)}{R((x + x2) / 2 - 64, y + 150, (x + x2) / 2 + 64, y + 214, 8, '#202427')}</>;
  const base = (a: number, b: number, c: number, d: number, y: number, y2: number) => (
    <>
      {R(a + 30, y2 - 14, d - 30, y2 + 14, 10, '#0c0e0f')}{P(`M${a + 50} ${y - 76}L${d - 50} ${y - 76}L${d} ${y + 4}L${a} ${y + 4}Z`, 'url(#mc-tray)')}{holes(a + 62, b - 24, y - 56, 7)}{holes(b + 30, c - 30, y - 56, 7)}
      {P(`M${a} ${y}L${b} ${y}L${b} ${y2}L${a + 44} ${y2}Q${a} ${y2} ${a} ${y2 - 44}Z`, STEEL)}{P(`M${c} ${y}L${d} ${y}L${d} ${y2 - 44}Q${d} ${y2} ${d - 44} ${y2}L${c} ${y2}Z`, STEEL)}
      {R(b + 5, y, c - 5, y + 74, 3, STEEL)}{R(b + 5, y + 74, c - 5, y2, 3, INK)}{R(a, y, d, y + 7, 3, '#fff', .55)}
    </>
  );

  if (id === 'es501' || id === 'es601') {
    const six = id === 'es601', dy = six ? 0 : -70;
    const top = six ? 236 : 228, low = six ? 628 : 614, l = six ? 484 : 504, r = six ? 1446 : 1426;
    return (
      <>
        {foot(380, 1550, 1706 + dy)}
        {R(430, 640, 1508, 1500 + dy, 8, 'url(#mc-back)')}{R(1488, 690, 1508, 1470 + dy, 4, '#24282a')}
        {six ? <>{R(390, 262, 560, 350, 14, DARK)}{R(378, 330, 560, 384, 12, '#25292b')}{R(380, 368, 776, 668, 10, CAN)}</> : <>{R(396, 310, 580, 640, 14, DARK)}{[420, 440, 460, 480].map((x) => R(x, 420, x + 5, 626, 2, '#fff', .14))}{R(398, 424, 520, 438, 3, '#c9ced1')}</>}
        {R(1400, 322, 1550, 660, 16, STEEL)}{R(1400, 320, 1552, 366, 14, '#25292b')}
        {R(six ? 384 : 406, 660, 778, 990 + dy * .7, 10, CAN)}{R(six ? 384 : 406, 660, 778, 672, 3, '#000', .22)}
        {cradle(six ? 392 : 424, 772, 1050 + dy * .6)}{P(`M382 ${980 + dy * .6}L778 ${980 + dy * .6}L776 ${1062 + dy * .6}L412 ${1062 + dy * .6}L382 ${1040 + dy * .6}Z`, DARK)}{P(`M568 ${1032 + dy * .6}L590 ${1032 + dy * .6}L579 ${1050 + dy * .6}Z`, '#cfd3d5')}
        {six ? R(350, 1262, 436, 1482, 38, DARK) : <>{R(350, 950, 436, 1142, 24, DARK)}{R(328, 1184, 452, 1392, 30, DARK)}</>}
        {[798, 1052].map((x) => <>{slot(x, 1322 + dy)}{slot(x, 1440 + dy, 88, 60)}</>)}
        {shelf(770, 1164, 1214 + dy)}{base(372, 766, 1170, 1560, 1548 + dy, 1700 + dy)}
        {jug(1180, 1518, six ? 1018 : 966, six ? 1432 : 1362, 1430, 660)}{R(1520, 1240 + dy, 1544, 1372 + dy, 10, INK)}
        {group(966, low - 8, 420, 86, six ? 810 : 798, !six)}{shot(966, six ? 900 : 868, 1000 + dy * .6, 256, 244)}
        {P(`M${l + 22} ${top}L${r - 22} ${top}Q${r} ${top} ${r} ${top + 22}L${r} ${low - 22}Q${r} ${low} ${r - 24} ${low}L1160 ${low}L1136 ${low - 22}L796 ${low - 22}L772 ${low}L${l + 24} ${low}Q${l} ${low} ${l} ${low - 22}L${l} ${top + 22}Q${l} ${top} ${l + 22} ${top}Z`, STEEL)}
        {six ? <>{P(`M${l + 24} ${top + 5}L${r - 24} ${top + 5}Q${r - 5} ${top + 5} ${r - 5} ${top + 24}L${r - 5} 488L${l + 5} 488L${l + 5} ${top + 24}Q${l + 5} ${top + 5} ${l + 24} ${top + 5}Z`, 'url(#mc-glass)')}{R(l + 5, 488, r - 5, 496, 1, '#fff', .7)}</>
          : R(l + 6, top + 6, r - 6, low - 28, 18, 'url(#mc-glass)')}
        {digits(572, six ? 352 : 344, 56)}{bars(six ? 886 : 890, six ? 338 : 331)}{[[624, 280], [820, 280], [1306, 280]].map(([x, y]) => <circle cx={X(x)} cy={Y(y)} r={L(16)} fill="none" stroke="#fff" stroke-width={L(5)} />)}
        {R(1262, 372, 1288, 396, 5, '#fff')}{[638, 660].map((x) => <circle cx={X(x)} cy={Y(450)} r={L(6)} fill="#fff" />)}
        {R(736, 334, 740, 428, 2, '#fff', .4)}{R(1192, 334, 1196, 428, 2, '#fff', .4)}
        {(six ? [570, 658, 1112, 1272, 1362] : [586, 670, 1105, 1260, 1348]).map((x) => <>{knob(x, six ? 525 : 514, 27)}</>)}{knob(966, six ? 530 : 522, 45)}
        {(six ? [570, 658, 1274, 1362] : [586, 670, 1260, 1344]).map((x) => <circle cx={X(x)} cy={Y(six ? 584 : 572)} r={L(16)} fill={six ? '#a3aaae' : '#2c3033'} />)}
      </>
    );
  }
  if (id === 'es701') return (
    <>
      {foot(330, 1670, 1800)}
      {R(378, 600, 1640, 1530, 8, 'url(#mc-back)')}{R(1622, 620, 1640, 1500, 4, '#24282a')}
      {R(318, 106, 560, 216, 14, DARK)}{R(304, 206, 560, 270, 12, '#25292b')}{R(306, 258, 776, 608, 12, CAN)}{R(1500, 220, 1690, 606, 18, STEEL)}{R(1500, 218, 1692, 262, 14, '#25292b')}
      {R(312, 604, 776, 1150, 10, CAN)}{R(312, 604, 776, 612, 3, '#000', .25)}
      {/* The lever that tamps: what makes it a Pro. */}
      {R(188, 868, 330, 950, 12, STEEL)}{P('M108 668Q108 652 126 652L236 652Q252 654 256 672L298 870L190 870L180 838L152 806Z', CAN)}{line('M118 672Q184 690 246 670', '#6d747a', 9)}
      {P('M318 1136L772 1136L772 1380Q740 1400 690 1386L672 1352L412 1352L392 1388Q340 1400 318 1376Z', DARK)}{P('M368 1210L724 1210L680 1330L404 1330Z', '#0d0f10')}{line('M404 1290Q540 1344 676 1290', '#4a5055', 13)}{P('M514 1180L536 1180L525 1196Z', '#cfd3d5')}
      {[800, 1098].map((x) => <>{slot(x, 1346, 100, 46)}{slot(x, 1480, 100, 60)}</>)}
      {shelf(770, 1228, 1236)}{base(316, 766, 1232, 1680, 1628, 1784)}
      {jug(1228, 1668, 950, 1470, 1548, 606)}{R(1664, 1250, 1676, 1400, 6, INK)}
      {group(998, 558, 480, 98, 820, false)}{shot(998, 900, 1000, 276, 264)}
      {P('M462 108L1534 108Q1562 108 1562 136L1562 546Q1560 582 1524 582L1230 582L1196 552L800 552L766 582L476 582Q438 580 436 546L436 136Q436 108 462 108Z', STEEL)}{R(478, 114, 1520, 500, 20, 'url(#mc-glass)')}
      {digits(556, 244, 60)}{bars(900, 222)}{[[615, 154], [820, 154], [1381, 154]].map(([x, y]) => <circle cx={X(x)} cy={Y(y)} r={L(18)} fill="none" stroke="#fff" stroke-width={L(5)} />)}{R(1408, 264, 1436, 290, 5, '#fff')}
      {R(734, 216, 738, 330, 2, '#fff', .4)}{R(1259, 216, 1263, 330, 2, '#fff', .4)}{[658, 683].map((x) => <circle cx={X(x)} cy={Y(358)} r={L(6)} fill="#fff" />)}
      {[546, 683, 820, 1177, 1313, 1452].map((x) => <>{knob(x, 436, 31)}</>)}{knob(998, 455, 70)}
      {[[484, 608], [621, 745], [1252, 1376], [1389, 1513]].map(([x, x2]) => <>{R(x, 522, x2, 540, 8, '#70787d')}{R(x + 4, 522, x2 - 4, 530, 4, '#fff', .8)}</>)}
    </>
  );
  // The Minis: narrower, one grinder beside one group, the crown on the left side. The black one has a steam wand, the steel one froths by itself.
  const plus = id !== 'es301', body = plus ? 'url(#mc-steel)' : DARK;
  return (
    <>
      {foot(90, 780, 1010)}
      {R(118, 320, 750, 850, 8, 'url(#mc-back)')}{R(736, 330, 752, 840, 4, '#24282a')}
      {R(134, 60, 374, 130, 14, DARK)}{R(450, 68, 616, 100, 12, DARK)}{R(108, 116, 764, 350, 18, body)}{plus ? null : R(752, 150, 780, 312, 12, DARK)}
      {R(74, 396, 126, 506, 14, plus ? STEEL : DARK)}{[84, 94, 104].map((x) => R(x, 400, x + 4, 502, 2, '#000', .3))}
      {R(120, 342, 388, 588, 8, CAN)}{R(116, 580, 380, 628, 12, DARK)}{cradle(110, 386, 620)}
      {P('M118 800L736 800L772 905L96 905Z', 'url(#mc-tray)')}{holes(170, 336, 850, 5)}{holes(420, 644, 850, 6)}<ellipse cx={X(704)} cy={Y(877)} rx={L(36)} ry={L(9)} fill={INK} />
      {R(80, 900, 790, 1008, 34, plus ? STEEL : DARK)}{R(80, 900, 790, 922, 8, plus ? '#fff' : '#d9dcde', plus ? .5 : 1)}
      {plus ? null : <>{slot(432, 756, 184, 22)}{slot(432, 808, 184, 24)}</>}
      {plus ? <>{R(676, 340, 714, 800, 14, CAN)}{R(668, 690, 722, 806, 18, CAN)}{R(716, 404, 762, 492, 12, INK)}</> : <>{R(690, 340, 706, 838, 6, CAN)}{P('M678 424L716 424L720 462L764 458Q778 460 776 476L772 502Q768 516 752 516L718 518L712 566L682 566Z', DARK)}</>}
      {R(410, 676, 656, 712, 8, 'url(#mc-tray)')}{holes(424, 642, 680, 7).slice(0, 7)}{R(408, 708, 658, 724, 6, plus ? STEEL : DARK)}
      {R(400, 340, 660, 392, 12, plus ? CAN : DARK)}{R(412, 364, 434, 384, 4, INK)}{R(446, 388, 490, 442, 6, CAN)}
      {shot(528, 470, 506, 180, 190, true)}
      <circle cx={X(552)} cy={Y(426)} r={L(68)} fill="#000" opacity=".45" /><circle cx={X(552)} cy={Y(420)} r={L(64)} fill="#5f666b" /><circle cx={X(552)} cy={Y(420)} r={L(57)} fill="url(#mc-knob)" />
      {R(144, 80, 728, 318, 20, STEEL)}{P('M166 84L706 84Q724 84 724 102L724 242L148 242L148 102Q148 84 166 84Z', 'url(#mc-glass)')}
      {digits(198, 134, 29)}{[0, 1, 2].map((i) => R(362 + i * 26, 184, 380 + i * 26, 192, 2, '#fff'))}{R(341, 122, 344, 178, 1, '#fff', .4)}{R(525, 122, 528, 178, 1, '#fff', .4)}{[304, 318].map((x) => <>{R(x, 146, x + 4, 158, 1, '#fff')}{R(x, 164, x + 4, 176, 1, '#fff')}</>)}
      {[228, 310, 558, 640].map((x) => <>{knob(x, 241, 21)}</>)}{knob(435, 237, 30)}
      {(plus ? [200, 282, 363, 446, 530, 612] : [200, 282, 530, 612]).map((x) => <>{R(x, 277, x + 58, 292, 7, '#6d757a')}{R(x + 3, 277, x + 55, 283, 3, '#fff', .75)}</>)}
    </>
  );
}

/** Where each model stands in its own picture of 200 by 190; a Mini is smaller next to the others, as it is on the counter. */
const AT: Record<string, At> = {
  es501: { k: .1215, x0: 945, y0: 1640, x: 100, y: 183 }, es601: { k: .1215, x0: 955, y0: 1712, x: 100, y: 183 }, es701: { k: .1045, x0: 900, y0: 1800, x: 100, y: 183 },
  es301: { k: .174, x0: 430, y0: 1012, x: 100, y: 183 }, es351: { k: .174, x0: 430, y0: 1012, x: 100, y: 183 }, es352: { k: .174, x0: 430, y0: 1012, x: 100, y: 183 },
};
export function MachineArt({ id }: { id: string }) {
  return <svg class="machine-art" viewBox="0 0 200 190" aria-hidden="true"><defs><MachineDefs /></defs><Machine id={id} at={AT[id] ?? AT.es601} /></svg>;
}
