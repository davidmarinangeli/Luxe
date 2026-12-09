package com.luxe.companion.ui.screens

import android.os.SystemClock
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
import com.luxe.companion.R
import com.luxe.companion.data.BrewPrefs
import com.luxe.companion.data.machine.Basket
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.DrinkKind
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.Strength
import com.luxe.companion.ui.components.Cta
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

@Composable
fun BrewScreen(vm: LuxeViewModel, drink: Drink, onStartTimer: () -> Unit, onPuck: () -> Unit) {
    val c = LocalLuxe.current
    val settings by vm.settings.collectAsState()
    val bean by vm.activeBean.collectAsState()
    val scope = BrewPrefs.scope(bean)

    val rec = BrewPrefs.rec(settings, scope, drink.id)
    val mine = BrewPrefs.mine(settings, scope, drink.id) ?: rec ?: DEFAULT_GRIND
    val strength = Strength.ofDots(settings["strength.${drink.id}"]?.toIntOrNull()) ?: drink.defaultStrength
    val temp = BrewPrefs.temp(settings, scope)
    var step by rememberSaveable { mutableIntStateOf(2) }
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

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        /* ----- steps: the open one gets the room, the others shrink to one line ----- */
        Column(
            Modifier
                .width(262.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Column(Modifier.padding(start = 6.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                val b = bean
                val day = b?.let { beanDay(it) }
                Lab(
                    when {
                        b == null -> stringResource(R.string.bean_none)
                        day == null -> b.name
                        else -> stringResource(R.string.bean_day_short, b.name, day)
                    },
                )
                H(stringResource(drink.nameRes), 24.sp, maxLines = 1)
            }
            val steps = brewSteps(drink, strength, mine, rec)
            val setup = BrewSetup(drink, mine, rec, strength, temp.takeIf { drink.tempControl })
            steps.forEachIndexed { i, (title, detail) ->
                val n = i + 1
                if (n == step) {
                    // After tamping is when the before-brew puck photo makes sense.
                    val extra = if (n == TAMP_STEP) stringResource(R.string.step_puck_photo) to { vm.startTimerFor(setup); onPuck() } else null
                    // The last step is where brewing happens: its card holds the only way forward.
                    val go = if (n == steps.size) stringResource(R.string.start_timer) to { vm.startTimerFor(setup); onStartTimer() } else null
                    OpenStep(
                        n, title, detail, last = n == steps.size, modifier = Modifier.weight(1f), extra = extra, go = go,
                        ear = if (n == GRIND_STEP) { { GrindEar(vm) } } else null,
                    ) {
                        if (n == GRIND_STEP) vm.markGrindNext()
                        if (n < steps.size) step = n + 1
                    }
                } else {
                    ClosedStep(n, title, done = n < step) { step = n }
                }
            }
        }

        /* ----- grind crown ----- */
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Lab(stringResource(R.string.dial_label))
            GrindDial(
                value = if (editingRec) rec ?: mine else mine,
                mine = mine,
                recommended = rec,
                caption = stringResource(if (editingRec) R.string.dial_rec else R.string.dial_mine),
                captionAccent = editingRec,
            ) { v ->
                vm.put(if (editingRec) BrewPrefs.recKey(scope, drink.id) else BrewPrefs.mineKey(scope, drink.id), v.toString())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            Txt(hint, Modifier.height(36.dp), size = 12.sp, color = c.soft, lineHeight = 16.8.sp, align = TextAlign.Center)
        }

        /* ----- settings for this drink and this coffee ----- */
        Column(
            Modifier
                .width(196.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .glass(22.dp)
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.SpaceEvenly,
            ) {
                SetRow(stringResource(R.string.row_basket), drink.basket?.let { stringResource(it.shortRes) } ?: "—")
                SetRow(stringResource(R.string.row_dose), drink.doseG?.let { stringResource(R.string.value_g, num(it)) })
                SetRow(stringResource(R.string.row_output), drink.outputMl[strength]?.let { stringResource(R.string.value_ml, num(it)) })
                SetRow(
                    stringResource(R.string.strength),
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = c.acc, letterSpacing = 0.15.em)) { append(strength.glyph) }
                        if (drink.kind != DrinkKind.AMERICANO) append("  " + num(MachineFacts.ESPRESSO_RATIO.getValue(strength)) + ":1")
                    },
                    sub = stringResource(R.string.tap_to_change),
                ) { vm.put("strength.${drink.id}", strength.next().dots.toString()) }
                if (drink.tempControl) {
                    val b = bean
                    SetRow(
                        stringResource(R.string.row_temp),
                        buildAnnotatedString { append(temp.label) },
                        sub = if (b == null) stringResource(R.string.temp_for_coffee) else stringResource(R.string.temp_for_bean, b.name),
                        last = true,
                    ) { vm.put(BrewPrefs.tempKey(scope), temp.next().name) }
                } else {
                    SetRow(stringResource(R.string.row_temp), stringResource(R.string.value_na), last = true)
                }
            }
        }
    }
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
    Row(Modifier.fillMaxWidth().height(26.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(if (on) c.fill else c.mute))
        Txt(
            if (on) stringResource(R.string.grind_ear_on, String.format(Locale.ITALY, "%.1f", (now - vm.grindStartedAt) / 1000.0))
            else stringResource(R.string.grind_ear_listening),
            size = 12.sp, weight = FontWeight.SemiBold, color = if (on) c.acc else c.soft, maxLines = 1,
        )
        Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(c.track)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(shown).background(if (on) c.fill else c.soft))
        }
    }
}

/** The step being done right now: big, takes all the spare height. Tap to move on. */
@Composable
private fun OpenStep(
    n: Int, title: String, detail: String, last: Boolean, modifier: Modifier,
    extra: Pair<String, () -> Unit>? = null, go: Pair<String, () -> Unit>? = null,
    ear: (@Composable () -> Unit)? = null, onNext: () -> Unit,
) {
    val c = LocalLuxe.current
    Column(
        modifier
            .fillMaxWidth()
            .press(onClick = onNext)
            .glass(20.dp)
            .padding(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            StepBadge(n, on = true, done = false, size = 32.dp)
            AnimatedContent(title, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(90)) }, label = "title") { t ->
                H(t, 19.sp, maxLines = 2)
            }
        }
        AnimatedContent(
            detail,
            Modifier.weight(1f),
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(90)) },
            label = "detail",
        ) { d ->
            Txt(d, Modifier.fillMaxWidth(), size = 15.sp, lineHeight = 21.sp, color = c.ink)
        }
        ear?.invoke()
        extra?.let { (label, act) -> Ghost(label, Modifier.fillMaxWidth(), height = 40.dp, onClick = act) }
        go?.let { (label, act) -> Cta(label, Modifier.fillMaxWidth(), height = 52.dp, fontSize = 15.sp, trailing = Icons.Arrow, onClick = act) }
        if (!last && extra == null) {
            Txt(stringResource(R.string.step_next), Modifier.fillMaxWidth(), size = 11.sp, color = c.mute, align = TextAlign.End)
        }
    }
}

@Composable
private fun ClosedStep(n: Int, title: String, done: Boolean, onClick: () -> Unit) {
    val c = LocalLuxe.current
    Row(
        Modifier
            .fillMaxWidth()
            .press(onClick = onClick)
            .height(34.dp)
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepBadge(n, on = false, done = done, size = 24.dp)
        Txt(title, size = 13.sp, weight = FontWeight.SemiBold, color = if (done) c.mute else c.soft, maxLines = 1)
    }
}

@Composable
private fun StepBadge(n: Int, on: Boolean, done: Boolean, size: Dp) {
    val c = LocalLuxe.current
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (on) c.fill else Color.Transparent)
            .border(1.dp, if (on) c.fill else if (done) c.acc.copy(alpha = .5f) else c.edge, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Txt(if (done) "✓" else n.toString(), size = 12.sp, weight = FontWeight.Bold, color = if (on) c.onFill else if (done) c.acc else c.soft)
    }
}

/** Label / value line in the settings card, larger than InfoRow to use the card's height. */
@Composable
private fun ColumnScope.SetRow(label: String, value: String?, sub: String? = null, last: Boolean = false, onClick: (() -> Unit)? = null) {
    val c = LocalLuxe.current
    if (value == null) {
        SetRowBody(label, sub, last, onClick) { Txt(stringResource(R.string.value_unknown), size = 13.sp, color = c.mute, maxLines = 1) }
    } else {
        SetRowBody(label, sub, last, onClick) { Txt(value, size = 18.sp, weight = FontWeight.Bold, maxLines = 1) }
    }
}

@Composable
private fun ColumnScope.SetRow(
    label: String,
    value: androidx.compose.ui.text.AnnotatedString,
    sub: String? = null,
    last: Boolean = false,
    onClick: (() -> Unit)? = null,
) = SetRowBody(label, sub, last, onClick) { Txt(value, size = 18.sp, weight = FontWeight.Bold, maxLines = 1) }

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
            Txt(label, size = 13.sp, color = c.soft, maxLines = 1)
            if (sub != null) Txt(sub, size = 10.sp, color = c.mute, maxLines = 1)
        }
        value()
    }
}

/** Two-way switch under the crown: which number the crown is setting. */
@Composable
private fun Segment(label: String, value: String, on: Boolean, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .press(onClick = onClick)
            .height(40.dp)
            .clip(shape)
            .background(if (on) c.inv else Color.Transparent)
            .border(1.dp, if (on) c.inv else c.glassBd, shape)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(label, size = 12.sp, weight = FontWeight.SemiBold, color = if (on) c.onInv else c.soft)
        Txt(value, size = 15.sp, weight = FontWeight.Bold, color = if (on) c.onInv else c.ink)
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
            Txt(caption, size = 11.sp, color = if (captionAccent) c.acc else c.mute, maxLines = 1)
        }
    }
}
