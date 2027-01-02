// Screenshots of the real web build: `npm run build && npm run shots [-- out/dir]`.
// Starts `vite preview`, seeds a lived-in log (like AllScreensShots on the phone), opens each screen by its hash
// route and writes PNGs: portrait phone (393×852) and the dock's landscape (829×393).
import { spawn } from 'node:child_process';
import { mkdirSync } from 'node:fs';
import { createRequire } from 'node:module';

const require = createRequire(import.meta.url);
let chromium;
try { ({ chromium } = require('playwright')); } catch { ({ chromium } = require(`${process.env.NODE_PATH ?? ''}/playwright`)); }

const out = process.argv[2] ?? 'shots';
const only = process.argv[3]?.split(',');
mkdirSync(out, { recursive: true });
const server = spawn(process.execPath, ['node_modules/vite/bin/vite.js', 'preview', '--port', '4178', '--strictPort'], { stdio: 'pipe' });
process.on('exit', () => server.kill()); // a failed check must not leave the preview running
await new Promise((r) => server.stdout.on('data', (d) => String(d).includes('4178') && r()));
const url = 'http://localhost:4178/Luxe/';

const H = 3_600_000, D = 24 * H, now = Date.now();
const shot = (id, ago, drinkId, seconds, yieldMl, grindUsed, taste, extra = {}) => ({
  id, atMillis: now - ago, drinkId, beanId: 1, grindUsed, grindRec: 12, strengthDots: 2, brewTemp: 'M',
  seconds, firstDripSeconds: 14.1, yieldMl, taste, recipeId: null, mainStartS: null, doseG: null, ...extra,
});
const seed = {
  ...JSON.parse(process.env.SHOTS_SEED ?? '{}'),
  'machine.model': 'es601', 'machine.region': 'eu', 'tip.start': '1', 'tip.grind': '1', 'app.lang': 'en',
  'care.filter': String(Math.floor(now / 86_400_000) - 40), 'care.clean': String(Math.floor(now / 86_400_000) - 12), 'care.hd': '3',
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
const DRINK = Buffer.from('{"v":1,"name":"Iced maple latte","base":"espresso_double","milk":160,"ice":true,"plant":true,"cupx":[{"k":"OTHER","t":0,"x":"sciroppo d\'acero"}],"topx":[{"k":"CINNAMON","t":0,"x":""}],"by":"Giulia"}').toString('base64url');
const screens = {
  link_ask: { name: 'pair', code: 'x' },
  link_done: { name: 'pair', code: 'x', done: true },
  link_type: { name: 'setup' },
  link_on: { name: 'setup' },
  link_import: { name: 'import', code: DRINK },
  link_home: { name: 'home' },
  link_menu: { name: 'home', cat: 'menu' },
  link_share: { name: 'mine', id: 'my_c' },

  home: { name: 'home' },
  guest_home: { name: 'guest' },
  guest_pin: { name: 'guest' },
  menu: { name: 'home', cat: 'kitchen' },
  menu_all: { name: 'home', cat: 'menu' },
  recipe_needs: { name: 'guide', id: 'cr_pumpkin_cream', step: 0 },
  find_iced: { name: 'home', cat: 'iced' },
  find_espresso: { name: 'home', cat: 'espresso' },
  find_sweet: { name: 'home', cat: 'sweet' },
  find_froth: { name: 'home', cat: 'froth' },
  unlock: { name: 'unlock' },
  cup: { name: 'cup', id: 'espresso_single' },
  mine_new: { name: 'mine' },
  mine_edit: { name: 'mine', id: 'my_c' },
  mine_milk: { name: 'mine', id: 'my_c', page: 1 },
  mine_glass: { name: 'mine', id: 'my_b', page: 2 },
  mine_top: { name: 'mine', id: 'my_b', page: 3 },
  mine_name: { name: 'mine', page: 4 },
  mine_recipe: { name: 'guide', id: 'my_c', step: 0 },
  inventory: { name: 'inventory' },
  brew_basket: { name: 'guide', id: 'espresso_single', step: 0 },
  brew_grind: { name: 'guide', id: 'espresso_single', step: 1 },
  brew_start: { name: 'guide', id: 'espresso_single', step: 1 },
  brew_tamp: { name: 'guide', id: 'espresso_single', step: 2 },
  brew_lock: { name: 'guide', id: 'espresso_single', step: 3 },
  brew_select: { name: 'guide', id: 'espresso_single', step: 4 },
  timer: { name: 'guide', id: 'espresso_single', step: 5 },
  timer_run: { name: 'guide', id: 'espresso_single', step: 5 },
  timer_done: { name: 'guide', id: 'espresso_single', step: 5 },
  taste: { name: 'guide', id: 'recipe_latte', step: 9, shot: 7 },
  recipe: { name: 'guide', id: 'recipe_flat_white', step: 0 },
  recipe_jug: { name: 'guide', id: 'recipe_flat_white', step: 6 },
  recipe_froth: { name: 'guide', id: 'recipe_flat_white', step: 7 },
  recipe_pour: { name: 'guide', id: 'recipe_flat_white', step: 8 },
  coach_ask: { name: 'coach', shot: 7 },
  coach_bitter: { name: 'coach', shot: 6 },
  coach_details: { name: 'coach', shot: 6, details: true },
  log: { name: 'log' },
  beans: { name: 'beans' },
  care: { name: 'care' },
  care_menu: { name: 'care', topic: 'menu' },
  care_wrong: { name: 'care', topic: 'wrong' },
  care_clean: { name: 'care', topic: 'clean' },
  beans_edit: { name: 'beans', edit: 'edit', id: 1 },
  beans_new: { name: 'beans', edit: 'new' },
  beans_first: { name: 'beans' },
  beans_switch: { name: 'beans', edit: 'switch', id: 2 },
  settings: { name: 'setup' },
  news: { name: 'news' },
  can: { name: 'can' },
  puck: { name: 'puck', id: 'espresso_single' },
  puck_after: { name: 'puck', shot: 7 },
  puck_verdict: { name: 'puck', shot: 6 },
  puck_nokey: { name: 'puck', id: 'espresso_single' },
  support: { name: 'support' },
  support_thanks: { name: 'support' },
  support_july: { name: 'support' },
};
const allSizes = {
  phone: { width: 393, height: 852 }, small: { width: 360, height: 640 }, tablet: { width: 820, height: 1180 }, desk: { width: 1440, height: 900 }, dock: { width: 829, height: 393 },
  // iPhones on their side, with the safe-area insets iOS reports (notch on one side, the same inset mirrored on the
  // other, home bar at the bottom). Chromium has no notch, so the insets are set on the --sa-* properties instead.
  // They run as mobile, so the viewport tag (fit.ts) scales the dock's layout down to them as on the phone.
  iphone: { width: 812, height: 375, sa: { l: 44, r: 44, b: 21 }, mobile: true },
  iphone_safari: { width: 812, height: 330, sa: { l: 44, r: 44, b: 21 }, mobile: true },
  iphone_max: { width: 932, height: 430, sa: { l: 59, r: 59, b: 21 }, mobile: true },
  iphone_se: { width: 667, height: 375, mobile: true },
  // The iPhone app (ios/): upright the page lies under the clock and the camera, and over the home bar.
  app: { width: 402, height: 874, sa: { t: 62, b: 34 }, mobile: true },
  app_small: { width: 390, height: 844, sa: { t: 47, b: 34 }, mobile: true },
  app_se: { width: 375, height: 667, sa: { t: 20 }, mobile: true },
  // On its side the iPhone app was measured at scale 1 (fit.ts did not get to scale it), so both are looked at.
  app_side1: { width: 874, height: 402, sa: { l: 62, r: 62, b: 20 } },
  app_side: { width: 874, height: 402, sa: { l: 62, r: 62, b: 20 }, mobile: true },
};
// SHOTS_SIZES=app,app_side picks others; phone and dock by default.
const sizes = Object.fromEntries((process.env.SHOTS_SIZES ?? 'phone,dock').split(',').map((k) => [k, allSizes[k]]));

const browser = await chromium.launch();
await Promise.all(Object.entries(sizes).map(async ([size, { sa, mobile, ...viewport }]) => {
  const ctx = await browser.newContext({ viewport, deviceScaleFactor: Number(process.env.SHOTS_DPR ?? 2), locale: 'en-GB', 
    ...(mobile ? { isMobile: true, hasTouch: true, screen: viewport } : {}) });
  // On 'interactive', before the app's module runs (fit.ts reads the insets at start, as iOS gives them at once).
  if (sa) await ctx.addInitScript((sa) => document.addEventListener('readystatechange', () => {
    if (document.readyState !== 'interactive') return;
    const st = document.createElement('style');
    st.textContent = `:root:root { ${Object.entries(sa).map(([k, v]) => `--sa-${k}: ${v}px;`).join(' ')} }`;
    document.head.append(st);
  }), sa);
  // Every screen starts from the same seeded log (a timed shot on one page must not show up in the next one's log).
  await ctx.addInitScript((s) => { if (!sessionStorage.getItem('seeded')) { localStorage.clear(); for (const [k, v] of Object.entries(s)) localStorage.setItem(k, v); sessionStorage.setItem('seeded', '1'); } }, seed);
  for (const [name, route] of Object.entries(screens)) {
    if (only && !only.includes(name)) continue;
    const page = await ctx.newPage();
    // The timer runs on a fake clock: a whole shot (first drop at 14.1 s, stop at 32.2 s) in no time.
    if (name.startsWith('timer_')) await page.clock.install();
    // Puck screens: a Gemini key set, except the one that shows the check switched off.
    if (name.startsWith('puck')) await page.addInitScript((on) => { if (on) localStorage.setItem('gemini.key', 'test-key'); else localStorage.removeItem('gemini.key'); }, name !== 'puck_nokey');
    // "Buy me a coffee": snow in December, the counter in July.
    if (name.startsWith('support')) await page.clock.setSystemTime(new Date(name === 'support_july' ? '2027-07-15T10:00' : '2026-12-21T10:00'));
    if (name.startsWith('guest_')) await page.addInitScript(() => localStorage.setItem('guest.on', 'on'));
    // No coffee yet: Beans opens on its editor, without a way back.
    if (name === 'beans_first') await page.addInitScript(() => localStorage.removeItem('beans'));
    // SHOTS_SHELL=1: as inside the iPhone app, with nobody answering for the Swift half.
    if (process.env.SHOTS_SHELL) await page.addInitScript(() => { window.webkit = { messageHandlers: { luxe: { postMessage: async () => true } } }; });
    if (process.env.SHOTS_LANG) await page.addInitScript((l) => localStorage.setItem('app.lang', l), process.env.SHOTS_LANG);
    if (name.startsWith('link_')) await page.addInitScript((n) => {
      if (['link_on', 'link_import', 'link_home', 'link_menu'].includes(n)) localStorage.setItem('link.state', '{"r":"","k":"","d":"","s":"","c":0}'); else localStorage.removeItem('link.state');
      if (['link_home', 'link_menu'].includes(n)) localStorage.setItem('link.fresh', '{"my_b":"iPhone di Sara"}'); else localStorage.removeItem('link.fresh');
      localStorage.setItem('link.sign', 'David');
      localStorage.setItem('link.phone', n === 'link_ask' ? 'Pixel di David' : '');
    }, name);
    await page.goto(url + '#' + encodeURIComponent(JSON.stringify(route)));
    if (name.startsWith('timer_')) {
      await page.getByRole('button', { name: 'Start', exact: true }).click();
      await page.clock.runFor(14_100);
      await page.getByRole('button', { name: 'First drip', exact: true }).click();
      await page.clock.runFor(name === 'timer_done' ? 18_100 : 9_000);
      if (name === 'timer_done') await page.getByRole('button', { name: 'Stop', exact: true }).click();
      await page.clock.runFor(200);
    }
    if (name === 'link_type' || name === 'link_on') await page.locator('.link-card').evaluate((e) => document.querySelector('.scr').scrollTo(0, e.getBoundingClientRect().top + document.querySelector('.scr').scrollTop - 160));
    if (name === 'link_share') await page.getByText(/^(Share|Condividi)$/).first().click();
    if (name === 'guest_pin') await page.locator('.top-actions button').click();
    if (name === 'support_thanks') {
      await page.evaluate(() => { window.open = () => null; });
      await page.waitForTimeout(3000);
      await page.locator('.sup-act button').click();
      await page.waitForTimeout(500);
    }
    await page.waitForTimeout(name === 'brew_start' ? 8000 : name.startsWith('brew_') ? 3000 : name.startsWith('support') && name !== 'support_thanks' ? 5000 : 1200);
    // SHOTS_SCROLL=120: the page as it looks once scrolled.
    if (process.env.SHOTS_SCROLL) { await page.evaluate((y) => document.querySelector('.scr').scrollTo(0, y), Number(process.env.SHOTS_SCROLL)); await page.waitForTimeout(500); }
    await page.screenshot({ path: `${out}/${size}_${name}.png` });
    if (process.env.SHOTS_LOG) console.log(size, name, await page.evaluate(() => [innerWidth, visualViewport.scale, document.querySelector('.scr').scrollWidth, document.querySelector('.scr').scrollHeight]));
    if (name.startsWith('guest_')) await page.evaluate(() => localStorage.removeItem('guest.on'));
    await page.close();
  }
  await ctx.close();
}));
await browser.close();
server.kill();
console.log(`shots in ${out}/`);
process.exit(0);
