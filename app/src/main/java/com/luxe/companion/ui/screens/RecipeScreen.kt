package com.luxe.companion.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.Pill
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.LocalLuxe
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Setting key: the milk jug's MIN line in ml, as measured by the owner (the manual gives none). */
const val JUG_MIN_KEY = "jug.min"
private val JUG_MIN_OPTIONS = listOf(50, 75, 100, 125, 150, 175, 200)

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
    val jugMin = settings[JUG_MIN_KEY]?.toIntOrNull()
    val grind = base?.let { b ->
        val scope = BrewPrefs.scope(bean)
        BrewPrefs.mine(settings, scope, b.id) ?: BrewPrefs.rec(settings, scope, b.id)
    }

    val temp = BrewPrefs.temp(settings, BrewPrefs.scope(bean)).label
    val steps = recipeSteps(recipe, base, milk, single, jugMin, grind, temp)
    val guide = recipe.kind != DrinkKind.RECIPE
    var step by rememberSaveable(recipe.id, single) { mutableIntStateOf(0) }
    val cur = step.coerceIn(0, steps.lastIndex)

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        /* ----- the glass and what goes in ----- */
        Column(
            Modifier.width(236.dp).fillMaxHeight().glass(24.dp).padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            BigGlass(recipeLayers(recipe.id), key = recipe.id + single)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Lab(
                    stringResource(if (guide) R.string.rc_source_manual else if (community) R.string.rc_source_community else R.string.rc_source_card),
                    color = if (community && !guide) c.acc else c.mute,
                )
                H(stringResource(recipe.nameRes), if (stringResource(recipe.nameRes).length > 18) 22.sp else 32.sp, maxLines = 3)
            }
            if (recipe.kind == DrinkKind.FILTER) DoseStepper(settings["filter.dose.${recipe.id}"]?.toDoubleOrNull()) { vm.put("filter.dose.${recipe.id}", it) }
            Chips(base, milk, jugMin, needsJug = milk != null) {
                val i = JUG_MIN_OPTIONS.indexOf(jugMin ?: -1)
                vm.put(JUG_MIN_KEY, if (i == JUG_MIN_OPTIONS.lastIndex) "" else JUG_MIN_OPTIONS[i + 1].toString())
            }
        }

        /* ----- steps ----- */
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Lab(stringResource(R.string.rc_step_of, cur + 1, steps.size), Modifier.weight(1f))
                if (doubleBase != null) {
                    if (usualId == MachineFacts.SINGLE_ESPRESSO.id && !single) {
                        Txt(stringResource(R.string.rc_usually_single), Modifier.padding(end = 10.dp), size = 11.sp, color = c.acc, weight = FontWeight.SemiBold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Pill(stringResource(R.string.rc_double), !single) { single = false }
                        Pill(stringResource(R.string.rc_single), single) { single = true }
                    }
                }
            }
            // The open step takes the height it needs; the others share what is left, so the list
            // always fills the column. Fewer steps, bigger type.
            val roomy = steps.size <= 5
            Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                steps.forEachIndexed { i, s ->
                    StepRow(
                        i + 1, s, on = i == cur, roomy = roomy,
                        modifier = if (i == cur) Modifier else Modifier.weight(1f),
                        onGuide = { base?.let { vm.recipeFor = recipe; onGuide(it) } },
                    ) { step = i }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                Ghost(stringResource(R.string.rc_back), Modifier.width(110.dp), enabled = cur > 0) { step = (cur - 1).coerceAtLeast(0) }
                Cta(stringResource(if (cur == steps.lastIndex) R.string.rc_done else R.string.rc_next), Modifier.width(170.dp), height = 48.dp) {
                    if (cur == steps.lastIndex) onDone() else step = cur + 1
                }
            }
        }
    }
}

@Composable
private fun recipeSteps(d: Drink, base: Drink?, milk: Int?, single: Boolean, jugMin: Int?, grind: Int?, temp: String): List<RStep> {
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

    /** Fill the jug; with the single variant, respect the jug's MIN line (the manual gives no volume: VERIFY). */
    @Composable fun jugSteps(m: Int): List<RStep> = when {
        !single -> listOf(RStep(stringResource(R.string.rs_jug, m), stringResource(R.string.rs_jug_detail)))
        jugMin != null && m < jugMin -> listOf(RStep(stringResource(R.string.rs_jug_min), stringResource(R.string.rs_jug_min_detail, m, jugMin)))
        jugMin != null -> listOf(RStep(stringResource(R.string.rs_jug, m), stringResource(R.string.rs_jug_detail)))
        else -> listOf(RStep(stringResource(R.string.rs_jug, m), stringResource(R.string.rs_jug_unknown_detail, m)))
    }

    @Composable fun frothStep(f: Froth) = RStep(stringResource(R.string.rs_froth, stringResource(f.nameRes)), stringResource(R.string.rs_froth_detail))

    return when (d.id) {
        "recipe_flat_white", "recipe_cappuccino", "recipe_latte" -> buildList {
            add(basketStep()); add(brewStep()); addAll(jugSteps(milk!!)); add(frothStep(d.froth!!))
            val partial = single && jugMin != null && milk < jugMin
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
            H(dose?.let { num(it) + " g" } ?: stringResource(R.string.gs_dose_unknown), 20.sp, tabular = true)
            com.luxe.companion.ui.components.RoundButton("+", "+") { onChange(((dose ?: 19.5) + 0.5).toString()) }
        }
        Txt(stringResource(R.string.gs_dose_note), size = 10.sp, color = c.mute, lineHeight = 13.sp)
    }
}

@Composable
private fun StepRow(n: Int, s: RStep, on: Boolean, roomy: Boolean, modifier: Modifier, onGuide: () -> Unit, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(18.dp)
    val bg by animateColorAsState(if (on) c.hover else Color.Transparent, tween(300), label = "stepBg")
    val dot = if (roomy) 36.dp else 30.dp
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .then(if (on) Modifier.border(1.dp, c.glassBd, shape) else Modifier)
            .press(onClick = onClick)
            .padding(start = 10.dp, end = 14.dp, top = if (on) 12.dp else 2.dp, bottom = if (on) 14.dp else 2.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = if (on) Alignment.Top else Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(dot).clip(CircleShape).background(if (on) c.fill else Color.Transparent)
                .border(1.dp, if (on) c.fill else c.edge, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Txt(n.toString(), size = if (roomy) 15.sp else 13.sp, weight = FontWeight.Bold, color = if (on) c.onFill else c.soft) }
        Column(Modifier.weight(1f).padding(top = if (on) 4.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (on) H(s.title, if (roomy) 24.sp else 20.sp, maxLines = 2)
            else Txt(s.title, size = if (roomy) 17.sp else 15.sp, weight = FontWeight.SemiBold, color = c.soft, maxLines = 1)
            AnimatedVisibility(on, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Txt(s.detail, size = if (roomy) 16.sp else 14.sp, color = c.soft, lineHeight = if (roomy) 23.sp else 20.sp)
                    if (s.guide) Ghost(stringResource(R.string.rc_guide), Modifier.width(170.dp), height = 40.dp, onClick = onGuide)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(base: Drink?, milk: Int?, jugMin: Int?, needsJug: Boolean, onJug: () -> Unit) {
    val c = LocalLuxe.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        @Composable fun chip(t: String, onClick: (() -> Unit)? = null) = Box(
            Modifier.height(30.dp).clip(RoundedCornerShape(15.dp)).border(1.dp, c.edge, RoundedCornerShape(15.dp))
                .then(if (onClick != null) Modifier.press(onClick = onClick) else Modifier).padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) { Txt(t, size = 11.sp, weight = FontWeight.Bold, color = if (onClick != null) c.soft else c.ink, maxLines = 1) }
        if (base != null) {
            base.doseG?.let { chip(stringResource(R.string.rc_chip_in, num(it))) }
            base.outputMl.values.firstOrNull()?.let { chip(stringResource(R.string.rc_chip_out, num(it))) }
            chip(stringResource(base.basket!!.shortRes))
        }
        milk?.let { chip(stringResource(R.string.rc_chip_milk, it)) }
        if (needsJug && base != null) {
            chip(jugMin?.let { stringResource(R.string.rc_jug_min, "$it ml") } ?: stringResource(R.string.rc_jug_min_unknown), onJug)
        }
    }
}

/** The .cup glass: layers fill bottom-up, one after the other. */
@Composable
private fun BigGlass(layers: List<Pair<Float, Color>>, key: String) {
    val c = LocalLuxe.current
    val anims = remember(key) { layers.map { Animatable(0f) } }
    LaunchedEffect(key) {
        anims.forEachIndexed { i, a ->
            launch { delay(350L * i); a.animateTo(1f, tween(1400)) }
        }
    }
    Canvas(Modifier.size(92.dp, 112.dp)) {
        val r = 30.dp.toPx()
        val shape = Path().apply {
            addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(4.dp.toPx()), CornerRadius(4.dp.toPx()), CornerRadius(r), CornerRadius(r)))
        }
        clipPath(shape) {
            drawRect(c.track)
            var y = size.height
            layers.forEachIndexed { i, (h, col) ->
                val px = size.height * h * anims[i].value
                drawRect(col, Offset(0f, y - px), Size(size.width, px))
                y -= px
            }
        }
        drawPath(shape, c.edge, style = Stroke(2.dp.toPx()))
    }
}
