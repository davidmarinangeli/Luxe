import en from './gen/strings.en.json';
import it from './gen/strings.it.json';
import { WEB_STRINGS } from './web-strings';

export type Lang = 'en' | 'it';
const tables: Record<Lang, Record<string, string>> = { en: { ...en, ...WEB_STRINGS.en }, it: { ...it, ...WEB_STRINGS.it } };

export function detectLang(): Lang {
  const saved = localStorage.getItem('app.lang');
  if (saved === 'en' || saved === 'it') return saved;
  return navigator.language.toLowerCase().startsWith('it') ? 'it' : 'en';
}

let lang: Lang = detectLang();
export const currentLang = () => lang;
export function setLang(l: Lang) {
  lang = l;
  localStorage.setItem('app.lang', l);
  document.documentElement.lang = l;
}

/** Android-style formatting: %1$s, %1$d, %2$s… and %% (the same strings.xml as the phone app). */
export function t(key: string, ...args: (string | number)[]): string {
  const raw = tables[lang][key] ?? tables.en[key] ?? key;
  let i = 0;
  return raw
    .replace(/%(\d+)\$[sd]|%[sd]/g, (m, n) => String(args[n ? Number(n) - 1 : i++] ?? m))
    .replace(/%%/g, '%');
}

/** 9 → "9", 22.5 → "22.5" (or "22,5" in Italian). */
export function num(n: number): string {
  return n.toLocaleString(lang === 'it' ? 'it-IT' : 'en-GB', { maximumFractionDigits: 1 });
}

/** Plurals from strings.xml (`key#one` / `key#other`). */
export function tp(key: string, n: number, ...args: (string | number)[]): string {
  const k = `${key}#${n === 1 ? 'one' : 'other'}`;
  return t(k, ...(args.length ? args : [n]));
}
