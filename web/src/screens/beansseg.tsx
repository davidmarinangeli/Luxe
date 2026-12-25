import type { Go } from '../nav';
/** The shots live with the coffee they were made from. */
export const BeansSeg = ({ on, go }: { on: 'beans' | 'log'; go: Go }) => (
  <div class="beans-seg"><div class="seg2">
    <button class={on === 'beans' ? 'on' : ''} onClick={() => go({ name: 'beans' }, true)}>Coffee</button>
    <button class={on === 'log' ? 'on' : ''} onClick={() => go({ name: 'log' }, true)}>Shots</button>
  </div></div>
);
