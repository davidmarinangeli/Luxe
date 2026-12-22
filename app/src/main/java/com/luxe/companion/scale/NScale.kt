package com.luxe.companion.scale

import java.util.UUID

/**
 * The owner's Huajun kitchen scale (Bluetooth name "NSCALE", vendor app SmartApple by Cannyscale), worked out from a
 * recording of the real one on 2026-12-22 (`docs/scale-lab.md`). Nothing is encrypted and no greeting is
 * needed: subscribe to [NOTIFY] and it sends 8 bytes about 4.4 times a second.
 *
 *     ac 05 00 | HH LL | US | ST | xx
 *
 * HH LL: the number on the display without its decimal point. US: unit in the high digit, lowest bit = below zero.
 * ST: ca = still, ce = moving. xx: unknown, it changes while everything else stands still, so it is ignored.
 */
object NScale {
    const val NAME = "NSCALE"
    val SERVICE: UUID = UUID.fromString("0000ffb0-0000-1000-8000-00805f9b34fb")
    val NOTIFY: UUID = UUID.fromString("0000ffb2-0000-1000-8000-00805f9b34fb")

    /** [grams] is null while the scale is set to another unit: ask for grams rather than convert a rounded number. */
    data class Reading(val grams: Double?, val still: Boolean)

    /** The name comes padded with spaces to a fixed length. */
    fun isScale(name: String?): Boolean = name?.trim() == NAME

    fun parse(b: ByteArray): Reading? {
        if (b.size != 8 || b[0] != 0xac.toByte() || b[1] != 0x05.toByte()) return null
        val still = when (b[6]) {
            0xca.toByte() -> true
            0xce.toByte() -> false
            else -> return null
        }
        val unit = b[5].toInt() and 0xf0
        if (unit != 0) return Reading(null, still)
        val tenths = ((b[3].toInt() and 0xff) shl 8) or (b[4].toInt() and 0xff)
        val below = b[5].toInt() and 1 != 0
        return Reading((if (below) -tenths else tenths) / 10.0, still)
    }
}
