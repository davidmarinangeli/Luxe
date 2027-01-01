// The App Store pictures: the simulator's screens (ios/store-shots.sh) with one line of words above each.
//   node scripts/store-frames.mjs <folder with en_home.jpg …> <out folder> [languages]
// Words: ios/store/texts.json. 1206 × 2622, the size Apple asks for (iPhone with Dynamic Island, medium), no transparency.
import { createRequire } from 'node:module';
import { existsSync, mkdirSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';
const require = createRequire(import.meta.url);
let chromium;
try { ({ chromium } = require('playwright')); } catch { ({ chromium } = require(`${process.env.NODE_PATH ?? ''}/playwright`)); }

const [from, to, langs] = process.argv.slice(2);
const root = new URL('../../', import.meta.url).pathname;
const texts = JSON.parse(readFileSync(`${root}ios/store/texts.json`, 'utf8'));
const font = readFileSync(`${root}app/src/main/res/font/plus_jakarta_sans.ttf`).toString('base64');
const ORDER = ['home', 'shot', 'coach', 'grind', 'kitchen', 'beans', 'cup'];
mkdirSync(to, { recursive: true });
const browser = await chromium.launch();
const page = await browser.newPage({ viewport: { width: 1206, height: 2622 }, deviceScaleFactor: 1 });
for (const l of langs?.split(',') ?? Object.keys(texts)) for (const [i, name] of ORDER.entries()) {
  const file = resolve(from, `${l}_${name}.jpg`);
  if (!existsSync(file)) { console.log('missing', file); continue; }
  const pic = `data:image/jpeg;base64,${readFileSync(file).toString('base64')}`;
  await page.setContent(`<!doctype html><meta charset="utf-8"><style>
    @font-face { font-family: J; font-weight: 200 800; src: url(data:font/ttf;base64,${font}); }
    * { box-sizing: border-box; margin: 0; }
    body { width: 1206px; height: 2622px; overflow: hidden; background: radial-gradient(90% 46% at 50% 62%, #5a4128 0%, #2b2826 46%, #1b1e21 100%); display: flex; flex-direction: column; align-items: center; }
    h1 { height: 436px; padding: 40px 84px 0; display: flex; align-items: center; justify-content: center; text-align: center; text-wrap: balance;
      font: 700 92px/1.14 J; letter-spacing: -.02em; color: #f4f5f6; }
    .phone { width: 988px; padding: 14px; border-radius: 128px; background: linear-gradient(135deg, #e9ecee, #8b9298 30%, #4d5358 55%, #c3c8cc); box-shadow: 0 50px 110px rgba(0,0,0,.5); }
    img { display: block; width: 960px; border-radius: 114px; }
  </style><h1><span>${texts[l].captions[name].replace(/\. (?=.)/, '.<br>')}</span></h1><div class="phone"><img src="${pic}"></div>`);
  await page.evaluate(() => Promise.all([document.fonts.ready, document.images[0].decode()]));
  // Never more than two lines, whatever the language.
  await page.evaluate(() => {
    const h = document.querySelector('h1'), lines = () => new Set([...h.firstChild.getClientRects()].map((r) => Math.round(r.top))).size;
    for (let s = 96; s >= 64 && (h.style.fontSize = `${s}px`, lines() > 2); s -= 2);
  });
  await page.screenshot({ path: `${to}/${l}_${i + 1}_${name}.jpg`, type: 'jpeg', quality: 92 });
}
await browser.close();
