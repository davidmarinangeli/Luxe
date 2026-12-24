package com.luxe.companion.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.luxe.companion.R
import com.luxe.companion.scale.ScaleHub
import com.luxe.companion.scale.WeighTask
import com.luxe.companion.scale.WeighTask.Label
import com.luxe.companion.scale.Weigher
import com.luxe.companion.scale.Weigher.Stage
import com.luxe.companion.ui.theme.LocalAppLocale
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LocalMachineProfile
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * The kitchen scale on screen (owner, 2026-12-22: "it should be the only thing you really see", both hands are on
 * the portafilter). Without a connected scale none of this is composed. While something is being weighed its number takes
 * the whole screen ([ScaleStage]); once done it shrinks back into the step's own row ([ScaleRow]).
 */

/** While this is on screen the scale is about [task]; [onEvent] hears it settle and be lifted off. */
@Composable
fun Weighing(hub: ScaleHub, task: WeighTask?, teach: Boolean = false, onEvent: (Weigher.Event, Double) -> Unit) {
    val now by rememberUpdatedState(onEvent)
    DisposableEffect(hub, task) {
        val w = task?.let { hub.begin(it, teach) { e, g -> now(e, g) } }
        onDispose { if (w != null) hub.end(w) }
    }
}

/** How long the finished number stays before the step comes back. */
private const val OK_MS = 1700L

private fun Label.res() = when (this) {
    Label.PORTAFILTER -> R.string.scale_l_portafilter
    Label.DOSE -> R.string.scale_l_dose
    Label.CUP -> R.string.scale_l_cup
    Label.YIELD -> R.string.scale_l_yield
    Label.MILK -> R.string.scale_l_milk
    Label.CREAM -> R.string.scale_l_cream
    Label.TONIC -> R.string.scale_l_tonic
    Label.GELATO -> R.string.scale_l_gelato
    Label.SPREAD -> R.string.scale_l_spread
}

private val Label.liquid get() = this == Label.MILK || this == Label.CREAM || this == Label.TONIC

/** Milk and cream weigh about 1.03 g a ml. */
fun Label.density() = if (this == Label.MILK || this == Label.CREAM) 1.03 else 1.0

private fun WeighTask.targetG(): Double? = when (this) {
    is WeighTask.Dose -> nominalG
    is WeighTask.Yield -> usualG
    is WeighTask.Fill -> targetG
    else -> null
}

private val WeighTask.clip get() = when (this) {
    WeighTask.EmptyPortafilter -> "scale_empty"
    is WeighTask.Dose -> "scale_full"
    is WeighTask.Fill -> if (inJug) "scale_pour" else "scale_glass"
    is WeighTask.Yield -> "scale_yield"
    else -> "scale_cup"
}

/** The number as shown: ml for what is poured, tenths for coffee, whole grams for what is heavy. */
@Composable
private fun shownNumber(task: WeighTask, g: Double): String {
    val l = LocalAppLocale.current
    return when {
        task.label.liquid -> "%.0f".format(l, g / task.label.density())
        task == WeighTask.EmptyPortafilter || task == WeighTask.Cup || task.label == Label.GELATO -> "%.0f".format(l, g)
        else -> "%.1f".format(l, g)
    }
}

@Composable
private fun shownTarget(task: WeighTask): String? {
    val t = task.targetG() ?: return null
    val v = if (task.label.liquid) t / task.label.density() else t
    return if (abs(v - v.roundToInt()) < .05) v.roundToInt().toString() else "%.1f".format(LocalAppLocale.current, v)
}

@Composable
private fun unitOf(task: WeighTask) = if (task.label.liquid) "ml" else stringResource(R.string.g)

/**
 * Swells with every change, more for a bigger one, and springs back when the weight stands still; pops once
 * more when [ok] comes.
 */
@Composable
private fun rememberSwell(value: Double, ok: Boolean): Animatable<Float, *> {
    val s = remember { Animatable(1f) }
    var before by remember { mutableStateOf(value) }
    LaunchedEffect(value) {
        val d = abs(value - before)
        before = value
        if (d >= .1) {
            s.animateTo((1f + (.035f + d.toFloat() * .012f).coerceAtMost(.13f)), tween(110))
            s.animateTo(1f, spring(dampingRatio = .42f, stiffness = Spring.StiffnessMediumLow))
        }
    }
    LaunchedEffect(ok) {
        if (ok) {
            s.animateTo(1.2f, tween(150, easing = FastOutSlowInEasing))
            s.animateTo(1f, spring(dampingRatio = .38f, stiffness = Spring.StiffnessLow))
        }
    }
    return s
}

/** The bar fills towards a tick at 5/6 of its width, so going over still shows. */
@Composable
private fun ScaleBar(fraction: Float, modifier: Modifier, h: Dp = 6.dp) {
    val c = LocalLuxe.current
    val f by animateFloatAsState(fraction, spring(stiffness = Spring.StiffnessLow), label = "bar")
    Canvas(modifier.height(h + 8.dp)) {
        val y = 4.dp.toPx()
        val r = CornerRadius(h.toPx() / 2)
        drawRoundRect(c.track, Offset(0f, y), Size(size.width, h.toPx()), r)
        if (f > .001f) drawRoundRect(c.fill, Offset(0f, y), Size((size.width * f * 5 / 6).coerceIn(h.toPx(), size.width), h.toPx()), r)
        drawLine(c.ink, Offset(size.width * 5 / 6, 0f), Offset(size.width * 5 / 6, size.height), 2.dp.toPx(), StrokeCap.Round)
    }
}

/** The tick, drawn as a stroke that runs, inside a ring that closes, with one wave going out. */
@Composable
fun OkMark(size: Dp, modifier: Modifier = Modifier) {
    val c = LocalLuxe.current
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) }
    Canvas(modifier.size(size)) {
        val r = this.size.minDimension / 2
        val w = r * .13f
        val ring = (p.value / .6f).coerceAtMost(1f)
        val tick = ((p.value - .45f) / .55f).coerceIn(0f, 1f)
        drawCircle(c.fill.copy(alpha = .45f * (1 - p.value)), r * (1f + 1.3f * p.value), style = Stroke(w))
        drawCircle(c.fill.copy(alpha = .16f * ring), r)
        drawArc(c.fill, -90f, 360f * ring, false, Offset(w / 2, w / 2), Size(2 * r - w, 2 * r - w), style = Stroke(w, cap = StrokeCap.Round))
        val whole = Path().apply { moveTo(r * .58f, r * 1.03f); lineTo(r * .9f, r * 1.33f); lineTo(r * 1.44f, r * .72f) }
        val part = Path()
        PathMeasure().apply { setPath(whole, false); getSegment(0f, length * tick, part) }
        if (tick > 0f) drawPath(part, c.fill, style = Stroke(w * 1.25f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Over the whole app, rail included: the live weight, the guide clip before it, and the island. */
@Composable
fun BoxScope.ScaleStage(hub: ScaleHub, onTaught: (WeighTask) -> Unit) {
    val shown = hub.shown
    // The finished number stays a moment, then the step comes back; it returns if the weight changes again.
    var held by remember { mutableStateOf(false) }
    LaunchedEffect(shown?.task, shown?.stage) {
        held = shown?.stage == Stage.OK
        if (held) { delay(OK_MS); held = false }
    }
    val full = hub.on && shown != null && !hub.hidden && (hub.teaching || shown.stage == Stage.LIVE || held)
    // Leaving, the last number is still what shrinks away.
    var lastShown by remember { mutableStateOf<ScaleHub.Shown?>(null) }
    if (full) lastShown = shown
    AnimatedVisibility(
        full, Modifier.fillMaxSize(),
        enter = fadeIn(tween(180)) + scaleIn(spring(dampingRatio = .72f, stiffness = 320f), initialScale = .72f),
        exit = fadeOut(tween(260)) + scaleOut(tween(320, easing = FastOutSlowInEasing), targetScale = .34f, transformOrigin = TransformOrigin(.4f, .62f)),
    ) {
        val s = lastShown ?: return@AnimatedVisibility
        val c = LocalLuxe.current
        Box(
            Modifier.fillMaxSize().luxeBackground(c).press {
                if (hub.teaching) onTaught(s.task)
                hub.teaching = false
                hub.hidden = s.stage != Stage.WAITING
            },
        ) {
            AnimatedContent(hub.teaching, transitionSpec = { fadeIn(tween(240)) + scaleIn(tween(240), .92f) togetherWith fadeOut(tween(140)) }, label = "stage") { teach ->
                if (teach) Teach(s.task) else BigWeight(s)
            }
        }
    }
    ScaleIsland(hub, Modifier.align(Alignment.TopCenter))
}

/** The number, as big as the screen lets it: read from a metre away with both hands busy. */
@Composable
private fun BigWeight(s: ScaleHub.Shown) {
    val c = LocalLuxe.current
    val haptic = LocalHapticFeedback.current
    val ok = s.stage == Stage.OK
    LaunchedEffect(ok) { if (ok) haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
    // Never weighed empty: any number would be a guess.
    val unknown = s.unknown
    val swell = rememberSwell(s.net, ok)
    val glow by animateFloatAsState(if (ok) 1f else 0f, tween(500), label = "glow")
    Box(
        Modifier.fillMaxSize().drawBehind {
            val r = size.width * .5f
            val at = Offset(size.width / 2, size.height * .52f)
            drawCircle(Brush.radialGradient(listOf(c.fill.copy(alpha = .07f + .17f * glow), Color.Transparent), at, r), r, at)
        },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Txt(stringResource(s.task.label.res()), size = 24.sp, weight = FontWeight.SemiBold, color = c.soft, maxLines = 1)
            // The funnel is on where it was off, or the other way round: what to do is the big thing, there is no number yet.
            if (unknown && s.funnel != 0) Box(Modifier.height(190.dp).padding(horizontal = 40.dp), contentAlignment = Alignment.Center) {
                H(stringResource(if (s.funnel > 0) R.string.scale_funnel_on else R.string.scale_funnel_off), 72.sp, maxLines = 1, minSize = 40.sp)
            } else Row(
                Modifier.graphicsLayer { scaleX = swell.value; scaleY = swell.value },
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom,
            ) {
                H(if (unknown) "—" else shownNumber(s.task, s.net), 168.sp, color = if (ok) c.acc else c.ink, tabular = true, letterSpacing = (-.045).em, maxLines = 1)
                Txt(unitOf(s.task), Modifier.padding(bottom = 34.dp), size = 40.sp, weight = FontWeight.SemiBold, color = c.mute)
            }
            // One slot under the number: the way to the target, then the tick.
            Box(Modifier.height(72.dp), contentAlignment = Alignment.Center) {
                val target = s.task.targetG()
                if (ok) Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    OkMark(56.dp)
                    H(stringResource(if (s.task is WeighTask.Fill) R.string.scale_ok_fill else R.string.scale_ok_saved), 28.sp, maxLines = 1)
                } else if (unknown) Txt(
                    stringResource(
                        when {
                            s.task is WeighTask.Yield -> R.string.scale_unknown_cup
                            s.funnel != 0 -> R.string.scale_funnel_d
                            else -> R.string.scale_unknown_empty
                        },
                    ),
                    Modifier.padding(horizontal = 40.dp), size = 20.sp, color = c.soft, maxLines = 2, minSize = 16.sp,
                )
                else if (target != null) Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    ScaleBar((s.net / target).toFloat().coerceIn(0f, 1.2f), Modifier.width(380.dp), 14.dp)
                    H("${shownTarget(s.task)} ${unitOf(s.task)}", 26.sp, color = c.soft, maxLines = 1)
                }
            }
        }
    }
}

/** What to put on the scale, shown rather than told: our own 3D clip and one sentence. */
@Composable
private fun Teach(task: WeighTask) {
    val c = LocalLuxe.current
    val profile = LocalMachineProfile.current
    val (title, text) = when (task) {
        WeighTask.EmptyPortafilter -> R.string.scale_t_empty to R.string.scale_t_empty_d
        is WeighTask.Dose -> R.string.scale_t_dose to R.string.scale_t_dose_d
        is WeighTask.Fill -> (if (task.inJug) R.string.scale_t_jug else R.string.scale_t_glass) to R.string.scale_t_fill_d
        is WeighTask.Yield -> R.string.scale_t_yield to R.string.scale_t_yield_d
        WeighTask.Cup -> R.string.scale_t_cup to R.string.scale_t_cup_d
    }
    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Clip(task.clip, profile.model, 600f, 600f, playing = true, modifier = Modifier.fillMaxHeight().width(420.dp))
        Column(Modifier.weight(1f).padding(horizontal = 36.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            H(stringResource(title), 32.sp, maxLines = 3, minSize = 24.sp)
            Txt(stringResource(text), size = 19.sp, lineHeight = 27.sp, color = c.soft)
            Txt(stringResource(R.string.scale_t_skip), Modifier.padding(top = 10.dp), size = 16.sp, weight = FontWeight.SemiBold, color = c.acc)
        }
    }
}

/**
 * The scale's state at the top edge: it opens like an island when the scale connects or drops, then stays a
 * small lit LED for as long as the scale is there.
 */
@Composable
fun ScaleIsland(hub: ScaleHub, modifier: Modifier = Modifier) {
    val c = LocalLuxe.current
    var open by remember { mutableStateOf(false) }
    var lost by remember { mutableStateOf(false) }
    var seen by remember { mutableIntStateOf(hub.losses) }
    LaunchedEffect(hub.on, hub.losses) {
        lost = !hub.on && hub.losses > seen
        seen = hub.losses
        if (hub.on || lost) { open = true; delay(2600); open = false; if (lost) { delay(400); lost = false } }
    }
    val unit = hub.on && hub.wrongUnit
    val wide = open || unit
    if (!hub.on && !lost) return
    val bouncy = spring<Dp>(dampingRatio = .62f, stiffness = 280f)
    val w by animateDpAsState(if (wide) (if (unit) 330.dp else 270.dp) else 30.dp, bouncy, label = "w")
    val h by animateDpAsState(if (wide) 46.dp else 6.dp, bouncy, label = "h")
    val pulse by rememberInfiniteTransition(label = "led").animateFloat(.35f, 1f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "p")
    val led = if (hub.on) c.fill else c.mute
    val shape = RoundedCornerShape(23.dp)
    Box(
        modifier.padding(top = 5.dp).size(w.coerceAtLeast(6.dp), h.coerceAtLeast(6.dp))
            .drawBehind {
                // The light it throws on the glass around it.
                if (hub.on) for (k in 1..3) {
                    val g = k * 3.dp.toPx()
                    drawRoundRect(c.fill.copy(alpha = .10f * pulse), Offset(-g, -g), Size(size.width + 2 * g, size.height + 2 * g), CornerRadius(size.height / 2 + g))
                }
            }
            .clip(shape).background(if (wide) Color(0xFF0B0C0E) else led)
            .then(if (wide) Modifier.border(1.dp, led.copy(alpha = .55f), shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.animation.AnimatedVisibility(wide, enter = fadeIn(tween(200, delayMillis = 130)) + scaleIn(tween(220, delayMillis = 130), .8f), exit = fadeOut(tween(80))) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(11.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).graphicsLayer { alpha = if (hub.on) pulse else 1f }.clip(CircleShape).background(led))
                LuxeIcon(Icons.Scale, 20.dp, led)
                Txt(
                    stringResource(if (unit) R.string.scale_unit else if (hub.on) R.string.scale_connected else R.string.scale_lost),
                    size = 16.sp, weight = FontWeight.SemiBold, color = Color(0xFFF2EFEA), maxLines = 1, minSize = 13.sp,
                )
            }
        }
    }
}

/** In the step's card, where the microphone row sits: what the scale waits for, then what it weighed. A tap opens the clip. */
@Composable
fun ScaleRow(hub: ScaleHub, modifier: Modifier = Modifier) {
    val c = LocalLuxe.current
    val s = hub.shown ?: return
    Row(
        modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(14.dp)).press { hub.hidden = false; hub.teaching = true }
            .background(c.fill.copy(alpha = if (c.isLight) .16f else .10f)).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LuxeIcon(Icons.Scale, 18.dp, c.acc)
        if (s.net > 0.0 && s.task.targetG() != null) {
            ScaleBar((s.net / s.task.targetG()!!).toFloat().coerceIn(0f, 1.2f), Modifier.weight(1f))
        } else {
            Txt(
                stringResource(
                    if (s.net > 0.0) s.task.label.res() else when (s.task) {
                        WeighTask.EmptyPortafilter -> R.string.scale_r_empty
                        is WeighTask.Dose -> R.string.scale_r_dose
                        is WeighTask.Fill -> if (s.task.inJug) R.string.scale_r_jug else R.string.scale_r_glass
                        else -> R.string.scale_r_cup
                    },
                ),
                Modifier.weight(1f), size = 14.sp, weight = FontWeight.SemiBold, maxLines = 1, minSize = 12.sp,
            )
        }
        if (s.net > 0.0) Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            H(shownNumber(s.task, s.net), 20.sp, color = c.acc, tabular = true, maxLines = 1)
            Txt((shownTarget(s.task)?.let { "/ $it " } ?: "") + unitOf(s.task), Modifier.padding(bottom = 2.dp), size = 14.sp, color = c.mute, maxLines = 1)
        }
    }
}

/**
 * Before the shot, once a cup is known: which one goes under the spouts. Setting any empty cup on the scale picks it too,
 * and a new one joins the others.
 */
@Composable
fun CupRow(hub: ScaleHub, cups: List<Double>, onCup: (Double) -> Unit) {
    val c = LocalLuxe.current
    Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LuxeIcon(Icons.Scale, 18.dp, c.acc)
        Txt(stringResource(R.string.scale_cup_which), Modifier.weight(1f), size = 14.sp, weight = FontWeight.SemiBold, maxLines = 1, minSize = 12.sp)
        CupChips(cups, hub.cup.cupG, onCup)
        Txt(
            stringResource(R.string.scale_cup_more),
            Modifier.press { hub.hidden = false; hub.teaching = true }.padding(horizontal = 6.dp, vertical = 10.dp),
            size = 14.sp, weight = FontWeight.SemiBold, color = c.acc, maxLines = 1,
        )
    }
}

/** Empty cups by their weight, lightest first so none moves. [over] a picture the colours are fixed. */
@Composable
private fun CupChips(cups: List<Double>, picked: Double?, onCup: (Double) -> Unit, over: Boolean = false) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(18.dp)
    cups.sorted().forEach { g ->
        val on = picked != null && abs(g - picked) < .05
        Box(
            Modifier.height(36.dp).clip(shape).press { onCup(g) }
                .background(if (on) c.fill else if (over) Color(0xB3181B1F) else c.chip)
                .border(1.dp, if (on) Color.Transparent else if (over) Color.White.copy(alpha = .28f) else c.line, shape)
                .padding(horizontal = if (over) 9.dp else 13.dp),
            contentAlignment = Alignment.Center,
        ) {
            Txt(
                "%.0f".format(LocalAppLocale.current, g) + if (over) "" else " " + stringResource(R.string.g), size = 14.sp, weight = FontWeight.Bold,
                color = if (on) Color(0xFF1A1206) else if (over) Color.White else c.ink, maxLines = 1,
            )
        }
    }
}

/** The timer's face with the cup on the scale: grams are the big number, seconds the small one. */
@Composable
fun CupFace(grams: Double, settled: Boolean, seconds: String, size: TextUnit = 54.sp) {
    val c = LocalLuxe.current
    val swell = rememberSwell(grams, settled)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Lab(stringResource(R.string.scale_l_yield))
        Row(Modifier.graphicsLayer { scaleX = swell.value; scaleY = swell.value }, verticalAlignment = Alignment.Bottom) {
            H("%.1f".format(LocalAppLocale.current, grams), size, color = if (settled) c.acc else c.ink, tabular = true, letterSpacing = (-.04).em, maxLines = 1)
            Txt(stringResource(R.string.g), Modifier.padding(start = 3.dp, bottom = 10.dp), size = 18.sp, color = c.mute)
        }
        Box(Modifier.height(30.dp), contentAlignment = Alignment.Center) {
            if (settled) OkMark(28.dp) else H(seconds, 22.sp, color = c.soft, tabular = true, maxLines = 1)
        }
    }
}

/**
 * After the shot, with nothing on the scale: the card asks for the cup. The clip shows it, and every few seconds the card gives
 * itself a little shake so it is noticed from a step away.
 */
@Composable
fun WeighCard(cupG: Double, cups: List<Double>, onCup: (Double) -> Unit, modifier: Modifier, onByHand: () -> Unit) {
    val c = LocalLuxe.current
    val loop = rememberInfiniteTransition(label = "nudge")
    val t by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(3400, easing = LinearEasing)), label = "t")
    val halo by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "halo")
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier.fillMaxWidth().graphicsLayer {
            val s = if (t < .22f) sin(t / .22f * PI.toFloat()) else 0f
            scaleX = 1f + .06f * s
            scaleY = scaleX
            rotationZ = 1.8f * s * sin(t / .22f * 5 * PI.toFloat())
        }.drawBehind {
            val grow = 7.dp.toPx() * halo
            drawRoundRect(c.fillSh, Offset(-grow, -grow), Size(size.width + 2 * grow, size.height + 2 * grow), CornerRadius(22.dp.toPx() + grow))
        }.clip(shape).border(1.5.dp, c.fill, shape),
    ) {
        Clip("scale_yield", LocalMachineProfile.current.model, 600f, 600f, playing = true, modifier = Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xE60D0F11), Color.Transparent)))
                .padding(start = 16.dp, top = 12.dp, end = 14.dp, bottom = 14.dp),
        ) {
            H(stringResource(R.string.scale_after), 20.sp, Modifier.padding(end = 40.dp), color = Color.White, maxLines = 1, minSize = 15.sp)
            Txt(
                stringResource(R.string.scale_after_d, "%.0f".format(LocalAppLocale.current, cupG)),
                Modifier.padding(top = 5.dp), size = 14.sp, lineHeight = 17.sp, color = Color.White.copy(alpha = .78f), maxLines = 1, minSize = 11.sp,
            )
        }
        // Several cups: the one it takes off is lit, and a tap says it was another.
        if (cups.size > 1) Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE60D0F11))))
                .padding(start = 12.dp, top = 22.dp, end = 12.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        ) { CupChips(cups, cupG, onCup, over = true) }
        val hand = stringResource(R.string.scale_by_hand)
        Box(
            Modifier.align(Alignment.TopEnd).padding(8.dp).size(40.dp).clip(CircleShape).press(onClick = onByHand)
                .background(Color.White.copy(alpha = .14f)).semantics { contentDescription = hand },
            contentAlignment = Alignment.Center,
        ) { LuxeIcon(Icons.Edit, 17.dp, Color.White) }
    }
}

/** Beside the ring: how fast it runs, and what this cup usually is. Replaces the words, the button and the steppers. */
@Composable
fun CupCard(grams: Double, flow: Double?, usual: Double?, doseG: Double?, modifier: Modifier, shown: Boolean = false) {
    val c = LocalLuxe.current
    val l = LocalAppLocale.current
    Column(
        modifier.fillMaxWidth().glass(22.dp).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // [shown]: weighed after the shot, so the grams are this card's number; live they are in the ring already.
        Lab(stringResource(if (shown) R.string.scale_l_yield else R.string.scale_flow))
        if (shown) Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            H("%.1f".format(l, grams), 40.sp, color = c.acc, tabular = true, maxLines = 1)
            Txt(stringResource(R.string.g), Modifier.padding(bottom = 6.dp).weight(1f), size = 17.sp, color = c.mute)
            if (flow != null) Txt("%.1f g/s".format(l, flow), Modifier.padding(bottom = 6.dp), size = 16.sp, weight = FontWeight.SemiBold, color = c.soft, maxLines = 1)
        } else Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            H(flow?.let { "%.1f".format(l, it) } ?: "—", 40.sp, tabular = true, maxLines = 1)
            Txt("g/s", Modifier.padding(bottom = 6.dp), size = 17.sp, color = c.mute)
        }
        if (usual != null) ScaleBar((grams / usual).toFloat().coerceIn(0f, 1.2f), Modifier.fillMaxWidth())
        val lines = listOfNotNull(
            usual?.let { stringResource(R.string.scale_usual, "%.0f".format(l, it)) },
            doseG?.takeIf { it > 0 && grams > 3 }?.let { stringResource(R.string.dose_ratio, "%.1f".format(l, it), "%.1f".format(l, grams), "%.1f".format(l, grams / it)) },
        )
        Txt(lines.joinToString("\n"), size = 14.sp, lineHeight = 18.sp, color = c.soft, maxLines = 3, minSize = 12.sp)
    }
}
