// The web app's visit totals: one row per day and word, holding only how many. Who sent it is never written down, so
// there is nothing to look up later. What a browser sends, and when: web/src/count.ts.
import { DurableObject } from 'cloudflare:workers';

const WHO = ['new', 'back', 'week', 'month', 'known'];
const FROM = ['reddit', 'linkedin', 'google', 'github', 'other', 'direct'];

/** The totals a message adds one to; null when it is not one of ours. */
export function counted(text: string): string[] | null {
  let b: Record<string, unknown>;
  try { b = JSON.parse(text); } catch { return null; }
  if (!b || typeof b !== 'object') return null;
  if (b.shot === 1) return ['shot'];
  if (!WHO.includes(b.open as string)) return null;
  return b.open === 'new' && FROM.includes(b.from as string) ? ['new', `from:${b.from}`] : [b.open as string];
}

/** Compares digests, so the time it takes says nothing about the password. */
export async function rightKey(given: string, key: string | undefined): Promise<boolean> {
  if (!key || !given) return false;
  const [a, b] = await Promise.all([given, key].map(async (s) => new Uint8Array(await crypto.subtle.digest('SHA-256', new TextEncoder().encode(s)))));
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a[i] ^ b[i];
  return diff === 0;
}

export class Tally extends DurableObject {
  private sql = this.ctx.storage.sql;
  private ready() { this.sql.exec('CREATE TABLE IF NOT EXISTS total (day TEXT NOT NULL, word TEXT NOT NULL, n INTEGER NOT NULL, PRIMARY KEY (day, word)) WITHOUT ROWID'); }

  add(words: string[]) {
    this.ready();
    const day = new Date().toISOString().slice(0, 10);
    for (const w of words) this.sql.exec('INSERT INTO total VALUES (?, ?, 1) ON CONFLICT (day, word) DO UPDATE SET n = n + 1', day, w);
  }

  read(): [string, string, number][] {
    this.ready();
    return [...this.sql.exec<{ day: string; word: string; n: number }>('SELECT day, word, n FROM total ORDER BY day')].map((r) => [r.day, r.word, r.n]);
  }
}
