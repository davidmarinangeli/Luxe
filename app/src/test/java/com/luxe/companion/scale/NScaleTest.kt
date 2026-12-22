package com.luxe.companion.scale

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Replays the recording of the real scale against the numbers read off its display. */
class NScaleTest {
    private class Line(val t: Double, val what: String, val text: String)

    private val lines = javaClass.getResourceAsStream("/scale/nscale.tsv")!!.bufferedReader().readLines()
        .map { it.split('\t') }.map { Line(it[0].toDouble(), it[1], it[2]) }

    private fun bytes(l: Line) = l.text.substringAfter(' ').chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    @Test fun everyWeightReadOffTheDisplay() {
        var last: NScale.Reading? = null
        var grams = 0
        for (l in lines) when (l.what) {
            "NOTIFY" -> last = NScale.parse(bytes(l)).also { assertNotNull(l.text, it) }
            "WEIGHT" -> {
                val shown = l.text.substringAfter("shown=").substringBefore(' ').toDouble()
                if (l.text.endsWith("unit=g")) { assertEquals(l.text, shown, last!!.grams!!, 0.001); assertTrue(last.still); grams++ }
                else assertNull(last!!.grams)
            }
        }
        assertEquals(8, grams)
    }

    @Test fun otherMessages() {
        assertNull(NScale.parse(ByteArray(8)))
        assertNull(NScale.parse(byteArrayOf(0xac.toByte(), 5)))
        // A press of the scale's +Plate button is not a weight.
        assertNull(NScale.parse(byteArrayOf(0xac.toByte(), 5, 0xfe.toByte(), 0x1e, 3, 0, 0xca.toByte(), 0)))
        assertTrue(NScale.isScale("NSCALE                 "))
        assertTrue(!NScale.isScale(null))
    }
}
