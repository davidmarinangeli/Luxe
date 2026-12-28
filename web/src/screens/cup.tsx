// The cup a drink is served in: this drink in each of them, a tap picks one. It then shows in the lists, under the spouts and in the log.
import { t } from '../i18n';
import { drinkName, type Drink } from '../machine';
import { DrinkGlass, glassOf } from '../glass';
import { vesselOf } from '../glassart';
import { CUPS } from '../cups';
import { cupOf, setCup, setCupForAll } from '../cupchoice';
import { useStore } from '../store';
import { Ghost, useDock } from '../ui';

export function CupPicker({ d }: { d: Drink }) {
  useStore();
  const dock = useDock(), mine = cupOf(d.id), spec = glassOf(d);
  // One size for all six, so they can be compared: the biggest that fits the narrowest tile.
  const all = CUPS.map((cup) => vesselOf({ ...spec, cup }));
  const scale = Math.min((dock ? 120 : 104) / (46 * Math.max(...all.map((v) => v.h))), (dock ? 104 : 140) / (46 * Math.max(...all.map((v) => v.h * v.ratio * (1 + 2 * v.side)))));
  return (
    <main class="page sub cup-page">
      <header class="cup-head"><h1 class="h title">{t('cup_title')}</h1><p>{drinkName(d)}</p></header>
      <div class="cup-grid" role="group" aria-label={t('cup_title')}>
        {CUPS.map((cup) => (
          <button key={cup} class={`cup-tile ${cup === mine ? 'on' : ''}`} aria-pressed={cup === mine} onClick={() => setCup(d.id, cup)}>
            <DrinkGlass spec={{ ...spec, cup }} scale={scale} /><span>{t(`cup_${cup}`)}</span>
          </button>
        ))}
      </div>
      <div class="cup-foot"><Ghost label={t('cup_every')} onClick={() => setCupForAll(mine)} /></div>
    </main>
  );
}
