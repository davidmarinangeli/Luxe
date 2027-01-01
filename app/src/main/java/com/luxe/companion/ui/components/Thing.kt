package com.luxe.companion.ui.components

import androidx.compose.foundation.layout.aspectRatio
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.luxe.companion.data.Ingredient
import com.luxe.companion.ui.theme.LocalLuxe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/** Each thing is painted once per size and kept: a shelf of them scrolls as pictures. */
private val painted = ConcurrentHashMap<String, ImageBitmap>()

private val Faded = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(.45f); timesAssign(ColorMatrix().apply { setToScale(.8f, .8f, .8f, 1f) }) })
private val Pale = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(.3f) })

/**
 * An ingredient of My kitchen as a painted thing, [height] high; [here] = false: faded, it is not at home. Drawn from
 * assets/things.json, which `npm run companion` writes out of web/src/screens/things.tsx: change the drawing there.
 */
@Composable
fun Thing(item: Ingredient, height: Dp, modifier: Modifier = Modifier, here: Boolean = true) {
    val ctx = LocalContext.current
    val h = (height.value * LocalDensity.current.density).roundToInt().coerceAtLeast(1)
    val w = (h * 60f / 84f).roundToInt().coerceAtLeast(1)
    val key = "${item.id}@$h"
    val picture by produceState(painted[key], key) {
        value = painted[key] ?: withContext(Dispatchers.Default) {
            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                .also { Painting.load(ctx, item.id, true, "things.json").drawStill(Canvas(it), w.toFloat(), h.toFloat(), true, 0, null) }
                .asImageBitmap().also { painted[key] = it }
        }
    }
    Box(modifier.size(height * 60f / 84f, height)) {
        picture?.let {
            Image(
                it, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds, alpha = if (here) 1f else .5f,
                colorFilter = if (here) null else if (LocalLuxe.current.isLight) Pale else Faded,
            )
        }
    }
}

/** Where Luxe is used, painted (places.tsx): "hand" or "dock", as big as its room allows, 200 by 152. */
@Composable
fun PlaceArt(kind: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val picture by produceState(painted["place_$kind"], kind) {
        value = painted["place_$kind"] ?: withContext(Dispatchers.Default) {
            Bitmap.createBitmap(600, 456, Bitmap.Config.ARGB_8888)
                .also { Painting.load(ctx, "place_$kind", true, "things.json").drawStill(Canvas(it), 600f, 456f, true, 0, null) }
                .asImageBitmap().also { painted["place_$kind"] = it }
        }
    }
    Box(modifier.aspectRatio(200f / 152f)) { picture?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) } }
}
