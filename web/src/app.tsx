import { useEffect, useState } from 'preact/hooks';
import { t, currentLang, setLang, type Lang } from './i18n';
import { M, drinkById, profileOf } from './machine';
import { backupJson, restoreJson, useSetting } from './store';
import { Cta, Ghost, Icon, Lab, TabBar } from './ui';
import type { Go, Route } from './nav';
import { Home } from './screens/home';
import { Brew, Recipe } from './screens/brew';
import { Timer } from './screens/timer';
import { PuckCheck } from './screens/puck';
import { GEMINI_KEY } from './puck';
import { AI_SHOT, testKey } from './shotreader';
import { prefetchPhotos } from './guide';
import { Coach } from './screens/coach';
import { Log } from './screens/log';
import { Beans } from './screens/beans';
import { Care } from './screens/care';
import { Inventory, Unlock } from './screens/pantry';
import { MyDrinkEditor } from './screens/mydrink';

export function App() {
  const [model, setModel] = useSetting('machine.model', '');
  const [region, setRegion] = useSetting('machine.region', navigator.language.endsWith('US') ? 'us' : 'eu');
  const [theme, setTheme] = useSetting('theme', matchMedia('(prefers-color-scheme: light)').matches ? 'light' : 'dark');
  const [lang, setL] = useState<Lang>(currentLang());
  // A route in the hash (`#{"name":"brew",...}`) opens that screen directly: screenshots, and later shared links.
  const [route, setRoute] = useState<Route>(() => {
    try { if (location.hash.length > 1) return JSON.parse(decodeURIComponent(location.hash.slice(1))) as Route; } catch { /* ignore */ }
    return model ? { name: 'home' } : { name: 'setup' };
  });
  const go: Go = (r, replace) => {
    setRoute(r);
    if (replace) history.replaceState(r, ''); else history.pushState(r, '');
    window.scrollTo(0, 0);
  };
  useEffect(() => {
    history.replaceState(route, '', location.pathname);
    const onPop = (e: PopStateEvent) => setRoute(e.state ?? { name: 'home' });
    addEventListener('popstate', onPop);
    return () => removeEventListener('popstate', onPop);
  }, []);
  useEffect(() => { document.documentElement.className = theme; }, [theme]);
  const switchLang = (l: Lang) => { setLang(l); setL(l); };
  // Ninja's photos for this machine, fetched as soon as it is picked so the guide never waits (the phone's onboarding).
  useEffect(() => { if (model) prefetchPhotos(model); }, [model]);
  const p = profileOf(model || 'es601', region);
  const code = M.models.find((m) => m.id === model)?.code ?? 'ES601';
  const top = (
    <div class="top-actions">
      <button class="round-ic glass" onClick={() => setTheme(theme === 'dark' ? 'light' : 'dark')} aria-label="theme">
        <Icon name={theme === 'dark' ? 'Drop' : 'Cup'} size={18} />
      </button>
      <button class="chip" onClick={() => go({ name: 'setup' })}>{code}</button>
    </div>
  );
  const tab = route.name === 'log' || route.name === 'coach' || (route.name === 'puck' && route.shot != null) ? 'log' : route.name === 'beans' ? 'beans' : route.name === 'care' ? 'care' : 'drinks';
  const showTabs = route.name === 'home' || route.name === 'log' || (route.name === 'beans' && !route.edit) || (route.name === 'care' && !route.topic);
  const d = 'id' in route && typeof route.id === 'string' ? drinkById(route.id) : undefined;

  return (
    <div class={`app ${showTabs ? 'with-tabs' : ''}`} key={lang}>
      {route.name !== 'setup' ? <TabBar tab={tab} onTab={(k) => go(k === 'log' || k === 'beans' || k === 'care' ? { name: k } : { name: 'home' }, true)} labels={{ drinks: t('nav_drinks'), beans: t('nav_beans'), log: t('nav_log'), care: t('nav_care') }} /> : null}
      {route.name === 'setup' && (
        <Setup model={model} region={region} lang={lang} onLang={switchLang} onRegion={setRegion}
          onPick={(m) => { const first = !model; setModel(m); if (first) go({ name: 'home' }, true); }}
          onDone={model ? () => go({ name: 'home' }, true) : undefined} />
      )}
      {route.name === 'home' && <Home p={p} cat={route.cat} go={go} top={top} />}
      {route.name === 'brew' && d && <Brew key={d.id} d={d} p={p} from={route.from} step={route.step} go={go} />}
      {route.name === 'recipe' && d && <Recipe key={d.id} d={d} p={p} start={route.step ?? 0} go={go} />}
      {route.name === 'timer' && d && <Timer d={d} from={route.from} go={go} mainsHz={p.mainsHz} />}
      {route.name === 'puck' && <PuckCheck key={`${route.shot}-${route.id}`} shot={route.shot} id={route.id} go={go} />}
      {route.name === 'coach' && <Coach key={route.shot} id={route.shot} startDetails={route.details} go={go} />}
      {route.name === 'log' && <Log go={go} />}
      {route.name === 'care' && <Care key={route.topic} topic={route.topic} go={go} />}
      {route.name === 'inventory' && <Inventory go={go} />}
      {route.name === 'unlock' && <Unlock p={p} go={go} />}
      {route.name === 'mine' && <MyDrinkEditor key={`${route.id}-${route.page}`} p={p} id={route.id} page={route.page} go={go} />}
      {route.name === 'beans' && <Beans key={`${route.edit}-${route.id}`} p={p} edit={route.edit} id={route.id} go={go} />}
    </div>
  );
}

const standalone = () => matchMedia('(display-mode: standalone)').matches || (navigator as any).standalone === true;
const ios = () => /iPhone|iPad|iPod/.test(navigator.userAgent) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);

/** First run: the machine. Later (the machine chip on Home): language, machine, region, backup, install. */
function Setup(props: { model: string; region: string; lang: Lang; onLang: (l: Lang) => void; onRegion: (r: string) => void; onPick: (m: string) => void; onDone?: () => void }) {
  const [msg, setMsg] = useState('');
  const save = () => {
    const a = document.createElement('a');
    a.href = URL.createObjectURL(new Blob([backupJson()], { type: 'application/json' }));
    a.download = `luxe-backup-${new Date().toISOString().slice(0, 10)}.json`;
    a.click();
  };
  const restore = (f?: File) => { if (f) f.text().then((txt) => { const n = restoreJson(txt); setMsg(n == null ? t('web_import_bad') : t('web_imported', n)); }); };
  const prompt = (window as any).luxeInstall;
  return (
    <main class="page setup">
      <div class="lab">{props.onDone ? t('web_settings') : t('onb_eyebrow')}</div>
      <h1 class="h title">{t('onb_machine_title')}</h1>
      <div class="segmented">
        {(['en', 'it'] as Lang[]).map((l) => (
          <button class={props.lang === l ? 'on' : ''} onClick={() => props.onLang(l)}>{t(`onb_lang_${l}`)}</button>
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
      <Lab>{t('onb_region_label')}</Lab>
      <div class="segmented">
        {['eu', 'us'].map((r) => (
          <button class={props.region === r ? 'on' : ''} onClick={() => props.onRegion(r)}>{t(`region_${r}_short`)}</button>
        ))}
      </div>
      {props.onDone ? (
        <>
          {!standalone() ? (
            <section class="glass card">
              <Lab>{t('web_install')}</Lab>
              <p class="soft">{ios() ? t('web_install_ios') : t('web_install_android')}</p>
              {prompt ? <Ghost icon="Arrow" label={t('web_install_go')} onClick={() => prompt.prompt()} /> : null}
            </section>
          ) : null}
          <AudioCard />
          <AiCard />
          <section class="glass card">
            <Lab>{t('web_backup')}</Lab>
            <p class="soft">{t('web_backup_body')}</p>
            <div class="row">
              <Ghost icon="Arrow" label={t('web_export')} onClick={save} />
              <label class="ghost-btn glass file"><Icon name="Refresh" size={18} /><span>{t('web_import')}</span>
                <input type="file" accept="application/json,.json" hidden onChange={(e) => restore((e.target as HTMLInputElement).files?.[0])} />
              </label>
            </div>
            {msg ? <p class="caption">{msg}</p> : null}
          </section>
          <div class="backnext"><Cta wide label={t('web_done')} onClick={props.onDone} /></div>
        </>
      ) : null}
    </main>
  );
}

/** Gemini AI (Settings on the phone): the owner's own free key, kept in this browser and sent only to Google. */
function AiCard() {
  const [key, setKey] = useSetting(GEMINI_KEY, '');
  const [shot, setShot] = useSetting(AI_SHOT, 'on');
  const [text, setText] = useState('');
  const [test, setTest] = useState<string | null>(null);
  const has = key.trim() !== '';
  return (
    <section class="glass card">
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

/** Audio sensing (Settings on the phone): only the pump ear exists on the web so far. */
function AudioCard() {
  return (
    <section class="glass card">
      <Lab>{t('set_audio_sec')}</Lab>
      <OnOff k="audio.pump" label="set_audio_pump" />
      <OnOff k="audio.grind" label="set_audio_grind" />
      <OnOff k="audio.beep" label="set_audio_beep" />
      <p class="caption">{t('web_mic_note')}</p>
    </section>
  );
}

function OnOff({ k, label }: { k: string; label: string }) {
  const [v, setV] = useSetting(k, 'on');
  return (
    <div class="setting-row">
      <span>{t(label)}</span>
      <div class="segmented fill">
        {['off', 'on'].map((x) => <button class={(v === 'off' ? 'off' : 'on') === x ? 'on' : ''} onClick={() => setV(x)}>{t(`set_${x}`)}</button>)}
      </div>
    </div>
  );
}
