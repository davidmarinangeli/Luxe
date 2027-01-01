// The shot, heard or timed by hand (LuxeViewModel's timer on the phone). With the microphone allowed it listens for the
// pump (ear.ts): the first pulse starts it, the run after the pre-infusion pause is the extraction, and the end of that
// run stops and saves it. Without the mic, Start and Stop are taps.
import { useEffect, useMemo, useRef, useState } from 'preact/hooks';
import { num, t } from './i18n';
import { M, type Drink, type Profile } from './machine';
import { PRE_INFUSION_S, expectedSeconds, timeBand, usualYield, type Shot } from './coach';
import { activeBean, addMade, addShot, get, mineKey, num0, recKey, shots, tempKey } from './store';
import { Ear, type EarState } from './ear';
import { MAIN_MIN_MS, coldQuietMs, pumpRun, runStart } from './pump';
import { linkBefore } from './puck';
import { chime } from './sound';
import { countShot } from './count';

/** Half-second rounding of the window edges, as the phone writes them. */
const half = (v: number) => num(Math.round(v * 2) / 2);
/** What is happening in the machine right now, for the word over the seconds. */
export type Moment = 'wait' | 'water' | 'push' | 'soak' | 'build' | 'pour' | 'in' | 'long' | 'done';

/**
 * Listens while [active] (the guide's brew step) and until a running shot ends. [recipeId] is the drink the shot is for
 * when it is not the shot itself. [initial]: a shot already done, when the guide comes back from the puck check.
 */
export function useShot({ d, p, active, recipeId, initial, onSaved }: { d: Drink | undefined; p: Profile; active: boolean; recipeId: string | null; initial: Shot | null; onSaved: (s: Shot) => void }) {
  const [startAt, setStartAt] = useState<number | null>(null);
  const [dripAt, setDripAt] = useState<number | null>(null);
  const [stopAt, setStopAt] = useState<number | null>(null);
  const [shot, setShot] = useState<Shot | null>(initial);
  const [mainStartS, setMainStartS] = useState<number | null>(null);
  const [heard, setHeard] = useState(false);
  // An americano heard from its start whose espresso has not begun: the pump pours the water first.
  const [water, setWater] = useState(false);
  const [pumpOn, setPumpOn] = useState(false);
  const [ear, setEarState] = useState<EarState>('off');
  const [, tick] = useState(0);
  // The pump's state machine runs on refs: its events come from the audio thread, outside a render.
  const live = useRef({ startAt: null as number | null, dripAt: null as number | null, stopped: false, runAt: 0, offAt: 0, byEar: false, pulses: 0, main: null as number | null, pumpOn: false, waterDone: false, water: false });
  const stopRef = useRef<(at: number) => void>(() => {});
  // Cold-pressed only: ends the shot once the pump has been silent for coldQuietMs.
  const quiet = useRef(0);
  const earRef = useRef<Ear | null>(null);
  const micOn = get('audio.pump') !== 'off' && Ear.supported();
  const americano = d?.kind === 'americano';
  const cold = d?.kind === 'cold_pressed';

  const begin = (at: number, byEar = false) => {
    clearTimeout(quiet.current);
    Object.assign(live.current, { startAt: at, dripAt: null, stopped: false, runAt: 0, offAt: 0, byEar, pulses: 0, main: null, waterDone: false, water: false });
    setShot(null); setStopAt(null); setDripAt(null); setMainStartS(null); setStartAt(at); setWater(false);
    chime('shotStart');
  };
  const onPump = (on: boolean, at: number) => {
    const L = live.current;
    L.pumpOn = on; setPumpOn(on);
    if (on) {
      clearTimeout(quiet.current);
      if (L.startAt == null) {
        begin(at, true); setHeard(true);
        L.water = !!americano; setWater(!!americano);
      }
      if (L.startAt != null && !L.stopped && L.waterDone && L.water) {
        // The water is in; the espresso starts now and is timed like any shot.
        L.startAt = at; L.dripAt = null; setStartAt(at); setDripAt(null);
        L.water = false; setWater(false);
      }
      if (L.startAt != null && !L.stopped) {
        // The run after the pre-infusion pause is the main extraction.
        const start = runStart(at - L.offAt, L.pulses, L.main != null, L.byEar, cold);
        if (start === 'again') { Object.assign(L, { startAt: at, dripAt: null, pulses: 0, main: null }); setStartAt(at); setDripAt(null); setMainStartS(null); }
        L.runAt = Math.max(at, L.startAt);
        if (start === 'main') { L.main = (L.runAt - L.startAt) / 1000; setMainStartS(L.main); }
      }
      return;
    }
    if (L.startAt == null || L.stopped || L.runAt === 0) return;
    L.offAt = at;
    const run = pumpRun(at - L.runAt, L.pulses, !!americano, L.waterDone, cold);
    if (run === 'main') {
      if (L.main == null) { L.main = (L.runAt - L.startAt) / 1000; setMainStartS(L.main); }
      stopRef.current(at);
    } else if (run === 'water') { L.waterDone = true; L.runAt = 0; }
    else if (run === 'burst') {
      // The shot ends where the last burst did, once no other has followed.
      L.pulses++; L.runAt = 0;
      clearTimeout(quiet.current);
      quiet.current = window.setTimeout(() => stopRef.current(at), coldQuietMs(at - L.startAt));
    } else { L.pulses++; L.runAt = 0; }
  };
  const listen = () => {
    if (!earRef.current) earRef.current = Ear.pump(p.mainsHz, (on, at) => onPump(on, at), setEarState);
    void earRef.current.start();
  };
  const running = startAt != null && stopAt == null;
  const listenNow = active && !!d && !shot;
  // Listen at once where the browser already allows the mic; else "Enable microphone" asks with a tap.
  useEffect(() => {
    if (!listenNow || !micOn) return;
    let gone = false;
    void Ear.granted().then((g) => { if (g && !gone) listen(); });
    return () => { gone = true; clearTimeout(quiet.current); earRef.current?.stop(); earRef.current = null; setPumpOn(false); live.current.pumpOn = false; };
  }, [listenNow, d?.id]);
  useEffect(() => {
    if (!running) return;
    // To the next tenth, not "a tenth from now": else the count skips one every second or so.
    let id = 0;
    const next = () => { id = window.setTimeout(() => { tick((n) => n + 1); next(); }, 101 - ((performance.now() - startAt!) % 100)); };
    next();
    return () => clearTimeout(id);
  }, [running]);

  const timed = d?.kind === 'espresso'; // the time window is about espresso shots only
  const scale = p.grindMax;
  const dots = d ? Number(get(`strength.${d.id}`) ?? d.defaultStrength) : 2;
  const grind = d ? num0(mineKey(d.id, undefined, scale)) ?? num0(recKey(d.id, undefined, scale)) ?? p.grindDefault : p.grindDefault;
  const history = useMemo(() => shots(), [shot?.id]);
  const beanId = activeBean()?.id ?? null;
  const usual = d ? usualYield(history, d.id, dots) : null;
  const expected = timed ? expectedSeconds(history, beanId, d.id, usual) : null;
  const mine = timed ? timeBand(history, beanId, d.id) : null;
  const band: [number, number] = expected ?? mine ?? [M.community.shotMinS, M.community.shotMaxS];

  const total = shot ? shot.seconds : startAt == null ? 0 : ((stopAt ?? performance.now()) - startAt) / 1000;
  const mainAt = shot ? shot.mainStartS : mainStartS;
  // Timed by hand, or stopped by hand with the main run unheard: the extraction is the total less the machine's
  // pre-infusion, as the coach reads it.
  const estimate = timed && mainAt == null && (!heard || !running) && total - PRE_INFUSION_S > (running ? 0 : 3);
  const main = mainAt != null ? Math.max(0, total - mainAt) : estimate ? total - PRE_INFUSION_S : null;

  const stop = (at = performance.now()) => {
    const L = live.current;
    if (!d || L.startAt == null || L.stopped) return;
    L.stopped = true;
    clearTimeout(quiet.current);
    chime('shotEnd');
    // Stopped by hand during a long pump run: that run was the main extraction.
    if (L.main == null && !L.water && L.pumpOn && L.runAt > 0 && at - L.runAt >= MAIN_MIN_MS) { L.main = (L.runAt - L.startAt) / 1000; setMainStartS(L.main); }
    setStopAt(at);
    const sec = (at - L.startAt) / 1000, drip = L.dripAt != null ? (L.dripAt - L.startAt) / 1000 : null;
    const r1 = (v: number) => Math.round(v * 10) / 10;
    const saved = addShot({
      atMillis: Date.now(), drinkId: d.id, beanId, grindUsed: grind, grindRec: num0(recKey(d.id, undefined, scale)),
      strengthDots: dots, brewTemp: d.tempControl === false ? null : get(tempKey()) ?? 'M',
      seconds: r1(sec), firstDripSeconds: drip != null ? r1(drip) : null,
      yieldMl: null, taste: null, recipeId, mainStartS: L.main != null ? r1(L.main) : null, doseG: null,
      grindMax: scale,
    });
    if (recipeId) addMade(recipeId);
    linkBefore(saved.id);
    void countShot();
    setShot(saved);
    onSaved(saved);
  };
  stopRef.current = stop;
  const reset = () => {
    clearTimeout(quiet.current);
    Object.assign(live.current, { startAt: null, dripAt: null, stopped: false, runAt: 0, pulses: 0, main: null, waterDone: false, water: false });
    setWater(false); setStartAt(null); setDripAt(null); setStopAt(null); setShot(null); setMainStartS(null); setHeard(false);
  };
  const drip = () => { if (live.current.dripAt == null) { live.current.dripAt = performance.now(); setDripAt(live.current.dripAt); } };

  const moment: Moment = shot ? 'done' : !running ? 'wait' : water ? 'water'
    // Cold-pressed pumps in bursts: between two the machine is silent, and that is right.
    : cold && ear === 'listening' && !pumpOn ? 'soak'
    : main == null ? (timed ? ((heard ? pumpOn : total < 1.5) ? 'push' : 'soak') : 'pour')
      : main < 4 ? 'build' : !timed || main < band[0] ? 'pour' : main <= band[1] ? 'in' : 'long';
  const windowLine = !timed ? null
    : expected && usual != null ? t('timer_window_expected', num(usual), half(band[0]), half(band[1]))
      : mine ? t('timer_window_mine', half(band[0]), half(band[1])) : t('timer_window', band[0], band[1]);
  return {
    moment, running, shot, setShot, total, main, estimate, band: timed ? band : null, own: !!(expected ?? mine), windowLine, usual, dots,
    ear, micOn, pumpOn, listen, level: () => earRef.current?.level() ?? 0,
    begin: () => begin(performance.now()), stop: () => stop(), reset, drip, dripAt,
  };
}
export type LiveShot = ReturnType<typeof useShot>;
