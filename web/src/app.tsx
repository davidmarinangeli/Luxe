import { SOUNDS, chime } from './sound';
import type { ComponentChildren } from 'preact';
import { useEffect, useRef, useState } from 'preact/hooks';
import { LANGS, t, currentLang, setLang, type Lang } from './i18n';
import { DOCK_KEEP_ON, DOCK_SHELF, DOCK_SHELF_MIN, SHELF_MINUTES, createIdleController, createWakeLock, shelfTimeoutMs } from './dock';
import { M, drinkById, profileOf } from './machine';
import { backupJson, restoreJson, useSetting } from './store';
import { BackButton, Cta, Ghost, Icon, Lab } from './ui';
import { THEME, useDark } from './theme';
import { CLOCK_KEY, type Go, type Route } from './nav';
import { Home } from './screens/home';
import { PuckCheck } from './screens/puck';
import { ios, standalone, useInstall } from './install';
import { followTheme, saveFile, shell, withGemini } from './shell';
import { GEMINI_KEY } from './puck';
import { AI_SHOT, testKey } from './shotreader';
import { prefetchPhotos } from './guide';
import { Coach } from './screens/coach';
import { Log } from './screens/log';
import { Beans } from './screens/beans';
import { Care } from './screens/care';
import { CupPicker } from './screens/cup';
import { Inventory, Unlock } from './screens/pantry';
import { ImportDrink, MyDrinkEditor } from './screens/mydrink';
import { drinkInHash } from './mine';
import { isLinked, pairInHash } from './linked';
import { LinkCard, Pair } from './screens/link';
import { Guide } from './screens/guide';
import { Nav } from './screens/menubar';
import { Shelf } from './screens/shelf';
import { Support, supportUrl } from './screens/support';
import { News, NewsRow } from './screens/news';
import { PlaceSetting, Welcome } from './screens/welcome';
import { CanDo } from './screens/can';
import { MachineArt } from './screens/machines';
import { TipLayer } from './screens/tip';
import { allNotes, SEEN, unread } from './news';
import { GuestCard, GuestHome } from './screens/guest';
import { placeOf } from './place';
import { travel } from './travel';
import { GUEST_ON, IDLE_MS, URL_BASE, guestActive, visitingHost } from './guest';
import { set } from './store';
import { COUNT } from './count';

/** The satin pages: your things. Everything about a drink stays on black glass, where the machine is. */
/** The places of the menu. Every other screen has the room to itself, with the same round button to leave it. */
const places = (r: Route) => (r.name === 'home' && !r.cat) || (r.name === 'beans' && !r.edit) || (r.name === 'care' && !r.topic) || r.name === 'log' || r.name === 'setup';
/** Links and history entries from before the one guide. */
const known = (r: Route): Route => (r.name === 'brew' || r.name === 'recipe' || r.name === 'timer' ? { name: 'guide', id: r.id } : r);

export function App() {
  const [model, setModel] = useSetting('machine.model', '');
  const [region, setRegion] = useSetting('machine.region', navigator.language.endsWith('US') ? 'us' : 'eu');
  const [lang, setL] = useState<Lang>(currentLang());
  const [shelfOn] = useSetting(DOCK_SHELF, 'off');
  const [shelfMin] = useSetting(DOCK_SHELF_MIN, '10');
  const [keepOn] = useSetting(DOCK_KEEP_ON, 'off');
  const [shelf, setShelf] = useState(false);
  // A shot is running: no standby clock, no way back to the guests' menu.
  const [busy, setBusy] = useState(false);
  const busyRef = useRef(false);
  busyRef.current = busy;
  const idleRef = useRef<ReturnType<typeof createIdleController> | null>(null);
  const wakeRef = useRef<ReturnType<typeof createWakeLock> | null>(null);
  // A route in the hash (`#{"name":"brew",...}`) opens that screen directly: screenshots, and later shared links.
  const [route, setRoute] = useState<Route>(() => {
    if (guestActive()) return { name: 'guest' };
    const pair = pairInHash(location.hash);
    if (pair) return { name: 'pair', code: pair };
    const shared = drinkInHash(location.hash);
    if (shared) return { name: 'import', code: shared };
    try { if (location.hash.length > 1) return known(JSON.parse(decodeURIComponent(location.hash.slice(1))) as Route); } catch { /* ignore */ }
    return model ? { name: 'home' } : { name: 'setup' };
  });
  useEffect(() => {
    const idle = createIdleController({ timeoutMs: shelfTimeoutMs(shelfMin), onIdle: () => setShelf(true) });
    const wl = createWakeLock();
    idleRef.current = idle;
    wakeRef.current = wl;
    return () => { idle.dispose(); wl.dispose(); };
  }, []);
  useEffect(() => {
    const suppress = shelf || busy || route.name === 'setup';
    idleRef.current?.configure({ enabled: shelfOn === 'on', suppressed: suppress, timeoutMs: shelfTimeoutMs(shelfMin) });
  }, [shelfOn, shelfMin, shelf, busy, route.name]);
  useEffect(() => {
    wakeRef.current?.setEnabled(keepOn === 'on' || shelf || route.name === 'guide');
  }, [keepOn, shelf, route.name]);
  const wake = () => { setShelf(false); idleRef.current?.poke(); };
  const go: Go = (to, replace) => {
    const r = known(to);
    travel(r.name === 'cup' ? 'stay' : replace ? 'swap' : 'in', () => setRoute(r));
    if (replace) history.replaceState(r, ''); else history.pushState(r, '');
    document.querySelector('.scr')?.scrollTo(0, 0);
  };
  useEffect(() => {
    // A host's menu keeps its link, so a reload opens it again.
    history.replaceState(route, '', visitingHost() ? location.pathname + location.hash : location.pathname);
    const onPop = (e: PopStateEvent) => travel(document.querySelector('.cup-stage') ? 'stay' : 'out', () => setRoute(e.state ? known(e.state) : { name: 'home' }));
    addEventListener('popstate', onPop);
    return () => removeEventListener('popstate', onPop);
  }, []);
  const [scrolled, setScrolled] = useState(false);
  const dark = useDark();
  const [theme] = useSetting(THEME, 'auto');
  useEffect(() => { if (shell) followTheme(theme || 'auto'); }, [theme]);
  useEffect(() => { document.documentElement.className = dark ? 'dark graphite' : 'light steelpage'; document.querySelector('meta[name=theme-color]')?.setAttribute('content', dark ? '#171a1d' : '#e4e7e9'); }, [dark]);
  // Guest / Airbnb mode: only the guest home and the guides; back to the guest home after 2 min without a touch.
  const guest = guestActive();
  useEffect(() => {
    if (!guest) return;
    let last = Date.now();
    const touch = () => { last = Date.now(); };
    const evs = ['pointerdown', 'keydown', 'touchstart', 'wheel'];
    evs.forEach((e) => addEventListener(e, touch, { passive: true }));
    const timer = setInterval(() => { if (Date.now() - last >= IDLE_MS && !busyRef.current && history.state?.name !== 'guest') { last = Date.now(); go({ name: 'guest' }, true); } }, 5000);
    return () => { evs.forEach((e) => removeEventListener(e, touch)); clearInterval(timer); };
  }, [guest]);
  const switchLang = (l: Lang) => { setLang(l); setL(l); };
  // Ninja's photos for this machine, fetched as soon as it is picked so the guide never waits (the phone's onboarding).
  useEffect(() => { if (model) { prefetchPhotos(model); } }, [model]);
  const p = profileOf(model || 'es601', region);
  const d = 'id' in route && typeof route.id === 'string' ? drinkById(route.id) : undefined;
  const guide = route.name === 'guide' && d ? <Guide key={`${d.id}-${route.shot ?? ''}`} d={d} p={p} start={route.step} shotId={route.shot} go={go} onBusy={setBusy} /> : null;
  const box = (cls: string, children: ComponentChildren) => (
    <div class={`box ${scrolled ? 'scrolled' : ''}`}><div class="scr" onScroll={(e) => setScrolled(e.currentTarget.scrollTop > 4)}><div class={`app ${cls}`} key={lang}>{children}</div></div><TipLayer go={go} quiet={guest || busy || shelf || !model} />{shelf ? <Shelf p={p} onWake={wake} /> : null}</div>
  );
  if (guest) return box('guest-app', guide ?? <GuestHome p={p} go={go} />);

  const menu = !!model && places(route);
  const leave = !model || (['mine', 'import', 'pair', 'cup'].includes(route.name) || (route.name === 'beans' && !!route.edit));
  return box(menu ? '' : leave ? 'bare left' : 'bare', (
    <>
      {menu ? <Nav route={route} go={go} /> : null}
      {leave && model ? <span class="leave"><BackButton onClick={() => (history.length > 1 ? history.back() : go({ name: 'home' }, true))} /></span> : null}
      {guide}
      {route.name === 'setup' && !model ? (
        <Welcome region={region} lang={lang} onRegion={setRegion} onLang={switchLang} onDone={(m) => {
          setModel(m);
          // Someone new has no old version to compare with: nothing is news to them.
          if (allNotes()[0]) set(SEEN, allNotes()[0].version);
          go({ name: 'home' }, true);
        }} />
      ) : null}
      {route.name === 'setup' && model ? (
        <Setup model={model} region={region} lang={lang} onLang={switchLang} onRegion={setRegion}
          onPick={setModel} at={route.at}
          onOpenClock={() => { go({ name: 'home' }, true); setShelf(true); }}
          onSupport={() => go({ name: 'support' })} go={go}
          onGuest={() => go({ name: 'guest' }, true)}
          wakeSupported={wakeRef.current?.supported ?? (typeof navigator !== 'undefined' && 'wakeLock' in navigator)} />
      ) : null}
      {route.name === 'home' && <Home p={p} cat={route.cat} go={go} />}
      {route.name === 'puck' && <PuckCheck key={`${route.shot}-${route.id}`} p={p} shot={route.shot} id={route.id} go={go} />}
      {route.name === 'coach' && <Coach key={route.shot} id={route.shot} startDetails={route.details} go={go} />}
      {route.name === 'log' && <Log p={p} go={go} />}
      {route.name === 'care' && <Care key={route.topic} p={p} topic={route.topic} go={go} />}
      {route.name === 'inventory' && <Inventory p={p} go={go} />}
      {route.name === 'cup' && d ? <CupPicker key={d.id} d={d} /> : null}
      {route.name === 'unlock' && <Unlock p={p} go={go} />}
      {route.name === 'beans' && <Beans key={`${route.edit}-${route.id}`} p={p} edit={route.edit} id={route.id} scanned={route.scanned} go={go} />}
      {route.name === 'import' && <ImportDrink key={route.code} p={p} code={route.code} go={go} />}
      {route.name === 'pair' && <Pair key={route.code} code={route.code} go={go} done={route.done} ready={!!model} />}
      {route.name === 'mine' && <MyDrinkEditor key={`${route.id}-${route.page}`} p={p} id={route.id} page={route.page} go={go} />}
      {route.name === 'news' && <News go={go} />}
      {route.name === 'can' && <CanDo p={p} go={go} />}
      {route.name === 'support' && <Support go={go} dark={dark} />}
    </>
  ));
}

function Setup(props: {
  model: string; region: string; lang: Lang; onLang: (l: Lang) => void; onRegion: (r: string) => void;
  onPick: (m: string) => void; onOpenClock: () => void; onSupport: () => void; onGuest: () => void; wakeSupported: boolean; go: Go;
  /** Opened for one card: the puck check sends here for the key. */
  at?: 'ai' | 'audio' | 'guest' | 'dock';
}) {
  const [msg, setMsg] = useState('');
  // Notes nobody has read come before everything; otherwise they are one of the last lines.
  const fresh = !!unread();
  const curIsMini = M.models.find((m) => m.id === props.model)?.isMini ?? false;
  const [familyMini, setFamilyMini] = useState(curIsMini);
  const [scaleNote, setScaleNote] = useState(false);
  useEffect(() => { if (props.model) setFamilyMini(curIsMini); }, [props.model, curIsMini]);
  const familyModels = M.models.filter((m) => m.isMini === familyMini);
  const pick = (id: string) => {
    const nextMini = M.models.find((m) => m.id === id)?.isMini ?? false;
    if (props.model && nextMini !== curIsMini) setScaleNote(true);
    props.onPick(id);
  };
  const save = () => {
    const name = `luxe-backup-${new Date().toISOString().slice(0, 10)}.json`;
    if (shell) return saveFile(name, backupJson());
    const a = document.createElement('a');
    a.href = URL.createObjectURL(new Blob([backupJson()], { type: 'application/json' }));
    a.download = name;
    a.click();
  };
  const restore = (f?: File) => { if (f) f.text().then((txt) => { const n = restoreJson(txt); setMsg(n == null ? t('web_import_bad') : t('web_imported', n)); }); };
  const inst = useInstall();
  const mine = M.models.find((m) => m.id === props.model);
  useEffect(() => { if (props.at && props.at !== 'ai') document.querySelector(`[data-at=${props.at}]`)?.scrollIntoView({ block: 'start' }); }, [props.at]);
  const [openMachine, setOpenMachine] = useState(false);
  const languages = (
    <div class="segmented lang-seg">
      {LANGS.map((l) => (
        <button class={props.lang === l ? 'on' : ''} onClick={() => props.onLang(l)}>{t(`onb_lang_${l}`)}</button>
      ))}
    </div>
  );
  const machine = (
    <>
      <div class="segmented">
        <button class={!familyMini ? 'on' : ''} onClick={() => { setFamilyMini(false); if (props.model && curIsMini) pick('es601'); }}>{t('onb_family_full')}</button>
        <button class={familyMini ? 'on' : ''} onClick={() => { setFamilyMini(true); if (props.model && !curIsMini) pick('es351'); }}>{t('onb_family_mini')}</button>
      </div>
      <div class="machines">
        {familyModels.map((m) => (
          <button class={`glass card machine ${props.model === m.id ? 'sel' : ''}`} onClick={() => pick(m.id)}>
            <MachineArt id={m.id} />
            <span class="grow"><span class="code">{m.code}</span><span class="h head">{t(m.name)}</span><span class="caption">{t(m.summary)}</span></span>
          </button>
        ))}
      </div>
      {scaleNote ? <p class="note-card inline">{t('set_grind_scale_note')}</p> : null}
      <Lab>{t('onb_region_label')}</Lab>
      <div class="segmented">
        {['eu', 'us'].map((r) => (
          <button class={props.region === r ? 'on' : ''} onClick={() => props.onRegion(r)}>{t(`region_${r}_short`)}</button>
        ))}
      </div>
    </>
  );
  // What people change most comes first (owner, 2026-12-26); what is set once, or read once, comes last.
  return (
    <main class="page setup settings">
      <h1 class="h title">{t('set_title')}</h1>
      <div class="set-cards">
        {fresh ? <NewsRow go={props.go} /> : null}
        <button class="glass care-row news-row" onClick={() => props.go({ name: 'can' })}><span><b class="h">{t('can_title')}</b><small>{t('can_sub')}</small></span><Icon name="Chevron" size={18} /></button>
        <ThemeCard />
        <div data-at="audio"><AudioCard /></div>
        {/* A phone that joined a dock looks here; for one that is alone it is no first thing. */}
        {isLinked() ? <LinkCard go={props.go} /> : null}
        <div data-at="guest"><GuestCard p={profileOf(props.model || 'es601', props.region)} model={props.model || 'es601'} region={props.region}
          onStart={() => { set(GUEST_ON, 'on'); props.onGuest(); }} /></div>
        {withGemini ? <AiCard at={props.at === 'ai'} /> : null}
        <div data-at="dock"><DockCard onOpenClock={props.onOpenClock} wakeSupported={props.wakeSupported} /></div>
        {isLinked() ? null : <LinkCard go={props.go} />}
        {!standalone() ? (
          <section class="glass card">
            <Lab>{t('web_install')}</Lab>
            <p class="soft">{ios() ? t('web_install_ios') : t('web_install_android')}</p>
            {inst.can ? <Ghost icon="Arrow" label={t('web_install_go')} onClick={() => void inst.install()} /> : null}
          </section>
        ) : null}
        <section class="glass card"><Lab>{t('set_lang')}</Lab>{languages}</section>
        <section class="glass card set-machine">
          <Lab>{t('set_tab_machine')}</Lab>
          <div class="setting-row">
            {mine ? <MachineArt id={mine.id} /> : null}<span class="grow"><b class="h">{mine ? t(mine.name) : ''}</b><small>{mine?.code}, {t(`region_${props.region}_short`)}</small></span>
            <button class="ghost-btn glass" aria-expanded={openMachine} onClick={() => setOpenMachine(!openMachine)}><span>{t(openMachine ? 'my_close' : 'coach_change')}</span></button>
          </div>
          {openMachine ? machine : null}
        </section>
        <section class="glass card">
          <Lab>{t('web_backup')}</Lab>
          <p class="soft">{t(shell ? 'ios_backup_body' : 'web_backup_body')}</p>
          <div class="row">
            <Ghost icon="Arrow" label={t('web_export')} onClick={save} />
            <label class="ghost-btn glass file"><Icon name="Refresh" size={18} /><span>{t('web_import')}</span>
              <input type="file" accept="application/json,.json" hidden onChange={(e) => restore((e.target as HTMLInputElement).files?.[0])} />
            </label>
          </div>
          {msg ? <p class="caption">{msg}</p> : null}
        </section>
        {shell ? null : <CountCard />}
        {fresh ? null : <NewsRow go={props.go} />}
        <SupportCard onOpen={props.onSupport} />
        <AboutCard />
      </div>
    </main>
  );
}

/** Gemini AI (Settings on the phone): the owner's own free key, kept in this browser and sent only to Google. */
function AiCard({ at }: { at: boolean }) {
  const card = useRef<HTMLElement>(null);
  useEffect(() => { if (at) { card.current?.scrollIntoView({ block: 'start' }); card.current?.querySelector('input')?.focus({ preventScroll: true }); } }, [at]);
  const [key, setKey] = useSetting(GEMINI_KEY, '');
  const [shot, setShot] = useSetting(AI_SHOT, 'on');
  const [text, setText] = useState('');
  const [test, setTest] = useState<string | null>(null);
  const has = key.trim() !== '';
  return (
    <section class="glass card" ref={card}>
      <Lab>{t('set_ai_sec')}</Lab>
      <p class="soft">{t(has ? 'set_ai_key_set' : 'set_ai_key_unset')}</p>
      <div class="pk-key-edit">
        <input class="well" type="password" autoComplete="off" placeholder={t('set_ai_key')} value={text} onInput={(e) => setText((e.target as HTMLInputElement).value)} />
        <button class="link acc" disabled={!text.trim()} onClick={() => { setKey(text.trim()); setText(''); setTest(null); }}>{t('pk_key_save')}</button>
        {has ? <button class="link" onClick={async () => { setTest(t('set_ai_testing')); setTest((await testKey(key.trim())) ?? t('set_ai_ok')); }}>{t('set_ai_test')}</button> : null}
      </div>
      {test ? <p class="caption">{test}</p> : null}
      <div class="setting-row">
        <span>{t('set_ai_shot')}</span>
        <div class="segmented fill">
          {['off', 'on'].map((v) => <button class={(shot === 'off' ? 'off' : 'on') === v ? 'on' : ''} onClick={() => setShot(v)}>{t(`set_${v}`)}</button>)}
        </div>
      </div>
    </section>
  );
}

function ThemeCard() {
  const [theme, setTheme] = useSetting(THEME, 'auto');
  return (
    <section class="glass card">
      <Lab>{t('set_theme')}</Lab>
      <div class="segmented fill">
        {([['auto', 'set_units_auto'], ['light', 'set_theme_light'], ['dark', 'set_theme_dark']] as const).map(([v, k]) => (
          <button class={(theme || 'auto') === v ? 'on' : ''} aria-pressed={(theme || 'auto') === v} onClick={() => setTheme(v)}>{t(k)}</button>
        ))}
      </div>
    </section>
  );
}

/** The anonymous visit count (count.ts) and its switch. */
function CountCard() {
  const [on, setOn] = useSetting(COUNT, 'on');
  return (
    <section class="glass card">
      <div class="setting-row">
        <span>{t('web_count')}</span>
        <div class="segmented fill">
          {['off', 'on'].map((v) => <button class={(on === 'off' ? 'off' : 'on') === v ? 'on' : ''} aria-pressed={(on === 'off' ? 'off' : 'on') === v} onClick={() => setOn(v)}>{t(`set_${v}`)}</button>)}
        </div>
      </div>
      <p class="caption">{t('web_count_body')}</p>
    </section>
  );
}

/** Dock / idle clock settings on the web (low-power OLED standby clock + optional Wake Lock). */
function DockCard({ onOpenClock, wakeSupported }: { onOpenClock: () => void; wakeSupported: boolean }) {
  const [shelf, setShelf] = useSetting(DOCK_SHELF, 'off');
  const [mins, setMins] = useSetting(DOCK_SHELF_MIN, '10');
  const [keep, setKeep] = useSetting(DOCK_KEEP_ON, 'off');
  const [clock, setClock] = useSetting(CLOCK_KEY, 'auto');
  return (
    <section class="glass card">
      <Lab>{t('set_place')}</Lab>
      <PlaceSetting />
      <div class="setting-row">
        <span>{t('set_clock')}</span>
        <div class="segmented fill">
          {([['auto', 'set_units_auto'], ['12', 'set_clock_12'], ['24', 'set_clock_24']] as const).map(([v, k]) => (
            <button class={(clock || 'auto') === v ? 'on' : ''} onClick={() => setClock(v)}>{t(k)}</button>
          ))}
        </div>
      </div>
      {placeOf() === 'hand' ? null : <>
      <div class="setting-row">
        <span>{t('set_dock_shelf')}</span>
        <div class="segmented fill">
          {['off', 'on'].map((x) => <button class={(shelf === 'on' ? 'on' : 'off') === x ? 'on' : ''} onClick={() => setShelf(x)}>{t(`set_${x}`)}</button>)}
        </div>
      </div>
      {shelf === 'on' ? (
        <div class="setting-row">
          <span>{t('set_dock_timeout')}</span>
          <div class="segmented fill">
            {SHELF_MINUTES.map((m) => <button class={String(m) === mins ? 'on' : ''} onClick={() => setMins(String(m))}>{m}</button>)}
          </div>
        </div>
      ) : null}
      <div class="setting-row">
        <span>{t('set_dock_keep_on')}</span>
        <div class="segmented fill">
          {['off', 'on'].map((x) => <button disabled={!wakeSupported && x === 'on'} class={(keep === 'on' ? 'on' : 'off') === x ? 'on' : ''} onClick={() => setKeep(x)}>{t(`set_${x}`)}</button>)}
        </div>
      </div>
      <p class="caption">{t('web_dock_note')}</p>
      {!wakeSupported ? <p class="caption">{t('web_dock_no_wakelock')}</p> : null}
      <div class="row">
        <Ghost icon="Clock" label={t('web_dock_now')} onClick={onOpenClock} />
      </div>
      </>}
    </section>
  );
}

/** Audio sensing (Settings on the phone): only the pump ear exists on the web so far. */
function AudioCard() {
  return (
    <section class="glass card">
      <Lab>{t('set_audio_sec')}</Lab>
      <OnOff k={SOUNDS} label="set_sounds" onSet={(v) => { if (v === 'on') chime('step', true); }} />
      <OnOff k="audio.pump" label="set_audio_pump" />
      <OnOff k="audio.grind" label="set_audio_grind" />
      <OnOff k="audio.beep" label="set_audio_beep" />
      <p class="caption">{t('web_mic_note')}</p>
    </section>
  );
}

function OnOff({ k, label, onSet }: { k: string; label: string; onSet?: (v: string) => void }) {
  const [v, setV] = useSetting(k, 'on');
  return (
    <div class="setting-row">
      <span>{t(label)}</span>
      <div class="segmented fill">
        {['off', 'on'].map((x) => <button class={(v === 'off' ? 'off' : 'on') === x ? 'on' : ''} onClick={() => { setV(x); onSet?.(x); }}>{t(`set_${x}`)}</button>)}
      </div>
    </div>
  );
}

/** Who made this and who did not, what happens to your data, and where to ask. Apple and Google want the policy inside the app. */
function AboutCard() {
  const page = (name: string) => `${shell ? URL_BASE : import.meta.env.BASE_URL}${name}.html`;
  return (
    <section class="glass card">
      <Lab>{t('web_about')}</Lab>
      <p class="soft">{t('web_independent')}</p>
      <div class="row">
        <a class="ghost-btn glass" href={page('privacy')} target="_blank" rel="noopener">{t('web_privacy')}</a>
        <a class="ghost-btn glass" href={page('support')} target="_blank" rel="noopener">{t('web_help')}</a>
      </div>
    </section>
  );
}

/** Optional voluntary tip link opening the standalone Support screen. Hidden when M.supportUrl is blank. */
function SupportCard({ onOpen }: { onOpen: () => void }) {
  if (!supportUrl()) return null;
  return (
    <section class="glass card">
      <Lab>{t('support_sec')}</Lab>
      <p class="soft">{t('support_settings_hint')}</p>
      <div class="row">
        <Ghost icon="Bean" label={t('support_cta')} onClick={onOpen} />
      </div>
    </section>
  );
}
