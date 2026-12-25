// Prototype entry: the real app with sample data kept in memory, shown on a phone as it is and on a computer inside
// a frame the size of the dock or of a small phone.
import { render } from 'preact';
import { useEffect, useState } from 'preact/hooks';
import { App } from './app';
import { setSandbox } from './store';
import { SEED } from './proto-seed';
import './styles.css';
import './proto.css';
import './frame.css';
import './materials.css';
setSandbox({ ...SEED, theme: 'dark' });
const small = () => Math.min(innerWidth, innerHeight) < 560;
const q = new URLSearchParams(location.search).get('f');
const MATS = [['old', 'Before'], ['satin', 'Satin'], ['real', '3D steel'], ['edge', 'Edge'], ['none', 'No metal']] as const;
function Mats() {
  const [m, setM] = useState<string>(new URLSearchParams(location.search).get('m') ?? 'satin');
  document.documentElement.dataset.mat = m;
  if (!new URLSearchParams(location.search).has('m')) return null;
  return <div class="mats">{MATS.map(([k, n]) => <button aria-pressed={m === k} onClick={() => setM(k)}>{n}</button>)}</div>;
}
function Frame() {
  const [as, setAs] = useState<'full' | 'dock' | 'phone'>(q as any ?? (small() ? 'full' : 'dock'));
  const [k, setK] = useState(1);
  useEffect(() => {
    if (as === 'full') return;
    const [w, h] = as === 'dock' ? [829, 393] : [360, 640];
    const fit = () => setK(Math.min((innerWidth - 60) / w, (innerHeight - 110) / h, 1.9));
    fit(); addEventListener('resize', fit); return () => removeEventListener('resize', fit);
  }, [as]);
  if (as === 'full') return <div class="fullwrap"><Mats /><div class="box"><div class="scr"><App /></div></div></div>;
  return (
    <div class="desk">
      <Mats />
      <div class="desk-tabs">{(['dock', 'phone'] as const).map((x) => <button aria-pressed={as === x} onClick={() => setAs(x)}>{x === 'dock' ? 'On the dock' : 'On a small phone'}</button>)}</div>
      <div class={`dev ${as}`} style={{ zoom: k } as any}><div class="box" key={as}><div class="scr"><App /></div></div></div>
    </div>
  );
}
render(<Frame />, document.getElementById('app')!);
