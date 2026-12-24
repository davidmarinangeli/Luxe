package com.luxe.scalelab

import kotlin.math.abs

/** What the display showed, and the last messages of each kind ([Frame.key]) around that moment. */
class Sample(val grams: Double, val frames: Map<String, List<ByteArray>>)

/** Where the weight sits in a message: [width] bytes at [offset], divided by [div]. */
data class Formula(
    val key: String,
    val offset: Int,
    val width: Int,
    val bigEndian: Boolean,
    /** The first digit of the first byte is flags, not weight (Chipsea / ICOMON scales do this). */
    val lowNibble: Boolean,
    val signed: Boolean,
    val div: Int,
    /** Byte and mask of the "below zero" bit, once a negative sample gave it away. */
    val signByte: Int = -1,
    val signMask: Int = 0,
) {
    fun raw(b: ByteArray): Long? {
        if (b.size < offset + width) return null
        var v = 0L
        for (i in 0 until width) {
            var x = b[if (bigEndian) offset + i else offset + width - 1 - i].toLong() and 0xff
            if (lowNibble && i == 0) x = x and 0x0f
            v = (v shl 8) or x
        }
        if (signed && v >= 1L shl (width * 8 - 1)) v -= 1L shl (width * 8)
        return v
    }

    fun grams(b: ByteArray): Double? {
        val v = (raw(b) ?: return null) / div.toDouble()
        val below = signByte in b.indices && (b[signByte].toInt() and signMask) != 0
        return if (below) -abs(v) else v
    }

    fun describe(): String = "$key byte $offset..${offset + width - 1} ${if (bigEndian) "BE" else "LE"}" +
        (if (lowNibble) " low-nibble" else "") + (if (signed) " signed" else "") + " /$div g" +
        (if (signByte >= 0) " sign=byte$signByte&0x%02x".format(signMask) else "")
}

/**
 * Finds the bytes that hold the weight by trying every place, width and divisor against the weights read
 * off the display. It is a hint shown while recording: the exported log is what the real decoder is written from.
 */
object Solver {
    private val divs = intArrayOf(10, 100, 1000, 1, 2, 5, 20)

    class Result(val formula: Formula, val matched: Int, val total: Int)

    fun solve(samples: List<Sample>): Result? {
        // Three different weights that are not zero: fewer fit too many places by chance.
        if (samples.map { it.grams }.filter { it != 0.0 }.distinct().size < 3) return null
        var best: Result? = null
        for (key in samples.flatMap { it.frames.keys }.distinct()) {
            val size = samples.mapNotNull { s -> s.frames[key]?.minOfOrNull { it.size } }.minOrNull() ?: continue
            for (width in 2..4) for (offset in 0..size - width) for (be in booleanArrayOf(true, false))
                for (nibble in booleanArrayOf(false, true)) for (signed in booleanArrayOf(false, true)) for (div in divs) {
                    if (nibble && (signed || !be)) continue
                    val f = Formula(key, offset, width, be, nibble, signed, div)
                    // One wrong number typed by hand must not hide the answer.
                    val matched = samples.count { fits(f, it) }
                    val nonZero = samples.filter { it.grams != 0.0 && fits(f, it) }.map { abs(it.grams) }.distinct().size
                    if (nonZero < 3 || matched < samples.size - 1) continue
                    if (best == null || matched > best.matched) best = Result(f, matched, samples.size)
                }
        }
        return best?.let { Result(withSign(it.formula, samples), it.matched, it.total) }
    }

    private fun fits(f: Formula, s: Sample): Boolean = s.frames[f.key].orEmpty().any { near(f, s, it) }

    /** Signed layouts must match the sign; in the others the sign is a bit elsewhere, found by [withSign]. */
    private fun near(f: Formula, s: Sample, b: ByteArray): Boolean {
        val g = (f.raw(b) ?: return false) / f.div.toDouble()
        val off = if (f.signed) abs(g - s.grams) else abs(abs(g) - abs(s.grams))
        return off <= maxOf(0.11, 0.51 / f.div)
    }

    private fun withSign(f: Formula, samples: List<Sample>): Formula {
        if (f.signed || samples.none { it.grams < 0 }) return f
        val hits = samples.filter { it.grams != 0.0 }.mapNotNull { s ->
            s.frames[f.key]?.lastOrNull { near(f, s, it) }?.let { (s.grams < 0) to it }
        }
        if (hits.none { it.first } || hits.all { it.first }) return f
        val size = hits.minOf { it.second.size }
        for (i in 0 until size) {
            if (i in f.offset until f.offset + f.width && !(f.lowNibble && i == f.offset)) continue
            for (bit in 7 downTo 0) {
                val mask = 1 shl bit
                if (f.lowNibble && i == f.offset && mask < 0x10) continue
                if (hits.all { (neg, b) -> ((b[i].toInt() and mask) != 0) == neg }) return f.copy(signByte = i, signMask = mask)
            }
        }
        return f
    }
}
