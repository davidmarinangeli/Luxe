// Linking this phone to the dock: the page its QR opens (or the code typed in Settings), and the card in Settings.
import { useState } from 'preact/hooks';
import { t } from '../i18n';
import { myDrinks } from '../mine';
import { LINK_ON, PHONE_NAME, SIGNATURE, setSignature } from '../linked';
import { get, set, useSetting } from '../store';
import type { Go } from '../nav';
import { BackNext, Cta, Ghost, Icon, Lab, LinkAction } from '../ui';

export function Pair({ go, done: startDone }: { go: Go; done?: boolean }) {
  const [name, setName] = useState(get(PHONE_NAME) ?? '');
  const [done, setDone] = useState(!!startDone);
  const n = myDrinks().length;
  const home = () => go({ name: 'home' }, true);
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
        <li><Icon name="Plus" size={20} /><span>{n ? t('link_ask_mine', n) : t('link_ask_none')}</span></li>
        <li><Icon name="Lock" size={20} /><span>{t('link_private')}</span></li>
      </ul>
      <label class="pair-name"><Lab>{t('link_name')}</Lab>
        <input class="glass" value={name} maxLength={24} placeholder={t('link_name_hint')} onInput={(e) => setName((e.target as HTMLInputElement).value)} />
      </label>
      <span class="grow" />
      <BackNext next={t('link_go')} backLabel={t('my_import_home')} onBack={home} onNext={() => { set(PHONE_NAME, name.trim()); set(LINK_ON, 'dock'); setDone(true); }} />
    </main>
  );
}

/** Settings: type the dock's code, or the state once linked. */
export function LinkCard({ go }: { go: Go }) {
  const [on, setOn] = useSetting(LINK_ON, '');
  const [code, setCode] = useState('');
  const [ask, setAsk] = useState(false);
  const clean = code.replace(/[^A-Za-z0-9]/g, '').toUpperCase().slice(0, 8);
  return (
    <section class="glass card link-card">
      <Lab>{t('link_sec')}</Lab>
      {on ? (
        <div class="link-state">
          <span class="pair-disc small on"><Icon name="Check" size={20} /></span>
          <span class="grow"><b class="h">{t('link_on')}</b><span class="caption">{t('link_synced_now')}</span></span>
          <LinkAction label={t(ask ? 'link_remove_sure' : 'link_remove')} onClick={() => (ask ? (setOn(''), setAsk(false)) : setAsk(true))} />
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
