import data from './gen/machine.json';

/** Written from the Android app's MachineFacts / CommunityAdvice / MachineProfile (WebDataExport). */
export interface Drink {
  id: string; name: string; category: string; kind: string;
  basket?: string; doseG?: number; outputMl?: Record<string, number>;
  defaultStrength: number; tempControl: boolean; froth?: string;
  recipe?: { base: string; milkMl?: number; froth: string; creamMl?: number };
  community?: { base?: string; milkMl?: number; tag?: string; source?: string; url?: string };
  /** The Menu (Pantry on the phone): kind of drink, where it comes from, what it needs (each need: any of these). */
  menuKind?: string; source?: string; needs?: string[][];
}
export interface Ingredient { id: string; name: string; shelf: string; default: boolean }
export interface Profile { drinks: string[]; singleBasket: boolean; integratedTamper: boolean; jugMinMl: number; jugMaxMl: number }
export interface Model { id: string; code: string; name: string; short: string; summary: string }

export const M = data as unknown as {
  grind: { finest: number; coarsest: number };
  baskets: Record<string, { name: string; short: string }>;
  froths: Record<string, string>;
  categories: Record<string, string>;
  models: Model[];
  drinks: Drink[];
  profiles: Record<string, Profile>;
  community: { shotMinS: number; shotMaxS: number };
  beanFreshDays: number;
  ingredients: Ingredient[];
  shelves: Record<string, string>;
  menuKinds: Record<string, string>;
  sources: Record<string, string>;
};

export const drinkById = (id?: string | null) => M.drinks.find((d) => d.id === id);
export const profileOf = (model: string, region: string): Profile => M.profiles[`${model}-${region}`] ?? M.profiles['es601-eu'];

/** Categories in the phone app's order, without "Mine" (custom drinks come later on the web). */
export const CATEGORIES = ['espresso', 'coffee', 'milk', 'cold', 'recipes', 'community'];

export function drinksIn(category: string, p: Profile): Drink[] {
  return M.drinks.filter((d) => d.category === category && p.drinks.includes(d.id));
}

export const hasBrewGuide = (d: Drink) => ['espresso', 'americano', 'cold_pressed'].includes(d.kind);
