package com.luxe.companion.ui.screens

import com.luxe.companion.ui.components.LocalPortrait
import com.luxe.companion.ui.components.Paged
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.BuildConfig
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.Support
import com.luxe.companion.kiosk.Kiosk
import com.luxe.companion.scale.ScaleCheck
import com.luxe.companion.scale.ScaleCheck.Stage
import com.luxe.companion.scale.ScaleCheck.Why
import com.luxe.companion.scale.ScaleLink
import com.luxe.companion.scale.Timemore
import com.luxe.companion.ui.components.Clip
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.LinkAction
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.OkMark
import com.luxe.companion.ui.components.QrCode
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.LocalAppLocale
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LocalMachineProfile
import kotlinx.coroutines.delay

/** How long the list may stay empty before the guide says what to check. */
private const val PATIENCE_MS = 12_000L

/**
 * "Does your scale work with Luxe?" (rules in [ScaleCheck]): at the left what to do or what the scale says, at the right the
 * question and its answers. It ends with the scale paired, or with a report that may get it supported.
 */
@Composable
internal fun ScaleGuide(vm: LuxeViewModel, check: ScaleCheck = vm.scaleCheck, mail: String = Support.MAIL, onDone: () -> Unit) {
    val c = LocalLuxe.current
    val ctx = LocalContext.current
    BackHandler(onBack = onDone)
    DisposableEffect(Unit) { onDispose { check.leave() } }

    var problem by remember { mutableStateOf<Int?>(null) }
    var refused by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        refused = !granted.values.all { it }
        problem = when {
            refused -> if (Build.VERSION.SDK_INT >= 31) R.string.sg_perm else R.string.sg_perm_loc
            !vm.scale.bluetoothOn -> R.string.scale_set_bt
            vm.scale.locationMissing -> R.string.scale_set_loc
            else -> null
        }
        if (problem == null) check.look()
    }
    fun search() = ask.launch(ScaleLink.PERMISSIONS)

    // A report opens in the browser; the dock has none, so another phone reads it from a code.
    var code by remember { mutableStateOf(false) }
    LaunchedEffect(check.stage) { code = false }
    fun ask(messages: Int) = check.run { if (mail.isEmpty()) report(BuildConfig.VERSION_NAME, messages) else mail(mail, BuildConfig.VERSION_NAME, messages) }
    fun send() {
        val sent = !Kiosk.isOwner(ctx) && if (mail.isEmpty()) Support.openInBrowser(ctx, ask(20)) else Support.openMail(ctx, ask(20))
        if (!sent) code = true
    }

    val name = check.picked?.name.orEmpty()
    Paged(leftWidth = 320.dp, topHeight = 300.dp, gap = if (LocalPortrait.current) 14.dp else 28.dp, picture = { box ->
        val shape = RoundedCornerShape(26.dp)
        Box(box.clip(shape).glass(shape), contentAlignment = Alignment.Center) {
            when {
                check.stage == Stage.COMPARE -> LiveNumber(check)
                check.stage == Stage.WORKS -> OkMark(132.dp)
                code -> QrCode(ask(6), 270.dp)
                else -> Clip(
                    "scale_cup", LocalMachineProfile.current.model, 600f, 600f, playing = check.stage != Stage.NOT_YET,
                    modifier = Modifier.fillMaxSize(), dim = if (check.stage == Stage.NOT_YET) .55f else 0f,
                )
            }
        }
    }, words = { box ->
        Column(box) {
            Row(
                Modifier.press(onClick = onDone).height(40.dp).padding(end = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LuxeIcon(Icons.Back, 18.dp, c.acc)
                Txt(stringResource(R.string.set_title), size = 16.sp, weight = FontWeight.SemiBold, color = c.soft, maxLines = 1)
            }
            AnimatedContent(
                check.stage, Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "scaleGuide",
            ) { stage ->
                Column(Modifier.fillMaxSize()) {
                    when (stage) {
                        Stage.START -> {
                            Words(stringResource(R.string.sg_title), stringResource(problem ?: R.string.sg_start), problem != null)
                            if (problem == null) Txt(stringResource(R.string.sg_known), Modifier.padding(top = 14.dp), size = 15.sp, lineHeight = 21.sp, color = c.mute)
                            Spacer(Modifier.weight(1f))
                            if (refused) {
                                // Android asks twice at most, then only its settings can change the answer.
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    LinkAction(stringResource(R.string.sg_settings), arrow = false) {
                                        runCatching {
                                            ctx.startActivity(
                                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                            )
                                        }
                                    }
                                    Cta(stringResource(R.string.gem_retry), Modifier.weight(1f)) { search() }
                                }
                            } else Cta(stringResource(if (problem == null) R.string.sg_search else R.string.gem_retry), Modifier.fillMaxWidth()) { search() }
                        }
                        Stage.LOOKING -> {
                            var late by remember { mutableStateOf(false) }
                            LaunchedEffect(Unit) { delay(PATIENCE_MS); late = true }
                            val none = check.near.isEmpty()
                            Words(stringResource(R.string.sg_which), stringResource(if (check.deaf) R.string.sg_deaf else if (none && late) R.string.sg_none else R.string.sg_which_d), check.deaf)
                            if (check.deaf) {
                                Spacer(Modifier.weight(1f))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    LinkAction(stringResource(R.string.sg_settings), arrow = false) {
                                        runCatching { ctx.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                    }
                                    Cta(stringResource(R.string.gem_retry), Modifier.weight(1f)) { search() }
                                }
                                return@Column
                            }
                            Searching()
                            // Six at most, two to a row: they fit without scrolling.
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                check.near.chunked(2).forEach { two ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        two.forEach { n -> Ghost(n.name, Modifier.weight(1f), height = 48.dp) { check.pick(n) } }
                                        if (two.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                        Stage.TRYING -> {
                            Words(stringResource(R.string.sg_trying, name), stringResource(R.string.sg_trying_d))
                            Searching()
                        }
                        Stage.COMPARE -> {
                            val unit = check.reading?.grams == null
                            // A scale with no display of its own can only be asked for a number that makes sense.
                            val blind = Timemore.hasNoDisplay(name)
                            // 0 on both sides proves nothing: no question, and no buttons, until something is on it (owner, 2026-12-24).
                            if (unit || !check.loaded) Words(
                                stringResource(R.string.sg_put),
                                stringResource(if (unit) R.string.scale_unit else if (blind) R.string.sg_put_known else R.string.sg_put_d), unit,
                            ) else {
                                Words(stringResource(if (blind) R.string.sg_sense else R.string.sg_same), stringResource(if (blind) R.string.sg_sense_d else R.string.sg_same_d))
                                Spacer(Modifier.weight(1f))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Ghost(stringResource(R.string.sg_no), Modifier.width(120.dp), height = 56.dp) { check.same(false) }
                                    Cta(stringResource(if (blind) R.string.sg_sense_yes else R.string.sg_yes), Modifier.weight(1f)) {
                                        check.same(true)?.let { vm.put(LuxeViewModel.SCALE_ADDRESS, it) }
                                    }
                                }
                            }
                        }
                        Stage.WORKS -> {
                            Words(stringResource(R.string.sg_works), stringResource(R.string.sg_works_d))
                            Spacer(Modifier.weight(1f))
                            Cta(stringResource(R.string.rc_done), Modifier.fillMaxWidth(), onClick = onDone)
                        }
                        Stage.NOT_YET -> {
                            val busy = check.why == Why.REFUSED
                            Words(
                                stringResource(if (busy) R.string.sg_refused else R.string.sg_not),
                                stringResource(
                                    when (check.why) {
                                        Why.REFUSED -> if (Timemore.isScale(name)) R.string.sg_refused_pair else R.string.sg_refused_d
                                        Why.SILENT -> R.string.sg_silent_d
                                        Why.OTHER -> R.string.sg_other_d
                                        Why.WRONG -> R.string.sg_wrong_d
                                    },
                                    name,
                                ),
                            )
                            if (!busy) Txt(
                                stringResource(if (mail.isEmpty()) { if (code) R.string.sg_report_qr else R.string.sg_report_d } else if (code) R.string.sg_mail_qr else R.string.sg_mail_d),
                                Modifier.padding(top = 14.dp), size = 15.sp, lineHeight = 21.sp, color = if (code) c.acc else c.mute,
                            )
                            Spacer(Modifier.weight(1f))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (busy || code) Cta(stringResource(if (busy) R.string.gem_retry else R.string.rc_done), Modifier.weight(1f)) { if (busy) search() else onDone() }
                                else {
                                    LinkAction(stringResource(R.string.gem_retry), arrow = false) { search() }
                                    Cta(stringResource(if (mail.isEmpty()) R.string.sg_report else R.string.sg_mail), Modifier.weight(1f)) { send() }
                                }
                            }
                        }
                    }
                }
            }
        }
    })
}

@Composable
private fun Words(title: String, text: String, strong: Boolean = false) {
    val c = LocalLuxe.current
    H(title, 30.sp, Modifier.padding(top = 14.dp), maxLines = 2, minSize = 22.sp)
    Txt(text, Modifier.padding(top = 12.dp), size = 18.sp, lineHeight = 26.sp, color = if (strong) c.acc else c.soft)
}

/** Something is going on: an amber light runs along a line. */
@Composable
private fun Searching() {
    val c = LocalLuxe.current
    val at by rememberInfiniteTransition(label = "search").animateFloat(0f, 1f, infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "search")
    Canvas(Modifier.padding(vertical = 18.dp).fillMaxWidth().height(4.dp)) {
        val r = CornerRadius(size.height / 2)
        val w = size.width * .22f
        drawRoundRect(c.track, cornerRadius = r)
        drawRoundRect(c.fill, Offset((size.width - w) * at, 0f), Size(w, size.height), r)
    }
}

/** What Luxe hears, as big as on the scale's own display. */
@Composable
private fun LiveNumber(check: ScaleCheck) {
    val c = LocalLuxe.current
    val g = check.reading?.grams
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
        H(
            if (g == null) "—" else "%.1f".format(LocalAppLocale.current, g), 84.sp, Modifier.weight(1f, fill = false).padding(start = 16.dp),
            color = if (check.comparable) c.acc else c.ink, tabular = true, maxLines = 1, minSize = 48.sp,
        )
        Txt(stringResource(R.string.g), Modifier.padding(end = 16.dp, bottom = 16.dp), size = 26.sp, weight = FontWeight.SemiBold, color = c.mute, align = TextAlign.Start)
    }
}
