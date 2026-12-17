package com.luxe.companion.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.BuildConfig
import com.luxe.companion.GEMINI_KEY
import com.luxe.companion.geminiKey
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.db.PuckEntity
import com.luxe.companion.data.db.file
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.puck.CameraPhoto
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import java.io.File
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.components.steel
import com.luxe.companion.ui.theme.DmSans
import com.luxe.companion.ui.theme.LocalLuxe
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import com.luxe.companion.ui.components.BangDisc
import com.luxe.companion.ui.components.Pill
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.Icons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val HM = DateTimeFormatter.ofPattern("HH:mm")

/**
 * Puck check, one stage at a time: before brewing from the guide, after brewing from the timer (the other stage is
 * never shown). Left: how the photo gets here, a one-time QR for another phone and, on a phone that has one, this
 * phone's own camera (the screen's one Cta). Right: what is happening, waiting → receiving or preparing → analysing →
 * the verdict. Leaving is the round back button, not an action. The upload server runs only while this screen is open.
 */
@Composable
fun PuckScreen(vm: LuxeViewModel, afterShot: Boolean, onContinue: () -> Unit) {
    val c = LocalLuxe.current
    val pucks by vm.pucks.collectAsState()
    val settings by vm.settings.collectAsState()
    val incomingNow by vm.puckIncoming.collectAsState()
    val incoming = PreviewHooks.incoming ?: incomingNow
    val opened = remember { System.currentTimeMillis() - 30 * 60_000L }
    val stage = if (afterShot) "after" else "before"

    DisposableEffect(Unit) {
        vm.startPuckServer()
        onDispose { vm.stopPuckServer() }
    }
    val cur = pucks.firstOrNull { it.atMillis >= opened && it.stage == stage }
    // A new URL whenever the last one was used.
    var url by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(cur?.id) {
        kotlinx.coroutines.delay(150) // let the server socket open
        url = PreviewHooks.fakeUrl ?: vm.puckUrl(stage)
    }
    // A photo in: the left card shows it; "Retake" brings the QR and the camera back.
    var retake by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(cur?.id) { retake = false }
    val capture = cur == null || retake || incoming != null

    // One device: take the photo with this phone's camera instead of scanning our own QR. Not on a kiosk dock
    // (lock task blocks the camera app, and the dock's camera is too weak for pucks anyway).
    val ctx = LocalContext.current
    val camera = remember { canUseCamera(ctx) }
    var camFile by rememberSaveable { mutableStateOf<String?>(null) }
    val shoot = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = camFile?.let(::File)
        camFile = null
        if (ok && f != null) vm.addCameraPuck(stage, f)
    }
    val takePhoto = {
        runCatching {
            val (f, uri) = CameraPhoto.target(ctx)
            camFile = f.path
            shoot.launch(uri)
        }
        Unit
    }
    val hasKey = geminiKey(settings) != null

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        /* ----- left: back + title, then the QR (or the photo once it is in) ----- */
        Column(Modifier.width(300.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BackButton(onContinue)
                H(stringResource(if (afterShot) R.string.pk_after_brew else R.string.pk_before_brew), 24.sp, Modifier.weight(1f), maxLines = 1, minSize = 18.sp)
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (capture) QrCard(url) else PhotoCard(cur!!)
            }
        }

        /* ----- right: what is happening, then this phone's camera ----- */
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f).fillMaxWidth().glass(24.dp).padding(horizontal = 22.dp, vertical = 18.dp)) {
                when {
                    incoming != null -> Status(
                        Icons.Camera,
                        stringResource(if (incoming == "preparing") R.string.pk_preparing else R.string.pk_receiving), null, busy = true,
                    )
                    capture -> Status(
                        Icons.Camera,
                        stringResource(if (afterShot) R.string.pk_waiting_after else R.string.pk_waiting_before),
                        stringResource(if (camera) R.string.pk_hint_qr_cam else R.string.pk_hint_qr), busy = true,
                    )
                    cur!!.verdict == null || cur.id in vm.analysing -> Status(Icons.Camera, stringResource(R.string.pk_analysing), null, busy = true)
                    else -> Verdict(cur, hasKey)
                }
                if (!hasKey) {
                    Txt(
                        stringResource(R.string.pk_nokey_short), Modifier.padding(top = 8.dp),
                        size = 14.sp, color = c.mute, lineHeight = 18.sp, maxLines = 2, minSize = 12.sp,
                    )
                    // A key built in from local.properties needs no field on the dock.
                    if (BuildConfig.GEMINI_KEY.isBlank()) KeyField(false) { vm.put(GEMINI_KEY, it.trim()) }
                }
            }
            if ((camera && incoming == null) || !capture) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
                    if (!capture) Ghost(stringResource(R.string.pk_retake), icon = Icons.Camera) { retake = true }
                    if (camera && capture && incoming == null) Cta(stringResource(R.string.pk_this_phone), Modifier.width(320.dp), onClick = takePhoto)
                }
            }
        }
    }
}

/** The QR another phone scans (same Wi-Fi), or why there is none. */
@Composable
private fun QrCard(url: String?) {
    val c = LocalLuxe.current
    Column(
        Modifier.fillMaxSize().glass(24.dp).padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Lab(stringResource(R.string.pk_scan))
        if (url == null) {
            Box(Modifier.size(56.dp).clip(CircleShape).background(c.chip), contentAlignment = Alignment.Center) { LuxeIcon(Icons.Wifi, 26.dp, c.mute) }
            Txt(
                stringResource(R.string.pk_no_wifi), size = 15.sp, color = c.soft, lineHeight = 20.sp,
                align = androidx.compose.ui.text.style.TextAlign.Center,
            )
        } else {
            AnimatedContent(url, transitionSpec = { (fadeIn(tween(300)) + scaleIn(initialScale = .92f)) togetherWith fadeOut(tween(120)) }, label = "qr") { Qr(it, 188.dp) }
            // The other phone must reach this address: same Wi-Fi, not mobile data.
            Txt(
                stringResource(R.string.pk_same_wifi, url.substringAfter("//").substringBefore("/p/")),
                size = 13.sp, lineHeight = 17.sp, color = c.mute, maxLines = 2, minSize = 11.sp,
                align = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

/** The right panel while there is no verdict yet: one icon, one line, maybe one hint, a pulse while it waits. */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.Status(icon: com.luxe.companion.ui.components.IconSpec, title: String, hint: String?, busy: Boolean) {
    val c = LocalLuxe.current
    Column(
        Modifier.weight(1f).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(c.chip), contentAlignment = Alignment.Center) { LuxeIcon(icon, 28.dp, c.soft) }
        H(title, 24.sp, maxLines = 2, minSize = 18.sp)
        if (hint != null) Txt(hint, size = 16.sp, color = c.soft, lineHeight = 22.sp, maxLines = 2, align = androidx.compose.ui.text.style.TextAlign.Center)
        if (busy) Dots()
    }
}

/** The verdict: Gemini's (or the photo checks') headline and up to five checks. */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.Verdict(p: PuckEntity, hasKey: Boolean) {
    val c = LocalLuxe.current
    Lab(stringResource(R.string.pk_verdict))
    Column(Modifier.weight(1f).padding(top = 6.dp).verticalScroll(rememberScrollState())) {
        H(p.verdict.orEmpty(), 22.sp, Modifier.padding(bottom = 6.dp), maxLines = 3, minSize = 16.sp)
        p.checks.orEmpty().lines().filter { it.isNotBlank() }.take(5).forEach { Check(it) }
    }
    if (hasKey) Txt(stringResource(R.string.pk_rules), Modifier.padding(top = 8.dp), size = 13.sp, color = c.mute, lineHeight = 17.sp, maxLines = 2, minSize = 11.sp)
}

@Composable
private fun Qr(url: String, size: androidx.compose.ui.unit.Dp) = com.luxe.companion.ui.components.QrCode(url, size)

/** A camera app is there and the phone is not locked into the kiosk (lock task would block it). */
private fun canUseCamera(ctx: Context): Boolean {
    if (PreviewHooks.forceCamera != null) return PreviewHooks.forceCamera == true
    val am = ctx.getSystemService(ActivityManager::class.java)
    if (am != null && am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE) return false
    return Intent(MediaStore.ACTION_IMAGE_CAPTURE).resolveActivity(ctx.packageManager) != null
}

/** Screenshot tests: Robolectric has no camera app. */
object PreviewHooks { var forceCamera: Boolean? = null; var fakeUrl: String? = null; var incoming: String? = null }

@Composable
private fun Dots() {
    val c = LocalLuxe.current
    val t = rememberInfiniteTransition(label = "dots")
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        for (i in 0..2) {
            val a by t.animateFloat(.25f, 1f, infiniteRepeatable(tween(600, delayMillis = i * 200), RepeatMode.Reverse), label = "d$i")
            Box(Modifier.size(5.dp).clip(CircleShape).background(c.acc.copy(alpha = a)))
        }
    }
}

/** The photo that came in, round in the steel bezel, with when it arrived. */
@Composable
private fun PhotoCard(p: PuckEntity) {
    val c = LocalLuxe.current
    val filesDir = LocalContext.current.filesDir
    val bmp by produceState<ImageBitmap?>(null, p.path) {
        value = withContext(Dispatchers.IO) {
            val o = BitmapFactory.Options().apply { inSampleSize = 2 }
            BitmapFactory.decodeFile(p.file(filesDir).path, o)?.asImageBitmap()
        }
    }
    Column(
        Modifier.fillMaxSize().glass(24.dp).padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Txt(stringResource(R.string.pk_received, Instant.ofEpochMilli(p.atMillis).atZone(ZoneId.systemDefault()).format(HM)), size = 14.sp, color = c.mute, maxLines = 1)
        // The photo takes all the height that is left.
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
            val d = minOf(maxWidth, maxHeight)
            Box(Modifier.size(d).steel(), contentAlignment = Alignment.Center) {
                bmp?.let { Image(it, null, Modifier.size(d * .86f).clip(CircleShape), contentScale = ContentScale.Crop) }
            }
        }
    }
}

@Composable
private fun Check(line: String) {
    val c = LocalLuxe.current
    val ok = line.startsWith("+")
    Row(
        Modifier.fillMaxWidth().drawBehind { drawLine(c.line, Offset(0f, size.height), Offset(size.width, size.height), 1f) }.padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (ok) Box(Modifier.padding(top = 1.dp).size(18.dp), contentAlignment = Alignment.Center) { LuxeIcon(Icons.Check, 16.dp, c.soft) }
        else Box(Modifier.padding(top = 1.dp)) { BangDisc(18.dp) }
        Txt(line.drop(1), size = 14.sp, color = if (ok) c.soft else c.ink, weight = if (ok) FontWeight.Normal else FontWeight.SemiBold, lineHeight = 19.sp)
    }
}

/** Gemini API key entry (the owner supplies it; free tier). Stored in the app's settings only. */
@Composable
private fun KeyField(hasKey: Boolean, onSave: (String) -> Unit) {
    val c = LocalLuxe.current
    var open by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    if (!open) {
        Txt(
            stringResource(if (hasKey) R.string.pk_key_set else R.string.pk_key_none),
            Modifier.press { open = true }.padding(top = 8.dp),
            size = 15.sp, color = if (hasKey) c.mute else c.acc, weight = FontWeight.SemiBold,
        )
    } else {
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(14.dp)).background(c.well).padding(horizontal = 10.dp), contentAlignment = Alignment.CenterStart) {
                if (text.isEmpty()) Txt(stringResource(R.string.pk_key_hint), size = 14.sp, color = c.mute, maxLines = 1)
                BasicTextField(
                    text, { text = it }, singleLine = true,
                    textStyle = TextStyle(color = c.ink, fontSize = 14.sp, fontFamily = DmSans),
                    cursorBrush = SolidColor(c.acc),
                )
            }
            Txt(
                stringResource(R.string.pk_key_save),
                Modifier.press { onSave(text); text = ""; open = false },
                size = 15.sp, color = c.acc, weight = FontWeight.Bold,
            )
        }
    }
}
