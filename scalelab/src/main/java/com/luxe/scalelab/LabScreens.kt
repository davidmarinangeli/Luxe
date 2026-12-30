package com.luxe.scalelab

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale

/** What stops the search until the owner of the phone changes something. */
enum class Blocked { PERMISSION, BLUETOOTH, LOCATION }

class Actions(
    val search: () -> Unit = {},
    val unblock: () -> Unit = {},
    val pick: (Heard) -> Unit = {},
    val wrongScale: () -> Unit = {},
    val wake: () -> Boolean = { true },
    val listen: () -> Unit = {},
    val save: (Double, String) -> Unit = { _, _ -> },
    val skip: () -> Unit = {},
    val note: (String) -> Unit = {},
    val offDone: () -> Unit = {},
    val back: () -> Unit = {},
    val another: () -> Unit = {},
    val export: () -> Unit = {},
    val saveCopy: () -> Unit = {},
    val command: (String) -> Boolean = { true },
)

// Luxe's dark palette (design/luxe.css).
private val Ink = Color(0xFFF2EFEA)
private val Soft = Color(0xFFC9CDD2)
private val Mute = Color(0xFFA9AEB4)
private val Amber = Color(0xFFE8B26A)
private val OnAmber = Color(0xFF1A1408)
private val Ok = Color(0xFF9FCB8E)
private val Line = Color.White.copy(alpha = .14f)
private val Ground = Brush.verticalGradient(0f to Color(0xFF30353A), .46f to Color(0xFF171A1D), 1f to Color(0xFF0C0E10))
private val Glass = Brush.verticalGradient(listOf(Color.White.copy(alpha = .12f), Color.White.copy(alpha = .04f)))

private fun family(res: Int) = FontFamily(listOf(400, 600, 700).map {
    Font(res, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it)))
})
private val Head = family(R.font.plus_jakarta_sans)
private val Body = family(R.font.dm_sans)

@Composable
private fun T(text: String, size: TextUnit = 17.sp, color: Color = Soft, bold: Boolean = false, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start, lines: Int = Int.MAX_VALUE) =
    BasicText(text, modifier, TextStyle(color, size, if (bold) FontWeight(600) else FontWeight(400), fontFamily = Body, lineHeight = size * 1.4f, textAlign = align), maxLines = lines, overflow = TextOverflow.Ellipsis)

@Composable
private fun H(text: String, modifier: Modifier = Modifier, size: TextUnit = 30.sp) =
    BasicText(text, modifier, TextStyle(Ink, size, FontWeight(700), fontFamily = Head, lineHeight = size * 1.2f))

@Composable
private fun Cta(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    Box(
        modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(30.dp)).background(if (enabled) Amber else Color.White.copy(alpha = .1f))
            .clickable(enabled, role = Role.Button, onClick = onClick).padding(horizontal = 20.dp, vertical = 16.dp),
        Alignment.Center,
    ) { T(text, 19.sp, if (enabled) OnAmber else Mute, bold = true, align = TextAlign.Center) }

@Composable
private fun Ghost(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) =
    Box(
        modifier.heightIn(min = 52.dp).clip(RoundedCornerShape(26.dp)).border(BorderStroke(1.dp, Color.White.copy(alpha = .3f)), RoundedCornerShape(26.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 18.dp, vertical = 13.dp),
        Alignment.Center,
    ) { T(text, 16.sp, Ink, bold = true, align = TextAlign.Center) }

@Composable
private fun Quiet(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) =
    Box(modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 8.dp), Alignment.Center) {
        T(text, 16.sp, Mute, bold = true)
    }

@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Glass).border(1.dp, Line, RoundedCornerShape(24.dp)).padding(18.dp), content = content)

@Composable
fun LabApp(state: LabState, blocked: Blocked?, on: Actions) {
    BackHandler(state.screen != Screen.INTRO) { on.back() }
    Box(Modifier.fillMaxSize().background(Ground).safeDrawingPadding().imePadding()) {
        when (state.screen) {
            Screen.INTRO -> Intro(blocked, on)
            Screen.SCAN -> Scan(state, blocked, on)
            Screen.TESTS -> key(state.current.id) { Tests(state, on) }
            Screen.END -> End(state, on)
        }
    }
}

/** Scrolling words above, the actions always in reach below. */
@Composable
private fun Page(actions: @Composable ColumnScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.spacedBy(16.dp), content = content)
        Column(Modifier.padding(top = 12.dp), Arrangement.spacedBy(10.dp), content = actions)
    }

@Composable
private fun Intro(blocked: Blocked?, on: Actions) = Page({
    if (blocked != null) BlockedNote(blocked, on)
    Cta(stringResource(R.string.intro_go), onClick = on.search)
}) {
    Spacer(Modifier.height(28.dp))
    H(stringResource(R.string.intro_title), size = 34.sp)
    T(stringResource(R.string.intro_body), 18.sp)
    Spacer(Modifier.height(4.dp))
    listOf(R.string.intro_1, R.string.intro_2, R.string.intro_3).forEachIndexed { i, s ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(Color.White.copy(alpha = .1f)), Alignment.Center) { T("${i + 1}", 17.sp, Amber, bold = true) }
            Spacer(Modifier.width(14.dp))
            T(stringResource(s), 17.sp, Ink)
        }
    }
}

@Composable
private fun BlockedNote(blocked: Blocked, on: Actions) = Card {
    T(stringResource(when (blocked) {
        Blocked.PERMISSION -> R.string.intro_denied
        Blocked.BLUETOOTH -> R.string.scan_bt_off
        Blocked.LOCATION -> R.string.scan_loc_off
    }), color = Ink)
    Spacer(Modifier.height(12.dp))
    Ghost(stringResource(when (blocked) {
        Blocked.PERMISSION -> R.string.open_settings
        Blocked.BLUETOOTH -> R.string.scan_bt_on
        Blocked.LOCATION -> R.string.scan_loc_on
    }), Modifier.fillMaxWidth(), on.unblock)
}

@Composable
private fun Scan(state: LabState, blocked: Blocked?, on: Actions) = Page({
    if (blocked != null) BlockedNote(blocked, on)
    else if (state.scanFailed) {
        T(stringResource(R.string.scan_failed), color = Ink)
        Cta(stringResource(R.string.retry), onClick = on.search)
    }
    Quiet(stringResource(R.string.back), onClick = on.back)
}) {
    H(stringResource(R.string.scan_title))
    T(stringResource(R.string.scan_body))
    if (state.devices.isEmpty()) T(stringResource(R.string.scan_none), color = Mute)
    state.devices.forEach { d ->
        val likely = LabViewModel.likely(d)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 76.dp).clip(RoundedCornerShape(22.dp)).background(Glass)
                .border(if (likely) 2.dp else 1.dp, if (likely) Amber else Line, RoundedCornerShape(22.dp))
                .clickable(role = Role.Button) { on.pick(d) }.padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                T(d.name ?: stringResource(R.string.scan_noname), 19.sp, Ink, bold = true, lines = 1)
                if (likely) T(stringResource(R.string.scan_likely), 14.sp, Amber, bold = true)
                else T(d.address, 14.sp, Mute)
            }
            Spacer(Modifier.width(12.dp))
            T(stringResource(when { d.rssi > -55 -> R.string.near_very; d.rssi > -75 -> R.string.near_mid; else -> R.string.near_far }), 15.sp)
        }
    }
}

fun grams(v: Double) = String.format(Locale.ITALY, "%.1f g", if (v == 0.0) 0.0 else v)

@Composable
private fun Live(state: LabState, on: Actions) = Card {
    val good = state.link == Link.READY || state.listening
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(if (good && !state.silent) Ok else Amber))
        Spacer(Modifier.width(10.dp))
        T(stringResource(when {
            state.listening -> R.string.link_listening
            state.link == Link.READY -> R.string.link_ready
            state.link == Link.LOST -> if (state.current.kind == StepKind.OFF) R.string.link_off else R.string.link_lost
            else -> R.string.link_connecting
        }), 16.sp, Ink, bold = true, modifier = Modifier.weight(1f))
        T(stringResource(R.string.messages, state.messages), 15.sp, Mute)
    }
    if (state.reading != null) Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        T(stringResource(R.string.reads), 16.sp, Soft, modifier = Modifier.weight(1f))
        H(grams(state.reading), size = 26.sp)
    }
    if (state.silent) {
        Spacer(Modifier.height(12.dp))
        T(stringResource(R.string.silent_title), 17.sp, Ink, bold = true)
        T(stringResource(R.string.silent_body), 15.sp)
        Spacer(Modifier.height(10.dp))
        var sent by remember { mutableStateOf<Boolean?>(null) }
        if (!state.listening) {
            Ghost(stringResource(when (sent) { null -> R.string.silent_wake; true -> R.string.silent_wake_sent; false -> R.string.silent_wake_none }), Modifier.fillMaxWidth()) { sent = on.wake() }
            Spacer(Modifier.height(8.dp))
            Ghost(stringResource(R.string.silent_listen), Modifier.fillMaxWidth(), on.listen)
        }
    }
}

private const val POUR_SECONDS = 20

/** "12,5" and "12.5" alike; null while it is not a number. */
fun parseShown(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

@Composable
private fun Tests(state: LabState, on: Actions) {
    val step = state.current
    var text by remember { mutableStateOf("") }
    var minus by remember { mutableStateOf(step.kind == StepKind.NEGATIVE) }
    var unit by remember { mutableStateOf(if (step.kind == StepKind.UNIT) null else "g") }
    // Seconds left to pour: -1 before the start, 0 once over.
    var pour by remember { mutableIntStateOf(if (step.kind == StepKind.POUR) -1 else 0) }
    val focus = LocalFocusManager.current
    val number = parseShown(text)
    val ready = number != null && unit != null

    if (pour > 0) LaunchedEffect(Unit) {
        while (pour > 0) { delay(1000); pour-- }
        on.note("pour end")
    }
    val send = {
        if (ready) {
            focus.clearFocus()
            on.save(if (minus) -kotlin.math.abs(number!!) else number!!, unit!!)
        }
    }

    Page({
        when {
            step.kind == StepKind.OFF -> Cta(stringResource(R.string.off_done), onClick = on.offDone)
            pour == -1 -> Cta(stringResource(R.string.pour_go)) { on.note("pour start"); pour = POUR_SECONDS }
            pour > 0 -> Cta(stringResource(R.string.pour_run, pour), enabled = false) {}
            else -> Cta(stringResource(R.string.save), enabled = ready, onClick = send)
        }
        // With the keyboard up only the main action stays, so the number being typed is in view.
        if (WindowInsets.ime.getBottom(LocalDensity.current) == 0) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Quiet(stringResource(if (state.step == 0 && !state.extra) R.string.wrong_scale else R.string.back), onClick = on.back)
                if (!state.extra) Quiet(stringResource(R.string.skip), onClick = on.skip)
            }
            Ghost(stringResource(R.string.export_now), Modifier.fillMaxWidth(), on.export)
        }
    }) {
        Live(state, on)
        if (state.extra) T(stringResource(R.string.step_extra), 15.sp, Amber, bold = true)
        else {
            T(stringResource(R.string.step_n, state.step + 1, STEPS.size), 15.sp, Amber, bold = true)
            val p by animateFloatAsState((state.step + 1f) / STEPS.size, label = "progress")
            Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = .1f))) {
                Box(Modifier.fillMaxWidth(p).height(6.dp).clip(CircleShape).background(Amber))
            }
        }
        H(stringResource(step.title))
        T(stringResource(if (step.kind == StepKind.POUR && pour == 0) R.string.pour_end else step.body), 18.sp)
        if (step.kind != StepKind.OFF && pour == 0) {
            T(stringResource(R.string.shown), 15.sp, Mute, bold = true)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFF0E1012)).border(1.dp, Line, RoundedCornerShape(20.dp)).padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Many number keyboards have no minus key.
                if (step.kind == StepKind.NEGATIVE) Box(
                    Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = .1f)).clickable(role = Role.Button) { minus = !minus },
                    Alignment.Center,
                ) { H(if (minus) "−" else "+", size = 26.sp) }
                val style = TextStyle(Ink, 40.sp, FontWeight(700), fontFamily = Head)
                BasicTextField(
                    text, { text = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(8) },
                    Modifier.weight(1f).padding(horizontal = 8.dp), textStyle = style, singleLine = true, cursorBrush = SolidColor(Amber),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { send() }),
                    decorationBox = { field -> Box { if (text.isEmpty()) BasicText("0,0", style = style.copy(color = Mute.copy(alpha = .4f))); field() } },
                )
                if (step.kind != StepKind.UNIT) H("g", size = 26.sp)
            }
            if (step.kind == StepKind.UNIT) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                listOf("ml", "oz", "fl oz", "lb").forEach { u ->
                    val picked = unit == u
                    Box(
                        Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(26.dp)).background(if (picked) Amber else Color.White.copy(alpha = .08f))
                            .clickable(role = Role.RadioButton) { unit = u },
                        Alignment.Center,
                    ) { T(u, 17.sp, if (picked) OnAmber else Ink, bold = true) }
                }
            }
        }
    }
}

@Composable
private fun End(state: LabState, on: Actions) = Page({
    Ghost(stringResource(R.string.save_copy), Modifier.fillMaxWidth(), on.saveCopy)
    Ghost(stringResource(R.string.add_one), Modifier.fillMaxWidth(), on.another)
}) {
    Spacer(Modifier.height(12.dp))
    H(stringResource(R.string.end_title), size = 34.sp)
    T(stringResource(R.string.end_body), 18.sp)
    Box(
        Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(36.dp)).background(Amber).clickable(role = Role.Button, onClick = on.export),
        Alignment.Center,
    ) { BasicText(stringResource(R.string.export), style = TextStyle(OnAmber, 36.sp, FontWeight(700), fontFamily = Head, textAlign = TextAlign.Center)) }
    T(stringResource(R.string.end_summary, state.weighed, state.messages), 17.sp, Ink, bold = true)
    if (state.solved) T(stringResource(R.string.end_found), 17.sp, Ok, bold = true)
    T(stringResource(R.string.privacy), 14.sp, Mute)
    var open by remember { mutableStateOf(false) }
    if (!open) Quiet(stringResource(R.string.advanced)) { open = true }
    else Card {
        var text by remember { mutableStateOf("") }
        var sent by remember { mutableStateOf<Boolean?>(null) }
        T(stringResource(when (sent) { null -> R.string.advanced_body; true -> R.string.advanced_ok; false -> R.string.advanced_bad }), 15.sp)
        BasicTextField(
            text, { text = it; sent = null },
            Modifier.fillMaxWidth().padding(vertical = 12.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF0E1012)).padding(14.dp).heightIn(min = 48.dp),
            textStyle = TextStyle(Ink, 16.sp, fontFamily = FontFamily.Monospace), cursorBrush = SolidColor(Amber),
        )
        Ghost(stringResource(R.string.advanced_send), Modifier.fillMaxWidth()) { sent = on.command(text) }
    }
}
