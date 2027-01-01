// "What's new" (NewsPage on the phone): every version's notes, newest first, and the row in Settings that opens them.
import { useEffect, useState } from 'preact/hooks';
import { localeTag, t } from '../i18n';
import { allNotes, isNew, SEEN, unread } from '../news';
import { get, set } from '../store';
import { BackButton, Icon, Tag } from '../ui';
import { Rich } from './rich';
import type { Go } from '../nav';

const day = (iso: string) => new Date(iso).toLocaleDateString(localeTag(), { day: 'numeric', month: 'long', timeZone: 'UTC' });

/** Settings: the newest version and the first thing it changed. */
export function NewsRow({ go }: { go: Go }) {
  const n = allNotes()[0];
  if (!n) return null;
  return (
    <button class="glass care-row news-row" onClick={() => go({ name: 'news' })}>
      <span><b class="h">{t('news_title')}{unread() ? <i class="due" /> : null}</b><small>{n.version} · {n.notes[0].title}</small></span><Icon name="Chevron" size={18} />
    </button>
  );
}

export function News({ go }: { go: Go }) {
  const all = allNotes();
  // What was unread when the page opened stays marked while it is open.
  const [seen] = useState(() => get(SEEN));
  useEffect(() => { if (all[0]) set(SEEN, all[0].version); }, []);
  return (
    <main class="page whats-new">
      <div class="title-row"><BackButton onClick={() => (history.length > 1 ? history.back() : go({ name: 'setup' }, true))} /><h1 class="h title">{t('news_title')}</h1></div>
      {all.map((v) => (
        <section class="glass card news-card" key={v.version}>
          <header><b class="h">{v.version}</b>{v.date ? <small>{day(v.date)}</small> : null}{isNew(v.version, seen, all[0].version) ? <Tag>{t('news_new')}</Tag> : null}</header>
          <div>
            {v.notes.map((n) => (
              <article>
                {n.title ? <h2 class="h">{n.title}</h2> : null}
                {n.body.split('\n\n').filter(Boolean).map((p) => <p class="soft"><Rich text={p} /></p>)}
                {n.points.length ? <ul class="soft">{n.points.map((p) => <li><Rich text={p} /></li>)}</ul> : null}
              </article>
            ))}
          </div>
        </section>
      ))}
    </main>
  );
}
