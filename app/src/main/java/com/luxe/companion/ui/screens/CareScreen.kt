package com.luxe.companion.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.BrewPrefs
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.InfoRow
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.BuildConfig
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.update.UpdateKeys
import com.luxe.companion.update.UpdateState
import com.luxe.companion.update.Updater
import androidx.compose.ui.platform.LocalContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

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
 * the hidden menu as a reference, with the values the owner set on the machine.
 */
@Composable
fun CareScreen(vm: LuxeViewModel) {
    val c = LocalLuxe.current
    val s by vm.settings.collectAsState()
    val bean by vm.activeBean.collectAsState()
    val today = LocalDate.now()
    val hd = s[CareKeys.HD]?.toIntOrNull()

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth().height(34.dp), verticalAlignment = Alignment.CenterVertically) {
                H(stringResource(R.string.care_title), 27.sp, Modifier.weight(1f))
                Txt(stringResource(R.string.care_lights), size = 11.sp, color = c.mute)
            }

            val fitted = s[CareKeys.FILTER]?.toLongOrNull()?.let { LocalDate.ofEpochDay(it) }
            CareCard(
                title = stringResource(R.string.care_filter),
                action = stringResource(R.string.care_replaced),
                onAction = { vm.put(CareKeys.FILTER, today.toEpochDay().toString()) },
            ) {
                if (fitted == null) {
                    Txt(stringResource(R.string.care_filter_none), size = 11.sp, color = c.soft)
                } else {
                    val due = fitted.plusMonths(FILTER_MONTHS)
                    val late = today.isAfter(due)
                    Txt(
                        stringResource(
                            if (late) R.string.care_filter_late else R.string.care_filter_on,
                            roastLabel(fitted.toEpochDay()), roastLabel(due.toEpochDay()),
                        ),
                        size = 11.sp, color = if (late) c.acc else c.soft,
                    )
                    val total = (due.toEpochDay() - fitted.toEpochDay()).toFloat()
                    val used = ((today.toEpochDay() - fitted.toEpochDay()) / total).coerceIn(0f, 1f)
                    val w by animateFloatAsState(used, tween(900), label = "filter")
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(c.track)) {
                        Box(Modifier.fillMaxWidth(w.coerceAtLeast(.02f)).fillMaxHeight().background(c.fill))
                    }
                }
            }
            LoggedCard(vm, s, CareKeys.CLEAN, R.string.care_clean, R.string.care_clean_how, extra = null)
            LoggedCard(vm, s, CareKeys.DESCALE, R.string.care_descale, R.string.care_descale_how, extra = hd?.let { stringResource(R.string.care_hd, it) })
            UpdateRow(s)
        }

        /* ----- hidden menu ----- */
        Column(
            Modifier.width(262.dp).fillMaxHeight().glass(24.dp).padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
        ) {
            Lab(stringResource(R.string.care_menu))
            Txt(stringResource(R.string.care_menu_hint), Modifier.padding(top = 4.dp), size = 10.sp, color = c.mute, lineHeight = 13.sp)
            Column(Modifier.weight(1f).padding(top = 2.dp), verticalArrangement = Arrangement.SpaceEvenly) {
                fun cycle(key: String, options: List<String>, default: String) {
                    val cur = s[key] ?: default
                    vm.put(key, options[(options.indexOf(cur) + 1) % options.size])
                }
                MenuRow(1, R.string.h01, s[CareKeys.h(1)] ?: "ON") { cycle(CareKeys.h(1), listOf("ON", "OFF"), "ON") }
                MenuRow(2, R.string.h02, s[CareKeys.h(2)] ?: "OFF") { cycle(CareKeys.h(2), listOf("OFF", "ON"), "OFF") }
                MenuRow(3, R.string.h03, s[CareKeys.h(3)] ?: "ON") { cycle(CareKeys.h(3), listOf("ON", "OFF"), "ON") }
                MenuRow(4, R.string.h04, "NO")
                MenuRow(5, R.string.h05, "NO")
                MenuRow(6, R.string.h06, BrewPrefs.temp(s, BrewPrefs.scope(bean)).label)
                MenuRow(7, R.string.h07, s[CareKeys.h(7)] ?: "M") { cycle(CareKeys.h(7), listOf("LO", "M", "HI"), "M") }
                MenuRow(8, R.string.h08, hd?.let { "hd $it" } ?: "—", last = true) {
                    vm.put(CareKeys.HD, (((hd ?: -1) + 1) % 6).toString())
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.CareCard(
    title: String,
    action: String,
    onAction: () -> Unit,
    status: (@Composable RowScope.() -> Unit)? = null,
    body: @Composable ColumnScope.() -> Unit,
) {
    Row(
        Modifier.weight(1f).fillMaxWidth().glass(20.dp).padding(start = 16.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            // The status (last time done) sits beside the title, so the card keeps a line for the app row.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Txt(title, size = 14.sp, weight = FontWeight.Bold, maxLines = 1)
                status?.invoke(this)
            }
            body()
        }
        Ghost(action, Modifier.width(104.dp), height = 44.dp, onClick = onAction)
    }
}

@Composable
private fun ColumnScope.LoggedCard(vm: LuxeViewModel, s: Map<String, String>, key: String, title: Int, how: Int, extra: String?) {
    val c = LocalLuxe.current
    val last = s[key]?.toLongOrNull()
    val today = LocalDate.now().toEpochDay()
    val doneToday = last == today
    CareCard(
        title = stringResource(title),
        action = stringResource(if (doneToday) R.string.care_undo else R.string.care_log_clean),
        onAction = {
            // "Annulla" restores the previous date, kept aside when logging.
            if (doneToday) vm.put(key, s["$key.prev"] ?: "")
            else {
                last?.let { vm.put("$key.prev", it.toString()) }
                vm.put(key, today.toString())
            }
        },
        status = {
            Txt(
                listOfNotNull(
                    last?.let { stringResource(R.string.care_last, roastLabel(it)) } ?: stringResource(R.string.care_never),
                    extra,
                ).joinToString(" · "),
                Modifier.weight(1f, fill = false),
                size = 11.sp, color = if (doneToday) c.acc else c.mute, maxLines = 1,
            )
        },
    ) {
        Txt(stringResource(how), size = 11.sp, color = c.soft, lineHeight = 14.sp)
    }
}

@Composable
private fun MenuRow(n: Int, label: Int, value: String, note: String? = null, last: Boolean = false, onClick: (() -> Unit)? = null) {
    val c = LocalLuxe.current
    InfoRow("_h0$n  " + stringResource(label), last = last, onClick = onClick) {
        if (note != null) Txt(note, size = 9.sp, color = c.mute, maxLines = 1)
        Txt(value, size = 12.sp, weight = FontWeight.Bold, color = if (onClick != null) c.ink else c.soft, maxLines = 1)
    }
}

/** "0.1.57" for a release's version code, in the same form as this build's versionName. */
private fun versionLabel(code: Int) = BuildConfig.VERSION_NAME.substringBeforeLast('.') + ".$code"

private fun clock(ms: Long): String =
    Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm"))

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
        is UpdateState.Downloading -> stringResource(R.string.upd_downloading, versionLabel(u.release.code), (u.progress * 100).toInt())
        is UpdateState.Ready -> stringResource(R.string.upd_ready, versionLabel(u.release.code))
        is UpdateState.Installing -> stringResource(R.string.upd_installing, versionLabel(u.release.code))
        is UpdateState.Failed -> stringResource(R.string.upd_failed, u.reason)
    }
    // First, so the one-line row never cuts it off.
    if (tokenExp != null) line = stringResource(R.string.upd_token_exp, roastLabel(tokenExp.toEpochDay())) + " · " + line
    val warn = state is UpdateState.Failed || state is UpdateState.Ready || tokenExp != null

    Row(
        Modifier.fillMaxWidth().heightIn(min = 46.dp).glass(20.dp).padding(start = 16.dp, end = 5.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Txt(stringResource(R.string.upd_title, BuildConfig.VERSION_NAME), size = 12.sp, weight = FontWeight.Bold)
            // One line normally; a failure reason may take two.
            Txt(line, size = 11.sp, color = if (warn) c.acc else c.soft, maxLines = if (state is UpdateState.Failed) 2 else 1, lineHeight = 13.sp)
        }
        val ready = (state as? UpdateState.Ready) ?: (state as? UpdateState.Failed)?.ready
        if (ready != null) {
            Cta(stringResource(R.string.upd_install), Modifier.width(156.dp), height = 36.dp, fontSize = 13.sp) {
                Updater.install(ctx, ready)
            }
        } else {
            val busy = state is UpdateState.Checking || state is UpdateState.Downloading || state is UpdateState.Installing
            Ghost(
                stringResource(R.string.upd_check),
                Modifier.width(156.dp),
                height = 36.dp,
                enabled = Updater.configured && !busy,
            ) { Updater.check(ctx) }
        }
    }
}
