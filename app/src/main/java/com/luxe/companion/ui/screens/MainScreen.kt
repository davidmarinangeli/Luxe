package com.luxe.companion.ui.screens

import androidx.compose.ui.graphics.graphicsLayer
import com.luxe.companion.ui.components.drinkName
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import com.luxe.companion.R
import com.luxe.companion.data.db.BeanEntity
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.DrinkKind
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.Strength
import com.luxe.companion.ui.components.DrinkGlass
import com.luxe.companion.ui.components.TileName
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.glassOf
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LocalMachineProfile
import com.luxe.companion.ui.theme.numberLocale
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

internal fun greeting(): Int = when (LocalTime.now().hour) {
    in 5..11 -> R.string.greet_morning
    in 12..17 -> R.string.greet_afternoon
    else -> R.string.greet_evening
}

/** Days since roast, counting the roast day as day 0; null when the bag gives no roast date. */
fun beanDay(bean: BeanEntity): Int? =
    if (!bean.roastKnown) null
    else ChronoUnit.DAYS.between(LocalDate.ofEpochDay(bean.roastEpochDay), LocalDate.now()).toInt().coerceAtLeast(0)

fun roastLabel(epochDay: Long, locale: Locale = numberLocale): String =
    LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("d MMM", locale))

/** Freshness ring: the share of the accepted window already used, amber on the track. */
@Composable
fun FreshRing(fraction: Float, size: androidx.compose.ui.unit.Dp = 32.dp, stale: Boolean = false) {
    val c = LocalLuxe.current
    Canvas(Modifier.size(size)) {
        val stroke = this.size.minDimension * .14f
        val r = this.size.minDimension / 2f - stroke / 2f
        drawCircle(c.track, radius = r, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
        drawArc(
            if (stale) c.bit else c.fill, -90f, 360f * fraction.coerceIn(0f, 1f), useCenter = false,
            topLeft = androidx.compose.ui.geometry.Offset(stroke / 2f, stroke / 2f),
            size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round),
        )
    }
}

/** A tile's cup (or sign) over its words, or beside them where the tile is wide and low ([cup] = the width of its place). */
@Composable
internal fun TileFrame(modifier: Modifier, cup: Dp, glass: @Composable BoxScope.() -> Unit, words: @Composable ColumnScope.() -> Unit) {
    if (cup > 0.dp) Row(modifier.padding(start = 6.dp, end = 14.dp, top = 12.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(cup).fillMaxHeight(), contentAlignment = Alignment.Center) { Box(content = glass) }
        Column(Modifier.weight(1f), content = words)
    } else Column(modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp)) {
        Box(Modifier.weight(1f).fillMaxWidth().padding(bottom = 12.dp), content = glass)
        Column(content = words)
    }
}

/** The line under a drink's name: whose it is when it just came from another phone, what the kitchen lacks for it, else its sizes. */
@Composable
internal fun tileLine(d: Drink, needs: String?, from: String?, strength: Strength = d.defaultStrength): AnnotatedString = when {
    from != null -> AnnotatedString(stringResource(R.string.link_from, from.ifBlank { stringResource(R.string.link_a_phone) }))
    needs != null -> AnnotatedString("+ $needs")
    else -> tileSpec(d, strength)
}

@Composable
internal fun DrinkTile(
    drink: Drink,
    index: Int,
    scale: Float,
    nameSize: TextUnit,
    nameLines: Int,
    specSize: TextUnit,
    specLines: Int,
    modifier: Modifier,
    strength: Strength = drink.defaultStrength,
    /** What the kitchen lacks for it: dimmed, and named in place of the sizes. */
    needs: String? = null,
    /** Came from another phone and not opened here yet: whose it is. */
    from: String? = null,
    /** Not 0: the width of the cup's place beside the words, instead of over them. */
    cup: Dp = 0.dp,
    onClick: () -> Unit,
) {
    val c = LocalLuxe.current
    val profile = LocalMachineProfile.current
    val unsupported = drink.mine != null && !profile.supports(drink)
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(50L * index)
        enter.animateTo(1f, spring(dampingRatio = .75f, stiffness = Spring.StiffnessLow))
    }
    TileFrame(
        modifier
            .graphicsLayer {
                alpha = enter.value.coerceIn(0f, 1f) * if (unsupported) .48f else 1f
                translationY = (1f - enter.value) * 18.dp.toPx()
                val s = .94f + .06f * enter.value
                scaleX = s
                scaleY = s
            }
            .press(onClick = onClick)
            .glass(24.dp),
        cup,
        glass = {
            DrinkGlass(glassOf(drink), scale, Modifier.align(Alignment.BottomCenter).alpha(if (needs != null) .42f else 1f))
            if (from != null) com.luxe.companion.ui.components.NewsDot(Modifier.align(Alignment.TopEnd))
        },
    ) {
        TileName(drinkName(drink), nameSize, nameLines, Modifier.alpha(if (needs != null) .72f else 1f))
        Spacer(Modifier.height(3.dp))
        Txt(
            if (unsupported) AnnotatedString(stringResource(R.string.my_base_unsupported)) else tileLine(drink, needs, from, strength),
            size = specSize, color = c.soft, weight = FontWeight.Medium,
            lineHeight = specSize * 1.25f, maxLines = specLines,
        )
    }
}

/** The owner's saved strength for [d], falling back to the machine's default for that drink. */
internal fun savedStrength(settings: Map<String, String>, d: Drink): Strength =
    Strength.ofDots(settings["strength.${d.id}"]?.toIntOrNull()) ?: d.defaultStrength

/** "9 g → 22,5 ml", "108 ml · double · •••", "doppio · 120 ml latte": the amount that matters in amber. */
@Composable
fun tileSpec(d: Drink, strength: Strength = d.defaultStrength): AnnotatedString {
    val c = LocalLuxe.current
    val amber = SpanStyle(color = c.ink, fontWeight = FontWeight.Bold)
    val out = d.outputFor(strength)
    val showDots = strength != d.defaultStrength && (d.kind == DrinkKind.ESPRESSO || d.kind == DrinkKind.AMERICANO)
    return when (d.kind) {
        DrinkKind.ESPRESSO, DrinkKind.COLD_PRESSED -> buildAnnotatedString {
            // Ristretto and lungo (ES701) have no preset volume in the manual: the dose alone, never "0 ml".
            if (out == null) {
                d.doseG?.let { append(stringResource(R.string.value_g, num(it))) }
            } else {
                d.doseG?.let { append(stringResource(R.string.spec_arrow, num(it))) }
                withStyle(amber) { append(stringResource(R.string.spec_ml, num(out))) }
            }
            if (showDots) {
                append(" · ")
                withStyle(amber) { append(strength.glyph) }
            }
        }
        DrinkKind.AMERICANO -> buildAnnotatedString {
            withStyle(amber) { append(stringResource(R.string.spec_ml, num(out ?: 0.0))) }
            append(" · " + stringResource(d.basket!!.shortRes).lowercase(numberLocale))
            if (showDots) {
                append(" · ")
                withStyle(amber) { append(strength.glyph) }
            }
        }
        DrinkKind.FILTER -> AnnotatedString(stringResource(if (d.tempControl) R.string.spec_filter else R.string.spec_filter_ice))
        DrinkKind.HOT_WATER -> buildAnnotatedString {
            withStyle(amber) { append(stringResource(R.string.spec_ml, MachineFacts.HOT_WATER_ML.toString())) }
            append(" · " + stringResource(R.string.spec_hot_water))
        }
        DrinkKind.FROTH -> AnnotatedString(stringResource(if (LocalMachineProfile.current.isMini) R.string.spec_froth_mini else R.string.spec_froth))
        DrinkKind.RECIPE -> {
            val r = d.recipe
            val m = d.community
            val mine = d.mine
            if (mine != null) buildAnnotatedString {
                // "double · ice · 180 ml milk", "americano", "120 ml milk".
                val b = mine.base?.let { MachineFacts.drink(it) }
                val parts = listOfNotNull(
                    when (b?.kind) {
                        null -> null
                        DrinkKind.AMERICANO -> stringResource(R.string.my_spec_americano)
                        DrinkKind.COLD_PRESSED -> stringResource(R.string.spec_base_cold_pressed)
                        else -> stringResource(b.basket!!.shortRes).lowercase(numberLocale)
                    },
                    if (mine.ice) stringResource(R.string.tag_ice) else null,
                )
                append(parts.joinToString(" · "))
                if (mine.hasMilk) {
                    if (parts.isNotEmpty()) append(" · ")
                    withStyle(amber) { append(stringResource(R.string.spec_milk, mine.milkMl.toString())) }
                }
            } else if (r == null && m != null) buildAnnotatedString {
                // "doppio · 50 ml latte", "doppio · tonica", "tè · 120 ml latte", "schiuma fredda".
                val parts = listOfNotNull(
                    when {
                        m.base == "espresso_double" -> stringResource(R.string.spec_base_double)
                        m.base?.startsWith("cold_pressed") == true -> stringResource(R.string.spec_base_cold_pressed)
                        else -> null
                    },
                    m.tagRes?.let { stringResource(it) },
                )
                append(parts.joinToString(" · "))
                if (m.milkMl != null) {
                    if (parts.isNotEmpty()) append(" · ")
                    withStyle(amber) { append(stringResource(R.string.spec_milk, m.milkMl.toString())) }
                }
            } else if (r == null) {
                AnnotatedString(stringResource(R.string.spec_community))
            } else buildAnnotatedString {
                val base = when (r.base) {
                    "espresso_double" -> R.string.spec_base_double
                    "filter_cold_brew" -> R.string.spec_base_cold_brew
                    "cocoa_packet" -> R.string.spec_base_cocoa
                    else -> R.string.spec_base_filter
                }
                append(stringResource(base) + " · ")
                if (r.milkMl != null) withStyle(amber) { append(stringResource(R.string.spec_milk, r.milkMl.toString())) }
                else append(stringResource(r.froth.nameRes).lowercase(Locale.ITALY))
            }
        }
    }
}

/** Number in the app language (decimal comma in Italian), no trailing ".0". */
fun num(v: Double): String =
    if (v % 1.0 == 0.0) v.toLong().toString() else String.format(com.luxe.companion.ui.theme.numberLocale, "%.1f", v)


