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
import androidx.compose.foundation.layout.RowScope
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
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.luxe.companion.BuildConfig
import com.luxe.companion.GEMINI_KEY
import com.luxe.companion.geminiKey
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.db.PuckEntity
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.components.steel
import com.luxe.companion.ui.theme.DmSans
import com.luxe.companion.ui.theme.LocalLuxe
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
        url = vm.puckUrl(stage)
    }
    // Before photo in: the next one to scan is the after photo.
    LaunchedEffect(before?.id) { if (before != null && stage == "before" && after == null && afterShot) stage = "after" }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        /* ----- QR ----- */
        Column(Modifier.width(232.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(
                Modifier.weight(1f).fillMaxWidth().glass(22.dp).padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Lab(stringResource(R.string.pk_scan))
                val u = url
                if (u == null) {
                    Txt(stringResource(R.string.pk_no_wifi), size = 12.sp, color = c.soft)
                } else {
                    AnimatedContent(u, transitionSpec = { (fadeIn(tween(300)) + scaleIn(initialScale = .92f)) togetherWith fadeOut(tween(120)) }, label = "qr") { Qr(it) }
                    // The Pixel must reach this address: same Wi-Fi, not mobile data.
                    Txt(stringResource(R.string.pk_same_wifi, u.substringAfter("//").substringBefore("/p/")), size = 11.sp, lineHeight = 14.sp, color = c.mute, align = androidx.compose.ui.text.style.TextAlign.Center)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Dots()
                    Txt(stringResource(if (stage == "before") R.string.pk_waiting_before else R.string.pk_waiting_after), size = 12.sp, color = c.soft, maxLines = 2)
                }
            }
        }

        /* ----- one photo at a time; the other stage is a floating pill ----- */
        Box(Modifier.weight(1f).fillMaxHeight()) {
            val cur = if (stage == "before") before else after
            PhotoCard(
                stringResource(if (stage == "before") R.string.pk_before_brew else R.string.pk_after_brew), cur,
                hint = stringResource(if (stage == "before") R.string.pk_scan_first else R.string.pk_scan_again),
            )
            val other = if (stage == "before") after else before
            // Before photo in: offer the after one. Otherwise switch to whichever other photo exists.
            val label = when {
                stage == "before" && before != null && after == null -> stringResource(R.string.pk_add_after)
                other != null -> stringResource(if (stage == "before") R.string.pk_see_after else R.string.pk_see_before)
                else -> null
            }
            androidx.compose.animation.AnimatedVisibility(
                label != null, Modifier.align(Alignment.BottomEnd).padding(14.dp),
                enter = fadeIn(tween(300)) + scaleIn(initialScale = .8f), exit = fadeOut(tween(150)),
            ) {
                Fab(label.orEmpty(), add = other == null) { stage = if (stage == "before") "after" else "before" }
            }
        }

        /* ----- verdict ----- */
        Column(Modifier.width(196.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val p = if (stage == "before") before else after
            Column(Modifier.weight(1f).fillMaxWidth().glass(22.dp).padding(horizontal = 16.dp, vertical = 14.dp)) {
                Lab(stringResource(R.string.pk_verdict))
                when {
                    p == null -> H(stringResource(R.string.pk_none), 18.sp, Modifier.padding(top = 4.dp))
                    p.verdict == null -> H(stringResource(R.string.pk_analysing), 20.sp, Modifier.padding(top = 4.dp))
                    else -> {
                        H(p.verdict, if (p.verdict.length > 26) 18.sp else 22.sp, Modifier.padding(top = 4.dp, bottom = 6.dp), maxLines = 3)
                        p.checks.orEmpty().lines().filter { it.isNotBlank() }.take(5).forEach { Check(it) }
                    }
                }
                Box(Modifier.weight(1f))
                val hasKey = geminiKey(settings) != null
                Txt(stringResource(if (hasKey) R.string.pk_rules else R.string.pk_rules_nokey), size = 10.sp, color = c.mute, lineHeight = 13.sp)
                // A key built in from local.properties needs no field on the dock.
                if (BuildConfig.GEMINI_KEY.isBlank()) KeyField(hasKey) { vm.put(GEMINI_KEY, it.trim()) }
            }
            Cta(stringResource(if (afterShot) R.string.pk_back_timer else R.string.pk_continue), Modifier.fillMaxWidth(), height = 48.dp, fontSize = 13.sp, onClick = onContinue)
        }
    }
}

/** Floating pill over the photo: add the after photo, or switch to the other one. */
@Composable
private fun Fab(label: String, add: Boolean, onClick: () -> Unit) {
    val c = LocalLuxe.current
    Row(
        Modifier.height(48.dp).clip(RoundedCornerShape(24.dp)).background(c.inv).press(onClick = onClick).padding(start = 14.dp, end = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val fg = c.onInv
        if (add) Txt("+", size = 22.sp, weight = FontWeight.Bold, color = fg) else CameraGlyph(fg)
        Txt(label, size = 14.sp, weight = FontWeight.Bold, color = fg, maxLines = 1)
    }
}

@Composable
private fun Qr(url: String) {
    val matrix = remember(url) {
        QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.L, EncodeHintType.MARGIN to 0))
    }
    Canvas(Modifier.size(196.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFFF2EFEA)).padding(12.dp)) {
        val n = matrix.width
        val cell = size.width / n
        for (y in 0 until n) for (x in 0 until n) {
            if (matrix[x, y]) drawRect(Color(0xFF15181B), Offset(x * cell, y * cell), Size(cell + .5f, cell + .5f))
        }
    }
}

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
            Box(Modifier.size(64.dp).clip(CircleShape).background(c.track), contentAlignment = Alignment.Center) { CameraGlyph(c.soft) }
            H(title, 24.sp)
            Txt(hint, size = 15.sp, color = c.soft, lineHeight = 21.sp, align = androidx.compose.ui.text.style.TextAlign.Center)
        }
        return
    }
    val bmp by produceState<ImageBitmap?>(null, p.path) {
        value = withContext(Dispatchers.IO) {
            val o = BitmapFactory.Options().apply { inSampleSize = 2 }
            BitmapFactory.decodeFile(p.path, o)?.asImageBitmap()
        }
    }
    Column(
        Modifier.fillMaxSize().glass(22.dp).padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth()) {
            Lab(title, Modifier.weight(1f))
            Txt(stringResource(R.string.pk_received, Instant.ofEpochMilli(p.atMillis).atZone(ZoneId.systemDefault()).format(HM)), size = 11.sp, color = c.soft)
        }
        // The photo takes all the height that is left.
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
            val d = minOf(maxWidth, maxHeight)
            Box(Modifier.size(d).steel(), contentAlignment = Alignment.Center) {
                bmp?.let { Image(it, null, Modifier.size(d * .86f).clip(CircleShape), contentScale = ContentScale.Crop) }
                    ?: Txt(stringResource(R.string.pk_analysing), size = 12.sp, color = c.soft)
            }
        }
    }
}

@Composable
private fun CameraGlyph(colour: Color) {
    Canvas(Modifier.size(24.dp)) {
        val s = size.width / 24f
        val st = Stroke(1.6f * s)
        drawRoundRect(colour, Offset(3 * s, 7 * s), Size(18 * s, 13 * s), androidx.compose.ui.geometry.CornerRadius(3 * s), style = st)
        drawCircle(colour, 3.5f * s, Offset(12 * s, 13.5f * s), style = st)
        drawLine(colour, Offset(8 * s, 7 * s), Offset(9.5f * s, 4 * s), 1.6f * s)
        drawLine(colour, Offset(9.5f * s, 4 * s), Offset(14.5f * s, 4 * s), 1.6f * s)
        drawLine(colour, Offset(14.5f * s, 4 * s), Offset(16 * s, 7 * s), 1.6f * s)
    }
}

@Composable
private fun Check(line: String) {
    val c = LocalLuxe.current
    val ok = line.startsWith("+")
    Row(
        Modifier.fillMaxWidth().drawBehind { drawLine(c.line, Offset(0f, size.height), Offset(size.width, size.height), 1f) }.padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Txt(if (ok) "✓" else "⚠", size = 12.sp, color = if (ok) c.soft else c.acc, weight = FontWeight.Bold)
        Txt(line.drop(1), size = 12.sp, color = if (ok) c.soft else c.acc, weight = if (ok) FontWeight.Normal else FontWeight.SemiBold, lineHeight = 16.sp)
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
            Modifier.press { open = true }.padding(top = 6.dp),
            size = 11.sp, color = if (hasKey) c.mute else c.acc, weight = FontWeight.SemiBold,
        )
    } else {
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.weight(1f).height(32.dp).clip(RoundedCornerShape(10.dp)).background(c.track).padding(horizontal = 8.dp), contentAlignment = Alignment.CenterStart) {
                if (text.isEmpty()) Txt(stringResource(R.string.pk_key_hint), size = 11.sp, color = c.mute)
                BasicTextField(
                    text, { text = it }, singleLine = true,
                    textStyle = TextStyle(color = c.ink, fontSize = 11.sp, fontFamily = DmSans),
                    cursorBrush = SolidColor(c.acc),
                )
            }
            Txt(
                stringResource(R.string.pk_key_save),
                Modifier.press { onSave(text); text = ""; open = false },
                size = 12.sp, color = c.acc, weight = FontWeight.Bold,
            )
        }
    }
}
