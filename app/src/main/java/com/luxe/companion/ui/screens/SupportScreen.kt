package com.luxe.companion.ui.screens

import android.graphics.RectF
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.R
import com.luxe.companion.data.Support
import com.luxe.companion.kiosk.Kiosk
import com.luxe.companion.ui.components.CoffeeScene
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.ui.components.CupPlace
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.QrCode
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.isSnowSeason
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.DarkSteel
import com.luxe.companion.ui.theme.LocalLuxe
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Compact circular Home button showing a gift box with a roasted coffee bean gently popping out of the lid.
 */
@Composable
fun GiftBeanButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalLuxe.current
    val label = stringResource(R.string.support_cta)
    val inf = rememberInfiniteTransition(label = "giftBean")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "giftPhase",
    )
    // Gentle pop during the first ~30% of each cycle, resting smoothly in between.
    val pop = if (phase < 0.32f) sin((phase / 0.32f) * PI).toFloat() else 0f

    Box(
        modifier
            .size(46.dp)
            .press(onClick = onClick)
            .glass(CircleShape)
            .border(1.dp, c.acc.copy(alpha = 0.38f + 0.25f * pop), CircleShape)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        GiftBeanGlyph(pop = pop, size = 24.dp)
    }
}

/** Gift box with an amber coffee bean emerging from a slightly lifted lid. */
@Composable
fun GiftBeanGlyph(pop: Float = 0.35f, size: Dp = 22.dp, modifier: Modifier = Modifier) {
    val c = LocalLuxe.current
    val strokeCol = c.ink.copy(alpha = 0.88f)
    val beanFill = c.acc
    val creaseCol = c.onFill

    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = (w * 0.075f).coerceAtLeast(1.3f)

        // Subtle warm glow behind the popping bean.
        if (pop > 0.05f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(beanFill.copy(alpha = 0.38f * pop), Color.Transparent),
                    center = Offset(w * 0.54f, h * (0.28f - 0.08f * pop)),
                    radius = w * 0.36f,
                ),
                radius = w * 0.36f,
                center = Offset(w * 0.54f, h * (0.28f - 0.08f * pop)),
            )
        }

        // Coffee bean popping out above the box lid.
        val beanCx = w * 0.54f
        val beanCy = h * (0.31f - 0.10f * pop)
        val beanRx = w * 0.18f
        val beanRy = h * 0.145f
        rotate(degrees = -22f - 8f * pop, pivot = Offset(beanCx, beanCy)) {
            drawOval(
                color = beanFill,
                topLeft = Offset(beanCx - beanRx, beanCy - beanRy),
                size = Size(beanRx * 2f, beanRy * 2f),
            )
            // Classic S-shaped coffee bean center crease.
            val crease = Path().apply {
                moveTo(beanCx - beanRx * 0.65f, beanCy + beanRy * 0.08f)
                cubicTo(
                    beanCx - beanRx * 0.15f, beanCy - beanRy * 0.38f,
                    beanCx + beanRx * 0.15f, beanCy + beanRy * 0.38f,
                    beanCx + beanRx * 0.65f, beanCy - beanRy * 0.08f,
                )
            }
            drawPath(crease, creaseCol.copy(alpha = 0.82f), style = Stroke(sw * 0.85f, cap = StrokeCap.Round))
        }

        // Slightly tilted open gift lid.
        val lidTop = h * 0.43f
        val lidH = h * 0.15f
        rotate(degrees = -7f - 6f * pop, pivot = Offset(w * 0.22f, lidTop + lidH)) {
            drawRoundRect(
                color = strokeCol,
                topLeft = Offset(w * 0.14f, lidTop),
                size = Size(w * 0.72f, lidH),
                cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
                style = Stroke(sw, join = StrokeJoin.Round),
            )
        }

        // Gift box body.
        val boxTop = h * 0.56f
        val boxH = h * 0.34f
        drawRoundRect(
            color = strokeCol,
            topLeft = Offset(w * 0.20f, boxTop),
            size = Size(w * 0.60f, boxH),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
            style = Stroke(sw, join = StrokeJoin.Round),
        )
        // Center vertical ribbon in crema amber.
        drawLine(
            color = beanFill,
            start = Offset(w * 0.50f, boxTop + sw * 0.5f),
            end = Offset(w * 0.50f, boxTop + boxH - sw * 0.5f),
            strokeWidth = sw * 1.15f,
            cap = StrokeCap.Butt,
        )
    }
}

/** What the words and the button say. */
private enum class Ask { HOME, QR, THANKS }

/**
 * "Buy me a coffee": a shot pours by itself ([CoffeeScene]: snow from December to February, the counter the rest of the
 * year) and one button leads to Ko-fi, where the amount is chosen. The dock has no browser, so there (or where none
 * opens) the button turns the words into a QR code for a phone. [active] = false (the shelf is over it) stops the motion.
 */
@Composable
fun SupportScreen(
    onBack: () -> Unit,
    active: Boolean = true,
    startQr: Boolean = false,
    snow: Boolean = remember { isSnowSeason() },
) {
    val c = LocalLuxe.current
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    var ask by rememberSaveable { mutableStateOf(if (startQr) Ask.QR else Ask.HOME) }
    val calm = remember { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }

    BoxWithConstraints(Modifier.fillMaxSize().background(if (snow && c.isLight) Color(0xFFB4C1CC) else if (c.isLight) Color(0xFFECEEF0) else Color(0xFF0F1418))) {
        val w = maxWidth
        val h = maxHeight
        val place = remember(w, h, snow) { CupPlace(w.value, h.value, snow) }
        // Off the main thread: painting the backdrop once takes a moment on the dock's phone.
        val scene by produceState<CoffeeScene?>(null, w, h, density.density, snow, c.isLight) {
            value = withContext(Dispatchers.Default) { CoffeeScene(w.value, h.value, density.density, dark = !c.isLight, snow = snow) }
                .apply { if (calm) still() else pour() }
        }
        val shown by animateFloatAsState(if (scene != null) 1f else 0f, tween(400), label = "scene")
        var frame by remember { mutableLongStateOf(0L) }
        LaunchedEffect(scene, active) {
            val s = scene ?: return@LaunchedEffect
            if (calm || !active) return@LaunchedEffect
            var last = 0L
            while (true) withFrameNanos { now ->
                if (last != 0L) s.step(((now - last) / 1e9f).coerceIn(0f, .05f))
                last = now
                frame = now
            }
        }
        fun rectOf(x: LayoutCoordinates) = x.boundsInParent().let { r ->
            RectF(r.left / density.density, r.top / density.density, r.right / density.density, r.bottom / density.density)
        }
        var words by remember { mutableStateOf<RectF?>(null) }
        var button by remember { mutableStateOf<RectF?>(null) }
        SideEffect { scene?.let { it.quiet = words; it.button = button } }

        Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = shown }) {
            frame
            scene?.draw(drawContext.canvas.nativeCanvas)
        }

        // A tap on the cup pours again.
        val again = stringResource(R.string.support_pour_again)
        Box(
            Modifier
                .offset((place.x - place.cupH * .7f).dp, (place.y - place.cupH * 1.2f).dp)
                .size((place.cupH * 1.4f).dp, (place.cupH * 1.3f).dp)
                .semantics { contentDescription = again }
                .pointerInput(scene) {
                    detectTapGestures {
                        if (!calm) scene?.pour(gust = true)
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                },
        )

        // On snow the button keeps its dark core in both themes.
        val cutout = WindowInsets.displayCutout.asPaddingValues().calculateStartPadding(LayoutDirection.Ltr)
        val left = maxOf(64.dp, cutout + 24.dp)
        Box(Modifier.offset(maxOf(20.dp, cutout + 8.dp), 20.dp)) { BackButton(onBack) }
        Box(
            Modifier
                .padding(start = left)
                .size(minOf(w * .47f, 430.dp), (place.horizon - h.value * .09f).dp)
                .padding(top = 72.dp)
                .onGloballyPositioned { words = rectOf(it) },
        ) {
            AnimatedContent(
                ask, Modifier.fillMaxSize(), transitionSpec = { fadeIn(tween(350, delayMillis = 80)) togetherWith fadeOut(tween(200)) }, label = "ask",
            ) { a ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) {
                    when (a) {
                        Ask.HOME -> Words(R.string.support_title, R.string.support_body)
                        Ask.THANKS -> Words(R.string.support_thanks_title, R.string.support_thanks_body)
                        Ask.QR -> Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                            QrCode(Support.URL, 156.dp)
                            Words(R.string.support_qr_title, R.string.support_qr_body, size = 28.sp)
                        }
                    }
                }
            }
        }
        Column(Modifier.offset(left, (place.horizon - 10).dp).width(300.dp)) {
            CompositionLocalProvider(LocalLuxe provides if (snow) DarkSteel else c) {
                Cta(
                    stringResource(
                        when (ask) {
                            Ask.HOME -> R.string.support_cta
                            Ask.QR -> R.string.support_qr_done
                            Ask.THANKS -> R.string.support_back
                        },
                    ),
                    Modifier.fillMaxWidth().onGloballyPositioned {
                        // Inside the column: its own place plus the column's.
                        val at = rectOf(it)
                        button = at.apply { offset(left.value, place.horizon - 10) }
                    },
                ) {
                    scene?.shake()
                    ask = when (ask) {
                        Ask.HOME -> if (!Kiosk.isOwner(ctx) && Support.openInBrowser(ctx)) Ask.THANKS else Ask.QR
                        Ask.QR -> Ask.HOME
                        Ask.THANKS -> Ask.THANKS.also { onBack() }
                    }
                }
            }
            val note by animateFloatAsState(if (ask == Ask.HOME) 1f else 0f, tween(350), label = "note")
            Txt(
                stringResource(R.string.support_note), Modifier.fillMaxWidth().padding(top = 12.dp).graphicsLayer { alpha = note },
                size = 14.sp, color = if (snow) Color(0xFF1B242B) else c.soft, align = TextAlign.Center, maxLines = 1, minSize = 12.sp,
            )
        }

        Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = shown }) {
            frame
            scene?.drawFront(drawContext.canvas.nativeCanvas)
        }
    }
}

@Composable
private fun Words(title: Int, body: Int, size: TextUnit = 36.sp) {
    val c = LocalLuxe.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        H(stringResource(title), size = size, maxLines = 2, minSize = 24.sp)
        Txt(stringResource(body), size = 17.sp, color = if (c.isLight) Color(0xFF2F3840) else Color(0xFFD3D8DC), lineHeight = 24.sp, maxLines = 4, minSize = 14.sp)
    }
}

/**
 * Gentle, permanently dismissible milestone nudge shown on the Coach Verdict once the user has
 * pulled 3+ balanced shots with Luxe.
 */
@Composable
fun SupportMilestonePill(balancedCount: Int, onOpen: () -> Unit, onDismiss: () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(c.acc.copy(alpha = 0.16f), c.acc.copy(alpha = 0.05f))))
            .border(1.dp, c.acc.copy(alpha = 0.42f), shape)
            .press(onClick = onOpen)
            .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GiftBeanGlyph(pop = 0.75f, size = 22.dp)
        Txt(
            stringResource(R.string.support_milestone, balancedCount),
            Modifier.weight(1f),
            size = 13.sp,
            color = c.ink,
            lineHeight = 17.sp,
            maxLines = 2,
            minSize = 11.sp,
        )
        Txt(
            stringResource(R.string.support_milestone_open),
            size = 13.sp,
            weight = FontWeight.Bold,
            color = c.acc,
            maxLines = 1,
        )
        Box(
            Modifier
                .size(28.dp)
                .press(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Txt("×", size = 16.sp, weight = FontWeight.Bold, color = c.mute)
        }
    }
}
