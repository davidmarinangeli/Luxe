// Weighing the cup by hand after a shot: typed or stepped, against your usual cup; the dose turns it into a ratio.
import { useEffect, useRef, useState } from 'preact/hooks';
import { t, num } from '../i18n';
import { M } from '../machine';
import type { Shot } from '../coach';
import { updateShot } from '../store';
import { Ghost, Lab, RoundButton } from '../ui';
import { s1 } from '../nav';
import { parseWeight } from '../typedweight';

/**
 * The weight between − and +, tapped to type it (the phone app opens its own keypad: WeightPad). Every valid keystroke
 * counts at once, so leaving for the taste without closing the keyboard loses nothing; text that is no weight falls back
 * to the value it started from.
 */
function WeightField({ value, label, big, onChange }: { value: number; label: string; big: boolean; onChange: (v: number) => void }) {
  const [text, setText] = useState<string | null>(null);
  const before = useRef(value);
  return (
    <label class={`weight-field h ${big ? 'big' : 'mid'}`}>
      <input
        type="text" inputMode="decimal" enterKeyHint="done" autoComplete="off" maxLength={5} aria-label={label}
        value={text ?? s1(value)}
        onFocus={(e) => { before.current = value; setText(s1(value)); const el = e.currentTarget; requestAnimationFrame(() => el.select()); }}
        onInput={(e) => { const v = e.currentTarget.value; setText(v); onChange(parseWeight(v) ?? before.current); }}
        onKeyDown={(e) => { if (e.key === 'Enter') e.currentTarget.blur(); }}
        onBlur={() => setText(null)}
      />
      <small>{t('g')}</small>
    </label>
  );
}

/**
 * Yield · optional (YieldCard): the machine pours a preset volume, so weighing is a check of what the cup really got,
 * in grams, against the usual cup once there are a few weighed shots, else the preset. The dose turns it into a ratio.
 */
export function YieldCard({ shot, usual, preset, onShot }: { shot: Shot | null; usual: number | null; preset: number | null; onShot: (s: Shot) => void }) {
  const [open, setOpen] = useState(false);
  const [g, setG] = useState(Math.round((usual ?? preset ?? 30) * 2) / 2);
  const [dose, setDose] = useState<number | null>(null);
  // Whatever is on the card is what the shot keeps, once it is saved.
  useEffect(() => {
    if (!shot || !open) return;
    if (shot.yieldMl === g && (shot.doseG ?? null) === dose) return;
    updateShot(shot.id, { yieldMl: g, doseG: dose });
    onShot({ ...shot, yieldMl: g, doseG: dose });
  }, [shot?.id, open, g, dose]);
  const ref = usual ?? preset;
  const diff = ref != null ? g - ref : null;
  const signed = diff != null ? (diff > 0 ? '+' : '−') + num(Math.abs(diff)) : '';
  const text = ref == null || diff == null ? t('yield_no_target')
    : usual != null && Math.abs(diff) < 0.01 ? t('yield_on_usual', num(usual))
      : usual != null ? t('yield_diff_usual', signed, num(usual))
        : Math.abs(diff) < 0.01 ? t('yield_on_target', num(ref)) : t('yield_diff', signed, num(ref));
  const stepper = (v: number, label: string, less: string, more: string, k: number, nudge: (k: number) => void, set: (v: number) => void, big = true) => (
    <div class="stepper">
      <RoundButton repeat sign="−" label={less} onClick={() => nudge(-k)} />
      <WeightField value={v} label={label} big={big} onChange={set} />
      <RoundButton repeat sign="+" label={more} onClick={() => nudge(k)} />
    </div>
  );
  return (
    <section class="glass card yield">
      <Lab>{t('yield_label')}</Lab>
      {!open ? (
        <>
          <div class="yield-words">
            <p class="soft">{preset == null ? t('yield_no_target') : usual != null ? t('yield_explain_usual', num(preset), num(usual)) : t('yield_explain', num(preset))}</p>
            <p class="caption">{t('yield_how')}</p>
          </div>
          <Ghost wide icon="Scale" label={t('yield_measured')} onClick={() => setOpen(true)} />
        </>
      ) : (
        <div class="yield-open">
          {stepper(g, t('yield_type'), t('yield_less'), t('yield_more'), 0.5, (k) => setG((v) => Math.max(1, Math.round((v + k) * 10) / 10)), setG)}
          {dose != null ? (
            <>
              {stepper(dose, t('dose_type'), t('dose_less'), t('dose_more'), 0.1, (k) => setDose((v) => Math.max(1, Math.round(((v ?? 0) + k) * 10) / 10)), setDose, false)}
              <p class="caption center dose-ratio">{t('dose_ratio', num(dose), num(g), dose > 0 ? (g / dose).toFixed(1) : '—')}</p>
            </>
          ) : (
            <>
              <p class="caption center">{text}</p>
              <button class="link-action" onClick={() => setDose(M.drinks.find((x) => x.id === shot?.drinkId)?.doseG ?? 9)}>{t('dose_add')}</button>
            </>
          )}
        </div>
      )}
    </section>
  );
}
