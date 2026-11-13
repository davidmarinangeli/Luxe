package com.luxe.companion.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.BrewPrefs
import com.luxe.companion.data.Taste
import com.luxe.companion.data.db.ShotEntity
import com.luxe.companion.data.machine.DrinkKind
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.Pill
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.LocalLuxe
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class LogFilter(val label: Int) {
    ALL(R.string.log_all), ESPRESSO(R.string.log_espresso), MILK(R.string.log_milk), BEAN(R.string.log_bean), TREND(R.string.log_trend)
}

private val HM = DateTimeFormatter.ofPattern("HH:mm", Locale.ITALY)
private val DAY = DateTimeFormatter.ofPattern("EEE d MMM HH:mm", Locale.ITALY)

/** Column widths of the table (When, Drink, Grind, Time, Yield; Taste takes the rest). */
private val COLS = listOf(118.dp, 190.dp, 150.dp, 70.dp, 70.dp)

@Composable
fun LogScreen(vm: LuxeViewModel, onShot: (Long) -> Unit) {
    val c = LocalLuxe.current
    val shots by vm.shots.collectAsState()
    val bean by vm.activeBean.collectAsState()
    var filter by rememberSaveable { mutableStateOf(LogFilter.ALL) }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
            H(stringResource(R.string.log_title), 27.sp, Modifier.weight(1f), maxLines = 1)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LogFilter.entries.forEach { f -> Pill(stringResource(f.label), filter == f) { filter = f } }
            }
        }
        AnimatedContent(
            filter == LogFilter.TREND,
            Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
            label = "logView",
        ) { trend ->
            if (trend) {
                DriftChart(vm, Modifier.fillMaxSize())
            } else {
                val list = shots.filter { s ->
                    when (filter) {
                        LogFilter.ESPRESSO -> MachineFacts.drink(s.drinkId)?.kind == DrinkKind.ESPRESSO && s.recipeId == null
                        LogFilter.MILK -> s.recipeId != null
                        LogFilter.BEAN -> bean != null && s.beanId == bean?.id
                        else -> true
                    }
                }
                Box(
                    Modifier.fillMaxSize().glass(24.dp).padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    if (list.isEmpty()) {
                        Txt(
                            stringResource(if (shots.isEmpty()) R.string.log_empty else R.string.log_empty_filter),
                            Modifier.align(Alignment.Center).width(380.dp),
                            size = 14.sp, color = c.soft, lineHeight = 20.sp,
                            align = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    } else {
                        Column(Modifier.fillMaxSize()) {
                            HeaderRow()
                            LazyColumn(Modifier.weight(1f)) {
                                items(list, key = { it.id }) { s -> ShotRow(s) { onShot(s.id) } }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.Cell(i: Int, content: @Composable () -> Unit) {
    val m = if (i < COLS.size) Modifier.width(COLS[i]) else Modifier.weight(1f)
    Box(m.padding(horizontal = 10.dp)) { content() }
}

@Composable
private fun HeaderRow() {
    Row(Modifier.fillMaxWidth().height(30.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(R.string.log_when, R.string.log_drink, R.string.log_grind, R.string.log_time, R.string.log_yield, R.string.log_taste)
            .forEachIndexed { i, r -> Cell(i) { Lab(stringResource(r)) } }
    }
}

@Composable
fun whenLabel(atMillis: Long): String {
    val t = LocalDateTime.ofInstant(Instant.ofEpochMilli(atMillis), ZoneId.systemDefault())
    val today = LocalDate.now()
    return when (t.toLocalDate()) {
        today -> stringResource(R.string.log_today, t.format(HM))
        today.minusDays(1) -> stringResource(R.string.log_yesterday, t.format(HM))
        else -> t.format(DAY).replaceFirstChar { it.uppercase() }
    }
}

@Composable
fun tasteLabel(t: Taste): String = stringResource(
    when (t) {
        Taste.SOUR -> R.string.taste_sour
        Taste.BALANCED -> R.string.taste_balanced
        Taste.BITTER -> R.string.taste_bitter
    },
)

@Composable
fun shotDrinkName(s: ShotEntity): String {
    val drink = MachineFacts.drink(s.drinkId)?.let { stringResource(it.nameRes) } ?: s.drinkId
    val recipe = MachineFacts.drink(s.recipeId)?.let { stringResource(it.nameRes) }
    return if (recipe == null) drink else stringResource(R.string.log_for_recipe, recipe, drink)
}

@Composable
private fun ShotRow(s: ShotEntity, onClick: () -> Unit) {
    val c = LocalLuxe.current
    Row(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .press(onClick = onClick)
            .drawBehind { drawLine(c.line, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cell(0) { Txt(whenLabel(s.atMillis), size = 13.sp, color = c.soft, maxLines = 1) }
        Cell(1) { Txt(shotDrinkName(s), size = 13.sp, weight = FontWeight.Bold, maxLines = 1) }
        Cell(2) {
            Txt(
                buildAnnotatedString {
                    val off = s.grindRec != null && s.grindRec != s.grindUsed
                    withStyle(if (off) SpanStyle(color = c.acc, fontWeight = FontWeight.Bold) else SpanStyle()) { append(s.grindUsed.toString()) }
                    append(" / " + (s.grindRec?.toString() ?: "—"))
                },
                size = 13.sp, color = c.soft, maxLines = 1,
            )
        }
        Cell(3) { Txt(String.format(Locale.ITALY, "%.1f s", s.seconds), size = 13.sp, color = c.soft, maxLines = 1) }
        Cell(4) { Txt(s.yieldMl?.let { num(it) + " ml" } ?: "—", size = 13.sp, color = c.soft, maxLines = 1) }
        Cell(5) {
            val t = Taste.of(s.taste)
            when (t) {
                null -> Txt(stringResource(R.string.log_rate), size = 13.sp, color = c.acc, weight = FontWeight.SemiBold, maxLines = 1)
                Taste.BALANCED -> Txt(tasteLabel(t), size = 13.sp, weight = FontWeight.Bold, maxLines = 1)
                else -> Txt(tasteLabel(t), size = 13.sp, color = c.soft, maxLines = 1)
            }
        }
    }
}

/* ---------- grind drift chart (feature 10) ---------- */

/**
 * Grind used and grind recommended for the current coffee over its shots, for the drink it
 * is brewed as most often. A dashed tick marks each new bag.
 */
@Composable
private fun DriftChart(vm: LuxeViewModel, modifier: Modifier) {
    val c = LocalLuxe.current
    val shots by vm.shots.collectAsState()
    val bean by vm.activeBean.collectAsState()
    val settings by vm.settings.collectAsState()
    val mine = shots.filter { it.beanId == bean?.id }.reversed() // oldest first
    val drinkId = mine.groupingBy { it.drinkId }.eachCount().maxByOrNull { it.value }?.key
    val series = mine.filter { it.drinkId == drinkId }
    val bag = bean?.let { settings[BrewPrefs.bagKey(it.id.toString())]?.toLongOrNull() }

    Column(modifier.glass(24.dp).padding(horizontal = 20.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val name = drinkId?.let { MachineFacts.drink(it) }?.let { stringResource(it.nameRes) } ?: "—"
        Row(verticalAlignment = Alignment.CenterVertically) {
            Lab(stringResource(R.string.drift_title, listOfNotNull(bean?.name, name).joinToString(" · ")), Modifier.weight(1f))
            Legend(c.acc, stringResource(R.string.drift_used), dashed = false)
            Box(Modifier.width(14.dp))
            Legend(c.mute, stringResource(R.string.drift_rec), dashed = true)
        }
        if (series.size < 2) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Txt(stringResource(R.string.drift_empty), size = 14.sp, color = c.soft)
            }
        } else {
            val values = series.flatMap { listOfNotNull(it.grindUsed, it.grindRec) }
            val lo = (values.min() - 1).coerceAtLeast(MachineFacts.GRIND_FINEST)
            val hi = (values.max() + 1).coerceAtMost(MachineFacts.GRIND_COARSEST)
            val bagLabel = stringResource(R.string.drift_new_bag)
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.width(26.dp).fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Txt(hi.toString(), size = 11.sp, color = c.mute)
                    Txt(lo.toString(), size = 11.sp, color = c.mute)
                }
                Canvas(Modifier.weight(1f).fillMaxSize().padding(vertical = 7.dp)) {
                    val n = series.size
                    fun x(i: Int) = if (n == 1) size.width / 2 else size.width * i / (n - 1)
                    fun y(v: Int) = size.height * (hi - v) / (hi - lo).coerceAtLeast(1).toFloat()
                    for (g in lo..hi) drawLine(c.line, Offset(0f, y(g)), Offset(size.width, y(g)), 1f)
                    if (bag != null) {
                        val i = series.indexOfFirst { it.atMillis >= bag }
                        if (i > 0) drawLine(
                            c.soft, Offset(x(i), 0f), Offset(x(i), size.height), 1.5f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
                        )
                    }
                    fun line(pick: (ShotEntity) -> Int?, colour: Color, w: Dp, dash: Boolean) {
                        val p = Path()
                        var started = false
                        series.forEachIndexed { i, s ->
                            val v = pick(s) ?: return@forEachIndexed
                            if (!started) p.moveTo(x(i), y(v)) else p.lineTo(x(i), y(v))
                            started = true
                        }
                        drawPath(p, colour, style = Stroke(w.toPx(), pathEffect = if (dash) PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) else null))
                        series.forEachIndexed { i, s -> pick(s)?.let { drawCircle(colour, (w * 2).toPx(), Offset(x(i), y(it))) } }
                    }
                    line({ it.grindRec }, c.mute, 1.5.dp, dash = true)
                    line({ it.grindUsed }, c.acc, 2.dp, dash = false)
                }
            }
            Row {
                Txt(whenLabel(series.first().atMillis), size = 11.sp, color = c.mute, modifier = Modifier.padding(start = 26.dp).weight(1f))
                if (bag != null && series.indexOfFirst { it.atMillis >= bag } > 0) Txt("┆ $bagLabel", size = 11.sp, color = c.mute, modifier = Modifier.weight(1f))
                Txt(whenLabel(series.last().atMillis), size = 11.sp, color = c.mute)
            }
        }
        Txt(stringResource(R.string.drift_note), size = 12.sp, color = c.soft)
    }
}

@Composable
private fun Legend(colour: Color, label: String, dashed: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.width(18.dp).height(8.dp)) {
            drawLine(
                colour, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 2.dp.toPx(),
                pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(6f, 4f)) else null,
            )
        }
        Txt(label, size = 11.sp, color = LocalLuxe.current.soft)
    }
}
