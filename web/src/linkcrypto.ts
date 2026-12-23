// What keeps the relay blind (LinkCrypto.kt on the phone, shared vectors in linkvectors.json). See docs/linked-phones.md.

export type Bytes = Uint8Array<ArrayBuffer>;
export const enc = (s: string): Bytes => new TextEncoder().encode(s) as Bytes;
export const dec = (b: BufferSource) => new TextDecoder('utf-8', { fatal: true }).decode(b);
export const random = (n: number): Bytes => crypto.getRandomValues(new Uint8Array(n));
export function b64(bytes: Uint8Array): string {
  let s = '';
  for (const b of bytes) s += String.fromCharCode(b);
  return btoa(s).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}
export const unb64 = (t: string): Bytes => {
  const bin = atob(t.replace(/-/g, '+').replace(/_/g, '/'));
  return Uint8Array.from(bin, (c) => c.charCodeAt(0));
};
export const concat = (...parts: Uint8Array[]): Bytes => {
  const out = new Uint8Array(parts.reduce((n, p) => n + p.length, 0));
  let at = 0;
  for (const p of parts) { out.set(p, at); at += p.length; }
  return out;
};

const mac = async (key: Bytes, data: Bytes): Promise<Bytes> =>
  new Uint8Array(await crypto.subtle.sign('HMAC', await crypto.subtle.importKey('raw', key, { name: 'HMAC', hash: 'SHA-256' }, false, ['sign']), data));
const hkdf = async (secret: Bytes, info: Bytes, length = 32): Promise<Bytes> =>
  new Uint8Array(await crypto.subtle.deriveBits({ name: 'HKDF', hash: 'SHA-256', salt: new Uint8Array(0), info }, await crypto.subtle.importKey('raw', secret, 'HKDF', false, ['deriveBits']), length * 8));
const aes = (key: Bytes) => crypto.subtle.importKey('raw', key, 'AES-GCM', false, ['encrypt', 'decrypt']);

/** AES-256-GCM: iv (12) then text and tag, bound to [label] so a row cannot be passed off as another. */
export async function seal(key: Bytes, label: string, plain: string, iv: Bytes = random(12)): Promise<string> {
  const ct = await crypto.subtle.encrypt({ name: 'AES-GCM', iv, additionalData: enc(label) }, await aes(key), enc(plain));
  return b64(concat(iv, new Uint8Array(ct)));
}
export async function open(key: Bytes, label: string, sealed: string): Promise<string> {
  const b = unb64(sealed);
  return dec(await crypto.subtle.decrypt({ name: 'AES-GCM', iv: b.slice(0, 12), additionalData: enc(label) }, await aes(key), b.slice(12)));
}

/** The two keys a room's 32-byte secret gives: one for the text, one that turns a setting's name into a row id. */
export interface RoomKeys { text: Bytes; ids: Bytes }
export const roomKeys = async (secret: Bytes): Promise<RoomKeys> =>
  ({ text: await hkdf(secret, enc('luxe-room-text')), ids: await hkdf(secret, enc('luxe-room-ids')) });
export const rowId = async (k: RoomKeys, name: string) => b64((await mac(k.ids, enc(name))).slice(0, 16));

// ----- what the pairing QR carries: version, room, secret, one-time invite -----
export interface Invite { room: string; secret: Bytes; invite: string }
export const packInvite = (i: Invite) => b64(concat(new Uint8Array([1]), unb64(i.room), i.secret, unb64(i.invite)));
export function readInvite(code: string): Invite | null {
  try {
    const b = unb64(code);
    return b.length === 65 && b[0] === 1 ? { room: b64(b.slice(1, 17)), secret: b.slice(17, 49), invite: b64(b.slice(49)) } : null;
  } catch { return null; }
}

// ----- the typed code: 8 characters prove both sides to each other over a fresh key exchange -----
export const CODE_CHARS = '23456789ABCDEFGHJKMNPQRSTUVWXYZ';
export const cleanCode = (t: string) => t.toUpperCase().replace(/[^A-Z0-9]/g, '').slice(0, 8);
const ROUNDS = 300_000;
export async function stretch(code: string, rounds = ROUNDS): Promise<{ key: Bytes; slot: string }> {
  const k = await crypto.subtle.importKey('raw', enc(code), 'PBKDF2', false, ['deriveBits']);
  const key = new Uint8Array(await crypto.subtle.deriveBits({ name: 'PBKDF2', hash: 'SHA-256', salt: enc('luxe-pair-v1'), iterations: rounds }, k, 256));
  return { key, slot: b64((await mac(key, enc('slot'))).slice(0, 16)) };
}
export interface Shared { proof: string; box: Bytes }
/** Both sides' keys: the exchange's secret and the stretched code, tied to the two public keys. */
export async function agree(exchange: Bytes, code: Bytes, dockPub: Bytes, phonePub: Bytes): Promise<Shared> {
  const k = await hkdf(concat(exchange, code), concat(enc('luxe-pair-v1'), dockPub, phonePub), 64);
  return { proof: b64(await mac(k.slice(0, 32), enc('phone'))), box: k.slice(32) };
}
export async function phoneSide(code: Bytes, dockPub: string): Promise<Shared & { pub: string }> {
  const alg = { name: 'ECDH', namedCurve: 'P-256' };
  const mine = await crypto.subtle.generateKey(alg, false, ['deriveBits']);
  const pub = new Uint8Array(await crypto.subtle.exportKey('raw', mine.publicKey));
  const theirs = unb64(dockPub);
  const x = await crypto.subtle.deriveBits({ name: 'ECDH', public: await crypto.subtle.importKey('raw', theirs, alg, false, []) }, mine.privateKey, 256);
  return { ...(await agree(new Uint8Array(x), code, theirs, pub)), pub: b64(pub) };
}
