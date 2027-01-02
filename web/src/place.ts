// Where Luxe lives (AppPrefs.PLACE on the phone): "hand" = someone's own phone, "dock" = a spare one that stays by the machine.
// Not set = someone from before the question: nothing changes for them.
import { DOCK_KEEP_ON, DOCK_SHELF } from './dock';
import { get, set } from './store';

export type Place = 'hand' | 'dock';
export const PLACE = 'app.place';
export const placeOf = (): Place | null => { const v = get(PLACE); return v === 'hand' || v === 'dock' ? v : null; };
/** The answer, with what follows from it: by the machine the screen stays on and shows the clock. */
export function setPlace(p: Place) {
  set(PLACE, p);
  set(DOCK_SHELF, p === 'dock' ? 'on' : 'off');
  set(DOCK_KEEP_ON, p === 'dock' ? 'on' : 'off');
}
