// The pictures of the Google Play page (docs/play-store.md): the app's own screens with one line of words above each, 1440 × 2560,
// and the wide picture on top of the page, 1024 × 500.
//   node tools/play/frames.mjs <texts.json> <app/build/shots> <out folder> [languages]
// Words: ios/store/texts.json, the same as on the App Store. Screens: -Pplay -Pshots --tests '*StoreShots*', once per language.
import { createRequire } from 'node:module';
import { existsSync, mkdirSync, readFileSync } from 'node:fs';
const { chromium } = createRequire(import.meta.url)('playwright');

const [words, from, to, langs] = process.argv.slice(2);
const root = new URL('../../', import.meta.url).pathname;
const texts = JSON.parse(readFileSync(words, 'utf8'));
const font = readFileSync(`${root}app/src/main/res/font/plus_jakarta_sans.ttf`).toString('base64');
const SCREENS = { home: 'start', shot: 'timer', coach: 'coach_bitter', grind: 'g_espresso_double_1', kitchen: 'menu', beans: 'beans', cup: 'cup' };
const css = `@font-face { font-family: J; font-weight: 200 800; src: url(data:font/ttf;base64,${font}); } * { box-sizing: border-box; margin: 0; }
  h1 { font-family: J; font-weight: 700; letter-spacing: -.02em; line-height: 1.14; color: #f4f5f6; text-wrap: balance; }`;
const browser = await chromium.launch();
const page = await browser.newPage({ deviceScaleFactor: 1 });
/** The biggest size that keeps the words on [lines] lines, whatever the language. */
const fit = (max, min, lines) => page.evaluate(async ([max, min, lines]) => {
  await Promise.all([document.fonts.ready, ...[...document.images].map((i) => i.decode())]);
  const h = document.querySelector('h1');
  for (let s = max; s >= min; s -= 2) {
    h.style.fontSize = `${s}px`;
    if (new Set([...h.firstChild.getClientRects()].map((r) => Math.round(r.top))).size <= lines && h.firstChild.getBoundingClientRect().width <= h.clientWidth) break;
  }
}, [max, min, lines]);
for (const l of langs?.split(',') ?? Object.keys(texts)) {
  const dir = `${to}/${l}`; mkdirSync(dir, { recursive: true });
  const pic = (s) => { const f = `${from}/store_${l}_${s}.png`; if (!existsSync(f)) throw new Error(`missing ${f}`); return `data:image/png;base64,${readFileSync(f).toString('base64')}`; };
  const say = (name) => texts[l].captions[name].replace(/\. (?=.)/, '.<br>');
  await page.setViewportSize({ width: 1440, height: 2560 });
  for (const [i, [name, screen]] of Object.entries(SCREENS).entries()) {
    await page.setContent(`<!doctype html><meta charset="utf-8"><style>${css}
      body { width: 1440px; height: 2560px; overflow: hidden; background: radial-gradient(90% 46% at 50% 62%, #5a4128 0%, #2b2826 46%, #1b1e21 100%); }
      h1 { height: 440px; padding: 40px 90px 0; display: flex; align-items: center; justify-content: center; text-align: center; }
      .phone { width: 974px; margin: 0 auto; padding: 12px; border-radius: 84px; background: linear-gradient(135deg, #c9ced2, #6b7278 30%, #33383c 55%, #9aa1a6); box-shadow: 0 50px 110px rgba(0,0,0,.5); }
      img { display: block; width: 950px; border-radius: 72px; }
    </style><h1><span>${say(name)}</span></h1><div class="phone"><img src="${pic(screen)}"></div>`);
    await fit(104, 64, 2);
    await page.screenshot({ path: `${dir}/${i + 1}_${name}.png` });
  }
  // The wide picture: the shot being poured, straight out of the timer's screen.
  await page.setViewportSize({ width: 1024, height: 500 });
  await page.setContent(`<!doctype html><meta charset="utf-8"><style>${css}
    body { width: 1024px; height: 500px; overflow: hidden; background: #0d0e10; position: relative; }
    .scene { position: absolute; right: 0; top: 0; width: 560px; height: 500px; overflow: hidden; -webkit-mask: linear-gradient(90deg, transparent, #000 34%); }
    .scene img { position: absolute; width: 620px; left: -30px; top: -176px; }
    h1 { position: absolute; left: 60px; top: 0; width: 440px; height: 500px; display: flex; align-items: center; }
  </style><div class="scene"><img src="${pic('timer')}"></div><h1><span>${say('shot')}</span></h1>`);
  await fit(52, 34, 4);
  await page.screenshot({ path: `${dir}/feature.png` });
  console.log(l);
}
await browser.close();
