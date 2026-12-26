// Talks to a running relay (npm run dev): node test.mjs [url]
import assert from 'node:assert/strict';
import { randomBytes } from 'node:crypto';
const url = process.argv[2] ?? 'http://localhost:8799';
const rnd = () => randomBytes(16).toString('base64url');
const post = async (path, body = {}, auth) => {
  const r = await fetch(`${url}/v1/${path}`, { method: 'POST', body: typeof body === 'string' ? body : JSON.stringify(body), headers: auth ? { Authorization: `Bearer ${auth}` } : {} });
  return [r.status, await r.json()];
};
const ok = async (...a) => { const [s, b] = await post(...a); assert.equal(s, 200, JSON.stringify(b)); return b; };
const no = async (status, ...a) => { const [s, b] = await post(...a); assert.equal(s, status, JSON.stringify(b)); };

const room = `room/${rnd()}`, dock = [rnd(), rnd()], phone = [rnd(), rnd()], d = dock.join('.'), p = phone.join('.');
await no(410, `${room}/sync`, { since: 0, push: [] }, d);
await ok(`${room}/create`, { device: dock[0], secret: dock[1], name: 'ZG9jaw' });
await no(409, `${room}/create`, { device: phone[0], secret: phone[1], name: 'eA' });
const invite = rnd(), join = { device: phone[0], secret: phone[1], name: 'cGhvbmU', invite };
await no(403, `${room}/join`, join);
await ok(`${room}/invite`, { invite }, d);
await ok(`${room}/join`, join);
await ok(`${room}/join`, join); // retried by the same phone
await no(403, `${room}/join`, { ...join, device: rnd() }); // an invite works once
await no(409, `${room}/join`, { ...join, secret: rnd() });
await no(410, `${room}/sync`, { since: 0, push: [] }, `${phone[0]}.${rnd()}`);
await no(403, `${room}/invite`, { invite: rnd() }, p);
await no(403, `${room}/remove`, { device: dock[0] }, p);

const a = rnd();
let r = await ok(`${room}/sync`, { since: 0, push: [{ id: a, base: 0, blob: 'b25l' }] }, d);
assert.deepEqual([r.rev, r.done, r.items, r.devices.length], [1, [{ id: a, rev: 1 }], [], 2]);
r = await ok(`${room}/sync`, { since: 0, push: [{ id: a, base: 0, blob: 'dHdv' }] }, p); // did not know the dock's row
assert.deepEqual([r.done, r.items], [[], [{ id: a, rev: 1, blob: 'b25l' }]]);
r = await ok(`${room}/sync`, { since: 1, push: [{ id: a, base: 0, blob: 'dHdv' }] }, p); // stale row comes back even when already past it
assert.deepEqual(r.items.map((i) => i.blob), ['b25l']);
r = await ok(`${room}/sync`, { since: 1, push: [{ id: a, base: 1, blob: 'dHdv' }] }, p);
assert.deepEqual([r.rev, r.done], [2, [{ id: a, rev: 2 }]]);
r = await ok(`${room}/sync`, { since: 1, push: [] }, d);
assert.deepEqual(r.items, [{ id: a, rev: 2, blob: 'dHdv' }]);
await no(400, `${room}/sync`, { since: -1, push: [] }, d);
await no(400, `${room}/sync`, { since: 0, push: [{ id: a, base: 2, blob: 'not base64!' }] }, d);
await no(400, `${room}/sync`, 'nonsense', d);
await ok(`${room}/remove`, { device: dock[0] }, d);
assert.equal((await ok(`${room}/sync`, { since: 2, push: [] }, d)).devices.length, 2); // the dock cannot drop itself
await ok(`${room}/remove`, { device: phone[0] }, d);
await no(410, `${room}/sync`, { since: 0, push: [] }, p);

const pair = `pair/${rnd()}`, mine = rnd();
await no(404, `${pair}/look`);
await ok(`${pair}/create`, { pub: 'cHVi' }, mine);
await no(409, `${pair}/create`, { pub: 'cHVi' }, rnd());
assert.equal((await ok(`${pair}/look`)).pub, 'cHVi');
await no(403, `${pair}/state`, {}, rnd());
await ok(`${pair}/claim`, { pub: 'cDI', proof: 'cHJvb2Y' });
await no(409, `${pair}/claim`, { pub: 'cDM', proof: 'cHJvb2Y' });
assert.deepEqual((await ok(`${pair}/state`, {}, mine)).claim, { pub: 'cDI', proof: 'cHJvb2Y' });
assert.equal((await ok(`${pair}/box`)).box, null);
await ok(`${pair}/answer`, { box: 'Ym94' }, mine);
assert.equal((await ok(`${pair}/box`)).box, 'Ym94');
await ok(`${pair}/close`, {}, mine);
await no(404, `${pair}/look`);
// The visit totals. Against the published relay only what adds nothing to them.
await no(400, 'count', { open: 'someone' });
await no(400, 'count', { open: 'new', from: 'x'.repeat(300) });
await no(400, 'count', 'nonsense');
await no(403, 'stats', {}, 'not-the-password');
await no(403, 'stats');
if (!process.argv[2]) {
  const read = async () => Object.fromEntries((await ok('stats', {}, 'local-only')).rows.map(([, word, n]) => [word, n]));
  const was = await read(), more = (now, k) => (now[k] ?? 0) - (was[k] ?? 0);
  await ok('count', { open: 'new', from: 'reddit' });
  await ok('count', { open: 'new', from: 'https://example.com/private' }); // an unknown place is left out
  await ok('count', { open: 'back', from: 'reddit' });
  await ok('count', { shot: 1 });
  const now = await read();
  assert.deepEqual(['new', 'back', 'shot', 'from:reddit'].map((k) => more(now, k)), [2, 1, 1, 1]);
  assert.ok(Object.keys(now).every((k) => /^(new|back|week|month|known|shot|from:[a-z]+)$/.test(k)));
}
console.log('relay ok');
