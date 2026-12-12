# Ricette della Community — Ninja Luxe Café (ES601 / ES601EU)

Documento riepilogativo delle ricette raccolte da **Reddit (`r/NinjaLuxeCafe`)**, **Ninja Test Kitchen / ES600 Series Inspiration Guide**, forum e blog dedicati (`coffeemachinehelp.com`, `coffeeblog.co.uk`, `kaffee-netz.de`, `purematcha.com.au`), preparato per essere integrato nell'app **Luxe** (sezione `Community`, `CommunityAdvice.RECIPES`).

> **Regola di progetto (`CLAUDE.md` / `docs/es601eu-manual-facts.md`):**
> - Tutte le ricette di questo file appartengono al layer **Community** (`Community · non dal manuale`), salvo diversa scelta del proprietario per le ricette provenienti dall'Inspiration Guide ufficiale Ninja (indicate chiaramente nella fonte).
> - Tutti i parametri sono adattati alla **ES601EU del proprietario**:
>   - Cestelli: `SINGLE` (9 g → 22,5 ml), `DOUBLE` (18 g → 45 ml), `LUXE` (40 g → 90 ml quad; tutti gli stili filtro Classic / Rich / Over Ice / Cold Brew).
>   - Stili schiuma disponibili: `STEAMED`, `THIN`, `THICK`, `COLD_FOAM` (**niente Extra-Thick**).
>   - Lattiera: **`JUG_MIN_ML = 65 ml`**, **`JUG_MAX_ML = 235 ml`**.
>   - Acqua calda dedicata: `HOT WATER` (fino a 200 ml, temperatura `•` / `••` / `•••`).
>   - Lingua app: **italiano**, quantità in **unità metriche** (`ml`, `g`, `s`, `min`, cucchiai/cucchiaini) così `markAmounts()` in `RecipeScreen.kt` le evidenzia in automatico.

---

## 1. Stato attuale nell'app (da NON duplicare)

### 6 ricette Community già presenti (`CommunityAdvice.RECIPES`)
1. `cr_matcha_cloud` — Matcha cloud (Pure Matcha cold foam su acqua di cocco)
2. `cr_matcha_hot` — Matcha latte caldo (one-jug hot whisk)
3. `cr_matcha_iced` — Matcha latte freddo (pasta con acqua calda + ghiaccio + latte + cold foam)
4. `cr_brown_sugar` — Shakerato canna e avena (Iced Brown Sugar Oat Milk Espresso)
5. `cr_sweet_cream` — Cold foam alla vaniglia (2:1 panna:latte + vaniglia)
6. `cr_ice_cubes` — Cubetti di caffè (Cold Brew congelato)

### 6 ricette ufficiali della scheda già presenti (`MachineFacts.DRINKS`)
`recipe_flat_white`, `recipe_cappuccino`, `recipe_latte`, `recipe_cafe_au_lait`, `recipe_cold_brew_foam`, `recipe_hot_cocoa`.

> **Piccoli miglioramenti emersi da Reddit su 2 ricette già esistenti (facoltativi):**
> - Su `cr_brown_sugar`: su `r/NinjaLuxeCafe` molti versano l'espresso caldo + zucchero di canna + cannella in un barattolo/shaker con ghiaccio e agitano energicamente 10–15 s prima di aggiungere il latte d'avena (raffredda subito, fa schiuma e diluisce meno).
> - Su `cr_sweet_cream`: la proporzione stile Starbucks più votata su Reddit è **3:2:1** (es. 60 ml panna fresca, 40 ml latte intero, 20 ml sciroppo) oppure un doppio ciclo `COLD_FOAM` se si vuole una schiuma molto sostenuta.

---

## 2. Catalogo delle nuove ricette della community

Le ricette sono raggruppate per tipologia, con:
- **ID suggerito** e **Nome breve in italiano** (pensato per i tile `fitOneLine` di `MainScreen.kt`).
- **Fonte**, **Base macchina**, **Schiuma (`Froth`)**, **Supporto variante Singolo** (`espressoBase` + `baseMilk` × 0,5).
- **Ingredienti (dose doppia / standard)** e **Passi pronti per `RecipeScreen.kt`** (3–5 passi brevi).
- **Bicchiere suggerito (`Vetrina.kt` / `GlassSpec`)**.

---

### A. Espresso caldi e latte aromatizzati

#### 1. Cookie Butter Latte (Biscoff)
- **ID:** `cr_cookie_butter_latte` · **Nome app:** `Cookie butter latte`
- **Fonte:** Reddit `r/NinjaLuxeCafe` (una delle ricette più popolari e votate del subreddit)
- **Base macchina:** `espresso_double` (supporta **Singolo**: 90 ml latte) · **Schiuma:** `Froth.THIN` (o `STEAMED`)
- **Bicchiere:** `TALL`, caldo — strati: `Coffee` (.22), `Milk` (.56), `Foam` (.12)
- **Ingredienti (doppio):** 18 g espresso doppio (45 ml), 180 ml latte (intero o avena barista), 1 cucchiaio (~15 g) di crema spalmabile ai biscotti caramellati (Biscoff / Speculoos).
- **Passi:**
  1. **Monta il filtro** — Standard `basketStep()`.
  2. **Eroga l'espresso** — Standard `brewStep()` (`guide = true`).
  3. **Latte e crema Biscoff nella lattiera** — Versa 180 ml di latte freddo (90 ml per singolo) e aggiungi 1 cucchiaio di crema Biscoff/Speculoos direttamente nella lattiera (con frusta montata). Il vapore e la frusta la sciolgono ed emulsionano.
  4. **Monta: schiuma sottile** — Imposta `MILK TYPE`, abbassa la lancia, `START FROTH` su Schiuma sottile.
  5. **Versa e pulisci subito la lancia** — Versa il latte speziato sull'espresso. Passa subito un panno sulla lancia e premi `PURGE` (e risciacqua bene la frusta) perché la crema non si attacchi al sensore.

#### 2. Maple & Sea Salt Latte (Acero e sale)
- **ID:** `cr_maple_salt_latte` · **Nome app:** `Latte acero e sale`
- **Fonte:** Reddit `r/NinjaLuxeCafe`
- **Base macchina:** `espresso_double` (supporta **Singolo**: 90 ml latte) · **Schiuma:** `Froth.THIN`
- **Bicchiere:** `TALL`, caldo — strati: `Syrup` (.08), `Coffee` (.20), `Milk` (.52), `Foam` (.10)
- **Ingredienti (doppio):** 18 g espresso doppio, 15 ml (1 cucchiaio) di sciroppo d'acero puro, un pizzico piccolo di sale in fiocchi, 180 ml latte freddo.
- **Passi:**
  1. **Acero e sale nella tazza** — Metti 15 ml (1 cucchiaio) di sciroppo d'acero puro e un pizzico piccolissimo di sale in fiocchi sul fondo della tazza.
  2. **Monta il filtro ed eroga sopra** — Eroga l'espresso direttamente su acero e sale (`guide = true`), poi mescola brevemente.
  3. **Latte nella lattiera** — Standard `jugStep(milk)` (180 ml doppio / 90 ml singolo).
  4. **Monta: schiuma sottile** — Standard `frothStep(Froth.THIN)`.
  5. **Versa** — Fai roteare la lattiera e versa sull'espresso.

#### 3. Honey Cinnamon Latte (Miele e cannella)
- **ID:** `cr_honey_cinnamon` · **Nome app:** `Latte miele e cannella`
- **Fonte:** Ninja ES600 Inspiration Guide, `coffeemachinehelp.com` & Reddit `r/NinjaLuxeCafe`
- **Base macchina:** `espresso_double` (supporta **Singolo**: 90 ml latte) · **Schiuma:** `Froth.THIN`
- **Bicchiere:** `TALL`, caldo — strati: `Syrup` (.08), `Coffee` (.20), `Milk` (.52), `Foam` (.10)
- **Ingredienti (doppio):** 18 g espresso doppio, 1–2 cucchiaini di miele, ½ cucchiaino di cannella in polvere (più un pizzico per guarnire), 180 ml latte freddo.
- **Passi:**
  1. **Miele e cannella nella tazza** — Metti 1–2 cucchiaini di miele e un pizzico generoso di cannella sul fondo della tazza.
  2. **Eroga l'espresso sopra** — Eroga l'espresso direttamente sul miele così il calore lo scioglie (`guide = true`), poi mescola bene.
  3. **Latte nella lattiera** — Standard `jugStep(milk)` (180 ml doppio / 90 ml singolo).
  4. **Monta: schiuma sottile** — Standard `frothStep(Froth.THIN)`.
  5. **Versa e spolvera** — Versa il latte montato nella tazza e completa con un pizzico di cannella.

#### 4. Dark Chocolate Mocha (Mocha fondente)
- **ID:** `cr_dark_mocha` · **Nome app:** `Mocha fondente`
- **Fonte:** Reddit `r/NinjaLuxeCafe` & Ninja ES600 Inspiration Guide
- **Base macchina:** `espresso_double` (supporta **Singolo**: 90 ml latte) · **Schiuma:** `Froth.THIN`
- **Bicchiere:** `MUG`, caldo — strati: `Cocoa` (.18), `Coffee` (.20), `Milk` (.40), `Foam` (.10)
- **Ingredienti (doppio):** 18 g espresso doppio, 20–30 ml (1–2 cucchiai) di salsa al cioccolato fondente (o 1 cucchiaio cacao amaro + 1 cucchiaino zucchero), 180 ml latte freddo.
- **Passi:**
  1. **Cioccolato sul fondo della tazza** — Versa 20–30 ml di salsa al cioccolato fondente sul fondo (se usi cacao in polvere, stemperalo con un filo d'acqua calda).
  2. **Eroga l'espresso sopra** — Eroga l'espresso direttamente sul cioccolato (`guide = true`) e mescola finché è liscio e sciolto.
  3. **Latte nella lattiera** — Standard `jugStep(milk)` (180 ml doppio / 90 ml singolo). Trucco Reddit: per un gusto ancora più intenso, aggiungi mezzo cucchiaio di cacao nella lattiera (poi pulisci subito la lancia con `PURGE`).
  4. **Monta: schiuma sottile** — Standard `frothStep(Froth.THIN)`.
  5. **Versa** — Versa il latte montato sul mocha e, se vuoi, aggiungi una spolverata di cacao.

#### 5. White Chocolate Mocha (Mocha bianco)
- **ID:** `cr_white_mocha` · **Nome app:** `Mocha bianco`
- **Fonte:** Reddit `r/NinjaLuxeCafe`
- **Base macchina:** `espresso_double` (supporta **Singolo**: 90 ml latte) · **Schiuma:** `Froth.THIN`
- **Bicchiere:** `TALL`, caldo — strati: `Syrup` (.12), `Coffee` (.20), `Milk` (.48), `Foam` (.10)
- **Ingredienti (doppio):** 18 g espresso doppio, 20–30 ml di salsa al cioccolato bianco (alternativa Reddit senza salsa pronta: 15 ml di latte condensato + ½ cucchiaino di estratto di vaniglia), 180 ml latte freddo.
- **Passi:**
  1. **Cioccolato bianco nella tazza** — Metti 20–30 ml di salsa al cioccolato bianco sul fondo (oppure 15 ml di latte condensato e mezza punta di vaniglia).
  2. **Eroga l'espresso sopra** — Eroga l'espresso direttamente sulla salsa (`guide = true`) e mescola bene finché si scioglie.
  3. **Latte nella lattiera** — Standard `jugStep(milk)` (180 ml doppio / 90 ml singolo).
  4. **Monta: schiuma sottile** — Standard `frothStep(Froth.THIN)`.
  5. **Versa** — Versa il latte caldo sul caffè.

#### 6. Caramel Macchiato (Stile caffetteria, caldo o freddo)
- **ID:** `cr_caramel_macchiato` · **Nome app:** `Caramel macchiato`
- **Fonte:** Reddit `r/NinjaLuxeCafe` & Ninja ES600 Inspiration Guide
- **Base macchina:** `espresso_double` (supporta **Singolo**: 90 ml latte; per versione fredda opzione Cold-pressed) · **Schiuma:** `Froth.THIN`
- **Bicchiere:** `TALL`, caldo — strati: `Syrup` (.08), `Milk` (.50), `Coffee` (.18), `Foam` (.12)
- **Ingredienti (doppio):** 18 g espresso doppio, 15–20 ml sciroppo alla vaniglia, 180 ml latte freddo, salsa al caramello per decorare. *(Versione fredda: 180 ml latte freddo + ghiaccio, niente schiumatura).*
- **Passi:**
  1. **Latte nella lattiera e vaniglia nel bicchiere** — Versa 15–20 ml di sciroppo alla vaniglia nel bicchiere. Metti 180 ml di latte freddo nella lattiera (`jugStep(milk)`).
  2. **Monta: schiuma sottile** — Standard `frothStep(Froth.THIN)`. *(Per la versione fredda: salta questo passo e versa ghiaccio e latte freddo direttamente sulla vaniglia).*
  3. **Versa il latte nel bicchiere** — Versa il latte montato sopra la vaniglia.
  4. **Eroga l'espresso in un bricchetto** — Eroga l'espresso in una tazzina a parte (`guide = true`), così potrai versarlo sopra per creare gli strati.
  5. **Versa l'espresso e il caramello** — Versa lentamente l'espresso al centro della schiuma e completa con un reticolo di salsa al caramello.

#### 7. Cortado
- **ID:** `cr_cortado` · **Nome app:** `Cortado`
- **Fonte:** Reddit `r/NinjaLuxeCafe` & `coffeemachinehelp.com`
- **Base macchina:** `espresso_double` (supporta **Singolo**: 25 ml latte) · **Schiuma:** `Froth.THIN`
- **Nota `JUG_MIN_ML`:** **50 ml** (doppio) e **25 ml** (singolo) sono entrambi **sotto la linea MIN di 65 ml** → `RecipeScreen.kt` usa già automaticamente `rs_jug_min` e `rs_pour_part`!
- **Bicchiere:** `CUP` (o bicchiere piccolo), caldo — strati: `Coffee` (.38), `Milk` (.34), `Foam` (.08)
- **Ingredienti (doppio):** 18 g espresso doppio (~45 ml), 50 ml latte (rapporto ~1:1 espresso/latte).
- **Passi:**
  1. **Monta il filtro** — Standard `basketStep()`.
  2. **Eroga l'espresso** — Standard `brewStep()` (`guide = true`), preferibilmente a intensità `•••` (2:1) o `••` (2,5:1).
  3. **Latte fino alla linea MIN** — Standard `jugStep(milk)` (50 ml doppio / 25 ml singolo → avvisa di montare 65 ml e versarne solo 50 / 25 ml).
  4. **Monta: schiuma sottile** — Standard `frothStep(Froth.THIN)`.
  5. **Versa in parti uguali** — Standard `rs_pour_part` (50 ml doppio / 25 ml singolo) sull'espresso.

#### 8. Marocchino
- **ID:** `cr_marocchino` · **Nome app:** `Marocchino`
- **Fonte:** Community italiana & adattamento classici Ninja Luxe
- **Base macchina:** `espresso_double` (supporta **Singolo**: 30 ml latte — anzi in Italia spesso è singolo!) · **Schiuma:** `Froth.THIN`
- **Nota `JUG_MIN_ML`:** 50 ml (doppio) / 30 ml (singolo) sotto i 65 ml → `jugStep` gestisce automaticamente la linea MIN.
- **Bicchiere:** `CUP`, caldo — strati: `Coffee` (.34), `Cocoa` (.08), `Milk` (.26), `Foam` (.14)
- **Ingredienti (doppio / singolo):** 1 espresso (45 ml doppio o 22,5 ml singolo), cacao amaro in polvere, 50 ml (doppio) o 30 ml (singolo) di latte montato fine.
- **Passi:**
  1. **Monta il filtro ed eroga l'espresso** — Eroga l'espresso in un bicchierino di vetro (`guide = true`).
  2. **Prima spolverata di cacao** — Spolvera subito il cacao amaro sulla crema calda dell'espresso (facoltativo: un cucchiaino di crema alla nocciola sul fondo prima dell'espresso).
  3. **Latte fino alla linea MIN** — Standard `jugStep(milk)` (50 ml doppio / 30 ml singolo).
  4. **Monta: schiuma sottile** — Standard `frothStep(Froth.THIN)`.
  5. **Versa e chiudi con il cacao** — Versa solo la quantità prevista di latte/schiuma sul caffè e finisci con una seconda spolverata di cacao amaro.

#### 9. Maple Cappuccino (Cappuccino all'acero)
- **ID:** `cr_maple_cappuccino` · **Nome app:** `Cappuccino all'acero`
- **Fonte:** Ninja ES600 Inspiration Guide & Reddit `r/NinjaLuxeCafe`
- **Base macchina:** `espresso_double` (supporta **Singolo**: 75 ml latte) · **Schiuma:** `Froth.THICK`
- **Bicchiere:** `CUP`, caldo — strati: `Syrup` (.08), `Coffee` (.26), `Milk` (.24), `Foam` (.28)
- **Ingredienti (doppio):** 18 g espresso doppio, 15 ml (1 cucchiaio) di sciroppo d'acero, 150 ml latte freddo, pizzico di cannella opzionale.
- **Passi:**
  1. **Sciroppo d'acero nella tazza** — Versa 15 ml (1 cucchiaio) di sciroppo d'acero sul fondo della tazza da cappuccino.
  2. **Eroga l'espresso sopra** — Eroga l'espresso direttamente sullo sciroppo (`guide = true`) e mescola.
  3. **Latte nella lattiera** — Standard `jugStep(milk)` (150 ml doppio / 75 ml singolo).
  4. **Monta: schiuma densa** — Standard `frothStep(Froth.THICK)`.
  5. **Versa** — Versa il latte e la schiuma densa sull'espresso.

---

### B. Freddi, Shakerati & Cold-Pressed

#### 10. Caffè Shakerato (metodo Mason Jar)
- **ID:** `cr_shakerato` · **Nome app:** `Caffè shakerato`
- **Fonte:** Reddit `r/NinjaLuxeCafe` (trucco molto apprezzato per evitare il caffè freddo annacquato)
- **Base macchina:** `espresso_double` (supporta **Singolo**) · **Schiuma:** `null`
- **Bicchiere:** `TUMBLER`, freddo — strati: `Coffee` (.60, ice = false), `Foam` (.18)
- **Ingredienti (doppio):** 18 g espresso doppio caldo (intensità `•••` 2:1 consigliata), 1–2 cucchiaini di zucchero (o 10–15 ml sciroppo semplice), 4–6 cubetti di ghiaccio grandi.
- **Passi:**
  1. **Zucchero nella tazzina** — Metti 1–2 cucchiaini di zucchero o 10–15 ml di sciroppo nella tazzina di raccolta.
  2. **Eroga l'espresso caldo sopra** — Eroga l'espresso direttamente sullo zucchero (`guide = true`) e mescola finché si scioglie.
  3. **Agita con ghiaccio per 15 s** — Versa l'espresso in uno shaker (o barattolo con coperchio) pieno di ghiaccio e agita con forza per 15 s: si raffredda subito creando una schiuma densa senza annacquarsi.
  4. **Filtra e servi** — Versa filtrando il ghiaccio in un bicchiere freddo (oppure versa su ghiaccio fresco e 150 ml di latte se preferisci uno shaken latte).

#### 11. Freddo Cappuccino (stile greco)
- **ID:** `cr_freddo_cappuccino` · **Nome app:** `Freddo cappuccino`
- **Fonte:** Reddit `r/NinjaLuxeCafe`
- **Base macchina:** `espresso_double` (supporta **Singolo**: 65 ml latte) · **Schiuma:** `Froth.COLD_FOAM`
- **Bicchiere:** `TUMBLER`, freddo — strati: `Coffee` (.44, ice = true), `Foam` (.34)
- **Ingredienti (doppio):** 18 g espresso doppio, 1–2 cucchiaini di zucchero a piacere, ghiaccio, 100 ml latte freddo parzialmente scremato o intero, cannella in polvere.
- **Passi:**
  1. **Eroga l'espresso con zucchero** — Eroga l'espresso su 1–2 cucchiaini di zucchero (`guide = true`), aggiungi 1–2 cubetti di ghiaccio e mescola o shakera velocemente per raffreddarlo.
  2. **Latte freddo nella lattiera** — Versa 100 ml di latte molto freddo (almeno 65 ml per singolo) nella lattiera con la frusta.
  3. **Monta: schiuma fredda** — Avvia `START FROTH` su Schiuma fredda (puoi farlo anche mentre la macchina eroga; se vuoi la schiuma più compatta, lancia un secondo ciclo).
  4. **Componi a strati** — Riempi un bicchiere di ghiaccio, versa il caffè raffreddato, copri con la schiuma fredda e spolvera con cannella.

#### 12. Iced Vanilla Bean Latte (con Cold Foam)
- **ID:** `cr_iced_vanilla_latte` · **Nome app:** `Iced vanilla latte`
- **Fonte:** Reddit `r/NinjaLuxeCafe`
- **Base macchina:** `espresso_double` (supporta **Singolo**: 110 ml latte; in alternativa `cold_pressed_double`) · **Schiuma:** `Froth.COLD_FOAM` (facoltativa)
- **Bicchiere:** `TUMBLER`, freddo — strati: `Syrup` (.08), `Milk` (.46, ice = true), `Coffee` (.20), `Foam` (.14)
- **Ingredienti (doppio):** 18 g espresso doppio (o Cold-pressed), 1 cucchiaino di pasta di vaniglia (o 15–20 ml sciroppo alla vaniglia), 200 ml latte freddo (avena barista o intero), ghiaccio. Facoltativo: 70 ml latte/panna + vaniglia per cold foam.
- **Passi:**
  1. **Vaniglia nella tazzina** — Metti 1 cucchiaino di pasta di vaniglia (o 15–20 ml di sciroppo) nella tazzina.
  2. **Eroga l'espresso sopra** — Eroga l'espresso direttamente sulla vaniglia così il calore la scioglie bene (`guide = true`). In alternativa usa `Cold-pressed` (fallo prima di eventuali bevande calde per evitare il `RINSE`).
  3. **Ghiaccio e latte freddo** — Riempi un bicchiere alto di ghiaccio, versa 200 ml di latte freddo (110 ml per singolo) e poi il caffè alla vaniglia.
  4. **Facoltativo: cold foam sopra** — Monta almeno 65 ml di latte o sweet cream su Schiuma fredda con un goccio di vaniglia e versa in cima.

#### 13. Spanish Latte (Latte condensato, caldo o freddo)
- **ID:** `cr_spanish_latte` · **Nome app:** `Spanish latte`
- **Fonte:** Reddit `r/NinjaLuxeCafe`
- **Base macchina:** `espresso_double` (supporta **Singolo**: 85 ml latte) · **Schiuma:** `Froth.THIN` (se caldo)
- **Bicchiere:** `TUMBLER`, freddo — strati: `Syrup` (.12), `Milk` (.48, ice = true), `Coffee` (.22)
- **Ingredienti (doppio):** 18 g espresso doppio (intensità `•••` 2:1 consigliata per bilanciare la dolcezza), 25–30 ml (1,5–2 cucchiai) di latte condensato zuccherato, 170 ml latte freddo, ghiaccio. *(Versione calda: monta i 170 ml di latte su `THIN` senza ghiaccio).*
- **Passi:**
  1. **Latte condensato nel bicchiere** — Versa 25–30 ml di latte condensato zuccherato sul fondo (15 ml per la versione singola).
  2. **Eroga l'espresso sopra** — Eroga l'espresso a intensità `•••` direttamente sul latte condensato (`guide = true`) e mescola energicamente finché si scioglie.
  3. **Aggiungi ghiaccio e latte** — Aggiungi il ghiaccio e versa 170 ml di latte freddo (85 ml per singolo). Per la versione calda, monta il latte su Schiuma sottile e versalo sopra senza ghiaccio.

#### 14. Caffè Vietnamita (Vietnamese Iced Coffee)
- **ID:** `cr_vietnamese_iced` · **Nome app:** `Caffè vietnamita`
- **Fonte:** Reddit `r/NinjaLuxeCafe` & Ninja ES600 Inspiration Guide
- **Base macchina:** `filter_cold_brew` (filtro Luxe, taglia S+ 235 ml o M 295 ml) — *alternativa senza filtro Luxe: `espresso_double` a intensità `•` (lungo) o `••` su ghiaccio* · **Schiuma:** `null`
- **Bicchiere:** `TUMBLER`, freddo — strati: `Syrup` (.16), `ColdBrew` (.64, ice = true)
- **Ingredienti:** 30 ml (2 cucchiai) di latte condensato zuccherato, ghiaccio, Cold Brew S+ (235 ml) o M (295 ml) con tostatura medio-scura/scura.
- **Passi:**
  1. **Monta il filtro Luxe** — Tutti gli stili filtro (incluso Cold Brew) usano il filtro Luxe. *(Consiglio community: fai le bevande fredde prima delle calde per evitare il `RINSE` da 250 ml).*
  2. **Latte condensato e ghiaccio** — Versa 30 ml (2 cucchiai) di latte condensato sul fondo di un bicchiere alto e riempilo di ghiaccio.
  3. **Eroga Cold Brew sopra** — Seleziona `Cold Brew`, taglia `S+` (235 ml) o `M` (295 ml), intensità `•••`, macina su `RECOMMENDED` (senza pressare) e premi `START BREW` direttamente sul bicchiere.
  4. **Mescola bene** — Mescola dal fondo finché il latte condensato si amalgama del tutto. *(Senza filtro Luxe: puoi usare un espresso doppio caldo sciolto nel latte condensato e poi versato sul ghiaccio).*

#### 15. Espresso Tonic
- **ID:** `cr_espresso_tonic` · **Nome app:** `Espresso tonic`
- **Fonte:** `coffeemachinehelp.com` & Reddit `r/NinjaLuxeCafe`
- **Base macchina:** `espresso_double` (supporta **Singolo**: 100 ml tonica; ottimo anche con `cold_pressed_double`) · **Schiuma:** `null`
- **Bicchiere:** `TUMBLER`, freddo — strati: `Water` (.54, ice = true), `Coffee` (.24)
- **Ingredienti (doppio):** 18 g espresso doppio (o Cold-pressed doppio), 150 ml di acqua tonica ben fredda, abbondante ghiaccio, scorza d'arancia o limone (facoltativa).
- **Passi:**
  1. **Ghiaccio e tonica nel bicchiere** — Riempi un bicchiere alto di ghiaccio e versa 150 ml di acqua tonica fredda (lascia spazio in cima).
  2. **Eroga l'espresso in una tazzina** — Eroga l'espresso doppio (o Cold-pressed) in un contenitore a parte (`guide = true`). Non erogare mai direttamente nella tonica: farebbe troppa schiuma.
  3. **Versa piano a strati** — Versa lentamente il caffè sui cubetti di ghiaccio per ottenere l'effetto bicolore, poi completa con una scorza d'arancia o limone.

#### 16. Iced Pistachio Latte (Latte al pistacchio)
- **ID:** `cr_pistachio_latte` · **Nome app:** `Latte al pistacchio`
- **Fonte:** Reddit `r/NinjaLuxeCafe` (ispirato alle caffetterie e agli spot Ninja)
- **Base macchina:** `espresso_double` (supporta **Singolo**: 90 ml latte) · **Schiuma:** `Froth.COLD_FOAM` (o `THIN` se caldo)
- **Bicchiere:** `TUMBLER`, freddo — strati: `Matcha` (.12, colore verde/pistacchio), `Milk` (.46, ice = true), `Coffee` (.20), `Foam` (.12)
- **Ingredienti (doppio):** 18 g espresso doppio, 15–20 g (1 cucchiaio colmo) di crema spalmabile al pistacchio (o 20 ml sciroppo al pistacchio), 180 ml latte freddo (intero o avena), ghiaccio, granella di pistacchi.
- **Passi:**
  1. **Crema al pistacchio nella tazzina** — Metti 15–20 g di crema spalmabile al pistacchio sul fondo della tazzina.
  2. **Eroga l'espresso caldo sopra** — Eroga l'espresso direttamente sulla crema (`guide = true`) e mescola bene finché si scioglie in un composto liscio.
  3. **Ghiaccio e latte** — Riempi il bicchiere di ghiaccio, versa 180 ml di latte freddo (90 ml per singolo) e aggiungi il caffè al pistacchio. *(Versione calda: monta il latte su Schiuma sottile e versa senza ghiaccio).*
  4. **Facoltativo: cold foam e granella** — Completa con Schiuma fredda e una spolverata di granella di pistacchi.

#### 17. Proffee (Caffè proteico freddo)
- **ID:** `cr_proffee` · **Nome app:** `Proffee`
- **Fonte:** Reddit `r/NinjaLuxeCafe`
- **Base macchina:** `espresso_double` (supporta **Singolo**: 150 ml shake; ottimo anche con `cold_pressed_double`) · **Schiuma:** `null`
- **Bicchiere:** `TUMBLER`, freddo — strati: `Milk` (.54, ice = true), `Coffee` (.24)
- **Ingredienti (doppio):** 18 g espresso doppio (o Cold-pressed), 200–250 ml di shake proteico pronto alla vaniglia o cioccolato (oppure latte + proteine in polvere già shakerati a parte), ghiaccio.
- **Passi:**
  1. **Prepara il bicchiere** — Riempi un bicchiere alto di ghiaccio e versa 200–250 ml di shake proteico ben freddo. *(Non mettere proteine in polvere nella lattiera della macchina: tendono a fare grumi e incrostare il sensore).*
  2. **Eroga l'espresso (o Cold-pressed)** — Eroga l'espresso doppio (`guide = true`) direttamente sul bicchiere oppure in una tazzina a parte.
  3. **Versa e mescola** — Versa l'espresso sopra lo shake e mescola delicatamente.

---

### C. Cold Foam speciali & bevande stagionali

#### 18. Cheesecake Cold Foam Iced Latte
- **ID:** `cr_cheesecake_foam` · **Nome app:** `Latte cheesecake foam`
- **Fonte:** Reddit `r/NinjaLuxeCafe` (ricetta virale con dosi esatte condivise dalla community)
- **Base macchina:** `espresso_double` (supporta **Singolo**: 90 ml latte) · **Schiuma:** `Froth.COLD_FOAM`
- **Bicchiere:** `TUMBLER`, freddo — strati: `Syrup` (.08), `Milk` (.40, ice = true), `Coffee` (.18), `Foam` (.24)
- **Ingredienti:**
  - *Base:* 18 g espresso doppio, 180 ml latte d'avena freddo, 20–25 ml sciroppo alla vaniglia, ghiaccio.
  - *Cold foam cheesecake (in lattiera, 90 ml totali ≥ MIN 65 ml):* 60 ml latte d'avena, 30 ml panna fresca liquida (o half-and-half), 15 g preparato istantaneo per budino gusto cheesecake o vaniglia (versione classica, non sugar-free).
- **Passi:**
  1. **Prepara la base nel bicchiere** — Metti ghiaccio, 20–25 ml di sciroppo alla vaniglia e 180 ml di latte d'avena freddo nel bicchiere.
  2. **Eroga l'espresso** — Eroga l'espresso doppio (`guide = true`) e versalo nel bicchiere.
  3. **Prepara la schiuma nella lattiera** — Versa 60 ml di latte d'avena, 30 ml di panna e 15 g di preparato istantaneo per budino cheesecake/vaniglia nella lattiera con frusta.
  4. **Monta: 2 cicli di Schiuma fredda** — Avvia `COLD FOAM`; al termine lancia un **secondo ciclo** `COLD FOAM` per una crema molto densa.
  5. **Versa e pulisci subito** — Distribuisci la schiuma sopra il latte. Pulisci subito la lancia con un panno e fai un `PURGE` (e lava bene la frusta).

#### 19. Salted Caramel Cold Foam Coffee (Over Ice)
- **ID:** `cr_salted_caramel_cold` · **Nome app:** `Over ice caramello salato`
- **Fonte:** Ninja Test Kitchen (ES601 ufficiale) & Reddit `r/NinjaLuxeCafe`
- **Base macchina:** `filter_over_ice` (filtro Luxe, taglia M 295 ml) · **Schiuma:** `Froth.COLD_FOAM`
- **Bicchiere:** `TUMBLER`, freddo — strati: `ColdBrew` (.56, ice = true), `Foam` (.26)
- **Ingredienti:** Caffè Over Ice (taglia M 295 ml) su ghiaccio; *per la schiuma (≥ 65 ml):* 60 ml panna fresca fredda, 20–30 ml latte intero freddo, 10 ml (2 cucchiaini) di sciroppo al caramello, un pizzico (¼ cucchiaino) di sale fino/in fiocchi.
- **Passi:**
  1. **Monta il filtro Luxe** — Tutti gli stili filtro usano il filtro Luxe. Riempi un bicchiere grande (≥ 450 ml) di ghiaccio.
  2. **Eroga Over Ice (taglia M)** — Seleziona `Over Ice`, taglia `M` (295 ml), macina su `RECOMMENDED` (senza pressare) e avvia `START BREW` sul ghiaccio. *(Fai le bevande fredde prima delle calde per evitare il `RINSE`).*
  3. **Panna, latte, caramello e sale nella lattiera** — Versa 60 ml di panna, 20–30 ml di latte, 10 ml di sciroppo al caramello e un pizzico di sale nella lattiera con frusta.
  4. **Monta: schiuma fredda** — Avvia `START FROTH` su Schiuma fredda (può partire anche mentre eroga il caffè).
  5. **Versa e pulisci la lancia** — Versa la schiuma al caramello salato sul caffè freddo. Pulisci subito la lancia e fai `PURGE`.

#### 20. Pumpkin Cream Cold Brew (Autunnale)
- **ID:** `cr_pumpkin_cream` · **Nome app:** `Pumpkin cream cold brew`
- **Fonte:** Reddit `r/NinjaLuxeCafe`
- **Base macchina:** `filter_cold_brew` (taglia S+ 235 ml o M 295 ml) — *o in alternativa `espresso_double` / `cold_pressed_double` su ghiaccio + acqua/latte* · **Schiuma:** `Froth.COLD_FOAM`
- **Bicchiere:** `TUMBLER`, freddo — strati: `ColdBrew` (.56, ice = true), `Foam` (.26)
- **Ingredienti:** Cold Brew su ghiaccio + 10 ml sciroppo alla vaniglia nel bicchiere; *per la schiuma (≥ 65 ml):* 60 ml panna fresca, 30 ml latte intero, 1 cucchiaio di purea di zucca (o 15 ml sciroppo pumpkin spice), 10 ml sciroppo d'acero, ¼ cucchiaino di spezie (cannella, noce moscata, zenzero).
- **Passi:**
  1. **Eroga Cold Brew sul ghiaccio** — Filtro Luxe, bicchiere con ghiaccio e 10 ml di sciroppo alla vaniglia; eroga `Cold Brew` (S+ 235 ml o M 295 ml).
  2. **Prepara la pumpkin foam nella lattiera** — Versa 60 ml di panna, 30 ml di latte, 1 cucchiaio di purea di zucca (o 15 ml sciroppo pumpkin spice), 10 ml sciroppo d'acero e un pizzico di spezie.
  3. **Monta: schiuma fredda** — Avvia `START FROTH` su Schiuma fredda.
  4. **Versa, spolvera e pulisci** — Versa la crema di zucca sopra il caffè, spolvera con cannella e fai subito `PURGE` pulendo bene la lancia e la frusta.

---

### D. Tè, Chai & Non-Caffè (sfruttano `HOT WATER` e Dual Froth)

#### 21. Dirty Chai Latte (Caldo o Freddo)
- **ID:** `cr_dirty_chai` · **Nome app:** `Dirty chai latte`
- **Fonte:** Ninja Test Kitchen & Reddit `r/NinjaLuxeCafe`
- **Base macchina:** `espresso_double` (supporta **Singolo**: 90 ml latte + 60 ml chai) · **Schiuma:** `Froth.THIN` (se caldo)
- **Bicchiere:** `TUMBLER` (freddo) o `TALL` (caldo) — strati: `Syrup` (.22), `Milk` (.40, ice = true), `Coffee` (.20)
- **Ingredienti (doppio):** 18 g espresso doppio, 120 ml di concentrato liquido di chai speziato, 150–180 ml di latte freddo (vaccino o avena), ghiaccio (per la versione fredda) e cannella. *(Nota Reddit: non mettere foglie/spezie sciolte nel portafiltro).*
- **Passi:**
  1. **Chai e latte nel bicchiere (freddo)** — Riempi un bicchiere alto di ghiaccio, versa 120 ml di concentrato chai e 150 ml di latte freddo. *(Versione calda: scalda insieme 100 ml chai + 120 ml latte nella lattiera, totale 220 ml sotto la linea MAX 235 ml, su Schiuma sottile).*
  2. **Monta il filtro ed eroga l'espresso** — Eroga l'espresso doppio (`guide = true`) in una tazzina a parte.
  3. **Versa l'espresso sopra** — Versa lentamente l'espresso sopra chai e latte per creare gli strati, mescola piano e spolvera con cannella. *(Se hai scaldato il chai in lattiera, fai subito `PURGE` e risciacqua).*

#### 22. Dirty Matcha Latte (Matcha + Espresso)
- **ID:** `cr_dirty_matcha` · **Nome app:** `Dirty matcha`
- **Fonte:** Reddit `r/NinjaLuxeCafe`
- **Base macchina:** `espresso_double` (supporta **Singolo**: 85 ml latte) + `HOT WATER •` · **Schiuma:** `Froth.THIN` (opzionale per versione calda)
- **Bicchiere:** `TUMBLER`, freddo — strati: `Matcha` (.20), `Milk` (.40, ice = true), `Coffee` (.22)
- **Ingredienti (doppio):** 1,5–2 cucchiaini (3–4 g) di matcha setacciato, 30 ml acqua calda (`HOT WATER •`), 170 ml latte freddo (avena o intero), ghiaccio, 18 g espresso doppio (o singolo), dolcificante a piacere.
- **Passi:**
  1. **Pasta di matcha nel bicchiere** — Setaccia 1,5–2 cucchiaini di matcha nel bicchiere, aggiungi 30 ml di acqua calda (`HOT WATER`, temperatura `•`) e mescola fino a una pasta liscia senza grumi (aggiungi dolcificante se vuoi).
  2. **Ghiaccio e latte** — Riempi il bicchiere di ghiaccio e versa 170 ml di latte freddo (85 ml per singolo).
  3. **Eroga l'espresso e versa in cima** — Eroga l'espresso (`guide = true`) in una tazzina a parte e versalo piano sui cubetti di ghiaccio per ottenere i 3 strati (verde, bianco, caffè).

#### 23. London Fog (Earl Grey Tea Latte)
- **ID:** `cr_london_fog` · **Nome app:** `London fog`
- **Fonte:** Reddit `r/NinjaLuxeCafe` (apprezzata per sfruttare il tasto `HOT WATER` della ES601EU/701 per chi non beve caffè)
- **Base macchina:** `hot_water` (nessun caffè) · **Schiuma:** `Froth.THIN` (o `THICK`)
- **Bicchiere:** `MUG`, caldo — strati: `Americano` (.38, tè ambrato), `Milk` (.34), `Foam` (.14)
- **Ingredienti:** 1 bustina di tè nero Earl Grey, 120 ml acqua calda (`HOT WATER ••`), 15 ml (1 cucchiaio) di sciroppo alla vaniglia, 120 ml latte freddo.
- **Passi:**
  1. **Infusione con HOT WATER** — Metti 1 bustina di Earl Grey nella tazza. Premi `HOT WATER`, temperatura `••` (media), avvia `START BREW` e fermalo a circa 120 ml. Lascia in infusione 3–4 min, poi togli la bustina.
  2. **Aggiungi la vaniglia** — Mescola 15 ml (1 cucchiaio) di sciroppo alla vaniglia nel tè caldo.
  3. **Latte nella lattiera** — Versa 120 ml di latte freddo nella lattiera con frusta.
  4. **Monta: schiuma sottile** — Standard `frothStep(Froth.THIN)`.
  5. **Versa** — Versa il latte montato sul tè al bergamotto.

#### 24. Cioccolata calda "One-Jug" (con scaglie di cioccolato)
- **ID:** `cr_hot_chocolate_jug` · **Nome app:** `Cioccolata in lattiera`
- **Fonte:** Reddit `r/NinjaLuxeCafe` ("absolute game changer" con scaglie tipo Hotel Chocolat o cioccolato tritato)
- **Nota overlap:** Esiste già `recipe_hot_cocoa` (scheda ufficiale: bustina nella tazza + latte montato a parte). Questa è la variante community **direttamente nella lattiera** con scaglie vere; Claude può decidere con il proprietario se tenerle entrambe o omettere questa.
- **Base macchina:** nessuna (solo `FROTH`) · **Schiuma:** `Froth.THICK`
- **Bicchiere:** `MUG`, caldo — strati: `Cocoa` (.60), `Foam` (.24)
- **Ingredienti:** 180–200 ml latte intero freddo (sotto `MAX 235 ml`), 25–30 g scaglie di cioccolato (o preparato in polvere).
- **Passi:**
  1. **Latte nella lattiera** — Versa 180–200 ml di latte intero freddo nella lattiera con frusta montata.
  2. **Monta: schiuma densa e aggiungi il cioccolato** — Avvia `START FROTH` su Schiuma densa e versa 25–30 g di scaglie di cioccolato mentre la frusta gira così non si depositano sul fondo.
  3. **Versa e pulisci subito** — Versa nella tazza. Passa subito un panno sulla lancia, fai un `PURGE` e lava bene la frusta per evitare residui di cioccolato.

---

### E. Cocktail & Dessert

#### 25. Espresso Martini (con trucco filtro Luxe)
- **ID:** `cr_espresso_martini` · **Nome app:** `Espresso martini`
- **Fonte:** Reddit `r/NinjaLuxeCafe` (tra i drink più condivisi in assoluto) & Ninja Test Kitchen
- **Base macchina:** `espresso_double` (o `cold_pressed_double` per meno scioglimento del ghiaccio) · **Schiuma:** `null`
- **Bicchiere:** `TUMBLER` (o coppa), freddo — strati: `Coffee` (.58), `Foam` (.20)
- **Ingredienti:** 18 g espresso doppio (45 ml, oppure Cold-pressed doppio), 50 ml vodka, 30 ml liquore al caffè (es. Kahlúa), 10–15 ml sciroppo semplice o vaniglia, abbondante ghiaccio, 3 chicchi di caffè per guarnire.
- **Passi:**
  1. **Eroga l'espresso doppio** — Eroga un espresso doppio (`guide = true`, oppure Cold-pressed doppio). Se caldo, lascialo intiepidire 1–2 min così scioglie meno ghiaccio.
  2. **Riempi lo shaker** — Metti ghiaccio, 50 ml di vodka, 30 ml di liquore al caffè, 10–15 ml di sciroppo e l'espresso nello shaker.
  3. **Agita forte per 15 s** — Shakera con molta energia finché lo shaker è gelato all'esterno: serve a creare la schiuma fitta in superficie.
  4. **Doppia filtratura e guarnizione** — Filtra in una coppa fredda passando da un colino fine *(trucco Reddit: se non hai il colino fine, funziona anche un cestello pulito!)*. Decora con 3 chicchi di caffè.

#### 26. Affogato al caffè
- **ID:** `cr_affogato` · **Nome app:** `Affogato`
- **Fonte:** Reddit `r/NinjaLuxeCafe` & Ninja ES600 Inspiration Guide
- **Base macchina:** `espresso_double` (supporta **Singolo**) · **Schiuma:** `null`
- **Bicchiere:** `CUP`, caldo/freddo — strati: `Coffee` (.35), `Foam` (.40, gelato)
- **Ingredienti:** 1–2 palline (80–100 g) di gelato alla vaniglia o fior di latte, 1 espresso doppio (45 ml) o singolo (22,5 ml) ben caldo.
- **Passi:**
  1. **Prepara la coppetta fredda** — Metti 1–2 palline (80–100 g) di gelato alla vaniglia o fior di latte in una tazza o coppetta fredda di frigo/freezer.
  2. **Monta il filtro ed eroga l'espresso** — Eroga l'espresso caldo (`guide = true`) in una tazzina a parte (o direttamente sul gelato se la coppetta entra sotto il beccuccio).
  3. **Versa e servi subito** — Versa l'espresso bollente sul gelato e servi immediatamente.

---

## 3. Basi e sciroppi fai-da-te della community (non usano la macchina)

Molti utenti su `r/NinjaLuxeCafe` preferiscono preparare gli sciroppi in casa (rapporto 1:1) al posto di quelli commerciali, spesso giudicati artificiali. Non usano la Ninja Luxe, quindi ha senso inserirli solo se l'app vorrà una sezione "Basi / Sciroppi" oppure citarli come nota nelle ricette:

1. **Sciroppo alla vaniglia (1:1)** — 240 ml acqua + 200 g zucchero bianco + 1 cucchiaio di pasta o estratto di vaniglia. Sobbollire 10 min, lasciar raffreddare e conservare in frigo (2–3 settimane).
2. **Sciroppo zucchero di canna e cannella (1:1)** — 240 ml acqua + 200 g zucchero di canna integrale/muscovado + 1–2 stecche di cannella + pizzico di sale. Sobbollire 10 min, filtrare. *(Su Reddit è preferito agli sciroppi pronti alla cannella, spesso giudicati troppo piccanti).*
3. **Sciroppo Pumpkin Spice fatto in casa** — 180 ml acqua + 150 g zucchero (metà bianco, metà di canna) + 2 cucchiai di purea di zucca + 1 cucchiaino di spezie pumpkin pie + ½ cucchiaino di vaniglia. Sobbollire 10 min e filtrare con colino fine.

---

## 4. Regole trasversali della community (utili per note inline nell'app)

1. **Sciroppi, panna e creme nella lattiera:** si possono mettere in lattiera (meglio versarli mentre la frusta gira così non restano sul fondo), ma la community raccomanda **sempre** di pulire subito la lancia con un panno e lanciare un **`PURGE` manuale** (e lavare la frusta) per evitare incrostazioni sul sensore di temperatura.
2. **Ordine freddo → caldo:** come già confermato nel manuale ES601EU (`docs/es601eu-manual-facts.md`), preparare le bevande fredde (`Cold-pressed`, `Cold Brew`, `Over Ice`) **prima** di quelle calde evita il ciclo automatico `RINSE` da ~250 ml.
3. **Latte vegetale:** il latte d'avena "barista" (es. Oatly) è il preferito su Reddit sia caldo che freddo; il latte di cocco **non tiene la schiuma** (confermato anche dal manuale).
4. **Cestello doppio vs Luxe per bevande fredde/forti:** su Reddit il consenso è di usare il cestello **Doppio** (o due doppi consecutivi) al posto del Quad/Luxe per le bevande espresso, lasciando il Luxe a `Cold Brew` e `Over Ice`.
5. **Cold Foam più compatta:** se un solo ciclo `COLD_FOAM` risulta troppo fluido, molti utenti lanciano un **secondo ciclo** consecutivo.

---

## 5. Note di integrazione per Claude (architettura app Luxe)

Per aggiungere queste ricette all'app senza rompere convenzioni esistenti:

### File coinvolti
- `app/src/main/java/com/luxe/companion/data/machine/CommunityAdvice.kt` → aggiunta dei `Drink` in `CommunityAdvice.RECIPES`.
- `app/src/main/java/com/luxe/companion/ui/screens/RecipeScreen.kt`:
  - Aggiornare `espressoBase(d)` e `baseMilk(d)` (oggi hardcodano solo `cr_brown_sugar`) — conviene spostare `baseId: String?` e `milkMl: Int?` direttamente su un metadato `CommunityRecipe` (analogo a `OfficialRecipe`) invece di crescere gli `when (d.id)` in tre punti diversi!
  - `jugStep(milk)` gestisce già `JUG_MIN_ML` (65 ml) e `JUG_MAX_ML` (235 ml), quindi **Cortado** (50/25 ml), **Marocchino** (50/30 ml) e tutte le varianti **Singolo** si adatteranno automaticamente.
  - Le ricette con `filter_cold_brew` o `filter_over_ice` (es. *Caffè vietnamita*, *Over ice caramello salato*, *Pumpkin cream cold brew*) non hanno timer espresso (`base = null`), proprio come `recipe_cold_brew_foam`.
- `app/src/main/java/com/luxe/companion/ui/components/Vetrina.kt` → aggiungere i casi in `recipeGlass(id)` (e valutare se aggiungere un `Liquid.Pistachio` o riusare `Liquid.Matcha`, e un `Liquid.Tonic`/`Liquid.IceCream` o riusare `Liquid.Water`/`Liquid.Foam`).
- `app/src/main/res/values/strings.xml` → nomi brevi (`drink_cr_*`) e passi (`cs_*`).

### Tabella rapida per `espressoBase` / `baseMilk` / `Froth`

| ID | Nome app | `espressoBase` (toggle Singolo) | `baseMilk` (doppio ml) | `Froth` | Priorità consigliata |
| :--- | :--- | :--- | :---: | :--- | :--- |
| `cr_cookie_butter_latte` | Cookie butter latte | `espresso_double` | 180 | `THIN` | **Alta** (cult Reddit) |
| `cr_maple_salt_latte` | Latte acero e sale | `espresso_double` | 180 | `THIN` | **Alta** |
| `cr_honey_cinnamon` | Latte miele e cannella | `espresso_double` | 180 | `THIN` | **Alta** |
| `cr_dark_mocha` | Mocha fondente | `espresso_double` | 180 | `THIN` | **Alta** |
| `cr_white_mocha` | Mocha bianco | `espresso_double` | 180 | `THIN` | Media |
| `cr_caramel_macchiato` | Caramel macchiato | `espresso_double` | 180 | `THIN` | **Alta** |
| `cr_cortado` | Cortado | `espresso_double` | 50 *(< MIN)* | `THIN` | **Alta** |
| `cr_marocchino` | Marocchino | `espresso_double` | 50 *(< MIN)* | `THIN` | **Alta** (classico IT) |
| `cr_maple_cappuccino` | Cappuccino all'acero | `espresso_double` | 150 | `THICK` | Media |
| `cr_shakerato` | Caffè shakerato | `espresso_double` | — | `null` | **Alta** (estate / IT) |
| `cr_freddo_cappuccino` | Freddo cappuccino | `espresso_double` | 100 | `COLD_FOAM` | **Alta** (cult Reddit) |
| `cr_iced_vanilla_latte` | Iced vanilla latte | `espresso_double` | 200 | `COLD_FOAM` | **Alta** |
| `cr_spanish_latte` | Spanish latte | `espresso_double` | 170 | `THIN` | **Alta** |
| `cr_vietnamese_iced` | Caffè vietnamita | — *(Cold Brew / Luxe)* | — | `null` | **Alta** (cult Reddit) |
| `cr_espresso_tonic` | Espresso tonic | `espresso_double` | — | `null` | **Alta** |
| `cr_pistachio_latte` | Latte al pistacchio | `espresso_double` | 180 | `COLD_FOAM` | Media |
| `cr_proffee` | Proffee | `espresso_double` | — | `null` | Media |
| `cr_cheesecake_foam` | Latte cheesecake foam | `espresso_double` | 180 | `COLD_FOAM` | Media (virale Reddit) |
| `cr_salted_caramel_cold` | Over ice caramello salato | — *(Over Ice / Luxe)* | — | `COLD_FOAM` | **Alta** |
| `cr_pumpkin_cream` | Pumpkin cream cold brew | — *(Cold Brew / Luxe)* | — | `COLD_FOAM` | Stagionale |
| `cr_dirty_chai` | Dirty chai latte | `espresso_double` | 150 | `THIN` | **Alta** |
| `cr_dirty_matcha` | Dirty matcha | `espresso_double` | 170 | `null` | **Alta** |
| `cr_london_fog` | London fog | — *(`HOT WATER`)* | 120 | `THIN` | **Alta** (non-caffè) |
| `cr_hot_chocolate_jug` | Cioccolata in lattiera | — *(solo `FROTH`)* | 190 | `THICK` | Opzionale *(overlap)* |
| `cr_espresso_martini` | Espresso martini | `espresso_double` | — | `null` | **Alta** (cult Reddit) |
| `cr_affogato` | Affogato | `espresso_double` | — | `null` | **Alta** |

### Nota UX su `MainScreen.kt` (passaggio da 6 a 25+ ricette Community)
Con 6 ricette, la griglia Community sta in 1–2 righe su schermo 829×393 dp. Passando a 25–32 ricette:
- Verifica che la griglia della tab `Community` scorra comodamente in verticale (o valuta sotto-chip filtro opzionali dentro Community: *Tutti · Caldi · Freddi · Non-caffè · Cocktail & Dessert*).
- Ricorda la regola Vetrina (`CLAUDE.md`): `fitOneLine` calcola la dimensione sul titolo più lungo della griglia — tutti i nomi proposti nella colonna "Nome app" qui sopra sono già stati tenuti brevi (1–3 parole) proprio per non rimpicciolire gli altri tile.
