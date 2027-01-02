# ES601EU machine facts (from the official manual)

Source: Ninja "ES600EU Series" owner's guide, ninjakitchen.eu, 179 pages, 11 languages.
English section is PDF pages 35–48 (printed pages 68–95). Read on 2026-11-10 via
https://www.manualpdf.in/ninja/luxe-cafe-premier-es601/manual?p=35 … p=48.

**This file is the source of truth for the app's engine.** Community tips
(`ninja_luxe_es601eu_reddit_guide.md`) are layered on top as optional advice and
must never override a value here. Where the manual says "may vary by model",
the item is marked VERIFY and must be confirmed on the user's unit.

Not read: the tail of the troubleshooting guide after "pulsing/thumping sound"
(printed pages 95+). The UK manual's version of that tail is summarised at the end.

## Control panel

POWER, START GRIND, progress bar, froth dial / START FROTH, PURGE, CLEAN, MILK TYPE,
SIZE, centre dial / START BREW, **HOT WATER**, STRENGTH, DESCALE. Grind dial is on
the side. Left of the panel shows CURRENT and RECOMMENDED grind size.

Notifications: ADD BEANS, INSTALL PORTAFILTER, INSTALL FUNNEL, INSTALL HOPPER,
ADD WATER, INSTALL JUG, RINSE, PURGE, DESCALE, CLEAN. TAMP flashes after grinding.
No numeric error codes are documented.

## Baskets

| Basket | Drinks |
| --- | --- |
| Single (VERIFY: "not available on all models") | Espresso, cold-pressed |
| Double (pre-installed) | Espresso, cold-pressed |
| Luxe | Quad espresso, quad cold-pressed, all coffee (filter) drinks |

Owner's unit (confirmed by owner): single, double and luxe baskets all present; no
Extra-Thick Froth (froth styles are steamed, thin, thick, cold foam). Americano basket
compatibility is not stated in the manual and the owner is unsure: VERIFY.

The machine detects the installed basket in the grinding cradle, tares it, and only
lights the brew options valid for that basket. Dosing is by weight.

## Espresso volumes (preset)

| Drink | Dose | Output |
| --- | --- | --- |
| Single espresso | 9 g | 22.5 ml |
| Double espresso | 18 g | 45 ml |
| Double cold-pressed | 18 g | 45 ml |
| Quad espresso | 40 g | 90 ml |
| Quad cold-pressed | 40 g | 90 ml |

"Changing your espresso strength will impact your output volume." Outputs above are
at the default strength.

## Americano volumes (EU model has this built in)

| Drink | • (default) | •• | ••• |
| --- | --- | --- | --- |
| Single americano | 122 ml | 68 ml | 36 ml |
| Double americano | 216 ml | 135 ml | 108 ml |
| Quad americano | 414 ml | 258 ml | 207 ml |

Note the americano default is one dot, unlike espresso (two dots).

Who has it (checked 2027-01-02, after issue #80). The americano needs the machine's own hot water:

| Machine | Americano and hot water | Source |
| --- | --- | --- |
| ES601 sold in the EU and UK | yes | this manual; Australia's ES601ANZ guide has the same table, named "long black" |
| ES601 sold in the US and Canada | no | US ES600 series guide (no HOT WATER button); Ninja's FAQ: "There is no hot water on the ES600 series" |
| ES701, everywhere | yes | US ES700 guide: single 2.3 oz, double 4.5 oz, quad 10.1 oz |
| ES501, everywhere | no | Canada's ES501C guide; ES501EU from coffeeness.de's comparison table only |
| Minis | no americano; hot water only on the ES352 | `luxe-mini-facts.md` |

The US ES701 table matches the two-dot column above, not the one-dot one. Its default strength: VERIFY.

## Filter coffee and cold drinks

Styles: Classic, Rich, Over Ice, Cold Brew. Over Ice / Cold Brew: fill the cup with ice
before brewing. Sizes: S 175 ml, S+ 235, M 295, M+ 355, L 415, L+ 475, XL 530.
The manual's table does not clearly map which sizes each style allows: VERIFY on the unit.

## Hot water on demand

HOT WATER button, centre dial sets temperature (• low, •• medium default, ••• high),
START BREW starts and stops. Dispenses 200 ml if not stopped.

## Strength (STRENGTH button)

Espresso, water-to-grounds ratio:
- • taller, less concentrated: 4:1
- •• default: 2.5:1
- ••• shorter, more concentrated: 2:1

Coffee: • mild (less beans ground), •• default, ••• bold (more beans ground).

## Grind

- 25 = coarsest, 1 = finest. Coarser for coffee drinks, finer for espresso.
- Barista Assist recommends a grind "based on the beans and previous brew output".
  The user turns the side dial so CURRENT matches RECOMMENDED, then START GRIND.
- Espresso only: the recommendation changes over time. New beans or a refill can take
  2–3 brews to settle; it also shifts as beans age. "This is normal."
- Large coarse↔fine changes may run the grinder briefly to prevent jamming (only with
  the portafilter in the cradle).
- After a grind the machine is locked to that style and size. To change: pour out the
  grounds, power off and on, select again.
- Switching beans: empty hopper, refit, portafilter+funnel in cradle, hold START GRIND
  to clear leftovers, add new beans.

## Tamping

- Tamp all espresso drinks and L+ / XL filter sizes. For S–L filter sizes just shake
  level, no tamp.
- Keep the funnel on, portafilter on a solid level protected surface, press the assisted
  tamper "all the way down until it meets the funnel".
- Quad: tamp with funnel on, remove funnel, tamp once more.
- The manual gives no visual criteria for a good puck. Any puck-quality rules in the app
  are our own / community heuristics, not manual facts.

## Brewing notes

- Align orange dot on portafilter with orange dot on group head, turn to the lock arrow.
- Quad shots may leave water on the puck: "This is normal."
- Temperature control is not available for over ice, cold brew, cold-pressed.
- Proper extraction per the manual: slow consistent pour, caramel-coloured liquid, crema
  layer still fully visible when the cup is tilted. The manual gives **no shot-time
  targets**; time targets in the app come from community advice only.
- RINSE: a cold drink right after a hot one triggers a ~250 ml rinse (cup ≥ 355 ml,
  portafilter removed). Brew cold drinks first to avoid it.
- Pre-heat tip: run a water-only double shot through the portafilter into the cup.

## Froth

Styles: Steamed Milk, Thin Froth, Thick Froth, Extra-Thick Froth (VERIFY: "not available
on all models"), Cold Foam. MILK TYPE: dairy or plant-based. Do not exceed the max line;
whisk installed. Froth can be queued during a brew; cold foam can run during a brew.
Manual frothing: steamed-milk setting, hold START FROTH 3 s. Wand auto-purges when
pushed down. Tips: whole milk or barista plant milk, cold milk, room-temperature dry jug;
UHT milk varies; coconut milk will not hold froth.
Jug lines (not in the manual; read off the owner's ES601EU jug, 2026-11-19): **MIN 65 ml,
MAX 235 ml**.

## Additional settings (hold SIZE 3 s, dial to choose, START BREW to select)

| Item | Setting | Options |
| --- | --- | --- |
| _h01 | Beeps | ON (default) / OFF |
| _h02 | Eco mode (boiler off after brewing) | ON / OFF (default) |
| _h03 | Recommended grind size **display** | ON (default) / OFF |
| _h04 | Barista Assist reset (recommendation back to default) | NO / YES |
| _h05 | Factory reset | NO / YES |
| _h06 | Brew temperature | LO / M (default) / HI |
| _h07 | Froth temperature | LO / M (default) / HI |
| _h08 | Hard water (re-run hardness setup) | hd 0 … hd 5 |

Brew temperature guidance: low or medium for darker roasts, medium or high for lighter.

## Maintenance

- Water hardness: test strip, 0–5 purple squares → hd 0–5, sets descale timing.
- Water filter: replace on a 2-month date dial.
- Drip tray: empty when the orange indicator shows; holds bypass from up to 6 cappuccinos.
- Clean cycle: when CLEAN lights or quality drops. ~6 min, cleaning disc + 1 tablet on
  the double basket, reservoir to max.
- Descale: when DESCALE lights. ~90 min. Descale powder in 1.1 L water, or 500 ml white
  vinegar topped to the Descale line. Double basket, jug on platform with wand in, cup
  ≥ 550 ml. Then flush: M+ Classic brew, then PURGE with jug removed.
- Grinder: remove hopper, turn upper burr counterclockwise to ALIGN arrow, lift out,
  brush only, never water.
- Shower screen: one Phillips screw; clean with soap and water. Replace gasket if leaking
  at the portafilter.
- No fixed day/cup intervals are given; everything is indicator-driven.

## Troubleshooting (manual wording, condensed)

- No water from portafilter: low water (luxe basket needs 533 ml; others to min line),
  reservoir not seated, still warming, grind too fine, needs descale.
- Slow / small stream: grind too fine, basket clogged, needs descale.
- Very fast stream: grind too coarse, tamped too lightly.
- Runs around portafilter edge: not locked correctly, grounds on rim, group seal worn.
- No crema: tamped too lightly, grind too coarse, stale beans (use within 20 days of
  roast date), basket holes blocked.
- Coffee not hot enough: preheat portafilter and cup, raise _h06, descale.
- Frothing won't start: warming up, low water, wand not down in jug, milk below min line.
- Drip tray fills fast: normal bypass plus wand purges.
- From the UK manual's version of the remaining pages (not re-read in the EU one, VERIFY):
  bitter/acidic → match recommended grind, change ratio, change brew temperature; auto
  shut-off after 20 minutes; grinder loud → whole beans only, no cold/frozen beans.

## Official recipe sticker (photo of the owner's machine, 2026-11-10)

These ship with the machine, so they are the first-party recipe set.

| Drink | Coffee | Milk | Froth |
| --- | --- | --- | --- |
| Flat white | Double espresso | 120 ml | Thin froth |
| Cappuccino | Double espresso | 150 ml | Thick froth |
| Latte | Double espresso | 240 ml | Thin froth |
| Café au lait | Filter coffee | Equal parts milk | Steamed milk |
| Cold brew and cold foam | Cold brew | 60 ml cream and 30 ml milk | Cold foam |
| Hot cocoa | 1 packet hot cocoa | 150 ml milk | Thick froth |

The sticker also lists the sizes S 175, S+ 235, M 295, M+ 355, L 415, L+ 475, XL 530 ml
and confirms the steamed-milk setting. The owner usually uses the single basket, while
these recipes specify a double.

## Where the community guide disagrees with the manual

| Topic | Community guide | Manual (wins) |
| --- | --- | --- |
| Brew temperature | Hold STRENGTH 3 s | _h06 |
| _h03 | Turns Barista Assist off | Only hides the recommended-grind display |
| _h06 / _h07 | Froth temp / water hardness | Brew temp / froth temp; hardness is _h08 |
| Eco mode default | ON | OFF |
| Bean freshness | 7–28 days post roast | Within 20 days of roast date |
| Shot time targets | 25–30 s total, 17–22 s from first drip | None given |
