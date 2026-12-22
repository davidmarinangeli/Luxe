package com.luxe.companion.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.ui.theme.LocalAppLocale
import com.luxe.companion.ui.theme.LocalLuxe

/**
 * PROTOTYPE for the two scale proposals (2026-12-22), fed only by the screenshot test: no scale is read here
 * and the words are not in strings.xml yet. Without a scale [LocalScale] is null and no screen changes.
 */
data class ScaleUi(
    /** true = proposal B (one pill in the header), false = A (the screen's own numbers go live). */
    val pill: Boolean,
    val label: String,
    val value: Double,
    val target: Double?,
    val unit: String = "g",
    /** Proposal A, timer: the quiet line under the number. */
    val note: String? = null,
    val open: Boolean = false,
)

val LocalScale = staticCompositionLocalOf<ScaleUi?> { null }

@Composable
private fun n(v: Double, d: Int = 1) = if (d == 0 || v % 1.0 == 0.0) "%.0f".format(LocalAppLocale.current, v) else "%.1f".format(LocalAppLocale.current, v)

/** Filled to the value, with a tick where the target is (at 5/6 of the width, so going over shows). */
@Composable
fun ScaleBar(s: ScaleUi, modifier: Modifier, h: Dp = 6.dp) {
    val c = LocalLuxe.current
    val t = s.target ?: return
    Canvas(modifier.height(h + 8.dp)) {
        val y = 4.dp.toPx()
        val r = CornerRadius(h.toPx() / 2)
        drawRoundRect(c.track, Offset(0f, y), Size(size.width, h.toPx()), r)
        drawRoundRect(c.fill, Offset(0f, y), Size(size.width * (s.value / t * 5 / 6).toFloat().coerceIn(.02f, 1f), h.toPx()), r)
        drawLine(c.ink, Offset(size.width * 5 / 6, 0f), Offset(size.width * 5 / 6, size.height), 2.dp.toPx(), StrokeCap.Round)
    }
}

/** Proposal A: takes the microphone row's place, same size, while something is on the scale. */
@Composable
fun ScaleRow(s: ScaleUi, modifier: Modifier = Modifier) {
    val c = LocalLuxe.current
    Row(
        modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(14.dp))
            .background(c.fill.copy(alpha = if (c.isLight) .16f else .10f)).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Txt(s.label, size = 14.sp, weight = FontWeight.SemiBold, maxLines = 1)
        ScaleBar(s, Modifier.weight(1f))
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            H(n(s.value), 20.sp, color = c.acc, tabular = true, maxLines = 1)
            Txt((s.target?.let { "/ " + n(it) + " " } ?: "") + s.unit, Modifier.padding(bottom = 2.dp), size = 14.sp, color = c.mute, maxLines = 1)
        }
    }
}

/** Proposal A, timer: the yield card with the cup's weight instead of the words, the button and the steppers. */
@Composable
fun ScaleYield(s: ScaleUi, modifier: Modifier) {
    val c = LocalLuxe.current
    Column(
        modifier.fillMaxWidth().glass(22.dp).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Lab(s.label)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            H(n(s.value), 44.sp, tabular = true, maxLines = 1)
            Txt(s.unit, Modifier.padding(bottom = 7.dp), size = 18.sp, color = c.mute)
        }
        ScaleBar(s, Modifier.fillMaxWidth())
        s.note?.let { Txt(it, size = 14.sp, lineHeight = 18.sp, color = c.soft, maxLines = 2) }
    }
}

/** Proposal B: the scale as one object, always top right. A tap opens [ScaleOpen]. */
@Composable
fun ScalePill(s: ScaleUi, modifier: Modifier = Modifier) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier.height(36.dp).clip(shape).background(c.fillSh).border(1.dp, c.acc.copy(alpha = .6f), shape).padding(start = 8.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Canvas(Modifier.size(22.dp)) {
            val w = 3.5.dp.toPx()
            val a = Size(size.width - w, size.height - w)
            drawArc(c.track, 0f, 360f, false, Offset(w / 2, w / 2), a, style = Stroke(w))
            val p = s.target?.let { (s.value / it).toFloat().coerceIn(0f, 1f) } ?: 0f
            drawArc(c.fill, -90f, 360f * p, false, Offset(w / 2, w / 2), a, style = Stroke(w, cap = StrokeCap.Round))
        }
        H(n(s.value) + " " + s.unit, 17.sp, tabular = true, maxLines = 1)
    }
}

/** Proposal B, opened: the scale's own dial over the screen, the same steel as the timer's ring. */
@Composable
fun ScaleOpen(s: ScaleUi) {
    val c = LocalLuxe.current
    Row(
        Modifier.fillMaxSize().background(if (c.isLight) Color(0xF2E9ECEF) else Color(0xF2101215)).padding(start = 40.dp, end = 40.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(48.dp),
    ) {
        Box(Modifier.size(310.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                steelDisc(c.steelSh)
                drawCircle(c.well, r - 9.dp.toPx())
                val w = 12.dp.toPx()
                val rr = r - 19.dp.toPx()
                val tl = Offset(center.x - rr, center.y - rr)
                val sz = Size(rr * 2, rr * 2)
                drawArc(c.track, 0f, 360f, false, tl, sz, style = Stroke(w))
                val t = s.target ?: s.value
                drawArc(c.fill, -90f, (s.value / t * 300f).toFloat().coerceAtMost(359f), false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
                face(c, r - 25.dp.toPx())
                rotate(300f) { drawLine(c.ink, Offset(center.x, center.y - rr - w / 2), Offset(center.x, center.y - rr + w), 3.dp.toPx(), StrokeCap.Round) }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Txt(s.label, size = 16.sp, color = c.soft)
                H(n(s.value), 68.sp, tabular = true, maxLines = 1)
                Txt("di ${n(s.target ?: 0.0)} ${s.unit}", size = 16.sp, color = c.mute)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            H("Dose nel portafiltro", 26.sp, maxLines = 2)
            Txt("0,1 g sotto la dose della macchina.", size = 18.sp, lineHeight = 25.sp, color = c.soft)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Ghost("Azzera", Modifier.width(110.dp)) {}
                Cta("Salva dose", Modifier.weight(1f)) {}
            }
        }
    }
}
