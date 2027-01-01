// Dock and phone linked for real: the relay (relay/, wrangler dev), the dock's own Kotlin code (LinkTest.dockForTheWebCheck)
// and two phones in the built web app. `npm run check:link [-- out/dir]`. Builds the web app itself, with the local relay.
import { spawn, spawnSync } from 'node:child_process';
import { existsSync, mkdirSync, mkdtempSync, readFileSync, writeFileSync } from 'node:fs';
import { createRequire } from 'node:module';
import { tmpdir } from 'node:os';
import { join, resolve } from 'node:path';

const require = createRequire(import.meta.url);
let chromium;
try { ({ chromium } = require('playwright')); } catch { ({ chromium } = require(`${process.env.NODE_PATH ?? ''}/playwright`)); }

const out = process.argv[2];
if (out) mkdirSync(out, { recursive: true });
const RELAY = 'http://localhost:8798';
const root = resolve(import.meta.dirname, '../..');
const dir = mkdtempSync(join(tmpdir(), 'luxe-link-'));
const kids = [];
const start = (cmd, args, cwd, ready) => new Promise((ok, no) => {
  const k = spawn(cmd, args, { cwd, stdio: 'pipe', detached: true, env: { ...process.env, WRANGLER_SEND_METRICS: 'false' } });
  kids.push(k);
  let log = '';
  const see = (d) => { log += d; if (ready && log.includes(ready)) ok(k); };
  k.stdout.on('data', see); k.stderr.on('data', see);
  k.on('exit', (c) => (c ? (console.error(log.slice(-3000)), no(new Error(`${cmd} ended`))) : null));
  if (!ready) ok(k);
});
const end = () => kids.forEach((k) => { try { process.kill(-k.pid); } catch { /* gone */ } });
process.on('exit', end);
for (const sig of ['SIGTERM', 'SIGINT']) process.on(sig, () => process.exit(1));
const fail = (m) => { console.error(`FAIL ${m}`); process.exit(1); };
process.on('unhandledRejection', (e) => fail(e?.stack ?? e));
const ok = (c, m) => { if (!c) fail(m); console.log(`ok   ${m}`); };
const until = async (what, f, ms = 40_000) => {
  for (const t = Date.now(); Date.now() - t < ms;) { const v = await f(); if (v) { console.log(`ok   ${what}`); return v; } await new Promise((r) => setTimeout(r, 250)); }
  fail(`${what}: ${JSON.stringify(dock())}`);
};
const dock = () => { try { return JSON.parse(readFileSync(join(dir, 'dock.json'), 'utf8')); } catch { return null; } };
const say = async (w) => { writeFileSync(join(dir, 'say'), w); await until(`the dock was told: ${w}`, () => !existsSync(join(dir, 'say')), 20_000); };

const built = spawnSync('npx', ['vite', 'build', '--outDir', join(dir, 'site')], { cwd: join(root, 'web'), env: { ...process.env, VITE_RELAY: RELAY } });
ok(built.status === 0, 'web app built');
await start('npx', ['wrangler', 'dev', '--port', '8798', '--inspector-port', '0', '--persist-to', join(dir, 'relay')], join(root, 'relay'), 'Ready on');
await start('npx', ['vite', 'preview', '--port', '4182', '--strictPort', '--outDir', join(dir, 'site')], join(root, 'web'), '4182');
await start('./gradlew', [':app:testDebugUnitTest', '--tests', '*LinkTest.dockForTheWebCheck', `-Prelay=${RELAY}`, `-PrelayDir=${dir}`, '--console=plain'], root);
await until('the dock offers a QR and a code', () => dock()?.qr && dock()?.code, 300_000);
console.log(`     QR ${dock().qr.length} characters`);

const browser = await chromium.launch();
const phone = async (values) => {
  const ctx = await browser.newContext({ viewport: { width: 393, height: 852 }, deviceScaleFactor: 2, serviceWorkers: 'block' });
  await ctx.addInitScript((v) => { if (!localStorage.getItem('machine.model')) Object.entries(v).forEach(([k, x]) => localStorage.setItem(k, x)); },
    { 'machine.model': 'es601', 'machine.region': 'eu', 'tip.start': '1', 'tip.grind': '1', 'app.lang': 'en', ...values });
  const page = await ctx.newPage();
  page.on('pageerror', (e) => fail(e.message));
  page.has = (k) => page.evaluate((x) => localStorage.getItem(x), k);
  page.shot = (n) => (out ? page.screenshot({ path: join(out, `${n}.png`) }) : null);
  return page;
};
const drink = (name) => JSON.stringify({ name, base: 'espresso_double', milk: 160, ice: true, plant: false, cupx: [], topx: [] });
const web = 'http://localhost:4182/Luxe/';

// By QR.
const a = await phone({ 'mydrink.my_phone': drink('Phone iced latte') });
await a.goto(web + new URL(dock().qr).hash);
await until('the secret leaves the address bar', () => !a.url().includes('pair='), 3_000);
await a.locator('.pair input').fill('Sara');
await a.shot('1-ask');
await a.getByRole('button', { name: 'Link', exact: true }).click();
await a.getByRole('heading', { name: 'Linked' }).waitFor();
ok((await a.has('mydrink.my_dock'))?.includes('Dock latte') && (await a.has('inv.oat')) === '1', 'the phone has the dock\'s drink and inventory');
ok((await a.has('gemini.key')) == null, 'the dock keeps its Gemini key');
await until('the dock has the phone\'s drink, with a dot', () => dock()?.settings['mydrink.my_phone'] && dock().settings['link.fresh'].includes('"my_phone":"Sara"'));
await until('and lists the phone', () => dock()?.phones.includes('Sara|1'));

// Edits both ways, deletion.
await say('new');
await a.getByRole('button', { name: 'Open Luxe' }).click();
await until('a drink made on the dock reaches the phone', () => a.has('mydrink.my_dock2'));
await a.locator('.nav2 button:has-text("Drinks") .due').waitFor();
await a.locator('.h2-kinds button:has(.news)').click();
await a.getByText('Dock mocha').waitFor();
await a.shot('2-dot');
await a.getByText('Dock mocha').click();
await until('opened: the dot goes', async () => (await a.has('link.fresh')) === '{}');
await a.evaluate(() => localStorage.removeItem('mydrink.my_phone'));
await until('deleted on the phone, gone on the dock', () => dock() && !dock().settings['mydrink.my_phone']);

// By code, with an untidy way of typing it.
const b = await phone({});
await until('a new code after the first phone', () => dock()?.code);
await b.goto(`${web}#${encodeURIComponent(JSON.stringify({ name: 'setup' }))}`);
await b.locator('.link-type input').fill(` ${dock().code.toLowerCase().replace(' ', '-')} `);
await b.locator('.link-type button').click();
await b.locator('.pair input').fill('Pixel');
await b.getByRole('button', { name: 'Link', exact: true }).click();
await b.getByRole('heading', { name: 'Linked' }).waitFor({ timeout: 40_000 });
ok((await b.has('mydrink.my_dock2')) != null, 'the second phone linked with the typed code');
await say('edit');
await until('an edit on the dock reaches both', async () => (await a.has('mydrink.my_dock')).includes('longer') && (await b.has('mydrink.my_dock')).includes('longer'), 60_000);

// A code nobody offers.
const c = await phone({});
await c.goto(`${web}#${encodeURIComponent(JSON.stringify({ name: 'pair', code: 'ABCD2345' }))}`);
await c.getByRole('button', { name: 'Link', exact: true }).click();
await c.locator('.pair-err').waitFor();
await c.shot('3-wrong-code');
ok((await c.has('link.state')) == null, 'a wrong code links nothing and says so');

await until('the dock lists both', () => dock()?.phones.length === 2);
await say('unlink');
await until('unlinked from the dock: both phones notice and keep their drinks', async () =>
  (await a.has('link.state')) == null && (await b.has('link.state')) == null && (await a.has('mydrink.my_dock')) != null, 60_000);
writeFileSync(join(dir, 'say'), 'stop');
await browser.close();
end();
console.log('link ok');
process.exit(0);
