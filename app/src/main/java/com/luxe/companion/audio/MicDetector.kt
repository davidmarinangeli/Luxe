package com.luxe.companion.audio

/** Something that listens to microphone samples (16 kHz mono) as they arrive. */
interface MicDetector {
    fun feed(buf: ShortArray, n: Int)
}
