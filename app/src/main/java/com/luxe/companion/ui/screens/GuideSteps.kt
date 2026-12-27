package com.luxe.companion.ui.screens

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.luxe.companion.R
import com.luxe.companion.data.BrewPrefs
import com.luxe.companion.data.machine.Basket
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.DrinkKind
import com.luxe.companion.data.machine.Froth
import com.luxe.companion.data.machine.FrothMode
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.MachineProfile
import com.luxe.companion.data.machine.MyDrinks
import com.luxe.companion.ui.components.glassOf
import com.luxe.companion.ui.theme.LocalAppLocale
import com.luxe.companion.ui.theme.LocalMachineProfile
import java.util.Locale
import kotlin.math.roundToInt

/*
 * One line of steps for the whole drink: what goes in the glass, the coffee, the milk, the finish. The recipe's own steps
 * ([recipeSteps]) with the espresso's six opened up in place, each told as two or three things to do, with why. The web's
 * twin is guidesteps.ts: change both sides together.
 */

/** The picture that goes with a sentence. */
internal enum class Pic { BASKET, WHEEL, PANEL, TAMP, LOCK, SELECT, BREW, JUG, FROTH, FROTH_GO, SIZE, DOTS, START, TURN, GLASS, CUP, POUR }

internal class Beat(val text: String, val pic: Pic)

internal enum class Phase(@StringRes val label: Int) {
    GLASS(R.string.g_s_glass), COFFEE(R.string.fact_coffee), MILK(R.string.fact_milk), FINISH(R.string.g_s_finish)
}

/** What a step is about. The first six are the shot's, in the order Ninja's photos and clips are filed by (1 basket … 6 brew). */
internal enum class StepKey { BASKET, GRIND, TAMP, LOCK, SELECT, BREW, JUG, FROTH, OTHER }

internal class GStep(
    val key: StepKey, val phase: Phase, val short: String, val title: String, val beats: List<Beat>, val why: String? = null,
    /** A froth step the machine ends with its three beeps: the guide listens for them. */
    val ear: Boolean = false,
    /** The recipe's own step this one tells, for the scale; -1 for the shot's. */
    val src: Int = -1,
    val weigh: com.luxe.companion.scale.WeighTask.Fill? = null,
)

/** The steps, the espresso among them, and for each layer of the glass the step that pours it. */
internal class Guided(val steps: List<GStep>, val base: Drink?, val pours: List<Int>)

/** The espresso a drink brews. [canSingle]: it may be made with one coffee; [single]: it is. */
internal class GuideBase(val base: Drink?, val canSingle: Boolean, val single: Boolean)

internal fun singleKey(d: Drink) = "recipe.single.${d.id}"

internal fun guideBase(d: Drink, p: MachineProfile, settings: Map<String, String>): GuideBase {
    if (d.hasBrewGuide) return GuideBase(d, canSingle = false, single = false)
    val double = espressoBase(d)
    val can = double?.id == "espresso_double" && p.hasSingleBasket && d.mine == null
    val single = can && settings[singleKey(d)] == "yes"
    return GuideBase(if (single) MachineFacts.SINGLE_ESPRESSO else double, can, single)
}

private val SENTENCE = Regex("(?<!(?:^|[\\s(])\\p{L}\\.)(?<=[.:;])\\s+(?=[\\p{Lu}*¿¡])")

/** A step's detail as its sentences, one thing to do each (never cut after a single letter: "z. B."). */
internal fun sentences(s: String): List<String> = s.split(SENTENCE).map { it.trim() }.filter { it.isNotEmpty() }
    .fold(emptyList()) { a, x -> if (a.isNotEmpty() && x.length < 6) a.dropLast(1) + "${a.last()} $x" else a + x } // "Temp: LO." is one

/** A step's name on the line of steps, from its title's name in strings.xml. */
private val SHORT = listOf(
    "basket" to R.string.step_short_basket, "_size$" to R.string.g_s_size, "filter_strength$" to R.string.strength, "filter_grind$" to R.string.g_s_grind,
    "_tamp$" to R.string.step_short_tamp, "^gs_wand_purge$" to R.string.g_s_ready, "^gs_wand_heat$|_temp$" to R.string.g_s_heat, "_clean$" to R.string.g_s_clean,
    "^gs_hw_go$" to R.string.h2_start, "^gs_froth_type$" to R.string.fact_milk, "^gs_froth_go$|^rs_froth$|stretch|_shake$" to R.string.g_s_froth, "jug" to R.string.rc_tag_jug,
    "coldbrew$|filter_classic$|filter_brew$|_brew$" to R.string.step_short_brew, "^gs_ice$" to R.string.g_s_ice, "pour$|strain$|tray$" to R.string.g_s_pour,
    "milk$" to R.string.fact_milk, "_mix$|_stir$" to R.string.g_s_stir, "top$|foam$|finish$" to R.string.g_s_finish, "_cup$|_tea$" to R.string.g_s_cup,
    "glass$|paste$|sugar$|vanilla$|shaker$" to R.string.g_s_glass,
).map { (r, s) -> Regex(r) to s }

@StringRes
internal fun shortOf(k: String): Int? = when (k) {
    "gs_hw_temp" -> R.string.g_s_temp
    "cs_shk_shake", "cs_em_shake" -> R.string.g_s_finish
    else -> SHORT.firstOrNull { it.first.containsMatchIn(k) }?.second
}

/** The grind to set for [b]: your own number, else the machine's, else the middle of the dial; and the machine's. */
internal fun grindOf(settings: Map<String, String>, scope: String, b: Drink, p: MachineProfile): Pair<Int, Int?> {
    val rec = BrewPrefs.rec(settings, scope, b.id, p.grindMax)
    return (BrewPrefs.mine(settings, scope, b.id, p.grindMax) ?: rec ?: p.grindDefault) to rec
}

@Composable
private fun coffeeSteps(b: Drink, p: MachineProfile, settings: Map<String, String>, scope: String, own: RStep?): List<GStep> {
    val (grind, rec) = grindOf(settings, scope, b, p)
    val strength = savedStrength(settings, b)
    val titles = brewSteps(b, strength, grind, rec, p).map { it.first }
    val pro = p.hasIntegratedTamper
    val basket = stringResource((b.basket ?: Basket.DOUBLE).nameRes).let { if (LocalAppLocale.current.language == Locale.GERMAN.language) it else it.lowercase() }

    @Composable fun step(key: StepKey, short: Int, title: String, beats: List<Beat>, why: String) = GStep(key, Phase.COFFEE, stringResource(short), title, beats, why)
    // A recipe that says where its shot goes (on the syrup, aside, over ice) says it here, in place of "your cup".
    val into = if (own != null && own.k != "rs_brew") sentences(own.detail).map { Beat(it, Pic.GLASS) } else listOf(Beat(stringResource(R.string.gb_brew_1), Pic.BREW))
    return listOf(
        step(
            StepKey.BASKET, R.string.step_short_basket, titles[0],
            listOfNotNull(
                Beat(stringResource(R.string.gb_basket_1, basket), Pic.BASKET),
                if (pro) null else Beat(stringResource(R.string.gb_basket_2), Pic.BASKET),
                Beat(stringResource(R.string.gb_basket_3), Pic.BASKET),
            ),
            stringResource(R.string.gw_basket),
        ),
        step(
            StepKey.GRIND, R.string.g_s_grind, titles[1],
            listOf(
                Beat(stringResource(R.string.gb_grind_1, grind), Pic.WHEEL),
                Beat(b.doseG?.let { stringResource(R.string.gb_grind_2g, num(it)) } ?: stringResource(R.string.gb_grind_2), Pic.PANEL),
            ),
            if (rec == null) stringResource(R.string.gw_grind_none) else if (rec == grind) stringResource(R.string.gw_grind_same, grind) else stringResource(R.string.gw_grind_own, rec, grind),
        ),
        step(
            StepKey.TAMP, R.string.step_short_tamp, titles[2],
            (if (pro) listOf(R.string.gb_tamp_pro_1, R.string.gb_tamp_pro_2)
            else listOf(R.string.gb_tamp_1, R.string.gb_tamp_2, if (b.basket == Basket.LUXE) R.string.gb_tamp_quad else R.string.gb_tamp_3)).map { Beat(stringResource(it), Pic.TAMP) },
            stringResource(if (pro) R.string.gw_tamp_pro else R.string.gw_tamp),
        ),
        step(StepKey.LOCK, R.string.step_short_lock, titles[3], listOf(R.string.gb_lock_1, R.string.gb_lock_2).map { Beat(stringResource(it), Pic.LOCK) }, stringResource(R.string.gw_lock)),
        step(
            StepKey.SELECT, R.string.step_short_select, titles[4],
            listOf(Beat(stringResource(R.string.gb_select_1, stringResource(menuWord(b))), Pic.SELECT), Beat(stringResource(R.string.gb_select_2, "•".repeat(strength.dots)), Pic.SELECT)),
            stringResource(R.string.gw_select),
        ),
        step(
            StepKey.BREW, R.string.step_short_brew, stringResource(R.string.g_brew_title), into + Beat(stringResource(R.string.gb_brew_2), Pic.BREW),
            if (b.kind == DrinkKind.AMERICANO) stringResource(R.string.timer_water) + "." else stringResource(R.string.gw_brew),
        ),
    )
}

/** The picture of each sentence of a step outside the espresso: the button it names, else the glass, away from the machine. */
internal fun picsOf(k: String, froth: Boolean, jug: Boolean, milky: Boolean): List<Pic> = when {
    froth || k == "gs_froth_type" -> listOf(Pic.FROTH)
    jug -> listOf(Pic.JUG)
    "basket" in k -> listOf(Pic.BASKET)
    k == "gs_filter_size" -> listOf(Pic.SIZE)
    k == "gs_filter_strength" -> listOf(Pic.DOTS)
    k == "gs_filter_grind" -> listOf(Pic.WHEEL, Pic.PANEL)
    k == "gs_filter_tamp" -> listOf(Pic.TAMP)
    k == "gs_filter_brew" -> listOf(Pic.TURN, Pic.START)
    k == "gs_hw_go" -> listOf(Pic.START)
    k == "rs_filter_classic" || k == "rs_coldbrew" -> listOf(Pic.SIZE, Pic.START)
    k.endsWith("_milk") || (milky && k.endsWith("pour")) -> listOf(Pic.POUR)
    else -> listOf(Pic.CUP)
}

@Composable
private fun frothBeats(r: RStep, d: Drink, p: MachineProfile): List<Beat> {
    if (r.k == "gs_froth_go") return sentences(r.detail).map { Beat(it, Pic.FROTH_GO) }
    val name = stringResource(r.foam!!.nameRes)
    return listOf(
        Beat(stringResource(d.mine?.let { if (it.plant) R.string.gb_froth_plant else R.string.gb_froth_dairy } ?: R.string.gb_froth_1), Pic.FROTH),
        Beat(stringResource(R.string.gb_froth_2), Pic.JUG),
        Beat(stringResource(if (p.isMini) R.string.gb_froth_3_plus else R.string.gb_froth_3, name), Pic.FROTH_GO),
    )
}

private val COFFEE_K = Regex("filter|coldbrew|_brew$")

@Composable
internal fun guideSteps(d: Drink, settings: Map<String, String>, scope: String): Guided {
    val p = LocalMachineProfile.current
    val g = guideBase(d, p, settings)
    val base = g.base
    val milk = baseMilk(d)?.let { if (g.single) (it * .5).roundToInt() else it }
    val grind = base?.let { b -> BrewPrefs.mine(settings, scope, b.id, p.grindMax) ?: BrewPrefs.rec(settings, scope, b.id, p.grindMax) }
    val src = if (base === d) listOf(RStep("rs_brew", "", "", guide = true)) else recipeSteps(d, base, milk, grind, BrewPrefs.temp(settings, scope).label)
    val out = mutableListOf<GStep>()
    val at = IntArray(src.size) // recipe step → our step
    val firstCoffee = src.indexOfFirst { it.guide || COFFEE_K.containsMatchIn(it.k) }
    src.forEachIndexed { i, r ->
        if (r.k == "rs_basket" && base != null) { at[i] = out.size; return@forEachIndexed } // opened up with the shot
        if (r.guide && base != null) {
            out += coffeeSteps(base, p, settings, scope, if (base === d) null else r)
            at[i] = out.lastIndex
            return@forEachIndexed
        }
        at[i] = out.size
        val jug = r.k == "rs_jug" || r.k == "rs_jug_min" || r.k == "rs_jug_max"
        val phase = when {
            Regex("jug|froth|wand").containsMatchIn(r.k) -> Phase.MILK
            Regex("filter|coldbrew|_brew$|^gs_ice$|^rs_basket$").containsMatchIn(r.k) -> Phase.COFFEE
            i < firstCoffee -> Phase.GLASS
            else -> Phase.FINISH
        }
        val pics = picsOf(r.k, r.froth, "jug" in r.k && p.frothMode != FrothMode.MANUAL, src.take(i).any { it.froth || "stretch" in it.k || "wand" in it.k })
        out += GStep(
            key = if (r.froth) StepKey.FROTH else if (jug) StepKey.JUG else StepKey.OTHER, phase = phase,
            short = stringResource(shortOf(r.k) ?: if (i == src.lastIndex) R.string.g_s_finish else if (i < firstCoffee) R.string.g_s_glass else R.string.g_s_pour),
            title = r.title, beats = if (r.froth) frothBeats(r, d, p) else sentences(r.detail).mapIndexed { n, x -> Beat(x, pics[n.coerceAtMost(pics.lastIndex)]) },
            why = if (jug) stringResource(R.string.gw_jug) else if (r.froth) stringResource(if (r.foam == Froth.COLD_FOAM) R.string.gw_froth_cold else R.string.gw_froth) else null,
            ear = r.froth, src = i, weigh = r.weigh,
        )
    }
    val last = src.lastIndex
    val layers = glassOf(d).layers
    val raw = d.mine?.let { MyDrinks.pours(it) } ?: pourMap(d.id).takeIf { d.kind == DrinkKind.RECIPE }.let { m -> layers.indices.map { m?.getOrNull(it) ?: last } }
    return Guided(out, base, raw.map { at[it.coerceIn(0, last)].coerceIn(0, out.lastIndex) })
}

/** What matters before you start, in words: grind, coffee in, coffee out, milk. */
@Composable
internal fun drinkFacts(d: Drink, settings: Map<String, String>, scope: String): List<Pair<String, String>> {
    val p = LocalMachineProfile.current
    val g = guideBase(d, p, settings)
    val milk = baseMilk(d) ?: d.mine?.milkMl
    return listOfNotNull(
        g.base?.let { stringResource(R.string.fact_grind) to grindOf(settings, scope, it, p).first.toString() },
        g.base?.doseG?.let { stringResource(R.string.fact_coffee) to stringResource(R.string.value_g, num(it)) },
        g.base?.let { b -> b.outputFor(savedStrength(settings, b))?.let { stringResource(R.string.fact_cup) to stringResource(R.string.value_ml, num(it)) } },
        milk?.takeIf { it > 0 }?.let { stringResource(R.string.fact_milk) to stringResource(R.string.value_ml, num((if (g.single) it / 2.0 else it.toDouble()).roundToInt().toDouble())) },
    )
}
