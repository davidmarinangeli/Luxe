package com.luxe.companion.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.luxe.companion.R

/**
 * Colour tokens. Black glass ([DarkSteel]) for drinks and the guide, the machine's satin body ([NordicLight]) for the pages
 * of Beans, Shots, Care and Settings: the page decides, there is no switch (owner, 2026-12-25).
 */
@Immutable
class LuxeColors(
    val isLight: Boolean,
    val ink: Color,
    val soft: Color,
    val mute: Color,
    val acc: Color,
    val fill: Color,
    val onFill: Color,
    val fillSh: Color,
    val band: Color,
    val glassA: Color,
    val glassB: Color,
    val glassBd: Color,
    val line: Color,
    val edge: Color,
    val hover: Color,
    val faceA: Color,
    val faceB: Color,
    val faceStop: Float,
    val capA: Color,
    val capB: Color,
    val well: Color,
    val track: Color,
    val tick: Color,
    val tick2: Color,
    val inv: Color,
    val onInv: Color,
    val steelSh: Color,
    val wisp: Color,
    val dim: Color,
    val bg0: Color,
    val bg1: Color,
    val bg1Stop: Float,
    val bg2: Color,
    /** Taste colours (proposal A): sour, balanced, bitter; and "ok" for a good puck. */
    val sour: Color,
    val bal: Color,
    val bit: Color,
    val ok: Color,
    /** Fill of chip icon circles and tags (.a-chip i, .a-tag). */
    val chip: Color,
)

private fun white(a: Float) = Color.White.copy(alpha = a)
private fun ink(a: Float) = Color(0xFF14171A).copy(alpha = a)

val DarkSteel = LuxeColors(
    isLight = false,
    ink = Color(0xFFF2EFEA),
    soft = Color(0xFFC9CDD2),
    mute = Color(0xFFA9AEB4),
    acc = Color(0xFFFFB14A),
    fill = Color(0xFFFFB14A),
    onFill = Color(0xFF1A1408),
    fillSh = Color(0xFFFFB14A).copy(alpha = .28f),
    band = Color(0xFFFFB14A).copy(alpha = .4f),
    glassA = white(.14f),
    glassB = white(.04f),
    glassBd = white(.14f),
    line = white(.09f),
    edge = white(.3f),
    hover = white(.09f),
    faceA = Color(0xFF2B3035),
    faceB = Color(0xFF0E1012),
    faceStop = .72f,
    capA = Color(0xFF282C30).copy(alpha = .94f),
    capB = Color(0xFF0E1012).copy(alpha = .97f),
    well = Color(0xFF0E1012),
    track = white(.1f),
    tick = white(.3f),
    tick2 = white(.8f),
    inv = Color(0xFFF2EFEA),
    onInv = Color(0xFF15181B),
    steelSh = Color.Black.copy(alpha = .55f),
    wisp = white(.5f),
    dim = Color.Black.copy(alpha = .42f),
    bg0 = Color(0xFF1D2023),
    bg1 = Color(0xFF121416),
    bg1Stop = .46f,
    bg2 = Color(0xFF0F1012),
    sour = Color(0xFFDCCD62),
    bal = Color(0xFFE8B26A),
    bit = Color(0xFFB27A4A),
    ok = Color(0xFF9FCB8E),
    chip = white(.08f),
)

val NordicLight = LuxeColors(
    isLight = true,
    ink = Color(0xFF15191C),
    soft = Color(0xFF2F363B),
    mute = Color(0xFF4B5359),
    acc = Color(0xFF7A4206),
    fill = Color(0xFFE0A04C),
    onFill = Color(0xFF1A1408),
    fillSh = Color(0xFFBE8232).copy(alpha = .3f),
    band = Color(0xFFC88228).copy(alpha = .42f),
    glassA = white(.78f),
    glassB = white(.70f),
    glassBd = white(.55f),
    line = ink(.16f),
    edge = ink(.3f),
    hover = white(.75f),
    faceA = Color(0xFFFFFFFF),
    faceB = Color(0xFFE4E7EA),
    faceStop = .75f,
    capA = Color(0xFFFFFFFF),
    capB = Color(0xFFECEEF0),
    well = Color(0xFFF4F5F6),
    track = ink(.1f),
    tick = ink(.28f),
    tick2 = ink(.8f),
    inv = Color(0xFF17191B),
    onInv = Color(0xFFFFFFFF),
    steelSh = Color(0xFF283440).copy(alpha = .28f),
    wisp = Color(0xFF6E7882).copy(alpha = .55f),
    dim = ink(.1f),
    bg0 = Color(0xFFFFFFFF),
    bg1 = Color(0xFFECEEF0),
    bg1Stop = .48f,
    bg2 = Color(0xFFDDE1E4),
    sour = Color(0xFF7D7108),
    bal = Color(0xFF9A5A12),
    bit = Color(0xFF6E4120),
    ok = Color(0xFF2F6B2A),
    chip = Color(0xFFDFE2E4),
)

val LocalLuxe = staticCompositionLocalOf { DarkSteel }

private fun dmSans(w: Int) = Font(
    R.font.dm_sans,
    weight = FontWeight(w),
    variationSettings = FontVariation.Settings(
        FontVariation.weight(w),
        FontVariation.Setting("opsz", 14f),
    ),
)

private fun jakarta(w: Int) = Font(
    R.font.plus_jakarta_sans,
    weight = FontWeight(w),
    variationSettings = FontVariation.Settings(FontVariation.weight(w)),
)

/** Body face. */
val DmSans = FontFamily(dmSans(400), dmSans(500), dmSans(600), dmSans(700))

/** Heading face. */
val Jakarta = FontFamily(jakarta(600), jakarta(700), jakarta(800))

@Composable
fun LuxeTheme(light: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLuxe provides if (light) NordicLight else DarkSteel, content = content)
}
