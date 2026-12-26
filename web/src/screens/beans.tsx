import { BeansSeg } from './beansseg';
// Coffee beans (BeansScreen on the phone): the coffee in the hopper with its freshness and _h06, its grind per drink
// and basket, the other coffees; an editor for a new coffee, a new bag, an edit, or a switch back to an older coffee.
import { useEffect, useRef, useState } from 'preact/hooks';
import { t, tp, localeTag } from '../i18n';
import { M, drinkById, codes, type Drink, type Profile } from '../machine';
import {
  BEAN_OK_DAYS, ROAST_UNKNOWN, SETTLING_SHOTS, activeBean, addBean, beanDay, beans, deleteBean, editBean, get, mineKey, newBag,
  recKey, scopeOf, set, settlingDone, switchTo, tempKey, today, useStore, type Bean,
} from '../store';
import { Cta, FreshRing, Ghost, Icon, Lab, NumberDisc, RoundButton, Segmented } from '../ui';
import type { Go } from '../nav';
import {
  NOTES_MAX, ORIGIN_MAX, ROASTER_MAX, ROAST_LEVELS, beanMeta, photoSrc, readBag, roastTemp, saveMeta, scanStatusKey,
  type BagPhoto, type BeanMeta, type RoastLevel,
} from '../bagscan';
import { geminiKey } from '../puck';

const TEMPS = ['LO', 'M', 'HI'];
export type BeanEditKind = 'new' | 'bag' | 'edit' | 'switch';

/** "12 Nov": the roast date as the phone writes it. */
export const roastLabel = (epochDay: number) =>
  new Date(epochDay * 86_400_000).toLocaleDateString(localeTag(), { day: 'numeric', month: 'short', timeZone: 'UTC' });

export function Beans({ p, edit, id, scanned, go }: { p: Profile; edit?: BeanEditKind; id?: number; scanned?: boolean; go: Go }) {
  useStore();
  const list = beans();
  const active = activeBean();
  // First visit with no coffee at all: straight to adding the one in the hopper.
  const kind = edit ?? (list.length === 0 ? 'new' : undefined);
  if (kind) {
    const bean = list.find((b) => b.id === id) ?? active ?? null;
    return <Editor key={`${kind}${id ?? ''}`} p={p} scanned={scanned} kind={kind} bean={kind === 'new' ? null : bean} canCancel={list.length > 0} go={go} />;
  }
  const open = (k: BeanEditKind, b?: Bean) => go({ name: 'beans', edit: k, id: b?.id });
  return (
    <><BeansSeg on="beans" go={go} /><main class="page beans">
      <div class="beans-top">
        <CurrentBean p={p} bean={active} onEdit={() => open(active ? 'edit' : 'new', active ?? undefined)} />
        <GrindGrid p={p} bean={active} go={go} />
      </div>
      <section class="glass card bean-list">
        <Lab>{t('beans_list')}</Lab>
        <div class="bean-items">
          {list.map((b) => <BeanItem b={b} onClick={() => open(b.active ? 'edit' : 'switch', b)} />)}
          <button class="bean-item add" onClick={() => open('new')}>
            <span class="add-ic"><Icon name="Plus" size={16} /></span><span>{t('beans_add_other')}</span>
          </button>
        </div>
      </section>
    </main></>
  );
}

/** The bag's tint by roast level (BeanBag.kt roastTint): what the badge shows without a photo. */
const ROAST_TINT: Record<RoastLevel, string> = { light: '#C89A68', medium: '#8C5A36', dark: '#4A2E22' };

/** The bag: its photo, else a drawn bag in the roast's colour (outlined when the roast is unknown). */
export function BagThumb({ meta, photo, w, h }: { meta: BeanMeta; photo?: string | null; w: number; h: number }) {
  const src = photo ?? photoSrc(meta);
  if (src) return <img class="bag-thumb" src={src} alt={t('bean_photo')} style={{ width: `${w}px`, height: `${h}px`, borderRadius: `${Math.round(w * .22)}px` }} />;
  const tint = meta.roastLevel ? ROAST_TINT[meta.roastLevel] : null;
  return (
    <svg class={`bag-badge ${tint ? '' : 'unknown'}`} width={w} height={h} viewBox="0 0 100 120" aria-hidden="true">
      <rect x="6" y="14" width="88" height="103" rx="14" fill={tint ?? 'var(--chip)'} stroke={tint ? 'none' : 'var(--edge)'} stroke-width="2" />
      <rect x="2" y="2" width="96" height="19" rx="8" fill={tint ? 'rgba(255,255,255,.16)' : 'var(--line)'} />
      <circle cx="50" cy="46" r="9" fill="none" stroke={tint ? 'rgba(255,255,255,.5)' : 'var(--mute)'} stroke-width="3" />
      <rect x="20" y="70" width="60" height="24" rx="4" fill={tint ? 'rgba(255,255,255,.78)' : 'var(--line)'} />
    </svg>
  );
}

/** "Roaster · origin" with the roast level as a small pill in its colour. */
function MetaLine({ meta }: { meta: BeanMeta }) {
  const text = [meta.roaster, meta.origin].filter(Boolean).join(' · ');
  if (!text && !meta.roastLevel) return null;
  return (
    <span class="meta-line">
      {meta.roastLevel ? <span class="roast-pill"><i style={{ background: ROAST_TINT[meta.roastLevel] }} />{t(`roast_${meta.roastLevel}`)}</span> : null}
      {text ? <span class="caption">{text}</span> : null}
    </span>
  );
}

/** Hero card of the coffee in the hopper: name, freshness ring, its _h06. */
function CurrentBean({ p, bean, onEdit }: { p: Profile; bean: Bean | null; onEdit: () => void }) {
  if (!bean) {
    return (
      <section class="glass card current-bean">
        <Lab>{t('beans_current')}</Lab>
        <h2 class="h head-lg">{t('bean_none')}</h2>
        <p class="soft">{t('beans_empty_body')}</p>
        <div class="grow" />
        <Cta wide label={t('beans_add_short')} onClick={onEdit} />
      </section>
    );
  }
  const day = beanDay(bean);
  const stale = day != null && day > BEAN_OK_DAYS;
  const sc = scopeOf(bean.id);
  const temp = get(tempKey(sc)) ?? 'M';
  const meta = beanMeta(bean.id);
  return (
    <section class="glass card current-bean">
      <div class="card-head bean-head"><Lab>{t('beans_current')}</Lab><button class="round-ic glass" aria-label={t('beans_edit')} onClick={onEdit}><Icon name="Edit" size={18} /></button></div>
      <div class="bean-hero">
        <BagThumb meta={meta} w={44} h={54} />
        <div class="bean-hero-text"><h2 class="h head-lg">{bean.name}</h2><MetaLine meta={meta} /></div>
      </div>
      {meta.notes ? <p class="soft one-line">{meta.notes}</p> : null}
      <div class="fresh-row">
        <div class="fresh-big">
          <FreshRing fraction={day == null ? 0 : day / BEAN_OK_DAYS} size={88} stale={stale} />
          <span class="fresh-n"><b class="h">{day ?? '—'}</b><span>{t('beans_ring_of', BEAN_OK_DAYS)}</span></span>
        </div>
        <div class="fresh-text">
          <Lab>{t('beans_roasted')}</Lab>
          <span class={`h roast ${day == null ? 'dim' : ''}`}>{day == null ? '—' : roastLabel(bean.roastEpochDay)}</span>
          <span class={`caption ${stale ? 'amber-text' : ''}`}>{day == null ? t('roast_unknown_short') : stale ? t('beans_stale_short', BEAN_OK_DAYS) : t('beans_fresh_short', BEAN_OK_DAYS, M.beanFreshDays)}</span>
        </div>
      </div>
      <div class="grow" />
      <div class="bean-temp"><Lab>{codes(p, t('beans_temp'))}</Lab>
        <Segmented fill items={TEMPS} at={Math.max(0, TEMPS.indexOf(temp))} onPick={(i) => set(tempKey(sc), TEMPS[i])} /></div>
      <p class="caption">{t(p.hasTempButton ? 'brew_temp_how_button' : 'beans_temp_hint')}</p>
    </section>
  );
}

/**
 * Grind per drink for this coffee, as a drink × basket grid: the big number is "my grind" (the machine's recommended
 * while none is set), the small one the machine's. Every cell has the same size; a tap opens that drink's guide.
 */
function GrindGrid({ p, bean, go }: { p: Profile; bean: Bean | null; go: Go }) {
  const sc = scopeOf(bean?.id);
  const fams: [string, string][] = [['beans_fam_espresso', 'espresso']];
  if (p.hasAmericano) fams.push(['beans_fam_americano', 'americano']);
  if (M.drinks.some((d) => d.kind === 'cold_pressed' && p.drinks.includes(d.id))) fams.push(['beans_fam_cold', 'cold_pressed']);
  const cols: [string, string][] = [
    ...(p.singleBasket ? [['single', 'beans_col_single'] as [string, string]] : []),
    ['double', 'beans_col_double'],
    ...(p.quadBasket ? [['luxe', 'beans_col_quad'] as [string, string]] : []),
  ];
  const settled = bean ? settlingDone(bean, (id) => drinkById(id)?.kind === 'espresso') : null;
  const drinkAt = (kind: string, basket: string): Drink | undefined => M.drinks.find((d) =>
    d.kind === kind && d.basket === basket && !d.id.startsWith('ristretto_') && !d.id.startsWith('lungo_') && p.drinks.includes(d.id));
  return (
    <section class="glass card grind-grid">
      <div class="card-head"><Lab>{t('beans_grind')}</Lab><span class="legend"><Icon name="Dial" size={15} />{t('beans_legend_machine')}</span></div>
      {settled != null && settled < SETTLING_SHOTS ? <p class="note-card inline">{t('beans_settling_short', settled, SETTLING_SHOTS)}</p> : null}
      <div class="gg" style={{ gridTemplateColumns: `var(--gg-name) repeat(${cols.length}, minmax(0, 1fr))` }}>
        <span />{cols.map(([, label]) => <span class="gg-col">{t(label)}</span>)}
        {fams.map(([name, kind]) => (
          <>
            <span class="gg-fam">{t(name)}</span>
            {cols.map(([basket]) => {
              const d = drinkAt(kind, basket);
              if (!d) return <span />;
              const mine = get(mineKey(d.id, sc, p.grindMax)), rec = get(recKey(d.id, sc, p.grindMax));
              const isSet = mine != null || rec != null;
              return (
                <button class={`gg-cell ${isSet ? 'set' : ''}`} onClick={() => go({ name: 'guide', id: d.id })}>
                  {!isSet ? <><b class="h dim">—</b><span class="amber-text">{t('beans_cell_set')}</span></> : (
                    <><b class={`h ${mine == null ? 'soft' : ''}`}>{mine ?? rec}</b><span class="mach"><Icon name="Dial" size={13} />{rec ?? '?'}</span></>
                  )}
                </button>
              );
            })}
          </>
        ))}
      </div>
    </section>
  );
}

function BeanItem({ b, onClick }: { b: Bean; onClick: () => void }) {
  const day = beanDay(b);
  const meta = beanMeta(b.id);
  const sub = meta.roaster ?? meta.notes;
  return (
    <button class={`bean-item ${b.active ? 'active' : ''}`} onClick={onClick}>
      <BagThumb meta={meta} w={34} h={42} />
      <span class="bean-item-text">
        <b>{b.name}</b>
        {sub ? <span class="soft one-line">{sub}</span> : null}
        <span class={b.active ? 'amber-text' : 'caption'}>{b.active && day != null ? t('beans_in_use_day', day) : b.active ? t('beans_in_use') : day != null ? t('beans_day', day) : t('roast_unknown_list')}</span>
      </span>
      <FreshRing fraction={day == null ? 0 : day / BEAN_OK_DAYS} size={26} stale={day != null && day > BEAN_OK_DAYS} />
    </button>
  );
}

/* ======================= editor ======================= */

function Editor({ p, kind, bean, canCancel, scanned, go }: { p: Profile; scanned?: boolean; kind: BeanEditKind; bean: Bean | null; canCancel: boolean; go: Go }) {
  const now = today();
  const start = bean && kind !== 'bag' ? bean.roastEpochDay : now - 3;
  const [name, setName] = useState(kind === 'edit' ? bean?.name ?? '' : '');
  const [roast, setRoast] = useState(start >= 0 ? start : now - 3);
  const [known, setKnown] = useState(start >= 0);
  // The first coffee takes over the temperature set before coffees existed; an edit starts on the coffee's own.
  const startTemp = (kind === 'edit' && bean ? get(tempKey(scopeOf(bean.id))) : get(tempKey('none'))) ?? 'M';
  const [temp, setTemp] = useState(startTemp);
  const [confirmDelete, setConfirmDelete] = useState(false);
  // A coffee added next to others: once it is saved, what to do at the machine.
  const [added, setAdded] = useState(false);
  // What the bag says (new / edit): roaster, roast level, origin, notes, photo.
  const withMeta = kind === 'new' || kind === 'edit';
  const meta0 = kind === 'edit' && bean ? beanMeta(bean.id) : {};
  const [roaster, setRoaster] = useState(meta0.roaster ?? '');
  const [origin, setOrigin] = useState(meta0.origin ?? '');
  const [notes, setNotes] = useState(meta0.notes ?? '');
  const [level, setLevel] = useState<RoastLevel | null>(meta0.roastLevel ?? null);
  const [fromRoast, setFromRoast] = useState(false);
  const [bag, setBag] = useState<(Partial<BagPhoto> & { busy?: boolean }) | null>(null);
  const file = useRef<HTMLInputElement>(null);
  const alive = useRef(true);
  useEffect(() => () => { alive.current = false; }, []);
  const pickLevel = (r: RoastLevel | null) => {
    setLevel(r);
    const hot = roastTemp(r);
    if (hot) { setTemp(hot); setFromRoast(true); }
  };
  const picked = async () => {
    const f = file.current?.files?.[0];
    if (file.current) file.current.value = '';
    if (!f) return;
    const key = geminiKey();
    setBag({ busy: true, noKey: !key, thumb: bag?.thumb });
    // Adding a coffee: the barcode of one already in the list means a new bag of it.
    const own = (ean: string) => (kind === 'new' ? beans().find((b) => beanMeta(b.id).ean === ean)?.id ?? null : null);
    const out = await readBag(f, key, own).catch((): BagPhoto | null => null);
    if (!alive.current) return;
    if (!out) { setBag({ failure: 'unreadable', noKey: !key }); return; }
    if (out.known != null) { go({ name: 'beans', edit: 'bag', id: out.known, scanned: true }, true); return; }
    setBag(out);
    const r = out.scan;
    if (!r) return;
    // A label read: its fields go in (the owner just asked for it); a name already typed on an edit stays.
    if (r.name && (kind === 'new' || !name.trim())) setName(r.name);
    if (r.roaster) setRoaster(r.roaster);
    if (r.origin) setOrigin(r.origin);
    if (r.notes) setNotes(r.notes);
    if (r.roastDate) { const [y, m, d] = r.roastDate.split('-').map(Number); setRoast(Math.min(now, Math.floor(Date.UTC(y, m - 1, d) / 86_400_000))); setKnown(true); }
    if (r.roastLevel) pickLevel(r.roastLevel);
  };
  const photo = bag?.thumb ?? null;
  const status = scanStatusKey(bag);
  const title = kind === 'new' ? t('ed_new') : kind === 'bag' ? t('ed_bag', bean!.name) : kind === 'edit' ? t('ed_edit') : t('ed_switch', bean!.name);
  const roastValue = known ? roast : ROAST_UNKNOWN;
  const canSave = (kind !== 'new' && kind !== 'edit') || name.trim().length > 0;
  const done = () => go({ name: 'beans' }, true);
  const save = () => {
    const meta: BeanMeta = { roaster, roastLevel: level, origin, notes, photo: photo ?? meta0.photo ?? null, ean: bag?.ean ?? meta0.ean ?? null };
    if (kind === 'new') {
      const id = addBean(name, roastValue, temp, M.drinks.filter((d) => ['espresso', 'americano', 'cold_pressed'].includes(d.kind)).map((d) => d.id), p.grindMax);
      saveMeta(id, meta);
      if (canCancel) { setAdded(true); return; }
    } else if (kind === 'bag') newBag(bean!, roastValue);
    else if (kind === 'edit') {
      editBean(bean!, name, roastValue);
      saveMeta(bean!.id, meta);
      if (temp !== startTemp) set(tempKey(scopeOf(bean!.id)), temp);
    } else switchTo(bean!);
    done();
  };
  const shift = (k: number) => { setRoast((r) => Math.min(now, r + k)); setKnown(true); };
  const ago = now - roast;
  const cta = kind === 'switch' ? t('ed_use') : kind === 'bag' ? t('ed_bag_save') : kind === 'new' ? t('ed_add') : t('ed_save');
  // A new bag of a coffee that is not in the hopper (found by its barcode) is a switch of beans too.
  const steps = kind === 'bag' && bean?.active ? ['steps_bag_1', 'steps_bag_2'] : ['steps_switch_1', 'steps_switch_2', 'steps_switch_3', 'steps_switch_4'];
  const roastField = (
    <div class="field"><Lab>{t('ed_roast')}</Lab>
      <div class="roast-picker">
        <RoundButton repeat sign="−" label={t('ed_day_back')} onClick={() => shift(-1)} />
        <span class="roast-val"><b class={`h ${known ? '' : 'dim'}`}>{known ? roastLabel(roast) : '—'}</b>
          <span class="caption">{!known ? t('roast_unknown_short') : ago === 0 ? t('ed_today') : tp('ed_days_ago', ago)}</span></span>
        <RoundButton repeat sign="+" label={t('ed_day_fwd')} onClick={() => shift(1)} />
        <button class={`chip ${!known ? 'on' : ''}`} onClick={() => setKnown(!known)}>{!known ? <Icon name="Check" size={16} /> : null}{t('ed_roast_none')}</button>
      </div>
    </div>
  );
  const machine = (last?: boolean) => (
    <section class={`glass card side-panel ${last ? 'alone' : ''}`}>
      {last ? <h1 class="h title">{t('steps_title')}</h1> : <Lab>{t('steps_title')}</Lab>}
      {steps.map((k, i) => <div class="machine-step"><NumberDisc n={i + 1} /><span>{t(k)}</span></div>)}
      <div class="grow" />
      <p class="note-card inline">{t(kind === 'bag' ? 'steps_settle_short' : 'steps_settle_h04')}</p>
      {last ? <Cta wide label={t('rc_done')} onClick={done} /> : null}
    </section>
  );
  if (added) return <main class="page beans-edit"><h1 class="h ed-title">{title}</h1>{machine(true)}</main>;
  const remove = () => { if (confirmDelete) { deleteBean(bean!); done(); } else setConfirmDelete(true); };
  // A new bag of the coffee in use starts here, as one line: its own page explains the rest.
  const newBagLink = kind === 'edit' && bean?.active
    ? <button class="link-action new-bag" onClick={() => go({ name: 'beans', edit: 'bag', id: bean.id }, true)}>{t('beans_new_bag')}</button> : null;
  if (withMeta) {
    // Lying down everything is in view: title and actions on one line, the fields in two columns. Upright one column,
    // the actions under it.
    return (
      <main class="page beans-edit">
        <section class="glass card editor full">
          <div class="editor-head">
            <BagThumb meta={{ ...meta0, roastLevel: level }} photo={photo ?? photoSrc(meta0)} w={38} h={46} />
            <h1 class={`h ed-title grow ${confirmDelete ? 'armed' : ''}`}>{title}</h1>
            {confirmDelete ? <b class="amber-text ed-sure lying">{t('ed_delete_confirm')}</b> : null}
            {kind === 'edit' ? <button class={`round-ic glass lying ${confirmDelete ? 'amber-text' : ''}`} aria-label={t('ed_delete')} onClick={remove}><Icon name="Trash" size={18} /></button> : null}
            <span class="lying">{newBagLink}</span>
            <input ref={file} type="file" accept="image/*" capture="environment" hidden onChange={picked} />
            <Ghost icon="Camera" label={t(photo || photoSrc(meta0) ? 'scan_again' : 'scan_bag')} disabled={!!bag?.busy} onClick={() => file.current?.click()} />
            <span class="lying ed-save"><Cta label={cta} onClick={save} disabled={!canSave} /></span>
          </div>
          {status ? <p class={`caption scan-status ${bag?.busy || bag?.scan ? 'amber-text' : ''}`}>{t(status)}</p> : null}
          <div class="editor-fields">
            <div class="ed-col">
              <label class="field"><Lab>{t('ed_name')}</Lab>
                <input class="name-input" value={name} maxLength={32} placeholder={t('ed_name_hint')} autocapitalize="words"
                  onInput={(e) => setName((e.target as HTMLInputElement).value)} />
              </label>
              {roastField}
              <div class="field"><Lab>{t('ed_roast_level')}</Lab>
                <div class="chips">
                  {ROAST_LEVELS.map((r) => <button class={`chip ${level === r ? 'on' : ''}`} onClick={() => pickLevel(level === r ? null : r)}>{t(`roast_${r}`)}</button>)}
                </div>
              </div>
            </div>
            <div class="ed-col">
              <div class="field"><Lab>{fromRoast ? t('ed_temp_from_roast', temp) : codes(p, t('beans_temp'))}</Lab>
                <Segmented fill items={TEMPS} at={Math.max(0, TEMPS.indexOf(temp))} onPick={(i) => { setTemp(TEMPS[i]); setFromRoast(false); }} />
              </div>
              <div class="ed-two">
                <label class="field"><Lab>{t('ed_roaster')}</Lab>
                  <input class="meta-input" value={roaster} maxLength={ROASTER_MAX} placeholder={t('ed_roaster_hint')} onInput={(e) => setRoaster((e.target as HTMLInputElement).value)} />
                </label>
                <label class="field"><Lab>{t('ed_origin')}</Lab>
                  <input class="meta-input" value={origin} maxLength={ORIGIN_MAX} placeholder={t('ed_origin_hint')} onInput={(e) => setOrigin((e.target as HTMLInputElement).value)} />
                </label>
              </div>
              <label class="field"><Lab>{t('ed_notes')}</Lab>
                <input class="meta-input" value={notes} maxLength={NOTES_MAX} placeholder={t('ed_notes_hint')} onInput={(e) => setNotes((e.target as HTMLInputElement).value)} />
              </label>
            </div>
          </div>
          <div class="edit-actions upright"><Cta label={cta} onClick={save} disabled={!canSave} /></div>
          {kind === 'edit' ? (
            <div class="ed-more upright">
              <button class={`link-action back del ${confirmDelete ? 'armed' : ''}`} onClick={remove}><Icon name="Trash" size={18} />{t(confirmDelete ? 'ed_delete_confirm' : 'ed_delete')}</button>
              {newBagLink}
            </div>
          ) : null}
        </section>
      </main>
    );
  }
  return (
    <main class="page beans-edit">
      <div class="edit-body">
        <section class="glass card editor">
          <h1 class="h ed-title">{title}</h1>
          {kind === 'switch' ? (
            <>
              <h2 class="h title">{bean!.name}</h2>
              <p class="soft">{t('ed_switch_body')}</p>
            </>
          ) : <>{scanned ? <p class="soft">{t('scan_known')}</p> : null}{roastField}</>}
          <div class="grow" />
          <div class="edit-actions"><Cta label={cta} onClick={save} disabled={!canSave} /></div>
        </section>
        {machine()}
      </div>
    </main>
  );
}
