// What to buy (gear.html). Opened from Care: ?m=<model>&lang=<code>; the phone app and the dock's QR pass both.
import { render } from 'preact';
import { currentLang, parseLang, setSessionLang, t } from './i18n';
import { LINKS, gearFor, vinegarMl, type GearId } from './gear';
import { M, profileOf } from './machine';
import './styles.css';

const q = new URLSearchParams(location.search);
setSessionLang(parseLang(q.get('lang')) ?? currentLang());
document.documentElement.className = localStorage.getItem('theme') ?? (matchMedia('(prefers-color-scheme: light)').matches ? 'light' : 'dark');
document.title = `Luxe · ${t('care_buy')}`;

const asked = q.get('m') ?? localStorage.getItem('machine.model') ?? '';
const p = profileOf(M.models.some((m) => m.id === asked) ? asked : 'es601', 'eu');
const title: Record<GearId, string> = { filter: 'care_filter', clean: 'web_gear_clean_title', descale: 'web_gear_descale_title', scale: 'web_gear_scale_title' };
const body = (id: GearId) => (id === 'filter' ? t('web_gear_filter', p.code) : id === 'descale' ? t('web_gear_descale', vinegarMl(p)) : t(`web_gear_${id}`));

function Gear() {
  const items = gearFor(p);
  return (
    <main class="page gear">
      <header><div class="lab">Luxe · {p.code}</div><h1 class="h title">{t('care_buy')}</h1><p class="soft">{t('web_gear_intro')}</p></header>
      <div class="gear-list">
        {items.map((id) => (
          <section class="glass card">
            <h2 class="h head">{t(title[id])}</h2>
            <p class="soft">{body(id)}</p>
            {/* The link opens the visitor's own Amazon, which may offer a scale Luxe cannot read. */}
            {id === 'scale' && <p class="caption">{t('web_gear_scale_abroad')}</p>}
            <div class="gear-buy">
              <a class="ghost-btn glass" href={LINKS[id]} target="_blank" rel="noopener sponsored">{t('web_gear_go')}</a>
              <span class="caption">{t('web_gear_ad')}</span>
            </div>
          </section>
        ))}
      </div>
      <footer class="caption"><p>{t('web_gear_amazon')}</p></footer>
    </main>
  );
}
render(<Gear />, document.getElementById('app')!);
