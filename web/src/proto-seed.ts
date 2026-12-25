// Sample data for the prototype, the same as scripts/shots.mjs.
const H = 3_600_000, D = 24 * H, now = Date.now();
const shot = (id: number, ago: number, drinkId: string, seconds: number, yieldMl: number, grindUsed: number, taste: string | null, extra: object = {}) => ({
  id, atMillis: now - ago, drinkId, beanId: 1, grindUsed, grindRec: 12, strengthDots: 2, brewTemp: 'M',
  seconds, firstDripSeconds: 14.1, yieldMl, taste, recipeId: null, mainStartS: null, doseG: null, ...extra,
});
export const SEED: Record<string, string> = {
  'machine.model': 'es601', 'machine.region': 'eu', 'app.lang': 'en',
  'care.filter': String(Math.floor(now / 86_400_000) - 62), 'care.clean': String(Math.floor(now / 86_400_000) - 12), 'care.hd': '3',
  'grind.mine.1.espresso_single': '13', 'grind.rec.1.espresso_single': '12', 'grind.rec.1.espresso_double': '12',
  'grind.mine.1.americano_single': '14', 'grind.rec.1.americano_double': '13', 'temp.1': 'LO',
  beans: JSON.stringify([
    { id: 1, name: 'Mokador 100% Arabica', roastEpochDay: Math.floor(now / 86_400_000) - 24, active: true },
    { id: 2, name: 'Lavazza Super Crema', roastEpochDay: -1, active: false },
    { id: 3, name: 'Gardelli Ethiopia', roastEpochDay: Math.floor(now / 86_400_000) - 120, active: false },
  ]),
  shots: JSON.stringify([
    shot(1, 2 * D + 2 * H, 'espresso_single', 29.4, 30, 12, 'balanced'),
    shot(2, 2 * D, 'espresso_single', 31.0, 31, 12, 'balanced'),
    shot(3, D + 4 * H, 'espresso_double', 31.1, 31, 12, 'balanced'),
    shot(4, D, 'espresso_single', 30.2, 30, 12, 'balanced'),
    shot(5, 5 * H, 'espresso_double', 30.5, 44, 12, 'balanced', { recipeId: 'recipe_cappuccino' }),
    shot(6, 2 * H, 'espresso_single', 37.7, 29, 13, 'bitter'),
    shot(7, 5 * 60_000, 'espresso_single', 32.8, 32, 13, null),
  ]),
  // A kitchen like AllScreensShots: oat milk and a few sauces in, vanilla syrup not (the Menu's unlock line names it).
  ...Object.fromEntries(['oat', 'caramel', 'chocolate', 'honey', 'cinnamon', 'cocoa', 'cream', 'tonic'].map((i) => [`inv.${i}`, '1'])),
  // Two drinks of the owner's own (MY_LATTE / MY_ICED in AllScreensShots).
  'mydrink.my_c': JSON.stringify({ name: 'Vanilla oat latte', base: 'espresso_double', milk: 180, froth: 'STEAMED', ice: false, plant: true, cupx: [{ k: 'VANILLA_SYRUP', t: 1, x: '' }], topx: [{ k: 'CINNAMON', t: 0, x: '' }] }),
  'mydrink.my_b': JSON.stringify({ name: 'Iced caramel latte', base: 'espresso_double', milk: 160, ice: true, plant: false, cupx: [{ k: 'CARAMEL_SAUCE', t: 2, x: '' }], topx: [{ k: 'CARAMEL_DRIZZLE', t: 0, x: '' }, { k: 'WHIPPED_CREAM', t: 0, x: '' }] }),
  'inv.oat.note': 'Oatly Barista', 'inv.chocolate.note': 'Lindt 70%',
  made: `froth_thick@${now - 3 * H};recipe_cortado@${now - 4 * H}`,
  // The bitter shot's after photo, read by Gemini (its JPEG is not seeded: the bezel shows empty).
  pucks: JSON.stringify([{ id: 1, atMillis: now - 2 * H, shotId: 6, stage: 'after', photo: 'none', verdict: 'Compact puck', checks: '+Dry surface\n!Dirty rim at 3 o\'clock', source: 'gemini', issue: 'ok' }]),
};
