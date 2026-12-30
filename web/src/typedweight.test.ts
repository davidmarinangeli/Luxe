import { describe, expect, it } from 'vitest';
import { parseWeight } from './typedweight';

describe('parseWeight', () => {
  it('reads a dot or a comma, and rounds to one decimal', () => {
    expect(['36', '36.4', '36,4', ' 18.25 ', '36.', '.5', '250'].map(parseWeight)).toEqual([36, 36.4, 36.4, 18.3, 36, 0.5, 250]);
  });
  it('is null while there is no weight', () => {
    expect(['', '.', '0', '0,0', '-5', 'abc', '3.4.5', '1000', '36 g'].map(parseWeight)).toEqual(Array(9).fill(null));
  });
});
