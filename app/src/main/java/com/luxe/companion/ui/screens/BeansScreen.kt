package com.luxe.companion.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.BrewPrefs
import com.luxe.companion.data.db.BeanEntity
import com.luxe.companion.data.db.ShotEntity
import com.luxe.companion.data.machine.BrewTemp
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.DrinkKind
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.RoundButton
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.Jakarta
import com.luxe.companion.ui.theme.LocalLuxe
import java.time.LocalDate

/** What the right-hand editor is doing; null shows the overview. */
private sealed interface BeanEdit {
    data object New : BeanEdit
    data class Bag(val bean: BeanEntity) : BeanEdit
    data class Edit(val bean: BeanEntity) : BeanEdit
    data class Switch(val bean: BeanEntity) : BeanEdit
}

@Composable
fun BeansScreen(vm: LuxeViewModel, onDrink: (Drink) -> Unit) {
    val beans by vm.beans.collectAsState()
    val active by vm.activeBean.collectAsState()
    val settings by vm.settings.collectAsState()
    val shots by vm.shots.collectAsState()
    var edit by remember { mutableStateOf<BeanEdit?>(null) }

    // First visit with no beans at all: go straight to adding the one in the hopper.
    LaunchedEffect(beans.isEmpty(), active) {
        if (beans.isEmpty() && active == null && edit == null) edit = BeanEdit.New
    }

    AnimatedContent(
        targetState = edit,
        transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(90)) },
        label = "beanEdit",
    ) { e ->
        if (e == null) {
            Overview(
                vm, beans, active, settings,
                settled = active?.let { b -> BrewPrefs.settlingDone(b, settings, shots) },
                onDrink = onDrink,
                onEdit = { edit = it },
            )
        } else {
            Editor(vm, e, settings, canCancel = beans.isNotEmpty()) { edit = null }
        }
    }
}

/** Espresso shots pulled with this bean since its current bag went in. */
/* ======================= overview ======================= */

@Composable
private fun Overview(
    vm: LuxeViewModel,
    beans: List<BeanEntity>,
    active: BeanEntity?,
    settings: Map<String, String>,
    settled: Int?,
    onDrink: (Drink) -> Unit,
    onEdit: (BeanEdit) -> Unit,
) {
    val c = LocalLuxe.current
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        /* ----- current bean ----- */
        Column(Modifier.width(236.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .glass(24.dp)
                    .press { active?.let { onEdit(BeanEdit.Edit(it)) } }
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                if (active == null) {
                    Lab(stringResource(R.string.beans_current))
                    H(stringResource(R.string.bean_none), 22.sp)
                    Txt(stringResource(R.string.beans_empty_body), size = 12.sp, color = c.soft, lineHeight = 17.sp)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Lab(stringResource(R.string.beans_current))
                        H(active.name, 24.sp)
                    }
                    FreshRow(active)
                    val scope = BrewPrefs.scope(active)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Lab(stringResource(R.string.beans_temp))
                        TempPills(BrewPrefs.temp(settings, scope)) { vm.put(BrewPrefs.tempKey(scope), it.name) }
                        Txt(stringResource(R.string.beans_temp_hint), size = 11.sp, color = c.mute, lineHeight = 14.sp)
                    }
                }
            }
            if (active == null) Cta(stringResource(R.string.beans_add), Modifier.fillMaxWidth(), height = 52.dp) { onEdit(BeanEdit.New) }
            else Cta(stringResource(R.string.beans_new_bag), Modifier.fillMaxWidth(), height = 52.dp) { onEdit(BeanEdit.Bag(active)) }
        }

        /* ----- grind per drink for this bean ----- */
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .glass(24.dp)
                .padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
            Lab(stringResource(R.string.beans_grind))
            if (settled != null && settled < BrewPrefs.SETTLING_SHOTS) {
                Txt(
                    stringResource(R.string.beans_settling, settled, BrewPrefs.SETTLING_SHOTS),
                    Modifier.padding(top = 6.dp),
                    size = 12.sp, color = c.acc, lineHeight = 16.sp,
                )
            }
            Spacer(Modifier.height(4.dp))
            val scope = BrewPrefs.scope(active)
            val drinks = MachineFacts.DRINKS.filter { it.hasBrewGuide }
            drinks.forEachIndexed { i, d ->
                GrindRow(
                    d,
                    mine = BrewPrefs.mine(settings, scope, d.id),
                    rec = BrewPrefs.rec(settings, scope, d.id),
                    last = i == drinks.lastIndex,
                    modifier = Modifier.weight(1f),
                ) { onDrink(d) }
            }
        }

        /* ----- all beans ----- */
        Column(Modifier.width(200.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .glass(24.dp)
                    .padding(horizontal = 12.dp, vertical = 14.dp),
            ) {
                Lab(stringResource(R.string.beans_list), Modifier.padding(start = 6.dp, bottom = 8.dp))
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    beans.forEach { b ->
                        BeanItem(b) { onEdit(if (b.active) BeanEdit.Edit(b) else BeanEdit.Switch(b)) }
                    }
                }
            }
            Ghost(stringResource(R.string.beans_add_other), Modifier.fillMaxWidth(), height = 52.dp) { onEdit(BeanEdit.New) }
        }
    }
}

@Composable
private fun FreshRow(bean: BeanEntity) {
    val c = LocalLuxe.current
    val day = beanDay(bean)
    val max = BrewPrefs.BEAN_OK_DAYS
    val target = if (day == null) 0f else (day.toFloat() / max).coerceIn(0f, 1f)
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(target) { sweep.animateTo(target, tween(900)) }
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(92.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val w = 9.dp.toPx()
                val tl = Offset(w / 2, w / 2)
                val sz = Size(size.width - w, size.height - w)
                drawArc(c.track, 0f, 360f, false, tl, sz, style = Stroke(w))
                if (sweep.value > 0f) {
                    drawArc(if (day != null && day > max) c.mute else c.fill, -90f, 360f * sweep.value, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                H(day?.toString() ?: "—", 26.sp, tabular = true, maxLines = 1)
                Txt(stringResource(R.string.beans_ring_of, max), size = 10.sp, color = c.mute, maxLines = 1)
            }
        }
        val text = when {
            day == null -> stringResource(R.string.roast_unknown_body)
            day > max -> stringResource(R.string.beans_stale, roastLabel(bean.roastEpochDay), max, MachineFacts.BEAN_FRESH_DAYS)
            else -> stringResource(R.string.beans_fresh, roastLabel(bean.roastEpochDay), max, MachineFacts.BEAN_FRESH_DAYS)
        }
        Txt(text, Modifier.weight(1f), size = 11.sp, color = c.soft, lineHeight = 15.sp)
    }
}

@Composable
private fun TempPills(value: BrewTemp, onPick: (BrewTemp) -> Unit) {
    val c = LocalLuxe.current
    Row(
        Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(c.well)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        BrewTemp.entries.forEach { t ->
            val on = t == value
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(17.dp))
                    .background(if (on) c.inv else c.inv.copy(alpha = 0f))
                    .press { onPick(t) },
                contentAlignment = Alignment.Center,
            ) {
                Txt(t.label, size = 14.sp, weight = FontWeight.Bold, color = if (on) c.onInv else c.soft)
            }
        }
    }
}

@Composable
private fun GrindRow(d: Drink, mine: Int?, rec: Int?, last: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalLuxe.current
    Row(
        modifier
            .fillMaxWidth()
            .press(onClick = onClick)
            .then(
                if (last) Modifier else Modifier.hairline(c.line),
            ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(stringResource(d.nameRes), Modifier.weight(1f), size = 14.sp, weight = FontWeight.SemiBold, maxLines = 1)
        if (mine == null && rec == null) {
            Txt(stringResource(R.string.beans_grind_unset), size = 12.sp, color = c.mute)
        } else {
            Txt(
                if (rec == null) stringResource(R.string.beans_machine_unknown) else stringResource(R.string.beans_machine, rec),
                size = 12.sp, color = c.mute,
            )
            Row(Modifier.width(54.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.Bottom) {
                H((mine ?: rec).toString(), 22.sp, tabular = true, maxLines = 1)
            }
        }
    }
}

private fun Modifier.hairline(color: Color): Modifier = drawBehind {
    drawLine(color, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
}

@Composable
private fun BeanItem(b: BeanEntity, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .press(onClick = onClick)
            .clip(shape)
            .background(if (b.active) c.hover else c.hover.copy(alpha = 0f))
            .border(1.dp, if (b.active) c.acc.copy(alpha = .55f) else c.line, shape)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(if (b.active) c.fill else c.track))
        Column(Modifier.weight(1f)) {
            Txt(b.name, size = 14.sp, weight = FontWeight.Bold, maxLines = 1)
            val day = beanDay(b)
            Txt(
                when {
                    b.active && day != null -> stringResource(R.string.beans_in_use_day, day)
                    b.active -> stringResource(R.string.beans_in_use)
                    day != null -> stringResource(R.string.beans_day, day)
                    else -> stringResource(R.string.roast_unknown_short)
                },
                size = 11.sp, color = if (b.active) c.acc else c.mute, maxLines = 1,
            )
        }
    }
}

/* ======================= editor ======================= */

@Composable
private fun Editor(vm: LuxeViewModel, e: BeanEdit, settings: Map<String, String>, canCancel: Boolean, onDone: () -> Unit) {
    val c = LocalLuxe.current
    val focus = LocalFocusManager.current
    val today = LocalDate.now().toEpochDay()
    val start = when (e) {
        is BeanEdit.Edit -> e.bean.roastEpochDay
        is BeanEdit.Switch -> e.bean.roastEpochDay
        else -> today - 3
    }
    var name by rememberSaveable { mutableStateOf((e as? BeanEdit.Edit)?.bean?.name.orEmpty()) }
    var roast by rememberSaveable { mutableLongStateOf(if (start >= 0) start else today - 3) }
    var roastKnown by rememberSaveable { mutableStateOf(start >= 0) }
    // The first bean takes over the temperature set before beans existed (e.g. LO for Mokador).
    var temp by rememberSaveable { mutableStateOf(BrewPrefs.temp(settings, "none")) }
    var confirmDelete by remember { mutableStateOf(false) }

    val title = when (e) {
        BeanEdit.New -> stringResource(R.string.ed_new)
        is BeanEdit.Bag -> stringResource(R.string.ed_bag, e.bean.name)
        is BeanEdit.Edit -> stringResource(R.string.ed_edit)
        is BeanEdit.Switch -> stringResource(R.string.ed_switch, e.bean.name)
    }
    val roastValue = if (roastKnown) roast else BeanEntity.ROAST_UNKNOWN
    val canSave = (e !is BeanEdit.New && e !is BeanEdit.Edit) || name.isNotBlank()

    fun save() {
        focus.clearFocus()
        when (e) {
            BeanEdit.New -> vm.addBean(name, roastValue, temp)
            is BeanEdit.Bag -> vm.newBag(e.bean, roastValue)
            is BeanEdit.Edit -> vm.editBean(e.bean, name, roastValue)
            is BeanEdit.Switch -> vm.switchTo(e.bean)
        }
        onDone()
    }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .glass(24.dp)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Lab(title, color = c.acc)
            if (e is BeanEdit.New || e is BeanEdit.Edit) {
                Field(stringResource(R.string.ed_name)) {
                    NameInput(name, { name = it }) { focus.clearFocus() }
                }
            }
            if (e is BeanEdit.Switch) {
                H(e.bean.name, 26.sp)
                Txt(stringResource(R.string.ed_switch_body), size = 13.sp, color = c.soft, lineHeight = 18.sp)
            } else {
                Field(stringResource(R.string.ed_roast)) {
                    RoastPicker(roast, roastKnown, today, onShift = { roast = (roast + it).coerceAtMost(today); roastKnown = true }) {
                        roastKnown = !roastKnown
                    }
                }
            }
            if (e is BeanEdit.New) {
                Field(stringResource(R.string.beans_temp)) {
                    TempPills(temp) { temp = it }
                }
            }
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (e is BeanEdit.Edit) {
                    Ghost(
                        stringResource(if (confirmDelete) R.string.ed_delete_confirm else R.string.ed_delete),
                        Modifier.width(150.dp),
                    ) {
                        if (confirmDelete) { vm.deleteBean(e.bean); onDone() } else confirmDelete = true
                    }
                }
                Spacer(Modifier.weight(1f))
                if (canCancel) Ghost(stringResource(R.string.ed_cancel), Modifier.width(120.dp)) { focus.clearFocus(); onDone() }
                val cta = when (e) {
                    is BeanEdit.Switch -> R.string.ed_use
                    is BeanEdit.Bag -> R.string.ed_bag_save
                    BeanEdit.New -> R.string.ed_add
                    else -> R.string.ed_save
                }
                Cta(stringResource(cta), Modifier.width(180.dp).graphicsAlpha(canSave), height = 48.dp) { if (canSave) save() }
            }
        }

        /* ----- what to do at the machine, from the manual ----- */
        if (e !is BeanEdit.Edit) {
            Column(
                Modifier
                    .width(300.dp)
                    .fillMaxHeight()
                    .glass(24.dp)
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Lab(stringResource(R.string.steps_title))
                val steps = if (e is BeanEdit.Bag) {
                    listOf(R.string.steps_bag_1, R.string.steps_bag_2)
                } else {
                    listOf(R.string.steps_switch_1, R.string.steps_switch_2, R.string.steps_switch_3, R.string.steps_switch_4)
                }
                steps.forEachIndexed { i, s -> MachineStep(i + 1, stringResource(s)) }
                Spacer(Modifier.weight(1f))
                if (e !is BeanEdit.Bag) Txt(stringResource(R.string.steps_h04), size = 11.sp, color = c.mute, lineHeight = 15.sp)
                Txt(stringResource(R.string.steps_settle), size = 12.sp, color = c.acc, lineHeight = 16.sp)
            }
        }
    }
}

@Composable
private fun Field(label: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Lab(label)
        content()
    }
}

@Composable
private fun NameInput(value: String, onChange: (String) -> Unit, onDone: () -> Unit) {
    val c = LocalLuxe.current
    Box(
        Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(c.well)
            .border(1.dp, c.line, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) Txt(stringResource(R.string.ed_name_hint), size = 20.sp, color = c.mute)
        BasicTextField(
            value = value,
            onValueChange = { onChange(it.take(32)) },
            singleLine = true,
            textStyle = TextStyle(color = c.ink, fontSize = 20.sp, fontFamily = Jakarta, fontWeight = FontWeight.Bold),
            cursorBrush = SolidColor(c.acc),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun RoastPicker(roast: Long, known: Boolean, today: Long, onShift: (Long) -> Unit, onToggleUnknown: () -> Unit) {
    val c = LocalLuxe.current
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundButton("−", stringResource(R.string.ed_day_back), repeat = true) { onShift(-1) }
        Column(Modifier.width(132.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            H(if (known) roastLabel(roast) else "—", 22.sp, maxLines = 1, color = if (known) c.ink else c.mute)
            val ago = (today - roast).toInt()
            Txt(
                when {
                    !known -> stringResource(R.string.roast_unknown_short)
                    ago == 0 -> stringResource(R.string.ed_today)
                    else -> pluralStringResource(R.plurals.ed_days_ago, ago, ago)
                },
                size = 11.sp, color = c.mute, maxLines = 1,
            )
        }
        RoundButton("+", stringResource(R.string.ed_day_fwd), repeat = true) { onShift(1) }
        Spacer(Modifier.width(4.dp))
        Box(
            Modifier
                .press(onClick = onToggleUnknown)
                .height(40.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(if (!known) c.inv else c.inv.copy(alpha = 0f))
                .border(1.dp, if (!known) c.inv else c.glassBd, RoundedCornerShape(20.dp))
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Txt(stringResource(R.string.ed_roast_none), size = 12.sp, weight = FontWeight.SemiBold, color = if (!known) c.onInv else c.soft)
        }
    }
}

@Composable
private fun MachineStep(n: Int, text: String) {
    val c = LocalLuxe.current
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(24.dp).clip(CircleShape).background(c.well), contentAlignment = Alignment.Center) {
            Txt(n.toString(), size = 12.sp, weight = FontWeight.Bold, color = c.acc)
        }
        Txt(text, Modifier.weight(1f).padding(top = 3.dp), size = 13.sp, color = c.ink, lineHeight = 17.sp)
    }
}

private fun Modifier.graphicsAlpha(enabled: Boolean): Modifier =
    graphicsLayer { alpha = if (enabled) 1f else .4f }
