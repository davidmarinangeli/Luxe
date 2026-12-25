// The guide, "Up close": the picture goes to the thing to touch and the sentence that goes with it lights up. The whole
// drink is one line of steps, always on screen; every step can be read in full or skipped.
import { useEffect, useMemo, useRef, useState } from 'preact/hooks';
import { num } from '../i18n';
import { drinkName, type Drink, type Profile } from '../machine';
import { glassOf } from '../glass';
import { guideSteps, type Art, type GStep } from '../guidesteps';
import { activeBean, addMade, addShot, get, mineKey, num0, recKey, set, shots } from '../store';
import { timeBand } from '../coach';
import { Icon, LcdDigits, useDock } from '../ui';
import { chime } from '../sound';
import type { Go } from '../nav';
import { Rich } from './brew';
import { Stage, art } from './stage';

const SPEED = 3; // the preview runs the shot three times faster
const calm = () => matchMedia('(prefers-reduced-motion: reduce)').matches;

export function Guide({ d, p, start = 0, go }: { d: Drink; p: Profile; start?: number; go: Go }) {
  const dock = useDock();
  const { steps, base, pours } = useMemo(() => guideSteps(d, p), [d.id, get(`strength.${d.id}`), base0(d, p)]);
  const [i, setI] = useState(Math.min(start, steps.length));
  const [beat, setBeat] = useState(0);
  const [held, setHeld] = useState(false); // a beat tapped by hand stays
  const [why, setWhy] = useState(false);
  const [shot, setShot] = useState<{ s: number; g: number } | null>(null);
  const [run, setRun] = useState<{ phase: 'wait' | 'pulse' | 'soak' | 'pour'; s: number; g: number }>({ phase: 'wait', s: 0, g: 0 });
  const s = steps[i] as GStep | undefined;
  const brewAt = steps.findIndex((x) => x.key === 'brew');
  const jump = (n: number) => { setI(n); setBeat(0); setHeld(false); setWhy(false); setRun({ phase: 'wait', s: 0, g: 0 }); };
  // The sentences take turns with their picture, so it can be followed with both hands busy.
  useEffect(() => {
    if (!s || held || why || calm() || s.beats.length < 2 || run.phase !== 'wait') return;
    const id = setTimeout(() => setBeat((b) => (b + 1) % s.beats.length), s.beats[beat].art === 'wheel' ? 5200 : 4200);
    return () => clearTimeout(id);
  }, [i, beat, held, why, run.phase]);
  const skipTo = i < brewAt ? brewAt : steps.findIndex((x, k) => k > i && x.phase !== s?.phase);
  const done = () => { chime('ready'); addMade(d.id); };
  const next = () => { if (i === steps.length - 1) { if (!base) { done(); go({ name: 'home' }, true); return; } done(); } jump(i + 1); };

  // ----- the shot (played here; the app hears the pump) -----
  const timer = useRef(0);
  useEffect(() => () => cancelAnimationFrame(timer.current), []);
  const play = () => {
    const t0 = performance.now(); chime('shotStart');
    const total = 10 + 26, goal = 24 + Math.random() * 3;
    const tick = () => {
      const e = (performance.now() - t0) / 1000 * SPEED;
      const phase = e < 1.3 ? 'pulse' : e < 10 ? 'soak' : 'pour';
      const main = Math.max(0, e - 10), drip = Math.max(0, main - 4);
      const g = goal * Math.min(1, (drip / 22) ** 1.05);
      if (e >= total) { chime('shotEnd'); setShot({ s: main, g: goal }); setRun({ phase: 'wait', s: 0, g: 0 }); setI((k) => k + 1); setBeat(0); return; }
      setRun({ phase, s: main, g });
      timer.current = requestAnimationFrame(tick);
    };
    tick();
  };
  const running = run.phase !== 'wait';
  const fills = pours.map((st, k) => (i > st ? 1 : i === st && st === brewAt && running ? layerFill(k, pours, st, run.s / 26) : 0));
  const glow = pours.findIndex((st, k) => st === i && fills[k] < 1);

  return (
    <main class={`guide2 ${dock ? 'dock' : 'hand'}`}>
      <Crumbs d={d} steps={steps} i={i} dock={dock} onPick={jump} onClose={() => go({ name: 'home' }, true)} running={running} />
      {s ? (
        <>
          <Picture art={s.beats[beat]?.art ?? 'glass'} d={d} fills={fills} glow={glow} stream={run.phase === 'pour' && run.s > 3.4} />
          {s.key === 'brew' ? <Shot run={run} d={base ?? d} play={play} /> : null}
          <section class={`g2-card ${s.key === 'brew' && running ? 'away' : ''}`} key={i}>
            <h1 class="h g2-title">{s.title}</h1>
            {why && s.why ? <p class="g2-why">{s.why}</p> : (
              <ol class="g2-beats">
                {s.beats.map((b, k) => (
                  <li><button class={k === beat ? 'on' : ''} onClick={() => { setBeat(k); setHeld(true); }}>
                    <i key={`${k}${beat}${held}`} class={k === beat && !held && s.beats.length > 1 ? 'run' : ''} /><span><Rich text={b.text} /></span></button></li>
                ))}
              </ol>
            )}
            {s.why ? <button class="g2-whybtn" aria-pressed={why} onClick={() => setWhy(!why)}><Icon name={why ? 'Back' : 'Help'} size={16} />{why ? 'Back to the steps' : 'Why?'}</button> : null}
          </section>
          {s.key === 'grind' && base ? <GrindWindow base={base} p={p} /> : null}
          {s.key === 'grind' ? <Ear text="Listening for the grinder" /> : null}
          <footer class="g2-foot">
            {running ? <button class="steel-btn quiet" onClick={() => { cancelAnimationFrame(timer.current); setShot({ s: run.s, g: run.g }); setRun({ phase: 'wait', s: 0, g: 0 }); setI(i + 1); }}>Stop by hand</button> : (
              <>
                <button class="g2-back" aria-label="Back" onClick={() => (i ? jump(i - 1) : go({ name: 'home' }, true))}><Icon name="Back" size={20} /></button>
                {s.key === 'brew' ? <button class="steel-btn" onClick={play}><Icon name="Play" size={16} />Play a shot</button>
                  : <button class="steel-btn" onClick={next}>{i === steps.length - 1 ? 'Done' : `Next: ${steps[i + 1].short}`}</button>}
                {skipTo > i + 1 ? <button class="g2-skip" onClick={() => jump(skipTo)}><SkipIcon />{`Skip to ${steps[skipTo].short}`}</button> : null}
              </>
            )}
          </footer>
        </>
      ) : <Taste d={d} base={base} p={p} shot={shot} go={go} />}
    </main>
  );
}
const base0 = (d: Drink, p: Profile) => ['espresso_single', 'espresso_double', d.id].map((x) => get(mineKey(x, undefined, p.grindMax))).join();
const layerFill = (k: number, pours: number[], st: number, q: number) => {
  const own = pours.map((x, j) => (x === st ? j : -1)).filter((j) => j >= 0), n = own.indexOf(k);
  return Math.max(0, Math.min(1, (q - .13) / .87 * own.length - n));
};
const SkipIcon = () => <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M5 6l7 6-7 6M13 6l7 6-7 6" /></svg>;

/** Where you are: every step of the drink by name, done ones ticked; a tap goes there. On a phone the parts of the
 *  drink you are not in fold into one word. */
function Crumbs({ d, steps, i, dock, onPick, onClose, running }: { d: Drink; steps: GStep[]; i: number; dock: boolean; onPick: (n: number) => void; onClose: () => void; running: boolean }) {
  const phases = steps.reduce<{ name: string; from: number; n: number }[]>((a, s, k) => { const l = a[a.length - 1]; if (l?.name === s.phase) l.n++; else a.push({ name: s.phase, from: k, n: 1 }); return a; }, []);
  const here = phases.findIndex((f) => i >= f.from && i < f.from + f.n);
  const roomyTick = dock && steps.length < 8;
  const one = (k: number, label: string, doneAt: number, cls = '') => (
    <button class={`cr ${cls} ${k === i ? 'on' : i >= doneAt ? 'done' : ''} ${k === i && running ? 'live' : ''}`} disabled={running} aria-current={k === i ? 'step' : undefined} onClick={() => onPick(k)}>
      <i />{roomyTick && i >= doneAt && k !== i ? <Icon name="Check" size={13} /> : null}<span>{label}</span>
    </button>
  );
  const fold = !dock && steps.length > 6;
  return (
    <header class="g2-top">
      <div class="g2-who"><button class="g2-x" aria-label="Close the guide" onClick={onClose}><Icon name="Close" size={18} /></button><span>{drinkName(d)}</span></div>
      <nav class="crumbs" aria-label="Steps">
        {phases.map((f, fi) => (
          <span class={`cr-phase ${fi === here ? 'here' : ''}`} style={{ flexGrow: fold && fi !== here ? 1 : f.n }}>
            {fold && fi !== here ? one(f.from, f.name, f.from + f.n, 'fold') : Array.from({ length: f.n }, (_, k) => one(f.from + k, steps[f.from + k].short, f.from + k + 1))}
          </span>
        ))}
        {steps.some((s) => s.key === 'brew') ? <span class="cr-phase" style={{ flexGrow: 1 }}><span class={`cr ${i >= steps.length ? 'on' : ''}`}><i /><span>Taste</span></span></span> : null}
      </nav>
    </header>
  );
}

const CLIPS: Partial<Record<Art, string>> = { wheel: 'grind', panel: 'start', tamp: 'tamp', lock: 'lock' };
function Picture({ art: a, d, fills, glow, stream }: { art: Art; d: Drink; fills: number[]; glow: number; stream: boolean }) {
  const o = useDock() ? 'l' : 'p';
  if (a === 'glass' || a === 'brew') return <div class="g2-pic" key="stage"><Stage d={d} fills={fills} glowAt={glow} stream={stream} /></div>;
  const pic = a === 'frothgo' ? 'froth' : a;
  const clip = CLIPS[a];
  return (
    <div class={`g2-pic art-${pic}`} key={pic}>
      {clip ? <video key={`${clip}${o}`} src={art(`${clip}_${o}.mp4`)} poster={art(`${clip}_${o}.jpg`)} autoPlay muted playsInline loop={a === 'tamp' || a === 'lock'} ref={(v) => { if (v) { v.muted = true; if (calm()) v.pause(); else void v.play().catch(() => {}); } }} />
        : <img class="push" src={art(`${pic}_${o}.jpg`)} alt="" />}
      {a === 'wheel' ? <i class="touch wheel" /> : a === 'panel' ? <i class="touch grindbtn" /> : a === 'select' ? <i class="touch centre" /> : a === 'froth' ? <i class="touch type" key="t" /> : a === 'frothgo' ? <i class="touch go" key="g" /> : null}
    </div>
  );
}

const Ear = ({ text }: { text: string }) => <p class="ear2"><i /><i /><i /><span>{text}</span></p>;

/** The machine's own two numbers, with − and + for yours. */
function GrindWindow({ base, p }: { base: Drink; p: Profile }) {
  const key = mineKey(base.id, undefined, p.grindMax);
  const rec = num0(recKey(base.id, undefined, p.grindMax));
  const v = num0(key) ?? rec ?? p.grindDefault;
  const put = (n: number) => { chime('dial'); set(key, String(Math.max(1, Math.min(p.grindMax, n)))); };
  return (
    <div class="gw">
      <button aria-label="Finer" onClick={() => put(v - 1)}><Icon name="Minus" size={18} /></button>
      <div><LcdDigits text={String(v).padStart(2, ' ')} height={38} /><span>Yours</span></div>
      <div class="dimmed"><LcdDigits text={rec == null ? '--' : String(rec).padStart(2, ' ')} height={38} dim /><span>Machine</span></div>
      <button aria-label="Coarser" onClick={() => put(v + 1)}><Icon name="Plus" size={18} /></button>
    </div>
  );
}

/** The shot: one number, where it should land, and what the scale says. */
function Shot({ run, d, play }: { run: { phase: string; s: number; g: number }; d: Drink; play: () => void }) {
  const band = timeBand(shots(), activeBean()?.id ?? null, d.id) ?? [25, 30];
  const mine = !!timeBand(shots(), activeBean()?.id ?? null, d.id);
  if (run.phase === 'wait') return <div class="shot2 wait"><Ear text="Listening for the pump" /></div>;
  const pc = (x: number) => `${Math.min(100, x / 40 * 100)}%`;
  void play;
  const word = run.phase === 'pulse' ? 'First push of water' : run.phase === 'soak' ? 'Soaking, all quiet' : run.s < 4 ? 'Pressure building' : run.s < band[0] ? 'Pouring' : run.s <= band[1] ? 'Right where you like it' : 'Running long';
  return (
    <div class="shot2">
      <p class="sh-word">{word}</p>
      <div class="sh-n h">{Math.floor(run.s)}<small>s</small></div>
      <div class="sh-bar"><i class="band" style={{ left: pc(band[0]), width: pc(band[1] - band[0]) }} /><i class="fill" style={{ transform: `scaleX(${Math.min(1, run.s / 40)})` }} />
        <span style={{ left: pc((band[0] + band[1]) / 2) }}>{`${Math.round(band[0])} to ${Math.round(band[1])} s, ${mine ? 'your good shots' : 'the usual range'}`}</span></div>
      <p class="sh-g"><Icon name="Scale" size={18} /><b>{num(Math.round(run.g * 10) / 10)}</b> g on the scale</p>
      <p class="sh-note">Preview, three times faster than real</p>
    </div>
  );
}

const TASTES = [['sour', 'Sour', 'Sharp, thin, gone at once'], ['balanced', 'Just right', 'Sweet, round, stays with you'], ['bitter', 'Bitter', 'Dry, harsh, burnt']] as const;
function Taste({ d, base, p, shot, go }: { d: Drink; base?: Drink; p: Profile; shot: { s: number; g: number } | null; go: Go }) {
  const [v, setV] = useState<(typeof TASTES)[number][0] | null>(null);
  const b = base!;
  const g = num0(mineKey(b.id, undefined, p.grindMax)) ?? num0(recKey(b.id, undefined, p.grindMax)) ?? p.grindDefault;
  const rate = (x: (typeof TASTES)[number][0]) => {
    setV(x);
    if (shot) addShot({ atMillis: Date.now(), drinkId: b.id, beanId: activeBean()?.id ?? null, grindUsed: g, grindRec: num0(recKey(b.id, undefined, p.grindMax)), strengthDots: Number(get(`strength.${b.id}`) ?? b.defaultStrength), brewTemp: 'M', seconds: shot.s + 10, firstDripSeconds: 14, yieldMl: Math.round(shot.g * 10) / 10, taste: x, recipeId: d.id === b.id ? null : d.id, mainStartS: 10, doseG: null } as any);
  };
  const to = v === 'sour' ? g - 1 : v === 'bitter' ? g + 1 : g;
  return (
    <section class="taste2">
      <Stage d={d} stream={false} />
      <div class="t2-words">
        <h1 class="h g2-title">{!v ? 'How was it?' : v === 'balanced' ? `Keep ${g}` : `Next time, grind at ${to}`}</h1>
        {!v ? <div class="t2-cards">{TASTES.map(([k, a, c]) => <button onClick={() => rate(k)}><b>{a}</b><span>{c}</span></button>)}</div>
          : <p class="t2-why">{v === 'balanced' ? `This shot counts towards your good ones for ${activeBean()?.name.replace(' 100% Arabica', '') ?? 'this coffee'}.` : v === 'sour' ? 'Sour means the water went through too easily. One click finer slows it down.' : 'Bitter means the water stayed too long. One click coarser lets it through.'}</p>}
        {shot ? <p class="t2-fact">{`${Math.round(shot.s)} seconds, ${num(Math.round(shot.g * 10) / 10)} g`}</p> : null}
        {v ? <div class="g2-foot in"><button class="steel-btn" onClick={() => { if (v !== 'balanced') set(mineKey(b.id, undefined, p.grindMax), String(to)); go({ name: 'home' }, true); }}>{v === 'balanced' ? 'Done' : `Use ${to} next time`}</button>{v !== 'balanced' ? <button class="g2-skip" onClick={() => go({ name: 'home' }, true)}>Keep {g}</button> : null}</div> : null}
      </div>
    </section>
  );
}
export const _g = glassOf;
