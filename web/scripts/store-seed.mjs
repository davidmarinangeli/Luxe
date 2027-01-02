// The kitchen in the App Store pictures (ios/store-shots.sh): `node scripts/store-seed.mjs de` prints the settings to start
// with, as JSON. Coffees are places, never brands: a store picture must not carry anyone's trade mark.
const H = 3_600_000, D = 24 * H;
export function storeSeed(lang, now = Date.now()) {
  const day = Math.floor(now / 86_400_000);
  const shot = (id, ago, drinkId, seconds, mainStartS, yieldMl, grindUsed, taste, extra = {}) => ({
    id, atMillis: now - ago, drinkId, beanId: 1, grindUsed, grindRec: 12, strengthDots: 2, brewTemp: 'M',
    seconds, firstDripSeconds: null, yieldMl, taste, recipeId: null, mainStartS, doseG: null, ...extra,
  });
  return {
    'machine.model': 'es601', 'machine.region': 'eu', 'app.lang': lang, 'nudge.cup': '9', theme: 'auto',
    'care.filter': String(day - 40), 'care.clean': String(day - 12), 'care.hd': '3',
    'grind.mine.1.espresso_double': '12', 'grind.rec.1.espresso_double': '12', 'grind.mine.1.espresso_single': '13', 'grind.rec.1.espresso_single': '12',
    'grind.mine.1.americano_double': '14', 'grind.rec.1.americano_double': '13', 'temp.1': 'M',
    beans: JSON.stringify([
      { id: 1, name: 'Ethiopia Guji', roastEpochDay: day - 12, active: true },
      { id: 2, name: 'Brazil Cerrado', roastEpochDay: day - 27, active: false },
      { id: 3, name: 'Colombia Huila', roastEpochDay: day - 41, active: false },
    ]),
    'bean.meta.1': JSON.stringify({ roastLevel: 'light' }), 'bean.meta.2': JSON.stringify({ roastLevel: 'dark' }), 'bean.meta.3': JSON.stringify({ roastLevel: 'medium' }),
    shots: JSON.stringify([
      shot(1, 4 * D, 'espresso_double', 36.4, 10.2, 44, 12, 'balanced'), shot(2, 3 * D, 'espresso_double', 37.1, 10.4, 45, 12, 'balanced'),
      shot(3, 2 * D, 'espresso_double', 35.8, 10.1, 43, 12, 'balanced', { recipeId: 'recipe_cappuccino' }), shot(4, D, 'espresso_double', 36.9, 10.3, 45, 12, 'balanced'),
      shot(5, 20 * 60_000, 'espresso_double', 43.6, 10.2, 44, 11, 'bitter'),
    ]),
    ...Object.fromEntries(['oat', 'caramel', 'chocolate', 'honey', 'cinnamon', 'cocoa', 'cream', 'vanilla'].map((i) => [`inv.${i}`, '1'])),
    made: `recipe_cortado@${now - 30 * H};recipe_flat_white@${now - 52 * H}`,
  };
}
if (process.argv[1]?.endsWith('store-seed.mjs')) console.log(JSON.stringify(storeSeed(process.argv[2] ?? 'en')));
