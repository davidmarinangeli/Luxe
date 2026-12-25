// One line of steps for the whole drink: what goes in the glass, the coffee, the milk, the finish. The recipe's own
// steps (steps.ts) with the espresso's six opened up in place, each told as two or three things to do.
import { num, t } from './i18n';
import { M, drinkById, drinkName, type Drink, type Profile } from './machine';
import { baseMilk, espressoBase, recipeSteps } from './steps';
import { pours as myPours } from './mine';
import { glassOf } from './glass';
import { get, mineKey, num0, recKey, tempKey } from './store';

export type Art = 'basket' | 'wheel' | 'panel' | 'tamp' | 'lock' | 'select' | 'brew' | 'jug' | 'froth' | 'frothgo' | 'glass';
export interface Beat { text: string; art: Art }
export interface GStep { key: string; phase: string; short: string; title: string; beats: Beat[]; why?: string; from: number }

const sentences = (s: string) => s.split(/(?<=[.:;])\s+(?=[A-Z*])/).map((x) => x.trim()).filter(Boolean);

export function guideSteps(d: Drink, p: Profile): { steps: GStep[]; base?: Drink; pours: number[] } {
  const own = d.kind === 'recipe' || !!d.mine;
  const espresso = ['espresso', 'americano', 'cold_pressed'].includes(d.kind);
  const base = espresso ? d : espressoBase(d);
  const grind = base ? num0(mineKey(base.id, undefined, p.grindMax)) ?? num0(recKey(base.id, undefined, p.grindMax)) ?? p.grindDefault : null;
  const rec = base ? num0(recKey(base.id, undefined, p.grindMax)) : null;
  const src = espresso ? [{ title: '', detail: '', guide: true }] : recipeSteps(d, base, baseMilk(d) ?? d.mine?.milk, grind, get(tempKey()) ?? 'M', p);
  const out: GStep[] = [];
  const at: number[] = []; // recipe step → our step
  const coffee = (from: number) => {
    const b = base!;
    const basket = t(M.baskets[b.basket ?? 'double'].name).toLowerCase().replace(/ basket$/, '');
    const dots = Number(get(`strength.${b.id}`) ?? b.defaultStrength);
    const word = b.kind === 'americano' ? 'Americano' : b.kind === 'cold_pressed' ? 'Cold pressed' : 'Espresso';
    const dose = b.doseG ? `${num(b.doseG)} g` : 'the right dose';
    const s = (key: string, short: string, title: string, beats: [string, Art][], why: string): GStep => ({ key, phase: 'Coffee', short, title, beats: beats.map(([text, art]) => ({ text, art })), why, from });
    out.push(
      s('basket', 'Basket', `${basket[0].toUpperCase()}${basket.slice(1)} basket in the cradle`, [
        [`Put the **${basket} basket** in the portafilter, dry and empty.`, 'basket'],
        ['Click the funnel on top.', 'basket'],
        ['Slide it into the cradle under the grinder, handle towards you.', 'basket']],
      'The machine weighs the coffee right there in the cradle. It reads which basket you fitted and sets the scale to zero by itself.'),
      s('grind', 'Grind', `Grind at ${grind}`, [
        [`Turn the wheel on the left side to **${grind}**. The display follows it.`, 'wheel'],
        [`Press **START GRIND**. It stops by itself at ${dose}.`, 'panel']],
      rec != null && rec !== grind ? `The machine recommends ${rec} for this coffee. ${grind} is the number you kept after tasting.` : `${grind} is what the machine recommends for this coffee. A higher number is coarser and runs faster.`),
      s('tamp', 'Tamp', 'Press the coffee flat', [
        ['Leave the funnel on and rest the portafilter on the counter.', 'tamp'],
        ['Press straight down until the tamper **meets the funnel**.', 'tamp'],
        ['Take the funnel off and wipe the rim.', 'tamp']],
      'The funnel stops the tamper at the right depth. If it is tilted, water finds the thin side and the shot runs unevenly.'),
      s('lock', 'Lock', 'Lock it in', [
        ['Hold the handle to the left, **orange dot to orange dot**.', 'lock'],
        ['Lift, then turn it right up to the lock arrow.', 'lock']],
      'If it stops early the seal is not closed, and water escapes around the rim instead of going through the coffee.'),
      s('select', 'Select', `Display on ${word}`, [
        [`Turn the centre dial until **${word}** lights up.`, 'select'],
        [`Press **STRENGTH** until ${dots === 1 ? 'one dot is' : dots === 2 ? 'two dots are' : 'three dots are'} lit.`, 'select']],
      'The machine keeps the last drink someone made, so check it even when you make the same one every day.'),
      s('brew', 'Brew', 'Start the shot', [
        ['Put your cup under the spouts.', 'brew'],
        ['Press **START BREW**. The seconds start by themselves.', 'brew']],
      'First a short push of water, then about nine seconds of rest while the coffee soaks. Nothing is wrong when it goes quiet.'),
    );
  };
  src.forEach((r: any, i) => {
    if (r.basket) { at[i] = out.length; return; }
    if (r.guide && base) { coffee(i); at[i] = out.length - 1; return; }
    at[i] = out.length;
    const last = i === src.length - 1, before = !out.some((x) => x.phase === 'Coffee') && base;
    const art: Art = r.jug ? 'jug' : r.froth ? 'froth' : 'glass';
    const phase = r.jug || r.froth ? 'Milk' : before ? 'Glass' : 'Finish';
    const short = r.jug ? 'Jug' : r.froth ? 'Froth' : last ? (/^pour/i.test(r.title) ? 'Pour' : 'Finish') : before ? 'Glass' : 'Pour';
    const beats: Beat[] = r.froth && p.frothMode !== 'manual' ? [
      { text: 'Set **MILK TYPE** to dairy or plant.', art: 'froth' }, { text: 'Put the jug on its base with the wand inside.', art: 'jug' },
      { text: `Choose **${r.title.replace(/^[^:]*:\s*/, '')}** and press **START FROTH**. It stops by itself.`, art: 'frothgo' }]
      : sentences(r.detail).map((text: string) => ({ text, art }));
    const why = r.jug ? 'Start with milk straight from the fridge: it gives the wand more time to build foam before the milk is hot.'
      : r.froth ? 'The wand heats and froths at the same time. It beeps three times when it is done, and the guide moves on.' : undefined;
    out.push({ key: `r${i}`, phase, short, title: r.title, beats, why, from: i });
  });
  const spec = glassOf(d);
  const raw = d.mine ? myPours(d.mine) : own ? spec.layers.map((_, i) => d.pours?.[i] ?? src.length - 1) : spec.layers.map(() => 0);
  return { steps: out, base, pours: raw.map((x) => at[Math.max(0, Math.min(src.length - 1, x))] ?? out.length - 1) };
}
export const _names = { drinkById, drinkName };
