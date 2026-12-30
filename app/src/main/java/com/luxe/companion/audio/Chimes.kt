package com.luxe.companion.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.annotation.RawRes
import com.luxe.companion.R

/** The moments that have a sound. One tune each, all in the same steel (made by `tools/sounds/`). */
enum class Chime(@RawRes val raw: Int) {
    /** One click of the grind crown, very quiet. */
    DIAL(R.raw.chime_dial),
    /** The guide moved on by itself: the grinder or the frother was heard finishing. */
    STEP(R.raw.chime_step),
    SHOT_START(R.raw.chime_shot_start),
    SHOT_END(R.raw.chime_shot_end),
    /** A recipe or a guide is complete. */
    READY(R.raw.chime_ready),
    /** The Bluetooth scale: found, a settled weight, gone. */
    SCALE_ON(R.raw.chime_scale_on),
    STEADY(R.raw.chime_steady),
    SCALE_OFF(R.raw.chime_scale_off),
}

/**
 * Plays the [Chime]s, on the media volume. They can play while the microphone listens for the machine: nothing under
 * 200 Hz (the pump's hum), no held tone at 4065 Hz (its beep) and no steady treble (the grinder). A new sound must
 * pass `tools/sounds/mic-check.ts`.
 */
class Chimes(ctx: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val ids = Chime.entries.associateWith { pool.load(ctx, it.raw, 1) }

    /** Silent if the sound has not finished loading (the first moment after launch). */
    fun play(chime: Chime) {
        pool.play(ids.getValue(chime), 1f, 1f, if (chime == Chime.DIAL) 0 else 1, 0, 1f)
    }

    fun release() = pool.release()
}
