package com.luxe.companion.ui.screens

import com.luxe.companion.ui.components.Leave
import com.luxe.companion.ui.components.LocalPortrait
import com.luxe.companion.ui.components.Sides
import com.luxe.companion.ui.components.tall
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.luxe.companion.ui.components.BackNext
import com.luxe.companion.ui.components.CardHead
import com.luxe.companion.ui.components.Clip
import com.luxe.companion.ui.components.ClipAssets
import com.luxe.companion.ui.theme.LocalAppLocale
import com.luxe.companion.data.machine.FrothMode
import com.luxe.companion.data.machine.MachineModel
import com.luxe.companion.ui.theme.LocalMachineProfile
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.NumberDisc
import com.luxe.companion.ui.components.NoteCard
import com.luxe.companion.ui.components.LinkAction
import com.luxe.companion.ui.components.QrCode
import com.luxe.companion.data.Gear
import com.luxe.companion.data.Support
import com.luxe.companion.kiosk.Kiosk
import com.luxe.companion.ui.components.RoundIcon
import com.luxe.companion.ui.components.fadeBottom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.TextUnit
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.BrewPrefs
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.Tag
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.theme.LocalAppLocale
import com.luxe.companion.ui.theme.LocalClock24h
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.formatClockTime
import java.time.LocalDate
import androidx.compose.ui.unit.em
import java.time.format.DateTimeFormatter
import java.time.ZoneId
import java.time.Instant
import androidx.compose.ui.platform.LocalContext
import com.luxe.companion.update.Updater
import com.luxe.companion.update.UpdateState
import com.luxe.companion.update.UpdateKeys
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.BuildConfig

/** Setting keys for care (values: epoch day, or the hidden-menu value as set on the machine). */
object CareKeys {
    const val FILTER = "care.filter"
    const val CLEAN = "care.clean"
    const val DESCALE = "care.descale"
    const val HD = "care.hd"
    fun h(n: Int) = "care.h0$n"
}

/** The water filter's date dial runs two months. */
private const val FILTER_MONTHS = 2L

/**
 * Care: indicator-driven maintenance (the manual gives no intervals except the filter dial) and
 * the hidden menu as a reference, with the values the owner set on the machine. Also the way back into
 * the first-time setup guide ([onSetup]).
 */
@Composable
fun CareScreen(vm: LuxeViewModel, onSetup: () -> Unit = {}, startHelp: String? = null, startBuy: Boolean = false) {
    val c = LocalLuxe.current
    val locale = LocalAppLocale.current
    val s by vm.settings.collectAsState()
    // A job's "?" opens its page: the manual's steps, the clip when Ninja's video has one (owner, 2026-12-12).
    var help by rememberSaveable { mutableStateOf(startHelp) }
    help?.let { topic ->
        CareHelp(vm, s, topic, startBuy) { help = null }
        return
    }
    val bean by vm.activeBean.collectAsState()
    val today = LocalDate.now()
    val hd = s[CareKeys.HD]?.toIntOrNull()

    val portrait = LocalPortrait.current
    val setup: @Composable () -> Unit = {
        // The setup guide follows the full-size manual (water filter, M+ flush): not for the Minis yet.
        if (!LocalMachineProfile.current.isMini) Ghost(stringResource(R.string.care_setup), height = 44.dp, icon = Icons.Book, onClick = onSetup)
    }
    val jobs: @Composable (Modifier) -> Unit = { box ->
        Column(box, verticalArrangement = Arrangement.spacedBy(if (portrait) 12.dp else 8.dp)) {
            if (portrait) {
                H(stringResource(R.string.care_title), 28.sp, maxLines = 1)
                Txt(stringResource(R.string.care_lights), size = 15.sp, color = c.mute, lineHeight = 20.sp)
            } else Row(
                Modifier.fillMaxWidth().height(44.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                H(stringResource(R.string.care_title), 26.sp, maxLines = 1)
                Txt(
                    stringResource(R.string.care_lights), Modifier.weight(1f),
                    size = 14.sp, color = c.mute, lineHeight = 1.25.em, maxLines = 3, minSize = 10.sp,
                )
                setup()
            }

            val fitted = s[CareKeys.FILTER]?.toLongOrNull()?.let { LocalDate.ofEpochDay(it) }
            val due = fitted?.plusMonths(FILTER_MONTHS)
            val late = due != null && today.isAfter(due)
            val filterToday = fitted == today
            // Neither Mini guide (ES301UK, ES350UK) lists a water filter, so the Minis get no filter card (VERIFY).
            val mini = LocalMachineProfile.current.isMini
            if (!mini) CareCard(
                title = stringResource(R.string.care_filter),
                how = when {
                    fitted == null -> stringResource(R.string.care_filter_none)
                    late -> stringResource(R.string.care_filter_late, roastLabel(fitted.toEpochDay(), locale))
                    else -> stringResource(R.string.care_filter_on, roastLabel(fitted.toEpochDay(), locale))
                },
                done = filterToday,
                doneLabel = stringResource(R.string.care_replaced_today),
                onDone = { toggleToday(vm, s, CareKeys.FILTER) },
                onHelp = { help = "filter" },
            ) {
                if (fitted != null && due != null) {
                    val total = (due.toEpochDay() - fitted.toEpochDay()).toFloat()
                    val used = ((today.toEpochDay() - fitted.toEpochDay()) / total).coerceIn(0f, 1f)
                    val w by animateFloatAsState(used, tween(900), label = "filter")
                    FreshRing(w, size = 22.dp, stale = late)
                    Tag(
                        roastLabel(due.toEpochDay(), locale),
                        stringResource(if (late) R.string.care_st_expired else R.string.care_st_change),
                        valueColor = if (late) c.acc else c.ink, height = 28.dp,
                    )
                } else {
                    Tag("—", stringResource(R.string.care_st_fitted), valueColor = c.mute, height = 28.dp)
                }
            }
            LoggedCard(vm, s, CareKeys.CLEAN, R.string.care_clean, R.string.care_clean_how) { help = "clean" }
            LoggedCard(vm, s, CareKeys.DESCALE, R.string.care_descale, if (mini) R.string.care_descale_how_mini else R.string.care_descale_how) { help = "descale" }
            if (portrait) setup()
            UpdateRow(s)
        }
    }

    /* ----- hidden menu ----- */
    val hidden: @Composable (Modifier) -> Unit = { box ->
        val profile = LocalMachineProfile.current
        Column(
            box.glass(24.dp).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
        ) {
            CardHead(stringResource(R.string.care_menu), Modifier.height(36.dp)) {
                RoundIcon(Icons.Help, stringResource(R.string.care_help), size = 36.dp) { help = "menu" }
            }
            val menuHint = when {
                profile.model == MachineModel.ES301 -> R.string.care_menu_hint_es301
                profile.isMini -> R.string.care_menu_hint_plus
                else -> R.string.care_menu_hint
            }
            Txt(stringResource(menuHint), Modifier.padding(top = 2.dp), size = 14.sp, color = c.soft, lineHeight = 18.sp, maxLines = 3, minSize = 11.sp)
            Column(tall().padding(top = 6.dp)) {
                fun cycle(key: String, options: List<String>, default: String) {
                    val cur = s[key] ?: default
                    vm.put(key, options[(options.indexOf(cur) + 1) % options.size])
                }
                MenuRow(1, R.string.h01, s[CareKeys.h(1)] ?: "ON") { cycle(CareKeys.h(1), listOf("ON", "OFF"), "ON") }
                MenuRow(2, R.string.h02, s[CareKeys.h(2)] ?: "OFF") { cycle(CareKeys.h(2), listOf("OFF", "ON"), "OFF") }
                MenuRow(3, R.string.h03, s[CareKeys.h(3)] ?: "ON") { cycle(CareKeys.h(3), listOf("ON", "OFF"), "ON") }
                MenuRow(4, R.string.h04, "NO")
                MenuRow(5, R.string.h05, "NO")
                val hardness: () -> Unit = { vm.put(CareKeys.HD, (((hd ?: -1) + 1) % 6).toString()) }
                val frothTemp: () -> Unit = { cycle(CareKeys.h(7), listOf("LO", "M", "HI"), "M") }
                if (profile.hasTempButton) {
                    // Minis and ES701 (ES301UK / ES350UK / ES701UK guides): _h06 froth temperature, _h07 hardness,
                    // _h08 froth volume (Mini Plus only). Brew temperature is the TEMP/STRENGTH button. The froth temperature keeps its
                    // full-size key, so switching machines does not lose it.
                    val plus = profile.isMini && profile.frothMode == FrothMode.AUTO
                    MenuRow(6, R.string.h07, s[CareKeys.h(7)] ?: "M", onClick = frothTemp)
                    MenuRow(7, R.string.h08, hd?.let { "hd $it" } ?: "—", last = !plus, onClick = hardness)
                    if (plus) {
                        MenuRow(8, R.string.h_froth_volume, s[CareKeys.h(8)] ?: "OFF", last = true) { cycle(CareKeys.h(8), listOf("OFF", "ON"), "OFF") }
                    }
                } else {
                    MenuRow(6, R.string.h06, BrewPrefs.temp(s, BrewPrefs.scope(bean)).label)
                    MenuRow(7, R.string.h07, s[CareKeys.h(7)] ?: "M", onClick = frothTemp)
                    MenuRow(8, R.string.h08, hd?.let { "hd $it" } ?: "—", last = true, onClick = hardness)
                }
            }
        }
    }
    if (portrait) Sides(left = jobs, right = hidden)
    else Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        jobs(Modifier.weight(1f).fillMaxHeight())
        hidden(Modifier.width(252.dp).fillMaxHeight())
    }
}

/** "Done today" on a dated job; a second tap the same day undoes it (the previous date is kept aside). */
private fun toggleToday(vm: LuxeViewModel, s: Map<String, String>, key: String) {
    val today = LocalDate.now().toEpochDay()
    val last = s[key]?.toLongOrNull()
    if (last == today) vm.put(key, s["$key.prev"] ?: "")
    else {
        last?.let { vm.put("$key.prev", it.toString()) }
        vm.put(key, today.toString())
    }
}

/**
 * One care job: title and its status chip, how to do it (manual), then "?" for its page and a round check
 * that marks it done today (amber once done; tap again to undo).
 */
@Composable
private fun ColumnScope.CareCard(
    title: String,
    how: String,
    done: Boolean,
    doneLabel: String,
    onDone: () -> Unit,
    onHelp: () -> Unit,
    status: @Composable RowScope.() -> Unit,
) {
    val c = LocalLuxe.current
    Row(
        tall().fillMaxWidth().glass(22.dp).padding(start = 18.dp, end = 12.dp, top = if (LocalPortrait.current) 14.dp else 7.dp, bottom = if (LocalPortrait.current) 14.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (LocalPortrait.current) {
                H(title, 18.sp, maxLines = 1, minSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { status() }
            } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                H(title, 18.sp, Modifier.weight(1f, fill = false), maxLines = 1, minSize = 12.sp)
                status()
            }
            // Shrinks a little rather than lose the second line when the card is short.
            Txt(how, tall(fill = false), size = 14.sp, color = c.soft, lineHeight = 1.25.em, maxLines = if (LocalPortrait.current) 5 else 2, minSize = if (LocalPortrait.current) TextUnit.Unspecified else 10.5.sp)
        }
        RoundIcon(Icons.Help, stringResource(R.string.care_help), size = 48.dp, tint = c.acc, onClick = onHelp)
        DoneCheck(done, doneLabel, onDone)
    }
}

/** Round check: glass while to do, amber filled once done today. */
@Composable
private fun DoneCheck(done: Boolean, label: String, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val fill by animateFloatAsState(if (done) 1f else 0f, tween(260), label = "done")
    Box(
        Modifier
            .press(onClick = onClick)
            .size(56.dp)
            .then(if (done) Modifier.clip(CircleShape).background(c.fill.copy(alpha = fill)) else Modifier.glass(CircleShape))
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { LuxeIcon(Icons.Check, 24.dp, if (done) c.onFill else c.ink) }
}

@Composable
private fun ColumnScope.LoggedCard(vm: LuxeViewModel, s: Map<String, String>, key: String, title: Int, how: Int, onHelp: () -> Unit) {
    val c = LocalLuxe.current
    val last = s[key]?.toLongOrNull()
    val today = LocalDate.now().toEpochDay()
    val doneToday = last == today
    CareCard(
        title = stringResource(title),
        how = stringResource(how),
        done = doneToday,
        doneLabel = stringResource(R.string.care_done_today),
        onDone = { toggleToday(vm, s, key) },
        onHelp = onHelp,
    ) {
        when {
            last == null -> Tag(stringResource(R.string.care_st_never), stringResource(R.string.care_st_last), valueColor = c.mute, height = 28.dp)
            doneToday -> Tag(stringResource(R.string.ed_today), stringResource(R.string.care_st_done), valueColor = c.acc, height = 28.dp)
            else -> {
                val ago = (today - last).toInt()
                // On the dock the title sits on the same line and needs the room: "12 days ago" says it.
                Tag(pluralStringResource(R.plurals.ed_days_ago, ago, ago), if (LocalPortrait.current) stringResource(R.string.care_st_done) else null, height = 28.dp)
            }
        }
    }
}

/**
 * A job's page: the manual's steps, numbered, and the clip from Ninja's video where it has one (only the
 * water filter: the "Getting started" video shows no cleaning or descaling). The main action marks the
 * job done today, or just closes the hidden-menu page.
 */
@Composable
private fun CareHelp(vm: LuxeViewModel, s: Map<String, String>, topic: String, startBuy: Boolean = false, onClose: () -> Unit) {
    val c = LocalLuxe.current
    val ctx = LocalContext.current
    val locale = LocalAppLocale.current
    val profile = LocalMachineProfile.current
    val due = LocalDate.now().plusMonths(FILTER_MONTHS).format(DateTimeFormatter.ofPattern("d MMMM yyyy", locale))
    val (title, steps) = when (topic) {
        "filter" -> stringResource(R.string.care_filter) to listOf(
            stringResource(R.string.ob_filter_1), stringResource(R.string.ob_filter_2), stringResource(R.string.ob_filter_3),
            stringResource(R.string.ob_date_1, due), stringResource(R.string.ob_date_2),
        )
        "clean" -> stringResource(R.string.care_clean) to listOf(R.string.care_clean_1, R.string.care_clean_2, R.string.care_clean_3, R.string.care_clean_4).map { stringResource(it) }
        "descale" -> stringResource(R.string.care_descale) to (
            if (profile.isMini) listOf(R.string.care_descale_1, R.string.care_descale_2_mini, R.string.care_descale_3_mini)
            else listOf(R.string.care_descale_1, R.string.care_descale_2, R.string.care_descale_3, R.string.care_descale_4, R.string.care_descale_5)
            ).map { stringResource(it) }
        else -> stringResource(R.string.care_menu) to buildList {
            when {
                profile.model == MachineModel.ES301 -> {
                    add(stringResource(R.string.care_menu_1_es301))
                    add(stringResource(R.string.care_menu_2_mini, 7))
                }
                profile.isMini -> {
                    add(stringResource(R.string.care_menu_1_plus))
                    add(stringResource(R.string.care_menu_2_mini, 8))
                }
                else -> {
                    add(stringResource(R.string.care_menu_1))
                    add(if (profile.hasTempButton) stringResource(R.string.care_menu_2_mini, 7) else stringResource(R.string.care_menu_2))
                }
            }
            add(stringResource(R.string.care_menu_3))
            add(stringResource(R.string.care_menu_4))
            if (profile.hasTempButton) add(stringResource(R.string.care_h06_button_hint))
            if (profile.isMini && profile.frothMode == FrothMode.AUTO) add(stringResource(R.string.care_froth_temp_tip))
        }
    }
    val key = when (topic) { "filter" -> CareKeys.FILTER; "clean" -> CareKeys.CLEAN; "descale" -> CareKeys.DESCALE; else -> null }
    val clipRev = ClipAssets.revision
    val hasClip = topic == "filter" && remember(profile.model, clipRev) { ClipAssets.hasClip(ctx, profile.model, "setup_06") }
    // What to buy opens in the phone's browser; the dock has none, so it shows a QR beside the steps.
    val gear = Gear.url(profile.model.id, locale.language)
    var buyQr by rememberSaveable { mutableStateOf(startBuy) }
    val portrait = LocalPortrait.current
    Leave({ H(title, 24.sp, maxLines = 1, minSize = 16.sp) }, onBack = onClose)
    val steps0: @Composable (Modifier) -> Unit = { box ->
        Column(
            box.glass(24.dp).padding(start = 22.dp, end = 18.dp, top = 16.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Lab(stringResource(R.string.care_help_from, profile.code))
                    if (!portrait) H(title, 26.sp, maxLines = 1)
                }
                if (key != null) LinkAction(stringResource(R.string.care_buy)) {
                    buyQr = !buyQr && (Kiosk.isOwner(ctx) || !Support.openInBrowser(ctx, gear))
                }
            }
            Column(
                if (portrait) Modifier else Modifier.weight(1f).fadeBottom(.88f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                steps.forEachIndexed { i, t ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        NumberDisc((i + 1).toString(), 30.dp)
                        Txt(t, Modifier.weight(1f).padding(top = 3.dp), size = 17.sp, color = c.ink, lineHeight = 23.sp)
                    }
                }
            }
            val doneToday = key != null && s[key]?.toLongOrNull() == LocalDate.now().toEpochDay()
            val label = when {
                key == null -> stringResource(R.string.care_help_ok)
                doneToday -> stringResource(R.string.care_help_ok)
                topic == "filter" -> stringResource(R.string.care_replaced_today)
                else -> stringResource(R.string.care_done_today)
            }
            BackNext(label, onBack = null, onNext = {
                if (key != null && !doneToday) toggleToday(vm, s, key)
                onClose()
            })
        }
    }
    val side: @Composable (Modifier) -> Unit = { fill ->
        if (buyQr) {
            Column(
                fill.then(if (portrait) Modifier else Modifier.width(260.dp)).glass(24.dp).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                QrCode(gear, 190.dp)
                Txt(stringResource(R.string.care_buy_qr), size = 16.sp, color = c.ink, lineHeight = 22.sp, maxLines = 4, minSize = 13.sp)
            }
        } else if (hasClip) {
            Box((if (portrait) fill.height(340.dp) else fill.width(300.dp)).clip(RoundedCornerShape(24.dp))) {
                Clip("setup_06", profile.model, 660f, 792f, playing = true, modifier = Modifier.fillMaxSize())
            }
        }
        // Community layer, kept beside the manual's steps and labelled: the manual has no error codes
        // (tip from the owner's Reddit thread, 2026-12-15).
        if (topic == "clean" && !buyQr) {
            Column(if (portrait) fill else fill.width(260.dp).verticalScroll(rememberScrollState())) {
                NoteCard(stringResource(R.string.care_clean_tip), size = 15.sp)
            }
        }
    }
    if (portrait) Sides(left = steps0, right = side)
    else Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        steps0(Modifier.weight(1f).fillMaxHeight())
        side(Modifier.fillMaxHeight())
    }
}

@Composable
private fun ColumnScope.MenuRow(n: Int, label: Int, value: String, last: Boolean = false, onClick: (() -> Unit)? = null) {
    val c = LocalLuxe.current
    Row(
        Modifier
            .then(if (LocalPortrait.current) Modifier.height(48.dp) else Modifier.weight(1f))
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.press(onClick = onClick) else Modifier)
            .drawBehind {
                if (!last) drawLine(c.line, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Txt("_h0$n", size = 14.sp, weight = FontWeight.SemiBold, color = c.mute, maxLines = 1)
        Txt(stringResource(label), Modifier.weight(1f), size = 14.sp, color = c.ink, maxLines = 1, minSize = 10.5.sp)
        H(value, 16.sp, color = if (onClick != null) c.ink else c.mute, maxLines = 1)
    }
}

/** "0.1.57" for a release's version code, in the same form as this build's versionName. */
private fun versionLabel(code: Int) = BuildConfig.VERSION_NAME.substringBeforeLast('.') + ".$code"

@Composable
private fun clock(ms: Long): String =
    formatClockTime(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalTime(), LocalAppLocale.current, LocalClock24h.current)

/** App version and updates: "Cerca aggiornamenti", plus what the 4-hour check found. */
@Composable
private fun UpdateRow(s: Map<String, String>) {
    val c = LocalLuxe.current
    val ctx = LocalContext.current
    val state by Updater.state.collectAsState()
    val done = s[UpdateKeys.DONE]?.split(':')?.takeIf { it.size == 2 && it[0] == BuildConfig.VERSION_CODE.toString() }
        ?.get(1)?.toLongOrNull()
    val tokenExp = s[UpdateKeys.TOKEN_EXP]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        ?.takeIf { it.isBefore(LocalDate.now().plusDays(30)) }

    var line: String = when (val u = state) {
        UpdateState.NotConfigured -> stringResource(R.string.upd_not_configured)
        UpdateState.Idle -> done?.let { stringResource(R.string.upd_done, roastLabel(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()), clock(it)) }
            ?: stringResource(R.string.upd_idle)
        UpdateState.Checking -> stringResource(R.string.upd_checking)
        is UpdateState.UpToDate -> stringResource(R.string.upd_up_to_date, clock(u.atMs))
        is UpdateState.Available -> stringResource(R.string.upd_available, versionLabel(u.release.code))
        is UpdateState.Downloading -> stringResource(R.string.upd_downloading, versionLabel(u.release.code), (u.progress * 100).toInt())
        is UpdateState.Ready -> stringResource(R.string.upd_ready, versionLabel(u.release.code))
        is UpdateState.Installing -> stringResource(R.string.upd_installing, versionLabel(u.release.code))
        is UpdateState.Failed -> stringResource(R.string.upd_failed, u.reason)
    }
    // First, so the row never cuts it off.
    if (tokenExp != null) line = stringResource(R.string.upd_token_exp, roastLabel(tokenExp.toEpochDay())) + " · " + line
    val warn = state is UpdateState.Failed || state is UpdateState.Ready || state is UpdateState.Available || tokenExp != null

    val portrait = LocalPortrait.current
    val words: @Composable (Modifier) -> Unit = { m ->
        Column(m, verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Txt(stringResource(R.string.upd_title, BuildConfig.VERSION_NAME), size = 14.sp, weight = FontWeight.Bold, maxLines = 1)
            Txt(line, size = if (portrait) 14.sp else 12.sp, color = if (warn) c.acc else c.mute, maxLines = if (portrait) 3 else 2, minSize = if (portrait) TextUnit.Unspecified else 11.sp)
        }
    }
    val action: @Composable () -> Unit = {
        val ready = (state as? UpdateState.Ready) ?: (state as? UpdateState.Failed)?.ready
        val available = state as? UpdateState.Available
        if (available != null) {
            Cta(stringResource(R.string.upd_download), Modifier.width(196.dp), height = 40.dp, fontSize = 15.sp) { Updater.openInBrowser(ctx, available.release) }
        } else if (ready != null) {
            Cta(stringResource(R.string.upd_install), Modifier.width(196.dp), height = 40.dp, fontSize = 15.sp) { Updater.install(ctx, ready) }
        } else {
            val busy = state is UpdateState.Checking || state is UpdateState.Downloading || state is UpdateState.Installing
            Ghost(
                stringResource(R.string.upd_check), Modifier.width(196.dp), height = 40.dp, icon = Icons.Refresh,
                enabled = Updater.configured && !busy,
            ) { Updater.check(ctx) }
        }
    }
    if (portrait) Column(Modifier.fillMaxWidth().glass(22.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { words(Modifier); action() }
    else Row(
        Modifier.fillMaxWidth().height(52.dp).glass(22.dp).padding(start = 18.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) { words(Modifier.weight(1f)); action() }
}
