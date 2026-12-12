package com.luxe.companion.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.GEMINI_KEY
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.machine.AppPrefs
import com.luxe.companion.data.machine.MachineModel
import com.luxe.companion.data.machine.MachineRegion
import com.luxe.companion.ui.components.BackNext
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.QrCode
import com.luxe.companion.ui.components.Segmented
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.DmSans
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LocalMachineProfile
import com.luxe.companion.ui.theme.LocalMicGranted
import com.luxe.companion.ui.theme.LocalRequestMic

/**
 * 4-step first-launch wizard: Language → Ninja Luxe model & region → Mic permission → Optional Gemini key.
 * Runs in landscape with zero clutter; switches language and machine profile live.
 */
@Composable
fun OnboardingScreen(vm: LuxeViewModel, onFinished: () -> Unit) {
    val c = LocalLuxe.current
    val settings by vm.settings.collectAsState()
    val profile = LocalMachineProfile.current
    val micGranted = LocalMicGranted.current
    val requestMic = LocalRequestMic.current

    var step by rememberSaveable { mutableIntStateOf(0) }
    val savedKey = settings[GEMINI_KEY].orEmpty()
    var apiKey by rememberSaveable(savedKey) { mutableStateOf(savedKey) }
    val total = 4

    fun finish() {
        val trimmed = apiKey.trim()
        if (trimmed.isNotEmpty()) vm.put(GEMINI_KEY, trimmed)
        vm.put(AppPrefs.ONBOARDING_DONE, "1")
        onFinished()
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        /* ----- top bar: brand + step progress ----- */
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Lab(stringResource(R.string.onb_eyebrow) + " · " + stringResource(R.string.onb_step_of, step + 1, total), color = c.acc)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (i in 0 until total) {
                    Box(
                        Modifier
                            .width(if (i == step) 32.dp else 14.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (i <= step) c.fill else c.track),
                    )
                }
            }
        }

        /* ----- step body ----- */
        AnimatedContent(
            step,
            Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
            label = "onb",
        ) { s ->
            when (s) {
                0 -> StepLanguage(
                    current = AppPrefs.effectiveLang(settings),
                    onPick = { vm.put(AppPrefs.LANG, it) },
                )
                1 -> StepMachine(
                    model = profile.model,
                    region = profile.region,
                    singleOverride = settings[AppPrefs.SINGLE_BASKET],
                    onModel = { vm.put(AppPrefs.MODEL, it.id) },
                    onRegion = { vm.put(AppPrefs.REGION, it.id) },
                    onToggleSingle = {
                        val next = if (profile.hasSingleBasket) "off" else "on"
                        vm.put(AppPrefs.SINGLE_BASKET, next)
                    },
                )
                2 -> StepMic(micGranted, requestMic)
                else -> StepAi(vm, apiKey, hasKey = savedKey.isNotBlank()) { apiKey = it }
            }
        }

        /* ----- footer actions ----- */
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (step) {
                0 -> Cta(stringResource(R.string.ob_next), Modifier.width(220.dp)) { step = 1 }
                1 -> BackNext(stringResource(R.string.ob_next), onBack = { step = 0 }, onNext = { step = 2 })
                2 -> {
                    Ghost(stringResource(R.string.ob_back), height = 48.dp, onClick = { step = 1 })
                    Spacer(Modifier.weight(1f))
                    if (!micGranted) {
                        Ghost(stringResource(R.string.onb_mic_skip), height = 48.dp, onClick = { step = 3 })
                    }
                    Cta(stringResource(R.string.ob_next), Modifier.width(200.dp)) { step = 3 }
                }
                else -> {
                    Ghost(stringResource(R.string.ob_back), height = 48.dp, onClick = { step = 2 })
                    Spacer(Modifier.weight(1f))
                    if (apiKey.isBlank()) {
                        Cta(stringResource(R.string.onb_ai_skip), Modifier.width(240.dp)) { finish() }
                    } else {
                        Cta(stringResource(R.string.onb_ai_done), Modifier.width(240.dp)) { finish() }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepLanguage(current: String, onPick: (String) -> Unit) {
    val c = LocalLuxe.current
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)) {
        H(stringResource(R.string.onb_lang_title), 28.sp)
        Txt(stringResource(R.string.onb_lang_body), size = 16.sp, color = c.soft, lineHeight = 22.sp)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LangCard("English", "Default · EN", selected = current == "en", Modifier.weight(1f)) { onPick("en") }
            LangCard("Italiano", "IT · Espresso originale", selected = current == "it", Modifier.weight(1f)) { onPick("it") }
        }
    }
}

@Composable
private fun LangCard(title: String, sub: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier
            .height(92.dp)
            .glass(shape)
            .then(if (selected) Modifier.border(2.dp, c.acc, shape) else Modifier)
            .press(onClick = onClick)
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            H(title, 22.sp, color = if (selected) c.acc else c.ink)
            Txt(sub, size = 14.sp, color = c.soft)
        }
        if (selected) {
            Box(Modifier.size(32.dp).clip(CircleShape).background(c.fill), contentAlignment = Alignment.Center) {
                LuxeIcon(Icons.Check, 18.dp, c.onFill)
            }
        }
    }
}

@Composable
private fun StepMachine(
    model: MachineModel,
    region: MachineRegion,
    singleOverride: String?,
    onModel: (MachineModel) -> Unit,
    onRegion: (MachineRegion) -> Unit,
    onToggleSingle: () -> Unit,
) {
    val c = LocalLuxe.current
    val profile = LocalMachineProfile.current
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        H(stringResource(R.string.onb_machine_title), 24.sp)
        Txt(stringResource(R.string.onb_machine_body), size = 14.sp, color = c.soft, lineHeight = 19.sp)
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MachineModel.entries.forEach { m ->
                val selected = m == model
                val shape = RoundedCornerShape(20.dp)
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .glass(shape)
                        .then(if (selected) Modifier.border(2.dp, c.acc, shape) else Modifier)
                        .press { onModel(m) }
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Lab(m.code, color = if (selected) c.acc else c.mute)
                        if (selected) {
                            Box(Modifier.size(22.dp).clip(CircleShape).background(c.fill), contentAlignment = Alignment.Center) {
                                LuxeIcon(Icons.Check, 13.dp, c.onFill)
                            }
                        }
                    }
                    H(stringResource(m.shortRes), 20.sp, color = if (selected) c.acc else c.ink, maxLines = 1)
                    Txt(stringResource(m.summaryRes), size = 13.sp, color = c.soft, lineHeight = 17.sp, maxLines = 3)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Lab(stringResource(R.string.onb_region_label))
            Segmented(
                MachineRegion.entries.map { stringResource(it.labelRes) },
                MachineRegion.entries.indexOf(region),
                Modifier.weight(1f),
                fill = true,
            ) { onRegion(MachineRegion.entries[it]) }
            // Show optional Single basket chip when the default for this model/region omits it (or user overrode it).
            if (model == MachineModel.ES501 || (model == MachineModel.ES601 && region == MachineRegion.US_CA) || singleOverride != null) {
                val has = profile.hasSingleBasket
                val chipShape = RoundedCornerShape(18.dp)
                Row(
                    Modifier
                        .height(40.dp)
                        .clip(chipShape)
                        .background(if (has) c.inv else c.chip)
                        .border(1.dp, if (has) c.inv else c.edge, chipShape)
                        .press(onClick = onToggleSingle)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (has) LuxeIcon(Icons.Check, 15.dp, c.acc)
                    Txt(stringResource(R.string.onb_single_basket), size = 13.sp, weight = FontWeight.SemiBold, color = if (has) c.onInv else c.soft, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun StepMic(granted: Boolean, onRequest: () -> Unit) {
    val c = LocalLuxe.current
    Row(
        Modifier.fillMaxSize().glass(24.dp).padding(24.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(92.dp).clip(CircleShape).background(if (granted) c.fill else c.chip)
                .border(1.5.dp, if (granted) c.fill else c.acc.copy(alpha = .5f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            LuxeIcon(if (granted) Icons.Check else Icons.Mic, 40.dp, if (granted) c.onFill else c.acc)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            H(stringResource(R.string.onb_mic_title), 24.sp)
            Txt(stringResource(R.string.onb_mic_body), size = 15.sp, color = c.soft, lineHeight = 21.sp)
            Spacer(Modifier.height(4.dp))
            if (granted) {
                Txt(stringResource(R.string.onb_mic_granted), size = 16.sp, weight = FontWeight.Bold, color = c.acc)
            } else {
                Ghost(stringResource(R.string.onb_mic_grant), height = 46.dp, icon = Icons.Mic, onClick = onRequest)
            }
        }
    }
}

@Composable
private fun StepAi(vm: LuxeViewModel, apiKey: String, hasKey: Boolean, onKey: (String) -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(14.dp)
    var qrUrl by remember { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) {
        vm.startPuckServer()
        qrUrl = vm.keyQrUrl()
        onDispose { vm.stopPuckServer() }
    }
    Row(
        Modifier.fillMaxSize().glass(24.dp).padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier.width(164.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (qrUrl != null) {
                QrCode(qrUrl!!, 132.dp)
                Txt(stringResource(R.string.set_ai_qr_title), size = 13.sp, weight = FontWeight.SemiBold, color = c.acc)
            } else {
                Txt(stringResource(R.string.set_ai_qr_nowifi), size = 13.sp, color = c.mute)
            }
        }
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            H(stringResource(R.string.onb_ai_title), 22.sp)
            Txt(stringResource(R.string.onb_ai_body), size = 14.sp, color = c.soft, lineHeight = 19.sp)
            if (hasKey) {
                Txt(stringResource(R.string.set_ai_key_set), size = 15.sp, weight = FontWeight.Bold, color = c.acc)
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(shape)
                    .background(c.chip)
                    .border(1.dp, c.edge, shape)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (apiKey.isEmpty()) {
                    Txt(stringResource(R.string.onb_ai_placeholder), size = 14.sp, color = c.mute)
                }
                BasicTextField(
                    value = apiKey,
                    onValueChange = onKey,
                    singleLine = true,
                    textStyle = TextStyle(color = c.ink, fontSize = 14.sp, fontFamily = DmSans),
                    cursorBrush = SolidColor(c.acc),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
