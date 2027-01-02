package com.luxe.companion.ui.screens

import com.luxe.companion.ui.components.LocalPortrait
import com.luxe.companion.ui.components.Sides
import com.luxe.companion.ui.components.tall
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.RoastLevel
import com.luxe.companion.Edition
import com.luxe.companion.gemini.BagScanner
import com.luxe.companion.puck.CameraPhoto
import com.luxe.companion.puck.PuckServer
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.theme.DmSans
import com.luxe.companion.ui.theme.LocalLuxe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/** The bag's tint by roast level: what the badge shows when there is no photo. */
internal fun roastTint(level: RoastLevel?): Color? = when (level) {
    RoastLevel.LIGHT -> Color(0xFFC89A68)
    RoastLevel.MEDIUM -> Color(0xFF8C5A36)
    RoastLevel.DARK -> Color(0xFF4A2E22)
    null -> null
}

/** Decodes a bag photo ([LuxeViewModel.beanPhoto]: a File or a data URL) off the main thread, long edge ≤ 480 px. */
@Composable
internal fun rememberBagBitmap(src: Any?): ImageBitmap? {
    val key = (src as? File)?.let { it.path + ":" + it.lastModified() } ?: src
    val state = produceState<ImageBitmap?>(null, key) {
        value = withContext(Dispatchers.IO) { runCatching { decodeBag(src) }.getOrNull() }
    }
    return state.value
}

private fun decodeBag(src: Any?): ImageBitmap? {
    val bytes = when (src) {
        is File -> src.takeIf { it.exists() }?.readBytes()
        is String -> src.substringAfter("base64,", "").takeIf { it.isNotEmpty() }?.let { Base64.decode(it, Base64.DEFAULT) }
        else -> null
    } ?: return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 480) sample *= 2
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
}

/** The bag: its photo, else a drawn bag in the roast's colour (outlined when the roast is unknown). */
@Composable
internal fun BagThumb(photo: Any?, level: RoastLevel?, width: Dp, height: Dp, modifier: Modifier = Modifier) {
    val c = LocalLuxe.current
    val bmp = rememberBagBitmap(photo)
    val shape = RoundedCornerShape(width * .22f)
    if (bmp != null) {
        Image(
            bmp, stringResource(R.string.bean_photo),
            modifier.size(width, height).clip(shape).border(1.dp, c.line, shape),
            contentScale = ContentScale.Crop,
        )
        return
    }
    val tint = roastTint(level)
    Canvas(modifier.size(width, height)) {
        val w = size.width
        val h = size.height
        val body = tint ?: c.chip
        val r = CornerRadius(w * .14f)
        // Body, a slightly lighter top fold, the one-way valve.
        drawRoundRect(
            Brush.verticalGradient(listOf(body.copy(alpha = .92f), body), 0f, h),
            Offset(w * .06f, h * .12f), Size(w * .88f, h * .86f), r,
        )
        drawRoundRect(
            if (tint == null) c.line else Color.White.copy(alpha = .16f),
            Offset(w * .02f, h * .02f), Size(w * .96f, h * .16f), CornerRadius(w * .08f),
        )
        if (tint == null) drawRoundRect(c.edge, Offset(w * .06f, h * .12f), Size(w * .88f, h * .86f), r, style = Stroke(1.dp.toPx()))
        val v = Offset(w * .5f, h * .38f)
        drawCircle(Color.White.copy(alpha = if (tint == null) .0f else .22f), w * .09f, v)
        drawCircle(if (tint == null) c.mute else Color.White.copy(alpha = .5f), w * .09f, v, style = Stroke(1.2.dp.toPx()))
        // A label band.
        drawRoundRect(
            if (tint == null) c.line else Color.White.copy(alpha = .78f),
            Offset(w * .2f, h * .58f), Size(w * .6f, h * .2f), CornerRadius(w * .04f),
        )
    }
}

/** One line of text in the editor (roaster, origin, notes): a well like the name's, smaller type. */
@Composable
internal fun MetaInput(value: String, hint: String, max: Int, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier.fillMaxWidth().height(46.dp).clip(shape).background(c.well).border(1.dp, c.line, shape).padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) Txt(hint, size = 16.sp, color = c.mute, maxLines = 1)
        BasicTextField(
            value = value,
            onValueChange = { onChange(it.take(max)) },
            singleLine = true,
            textStyle = TextStyle(color = c.ink, fontSize = 16.sp, fontFamily = DmSans, fontWeight = FontWeight.Medium),
            cursorBrush = SolidColor(c.acc),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { }),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** What the editor says under "Scan the bag". */
@Composable
internal fun scanStatus(ui: LuxeViewModel.BagScanUi?): String? = when {
    ui == null -> null
    ui.busy && ui.thumb == null -> stringResource(R.string.scan_saving)
    ui.busy -> stringResource(R.string.scan_reading)
    ui.known != null -> stringResource(R.string.scan_known)
    ui.code == LuxeViewModel.CodeResult.FOUND -> stringResource(R.string.scan_code_found)
    ui.scan != null -> stringResource(R.string.scan_done)
    ui.code == LuxeViewModel.CodeResult.UNKNOWN -> stringResource(R.string.scan_code_unknown)
    ui.code == LuxeViewModel.CodeResult.OFFLINE -> stringResource(R.string.scan_code_offline)
    ui.noKey && ui.thumb != null -> stringResource(if (Edition.PLAY) R.string.scan_no_label else R.string.scan_no_key)
    ui.failure == BagScanner.Failure.KEY -> stringResource(R.string.scan_fail_key)
    ui.failure == BagScanner.Failure.LIMIT -> stringResource(R.string.scan_fail_limit)
    ui.failure == BagScanner.Failure.BUSY -> stringResource(R.string.scan_fail_busy)
    ui.failure == BagScanner.Failure.UNREADABLE -> stringResource(R.string.scan_fail_unreadable)
    ui.failure != null -> stringResource(R.string.scan_fail_other)
    else -> null
}

/** "Scan the bag" in the editor's header: opens [BagPhotoPanel]. */
@Composable
internal fun ScanBagButton(vm: LuxeViewModel, hasPhoto: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val busy = vm.bagScan.collectAsState().value?.busy == true
    Ghost(
        stringResource(if (hasPhoto) R.string.scan_again else R.string.scan_bag), modifier, height = 46.dp,
        icon = Icons.Camera, enabled = !busy, onClick = onClick,
    )
}

/**
 * How the bag's photo gets here, laid out like the puck check: always a one-time QR for another phone (same server and
 * companion page as the puck), plus this phone's own camera where it can be used. The QR never depends on the camera:
 * a dock that is not a locked kiosk has a camera app too (owner, 2026-12-22: "no way to do it from the dock").
 * It takes the editor's place and closes itself once the photo is in; the editor then shows the reading.
 */
@Composable
internal fun BagPhotoPanel(vm: LuxeViewModel, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val camera = remember { canUseCamera(ctx) }
    var camFile by rememberSaveable { mutableStateOf<String?>(null) }
    val shoot = rememberLauncherForActivityResult(TakePuckPhoto) { ok ->
        val f = camFile?.let(::File)
        camFile = null
        if (ok && f != null) vm.scanBag(f)
    }
    val incomingNow by vm.puckIncoming.collectAsState()
    val incoming = PreviewHooks.incoming ?: incomingNow
    val seq = vm.bagScan.collectAsState().value?.seq
    val opened = remember { seq }
    LaunchedEffect(seq) { if (seq != null && seq != opened) onClose() }

    var url by remember { mutableStateOf(PreviewHooks.fakeUrl) }
    DisposableEffect(Unit) { onDispose { vm.stopBagServer() } }
    LaunchedEffect(Unit) {
        if (PreviewHooks.fakeUrl != null) return@LaunchedEffect
        // Off the Wi-Fi: the QR appears as soon as the phone is back on it. A link left open is renewed before it expires.
        while (true) {
            url = vm.bagQrUrl()
            delay(if (url == null) 2_000L else PuckServer.TOKEN_TTL_MS - 30_000L)
        }
    }
    BackHandler(onBack = onClose)

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.height(52.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            H(stringResource(R.string.scan_bag), 24.sp, maxLines = 1, minSize = 18.sp)
        }
        val portrait = LocalPortrait.current
        // On the phone itself its own camera comes first, the QR for another phone after it.
        val code: @Composable (Modifier) -> Unit = { box -> Box(if (portrait) box.height(300.dp) else box) { QrCard(url) } }
        val here: @Composable (Modifier) -> Unit = { box ->
            Column(box.glass(24.dp).padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 16.dp)) {
                Column(tall().fillMaxWidth()) {
                    if (incoming != null) Status(stringResource(R.string.pk_receiving), null, busy = true)
                    else Status(stringResource(R.string.scan_qr_title), stringResource(R.string.scan_qr_body), busy = url != null)
                }
                if (camera && incoming == null) {
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.Center) {
                        Cta(stringResource(R.string.pk_this_phone), Modifier.widthIn(max = 300.dp).fillMaxWidth()) {
                            runCatching {
                                val (f, uri) = CameraPhoto.target(ctx)
                                camFile = f.path
                                shoot.launch(uri)
                            }
                        }
                    }
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (portrait) Sides(left = here, right = code) else Sides(leftWidth = 300.dp, left = code, right = here)
        }
    }
}

/** Light / Medium / Dark as pills; tapping the one that is on clears it. */
@Composable
internal fun RoastLevelPills(value: RoastLevel?, modifier: Modifier = Modifier, onPick: (RoastLevel?) -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        RoastLevel.entries.forEach { r ->
            val on = r == value
            com.luxe.companion.ui.components.Pill(
                stringResource(r.nameRes), on = on,
                icon = null,
            ) { onPick(if (on) null else r) }
        }
    }
}
