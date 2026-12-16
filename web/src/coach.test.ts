// The web's coach against the phone's: gen/parity.json holds what Coach.kt answered for generated cases
// (WebParityExport on the Android side). Same inputs here, same answers expected.
import { describe, expect, it } from 'vitest';
import parity from './gen/parity.json';
import { advise, expectedSeconds, type Shot, type Taste, type PuckIssue } from './coach';

type Case = {
  case: number; shot: Shot; taste: Taste; earlier: Shot[]; history: Shot[]; settlingDone: number | null; beanDay: number | null;
  kind: string | null; recNow: number | null; puck: PuckIssue | null; expect: Record<string, any>;
};
const near = (a: unknown, b: unknown): boolean => {
  if (typeof b === 'number' && typeof a === 'number') return Math.abs(a - b) < 1e-9;
  if (Array.isArray(b) && Array.isArray(a)) return a.length === b.length && b.every((x, i) => near(a[i], x));
  return a === b;
};

describe('coach parity with the phone', () => {
  for (const c of (parity as unknown as { coach: Case[] }).coach) {
    it(`case ${c.case}: ${c.taste} → ${c.expect.step}`, () => {
      const a = advise(c.shot, c.taste, c.earlier, c.settlingDone, c.beanDay, c.kind ?? undefined, c.recNow, c.history, c.puck);
      const e = c.expect;
      expect({ step: a.step, reason: a.reason, source: a.source, notes: a.notes, confidence: a.confidence })
        .toEqual({ step: e.step, reason: e.reason, source: e.source, notes: e.notes, confidence: e.confidence });
      expect([a.puck ?? null, a.settlingDone ?? null, a.grindTo ?? null, a.strengthTo ?? null, a.tempTo ?? null, a.triedGrind ?? null])
        .toEqual([e.puck, e.settlingDone, e.grindTo, e.strengthTo, e.tempTo, e.triedGrind]);
      for (const [k, v] of Object.entries(e.reading as Record<string, unknown>)) {
        const got = (a.reading as unknown as Record<string, unknown>)[k] ?? null;
        expect(near(got, v), `reading.${k}: web ${JSON.stringify(got)} vs phone ${JSON.stringify(v)}`).toBe(true);
      }
      const hist = c.history.filter((s) => s.id !== c.shot.id);
      const exp = expectedSeconds(hist, c.shot.beanId, c.shot.drinkId, c.shot.yieldMl);
      expect(near(exp, e.expectedSeconds), `expectedSeconds: web ${JSON.stringify(exp)} vs phone ${JSON.stringify(e.expectedSeconds)}`).toBe(true);
    });
  }
});
