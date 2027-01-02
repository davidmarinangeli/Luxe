package com.luxe.companion.ui.screens

import com.luxe.companion.data.Tip
import com.luxe.companion.ui.components.tip
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.ui.components.LinkAction
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import com.luxe.companion.ui.components.Lab
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.luxe.companion.ui.components.fadeBottom
import com.luxe.companion.ui.components.RoundButton
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.LocalAppLocale
import com.luxe.companion.ui.theme.LocalLuxe
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.unit.Dp
import com.luxe.companion.data.TypedWeight
import com.luxe.companion.ui.components.RoundIcon
import java.text.DecimalFormatSymbols
import kotlin.math.abs

@Composable
internal fun sec(v: Double) = String.format(LocalAppLocale.current, "%.1f", v)

/**
 * The machine pours a preset volume by itself, so weighing is optional: a check of what the cup
 * really got, in grams (1 g is about 1 ml; crema weighs next to nothing). Compared with what this
 * machine usually pours for the drink once there are a few weighed shots, else with the preset.
 */
@Composable
internal fun YieldCard(vm: LuxeViewModel, target: Double?, usual: Double?, modifier: Modifier, onType: (Weight) -> Unit) {
    val c = LocalLuxe.current
    val open = vm.yieldTouched
    Column(
        modifier
            .fillMaxWidth()
            .glass(22.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Lab(stringResource(R.string.yield_label))
        // The words scroll (with a fade) when the card is short, so the button keeps its full height.
        AnimatedContent(open, Modifier.weight(1f).padding(vertical = 6.dp), transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(90)) }, label = "yield") { measuring ->
            if (!measuring) {
                Column(Modifier.fadeBottom(.8f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Txt(
                        when {
                            target == null -> stringResource(R.string.yield_no_target)
                            usual != null -> stringResource(R.string.yield_explain_usual, num(target), num(usual))
                            else -> stringResource(R.string.yield_explain, num(target))
                        },
                        size = 16.sp, lineHeight = 20.sp, color = c.soft,
                    )
                    Txt(stringResource(R.string.yield_how), size = 14.sp, lineHeight = 18.sp, color = c.mute)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        RoundButton("−", stringResource(R.string.yield_less), repeat = true) { vm.nudgeYield(-0.5) }
                        WeightField(R.string.yield_type, 3.dp, { onType(Weight.YIELD) }) {
                            H(sec(vm.yieldMl), 24.sp, tabular = true, maxLines = 1)
                            Txt(stringResource(R.string.g), Modifier.padding(bottom = 3.dp), size = 14.sp, color = c.mute)
                        }
                        RoundButton("+", stringResource(R.string.yield_more), repeat = true) { vm.nudgeYield(0.5) }
                    }
                    val ref = usual ?: target
                    val diff = ref?.let { vm.yieldMl - it }
                    val signed = diff?.let { (if (it > 0) "+" else "−") + num(abs(it)) } ?: ""
                    val text = when {
                        ref == null || diff == null -> stringResource(R.string.yield_no_target)
                        usual != null && abs(diff) < 0.01 -> stringResource(R.string.yield_on_usual, num(usual))
                        usual != null -> stringResource(R.string.yield_diff_usual, signed, num(usual))
                        abs(diff) < 0.01 -> stringResource(R.string.yield_on_target, num(ref))
                        else -> stringResource(R.string.yield_diff, signed, num(ref))
                    }
                    // The weighed dose (portafilter tared empty, weighed after grinding) turns the yield into a ratio.
                    if (vm.doseTouched) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            RoundButton("−", stringResource(R.string.dose_less), repeat = true) { vm.nudgeDose(-0.1) }
                            WeightField(R.string.dose_type, 6.dp, { onType(Weight.DOSE) }) {
                                Txt(stringResource(R.string.dose_label), Modifier.padding(bottom = 2.dp), size = 14.sp, color = c.mute)
                                H(num(vm.doseG), 20.sp, tabular = true, maxLines = 1)
                                Txt(stringResource(R.string.g), Modifier.padding(bottom = 2.dp), size = 14.sp, color = c.mute)
                            }
                            RoundButton("+", stringResource(R.string.dose_more), repeat = true) { vm.nudgeDose(0.1) }
                        }
                        val ratio = if (vm.doseG > 0) String.format(LocalAppLocale.current, "%.1f", vm.yieldMl / vm.doseG) else "—"
                        Txt(
                            stringResource(R.string.dose_ratio, num(vm.doseG), num(vm.yieldMl), ratio),
                            Modifier.fillMaxWidth(), size = 14.sp, lineHeight = 18.sp, color = c.soft, align = TextAlign.Center,
                        )
                    } else {
                        Txt(text, Modifier.fillMaxWidth(), size = 14.sp, lineHeight = 18.sp, color = c.soft, align = TextAlign.Center)
                        LinkAction(stringResource(R.string.dose_add), Modifier.align(Alignment.CenterHorizontally)) { vm.touchDose() }
                    }
                }
            }
        }
        if (!open) Ghost(stringResource(R.string.yield_measured), Modifier.fillMaxWidth().tip(Tip.SCALE), height = 46.dp, icon = Icons.Scale) { vm.touchYield() }
    }
}

/** What the keypad is typing. */
internal enum class Weight { YIELD, DOSE }

/** The weight between − and +, in a well so it reads as a field: a tap opens the keypad. */
@Composable
private fun WeightField(description: Int, gap: Dp, onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(14.dp)
    val label = stringResource(description)
    Row(
        Modifier
            .press(onClick = onClick)
            .semantics { contentDescription = label }
            .height(44.dp)
            .clip(shape)
            .background(c.well)
            .border(1.dp, c.line, shape)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalAlignment = Alignment.CenterVertically,
    ) { Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.Bottom, content = content) }
}

/**
 * Types a weight (r/NinjaLuxeCafe, 2026-12-23: the arrows are slow when the cup is far from the usual). Our own keys, as the
 * system keyboard would cover the shot on the dock's low screen. The value on the card shows dimmed until the first key.
 */
@Composable
internal fun WeightPad(what: Weight, current: Double, modifier: Modifier, onClose: () -> Unit, onSave: (Double) -> Unit) {
    val c = LocalLuxe.current
    var text by rememberSaveable { mutableStateOf("") }
    val separator = DecimalFormatSymbols.getInstance(LocalAppLocale.current).decimalSeparator
    val grams = TypedWeight.grams(text)
    BackHandler(onBack = onClose)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundIcon(Icons.Back, stringResource(R.string.rc_back), onClick = onClose)
            Row(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(14.dp)).background(c.well)
                    .border(1.5.dp, c.acc, RoundedCornerShape(14.dp)).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Txt(if (what == Weight.DOSE) stringResource(R.string.dose_label) else "", Modifier.weight(1f), size = 14.sp, color = c.mute, maxLines = 1, minSize = 11.sp)
                H(if (text.isEmpty()) sec(current) else text.replace(TypedWeight.SEPARATOR, separator), 24.sp, color = if (text.isEmpty()) c.mute else c.ink, tabular = true, maxLines = 1)
                Txt(stringResource(R.string.g), size = 14.sp, color = c.mute)
            }
        }
        val delete = stringResource(R.string.key_delete)
        listOf("123", "456", "789", "${TypedWeight.SEPARATOR}0${TypedWeight.DELETE}").forEach { row ->
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { k ->
                    Box(
                        Modifier.weight(1f).fillMaxHeight().press { text = TypedWeight.press(text, k) }.glass(14.dp)
                            .then(if (k == TypedWeight.DELETE) Modifier.semantics { contentDescription = delete } else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        H(when (k) { TypedWeight.DELETE -> "⌫"; TypedWeight.SEPARATOR -> separator.toString(); else -> k.toString() }, 24.sp, tabular = true, maxLines = 1)
                    }
                }
            }
        }
        if (grams != null) Cta(stringResource(R.string.inv_note_save), Modifier.fillMaxWidth()) { onSave(grams) }
        else Cta(stringResource(R.string.inv_note_save), Modifier.fillMaxWidth(), enabled = false) {}
    }
}
