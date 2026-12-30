package com.luxe.companion.scale

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** From the maker's protocol document. */
class TimemoreTest {
    private fun weight(tenths: Int, over: Int = 0) = Timemore.frame(
        1, 1, byteArrayOf((tenths shr 24).toByte(), (tenths shr 16).toByte(), (tenths shr 8).toByte(), tenths.toByte(), 0, 18, 0, 7, over.toByte()),
    )

    @Test fun commandsAreTheOnesOthersSent() {
        fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
        // Tare and "grams", as published by people who drive a real Dot.
        assertEquals("a55a030d000064d1", hex(Timemore.frame(3, 13, ByteArray(0))))
        assertEquals("a55a0306000100e8a7", hex(Timemore.GRAMS))
    }

    @Test fun weightsComeOutAtHalfTheirPace() {
        val r = Timemore.Reader()
        val out = (1..10).flatMap { r.read(weight(342)) }
        assertEquals(5, out.size)
        assertEquals(34.2, out.last().grams!!, 1e-9)
        assertFalse("half a second first", out.first().still)
        assertTrue(out.last().still)
        assertFalse((1..2).flatMap { r.read(weight(360 + 20 * it)) }.last().still)
    }

    @Test fun belowZeroOuncesAndOverload() {
        val r = Timemore.Reader()
        assertEquals(-12.5, r.read(weight(-125)).single().grams!!, 1e-9)
        assertTrue("too heavy: no number", (1..4).all { r.read(weight(13000, over = 1)).isEmpty() })
        r.read(Timemore.frame(1, 6, byteArrayOf(1)))
        assertNull((1..2).flatMap { r.read(weight(10)) }.single().grams)
    }

    /**
     * Reported on Reddit, 2026-12-28: right for a moment, then "Set the scale to grams" for good. The scale answers our own "weigh in
     * grams" with 01 for "done", which was read as 01 for "ounces".
     */
    @Test fun doneIsNotOunces() {
        val done = Timemore.frame(3, 6, byteArrayOf(1))
        val r = Timemore.Reader()
        fun two() = (1..2).flatMap { r.read(weight(342)) }.single().grams
        assertEquals(34.2, two()!!, 1e-9)
        r.read(done)
        assertEquals(34.2, two()!!, 1e-9)
        // It was in ounces when we asked: done means it no longer is; "failed" changes nothing.
        r.read(Timemore.frame(1, 6, byteArrayOf(1)))
        assertNull(two())
        r.read(Timemore.frame(3, 6, byteArrayOf(0)))
        assertNull(two())
        r.read(done)
        assertEquals(34.2, two()!!, 1e-9)
        // Its own button, there and back.
        r.read(Timemore.frame(1, 6, byteArrayOf(1)))
        assertNull(two())
        r.read(Timemore.frame(1, 6, byteArrayOf(0)))
        assertEquals(34.2, two()!!, 1e-9)
    }

    @Test fun cutGluedAndNoisyMessages() {
        val r = Timemore.Reader()
        val two = weight(100) + weight(100)
        assertTrue(r.read(byteArrayOf(1, 2, 0xa5.toByte()) + two.copyOf(9)).isEmpty())
        assertEquals(10.0, r.read(two.copyOfRange(9, two.size)).single().grams!!, 1e-9)
    }

    @Test fun names() {
        assertEquals(ScaleKind.TIMEMORE, ScaleKind.named("TIMEMORE_Dot 1A2B"))
        assertEquals(ScaleKind.TIMEMORE, ScaleKind.named("Basic3 Link"))
        assertEquals(ScaleKind.HUAJUN, ScaleKind.named("NSCALE   "))
        assertNull(ScaleKind.named("Dot matrix printer"))
        assertTrue(Timemore.hasNoDisplay("TIMEMORE_Dot"))
        assertFalse(Timemore.hasNoDisplay("Basic3 Link"))
        assertEquals("fff0/fff1", ScaleKind.TIMEMORE.channel)
    }
}
