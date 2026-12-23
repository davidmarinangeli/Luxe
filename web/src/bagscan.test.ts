// The bag (BeanMeta + BagScanner on the phone): meta JSON, the label reader's answer checked, roast level → _h06,
// the photo-only fallback without a key, and the request itself.
import { describe, expect, it, vi } from 'vitest';
import {
  beanMeta, cleanMeta, guessRoast, metaKey, parseMeta, parseScan, readBag, bagTools, roastTemp, saveMeta, scanBag, scanBody, scanPrompt,
  scanStatusKey, textOf,
} from './bagscan';
import { addBean, beans, deleteBean, get } from './store';

const EAN = '8000070025035';
const today = new Date(2026, 11, 21);

describe('bean meta', () => {
  it('round-trips and reads what the phone writes', () => {
    const phone = '{"roaster":"Mokador","roastLevel":"dark","origin":"Brasile, India","notes":"Cacao, nocciola","photo":"bag_3.jpg"}';
    expect(parseMeta(phone)).toEqual({ roaster: 'Mokador', roastLevel: 'dark', origin: 'Brasile, India', notes: 'Cacao, nocciola', photo: 'bag_3.jpg' });
    expect(metaKey(3)).toBe('bean.meta.3');
  });

  it('cleans: trims, caps, drops blanks and unknown roast levels', () => {
    expect(cleanMeta({ roaster: '  a   b ', origin: 'x'.repeat(200), notes: '   ', roastLevel: 'burnt' as any })).toEqual({ roaster: 'a b', origin: 'x'.repeat(60) });
    expect(parseMeta('not json')).toBeNull();
    expect(parseMeta('[1]')).toBeNull();
  });

  it('is saved with the coffee and goes with it', () => {
    const id = addBean('Kiambu AA', 20_430, 'HI', []);
    expect(beans().some((b) => b.id === id)).toBe(true);
    saveMeta(id, { roaster: 'Rubra', roastLevel: 'light', photo: 'data:image/jpeg;base64,/9j/AA==' });
    expect(beanMeta(id)).toEqual({ roaster: 'Rubra', roastLevel: 'light', photo: 'data:image/jpeg;base64,/9j/AA==' });
    deleteBean(beans().find((b) => b.id === id)!);
    expect(get(metaKey(id))).toBeNull();
    expect(beanMeta(id)).toEqual({});
  });
});

describe('barcode in the meta', () => {
  it('is kept when valid, dropped when not', () => {
    expect(parseMeta(`{"roaster":"Lavazza","ean":"${EAN}"}`)).toEqual({ roaster: 'Lavazza', ean: EAN });
    expect(cleanMeta({ ean: '8000070025036' })).toEqual({});
  });
});

describe('roast level', () => {
  it('sets the temperature as the manual says: light HI, medium M, dark LO', () => {
    expect(roastTemp('light')).toBe('HI');
    expect(roastTemp('medium')).toBe('M');
    expect(roastTemp('dark')).toBe('LO');
    expect(roastTemp(null)).toBeNull();
  });

  it('reads label words', () => {
    expect(guessRoast('Medium-Dark')).toBe('dark');
    expect(guessRoast('tostatura scura')).toBe('dark');
    expect(guessRoast('Espresso roast')).toBe('dark');
    expect(guessRoast('Blonde')).toBe('light');
    expect(guessRoast('Mittel')).toBe('medium');
    expect(guessRoast('unknown')).toBeNull();
  });
});

describe('label answer', () => {
  it('parses a full answer', () => {
    expect(parseScan('{"name":"Kiambu AA","roaster":"Torrefazione Rubra","origin":"Kenya","roastLevel":"light","roastDate":"2026-12-12","notes":"Ribes, pompelmo"}', today)).toEqual({
      name: 'Kiambu AA', roaster: 'Torrefazione Rubra', origin: 'Kenya', roastLevel: 'light', roastDate: '2026-12-12', notes: 'Ribes, pompelmo',
    });
  });

  it('keeps a partial answer', () => {
    const r = parseScan('```json\n{"name":"Super Crema","roaster":"Lavazza","origin":null,"roastLevel":null,"roastDate":null,"notes":null}\n```', today)!;
    expect(r.name).toBe('Super Crema');
    expect(r.roaster).toBe('Lavazza');
    expect(r.roastLevel).toBeNull();
    expect(parseScan('{"roastDate":"2026-11-30"}', today)!.roastDate).toBe('2026-11-30');
  });

  it('drops odd fields one by one', () => {
    const r = parseScan(`{"name":"${'N'.repeat(80)}","roaster":"null","roastLevel":"extra","roastDate":"2027-03-01","notes":"-"}`, today)!;
    expect(r.name!.length).toBe(32);
    expect(r.roaster).toBeNull();
    expect(r.roastLevel).toBeNull();
    expect(r.roastDate).toBeNull(); // in the future: a best-before date
    expect(r.notes).toBeNull();
    expect(parseScan('{"name":"x","roastDate":"2023-01-10"}', today)!.roastDate).toBeNull();
    expect(parseScan('{"name":"x","roastDate":"12/12/2026"}', today)!.roastDate).toBeNull();
    expect(parseScan('{"name":"x","roastDate":"2026-02-30"}', today)!.roastDate).toBeNull();
  });

  it('refuses an invalid or empty answer', () => {
    expect(parseScan('', today)).toBeNull();
    expect(parseScan(null, today)).toBeNull();
    expect(parseScan("Sorry, I can't read this label.", today)).toBeNull();
    expect(parseScan('["light"]', today)).toBeNull();
    expect(parseScan('{"name":null,"roaster":null,"origin":null,"roastLevel":null,"roastDate":null,"notes":null}', today)).toBeNull();
  });
});

describe('request', () => {
  it('asks for the schema in the active language', () => {
    expect(scanPrompt('de', today)).toContain('German');
    expect(scanPrompt('it', today)).toContain('2026-12-21');
    const b = JSON.parse(scanBody('AAAA', 'fr', today));
    expect(b.generationConfig.response_mime_type).toBe('application/json');
    expect(b.generationConfig.response_schema.required).toHaveLength(6);
    expect(b.generationConfig.response_schema.properties.roastLevel.enum).toEqual(['light', 'medium', 'dark']);
    expect(b.contents[0].parts[1].inline_data.mime_type).toBe('image/jpeg');
    expect(textOf({ candidates: [{ content: { parts: [{ text: 'thinking', thought: true }, { text: '{"name":"A"}' }] } }] })).toBe('{"name":"A"}');
  });

  const answer = (status: number, text = '') =>
    ({ status, json: async () => ({ candidates: [{ content: { parts: [{ text }] } }] }) }) as Response;

  it('reads the first model that answers; stops on a bad key', async () => {
    const ok = vi.fn().mockResolvedValueOnce(answer(503)).mockResolvedValueOnce(answer(200, '{"name":"Kiambu","roastLevel":"light"}'));
    const r = await scanBag(new Blob([new Uint8Array([1, 2])]), 'k', 'en', today, ok as any, 0);
    expect(r).toEqual({ scan: expect.objectContaining({ name: 'Kiambu', roastLevel: 'light' }), failure: null });
    expect(ok).toHaveBeenCalledTimes(2);
    const bad = vi.fn().mockResolvedValue(answer(403));
    expect(await scanBag(new Blob([]), 'k', 'en', today, bad as any, 0)).toEqual({ scan: null, failure: 'key' });
    expect(bad).toHaveBeenCalledTimes(1);
    const empty = vi.fn().mockResolvedValue(answer(200, '{"name":null}'));
    expect((await scanBag(new Blob([]), 'k', 'en', today, empty as any, 0)).failure).toBe('unreadable');
    const busy = vi.fn().mockResolvedValue(answer(429));
    expect((await scanBag(new Blob([]), 'k', 'en', today, busy as any, 0)).failure).toBe('limit');
    expect(busy).toHaveBeenCalledTimes(6); // three models, two rounds
  });
});

const LABEL = { name: 'A', roaster: null, origin: null, roastLevel: 'dark' as const, roastDate: null, notes: null };
const DB = { name: 'Qualità Oro', roaster: 'Lavazza', origin: 'Honduras', roastLevel: null, roastDate: null, notes: '100% Arabica' };

describe('one photo, label or barcode', () => {
  const tools = (o: Partial<typeof bagTools> = {}): typeof bagTools => ({
    scan: vi.fn().mockResolvedValue({ scan: null, failure: 'unreadable' }),
    shrink: async (_: Blob, max: number) => new Blob([new Uint8Array([max % 256, 1, 2])]),
    code: vi.fn().mockResolvedValue(null),
    lookup: vi.fn().mockResolvedValue({ product: { scan: DB, image: null }, reached: true }),
    picture: vi.fn().mockResolvedValue(null),
    ...o,
  });

  it('keeps only the photo without a key or a barcode, and asks nobody', async () => {
    const tl = tools();
    const r = await readBag(new Blob([]), null, undefined, tl);
    expect(r).toMatchObject({ noKey: true, scan: null, ean: null });
    expect(r.thumb.startsWith('data:image/jpeg;base64,')).toBe(true);
    expect(tl.scan).not.toHaveBeenCalled();
    expect(tl.lookup).not.toHaveBeenCalled();
    expect(scanStatusKey(r)).toBe('scan_no_key');
  });

  it('reads the label with a key', async () => {
    const tl = tools({ scan: vi.fn().mockResolvedValue({ scan: LABEL, failure: null }) });
    const r = await readBag(new Blob([]), 'k', undefined, tl);
    expect(tl.scan).toHaveBeenCalledTimes(1);
    expect(r.scan!.roastLevel).toBe('dark');
    expect(scanStatusKey(r)).toBe('scan_done');
    expect(scanStatusKey({ ...r, scan: null, failure: 'busy' })).toBe('scan_fail_busy');
    expect(scanStatusKey({ busy: true, thumb: 'x' })).toBe('scan_reading');
  });

  it('fills from the barcode without a key, with the database picture as the badge', async () => {
    const tl = tools({
      code: vi.fn().mockResolvedValue(EAN),
      lookup: vi.fn().mockResolvedValue({ product: { scan: DB, image: 'https://images.openfoodfacts.org/f.jpg' }, reached: true }),
      picture: vi.fn().mockResolvedValue(new Blob([new Uint8Array([9])])),
    });
    const plain = await readBag(new Blob([]), null, undefined, tools({ code: tl.code }));
    const r = await readBag(new Blob([]), null, undefined, tl);
    expect(r).toMatchObject({ scan: DB, ean: EAN, code: 'found' });
    expect(tl.picture).toHaveBeenCalledWith('https://images.openfoodfacts.org/f.jpg');
    expect(plain.thumb.startsWith('data:image/jpeg')).toBe(true); // no picture: the owner's photo stays
    expect(scanStatusKey(r)).toBe('scan_code_found');
  });

  it('lets the label win and the database fill the rest', async () => {
    const r = await readBag(new Blob([]), 'k', undefined, tools({ code: vi.fn().mockResolvedValue(EAN), scan: vi.fn().mockResolvedValue({ scan: LABEL, failure: null }) }));
    expect(r.scan).toEqual({ ...DB, name: 'A', roastLevel: 'dark' });
  });

  it('says when the code is not in the database or the database is away', async () => {
    const at = async (reached: boolean) => readBag(new Blob([]), 'k', undefined, tools({ code: vi.fn().mockResolvedValue(EAN), lookup: vi.fn().mockResolvedValue({ product: null, reached }) }));
    expect(scanStatusKey(await at(true))).toBe('scan_code_unknown');
    expect(scanStatusKey(await at(false))).toBe('scan_code_offline');
    expect((await at(true)).ean).toBe(EAN); // kept: the next bag is recognised
  });

  it('recognises a coffee of the owner and asks nobody', async () => {
    const tl = tools({ code: vi.fn().mockResolvedValue(EAN) });
    const r = await readBag(new Blob([]), 'k', (e) => (e === EAN ? 7 : null), tl);
    expect(r.known).toBe(7);
    expect(tl.lookup).not.toHaveBeenCalled();
    expect(tl.scan).not.toHaveBeenCalled();
    expect(scanStatusKey(r)).toBe('scan_known');
  });
});
