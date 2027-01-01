// Tips: what the app says by itself, once, at the thing it is about. Twin: data/Tips.kt; the cases in tipvectors.json hold for both.
// Two belong to the first coffee, each in its own place. Then at most one a day, and only about something not used yet.
export const TIPS = ['start', 'grind', 'beans', 'kitchen', 'scale', 'puck', 'phone', 'filter'] as const;
export type TipId = (typeof TIPS)[number];

export interface TipFacts {
  app: 'web' | 'android';
  place: 'hand' | 'dock' | null;
  /** Shots, coffees in the list. */
  shots: number; beans: number;
  /** Used already: something ticked in My kitchen, a linked phone, a paired scale, a Gemini key, the filter's day. */
  kitchen: boolean; linked: boolean; scale: boolean; key: boolean; filter: boolean;
  mini: boolean;
  /** A store version: nothing about Gemini. */
  store: boolean;
  /** Tips already closed, the day of the last one that was not part of the first coffee, and today. */
  seen: string[]; last: number | null; today: number;
}

const RULES: Record<TipId, (f: TipFacts) => boolean> = {
  start: (f) => f.shots === 0,
  grind: (f) => f.shots === 0,
  beans: (f) => f.shots >= 1 && f.beans === 0,
  kitchen: (f) => f.shots >= 2 && !f.kitchen,
  // Bluetooth is not for the web app; a phone that joins needs one that stays by the machine, and that is the Android app.
  scale: (f) => f.app === 'android' && f.shots >= 2 && !f.scale,
  puck: (f) => !f.store && f.shots >= 3 && !f.key,
  phone: (f) => f.app === 'android' && f.place === 'dock' && f.shots >= 2 && !f.linked,
  filter: (f) => f.shots >= 5 && !f.mini && !f.filter,
};
export const firstCoffee = (id: TipId) => id === 'start' || id === 'grind';
/** The tips that may speak now, first things first: the screen shows the first whose thing is on it. */
export const due = (f: TipFacts): TipId[] => TIPS.filter((id) => !f.seen.includes(id) && (firstCoffee(id) || f.last !== f.today) && RULES[id](f));
