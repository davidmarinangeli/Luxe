package com.luxe.companion.ui.screens

import android.os.SystemClock
import androidx.compose.ui.graphics.Shadow
import androidx.compose.animation.core.FastOutSlowInEasing
import com.luxe.companion.ui.theme.LuxeTheme
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.luxe.companion.ui.components.Clip
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import kotlinx.coroutines.delay
import java.util.Locale

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.luxe.companion.BrewSetup
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.TimerPhase
import com.luxe.companion.R
import com.luxe.companion.data.BrewPrefs
import com.luxe.companion.data.machine.Basket
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.DrinkKind
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.Strength
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.ui.components.Tag
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.border
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.NumberDisc
import com.luxe.companion.ui.components.markBold
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.layout.Spacer
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.face
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.components.steelDisc
import com.luxe.companion.ui.theme.LocalLuxe
import kotlin.math.atan2
import kotlin.math.roundToInt

/** Step 3 is tamping: the before-brew puck photo is offered there. */
private const val GRIND_STEP = 2
private const val TAMP_STEP = 3
private const val DEFAULT_GRIND = 13 // middle of the 1..25 dial, only until the owner sets a value
private const val STEP_DEG = 270f / 24f // one click of the side dial on our 270 degree sweep
/** The open step's width when the grind dial sits beside it (the grind step); wider on every other step. */
private val OPEN_W = 290.dp
/** The text column of the wide card keeps the narrow card's width, so nothing reflows when it widens. */
private val TEXT_W = OPEN_W
/** The vertical step list on the left. */
private val STEPS_W = 118.dp
private const val VIDEO_IDLE_MS = 5000
/** One clip per brew step, cut from Ninja's "Getting started" video by tools/setup-video/brew_clips.py. */
private val BREW_CLIPS = listOf(R.raw.brew_01, R.raw.brew_02, R.raw.brew_03, R.raw.brew_04, R.raw.brew_05, R.raw.brew_06)
private val BREW_POSTERS = listOf(
    R.drawable.brew_poster_01, R.drawable.brew_poster_02, R.drawable.brew_poster_03,
    R.drawable.brew_poster_04, R.drawable.brew_poster_05, R.drawable.brew_poster_06,
)
private val OVER_CLIP = Shadow(Color.Black.copy(alpha = .85f), blurRadius = 10f)
private const val CLIP_W = 600f
private const val CLIP_H = 480f

/** The open step's clip: what it plays, whether it plays, the idle ring's progress (read when drawn). */
private class StepVideo(
    val clip: Int, val poster: Int, val playing: Boolean,
    val progress: () -> Float, val show: () -> Unit, val stop: () -> Unit,
)

@Composable
fun BrewScreen(
    vm: LuxeViewModel, drink: Drink, onStartTimer: () -> Unit, onPuck: () -> Unit,
    /** Screenshot tests: open on this step, with its clip already playing. */
    startStep: Int = 1, startPlaying: Boolean = false,
) {
    val c = LocalLuxe.current
    val settings by vm.settings.collectAsState()
    val bean by vm.activeBean.collectAsState()
    val scope = BrewPrefs.scope(bean)

    val rec = BrewPrefs.rec(settings, scope, drink.id)
    val mine = BrewPrefs.mine(settings, scope, drink.id) ?: rec ?: DEFAULT_GRIND
    val strength = Strength.ofDots(settings["strength.${drink.id}"]?.toIntOrNull()) ?: drink.defaultStrength
    val temp = BrewPrefs.temp(settings, scope)
    var step by rememberSaveable { mutableIntStateOf(startStep) }
    var editingRec by rememberSaveable { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    // The grind step listens for the grinder; a full grind heard ending moves on to tamping.
    val onGrindStep = step == GRIND_STEP
    DisposableEffect(onGrindStep) {
        if (onGrindStep) vm.startGrindEar()
        onDispose { if (onGrindStep) vm.stopGrindEar() }
    }
    val heard = vm.grindsHeard
    var seen by remember { mutableIntStateOf(heard) }
    LaunchedEffect(heard) {
        if (heard > seen) {
            seen = heard
            if (step == GRIND_STEP) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                step = TAMP_STEP
            }
        }
    }

    val steps = brewSteps(drink, strength, mine, rec)
    val shortTitles = listOf(
        stringResource(R.string.step_short_basket), stringResource(R.string.step_short_grind, mine),
        stringResource(R.string.step_short_tamp), stringResource(R.string.step_short_lock),
        stringResource(R.string.step_short_select), stringResource(R.string.step_short_brew),
    )
    val setup = BrewSetup(drink, mine, rec, strength, temp.takeIf { drink.tempControl })
    val last = steps.size
    fun toTimer() {
        // The timer takes the microphone over before this screen lets it go: no gap in the recording.
        vm.startProbe("timer")
        onStartTimer()
    }
    fun advance() {
        if (step == GRIND_STEP) vm.markGrindNext()
        when {
            step < last -> step++
            vm.phase == TimerPhase.RUNNING -> toTimer()
            else -> { vm.startTimerFor(setup); toTimer() }
        }
    }

    // The brew step listens for the pump (owner, 2026-12-11): pressing START BREW without tapping
    // "Sono pronto" still times the shot. The pump's first pulse starts it, and the timer opens running.
    val onBrewStep = step == last
    DisposableEffect(onBrewStep) {
        if (onBrewStep) {
            vm.startTimerFor(setup)
            vm.startProbe("brew")
        }
        onDispose { if (onBrewStep) vm.stopProbe("brew") }
    }
    LaunchedEffect(onBrewStep, vm.phase) {
        if (onBrewStep && vm.phase == TimerPhase.RUNNING && vm.heard) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            toTimer()
        }
    }

    // Video help (owner, 2026-12-10): after 5 s without a touch the step's clip plays, or at once on "?".
    // A tap on the clip stops it, and it stays stopped on that step.
    var touchedAt by remember { mutableLongStateOf(0L) }
    var playing by remember(step) { mutableStateOf(startPlaying && step == startStep) }
    var stopped by remember(step) { mutableStateOf(false) }
    val ring = remember(step) { Animatable(0f) }
    LaunchedEffect(step, touchedAt, playing, stopped) {
        ring.snapTo(0f)
        // Not on the grind step (owner chose G3, 2026-12-11): there the hands are on the dial, and the clip
        // would cover it; "?" opens it over the whole screen.
        if (playing || stopped || step == GRIND_STEP) return@LaunchedEffect
        ring.animateTo(1f, tween(VIDEO_IDLE_MS, easing = LinearEasing))
        playing = true
    }
    val video = StepVideo(
        clip = BREW_CLIPS[step - 1], poster = BREW_POSTERS[step - 1], playing = playing,
        progress = { ring.value }, show = { playing = true }, stop = { playing = false; stopped = true },
    )

    BoxWithConstraints(
        Modifier.fillMaxSize().pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent(PointerEventPass.Initial)
                    touchedAt = SystemClock.uptimeMillis()
                }
            }
        },
    ) {
    val dialW = (maxWidth - STEPS_W - OPEN_W - 32.dp).coerceAtLeast(0.dp)
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        /* ----- the drink and its settings in one line; intensity and temperature cycle on a tap ----- */
        Row(
            Modifier.fillMaxWidth().height(36.dp).padding(start = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            H(stringResource(drink.nameRes), 24.sp, Modifier.weight(1f), maxLines = 1, minSize = 18.sp)
            Tag(drink.basket?.let { stringResource(it.shortRes) } ?: "—")
            val dose = drink.doseG?.let { stringResource(R.string.value_g, num(it)) }
            val out = drink.outputMl[strength]?.let { stringResource(R.string.value_ml, num(it)) }
            if (dose != null || out != null) {
                Tag(listOfNotNull(dose, out).joinToString(" → "))
            }
            SettingTag(strength.glyph, null, c.acc, stringResource(R.string.strength)) {
                vm.put("strength.${drink.id}", strength.next().dots.toString())
            }
            if (drink.tempControl) {
                SettingTag(temp.label, stringResource(R.string.brew_temp_tag), c.ink, stringResource(R.string.row_temp)) {
                    vm.put(BrewPrefs.tempKey(scope), temp.next().name)
                }
            }
        }
        Row(Modifier.fillMaxWidth().weight(1f)) {
            /* ----- the steps, top to bottom like the guide itself: the open one glows ----- */
            StepColumn(steps.map { it.first }, shortTitles, step - 1, Modifier.width(STEPS_W).fillMaxHeight()) { step = it + 1 }
            Spacer(Modifier.width(16.dp))
            val (title, detail) = steps[step - 1]
            // After tamping is when the before-brew puck photo makes sense.
            val extra = if (step == TAMP_STEP) stringResource(R.string.step_puck_photo) to { vm.startTimerFor(setup); onPuck() } else null
            OpenStep(
                step, title, detail, Modifier.weight(1f).fillMaxHeight(), wide = !onGrindStep, video = video, extra = extra,
                display = if (onGrindStep) { { MachineDisplay(mine, rec) } } else null,
                ear = when (step) {
                    GRIND_STEP -> { { GrindEar(vm) } }
                    last -> { { PumpEar(vm) } }
                    else -> null
                },
                actions = {
                    StepActions(
                        next = stringResource(if (step == last) R.string.start_timer else R.string.brew_next),
                        onBack = if (step > 1) { { step-- } } else null,
                        onNext = ::advance,
                    )
                },
                onNext = ::advance,
            )

            /* ----- grind crown: only on the grind step; after it the step card takes its room ----- */
            AnimatedVisibility(
                onGrindStep,
                enter = expandHorizontally(tween(420)) + fadeIn(tween(300, 120)),
                exit = shrinkHorizontally(tween(420)) + fadeOut(tween(160)),
            ) {
            Row(Modifier.fillMaxHeight()) {
            Spacer(Modifier.width(16.dp))
        Column(
            Modifier
                .width(dialW)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Lab(stringResource(R.string.dial_label))
            GrindDial(
                value = if (editingRec) rec ?: mine else mine,
                mine = mine,
                recommended = rec,
                caption = stringResource(if (editingRec) R.string.dial_rec else R.string.dial_mine),
                captionAccent = editingRec,
                diameter = 176.dp,
            ) { v ->
                vm.put(if (editingRec) BrewPrefs.recKey(scope, drink.id) else BrewPrefs.mineKey(scope, drink.id), v.toString())
            }
            Row(Modifier.glass(24.dp).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Segment(stringResource(R.string.seg_mine), mine.toString(), on = !editingRec) { editingRec = false }
                Segment(stringResource(R.string.seg_machine), rec?.toString() ?: "?", on = editingRec) {
                    if (rec == null) vm.put(BrewPrefs.recKey(scope, drink.id), mine.toString())
                    editingRec = true
                }
            }
            val hint = when {
                editingRec -> stringResource(R.string.hint_rec_editing)
                rec == null -> stringResource(R.string.hint_rec_unknown)
                mine == rec -> stringResource(R.string.hint_same)
                mine > rec -> pluralStringResource(R.plurals.hint_coarser_than, mine - rec, mine - rec)
                else -> pluralStringResource(R.plurals.hint_finer_than, rec - mine, rec - mine)
            }
            Txt(hint, Modifier.fillMaxWidth().height(57.dp), size = 14.sp, color = c.soft, lineHeight = 19.sp, align = TextAlign.Center)
        }
        }
        }
        }
    }
    // The grind step's clip, over everything at its own shape; a tap anywhere closes it.
    if (onGrindStep && playing) {
        Box(
            Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp)).background(Color(0xFF0D0F11)).press(onClick = video.stop),
            contentAlignment = Alignment.Center,
        ) {
            Clip(video.clip, video.poster, CLIP_W, CLIP_H, true, Modifier.fillMaxHeight().aspectRatio(CLIP_W / CLIP_H).clip(RoundedCornerShape(16.dp)))
            VideoTag(Modifier.align(Alignment.TopStart).padding(12.dp))
            Txt(
                stringResource(R.string.brew_video_close), Modifier.align(Alignment.BottomEnd).padding(16.dp),
                size = 15.sp, weight = FontWeight.SemiBold, color = Color(0xFFF2EFEA), maxLines = 1, shadow = OVER_CLIP,
            )
        }
    }
    }
}

/**
 * The grind step's two numbers the way the machine's display shows them (owner chose G3, 2026-12-11):
 * "current" lit (the value to turn the dial to), "recommended" dimmed. Always dark, like the display.
 */
@Composable
private fun MachineDisplay(mine: Int, rec: Int?) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF0A0C0D))
            .border(1.dp, Color.White.copy(alpha = .1f), RoundedCornerShape(12.dp)).padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(28.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        for ((value, lit) in listOf(mine.toString() to true, (rec?.toString() ?: "--") to false)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                H(
                    value, 34.sp, color = if (lit) Color(0xFFDFE8F0) else Color(0xFF6F7880), tabular = true, maxLines = 1,
                    shadow = if (lit) Shadow(Color(0xAABED7F0), blurRadius = 14f) else null,
                )
                Txt(
                    stringResource(if (lit) R.string.brew_lcd_current else R.string.brew_lcd_rec),
                    size = 12.sp, weight = FontWeight.Medium, color = Color(0xFFA9AEB4), maxLines = 1,
                )
            }
        }
    }
}

/** The drink's name as the machine's ESPRESSO menu shows it on the display. */
private fun menuWord(kind: DrinkKind) = when (kind) {
    DrinkKind.AMERICANO -> R.string.menu_americano
    DrinkKind.COLD_PRESSED -> R.string.menu_cold_pressed
    else -> R.string.menu_espresso
}

@Composable
private fun brewSteps(drink: Drink, strength: Strength, mine: Int, rec: Int?): List<Pair<String, String>> {
    val basket = drink.basket ?: Basket.DOUBLE
    val grindDetail = if (rec == null || rec == mine) {
        stringResource(R.string.step_grind_detail, mine)
    } else {
        stringResource(R.string.step_grind_detail_own, mine, rec)
    }
    return listOf(
        stringResource(R.string.step_basket_title, stringResource(basket.nameRes)) to stringResource(R.string.step_basket_detail),
        stringResource(R.string.step_grind_title, mine) to grindDetail,
        stringResource(R.string.step_tamp_title) to
            stringResource(if (basket == Basket.LUXE) R.string.step_tamp_detail_quad else R.string.step_tamp_detail),
        stringResource(R.string.step_lock_title) to stringResource(R.string.step_lock_detail),
        // The machine keeps the last drink chosen: a leftover americano would pour 122 ml of water.
        stringResource(R.string.step_select_title, stringResource(menuWord(drink.kind))) to
            stringResource(R.string.step_select_detail, stringResource(menuWord(drink.kind))),
        stringResource(R.string.step_brew_title) to stringResource(R.string.step_brew_detail, strength.glyph),
    )
}

/**
 * The grind step's ear: listening, or grinding with the seconds counting, and a level meter of how
 * loud the treble is over the room. Shown only when the microphone is open.
 */
@Composable
private fun GrindEar(vm: LuxeViewModel) {
    if (!vm.grindListening) return
    val c = LocalLuxe.current
    var level by remember { mutableFloatStateOf(0f) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(Unit) {
        while (true) {
            level = vm.grindLevel()
            now = SystemClock.elapsedRealtime()
            delay(100)
        }
    }
    val shown by animateFloatAsState(level, tween(100), label = "level")
    val on = vm.grinding
    // Listening: an amber pulse; grinding: a solid amber dot and the seconds counting.
    val pulse = rememberInfiniteTransition(label = "ear").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Restart), label = "p",
    )
    Row(
        Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(14.dp)).background(c.fill.copy(alpha = if (c.isLight) .16f else .10f))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(18.dp).drawBehind {
                val r = size.minDimension / 2f
                if (!on) drawCircle(c.fill.copy(alpha = .5f * (1f - pulse.value)), radius = r * (.45f + .55f * pulse.value))
                drawCircle(c.fill, radius = r * .42f)
            },
        )
        Txt(
            if (on) stringResource(R.string.grind_ear_on, String.format(Locale.ITALY, "%.1f", (now - vm.grindStartedAt) / 1000.0))
            else stringResource(R.string.grind_ear_listening),
            size = 14.sp, weight = FontWeight.SemiBold, color = if (on) c.acc else c.ink, maxLines = 1,
        )
        Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(c.track)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(shown).background(c.fill))
        }
    }
}

/** The brew step's microphone: an amber pulse while the dock waits for the pump. Shown only when the mic is open. */
@Composable
private fun PumpEar(vm: LuxeViewModel) {
    if (!vm.pumpListening) return
    val c = LocalLuxe.current
    val pulse = rememberInfiniteTransition(label = "pump").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Restart), label = "p",
    )
    Row(
        Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(14.dp)).background(c.fill.copy(alpha = if (c.isLight) .16f else .10f))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(18.dp).drawBehind {
                val r = size.minDimension / 2f
                drawCircle(c.fill.copy(alpha = .5f * (1f - pulse.value)), radius = r * (.45f + .55f * pulse.value))
                drawCircle(c.fill, radius = r * .42f)
            },
        )
        Txt(stringResource(R.string.step_brew_listening), size = 14.sp, weight = FontWeight.SemiBold, color = c.ink, maxLines = 1)
    }
}

/**
 * The step being done right now: number disc, title, the full instruction at 18 sp. Tap to move on.
 *
 * Wide (every step but grinding, where the dial needs the room): the text keeps the narrow card's width
 * on the left and the step's clip fills the rest of the card, fading in under the text; still and dim,
 * with the idle ring, until it plays. Narrow (grinding): a "?" ring in the corner and the machine display;
 * the clip opens over the whole screen (BrewScreen), never over the card.
 */
@Composable
private fun OpenStep(
    n: Int, title: String, detail: String, modifier: Modifier,
    wide: Boolean, video: StepVideo,
    extra: Pair<String, () -> Unit>? = null,
    ear: (@Composable () -> Unit)? = null,
    display: (@Composable () -> Unit)? = null,
    actions: @Composable () -> Unit, onNext: () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    BoxWithConstraints(modifier.fillMaxWidth().glass(shape).clip(shape)) {
        when {
            wide -> {
                val clipW = maxWidth - TEXT_W + 20.dp
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .width(clipW)
                        .fillMaxHeight()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                            drawRect(Brush.horizontalGradient(0f to Color.Transparent, .42f to Color.Black), blendMode = BlendMode.DstIn)
                        }
                        .press { if (video.playing) video.stop() else video.show() },
                ) {
                    Clip(video.clip, video.poster, CLIP_W, CLIP_H, video.playing, Modifier.fillMaxSize(), dim = if (video.playing) 0f else 1f)
                }
                // Over the clip's opaque part: the idle ring while it waits, a "Come si fa" tag while it plays.
                Box(Modifier.align(Alignment.CenterEnd).width(clipW * .58f).fillMaxHeight()) {
                    if (video.playing) VideoTag(Modifier.align(Alignment.TopEnd).padding(12.dp))
                    else IdleRing(video, 56.dp, Modifier.align(Alignment.Center), label = true)
                }
                StepText(n, title, detail, Modifier.width(TEXT_W).fillMaxHeight().press(onClick = onNext), extra, ear, null, actions, endPad = 0.dp)
            }
            else -> {
                StepText(n, title, detail, Modifier.fillMaxSize().press(onClick = onNext), extra, ear, display, actions, endPad = 48.dp)
                IdleRing(video, 44.dp, Modifier.align(Alignment.TopEnd).padding(10.dp))
            }
        }
    }
}

@Composable
private fun StepText(
    n: Int, title: String, detail: String, modifier: Modifier,
    extra: Pair<String, () -> Unit>?, ear: (@Composable () -> Unit)?, display: (@Composable () -> Unit)?,
    actions: @Composable () -> Unit, endPad: Dp,
) {
    val c = LocalLuxe.current
    Column(
        modifier.padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            Modifier.padding(end = endPad),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            NumberDisc(n.toString(), 38.dp)
            AnimatedContent(title, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(90)) }, label = "title") { t ->
                H(t, 22.sp, maxLines = 2, minSize = 17.sp)
            }
        }
        // The text takes all the free height, so the ear, the extra and the actions below sit at the card's
        // bottom on every step instead of following the length of the text (owner, 2026-12-11).
        AnimatedContent(
            detail,
            Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(90)) },
            contentAlignment = Alignment.TopStart,
            label = "detail",
        ) { d ->
            // Shrinks (to 14 sp at most) rather than cut a long instruction.
            Txt(markBold(d), Modifier.fillMaxWidth(), size = 18.sp, lineHeight = 1.38.em, color = c.soft, minSize = 14.sp)
        }
        display?.invoke()
        ear?.invoke()
        extra?.let { (label, act) -> Ghost(label, Modifier.fillMaxWidth(), height = 48.dp, icon = Icons.Camera, onClick = act) }
        actions()
    }
}

/** The idle ring: fills in [VIDEO_IDLE_MS], then the clip plays; tap to play it now. */
@Composable
private fun IdleRing(video: StepVideo, size: Dp, modifier: Modifier, label: Boolean = false) {
    val c = LocalLuxe.current
    val desc = stringResource(R.string.brew_video_show)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier
                .size(size)
                .semantics { contentDescription = desc }
                .press(onClick = video.show)
                .drawBehind {
                    val w = 3.dp.toPx()
                    val inset = w / 2
                    val arc = androidx.compose.ui.geometry.Size(this.size.width - w, this.size.height - w)
                    val tl = androidx.compose.ui.geometry.Offset(inset, inset)
                    drawArc(c.track, 0f, 360f, false, tl, arc, style = Stroke(w))
                    drawArc(c.fill, -90f, 360f * video.progress(), false, tl, arc, style = Stroke(w, cap = StrokeCap.Round))
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(size - 10.dp).clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Color(0xFF34393E), Color(0xFF121416)))),
                contentAlignment = Alignment.Center,
            ) {
                if (label) LuxeIcon(Icons.Play, 18.dp, Color(0xFFE8B26A))
                else Txt("?", size = 18.sp, weight = FontWeight.ExtraBold, color = Color(0xFFE8B26A), maxLines = 1)
            }
        }
        if (label) Txt(stringResource(R.string.brew_video_label), size = 14.sp, weight = FontWeight.SemiBold, color = Color(0xFFF2EFEA), maxLines = 1)
    }
}

/** "Come si fa" over a playing clip. */
@Composable
private fun VideoTag(modifier: Modifier) {
    Row(
        modifier.height(28.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xB80D0F11)).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFE8B26A)))
        Txt(stringResource(R.string.brew_video_label).uppercase(), size = 12.sp, weight = FontWeight.Bold, color = Color(0xFFF2EFEA), maxLines = 1)
    }
}

/**
 * The steps as a column, the way they are done (owner, 2026-12-11: the steps are vertical, the dots were not).
 * One 6 dp bar per step: done ones half amber, the open one amber with a glow, the rest the track.
 * No numbers: the open card already carries its number. Tap a step to open it.
 */
@Composable
private fun StepColumn(titles: List<String>, short: List<String>, current: Int, modifier: Modifier, onPick: (Int) -> Unit) {
    val c = LocalLuxe.current
    val glow by rememberInfiniteTransition(label = "glow").animateFloat(
        .55f, 1f, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "g",
    )
    Column(modifier.padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        for (i in titles.indices) {
            val on = i == current
            Row(
                Modifier.fillMaxWidth().weight(1f).heightIn(min = 44.dp).press { onPick(i) }
                    .semantics { contentDescription = titles[i] },
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.width(6.dp).fillMaxHeight().drawBehind {
                        val r = CornerRadius(3.dp.toPx())
                        if (on) {
                            // A soft halo: wider, fainter bars behind the bar itself.
                            for (k in 3 downTo 1) {
                                val g = k * 3.dp.toPx()
                                drawRoundRect(
                                    c.fill.copy(alpha = .10f * glow), Offset(-g, -g / 2), Size(size.width + 2 * g, size.height + g),
                                    CornerRadius(r.x + g),
                                )
                            }
                        }
                        drawRoundRect(
                            when {
                                on -> c.fill
                                i < current -> c.fill.copy(alpha = .55f)
                                else -> c.track
                            },
                            cornerRadius = r,
                        )
                    },
                )
                if (on) H(short[i], 16.sp, color = c.ink, maxLines = 1, minSize = 13.sp)
                else Txt(short[i], size = 15.sp, weight = FontWeight.Medium, color = if (i < current) c.soft else c.mute, maxLines = 1, minSize = 12.sp)
            }
        }
    }
}

/** Inside the open card, bottom: back as a quiet link, forward as the screen's one amber action. */
@Composable
private fun StepActions(next: String, onBack: (() -> Unit)?, onNext: () -> Unit) {
    val c = LocalLuxe.current
    Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            Row(
                Modifier.press(onClick = onBack).height(44.dp).padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LuxeIcon(Icons.Back, 16.dp, c.mute)
                Txt(stringResource(R.string.brew_back), size = 15.sp, weight = FontWeight.SemiBold, color = c.mute, maxLines = 1)
            }
        }
        Spacer(Modifier.weight(1f))
        Cta(next, Modifier.width(164.dp), height = 48.dp, onClick = onNext)
    }
}

/** A header tag whose value cycles on a tap, like the machine's button: the swap glyph says so. */
@Composable
private fun SettingTag(value: String, label: String?, valueColor: Color, description: String, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.height(36.dp).clip(shape).background(c.chip).border(1.dp, c.line, shape).press(onClick = onClick)
            .semantics { contentDescription = "$description $value" }.padding(start = 12.dp, end = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (label != null) Txt(label, size = 14.sp, weight = FontWeight.Medium, color = c.mute, maxLines = 1)
        // Intensity dots get the same spacing as everywhere else.
        val text = buildAnnotatedString { withStyle(SpanStyle(letterSpacing = if (label == null) .15.em else 0.em)) { append(value) } }
        Txt(text, size = 15.sp, weight = FontWeight.Bold, color = valueColor, maxLines = 1)
        LuxeIcon(Icons.Swap, 14.dp, c.mute)
    }
}

/** Label / value line in the settings card, larger than InfoRow to use the card's height. */
@Composable
private fun ColumnScope.SetRow(label: String, value: String?, sub: String? = null, last: Boolean = false, onClick: (() -> Unit)? = null) {
    val c = LocalLuxe.current
    if (value == null) {
        SetRowBody(label, sub, last, onClick) { Txt(stringResource(R.string.value_unknown), size = 14.sp, color = c.mute, maxLines = 1) }
    } else {
        SetRowBody(label, sub, last, onClick) { H(value, 19.sp, maxLines = 1) }
    }
}

@Composable
private fun ColumnScope.SetRow(
    label: String,
    value: androidx.compose.ui.text.AnnotatedString,
    sub: String? = null,
    last: Boolean = false,
    cycles: Boolean = false,
    onClick: (() -> Unit)? = null,
) = SetRowBody(label, sub, last, onClick) {
    // A tap cycles the value, as the machine's button does: say so with the swap glyph.
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(value, size = 19.sp, weight = FontWeight.Bold, maxLines = 1)
        if (cycles) LuxeIcon(Icons.Swap, 16.dp, LocalLuxe.current.mute)
    }
}

@Composable
private fun ColumnScope.SetRowBody(label: String, sub: String?, last: Boolean, onClick: (() -> Unit)?, value: @Composable () -> Unit) {
    val c = LocalLuxe.current
    Row(
        Modifier
            .fillMaxWidth()
            .weight(1f)
            .then(if (onClick != null) Modifier.press(onClick = onClick) else Modifier)
            .drawBehind {
                if (!last) drawLine(c.line, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Txt(label, size = 15.sp, color = c.soft, maxLines = 1)
            if (sub != null) Txt(sub, size = 13.sp, color = c.mute, maxLines = 1)
        }
        value()
    }
}

/** Two-way switch under the crown: which number the crown is setting. */
@Composable
private fun Segment(label: String, value: String, on: Boolean, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(21.dp)
    Row(
        Modifier
            .press(onClick = onClick)
            .height(42.dp)
            .clip(shape)
            .background(if (on) c.inv else Color.Transparent)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(label, size = 14.sp, weight = FontWeight.SemiBold, color = if (on) c.onInv else c.soft)
        H(value, 17.sp, color = if (on) c.onInv else c.ink, maxLines = 1, tabular = true)
    }
}

private fun grindAngle(v: Float): Float = -135f + (v - 1f) * STEP_DEG

/**
 * The side grind dial, 1 (finest) to 25 (coarsest), over a 270 degree sweep.
 * Drag around it like the machine's crown: each 11.25 degrees is one click, with a haptic tick.
 * The knob follows the finger while dragging and the value is saved on release.
 */
@Composable
fun GrindDial(
    value: Int,
    mine: Int,
    recommended: Int?,
    caption: String,
    captionAccent: Boolean,
    diameter: Dp = 214.dp,
    onChange: (Int) -> Unit,
) {
    val c = LocalLuxe.current
    val haptic = LocalHapticFeedback.current
    val latestValue by rememberUpdatedState(value)
    val latestOnChange by rememberUpdatedState(onChange)
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableIntStateOf(value) }
    var dragAngle by remember { mutableFloatStateOf(0f) } // free angle under the finger, for a smooth knob
    val shown = if (dragging) dragValue else value

    val springAngle by animateFloatAsState(
        grindAngle(shown.toFloat()),
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "knob",
    )
    val glow by animateFloatAsState(if (dragging) 1f else 0f, tween(200), label = "glow")

    Box(
        Modifier
            .size(diameter)
            .pointerInput(Unit) {
                fun angleAt(p: Offset): Float {
                    val dx = p.x - size.width / 2f
                    val dy = p.y - size.height / 2f
                    return Math.toDegrees(atan2(dx, -dy).toDouble()).toFloat() // 0 at 12 o'clock, clockwise
                }
                var last = 0f
                var turned = 0f
                var from = 0
                detectDragGestures(
                    onDragStart = { p ->
                        last = angleAt(p)
                        turned = 0f
                        from = latestValue
                        dragValue = from
                        dragAngle = grindAngle(from.toFloat())
                        dragging = true
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val a = angleAt(change.position)
                        var d = a - last
                        if (d > 180f) d -= 360f
                        if (d < -180f) d += 360f
                        last = a
                        turned += d
                        val raw = from + turned / STEP_DEG
                        val clamped = raw.coerceIn(MachineFacts.GRIND_FINEST.toFloat(), MachineFacts.GRIND_COARSEST.toFloat())
                        dragAngle = grindAngle(clamped)
                        val v = clamped.roundToInt()
                        if (v != dragValue) {
                            dragValue = v
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                    onDragEnd = {
                        dragging = false
                        if (dragValue != latestValue) latestOnChange(dragValue)
                    },
                    onDragCancel = {
                        dragging = false
                        if (dragValue != latestValue) latestOnChange(dragValue)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            steelDisc(c.steelSh)
            face(c, size.minDimension / 2f - 10.dp.toPx())
            val top = center.y - 90.dp.toPx()
            for (v in MachineFacts.GRIND_FINEST..MachineFacts.GRIND_COARSEST) {
                val major = v == 1 || v % 5 == 0
                val isRec = v == recommended
                val isMine = v == mine && captionAccent // show "mine" as a marker while setting the machine value
                val h = (if (isRec || isMine) 14 else if (major) 9 else 5).dp.toPx()
                val colour = when {
                    isRec -> c.fill
                    isMine -> c.ink
                    major -> c.tick2
                    else -> c.tick
                }
                rotate(grindAngle(v.toFloat())) {
                    drawLine(colour, Offset(center.x, top), Offset(center.x, top + h), (if (isRec || isMine) 3 else 2).dp.toPx(), StrokeCap.Round)
                }
            }
        }
        // Rotating knob with grip ridges and its pointer mark.
        Box(
            Modifier
                .size(132.dp)
                .graphicsLayer { rotationZ = if (dragging) dragAngle else springAngle }
                .drawBehind {
                    if (glow > 0f) drawCircle(c.fillSh.copy(alpha = c.fillSh.alpha * glow), size.minDimension / 2f + 8.dp.toPx())
                    steelDisc(c.steelSh, shadowDrop = 0f)
                    val r = size.minDimension / 2f
                    for (i in 0 until 36) {
                        rotate(i * 10f) {
                            drawLine(
                                Color.Black.copy(alpha = .10f),
                                Offset(center.x, center.y - r + 1.dp.toPx()),
                                Offset(center.x, center.y - r + 6.dp.toPx()),
                                1.dp.toPx(),
                            )
                        }
                    }
                    val w = 4.dp.toPx()
                    val tl = Offset(center.x - w / 2, 8.dp.toPx())
                    val sz = Size(w, 16.dp.toPx())
                    drawRoundRect(Color(0xFF1A1408), tl, sz, CornerRadius(w / 2))
                    drawRoundRect(Color(0xFFE8B26A).copy(alpha = .9f), tl, sz, CornerRadius(w / 2), style = Stroke(1.dp.toPx()))
                },
        )
        Column(
            Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(c.capA, c.capB)))
                .border(1.dp, c.glassBd, CircleShape),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedContent(shown, transitionSpec = { fadeIn(tween(90)) togetherWith fadeOut(tween(60)) }, label = "v") { v ->
                H(v.toString(), 34.sp, tabular = true, maxLines = 1)
            }
            Txt(caption, size = 13.sp, color = if (captionAccent) c.acc else c.mute, maxLines = 1)
        }
    }
}
