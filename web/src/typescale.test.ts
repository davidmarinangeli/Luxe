// Eight sizes of text and no others (owner, 2026-12-26), as in TypeScaleTest on Android. 40 px and up are pictures of a number.
import look from './look.css?raw';
import styles from './styles.css?raw';
import welcome from './welcome.css?raw';
import { expect, test } from 'vitest';

test('only the type scale', () => {
  const scale = [12, 14, 16, 18, 20, 24, 28, 34];
  const odd = Object.entries({ styles, look, welcome }).flatMap(([f, css]) => css.split('\n').flatMap((l, n) =>
    [...l.matchAll(/\bfont(?:-size)?:[^;}]*?([\d.]+)px/g)].map((m) => Number(m[1])).filter((v) => v < 40 && !scale.includes(v)).map((v) => `${f}:${n + 1} ${v}`)));
  expect(styles.length).toBeGreaterThan(9999);
  expect(odd).toEqual([]);
});
