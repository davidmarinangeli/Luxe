// The barcode on a coffee bag: the web side of data/BagCode.kt, same rules. The photo is searched for an EAN/UPC here
// in the page (ZXing, loaded only when a bag is scanned: Safari has no BarcodeDetector); a code found is looked up in
// Open Food Facts, no key needed. It fills gaps beside the label read by Gemini, never replaces it.
import { NAME_MAX, parseScan, type BagScan } from './bagscan';

/** Handheld shots are seldom level, and a bag's code may be printed sideways. */
const TURNS = [0, 90, 15, -15, 105, 75, 45, -45];

/** UPC-A is an EAN-13 with a leading zero: one spelling, so the same bag always matches. Null for a bad check digit. */
export function normaliseEan(code: unknown): string | null {
  if (typeof code !== 'string') return null;
  const t = code.trim();
  const c = t.length === 12 ? `0${t}` : t;
  if (!/^(\d{8}|\d{13})$/.test(c)) return null;
  const sum = [...c.slice(0, -1)].reverse().reduce((s, d, i) => s + Number(d) * (i % 2 ? 1 : 3), 0);
  return (10 - (sum % 10)) % 10 === Number(c.at(-1)) ? c : null;
}

/** The EAN/UPC in a grey picture (one byte per pixel), or null. */
export async function decodeGrey(grey: Uint8ClampedArray, w: number, h: number): Promise<string | null> {
  const [{ default: Reader }, { default: Bitmap }, { default: Binarizer }, { default: Source }, { default: Hint }, { default: Format }] = await Promise.all([
    import('@zxing/library/esm/core/oned/MultiFormatUPCEANReader'),
    import('@zxing/library/esm/core/BinaryBitmap'),
    import('@zxing/library/esm/core/common/HybridBinarizer'),
    import('@zxing/library/esm/core/RGBLuminanceSource'),
    import('@zxing/library/esm/core/DecodeHintType'),
    import('@zxing/library/esm/core/BarcodeFormat'),
  ]);
  const hints = new Map<any, any>([[Hint.TRY_HARDER, true], [Hint.POSSIBLE_FORMATS, [Format.EAN_13, Format.UPC_A, Format.EAN_8]]]);
  try {
    return normaliseEan(new Reader(hints).decode(new Bitmap(new Binarizer(new Source(grey, w, h))), hints).getText());
  } catch { return null; }
}

/** The barcode in a photo, tried at a few angles. */
export async function readCode(photo: Blob): Promise<string | null> {
  const img = await createImageBitmap(photo);
  const c = document.createElement('canvas');
  const x = c.getContext('2d', { willReadFrequently: true })!;
  for (const deg of TURNS) {
    const a = (deg * Math.PI) / 180, cos = Math.abs(Math.cos(a)), sin = Math.abs(Math.sin(a));
    c.width = Math.round(img.width * cos + img.height * sin);
    c.height = Math.round(img.width * sin + img.height * cos);
    x.fillStyle = '#fff';
    x.fillRect(0, 0, c.width, c.height);
    x.translate(c.width / 2, c.height / 2);
    x.rotate(a);
    x.drawImage(img, -img.width / 2, -img.height / 2);
    const px = x.getImageData(0, 0, c.width, c.height).data;
    const grey = new Uint8ClampedArray(c.width * c.height);
    for (let i = 0, j = 0; i < grey.length; i++, j += 4) grey[i] = (px[j] + 2 * px[j + 1] + px[j + 2]) >> 2;
    const code = await decodeGrey(grey, c.width, c.height);
    if (code) return code;
  }
  return null;
}

const COFFEE = /coffee|caff|café|cafe|kaffee|koffie|káva|kava|arabi[ck]a|robusta/i;
const SIZE = /[\s,·\-–]*\b\d+([.,]\d+)?\s?(kg|g|gr|gramm|grammes?|grammi|oz|lbs?)\b\.?/gi;
const SPECIES = /(\d{1,3})\s?%\s?(?:de\s|di\s|café\s|caffè\s|pur\s)?(arabi[ck]a|robusta)|(arabi[ck]a|robusta)\s?:?\s?(\d{1,3})\s?%/gi;
/** Only words that name a roast: "espresso" or "forte" in a product's name says how to brew it, not how dark it is. */
const ROASTS: [string, RegExp][] = [
  ['dark', /dark roast|tostatura scura|dunkle röstung|dunkel geröstet|torréfaction foncée|tueste oscuro|torra escura|tmavé pražení/i],
  ['medium', /medium roast|tostatura media|mittlere röstung|torréfaction moyenne|tueste medio|torra média|střední pražení/i],
  ['light', /light roast|blonde roast|tostatura chiara|helle röstung|hell geröstet|torréfaction claire|tueste claro|torra clara|světlé pražení/i],
];

/** Where the beans grew: "Italy, Non European Union" (where they were roasted, what the law asks for) is no origin. */
const NOT_GROWN = /union|europ|\bnon\b|\beu\b|\bue\b|unspecified|unknown|ital|german|deutschland|allemagne|france|frankreich|francia/i;
export const growers = (origins: string): string | null =>
  origins.split(',').map((o) => o.trim()).filter((o) => o && !NOT_GROWN.test(o)).join(', ') || null;

/** "Lavazza Qualità Oro 1000 g" beside the brand Lavazza is "Qualità Oro". */
export function tidyName(name: string, brand: string): string {
  const short = name.replace(SIZE, '').trim();
  const next = short[brand.length];
  const bare = brand && short.toLowerCase().startsWith(brand.toLowerCase()) && !(next && /[\p{L}\p{N}]/u.test(next))
    ? short.slice(brand.length).replace(/^[\s\-–,:·]+|[\s\-–,:·]+$/g, '') : short;
  // A long name ends at a word, not in the middle of one.
  const whole = bare || short;
  if (whole.length <= NAME_MAX) return whole;
  const cut = whole.slice(0, NAME_MAX + 1), sp = cut.lastIndexOf(' ');
  return (sp > 0 ? cut.slice(0, sp) : cut.slice(0, NAME_MAX)).replace(/[\s,\-–:]+$/, '');
}

/** "80% Arabica, 20% Robusta" when the pack states the shares. */
export function species(text: string): string | null {
  const by = new Map<string, number>();
  for (const m of text.matchAll(SPECIES)) {
    const n = Number(m[1] ?? m[4]), kind = /^r/i.test(m[2] ?? m[3]) ? 'Robusta' : 'Arabica';
    if (n >= 1 && n <= 100 && !by.has(kind)) by.set(kind, n);
  }
  const all = [...by];
  return all.length && all.reduce((s, [, n]) => s + n, 0) <= 100 ? all.map(([k, n]) => `${n}% ${k}`).join(', ') : null;
}

export interface Product { scan: BagScan; image: string | null }
/** `product` null with `reached` true: the database does not have this coffee. */
export interface Lookup { product: Product | null; reached: boolean }

/** The API's answer; null when it is no coffee, or holds nothing the editor can use. */
export function parseProduct(j: any, lang: string): Product | null {
  const p = j?.product;
  if (!p || typeof p !== 'object') return null;
  const str = (k: string) => (typeof p[k] === 'string' ? p[k].trim() : '');
  const name = str(`product_name_${lang}`) || str('product_name');
  const text = [name, str('labels'), str('ingredients_text')].join(' · ');
  const cats: string[] = Array.isArray(p.categories_tags) ? p.categories_tags.map(String) : [];
  if (!cats.some((c) => c.includes('coffee')) && !COFFEE.test(text)) return null;
  const brand = str('brands').split(',')[0].trim();
  const scan = parseScan(JSON.stringify({
    name: tidyName(name, brand) || null, roaster: brand || null, origin: growers(str('origins')),
    roastLevel: ROASTS.find(([, r]) => r.test(text))?.[0] ?? null, roastDate: null, notes: species(text),
  }));
  if (!scan) return null;
  const image = str('image_front_url');
  return { scan, image: image.startsWith('https://images.openfoodfacts.org/') ? image : null };
}

export const productUrl = (ean: string, lang: string) =>
  `https://world.openfoodfacts.org/api/v2/product/${ean}.json?lc=${lang}&fields=` +
  `product_name,product_name_${lang},brands,origins,labels,ingredients_text,categories_tags,image_front_url`;

const timed = async (f: typeof fetch, url: string) => {
  const ac = new AbortController();
  const timer = setTimeout(() => ac.abort(), 8000);
  try { return await f(url, { signal: ac.signal }); } finally { clearTimeout(timer); }
};

/** Only the barcode and the language leave the page. */
export async function lookup(ean: string, lang: string, f: typeof fetch = fetch): Promise<Lookup> {
  try {
    const r = await timed(f, productUrl(ean, lang));
    if (r.status === 200) return { product: parseProduct(await r.json(), lang), reached: true };
    return { product: null, reached: r.status === 404 };
  } catch { return { product: null, reached: false }; }
}

/** The product's front picture; null when it cannot be had (the owner's own photo stays). */
export async function picture(url: string, f: typeof fetch = fetch): Promise<Blob | null> {
  try {
    const r = await timed(f, url);
    return r.ok ? await r.blob() : null;
  } catch { return null; }
}

/** The label in the photo is this very bag, so it wins; the database fills what the label did not give. */
export function mergeScan(label: BagScan | null, db: BagScan | null): BagScan | null {
  if (!label || !db) return label ?? db;
  return {
    name: label.name ?? db.name, roaster: label.roaster ?? db.roaster, origin: label.origin ?? db.origin,
    roastLevel: label.roastLevel ?? db.roastLevel, roastDate: label.roastDate, notes: label.notes ?? db.notes,
  };
}
