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
 * Puck check: the dock shows a one-time QR, the owner photographs the portafilter with the Pixel,
 * the photo arrives here and gets our photo checks plus, with a key, a Gemini verdict.
 * The upload server runs only while this screen is open.
 */
@Composable
fun PuckScreen(vm: LuxeViewModel, afterShot: Boolean, onContinue: () -> Unit) {
    val c = LocalLuxe.current
    val pucks by vm.pucks.collectAsState()
    val settings by vm.settings.collectAsState()
    val opened = remember { System.currentTimeMillis() - 30 * 60_000L }
    var stage by rememberSaveable { mutableStateOf(if (afterShot) "after" else "before") }

    DisposableEffect(Unit) {
        vm.startPuckServer()
        onDispose { vm.stopPuckServer() }
    }
    val recent = pucks.filter { it.atMillis >= opened }
    val before = recent.firstOrNull { it.stage == "before" }
    val after = recent.firstOrNull { it.stage == "after" }
    // A new URL whenever the stage changes or the last one was used.
    val used = (if (stage == "before") before else after)?.id
    var url by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(stage, used) {
        kotlinx.coroutines.delay(150) // let the server socket open
        url = PreviewHooks.fakeUrl ?: vm.puckUrl(stage)
    }
    // Before photo in: the next one to scan is the after photo.
    LaunchedEffect(before?.id) { if (before != null && stage == "before" && after == null && afterShot) stage = "after" }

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

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        /* ----- QR ----- */
        Column(Modifier.width(232.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(
                Modifier.weight(1f).fillMaxWidth().glass(24.dp).padding(horizontal = 14.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Lab(stringResource(R.string.pk_scan))
                val u = url
                if (u == null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(56.dp).clip(CircleShape).background(c.chip), contentAlignment = Alignment.Center) {
                            LuxeIcon(Icons.Wifi, 26.dp, c.mute)
                        }
                        Txt(
                            stringResource(R.string.pk_no_wifi), size = 16.sp, color = c.soft, lineHeight = 22.sp,
                            align = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                } else {
                    AnimatedContent(u, transitionSpec = { (fadeIn(tween(300)) + scaleIn(initialScale = .92f)) togetherWith fadeOut(tween(120)) }, label = "qr") { Qr(it, if (camera) 164.dp else 196.dp) }
                    // The Pixel must reach this address: same Wi-Fi, not mobile data.
                    Txt(
                        stringResource(R.string.pk_same_wifi, u.substringAfter("//").substringBefore("/p/")),
                        size = 14.sp, lineHeight = 18.sp, color = c.mute, maxLines = 3, minSize = 12.sp,
                        align = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Dots()
                    Txt(stringResource(if (stage == "before") R.string.pk_waiting_before else R.string.pk_waiting_after), size = 14.sp, weight = FontWeight.Medium, color = c.soft, maxLines = 2)
                }
            }
            if (camera) {
                Ghost(stringResource(R.string.pk_this_phone), Modifier.fillMaxWidth(), icon = Icons.Camera) {
                    runCatching {
                        val (f, uri) = CameraPhoto.target(ctx)
                        camFile = f.path
                        shoot.launch(uri)
                    }
                }
            }
        }

        /* ----- one photo at a time; the other stage is a floating pill ----- */
        Box(Modifier.weight(1f).fillMaxHeight()) {
            val cur = if (stage == "before") before else after
            PhotoCard(
                stringResource(if (stage == "before") R.string.pk_before_brew else R.string.pk_after_brew), cur,
                hint = stringResource(
                    if (camera) (if (stage == "before") R.string.pk_photo_first else R.string.pk_photo_again)
                    else if (stage == "before") R.string.pk_scan_first else R.string.pk_scan_again,
                ),
            )
            val other = if (stage == "before") after else before
            // Before photo in: offer the after one. Otherwise switch to whichever other photo exists.
            val label = when {
                stage == "before" && before != null && after == null -> stringResource(R.string.pk_add_after)
                other != null -> stringResource(if (stage == "before") R.string.pk_see_after else R.string.pk_see_before)
                else -> null
            }
            androidx.compose.animation.AnimatedVisibility(
                label != null, Modifier.align(Alignment.BottomEnd).padding(16.dp),
                enter = fadeIn(tween(300)) + scaleIn(initialScale = .8f), exit = fadeOut(tween(150)),
            ) {
                Fab(label.orEmpty(), add = other == null) { stage = if (stage == "before") "after" else "before" }
            }
        }

        /* ----- verdict ----- */
        Column(Modifier.width(222.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val p = if (stage == "before") before else after
            Column(Modifier.weight(1f).fillMaxWidth().glass(24.dp).padding(start = 16.dp, end = 14.dp, top = 16.dp, bottom = 14.dp)) {
                Lab(stringResource(R.string.pk_verdict))
                Column(Modifier.weight(1f).padding(top = 6.dp).verticalScroll(rememberScrollState())) {
                    when {
                        p == null -> H(stringResource(R.string.pk_none), 20.sp)
                        p.verdict == null -> H(stringResource(R.string.pk_analysing), 20.sp)
                        else -> {
                            H(p.verdict, 20.sp, Modifier.padding(bottom = 6.dp), maxLines = 4, minSize = 16.sp)
                            p.checks.orEmpty().lines().filter { it.isNotBlank() }.take(5).forEach { Check(it) }
                        }
                    }
                }
                val hasKey = geminiKey(settings) != null
                Txt(
                    stringResource(if (hasKey) R.string.pk_rules else R.string.pk_rules_nokey),
                    Modifier.padding(top = 8.dp), size = 14.sp, color = c.mute, lineHeight = 18.sp, maxLines = 3, minSize = 12.sp,
                )
                // A key built in from local.properties needs no field on the dock.
                if (BuildConfig.GEMINI_KEY.isBlank()) KeyField(hasKey) { vm.put(GEMINI_KEY, it.trim()) }
            }
            Cta(stringResource(if (afterShot) R.string.pk_back_timer else R.string.pk_continue), Modifier.fillMaxWidth(), onClick = onContinue)
        }
    }
}

/** Floating chip over the photo: add the after photo, or switch to the other one. */
@Composable
private fun Fab(label: String, add: Boolean, onClick: () -> Unit) =
    Pill(label, on = true, icon = if (add) Icons.Plus else Icons.Camera, onClick = onClick)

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
object PreviewHooks { var forceCamera: Boolean? = null; var fakeUrl: String? = null }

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

@Composable
private fun PhotoCard(title: String, p: PuckEntity?, hint: String) {
    val c = LocalLuxe.current
    if (p == null) {
        Column(
            Modifier.fillMaxSize()
                .drawBehind {
                    drawRoundRect(
                        c.edge, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(22.dp.toPx()),
                    )
                }.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        ) {
            Box(Modifier.size(64.dp).clip(CircleShape).background(c.chip), contentAlignment = Alignment.Center) { LuxeIcon(Icons.Camera, 28.dp, c.soft) }
            H(title, 24.sp, maxLines = 2)
            Txt(hint, size = 16.sp, color = c.soft, lineHeight = 22.sp, align = androidx.compose.ui.text.style.TextAlign.Center)
        }
        return
    }
    val filesDir = androidx.compose.ui.platform.LocalContext.current.filesDir
    val bmp by produceState<ImageBitmap?>(null, p.path) {
        value = withContext(Dispatchers.IO) {
            val o = BitmapFactory.Options().apply { inSampleSize = 2 }
            BitmapFactory.decodeFile(p.file(filesDir).path, o)?.asImageBitmap()
        }
    }
    Column(
        Modifier.fillMaxSize().glass(24.dp).padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth()) {
            Lab(title, Modifier.weight(1f))
            Txt(stringResource(R.string.pk_received, Instant.ofEpochMilli(p.atMillis).atZone(ZoneId.systemDefault()).format(HM)), size = 14.sp, color = c.mute, maxLines = 1)
        }
        // The photo takes all the height that is left.
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
            val d = minOf(maxWidth, maxHeight)
            Box(Modifier.size(d).steel(), contentAlignment = Alignment.Center) {
                bmp?.let { Image(it, null, Modifier.size(d * .86f).clip(CircleShape), contentScale = ContentScale.Crop) }
                    ?: Txt(stringResource(R.string.pk_analysing), size = 14.sp, color = c.soft)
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
