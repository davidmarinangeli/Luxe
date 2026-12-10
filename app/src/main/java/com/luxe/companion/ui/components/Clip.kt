package com.luxe.companion.ui.components

import android.content.Context
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.max

/**
 * A clip that covers its box, cropped at the centre like ContentScale.Crop: the video is laid out at
 * the cover size and clipped. Its poster (the first frame) lies beneath; while [playing] is false only
 * the poster shows, [dim] (0..1) darkening and desaturating it as a still waiting to play.
 */
@Composable
fun Clip(
    @RawRes clip: Int, @DrawableRes poster: Int, clipW: Float, clipH: Float,
    playing: Boolean, modifier: Modifier = Modifier, dim: Float = 0f,
) {
    // A dark ground under the poster, so a dimmed still goes dark on the light theme too.
    BoxWithConstraints(modifier.clipToBounds().background(Color(0xFF0D0F11)), contentAlignment = Alignment.Center) {
        val k = max(maxWidth.value / clipW, maxHeight.value / clipH)
        Box(Modifier.requiredSize((clipW * k).dp, (clipH * k).dp)) {
            Image(
                painterResource(poster), null, Modifier.matchParentSize(), contentScale = ContentScale.FillBounds,
                alpha = 1f - .55f * dim,
                colorFilter = if (dim > 0f) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1f - .5f * dim) }) else null,
            )
            if (playing && !ClipView.ON_JVM) AndroidView(
                factory = { ClipView(it) },
                modifier = Modifier.matchParentSize(),
                update = { it.play(clip) },
                onRelease = { it.release() },
            )
        }
    }
}

/** A muted, looping raw-resource video; fades in on its first rendered frame. */
class ClipView(ctx: Context) : TextureView(ctx), TextureView.SurfaceTextureListener {
    private var player: MediaPlayer? = null
    private var surface: Surface? = null
    private var res = 0

    companion object {
        /** Robolectric (screenshot tests) cannot draw a TextureView: there the poster stands in. */
        val ON_JVM = android.os.Build.FINGERPRINT == "robolectric"
    }

    init {
        surfaceTextureListener = this
        isOpaque = false
        alpha = 0f
    }

    fun play(id: Int) {
        if (id == res) return
        res = id
        alpha = 0f
        start()
    }

    private fun start() {
        val sf = surface ?: return
        if (res == 0) return
        player?.release()
        player = runCatching {
            MediaPlayer().apply {
                resources.openRawResourceFd(res).use { setDataSource(it) }
                setSurface(sf)
                isLooping = true
                setVolume(0f, 0f)
                setOnInfoListener { _, what, _ ->
                    if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) animate().alpha(1f).setDuration(250).start()
                    false
                }
                setOnPreparedListener { it.start() }
                prepareAsync()
            }
        }.getOrNull()
    }

    fun release() {
        player?.release(); player = null
        surface?.release(); surface = null
    }

    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) { surface = Surface(st); start() }
    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}
    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean { release(); alpha = 0f; return true }
    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
}
