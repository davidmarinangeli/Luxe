package com.luxe.scalelab

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

class SolverTest {
    private val weights = listOf(0.0, 7.5, 212.3, 468.9, 1504.6, 0.0, -212.3)

    private fun solve(list: List<Double> = weights, encode: (Double) -> ByteArray) =
        Solver.solve(list.map { Sample(it, mapOf("k" to listOf(encode(it)))) })

    private fun check(encode: (Double) -> ByteArray): Formula {
        val r = solve(encode = encode)
        assertNotNull(r)
        for (w in weights + listOf(33.3, 999.9, -5.2)) assertEquals("$w ${r!!.formula.describe()}", w, r.formula.grams(encode(w))!!, 0.051)
        return r!!.formula
    }

    /** Lefu / Futula: little-endian tenths at 3, sign in byte 5. */
    @Test fun lefu() {
        check { w -> val v = (abs(w) * 10).roundToInt(); byteArrayOf(0xcf.toByte(), 0, 0, v.toByte(), (v shr 8).toByte(), if (w < 0) 1 else 0, 0, 0, 0x11) }
    }

    /** Chipsea / ICOMON FFB2: 28 bits of milligrams, the sign in the nibbles before them. */
    @Test fun icomon() {
        val f = check { w ->
            val v = (abs(w) * 1000).roundToInt()
            byteArrayOf(0xac.toByte(), 0x40, if (w < 0) 0x81.toByte() else 1, (v shr 24 and 0xf or 0x20).toByte(), (v shr 16).toByte(), (v shr 8).toByte(), v.toByte(), 0, 0, 0)
        }
        assertEquals(1000, f.div)
    }

    @Test fun signedBigEndian() {
        check { w -> val v = (w * 10).roundToInt(); byteArrayOf(3, 9, (v shr 8).toByte(), v.toByte(), 0x5a) }
    }

    /** One number typed wrong must not hide the formula. */
    @Test fun survivesOneTypo() {
        val list = listOf(0.0, 7.5, 212.3, 468.9, 1504.6)
        val r = Solver.solve(list.mapIndexed { i, w ->
            val v = (w * 10).roundToInt()
            Sample(if (i == 3) 648.9 else w, mapOf("k" to listOf(byteArrayOf(1, (v shr 8).toByte(), v.toByte()))))
        })
        assertEquals(4, r!!.matched)
    }

    /** Encrypted messages look like noise: no formula may come out of them. */
    @Test fun noiseGivesNothing() {
        repeat(200) { seed ->
            val rnd = Random(seed)
            assertNull(Solver.solve(weights.map { w -> Sample(w, mapOf("k" to List(20) { rnd.nextBytes(16) })) }))
        }
    }

    @Test fun needsThreeWeights() = assertNull(solve(listOf(0.0, 10.0, 20.0)) { w -> byteArrayOf(0, (w * 10).toInt().toByte()) })

    @Test fun hexText() {
        assertArrayEquals(byteArrayOf(0xfd.toByte(), 0, 4), parseHex("FD 00:04"))
        assertNull(parseHex("fd0"))
        assertNull(parseHex("zz"))
        assertEquals(12.5, parseShown("12,5")!!, 0.0)
        assertNull(parseShown("1,2,3"))
    }

    @Test fun advertPadding() {
        val ad = byteArrayOf(2, 1, 6, 3, 9, 65, 66)
        assertEquals(7, ScaleLink.advertLength(ad.copyOf(62)))
        // A scan response after a short first part.
        val both = ad.copyOf(62).also { it[31] = 2; it[32] = 10; it[33] = 4 }
        assertEquals(34, ScaleLink.advertLength(both))
    }
}
