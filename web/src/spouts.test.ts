import { expect, test } from 'vitest';
import { glassOf } from './glass';
import { inside } from './glassart';
import { M } from './machine';
import { fall, SPOUTS } from './spouts';

test('coffee starts at the spouts of the picture and stays in every glass', () => {
  expect(M.drinks.length).toBeGreaterThan(40);
  for (const s of Object.values(SPOUTS)) {
    expect(Math.abs(s.cx - s.left - (s.right - s.cx))).toBeLessThan(2);
    for (const d of M.drinks) for (const x of [s.left, s.right]) {
      const g = glassOf(d), f = fall(g, s, x);
      expect(f.x).toBe(x);
      expect(s.y, d.id).toBeLessThan(s.floor - g.h * s.scale);
      for (let t = 0; t <= 1; t += .02) {
        const at = (a: number, b: number, c: number) => (1 - t) ** 2 * a + 2 * t * (1 - t) * b + t * t * c;
        const up = (s.floor - at(f.y, f.bend, f.end)) / s.scale, floor = inside(g, 0).up;
        if (up <= g.h) expect(Math.abs(at(f.x, f.x, f.inX) - s.cx) / s.scale, `${d.id} at ${up.toFixed(0)}`).toBeLessThan(inside(g, Math.max(0, (up - floor) / (g.h - floor))).half);
      }
    }
  }
});
