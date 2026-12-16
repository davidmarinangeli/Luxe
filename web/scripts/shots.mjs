// Screenshots of the real web build on a phone-sized page: `npm run build && npm run shots [-- out/dir]`.
// Starts `vite preview`, drives the app with Playwright and writes PNGs (dark and light).
import { spawn } from 'node:child_process';
import { mkdirSync } from 'node:fs';
import { createRequire } from 'node:module';

const require = createRequire(import.meta.url);
let chromium;
try { ({ chromium } = require('playwright')); } catch { ({ chromium } = require(`${process.env.NODE_PATH ?? ''}/playwright`)); }

const out = process.argv[2] ?? 'shots';
mkdirSync(out, { recursive: true });
const server = spawn('npx', ['vite', 'preview', '--port', '4178', '--strictPort'], { stdio: 'pipe' });
await new Promise((r) => server.stdout.on('data', (d) => String(d).includes('4178') && r()));
const url = 'http://localhost:4178/Luxe/';

const browser = await chromium.launch();
for (const theme of ['dark', 'light']) {
  const ctx = await browser.newContext({ viewport: { width: 393, height: 852 }, deviceScaleFactor: 2, locale: 'en-GB', colorScheme: theme });
  const page = await ctx.newPage();
  const shot = async (name) => { await page.waitForTimeout(700); await page.screenshot({ path: `${out}/${name}_${theme}.png` }); };
  await page.goto(url);
  await shot('setup');
  await page.getByText('ES601').click();
  await shot('home');
  await page.getByRole('button', { name: 'Espresso (single)' }).first().click().catch(() => page.locator('.tile').first().click());
  await page.getByRole('button', { name: 'Next' }).click();
  await page.getByLabel('coarser').click();
  await shot('brew_grind');
  await page.goBack();
  await page.getByRole('button', { name: 'Recipes' }).click();
  await page.locator('.tile', { hasText: 'Cappuccino' }).click();
  await page.getByRole('button', { name: 'Next' }).click();
  await shot('recipe');
  await page.goBack();
  await page.getByRole('button', { name: 'Community' }).click();
  await shot('community');
  await page.getByRole('button', { name: 'Espresso', exact: true }).click();
  await page.locator('.tile').first().click();
  for (let i = 0; i < 5; i++) await page.getByRole('button', { name: 'Next' }).click();
  await page.getByRole('button', { name: 'Start', exact: true }).click(); // last step → timer
  await page.getByRole('button', { name: 'Start', exact: true }).click(); // timer runs
  await page.waitForTimeout(2600);
  await page.getByRole('button', { name: 'Stop' }).click();
  await shot('timer');
  await ctx.close();
}
await browser.close();
server.kill();
process.exit(0);
console.log(`shots in ${out}/`);
