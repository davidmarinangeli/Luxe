package com.luxe.companion.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.luxe.companion.data.machine.MachineModel
import kotlin.math.max

/**
 * Optional local video clips under `assets/clips/<model>/<name>.mp4` (+ `<name>.jpg` poster).
 *
 * Public builds ship without copyrighted manufacturer video binaries; developers building locally
 * can populate `app/src/main/assets/clips/<es501|es601|es701>/` via `tools/setup-video/build_clips.py`
 * and the app picks them up automatically per selected Ninja Luxe model.
 */
object ClipAssets {
    private val cache = mutableMapOf<String, String?>()

    /** Asset path of `<name>.mp4` for [model] (falling back to `shared/`), or null if not bundled. */
    fun videoPath(ctx: Context, model: MachineModel, name: String): String? =
        resolve(ctx, model, "$name.mp4")

    /** Asset path of `<name>.jpg` poster for [model] (falling back to `shared/`), or null if not bundled. */
    fun posterPath(ctx: Context, model: MachineModel, name: String): String? =
        resolve(ctx, model, "$name.jpg")

    fun hasClip(ctx: Context, model: MachineModel, name: String): Boolean =
        videoPath(ctx, model, name) != null || posterPath(ctx, model, name) != null

    private fun resolve(ctx: Context, model: MachineModel, file: String): String? {
        val key = "${model.id}/$file"
        if (key in cache) return cache[key]
        val candidates = listOf("clips/${model.id}/$file", "clips/shared/$file")
        val found = candidates.firstOrNull { path ->
            runCatching { ctx.assets.open(path).close(); true }.getOrDefault(false)
        }
        cache[key] = found
        return found
    }

    fun loadPoster(ctx: Context, path: String?): ImageBitmap? = path?.let {
        runCatching { ctx.assets.open(it).use { s -> BitmapFactory.decodeStream(s)?.asImageBitmap() } }.getOrNull()
    }
}

/**
 * A clip that covers its box, cropped at the centre like ContentScale.Crop: the video is laid out at
 * the cover size and clipped. Its poster (the first frame) lies beneath; while [playing] is false only
 * the poster shows, [dim] (0..1) darkening and desaturating it as a still waiting to play.
 */
@Composable
fun Clip(
    name: String,
    model: MachineModel,
    clipW: Float,
    clipH: Float,
    playing: Boolean,
    modifier: Modifier = Modifier,
    dim: Float = 0f,
) {
    val ctx = LocalContext.current
    val videoPath = remember(model, name) { ClipAssets.videoPath(ctx, model, name) }
    val poster = remember(model, name) { ClipAssets.loadPoster(ctx, ClipAssets.posterPath(ctx, model, name)) }

    BoxWithConstraints(modifier.clipToBounds().background(Color(0xFF0D0F11)), contentAlignment = Alignment.Center) {
        val k = max(maxWidth.value / clipW, maxHeight.value / clipH)
        Box(Modifier.requiredSize((clipW * k).dp, (clipH * k).dp)) {
            if (poster != null) {
                Image(
                    poster, null, Modifier.matchParentSize(), contentScale = ContentScale.FillBounds,
                    alpha = 1f - .55f * dim,
                    colorFilter = if (dim > 0f) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1f - .5f * dim) }) else null,
                )
            }
            if (playing && videoPath != null && !ClipView.ON_JVM) AndroidView(
                factory = { ClipView(it) },
                modifier = Modifier.matchParentSize(),
                update = { it.playAsset(videoPath) },
                onRelease = { it.release() },
            )
        }
    }
}

/** A muted, looping asset-backed video; fades in on its first rendered frame. */
class ClipView(ctx: Context) : TextureView(ctx), TextureView.SurfaceTextureListener {
    private var player: MediaPlayer? = null
    private var surface: Surface? = null
    private var assetPath: String? = null

    companion object {
        /** Robolectric (screenshot tests) cannot draw a TextureView: there the poster stands in. */
        val ON_JVM = android.os.Build.FINGERPRINT == "robolectric"
    }

    init {
        surfaceTextureListener = this
        isOpaque = false
        alpha = 0f
    }

    fun playAsset(path: String) {
        if (path == assetPath) return
        assetPath = path
        alpha = 0f
        start()
    }

    private fun start() {
        val sf = surface ?: return
        val path = assetPath ?: return
        player?.release()
        player = runCatching {
            MediaPlayer().apply {
                context.assets.openFd(path).use { fd ->
                    setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
                }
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
