package com.luxe.companion.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import com.luxe.companion.data.BrewPrefs
import kotlinx.coroutines.delay
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.db.BeanEntity
import com.luxe.companion.data.machine.Category
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.DrinkKind
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.Strength
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.Pill
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.core
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.components.steel
import com.luxe.companion.ui.theme.LocalLuxe
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

@Composable
fun MainScreen(vm: LuxeViewModel, onDrink: (Drink) -> Unit, onBeans: () -> Unit, onSetup: () -> Unit) {
    val settings by vm.settings.collectAsState()
    val shots by vm.shots.collectAsState()
    val bean by vm.activeBean.collectAsState()
    val usualId by vm.usualDrinkId.collectAsState()
    val usual = MachineFacts.drink(usualId)?.takeIf { it.hasBrewGuide } ?: MachineFacts.SINGLE_ESPRESSO
    var category by rememberSaveable { mutableStateOf(Category.ESPRESSO) }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // One row: categories on the left, the coffee in use on the right. The greeting now
        // lives in the "usual" card so the drink cards get the height.
        Row(
            Modifier
                .fillMaxWidth()
                .height(44.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Category.entries.forEach { cat ->
                Pill(stringResource(cat.nameRes), on = cat == category) { category = cat }
            }
            Spacer(Modifier.weight(1f))
            // Until the first shot (and while the guide was never finished) the way in is spelled out.
            SetupButton(first = shots.isEmpty() && settings[SETUP_DONE_KEY] == null, onClick = onSetup)
            BeanChip(bean, onBeans)
        }
        Row(
            Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            UsualCard(
                usual, settings, bean,
                onStart = { onDrink(usual) },
                onToggleTheme = { vm.put("theme", if (vm.settings.value["theme"] == "light") "dark" else "light") },
            )
            val drinks = MachineFacts.drinksIn(category)
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                for (r in 0..1) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        for (col in 0..2) {
                            val d = drinks.getOrNull(r * 3 + col)
                            val cell = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                            // Keyed by category so every switch replays the staggered entrance.
                            if (d != null) {
                                androidx.compose.runtime.key(category, d.id) { DrinkTile(d, r * 3 + col, cell) { onDrink(d) } }
                            } else {
                                Spacer(cell)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun greeting(): Int = when (LocalTime.now().hour) {
    in 5..12 -> R.string.greet_morning
    in 13..17 -> R.string.greet_afternoon
    else -> R.string.greet_evening
}

/** Days since roast, counting the roast day as day 0; null when the bag gives no roast date. */
fun beanDay(bean: BeanEntity): Int? =
    if (!bean.roastKnown) null
    else ChronoUnit.DAYS.between(LocalDate.ofEpochDay(bean.roastEpochDay), LocalDate.now()).toInt().coerceAtLeast(0)

fun roastLabel(epochDay: Long): String =
    LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("d MMM", Locale.ITALY))

/** Way into the first-time setup guide: a "?" knob, or a labelled pill on a fresh install. */
@Composable
private fun SetupButton(first: Boolean, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val desc = stringResource(R.string.ob_home_help)
    if (first) {
        Row(
            Modifier.press(onClick = onClick).height(44.dp).clip(RoundedCornerShape(22.dp)).background(c.fill).padding(horizontal = 16.dp)
                .semantics { contentDescription = desc },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LuxeIcon(Icons.Play, 14.dp, c.onFill)
            Txt(stringResource(R.string.ob_home_first), size = 13.sp, weight = FontWeight.Bold, color = c.onFill)
        }
    } else {
        Box(
            Modifier.press(onClick = onClick).size(44.dp).glass(22.dp).semantics { contentDescription = desc },
            contentAlignment = Alignment.Center,
        ) { H("?", 18.sp, color = c.soft) }
    }
}

@Composable
private fun BeanChip(bean: BeanEntity?, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val day = bean?.let { beanDay(it) }
    val fraction = if (day == null) 0f else (day.toFloat() / MachineFacts.BEAN_FRESH_DAYS).coerceIn(0f, 1f)
    Row(
        Modifier
            .press(onClick = onClick)
            .height(44.dp)
            .glass(22.dp)
            .padding(start = 8.dp, end = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(28.dp)) {
            drawCircle(c.track)
            drawArc(c.fill, -90f, 360f * fraction, useCenter = true)
            drawCircle(c.well, radius = 10.dp.toPx())
        }
        Column {
            Txt(bean?.name ?: stringResource(R.string.bean_none), size = 13.sp, weight = FontWeight.Bold, lineHeight = 15.6.sp, maxLines = 1)
            val sub = when {
                bean == null -> stringResource(R.string.bean_none_sub)
                day == null -> stringResource(R.string.roast_unknown_short)
                else -> stringResource(R.string.bean_day, day, MachineFacts.BEAN_FRESH_DAYS, roastLabel(bean.roastEpochDay))
            }
            Txt(sub, size = 11.sp, color = c.mute, lineHeight = 13.2.sp, maxLines = 1)
        }
    }
}

@Composable
private fun UsualCard(
    drink: Drink,
    settings: Map<String, String>,
    bean: BeanEntity?,
    onStart: () -> Unit,
    onToggleTheme: () -> Unit,
) {
    val c = LocalLuxe.current
    val strength = Strength.ofDots(settings["strength.${drink.id}"]?.toIntOrNull()) ?: drink.defaultStrength
    val scope = BrewPrefs.scope(bean)
    val grind = (BrewPrefs.mine(settings, scope, drink.id) ?: BrewPrefs.rec(settings, scope, drink.id))?.toString()
    val out = drink.outputMl[strength]
    val ambient = rememberInfiniteTransition(label = "ambient")
    val wisps = ambient.animateFloat(
        0f, 1f, infiniteRepeatable(tween(3600, easing = LinearEasing), RepeatMode.Restart), label = "t",
    )
    // 0..1 sweeps across, then rests (values above 1 draw nothing) for most of the 7 s cycle.
    val sheen = ambient.animateFloat(
        0f, 4f, infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Restart), label = "s",
    )
    Column(
        Modifier
            .width(230.dp)
            .fillMaxHeight()
            .glass(24.dp)
            .drawBehind {
                // Three thin steam wisps above the play knob. Draw phase only, no blur.
                val phases = floatArrayOf(0f, .31f, .58f)
                val rights = floatArrayOf(52f, 40f, 64f)
                val bottoms = floatArrayOf(92f, 96f, 98f)
                val heights = floatArrayOf(46f, 38f, 42f)
                for (i in 0..2) {
                    val p = (wisps.value + phases[i]) % 1f
                    val a = if (p < .4f) p / .4f else (1f - p) / .6f
                    val h = heights[i].dp.toPx() * (.7f + .45f * p)
                    val x = size.width - rights[i].dp.toPx() + 5.dp.toPx() * p
                    val bottom = size.height - bottoms[i].dp.toPx() + (14f - 36f * p).dp.toPx()
                    drawLine(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, c.wisp.copy(alpha = c.wisp.alpha * a), Color.Transparent),
                            startY = bottom - h,
                            endY = bottom,
                        ),
                        Offset(x, bottom - h),
                        Offset(x, bottom),
                        strokeWidth = 4.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
                // A slow sheen sweeping across the glass every few seconds.
                val sp = sheen.value
                if (sp in 0f..1f) {
                    val x = -size.width * .6f + size.width * 2.2f * sp
                    drawRect(
                        Brush.linearGradient(
                            listOf(Color.Transparent, c.wisp.copy(alpha = .10f), Color.Transparent),
                            start = Offset(x, 0f),
                            end = Offset(x + size.width * .5f, size.height),
                        ),
                    )
                }
            }
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            // Long press here switches between the dark steel and the light Nordic theme.
            Lab(
                stringResource(greeting()) + " · " + stringResource(R.string.usual),
                Modifier.pointerInput(Unit) { detectTapGestures(onLongPress = { onToggleTheme() }) },
            )
            H(stringResource(drink.nameRes), 26.sp)
            val dose = drink.doseG
            val line = when {
                dose != null && out != null -> stringResource(R.string.dose_and_output, num(dose), num(out))
                out != null -> stringResource(R.string.output_only, num(out))
                else -> ""
            }
            Txt(line, size = 13.sp, color = c.soft)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Txt(labelValue(stringResource(R.string.grind), grind ?: "—", c.ink), size = 13.sp, color = c.mute)
                Txt(
                    buildAnnotatedString {
                        append(stringResource(R.string.strength) + " ")
                        withStyle(SpanStyle(color = c.acc, fontWeight = FontWeight.Bold, letterSpacing = 0.15.em)) { append(strength.glyph) }
                    },
                    size = 13.sp, color = c.mute,
                )
                Txt(drink.basket?.let { stringResource(it.nameRes) }.orEmpty(), size = 13.sp, color = c.mute)
            }
            val halo = rememberInfiniteTransition(label = "halo").animateFloat(
                0f, 1f, infiniteRepeatable(tween(1600), RepeatMode.Reverse), label = "h",
            )
            val label = stringResource(R.string.usual_start, stringResource(drink.nameRes))
            Box(
                Modifier
                    .press(onClick = onStart)
                    .size(76.dp)
                    .drawBehind { drawCircle(c.fillSh, radius = size.minDimension / 2f + 10.dp.toPx() * halo.value) }
                    .steel()
                    .semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(56.dp)
                        .core(),
                    contentAlignment = Alignment.Center,
                ) {
                    LuxeIcon(Icons.Play, 20.dp, Color(0xFFE8B26A))
                }
            }
        }
    }
}

@Composable
private fun labelValue(label: String, value: String, valueColor: Color) = buildAnnotatedString {
    append("$label ")
    withStyle(SpanStyle(color = valueColor, fontWeight = FontWeight.Bold)) { append(value) }
}

@Composable
private fun DrinkTile(drink: Drink, index: Int, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(50L * index)
        enter.animateTo(1f, spring(dampingRatio = .75f, stiffness = Spring.StiffnessLow))
    }
    val fill = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(140L + 60L * index)
        fill.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
    }
    Column(
        modifier
            .graphicsLayer {
                alpha = enter.value.coerceIn(0f, 1f)
                translationY = (1f - enter.value) * 18.dp.toPx()
                val s = .94f + .06f * enter.value
                scaleX = s
                scaleY = s
            }
            .press(onClick = onClick)
            .glass(20.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            Txt(stringResource(drink.nameRes), Modifier.weight(1f), size = 15.sp, weight = FontWeight.Bold, lineHeight = 18.sp, maxLines = 2)
            CupGlyph(cupLayers(drink), fill.value)
        }
        val stats = tileStats(drink)
        if (stats != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                stats.forEach { (value, unit) ->
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        H(value, 22.sp, tabular = true, maxLines = 1)
                        Txt(unit, Modifier.padding(bottom = 2.dp), size = 12.sp, color = c.mute, maxLines = 1)
                    }
                }
            }
        } else {
            Txt(tileSubtitle(drink), size = 13.sp, color = c.soft, lineHeight = 16.sp, maxLines = 2)
        }
    }
}

/** Big numbers for the tile when the manual gives them: dose and output, or basket and output. */
@Composable
private fun tileStats(d: Drink): List<Pair<String, String>>? {
    val out = d.outputMl[d.defaultStrength] ?: return null
    return when (d.kind) {
        DrinkKind.ESPRESSO, DrinkKind.COLD_PRESSED -> listOfNotNull(d.doseG?.let { num(it) to "g" }, num(out) to "ml")
        DrinkKind.AMERICANO -> listOf(num(out) to "ml · " + stringResource(d.basket!!.shortRes).lowercase())
        else -> null
    }
}

@Composable
private fun tileSubtitle(d: Drink): String {
    val out = d.outputMl[d.defaultStrength]
    return when (d.kind) {
        DrinkKind.ESPRESSO, DrinkKind.COLD_PRESSED ->
            stringResource(R.string.tile_dose_output, num(d.doseG ?: 0.0), num(out ?: 0.0))
        DrinkKind.AMERICANO ->
            stringResource(R.string.tile_basket_output, stringResource(d.basket!!.shortRes), num(out ?: 0.0))
        DrinkKind.FILTER -> stringResource(if (d.tempControl) R.string.tile_filter else R.string.tile_filter_ice)
        DrinkKind.HOT_WATER -> stringResource(R.string.tile_hot_water, MachineFacts.HOT_WATER_ML)
        DrinkKind.FROTH -> stringResource(R.string.tile_froth)
        DrinkKind.RECIPE -> when {
            d.recipe != null -> stringResource(R.string.tile_recipe, stringResource(d.froth!!.nameRes))
            d.froth != null -> stringResource(R.string.tile_community, stringResource(d.froth.nameRes))
            else -> stringResource(R.string.tile_community_plain)
        }
    }
}

/** Italian number: comma decimal, no trailing ",0". */
fun num(v: Double): String =
    if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.ITALY, "%.1f", v)

/* ---------- little cup glyph (.cupg) ---------- */

private val Matcha = Color(0xFF8DB36A)

/** Glass layers per recipe, bottom-up; shared with the recipe screen's big glass. */
fun recipeLayers(id: String): List<Pair<Float, Color>> = when (id) {
    "recipe_cappuccino" -> listOf(.28f to Coffee, .30f to Milk, .28f to Foam)
    "recipe_latte" -> listOf(.22f to Coffee, .58f to Milk, .08f to Foam)
    "recipe_cafe_au_lait" -> listOf(.40f to Color(0xFF4A3220), .42f to Milk)
    "recipe_cold_brew_foam" -> listOf(.56f to Color(0xFF3B2A1E), .26f to Foam)
    "recipe_hot_cocoa" -> listOf(.56f to Color(0xFF6A4330), .22f to Foam)
    "cr_matcha_cloud" -> listOf(.56f to Ice.copy(alpha = .7f), .28f to Matcha)
    "cr_matcha_hot" -> listOf(.70f to Matcha.copy(alpha = .75f), .10f to Foam)
    "cr_matcha_iced" -> listOf(.14f to Matcha, .50f to Milk, .16f to Foam)
    "cr_brown_sugar" -> listOf(.14f to Color(0xFF9A6638), .54f to Milk, .14f to Ice)
    "cr_sweet_cream" -> listOf(.56f to Color(0xFF3B2A1E), .26f to Foam)
    "cr_ice_cubes" -> listOf(.30f to Color(0xFF3B2A1E), .30f to Color(0xFF4A3220))
    "filter_classic", "filter_rich" -> listOf(.86f to Color(0xFF4A3220))
    "filter_over_ice", "filter_cold_brew" -> listOf(.70f to Color(0xFF3B2A1E), .14f to Ice)
    "froth_steamed" -> listOf(.62f to Milk, .06f to Foam)
    "froth_thin" -> listOf(.50f to Milk, .18f to Foam)
    "froth_thick", "froth_cold" -> listOf(.40f to Milk, .34f to Foam)
    "hot_water" -> listOf(.70f to Ice.copy(alpha = .6f))
    else -> listOf(.28f to Coffee, .44f to Milk, .10f to Foam) // flat white
}

private val Crema = Color(0xFFE8B26A)
private val Coffee = Color(0xFF8A5A32)
private val Milk = Color(0xFFD9C7AE)
private val Foam = Color(0xFFF2EFEA)
private val Ice = Color(0xFFBFD3DE)

/** Layers bottom-up as (height fraction, colour). Purely decorative. */
private fun cupLayers(d: Drink): List<Pair<Float, Color>> = when (d.kind) {
    DrinkKind.ESPRESSO -> listOf((if (d.doseG == 9.0) .30f else if (d.doseG == 18.0) .42f else .62f) to Coffee, .08f to Crema)
    DrinkKind.AMERICANO -> listOf(.80f to Color(0xFF5E4028))
    DrinkKind.COLD_PRESSED -> listOf(.42f to Color(0xFF6B4628), .14f to Ice)
    DrinkKind.FILTER -> if (d.tempControl) listOf(.86f to Color(0xFF4A3220)) else listOf(.70f to Color(0xFF3B2A1E), .14f to Ice)
    DrinkKind.HOT_WATER -> listOf(.70f to Ice.copy(alpha = .6f))
    DrinkKind.FROTH -> listOf(.50f to Milk, .22f to Foam)
    DrinkKind.RECIPE -> recipeLayers(d.id)
}

@Composable
private fun CupGlyph(layers: List<Pair<Float, Color>>, level: Float) {
    val edge = LocalLuxe.current.edge
    Canvas(Modifier.size(28.dp, 36.dp)) {
        val bottom = CornerRadius(9.dp.toPx())
        val top = CornerRadius(2.dp.toPx())
        val shape = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), top, top, bottom, bottom)) }
        clipPath(shape) {
            var y = size.height
            layers.forEach { (f, colour) ->
                val h = size.height * f * level
                drawRect(colour, Offset(0f, y - h), Size(size.width, h))
                y -= h
            }
        }
        // Outline without the top edge.
        val w = 1.5.dp.toPx()
        val r = 9.dp.toPx()
        val outline = Path().apply {
            moveTo(w / 2, 0f)
            lineTo(w / 2, size.height - r)
            quadraticTo(w / 2, size.height - w / 2, r, size.height - w / 2)
            lineTo(size.width - r, size.height - w / 2)
            quadraticTo(size.width - w / 2, size.height - w / 2, size.width - w / 2, size.height - r)
            lineTo(size.width - w / 2, 0f)
        }
        drawPath(outline, edge, style = Stroke(w))
    }
}
