package com.luxe.companion.audio

import kotlin.math.log10

/** How loud the room is, for the bars of the first opening: any sound moves them, a voice as well as the machine. Twin: web/src/loud.ts. */
class Loudness : MicDetector {
    /** dB over the room's floor, falling slowly. */
    @Volatile var over = 0f
        private set
    private var floor = 0f

    override fun feed(buf: ShortArray, n: Int) {
        var e = 0.0
        for (i in 0 until n) e += buf[i].toDouble() * buf[i]
        val db = (10 * log10(e / n.coerceAtLeast(1) + 1)).toFloat()
        // The quietest so far, rising slowly: a fan that starts is soon the room.
        floor = if (floor == 0f) db else minOf(db, floor + .05f)
        over = maxOf(db - floor, over * .7f)
    }
}
