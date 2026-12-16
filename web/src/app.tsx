import { useEffect, useRef, useState } from 'preact/hooks';
import { t, num, currentLang, setLang, type Lang } from './i18n';
import { CATEGORIES, M, drinksIn, drinkById, hasBrewGuide, profileOf, type Drink, type Profile } from './machine';
import { baseMilk, brewSteps, espressoBase, recipeSteps, type Step } from './steps';
import { DEFAULT_GRIND, get, mineKey, recKey, set, useSetting } from './store';

type Route = { name: 'home' } | { name: 'setup' } | { name: 'brew'; id: string; from?: string } | { name: 'recipe'; id: string; step?: number } | { name: 'timer'; id: string; from?: string };

/** "**18 g**" in strings.xml → bold, as on the phone. */
function Rich({ text }: { text: string }) {
  return <>{text.split(/\*\*(.+?)\*\*/g).map((p, i) => (i % 2 ? <b key={i}>{p}</b> : p))}</>;
}

export function App() {
  const [model, setModel] = useSetting('machine.model', '');
  const [region, setRegion] = useSetting('machine.region', navigator.language.endsWith('US') ? 'us' : 'eu');
  const [theme, setTheme] = useSetting('theme', matchMedia('(prefers-color-scheme: light)').matches ? 'light' : 'dark');
  const [lang, setL] = useState<Lang>(currentLang());
  const [route, setRoute] = useState<Route>(model ? { name: 'home' } : { name: 'setup' });
  const go = (r: Route) => { setRoute(r); history.pushState(r, ''); window.scrollTo(0, 0); };
  useEffect(() => {
    history.replaceState(route, '');
    const onPop = (e: PopStateEvent) => setRoute(e.state ?? { name: 'home' });
    addEventListener('popstate', onPop);
    return () => removeEventListener('popstate', onPop);
  }, []);
  useEffect(() => { document.documentElement.className = theme; }, [theme]);
  const switchLang = (l: Lang) => { setLang(l); setL(l); };
  const p = profileOf(model || 'es601', region);

  return (
    <div class="app" key={lang}>
      {route.name === 'setup' && (
        <Setup model={model} region={region} lang={lang} onLang={switchLang} onRegion={setRegion}
          onPick={(m) => { setModel(m); go({ name: 'home' }); }} />
      )}
      {route.name === 'home' && (
        <Home p={p} model={model} theme={theme} onTheme={() => setTheme(theme === 'dark' ? 'light' : 'dark')}
          onMachine={() => go({ name: 'setup' })} go={go} />
      )}
      {route.name === 'brew' && <Brew d={drinkById(route.id)!} p={p} from={route.from} go={go} />}
      {route.name === 'recipe' && <Recipe d={drinkById(route.id)!} p={p} start={route.step ?? 0} go={go} />}
      {route.name === 'timer' && <Timer d={drinkById(route.id)!} from={route.from} go={go} />}
    </div>
  );
}

function Setup(props: { model: string; region: string; lang: Lang; onLang: (l: Lang) => void; onRegion: (r: string) => void; onPick: (m: string) => void }) {
  return (
    <main class="page">
      <div class="lab">{t('onb_eyebrow')}</div>
      <h1 class="h title">{t('onb_machine_title')}</h1>
      <p class="soft">{t('onb_machine_sub')}</p>
      <div class="seg">
        {(['en', 'it'] as Lang[]).map((l) => (
          <button class={`pill ${props.lang === l ? 'on' : ''}`} onClick={() => props.onLang(l)}>{t(`onb_lang_${l}`)}</button>
        ))}
      </div>
      <div class="machines">
        {M.models.map((m) => (
          <button class={`glass card machine ${props.model === m.id ? 'sel' : ''}`} onClick={() => props.onPick(m.id)}>
            <span class="code">{m.code}</span>
            <span class="h head">{t(m.name)}</span>
            <span class="caption">{t(m.summary)}</span>
          </button>
        ))}
      </div>
      <div class="lab">{t('onb_region_label')}</div>
      <div class="seg">
        {['eu', 'us'].map((r) => (
          <button class={`pill ${props.region === r ? 'on' : ''}`} onClick={() => props.onRegion(r)}>{t(`region_${r}`)}</button>
        ))}
      </div>
    </main>
  );
}

function spec(d: Drink): string {
  const out = d.outputMl?.[String(d.defaultStrength)] ?? Object.values(d.outputMl ?? {})[0];
  if (d.doseG && out) return `${num(d.doseG)} g → ${num(out)} ml`;
  if (out) return `${num(out)} ml`;
  const milk = baseMilk(d);
  if (milk) return `${milk} ml`;
  if (d.community?.tag) return t(d.community.tag);
  if (d.froth) return t(M.froths[d.froth]);
  return '';
}

function Home(props: { p: Profile; model: string; theme: string; onTheme: () => void; onMachine: () => void; go: (r: Route) => void }) {
  const [cat, setCat] = useSetting('web.cat', 'espresso');
  const model = M.models.find((m) => m.id === props.model) ?? M.models[1];
  const list = drinksIn(cat, props.p);
  const open = (d: Drink) => props.go(hasBrewGuide(d) ? { name: 'brew', id: d.id } : { name: 'recipe', id: d.id });
  return (
    <main class="page">
      <header class="top">
        <div>
          <div class="lab">Luxe</div>
          <h1 class="h title">{t('nav_drinks')}</h1>
        </div>
        <div class="row-gap">
          <button class="pill small" onClick={props.onTheme} aria-label="theme">{props.theme === 'dark' ? '☾' : '☀'}</button>
          <button class="pill small" onClick={props.onMachine}>{model.code}</button>
        </div>
      </header>
      <nav class="cats">
        {CATEGORIES.filter((c) => drinksIn(c, props.p).length).map((c) => (
          <button class={`pill ${cat === c ? 'on' : ''}`} onClick={() => setCat(c)}>{t(M.categories[c])}</button>
        ))}
      </nav>
      {cat === 'community' && <p class="note">{t('rc_source_community')}</p>}
      <div class="grid">
        {list.map((d, i) => (
          <button class="glass tile" style={{ animationDelay: `${i * 30}ms` }} onClick={() => open(d)}>
            <Glass d={d} />
            <span class="h name">{t(d.name)}</span>
            <span class="caption">{spec(d)}</span>
          </button>
        ))}
      </div>
    </main>
  );
}

/** A small glass whose layers hint at the drink (coffee, milk, foam), like the phone's tiles. */
function Glass({ d }: { d: Drink }) {
  const milk = baseMilk(d) ?? (d.kind === 'froth' ? 120 : 0);
  const coffee = d.kind === 'froth' || d.id.startsWith('cr_matcha') ? 0 : 1;
  const foam = d.froth && d.froth !== 'steamed' ? 1 : 0;
  const cold = d.category === 'cold' || d.froth === 'cold_foam';
  return (
    <span class={`cup ${cold ? 'tall' : ''}`} aria-hidden="true">
      {foam ? <i class="foam" /> : null}
      {milk ? <i class="milk" style={{ flex: Math.min(4, milk / 60) }} /> : null}
      {coffee ? <i class={d.id.startsWith('cr_matcha') ? 'matcha' : 'coffee'} style={milk || foam ? { flex: 1 } : { flex: 'none', height: d.kind === 'americano' ? '78%' : d.basket === 'luxe' ? '55%' : d.basket === 'double' ? '42%' : '30%' }} /> : null}
    </span>
  );
}

function StepList(props: { steps: Step[]; open: number; setOpen: (i: number) => void; last: string; onLast: () => void; extra?: (s: Step) => preact.ComponentChildren }) {
  const { steps, open } = props;
  const ref = useRef<HTMLLIElement>(null);
  useEffect(() => { ref.current?.scrollIntoView({ block: 'nearest', behavior: 'smooth' }); }, [open]);
  return (
    <ol class="steps">
      {steps.map((s, i) => i === open ? (
        <li class="glass open" ref={ref}>
          <div class="step-head"><span class="disc">{i + 1}</span><span class="h step-title">{s.title}</span></div>
          <p class="detail"><Rich text={s.detail} /></p>
          {props.extra?.(s)}
          <div class="backnext">
            {i > 0 ? <button class="link" onClick={() => props.setOpen(i - 1)}>← {t('brew_back')}</button> : <span />}
            <button class="cta" onClick={() => (i === steps.length - 1 ? props.onLast() : props.setOpen(i + 1))}>
              {i === steps.length - 1 ? props.last : t('brew_next')}
            </button>
          </div>
        </li>
      ) : (
        <li class={`closed ${i < open ? 'done' : ''}`} onClick={() => props.setOpen(i)}>
          <span class="disc">{i < open ? '✓' : i + 1}</span><span>{s.title}</span>
        </li>
      ))}
    </ol>
  );
}

function Back({ label, onClick }: { label: string; onClick: () => void }) {
  return <button class="link back" onClick={onClick}>← {label}</button>;
}

function Brew({ d, p, from, go }: { d: Drink; p: Profile; from?: string; go: (r: Route) => void }) {
  const [mineS, setMine] = useSetting(mineKey(d.id), get(recKey(d.id)) ?? String(DEFAULT_GRIND));
  const [strS, setStr] = useSetting(`strength.${d.id}`, String(d.defaultStrength));
  const [open, setOpen] = useState(0);
  const mine = Number(mineS), strength = Number(strS);
  const rec = get(recKey(d.id)) ? Number(get(recKey(d.id))) : null;
  const steps = brewSteps(d, strength, mine, rec, p).slice(from ? 1 : 0);
  const out = d.outputMl?.[strS];
  const fromD = drinkById(from);
  const clamp = (g: number) => Math.max(M.grind.finest, Math.min(M.grind.coarsest, g));
  return (
    <main class="page">
      <Back label={fromD ? t(fromD.name) : t('nav_drinks')} onClick={() => history.back()} />
      <h1 class="h title">{t(d.name)}</h1>
      <div class="tags">
        <span class="tag">{t(M.baskets[d.basket ?? 'double'].name)}</span>
        {d.doseG ? <span class="tag">{num(d.doseG)} g{out ? ` → ${num(out)} ml` : ''}</span> : null}
        <button class="tag amber" onClick={() => setStr(String((strength % 3) + 1))}>{t('strength')} {'•'.repeat(strength)}</button>
      </div>
      <StepList steps={steps} open={open} setOpen={setOpen} last={t('timer_start')} onLast={() => go({ name: 'timer', id: d.id, from })}
        extra={(s) => s.grind ? (
          <div class="dial">
            <button class="rb steel" onClick={() => setMine(String(clamp(mine - 1)))} aria-label="finer">−</button>
            <div class="face dialface"><span class="h big">{mine}</span><span class="caption">1 · 25</span></div>
            <button class="rb steel" onClick={() => setMine(String(clamp(mine + 1)))} aria-label="coarser">+</button>
          </div>
        ) : null} />
    </main>
  );
}

function Recipe({ d, p, start, go }: { d: Drink; p: Profile; start: number; go: (r: Route) => void }) {
  const dbl = espressoBase(d);
  const canSingle = dbl?.id === 'espresso_double' && p.singleBasket;
  const [single, setSingle] = useSetting(`recipe.single.${d.id}`, 'no');
  const base = single === 'yes' && canSingle ? drinkById('espresso_single') : dbl;
  const m0 = baseMilk(d);
  const milk = m0 != null && single === 'yes' && canSingle ? Math.round(m0 / 2) : m0;
  const grind = base ? Number(get(mineKey(base.id)) ?? get(recKey(base.id)) ?? NaN) : NaN;
  const steps = recipeSteps(d, base, milk, Number.isNaN(grind) ? null : grind, get('temp.none') ?? 'M', p);
  // -1: back from the brew guide's timer, open the step after the espresso.
  const [open, setOpen] = useState(start < 0 ? Math.min(steps.length - 1, steps.findIndex((s) => s.guide) + 1) : start);
  const source = d.recipe ? t('rc_source_card') : d.community?.source ? t(d.community.source) : d.category === 'community' ? t('rc_source_community') : t('rc_source_manual');
  return (
    <main class="page">
      <Back label={t('nav_drinks')} onClick={() => history.back()} />
      <h1 class="h title">{t(d.name)}</h1>
      <div class="tags">
        <span class="tag">{source}</span>
        {canSingle ? (
          <div class="seg inline">
            <button class={`pill small ${single !== 'yes' ? 'on' : ''}`} onClick={() => setSingle('no')}>{t('rc_double')}</button>
            <button class={`pill small ${single === 'yes' ? 'on' : ''}`} onClick={() => setSingle('yes')}>{t('rc_single')}</button>
          </div>
        ) : null}
      </div>
      <StepList steps={steps} open={open} setOpen={setOpen} last={t('rc_done')} onLast={() => history.back()}
        extra={(s) => s.guide && base ? (
          <button class="ghost glass" onClick={() => go({ name: 'brew', id: base.id, from: d.id })}>▶ {t('rc_guide')}</button>
        ) : null} />
    </main>
  );
}

/** Tap timer: Start when you press START BREW, Stop when the flow ends. The 25–30 s window is community advice. */
function Timer({ d, from, go }: { d: Drink; from?: string; go: (r: Route) => void }) {
  const [startAt, setStartAt] = useState<number | null>(null);
  const [stopAt, setStopAt] = useState<number | null>(null);
  const [, tick] = useState(0);
  useEffect(() => {
    if (startAt == null || stopAt != null) return;
    const id = setInterval(() => tick((n) => n + 1), 100);
    return () => clearInterval(id);
  }, [startAt, stopAt]);
  const s = startAt == null ? 0 : ((stopAt ?? performance.now()) - startAt) / 1000;
  const { shotMinS: lo, shotMaxS: hi } = M.community;
  const espresso = d.kind === 'espresso';
  const verdict = s < lo ? t('timer_window_under') : s > hi ? t('timer_window_over') : t('timer_window_in');
  const fromD = drinkById(from);
  const ring = Math.min(1, s / 40);
  return (
    <main class="page timer">
      <Back label={t(d.name)} onClick={() => history.back()} />
      <div class="ring" style={{ '--p': ring, '--lo': lo / 40, '--hi': hi / 40 } as any}>
        <div class={`face ringface ${startAt != null && stopAt == null ? 'run' : ''}`}>
          <span class="h huge">{num(Math.floor(s * 10) / 10)}</span>
          <span class="caption">s</span>
        </div>
      </div>
      <p class="soft center">
        {startAt == null ? t('timer_ready_manual') : stopAt == null ? t('timer_wait_stop') : t('timer_stopped')}
      </p>
      {espresso ? <p class="caption center">{t('timer_window', lo, hi)}{stopAt != null ? ` · ${verdict}` : ''}</p> : null}
      <div class="timer-actions">
        {startAt == null && <button class="cta wide" onClick={() => setStartAt(performance.now())}>{t('timer_start')}</button>}
        {startAt != null && stopAt == null && <button class="cta wide" onClick={() => setStopAt(performance.now())}>{t('timer_stop')}</button>}
        {stopAt != null && (
          <>
            <button class="ghost glass" onClick={() => { setStartAt(null); setStopAt(null); }}>{t('timer_new')}</button>
            {fromD ? <button class="cta" onClick={() => go({ name: 'recipe', id: fromD.id, step: -1 })}>{t('timer_back_recipe', t(fromD.name))}</button> : null}
          </>
        )}
      </div>
    </main>
  );
}
