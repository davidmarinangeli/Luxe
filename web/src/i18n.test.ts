import { afterEach, describe, expect, it } from 'vitest';
import { LANGS, currentLang, langEnglishName, localeTag, parseLang, setLang, t, tp } from './i18n';
import { WEB_STRINGS } from './web-strings';

describe('i18n (en, it, de, cs)', () => {
  afterEach(() => { setLang('en'); });

  it('parses browser and saved language codes cleanly', () => {
    expect(parseLang('de-DE')).toBe('de');
    expect(parseLang('de-AT')).toBe('de');
    expect(parseLang('cs-CZ')).toBe('cs');
    expect(parseLang('cz')).toBe('cs');
    expect(parseLang('it-CH')).toBe('it');
    expect(parseLang('en-US')).toBe('en');
    expect(parseLang('fr-FR')).toBeNull();
  });

  it('keeps WEB_STRINGS key parity across all 4 languages', () => {
    const base = Object.keys(WEB_STRINGS.en).sort();
    for (const l of LANGS) {
      expect(Object.keys(WEB_STRINGS[l]).sort()).toEqual(base);
    }
  });

  it('maps locale tags and Gemini English names for every language', () => {
    expect(localeTag('en')).toBe('en-GB');
    expect(localeTag('it')).toBe('it-IT');
    expect(localeTag('de')).toBe('de-DE');
    expect(localeTag('cs')).toBe('cs-CZ');
    expect(langEnglishName('de')).toBe('German');
    expect(langEnglishName('cs')).toBe('Czech');
  });

  it('formats German and Czech strings and Czech few plurals (2–4)', () => {
    setLang('de');
    expect(currentLang()).toBe('de');
    expect(t('onb_lang_de')).toBe('Deutsch');
    expect(tp('ed_days_ago', 1)).toContain('1');
    expect(tp('ed_days_ago', 3)).toContain('3');

    setLang('cs');
    expect(t('onb_lang_cs')).toBe('Čeština');
    const one = tp('ed_days_ago', 1);
    const few = tp('ed_days_ago', 3);
    const many = tp('ed_days_ago', 5);
    expect(one).not.toBe(few);
    expect(few).not.toBe(many);
  });
});
