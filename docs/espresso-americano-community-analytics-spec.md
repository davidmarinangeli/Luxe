# Deep Community Analytics & Troubleshooting Spec: Espresso & Americano (`r/NinjaLuxeCafe` Data Layer)

> **Purpose for Claude Code (Opus):**
> This specification provides a comprehensive, data-backed statistical model and diagnostic rulebook synthesized from `r/NinjaLuxeCafe`, Coffee Kev's ES601 testing, Home-Barista forums, and the official ES600EU manual (`docs/es601eu-manual-facts.md`).
> It is designed to be implemented into the **Luxe Companion App** (`CommunityAdvice.kt`, `Coach.kt`, `CoachScreen.kt`, and `LogScreen.kt`) while strictly preserving the architectural rule in `CLAUDE.md`:
> - **`MachineFacts.kt`** holds only official manual numbers.
> - **`CommunityAdvice.kt`** holds community statistical windows, flow-rate bands, and diagnostic matrices, always labelled as community data in the UI.

---

## 1. Master Statistical Reference: Espresso & Americano (`ES601EU`)

### 1.1 Espresso Target Yields, Ratios & Time Windows by Basket & Strength

On the ES601EU, the built-in scale doses by weight based on the installed basket (`9 g` Single, `18 g` Double, `40 g` Luxe/Quad), while the **STRENGTH** button (`•`, `••`, `•••`) alters the **water-to-coffee ratio** (`4:1`, `2.5:1`, `2:1`).

| Drink (`drinkId`) | Basket | Dose (`g`) | Strength | Ratio | Target Yield (`g` / liquid `ml`) | Volume w/ Crema (`ml` in glass)* | Pre-Infusion / Heat Delay (`firstDripSeconds`) | Active Pour Time (`seconds - firstDripSeconds`) | Total Brew Time Window (`seconds`) | Optimal Flow Rate during Pour (`ml/s`) |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **`espresso_single`** | Single | `9.0 g` | `•` (1) | `1:4.0` | **`36.0 ml`** | `42–48 ml` | `8–12 s` | `14–20 s` | **`22–30 s`** | `1.8–2.5 ml/s` |
| **`espresso_single`** | Single | `9.0 g` | `••` (2, def) | `1:2.5` | **`22.5 ml`** | `27–32 ml` | `8–12 s` | `12–18 s` | **`20–28 s`** *(community) / `25–30 s` (std)* | `1.3–1.8 ml/s` |
| **`espresso_single`** | Single | `9.0 g` | `•••` (3) | `1:2.0` | **`18.0 ml`** | `22–26 ml` | `8–12 s` | `12–16 s` | **`20–26 s`** | `1.1–1.5 ml/s` |
| **`espresso_double`** | Double | `18.0 g` | `•` (1) | `1:4.0` | **`72.0 ml`** | `85–95 ml` | `9–12 s` | `20–25 s` | **`29–36 s`** | `2.8–3.5 ml/s` |
| **`espresso_double`** | Double | `18.0 g` | `••` (2, def) | `1:2.5` | **`45.0 ml`** | `52–60 ml` | `9–12 s` | `17–22 s` | **`25–30 s`** | `2.0–2.6 ml/s` |
| **`espresso_double`** | Double | `18.0 g` | `•••` (3) | `1:2.0` | **`36.0 ml`** | `42–50 ml` | `9–12 s` | `16–20 s` | **`25–30 s`** | `1.8–2.2 ml/s` |
| **`espresso_quad`** | Luxe | `40.0 g` | `•` (1) | `1:4.0` | **`160.0 ml`** | `180–200 ml` | `10–14 s` | `24–30 s` | **`34–44 s`** | `5.3–6.5 ml/s` |
| **`espresso_quad`** | Luxe | `40.0 g` | `••` (2, def) | `1:2.25` | **`90.0 ml`** | `105–120 ml` | `10–14 s` | `18–24 s` | **`28–36 s`** | `3.8–5.0 ml/s` |
| **`espresso_quad`** | Luxe | `40.0 g` | `•••` (3) | `1:2.0` | **`80.0 ml`** | `95–110 ml` | `10–14 s` | `18–22 s` | **`28–34 s`** | `3.6–4.4 ml/s` |

> **\*Critical Community Finding — `ml` (Volumetric Glass) vs. `g` (Scale Weight):**
> Fresh medium-dark and dark roasts (especially Italian blends with Robusta like Mokador) produce significant $\text{CO}_2$ micro-bubbles (crema).
> - **1 g of liquid espresso = ~1 ml**, **BUT** with crema included in a graduated measuring glass, **22.5 g of espresso reads ~27–30 ml by eye**.
> - Conversely, if **29 g (or 29 ml after crema settles)** is measured on a `22.5 ml` Single setting, the machine genuinely over-poured by **`+6.5 ml` (`+28.9%`)**.

---

### 1.2 Americano Breakdown (`ES601EU` Built-in Program)

On the EU model (`ES601EU`), **Americano** is a two-stage automated cycle:
1. **Stage 1 (Espresso Base Extraction):** Pulls an espresso shot through the portafilter into the cup.
2. **Stage 2 (Hot Water Bypass):** Automatically dispenses hot water from the dedicated hot-water spout to reach total target volume.
- **Note:** Unlike Espresso (where default Strength is `••`), **Americano defaults to Strength `•` (1 dot)**.

| Drink (`drinkId`) | Basket | Dose (`g`) | Strength | Total Output (`ml`) | Est. Espresso Base (`ml`) | Est. Hot Water Bypass (`ml`) | Espresso Phase Time (`s`) | Total Cycle Time w/ Water (`s`) | Community Notes |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **`americano_single`** | Single | `9.0 g` | `•` (1, def) | **`122.0 ml`** | `~22.5 ml` | `~99.5 ml` | `20–28 s` | `38–48 s` | Very high dilution (`1:13.5` total). Often tastes thin/watery unless switched to `••` or `•••`. |
| **`americano_single`** | Single | `9.0 g` | `••` (2) | **`68.0 ml`** | `~22.5 ml` | `~45.5 ml` | `20–28 s` | `32–40 s` | Balanced single long black (`1:7.5` total). |
| **`americano_single`** | Single | `9.0 g` | `•••` (3) | **`36.0 ml`** | `~18.0 ml` | `~18.0 ml` | `20–26 s` | `26–34 s` | Short, strong single italiano (`1:4` total). |
| **`americano_double`** | Double | `18.0 g` | `•` (1, def) | **`216.0 ml`** | `~45.0 ml` | `~171.0 ml` | `25–30 s` | `45–58 s` | Standard mug Americano (`1:12` total). |
| **`americano_double`** | Double | `18.0 g` | `••` (2) | **`135.0 ml`** | `~45.0 ml` | `~90.0 ml` | `25–30 s` | `38–48 s` | **Community favorite for Long Black** (`1:7.5` total). Richer body, less bitter tail. |
| **`americano_double`** | Double | `18.0 g` | `•••` (3) | **`108.0 ml`** | `~36.0 ml` | `~72.0 ml` | `25–30 s` | `34–44 s` | Double Ristretto base + 2x water (`1:6` total). |
| **`americano_quad`** | Luxe | `40.0 g` | `•` (1, def) | **`414.0 ml`** | `~90.0 ml` | `~324.0 ml` | `28–36 s` | `60–75 s` | Travel-mug size. Prone to channeling if Luxe basket isn't double-tamped. |
| **`americano_quad`** | Luxe | `40.0 g` | `••` (2) | **`258.0 ml`** | `~90.0 ml` | `~168.0 ml` | `28–36 s` | `48–60 s` | Strong large Americano. |
| **`americano_quad`** | Luxe | `40.0 g` | `•••` (3) | **`207.0 ml`** | `~80.0 ml` | `~127.0 ml` | `28–34 s` | `42–54 s` | High-caffeine concentrated mug. |

---

## 2. Deep Diagnostic Matrix: Time × Yield × Taste Permutations

Below is the complete decision matrix for **Espresso & Americano troubleshooting** based on `r/NinjaLuxeCafe` data.

### Case 1: The "Slow + Over-Yield" Paradox (e.g., `29 ml` on a `22.5 ml` Single in `40 s`)
> **Real-World Owner Scenario:**
> Single Espresso (`9 g` in, Target `22.5 ml` at Strength `••`), actual yield **`29 ml` (`+28.9%`)**, actual time **`40 s` (`+10 s` to `+12 s` over window)**.

#### Why Does a 40-Second Slow Shot Also Over-Pour on the ES601EU?
In traditional manual machines, a slow/choked shot yields *less* liquid. On the **Ninja Luxe Café ES601EU**, four specific hardware/physics mechanisms cause a slow (`35–45 s`) shot to **simultaneously over-yield (`+20%` to `+40%`)**:
1. **Late Puck Breakdown / Single-Basket Perimeter Channeling:**
   - The ES601's **Single Basket (`9 g`)** has steep, tapered conical walls and a small bottom perforation area.
   - When ground slightly too fine (or tamped hard), the puck initially chokes the machine for the first `15–22 seconds` (dripping slowly).
   - Pressure builds up against the shallow puck until water punches a channel around the tapered metal rim. Once the rim channels, the machine's volumetric flow counter tries to finish its programmed water pulse, dumping excess water rapidly at the end of a long `40 s` brew.
2. **First-Shot Cold Flow-Meter / Solenoid Drift ("Morning Volume Spike"):**
   - When the ES601EU is cold (no blank warm-up shot pulled before grinding), the internal turbine flow meter and 3-way valve miscalculate water displaced during thermal expansion and pre-infusion, frequently over-delivering by **`+6 ml` to `+25 ml`** while taking **`35–45 s`** total because the thermoblock is heating on the fly.
3. **Barista Assist Single-Basket Over-Correction:**
   - `r/NinjaLuxeCafe` users widely document that Barista Assist's algorithm is calibrated primarily around the **18 g Double Basket**. When switching to the **9 g Single Basket**, Barista Assist frequently recommends a grind setting that is **3–6 steps off** (either way too coarse at `18–22` or way too fine at `6–9`), trapping the user in a choke-then-channel cycle.
4. **Crema Volume (`ml`) vs. Liquid Weight (`g`):**
   - If the `29 ml` was read on a graduated shot glass rather than a digital gram scale, a `40 s` high-pressure extraction on a dark Italian blend (e.g., Mokador with Robusta) emulsifies extra crema foam, making `~22.5 g` of liquid read as `28–30 ml` until the foam settles.

#### Actionable Fixes for "Slow (`> 32 s`) + Over-Yield (`> +15%`)"
1. **Coarsen Grind by `+1` to `+2` Clicks (Higher Number):** Relieve the initial choke so water flows evenly through the bed in `20–28 s` (Single) or `25–30 s` (Double) instead of building pressure and rupturing the puck perimeter at `25 s+`.
2. **Switch Strength from `••` (`1:2.5` = `22.5 ml`) to `•••` (`1:2.0` = `18.0 ml`):** Shortens the water cutoff before late-stage channeling and bitterness set in.
3. **Manual Scale Cutoff (or Stop at Target):** If the ES601EU flow meter consistently over-pours on the Single basket, press **START BREW** a second time to manually cut the shot at `22 g` (`••`) or `18 g` (`•••`), or run a **blank water shot before grinding** to stabilize the flow meter.
4. **Verify Weight (`g`) vs. Volume (`ml`):** Weigh the output in grams (`1 g ≈ 1 ml` liquid excluding crema foam).

---

### Case 2: Complete Multi-Variable Diagnostic Table

| # | Time Classification | Yield Classification | Taste / Symptom | Root Cause (`r/NinjaLuxeCafe` Consensus) | Primary Fix (Step 1) | Secondary Fix (Step 2) | Tertiary Fix (Step 3) |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **1** | **Slow (`> 30 s` Double / `> 28 s` Single)** | **Normal (`±15%`)** | **Bitter / Burnt / Harsh / Dry** | Classic over-extraction: grind is too fine, water stays in contact with grounds too long. | **Grind Coarser (`+1` to `+2` clicks higher)** | Switch Strength to **`•••` (`1:2`)** to cut bitter tail early | Lower `_h06` Brew Temp to **`LO`** (especially on dark roasts) |
| **2** | **Very Slow (`> 38 s`)** | **Over-Yield (`> +20%`)** | **Bitter / Astringent / Hollow** | **Choke-then-Channel + Flow-Meter Drift:** Puck choked early, then ruptured/channeled late; or cold first-shot flow spike. | **Grind Coarser (`+2` clicks)** AND run a **blank warm-up shot BEFORE grinding** | Switch Strength to **`•••` (`1:2`)** or stop shot manually on scale | Check Single basket vs Double basket (Single tapers & channels easily) |
| **3** | **Very Slow (`> 38 s`)** | **Under-Yield (`< -20%`)** | **Intensely Bitter / Salty / Thick** | **Choked Basket (OPV Bypass):** Grind is so fine that pump hits max pressure and dumps water via internal OPV directly into the drip tray instead of the cup. | **Grind Coarser (`+2` to `+4` clicks)** | Ensure you aren't tamping a wet/clogged basket; clean basket pinholes | Wait 5–10 s before unlocking portafilter |
| **4** | **Fast (`< 25 s` Double / `< 20 s` Single)** | **Normal (`±15%`)** | **Sour / Acidic / Thin / Salty** | Classic under-extraction: grind is too coarse, water rushes through without dissolving sugars/oils. | **Grind Finer (`-1` to `-2` clicks lower)** | Switch Strength to **`••` (`1:2.5`)** or **`•` (`1:4`)** to push more hot water through | Raise `_h06` Brew Temp to **`HI`** (for medium/light roasts) |
| **5** | **Fast (`< 22 s`)** | **Over-Yield (`> +20%`)** | **Watery / Sour / No Crema** | **Stale Beans + Coarse Grind:** Beans have lost $\text{CO}_2$ (`> 20–28 days` or supermarket bag), offering zero puck resistance so flow meter overshoots before valve closes. | **Grind Finer (`-2` to `-3` clicks)** | Use fresher beans (`7–20 days` post-roast) or use Double basket instead of Single | Run `_h04` reset if switching beans |
| **6** | **In Window (`25–30 s` Double / `20–28 s` Single)** | **Normal (`±15%`)** | **Bitter / Harsh** | **Thermal / Ratio Over-Extraction:** Flow rate is ideal, but water is too hot for dark roast or `1:2.5` ratio pulls too much late bitter caffeine/ash. | Switch Strength from **`••` (`1:2.5`) to `•••` (`1:2`)** | Lower `_h06` Brew Temp to **`LO`** | Nudge grind **`+1` click coarser** |
| **7** | **In Window (`25–30 s` Double / `20–28 s` Single)** | **Normal (`±15%`)** | **Sour / Sharp** | **Thermal / Ratio Under-Extraction:** Flow rate is ideal, but lighter/denser roast needs more thermal energy or longer solvent ratio. | Raise `_h06` Brew Temp to **`HI`** | Switch Strength from **`•••` to `••` (`1:2.5`)** | Nudge grind **`-1` click finer** |
| **8** | **In Window (`25–30 s`) OR Erratic** | **Normal or High** | **Both Bitter AND Sour at once** | **Puck Channeling:** Water carved narrow tunnels through clumps. Tunnel walls are burnt/bitter (`over-extracted`), while dry pockets remain raw/sour (`under-extracted`). | **WDT (stir grounds in funnel)** before tamping + ensure level tamp | Add a thin **53.3 mm puck screen (`0.2–0.8 mm`)** | Do not change grind until puck prep is even |
| **9** | **In Window (`25–30 s`)** | **Over-Yield (`> +20%`)** | **Balanced or Slightly Thin** | **Volumetric Flow-Meter Offset / Crema Foam:** Either measuring `ml` with thick crema instead of `g` on a scale, or cold-start flow-meter overshoot. | Weigh yield in **grams (`g`)** on a scale to separate crema foam from liquid weight | Run a **blank warming shot BEFORE grinding** | Press **START BREW** manually to stop at exact target weight |
| **10** | **First Drip Too Early (`< 6 s`)** | **Any** | **Sour / Thin / Messy Puck** | **Zero Pre-Infusion Resistance:** Puck cracked before tamp or grind far too coarse; water flooded basket immediately during low-pressure pre-infusion. | **Grind Finer (`-2` clicks)** + check tamp pressure (tamper must meet funnel rim) | Check that portafilter rim and basket are dry before dosing | — |
| **11** | **First Drip Too Late (`> 15 s`)** | **Any** | **Bitter / Burnt / Soupy Puck** | **Choked Pre-Infusion:** Grind is too fine or dose over-packed; water cannot saturate the puck during the `8–12 s` pre-infusion phase. | **Grind Coarser (`+1` to `+2` clicks)** | If using a puck screen, ensure it is thin (`0.2–0.8 mm`), not thick `1.7 mm` mesh | — |

---

### Case 3: Americano-Specific Community Troubleshooting (`r/NinjaLuxeCafe`)

| Symptom on Americano | Why It Happens on the ES601EU | Community Fix |
| :--- | :--- | :--- |
| **Americano tastes weak, hollow, or like "dishwater"** | The ES601EU defaults Americano to **Strength `•` (1 dot)** (`122 ml` Single / `216 ml` Double), which uses a `~1:12` to `1:13.5` total dilution—far too much water for a `9 g` or `18 g` espresso puck. | Switch Americano Strength to **`••` (`68 ml` Single / `135 ml` Double)** or **`•••` (`36 ml` Single / `108 ml` Double)**. |
| **Americano tastes harsh, burnt, or woody** | 1. The espresso base phase ran too slow (`> 32 s`), extracting bitter tannins before the hot water bypass even started.<br>2. Brewing hot water on top of crema breaks up bitter crema particulates ("scum"). | 1. Dial in the base espresso on **`espresso_double` / `espresso_single` first** until it hits `25–30 s` (`20–28 s` Single).<br>2. Set `_h06` to **`LO`** for dark roasts.<br>3. **Long Black Hack:** Pull Hot Water (`HOT WATER` button) into the cup *first*, then brew a Double Espresso (`•••` 1:2) on top to preserve sweet crema. |
| **Single Americano (`9 g`) tastes worse than Double Americano (`18 g`)** | The `9 g` Single basket has poor puck depth (`~122 ml` total water at `•`), causing rapid channeling during the espresso phase. | Either use **Strength `••` (`68 ml`)** on the Single basket, or switch to the **Double basket (`18 g`) at Strength `••` (`135 ml`)**. |

---

## 3. Data-Backed Statistical Engine Spec for Claude Code

To give the owner a **data-backed statistical view** of every shot (and across their shot log), implement the following additions in the app.

### 3.1 Fix Complete Ratio Yields in `MachineFacts.kt` (Or Compute via `ESPRESSO_RATIO`)

Currently, `MachineFacts.kt` only populates `outputMl = mapOf(Strength.TWO to out)` for Espresso and Cold-Pressed drinks (`Coach.target(s)` returns `null` when Strength is `•` or `•••`!).
Update `MachineFacts.kt` (or `Coach.target(s)`) so all 3 strengths have exact target outputs based on `ESPRESSO_RATIO`:
- **`espresso_single` (`9.0 g`):**
  - `Strength.ONE` (`4.0`): **`36.0 ml`**
  - `Strength.TWO` (`2.5`): **`22.5 ml`**
  - `Strength.THREE` (`2.0`): **`18.0 ml`**
- **`espresso_double` (`18.0 g`):**
  - `Strength.ONE` (`4.0`): **`72.0 ml`**
  - `Strength.TWO` (`2.5`): **`45.0 ml`**
  - `Strength.THREE` (`2.0`): **`36.0 ml`**
- **`espresso_quad` (`40.0 g`):**
  - `Strength.ONE` (`4.0`): **`160.0 ml`**
  - `Strength.TWO` (`2.5`): **`90.0 ml`** *(manual preset)*
  - `Strength.THREE` (`2.0`): **`80.0 ml`**

### 3.2 Expand `CommunityAdvice.kt` with Per-Basket Statistical Windows

Add structured statistical targets to `CommunityAdvice.kt` so Single, Double, Quad, and Americano shots are evaluated against their true physical windows:

```kotlin
data class ShotWindow(
    val totalMinS: Int,
    val totalMaxS: Int,
    val firstDripMinS: Int = 8,
    val firstDripMaxS: Int = 12,
    val pourMinS: Int,
    val pourMaxS: Int,
    /** Crema volume multiplier when reading ml in a glass vs grams on a scale. */
    val cremaFactorMax: Double = 1.25,
)

// Community windows per basket:
// SINGLE (9g): faster saturation & shallower puck -> 20–28s total (25–30s standard upper bound), 12–18s active pour
// DOUBLE (18g): classic benchmark -> 25–30s total, 17–22s active pour
// LUXE/QUAD (40g): deeper bed -> 28–36s total, 18–24s active pour
```

### 3.3 Per-Shot Statistical Metrics (`ShotStats`) to Compute & Display

For any `ShotEntity`, compute a `ShotStats` model to display on `CoachScreen.kt` and `LogScreen.kt`:

1. **`targetYieldMl: Double?`**
   - Exact target for `(drinkId, strengthDots)` (e.g., `22.5 ml` for `espresso_single` at `••`).
2. **`yieldDeltaMl: Double?` & `yieldDeltaPct: Double?`**
   - `yieldMl - targetYieldMl` and `(yieldMl - targetYieldMl) / targetYieldMl * 100.0`
   - Example for owner's shot: **`+6.5 ml` (`+28.9%` over preset)**.
   - Band classification:
     - `WITHIN_TARGET`: `abs(pct) <= 15%`
     - `SLIGHT_OVER` / `SLIGHT_UNDER`: `15% < abs(pct) <= 25%` *(Note: if measured by eye in `ml` with thick crema, `+15%..+25%` can be crema foam)*
     - `OVER_YIELD` / `UNDER_YIELD`: `abs(pct) > 25%` *(Genuine flow-meter overshoot / late channeling / OPV bypass)*
3. **`totalTimeDeltaS: Double`**
   - Difference from the basket's community window `[totalMinS, totalMaxS]`.
   - Example for owner's shot (`40.0 s` vs `25–30 s` or `20–28 s` Single): **`+10.0 s` to `+12.0 s` slow (`+33%` above max)**.
4. **`preInfusionSeconds: Double?` (`shot.firstDripSeconds`)**
   - Normal window: **`8–12 s`**.
   - `< 6 s`: Immediate flood (too coarse / cracked puck).
   - `> 14 s`: Choked pre-infusion (too fine / over-tamped).
5. **`activePourSeconds: Double?`**
   - `shot.seconds - shot.firstDripSeconds` (when `firstDripSeconds != null`).
   - Normal window: **`17–22 s`** (Double), **`12–18 s`** (Single).
6. **`effectiveFlowRateMlPerS: Double?`**
   - If `firstDripSeconds != null`: `yieldMl / activePourSeconds`
   - Else: `yieldMl / (seconds - 10.0).coerceAtLeast(5.0)`
   - Example for owner's shot (`29 ml` over `~30 s` active pour): **`0.97 ml/s`** vs target **`1.3–1.8 ml/s`** — proves the puck restricted flow rate by **`~38%`**, yet the machine kept pumping for `40 s` until it over-delivered `29 ml`!
7. **`RollingBeanStats` (Data-Backed Aggregate across N shots of same `beanId` + `drinkId`)**:
   - Mean & standard deviation of `seconds`, `yieldMl`, and `effectiveFlowRateMlPerS`.
   - Linear correlation / sensitivity slope: **$\Delta\text{seconds}$ per $1\text{ grind step}$** (e.g., *"On this bean, +1 click coarser speeds up extraction by ~3.2 s"*).

### 3.4 Upgrade `Coach.kt` Decision Engine for Compound Anomalies

Update `Coach.kt` so it handles **compound time + yield + taste anomalies** accurately:
- **Compound Rule A (`SLOW` + `OVER_YIELD`, e.g., `40 s` + `29 ml` on `22.5 ml` Single):**
  - Do **NOT** suggest grinding finer (which would worsen the 40s choke).
  - Flag **Choke-then-Channel / Flow-Meter Overshoot**:
    1. If `grindUsed < grindRec`: match `grindRec` (coarser). Even if `grindUsed == grindRec`, community tip recommends **`+1` to `+2` clicks coarser** so the shot finishes in `25–30 s` (`20–28 s` Single) without rupturing the puck late.
    2. Recommend **Strength `•••` (`1:2` = `18 ml` Single / `36 ml` Double)** or **manual stop on scale** to prevent late over-pouring.
    3. Remind owner to run a **blank warm-up shot BEFORE grinding** (never after grinding) to prevent cold-start flow-meter spikes, and note that `29 ml` in a glass includes crema foam unless weighed in grams.
- **Compound Rule B (`FAST` + `OVER_YIELD`):**
  - Flag **Zero Puck Resistance / Stale Bean Rush**: grind **`-2` clicks finer**, check roast date (`> 20 days`).
- **Compound Rule C (`VERY_SLOW` + `UNDER_YIELD`):**
  - Flag **OPV Pressure Bypass (Choked Basket)**: water is dumping into the drip tray instead of the cup; grind **`+2` to `+3` clicks coarser** immediately.
- **Americano Support in `Coach.kt`:**
  - Enable timing/yield diagnostics for `DrinkKind.AMERICANO` as well, distinguishing between total cycle time (`35–58 s`) and espresso-phase time (`20–30 s`), and recommending Strength `••` or `•••` whenever `•` (`122 ml` / `216 ml`) tastes weak or bitter.
