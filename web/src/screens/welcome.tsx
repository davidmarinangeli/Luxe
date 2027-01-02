// The first opening (OnboardingScreen on the phone): only what nobody can guess. Which machine, where Luxe lives, and the microphone.
// A tap on a card is the answer and goes on. What the app can do is told later, where it happens (tips.ts), or on one page (can.tsx).
import { useEffect, useRef, useState } from 'preact/hooks';
import { LANGS, t, type Lang } from '../i18n';
import { M } from '../machine';
import { Ear, type EarState } from '../ear';
import { roomEar } from '../loud';
import { isLinked } from '../linked';
import { placeOf, setPlace, type Place } from '../place';
import { useStore } from '../store';
import { BackLink, BackNext, Cta, Icon, LinkAction, StepLine } from '../ui';
import { MachineArt } from './machines';
import { PlaceArt } from './places';

export function Welcome({ region, lang, onRegion, onLang, onDone, start = 0 }: { region: string; lang: Lang; onRegion: (r: string) => void; onLang: (l: Lang) => void; onDone: (model: string) => void; start?: number }) {
  const [step, setStep] = useState(start);
  const [model, setModel] = useState('');
  const [mini, setMini] = useState(false);
  const [place, pickPlace] = useState<Place | null>(null);
  const mic = Ear.supported();
  // A phone that just joined the one on the machine is somebody's own.
  const joined = isLinked();
  const steps: ('machine' | 'place' | 'mic')[] = ['machine', ...(joined ? [] : ['place' as const]), ...(mic ? ['mic' as const] : [])];
  const at = steps[step];
  const done = (m = model) => onDone(m || 'es601');
  const next = (m = model) => (step + 1 < steps.length ? setStep(step + 1) : done(m));
  return (
    <main class="page walk welcome">
      <StepLine names={steps.map((s) => t({ machine: 'onb_n_machine', place: 'wel_n_place', mic: 'onb_n_mic' }[s]))} at={step} canPick={(k) => k < step} onPick={setStep} />
      {at === 'machine' ? (
        <section class="wel" key="m">
          <div class="wel-head"><h1 class="h title">{t('onb_machine_title')}</h1><Language lang={lang} onLang={onLang} /></div>
          <div class="wel-opts">
            <Seg items={[t('onb_family_full'), t('onb_family_mini')]} at={mini ? 1 : 0} onPick={(i) => setMini(i === 1)} />
            <Seg items={[t('region_eu_short'), t('region_us_short')]} at={region === 'us' ? 1 : 0} onPick={(i) => onRegion(i ? 'us' : 'eu')} />
          </div>
          <div class="wel-machines">{M.models.filter((m) => m.isMini === mini).map((m) => (
            <button class={`glass machine ${m.id === model ? 'sel' : ''}`} onClick={() => { setModel(m.id); if (joined) setPlace('hand'); next(m.id); }}>
              <MachineArt id={m.id} /><span class="grow"><span class="code">{m.code}</span><b class="h">{t(`model_${m.id}_short`)}</b><small>{t(`model_${m.id}_tag`)}</small></span>
            </button>
          ))}</div>
        </section>
      ) : at === 'place' ? (
        <section class="wel" key="p">
          <div class="wel-head"><h1 class="h title">{t('wel_place_title')}</h1></div>
          <div class="wel-places">{(['hand', 'dock'] as const).map((k) => (
            <button class={`glass place ${place === k ? 'sel' : ''}`} onClick={() => { pickPlace(k); setPlace(k); next(); }}>
              <PlaceArt kind={k} /><span><b class="h">{t(`wel_${k}`)}</b><small>{t(`wel_${k}_body`)}</small></span>
            </button>
          ))}</div>
          <div class="wel-foot"><BackLink label={t('brew_back')} onClick={() => setStep(0)} /><p>{t('wel_later')}</p></div>
        </section>
      ) : <Mic onBack={() => setStep(step - 1)} onDone={() => done()} />}
    </main>
  );
}

/** The phone's own language is already on: a small button for who wants another. */
function Language({ lang, onLang }: { lang: Lang; onLang: (l: Lang) => void }) {
  return (
    <label class="wel-lang"><span>{t(`onb_lang_${lang}`)}</span><Icon name="Chevron" size={14} />
      <select aria-label={t('set_lang')} value={lang} onChange={(e) => onLang((e.target as HTMLSelectElement).value as Lang)}>{LANGS.map((l) => <option value={l}>{t(`onb_lang_${l}`)}</option>)}</select>
    </label>
  );
}
const Seg = ({ items, at, onPick }: { items: string[]; at: number; onPick: (i: number) => void }) => (
  <div class="segmented fill">{items.map((x, i) => <button class={i === at ? 'on' : ''} aria-pressed={i === at} onClick={() => onPick(i)}>{x}</button>)}</div>
);

/** The same question in Settings: what follows from it changes at once. */
export function PlaceSetting() {
  useStore();
  const now = placeOf();
  return (
    <>
      <Seg items={[t('wel_hand'), t('wel_dock')]} at={now === 'hand' ? 0 : now === 'dock' ? 1 : -1} onPick={(i) => setPlace(i ? 'dock' : 'hand')} />
      {now ? <p class="caption">{t(now === 'hand' ? 'set_place_hand' : 'wel_dock_body')}</p> : null}
    </>
  );
}

/** The bars are the picture: still until the microphone is on, then they move with the room. */
function Mic({ onBack, onDone }: { onBack: () => void; onDone: () => void }) {
  const [state, setState] = useState<EarState>('off');
  const ear = useRef<Ear | null>(null);
  const [v, setV] = useState(0);
  useEffect(() => () => ear.current?.stop(), []);
  useEffect(() => {
    if (state !== 'listening') return;
    const id = setInterval(() => setV(ear.current?.level() ?? 0), 100);
    return () => clearInterval(id);
  }, [state]);
  const on = state === 'listening', wave = Date.now() / 300;
  const listen = () => { ear.current ??= roomEar(setState); void ear.current.start(); };
  return (
    <section class="wel wel-mic" key="e">
      <div class={`wel-bars ${on ? 'on' : ''}`} aria-hidden="true">{[.5, .8, 1, .65, .9, .55, .35].map((k, i) => <i style={{ height: `${Math.round(100 * (on ? Math.min(1, .16 + .07 * (1 + Math.sin(wave + i * 1.7)) + v * k) : .16 + k * .3))}%` }} />)}</div>
      <div class="wel-words">
        <h1 class="h title">{t('wel_mic_title')}</h1>
        <ul>
          <li><Icon name="Arrow" size={18} /><span>{t('wel_mic_grind')}</span></li>
          <li><Icon name="Clock" size={18} /><span>{t('wel_mic_pump')}</span></li>
          <li><Icon name="Lock" size={18} /><span>{t('wel_mic_private')}</span></li>
        </ul>
        <p class={`wel-say ${on ? 'on' : ''}`} role="status">{on ? t('wel_mic_try') : state === 'blocked' ? t('web_mic_blocked') : ''}</p>
        {on ? <BackNext next={t('wel_go')} backLabel={t('brew_back')} onBack={onBack} onNext={onDone} /> : (
          <div class="backnext"><BackLink label={t('brew_back')} onClick={onBack} />
            {state === 'blocked' || state === 'unsupported' ? <Cta wide label={t('wel_go')} onClick={onDone} /> : <><Cta wide label={t('wel_mic_on')} disabled={state === 'asking'} onClick={listen} /><LinkAction label={t('wel_mic_skip')} onClick={onDone} /></>}
          </div>
        )}
      </div>
    </section>
  );
}
