// The numbers page, <relay>/stats: the owner's password, then the visit totals. It lives here and not on the Luxe site,
// so it shares no address, no cache and no data with the app.
export const PAGE_HEADERS = {
  'Content-Type': 'text/html; charset=utf-8', 'Cache-Control': 'no-store', 'X-Robots-Tag': 'noindex', 'Referrer-Policy': 'no-referrer',
  'Content-Security-Policy': "default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; connect-src 'self'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'",
};

export const PAGE = /* html */ `<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>Luxe visits</title>
<style>
:root { color-scheme: light dark; --page: #f3f5f6; --card: #ffffff; --ink: #191919; --soft: #5f6366; --line: #dfe3e6; --new: #257de0; --back: #f47230; }
@media (prefers-color-scheme: dark) { :root { --page: #111315; --card: #191919; --ink: #efefef; --soft: #a3a7aa; --line: #2f3235; --new: #338ced; --back: #e76624; } }
* { box-sizing: border-box; } [hidden] { display: none !important; }
body { margin: 0; background: var(--page); color: var(--ink); font: 16px/1.5 system-ui, sans-serif; }
main { max-width: 860px; margin: 0 auto; padding: 28px 16px 56px; display: grid; gap: 16px; }
h1 { font-size: 26px; line-height: 1.2; margin: 0; } h2 { font-size: 18px; margin: 0 0 4px; } p { margin: 0; } .soft { color: var(--soft); font-size: 14px; }
section, form { background: var(--card); border-radius: 18px; padding: 20px; }
form { display: grid; gap: 12px; max-width: 380px; }
input, button { font: inherit; min-height: 48px; border-radius: 12px; border: 1px solid var(--line); padding: 0 14px; background: transparent; color: inherit; }
button { background: var(--ink); color: var(--page); border: 0; font-weight: 600; cursor: pointer; }
:focus-visible { outline: 2px solid var(--new); outline-offset: 2px; }
.tiles { display: grid; grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); gap: 16px; }
.tiles b { display: block; font-size: 34px; line-height: 1.15; font-weight: 650; }
.legend { display: flex; gap: 18px; margin: 10px 0 14px; font-size: 14px; color: var(--soft); }
.legend i { display: inline-block; width: 11px; height: 11px; border-radius: 3px; margin-right: 7px; }
.plot { position: relative; height: 190px; margin-left: 38px; }
.grid { position: absolute; left: 0; right: 0; border-top: 1px solid var(--line); }
.grid span { position: absolute; right: 100%; padding-right: 8px; transform: translateY(-50%); font-size: 12px; color: var(--soft); font-variant-numeric: tabular-nums; }
.bars { position: absolute; inset: 0; display: flex; }
.day { flex: 1; min-width: 0; min-height: 0; height: 100%; border: 0; border-radius: 0; background: none; padding: 0 1px; display: flex; flex-direction: column; justify-content: flex-end; align-items: center; gap: 2px; cursor: default; }
.day i { display: block; width: 100%; max-width: 20px; } .day i:first-child { border-radius: 4px 4px 0 0; }
.day:hover i, .day:focus-visible i { filter: brightness(1.15); }
.axis { display: flex; justify-content: space-between; margin: 6px 0 0 38px; font-size: 12px; color: var(--soft); }
.tip { position: absolute; bottom: calc(100% + 4px); pointer-events: none; background: var(--ink); color: var(--page); border-radius: 10px; padding: 8px 12px; font-size: 13px; white-space: pre; }
.from { display: grid; grid-template-columns: auto 1fr auto; gap: 8px 12px; align-items: center; margin-top: 12px; }
.from i { display: block; height: 14px; border-radius: 0 4px 4px 0; background: var(--new); min-width: 2px; }
table { border-collapse: collapse; width: 100%; font-size: 14px; font-variant-numeric: tabular-nums; margin-top: 12px; } th, td { text-align: right; padding: 6px 4px; border-bottom: 1px solid var(--line); } th:first-child, td:first-child { text-align: left; }
summary { cursor: pointer; font-weight: 600; } .scroll { overflow-x: auto; }
</style>
</head>
<body><main>
<h1>Luxe visits</h1>
<form id="ask" hidden><label for="key">Password (the STATS_KEY you chose)</label><input id="key" type="password" autocomplete="current-password" required><button>Show the numbers</button><p id="why" role="alert" class="soft"></p></form>
<div id="out" hidden style="display:grid;gap:16px">
  <div class="tiles" id="tiles"></div>
  <section><h2>Visits, last 30 days</h2><p class="soft">Each browser counts once a day.</p>
    <div class="legend"><span><i style="background:var(--new)"></i>First visit</span><span><i style="background:var(--back)"></i>Came back</span></div>
    <div class="plot" id="plot"></div><div class="axis" id="axis"></div></section>
  <section><h2>Where first visits came from</h2><p class="soft">Last 30 days. “Direct” also holds links opened from apps that don’t say where they come from.</p><div class="from" id="from"></div></section>
  <section><details><summary>Day by day</summary><div class="scroll"><table id="table"></table></div></details></section>
  <p class="soft">“Came back” includes people who used Luxe before counting began. A Home Screen app on iPhone and its Safari page count as two browsers. Days are in UTC. People who block it or switch it off are not here, so the real numbers are higher.</p>
</div>
</main>
<script>
const $ = (id) => document.getElementById(id);
const el = (tag, text, cls) => { const e = document.createElement(tag); if (text != null) e.textContent = text; if (cls) e.className = cls; return e; };
const FROM = { reddit: 'Reddit', linkedin: 'LinkedIn', google: 'Google', github: 'GitHub', other: 'Other sites', direct: 'Direct' };
const say = (d) => new Date(d + 'T00:00:00Z').toLocaleDateString('en-GB', { day: 'numeric', month: 'short', timeZone: 'UTC' });
const store = { get: () => { try { return sessionStorage.getItem('k'); } catch { return null; } }, set: (v) => { try { v ? sessionStorage.setItem('k', v) : sessionStorage.removeItem('k'); } catch {} } };

function draw({ today, rows }) {
  const by = {};
  for (const [day, word, n] of rows) (by[day] ??= {})[word] = n;
  const days = Array.from({ length: 30 }, (_, i) => new Date(Date.parse(today) - (29 - i) * 864e5).toISOString().slice(0, 10)).map((day) => {
    const w = by[day] ?? {};
    return { day, w, fresh: w.new ?? 0, back: (w.back ?? 0) + (w.week ?? 0) + (w.month ?? 0) + (w.known ?? 0), shot: w.shot ?? 0 };
  });
  const sum = (list, f) => list.reduce((a, d) => a + f(d), 0);
  const week = days.slice(-7), all = (d) => d.fresh + d.back;
  const tile = (n, label, more) => { const s = el('section'); s.append(el('b', String(n)), el('span', label), el('p', more, 'soft')); return s; };
  const back = sum(week, (d) => d.back), seen = sum(week, all);
  $('tiles').replaceChildren(
    tile(all(days[29]), 'visits today', days[29].fresh + ' for the first time'),
    tile(seen, 'visits in 7 days', sum(week, (d) => d.fresh) + ' for the first time'),
    tile(seen ? Math.round(back / seen * 100) + '%' : '–', 'came back', back + ' of ' + seen + ' visits in 7 days'),
    tile(sum(week, (d) => d.shot), 'visits with a shot', 'in 7 days'));

  const top = Math.max(4, ...days.map(all)), pow = 10 ** Math.floor(Math.log10(top / 2));
  const step = Math.max(1, [1, 2, 5, 10].map((x) => x * pow).find((x) => x * 4 >= top)), max = Math.ceil(top / step) * step;
  const plot = $('plot'); plot.replaceChildren();
  for (let v = 0; v <= max; v += step) { const g = el('div', null, 'grid'); g.style.bottom = v / max * 100 + '%'; g.append(el('span', String(v))); plot.append(g); }
  const bars = el('div', null, 'bars'), tip = el('div', null, 'tip'); tip.hidden = true;
  days.forEach((d, i) => {
    const b = el('button', null, 'day'), words = all(d) + ' visits, ' + say(d.day) + '\\n' + d.fresh + ' first visits\\n' + d.back + ' came back\\n' + d.shot + ' with a shot';
    b.type = 'button'; b.setAttribute('aria-label', words.replaceAll('\\n', ', '));
    for (const [n, c] of [[d.back, '--back'], [d.fresh, '--new']]) if (n) { const s = el('i'); s.style.height = n / max * 100 + '%'; s.style.background = 'var(' + c + ')'; b.append(s); }
    const show = () => { tip.textContent = words; tip.hidden = false; tip.style.left = i < 15 ? i / 30 * 100 + '%' : 'auto'; tip.style.right = i < 15 ? 'auto' : (29 - i) / 30 * 100 + '%'; };
    b.onpointerenter = b.onfocus = show; b.onpointerleave = b.onblur = () => { tip.hidden = true; };
    bars.append(b);
  });
  plot.append(bars, tip);
  $('axis').replaceChildren(...[0, 10, 20, 29].map((i) => el('span', say(days[i].day))));

  const from = Object.keys(FROM).map((k) => [FROM[k], sum(days, (d) => d.w['from:' + k] ?? 0)]).filter(([, n]) => n).sort((a, b) => b[1] - a[1]);
  $('from').replaceChildren(...(from.length ? from.flatMap(([name, n]) => { const bar = el('i'); bar.style.width = n / from[0][1] * 100 + '%'; return [el('span', name), bar, el('span', String(n))]; }) : [el('span', 'No first visits yet.')]));

  const row = (cells, tag) => { const r = el('tr'); r.append(...cells.map((c) => el(tag, String(c)))); return r; };
  $('table').replaceChildren(row(['Day', 'First visit', 'Back within a week', '1–4 weeks', 'Later', 'Before counting', 'With a shot'], 'th'),
    ...days.toReversed().filter((d) => all(d) || d.shot).map((d) => row([say(d.day), d.fresh, d.w.back ?? 0, d.w.week ?? 0, d.w.month ?? 0, d.w.known ?? 0, d.shot], 'td')));
}

const WHY = { wrong_key: 'That password is not right.', no_key_set: 'No password is set yet: add STATS_KEY to the repository secrets and run the Relay workflow.', slow_down: 'Too many tries. Wait a minute.' };
async function load(key) {
  let why = 'No connection. Try again.';
  try {
    const r = await fetch('/v1/stats', { method: 'POST', body: '{}', headers: { Authorization: 'Bearer ' + key } }), b = await r.json();
    if (r.ok) { store.set(key); $('ask').hidden = true; $('out').hidden = false; draw(b); return; }
    why = WHY[b.error] ?? 'Something went wrong. Try again.';
  } catch {}
  store.set(null); $('ask').hidden = false; $('why').textContent = why;
}
$('ask').onsubmit = (e) => { e.preventDefault(); void load($('key').value); };
if (store.get()) void load(store.get()); else $('ask').hidden = false;
</script></body></html>`;
