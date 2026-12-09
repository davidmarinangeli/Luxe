package com.luxe.companion.ui.components

import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.compose.runtime.rememberCoroutineScope
import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.luxe.companion.ui.theme.DmSans
import com.luxe.companion.ui.theme.Jakarta
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LuxeColors

/* ---------- Text ---------- */

@Composable
fun Txt(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 13.sp,
    color: Color = LocalLuxe.current.ink,
    weight: FontWeight = FontWeight.Normal,
    lineHeight: TextUnit = TextUnit.Unspecified,
    align: TextAlign = TextAlign.Start,
    maxLines: Int = Int.MAX_VALUE,
) = Txt(AnnotatedString(text), modifier, size, color, weight, lineHeight, align, maxLines)

@Composable
fun Txt(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    size: TextUnit = 13.sp,
    color: Color = LocalLuxe.current.ink,
    weight: FontWeight = FontWeight.Normal,
    lineHeight: TextUnit = TextUnit.Unspecified,
    align: TextAlign = TextAlign.Start,
    maxLines: Int = Int.MAX_VALUE,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(
            color = color,
            fontSize = size,
            fontFamily = DmSans,
            fontWeight = weight,
            lineHeight = lineHeight,
            textAlign = align,
        ),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Heading: Plus Jakarta Sans Bold, tight tracking (.h in luxe.css). */
@Composable
fun H(
    text: String,
    size: TextUnit,
    modifier: Modifier = Modifier,
    color: Color = LocalLuxe.current.ink,
    tabular: Boolean = false,
    letterSpacing: TextUnit = (-0.025).em,
    maxLines: Int = 2,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(
            color = color,
            fontSize = size,
            fontFamily = Jakarta,
            fontWeight = FontWeight.Bold,
            letterSpacing = letterSpacing,
            lineHeight = size * 1.1f,
            fontFeatureSettings = if (tabular) "tnum" else null,
        ),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Small uppercase label (.lab). */
@Composable
fun Lab(text: String, modifier: Modifier = Modifier, color: Color = LocalLuxe.current.mute) {
    BasicText(
        text = text.uppercase(),
        modifier = modifier,
        style = TextStyle(
            color = color,
            fontSize = 11.sp,
            fontFamily = DmSans,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.12.em,
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/* ---------- Touch ---------- */

/** Click without ripple; a small scale-down while pressed, applied in the draw phase only. */
@Composable
fun Modifier.press(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    return this
        .graphicsLayer {
            val s = if (pressed) .96f else 1f
            scaleX = s
            scaleY = s
        }
        .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick)
}

/* ---------- Glass ---------- */

/**
 * Frosted card without real-time blur (too slow on the Snapdragon 625):
 * a translucent diagonal gradient plus a hairline border.
 */
@Composable
fun Modifier.glass(shape: Shape): Modifier {
    val c = LocalLuxe.current
    return this
        .clip(shape)
        .background(Brush.linearGradient(listOf(c.glassA, c.glassB)))
        .border(1.dp, c.glassBd, shape)
}

@Composable
fun Modifier.glass(radius: Dp): Modifier = glass(RoundedCornerShape(radius))

/* ---------- Brushed steel ---------- */

private val SteelStops = listOf(
    Color(0xFFF6F7F8), Color(0xFF8B9197), Color(0xFFECEEF0), Color(0xFF6C7278),
    Color(0xFFE2E5E8), Color(0xFF9299A0), Color(0xFFF6F7F8),
)

/** Brushed-steel disc filling the draw area, with a cheap gradient drop shadow. */
fun DrawScope.steelDisc(shadow: Color, shadowDrop: Float = .09f) {
    val r = size.minDimension / 2f
    val sc = center + Offset(0f, r * shadowDrop)
    val sr = r * 1.28f
    drawCircle(
        Brush.radialGradient(0f to shadow, .74f to shadow, 1f to Color.Transparent, center = sc, radius = sr),
        radius = sr,
        center = sc,
    )
    // CSS conic-gradient(from 200deg) starts 200 deg clockwise from 12 o'clock; Compose sweeps from 3 o'clock.
    rotate(110f) { drawCircle(Brush.sweepGradient(SteelStops, center), r) }
    drawCircle(Color.White.copy(alpha = .55f), r - 0.5.dp.toPx(), style = Stroke(1.dp.toPx()))
}

@Composable
fun Modifier.steel(shadowDrop: Float = .09f): Modifier {
    val sh = LocalLuxe.current.steelSh
    return this.drawBehind { steelDisc(sh, shadowDrop) }
}

/** Dark knob centre (.core). Always dark with an amber glyph, in both themes. */
fun Modifier.core(): Modifier = this
    .clip(CircleShape)
    .drawBehind {
        val r = size.minDimension / 2f
        drawCircle(
            Brush.radialGradient(
                listOf(Color(0xFF34393E), Color(0xFF121416)),
                center = Offset(size.width * .35f, size.height * .30f),
                radius = r * 1.5f,
            ),
        )
        drawCircle(Color.White.copy(alpha = .12f), r - 0.5.dp.toPx(), style = Stroke(1.dp.toPx()))
    }

/** Recessed dial face (.face). */
fun DrawScope.face(c: LuxeColors, radius: Float) {
    val fc = Offset(center.x, center.y - radius + radius * 2f * .28f)
    drawCircle(
        Brush.radialGradient(0f to c.faceA, c.faceStop to c.faceB, 1f to c.faceB, center = fc, radius = radius * 1.75f),
        radius = radius,
    )
    // Inset shadow hint along the top edge.
    drawCircle(
        (if (c.isLight) Color(0xFF283440) else Color.Black).copy(alpha = if (c.isLight) .10f else .45f),
        radius - 1.dp.toPx(),
        style = Stroke(2.dp.toPx()),
    )
}

/* ---------- Background ---------- */

/** radial-gradient(120% 150% at 72% -25%, ...) from .root. */
fun Modifier.luxeBackground(c: LuxeColors): Modifier = this.drawBehind {
    val centre = Offset(size.width * .72f, -size.height * .25f)
    val rx = size.width * 1.2f
    val ry = size.height * 1.5f
    drawRect(c.bg2)
    withTransform({ scale(rx / ry, 1f, centre) }) {
        drawRect(
            Brush.radialGradient(0f to c.bg0, c.bg1Stop to c.bg1, 1f to c.bg2, center = centre, radius = ry),
            topLeft = Offset(-size.width * 3f, -size.height),
            size = Size(size.width * 7f, size.height * 3f),
        )
    }
}

/* ---------- Buttons ---------- */

/** Category pill (.pill / .pill.on). */
@Composable
fun Pill(label: String, on: Boolean, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(22.dp)
    val bg by animateColorAsState(if (on) c.inv else c.inv.copy(alpha = 0f), tween(220), label = "pillBg")
    val bd by animateColorAsState(if (on) c.inv else c.glassBd, tween(220), label = "pillBd")
    val fg by animateColorAsState(if (on) c.onInv else c.soft, tween(220), label = "pillFg")
    Box(
        Modifier
            .press(onClick = onClick)
            .height(44.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, bd, shape)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Txt(label, size = 13.sp, weight = FontWeight.SemiBold, color = fg)
    }
}

/** Primary amber call to action (.cta). */
@Composable
fun Cta(
    label: String,
    modifier: Modifier = Modifier,
    height: Dp = 52.dp,
    fontSize: TextUnit = 14.sp,
    trailing: IconSpec? = null,
    onClick: () -> Unit,
) {
    val c = LocalLuxe.current
    Row(
        modifier
            .press(onClick = onClick)
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(c.fill),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(label, size = fontSize, weight = FontWeight.Bold, color = c.onFill)
        if (trailing != null) LuxeIcon(trailing, 18.dp, c.onFill)
    }
}

/** Glass secondary button (.ghost.glass). */
@Composable
fun Ghost(label: String, modifier: Modifier = Modifier, height: Dp = 48.dp, enabled: Boolean = true, onClick: () -> Unit) {
    val c = LocalLuxe.current
    Box(
        modifier
            .press(enabled, onClick)
            .height(height)
            .glass(height / 2)
            .graphicsLayer { alpha = if (enabled) 1f else .45f },
        contentAlignment = Alignment.Center,
    ) {
        Txt(label, size = 13.sp, weight = FontWeight.SemiBold, color = c.ink)
    }
}

/** Inverted solid button (.invb). */
@Composable
fun InvButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalLuxe.current
    Box(
        modifier
            .press(onClick = onClick)
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(c.inv),
        contentAlignment = Alignment.Center,
    ) {
        Txt(label, size = 13.sp, weight = FontWeight.Bold, color = c.onInv)
    }
}

/** Round glass stepper button (.rb.glass). */
@Composable
fun RoundButton(symbol: String, description: String, repeat: Boolean = false, onClick: () -> Unit) {
    val latest by rememberUpdatedState(onClick)
    val scope = rememberCoroutineScope()
    // With [repeat], holding the button keeps stepping, faster and faster (long date ranges).
    val touch = if (!repeat) Modifier.press(onClick = onClick) else Modifier.pointerInput(Unit) {
        detectTapGestures(onPress = {
            latest()
            val job = scope.launch {
                delay(400)
                var gap = 140L
                while (true) {
                    latest()
                    delay(gap)
                    gap = (gap * 85 / 100).coerceAtLeast(35L)
                }
            }
            tryAwaitRelease()
            job.cancel()
        })
    }
    Box(
        Modifier
            .then(touch)
            .size(44.dp)
            .glass(CircleShape)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Txt(symbol, size = 22.sp, lineHeight = 22.sp)
    }
}

/** Label / value line with a hairline underneath (.row). */
@Composable
fun InfoRow(label: String, last: Boolean = false, onClick: (() -> Unit)? = null, value: @Composable RowScope.() -> Unit) {
    val c = LocalLuxe.current
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.press(onClick = onClick) else Modifier)
            .drawBehind {
                if (!last) drawLine(c.line, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            }
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(label, Modifier.weight(1f), size = 12.sp, color = c.mute, maxLines = 1)
        value()
    }
}

@Composable
fun Strong(text: String, color: Color = LocalLuxe.current.ink) =
    Txt(text, size = 14.sp, weight = FontWeight.Bold, color = color, maxLines = 1)

/* ---------- Icons (paths copied from the design SVGs, 24 unit grid) ---------- */

class IconSpec(val paths: List<String>, val filled: Boolean = false, val stroke: Float = 1.6f, val bean: Boolean = false)

object Icons {
    val Cup = IconSpec(listOf("M5 8h11v5a5 5 0 0 1-5 5h-1a5 5 0 0 1-5-5z", "M16 9h1.5a2.5 2.5 0 0 1 0 5H16", "M4 21h13"))
    val Bean = IconSpec(listOf("M9 6c3 3 0 8 5 12"), bean = true)
    val Log = IconSpec(listOf("M8 6h12M8 12h12M8 18h12", "M4 6h.01M4 12h.01M4 18h.01"))
    val Drop = IconSpec(listOf("M12 3s6 6.5 6 11a6 6 0 0 1-12 0c0-4.5 6-11 6-11z"))
    val Play = IconSpec(listOf("M8 5.5v13l11-6.5z"), filled = true)
    val Arrow = IconSpec(listOf("M5 12h14M13 6l6 6-6 6"), stroke = 2f)
}

@Composable
fun LuxeIcon(icon: IconSpec, size: Dp, color: Color, modifier: Modifier = Modifier) {
    val paths = remember(icon) { icon.paths.map { PathParser().parsePathString(it).toPath() } }
    Canvas(modifier.size(size)) {
        val s = this.size.width / 24f
        scale(s, s, Offset.Zero) {
            val style = if (icon.filled) Fill else Stroke(icon.stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
            paths.forEach { drawPath(it, color, style = style) }
            if (icon.bean) {
                rotate(30f, Offset(12f, 12f)) {
                    drawOval(color, Offset(6f, 3.5f), Size(12f, 17f), style = style)
                }
            }
        }
    }
}

/* ---------- Left navigation rail ---------- */

enum class Section { DRINKS, BEANS, LOG, CARE }

/**
 * Rail on the very left edge. The Mi A2 Lite notch sits in the middle of that edge
 * (y 120..273 dp of 393 at the design density), so two icons go above it and two below.
 */
@Composable
fun NavRail(
    current: Section,
    labels: Map<Section, String>,
    onSecret: () -> Unit = {},
    onSelect: (Section) -> Unit,
) {
    val icons = mapOf(Section.DRINKS to Icons.Cup, Section.BEANS to Icons.Bean, Section.LOG to Icons.Log, Section.CARE to Icons.Drop)
    val secret by rememberUpdatedState(onSecret)
    Column(
        Modifier
            .width(52.dp)
            .fillMaxHeight()
            .padding(start = 6.dp, top = 18.dp, bottom = 18.dp),
    ) {
        val (top, bottom) = Section.entries.partition { it == Section.DRINKS || it == Section.BEANS }
        @Composable
        fun group(sections: List<Section>) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            sections.forEach { s -> RailButton(icons.getValue(s), labels[s].orEmpty(), s == current) { onSelect(s) } }
        }
        group(top)
        // Empty strip beside the camera notch. 7 quick taps here leave kiosk mode (see Kiosk.leave).
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    var taps = 0
                    var last = 0L
                    detectTapGestures {
                        val now = SystemClock.uptimeMillis()
                        // Each tap must follow the previous one within 1 s.
                        if (now - last > 1000) taps = 0
                        last = now
                        if (++taps >= 7) { taps = 0; secret() }
                    }
                },
        )
        group(bottom)
    }
}

@Composable
private fun RailButton(icon: IconSpec, label: String, on: Boolean, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier
            .press(onClick = onClick)
            .size(44.dp)
            .clip(shape)
            .background(if (on) c.hover else Color.Transparent)
            .then(if (on) Modifier.border(1.dp, c.glassBd.copy(alpha = c.glassBd.alpha * .6f), shape) else Modifier)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        LuxeIcon(icon, 22.dp, if (on) c.ink else c.mute)
    }
}

/* ---------- QR code ---------- */

/** QR on a light tile (dark modules), readable by a phone camera in both themes. */
@Composable
fun QrCode(url: String, size: Dp) {
    val matrix = remember(url) {
        com.google.zxing.qrcode.QRCodeWriter().encode(
            url, com.google.zxing.BarcodeFormat.QR_CODE, 0, 0,
            mapOf(
                com.google.zxing.EncodeHintType.ERROR_CORRECTION to com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.L,
                com.google.zxing.EncodeHintType.MARGIN to 0,
            ),
        )
    }
    Canvas(Modifier.size(size).clip(RoundedCornerShape(size / 12)).background(Color(0xFFF2EFEA)).padding(size / 16)) {
        val n = matrix.width
        val cell = this.size.width / n
        for (y in 0 until n) for (x in 0 until n) {
            if (matrix[x, y]) drawRect(Color(0xFF15181B), Offset(x * cell, y * cell), Size(cell + .5f, cell + .5f))
        }
    }
}
