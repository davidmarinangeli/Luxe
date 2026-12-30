// Light or dark: the setting, or what the phone itself is on.
import { useEffect, useState } from 'preact/hooks';
import { get, useStore } from './store';

export const THEME = 'theme';
const system = () => matchMedia('(prefers-color-scheme: dark)');

export function useDark(): boolean {
  useStore();
  const [sys, setSys] = useState(() => system().matches);
  useEffect(() => { const q = system(), on = () => setSys(q.matches); q.addEventListener('change', on); return () => q.removeEventListener('change', on); }, []);
  const v = get(THEME);
  return v === 'dark' || (v !== 'light' && sys);
}
