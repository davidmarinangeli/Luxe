// When a tip may speak: the same cases as TipsTest on Android.
import { expect, test } from 'vitest';
import { due, type TipFacts } from './tips';
import V from './tipvectors.json';

test.each(V.cases.map((c) => [c.why, c] as const))('%s', (_, c) => {
  expect(due({ ...V.base, ...c.with } as TipFacts)).toEqual(c.due);
});
