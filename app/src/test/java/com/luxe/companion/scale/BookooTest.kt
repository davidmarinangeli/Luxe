package com.luxe.companion.scale

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Messages of a real Themis Ultra, from a report its owner sent in (2026-12-30), and the maker's document. */
class BookooTest {
    companion object {
        fun hex(s: String) = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    }

    private val said = listOf(
        "030b000000012b00a7d02b7a9346005a0501008f" to 429.6,
        "030b000000012b00a7c62b3ea546005a050100eb" to 429.5,
        "030b000000012b00a7c62b1f0746005a05010068" to 429.5,
        "030b000000012b00a7c62b00ae46005a050100de" to 429.5,
        "030b000000012b00a7c62d000146005a05010077" to 429.5,
        "030b000000012b00a7d02d000346005a05010063" to 429.6,
        "030b000000012b00a9102b004d46005a050100e5" to 432.8,
        "030b000000012b0000002b000046005a05010011" to 0.0,
    )

    private fun message(grams: Double): ByteArray {
        val h = Math.round(Math.abs(grams) * 100).toInt()
        val b = hex("030b000000012b0000002b000046005a05010000")
        b[6] = (if (grams < 0) '-' else '+').code.toByte()
        b[7] = (h shr 16).toByte(); b[8] = (h shr 8).toByte(); b[9] = h.toByte()
        b[19] = b.fold(0) { x, y -> x xor y.toInt() }.toByte()
        return b
    }

    @Test fun whatTheRealOneSaid() {
        said.forEach { (m, g) -> assertEquals(m, g, Bookoo.grams(hex(m))!!, 1e-9) }
        assertEquals("built like the real ones", said[7].first, message(0.0).joinToString("") { "%02x".format(it) })
    }

    @Test fun belowZeroAndHeavierThanTwoBytes() {
        assertEquals(-12.3, Bookoo.grams(message(-12.3))!!, 1e-9)
        assertEquals(1999.9, Bookoo.grams(message(1999.9))!!, 1e-9)
    }

    @Test fun brokenOrOtherMessagesAreNoWeight() {
        val b = hex(said[0].first)
        assertNull("one byte changed on the way", Bookoo.grams(b.clone().also { it[8] = 0 }))
        assertNull(Bookoo.grams(b.copyOf(19)))
        assertNull(Bookoo.grams(hex("030a01000008")))
        assertNull(Bookoo.grams(ByteArray(0)))
        assertNull("checksum alone is not enough", Bookoo.grams(ByteArray(20)))
    }

    /** Ten a second or four: the weighing rules get their usual pace, and "still" takes half a second. */
    @Test fun paceAndStillGoByTheClock() {
        for (every in listOf(50L, 100L, 230L)) {
            var t = 0L
            val r = Bookoo.Reader { t }
            fun say(g: Double, ms: Long) = (0 until ms step every).flatMap { t += every; r.read(message(g)) }
            val out = say(34.2, 2000)
            assertTrue("$every: ${out.size}", out.size in 7..11)
            assertFalse("$every", out.first().still)
            assertTrue("$every", out.last().still)
            assertFalse("$every: moved", say(36.0, 300).last().still)
            assertTrue("$every", say(36.0, 1000).last().still)
        }
    }

    @Test fun pouringIsNotStillAndTremblingIs() {
        var t = 0L
        val r = Bookoo.Reader { t }
        val pour = (1..30).flatMap { t += 100; r.read(message(it * .15)) }
        assertTrue(pour.none { it.still })
        val hum = (1..20).flatMap { t += 100; r.read(message(if (it % 2 == 0) 4.5 else 4.7)) }
        assertTrue(hum.last().still)
    }

    @Test fun afterASilenceItStartsOver() {
        var t = 0L
        val r = Bookoo.Reader { t }
        repeat(10) { t += 100; r.read(message(20.0)) }
        t += 5000
        assertFalse(r.read(message(20.0)).single().still)
    }

    @Test fun names() {
        assertEquals(ScaleKind.BOOKOO, ScaleKind.named("BOOKOO_SC_U 123456"))
        assertEquals(ScaleKind.BOOKOO, ScaleKind.named("BOOKOO_SC 123456"))
        assertNull("their pressure gauge", ScaleKind.named("BOOKOO_EM 123456"))
        assertNull(ScaleKind.named(null))
        assertEquals("0ffe/ff11", ScaleKind.BOOKOO.channel)
    }
}
