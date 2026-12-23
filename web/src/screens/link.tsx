// Linking this phone to the dock: the page its QR opens (or the code typed in Settings), and the card in Settings.
import { useState } from 'preact/hooks';
import { t, tp } from '../i18n';
import { ios, standalone } from '../install';
import { myDrinks } from '../mine';
import { LinkFailed, PHONE_NAME, SIGNATURE, inTouch, isLinked, link, relayUrl, setSignature, unlink, type LinkError } from '../linked';
import { cleanCode } from '../linkcrypto';
import { get, set, useSetting, useStore } from '../store';
import type { Go } from '../nav';
import { BackNext, Cta, Ghost, Icon, Lab, LinkAction } from '../ui';

const ERRORS: Record<LinkError, string> = { code: 'link_err_code', net: 'link_err_net', full: 'link_err_full', quiet: 'link_err_quiet' };

export function Pair({ code, go, done: startDone, ready }: { code: string; go: Go; done?: boolean; ready: boolean }) {
  const [name, setName] = useState(get(PHONE_NAME) ?? '');
  const [done, setDone] = useState(!!startDone);
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState<LinkError | null>(null);
  const n = myDrinks().length;
  // A phone that never opened Luxe still has to say which machine it is for.
  const home = () => go(ready ? { name: 'home' } : { name: 'setup' }, true);
  const start = async () => {
    if (busy) return;
    setBusy(true); setErr(null);
    set(PHONE_NAME, name.trim());
    try { await link(code, name.trim() || t('link_a_phone')); setDone(true); } catch (e) { setErr(e instanceof LinkFailed ? e.why : 'net'); }
    setBusy(false);
  };
  if (done) {
    return (
      <main class="page pair">
        <span class="pair-disc on"><Icon name="Check" size={34} /></span>
        <h1 class="h title">{t('link_done')}</h1>
        <p class="soft">{t('link_done_body')}</p>
        <span class="grow" />
        <div class="backnext"><Cta wide label={t('link_done_go')} onClick={home} /></div>
      </main>
    );
  }
  return (
    <main class="page pair">
      <span class="pair-disc glass"><Icon name="Phone" size={34} /></span>
      <h1 class="h title">{t('link_ask')}</h1>
      <ul class="pair-list">
        <li><Icon name="Swap" size={20} /><span>{t('link_ask_same')}</span></li>
        <li><Icon name="Plus" size={20} /><span>{n ? tp('link_ask_mine', n, n) : t('link_ask_none')}</span></li>
        <li><Icon name="Lock" size={20} /><span>{t('link_private')}</span></li>
      </ul>
      <label class="pair-name"><Lab>{t('link_name')}</Lab>
        <input class="glass" value={name} maxLength={24} placeholder={t('link_name_hint')} onInput={(e) => setName((e.target as HTMLInputElement).value)} />
      </label>
      {err ? <p class="pair-err" role="alert">{t(ERRORS[err])}</p> : ios() && !standalone() ? <p class="caption">{t('link_ios')}</p> : null}
      <span class="grow" />
      <BackNext next={t(busy ? 'link_busy' : 'link_go')} backLabel={t('my_import_home')} onBack={home} onNext={() => void start()} />
    </main>
  );
}

/** Settings: type the dock's code, or the state once linked. */
export function LinkCard({ go }: { go: Go }) {
  useStore();
  const [code, setCode] = useState('');
  const [ask, setAsk] = useState(false);
  const clean = cleanCode(code);
  if (!relayUrl()) return null;
  return (
    <section class="glass card link-card">
      <Lab>{t('link_sec')}</Lab>
      {isLinked() ? (
        <div class="link-state">
          <span class="pair-disc small on"><Icon name="Check" size={20} /></span>
          <span class="grow"><b class="h">{t('link_on')}</b><span class="caption">{t(inTouch() ? 'link_synced_now' : 'link_waiting')}</span></span>
          <LinkAction label={t(ask ? 'link_remove_sure' : 'link_remove')} onClick={() => { if (ask) void unlink(); setAsk(!ask); }} />
        </div>
      ) : (
        <>
          <p class="soft">{t('link_type')}</p>
          <div class="link-type">
            <input class="glass" value={clean.length > 4 ? `${clean.slice(0, 4)} ${clean.slice(4)}` : clean} placeholder="K7M2 4QPX" autoCapitalize="characters" autoComplete="off"
              onInput={(e) => setCode((e.target as HTMLInputElement).value)} aria-label={t('link_code')} />
            <Ghost label={t('link_go')} disabled={clean.length < 8} onClick={() => go({ name: 'pair', code: clean })} />
          </div>
        </>
      )}
    </section>
  );
}

/** Who a shared recipe is signed by: asked once, then one line with "Change". */
export function Signature() {
  const [name] = useSetting(SIGNATURE, '');
  const [edit, setEdit] = useState(!name);
  const [draft, setDraft] = useState(name);
  if (name && !edit) return <p class="sign"><b>{t('sign_by', name)}</b><LinkAction label={t('sign_change')} onClick={() => setEdit(true)} /></p>;
  return (
    <p class="sign">
      <input class="glass" value={draft} maxLength={24} placeholder={t('sign_hint')} onInput={(e) => setDraft((e.target as HTMLInputElement).value)} />
      <LinkAction label={t('sign_save')} onClick={() => { setSignature(draft); setEdit(!draft.trim()); }} />
    </p>
  );
}
