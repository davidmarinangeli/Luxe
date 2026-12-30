// Puck check (PuckScreen on the phone): the camera card where the dock shows its QR, one photo at a time in the middle
// with the other stage as a floating pill, the verdict on the right. On the web the phone in your hand takes the photo.
import { useEffect, useRef, useState } from 'preact/hooks';
import { t } from '../i18n';
import { shots, useStore, get, activeBean, num0, mineKey, recKey, tempKey, DEFAULT_GRIND } from '../store';
import { drinkById } from '../machine';
import { Cta, Ghost, Icon, Lab, useDock, BackButton } from '../ui';
import { hm, type Go } from '../nav';
import { addPuck, analyse, geminiKey, photoBlob, pucks, setupContext, shotContext, type Puck, type Stage } from '../puck';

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

/** No Gemini key: what the check does, what it needs, and the way to the one place that takes the key (Settings, AI). */
function NeedsKey({ go }: { go: Go }) {
  return (
    <section class="glass card pk-needs">
      <span class="pk-empty-ic"><Icon name="Camera" size={28} /></span>
      <p class="h head">{t('pk_off_title')}</p>
      <p class="soft">{t('pk_off_body')}</p>
      <Cta label={t('pk_key_add')} onClick={() => go({ name: 'setup', at: 'ai' })} />
    </section>
  );
}

/** The right panel before there is a verdict: one icon, one line, maybe a hint, a pulse while it waits. */
function Status({ title, hint }: { title: string; hint?: string }) {
  return (
    <div class="pk-status">
      <span class="pk-empty-ic"><Icon name="Camera" size={28} /></span>
      <p class="h head">{title}</p>
      {hint ? <p class="soft">{hint}</p> : null}
      <span class="pk-dots" aria-hidden="true"><i /><i /><i /></span>
    </div>
  );
}

/**
 * Puck check, one stage at a time (PuckScreen on the phone): before brewing from the guide, after brewing from the timer;
 * the other stage is never shown. Left: the back button, the title and the framing guide, or the photo once it is in.
 * Right: what is happening (waiting → preparing → analysing → verdict) and the one action, taking the photo.
 */
export function PuckCheck({ p: profile, shot: shotId, id, go }: { p: import('../machine').Profile; shot?: number; id?: string; go: Go }) {
  useStore();
  const dock = useDock();
  const afterShot = shotId != null;
  const stage: Stage = afterShot ? 'after' : 'before';
  const opened = useRef(Date.now() - 30 * 60_000).current;
  const [busy, setBusy] = useState<Set<number>>(new Set());
  const [preparing, setPreparing] = useState(false);
  const [retake, setRetake] = useState(false);
  const input = useRef<HTMLInputElement>(null);
  // This shot's after photo, or the before photo taken while setting up (the last 30 minutes, not tied to a shot yet).
  const cur = pucks()
    .filter((p) => p.stage === stage && (afterShot ? p.shotId === shotId : p.shotId == null && p.atMillis >= opened))
    .sort((a, b) => b.atMillis - a.atMillis)[0] ?? null;
  const url = usePhoto(cur?.photo);
  useEffect(() => setRetake(false), [cur?.id]);

  const context = (p: Puck) => {
    const s = shots().find((x) => x.id === p.shotId);
    if (s) return shotContext(p.stage, s, shots());
    const d = drinkById(id);
    const bean = activeBean();
    return setupContext(id ?? null, d ? num0(mineKey(d.id, undefined, profile.grindMax)) ?? num0(recKey(d.id, undefined, profile.grindMax)) ?? profile.grindDefault : null, d ? num0(recKey(d.id, undefined, profile.grindMax)) : null,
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
    setPreparing(true);
    try {
      const p = await addPuck(f, stage, afterShot ? shotId ?? null : null);
      void run(p);
    } finally { setPreparing(false); }
  };
  const take = () => input.current?.click();

  const capture = !cur || retake || preparing;
  const analysing = cur != null && (busy.has(cur.id) || cur.verdict == null);
  const hasKey = geminiKey() != null;
  const title = t(afterShot ? 'pk_after_brew' : 'pk_before_brew');

  // Without Gemini the check has nothing to say (photo quality alone is no verdict): the page says what it would do and
  // what it needs, instead of a switched-off camera. A verdict that exists still shows.
  const off = !hasKey && capture;
  const header = <div class="pk-head"><div class="title-row"><BackButton /><h1 class="h title">{title}</h1></div></div>;
  const left = capture ? (
    <section class="glass card pk-camera">
      <Lab>{t('web_pk_this_phone')}</Lab>
      <Framing />
      <p class="caption center">{t('web_pk_tips')}</p>
    </section>
  ) : (
    <section class="glass card pk-photo">
      <span class="caption">{t('pk_received', hm(cur!.atMillis))}</span>
      <div class="pk-round steel">{url ? <img src={url} alt="" /> : null}</div>
    </section>
  );
  // The one action sits inside the status card: take the photo; after a verdict Retake is secondary and taste leads.
  const actions = capture
    ? <div class="pk-actions"><Cta wide icon="Camera" label={t('cmp_take')} disabled={preparing} onClick={take} /></div>
    : (
      <div class="pk-actions">
        <Ghost icon="Camera" label={t('pk_retake')} disabled={!hasKey} onClick={() => { setRetake(true); take(); }} />
        {afterShot && !analysing ? <Cta label={t('rate_taste')} onClick={() => go({ name: 'coach', shot: shotId! }, true)} /> : null}
      </div>
    );
  const status = (
    <section class="glass card pk-verdict">
      <div class="pk-verdict-body">
        {preparing ? <Status title={t('pk_preparing')} />
          : capture ? <Status title={t(afterShot ? 'pk_waiting_after' : 'pk_waiting_before')} hint={t(afterShot ? 'web_pk_hint_after' : 'web_pk_hint_before')} />
          : analysing ? <Status title={t('pk_analysing')} />
          : <>
            <Lab>{t('pk_verdict')}</Lab>
            <p class="h head">{cur!.verdict}</p>
            {(cur!.checks ?? '').split('\n').filter((l) => l.trim()).slice(0, 5).map((l) => <Check line={l} />)}
            {hasKey ? <p class="caption">{t('pk_rules')}</p> : null}
          </>}
      </div>
      {actions}
    </section>
  );
  const file = <input ref={input} type="file" accept="image/*" capture="environment" hidden onChange={picked} />;

  return (
    <main class={`page puck ${dock ? 'dock' : ''}`}>
      {file}
      <div class="pk-body">
        {header}
        {off ? <NeedsKey go={go} /> : <div class="pk-cards">{left}{status}</div>}
      </div>
    </main>
  );
}
