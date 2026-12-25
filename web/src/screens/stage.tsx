// The machine's brew group with the drink standing on its shelf: the picture is the 3D machine, the drink is drawn
// from its layers, so any recipe (custom ones too) stands in the same light.
import { DrinkGlass, glassOf } from '../glass';
import type { Drink } from '../machine';
import { useDock } from '../ui';
import { hasMilk } from '../mine';

export const art = (n: string) => `./art/${n}`;

export function Stage({ d, fills, glowAt, stream, children }: { d: Drink; fills?: number[]; glowAt?: number; stream?: boolean; children?: preact.ComponentChildren }) {
  const o = useDock() ? 'l' : 'p';
  const spec = glassOf(d);
  const coffee = stream ?? !fills;
  void hasMilk;
  return (
    <div class={`stage ${o} ${!fills && spec.layers.length > 2 ? 'brief' : ''}`}>
      <div class="stage-in">
        <img src={art(`stage_${o}.jpg`)} alt="" />
        {coffee && d.kind !== 'froth' && !/matcha_(cloud|hot|iced)|cocoa|london/.test(d.id) ? <><i class="stream a" /><i class="stream b" /></> : null}
        <span class="stage-cup" style={{ '--gw': spec.w, '--gh': spec.h } as any}><DrinkGlass spec={spec} scale={1} fills={fills} glowAt={glowAt} live /></span>
        {children}
      </div>
    </div>
  );
}
