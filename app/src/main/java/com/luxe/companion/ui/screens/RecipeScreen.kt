package com.luxe.companion.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.BrewPrefs
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.DrinkKind
import com.luxe.companion.data.machine.Froth
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.ui.components.DrinkGlass
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.Layer
import com.luxe.companion.ui.components.LinkAction
import com.luxe.companion.ui.components.Liquid
import com.luxe.companion.ui.components.NoteCard
import com.luxe.companion.ui.components.NumberDisc
import com.luxe.companion.ui.components.Segmented
import com.luxe.companion.ui.components.Tag
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.glassOf
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.DmSans
import com.luxe.companion.ui.theme.LocalLuxe
import kotlin.math.roundToInt

private class RStep(val title: String, val detail: String, val guide: Boolean = false)

/** Espresso base of a recipe, when it has one (the single variant is built from it). */
private fun espressoBase(d: Drink): Drink? = when {
    d.recipe?.base?.startsWith("espresso") == true -> MachineFacts.drink(d.recipe.base)
    d.id == "cr_brown_sugar" -> MachineFacts.drink("espresso_double")
    else -> null
}

/** Milk of the double version, used for the coffee-to-milk ratio of the single version. */
private fun baseMilk(d: Drink): Int? = d.recipe?.milkMl ?: if (d.id == "cr_brown_sugar") 165 else null

@Composable
fun RecipeScreen(vm: LuxeViewModel, recipe: Drink, onGuide: (Drink) -> Unit, onDone: () -> Unit) {
    val c = LocalLuxe.current
    val settings by vm.settings.collectAsState()
    val bean by vm.activeBean.collectAsState()
    val usualId by vm.usualDrinkId.collectAsState()
    val community = recipe.recipe == null && recipe.kind == DrinkKind.RECIPE
    val doubleBase = espressoBase(recipe)
    var single by rememberSaveable(recipe.id) { mutableStateOf(false) }
    val base = if (single && doubleBase != null) MachineFacts.SINGLE_ESPRESSO else doubleBase
    val scale = if (single) .5 else 1.0
    val milk = baseMilk(recipe)?.let { (it * scale).roundToInt() }
    val grind = base?.let { b ->
        val scope = BrewPrefs.scope(bean)
        BrewPrefs.mine(settings, scope, b.id) ?: BrewPrefs.rec(settings, scope, b.id)
    }

    val temp = BrewPrefs.temp(settings, BrewPrefs.scope(bean)).label
    val steps = recipeSteps(recipe, base, milk, grind, temp)
    val guide = recipe.kind != DrinkKind.RECIPE
    var step by rememberSaveable(recipe.id, single) { mutableIntStateOf(0) }
    val cur = step.coerceIn(0, steps.lastIndex)

    val usuallySingle = doubleBase != null && !single && usualId == MachineFacts.SINGLE_ESPRESSO.id
    fun forward() { if (cur == steps.lastIndex) onDone() else step = cur + 1 }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        /* ----- the glass (or the jug) and what goes in ----- */
        Column(
            Modifier.width(240.dp).fillMaxHeight().glass(24.dp).padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Lab(
                stringResource(if (guide) R.string.rc_source_manual else if (community) R.string.rc_source_community else R.string.rc_source_card),
                color = if (community && !guide) c.acc else c.mute,
                maxLines = 2,
            )
            H(stringResource(recipe.nameRes), 26.sp, maxLines = 3)
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomStart) {
                key(recipe.id, single) {
                    if (recipe.kind == DrinkKind.FROTH) Jug(Modifier.fillMaxSize())
                    else LabelledGlass(recipe, base, milk)
                }
            }
            if (recipe.kind == DrinkKind.FILTER) DoseStepper(settings["filter.dose.${recipe.id}"]?.toDoubleOrNull()) { vm.put("filter.dose.${recipe.id}", it) }
            else Facts(recipe, base, milk)
        }

        /* ----- cook mode: done steps fold into the dots, the open one is big, the next ones dimmed ----- */
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth().height(44.dp).padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Lab(stringResource(R.string.rc_step_of, cur + 1, steps.size), Modifier.weight(1f))
                if (doubleBase != null) {
                    Segmented(
                        listOf(stringResource(R.string.rc_double), stringResource(R.string.rc_single)),
                        if (single) 1 else 0,
                    ) { single = it == 1 }
                }
            }
            Column(Modifier.weight(1f).fillMaxWidth().clipToBounds(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val s = steps[cur]
                // The open step takes the height its text needs (scrolling past the column); the steps
                // still to come share what is left and are cut off at the bottom when there is no room.
                OpenRecipeStep(
                    cur + 1, s,
                    note = if (cur == 0 && usuallySingle) stringResource(R.string.rc_usually_single) else null,
                    modifier = Modifier,
                    onGuide = { base?.let { vm.recipeFor = recipe; onGuide(it) } },
                    onClick = ::forward,
                )
                Column(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                    for (i in cur + 1..steps.lastIndex) {
                        UpcomingStep(i + 1, steps[i].title) { step = i }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                StepDotsRow(steps.size, cur) { step = it }
                Spacer(Modifier.weight(1f))
                // No way back from the first step: there is nothing behind it.
                if (cur > 0) LinkAction(stringResource(R.string.rc_back), arrow = false, modifier = Modifier.padding(end = 8.dp)) { step = cur - 1 }
                Cta(stringResource(if (cur == steps.lastIndex) R.string.rc_done else R.string.rc_next), Modifier.width(250.dp), onClick = ::forward)
            }
        }
    }
}

@Composable
private fun recipeSteps(d: Drink, base: Drink?, milk: Int?, grind: Int?, temp: String): List<RStep> {
    @Composable fun s(t: Int, dt: Int) = RStep(stringResource(t), stringResource(dt))
    val baseName = base?.let { stringResource(it.nameRes).lowercase() } ?: ""

    @Composable fun basketStep(): RStep = RStep(
        stringResource(R.string.rs_basket, stringResource(base!!.basket!!.nameRes).lowercase()),
        stringResource(R.string.rs_basket_detail_esp, baseName, num(base.doseG ?: 0.0), num(base.outputMl.values.firstOrNull() ?: 0.0)),
    )

    @Composable fun brewStep(): RStep = RStep(
        stringResource(R.string.rs_brew, baseName),
        if (grind != null) stringResource(R.string.rs_brew_detail, grind.toString()) else stringResource(R.string.rs_brew_detail_nogrind),
        guide = true,
    )

    /** Fill the jug between its MIN and MAX lines (65 / 235 ml on the owner's jug). */
    @Composable fun jugStep(m: Int): RStep = when {
        m < MachineFacts.JUG_MIN_ML -> RStep(stringResource(R.string.rs_jug_min), stringResource(R.string.rs_jug_min_detail, m, MachineFacts.JUG_MIN_ML))
        m > MachineFacts.JUG_MAX_ML -> RStep(stringResource(R.string.rs_jug_max), stringResource(R.string.rs_jug_max_detail, m, MachineFacts.JUG_MAX_ML))
        else -> RStep(stringResource(R.string.rs_jug, m), stringResource(R.string.rs_jug_detail))
    }

    @Composable fun frothStep(f: Froth) = RStep(stringResource(R.string.rs_froth, stringResource(f.nameRes)), stringResource(R.string.rs_froth_detail))

    return when (d.id) {
        "recipe_flat_white", "recipe_cappuccino", "recipe_latte" -> buildList {
            add(basketStep()); add(brewStep()); add(jugStep(milk!!)); add(frothStep(d.froth!!))
            val partial = milk < MachineFacts.JUG_MIN_ML
            add(RStep(stringResource(R.string.rs_pour), if (partial) stringResource(R.string.rs_pour_part, milk) else stringResource(R.string.rs_pour_detail)))
        }
        "recipe_cafe_au_lait" -> listOf(
            s(R.string.rs_filter_basket, R.string.rs_filter_basket_detail),
            s(R.string.rs_filter_classic, R.string.rs_filter_classic_detail),
            s(R.string.rs_aulait_jug, R.string.rs_aulait_jug_detail),
            frothStep(Froth.STEAMED),
            RStep(stringResource(R.string.rs_pour), stringResource(R.string.rs_aulait_pour_detail)),
        )
        "recipe_cold_brew_foam" -> listOf(
            s(R.string.rs_filter_basket, R.string.rs_filter_basket_detail),
            s(R.string.rs_coldbrew, R.string.rs_coldbrew_detail),
            s(R.string.rs_cream_jug, R.string.rs_cream_jug_detail),
            frothStep(Froth.COLD_FOAM),
            RStep(stringResource(R.string.rs_pour), stringResource(R.string.rs_foam_top)),
        )
        "recipe_hot_cocoa" -> listOf(
            s(R.string.rs_cocoa_cup, R.string.rs_cocoa_cup_detail),
            RStep(stringResource(R.string.rs_jug, 150), stringResource(R.string.rs_jug_detail)),
            frothStep(Froth.THICK),
            RStep(stringResource(R.string.rs_pour), stringResource(R.string.rs_cocoa_pour)),
        )
        "cr_matcha_cloud" -> listOf(
            s(R.string.cs_cloud_jug, R.string.cs_cloud_jug_detail),
            frothStep(Froth.COLD_FOAM),
            s(R.string.cs_cloud_glass, R.string.cs_cloud_glass_detail),
            RStep(stringResource(R.string.rs_pour), stringResource(R.string.cs_cloud_pour)),
        )
        "cr_matcha_hot" -> listOf(
            s(R.string.cs_hot_jug, R.string.cs_hot_jug_detail),
            frothStep(Froth.STEAMED),
            RStep(stringResource(R.string.rs_pour), stringResource(R.string.cs_hot_pour)),
        )
        "cr_matcha_iced" -> listOf(
            s(R.string.cs_iced_paste, R.string.cs_iced_paste_detail),
            s(R.string.cs_iced_milk, R.string.cs_iced_milk_detail),
            s(R.string.cs_iced_foam, R.string.cs_iced_foam_detail),
        )
        "cr_brown_sugar" -> listOf(
            s(R.string.cs_bs_glass, R.string.cs_bs_glass_detail),
            basketStep(),
            RStep(stringResource(R.string.cs_bs_brew, baseName), stringResource(R.string.cs_bs_brew_detail), guide = true),
            RStep(stringResource(R.string.cs_bs_milk, milk ?: 165), stringResource(R.string.cs_bs_milk_detail)),
        )
        "cr_sweet_cream" -> listOf(
            s(R.string.cs_sc_jug, R.string.cs_sc_jug_detail),
            frothStep(Froth.COLD_FOAM),
            RStep(stringResource(R.string.rs_pour), stringResource(R.string.cs_on_top)),
            s(R.string.cs_sc_clean, R.string.cs_sc_clean_detail),
        )
        "cr_ice_cubes" -> listOf(
            s(R.string.rs_filter_basket, R.string.rs_filter_basket_detail),
            s(R.string.cs_ice_brew, R.string.cs_ice_brew_detail),
            s(R.string.cs_ice_tray, R.string.cs_ice_tray_detail),
        )
        else -> when (d.kind) {
            DrinkKind.FILTER -> buildList {
                add(s(R.string.rs_filter_basket, R.string.rs_filter_basket_detail))
                add(RStep(stringResource(R.string.gs_filter_size), stringResource(R.string.gs_filter_size_detail, stringResource(d.nameRes))))
                add(s(R.string.gs_filter_strength, R.string.gs_filter_strength_detail))
                add(s(R.string.gs_filter_grind, R.string.gs_filter_grind_detail))
                add(s(R.string.gs_filter_tamp, R.string.gs_filter_tamp_detail))
                if (!d.tempControl) add(s(R.string.gs_ice, R.string.gs_ice_detail))
                add(
                    RStep(
                        stringResource(R.string.gs_filter_brew),
                        if (d.tempControl) stringResource(R.string.gs_filter_brew_detail_temp, temp) else stringResource(R.string.gs_filter_brew_detail),
                    ),
                )
            }
            DrinkKind.FROTH -> listOf(
                s(R.string.gs_froth_jug, R.string.gs_froth_jug_detail),
                RStep(stringResource(R.string.gs_froth_type), stringResource(R.string.gs_froth_type_detail, stringResource(d.froth!!.nameRes))),
                RStep(
                    stringResource(R.string.gs_froth_go),
                    stringResource(if (d.froth == Froth.COLD_FOAM) R.string.gs_froth_go_cold else R.string.gs_froth_go_detail),
                ),
            )
            DrinkKind.HOT_WATER -> listOf(
                s(R.string.gs_hw_cup, R.string.gs_hw_cup_detail),
                s(R.string.gs_hw_temp, R.string.gs_hw_temp_detail),
                s(R.string.gs_hw_go, R.string.gs_hw_go_detail),
            )
            else -> emptyList()
        }
    }
}

/** Filter dose as weighed by the owner (portafilter after minus before grinding); the manual gives none. */
@Composable
private fun DoseStepper(dose: Double?, onChange: (String) -> Unit) {
    val c = LocalLuxe.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Lab(stringResource(R.string.gs_dose))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            com.luxe.companion.ui.components.RoundButton("−", "−") { onChange(((dose ?: 20.0) - 0.5).coerceAtLeast(5.0).toString()) }
            H(dose?.let { num(it) + " g" } ?: stringResource(R.string.gs_dose_unknown), 22.sp, tabular = true)
            com.luxe.companion.ui.components.RoundButton("+", "+") { onChange(((dose ?: 19.5) + 0.5).toString()) }
        }
        Txt(stringResource(R.string.gs_dose_note), size = 14.sp, color = c.mute, lineHeight = 18.sp)
    }
}

/** The open step: amber number, title, the instruction at 18 sp with amounts in bold, notes inside. */
@Composable
private fun OpenRecipeStep(n: Int, s: RStep, note: String?, modifier: Modifier, onGuide: () -> Unit, onClick: () -> Unit) {
    val c = LocalLuxe.current
    Row(
        modifier.fillMaxWidth().press(onClick = onClick).glass(22.dp).padding(start = 16.dp, end = 18.dp, top = 16.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        NumberDisc(n.toString(), 38.dp)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            H(s.title, 23.sp, maxLines = 3, modifier = Modifier.padding(top = 5.dp))
            Txt(markAmounts(s.detail), size = 18.sp, color = c.soft, lineHeight = 25.sp)
            if (note != null) NoteCard(note, inline = true)
            if (s.guide) Ghost(stringResource(R.string.rc_guide), Modifier.width(200.dp), height = 48.dp, icon = Icons.Play, onClick = onGuide)
        }
    }
}

/** A step still to come, dimmed: tap to jump to it. */
@Composable
private fun UpcomingStep(n: Int, title: String, onClick: () -> Unit) {
    val c = LocalLuxe.current
    Row(
        Modifier.fillMaxWidth().press(onClick = onClick).height(34.dp).padding(horizontal = 16.dp).graphicsLayer { alpha = .5f },
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(38.dp), contentAlignment = Alignment.Center) { H(n.toString(), 20.sp, color = c.ink, maxLines = 1) }
        Txt(title, size = 20.sp, weight = FontWeight.SemiBold, color = c.ink, maxLines = 1)
    }
}

/** Progress dots, each a touch target that jumps to its step. */
@Composable
private fun StepDotsRow(count: Int, current: Int, onPick: (Int) -> Unit) {
    val c = LocalLuxe.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        for (i in 0 until count) {
            Box(Modifier.press { onPick(i) }.height(32.dp).width(if (i == current) 30.dp else 16.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(if (i == current) 22.dp else 6.dp, 6.dp).clip(RoundedCornerShape(3.dp))
                        .background(if (i == current) c.fill else if (i < current) c.acc.copy(alpha = .5f) else c.track),
                )
            }
        }
    }
}

/** Amounts ("120 ml", "18 g", "MIN", "MAX") in bold ink inside an instruction. */
@Composable
private fun markAmounts(text: String): AnnotatedString {
    val ink = LocalLuxe.current.ink
    val re = Regex("""\d+(?:[.,]\d+)?\s?(?:ml|g|s|°C|min)\b|\bMIN\b|\bMAX\b""")
    return buildAnnotatedString {
        var at = 0
        re.findAll(text).forEach { m ->
            append(text.substring(at, m.range.first))
            withStyle(SpanStyle(color = ink, fontWeight = FontWeight.Bold)) { append(m.value) }
            at = m.range.last + 1
        }
        append(text.substring(at))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Facts(recipe: Drink, base: Drink?, milk: Int?) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (base != null) {
            Tag(
                stringResource(R.string.rc_basket_dose, stringResource(base.basket!!.shortRes).lowercase(), num(base.doseG ?: 0.0)),
                stringResource(R.string.rc_tag_basket),
            )
        }
        if (milk != null || recipe.kind == DrinkKind.FROTH || recipe.froth != null) {
            Tag(stringResource(R.string.rc_jug_range, MachineFacts.JUG_MIN_ML, MachineFacts.JUG_MAX_ML), stringResource(R.string.rc_tag_jug))
        }
    }
}

/**
 * The recipe's glass, big, with a leader line and a label for each layer: "schiuma", "120 ml latte",
 * "45 ml doppio". Labels keep at least one line apart.
 */
@Composable
private fun LabelledGlass(recipe: Drink, base: Drink?, milk: Int?) {
    val c = LocalLuxe.current
    val spec = glassOf(recipe)
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val maxH = 150f
        val scale = minOf(maxH / spec.h, 80f / spec.outerW)
        val gh = spec.h * scale
        val gw = spec.outerW * scale
        val labels = spec.layers.map { layerLabel(it, base, milk) }
        Box(Modifier.fillMaxWidth().height((gh + 14f).dp)) {
            DrinkGlass(spec, scale, Modifier.padding(start = 6.dp, top = 10.dp), steam = spec.hot, delayMs = 120)
            // Centre of each layer, bottom-up, then pushed apart so two labels never touch.
            val total = spec.layers.sumOf { it.f.toDouble() }.toFloat()
            var acc = 0f
            val centres = spec.layers.map { l -> val y = gh - gh * (acc + l.f / 2f); acc += l.f; y }.toMutableList()
            for (i in 1 until centres.size) if (centres[i - 1] - centres[i] < 22f) centres[i] = centres[i - 1] - 22f
            labels.forEachIndexed { i, label ->
                if (label == null) return@forEachIndexed
                val y = centres[i] + 10f - 10f
                Row(
                    Modifier.padding(start = (gw + 16f).dp, top = (y + 10f - 9f).coerceAtLeast(0f).dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.width(14.dp).height(1.dp).background(c.edge))
                    Txt(label, size = 14.sp, color = c.ink, maxLines = 1)
                }
            }
            if (total <= 0f) Spacer(Modifier)
        }
    }
}

@Composable
private fun layerLabel(l: Layer, base: Drink?, milk: Int?): AnnotatedString? {
    val ink = LocalLuxe.current.ink
    fun bold(amount: String, rest: String) = buildAnnotatedString {
        withStyle(SpanStyle(color = ink, fontWeight = FontWeight.Bold)) { append(amount) }
        append(rest)
    }
    return when (l.color) {
        Liquid.Foam -> AnnotatedString(stringResource(R.string.rc_l_foam))
        Liquid.Milk -> if (milk != null) bold(stringResource(R.string.rc_l_milk_ml, milk), stringResource(R.string.rc_l_milk)) else AnnotatedString(stringResource(R.string.rc_l_milk))
        Liquid.Coffee, Liquid.Filter, Liquid.ColdBrew, Liquid.Americano -> {
            val out = base?.outputMl?.values?.firstOrNull()
            if (out != null) bold(num(out) + " ml ", stringResource(base.basket!!.shortRes).lowercase()) else AnnotatedString(stringResource(R.string.rc_l_coffee))
        }
        Liquid.Matcha -> AnnotatedString(stringResource(R.string.rc_l_matcha))
        Liquid.Cocoa -> AnnotatedString(stringResource(R.string.rc_l_cocoa))
        Liquid.Syrup -> AnnotatedString(stringResource(R.string.rc_l_syrup))
        else -> if (l.ice) AnnotatedString(stringResource(R.string.rc_l_ice)) else null
    }
}

/** The milk jug with its MIN and MAX lines (owner-measured 65 / 235 ml), milk between them. */
@Composable
private fun Jug(modifier: Modifier) {
    val c = LocalLuxe.current
    val minLabel = stringResource(R.string.rc_jug_min, MachineFacts.JUG_MIN_ML)
    val maxLabel = stringResource(R.string.rc_jug_max, MachineFacts.JUG_MAX_ML)
    val measurer = rememberTextMeasurer()
    val style = TextStyle(fontFamily = DmSans, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.ink)
    val level = remember { Animatable(0f) }
    LaunchedEffect(Unit) { level.animateTo(1f, tween(1400)) }
    Canvas(modifier) {
        val h = size.height.coerceAtMost(170.dp.toPx())
        val top = size.height - h
        val bw = 84.dp.toPx() // bottom width
        val tw = 68.dp.toPx() // top width: the jug narrows towards the spout
        val x0 = 6.dp.toPx()
        val body = Path().apply {
            moveTo(x0 + (bw - tw) / 2f, top)
            lineTo(x0, size.height - 10.dp.toPx())
            quadraticTo(x0, size.height, x0 + 10.dp.toPx(), size.height)
            lineTo(x0 + bw - 10.dp.toPx(), size.height)
            quadraticTo(x0 + bw, size.height, x0 + bw, size.height - 10.dp.toPx())
            lineTo(x0 + bw - (bw - tw) / 2f, top)
            close()
        }
        fun yFor(ml: Int) = size.height - h * ml / 290f
        clipPath(body) {
            drawRect(c.chip)
            val milkTop = yFor(((MachineFacts.JUG_MIN_ML + MachineFacts.JUG_MAX_ML) / 2f * level.value).toInt())
            drawRect(Liquid.Milk, Offset(0f, milkTop), Size(size.width, size.height - milkTop))
            drawRect(Liquid.Foam, Offset(0f, milkTop), Size(size.width, 8.dp.toPx()))
            drawRect(
                Brush.horizontalGradient(0f to Color.Black.copy(alpha = .22f), .3f to Color.Transparent, .7f to Color.Transparent, 1f to Color.Black.copy(alpha = .26f), startX = x0, endX = x0 + bw),
            )
        }
        // Steel rim and handle.
        drawPath(body, c.edge, style = Stroke(2.dp.toPx()))
        val hx = x0 + bw - (bw - tw) / 4f
        drawPath(
            Path().apply {
                moveTo(hx, top + h * .18f)
                cubicTo(hx + 30.dp.toPx(), top + h * .18f, hx + 30.dp.toPx(), top + h * .62f, x0 + bw - 2.dp.toPx(), top + h * .66f)
            },
            c.edge, style = Stroke(2.5f.dp.toPx(), cap = StrokeCap.Round),
        )
        // MIN and MAX: a line across and a label to the right.
        listOf(MachineFacts.JUG_MAX_ML to maxLabel, MachineFacts.JUG_MIN_ML to minLabel).forEach { (ml, label) ->
            val y = yFor(ml)
            drawLine(c.fill, Offset(x0 + 6.dp.toPx(), y), Offset(x0 + bw + 24.dp.toPx(), y), 2.dp.toPx(), StrokeCap.Round)
            val t = measurer.measure(label, style)
            drawText(t, topLeft = Offset(x0 + bw + 30.dp.toPx(), y - t.size.height / 2f))
        }
    }
}

