package com.luxe.companion.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.luxe.companion.BrewSetup
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.TimerPhase
import com.luxe.companion.audio.Chime
import com.luxe.companion.data.BrewPrefs
import com.luxe.companion.data.Coach
import com.luxe.companion.data.Guest
import com.luxe.companion.data.Taste
import com.luxe.companion.data.machine.Basket
import com.luxe.companion.data.machine.CommunityAdvice
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.DrinkKind
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.MachineModel
import com.luxe.companion.data.machine.Strength
import com.luxe.companion.geminiKey
import com.luxe.companion.guide.GuidePhotos
import com.luxe.companion.scale.WeighTask
import com.luxe.companion.scale.Weigher
import com.luxe.companion.ui.components.Amber
import com.luxe.companion.ui.components.Clip
import com.luxe.companion.ui.components.ClipAssets
import com.luxe.companion.ui.components.CloseUp
import com.luxe.companion.ui.components.GlassPill
import com.luxe.companion.ui.components.Ground
import com.luxe.companion.ui.components.GuidePhotoView
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.IconSpec
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.LcdDigits
import com.luxe.companion.ui.components.LocalPortrait
import com.luxe.companion.ui.components.LocalTopPad
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.Out
import com.luxe.companion.ui.components.RoundButton
import com.luxe.companion.ui.components.SatinTile
import com.luxe.companion.ui.components.ScaleRow
import com.luxe.companion.ui.components.Stage
import com.luxe.companion.ui.components.SteelButton
import com.luxe.companion.ui.components.Touch
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.Weighing
import com.luxe.companion.ui.components.drinkName
import com.luxe.companion.ui.components.markBold
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.components.rememberCalm
import com.luxe.companion.ui.components.rememberPhoto
import com.luxe.companion.ui.theme.LocalMachineProfile
import com.luxe.companion.ui.theme.LocalMicGranted
import kotlin.math.floor

/** Ninja's own clips, when the owner put them on the phone: filed by the shot's six steps. */
private val STEP_CLIPS = listOf("brew_01", "brew_02", "brew_03", "brew_04", "brew_05", "brew_06")
private val SHADE = Shadow(Color.Black.copy(alpha = .6f), Offset(0f, 2f), 12f)
private val Quiet = Color(0xFFD5D8DA)

/**
 * The guide, "Up close" (owner, 2026-12-25): the picture goes to the thing to touch and the sentence that goes with it lights
 * up. The whole drink is one line of steps, always on screen; every step can be read in full or skipped. The grinder, the
 * frother, the pump and the scale move it on by themselves; the shot is timed on its own step, and tasted at the end.
 */
@Composable
fun GuideScreen(
    vm: LuxeViewModel, d: Drink, onLeave: () -> Unit, onPuck: (after: Boolean) -> Unit = {}, onCoach: (shot: Long, taste: Taste) -> Unit = { _, _ -> },
    onEdit: (Drink) -> Unit = {}, onSettings: () -> Unit = {}, startStep: Int = 0,
) {
    val portrait = LocalPortrait.current
    val profile = LocalMachineProfile.current
    val micGranted = LocalMicGranted.current
    val haptic = LocalHapticFeedback.current
    val calm = rememberCalm()
    val settings by vm.settings.collectAsState()
    val bean by vm.activeBean.collectAsState()
    val scope = BrewPrefs.scope(bean)
    val guest = Guest.isOn(settings)
    val gb = guideBase(d, profile, settings)
    val g = guideSteps(d, settings, scope)
    val steps = g.steps
    val base = g.base
    val brewAt = steps.indexOfFirst { it.key == StepKey.BREW }
    val tasteAt = if (base != null && !guest) steps.size else -1
    // Came from another phone: opened now, its dot goes.
    LaunchedEffect(d.id) { if (d.mine != null) vm.link.seen(d.id) }

    var i by rememberSaveable(d.id) { mutableIntStateOf(startStep.coerceIn(0, steps.size)) }
    /** The timer's shot was made in this guide (else it is the last one, from before). */
    var ours by rememberSaveable(d.id) { mutableStateOf(false) }
    var beat by remember(i) { mutableIntStateOf(0) }
    var held by remember(i) { mutableStateOf(false) } // a sentence tapped by hand stays
    var why by remember(i) { mutableStateOf(false) }
    var clipOpen by remember(i) { mutableStateOf(false) }
    if (i > steps.size || (i == steps.size && tasteAt < 0)) i = steps.lastIndex
    val s = steps.getOrNull(i)
    val running = vm.phase == TimerPhase.RUNNING && ours
    val shot = vm.phase == TimerPhase.DONE && ours
    val shotOpen = s?.key == StepKey.BREW && (running || shot)
    fun jump(n: Int) { i = n }
    val last = i == steps.lastIndex
    fun next() {
        if (!last) { jump(i + 1); return }
        vm.chime(Chime.READY)
        if (shot && tasteAt > 0) { jump(tasteAt); return }
        if (base !== d && !shot) vm.markMade(d.id) // with a shot it was counted when the shot was saved
        onLeave()
    }
    /** Something heard or weighed: a nudge in the hand, a sound, and on. */
    fun heard() {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (last) return
        vm.chime(Chime.STEP)
        jump(i + 1)
    }
    BackHandler(enabled = i > 0 && !running) { jump(i - 1) }

    /* ----- the shot: its settings, and the pump that starts and ends it ----- */
    val setup = base?.let { b ->
        val (grind, rec) = grindOf(settings, scope, b, profile)
        BrewSetup(b, grind, rec, savedStrength(settings, b), BrewPrefs.temp(settings, scope).takeIf { b.tempControl }, d.takeIf { it !== b })
    }
    fun arm() { vm.recipeFor = d.takeIf { it !== base }; setup?.let { vm.startTimerFor(it) }; ours = false }
    val onBrew = s?.key == StepKey.BREW
    DisposableEffect(onBrew, micGranted, setup?.strength, setup?.brewTemp) {
        if (onBrew) {
            if (!(ours && vm.phase != TimerPhase.READY) && vm.phase != TimerPhase.RUNNING) arm()
            if (micGranted) vm.startProbe("brew")
        }
        onDispose { if (onBrew) vm.stopProbe("brew") }
    }
    LaunchedEffect(onBrew, vm.phase) {
        if (onBrew && vm.phase == TimerPhase.RUNNING && !ours) {
            ours = true
            if (vm.heard) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    /* ----- the grinder's and the frother's ears ----- */
    val onGrind = s?.key == StepKey.GRIND
    DisposableEffect(onGrind, micGranted) {
        if (onGrind && micGranted) vm.startGrindEar()
        onDispose { if (onGrind) vm.stopGrindEar() }
    }
    val onFroth = s?.ear == true
    DisposableEffect(onFroth, micGranted) {
        if (onFroth && micGranted) vm.startFrothEar()
        onDispose { if (onFroth) vm.stopFrothEar() }
    }

    /* ----- the scale, if one is connected: the portafilter, the dose, the cup, what a recipe step pours ----- */
    val hub = vm.scale
    val weighing = hub.on && !guest
    val basket = when {
        d.kind == DrinkKind.FILTER -> if (profile.hasLuxeBasket || !profile.isMini) Basket.LUXE else Basket.DOUBLE
        else -> base?.basket
    }
    val onBasket = s != null && (s.key == StepKey.BASKET || (d.kind == DrinkKind.FILTER && i == 0))
    val onDose = s != null && (onGrind || (d.kind == DrinkKind.FILTER && i == FILTER_GRIND))
    // As they were when the step opened: weighing changes them, and must not start over.
    val empties = remember(i) { basket?.let { LuxeViewModel.empties(settings, it) }.orEmpty() }
    val asksEmpty = remember(i) { onBasket && basket != null && LuxeViewModel.asksEmpty(settings, basket) }
    val dripsSelf = base?.kind == DrinkKind.ESPRESSO || base?.kind == DrinkKind.AMERICANO
    // Where the scale fits under the spouts, coffee lands on it and the grams run live (also if it drops at the end).
    val live = onBrew && hub.cup.pouring && !guest && (if (running) hub.on else shot && hub.cup.net >= 3)
    val task: WeighTask? = when {
        !weighing || s == null || live -> null
        onBasket -> WeighTask.EmptyPortafilter.takeIf { asksEmpty }
        onDose -> WeighTask.Dose(empties, base?.doseG)
        onBrew && shot -> WeighTask.Yield(
            hub.cup.cupG, vm.usualYieldG,
            // Not weighed empty: only a cup tared on the scale itself can be read, so little more than the usual coffee.
            maxG = maxOf(vm.usualYieldG ?: 0.0, setup?.targetMl ?: 0.0).let { if (hub.cup.cupG == null) maxOf(45.0, 1.4 * it) else maxOf(60.0, 2.5 * it) },
        )
        onBrew -> WeighTask.Cup.takeIf { dripsSelf && !running }
        s.src >= 0 -> weighOf(d, s.src, s.weigh, gb.single)
        else -> null
    }
    val teach = asksEmpty || (onBrew && !shotOpen && hub.cup.cupG == null) || (task is WeighTask.Fill && settings[LuxeViewModel.taughtKey(task)].isNullOrEmpty())
    Weighing(hub, task, teach = teach) { event, grams ->
        if (event == Weigher.Event.SETTLED) when (task) {
            WeighTask.EmptyPortafilter -> basket?.let { vm.emptyWeighed(it, grams) }
            is WeighTask.Dose -> {
                if (d.kind == DrinkKind.FILTER) vm.put("filter.dose.${d.id}", grams.toString()) else base?.let { vm.weighedDose(it, grams) }
                basket?.let { vm.emptyFits(it, true) }
            }
            is WeighTask.Fill -> vm.put(LuxeViewModel.taughtKey(task), "1")
            is WeighTask.Yield -> vm.weighedYield(grams)
            else -> Unit
        } else if (task != null && task != WeighTask.Cup && task !is WeighTask.Yield && !last) jump(i + 1) // both hands are busy: lifting it off is the "next"
    }
    val oddDose = hub.shown?.let { it.unknown && it.task is WeighTask.Dose } == true
    LaunchedEffect(oddDose) { if (oddDose) basket?.let { vm.emptyFits(it, false) } }
    // A new coffee, maybe another cup: the brew step asks for the empty one again.
    LaunchedEffect(i < brewAt) { if (i < brewAt && vm.phase != TimerPhase.RUNNING) hub.setCup(null) }

    val grinds = vm.grindsHeard
    var grindSeen by remember { mutableIntStateOf(grinds) }
    LaunchedEffect(grinds) {
        if (grinds > grindSeen) {
            grindSeen = grinds
            // With a scale the dose comes first: it asks for the portafilter, and lifting it off moves on.
            if (onGrind) if (weighing && base != null && !vm.doseWeighed(base)) hub.teaching = true else heard()
        }
    }
    val froths = vm.frothsDone
    var frothSeen by remember { mutableIntStateOf(froths) }
    LaunchedEffect(froths) { if (froths > frothSeen) { frothSeen = froths; if (onFroth) heard() } }

    // The sentences take turns with their picture, so it can be followed with both hands busy.
    val beats = s?.beats?.size ?: 0
    val turn = remember(i) { Animatable(0f) }
    LaunchedEffect(i, held, why, shotOpen, beats, calm) {
        turn.snapTo(0f)
        if (s == null || held || why || shotOpen || calm) return@LaunchedEffect
        while (beats > 1) {
            turn.snapTo(0f)
            turn.animateTo(1f, tween(if (s.beats.getOrNull(beat)?.pic == Pic.WHEEL) 5200 else 4200, easing = LinearEasing))
            beat = (beat + 1) % beats
        }
    }

    // The next part of the drink worth jumping to: the shot from its preparation, else the next phase.
    val skipTo = if (brewAt >= 0 && i < brewAt && i >= steps.indexOfFirst { it.phase == Phase.COFFEE }) brewAt else steps.withIndex().indexOfFirst { (k, x) -> k > i && x.phase != s?.phase }

    val main = shotMain(vm, base)
    val q = when {
        shot -> 1f
        !running || main == null -> 0f
        else -> (main / ((vm.timeBand?.start ?: CommunityAdvice.SHOT_MIN_S.toDouble()) + 2)).toFloat().coerceAtMost(1f)
    }
    val pouring = (task as? WeighTask.Fill)?.takeIf { !it.inJug }
    val fills = g.pours.mapIndexed { k, st ->
        when {
            i > st -> 1f
            i < st -> 0f
            st == brewAt -> layerFill(k, g.pours, st, q)
            pouring != null -> ((hub.shown?.net ?: 0.0) / pouring.targetG).toFloat().coerceIn(0f, 1f)
            else -> 0f
        }
    }
    val glow = if (s == null) -1 else g.pours.indices.firstOrNull { g.pours[it] == i && fills[it] < 1f } ?: -1

    val header: @Composable () -> Unit = { Crumbs(d, steps, i, running, tasteAt > 0, shot, onPick = ::jump, onClose = onLeave) }
    if (s == null) {
        Column(Modifier.fillMaxSize().background(Ground)) {
            header()
            TasteStep(vm, d, onBack = { jump(steps.lastIndex) }, onLater = onLeave) { t -> vm.shotId?.let { onCoach(it, t) } }
        }
        return
    }

    val picture: @Composable (Modifier) -> Unit = { m -> Picture(vm, s.beats.getOrNull(beat)?.pic ?: Pic.GLASS, d, fills, glow, stream = running && (main ?: 0.0) > 3.4, up = if (running) .52f else if (shotOpen) .72f else .62f, m) }
    val clipName = STEP_CLIPS.getOrNull(s.key.ordinal)
    val ctx = LocalContext.current
    val clipRev = ClipAssets.revision
    val hasClip = clipName != null && remember(profile.model, clipName, clipRev) { ClipAssets.hasClip(ctx, profile.model, clipName) }

    val words: @Composable () -> Unit = {
        if (shotOpen) ShotWords(vm, base!!, main, shot, guest, geminiKey(settings) != null, onPuck = { onPuck(true) }, onKey = onSettings, onAgain = ::arm)
        else StepWords(s, beat, held, why, turn::value, { k -> beat = k; held = true }, { why = !why }, if (hasClip) { { clipOpen = true } } else null, heardStart = vm.pumpListening)
    }
    var typing by rememberSaveable(i) { mutableStateOf<Weight?>(null) }
    LaunchedEffect(vm.yieldTouched) { if (!vm.yieldTouched) typing = null }
    val extra: @Composable () -> Unit = {
        if (i == 0) {
            if (d.kind == DrinkKind.RECIPE) MissingBar(vm, d, settings)
            if (d.kind == DrinkKind.RECIPE) Source(d, guest, onEdit)
        }
        if (gb.canSingle && (i == 0 || s.key == StepKey.BASKET) && !guest) Size2(gb.single) { vm.put(singleKey(d), if (it) "yes" else "no") }
        if (onGrind && base != null) GrindWindow(vm, base, settings, scope, guest)
        if (d.kind == DrinkKind.FILTER && i == FILTER_GRIND && !guest) Smoked { DoseStepper(settings["filter.dose.${d.id}"]?.toDoubleOrNull()) { vm.put("filter.dose.${d.id}", it) } }
        if (s.key == StepKey.SELECT && base != null && !guest) StrengthPick(vm, base, settings, scope)
        if (s.key == StepKey.TAMP && base != null && !guest && geminiKey(settings) != null) GlassPill(stringResource(R.string.step_puck_photo), icon = Icons.Camera) { arm(); onPuck(false) }
        if (onBrew && !guest && (shot || live)) WeighBox(vm, setup, live, weighing, typing) { typing = it }
    }
    val ear: @Composable () -> Unit = {
        when {
            onBrew && shotOpen -> Unit
            task != null && hub.shown != null && !(onGrind && vm.grinding) && !(onBrew && hub.cup.cupG != null) -> ScaleRow(hub)
            onGrind -> GrindEar(vm)
            onFroth -> FrothEar(vm)
            onBrew -> PumpEar(vm)
        }
    }
    val foot: @Composable () -> Unit = {
        if (running) {
            if (!live) GlassPill(stringResource(R.string.mark_drip), icon = if (vm.firstDripS != null) Icons.Check else Icons.Drop, enabled = vm.firstDripS == null) { vm.markFirstDrip() }
            SteelButton(stringResource(R.string.timer_stop), Modifier.actionWidth(portrait)) { vm.stopShot() }
        } else {
            if (i > 0) RoundBack { jump(i - 1) }
            if (onBrew && !shot) SteelButton(stringResource(if (vm.pumpListening) R.string.timer_manual_start else R.string.timer_start), Modifier.actionWidth(portrait), icon = Icons.Play) { ours = true; vm.startShot() }
            else SteelButton(
                when {
                    last && shot && tasteAt > 0 -> stringResource(R.string.g_next, stringResource(R.string.g_taste))
                    last -> stringResource(if (guest) R.string.guest_done else R.string.rc_done)
                    else -> stringResource(R.string.g_next, steps[i + 1].short)
                },
                Modifier.actionWidth(portrait),
            ) { if (onGrind) vm.markGrindNext(); if (onFroth) vm.markFrothNext(); next() }
            val to = if (onBrew) (i + 1).takeIf { !shot && !last } else skipTo.takeIf { it > i + 1 }
            if (to != null) Row(
                Modifier.press { jump(to) }.height(48.dp).widthIn(max = 150.dp).padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                LuxeIcon(Skip, 18.dp, Color.White)
                Txt(stringResource(R.string.g_skip, steps[to].short), size = 15.sp, weight = FontWeight.SemiBold, color = Color.White, lineHeight = 17.sp, maxLines = 2, minSize = 12.sp)
            }
        }
    }

    if (portrait) BoxWithConstraints(Modifier.fillMaxSize().background(Ground)) {
        val screen = maxHeight
        // After the shot there is more to read than fits: the page scrolls, its actions stay in reach.
        if (shotOpen && shot) Column(Modifier.fillMaxSize()) {
            header()
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Box(Modifier.fillMaxWidth()) {
                    picture(Modifier.fillMaxWidth().height(270.dp).fadeDown())
                    Column(Modifier.padding(top = 116.dp, start = 20.dp, end = 20.dp)) { words() }
                }
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) { extra() }
            }
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) { foot() }
        } else {
            picture(Modifier.fillMaxWidth().padding(top = LocalTopPad.current + 20.dp).height(maxOf(398.dp, screen * .6f)).fadeDown())
            Column(Modifier.fillMaxSize()) {
                header()
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) { extra() }
                Spacer(Modifier.weight(1f))
                Column(Modifier.padding(horizontal = 20.dp)) { words() }
                Box(Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp)) { ear() }
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) { foot() }
            }
        }
    } else Column(Modifier.fillMaxSize().background(Ground)) {
        header()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            picture(Modifier.fillMaxSize())
            val strong = s.beats.getOrNull(beat)?.pic.let { it == Pic.SELECT || it == Pic.FROTH || it == Pic.FROTH_GO || it == Pic.PANEL }
            Box(
                Modifier.fillMaxSize().background(
                    if (strong) Brush.horizontalGradient(0f to Ground, .38f to Ground, .49f to Ground.copy(alpha = .86f), .62f to Color.Transparent)
                    else Brush.horizontalGradient(0f to Ground.copy(alpha = .95f), .14f to Ground.copy(alpha = .95f), .4f to Ground.copy(alpha = .66f), .58f to Color.Transparent),
                ),
            )
            Column(Modifier.width(400.dp).fillMaxHeight().padding(start = 24.dp, top = 16.dp, bottom = 14.dp)) {
                Column(Modifier.weight(1f).width(352.dp).verticalScroll(rememberScrollState())) { words() }
                Box(Modifier.width(352.dp).padding(vertical = 8.dp)) { ear() }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) { foot() }
            }
            Column(
                Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 16.dp).widthIn(max = 330.dp),
                horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp),
            ) { extra() }
        }
    }
    if (clipOpen && clipName != null) Box(Modifier.fillMaxSize().background(Color(0xF00D0F11)).press { clipOpen = false }, contentAlignment = Alignment.Center) {
        Clip(clipName, profile.model, 600f, 480f, true, (if (portrait) Modifier.fillMaxWidth() else Modifier.fillMaxHeight()).aspectRatio(600f / 480f))
        Txt(stringResource(R.string.brew_video_close), Modifier.align(Alignment.BottomEnd).padding(16.dp), size = 15.sp, weight = FontWeight.SemiBold, color = Color.White, shadow = SHADE)
    }
}

private fun Modifier.actionWidth(portrait: Boolean) = widthIn(min = 150.dp, max = if (portrait) 210.dp else 220.dp)

private val Skip = IconSpec(listOf("M5 6l7 6-7 6", "M13 6l7 6-7 6"), stroke = 2.2f)
private val Close = IconSpec(listOf("M6 6l12 12", "M18 6L6 18"), stroke = 2.2f)

/** An upright phone's picture runs out into the ground under the words. */
private fun Modifier.fadeDown(): Modifier = drawWithContent {
    drawContent()
    drawRect(Brush.verticalGradient(.5f to Color.Transparent, .78f to Ground.copy(alpha = .84f), .95f to Ground))
}

/** How full layer [k] is while step [st] pours its [q]th part: its layers fill one after the other, after the first drops. */
internal fun layerFill(k: Int, pours: List<Int>, st: Int, q: Float): Float {
    val own = pours.indices.filter { pours[it] == st }
    return ((q - .13f) / .87f * own.size - own.indexOf(k)).coerceIn(0f, 1f)
}

/** Seconds of the extraction itself: heard by the microphone, else the whole shot less the machine's own soak. */
private fun shotMain(vm: LuxeViewModel, base: Drink?): Double? = when {
    vm.phase == TimerPhase.READY -> null
    vm.mainStartS != null -> (vm.elapsedS - vm.mainStartS!!).coerceAtLeast(0.0)
    base?.kind == DrinkKind.ESPRESSO && !vm.heard && vm.elapsedS - Coach.PRE_INFUSION_S > (if (vm.phase == TimerPhase.RUNNING) 0.0 else 3.0) -> vm.elapsedS - Coach.PRE_INFUSION_S
    else -> null
}

@Composable
internal fun RoundBack(onClick: () -> Unit) {
    val label = stringResource(R.string.brew_back)
    Box(
        Modifier.press(onClick = onClick).size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = .1f)).border(1.dp, Color.White.copy(alpha = .2f), CircleShape)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { LuxeIcon(Icons.Back, 20.dp, Color.White) }
}

/* ---------- Where you are ---------- */

/**
 * Every step of the drink by name, done ones lit; a tap goes there. On an upright phone the parts of the drink you are not in
 * fold into one word, and the line slides to keep the open step in view.
 */
@Composable
private fun Crumbs(d: Drink, steps: List<GStep>, i: Int, running: Boolean, taste: Boolean, canTaste: Boolean, onPick: (Int) -> Unit, onClose: () -> Unit) {
    val portrait = LocalPortrait.current
    class Part(val phase: Phase, val from: Int, var n: Int)
    val parts = remember(steps.map { it.phase }) {
        steps.foldIndexed(mutableListOf<Part>()) { k, a, s -> if (a.lastOrNull()?.phase == s.phase) a.last().n++ else a += Part(s.phase, k, 1); a }
    }
    val here = parts.firstOrNull { i >= it.from && i < it.from + it.n }
    val fold = portrait && steps.size > 6
    class Crumb(val label: String, val go: Int, val on: Boolean, val done: Boolean, val enabled: Boolean, val opens: Boolean)
    val line = buildList {
        parts.forEach { f ->
            if (fold && f !== here) add(Crumb(stringResource(f.phase.label), f.from, false, i >= f.from + f.n, !running, true))
            else repeat(f.n) { k -> add(Crumb(steps[f.from + k].short, f.from + k, f.from + k == i, i > f.from + k, !running, k == 0)) }
        }
        if (taste) add(Crumb(stringResource(R.string.g_taste), steps.size, i >= steps.size, false, !running && canTaste, true))
    }
    val close: @Composable () -> Unit = {
        val label = stringResource(R.string.g_close)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.press(!running, onClose).size(40.dp).semantics { contentDescription = label }, contentAlignment = Alignment.Center) { LuxeIcon(Close, 18.dp, Color(0xFFCFD3D6).copy(alpha = if (running) .35f else 1f)) }
            H(drinkName(d), 16.sp, if (portrait) Modifier else Modifier.width(126.dp), color = Color.White, maxLines = 2, minSize = 12.sp)
        }
    }
    val names: @Composable (Modifier) -> Unit = { m ->
        val scroll = rememberScrollState()
        var at by remember { mutableStateOf(0f to 0f) }
        BoxWithConstraints(m) {
            val room = constraints.maxWidth
            LaunchedEffect(at, room) { scroll.animateScrollTo((at.first - (room - at.second) / 2).toInt().coerceAtLeast(0)) }
            // At least the whole width: short names share it, long ones slide.
            Row(Modifier.horizontalScroll(scroll).widthIn(min = maxWidth).width(IntrinsicSize.Max)) {
                line.forEachIndexed { k, x ->
                    val live = x.on && running
                    val ink = if (x.on) Color.White else if (x.done) Color(0xFFD5D8DA) else Color(0xFF9EA4AA)
                    Column(
                        Modifier.weight(1f).padding(start = if (k == 0) 0.dp else if (x.opens) 8.dp else 4.dp).press(x.enabled) { onPick(x.go) }.semantics { selected = x.on }
                            .then(if (x.on) Modifier.onGloballyPositioned { at = it.positionInParent().x to it.size.width.toFloat() } else Modifier).height(if (portrait) 38.dp else 46.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                                .background(if (x.on) Amber.copy(alpha = if (live) .75f else 1f) else if (x.done) Color(0xFFD8DBDD) else Color.White.copy(alpha = .17f)),
                        )
                        Txt(x.label, Modifier.padding(top = 5.dp), size = 13.sp, weight = if (x.on) FontWeight.Bold else FontWeight.SemiBold, color = ink, maxLines = 1)
                    }
                }
            }
        }
    }
    val bar = Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFF1B1E21), Color(0xFF101214))))
        .drawBehind { drawRect(Color.White.copy(alpha = .13f), Offset(0f, size.height), Size(size.width, 1.dp.toPx())) }
    if (portrait) Column(bar.padding(start = 12.dp, end = 12.dp, top = LocalTopPad.current + 8.dp, bottom = 9.dp)) { Box(Modifier.offset(x = (-6).dp)) { close() }; names(Modifier.fillMaxWidth()) }
    else Row(bar.height(54.dp).padding(start = 12.dp, end = 20.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) { close(); names(Modifier.weight(1f)) }
}

/* ---------- What to touch ---------- */

private enum class Look(val file: String, val clip: Boolean, val loop: Boolean, val touch: Touch?, val up: Float) {
    BASKET("basket", false, false, null, .48f), WHEEL("grind", true, false, Touch.WHEEL, .34f), PANEL("start", true, false, Touch.GRIND, .40f),
    TAMP("tamp", true, true, null, .42f), LOCK("lock", true, true, null, .39f), SELECT("select", false, false, Touch.CENTRE, .28f),
    JUG("jug", false, false, null, .48f), FROTH("froth", false, false, Touch.TYPE, .55f), FROTH_GO("froth", false, false, Touch.GO, .55f),
}

/**
 * Our own 3D pictures show the ES601's panel, so another model gets Ninja's photo of itself where the controls matter, or the
 * drink on the shelf when there is none; the basket, the lock and the jug are the same on all.
 */
@Composable
private fun Picture(vm: LuxeViewModel, pic: Pic, d: Drink, fills: List<Float>, glow: Int, stream: Boolean, up: Float, modifier: Modifier) {
    // Upright, the spouts stay in view while the coffee runs.
    val slid by animateFloatAsState(up, tween(600, easing = Out), label = "up")
    val p = LocalMachineProfile.current
    val own = p.model == MachineModel.ES601
    val controls = pic in setOf(Pic.WHEEL, Pic.PANEL, Pic.SELECT, Pic.FROTH, Pic.FROTH_GO) || (pic == Pic.TAMP && p.hasIntegratedTamper)
    val spot = if (controls && !own) when (pic) { Pic.WHEEL, Pic.PANEL -> 2; Pic.TAMP -> 3; Pic.SELECT -> 5; else -> null }?.let { GuidePhotos.brewSpot(p.model, it) } else null
    val done = vm.photos.status.collectAsState().value.done
    val file = remember(p.model, spot, done) { spot?.let { vm.photos.file(p.model, it.photo) } }
    val photo = rememberPhoto(file)
    val show = if (pic == Pic.GLASS || pic == Pic.BREW || (controls && !own)) null else Look.valueOf(pic.name)
    Crossfade(if (photo != null && spot != null) "photo" else show?.name ?: "stage", modifier, tween(450, easing = Out), label = "picture") { k ->
        when (k) {
            "photo" -> if (photo != null && spot != null) GuidePhotoView(photo, spot, Modifier.fillMaxSize(), animate = !rememberCalm())
            "stage" -> Stage(d, Modifier.fillMaxSize(), fills, glow, stream, up = slid)
            else -> Look.valueOf(k).let { l -> CloseUp(l.file, l.clip, l.loop, l.touch, l.up, Modifier.fillMaxSize()) }
        }
    }
}

/* ---------- The words ---------- */

@Composable
private fun StepWords(s: GStep, beat: Int, held: Boolean, why: Boolean, turn: () -> Float, onBeat: (Int) -> Unit, onWhy: () -> Unit, onClip: (() -> Unit)?, heardStart: Boolean) {
    H(s.title, 27.sp, Modifier.padding(bottom = 6.dp), color = Color.White, maxLines = 3, minSize = 22.sp, shadow = SHADE)
    if (why && s.why != null) Txt(s.why, size = 16.5.sp, lineHeight = 23.5.sp, color = Color(0xFFECEAE6))
    else s.beats.forEachIndexed { k, b ->
        val on = k == beat
        val text = if (s.key == StepKey.BREW && k == s.beats.lastIndex && !heardStart) stringResource(R.string.gb_brew_2_hand) else b.text
        Row(Modifier.fillMaxWidth().press { onBeat(k) }.heightIn(min = 38.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Box(
                Modifier.padding(vertical = 8.dp).width(3.dp).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(if (on) Amber.copy(alpha = .32f) else Color.White.copy(alpha = .2f))
                    .drawBehind { if (on) drawRect(Amber, size = Size(size.width, size.height * if (held || s.beats.size < 2) 1f else turn())) },
            )
            Txt(
                markBold(text, if (on) Amber else Color(0xFFA6ABB0)), Modifier.padding(vertical = 6.dp).align(Alignment.CenterVertically), size = 16.5.sp, lineHeight = 22.sp,
                weight = FontWeight.Medium, color = if (on) Color.White else Color(0xFFA6ABB0), shadow = SHADE,
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        if (s.why != null) QuietLink(stringResource(if (why) R.string.g_why_back else R.string.g_why), if (why) Icons.Back else Icons.Help, onWhy)
        if (onClip != null && !why) QuietLink(stringResource(R.string.brew_video_show), Icons.Play, onClip)
    }
}

@Composable
private fun QuietLink(label: String, icon: IconSpec, onClick: () -> Unit) = Row(
    Modifier.press(onClick = onClick).height(40.dp), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Box(Modifier.size(20.dp).border(1.4.dp, Quiet, CircleShape), contentAlignment = Alignment.Center) { LuxeIcon(icon, 13.dp, Quiet) }
    Txt(label, size = 15.sp, weight = FontWeight.SemiBold, color = Quiet, maxLines = 1)
}

/** The shot: one word, one number, where it should land. Once it is in the cup, what is worth doing before moving on. */
@Composable
private fun ShotWords(vm: LuxeViewModel, base: Drink, main: Double?, done: Boolean, guest: Boolean, hasKey: Boolean, onPuck: () -> Unit, onKey: () -> Unit, onAgain: () -> Unit) {
    val timed = base.kind == DrinkKind.ESPRESSO
    val own = vm.timeBand != null
    val lo = vm.timeBand?.start ?: CommunityAdvice.SHOT_MIN_S.toDouble()
    val hi = vm.timeBand?.endInclusive ?: CommunityAdvice.SHOT_MAX_S.toDouble()
    val good = if (own) R.string.sh_in else R.string.sh_in_ref
    val word = when {
        done -> if (main == null || !timed) R.string.sh_done else if (main < lo) R.string.sh_was_short else if (main > hi) R.string.sh_was_long else good
        vm.americanoWater -> R.string.timer_water
        main == null -> if (!timed) R.string.sh_pour else if (if (vm.heard) vm.pumpOn else vm.elapsedS < 1.5) R.string.sh_push else R.string.sh_soak
        main < 4 -> R.string.sh_build
        !timed || main < lo -> R.string.sh_pour
        main <= hi -> good
        else -> R.string.sh_long
    }
    val v = main ?: vm.elapsedS
    Txt(stringResource(word), size = 18.sp, weight = FontWeight.SemiBold, color = Amber, maxLines = 1, shadow = SHADE)
    Row(verticalAlignment = Alignment.Bottom) {
        H(if (done) sec(v) else floor(v).toInt().toString(), if (done) 64.sp else if (LocalPortrait.current) 84.sp else 104.sp, Modifier.alignByBaseline(), color = Color.White, tabular = true, letterSpacing = (-.05).em, maxLines = 1, shadow = SHADE)
        H("s", if (done) 26.sp else 34.sp, Modifier.alignByBaseline().padding(start = 4.dp), color = Color(0xFFC6CACD), maxLines = 1)
    }
    if (timed) {
        val max = maxOf(40.0, hi + 8)
        Box(
            Modifier.padding(top = 10.dp, bottom = 12.dp).fillMaxWidth().height(10.dp).drawBehind {
                val r = androidx.compose.ui.geometry.CornerRadius(size.height / 2)
                fun x(s: Double) = size.width * (s / max).toFloat().coerceIn(0f, 1f)
                drawRoundRect(Color.White.copy(alpha = .16f), cornerRadius = r)
                if (main != null) drawRoundRect(Color(0xFFECEEEF), size = Size(x(main), size.height), cornerRadius = r)
                val line = 2.dp.toPx()
                drawRoundRect(Amber, Offset(x(lo) - line / 2, -line / 2), Size(x(hi) - x(lo) + line, size.height + line), r, androidx.compose.ui.graphics.drawscope.Stroke(line))
            },
        )
        val half = { s: Double -> num(Math.round(s * 2) / 2.0) }
        Txt(
            if (!own) stringResource(R.string.timer_window, CommunityAdvice.SHOT_MIN_S, CommunityAdvice.SHOT_MAX_S)
            else if (vm.usualYieldG != null) stringResource(R.string.timer_window_expected, num(vm.usualYieldG!!), half(lo), half(hi))
            else stringResource(R.string.timer_window_mine, half(lo), half(hi)),
            size = 13.sp, lineHeight = 17.sp, color = Color(0xFF9EA4AA),
        )
    }
    if (done && !guest) Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // Without a Gemini key its page says so, and takes one.
        GlassPill(stringResource(R.string.check_puck), icon = Icons.Camera, onClick = onPuck)
        GlassPill(stringResource(R.string.timer_new), icon = Icons.Refresh, onClick = onAgain)
    }
}

/* ---------- The control that belongs to the open step ---------- */

/** Whose recipe this is, and the way into the editor for one of your own. */
@Composable
private fun Source(d: Drink, guest: Boolean, onEdit: (Drink) -> Unit) {
    if (d.mine != null) { if (!guest) GlassPill(stringResource(R.string.my_edit), icon = Icons.Edit) { onEdit(d) }; return }
    Txt(
        stringResource(if (d.recipe != null) R.string.rc_source_card else d.community?.sourceRes ?: R.string.rc_source_community),
        Modifier.clip(RoundedCornerShape(16.dp)).background(Color(0x9E0C0D0E)).padding(horizontal = 13.dp, vertical = 7.dp), size = 13.5.sp, color = Color(0xFFDCDEDF),
    )
}

@Composable
private fun Smoked(content: @Composable () -> Unit) = Box(
    Modifier.clip(RoundedCornerShape(18.dp)).background(Color(0xE00C0D0E)).border(1.dp, Color.White.copy(alpha = .2f), RoundedCornerShape(18.dp)).padding(12.dp),
) { content() }

/** A choice in smoked glass, the picked one in light steel. */
@Composable
private fun Choice(options: List<Pair<String, String?>>, on: Int, onPick: (Int) -> Unit) = Row(
    Modifier.clip(RoundedCornerShape(26.dp)).background(Color(0xCC0C0D0E)).border(1.dp, Color.White.copy(alpha = .2f), RoundedCornerShape(26.dp)).padding(4.dp),
    horizontalArrangement = Arrangement.spacedBy(2.dp),
) {
    options.forEachIndexed { k, (label, sub) ->
        val ink = if (k == on) Color(0xFF131618) else Quiet
        Column(
            Modifier.press { onPick(k) }.semantics { selected = k == on }.height(44.dp).widthIn(min = 64.dp).clip(RoundedCornerShape(22.dp)).background(if (k == on) Color(0xFFECEEEF) else Color.Transparent).padding(horizontal = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Txt(label, size = 14.5.sp, weight = FontWeight.Bold, color = ink, maxLines = 1)
            if (sub != null) Txt(sub, size = 13.sp, weight = FontWeight.SemiBold, color = ink, maxLines = 1)
        }
    }
}

/** One coffee or two in the glass: the single variant halves the milk. */
@Composable
private fun Size2(single: Boolean, onPick: (Boolean) -> Unit) =
    Choice(listOf(stringResource(R.string.rc_double) to null, stringResource(R.string.rc_single) to null), if (single) 1 else 0) { onPick(it == 1) }

/** The three intensities with what each pours, and the brew temperature. */
@Composable
private fun StrengthPick(vm: LuxeViewModel, d: Drink, settings: Map<String, String>, scope: String) {
    val now = savedStrength(settings, d)
    Choice(Strength.entries.map { s -> s.glyph to d.outputFor(s)?.let { stringResource(R.string.value_ml, num(it)) } }, Strength.entries.indexOf(now)) {
        if (Strength.entries[it] != now) vm.chime(Chime.DIAL)
        vm.put("strength.${d.id}", Strength.entries[it].dots.toString())
    }
    if (d.tempControl) {
        val temp = BrewPrefs.temp(settings, scope)
        GlassPill("${stringResource(R.string.brew_temp_tag)} **${temp.label}**", trailing = Icons.Swap) { vm.put(BrewPrefs.tempKey(scope), temp.next().name) }
    }
}

/** The machine's own two numbers, yours and the recommended one: tap one, then − and + change it. */
@Composable
private fun GrindWindow(vm: LuxeViewModel, base: Drink, settings: Map<String, String>, scope: String, guest: Boolean) {
    val p = LocalMachineProfile.current
    val haptic = LocalHapticFeedback.current
    var machine by rememberSaveable { mutableStateOf(false) }
    val (mine, rec) = grindOf(settings, scope, base, p)
    val recKey = BrewPrefs.recKey(scope, base.id, p.grindMax)
    fun put(by: Int) {
        // Read at the tap: a held button repeats faster than the page redraws.
        val (m, r) = grindOf(vm.settings.value, scope, base, p)
        val from = if (machine) r ?: m else m
        val v = (from + by).coerceIn(MachineFacts.GRIND_FINEST, p.grindMax)
        if (v == from) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        vm.chime(Chime.DIAL)
        vm.put(if (machine) recKey else BrewPrefs.mineKey(scope, base.id, p.grindMax), v.toString())
    }
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.clip(shape).background(Color(0xFF0D0F10)).border(1.dp, Color.White.copy(alpha = .22f), shape).padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        @Composable fun digits(n: Int?, on: Boolean, label: Int, pick: () -> Unit) = Column(
            Modifier.press(!guest, pick).clip(RoundedCornerShape(11.dp)).background(if (on) Color.White.copy(alpha = .09f) else Color.Transparent).padding(start = 7.dp, end = 7.dp, top = 5.dp, bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            LcdDigits(n?.toString()?.padStart(2, ' ') ?: "--", 38.dp, lit = Color(0xFFE3ECF7).copy(alpha = if (on) 1f else .45f), glow = on)
            Txt(stringResource(label), size = 13.sp, weight = FontWeight.SemiBold, color = if (on) Color.White else Color(0xFFA2A8AD), maxLines = 1)
        }
        if (!guest) RoundButton("−", stringResource(R.string.coach_way_finer), repeat = true) { put(-1) }
        digits(mine, !machine, R.string.gw_yours) { machine = false }
        digits(rec, machine, R.string.gw_machine) { machine = true; if (rec == null) vm.put(recKey, mine.toString()) }
        if (!guest) RoundButton("+", stringResource(R.string.coach_way_coarser), repeat = true) { put(1) }
    }
    if (!LocalPortrait.current && !machine && rec != null) Txt(
        if (rec == mine) stringResource(R.string.hint_same) else if (mine > rec) pluralStringResource(R.plurals.hint_coarser_than, mine - rec, mine - rec) else pluralStringResource(R.plurals.hint_finer_than, rec - mine, rec - mine),
        Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0x9E0C0D0E)).padding(horizontal = 12.dp, vertical = 5.dp), size = 13.5.sp, color = Color(0xFFDCDEDF), align = TextAlign.End,
    )
}

/** Weighing the cup: live under the spouts where the scale fits, asked for after the shot, or typed. */
@Composable
private fun WeighBox(vm: LuxeViewModel, setup: BrewSetup?, live: Boolean, weighing: Boolean, typing: Weight?, onType: (Weight?) -> Unit) {
    val hub = vm.scale
    var byHand by rememberSaveable { mutableStateOf(false) }
    val done = vm.phase == TimerPhase.DONE
    val size = (if (LocalPortrait.current) Modifier.fillMaxWidth() else Modifier.width(262.dp))
    if (typing != null) {
        WeightPad(typing, if (typing == Weight.DOSE) vm.doseG else vm.yieldMl, size.clip(RoundedCornerShape(22.dp)).background(Color(0xE8101214)).padding(8.dp).height(290.dp), onClose = { onType(null) }) {
            if (typing == Weight.DOSE) vm.enterDose(it) else vm.enterYield(it)
            onType(null)
        }
        return
    }
    val box = size.clip(RoundedCornerShape(22.dp)).background(Color(0xE8141719))
    if (live) {
        com.luxe.companion.ui.components.CupCard(hub.cup.net, if (done) vm.shotFlow() else hub.cup.flow.takeIf { it > 0 }, vm.usualYieldG, vm.doseG.takeIf { vm.doseTouched }, box.height(170.dp), shown = true)
        return
    }
    val ask = weighing && done && hub.cup.cupG != null && !vm.yieldWeighed && !byHand
    AnimatedContent(if (ask) 0 else if (done && vm.yieldWeighed && !byHand) 1 else 2, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "cup") { card ->
        when (card) {
            0 -> com.luxe.companion.ui.components.WeighCard(box.height(230.dp)) { byHand = true }
            1 -> com.luxe.companion.ui.components.CupCard(vm.yieldMl, vm.shotFlow(), vm.usualYieldG, vm.doseG.takeIf { vm.doseTouched }, box.height(170.dp).press { byHand = true }, shown = true)
            else -> YieldCard(vm, setup?.targetMl, vm.usualYieldG, box.height(if (vm.yieldTouched) 250.dp else 196.dp)) { onType(it) }
        }
    }
}

/* ---------- The taste ---------- */

/** The last step: how it tasted. One tap opens the coach on its verdict for this shot. */
@Composable
private fun TasteStep(vm: LuxeViewModel, d: Drink, onBack: () -> Unit, onLater: () -> Unit, onTaste: (Taste) -> Unit) {
    val portrait = LocalPortrait.current
    val main = shotMain(vm, vm.setup?.drink) ?: vm.elapsedS
    val fact = listOfNotNull("${sec(main)} s", if (vm.yieldTouched || vm.yieldWeighed) stringResource(R.string.value_g, num(vm.yieldMl)) else null).joinToString(", ")
    Box(Modifier.fillMaxSize()) {
        Stage(d, Modifier.fillMaxSize(), stream = false, up = .66f)
        Box(
            Modifier.fillMaxSize().background(
                if (portrait) Brush.verticalGradient(.4f to Color.Transparent, .74f to Ground)
                else Brush.horizontalGradient(.2f to Ground.copy(alpha = .95f), .52f to Ground.copy(alpha = .6f), .66f to Color.Transparent),
            ),
        )
        Column(
            if (portrait) Modifier.align(Alignment.BottomStart).padding(16.dp) else Modifier.align(Alignment.CenterStart).padding(start = 24.dp).width(452.dp),
        ) {
            H(stringResource(R.string.coach_ask_short), 27.sp, color = Color.White, shadow = SHADE)
            Txt(fact, Modifier.padding(top = 4.dp, bottom = 12.dp), size = 14.5.sp, color = Color(0xFFC6CACD))
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Triple(Taste.SOUR, R.string.taste_sour, R.string.coach_feel_sour), Triple(Taste.BALANCED, R.string.taste_balanced, R.string.coach_feel_balanced),
                    Triple(Taste.BITTER, R.string.taste_bitter, R.string.coach_feel_bitter),
                ).forEach { (t, name, feel) ->
                    SatinTile(Modifier.weight(1f).fillMaxHeight().heightIn(min = 108.dp), onClick = { onTaste(t) }) {
                        H(stringResource(name), 16.sp, color = Color(0xFF14171A), maxLines = 1, minSize = 12.sp)
                        Txt(stringResource(feel), size = 13.5.sp, lineHeight = 17.sp, color = Color(0xFF33393E))
                    }
                }
            }
            Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundBack(onBack)
                Box(Modifier.press(onClick = onLater).height(48.dp).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) { Txt(stringResource(R.string.sh_later), size = 15.sp, weight = FontWeight.SemiBold, color = Color.White) }
            }
        }
    }
}
