// My inventory (Pantry on the phone): generic ingredients ticked, a brand or note optional per item. The Menu shows
// either the drinks whose needs are all met or every recipe, the ones missing something dimmed (`menu.all`).
// Same keys as the phone's `setting` table: `inv.<id>` = "1" in the kitchen, "0" not, absent = the item's default;
// `inv.<id>.note` = the brand or note.
import { currentLang, t } from './i18n';
import { M, drinksIn, type Drink, type Ingredient, type Profile } from './machine';
import { get, set } from './store';
import { myDrinks, toDrink } from './mine';

export const invKey = (id: string) => `inv.${id}`;
export const noteKey = (id: string) => `inv.${id}.note`;
export const ingredient = (id: string) => M.ingredients.find((i) => i.id === id)!;
export const ingName = (i: Ingredient) => t(i.name);

/** What is in the kitchen. */
export function have(): Set<string> {
  return new Set(M.ingredients.filter((i) => { const v = get(invKey(i.id)); return v == null ? i.default : v === '1'; }).map((i) => i.id));
}
export const note = (id: string) => (get(noteKey(id)) ?? '').trim() || null;
export const tick = (id: string, on: boolean) => set(invKey(id), on ? '1' : '0');
export function saveNote(id: string, text: string) {
  set(noteKey(id), text.trim());
  if (text.trim()) tick(id, true);
}

/** Needs of [d] not met by what is in the kitchen. */
export const missing = (d: Drink, h: Set<string>) => (d.needs ?? []).filter((n) => !n.some((a) => h.has(a)));

/** Every composed drink the machine can make: the owner's own, the manual's recipes, then the community's. */
export const menuDrinks = (p: Profile) => [
  ...myDrinks().filter((m) => !m.base || p.drinks.includes(m.base)).map(toDrink), ...drinksIn('recipes', p), ...drinksIn('community', p),
];

/** Every drink of this machine: one's own, the ones it makes by itself, then the recipes. */
export function allDrinks(p: Profile) {
  const composed = menuDrinks(p);
  return [...composed.filter((d) => d.mine), ...['espresso', 'cold', 'coffee', 'milk'].flatMap((c) => drinksIn(c, p)), ...composed.filter((d) => !d.mine)];
}

/** Small letters without accents, so "cafe" finds "Café au lait". */
const plain = (s: string) => s.toLowerCase().normalize('NFD').replace(/\p{M}+/gu, '');
/** The drinks with a word that starts like [query], in their name (these first) or in what goes in them. */
export function find(drinks: Drink[], query: string, name: (d: Drink) => string): Drink[] {
  const q = ` ${plain(query.trim())}`;
  const inName = (d: Drink) => ` ${plain(name(d))}`.includes(q);
  const inside = (d: Drink) => (d.needs ?? []).flat().some((i) => ` ${plain(ingName(ingredient(i)))}`.includes(q));
  return [...drinks.filter(inName), ...drinks.filter((d) => !inName(d) && inside(d))];
}

/**
 * Each single item that would bring hidden drinks onto the Menu, with those drinks, most first. Only drinks one item
 * away count; a milk need offers its first alternative (plain milk unlocks it as well as any plant milk).
 */
export function unlocks(drinks: Drink[], h: Set<string>): [Ingredient, Drink[]][] {
  const by = new Map<string, Drink[]>();
  for (const d of drinks) {
    const miss = missing(d, h);
    if (miss.length !== 1) continue;
    const id = miss[0][0];
    by.set(id, [...(by.get(id) ?? []), d]);
  }
  return [...by.entries()].map(([id, ds]) => [ingredient(id), ds] as [Ingredient, Drink[]]).sort((a, b) => b[1].length - a[1].length);
}

/** What a recipe lacks, in words: "vanilla syrup", "honey, cinnamon", "vanilla syrup + 4 more"; null when nothing. */
export function needsText(miss: string[][]): string | null {
  if (!miss.length) return null;
  // German nouns keep their capital.
  const names = miss.map((n) => ingName(ingredient(n[0]))).map((n) => (currentLang() === 'de' ? n : n.toLowerCase()));
  return names.length <= 2 ? names.join(', ') : t('menu_needs_more', names[0], names.length - 1);
}

/** Whether the Menu shows every recipe. Until it is chosen: yes while nobody has touched the inventory (9 of 42 otherwise). */
export function showAll() {
  const v = get('menu.all');
  return v == null ? M.ingredients.every((i) => get(invKey(i.id)) == null) : v === '1';
}
/** Opening the Menu settles that first choice, so ticking the first item later does not hide the other recipes. */
export function keepMenuMode() {
  if (get('menu.all') == null) set('menu.all', showAll() ? '1' : '0');
}

/**
 * The drinks by kind, inside each kind those that lack the least first. "Yours" is always there, for its "New
 * drink" cell: first with drinks of one's own, last without.
 */
export function menuGroups(drinks: Drink[], h: Set<string>): { kind: string; items: Drink[] }[] {
  const groups = Object.keys(M.menuKinds)
    .map((kind) => ({ kind, items: drinks.filter((d) => d.menuKind === kind).sort((a, b) => missing(a, h).length - missing(b, h).length) }))
    .filter((g) => g.items.length || g.kind === 'mine');
  return groups[0].items.length ? groups : [...groups.slice(1), groups[0]];
}
