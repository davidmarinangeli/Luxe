package com.luxe.companion.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.State
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import com.luxe.companion.data.machine.CommunityAdvice
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.GemState
import com.luxe.companion.gemini.BeanInfo
import com.luxe.companion.gemini.ruleChange
import com.luxe.companion.R
import com.luxe.companion.data.BrewPrefs
import com.luxe.companion.data.Coach
import com.luxe.companion.data.CoachAdvice
import com.luxe.companion.data.CoachNote
import com.luxe.companion.data.CoachStep
import com.luxe.companion.data.BandKind
import com.luxe.companion.data.Level
import com.luxe.companion.data.PuckIssue
import com.luxe.companion.data.db.PuckEntity
import com.luxe.companion.data.db.file
import com.luxe.companion.data.Reading
import com.luxe.companion.data.Reason
import com.luxe.companion.data.Source
import com.luxe.companion.data.db.BeanEntity
import com.luxe.companion.data.Taste
import com.luxe.companion.data.db.ShotEntity
import com.luxe.companion.data.machine.BrewTemp
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.Strength
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.ui.components.MetalRing
import com.luxe.companion.ui.components.LinkAction
import com.luxe.companion.ui.components.NoteCard
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.core
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.press
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.luxe.companion.ui.components.steel
import com.luxe.companion.ui.theme.LocalAppLocale
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.components.Gap
import com.luxe.companion.ui.components.fadeBottom
import java.util.Locale
import kotlin.math.roundToInt

/** Rate a shot and get one next step (manual first, community tip apart). */
@Composable
fun CoachScreen(vm: LuxeViewModel, shotId: Long, onSaved: () -> Unit, onGone: () -> Unit) {
    val shots by vm.shots.collectAsState()
    val pucks by vm.pucks.collectAsState()
    val beans by vm.beans.collectAsState()
    val settings by vm.settings.collectAsState()
    val shot = shots.firstOrNull { it.id == shotId }
    if (shot == null) {
        // The list may still be loading right after the timer saved the shot.
        LaunchedEffect(shots) { if (shots.isNotEmpty()) onGone() }
        return
    }
    val c = LocalLuxe.current
    var pick by rememberSaveable(shotId) { mutableStateOf(shot.taste) }
    val taste = Taste.of(pick)
    val bean = beans.firstOrNull { it.id == shot.beanId }
    val drink = MachineFacts.drink(shot.drinkId)
    val earlier = shots.filter { it.beanId == shot.beanId && it.drinkId == shot.drinkId && it.atMillis < shot.atMillis }
    // For the newest shot of this coffee and drink, the machine's RECOMMENDED value entered since then wins.
    val newest = shots.none { it.beanId == shot.beanId && it.drinkId == shot.drinkId && it.atMillis > shot.atMillis }
    val recNow = if (newest) BrewPrefs.rec(settings, shot.beanId?.toString() ?: "none", shot.drinkId) else null
    // The after-brew puck photo of this shot: its class counts in the advice, and updates it when Gemini answers.
    val after = pucks.filter { it.shotId == shot.id && it.stage == "after" }.maxByOrNull { it.atMillis }
    val puck = PuckIssue.of(after?.issue)
    val advice = taste?.let {
        Coach.advise(
            shot, it, earlier,
            settlingDone = bean?.let { b -> BrewPrefs.settlingDone(b, settings, shots.filter { s -> s.atMillis <= shot.atMillis }) },
            beanDay = bean?.let { b -> beanDay(b) },
            kind = drink?.kind,
            recNow = recNow,
            history = shots,
            puck = puck,
        )
    }
    val just = System.currentTimeMillis() - shot.atMillis < 10 * 60_000
    val label = stringResource(R.string.coach_when, shotDrinkName(shot), if (just) stringResource(R.string.coach_just_now) else whenLabel(shot.atMillis))
    val reading = Coach.read(shot, shots)
    // Two steps: the question alone, then the evaluation slides in. A shot already rated opens on the evaluation.
    var evaluated by rememberSaveable(shotId) { mutableStateOf(shot.taste != null) }
    var armed by remember(shotId) { mutableStateOf<String?>(null) }
    LaunchedEffect(armed) {
        if (armed != null) {
            delay(800)
            evaluated = true
            armed = null
        }
    }
    // Gemini reads the shot once the evaluation is on screen; the coach's step stays, Gemini agrees or offers its own.
    val sig = if (taste != null && advice != null) vm.gemSig(shot, taste, advice) else null
    LaunchedEffect(evaluated, sig) { if (evaluated && taste != null && advice != null) vm.readShot(shot, taste, advice) }
    val gem = sig?.let { vm.gemFor(shot.id, it) }
    val gemDone = (gem as? GemState.Done)?.reading
    val differs = gemDone?.agrees == false && gemDone.change != null
    var useGemini by rememberSaveable(sig) { mutableStateOf(settings["gem.${shot.id}.pick"] == "gemini") }
    val chosen = if (differs && useGemini) gemDone!!.change else null
    val beanInfo = bean?.let { BeanInfo.fromJson(settings["bean.info.${it.id}"]) }
    val t by animateFloatAsState(if (evaluated) 1f else 0f, tween(750, easing = CubicBezierEasing(.22f, 1f, .36f, 1f)), label = "steps")

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat()
        if (t < 1f) {
            Box(Modifier.fillMaxSize().graphicsLayer { translationX = -.28f * w * t; alpha = 1f - t }) {
                Ask(label, reading, pick, armed) { key -> if (armed == null) { pick = key; armed = key } }
            }
        }
        if (t > 0f) {
            Row(
                Modifier.fillMaxSize().graphicsLayer { translationX = .45f * w * (1f - t); alpha = t },
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                /* ----- what the shot measured ----- */
                Column(
                    Modifier.width(340.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Row(Modifier.rise(t, 0), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Txt(label, Modifier.weight(1f), size = 14.sp, weight = FontWeight.SemiBold, color = c.soft, lineHeight = 18.sp, maxLines = 2)
                        taste?.let { ShotTaste(it) }
                        LinkAction(stringResource(R.string.coach_change), arrow = false) { evaluated = false }
                    }
                    H(stringResource(R.string.coach_summary), 20.sp, Modifier.rise(t, 1))
                    Summary(shot, reading, t, calm = taste == Taste.BALANCED) { dots -> vm.setShotStrength(shot.id, dots) }
                    PuckTile(after, after != null && after.id in vm.analysing, Modifier.rise(t, 4)) { vm.reanalyse(it) }
                    Box(Modifier.rise(t, 5)) { DeleteLink(onDelete = { vm.deleteShot(shot); onGone() }) }
                }

                /* ----- one next step ----- */
                Column(
                    Modifier.weight(1f).fillMaxHeight().rise(t, 2).glass(24.dp).padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Lab(
                            stringResource(if (advice?.source == Source.COMMUNITY) R.string.coach_src_community else R.string.coach_src_manual),
                            Modifier.weight(1f),
                            color = if (advice?.source == Source.COMMUNITY) c.acc else c.mute,
                            maxLines = 2,
                        )
                        GemBadge(gem)
                    }
                    AnimatedContent(
                        advice?.step to pick,
                        Modifier.weight(1f).fillMaxWidth(),
                        transitionSpec = { (fadeIn(tween(400)) + slideInVertically(tween(500)) { it / 24 }) togetherWith fadeOut(tween(120)) },
                        label = "coachSwap",
                    ) { _ ->
                        if (advice == null || taste == null) {
                            Txt(stringResource(R.string.coach_pick), size = 16.sp, color = c.soft, lineHeight = 22.sp)
                        } else {
                            // Scrolls when the notes run long, so nothing is ever cut off.
                            val scroll = rememberScrollState()
                            Column(
                                Modifier.fillMaxSize()
                                    .then(if (scroll.canScrollForward) Modifier.fadeBottom(.8f) else Modifier)
                                    .verticalScroll(scroll),
                            ) {
                                Advice(
                                    shot, taste, advice, bean, gem, useGemini, { useGemini = it }, beanInfo,
                                    onRetry = { vm.readShot(shot, taste, advice, force = true) },
                                )
                                Gap(h = 16.dp)
                            }
                        }
                    }
                    // Only the newest shot of this coffee and drink sets the next guide: an old row reopened from the
                    // log must not overwrite what was set since.
                    val next = if (newest && advice != null) chosen?.let { changeSettings(it, shot) } ?: nextSettings(advice, shot) else emptyList()
                    if (next.isNotEmpty()) {
                        val locale = LocalAppLocale.current
                        Txt(
                            stringResource(R.string.coach_applies, shotDrinkName(shot).lowercase(locale), chosen?.let { changeLabel(it) } ?: nextLabel(advice!!)),
                            Modifier.fillMaxWidth().padding(bottom = 8.dp), size = 14.sp, color = c.soft, maxLines = 2,
                        )
                    }
                    Cta(stringResource(if (next.isNotEmpty()) R.string.coach_save_apply else R.string.coach_save), Modifier.fillMaxWidth()) {
                        pick?.let { vm.rate(shot, it, next) }
                        if (differs) vm.put("gem.${shot.id}.pick", if (useGemini) "gemini" else "manual")
                        onSaved()
                    }
                }
            }
        }
    }
}

/** The settings the advice changes for the next shot of this drink (and coffee): grind, intensity or temperature. */
private fun nextSettings(a: CoachAdvice, shot: ShotEntity): List<Pair<String, String>> {
    val scope = shot.beanId?.toString() ?: "none"
    return when (a.step) {
        CoachStep.MATCH_GRIND, CoachStep.GRIND_NUDGE, CoachStep.CONFLICT ->
            listOfNotNull(a.grindTo?.let { BrewPrefs.mineKey(scope, shot.drinkId) to it.toString() })
        CoachStep.STRENGTH -> listOfNotNull(a.strengthTo?.let { "strength.${shot.drinkId}" to it.dots.toString() })
        CoachStep.TEMP -> listOfNotNull(a.tempTo?.let { BrewPrefs.tempKey(scope) to it.name })
        else -> emptyList()
    }
}

@Composable
private fun nextLabel(a: CoachAdvice): String = when (a.step) {
    CoachStep.STRENGTH -> stringResource(R.string.coach_applies_strength, a.strengthTo?.glyph ?: "")
    CoachStep.TEMP -> stringResource(R.string.coach_applies_temp, a.tempTo?.label ?: "")
    else -> stringResource(R.string.coach_applies_grind, a.grindTo ?: 0)
}

@Composable
private fun s1(v: Double) = String.format(LocalAppLocale.current, "%.1f", v)

/** Step 2's pieces rise in one after the other as the evaluation slides in. */
private fun Modifier.rise(t: Float, i: Int): Modifier = graphicsLayer {
    val p = ((t - i * .06f) / .6f).coerceIn(0f, 1f)
    alpha = p
    translationY = (1f - p) * 16.dp.toPx()
}

/* ----- step 1: the question ----- */

@Composable
private fun Ask(label: String, r: Reading, pick: String?, armed: String?, onPick: (String) -> Unit) {
    val c = LocalLuxe.current
    // One slow breath drives the glow and the cards; read only while drawing, so it never recomposes.
    val phase = rememberInfiniteTransition(label = "breath").animateFloat(0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing)), label = "phase")
    val stats = listOfNotNull(
        label,
        r.mainS?.let { (if (r.timeEstimated) "~" else "") + s1(it) + " s" },
        r.yieldG?.let { num(it) + " g" },
    ).joinToString(" · ")
    val chosen = armed ?: pick
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
    ) {
        Box(contentAlignment = Alignment.Center) {
            // The amber glow behind the question.
            Box(
                // Sized to the question; the glow spills past it.
                Modifier.matchParentSize().drawBehind {
                    val b = .5f + .5f * sin(2f * PI.toFloat() * phase.value)
                    val rad = size.height * (1.5f + .7f * b)
                    drawCircle(
                        Brush.radialGradient(listOf(c.fillSh.copy(alpha = c.fillSh.alpha * (.5f + .5f * b)), Color.Transparent), center, rad),
                        rad, center,
                    )
                },
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Txt(stats, size = 15.sp, weight = FontWeight.SemiBold, color = c.soft, maxLines = 1)
                H(stringResource(R.string.coach_ask_short), 46.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(CARD_GAP)) {
            Taste.entries.forEachIndexed { i, tt ->
                TasteCard(tt, phase, i, on = chosen == tt.key, dim = armed != null && armed != tt.key) { onPick(tt.key) }
            }
        }
    }
}

private val CARD_W = 200.dp
private val CARD_GAP = 14.dp

/** One taste: its own wave in a steel knob, the word, what it feels like. Breathes until one is chosen. */
@Composable
private fun TasteCard(t: Taste, phase: State<Float>, i: Int, on: Boolean, dim: Boolean, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val lift by animateDpAsState(if (on) (-8).dp else 0.dp, spring(dampingRatio = .55f, stiffness = Spring.StiffnessMediumLow), label = "lift")
    val fade by animateFloatAsState(if (dim) .28f else 1f, tween(450), label = "fade")
    val shrink by animateFloatAsState(if (dim) .95f else 1f, spring(dampingRatio = .7f, stiffness = Spring.StiffnessMediumLow), label = "shrink")
    val turn by animateFloatAsState(if (on) -20f else 0f, spring(dampingRatio = .5f, stiffness = Spring.StiffnessMediumLow), label = "turn")
    val shape = RoundedCornerShape(26.dp)
    Column(
        Modifier
            .size(CARD_W, 190.dp)
            .offset(y = lift)
            .graphicsLayer { alpha = fade; scaleX = shrink; scaleY = shrink }
            .drawBehind {
                // A soft amber ring that swells and fades, each card a little after the one before.
                if (!on && !dim) {
                    val b = .5f + .5f * sin(2f * PI.toFloat() * (phase.value - i * .14f))
                    val sw = 6.dp.toPx() * b
                    drawRoundRect(
                        c.fillSh.copy(alpha = c.fillSh.alpha * b),
                        topLeft = Offset(-sw / 2, -sw / 2), size = Size(size.width + sw, size.height + sw),
                        cornerRadius = CornerRadius(26.dp.toPx() + sw / 2), style = Stroke(sw),
                    )
                }
            }
            .press(onClick = onClick)
            .glass(shape)
            .then(if (on) Modifier.border(2.dp, c.fill, shape) else Modifier)
            .padding(horizontal = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        // The primary action's metal (owner, 2026-12-12); the picked one turns, the wave lights up.
        Box(Modifier.padding(bottom = 6.dp).size(72.dp), contentAlignment = Alignment.Center) {
            MetalRing(72.dp, Modifier.graphicsLayer { rotationZ = turn }) {}
            TasteWave(t, if (on) c.acc else c.soft)
        }
        H(tasteLabel(t), 21.sp, maxLines = 1)
        Txt(stringResource(tasteFeel(t)), size = 14.sp, color = c.soft, maxLines = 1)
    }
}

/** Sour is jagged, balanced a round wave, bitter a heavy dip that lingers. */
@Composable
private fun TasteWave(t: Taste, color: Color) {
    Canvas(Modifier.size(34.dp, 21.dp)) {
        val k = size.width / 40f
        fun x(v: Float) = v * k
        val path = Path().apply {
            when (t) {
                Taste.SOUR -> {
                    moveTo(x(2f), x(17f))
                    listOf(8f to 6f, 14f to 17f, 20f to 6f, 26f to 17f, 32f to 6f, 38f to 17f).forEach { (a, b) -> lineTo(x(a), x(b)) }
                }
                Taste.BALANCED -> {
                    moveTo(x(2f), x(12f)); cubicTo(x(8f), x(2f), x(14f), x(2f), x(20f), x(12f)); cubicTo(x(26f), x(22f), x(32f), x(22f), x(38f), x(12f))
                }
                Taste.BITTER -> {
                    moveTo(x(3f), x(6f)); cubicTo(x(13f), x(6f), x(14f), x(19f), x(20f), x(19f)); cubicTo(x(26f), x(19f), x(28f), x(14f), x(37f), x(14f))
                }
            }
        }
        val width = when (t) { Taste.SOUR -> 2.6f; Taste.BALANCED -> 2.8f; Taste.BITTER -> 4.2f }
        drawPath(path, color, style = Stroke(x(width), cap = StrokeCap.Round, join = if (t == Taste.SOUR) StrokeJoin.Miter else StrokeJoin.Round))
    }
}

private fun tasteFeel(t: Taste) = when (t) {
    Taste.SOUR -> R.string.coach_feel_sour
    Taste.BALANCED -> R.string.coach_feel_balanced
    Taste.BITTER -> R.string.coach_feel_bitter
}


/* ----- step 2: the shot in brief ----- */

/** Time on the 25–30 s window, yield, grind, intensity and temperature: four tiles. */
@Composable
private fun Summary(shot: ShotEntity, r: Reading, t: Float, calm: Boolean, setStrength: (Int) -> Unit) {
    val strength = Strength.ofDots(shot.strengthDots)
    val temp = shot.brewTemp?.let { BrewTemp.of(it) }
    // The taste is the verdict: on a balanced shot nothing is drawn as "off", whatever time and yield say.
    Row(Modifier.rise(t, 2), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        val m = r.mainS
        val timeOff = !calm && r.time != null && r.time != Level.OK
        Tile(
            stringResource(if (m != null) R.string.coach_tile_time else R.string.coach_tile_total),
            (if (m != null && r.timeEstimated) "~" else "") + s1(m ?: shot.seconds) + " s",
            Modifier.weight(1f), off = timeOff,
        ) { if (m != null) WindowBar(m, timeOff, r.timeLow, r.timeHigh) }
        val yOff = !calm && r.yield != null && r.yield != Level.OK
        val pct = r.yieldPct?.takeIf { yOff }?.let { p -> " · " + (if (p > 0) "+" else "−") + kotlin.math.abs(p * 100).roundToInt() + " %" } ?: ""
        val ratio = r.ratio
        Tile(
            stringResource(R.string.coach_tile_yield), r.yieldG?.let { stringResource(R.string.value_g, num(it)) } ?: "—",
            Modifier.weight(1f), off = yOff,
        ) {
            Sub(
                when {
                    r.yieldG == null -> stringResource(R.string.coach_tile_not_weighed)
                    // With a weighed dose the ratio says more than any preset.
                    r.doseG != null && ratio != null -> stringResource(R.string.coach_tile_ratio_dose, num(r.doseG), s1(ratio))
                    r.usualG != null -> stringResource(R.string.coach_tile_usual, num(r.usualG)) + pct
                    ratio != null -> stringResource(R.string.coach_tile_ratio, s1(ratio))
                    else -> ""
                },
            )
        }
    }
    Row(Modifier.rise(t, 3), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Tile(stringResource(R.string.coach_tile_grind), shot.grindUsed.toString(), Modifier.weight(1f)) {
            Sub(shot.grindRec?.let { stringResource(R.string.coach_tile_rec, it) } ?: "")
        }
        // The app logs its own intensity, not the machine's: a tap corrects it (cycles • → •• → •••).
        val fix = stringResource(R.string.coach_strength_fix)
        Tile(
            stringResource(R.string.coach_tile_strength),
            listOfNotNull(strength?.glyph, temp?.label).joinToString(" · ").ifEmpty { "—" },
            Modifier.weight(1f).semantics { contentDescription = fix }.press { setStrength(shot.strengthDots % 3 + 1) },
        ) { Sub(strength?.let { stringResource(strengthRatio(it)) } ?: "") }
    }
}

@Composable
private fun Tile(label: String, value: String, modifier: Modifier, off: Boolean = false, below: @Composable () -> Unit) {
    val c = LocalLuxe.current
    Column(modifier.glass(18.dp).padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Lab(label)
        H(value, 22.sp, color = if (off) c.acc else c.ink, tabular = true, maxLines = 1)
        Box(Modifier.height(16.dp), contentAlignment = Alignment.CenterStart) { below() }
    }
}

@Composable
private fun Sub(text: String) = Txt(text, size = 14.sp, color = LocalLuxe.current.mute, maxLines = 1)

/** 10–40 s, the band the time is judged against (the owner's balanced shots, else 25–30 s), this shot's main run as a mark. */
@Composable
private fun WindowBar(s: Double, off: Boolean, low: Double, high: Double) {
    val c = LocalLuxe.current
    Canvas(Modifier.fillMaxWidth().height(14.dp)) {
        val lo = 10f
        val span = 30f
        fun x(v: Float) = ((v - lo) / span).coerceIn(0f, 1f) * size.width
        val y = size.height / 2
        val h = 4.dp.toPx()
        drawRoundRect(c.track, Offset(0f, y - h / 2), Size(size.width, h), CornerRadius(h / 2))
        val a = x(low.toFloat())
        drawRoundRect(c.band, Offset(a, y - h / 2), Size(x(high.toFloat()) - a, h), CornerRadius(h / 2))
        val mw = 3.dp.toPx()
        drawRoundRect(if (off) c.acc else c.ink, Offset(x(s.toFloat()) - mw / 2, 0f), Size(mw, size.height), CornerRadius(mw / 2))
    }
}

/**
 * The after-brew puck: photo, Gemini's class, its first warning (e.g. "troppo fine"), and "Rianalizza"
 * when the photo has no class yet (an older photo, or a Gemini call that failed).
 */
@Composable
private fun PuckTile(p: PuckEntity?, analysing: Boolean, modifier: Modifier, reanalyse: (PuckEntity) -> Unit) {
    val c = LocalLuxe.current
    val issue = PuckIssue.of(p?.issue)
    val off = issue?.badPrep == true || issue == PuckIssue.WET
    val filesDir = androidx.compose.ui.platform.LocalContext.current.filesDir
    val bmp by produceState<ImageBitmap?>(null, p?.path) {
        value = p?.let {
            withContext(Dispatchers.IO) {
                BitmapFactory.decodeFile(it.file(filesDir).path, BitmapFactory.Options().apply { inSampleSize = 8 })?.asImageBitmap()
            }
        }
    }
    val title = when {
        p == null -> stringResource(R.string.coach_chip_no_puck)
        analysing || p.verdict == null -> stringResource(R.string.coach_chip_puck_busy)
        issue != null -> stringResource(R.string.coach_chip_puck, stringResource(puckWord(issue)))
        // Gemini's own title often starts with "Puck" already ("Puck troppo umido"): don't say it twice.
        p.verdict.trim().startsWith("puck", ignoreCase = true) -> p.verdict.trim()
        else -> stringResource(R.string.coach_chip_puck, p.verdict)
    }
    val warning = if (analysing) null else p?.checks?.lineSequence()?.firstOrNull { it.startsWith("!") }?.removePrefix("!")?.trim()
    val canRetry = !analysing && p != null && p.issue == null && p.verdict != null && remember(p.path) { p.file(filesDir).exists() }
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier.fillMaxWidth().glass(shape).then(if (off) Modifier.border(1.dp, c.fill, shape) else Modifier).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(46.dp).steel(), contentAlignment = Alignment.Center) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(c.track)) {
                bmp?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            // Never cut: a long verdict takes a second line, then shrinks (owner, 2026-12-10: "Puck troppo umi…").
            H(title, 16.sp, color = if (off) c.acc else if (p == null) c.mute else c.ink, maxLines = 2, minSize = 13.sp)
            warning?.let { Txt(it, size = 14.sp, color = c.soft, lineHeight = 1.2.em, maxLines = 2, minSize = 11.sp) }
        }
        if (canRetry) {
            Txt(
                stringResource(R.string.coach_puck_retry), Modifier.press { reanalyse(p!!) }.padding(vertical = 6.dp),
                size = 14.sp, weight = FontWeight.Bold, color = c.acc, maxLines = 1,
            )
        }
    }
}

fun puckWord(p: PuckIssue) = when (p) {
    PuckIssue.OK -> R.string.coach_puck_ok
    PuckIssue.CHANNELING -> R.string.coach_puck_channeling
    PuckIssue.UNEVEN -> R.string.coach_puck_uneven
    PuckIssue.WET -> R.string.coach_puck_wet
    PuckIssue.UNCLEAR -> R.string.coach_puck_unclear
}

@Composable
private fun DeleteLink(onDelete: () -> Unit) {
    val c = LocalLuxe.current
    var armed by rememberSaveable { mutableStateOf(false) }
    // Two taps: the first arms it (amber), the second deletes.
    Row(
        Modifier.press { if (armed) onDelete() else armed = true }.height(40.dp).padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LuxeIcon(Icons.Trash, 18.dp, if (armed) c.acc else c.mute)
        Txt(
            stringResource(if (armed) R.string.coach_delete_confirm else R.string.coach_delete),
            size = 14.sp, color = if (armed) c.acc else c.mute, weight = FontWeight.SemiBold, maxLines = 1,
        )
    }
}

/** "Acido: 23,5 s di estrazione, sotto i 25–30 s, 31 g invece dei soliti 27." */
@Composable
private fun readingSentence(taste: Taste, r: Reading, puck: PuckIssue?): String {
    val parts = mutableListOf<String>()
    r.mainS?.let { m ->
        val band = r.timeBand
        val ref = r.bandKind == BandKind.REFERENCE_FLOW
        val where = if (band != null) {
            stringResource(
                when (r.time) {
                    Level.LOW -> if (ref) R.string.coach_time_low_ref else R.string.coach_time_low_mine
                    Level.HIGH -> if (ref) R.string.coach_time_high_ref else R.string.coach_time_high_mine
                    else -> if (ref) R.string.coach_time_ok_ref else R.string.coach_time_ok_mine
                },
                s1(band.start), s1(band.endInclusive),
            ) + (r.flowGs?.let { " · " + stringResource(R.string.coach_flow, s1(it)) } ?: "")
        } else {
            stringResource(
                when (r.time) {
                    Level.LOW -> R.string.coach_time_low
                    Level.HIGH -> R.string.coach_time_high
                    else -> R.string.coach_time_ok
                },
            )
        }
        parts += stringResource(if (r.timeEstimated) R.string.coach_time_est else R.string.coach_time, s1(m), where)
    }
    r.yieldG?.let { y ->
        parts += when {
            r.usualG != null && r.yield == Level.OK -> stringResource(R.string.coach_yield_usual_ok, num(y))
            r.usualG != null -> stringResource(R.string.coach_yield_vs_usual, num(y), num(r.usualG))
            r.targetMl != null && r.yield == Level.LOW -> stringResource(R.string.coach_yield_vs, num(y), num(r.targetMl))
            else -> stringResource(R.string.coach_yield_plain, num(y))
        }
    }
    when (puck) {
        PuckIssue.OK -> R.string.coach_sentence_puck_ok
        PuckIssue.CHANNELING -> R.string.coach_sentence_puck_channeling
        PuckIssue.UNEVEN -> R.string.coach_sentence_puck_uneven
        PuckIssue.WET -> R.string.coach_sentence_puck_wet
        PuckIssue.UNCLEAR, null -> null
    }?.let { parts += stringResource(it) }
    val head = tasteLabel(taste)
    return if (parts.isEmpty()) "$head." else head + ": " + parts.joinToString(", ") + "."
}

@Composable
private fun Advice(
    shot: ShotEntity, taste: Taste, a: CoachAdvice, bean: BeanEntity?,
    gem: GemState?, useGemini: Boolean, onUse: (Boolean) -> Unit, beanInfo: BeanInfo?, onRetry: () -> Unit,
) {
    val c = LocalLuxe.current
    val locale = LocalAppLocale.current
    val tasteWord = tasteLabel(taste).lowercase(locale)
    val strength = Strength.ofDots(shot.strengthDots)
    val temp = shot.brewTemp?.let { BrewTemp.of(it) }
    val coarser = stringResource(R.string.coach_way_coarser)
    val finer = stringResource(R.string.coach_way_finer)
    val way = { to: Int -> if (to > shot.grindUsed) coarser else finer }

    val head = when (a.step) {
        CoachStep.PUCK_PREP -> stringResource(R.string.coach_prep_head)
        CoachStep.REPEAT -> stringResource(R.string.coach_repeat_head)
        CoachStep.MATCH_GRIND, CoachStep.GRIND_NUDGE -> stringResource(R.string.coach_head_grind, a.grindTo ?: 0, way(a.grindTo ?: 0))
        CoachStep.CONFLICT -> stringResource(R.string.coach_conflict_head)
        CoachStep.STRENGTH -> stringResource(R.string.coach_head_strength, a.strengthTo?.glyph ?: "")
        CoachStep.TEMP -> stringResource(R.string.coach_head_temp, a.tempTo?.label ?: "")
        CoachStep.DONE_ALL -> stringResource(R.string.coach_done_head)
        CoachStep.KEEP -> stringResource(R.string.coach_keep_head)
    }
    val why = when (a.step) {
        CoachStep.KEEP -> if (bean != null) stringResource(R.string.coach_keep_body, shotDrinkName(shot), bean.name, shot.grindUsed, strength?.glyph ?: "—", temp?.label ?: "—")
            else stringResource(R.string.coach_keep_body_nobean, shotDrinkName(shot), shot.grindUsed, strength?.glyph ?: "—", temp?.label ?: "—")
        CoachStep.CONFLICT -> stringResource(R.string.coach_conflict_body, a.grindTo ?: 0, way(a.grindTo ?: 0), tasteWord)
        CoachStep.DONE_ALL -> stringResource(R.string.coach_done_body)
        CoachStep.REPEAT -> readingSentence(taste, a.reading, a.puck) + " " + stringResource(R.string.coach_repeat_body)
        CoachStep.PUCK_PREP -> readingSentence(taste, a.reading, a.puck) + " " +
            stringResource(if (a.puck == PuckIssue.UNEVEN) R.string.coach_prep_why_uneven else R.string.coach_prep_why_channeling)
        else -> readingSentence(taste, a.reading, a.puck) + " " + when (a.reason) {
            Reason.MACHINE_AGREES -> stringResource(R.string.coach_why_machine, a.grindTo ?: 0)
            Reason.TIME_AND_TASTE -> stringResource(R.string.coach_why_time_taste)
            Reason.PUCK_AND_TASTE -> stringResource(R.string.coach_why_puck_taste)
            Reason.BITTER_SHORTER -> stringResource(R.string.coach_why_bitter_shorter)
            Reason.SOUR_LONGER -> stringResource(R.string.coach_why_sour_longer)
            Reason.SOUR_TOO_MUCH -> stringResource(R.string.coach_why_sour_too_much)
            Reason.OTHER_SIDE_TRIED -> stringResource(
                R.string.coach_why_tried, a.triedGrind ?: 0,
                tasteLabel(if (taste == Taste.SOUR) Taste.BITTER else Taste.SOUR).lowercase(locale), shot.grindUsed,
            )
            Reason.TEMP_FOR_TASTE -> stringResource(if (taste == Taste.SOUR) R.string.coach_why_temp_up else R.string.coach_why_temp_down)
            Reason.NONE -> stringResource(R.string.coach_why_levers_done)
        }
    }
    val next = when (a.step) {
        CoachStep.PUCK_PREP -> stringResource(R.string.coach_prep_next, tasteWord)
        CoachStep.REPEAT -> stringResource(R.string.coach_repeat_next, tasteWord)
        CoachStep.MATCH_GRIND, CoachStep.GRIND_NUDGE -> stringResource(R.string.coach_next_strength, tasteWord)
        CoachStep.CONFLICT -> stringResource(R.string.coach_conflict_next, tasteWord)
        CoachStep.STRENGTH -> stringResource(R.string.coach_next_temp, tasteWord)
        CoachStep.TEMP -> stringResource(R.string.coach_next_grind, tasteWord)
        CoachStep.DONE_ALL -> stringResource(R.string.coach_done_next)
        CoachStep.KEEP -> stringResource(R.string.coach_keep_next)
    }
    val notes = a.notes.take(2).map { n ->
        when (n) {
            CoachNote.DOSE_OFF -> stringResource(R.string.coach_note_dose, num(shot.doseG ?: 0.0), num(MachineFacts.drink(shot.drinkId)?.doseG ?: 0.0))
            CoachNote.PUCK_CHANNELING -> stringResource(R.string.coach_note_puck_channeling)
            CoachNote.PUCK_UNEVEN -> stringResource(R.string.coach_note_puck_uneven)
            CoachNote.PUCK_WET -> stringResource(R.string.coach_note_puck_wet)
            CoachNote.PUCK_WET_SOUR -> stringResource(R.string.coach_note_puck_wet_sour)
            CoachNote.MIXED -> stringResource(if (taste == Taste.SOUR) R.string.coach_note_mixed_sour else R.string.coach_note_mixed_bitter)
            CoachNote.OVER_YIELD -> stringResource(R.string.coach_note_over, num(a.reading.usualG ?: 0.0))
            CoachNote.UNDER_YIELD -> a.reading.usualG?.let { stringResource(R.string.coach_note_under_usual, num(it)) }
                ?: stringResource(R.string.coach_note_under)
            CoachNote.STALE -> stringResource(R.string.coach_note_stale, bean?.let { beanDay(it) } ?: 0, BrewPrefs.BEAN_OK_DAYS, MachineFacts.BEAN_FRESH_DAYS)
            CoachNote.SETTLING -> stringResource(R.string.coach_settling, (a.settlingDone ?: 0), BrewPrefs.SETTLING_SHOTS)
            CoachNote.TIME_ESTIMATED -> stringResource(R.string.coach_note_estimated)
        }
    }

    val done = (gem as? GemState.Done)?.reading
    val differs = done?.agrees == false && done.change != null
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        H(if (differs && useGemini) changeHead(done!!.change!!, shot) else head, 28.sp)
        // The lever, drawn: what to set on the machine. When Gemini proposes another, both, to choose from.
        Box(Modifier.fillMaxWidth().height(96.dp), contentAlignment = Alignment.Center) {
            if (differs) TwoWays(shot, ruleChange(a), head, done!!.change!!, useGemini, onUse)
            else when (a.step) {
                // Leave the settings as they are: three things to do with the puck, in order.
                CoachStep.PUCK_PREP -> Options(
                    listOf(
                        "1" to stringResource(R.string.coach_prep_1),
                        "2" to stringResource(R.string.coach_prep_2),
                        "3" to stringResource(R.string.coach_prep_3),
                    ),
                    current = -1, target = -1, all = true,
                )
                CoachStep.REPEAT -> Options(
                    listOf(
                        "1" to stringResource(R.string.coach_repeat_1),
                        "2" to stringResource(R.string.coach_repeat_2),
                        "3" to stringResource(R.string.coach_repeat_3),
                    ),
                    current = -1, target = -1, all = true,
                )
                CoachStep.MATCH_GRIND, CoachStep.GRIND_NUDGE, CoachStep.CONFLICT -> a.grindTo?.let { GrindMove(shot.grindUsed, it, compact = true) }
                CoachStep.STRENGTH -> Options(
                    Strength.entries.map { it.glyph to stringResource(strengthRatio(it)) },
                    current = Strength.entries.indexOf(strength), target = Strength.entries.indexOf(a.strengthTo),
                )
                CoachStep.TEMP -> Options(
                    BrewTemp.entries.map { it.label to stringResource(tempWord(it)) },
                    current = BrewTemp.entries.indexOf(temp), target = BrewTemp.entries.indexOf(a.tempTo),
                )
                CoachStep.KEEP -> Options(
                    listOf(
                        shot.grindUsed.toString() to stringResource(R.string.coach_opt_grind),
                        (strength?.glyph ?: "—") to stringResource(R.string.coach_opt_strength),
                        (temp?.label ?: "—") to stringResource(R.string.coach_opt_temp),
                    ),
                    current = -1, target = -1, all = true,
                )
                CoachStep.DONE_ALL -> {}
            }
        }
        // Gemini right under the lever, so it shows without scrolling; its sentence stands in for the coach's when it
        // agrees, or when its own step is the one chosen.
        GeminiPart(gem, beanInfo, bean?.name, onRetry = onRetry)
        if (done == null || (done.agrees == false && !useGemini)) Txt(why, size = 16.sp, lineHeight = 22.sp, color = c.soft)
        notes.forEach { NoteCard(it, inline = true) }
        Txt(next, size = 14.sp, lineHeight = 19.sp, color = c.mute)
    }
}

private fun strengthRatio(s: Strength) = when (s) {
    Strength.ONE -> R.string.coach_ratio_1
    Strength.TWO -> R.string.coach_ratio_2
    Strength.THREE -> R.string.coach_ratio_3
}

private fun tempWord(t: BrewTemp) = when (t) {
    BrewTemp.LO -> R.string.coach_temp_lo
    BrewTemp.M -> R.string.coach_temp_m
    BrewTemp.HI -> R.string.coach_temp_hi
}

/** Grind used → grind recommended, large. */
@Composable
private fun GrindMove(from: Int, to: Int, compact: Boolean = false) {
    val c = LocalLuxe.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 22.dp)) {
        H(from.toString(), if (compact) 30.sp else 48.sp, color = c.mute, tabular = true)
        LuxeIcon(Icons.Arrow, if (compact) 24.dp else 30.dp, c.acc)
        MetalRing(if (compact) 60.dp else 104.dp) {
            H(to.toString(), if (compact) 22.sp else 34.sp, color = c.ink, tabular = true)
        }
    }
}

/** The machine's options for one lever: the current one ringed ("adesso"), the one to set filled. [all] shows every tile as set. */
@Composable
private fun Options(items: List<Pair<String, String>>, current: Int, target: Int, all: Boolean = false) {
    val c = LocalLuxe.current
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEachIndexed { i, (big, small) ->
            val isTarget = i == target
            val shape = RoundedCornerShape(20.dp)
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(shape)
                    .then(if (isTarget) Modifier.background(c.fill, shape) else Modifier)
                    .border(if (i == current) 2.dp else 1.dp, if (i == current) c.fill else c.edge, shape)
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            ) {
                val ink = if (isTarget) c.onFill else if (all || i == current) c.ink else c.mute
                H(big, 28.sp, color = ink, tabular = true, maxLines = 1)
                Txt(
                    when {
                        isTarget -> stringResource(R.string.coach_set_this)
                        i == current -> stringResource(R.string.coach_now)
                        else -> small
                    },
                    size = 14.sp, color = if (isTarget) c.onFill else if (i == current) c.acc else c.mute,
                    weight = if (isTarget || i == current) FontWeight.Bold else FontWeight.Normal, maxLines = 1, minSize = 12.sp,
                )
            }
        }
    }
}
