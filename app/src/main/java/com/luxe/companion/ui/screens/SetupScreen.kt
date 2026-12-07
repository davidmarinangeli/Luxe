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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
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
import com.luxe.companion.ui.components.QrCode
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LuxeColors
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/** Ninja's own setup clip for the ES601 (Vimeo, given by the owner 2026-12-07); opens on the Pixel via QR. */
private const val NINJA_SETUP_VIDEO = "https://vimeo.com/1090531954"

/** Setting key: epoch day the first-time setup guide was finished. */
const val SETUP_DONE_KEY = "setup.done"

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
        Modifier.fillMaxWidth().glass(18.dp).padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QrCode(NINJA_SETUP_VIDEO, 84.dp)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(22.dp).clip(CircleShape).background(c.fill), contentAlignment = Alignment.Center) { LuxeIcon(Icons.Play, 11.dp, c.onFill) }
                Txt(stringResource(R.string.ob_video_t), size = 14.sp, weight = FontWeight.Bold)
            }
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
    // Entrance once (0 → 1), the step's loop (0 → 1), and a slow swing that turns the camera.
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(1400, easing = FastOutSlowInEasing)) }
    val inf = rememberInfiniteTransition(label = "stage")
    val loop by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(s.loopMs, easing = LinearEasing), RepeatMode.Restart), label = "t")
    val swing by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(11000, easing = LinearEasing), RepeatMode.Restart), label = "sway")
    Canvas(
        Modifier.fillMaxSize().padding(12.dp).graphicsLayer {
            val e = enter.value
            alpha = e.coerceIn(0f, 1f)
            translationY = (1f - e) * 24.dp.toPx()
            scaleX = .94f + .06f * e
            scaleY = .94f + .06f * e
        },
    ) {
        val u = min(size.width, size.height) / 100f
        val ox = (size.width - 100 * u) / 2
        val oy = (size.height - 100 * u) / 2
        withTransform({ translate(ox, oy); scale(u, u, Offset.Zero) }) {
            setupArt(s.art, c, tm, u, enter.value, loop, sin(swing * 2 * PI.toFloat()), hd ?: 3, filterDue)
        }
    }
}
