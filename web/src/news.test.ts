// "What's new" and the files it shows (twin: ReleaseNotesTest.kt). Runs on every pull request, so it also guards how notes are written.
import { expect, test } from 'vitest';
import { LANGS } from './i18n';
import { allNotes, isNew, parseNotes } from './news';

const sample = `<!-- 2026-12-30 -->
**One thing.** It is [here](https://x.y).

More of it.

Also:
- **A** point
- Another

<!-- android -->
**Android only.** No.

<!-- github -->
For GitHub.

**To update:** open Settings.

Changes:
- a commit (#1)`;

test('a file becomes notes', () => {
  const v = parseNotes('0.2.18', sample);
  expect(v.date).toBe('2026-12-30');
  expect(v.notes).toEqual([{ title: 'One thing', body: 'It is here.\n\nMore of it.\n\nAlso:', points: ['**A** point', 'Another'] }]);
  expect(parseNotes('0.2.18', sample, 'android').notes.map((n) => n.title)).toEqual(['One thing', 'Android only']);
  expect(parseNotes('0.2.18', '<!-- 2026-12-30 android -->\n**x.** y').notes).toEqual([]);
  expect(parseNotes('0.2.14', 'Changes:\n- a commit').notes).toEqual([]);
});

test('what is new', () => {
  expect(isNew('0.2.10', '0.2.9')).toBe(true);
  expect(isNew('0.2.9', '0.2.9')).toBe(false);
  expect([isNew('0.2.18', null, '0.2.18'), isNew('0.2.17', null, '0.2.18')]).toEqual([true, false]);
});

const files = import.meta.glob('../../docs/releases/**/*.md', { eager: true, query: '?raw', import: 'default' }) as Record<string, string>;
const at = (p: string) => p.split('/releases/')[1].replace('.md', '').split('/');

test('every file starts with its date and has a title for each note', () => {
  for (const [path, text] of Object.entries(files)) for (const app of ['web', 'android']) {
    const v = parseNotes(at(path).pop()!, text, app);
    expect(v.date, `${path}: the first line is <!-- YYYY-MM-DD -->`).toBeTruthy();
    for (const n of v.notes) expect(n.title, `${path}: a note starts with **its title.**`).toBeTruthy();
  }
});

test('a translation says as much as the English', () => {
  const shape = (p: string, app: string) => { const v = parseNotes('0', files[p], app); return [v.date, v.notes.map((n) => [n.points.length, n.body.split('\n\n').length])]; };
  for (const path of Object.keys(files)) {
    const [lang, v] = at(path);
    if (!v) continue;
    expect(LANGS as string[]).toContain(lang);
    for (const app of ['web', 'android']) expect(shape(path, app), path).toEqual(shape(path.replace(`/${lang}/`, '/'), app));
  }
});

test('newest first, and without what is only for Android', () => {
  const v = allNotes('de').map((x) => x.version);
  expect(v.at(-1)).toBe('0.2.0');
  expect(v.indexOf('0.2.10')).toBeLessThan(v.indexOf('0.2.7'));
  expect(v).not.toContain('0.2.15');
});
