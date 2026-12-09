package com.luxe.companion.ui.screens

import android.graphics.BitmapFactory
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
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.BrewPrefs
import com.luxe.companion.data.Coach
import com.luxe.companion.data.CoachAdvice
import com.luxe.companion.data.CoachNote
import com.luxe.companion.data.CoachStep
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
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.core
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.components.steel
import com.luxe.companion.ui.theme.LocalLuxe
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

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        /* ----- the question, and what the shot measured ----- */
        Column(Modifier.width(316.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Lab(stringResource(R.string.coach_when, shotDrinkName(shot), if (just) stringResource(R.string.coach_just_now) else whenLabel(shot.atMillis)))
                H(stringResource(R.string.coach_ask), 28.sp)
            }
            Row(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Taste.entries.forEach { t -> TasteButton(t, pick == t.key, Modifier.weight(1f).fillMaxHeight()) { pick = t.key } }
            }
            Readings(shot, Coach.read(shot, shots), after, after != null && after.id in vm.analysing) { vm.reanalyse(it) }
            DeleteLink(onDelete = { vm.deleteShot(shot); onGone() })
        }

        /* ----- one next step ----- */
        Column(
            Modifier.weight(1f).fillMaxHeight().glass(24.dp).padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Lab(
                stringResource(if (advice?.source == Source.COMMUNITY) R.string.coach_src_community else R.string.coach_src_manual),
                color = if (advice?.source == Source.COMMUNITY) c.acc else c.mute,
            )
            AnimatedContent(
                advice?.step to pick,
                Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = { (fadeIn(tween(400)) + slideInVertically(tween(500)) { it / 24 }) togetherWith fadeOut(tween(120)) },
                label = "coachSwap",
            ) { _ ->
                if (advice == null || taste == null) {
                    Txt(stringResource(R.string.coach_pick), size = 15.sp, color = c.soft, lineHeight = 22.sp)
                } else {
                    // Scrolls when the notes run long, so nothing is ever cut off.
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        Advice(shot, taste, advice, bean)
                    }
                }
            }
            Cta(stringResource(R.string.coach_save), Modifier.fillMaxWidth(), height = 48.dp) {
                pick?.let { vm.rate(shot, it) }
                onSaved()
            }
        }
    }
}

@Composable
private fun TasteButton(t: Taste, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val lift by animateDpAsState(if (on) (-6).dp else 0.dp, spring(dampingRatio = .55f, stiffness = Spring.StiffnessMediumLow), label = "lift")
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .offset(y = lift)
            .press(onClick = onClick)
            .glass(shape)
            .then(if (on) Modifier.border(2.dp, c.fill, shape) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    ) {
        Box(Modifier.size(60.dp).steel(), contentAlignment = Alignment.Center) {
            if (on) {
                Box(
                    Modifier.size(42.dp).drawBehind {
                        drawCircle(
                            Brush.radialGradient(
                                listOf(Color(0xFFF3C88D), Color(0xFFC98F45)),
                                center = Offset(size.width * .35f, size.height * .3f),
                                radius = size.minDimension * .75f,
                            ),
                        )
                    },
                )
            } else {
                Box(Modifier.size(42.dp).core())
            }
        }
        Txt(tasteLabel(t), size = 15.sp, weight = FontWeight.SemiBold, color = if (on) c.ink else c.soft)
    }
}

private fun s1(v: Double) = String.format(Locale.ITALY, "%.1f", v)

/** What the shot measured, each with its verdict: amber when off target. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Readings(shot: ShotEntity, r: Reading, after: PuckEntity?, analysing: Boolean, reanalyse: (PuckEntity) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val arrow = { l: Level? -> when (l) { Level.LOW -> " ↓"; Level.HIGH -> " ↑"; else -> "" } }
        r.mainS?.let { m ->
            Chip(stringResource(if (r.timeEstimated) R.string.coach_chip_main_est else R.string.coach_chip_main, s1(m)) + arrow(r.time), off = r.time != Level.OK)
        } ?: Chip(s1(shot.seconds) + " s")
        r.yieldG?.let { y ->
            // The percentage only when the yield is judged off: over the preset with no usual yet says nothing.
            val off = r.yield != null && r.yield != Level.OK
            val pct = r.yieldPct?.takeIf { off }?.let { p -> " · " + (if (p > 0) "+" else "−") + kotlin.math.abs(p * 100).roundToInt() + "%" } ?: ""
            Chip(stringResource(R.string.value_g, num(y)) + pct, off = off)
        }
        Chip(stringResource(R.string.coach_chip_grind_only, shot.grindUsed))
        Chip(Strength.ofDots(shot.strengthDots)?.glyph ?: "")
        shot.brewTemp?.let { Chip(BrewTemp.of(it).label) }
        if (after != null) PuckChip(after, analysing)
        else Chip(stringResource(R.string.coach_chip_no_puck), muted = true)
    }
    if (after != null && !analysing) PuckDetail(after, reanalyse)
    }
}

/**
 * Under the chips: Gemini's first warning on the after photo (what it saw, e.g. "troppo fine"), and
 * "Rianalizza" when the photo has no class yet (an older photo, or a Gemini call that failed).
 */
@Composable
private fun PuckDetail(p: PuckEntity, reanalyse: (PuckEntity) -> Unit) {
    val c = LocalLuxe.current
    val warning = p.checks?.lineSequence()?.firstOrNull { it.startsWith("!") }?.removePrefix("!")?.trim()
    val filesDir = androidx.compose.ui.platform.LocalContext.current.filesDir
    val canRetry = p.issue == null && p.verdict != null && remember(p.path) { p.file(filesDir).exists() }
    if (warning == null && !canRetry) return
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (warning != null) {
            Txt(warning, Modifier.weight(1f, fill = false), size = 12.sp, color = c.soft, lineHeight = 16.sp, maxLines = 2)
        }
        if (canRetry) {
            Txt(
                stringResource(R.string.coach_puck_retry), Modifier.press { reanalyse(p) }.padding(vertical = 4.dp),
                size = 12.sp, weight = FontWeight.Bold, color = c.acc, maxLines = 1,
            )
        }
    }
}

/** The after-brew puck as part of the shot's summary: photo and verdict, amber when it shows a problem. */
@Composable
private fun PuckChip(p: PuckEntity, analysing: Boolean) {
    val c = LocalLuxe.current
    val issue = PuckIssue.of(p.issue)
    val off = issue?.badPrep == true || issue == PuckIssue.WET
    val filesDir = androidx.compose.ui.platform.LocalContext.current.filesDir
    val bmp by produceState<ImageBitmap?>(null, p.path) {
        value = withContext(Dispatchers.IO) {
            BitmapFactory.decodeFile(p.file(filesDir).path, BitmapFactory.Options().apply { inSampleSize = 8 })?.asImageBitmap()
        }
    }
    val label = when {
        analysing || p.verdict == null -> stringResource(R.string.coach_chip_puck_busy)
        issue != null -> stringResource(R.string.coach_chip_puck, stringResource(puckWord(issue)))
        else -> stringResource(R.string.coach_chip_puck, p.verdict)
    }
    Row(
        Modifier.height(30.dp).border(1.dp, if (off) c.acc else c.edge, RoundedCornerShape(15.dp)).padding(start = 4.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(Modifier.size(22.dp).clip(CircleShape).background(c.track)) {
            bmp?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
        Txt(label, size = 12.sp, weight = FontWeight.Bold, color = if (off) c.acc else c.ink, maxLines = 1)
    }
}

private fun puckWord(p: PuckIssue) = when (p) {
    PuckIssue.OK -> R.string.coach_puck_ok
    PuckIssue.CHANNELING -> R.string.coach_puck_channeling
    PuckIssue.UNEVEN -> R.string.coach_puck_uneven
    PuckIssue.WET -> R.string.coach_puck_wet
    PuckIssue.UNCLEAR -> R.string.coach_puck_unclear
}

@Composable
private fun Chip(text: String, off: Boolean = false, muted: Boolean = false) {
    val c = LocalLuxe.current
    Box(
        Modifier.height(30.dp).border(1.dp, if (off) c.acc else c.edge, RoundedCornerShape(15.dp)).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Txt(
            text, size = 12.sp, weight = if (muted) FontWeight.Normal else FontWeight.Bold,
            color = if (off) c.acc else if (muted) c.mute else c.ink, maxLines = 1,
        )
    }
}

@Composable
private fun DeleteLink(onDelete: () -> Unit) {
    val c = LocalLuxe.current
    var armed by rememberSaveable { mutableStateOf(false) }
    Txt(
        stringResource(if (armed) R.string.coach_delete_confirm else R.string.coach_delete),
        Modifier.press { if (armed) onDelete() else armed = true }.padding(vertical = 6.dp),
        size = 12.sp, color = if (armed) c.acc else c.mute, weight = FontWeight.SemiBold,
    )
}

/** "Acido: 23,5 s di estrazione, sotto i 25–30 s, 31 g invece dei soliti 27." */
@Composable
private fun readingSentence(taste: Taste, r: Reading, puck: PuckIssue?): String {
    val parts = mutableListOf<String>()
    r.mainS?.let { m ->
        val where = stringResource(
            when (r.time) {
                Level.LOW -> R.string.coach_time_low
                Level.HIGH -> R.string.coach_time_high
                else -> R.string.coach_time_ok
            },
        )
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
private fun Advice(shot: ShotEntity, taste: Taste, a: CoachAdvice, bean: BeanEntity?) {
    val c = LocalLuxe.current
    val tasteWord = tasteLabel(taste).lowercase(Locale.ITALY)
    val strength = Strength.ofDots(shot.strengthDots)
    val temp = shot.brewTemp?.let { BrewTemp.of(it) }
    val coarser = stringResource(R.string.coach_way_coarser)
    val finer = stringResource(R.string.coach_way_finer)
    val way = { to: Int -> if (to > shot.grindUsed) coarser else finer }

    val head = when (a.step) {
        CoachStep.PUCK_PREP -> stringResource(R.string.coach_prep_head)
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
                tasteLabel(if (taste == Taste.SOUR) Taste.BITTER else Taste.SOUR).lowercase(Locale.ITALY), shot.grindUsed,
            )
            Reason.TEMP_FOR_TASTE -> stringResource(if (taste == Taste.SOUR) R.string.coach_why_temp_up else R.string.coach_why_temp_down)
            Reason.NONE -> stringResource(R.string.coach_why_levers_done)
        }
    }
    val next = when (a.step) {
        CoachStep.PUCK_PREP -> stringResource(R.string.coach_prep_next, tasteWord)
        CoachStep.MATCH_GRIND, CoachStep.GRIND_NUDGE -> stringResource(R.string.coach_next_strength, tasteWord)
        CoachStep.CONFLICT -> stringResource(R.string.coach_conflict_next, tasteWord)
        CoachStep.STRENGTH -> stringResource(R.string.coach_next_temp, tasteWord)
        CoachStep.TEMP -> stringResource(R.string.coach_next_grind, tasteWord)
        CoachStep.DONE_ALL -> stringResource(R.string.coach_done_next)
        CoachStep.KEEP -> stringResource(R.string.coach_keep_next)
    }
    val notes = a.notes.take(2).map { n ->
        when (n) {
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

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        H(head, 28.sp)
        // The lever, drawn: what to set on the machine.
        Box(Modifier.fillMaxWidth().height(96.dp), contentAlignment = Alignment.Center) {
            when (a.step) {
                // Leave the settings as they are: three things to do with the puck, in order.
                CoachStep.PUCK_PREP -> Options(
                    listOf(
                        "1" to stringResource(R.string.coach_prep_1),
                        "2" to stringResource(R.string.coach_prep_2),
                        "3" to stringResource(R.string.coach_prep_3),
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
        Txt(why, size = 15.sp, lineHeight = 22.sp, color = c.soft)
        notes.forEach { Txt(it, size = 13.sp, lineHeight = 18.sp, color = c.acc, weight = FontWeight.SemiBold) }
        Txt(next, size = 13.sp, lineHeight = 18.sp, color = c.mute)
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
        Box(Modifier.size(if (compact) 60.dp else 104.dp).steel(), contentAlignment = Alignment.Center) {
            Box(Modifier.size(if (compact) 46.dp else 80.dp).core(), contentAlignment = Alignment.Center) {
                H(to.toString(), if (compact) 22.sp else 34.sp, color = Color(0xFFF1E9DE), tabular = true)
            }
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
                    size = 12.sp, color = if (isTarget) c.onFill else if (i == current) c.acc else c.mute,
                    weight = if (isTarget || i == current) FontWeight.Bold else FontWeight.Normal, maxLines = 1,
                )
            }
        }
    }
}
