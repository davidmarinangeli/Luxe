package com.luxe.companion.ui.screens

import com.luxe.companion.ui.components.BackLink
import com.luxe.companion.ui.components.pickRim
import com.luxe.companion.ui.components.Pick
import com.luxe.companion.ui.components.LocalPortrait
import com.luxe.companion.ui.components.LinkAction
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.State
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.machine.AppPrefs
import com.luxe.companion.data.machine.MachineModel
import com.luxe.companion.data.machine.MachineRegion
import com.luxe.companion.ui.components.BackNext
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.Segmented
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LocalMachineProfile
import com.luxe.companion.ui.theme.LocalMicGranted
import com.luxe.companion.ui.theme.LocalRequestMic
import com.luxe.companion.ui.components.StepLine
import com.luxe.companion.ui.components.StepsAt
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.asPaddingValues
import androidx.activity.compose.BackHandler
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.platform.LocalContext
import com.luxe.companion.audio.Loudness
import com.luxe.companion.audio.PumpProbe
import com.luxe.companion.kiosk.Kiosk
import com.luxe.companion.ui.components.Tone
import com.luxe.companion.ui.components.ClipView
import com.luxe.companion.ui.components.Out
import com.luxe.companion.ui.components.PlaceArt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

/**
 * The first opening (welcome.tsx on the web): only what nobody can guess. Which machine, where Luxe lives, and the microphone. A tap on a card
 * is the answer and goes on. What the app can do is told later, where it happens ([com.luxe.companion.data.Tips]), or on one page ([CanScreen]).
 */
@Composable
fun OnboardingScreen(vm: LuxeViewModel, startStep: Int = 0, startLangs: Boolean = false, onFinished: () -> Unit) {
    val settings by vm.settings.collectAsState()
    val profile = LocalMachineProfile.current
    val ctx = LocalContext.current
    // The kiosk stays by its machine: nothing to ask.
    val kiosk = remember { Kiosk.isOwner(ctx) }
    val steps = remember(kiosk) { if (kiosk) listOf(R.string.onb_n_machine, R.string.onb_n_mic) else listOf(R.string.onb_n_machine, R.string.wel_n_place, R.string.onb_n_mic) }
    var step by rememberSaveable { mutableIntStateOf(startStep) }
    var langs by rememberSaveable { mutableStateOf(startLangs) }
    BackHandler(langs || step > 0) { if (langs) langs = false else step-- }

    val cut = WindowInsets.displayCutout.asPaddingValues()
    Column(Modifier.fillMaxSize().padding(cut)) {
        // No way out here: the app needs its machine. A step already made opens again with a tap.
        StepLine(StepsAt(steps.map { stringResource(it) }, step, stringResource(R.string.onb_eyebrow), canPick = { it < step }) { langs = false; step = it }, onClose = null)
        AnimatedContent(
            if (langs) -1 else step,
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            transitionSpec = {
                val way = if (targetState > initialState) 1 else -1
                (slideInHorizontally(tween(280, easing = Out)) { 90 * way } + fadeIn(tween(220))) togetherWith (slideOutHorizontally(tween(240, easing = Out)) { -45 * way } + fadeOut(tween(120)))
            },
            label = "onb",
        ) { s ->
            when (if (s < 0) 0 else steps[s]) {
                0 -> StepLanguage(AppPrefs.effectiveLang(settings)) { vm.put(AppPrefs.LANG, it); langs = false }
                R.string.onb_n_machine -> StepMachine(
                    picked = settings[AppPrefs.MODEL]?.let(MachineModel::of),
                    region = profile.region,
                    lang = AppPrefs.effectiveLang(settings),
                    onLang = { langs = true },
                    onRegion = { vm.put(AppPrefs.REGION, it.id) },
                    onModel = {
                        vm.put(AppPrefs.MODEL, it.id)
                        // Ninja's photos for the guides start downloading once the machine is known.
                        vm.syncPhotos(it)
                        if (kiosk) vm.setPlace(AppPrefs.DOCK)
                        step = 1
                    },
                )
                R.string.wel_n_place -> StepPlace(settings[AppPrefs.PLACE], onBack = { step-- }) { vm.setPlace(it); step++ }
                else -> StepMic(onBack = { step-- }) { vm.put(AppPrefs.ONBOARDING_DONE, "1"); onFinished() }
            }
        }
    }
}

private val LANGUAGES = listOf("English" to "en", "Italiano" to "it", "Deutsch" to "de", "Čeština" to "cs", "Español" to "es", "Português" to "pt", "Français" to "fr", "Svenska" to "sv")

/** The phone's own language is already on: this opens only for who wants another. */
@Composable
private fun StepLanguage(current: String, onPick: (String) -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) {
        H(stringResource(R.string.onb_lang_title), 24.sp)
        val across = if (LocalPortrait.current) 2 else 4
        LANGUAGES.chunked(across).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (name, code) -> LangCard(name, code.uppercase(), selected = current == code, Modifier.weight(1f)) { onPick(code) } }
                repeat(across - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun LangCard(title: String, sub: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Pick(selected, RoundedCornerShape(20.dp), modifier.height(72.dp).press(onClick = onClick), Alignment.CenterStart) {
        val c = LocalLuxe.current
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            H(title, 18.sp, color = c.ink, maxLines = 1)
            Txt(sub, size = 14.sp, color = c.soft)
        }
    }
}

/** Three elevated glass cards with the steel machines of each family; a tap on one is the answer. */
@Composable
private fun StepMachine(picked: MachineModel?, region: MachineRegion, lang: String, onLang: () -> Unit, onRegion: (MachineRegion) -> Unit, onModel: (MachineModel) -> Unit) {
    val c = LocalLuxe.current
    val portrait = LocalPortrait.current
    val phase = rememberInfiniteTransition(label = "machineBreath").animateFloat(
        0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing)), label = "phase",
    )
    var mini by rememberSaveable { mutableStateOf(picked?.isMini == true) }
    val models = remember(mini) { MachineModel.entries.filter { it.isMini == mini } }
    val family: @Composable (Modifier) -> Unit = { m ->
        Segmented(listOf(stringResource(R.string.onb_family_full), stringResource(R.string.onb_family_mini)), if (mini) 1 else 0, m, fill = true) { mini = it == 1 }
    }
    val where: @Composable (Modifier) -> Unit = { m ->
        Segmented(MachineRegion.entries.map { stringResource(it.labelRes) }, MachineRegion.entries.indexOf(region), m, fill = true) { onRegion(MachineRegion.entries[it]) }
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = if (portrait) Alignment.Top else Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            H(stringResource(R.string.onb_machine_title), if (portrait) 28.sp else 24.sp, Modifier.weight(1f), maxLines = 3, minSize = 20.sp)
            Row(
                Modifier.press(onClick = onLang).height(44.dp).glass(22.dp).padding(start = 16.dp, end = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Txt(LANGUAGES.first { it.second == lang }.first, size = 16.sp, weight = FontWeight.SemiBold, maxLines = 1)
                LuxeIcon(Icons.Chevron, 14.dp, c.ink, Modifier.graphicsLayer { rotationZ = 90f })
            }
        }
        if (portrait) { family(Modifier.fillMaxWidth()); where(Modifier.fillMaxWidth()) }
        else Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { family(Modifier.weight(1f)); where(Modifier.weight(1f)) }

        val cards: @Composable (Modifier) -> Unit = { box ->
            models.forEachIndexed { idx, m ->
                MachineHeroCard(m, phase, idx, selected = m == picked, dim = picked in models && m != picked, modifier = box) { onModel(m) }
            }
        }
        if (portrait) Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) { cards(Modifier.fillMaxWidth().weight(1f)) }
        else Row(Modifier.fillMaxWidth().weight(1f), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) { cards(Modifier.weight(1f).fillMaxHeight()) }
    }
}

@Composable
private fun MachineHeroCard(
    model: MachineModel,
    phase: State<Float>,
    index: Int,
    selected: Boolean,
    dim: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val c = LocalLuxe.current
    val lift by animateDpAsState(if (selected) (-4).dp else 0.dp, spring(dampingRatio = .55f, stiffness = Spring.StiffnessMediumLow), label = "lift")
    val scale by animateFloatAsState(if (dim) .97f else 1f, spring(dampingRatio = .65f, stiffness = Spring.StiffnessMediumLow), label = "scale")
    val fade by animateFloatAsState(if (dim) .68f else 1f, tween(350), label = "fade")
    val leverPull by animateFloatAsState(if (selected) 1f else 0f, spring(dampingRatio = .48f, stiffness = Spring.StiffnessLow), label = "lever")
    val shape = RoundedCornerShape(24.dp)

    val tagRes = when (model) {
        MachineModel.ES301 -> R.string.model_es301_tag
        MachineModel.ES351 -> R.string.model_es351_tag
        MachineModel.ES352 -> R.string.model_es352_tag
        MachineModel.ES501 -> R.string.model_es501_tag
        MachineModel.ES601 -> R.string.model_es601_tag
        MachineModel.ES701 -> R.string.model_es701_tag
    }

    Row(
        modifier
            .offset(y = lift)
            .graphicsLayer { alpha = fade; scaleX = scale; scaleY = scale }
            .drawBehind {
                if (!selected) {
                    val b = .5f + .5f * sin(2f * PI.toFloat() * (phase.value - index * .14f))
                    val sw = 4.dp.toPx() * b
                    drawRoundRect(
                        c.fillSh.copy(alpha = c.fillSh.alpha * .4f * b),
                        topLeft = Offset(-sw / 2, -sw / 2),
                        size = Size(size.width + sw, size.height + sw),
                        cornerRadius = CornerRadius(24.dp.toPx() + sw / 2),
                        style = Stroke(sw),
                    )
                }
            }
            .press(onClick = onClick)
            .glass(shape)
            .pickRim(selected, shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Beside the words, never above them: the dock and a short phone have no height for both.
        NinjaMachineArt(model = model, selected = selected, phase = phase, leverPull = leverPull, modifier = Modifier.weight(.38f).fillMaxHeight().padding(vertical = 2.dp))
        Column(Modifier.weight(.62f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Lab(model.code, color = c.mute)
            H(stringResource(model.shortRes), 20.sp, color = c.ink, maxLines = 1, minSize = 16.sp)
            Txt(stringResource(tagRes), size = 14.sp, weight = FontWeight.Medium, color = if (selected) c.ink else c.soft, maxLines = 2, minSize = 12.sp)
        }
    }
}

/**
 * Bespoke brushed-steel silhouette of each Ninja Luxe Café tier:
 *  - ES501 Essential: sleeker compact footprint, warm espresso steam wisps
 *  - ES601 Premier: standard steel body + milk jug + icy-cyan Cold Brew accent pulse
 *  - ES701 Pro: flagship body + animated side-lever tamper + dedicated hot water spout + XL jug
 */
@Composable
private fun NinjaMachineArt(
    model: MachineModel,
    selected: Boolean,
    phase: State<Float>,
    leverPull: Float,
    modifier: Modifier,
) {
    val c = LocalLuxe.current
    // As big as the box allows either way, in its middle: beside the words it is narrower than tall.
    Canvas(modifier.graphicsLayer { translationY = (size.height - minOf(size.height, size.width * .95f)) / 2 }) {
        val h = minOf(size.height, size.width * .95f).coerceAtLeast(60f)
        val cx = size.width / 2f
        val breath = .5f + .5f * sin(2f * PI.toFloat() * phase.value)

        // Subtle spotlight behind the selected machine.
        if (selected) {
            drawCircle(
                Brush.radialGradient(
                    listOf(c.acc.copy(alpha = .24f + .10f * breath), Color.Transparent),
                    Offset(cx, h * .55f),
                    h * .65f,
                ),
                h * .65f,
                Offset(cx, h * .55f),
            )
        }

        val bodyW = h * when (model) {
            MachineModel.ES301, MachineModel.ES351, MachineModel.ES352 -> .78f
            MachineModel.ES501 -> .84f
            MachineModel.ES601 -> .98f
            MachineModel.ES701 -> 1.04f
        }
        val bodyH = h * .76f
        val left = cx - bodyW / 2f
        val top = h * .18f
        val bottom = top + bodyH
        val steelBrush = Brush.horizontalGradient(
            0f to Color(0xFF474E56),
            .20f to Color(0xFFB5BDC5),
            .42f to Color(0xFF7B838B),
            .65f to Color(0xFFD7DDE3),
            .85f to Color(0xFF7F8790),
            1f to Color(0xFF454C54),
            startX = left,
            endX = left + bodyW,
        )

        // 1. Bean hopper on top left (smoked glass + bean silhouette).
        val hopW = bodyW * .34f
        val hopH = h * .17f
        val hopX = left + bodyW * .09f
        val hopY = top - hopH + 2f
        drawRoundRect(
            Brush.verticalGradient(listOf(Color(0xFF2B231D), Color(0xFF171310)), hopY, hopY + hopH),
            Offset(hopX, hopY), Size(hopW, hopH), CornerRadius(5f, 5f),
        )
        drawRoundRect(
            Color(0xFF8B939B).copy(alpha = .45f),
            Offset(hopX, hopY), Size(hopW, hopH), CornerRadius(5f, 5f), style = Stroke(1.3f),
        )
        // Hopper lid rim
        drawRoundRect(Color(0xFF1B1E22), Offset(hopX - 2f, hopY - 2f), Size(hopW + 4f, 4f), CornerRadius(2f, 2f))

        // 2. Main brushed-steel chassis
        drawRoundRect(steelBrush, Offset(left, top), Size(bodyW, bodyH), CornerRadius(8f, 8f))
        drawRoundRect(
            Color.White.copy(alpha = if (selected) .32f else .14f),
            Offset(left, top), Size(bodyW, bodyH), CornerRadius(8f, 8f), style = Stroke(1.3f),
        )

        // 3. Dark glass upper control fascia + glowing LCD + center dial
        val panelH = bodyH * .33f
        drawRoundRect(
            Color(0xFF111417),
            Offset(left + 4f, top + 4f), Size(bodyW - 8f, panelH), CornerRadius(5f, 5f),
        )
        // Glowing LCD pill (left side of fascia)
        val lcdColor = if (selected) c.acc else Color(0xFF6D7680)
        drawRoundRect(
            lcdColor.copy(alpha = if (selected) .85f else .45f),
            Offset(left + bodyW * .12f, top + panelH * .38f),
            Size(bodyW * .22f, panelH * .30f),
            CornerRadius(2.5f, 2.5f),
        )
        // Center chrome control dial
        val dialCenter = Offset(cx, top + 4f + panelH * .54f)
        val dialR = panelH * .30f
        drawCircle(Color(0xFF2A2F35), dialR, dialCenter)
        drawCircle(if (selected) c.acc else Color(0xFFB5BDC5), dialR, dialCenter, style = Stroke(2f))
        drawCircle(Color(0xFFE5EAF0), dialR * .35f, dialCenter)

        // Cold Brew icy-blue shimmer indicator on Premier & Pro
        if (model == MachineModel.ES601 || model == MachineModel.ES701) {
            val iceAlpha = if (selected) (.55f + .45f * breath) else .30f
            drawCircle(
                Color(0xFF6EC6FF).copy(alpha = iceAlpha),
                dialR * .28f,
                Offset(left + bodyW * .78f, top + 4f + panelH * .52f),
            )
        }

        // 4. Recessed brew bay + drip tray
        val bayTop = top + panelH + 6f
        val bayH = bodyH - panelH - 15f
        drawRoundRect(
            Color(0xFF16191D),
            Offset(left + 6f, bayTop), Size(bodyW - 12f, bayH), CornerRadius(4f, 4f),
        )
        // Portafilter group + handle sticking forward/left
        val grpX = cx - bodyW * .04f
        drawRoundRect(Color(0xFF343A40), Offset(grpX - bodyW * .12f, bayTop + 2f), Size(bodyW * .24f, bayH * .20f), CornerRadius(3f, 3f))
        drawLine(
            Color(0xFF23272B),
            Offset(grpX, bayTop + bayH * .14f),
            Offset(grpX - bodyW * .20f, bayTop + bayH * .28f),
            strokeWidth = 4f, cap = StrokeCap.Round,
        )

        // Espresso cup + animated rising steam wisps
        val cupW = bodyW * .20f
        val cupH = bayH * .32f
        val cupX = grpX - cupW / 2f
        val cupY = bayTop + bayH - cupH - 2f
        drawRoundRect(Color(0xFFE8E2D8), Offset(cupX, cupY), Size(cupW, cupH), CornerRadius(3f, 3f))
        drawRect(Color(0xFF5C3A21), Offset(cupX + 2f, cupY + 1.5f), Size(cupW - 4f, 3f))

        if (selected) {
            // Animated warm steam / crema pour line
            val steamShift = (phase.value * 8f) % 8f
            val steamAlpha = (.55f * (1f - steamShift / 8f)).coerceIn(0f, .6f)
            drawLine(
                c.acc.copy(alpha = steamAlpha),
                Offset(grpX, bayTop + bayH * .24f),
                Offset(grpX, cupY - 1f),
                strokeWidth = 2f, cap = StrokeCap.Round,
            )
            for (s in -1..1 step 2) {
                drawLine(
                    Color.White.copy(alpha = steamAlpha * .7f),
                    Offset(grpX + s * 5f, cupY - 3f - steamShift * .5f),
                    Offset(grpX + s * 6f, cupY - 10f - steamShift * .5f),
                    strokeWidth = 1.4f, cap = StrokeCap.Round,
                )
            }
        }

        // 5. Steam wand + Milk Jug (right side)
        val wandX = left + bodyW * .80f
        drawLine(
            Color(0xFFC8D0D8),
            Offset(wandX, bayTop + 4f),
            Offset(wandX + 2f, bayTop + bayH * .58f),
            strokeWidth = 2.4f, cap = StrokeCap.Round,
        )
        if (model != MachineModel.ES501) {
            val jugH = bayH * (if (model == MachineModel.ES701) .64f else .48f)
            val jugW = bodyW * (if (model == MachineModel.ES701) .23f else .19f)
            val jugX = left + bodyW * .71f
            val jugY = bayTop + bayH - jugH - 2f
            drawRoundRect(
                Brush.horizontalGradient(listOf(Color(0xFF8B949D), Color(0xFFE5EAEF), Color(0xFF6B737C)), jugX, jugX + jugW),
                Offset(jugX, jugY), Size(jugW, jugH), CornerRadius(3f, 3f),
            )
        }

        // 6. Pro ES701 Signature: Dedicated hot water spout + ANIMATED Integrated Side-Lever Tamper!
        if (model == MachineModel.ES701) {
            // Hot water indicator dot in bay
            drawCircle(
                Color(0xFFFF9248).copy(alpha = if (selected) .9f else .4f),
                2.5f,
                Offset(left + bodyW * .24f, bayTop + bayH * .15f),
            )
            // Integrated mechanical tamper lever on the left outer edge, pivoting smoothly on selection!
            val pivot = Offset(left + 1f, top + bodyH * .44f)
            val swing = -22f + 46f * leverPull + if (selected) 6f * sin(2f * PI.toFloat() * phase.value) else 0f
            rotate(degrees = swing, pivot = pivot) {
                drawLine(
                    Color(0xFFD5DCE3),
                    pivot,
                    Offset(pivot.x - bodyW * .16f, pivot.y + bodyH * .22f),
                    strokeWidth = 4.2f,
                    cap = StrokeCap.Round,
                )
                drawCircle(
                    if (selected) c.acc else Color(0xFF9EA6AE),
                    4.5f,
                    Offset(pivot.x - bodyW * .16f, pivot.y + bodyH * .22f),
                )
            }
        }

        // Stainless drip tray lip at bottom
        drawRoundRect(
            Color(0xFF22262B),
            Offset(left + 2f, bottom - 8f), Size(bodyW - 4f, 8f), CornerRadius(3f, 3f),
        )
        drawLine(
            Color.White.copy(alpha = .28f),
            Offset(left + 6f, bottom - 8f), Offset(left + bodyW - 6f, bottom - 8f),
            strokeWidth = 1.2f,
        )
    }
}

/** In the hand or by the machine: the one thing that makes two different apps of this one. */
@Composable
private fun StepPlace(now: String?, onBack: () -> Unit, onPick: (String) -> Unit) {
    val c = LocalLuxe.current
    val portrait = LocalPortrait.current
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        H(stringResource(R.string.wel_place_title), if (portrait) 28.sp else 24.sp)
        val cards: @Composable (Modifier) -> Unit = { box ->
            listOf(Triple(AppPrefs.HAND, R.string.wel_hand, R.string.wel_hand_body), Triple(AppPrefs.DOCK, R.string.wel_dock, R.string.wel_dock_body)).forEach { (id, title, body) ->
                val shape = RoundedCornerShape(24.dp)
                val words: @Composable (Modifier) -> Unit = { m ->
                    Column(m, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        H(stringResource(title), if (portrait) 20.sp else 18.sp)
                        Txt(stringResource(body) + if (id == AppPrefs.DOCK) " " + stringResource(R.string.wel_dock_link) else "", size = 16.sp, lineHeight = 21.sp, color = c.soft, maxLines = 9, minSize = 14.sp)
                    }
                }
                val card = box.press { onPick(id) }.glass(shape).pickRim(now == id, shape)
                if (portrait) Column(card.padding(horizontal = 18.dp, vertical = 14.dp), Arrangement.spacedBy(12.dp, Alignment.Bottom)) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) { PlaceArt(id) }
                    words(Modifier)
                } else Row(card.padding(horizontal = 16.dp, vertical = 12.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                    Box(Modifier.weight(.33f).fillMaxHeight(), contentAlignment = Alignment.Center) { PlaceArt(id) }
                    words(Modifier.weight(.67f))
                }
            }
        }
        if (portrait) Column(Modifier.weight(1f), Arrangement.spacedBy(14.dp)) { cards(Modifier.weight(1f).fillMaxWidth()) }
        else Row(Modifier.weight(1f), Arrangement.spacedBy(14.dp)) { cards(Modifier.weight(1f).fillMaxHeight()) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            BackLink(onBack)
            Txt(stringResource(R.string.wel_later), size = 14.sp, color = c.mute)
        }
    }
}

/** The bars are the picture: still until the microphone is on, then they move with the room. */
@Composable
private fun StepMic(onBack: () -> Unit, onDone: () -> Unit) {
    val c = LocalLuxe.current
    val granted = LocalMicGranted.current
    val request = LocalRequestMic.current
    val portrait = LocalPortrait.current
    val ctx = LocalContext.current
    val amber = Tone.now.amber
    var v by remember { mutableFloatStateOf(if (ClipView.ON_JVM) 9f else 0f) }
    var wave by remember { mutableFloatStateOf(0f) }
    if (granted && !ClipView.ON_JVM) LaunchedEffect(Unit) {
        val room = Loudness()
        // Nothing is kept: it only moves the bars.
        val ear = PumpProbe(ctx.cacheDir, prefix = "room", event = "room", detector = { room }) { _, _ -> }
        withContext(Dispatchers.IO) { ear.start(keep = false) }
        try { while (true) { v = room.over; wave += .33f; delay(100) } } finally { withContext(NonCancellable + Dispatchers.IO) { ear.stop() } }
    }
    val bars: @Composable (Modifier) -> Unit = { m ->
        Row(m, Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
            listOf(.5f, .8f, 1f, .65f, .9f, .55f, .35f).forEachIndexed { i, k ->
                val h by animateFloatAsState(if (granted) (.16f + .07f * (1 + sin(wave + i * 1.7f)) + v / 30f * k).coerceAtMost(1f) else .16f + k * .3f, tween(110), label = "bar")
                Box(Modifier.width(18.dp).fillMaxHeight(h).clip(RoundedCornerShape(9.dp)).background(if (granted) amber else c.mute))
            }
        }
    }
    val words: @Composable () -> Unit = {
        H(stringResource(R.string.wel_mic_title), if (portrait) 28.sp else 24.sp, maxLines = 3)
        listOf(Icons.Arrow to R.string.wel_mic_grind, Icons.Clock to R.string.wel_mic_pump, Icons.Lock to R.string.wel_mic_private).forEach { (icon, line) ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LuxeIcon(icon, 18.dp, c.ink, Modifier.padding(top = 2.dp))
                Txt(stringResource(line), size = 16.sp, lineHeight = 22.sp, color = c.soft)
            }
        }
        if (granted) Txt(stringResource(R.string.wel_mic_try), size = 16.sp, weight = FontWeight.SemiBold, color = amber)
    }
    val acts: @Composable () -> Unit = {
        if (granted) BackNext(stringResource(R.string.wel_go), onBack, onDone)
        else if (portrait) Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BackNext(stringResource(R.string.wel_mic_on), onBack, request)
            LinkAction(stringResource(R.string.wel_mic_skip), arrow = false, onClick = onDone)
        } else Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            BackNext(stringResource(R.string.wel_mic_on), onBack, request, Modifier.weight(1f))
            LinkAction(stringResource(R.string.wel_mic_skip), arrow = false, onClick = onDone)
        }
    }
    if (portrait) Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { bars(Modifier.heightIn(max = 230.dp).fillMaxHeight()) }
        words()
        acts()
    } else Row(Modifier.fillMaxSize(), Arrangement.spacedBy(28.dp), Alignment.CenterVertically) {
        bars(Modifier.weight(.38f).height(180.dp))
        Column(Modifier.weight(.62f), verticalArrangement = Arrangement.spacedBy(12.dp)) { words(); Spacer(Modifier.height(4.dp)); acts() }
    }
}

/** "Guide photos 1 of 2", then "Guide photos ready"; on failure, that they will be fetched later. */
@Composable
fun PhotoProgress(vm: LuxeViewModel, modifier: Modifier = Modifier) {
    val c = LocalLuxe.current
    val st by vm.photos.status.collectAsState()
    if (st.total == 0) return
    val text = when {
        st.complete -> stringResource(R.string.photos_ready)
        st.running -> stringResource(R.string.photos_progress, st.done, st.total)
        else -> stringResource(R.string.photos_later)
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(64.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(c.track)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(st.done.toFloat() / st.total).clip(RoundedCornerShape(2.dp)).background(c.fill))
        }
        Txt(text, size = 14.sp, color = if (st.complete) c.acc else c.soft, maxLines = 1)
    }
}
