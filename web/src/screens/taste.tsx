// "How was it?" (TasteAsk on the phone): the cup and three answers. The one question of the app, at the end of the guide
// and for a shot opened from the log.
import type { ComponentChildren } from 'preact';
import { t } from '../i18n';
import type { Drink } from '../machine';
import type { Taste } from '../coach';
import { glassOf } from '../glass';
import { useDark } from '../theme';
import { Icon, useDock } from '../ui';
import { BrewScene, tasteSpot } from './brewscene';

const TASTES: Taste[] = ['sour', 'balanced', 'bitter'];

export function TasteAsk({ d, fact, now, onTaste, children }: { d: Drink; fact: string; now?: Taste | null; onTaste: (x: Taste) => void; children?: ComponentChildren }) {
  return (
    <section class="taste2">
      <BrewScene d={d} dark={useDark()} spot={tasteSpot(useDock())} live={{ fills: glassOf(d).layers.map(() => 1), flow: false }} />
      <div class="t2-words">
        <h1 class="h g2-title">{t('coach_ask_short')}</h1>
        <p class="t2-fact">{fact}</p>
        <div class="t2-cards">{TASTES.map((k) => (
          <button aria-pressed={now === k} onClick={() => onTaste(k)}><b>{t(`taste_${k}`)}{now === k ? <Icon name="Check" size={15} /> : null}</b><span>{t(`coach_feel_${k}`)}</span></button>
        ))}</div>
        {children}
      </div>
    </section>
  );
}
