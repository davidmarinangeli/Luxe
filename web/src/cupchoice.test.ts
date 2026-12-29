import { beforeEach, expect, test, vi } from 'vitest';

/** One opening of the app: its modules start afresh, what is stored stays. */
const opening = async (see = false) => { vi.resetModules(); const m = await import('./cupchoice'), due = m.nudgeDue(); expect(m.nudgeDue()).toBe(due); if (due) m.nudged(false); expect(m.nudgeDue()).toBe(false); if (see) m.nudged(true); return due; };
beforeEach(() => localStorage.clear());

test('the cup says it can be tapped on the first, third and fifth opening, then no more', async () => {
  const said = []; for (let i = 0; i < 9; i++) said.push(await opening());
  expect(said).toEqual([true, false, true, false, true, false, false, false, false]);
});
test('never again once the cups were seen', async () => {
  expect(await opening()).toBe(true); expect(await opening(true)).toBe(false);
  for (let i = 0; i < 4; i++) expect(await opening()).toBe(false);
});
test('one cup for every drink leaves the count alone', async () => {
  await opening(true); const { setCupForAll } = await import('./cupchoice'); setCupForAll('drip'); expect(await opening()).toBe(false);
});
