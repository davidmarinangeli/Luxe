package com.luxe.companion.scale

import java.util.UUID

/**
 * Bookoo's Themis scales, from the maker's own published protocol (github.com/BooKooCode/OpenSource, `bookoo_mini_scale`), checked
 * against what a real Themis Ultra ("BOOKOO_SC_U …") said to Luxe 0.2.10 on 2026-12-30. No pairing and no greeting: subscribe
 * to [NOTIFY] and it sends 20 bytes, over and over:
 *
 *     03 0b | timer ms (3) | unit | sign | weight (3) | sign | flow (2) | battery % | auto-off (2) | beep | smoothing | 0 | xor
 *
 * Big-endian, hundredths of a gram, signs are the letters '+' and '-', the last byte is all the others xored. Its flow is left alone
 * (300 g/s when a cup is put down): Luxe works out the flow from the weight for every scale alike. The unit is always grams, says
 * the document, so that byte is not judged: a value nobody has seen must not end in "set the scale to grams".
 *
 * It can also be told things on `ff12`, six bytes, `03 0a … xor`: 01 tare, 04 / 05 / 06 timer start / stop / reset. Not used.
 */
object Bookoo {
    val SERVICE: UUID = UUID.fromString("00000ffe-0000-1000-8000-00805f9b34fb")
    val NOTIFY: UUID = UUID.fromString("0000ff11-0000-1000-8000-00805f9b34fb")

    /** "BOOKOO_SC 123456", "BOOKOO_SC_U 123456". Not their pressure gauge, which is a Bookoo too. */
    fun isScale(name: String?): Boolean = name?.trim()?.startsWith("BOOKOO_SC", ignoreCase = true) == true

    fun grams(b: ByteArray): Double? {
        if (b.size != 20 || b[0] != 0x03.toByte() || b[1] != 0x0b.toByte()) return null
        if (b.fold(0) { x, y -> x xor y.toInt() } != 0) return null
        val hundredths = (u8(b[7]) shl 16) or (u8(b[8]) shl 8) or u8(b[9])
        return (if (b[6] == '-'.code.toByte()) -hundredths else hundredths) / 100.0
    }

    private fun u8(b: Byte) = b.toInt() and 0xff

    /**
     * It does not say when it stands still, nor does the document say how often it speaks. So both go by the clock ([now], ms):
     * still = half a second within 0.2 g, and at most five weights a second, the pace the weighing rules were made for.
     */
    class Reader(private val now: () -> Long = { System.nanoTime() / 1_000_000 }) : ScaleReader {
        private val last = ArrayDeque<Pair<Long, Double>>()
        private var told: Long? = null

        override fun read(b: ByteArray): List<ScaleReading> {
            val g = grams(b) ?: return emptyList()
            val t = now()
            // A silence proves nothing about what happened in it.
            if (last.isNotEmpty() && t - last.last().first > STILL_MS) last.clear()
            last.addLast(t to g)
            // Keep the one from just before the half second, so that what is kept covers all of it.
            while (last.size > 2 && t - last[1].first >= STILL_MS) last.removeFirst()
            told?.let { if (t - it < PACE_MS) return emptyList() }
            told = t
            val still = t - last.first().first >= STILL_MS && last.maxOf { it.second } - last.minOf { it.second } <= STILL_G
            return listOf(ScaleReading(g, still))
        }
    }

    private const val STILL_MS = 500L
    /** A little over 0.2 in case two hundredths do not subtract cleanly. */
    private const val STILL_G = 0.205
    /** Just under 200, so a message that comes a moment early is not lost. */
    private const val PACE_MS = 180L
}
