import { beforeEach, describe, expect, it } from 'vitest';
import { isSnowSeason } from './coffeescene';
import { LANGS, setLang, t } from './i18n';
import { M } from './machine';
import { SUPPORT_NUDGE_KEY, cupPlace, shouldShowMilestone, supportUrl } from './screens/support';
import { set } from './store';

const SUPPORT_KEYS = [
  'support_sec', 'support_settings_hint', 'support_title', 'support_body', 'support_cta', 'support_note',
  'support_qr_title', 'support_qr_body', 'support_qr_done', 'support_thanks_title', 'support_thanks_body',
  'support_back', 'support_pour_again', 'support_milestone', 'support_milestone_open',
];

describe('Support ("Buy me a coffee")', () => {
  beforeEach(() => {
    set(SUPPORT_NUDGE_KEY, '');
  });

  it('exports supportUrl from Android WebDataExport', () => {
    expect(typeof M.supportUrl).toBe('string');
    if (M.supportUrl) {
      expect(supportUrl()).toMatch(/^https?:\/\//);
    }
  });

  it('shows milestone nudge at 3+ balanced shots until dismissed', () => {
    if (!supportUrl()) return;
    expect(shouldShowMilestone(2)).toBe(false);
    expect(shouldShowMilestone(3)).toBe(true);
    set(SUPPORT_NUDGE_KEY, 'dismissed');
    expect(shouldShowMilestone(3)).toBe(false);
  });

  it('has all support strings translated in every locale', () => {
    for (const lang of LANGS) {
      setLang(lang);
      for (const k of SUPPORT_KEYS) {
        const val = k === 'support_milestone' ? t(k, 3) : t(k);
        expect(val, `${lang}.${k}`).not.toBe(k);
        expect(val.trim().length, `${lang}.${k}`).toBeGreaterThan(0);
      }
    }
    setLang('en');
  });

  it('snows from December to February only', () => {
    const months = Array.from({ length: 12 }, (_, m) => isSnowSeason(new Date(2026, m, 15)));
    expect(months.flatMap((on, m) => (on ? [m + 1] : []))).toEqual([1, 2, 12]);
  });

  it('keeps the cup, the spouts and the words apart on every screen size', () => {
    for (const [w, h] of [[320, 568], [360, 640], [393, 852], [430, 932], [768, 1024]] as const) {
      const top = h - 300, g = cupPlace(w, h, top, false, true);
      expect(g.cup.y, `${w}x${h}`).toBeLessThan(top);
      expect(g.cup.h * 2, `${w}x${h}`).toBeLessThan(w); // the lock collar is about two cups wide
      expect(g.spoutY, `${w}x${h}`).toBeGreaterThan(0);
    }
    for (const [w, h] of [[667, 375], [829, 393], [1024, 768], [1920, 1080]] as const) {
      const g = cupPlace(w, h, 0, true, true);
      expect(g.cup.x - g.cup.h * 1.05, `${w}x${h}`).toBeGreaterThan(w * .54);
      expect(g.ground, `${w}x${h}`).toBeLessThan(g.cup.y);
    }
  });
});
