// Puck check (PuckScreen on the phone): the camera card where the dock shows its QR, one photo at a time in the middle
// with the other stage as a floating pill, the verdict on the right. On the web the phone in your hand takes the photo.
import { useEffect, useRef, useState } from 'preact/hooks';
import { t } from '../i18n';
import { shots, useStore, set, get, activeBean, num0, mineKey, recKey, tempKey, DEFAULT_GRIND } from '../store';
import { drinkById } from '../machine';
import { Chip, Cta, Ghost, Icon, Lab, useDock, BackButton } from '../ui';
import { hm, type Go } from '../nav';
import { addPuck, analyse, GEMINI_KEY, geminiKey, photoBlob, pucks, setupContext, shotContext, type Puck, type Stage } from '../puck';

/** An object URL for a stored photo, revoked when it changes. */
export function usePhoto(key: string | null | undefined) {
  const [url, setUrl] = useState<string | null>(null);
  useEffect(() => {
    let u: string | null = null, live = true;
    setUrl(null);
    if (key) void photoBlob(key).then((b) => { if (b && live) { u = URL.createObjectURL(b); setUrl(u); } });
    return () => { live = false; if (u) URL.revokeObjectURL(u); };
  }, [key]);
  return url;
}

/** The framing guide: a basket seen from above inside the viewfinder's corners (as on the companion page). */
function Framing() {
  return (
    <svg class="pk-frame" viewBox="0 0 200 200" aria-hidden="true">
      <path class="corner" d="M20 52V20h32M148 20h32v32M180 148v32h-32M52 180H20v-32" />
      <circle cx="100" cy="100" r="62" class="rim" />
      <circle cx="100" cy="100" r="52" class="puck" />
      <circle cx="100" cy="100" r="52" class="puck-sheen" />
      <circle cx="100" cy="100" r="3" class="dot" />
    </svg>
  );
}

function Check({ line }: { line: string }) {
  const ok = line.startsWith('+');
  return (
    <div class={`pk-check ${ok ? 'ok' : 'warn'}`}>
      {ok ? <span class="pk-check-ic"><Icon name="Check" size={16} /></span> : <span class="bang">!</span>}
      <span>{line.slice(1)}</span>
    </div>
  );
}

/** Gemini API key entry (the owner's own free key): kept in this browser, sent only to Google. */
function KeyField() {
  const [open, setOpen] = useState(geminiKey() == null);
  const [text, setText] = useState('');
  const has = geminiKey() != null;
  if (!open) return <button class={`pk-key link ${has ? '' : 'acc'}`} onClick={() => setOpen(true)}>{t(has ? 'pk_key_set' : 'pk_key_none')}</button>;
  return (
    <div class="pk-key-edit">
      <input class="well" type="password" autoComplete="off" placeholder={t('pk_key_hint')} value={text} onInput={(e) => setText((e.target as HTMLInputElement).value)} />
      <button class="link acc" onClick={() => { set(GEMINI_KEY, text.trim()); setText(''); setOpen(false); }}>{t('pk_key_save')}</button>
    </div>
  );
}

export function PuckCheck({ shot: shotId, id, go }: { shot?: number; id?: string; go: Go }) {
  useStore();
  const dock = useDock();
  const afterShot = shotId != null;
  const opened = useRef(Date.now() - 30 * 60_000).current;
  const [stage, setStage] = useState<Stage>(afterShot ? 'after' : 'before');
  const [busy, setBusy] = useState<Set<number>>(new Set());
  const input = useRef<HTMLInputElement>(null);
  const all = pucks();
  // This shot's photos, else the ones taken while setting up (the last 30 minutes, not tied to a shot yet).
  const recent = all.filter((p) => (afterShot ? p.shotId === shotId || (p.stage === 'before' && p.shotId == null && p.atMillis >= opened) : p.shotId == null && p.atMillis >= opened))
    .sort((a, b) => b.atMillis - a.atMillis);
  const before = recent.find((p) => p.stage === 'before') ?? null;
  const after = recent.find((p) => p.stage === 'after') ?? null;
  const cur = stage === 'before' ? before : after;
  const other = stage === 'before' ? after : before;
  const url = usePhoto(cur?.photo);

  const context = (p: Puck) => {
    const s = shots().find((x) => x.id === p.shotId);
    if (s) return shotContext(p.stage, s, shots());
    const d = drinkById(id);
    const bean = activeBean();
    return setupContext(id ?? null, d ? num0(mineKey(d.id)) ?? num0(recKey(d.id)) ?? DEFAULT_GRIND : null, d ? num0(recKey(d.id)) : null,
      d ? Number(get(`strength.${d.id}`) ?? d.defaultStrength) : 2, get(tempKey()), bean?.id ?? null);
  };
  const run = async (p: Puck) => {
    setBusy((b) => new Set(b).add(p.id));
    try { await analyse(p, context(p)); } finally { setBusy((b) => { const n = new Set(b); n.delete(p.id); return n; }); }
  };
  const picked = async () => {
    const f = input.current?.files?.[0];
    if (input.current) input.current.value = '';
    if (!f) return;
    const p = await addPuck(f, stage, stage === 'after' ? shotId ?? null : null);
    void run(p);
  };
  const take = () => input.current?.click();

  const pill = stage === 'before' && before && !after ? t('pk_add_after') : other ? t(stage === 'before' ? 'pk_see_after' : 'pk_see_before') : null;
  const analysing = cur != null && (busy.has(cur.id) || cur.verdict == null);
  const hasKey = geminiKey() != null;
  const next = afterShot
    ? <Cta wide label={t('rate_taste')} onClick={() => go({ name: 'coach', shot: shotId! }, true)} />
    : <Cta wide label={t('pk_continue')} onClick={() => history.back()} />;

  const camera = (
    <section class="glass card pk-camera">
      <Lab>{t('web_pk_this_phone')}</Lab>
      <Framing />
      <p class="caption center">{t('web_pk_tips')}</p>
      <Ghost wide icon="Camera" label={cur ? t('cmp_retake') : t('cmp_take')} onClick={take} />
    </section>
  );
  const photo = (
    <div class="pk-stage">
      <span class="pk-back"><BackButton /></span>
      {!cur ? (
        <button class="pk-empty" onClick={take}>
          <span class="pk-empty-ic"><Icon name="Camera" size={28} /></span>
          <span class="h head">{t(stage === 'before' ? 'pk_before_brew' : 'pk_after_brew')}</span>
          <span class="soft">{t(stage === 'before' ? 'web_pk_hint_before' : 'web_pk_hint_after')}</span>
        </button>
      ) : (
        <section class="glass card pk-photo">
          <div class="row"><Lab>{t(stage === 'before' ? 'pk_before_brew' : 'pk_after_brew')}</Lab><span class="caption">{t('pk_received', hm(cur.atMillis))}</span></div>
          <div class="pk-round steel">{url ? <img src={url} alt="" /> : <span class="caption">{t('pk_analysing')}</span>}</div>
        </section>
      )}
      {pill ? <div class="pk-pill"><Chip on icon={other ? 'Camera' : 'Plus'} label={pill} onClick={() => setStage(stage === 'before' ? 'after' : 'before')} /></div> : null}
    </div>
  );
  const verdict = (
    <section class="glass card pk-verdict">
      <Lab>{t('pk_verdict')}</Lab>
      <div class="pk-verdict-body">
        {!cur && !hasKey ? <><p class="h head">{t('web_pk_needs_key')}</p><p class="soft">{t('web_pk_needs_key_body')}</p></>
          : !cur ? <p class="h head">{t('pk_none')}</p>
          : analysing ? <p class="h head pk-busy">{t('pk_analysing')}</p>
            : <>
              <p class="h head">{cur.verdict}</p>
              {(cur.checks ?? '').split('\n').filter((l) => l.trim()).slice(0, 5).map((l) => <Check line={l} />)}
            </>}
      </div>
      {cur || hasKey ? <p class="caption">{t(hasKey ? 'pk_rules' : 'pk_rules_nokey')}</p> : null}
      <KeyField />
    </section>
  );
  const file = <input ref={input} type="file" accept="image/*" capture="environment" hidden onChange={picked} />;

  return (
    <main class={`page puck ${dock ? 'dock' : ''}`}>
      {file}
      {dock ? (
        <div class="pk-body">
          <div class="pk-left">{camera}</div>
          {photo}
          <div class="pk-right">{verdict}{next}</div>
        </div>
      ) : (
        <div class="pk-body">
          {photo}
          {cur ? <Ghost wide icon="Camera" label={t('cmp_retake')} onClick={take} /> : <Cta wide icon="Camera" label={t('cmp_take')} onClick={take} />}
          {verdict}
          {cur || afterShot ? next : null}
        </div>
      )}
    </main>
  );
}
