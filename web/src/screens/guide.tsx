// The guide, "Up close": the picture goes to the thing to touch and the sentence that goes with it lights up. The whole
// drink is one line of steps, always on screen; every step can be read in full or skipped. The grinder, the frother and
// the pump move it on by themselves (ears.tsx, shot.ts); the shot is timed on its own step, and tasted at the end.
import type { ComponentChildren } from 'preact';
import { useEffect, useMemo, useRef, useState } from 'preact/hooks';
import { num, t, tp } from '../i18n';
import { M, drinkName, type Drink, type Profile } from '../machine';
import { PHASES, guideBase, guideSteps, type Art, type GStep } from '../guidesteps';
import { addMade, get, mineKey, num0, recKey, set, shots, tempKey, updateShot, useSetting, useStore } from '../store';
import { TEMPS, read, target, type Shot, type Taste as TasteId } from '../coach';
import { useShot, type LiveShot } from '../shot';
import { EarRow, Icon, LcdDigits, LinkAction, RoundButton, useDock } from '../ui';
import { ClipOverlay, GuidePhoto, brewClip, brewSpot } from '../guide';
import { chime } from '../sound';
import { geminiKey } from '../puck';
import { guestActive } from '../guest';
import { seen } from '../linked';
import { glyph, outOf, s1, strengthsOf, type Go } from '../nav';
import { StepEar } from './ears';
import { MissingBar } from './menu';
import { YieldCard } from './weigh';
import { Rich } from './rich';
import { Stage, art } from './stage';

const calm = () => matchMedia('(prefers-reduced-motion: reduce)').matches;
/** The brew guide's step (1 basket … 6 brew) a picture belongs to: Ninja's photos and clips are filed by it. */
const STEP_NO: Partial<Record<GStep['key'], number>> = { basket: 1, grind: 2, tamp: 3, lock: 4, select: 5, brew: 6 };

export function Guide({ d, p, start = 0, shotId, go, onBusy }: { d: Drink; p: Profile; start?: number; shotId?: number; go: Go; onBusy: (on: boolean) => void }) {
  useStore();
  const dock = useDock();
  const guest = guestActive();
  const { base, canSingle, single } = guideBase(d, p);
  const settings = base ? [mineKey(base.id, undefined, p.grindMax), recKey(base.id, undefined, p.grindMax), `strength.${base.id}`, tempKey()].map(get).join() : '';
  const { steps, pours } = useMemo(() => guideSteps(d, p), [d, p, single, settings]);
  const tasteAt = base && !guest ? steps.length : -1;
  const [i, setI] = useState(Math.max(0, Math.min(start, shotId != null ? steps.length : steps.length - 1)));
  const [beat, setBeat] = useState(0);
  const [held, setHeld] = useState(false); // a sentence tapped by hand stays
  const [why, setWhy] = useState(false);
  const [clip, setClip] = useState(false);
  const s = steps[i] as GStep | undefined;
  const brewAt = steps.findIndex((x) => x.key === 'brew');
  const live = useShot({
    d: base, p, active: s?.key === 'brew', recipeId: base && base !== d ? d.id : null,
    initial: shotId != null ? shots().find((x) => x.id === shotId) ?? null : null, onSaved: () => {},
  });
  const { shot, running } = live;
  // The open step and its shot live in the history entry, so coming back from the puck check (or a reload) reopens them.
  useEffect(() => { if (history.state?.name === 'guide') history.replaceState({ name: 'guide', id: d.id, step: i, shot: shot?.id }, ''); }, [i, shot?.id]);
  useEffect(() => seen(d.id), [d.id]);
  useEffect(() => { onBusy(running); return () => onBusy(false); }, [running]);

  const jump = (n: number) => { setI(n); setBeat(0); setHeld(false); setWhy(false); setClip(false); };
  const shotOpen = s?.key === 'brew' && (running || !!shot);
  // The sentences take turns with their picture, so it can be followed with both hands busy.
  const beats = s?.beats.length ?? 0;
  useEffect(() => {
    if (!s || held || why || shotOpen || calm() || beats < 2) return;
    const id = setTimeout(() => setBeat((b) => (b + 1) % beats), s.beats[beat]?.art === 'wheel' ? 5200 : 4200);
    return () => clearTimeout(id);
  }, [i, beat, held, why, shotOpen, beats]);
  const leave = () => go({ name: guest ? 'guest' : 'home' }, true);
  const last = i === steps.length - 1;
  const toTaste = last && tasteAt > 0 && !!shot;
  const next = () => {
    if (!last) { jump(i + 1); return; }
    chime('ready');
    if (base !== d && !shot) addMade(d.id); // with a shot it was counted when the shot was saved
    if (toTaste) jump(tasteAt); else leave();
  };
  // The next part of the drink worth jumping to: the shot from its preparation, else the next phase.
  const skipTo = i < brewAt && i >= steps.findIndex((x) => x.phase === 'coffee') ? brewAt : steps.findIndex((x, k) => k > i && x.phase !== s?.phase);

  const q = shot ? 1 : !running || live.main == null ? 0 : Math.min(1, live.main / ((live.band ?? M_BAND)[0] + 2));
  const fills = pours.map((st, k) => (i > st ? 1 : i === st && st === brewAt ? layerFill(k, pours, st, q) : 0));
  const glow = s ? pours.findIndex((st, k) => st === i && fills[k] < 1) : -1;
  const model = get('machine.model') || 'es601';
  const video = s && STEP_NO[s.key] ? brewClip(model, STEP_NO[s.key]!) : null;
  const text = (b: { text: string }, k: number) => (s?.key === 'brew' && k === beats - 1 && live.ear !== 'listening' ? t('gb_brew_2_hand') : b.text);

  return (
    <main class={`guide2 ${dock ? 'dock' : 'hand'} ${shotOpen ? 'shooting' : ''} ${shot && s?.key === 'brew' ? 'shot-done' : ''}`}>
      <Crumbs d={d} steps={steps} i={i} dock={dock} onPick={jump} onClose={leave} running={running} taste={tasteAt > 0} canTaste={!!shot} />
      {s ? (
        <>
          <Picture art={s.beats[beat]?.art ?? 'glass'} model={model} p={p} d={d} fills={fills} glow={glow} stream={running && (live.main ?? 0) > 3.4} />
          {shotOpen ? <ShotPanel live={live} d={base!} guest={guest} go={go} /> : (
            <section class="g2-card" key={i}>
              <h1 class="h g2-title">{s.title}</h1>
              {why && s.why ? <p class="g2-why">{s.why}</p> : (
                <ol class="g2-beats">
                  {s.beats.map((b, k) => (
                    <li><button class={k === beat ? 'on' : ''} onClick={() => { setBeat(k); setHeld(true); }}>
                      <i key={`${k}${beat}${held}`} class={k === beat && !held && beats > 1 ? 'run' : ''} /><span><Rich text={text(b, k)} /></span></button></li>
                  ))}
                </ol>
              )}
              <div class="g2-more">
                {s.why ? <button aria-pressed={why} onClick={() => setWhy(!why)}><Icon name={why ? 'Back' : 'Help'} size={16} />{t(why ? 'g_why_back' : 'g_why')}</button> : null}
                {video && !why ? <button onClick={() => setClip(true)}><Icon name="Play" size={13} />{t('brew_video_show')}</button> : null}
              </div>
            </section>
          )}
          <div class="g2-extra">
            {i === 0 ? <><MissingBar d={d} />{d.kind === 'recipe' ? <Source d={d} go={go} guest={guest} /> : null}</> : null}
            {canSingle && (i === 0 || s.key === 'basket') && !guest ? <Size d={d} single={single} /> : null}
            {s.key === 'grind' && base ? <GrindWindow base={base} p={p} guest={guest} /> : null}
            {s.key === 'select' && base && !guest ? <Strength d={base} /> : null}
            {s.key === 'tamp' && base && !guest && geminiKey() ? <button class="g2-pill" onClick={() => go({ name: 'puck', id: base.id })}><Icon name="Camera" size={18} /><span>{t('step_puck_photo')}</span></button> : null}
            {s.key === 'brew' && shot && !guest ? <YieldCard shot={shot} usual={live.usual} preset={target({ drinkId: base!.id, strengthDots: live.dots } as Shot)} onShot={live.setShot} /> : null}
          </div>
          <div class="g2-ear">
            {s.key === 'grind' || s.ear ? <StepEar key={i} kind={s.ear ? 'froth' : 'grind'} active onDone={() => { if (!last) jump(i + 1); }} />
              : s.key === 'brew' && !shotOpen ? <PumpEar live={live} /> : null}
          </div>
          <footer class="g2-foot">
            {running ? (
              <>
                <button class="g2-pill" disabled={live.dripAt != null} onClick={live.drip}><Icon name={live.dripAt != null ? 'Check' : 'Drop'} size={18} /><span>{t('mark_drip')}</span></button>
                <button class="steel-btn" onClick={live.stop}>{t('timer_stop')}</button>
              </>
            ) : (
              <>
                {i > 0 ? <button class="g2-back" aria-label={t('brew_back')} onClick={() => jump(i - 1)}><Icon name="Back" size={20} /></button> : null}
                {s.key === 'brew' && !shot
                  ? <button class="steel-btn" onClick={live.begin}><Icon name="Play" size={16} />{t(live.ear === 'listening' ? 'timer_manual_start' : 'timer_start')}</button>
                  : <button class="steel-btn" onClick={next}>{toTaste ? t('g_next', t('g_taste')) : last ? t(guest ? 'guest_done' : 'rc_done') : t('g_next', steps[i + 1].short)}</button>}
                {skipTo > i + 1 || (s.key === 'brew' && !shot && !last) ? <button class="g2-skip" onClick={() => jump(s.key === 'brew' ? i + 1 : skipTo)}><SkipIcon />{t('g_skip', steps[s.key === 'brew' ? i + 1 : skipTo].short)}</button> : null}
              </>
            )}
          </footer>
        </>
      ) : <Taste d={d} shot={shot!} go={go} onBack={() => jump(steps.length - 1)} />}
      {clip && video ? <ClipOverlay clip={video} onClose={() => setClip(false)} /> : null}
    </main>
  );
}

const M_BAND = [M.community.shotMinS, M.community.shotMaxS];
/** How full layer [k] is while step [st] pours for the [q]th part: its layers fill one after the other, after the first drops. */
const layerFill = (k: number, pours: number[], st: number, q: number) => {
  const own = pours.map((x, j) => (x === st ? j : -1)).filter((j) => j >= 0), n = own.indexOf(k);
  return Math.max(0, Math.min(1, (q - .13) / .87 * own.length - n));
};
const SkipIcon = () => <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M5 6l7 6-7 6M13 6l7 6-7 6" /></svg>;

/** Where you are: every step of the drink by name, done ones ticked; a tap goes there. On a phone the parts of the
 *  drink you are not in fold into one word. */
function Crumbs({ d, steps, i, dock, onPick, onClose, running, taste, canTaste }: { d: Drink; steps: GStep[]; i: number; dock: boolean; onPick: (n: number) => void; onClose: () => void; running: boolean; taste: boolean; canTaste: boolean }) {
  const phases = steps.reduce<{ name: GStep['phase']; from: number; n: number }[]>((a, s, k) => { const l = a[a.length - 1]; if (l?.name === s.phase) l.n++; else a.push({ name: s.phase, from: k, n: 1 }); return a; }, []);
  const here = phases.findIndex((f) => i >= f.from && i < f.from + f.n);
  const roomyTick = dock && steps.length < 8;
  const one = (k: number, label: string, doneAt: number, cls = '') => (
    <button class={`cr ${cls} ${k === i ? 'on' : i >= doneAt ? 'done' : ''} ${k === i && running ? 'live' : ''}`} disabled={running} aria-current={k === i ? 'step' : undefined} onClick={() => onPick(k)}>
      <i />{roomyTick && i >= doneAt && k !== i ? <Icon name="Check" size={13} /> : null}<span>{label}</span>
    </button>
  );
  const fold = !dock && steps.length > 6;
  // Long names in some languages do not all fit on a phone: the line then slides to keep the open step in view.
  const line = useRef<HTMLElement>(null);
  useEffect(() => {
    const el = line.current, on = el?.querySelector<HTMLElement>('.on');
    if (el && on) el.scrollTo({ left: on.offsetLeft - el.clientWidth / 2 + on.clientWidth / 2, behavior: calm() ? 'auto' : 'smooth' });
  }, [i]);
  return (
    <header class="g2-top">
      <div class="g2-who"><button class="g2-x" aria-label={t('g_close')} disabled={running} onClick={onClose}><Icon name="Close" size={18} /></button><span>{drinkName(d)}</span></div>
      <nav class="crumbs" ref={line} aria-label={t('g_steps')}>
        {phases.map((f, fi) => (
          <span class={`cr-phase ${fi === here ? 'here' : ''}`} style={{ flexGrow: fold && fi !== here ? 1 : f.n }}>
            {fold && fi !== here ? one(f.from, t(PHASES[f.name]), f.from + f.n, 'fold') : Array.from({ length: f.n }, (_, k) => one(f.from + k, steps[f.from + k].short, f.from + k + 1))}
          </span>
        ))}
        {taste ? <span class="cr-phase" style={{ flexGrow: 1 }}><button class={`cr ${i >= steps.length ? 'on' : ''}`} disabled={running || !canTaste} onClick={() => onPick(steps.length)}><i /><span>{t('g_taste')}</span></button></span> : null}
      </nav>
    </header>
  );
}

const CLIPS: Partial<Record<Art, string>> = { wheel: 'grind', panel: 'start', tamp: 'tamp', lock: 'lock' };
const SPOT: Partial<Record<Art, number>> = { wheel: 2, panel: 2, tamp: 3, lock: 4, select: 5 };
/**
 * What to touch. Our own 3D pictures show the ES601's panel, so another model gets Ninja's photo of itself where the
 * controls matter, or the drink on the shelf when there is no photo; the basket, the lock and the jug are the same on all.
 */
function Picture({ art: a, model, p, d, fills, glow, stream }: { art: Art; model: string; p: Profile; d: Drink; fills: number[]; glow: number; stream: boolean }) {
  const o = useDock() ? 'l' : 'p';
  const own = model === 'es601';
  const controls = a === 'wheel' || a === 'panel' || a === 'select' || a === 'froth' || a === 'frothgo' || (a === 'tamp' && p.integratedTamper);
  const stage = <div class="g2-pic" key="stage"><Stage d={d} fills={fills} glowAt={glow} stream={stream} /></div>;
  if (a === 'glass' || a === 'brew') return stage;
  if (controls && !own) {
    const spot = SPOT[a] ? brewSpot(model, SPOT[a]!) : null;
    return spot ? <div class="g2-pic g2-photo" key={a}><GuidePhoto spot={spot} url={spot.url} /></div> : stage;
  }
  const pic = a === 'frothgo' ? 'froth' : a;
  const clip = CLIPS[a];
  const touch = { wheel: 'wheel', panel: 'grindbtn', select: 'centre', froth: 'type', frothgo: 'go' }[a as string];
  return (
    <div class={`g2-pic art-${pic}`} key={pic}>
      <div class="g2-frame">
        {clip ? <video key={`${clip}${o}`} src={art(`${clip}_${o}.mp4`)} poster={art(`${clip}_${o}.jpg`)} autoPlay muted playsInline loop={a === 'tamp' || a === 'lock'} ref={(v) => { if (v) { v.muted = true; if (calm()) v.pause(); else void v.play().catch(() => {}); } }} />
          : <img class="push" src={art(`${pic}_${o}.jpg`)} alt="" />}
        {touch ? <i class={`touch ${touch}`} key={touch} /> : null}
      </div>
    </div>
  );
}

/** Whose recipe this is, and the way into the editor for one of your own. */
function Source({ d, go, guest }: { d: Drink; go: Go; guest: boolean }) {
  if (d.mine) return guest ? null : <button class="g2-pill" onClick={() => go({ name: 'mine', id: d.id })}><Icon name="Dial" size={17} /><span>{t('my_edit')}</span></button>;
  return <p class="g2-src">{d.recipe ? t('rc_source_card') : d.community?.source ? t(d.community.source) : t('rc_source_community')}</p>;
}

/** One coffee or two in the glass: the single variant halves the milk. */
function Size({ d, single }: { d: Drink; single: boolean }) {
  const pick = (v: string) => set(`recipe.single.${d.id}`, v);
  return (
    <div class="g2-seg" role="group">
      <button class={single ? '' : 'on'} aria-pressed={!single} onClick={() => pick('no')}>{t('rc_double')}</button>
      <button class={single ? 'on' : ''} aria-pressed={single} onClick={() => pick('yes')}>{t('rc_single')}</button>
    </div>
  );
}

/** The three intensities with what each pours, and the brew temperature. */
function Strength({ d }: { d: Drink }) {
  const [v, setV] = useSetting(`strength.${d.id}`, String(d.defaultStrength));
  const [temp, setTemp] = useSetting(tempKey(), 'M');
  return (
    <div class="g2-strength">
      <div class="g2-seg" role="radiogroup" aria-label={t('strength')}>
        {strengthsOf(d).map((dots) => {
          const ml = outOf(d, dots), on = Number(v) === dots;
          return <button class={on ? 'on' : ''} role="radio" aria-checked={on} aria-label={`${t('strength')} ${dots}`} onClick={() => { if (!on) chime('dial'); setV(String(dots)); }}><b>{glyph(dots)}</b>{ml != null ? <small>{num(ml)} ml</small> : null}</button>;
        })}
      </div>
      {d.tempControl !== false ? <button class="g2-pill" onClick={() => setTemp(TEMPS[(TEMPS.indexOf(temp) + 1) % TEMPS.length])}><span>{t('brew_temp_tag')} <b>{temp}</b></span><Icon name="Swap" size={15} /></button> : null}
    </div>
  );
}

/** The machine's own two numbers, yours and the recommended one: tap one, then − and + change it. */
function GrindWindow({ base, p, guest }: { base: Drink; p: Profile; guest: boolean }) {
  const [machine, setMachine] = useState(false);
  const key = mineKey(base.id, undefined, p.grindMax), rk = recKey(base.id, undefined, p.grindMax);
  const rec = num0(rk), mine = num0(key) ?? rec ?? p.grindDefault;
  const put = (by: number) => {
    const now = machine ? num0(rk) ?? mine : num0(key) ?? num0(rk) ?? p.grindDefault;
    const v = Math.max(M.grind.finest, Math.min(p.grindMax, now + by));
    if (v === now && !(machine && rec == null)) return;
    chime('dial'); set(machine ? rk : key, String(v));
  };
  const hint = machine || rec == null ? null : rec === mine ? t('hint_same') : mine > rec ? tp('hint_coarser_than', mine - rec) : tp('hint_finer_than', rec - mine);
  const digits = (n: number | null, on: boolean, label: string, pick: () => void) => (
    <button class={`gw-n ${on ? 'on' : ''}`} aria-pressed={on} disabled={guest} onClick={pick}><LcdDigits text={n == null ? '--' : String(n).padStart(2, ' ')} height={38} dim={!on} /><span>{label}</span></button>
  );
  return (
    <div class="gw-wrap">
      <div class="gw">
        {guest ? null : <RoundButton repeat sign="−" label={t('coach_way_finer')} onClick={() => put(-1)} />}
        {digits(mine, !machine, t('gw_yours'), () => setMachine(false))}
        {digits(rec, machine, t('gw_machine'), () => { setMachine(true); if (rec == null) set(rk, String(mine)); })}
        {guest ? null : <RoundButton repeat sign="+" label={t('coach_way_coarser')} onClick={() => put(1)} />}
      </div>
      {hint ? <p class="gw-hint">{hint}</p> : null}
    </div>
  );
}

/** Listening for the pump, or what it takes to listen. */
function PumpEar({ live }: { live: LiveShot }) {
  if (!live.micOn || live.ear === 'unsupported') return null;
  if (live.ear === 'listening') return <EarRow text={t(live.pumpOn ? 'pump_on' : 'step_brew_listening')} heard={live.pumpOn} level={live.level} />;
  if (live.ear === 'blocked') return <p class="g2-blocked">{t('web_mic_blocked')}</p>;
  return <button class="g2-pill" disabled={live.ear === 'asking'} onClick={live.listen}><Icon name="Mic" size={18} /><span>{t('mic_enable_short')}</span></button>;
}

/** The shot: one word, one number, where it should land. Once it is in the cup, what is worth doing before moving on. */
function ShotPanel({ live, d, guest, go }: { live: LiveShot; d: Drink; guest: boolean; go: Go }) {
  const { moment, main, total, band, own, shot } = live;
  const done = moment === 'done';
  const v = main ?? total;
  const max = Math.max(40, (band?.[1] ?? 30) + 8);
  const pc = (x: number) => `${Math.min(100, x / max * 100)}%`;
  const word: Record<string, string> = { water: 'timer_water', push: 'sh_push', soak: 'sh_soak', build: 'sh_build', pour: 'sh_pour', in: own ? 'sh_in' : 'sh_in_ref', long: 'sh_long' };
  const verdict = main == null || !band ? 'sh_done' : main < band[0] ? 'sh_was_short' : main > band[1] ? 'sh_was_long' : own ? 'sh_in' : 'sh_in_ref';
  return (
    <section class={`shot2 ${done ? 'done' : ''}`} aria-live="polite">
      <p class="sh-word">{t(done ? verdict : word[moment] ?? 'sh_pour')}</p>
      <div class="sh-n h">{done ? s1(v) : Math.floor(v)}<small>s</small></div>
      {band ? (
        <div class="sh-bar"><i class="band" style={{ left: pc(band[0]), width: pc(band[1] - band[0]) }} /><i class="fill" style={{ transform: `scaleX(${main == null ? 0 : Math.min(1, main / max)})` }} /></div>
      ) : null}
      {live.windowLine ? <p class="sh-note">{live.windowLine}</p> : null}
      {done && !guest ? (
        <div class="sh-links">
          {geminiKey() ? <button class="g2-pill" onClick={() => go({ name: 'puck', shot: shot!.id })}><Icon name="Camera" size={18} /><span>{t('check_puck')}</span></button>
            : <LinkAction label={t('web_pk_needs_key_short')} onClick={() => go({ name: 'setup' })} />}
          <button class="g2-pill" onClick={live.reset}><Icon name="Refresh" size={17} /><span>{t('timer_new')}</span></button>
        </div>
      ) : null}
      <span class="sr">{drinkName(d)}</span>
    </section>
  );
}

const TASTES: TasteId[] = ['sour', 'balanced', 'bitter'];
/** The last step: how it tasted. One tap opens the coach on its verdict for this shot. */
function Taste({ d, shot, go, onBack }: { d: Drink; shot: Shot; go: Go; onBack: () => void }) {
  const facts: ComponentChildren = [`${s1(read(shot, shots()).mainS ?? shot.seconds)} s`, shot.yieldMl != null ? t('value_g', num(shot.yieldMl)) : null].filter(Boolean).join(', ');
  return (
    <section class="taste2">
      <Stage d={d} stream={false} />
      <div class="t2-words">
        <h1 class="h g2-title">{t('coach_ask_short')}</h1>
        <p class="t2-fact">{facts}</p>
        <div class="t2-cards">{TASTES.map((k) => (
          <button onClick={() => { updateShot(shot.id, { taste: k }); go({ name: 'coach', shot: shot.id }, true); }}><b>{t(`taste_${k}`)}</b><span>{t(`coach_feel_${k}`)}</span></button>
        ))}</div>
        <div class="g2-foot in"><button class="g2-back" aria-label={t('brew_back')} onClick={onBack}><Icon name="Back" size={20} /></button><button class="g2-skip" onClick={() => go({ name: 'home' }, true)}>{t('sh_later')}</button></div>
      </div>
    </section>
  );
}
