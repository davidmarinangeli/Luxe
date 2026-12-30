// A weight typed into the timer's field: up to 999.9 g with one decimal, dot or comma (TypedWeight.kt is the phone's keypad).

/** Grams, or null while the text is not a weight. */
export function parseWeight(text: string): number | null {
  const m = /^(\d{0,3})(?:[.,](\d*))?$/.exec(text.trim());
  if (!m) return null;
  const v = Math.round(Number(`${m[1] || 0}.${m[2] || 0}`) * 10) / 10;
  return v > 0 ? v : null;
}
