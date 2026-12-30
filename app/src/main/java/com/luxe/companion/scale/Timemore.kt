package com.luxe.companion.scale

import java.util.UUID

/**
 * Timemore's Black Mirror Dot (TES017) and Basic 3 Link (TES016), from the maker's own published protocol, v1.0.3
 * (github.com/TIMEMORE-COFFEE/open-scale-protocol). First heard from a real Dot through issue #56.
 *
 *     a5 5a | opcode | command | length (2) | payload | crc (2)      big-endian; opcode 01 = it tells, 02 = it answers a question,
 *     03 = it answers an order (payload 01 done, 00 failed); command 01 = weight, ten times a second:
 *     payload = weight (4, tenths of a gram) | flow (2) | timer (2) | overload (1)
 *
 * Its flow and timer are left alone: Luxe works out the flow from the weight for every scale alike. The CRC of what the scale
 * sends is reported to be 00 00 by people who own one, so it is not checked. The Dot has no display, and it talks
 * only to a phone it has been paired with: its button held until the light blinks fast makes it forget the last one.
 */
object Timemore {
    val SERVICE: UUID = UUID.fromString("0000fff0-0000-1000-8000-00805f9b34fb")
    val NOTIFY: UUID = UUID.fromString("0000fff1-0000-1000-8000-00805f9b34fb")
    val WRITE: UUID = UUID.fromString("0000fff2-0000-1000-8000-00805f9b34fb")

    /** "Weigh in grams". */
    val GRAMS: ByteArray = frame(3, 6, byteArrayOf(0))

    fun isScale(name: String?): Boolean = name?.lowercase().orEmpty().let { "timemore_dot" in it || "timemore dot" in it || "tes017" in it || "basic3 link" in it || "tes016" in it }

    /** The one with no number of its own to compare with. */
    fun hasNoDisplay(name: String?) = name?.lowercase().orEmpty().let { "dot" in it || "tes017" in it } && isScale(name)

    fun frame(opcode: Int, command: Int, payload: ByteArray): ByteArray {
        val b = byteArrayOf(0xa5.toByte(), 0x5a, opcode.toByte(), command.toByte(), (payload.size shr 8).toByte(), payload.size.toByte()) + payload
        val crc = crc(b)
        return b + byteArrayOf((crc shr 8).toByte(), crc.toByte())
    }

    /** CRC-16 with 0x8005 (reflected) from 0xffff, high byte first. */
    private fun crc(b: ByteArray): Int {
        var c = 0xffff
        for (x in b) {
            c = c xor (x.toInt() and 0xff)
            repeat(8) { c = if (c and 1 != 0) (c shr 1) xor 0xa001 else c shr 1 }
        }
        return c
    }

    class Reader : ScaleReader {
        private var rest = ByteArray(0)
        private val last = ArrayDeque<Int>()
        private var ounces = false
        private var count = 0

        override fun read(b: ByteArray): List<ScaleReading> {
            rest += b
            val out = mutableListOf<ScaleReading>()
            while (true) {
                val at = (0 until rest.size - 1).firstOrNull { rest[it] == 0xa5.toByte() && rest[it + 1] == 0x5a.toByte() }
                if (at == null) { rest = if (rest.lastOrNull() == 0xa5.toByte()) byteArrayOf(0xa5.toByte()) else ByteArray(0); return out }
                rest = rest.copyOfRange(at, rest.size)
                if (rest.size < 6) return out
                val n = u16(4)
                // Nothing it sends is longer: those two bytes were not the start of a message.
                if (n > 64) { rest = rest.copyOfRange(2, rest.size); continue }
                if (rest.size < 8 + n) return out
                message(rest[3].toInt(), n)?.let { out += it }
                rest = rest.copyOfRange(8 + n, rest.size)
            }
        }

        private fun u16(i: Int) = ((rest[i].toInt() and 0xff) shl 8) or (rest[i + 1].toInt() and 0xff)

        private fun message(command: Int, n: Int): ScaleReading? {
            val opcode = rest[2].toInt()
            // 01 is "ounces" when it tells its unit, but "done" when it answers what we wrote, and we only ever write "grams".
            if (command == 6 && n == 1) { if (opcode != WRITE_REPLY) ounces = rest[6].toInt() == 1 else if (rest[6].toInt() == 1) ounces = false }
            if (command != 1 || n < 9 || opcode != 1) return null
            // Past its limit the number means nothing.
            if (rest[14].toInt() != 0) return null
            val tenths = (u16(6) shl 16) or u16(8)
            last.addLast(tenths)
            if (last.size > STILL_READINGS) last.removeFirst()
            // Every other one: the weighing rules expect four or five a second, as the first scale sent.
            if (count++ % 2 != 0) return null
            val still = last.size == STILL_READINGS && last.max() - last.min() <= STILL_TENTHS
            return ScaleReading(if (ounces) null else tenths / 10.0, still)
        }
    }

    private const val WRITE_REPLY = 3

    /** It does not say when it stands still: half a second within 0.2 g does. */
    private const val STILL_READINGS = 5
    private const val STILL_TENTHS = 2
}
