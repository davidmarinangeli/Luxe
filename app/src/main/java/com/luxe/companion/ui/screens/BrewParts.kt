package com.luxe.companion.ui.screens

import android.os.SystemClock
import com.luxe.companion.data.machine.AppPrefs
import com.luxe.companion.data.machine.MachineProfile
import com.luxe.companion.ui.theme.LocalAppLocale
import com.luxe.companion.ui.theme.LocalMicGranted
import com.luxe.companion.ui.theme.LocalRequestMic
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.machine.Basket
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.DrinkKind
import com.luxe.companion.data.machine.Strength
import com.luxe.companion.ui.components.EarRow
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.Icons

private const val CLIP_W = 600f
private const val CLIP_H = 480f

/** The drink's name as the machine's ESPRESSO menu shows it on the display. */
internal fun menuWord(drink: Drink) = when {
    drink.id.startsWith("ristretto_") -> R.string.menu_ristretto
    drink.id.startsWith("lungo_") -> R.string.menu_lungo
    drink.kind == DrinkKind.AMERICANO -> R.string.menu_americano
    drink.kind == DrinkKind.COLD_PRESSED -> R.string.menu_cold_pressed
    else -> R.string.menu_espresso
}

@Composable
internal fun brewSteps(drink: Drink, strength: Strength, mine: Int, rec: Int?, profile: MachineProfile, changedFrom: Strength? = null): List<Pair<String, String>> {
    val basket = drink.basket ?: Basket.DOUBLE
    val grindDetail = if (rec == null || rec == mine) {
        stringResource(R.string.step_grind_detail, mine)
    } else {
        stringResource(R.string.step_grind_detail_own, mine, rec)
    }
    val tampDetail = when {
        profile.hasIntegratedTamper -> stringResource(R.string.step_tamp_detail_pro)
        basket == Basket.LUXE -> stringResource(R.string.step_tamp_detail_quad)
        else -> stringResource(R.string.step_tamp_detail)
    }
    val basketDetail = stringResource(
        if (profile.hasIntegratedTamper) R.string.step_basket_detail_pro else R.string.step_basket_detail,
    )
    return listOf(
        stringResource(R.string.step_basket_title, stringResource(basket.nameRes)) to basketDetail,
        stringResource(R.string.step_grind_title, mine) to grindDetail,
        stringResource(R.string.step_tamp_title) to tampDetail,
        stringResource(R.string.step_lock_title) to stringResource(R.string.step_lock_detail),
        // The machine keeps the last drink chosen: a leftover americano would pour 122 ml of water.
        stringResource(R.string.step_select_title, stringResource(menuWord(drink))) to
            stringResource(R.string.step_select_detail, stringResource(menuWord(drink))),
        if (changedFrom != null) {
            stringResource(R.string.step_brew_title_changed, strength.glyph) to stringResource(R.string.step_brew_detail_changed, strength.glyph, changedFrom.glyph)
        } else {
            stringResource(R.string.step_brew_title) to stringResource(R.string.step_brew_detail, strength.glyph)
        },
    )
}

private const val RUN_UP_MS = 1500.0

/**
 * The time to show for something heard only after a second or two: it starts at 0 and reaches the real time 1.5 s later
 * (issue #24: a count that begins at 2 looks late). Twin: `runUp` in ears.tsx.
 */
internal fun runUp(now: Long, startedAt: Long, shownAt: Long): Double =
    (now - startedAt).coerceAtLeast(0) * ((now - shownAt) / RUN_UP_MS).coerceIn(0.0, 1.0)

/** The grind step's ear: listening, grinding with seconds, or a quiet mic-permission prompt. */
@Composable
internal fun GrindEar(vm: LuxeViewModel) {
    val micGranted = LocalMicGranted.current
    val requestMic = LocalRequestMic.current
    val settings by vm.settings.collectAsState()
    if (!micGranted) {
        if (AppPrefs.audioGrindOn(settings) || AppPrefs.audioBeepOn(settings)) {
            Ghost(stringResource(R.string.mic_enable_short), height = 38.dp, icon = Icons.Mic, onClick = requestMic)
        }
        return
    }
    if (!vm.grindListening) return
    val locale = LocalAppLocale.current
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(vm.grinding) {
        while (vm.grinding) {
            now = SystemClock.elapsedRealtime()
            delay(100)
        }
    }
    val on = vm.grinding
    EarRow(
        if (on) stringResource(R.string.grind_ear_on, String.format(locale, "%.1f", runUp(now, vm.grindStartedAt, vm.grindShownAt) / 1000.0))
        else stringResource(R.string.grind_ear_listening),
        level = vm::grindLevel,
    )
}

/** The brew step's microphone, the same row as the grinder's. */
@Composable
internal fun PumpEar(vm: LuxeViewModel) {
    val micGranted = LocalMicGranted.current
    val requestMic = LocalRequestMic.current
    val settings by vm.settings.collectAsState()
    if (!micGranted) {
        if (AppPrefs.audioPumpOn(settings)) {
            Ghost(stringResource(R.string.mic_enable_short), height = 38.dp, icon = Icons.Mic, onClick = requestMic)
        }
        return
    }
    if (!vm.pumpListening) return
    EarRow(stringResource(if (vm.pumpOn) R.string.pump_on else R.string.step_brew_listening), level = vm::pumpLevel)
}
