package com.luxe.companion.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.DrinkKind
import com.luxe.companion.data.machine.Froth
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.MyDrink
import com.luxe.companion.data.machine.MyDrinks
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.ui.components.DimReason
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.LinkAction
import com.luxe.companion.ui.components.Pill
import com.luxe.companion.ui.components.RoundButton
import com.luxe.companion.ui.components.StagedGlass
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.fadeBottom
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.myGlass
import com.luxe.companion.ui.theme.DmSans
import com.luxe.companion.ui.theme.Jakarta
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LocalMachineProfile

/** The coffee part of the editor: a kind, then a size. */
private enum class CoffeeKind(val prefix: String?, val res: Int) {
    NONE(null, R.string.my_coffee_none),
    ESPRESSO("espresso_", R.string.my_coffee_espresso),
    AMERICANO("americano_", R.string.my_coffee_americano),
    COLD_PRESSED("cold_pressed_", R.string.my_coffee_cold_pressed),
}

private val SIZES = listOf("single" to R.string.basket_single_short, "double" to R.string.basket_double_short, "quad" to R.string.basket_luxe_short)

/**
 * Write down a drink the way you like it (issue #1, 2026-12-14). Left: the glass as it will look, built from the
 * parts. Right: name, coffee, milk, ice, what goes in the cup first and the finishing touch; Save opens the drink's
 * steps. [start] prefills it (renders); otherwise [id] picks an existing drink, or null for a new one.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MyDrinkScreen(
    vm: LuxeViewModel,
    id: String?,
    onSaved: (String) -> Unit,
    onCancel: () -> Unit,
    onDeleted: () -> Unit,
    start: MyDrink? = null,
    /** Renders: open scrolled to the bottom of the form. */
    scrolledDown: Boolean = false,
) {
    val c = LocalLuxe.current
    val profile = LocalMachineProfile.current
    val focus = LocalFocusManager.current
    val existing = remember(id) { start ?: MyDrinks.find(id) }
    val fresh = remember { MyDrink(MyDrinks.newId(), "", MachineFacts.defaultDrink(profile).id) }
    var d by remember(id) { mutableStateOf(existing ?: fresh) }
    var askDelete by rememberSaveable { mutableStateOf(false) }

    val bases = MyDrinks.BASES.mapNotNull { MachineFacts.drink(it) }.filter { profile.supports(it) }
    val kind = CoffeeKind.entries.firstOrNull { k -> k.prefix != null && d.base?.startsWith(k.prefix) == true } ?: CoffeeKind.NONE
    val kinds = CoffeeKind.entries.filter { k -> k == CoffeeKind.NONE || bases.any { it.id.startsWith(k.prefix!!) } }
    val frothMax = profile.jugMaxMl
    val milkMax = if (d.froth == null) 400 else frothMax

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        /* ----- the drink as it will look ----- */
        val panel = RoundedCornerShape(26.dp)
        Column(
            Modifier.width(300.dp).fillMaxHeight().clip(panel).glass(panel).padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Lab(stringResource(if (existing == null) R.string.my_eyebrow_new else R.string.my_eyebrow_edit), color = c.acc)
            H(d.name.ifBlank { stringResource(R.string.my_name_placeholder) }, 26.sp, color = if (d.name.isBlank()) c.mute else c.ink, maxLines = 2, minSize = 20.sp)
            Txt(summary(d), size = 15.sp, color = c.soft, maxLines = 2, minSize = 13.sp)
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                if (d.base != null || d.hasMilk || d.inCup.isNotBlank()) {
                    val spec = myGlass(d)
                    val k = minOf((maxHeight.value - 40f) / spec.h, 210f / spec.outerW).coerceAtLeast(.5f)
                    val handleShift = if (spec.handle) (spec.outerW - spec.w) * k / 2f else 0f
                    StagedGlass(spec, k, spec.layers.map { 1f }, -1, Modifier.padding(bottom = 12.dp, end = (handleShift * 2).dp))
                } else {
                    Txt(stringResource(R.string.my_glass_empty), Modifier.padding(bottom = 40.dp), size = 15.sp, color = c.mute)
                }
            }
        }

        /* ----- the parts ----- */
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val scroll = rememberScrollState()
            if (scrolledDown) LaunchedEffect(scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }
            Column(
                Modifier.weight(1f).fillMaxWidth().then(if (scroll.canScrollForward) Modifier.fadeBottom(.86f) else Modifier)
                    .verticalScroll(scroll).padding(top = 4.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Field(stringResource(R.string.my_f_name)) {
                    TextInput(d.name, stringResource(R.string.my_name_hint), 20.sp, bold = true, max = 32) { d = d.copy(name = it) }
                }
                Field(stringResource(R.string.my_f_coffee)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        kinds.forEach { k ->
                            Pill(stringResource(k.res), on = k == kind) {
                                // Keep the size when switching kind, where that kind has it.
                                val size = d.base?.substringAfterLast('_')
                                d = d.copy(
                                    base = if (k == CoffeeKind.NONE) null
                                    else bases.firstOrNull { it.id == k.prefix + size }?.id ?: bases.first { it.id.startsWith(k.prefix!!) }.id,
                                )
                            }
                        }
                    }
                    if (kind != CoffeeKind.NONE) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            SIZES.forEach { (size, res) ->
                                val b = bases.firstOrNull { it.id == kind.prefix + size }
                                if (b != null) Pill(stringResource(res), on = d.base == b.id) { d = d.copy(base = b.id) }
                            }
                            d.base?.let { MachineFacts.drink(it) }?.let { b ->
                                Txt(baseSpec(b), Modifier.padding(start = 6.dp), size = 14.sp, color = c.mute, maxLines = 1, minSize = 12.sp)
                            }
                        }
                    }
                }
                Field(stringResource(R.string.my_f_milk)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill(stringResource(R.string.my_milk_none), on = !d.hasMilk) { d = d.copy(milkMl = 0, froth = null) }
                        Pill(stringResource(R.string.my_milk_cold), on = d.hasMilk && d.froth == null) {
                            d = d.copy(milkMl = if (d.hasMilk) d.milkMl else 150, froth = null)
                        }
                        Froth.entries.filter { it in profile.frothPresets }.forEach { f ->
                            Pill(stringResource(f.nameRes).replaceFirstChar { it.uppercase() }, on = d.hasMilk && d.froth == f) {
                                d = d.copy(milkMl = (if (d.hasMilk) d.milkMl else 120).coerceAtMost(frothMax), froth = f)
                            }
                        }
                    }
                    if (d.hasMilk) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            RoundButton("−", stringResource(R.string.my_less_milk), repeat = true) { d = d.copy(milkMl = (d.milkMl - 10).coerceAtLeast(20)) }
                            H(stringResource(R.string.value_ml, d.milkMl.toString()), 22.sp, Modifier.width(84.dp), tabular = true, maxLines = 1)
                            RoundButton("+", stringResource(R.string.my_more_milk), repeat = true) { d = d.copy(milkMl = (d.milkMl + 10).coerceAtMost(milkMax)) }
                            Txt(
                                if (d.froth == null) stringResource(R.string.my_milk_cold_note)
                                else stringResource(R.string.my_milk_jug_note, profile.jugMinMl, frothMax),
                                Modifier.weight(1f), size = 14.sp, color = c.mute, maxLines = 2, minSize = 12.sp,
                            )
                        }
                    }
                }
                Field(stringResource(R.string.my_f_ice)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill(stringResource(R.string.my_ice_no), on = !d.ice) { d = d.copy(ice = false) }
                        Pill(stringResource(R.string.my_ice_yes), on = d.ice, icon = if (d.ice) Icons.Cold else null) { d = d.copy(ice = true) }
                    }
                }
                Field(stringResource(R.string.my_f_cup)) {
                    TextInput(d.inCup, stringResource(R.string.my_cup_hint), 17.sp, max = 60) { d = d.copy(inCup = it) }
                }
                Field(stringResource(R.string.my_f_finish)) {
                    TextInput(d.finish, stringResource(R.string.my_finish_hint), 17.sp, max = 80) { d = d.copy(finish = it) }
                }
            }

            /* ----- the actions: delete (twice, to be sure), cancel, save ----- */
            Row(Modifier.fillMaxWidth().height(56.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                if (existing != null && start == null) {
                    LinkAction(stringResource(if (askDelete) R.string.my_delete_sure else R.string.my_delete), arrow = false) {
                        if (askDelete) { vm.deleteMyDrink(d.id); onDeleted() } else askDelete = true
                    }
                }
                Spacer(Modifier.weight(1f))
                val why = when {
                    d.name.isBlank() -> stringResource(R.string.my_why_name)
                    d.base == null && !d.hasMilk -> stringResource(R.string.my_why_parts)
                    else -> null
                }
                if (why != null) DimReason(why, Modifier.weight(1.4f))
                else LinkAction(stringResource(R.string.my_cancel), arrow = false, onClick = onCancel)
                Cta(stringResource(R.string.my_save), Modifier.width(200.dp), enabled = why == null) {
                    focus.clearFocus()
                    val saved = d.copy(name = d.name.trim(), inCup = d.inCup.trim(), finish = d.finish.trim())
                    vm.saveMyDrink(saved)
                    onSaved(saved.id)
                }
            }
        }
    }
}

/** "Double espresso · steamed milk 180 ml · ice". */
@Composable
private fun summary(d: MyDrink): String = listOfNotNull(
    d.base?.let { MachineFacts.drink(it) }?.let { drinkNameOf(it) },
    // No break between the number and its unit.
    if (d.hasMilk) (d.froth?.let { stringResource(it.nameRes) } ?: stringResource(R.string.my_milk_cold)) + " " + stringResource(R.string.value_ml, d.milkMl.toString()).replace(' ', '\u00A0') else null,
    if (d.ice) stringResource(R.string.my_ice_yes) else null,
).joinToString(" · ")

@Composable
private fun drinkNameOf(b: Drink) = com.luxe.companion.ui.components.drinkName(b)

/** "18 g → 45 ml" for an espresso, "216 ml" for an americano. */
@Composable
private fun baseSpec(b: Drink): String {
    val out = b.outputMl[b.defaultStrength] ?: b.outputMl.values.firstOrNull()
    return when {
        b.kind == DrinkKind.AMERICANO && out != null -> stringResource(R.string.value_ml, num(out))
        b.doseG != null && out != null -> stringResource(R.string.value_g, num(b.doseG)) + " → " + stringResource(R.string.value_ml, num(out))
        else -> ""
    }
}

@Composable
private fun Field(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Lab(label)
        content()
    }
}

@Composable
private fun TextInput(value: String, hint: String, size: TextUnit, bold: Boolean = false, max: Int, height: Dp = 50.dp, onChange: (String) -> Unit) {
    val c = LocalLuxe.current
    val focus = LocalFocusManager.current
    Box(
        Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(18.dp)).background(c.well)
            .border(1.dp, c.line, RoundedCornerShape(18.dp)).padding(horizontal = 18.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) Txt(hint, size = size, color = c.mute, maxLines = 1, minSize = 13.sp)
        BasicTextField(
            value = value,
            onValueChange = { onChange(it.take(max)) },
            singleLine = true,
            textStyle = TextStyle(
                color = c.ink, fontSize = size,
                fontFamily = if (bold) Jakarta else DmSans, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            ),
            cursorBrush = SolidColor(c.acc),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
