// The bag's barcode: read off a picture, looked up in Open Food Facts. The answers and what becomes of them are shared
// with the phone's BagCodeTest (app/src/test/resources/openfoodfacts.json).
import { describe, expect, it, vi } from 'vitest';
import cases from '../../app/src/test/resources/openfoodfacts.json';
import { decodeGrey, lookup, normaliseEan, parseProduct, productUrl, species, tidyName } from './bagcode';

const EAN = '8000070025035';

/** An EAN-13 drawn as grey pixels: `mod` px per module, a quiet zone all around. */
function draw(code: string, mod = 3, h = 120) {
  const L = ['0001101', '0011001', '0010011', '0111101', '0100011', '0110001', '0101111', '0111011', '0110111', '0001011'];
  const par = ['LLLLLL', 'LLGLGG', 'LLGGLG', 'LLGGGL', 'LGLLGG', 'LGGLLG', 'LGGGLL', 'LGLGLG', 'LGLGGL', 'LGGLGL'][Number(code[0])];
  const inv = (s: string) => [...s].map((b) => (b === '1' ? '0' : '1')).join('');
  const rev = (s: string) => [...s].reverse().join('');
  const left = [...code.slice(1, 7)].map((d, i) => (par[i] === 'L' ? L[+d] : rev(inv(L[+d])))).join('');
  const right = [...code.slice(7)].map((d) => inv(L[+d])).join('');
  const bits = `${'0'.repeat(12)}101${left}01010${right}101${'0'.repeat(12)}`;
  const w = bits.length * mod;
  const px = new Uint8ClampedArray(w * h).fill(230);
  for (let y = 15; y < h - 15; y++) for (let x = 0; x < w; x++) if (bits[Math.floor(x / mod)] === '1') px[y * w + x] = 30;
  return { px, w, h };
}

describe('barcode', () => {
  it('checks the digit and gives UPC-A its leading zero', () => {
    expect(normaliseEan(EAN)).toBe(EAN);
    expect(normaliseEan('8000070025036')).toBeNull();
    expect(normaliseEan('762111206718')).toBe('0762111206718');
    expect(normaliseEan('96385074')).toBe('96385074');
    expect(normaliseEan('abc')).toBeNull();
    expect(normaliseEan(null)).toBeNull();
  });

  it('is read off a picture; a picture without one gives nothing', async () => {
    const { px, w, h } = draw(EAN);
    expect(await decodeGrey(px, w, h)).toBe(EAN);
    expect(await decodeGrey(new Uint8ClampedArray(300 * 200).fill(120), 300, 200)).toBeNull();
  });
});

describe('Open Food Facts', () => {
  for (const c of cases as any[]) {
    it(c.why, () => {
      const p = parseProduct(c.answer, c.lang);
      expect(p?.scan ?? null).toEqual(c.scan && { ...c.scan, roastDate: null });
      if (c.scan) expect(p!.image != null).toBe(c.image);
    });
  }

  it('tells an unknown coffee from a database that does not answer', async () => {
    const at = (status: number) => vi.fn().mockResolvedValue({ status, json: async () => cases[0].answer }) as any;
    expect((await lookup(EAN, 'it', at(200))).product!.scan.name).toBe('Qualità Oro');
    expect(await lookup(EAN, 'it', at(404))).toEqual({ product: null, reached: true });
    expect(await lookup(EAN, 'it', at(503))).toEqual({ product: null, reached: false });
    expect(await lookup(EAN, 'it', vi.fn().mockRejectedValue(new TypeError('offline')) as any)).toEqual({ product: null, reached: false });
    expect(productUrl(EAN, 'it')).toContain(`/api/v2/product/${EAN}.json?`);
  });

  it('tidies names and shares', () => {
    expect(tidyName('Illycaffè classico', 'Illy')).toBe('Illycaffè classico');
    expect(tidyName('Crema e Aroma, 1 kg', 'Lavazza')).toBe('Crema e Aroma');
    expect(tidyName('Café grain Costa Rica, Finca Paritilla', '')).toBe('Café grain Costa Rica, Finca');
    expect(species('Arabica 80%, 20% Robusta')).toBe('80% Arabica, 20% Robusta');
    expect(species('90% arabica 40% robusta')).toBeNull();
    expect(species('café')).toBeNull();
  });
});
