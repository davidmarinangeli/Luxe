package com.luxe.companion.ui.screens

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.DmSans
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LuxeColors
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/** Setting key: epoch day the first-time setup guide was finished. */
const val SETUP_DONE_KEY = "setup.done"

/** What the stage draws for a step. */
private enum class Art { MACHINE, LEVEL, TAPE, WASH, STRIP, HD, FILTER, DATE, TANK, BEANS, LOCK, FLUSH, READY }

/** Interactive extra under a step's text. */
private enum class Extra { NONE, VIDEO, ACCESSORIES, HARDNESS, DATE }

private class Timer(@StringRes val label: Int, val seconds: Int)

private class SetupStep(
    @StringRes val title: Int,
    val art: Art,
    @StringRes val body: Int? = null,
    val points: List<Int> = emptyList(),
    val timers: List<Timer> = emptyList(),
    val extra: Extra = Extra.NONE,
    /** Looping animation length. */
    val loopMs: Int = 4200,
)

/** First-time setup, in the order of the manual's "Getting started" (printed pages 68–75). */
private val STEPS = listOf(
    SetupStep(R.string.ob_intro_t, Art.MACHINE, body = R.string.ob_intro_b, extra = Extra.VIDEO),
    SetupStep(R.string.ob_place_t, Art.LEVEL, points = listOf(R.string.ob_place_1, R.string.ob_place_2, R.string.ob_place_3)),
    SetupStep(R.string.ob_unbox_t, Art.TAPE, body = R.string.ob_unbox_b, extra = Extra.ACCESSORIES),
    SetupStep(R.string.ob_wash_t, Art.WASH, body = R.string.ob_wash_b, loopMs = 2400),
    SetupStep(
        R.string.ob_strip_t, Art.STRIP,
        points = listOf(R.string.ob_strip_1, R.string.ob_strip_2, R.string.ob_strip_3),
        timers = listOf(Timer(R.string.ob_timer_dip, 10), Timer(R.string.ob_timer_wait, 60)),
        extra = Extra.HARDNESS, loopMs = 6000,
    ),
    SetupStep(R.string.ob_hd_t, Art.HD, points = listOf(R.string.ob_hd_1, R.string.ob_hd_2, R.string.ob_hd_3, R.string.ob_hd_4), loopMs = 5200),
    SetupStep(
        R.string.ob_filter_t, Art.FILTER,
        points = listOf(R.string.ob_filter_1, R.string.ob_filter_2, R.string.ob_filter_3),
        timers = listOf(Timer(R.string.ob_timer_soak, 300), Timer(R.string.ob_timer_rinse, 60)),
        loopMs = 3000,
    ),
    SetupStep(R.string.ob_date_t, Art.DATE, points = listOf(R.string.ob_date_1, R.string.ob_date_2), extra = Extra.DATE, loopMs = 4000),
    SetupStep(R.string.ob_tank_t, Art.TANK, points = listOf(R.string.ob_tank_1, R.string.ob_tank_2), loopMs = 5000),
    SetupStep(R.string.ob_beans_t, Art.BEANS, points = listOf(R.string.ob_beans_1, R.string.ob_beans_2, R.string.ob_beans_3), loopMs = 3600),
    SetupStep(R.string.ob_lock_t, Art.LOCK, points = listOf(R.string.ob_lock_1, R.string.ob_lock_2, R.string.ob_lock_3), loopMs = 4200),
    SetupStep(R.string.ob_flush_t, Art.FLUSH, points = listOf(R.string.ob_flush_1, R.string.ob_flush_2, R.string.ob_flush_3, R.string.ob_flush_4), loopMs = 6000),
    SetupStep(R.string.ob_ready_t, Art.READY, body = R.string.ob_ready_b, loopMs = 3200),
)

private val ACCESSORIES = listOf(
    R.string.ob_acc_single, R.string.ob_acc_double, R.string.ob_acc_luxe, R.string.ob_acc_portafilter,
    R.string.ob_acc_funnel, R.string.ob_acc_tamper, R.string.ob_acc_disc, R.string.ob_acc_brush,
    R.string.ob_acc_tablets, R.string.ob_acc_descale, R.string.ob_acc_strip, R.string.ob_acc_filter, R.string.ob_acc_housing,
)

/** The water filter's date dial runs two months (manual: "set date 2 months ahead"). */
private const val FILTER_MONTHS = 2L

/** Real-world colour of the test strip's hardness squares. */
private val StripPurple = Color(0xFF9A63D6)

/** Water in the drawings: a pale blue, the one colour besides the accent that means something. */
private fun water(c: LuxeColors) = if (c.isLight) Color(0xFF6FA6D6).copy(alpha = .45f) else Color(0xFF8DB8D8).copy(alpha = .38f)

/**
 * First-time setup of the machine, step by step from the manual, each step with a looping
 * schematic drawing. Hardness and the filter date go straight into Care.
 */
@Composable
fun SetupScreen(vm: LuxeViewModel, onExit: () -> Unit, onAddBean: () -> Unit) {
    val settings by vm.settings.collectAsState()
    SetupScreen(settings, vm::put, onExit, onAddBean)
}

/** @param startAt first step shown (screenshot tests). */
@Composable
fun SetupScreen(
    settings: Map<String, String>, put: (String, String) -> Unit, onExit: () -> Unit, onAddBean: () -> Unit, startAt: Int = 0,
) {
    val c = LocalLuxe.current
    var step by rememberSaveable { mutableIntStateOf(startAt) }
    val hd = settings[CareKeys.HD]?.toIntOrNull()
    val today = LocalDate.now()
    val filterDue = today.plusMonths(FILTER_MONTHS)
    val last = STEPS.lastIndex

    fun forward() {
        when (STEPS[step].extra) {
            // Leaving the filter step forward means the filter went in today.
            Extra.DATE -> put(CareKeys.FILTER, today.toEpochDay().toString())
            else -> Unit
        }
        if (step == last) {
            put(SETUP_DONE_KEY, today.toEpochDay().toString())
            onExit()
        } else step++
    }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        /* ----- the stage ----- */
        Box(Modifier.width(300.dp).fillMaxHeight().glass(24.dp)) {
            AnimatedContent(
                step,
                transitionSpec = { fadeIn(tween(320, delayMillis = 80)) togetherWith fadeOut(tween(140)) },
                label = "stage",
            ) { i ->
                val st = STEPS[i]
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f).fillMaxWidth()) { Stage(st, hd = hd, filterDue = filterDue) }
                    // Timers sit under the drawing of what they time (strip, filter).
                    if (st.timers.isNotEmpty()) {
                        Column(
                            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) { st.timers.forEach { StepTimer(it, Modifier.fillMaxWidth()) } }
                    }
                }
            }
        }

        /* ----- the words ----- */
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Row(Modifier.fillMaxWidth().height(28.dp), verticalAlignment = Alignment.CenterVertically) {
                Lab(stringResource(R.string.ob_lab) + " · " + stringResource(R.string.ob_step_of, step + 1, STEPS.size), Modifier.weight(1f))
                Txt(
                    stringResource(R.string.ob_exit),
                    Modifier.press(onClick = onExit).padding(horizontal = 8.dp, vertical = 4.dp),
                    size = 12.sp, weight = FontWeight.SemiBold, color = c.mute,
                )
            }
            Progress(step, STEPS.size) { step = it }
            AnimatedContent(
                step,
                Modifier.weight(1f).fillMaxWidth().padding(top = 14.dp),
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(tween(320)) { it / 6 * dir } + fadeIn(tween(320))) togetherWith
                        (slideOutHorizontally(tween(180)) { -it / 8 * dir } + fadeOut(tween(140)))
                },
                label = "words",
            ) { i ->
                Words(STEPS[i], hd = hd, filterDue = filterDue) { put(CareKeys.HD, it.toString()) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                if (step == last) {
                    Ghost(stringResource(R.string.ob_add_bean), Modifier.width(190.dp)) {
                        put(SETUP_DONE_KEY, today.toEpochDay().toString())
                        onAddBean()
                    }
                } else {
                    Ghost(stringResource(R.string.ob_back), Modifier.width(110.dp), enabled = step > 0) { if (step > 0) step-- }
                }
                Cta(stringResource(if (step == last) R.string.ob_finish else R.string.ob_next), Modifier.width(150.dp), height = 48.dp) { forward() }
            }
        }
    }
}

/** One segment per step; tap a segment to jump there. */
@Composable
private fun Progress(step: Int, count: Int, onPick: (Int) -> Unit) {
    val c = LocalLuxe.current
    Row(Modifier.fillMaxWidth().height(18.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in 0 until count) {
            val on by animateFloatAsState(if (i <= step) 1f else 0f, tween(300), label = "seg$i")
            Box(
                Modifier.weight(1f).height(18.dp).press { onPick(i) },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.fillMaxWidth().height(if (i == step) 5.dp else 3.dp).clip(RoundedCornerShape(3.dp)).background(c.track))
                Box(
                    Modifier.fillMaxWidth().height(if (i == step) 5.dp else 3.dp).clip(RoundedCornerShape(3.dp))
                        .background(c.fill.copy(alpha = on * if (i == step) 1f else .55f)),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Words(s: SetupStep, hd: Int?, filterDue: LocalDate, onHardness: (Int) -> Unit) {
    val c = LocalLuxe.current
    val dateLabel = filterDue.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ITALY))
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        H(stringResource(s.title), 26.sp)
        s.body?.let { Txt(stringResource(it), size = 15.sp, lineHeight = 21.sp, color = c.soft) }
        if (s.points.isNotEmpty()) {
            val tight = s.points.size >= 4
            Column(verticalArrangement = Arrangement.spacedBy(if (tight) 5.dp else 8.dp)) {
                s.points.forEachIndexed { n, res ->
                    val text = when (res) {
                        R.string.ob_hd_3 -> if (hd != null) stringResource(res, hd) else stringResource(R.string.ob_hd_3_unknown)
                        R.string.ob_date_1 -> stringResource(res, dateLabel)
                        else -> stringResource(res)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.padding(top = 1.dp).size(20.dp).clip(CircleShape).border(1.dp, c.edge, CircleShape), contentAlignment = Alignment.Center) {
                            Txt((n + 1).toString(), size = 11.sp, weight = FontWeight.Bold, color = c.soft)
                        }
                        Txt(text, size = if (tight) 14.sp else 15.sp, lineHeight = if (tight) 19.sp else 21.sp, color = c.soft)
                    }
                }
            }
        }
        if (s.art == Art.WASH) Txt(stringResource(R.string.ob_wash_warn), size = 15.sp, weight = FontWeight.Bold, color = c.acc)
        when (s.extra) {
            Extra.VIDEO -> VideoCard()
            Extra.ACCESSORIES -> Accessories()
            Extra.HARDNESS -> HardnessPicker(hd, onHardness)
            Extra.DATE -> Txt(stringResource(R.string.ob_date_note), size = 12.sp, color = c.mute)
            Extra.NONE -> Unit
        }
    }
}

@Composable
private fun VideoCard() {
    val c = LocalLuxe.current
    Row(
        Modifier.fillMaxWidth().glass(18.dp).padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(c.fill), contentAlignment = Alignment.Center) {
            LuxeIcon(Icons.Play, 18.dp, c.onFill)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Txt(stringResource(R.string.ob_video_t), size = 13.sp, weight = FontWeight.Bold)
            Txt(stringResource(R.string.ob_video_b), size = 12.sp, lineHeight = 16.sp, color = c.soft)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Accessories() {
    val c = LocalLuxe.current
    var found by rememberSaveable { mutableStateOf(setOf<Int>()) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Lab(stringResource(R.string.ob_unbox_count, found.size, ACCESSORIES.size), color = if (found.size == ACCESSORIES.size) c.acc else c.mute)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            ACCESSORIES.forEach { res ->
                val on = res in found
                val shape = RoundedCornerShape(15.dp)
                Box(
                    Modifier.press { found = if (on) found - res else found + res }
                        .height(28.dp).clip(shape)
                        .background(if (on) c.fill else Color.Transparent)
                        .border(1.dp, if (on) c.fill else c.edge, shape)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) { Txt(stringResource(res), size = 11.sp, weight = FontWeight.SemiBold, color = if (on) c.onFill else c.soft, maxLines = 1) }
            }
        }
    }
}

@Composable
private fun HardnessPicker(hd: Int?, onPick: (Int) -> Unit) {
    val c = LocalLuxe.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Lab(stringResource(R.string.ob_strip_4), color = if (hd != null) StripPurple else c.mute)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (n in 0..5) {
                val on = n == hd
                Box(
                    Modifier.press { onPick(n) }.size(38.dp).clip(CircleShape)
                        .background(if (on) StripPurple else Color.Transparent)
                        .border(1.5.dp, if (on) StripPurple else c.edge, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Txt(n.toString(), size = 15.sp, weight = FontWeight.Bold, color = if (on) Color.White else c.ink) }
            }
        }
    }
}

/** Countdown pill: tap to start, tap again to stop; a ring empties as the time runs. */
@Composable
private fun StepTimer(t: Timer, modifier: Modifier = Modifier) {
    val c = LocalLuxe.current
    val haptic = LocalHapticFeedback.current
    var startedAt by remember { mutableLongStateOf(0L) }
    var left by remember { mutableIntStateOf(t.seconds) }
    var done by remember { mutableStateOf(false) }
    val running = startedAt > 0L && !done
    LaunchedEffect(startedAt) {
        if (startedAt == 0L) return@LaunchedEffect
        while (true) {
            val l = t.seconds - ((System.currentTimeMillis() - startedAt) / 1000).toInt()
            left = l.coerceAtLeast(0)
            if (l <= 0) {
                done = true
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                break
            }
            delay(200)
        }
    }
    val label = stringResource(t.label)
    val clock = "%d:%02d".format(left / 60, left % 60)
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier.press {
            when {
                running -> { startedAt = 0L; left = t.seconds }
                done -> { done = false; left = t.seconds; startedAt = 0L }
                else -> startedAt = System.currentTimeMillis()
            }
        }
            .height(40.dp).clip(shape)
            .background(if (done) c.fill else Color.Transparent)
            .border(1.dp, if (running) c.acc else if (done) c.fill else c.edge, shape)
            .padding(start = 8.dp, end = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val frac = left / t.seconds.toFloat()
        Canvas(Modifier.size(24.dp)) {
            val sw = 2.5.dp.toPx()
            drawCircle(if (done) c.onFill.copy(alpha = .3f) else c.track, radius = size.minDimension / 2 - sw / 2, style = Stroke(sw))
            if (!done) drawArc(c.acc, -90f, 360f * frac, false, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), style = Stroke(sw, cap = StrokeCap.Round))
            else drawPath(
                Path().apply { moveTo(size.width * .28f, size.height * .52f); lineTo(size.width * .44f, size.height * .68f); lineTo(size.width * .74f, size.height * .34f) },
                c.onFill, style = Stroke(sw, cap = StrokeCap.Round),
            )
        }
        Txt(
            if (done) stringResource(R.string.ob_timer_done, label) else stringResource(R.string.ob_timer_start, label, clock),
            size = 13.sp, weight = FontWeight.Bold, color = if (done) c.onFill else if (running) c.acc else c.ink, maxLines = 1,
        )
    }
}

/* ============================== the stage ============================== */

@Composable
private fun Stage(s: SetupStep, hd: Int?, filterDue: LocalDate) {
    val c = LocalLuxe.current
    val tm = rememberTextMeasurer()
    // Entrance once (0 → 1), then a loop phase (0 → 1, repeating).
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(1400, easing = FastOutSlowInEasing)) }
    val loop by rememberInfiniteTransition(label = "loop").animateFloat(
        0f, 1f, infiniteRepeatable(tween(s.loopMs, easing = LinearEasing), RepeatMode.Restart), label = "t",
    )
    Canvas(Modifier.fillMaxSize().padding(18.dp)) {
        val u = min(size.width, size.height) / 100f
        val ox = (size.width - 100 * u) / 2
        val oy = (size.height - 100 * u) / 2
        val k = Kit(this, c, tm, u)
        withTransform({ translate(ox, oy); scale(u, u, Offset.Zero) }) {
            val e = enter.value
            val t = loop
            when (s.art) {
                Art.MACHINE -> k.artMachine(e, t)
                Art.LEVEL -> k.artLevel(e, t)
                Art.TAPE -> k.artTape(e, t)
                Art.WASH -> k.artWash(e, t)
                Art.STRIP -> k.artStrip(e, t, hd ?: 3)
                Art.HD -> k.artHd(e, t, hd ?: 3)
                Art.FILTER -> k.artFilter(e, t)
                Art.DATE -> k.artDate(e, t, filterDue)
                Art.TANK -> k.artTank(e, t)
                Art.BEANS -> k.artBeans(e, t)
                Art.LOCK -> k.artLock(e, t)
                Art.FLUSH -> k.artFlush(e, t)
                Art.READY -> k.artReady(e, t)
            }
        }
    }
}

/** Drawing kit for the 100 × 100 unit stage: line weight and text stay in dp/sp whatever the scale. */
private class Kit(val d: DrawScope, val c: LuxeColors, val tm: TextMeasurer, val u: Float) {
    /** 2 dp line in stage units. */
    val sw = with(d) { 2.dp.toPx() } / u
    val line get() = c.soft
    val faint get() = c.track

    fun stroke(w: Float = 1f) = Stroke(sw * w, cap = StrokeCap.Round)

    fun rrect(color: Color, x: Float, y: Float, w: Float, h: Float, r: Float = 2f, fill: Boolean = false, weight: Float = 1f) =
        d.drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(r), style = if (fill) androidx.compose.ui.graphics.drawscope.Fill else stroke(weight))

    fun ln(color: Color, x1: Float, y1: Float, x2: Float, y2: Float, w: Float = 1f) =
        d.drawLine(color, Offset(x1, y1), Offset(x2, y2), sw * w, StrokeCap.Round)

    fun dot(color: Color, x: Float, y: Float, r: Float) = d.drawCircle(color, r, Offset(x, y))

    /** Text centred on (x, y), [sp] after scaling. */
    fun text(s: String, x: Float, y: Float, sp: Float, color: Color = c.soft, bold: Boolean = true) {
        val style = TextStyle(
            color = color, fontFamily = DmSans, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            fontSize = with(d) { (sp.sp.toPx() / u).toSp() },
        )
        val r = tm.measure(s, style)
        d.drawText(r, topLeft = Offset(x - r.size.width / 2f, y - r.size.height / 2f))
    }

    /** Front view of the machine, schematic. [a] fades the whole drawing; parts appear with [e]. */
    fun machine(e: Float = 1f, a: Float = 1f, highlight: String? = null) {
        val col = line.copy(alpha = line.alpha * a)
        fun part(i: Int) = ((e * 7f) - i).coerceIn(0f, 1f) * a
        // Body
        rrect(col.copy(alpha = col.alpha * part(0)), 18f, 24f, 64f, 64f, 5f)
        // Bean hopper (clear lid) front-left on top.
        val hp = part(1)
        d.drawPath(Path().apply { moveTo(22f, 24f); lineTo(24f, 8f); lineTo(48f, 8f); lineTo(46f, 24f); close() }, faint.copy(alpha = faint.alpha * hp))
        d.drawPath(Path().apply { moveTo(22f, 24f); lineTo(24f, 8f); lineTo(48f, 8f); lineTo(46f, 24f) }, (if (highlight == "hopper") c.acc else col).copy(alpha = hp), style = stroke())
        // Cup-warmer ribs front-right.
        for (i in 0..3) ln(col.copy(alpha = col.alpha * part(1) * .6f), 54f + i * 6f, 20f, 56f + i * 6f, 24f)
        // Control panel band with the centre dial.
        val pp = part(2)
        rrect(col.copy(alpha = col.alpha * pp), 24f, 29f, 52f, 12f, 3f)
        d.drawCircle((if (highlight == "dial") c.acc else col).copy(alpha = pp), 4f, Offset(50f, 35f), style = stroke())
        ln(col.copy(alpha = col.alpha * pp * .7f), 29f, 35f, 37f, 35f)
        // Group head and portafilter.
        val gp = part(3)
        rrect(col.copy(alpha = col.alpha * gp), 41f, 45f, 18f, 5f, 1.5f)
        rrect((if (highlight == "portafilter") c.acc else col).copy(alpha = gp), 42f, 50f, 16f, 5f, 2f)
        ln((if (highlight == "portafilter") c.acc else col).copy(alpha = gp), 58f, 52.5f, 72f, 56f, 1.6f)
        // Grinding cradle on the left side.
        rrect(col.copy(alpha = col.alpha * part(4)), 21f, 46f, 13f, 4f, 1.5f)
        // Steam wand on the right.
        ln(col.copy(alpha = col.alpha * part(4)), 78f, 46f, 78f, 66f)
        // Drip tray and cup tray.
        val tp = part(5)
        rrect(col.copy(alpha = col.alpha * tp), 22f, 80f, 56f, 6f, 2f)
        for (i in 0..8) ln(col.copy(alpha = col.alpha * tp * .45f), 27f + i * 5.5f, 82f, 27f + i * 5.5f, 84f)
        // Water reservoir peeking at the back right.
        rrect(col.copy(alpha = col.alpha * part(6) * .55f), 82f, 30f, 6f, 50f, 2f)
    }
}

/* ----- one drawing per step; e = entrance 0→1, t = loop phase 0→1 ----- */

private fun Kit.artMachine(e: Float, t: Float) {
    machine(e)
    // Gentle "on" pulse on the dial once drawn.
    val p = (sin(t * 2 * PI).toFloat() + 1) / 2
    dot(c.acc.copy(alpha = .35f + .45f * p * e), 50f, 35f, 1.6f)
    // Steam above the cup warmer.
    wisps(66f, 16f, t, e * .7f)
}

private fun Kit.artLevel(e: Float, t: Float) {
    withScale(.82f, 50f, 40f) { machine() }
    ln(line, 6f, 79f, 94f, 79f, 1.2f)
    // Spirit level: the bubble swings, settles in the middle.
    rrect(line, 26f, 86f, 48f, 9f, 4.5f)
    ln(line.copy(alpha = .5f), 46f, 86f, 46f, 95f)
    ln(line.copy(alpha = .5f), 54f, 86f, 54f, 95f)
    val k = (e * 1f + t).coerceAtMost(1.6f)
    val swing = 16f * exp(-3.2f * k) * cos(k * 14f)
    dot(c.acc, 50f + swing, 90.5f, 2.8f)
}

private fun Kit.artTape(e: Float, t: Float) {
    machine(e)
    // Four strips of tape peel off one after the other.
    val strips = listOf(
        floatArrayOf(14f, 30f, 14f, 70f, -1f, 0f),
        floatArrayOf(86f, 30f, 86f, 70f, 1f, 0f),
        floatArrayOf(30f, 18f, 70f, 18f, 0f, -1f),
        floatArrayOf(28f, 62f, 72f, 74f, 0f, 1f),
    )
    strips.forEachIndexed { i, s ->
        val p = ((t - .12f - i * .17f) / .22f).coerceIn(0f, 1f)
        val dx = s[4] * 22f * p
        val dy = s[5] * 22f * p
        ln(c.acc.copy(alpha = (1f - p) * e), s[0] + dx, s[1] + dy, s[2] + dx, s[3] + dy, 3.2f)
    }
}

private fun Kit.artWash(e: Float, t: Float) {
    // Tap
    rrect(line, 40f, 6f, 20f, 6f, 2f)
    rrect(line, 47f, 12f, 6f, 8f, 1.5f)
    // Drops
    for (i in 0..2) {
        val p = ((t + i / 3f) % 1f)
        val y = 24f + p * 34f
        drop(50f + (i - 1) * 3f, y, 2.4f, water(c).copy(alpha = (1f - p * .6f) * e))
    }
    // Basket (side view) and portafilter handle
    val b = Path().apply { moveTo(34f, 62f); lineTo(66f, 62f); lineTo(62f, 76f); lineTo(38f, 76f); close() }
    d.drawPath(b, faint)
    d.drawPath(b, line, style = stroke())
    ln(line, 66f, 68f, 86f, 74f, 2f)
    // Splash ring on the basket
    val sp = (t * 3f) % 1f
    d.drawOval(water(c).copy(alpha = (1f - sp) * .8f), Offset(50f - 4f - sp * 10f, 60f - sp * 2f), Size(8f + sp * 20f, 4f + sp * 3f), style = stroke(.8f))
    // Grinder: never water.
    val gx = 14f; val gy = 18f
    d.drawPath(Path().apply { moveTo(gx - 8f, gy + 10f); lineTo(gx - 6f, gy - 4f); lineTo(gx + 6f, gy - 4f); lineTo(gx + 8f, gy + 10f) }, line, style = stroke())
    drop(gx, gy + 3f, 2.6f, water(c))
    ln(c.acc, gx - 9f, gy - 6f, gx + 9f, gy + 12f, 1.6f)
}

private fun Kit.artStrip(e: Float, t: Float, n: Int) {
    // Glass of water on the left.
    rrect(line, 10f, 36f, 30f, 54f, 4f)
    rrect(water(c), 11f, 52f, 28f, 37f, 3f, fill = true)
    // The strip dips (0–.3), holds, comes out and shakes (.3–.5).
    val dip = when {
        t < .15f -> t / .15f
        t < .32f -> 1f
        t < .42f -> 1f - (t - .32f) / .1f
        else -> 0f
    }
    val shake = if (t in .42f..0.52f) sin(t * 220f) * 2f else 0f
    val sx = 22f + shake
    val sy = 10f + dip * 34f
    rrect(c.soft, sx, sy, 6f, 40f, 1f, fill = true)
    for (i in 0..4) d.drawRect(c.well.copy(alpha = .35f), Offset(sx + 1.2f, sy + 22f + i * 3.4f), Size(3.6f, 2.4f))
    // On the right, lying flat: the squares turn purple one by one, up to n.
    val fx = 50f; val fy = 66f
    rrect(c.soft, fx, fy, 44f, 8f, 1.2f, fill = true)
    for (i in 0..4) {
        val on = i < n && t > .55f + i * .07f
        val col = if (on) StripPurple else Color(0xFF7FB58F).copy(alpha = .7f)
        d.drawRect(col, Offset(fx + 18f + i * 5f, fy + 1.6f), Size(3.8f, 4.8f))
    }
    // One-minute clock above it.
    val cx = 72f; val cy = 44f
    d.drawCircle(line, 9f, Offset(cx, cy), style = stroke())
    val wait = ((t - .52f) / .4f).coerceIn(0f, 1f)
    d.drawArc(c.acc, -90f, 360f * wait, false, Offset(cx - 9f, cy - 9f), Size(18f, 18f), style = stroke(1.6f))
    text("1 min", cx, cy, 10f, c.soft)
    if (t > .92f) text(n.toString(), fx + 9f, fy + 4f, 12f, StripPurple)
}

private fun Kit.artHd(e: Float, t: Float, n: Int) {
    // Close-up of the panel: display on the left, centre dial on the right.
    rrect(faint, 4f, 26f, 92f, 48f, 8f, fill = true)
    rrect(line, 4f, 26f, 92f, 48f, 8f)
    // Value: hd 5 counts to n (.15–.6), then the dial is pressed (.65–.75).
    val steps = 5 - n
    val p = ((t - .15f) / .45f).coerceIn(0f, 1f)
    val v = 5 - (p * steps).toInt().coerceAtMost(steps)
    val confirmed = t > .7f
    rrect(Color(0xFF15181B), 10f, 38f, 34f, 24f, 4f, fill = true) // the real display is dark glass in both themes
    text("hd $v", 27f, 50f, 22f, if (confirmed) c.acc else Color(0xFFF2EFEA))
    // Dial
    val cx = 70f; val cy = 50f
    val press = if (t in .65f..0.75f) 1f - sin((t - .65f) / .1f * PI.toFloat()) * .12f else 1f
    val r = 15f * press
    d.drawCircle(Color(0xFF2A2E33), r, Offset(cx, cy))
    d.drawCircle(if (confirmed) c.acc else c.edge, r, Offset(cx, cy), style = stroke(1.2f))
    val ang = (-90f - (p * steps) * 36f) * PI.toFloat() / 180f
    ln(c.acc, cx + cos(ang) * r * .35f, cy + sin(ang) * r * .35f, cx + cos(ang) * r * .8f, cy + sin(ang) * r * .8f, 1.6f)
    // Turning arrow while counting, a press ring when confirming.
    if (p in .01f..0.99f) {
        d.drawArc(c.acc.copy(alpha = .7f), -60f, -70f, false, Offset(cx - r - 6f, cy - r - 6f), Size((r + 6f) * 2, (r + 6f) * 2), style = stroke())
    }
    if (t in .65f..0.9f) {
        val q = (t - .65f) / .25f
        d.drawCircle(c.acc.copy(alpha = 1f - q), r + 4f + q * 10f, Offset(cx, cy), style = stroke())
    }
    text("START BREW", cx, 80f, 9f, c.mute)
}

private fun Kit.artFilter(e: Float, t: Float) {
    // Bowl of water
    val bowl = Path().apply { moveTo(12f, 44f); lineTo(88f, 44f); lineTo(80f, 90f); lineTo(20f, 90f); close() }
    d.drawPath(Path().apply { moveTo(14f, 54f); lineTo(86f, 54f); lineTo(80f, 89f); lineTo(20f, 89f); close() }, water(c))
    d.drawPath(bowl, line, style = stroke())
    // Wave on the surface
    val wave = Path().apply {
        moveTo(14f, 54f)
        var x = 14f
        while (x <= 86f) { lineTo(x, 54f + sin((x / 8f) + t * 2 * PI.toFloat()) * .9f); x += 2f }
    }
    d.drawPath(wave, line.copy(alpha = .6f), style = stroke(.8f))
    // Filter sinking in with the entrance.
    val fy = 10f + e * 46f
    rrect(c.soft, 40f, fy, 20f, 28f, 4f, fill = true)
    for (i in 0..3) ln(c.well.copy(alpha = .35f), 43f, fy + 6f + i * 5f, 57f, fy + 6f + i * 5f, .8f)
    rrect(c.acc, 40f, fy - 3f, 20f, 4f, 1.5f, fill = true)
    // Bubbles
    for (i in 0..5) {
        val p = (t + i / 6f) % 1f
        val bx = 34f + (i * 7f) % 32f + sin(p * 9f + i) * 1.5f
        val by = 86f - p * 30f
        d.drawCircle(line.copy(alpha = (1f - p) * e * .9f), .8f + i % 3 * .4f, Offset(bx, by), style = stroke(.7f))
    }
}

private fun Kit.artDate(e: Float, t: Float, due: LocalDate) {
    val months = listOf("GEN", "FEB", "MAR", "APR", "MAG", "GIU", "LUG", "AGO", "SET", "OTT", "NOV", "DIC")
    val now = due.minusMonths(FILTER_MONTHS).monthValue - 1
    val target = due.monthValue - 1
    val cx = 50f; val cy = 48f; val r = 34f
    d.drawCircle(faint, r + 8f, Offset(cx, cy))
    d.drawCircle(line, r + 8f, Offset(cx, cy), style = stroke())
    // Months around the dial, today's month at the top.
    months.forEachIndexed { i, m ->
        val a = ((i - now) * 30f - 90f) * PI.toFloat() / 180f
        val on = i == target
        text(m, cx + cos(a) * r, cy + sin(a) * r, if (on) 11f else 9f, if (on) c.acc else c.mute, bold = on)
    }
    // Pointer turns from today's month to two months ahead, then holds.
    val p = ((t - .15f) / .45f).coerceIn(0f, 1f)
    val eased = 1f - (1f - p) * (1f - p)
    val sweep = 60f * eased
    d.drawArc(c.acc.copy(alpha = .35f), -90f - 15f, sweep + 30f * eased.coerceAtMost(1f), false, Offset(cx - r + 10f, cy - r + 10f), Size((r - 10f) * 2, (r - 10f) * 2), style = stroke(3f))
    val a = (-90f + sweep) * PI.toFloat() / 180f
    ln(c.acc, cx, cy, cx + cos(a) * (r - 12f), cy + sin(a) * (r - 12f), 1.8f)
    dot(c.acc, cx, cy, 2.4f)
    text("+2", cx, cy + 14f, 12f, c.soft)
    text(due.format(DateTimeFormatter.ofPattern("d MMM", Locale.ITALY)), cx, 96f, 12f, if (p >= 1f) c.acc else c.mute)
}

private fun Kit.artTank(e: Float, t: Float) {
    val x = 30f; val y = 8f; val w = 40f; val h = 84f
    val maxY = y + 14f
    // Water rises to MAX (0–.7), holds, resets.
    val p = (t / .7f).coerceIn(0f, 1f)
    val eased = 1f - (1f - p) * (1f - p)
    val level = (y + h - 2f) - eased * (y + h - 2f - maxY)
    val surf = Path().apply {
        moveTo(x + 1f, y + h - 1f)
        var xx = x + 1f
        while (xx <= x + w - 1f) { lineTo(xx, level + sin(xx / 4f + t * 12f) * (1.2f * (1f - p * .6f))); xx += 1.5f }
        lineTo(x + w - 1f, y + h - 1f); close()
    }
    d.drawPath(surf, water(c))
    rrect(line, x, y, w, h, 5f)
    // MAX line
    d.drawLine(c.acc, Offset(x - 4f, maxY), Offset(x + w + 4f, maxY), sw, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f, 1.6f)))
    text("MAX", x + w + 12f, maxY, 11f, c.acc)
    // Thermometer: cold.
    val tx = 16f
    rrect(line, tx - 2.5f, 54f, 5f, 26f, 2.5f)
    d.drawCircle(line, 4.5f, Offset(tx, 82f), style = stroke())
    d.drawCircle(water(c).copy(alpha = .9f), 3f, Offset(tx, 82f))
    rrect(water(c).copy(alpha = .9f), tx - 1f, 66f, 2f, 14f, 1f, fill = true)
}

private fun Kit.artBeans(e: Float, t: Float) {
    // Hopper: wide top, narrow bottom.
    val hop = Path().apply { moveTo(20f, 36f); lineTo(80f, 36f); lineTo(66f, 88f); lineTo(34f, 88f); close() }
    d.drawPath(hop, faint)
    // Bean bed rising with time.
    val fill = (.25f + t * .45f)
    val by = 88f - fill * 52f
    val bed = Path().apply {
        val k = (by - 36f) / 52f
        moveTo(20f + 14f * k, by); lineTo(80f - 14f * k, by); lineTo(66f, 88f); lineTo(34f, 88f); close()
    }
    d.drawPath(bed, BeanBrown.copy(alpha = .55f))
    d.drawPath(hop, line, style = stroke())
    // Lid lifted above, the locked lever inside.
    rrect(line, 18f, 22f - e * 8f, 64f, 5f, 2.5f)
    ln(c.acc, 50f, 78f, 50f, 86f, 2f)
    dot(c.acc, 50f, 78f, 2f)
    // Falling beans
    for (i in 0..5) {
        val p = (t * 1.5f + i / 6f) % 1f
        val x = 38f + (i * 11f) % 26f
        val y = 6f + p * (by - 6f)
        bean(x, y, i * 40f + p * 180f, 1f - (p - .85f).coerceAtLeast(0f) * 6f)
    }
}

private fun Kit.artLock(e: Float, t: Float) {
    // Seen from below: the group head ring, the portafilter turning from the dot to the lock.
    val cx = 50f; val cy = 42f
    d.drawCircle(faint, 30f, Offset(cx, cy))
    d.drawCircle(line, 30f, Offset(cx, cy), style = stroke())
    val startA = 150f // handle out to the lower left
    val endA = 90f // straight towards you
    // The portafilter's dot sits 30° before its handle: it starts on the group's dot and ends at the lock.
    val dotOff = -30f
    fun at(a: Float, r: Float) = Offset(cx + cos(a * PI.toFloat() / 180f) * r, cy + sin(a * PI.toFloat() / 180f) * r)
    // Marks on the group head: orange dot and the lock arrow.
    val dotOn = at(startA + dotOff, 34f)
    dot(OrangeDot, dotOn.x, dotOn.y, 2.2f)
    val lk = at(endA + dotOff, 36f)
    padlock(lk.x, lk.y, if (t > .7f) c.acc else line)
    // Rotation 0 → 1 between .3 and .7
    val p = ((t - .3f) / .4f).coerceIn(0f, 1f)
    val eased = p * p * (3 - 2 * p)
    val a = startA + (endA - startA) * eased
    d.drawCircle(c.soft, 21f, Offset(cx, cy))
    d.drawCircle(c.well.copy(alpha = .4f), 15f, Offset(cx, cy), style = stroke(.8f))
    val pd = at(a + dotOff, 18f)
    dot(OrangeDot, pd.x, pd.y, 2f)
    val h0 = at(a, 22f)
    val h1 = at(a, 50f)
    ln(c.soft, h0.x, h0.y, h1.x, h1.y, 4.5f)
    // Turning arrow while it rotates.
    if (p in .02f..0.98f) d.drawArc(c.acc, startA + dotOff, (endA - startA) * eased, false, Offset(cx - 42f, cy - 42f), Size(84f, 84f), style = stroke(1.2f))
    if (t < .3f) {
        val pulse = (sin(t / .3f * 2 * PI.toFloat()) + 1) / 2
        d.drawCircle(OrangeDot.copy(alpha = .3f + .5f * pulse), 4.5f, dotOn, style = stroke(.8f))
    }
}

private fun Kit.artFlush(e: Float, t: Float) {
    // Group head and portafilter at the top.
    rrect(line, 30f, 4f, 40f, 8f, 2f)
    rrect(c.soft, 34f, 12f, 32f, 7f, 2.5f, fill = true)
    ln(c.soft, 66f, 15f, 90f, 18f, 3f)
    // Big cup (≥ 415 ml) and the 415 line.
    val cup = Path().apply { moveTo(24f, 40f); lineTo(76f, 40f); lineTo(72f, 92f); lineTo(28f, 92f); close() }
    val lineY = 48f
    val p = ((t - .12f) / .7f).coerceIn(0f, 1f)
    val level = 91f - p * (91f - lineY)
    val k = (level - 40f) / 52f
    val water = Path().apply { moveTo(24f + 4f * k, level); lineTo(76f - 4f * k, level); lineTo(72f, 91f); lineTo(28f, 91f); close() }
    d.drawPath(water, water(c))
    d.drawPath(cup, line, style = stroke())
    ln(line, 76f, 52f, 84f, 52f); ln(line, 84f, 52f, 84f, 74f); ln(line, 84f, 74f, 74f, 74f)
    d.drawLine(c.acc, Offset(20f, lineY), Offset(80f, lineY), sw, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f, 1.6f)))
    text("415 ml", 90f, lineY - 5f, 10f, c.acc)
    // Two streams while pouring.
    if (t in .1f..0.84f) {
        ln(water(c).copy(alpha = .9f), 47f, 19f, 47f, level, 1.4f)
        ln(water(c).copy(alpha = .9f), 53f, 19f, 53f, level, 1.4f)
    }
    // Settings and beeps
    text("CLASSIC · M+", 50f, 98f, 10f, c.mute)
    if (t in .08f..0.18f || t in .84f..0.94f) {
        val q = if (t < .5f) (t - .08f) / .1f else (t - .84f) / .1f
        for (i in 0..1) d.drawArc(c.acc.copy(alpha = 1f - q), -40f, 80f, false, Offset(70f - (i + 1) * 4f, 2f - (i + 1) * 2f), Size((i + 1) * 8f + 4f, (i + 1) * 8f + 4f), style = stroke(.9f))
        text("bip", 92f, 6f, 9f, c.acc)
    }
}

private fun Kit.artReady(e: Float, t: Float) {
    // Saucer and cup with crema.
    d.drawOval(line, Offset(16f, 82f), Size(68f, 10f), style = stroke())
    val cup = Path().apply { moveTo(28f, 50f); lineTo(72f, 50f); cubicTo(72f, 72f, 64f, 84f, 50f, 84f); cubicTo(36f, 84f, 28f, 72f, 28f, 50f); close() }
    d.drawPath(cup, faint)
    d.drawPath(cup, line, style = stroke())
    d.drawOval(c.acc.copy(alpha = .85f * e), Offset(30f, 47f), Size(40f, 7f))
    d.drawArc(line, -90f, 180f, false, Offset(66f, 56f), Size(14f, 14f), style = stroke())
    wisps(50f, 40f, t, e)
}

/* ----- small pieces ----- */

private val OrangeDot = Color(0xFFF08A24)
private val BeanBrown = Color(0xFF7A4E2D)

private fun Kit.wisps(x: Float, base: Float, t: Float, a: Float) {
    for (i in 0..2) {
        val p = (t + i / 3f) % 1f
        val path = Path()
        val x0 = x + (i - 1) * 8f
        path.moveTo(x0, base)
        var y = base
        while (y > base - 26f) {
            path.lineTo(x0 + sin((base - y) / 5f + p * 6f) * 2.2f, y)
            y -= 1.5f
        }
        d.withTransform({ translate(0f, -p * 6f) }) {
            drawPath(path, c.soft.copy(alpha = a * (1f - p) * .7f), style = stroke(.9f))
        }
    }
}

private fun Kit.drop(x: Float, y: Float, r: Float, col: Color) {
    val p = Path().apply {
        moveTo(x, y - r * 2.2f)
        cubicTo(x + r * .4f, y - r, x + r, y - r * .4f, x + r, y + r * .2f)
        cubicTo(x + r, y + r * 1.1f, x - r, y + r * 1.1f, x - r, y + r * .2f)
        cubicTo(x - r, y - r * .4f, x - r * .4f, y - r, x, y - r * 2.2f)
        close()
    }
    d.drawPath(p, col)
}

private fun Kit.bean(x: Float, y: Float, deg: Float, a: Float) {
    d.rotate(deg, Offset(x, y)) {
        drawOval(BeanBrown.copy(alpha = a.coerceIn(0f, 1f)), Offset(x - 2.6f, y - 1.8f), Size(5.2f, 3.6f))
        drawLine(Color.Black.copy(alpha = .35f * a.coerceIn(0f, 1f)), Offset(x - 1.8f, y), Offset(x + 1.8f, y), sw * .5f)
    }
}

private fun Kit.padlock(x: Float, y: Float, col: Color) {
    d.drawArc(col, 180f, 180f, false, Offset(x - 2.6f, y - 5f), Size(5.2f, 6f), style = stroke(.9f))
    rrect(col, x - 3.6f, y - 2f, 7.2f, 5.6f, 1f, fill = true)
}

private inline fun Kit.withScale(s: Float, px: Float, py: Float, block: () -> Unit) {
    d.withTransform({ scale(s, s, Offset(px, py)) }) { block() }
}
