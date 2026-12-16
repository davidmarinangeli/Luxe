// Shot timer (TimerScreen on the phone): phases, the steel ring, then yield and the way to the taste.
// The web has no pump ear yet: Start is a tap, so it is the screen's one main action.
import { useEffect, useMemo, useState } from 'preact/hooks';
import { t, num } from '../i18n';
import { drinkById, M, type Drink } from '../machine';
import { PRE_INFUSION_S, expectedSeconds, mainRun, timeBand, usualYield, target, type Range, type Shot } from '../coach';
import { addMade, addShot, get, mineKey, num0, recKey, shots, tempKey, updateShot, DEFAULT_GRIND } from '../store';
import { Cta, Ghost, Icon, Lab } from '../ui';
import { s1, type Go } from '../nav';
import { BrewTags, Header } from './brew';

const SCALE_S = 40; // the ring's full turn

function Ring({ s, main, running, idle, window, done, estimated }: { s: number; main: number | null; running: boolean; idle: boolean; window: Range | null; done: boolean; estimated: boolean }) {
  const R = 118, C = 2 * Math.PI * R;
  const frac = (v: number) => Math.max(0, Math.min(1, v / SCALE_S));
  const shown = done && main != null ? main : s;
  const ticks = Array.from({ length: SCALE_S / 5 }, (_, i) => i * 5);
  return (
    <div class="tring steel">
      <svg viewBox="-150 -150 300 300" class="tring-svg">
        <circle r={R} class="tr-track" />
        {window ? <circle r={R} class="tr-band" stroke-dasharray={`${C * (frac(window[1]) - frac(window[0]))} ${C}`} stroke-dashoffset={-C * frac(window[0])} transform="rotate(-90)" /> : null}
        {shown > 0.05 ? <circle r={R} class={`tr-arc ${running ? 'run' : ''}`} stroke-dasharray={`${C * frac(shown)} ${C}`} transform="rotate(-90)" /> : null}
        {ticks.map((v) => <line class="tr-tick" x1={0} x2={0} y1={-R + 16} y2={-R + (v % 10 ? 22 : 26)} transform={`rotate(${(v / SCALE_S) * 360})`} />)}
      </svg>
      <div class="tring-face">
        {idle ? (
          <>
            <span class="lab">{t('timer_now_machine')}</span>
            <span class="h press">{t('timer_press').split('\n').map((l) => <span>{l}</span>)}</span>
          </>
        ) : (
          <>
            <span class="lab">{done && main != null ? t('seconds_main') : t('seconds')}</span>
            <span class="h huge">{s1(Math.floor(shown * 10) / 10)}</span>
            {done && estimated ? <span class="caption">{t('timer_total_est')}</span> : null}
          </>
        )}
      </div>
    </div>
  );
}

export function Timer({ d, from, go }: { d: Drink; from?: string; go: Go }) {
  const [startAt, setStartAt] = useState<number | null>(null);
  const [dripAt, setDripAt] = useState<number | null>(null);
  const [stopAt, setStopAt] = useState<number | null>(null);
  const [shot, setShot] = useState<Shot | null>(null);
  const [, tick] = useState(0);
  useEffect(() => {
    if (startAt == null || stopAt != null) return;
    const id = setInterval(() => tick((n) => n + 1), 100);
    return () => clearInterval(id);
  }, [startAt, stopAt]);
  const now = performance.now();
  const s = startAt == null ? 0 : ((stopAt ?? now) - startAt) / 1000;
  const drip = startAt != null && dripAt != null ? (dripAt - startAt) / 1000 : null;
  const espresso = d.kind === 'espresso';
  const dots = Number(get(`strength.${d.id}`) ?? d.defaultStrength);
  const history = useMemo(() => shots(), [shot]);
  const usual = usualYield(history, d.id, dots);
  const window = espresso ? expectedSeconds(history, null, d.id, usual) : null;
  const mineBand = espresso ? timeBand(history, null, d.id) : null;
  const lo = window?.[0] ?? M.community.shotMinS, hi = window?.[1] ?? M.community.shotMaxS;
  const main = shot ? mainRun(shot) : null;
  const done = stopAt != null;

  const stop = () => {
    const at = performance.now();
    setStopAt(at);
    const sec = (at - startAt!) / 1000;
    const saved = addShot({
      atMillis: Date.now(), drinkId: d.id, beanId: null,
      grindUsed: num0(mineKey(d.id)) ?? num0(recKey(d.id)) ?? DEFAULT_GRIND, grindRec: num0(recKey(d.id)),
      strengthDots: dots, brewTemp: d.kind === 'cold_pressed' ? null : get(tempKey) ?? 'M',
      seconds: Math.round(sec * 10) / 10, firstDripSeconds: drip != null ? Math.round(drip * 10) / 10 : null,
      yieldMl: null, taste: null, recipeId: from ?? null, mainStartS: null, doseG: null,
    });
    if (from) addMade(from);
    setShot(saved);
  };
  const reset = () => { setStartAt(null); setDripAt(null); setStopAt(null); setShot(null); };
  const fromD = drinkById(from);
  const windowLine = !espresso ? null
    : window && usual != null ? t('timer_window_expected', num(usual), s1(lo), s1(hi))
      : mineBand ? t('timer_window_mine', s1(lo), s1(hi)) : t('timer_window', lo, hi);
  const verdict = main == null ? '' : main < lo ? t('timer_window_under') : main > hi ? t('timer_window_over') : t('timer_window_in');
  const phase = (label: string, v: string | null) => <div class="phase"><span>{label}</span><b>{v ?? '—'}</b></div>;

  return (
    <main class="page timer">
      <Header title={t(d.name)} back=""><BrewTags d={d} cycle={false} /></Header>
      <div class="timer-body">
        <div class="timer-ring">
          <Ring s={s} main={main} running={startAt != null && !done} idle={startAt == null} window={espresso ? [lo, hi] : null} done={done} estimated={main != null} />
          {windowLine ? <p class="caption center window"><i class="swatch" />{windowLine}{done && verdict ? <> · <b>{verdict}</b></> : null}</p> : null}
        </div>
        <section class="glass card phases">
          <Lab>{t('phases')}</Lab>
          {phase(t('phase_pre'), done && main != null ? `${s1(PRE_INFUSION_S)} s` : null)}
          {phase(t('phase_main'), done && main != null ? `${s1(main)} s` : null)}
          {phase(t('phase_drip'), drip != null ? `${s1(drip)} s` : null)}
          {phase(t('phase_total'), startAt != null ? `${s1(s)} s` : null)}
        </section>
        {done && shot ? <YieldCard shot={shot} usual={usual} onChange={setShot} /> : (
          <p class="soft timer-note">{startAt == null ? t('timer_ready_manual') : dripAt == null && espresso ? t('timer_wait_drip') : t('timer_wait_stop')}</p>
        )}
        <div class="timer-actions">
          {startAt != null && !done && dripAt == null ? <Ghost wide icon="Drip" label={t('mark_drip')} onClick={() => setDripAt(performance.now())} /> : null}
          {done ? <Ghost wide icon="Refresh" label={t('timer_new')} onClick={reset} /> : null}
        </div>
        <div class="timer-cta">
          {startAt == null ? <Cta wide icon="Play" label={t('timer_start')} onClick={() => setStartAt(performance.now())} /> : null}
          {startAt != null && !done ? <Cta wide label={t('timer_stop')} onClick={stop} /> : null}
          {done ? (fromD ? <Cta wide label={t('timer_back_recipe', t(fromD.name))} onClick={() => go({ name: 'recipe', id: fromD.id, step: -1 }, true)} />
            : <Cta wide label={t('rate_taste')} onClick={() => go({ name: 'coach', shot: shot!.id }, true)} />) : null}
        </div>
      </div>
    </main>
  );
}

/** Yield · optional: starts at the usual cup (or the preset), "Weighed it" counts it as weighed. */
function YieldCard({ shot, usual, onChange }: { shot: Shot; usual: number | null; onChange: (s: Shot) => void }) {
  const preset = target(shot);
  const [g, setG] = useState(Math.round(usual ?? preset ?? 30));
  const weighed = shot.yieldMl != null;
  const save = (v: number | null) => { updateShot(shot.id, { yieldMl: v }); onChange({ ...shot, yieldMl: v }); };
  const step = (k: number) => { const v = Math.max(1, g + k); setG(v); if (weighed) save(v); };
  return (
    <section class="glass card yield">
      <Lab>{t('yield_label')}</Lab>
      <p class="soft">{usual != null && preset != null ? t('yield_explain_usual', num(preset), num(usual)) : preset != null ? t('yield_explain', num(preset)) : t('yield_no_target')}</p>
      <div class="stepper">
        <button class="rb steel" aria-label={t('yield_less')} onClick={() => step(-1)}>−</button>
        <span class="h big">{g}<small> g</small></span>
        <button class="rb steel" aria-label={t('yield_more')} onClick={() => step(1)}>+</button>
      </div>
      <button class={`ghost-btn glass wide ${weighed ? 'on' : ''}`} onClick={() => save(weighed ? null : g)}>
        <Icon name={weighed ? 'Check' : 'Scale'} size={18} /><span>{t('yield_measured')}</span>
      </button>
    </section>
  );
}
