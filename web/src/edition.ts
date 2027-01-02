import { withGemini } from './shell';
/** A store's own edition: no Gemini in it, so nothing may mention the puck photo or a key. Android's twin is STORE in data/Tips.kt. */
export const STORE = !withGemini;
