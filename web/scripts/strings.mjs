// Copies the Android app's strings (English + Italian) into the web app, so both say the same words.
// Run by `npm run strings` (and before dev/build). Source: app/src/main/res/values{,-it}/strings.xml.
import { readFileSync, writeFileSync, mkdirSync } from 'node:fs';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url));
const res = resolve(here, '../../app/src/main/res');
const out = resolve(here, '../src/gen');

function unescape(s) {
  return s
    .replace(/^"(.*)"$/s, '$1')
    .replace(/\\n/g, '\n').replace(/\\'/g, "'").replace(/\\"/g, '"').replace(/\\@/g, '@').replace(/\\\?/g, '?')
    .replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&quot;/g, '"').replace(/&apos;/g, "'").replace(/&amp;/g, '&');
}

function parse(file) {
  const xml = readFileSync(file, 'utf8').replace(/<!--[\s\S]*?-->/g, '');
  const map = {};
  for (const m of xml.matchAll(/<string\s+name="([^"]+)"[^>]*>([\s\S]*?)<\/string>/g)) map[m[1]] = unescape(m[2].trim());
  for (const m of xml.matchAll(/<plurals\s+name="([^"]+)"[^>]*>([\s\S]*?)<\/plurals>/g)) {
    for (const q of m[2].matchAll(/<item\s+quantity="([^"]+)">([\s\S]*?)<\/item>/g)) map[`${m[1]}#${q[1]}`] = unescape(q[2].trim());
  }
  return map;
}

mkdirSync(out, { recursive: true });
const en = parse(`${res}/values/strings.xml`);
const it = parse(`${res}/values-it/strings.xml`);
writeFileSync(`${out}/strings.en.json`, JSON.stringify(en, null, 0));
writeFileSync(`${out}/strings.it.json`, JSON.stringify(it, null, 0));
console.log(`strings: ${Object.keys(en).length} en, ${Object.keys(it).length} it`);
