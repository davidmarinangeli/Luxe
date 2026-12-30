// One item away (UnlockScreen) and My kitchen (KitchenScreen) of the phone app.
import { useEffect, useRef, useState } from 'preact/hooks';
import { currentLang, t } from '../i18n';
import { M, drinkName, type Ingredient, type Profile } from '../machine';
import { allDrinks, have, ingName, makeable, menuDrinks, note, saveNote, tick, unlocks } from '../pantry';
import { useStore } from '../store';
import { Ghost, Icon, LinkAction, useDock } from '../ui';
import type { Go } from '../nav';
import { DrinkGlass, glassOf } from '../glass';
import { Thing } from './things';

function Head({ title, sub, children }: { title: string; sub: string; children?: preact.ComponentChildren }) {
  return (
    <header class="sub-head">
      <button class="round-ic glass back" aria-label={t('rc_back')} onClick={() => history.back()}><Icon name="Back" size={20} /></button>
      <div class="sub-title"><h1 class="h title">{title}</h1><p class="caption">{sub}</p></div>
      {children}
    </header>
  );
}

/** Each ingredient that would bring hidden drinks onto the Menu, most drinks first, with "I have it". */
export function Unlock({ p, go }: { p: Profile; go: Go }) {
  useStore();
  const u = unlocks(menuDrinks(p), have());
  return (
    <main class="page sub unlock">
      <Head title={t('unlock_title')} sub={t('unlock_sub')} />
      <div class="unlock-list">
        {u.length === 0 ? <p class="soft">{t('unlock_none')}</p> : null}
        {u.map(([ing, ds]) => (
          <div class="glass unlock-row" key={ing.id}>
            <span class="plus-disc">+{ds.length}</span>
            <div class="unlock-text"><b class="h">{ingName(ing)}</b><span>{ds.map((d) => drinkName(d)).join(' · ')}</span></div>
            <Ghost icon="Check" label={t('unlock_have')} onClick={() => tick(ing.id, true)} />
          </div>
        ))}
      </div>
      <footer class="unlock-foot">
        <p class="caption">{t('unlock_foot')}</p>
        <LinkAction label={t('inv_title')} onClick={() => go({ name: 'inventory' })} />
      </footer>
    </main>
  );
}

/**
 * My kitchen: everything a recipe can ask for, standing on shelves (owner, 2026-12-30). A tap says it is at home, and the drinks
 * that makes wait at the end.
 */
export function Inventory({ p, go }: { p: Profile; go: Go }) {
  useStore();
  const dock = useDock(), cols = dock ? 8 : 4;
  const h = have(), ready = makeable(allDrinks(p), h);
  const [editing, setEditing] = useState<string | null>(null);
  const see = <button class="steel-btn k-see" onClick={() => go({ name: 'home', cat: 'kitchen' }, true)}>{t('kit_see', ready.length)}</button>;
  return (
    <main class="page sub kitchen">
      <Head title={t('inv_title')} sub={t('inv_sub')}>{dock ? see : null}</Head>
      {Object.keys(M.shelves).map((s) => {
        const things = M.ingredients.filter((i) => i.shelf === s);
        return (
          <section key={s}>
            <h2 class="h">{t(M.shelves[s])}</h2>
            <div class="k-row">
              {things.map((i) => <ThingTile key={i.id} i={i} on={h.has(i.id)} onNote={() => setEditing(i.id)} />)}
              {Array.from({ length: (cols - things.length % cols) % cols }, (_, k) => <i class="thing" key={k} />)}
            </div>
          </section>
        );
      })}
      {dock ? null : <div class="k-foot"><span class="k-cups">{ready.slice(0, 3).map((d) => <DrinkGlass key={d.id} spec={glassOf(d)} scale={.6} max={44} />)}</span>{see}</div>}
      {editing ? <NoteEditor id={editing} onClose={() => setEditing(null)} /> : null}
    </main>
  );
}

/** One ingredient on its shelf: a tap ticks it, faded while it is not at home; once ticked, its pencil adds a brand or a note. */
function ThingTile({ i, on, onNote }: { i: Ingredient; on: boolean; onNote: () => void }) {
  const name = ingName(i), brand = on ? note(i.id) : null;
  return (
    <div class={`thing ${on ? 'on' : ''}`}>
      <button class="thing-tap" aria-pressed={on} onClick={() => tick(i.id, !on)}>
        <span class="thing-pic"><Thing id={i.id} h={70} />{on ? <i class="thing-ok"><Icon name="Check" size={12} /></i> : null}</span>
        <span class="thing-name" lang={currentLang()}>{name}{brand ? <small>{brand}</small> : null}</span>
      </button>
      {on ? <button class="thing-pen" aria-label={`${t('inv_note_hint')}: ${name}`} onClick={onNote}><Icon name="Edit" size={15} /></button> : null}
    </div>
  );
}

function NoteEditor({ id, onClose }: { id: string; onClose: () => void }) {
  const [text, setText] = useState(note(id) ?? '');
  const input = useRef<HTMLInputElement>(null);
  useEffect(() => { input.current?.focus(); }, []);
  const save = (v: string) => { saveNote(id, v); onClose(); };
  const ing = M.ingredients.find((i) => i.id === id)!;
  return (
    <div class="scrim" onClick={onClose}>
      <div class="glass note-editor" onClick={(e) => e.stopPropagation()}>
        <h2 class="h head">{ingName(ing)}</h2>
        <input ref={input} class="name-input" value={text} maxLength={32} placeholder={t('inv_note_hint')} autocapitalize="words"
          onInput={(e) => setText((e.target as HTMLInputElement).value)} onKeyDown={(e) => { if (e.key === 'Enter') save(text); if (e.key === 'Escape') onClose(); }} />
        <div class="row end">
          <Ghost label={t('inv_note_clear')} onClick={() => save('')} />
          <Ghost icon="Check" label={t('inv_note_save')} onClick={() => save(text)} />
        </div>
      </div>
    </div>
  );
}
