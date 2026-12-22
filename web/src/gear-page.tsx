// What to buy (gear.html). Opened from Care: ?m=<model>&lang=<code>; the phone app and the dock's QR pass both.
import { render } from 'preact';
import { currentLang, parseLang, setSessionLang, t } from './i18n';
import { AMAZON_TAG, ASIN, amazonUrl, gearFor, vinegarMl, type GearId } from './gear';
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
  const linked = items.some((id) => amazonUrl(ASIN[id]));
  return (
    <main class="page gear">
      <header><div class="lab">Luxe · {p.code}</div><h1 class="h title">{t('care_buy')}</h1><p class="soft">{t('web_gear_intro')}</p></header>
      <div class="gear-list">
        {items.map((id) => {
          const url = amazonUrl(ASIN[id]);
          return (
            <section class="glass card">
              <h2 class="h head">{t(title[id])}</h2>
              <p class="soft">{body(id)}</p>
              {url ? <div class="gear-buy">
                <a class="ghost-btn glass" href={url} target="_blank" rel="noopener sponsored">{t('web_gear_go')}</a>
                {AMAZON_TAG ? <span class="caption">{t('web_gear_ad')}</span> : null}
              </div> : null}
            </section>
          );
        })}
      </div>
      {linked ? <footer class="caption">{AMAZON_TAG ? <p>{t('web_gear_amazon')}</p> : null}<p>{t('web_gear_store')}</p></footer> : null}
    </main>
  );
}
render(<Gear />, document.getElementById('app')!);
