import { describe, expect, it } from 'vitest';
import { LANGS, setLang, t } from './i18n';
import { M } from './machine';

const SUPPORT_KEYS = [
  'support_sec',
  'support_body',
  'support_cta',
  'support_qr_show',
  'support_qr_hide',
  'support_qr_hint',
  'support_open_failed',
];

describe('Support ("Buy me a bag of coffee")', () => {
  it('exports supportUrl from Android WebDataExport', () => {
    expect(typeof M.supportUrl).toBe('string');
    if (M.supportUrl) {
      expect(M.supportUrl).toMatch(/^https?:\/\//);
    }
  });

  it('has all support strings translated in every locale', () => {
    for (const lang of LANGS) {
      setLang(lang);
      for (const k of SUPPORT_KEYS) {
        const val = t(k);
        expect(val, `${lang}.${k}`).not.toBe(k);
        expect(val.trim().length, `${lang}.${k}`).toBeGreaterThan(0);
      }
    }
    setLang('en');
  });
});
