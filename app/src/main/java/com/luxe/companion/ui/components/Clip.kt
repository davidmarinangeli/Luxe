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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import java.io.File
import kotlin.math.max

sealed interface ClipSource {
    data class LocalFile(val file: File) : ClipSource
    data class BundledAsset(val path: String) : ClipSource
}

/**
 * Optional local video clips:
 *  1. Persistent on-device storage: `filesDir/clips/<model>/<name>.mp4` (+ `.jpg`), pushed once
 *     over Wi-Fi from Settings -> Machine -> Step video clips (survives every future OTA update!).
 *  2. Compile-time APK assets: `assets/clips/<model>/<name>.mp4` (+ `.jpg`), for local dev builds.
 *
 * Public GitHub Releases ship without copyrighted manufacturer videos; when no clip is installed,
 * screens fall back cleanly to built-in Vetrina visuals and official video QR links.
 */
object ClipAssets {
    private val cache = mutableMapOf<String, ClipSource?>()

    /** Increments whenever clips are pushed or cleared over Wi-Fi so Compose re-checks availability. */
    var revision by mutableIntStateOf(0)
        private set

    fun clipsRoot(ctx: Context): File = File(ctx.filesDir, "clips")
    fun modelDir(ctx: Context, model: MachineModel): File = File(clipsRoot(ctx), model.id)

    fun invalidate() {
        synchronized(cache) { cache.clear() }
        revision++
    }

    fun installedCount(ctx: Context, model: MachineModel): Int {
        val local = modelDir(ctx, model).listFiles { f -> f.isFile && f.name.endsWith(".mp4") }?.map { it.name }.orEmpty().toSet()
        val bundled = runCatching { ctx.assets.list("clips/${model.id}")?.filter { it.endsWith(".mp4") }.orEmpty() }.getOrDefault(emptyList()).toSet()
        return (local + bundled).size
    }

    fun clearLocal(ctx: Context, model: MachineModel) {
        modelDir(ctx, model).deleteRecursively()
        invalidate()
    }

    fun videoSource(ctx: Context, model: MachineModel, name: String): ClipSource? =
        resolve(ctx, model, "$name.mp4")

    fun posterSource(ctx: Context, model: MachineModel, name: String): ClipSource? =
        resolve(ctx, model, "$name.jpg")

    fun hasClip(ctx: Context, model: MachineModel, name: String): Boolean =
        videoSource(ctx, model, name) != null || posterSource(ctx, model, name) != null

    private fun resolve(ctx: Context, model: MachineModel, file: String): ClipSource? {
        val key = "${model.id}/$file"
        synchronized(cache) { if (key in cache) return cache[key] }

        // 1. Persistent local storage (pushed over Wi-Fi; survives OTA updates)
        val localCandidates = listOf(
            File(clipsRoot(ctx), "${model.id}/$file"),
            File(clipsRoot(ctx), "shared/$file"),
        )
        val local = localCandidates.firstOrNull { it.isFile && it.length() > 0L }
        val found: ClipSource? = if (local != null) {
            ClipSource.LocalFile(local)
        } else {
            // 2. Optional compile-time APK assets
            val assetCandidates = listOf("clips/${model.id}/$file", "clips/shared/$file")
            assetCandidates.firstOrNull { path ->
                runCatching { ctx.assets.open(path).close(); true }.getOrDefault(false)
            }?.let { ClipSource.BundledAsset(it) }
        }
        synchronized(cache) { cache[key] = found }
        return found
    }

    fun loadPoster(ctx: Context, src: ClipSource?): ImageBitmap? = when (src) {
        is ClipSource.LocalFile -> runCatching { BitmapFactory.decodeFile(src.file.path)?.asImageBitmap() }.getOrNull()
        is ClipSource.BundledAsset -> runCatching { ctx.assets.open(src.path).use { s -> BitmapFactory.decodeStream(s)?.asImageBitmap() } }.getOrNull()
        null -> null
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
    val rev = ClipAssets.revision
    val videoSrc = remember(model, name, rev) { ClipAssets.videoSource(ctx, model, name) }
    val poster = remember(model, name, rev) { ClipAssets.loadPoster(ctx, ClipAssets.posterSource(ctx, model, name)) }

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
            if (playing && videoSrc != null && !ClipView.ON_JVM) AndroidView(
                factory = { ClipView(it) },
                modifier = Modifier.matchParentSize(),
                update = { it.playSource(videoSrc) },
                onRelease = { it.release() },
            )
        }
    }
}

/** A muted, looping video backed by either a persistent file or an APK asset; fades in on first frame. */
class ClipView(ctx: Context) : TextureView(ctx), TextureView.SurfaceTextureListener {
    private var player: MediaPlayer? = null
    private var surface: Surface? = null
    private var source: ClipSource? = null

    /** False: plays once and rests on its last frame. */
    var loops = true

    companion object {
        /** Robolectric (screenshot tests) cannot draw a TextureView: there the poster stands in. */
        val ON_JVM = android.os.Build.FINGERPRINT == "robolectric"
    }

    init {
        surfaceTextureListener = this
        isOpaque = false
        alpha = 0f
    }

    fun playSource(src: ClipSource) {
        if (src == source) return
        source = src
        alpha = 0f
        start()
    }

    private fun start() {
        val sf = surface ?: return
        val src = source ?: return
        player?.release()
        player = runCatching {
            MediaPlayer().apply {
                when (src) {
                    is ClipSource.LocalFile -> setDataSource(src.file.path)
                    is ClipSource.BundledAsset -> context.assets.openFd(src.path).use { fd ->
                        setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
                    }
                }
                setSurface(sf)
                isLooping = loops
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
