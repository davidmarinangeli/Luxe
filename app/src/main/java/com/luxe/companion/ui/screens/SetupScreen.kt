package com.luxe.companion.ui.screens

import androidx.annotation.StringRes
import android.graphics.ImageDecoder
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Dp
import com.luxe.companion.ui.theme.DmSans
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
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
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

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
)

/** What the stage shows; its ordinal is the clip number (res/raw/setup_<theme>_<NN>.webp). */
private enum class Art { MACHINE, LEVEL, TAPE, WASH, STRIP, HD, FILTER, DATE, TANK, BEANS, LOCK, FLUSH, READY }

/** First-time setup, in the order of the manual's "Getting started" (printed pages 68–75). */
private val STEPS = listOf(
    SetupStep(R.string.ob_intro_t, Art.MACHINE, body = R.string.ob_intro_b, extra = Extra.VIDEO),
    SetupStep(R.string.ob_place_t, Art.LEVEL, points = listOf(R.string.ob_place_1, R.string.ob_place_2, R.string.ob_place_3)),
    SetupStep(R.string.ob_unbox_t, Art.TAPE, body = R.string.ob_unbox_b, extra = Extra.ACCESSORIES),
    SetupStep(R.string.ob_wash_t, Art.WASH, body = R.string.ob_wash_b),
    SetupStep(
        R.string.ob_strip_t, Art.STRIP,
        points = listOf(R.string.ob_strip_1, R.string.ob_strip_2, R.string.ob_strip_3),
        timers = listOf(Timer(R.string.ob_timer_dip, 10), Timer(R.string.ob_timer_wait, 60)),
        extra = Extra.HARDNESS,
    ),
    SetupStep(R.string.ob_hd_t, Art.HD, points = listOf(R.string.ob_hd_1, R.string.ob_hd_2, R.string.ob_hd_3, R.string.ob_hd_4)),
    SetupStep(
        R.string.ob_filter_t, Art.FILTER,
        points = listOf(R.string.ob_filter_1, R.string.ob_filter_2, R.string.ob_filter_3),
        timers = listOf(Timer(R.string.ob_timer_soak, 300), Timer(R.string.ob_timer_rinse, 60)),
    ),
    SetupStep(R.string.ob_date_t, Art.DATE, points = listOf(R.string.ob_date_1, R.string.ob_date_2), extra = Extra.DATE),
    SetupStep(R.string.ob_tank_t, Art.TANK, points = listOf(R.string.ob_tank_1, R.string.ob_tank_2)),
    SetupStep(R.string.ob_beans_t, Art.BEANS, points = listOf(R.string.ob_beans_1, R.string.ob_beans_2, R.string.ob_beans_3)),
    SetupStep(R.string.ob_lock_t, Art.LOCK, points = listOf(R.string.ob_lock_1, R.string.ob_lock_2, R.string.ob_lock_3)),
    SetupStep(R.string.ob_flush_t, Art.FLUSH, points = listOf(R.string.ob_flush_1, R.string.ob_flush_2, R.string.ob_flush_3, R.string.ob_flush_4)),
    SetupStep(R.string.ob_ready_t, Art.READY, body = R.string.ob_ready_b),
)

private val ACCESSORIES = listOf(
    R.string.ob_acc_single, R.string.ob_acc_double, R.string.ob_acc_luxe, R.string.ob_acc_portafilter,
    R.string.ob_acc_funnel, R.string.ob_acc_tamper, R.string.ob_acc_disc, R.string.ob_acc_brush,
    R.string.ob_acc_tablets, R.string.ob_acc_descale, R.string.ob_acc_strip, R.string.ob_acc_filter, R.string.ob_acc_housing,
)

/** The water filter's date dial runs two months (manual: "set date 2 months ahead"). */
private const val FILTER_MONTHS = 2L


/**
 * First-time setup of the machine, step by step from the manual, each step with a looping
 * studio clip (rendered by tools/setup-art). Hardness and the filter date go straight into Care.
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
                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp))) {
                    // Timers float over the bottom of the clip of what they time (strip, filter); the clip moves up for them.
                    val lift = if (st.timers.isEmpty()) 0.dp else (st.timers.size * 46 + 10).dp / 2
                    Stage(st, hd = hd, lift = lift)
                    if (st.timers.isNotEmpty()) {
                        Column(
                            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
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

/** One looping clip per step and theme, in [Art] order. */
/** Purple of a test-strip pad at the highest hardness (the picker uses it). */
private val StripPurple = Color(0xFF9A63D6)

private val CLIPS_DARK = intArrayOf(
    R.raw.setup_dark_00, R.raw.setup_dark_01, R.raw.setup_dark_02, R.raw.setup_dark_03, R.raw.setup_dark_04,
    R.raw.setup_dark_05, R.raw.setup_dark_06, R.raw.setup_dark_07, R.raw.setup_dark_08, R.raw.setup_dark_09,
    R.raw.setup_dark_10, R.raw.setup_dark_11, R.raw.setup_dark_12,
)
private val CLIPS_LIGHT = intArrayOf(
    R.raw.setup_light_00, R.raw.setup_light_01, R.raw.setup_light_02, R.raw.setup_light_03, R.raw.setup_light_04,
    R.raw.setup_light_05, R.raw.setup_light_06, R.raw.setup_light_07, R.raw.setup_light_08, R.raw.setup_light_09,
    R.raw.setup_light_10, R.raw.setup_light_11, R.raw.setup_light_12,
)

/**
 * Where the machine's display shows "hd N" in the HD clip: centre and cap height as fractions
 * of the frame (from tools/setup-art, `meta` of the hd scene). The number is the owner's, so the
 * app writes it on the rendered glass.
 */
private const val HD_X = 0.2482f
private const val HD_Y = 0.3886f
private const val HD_H = 0.0676f

/** Draws an animated drawable (AnimatedImageDrawable) and redraws whenever it asks to. */
@Composable
private fun rememberClip(id: Int): Drawable? {
    val ctx = LocalContext.current
    val clip by produceState<Drawable?>(null, id) {
        value = withContext(Dispatchers.IO) {
            runCatching { ImageDecoder.decodeDrawable(ImageDecoder.createSource(ctx.resources, id)) }.getOrNull()
        }
    }
    return clip
}

@Composable
private fun Stage(s: SetupStep, hd: Int?, lift: Dp) {
    val c = LocalLuxe.current
    val clip = rememberClip((if (c.isLight) CLIPS_LIGHT else CLIPS_DARK)[s.art.ordinal])
    val tm = rememberTextMeasurer()
    val enter = remember { Animatable(0f) }
    LaunchedEffect(clip) { if (clip != null) enter.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) }
    // The drawable keeps its callback weakly: hold it here. Each frame it asks for, we redraw.
    var tick by remember { mutableIntStateOf(0) }
    val handler = remember { Handler(Looper.getMainLooper()) }
    val cb = remember {
        object : Drawable.Callback {
            override fun invalidateDrawable(who: Drawable) { tick++ }
            override fun scheduleDrawable(who: Drawable, what: Runnable, `when`: Long) { handler.postAtTime(what, who, `when`) }
            override fun unscheduleDrawable(who: Drawable, what: Runnable) { handler.removeCallbacks(what, who) }
        }
    }
    DisposableEffect(clip) {
        val d = clip
        d?.callback = cb
        (d as? android.graphics.drawable.Animatable)?.start()
        onDispose {
            (d as? android.graphics.drawable.Animatable)?.stop()
            d?.callback = null
        }
    }
    Canvas(
        Modifier.fillMaxSize().graphicsLayer {
            alpha = enter.value
            scaleX = 1.04f - .04f * enter.value
            scaleY = 1.04f - .04f * enter.value
        },
    ) {
        tick
        val d = clip ?: return@Canvas
        val iw = d.intrinsicWidth.toFloat()
        val ih = d.intrinsicHeight.toFloat()
        val liftPx = lift.toPx()
        val k = max(size.width / iw, (size.height + liftPx) / ih)
        val ox = (size.width - iw * k) / 2
        val oy = (size.height - ih * k) / 2 - liftPx
        drawIntoCanvas { cv ->
            val n = cv.nativeCanvas
            n.save()
            n.translate(ox, oy)
            n.scale(k, k)
            d.setBounds(0, 0, iw.toInt(), ih.toInt())
            d.draw(n)
            n.restore()
        }
        if (s.art == Art.HD) {
            // "hd N" on the display glass, in the display's own white with a little glow.
            val cm = HD_H * ih * k // one centimetre on the panel, in px
            val capPx = cm * .55f
            val style = TextStyle(
                color = Color.White.copy(alpha = .95f), fontFamily = DmSans, fontWeight = FontWeight.Medium,
                fontSize = (capPx / .7f).toSp(), shadow = Shadow(Color.White.copy(alpha = .55f), blurRadius = capPx * .35f),
            )
            val r = tm.measure("hd " + (hd?.toString() ?: "5"), style)
            drawText(r, topLeft = Offset(ox + HD_X * iw * k - r.size.width / 2f, oy + HD_Y * ih * k + cm * .4f - r.size.height / 2f))
        }
    }
}
