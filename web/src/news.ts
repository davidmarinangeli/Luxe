// "What's new": the notes written for each release (docs/releases/<version>.md), the same files the phone app and GitHub show.
// Rules for writing them are in ReleaseNotes.kt, which this follows line by line: change both.
import { currentLang } from './i18n';
import { shell } from './shell';
import { get } from './store';

export const SEEN = 'news.seen';
/** One thing that changed. [points]: a list, as in 0.2.0. */
export interface Note { title: string; body: string; points: string[] }
export interface VersionNotes { version: string; date: string | null; notes: Note[] }

const FILES = import.meta.glob('../../docs/releases/**/*.md', { eager: true, query: '?raw', import: 'default' }) as Record<string, string>;
const MARK = /^<!--\s*(.*?)\s*-->\s*/;
const SCOPES = ['android', 'web', 'github'];

export function parseNotes(version: string, text: string, app = 'web'): VersionNotes {
  let rest = text.replace(/\r/g, '');
  rest = (rest.startsWith('Changes:') ? '' : rest.split('\nChanges:')[0]).trim();
  const head = (MARK.exec(rest)?.[1] ?? '').split(' ');
  const date = /^\d{4}-\d\d-\d\d$/.test(head[0]) ? head[0] : null;
  if (date) rest = rest.replace(MARK, '');
  const here = (words: string[]) => { const s = words.filter((w) => SCOPES.includes(w)); return !s.length || s.includes(app); };
  const notes: Note[] = [];
  if (!date || here(head)) for (const raw of rest.split(/\n\s*\n/)) {
    const mark = MARK.exec(raw.trim());
    if (mark && !here(mark[1].split(' '))) continue;
    const block = raw.trim().replace(MARK, '').replace(/\[([^\]]+)]\([^)]+\)/g, '$1').trim();
    // How to update is for who reads this on GitHub.
    if (!block || block.startsWith('**To update:**')) continue;
    const titled = /^\*\*(.+?)\*\*\s*([\s\S]*)$/.exec(block);
    if (titled) { notes.push({ title: titled[1].replace(/\.$/, ''), body: titled[2], points: [] }); continue; }
    // More about the last note: words, a list, or words that lead to a list.
    if (!notes.length) notes.push({ title: '', body: '', points: [] });
    const last = notes[notes.length - 1], lines = block.split('\n');
    last.body = [last.body, lines.filter((l) => !l.startsWith('- ')).join('\n')].filter(Boolean).join('\n\n');
    last.points.push(...lines.filter((l) => l.startsWith('- ')).map((l) => l.slice(2).trim()));
  }
  return { version, date, notes };
}

/** "0.2.10" comes after "0.2.9". */
export function compareVersions(a: string, b: string): number {
  const x = a.split('.').map(Number), y = b.split('.').map(Number);
  for (let i = 0; i < Math.max(x.length, y.length); i++) { const d = (x[i] ?? 0) - (y[i] ?? 0); if (d) return Math.sign(d); }
  return 0;
}

const cache: Record<string, VersionNotes[]> = {};
/** Every version that changed something here, newest first. */
export function allNotes(lang: string = currentLang()): VersionNotes[] {
  // The App Store tells its own versions' news; these are the website's and the other apps'.
  if (shell) return [];
  return (cache[lang] ??= Object.keys(FILES).flatMap((path) => {
    const v = /\/releases\/(\d+\.\d+\.\d+)\.md$/.exec(path)?.[1];
    return v ? [parseNotes(v, FILES[path.replace(/[^/]+$/, `${lang}/${v}.md`)] ?? FILES[path])] : [];
  }).filter((v) => v.notes.length).sort((a, b) => compareVersions(b.version, a.version)));
}

/** Is [version] news for who last read the notes of [seen]? Who never opened them gets only the [newest] one marked. */
export const isNew = (version: string, seen: string | null | undefined, newest?: string) => (seen ? compareVersions(version, seen) > 0 : version === newest);
/** The newest notes, while nobody has read them. */
export function unread(): VersionNotes | null {
  const n = allNotes()[0];
  return n && isNew(n.version, get(SEEN), n.version) ? n : null;
}
