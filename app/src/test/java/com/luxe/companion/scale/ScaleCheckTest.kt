package com.luxe.companion.scale

import com.luxe.companion.scale.ScaleCheck.Stage
import com.luxe.companion.scale.ScaleCheck.Why
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLDecoder

class ScaleCheckTest {
    private val asked = mutableListOf<String>()
    private val check = ScaleCheck(object : ScaleCheck.Radio {
        override fun scan() { asked += "scan" }
        override fun connect(address: String) { asked += address }
        override fun close() { asked += "close" }
    })

    private fun weight(tenths: Int, still: Boolean = true, unit: Int = 0) =
        byteArrayOf(0xac.toByte(), 5, 0, (tenths shr 8).toByte(), tenths.toByte(), unit.toByte(), (if (still) 0xca else 0xce).toByte(), 0x11)

    @Test fun theKnownScaleNeedsNoPicking() {
        check.look()
        check.heard("AA", "Neighbour TV", -60)
        check.heard("BB", "NSCALE   ", -90)
        assertEquals(Stage.TRYING, check.stage)
        assertEquals(listOf("scan", "BB"), asked)
        check.frame(ScaleKind.HUAJUN.channel, weight(0))
        assertEquals(Stage.COMPARE, check.stage)
        assertFalse("an empty scale proves nothing", check.comparable || check.loaded)
        check.frame(ScaleKind.HUAJUN.channel, weight(2140, still = false))
        assertFalse(check.comparable)
        check.frame(ScaleKind.HUAJUN.channel, weight(2140))
        assertTrue(check.comparable)
        assertEquals("BB", check.same(true))
        assertEquals("let go before the app connects", "close", asked.last())
        assertEquals(Stage.WORKS, check.stage)
    }

    /** Issue #56: right for a second, then "Set the scale to grams" and no way on. */
    @Test fun aTimemoreIsPairedAfterItAnswersOurOrder() {
        fun say(command: Int, opcode: Int, vararg b: Int) =
            check.frame(ScaleKind.TIMEMORE.channel, Timemore.frame(opcode, command, ByteArray(b.size) { b[it].toByte() }))
        fun weigh() = repeat(10) { say(1, 1, 0, 0, 0x03, 0xe8, 0, 0, 0, 0, 0) }
        check.look()
        check.heard("DD", "TIMEMORE_Dot", -50)
        weigh()
        assertTrue(check.comparable)
        say(6, 3, 1)
        weigh()
        assertEquals(100.0, check.reading!!.grams!!, 1e-9)
        assertTrue(check.comparable)
        assertEquals("DD", check.same(true))
    }

    /** What a Themis Ultra said to 0.2.10, which answered "not yet". */
    @Test fun aBookooIsFoundByItselfAndRead() {
        check.look()
        check.heard("EE", "BOOKOO_SC_U 123456", -60)
        assertEquals(Stage.TRYING, check.stage)
        check.offered("0ffe/ff11 1a")
        check.frame("0ffe/ff11", BookooTest.hex("030b000000012b00a7c62b000046005a05010070"))
        assertEquals(Stage.COMPARE, check.stage)
        assertEquals(429.5, check.reading!!.grams!!, 1e-9)
        assertTrue(check.loaded)
        assertEquals("EE", check.same(true))
    }

    @Test fun aRefusedSearchIsSaidUntilTheNextOne() {
        check.deaf()
        assertFalse("nobody is searching", check.deaf)
        check.look()
        check.deaf()
        assertTrue(check.deaf)
        check.look()
        assertFalse(check.deaf)
    }

    @Test fun onlyNamedAndNearOnesAreListed() {
        check.look()
        check.heard("A", null, -40)
        check.heard("B", "Far away", -95)
        repeat(3) { check.heard("C", "Kitchen", -50) }
        repeat(9) { check.heard("D$it", "Thing $it", -50) }
        assertEquals("Kitchen", check.near.first().name)
        assertEquals(6, check.near.size)
    }

    @Test fun anotherNameWithTheSameLanguageWorks() {
        check.look(); check.pick(ScaleCheck.Near("C", "Other brand"))
        check.frame(ScaleKind.HUAJUN.channel, weight(300))
        assertEquals("C", check.same(true))
    }

    @Test fun ouncesAreNotCompared() {
        check.look(); check.pick(ScaleCheck.Near("C", "NSCALE"))
        check.frame(ScaleKind.HUAJUN.channel, weight(300, unit = 0x20))
        assertNull(check.reading!!.grams)
        assertFalse(check.comparable)
    }

    @Test fun whyNot() {
        fun picked() { check.look(); check.pick(ScaleCheck.Near("11:22:33:44:55:66", "Kitchen & co")) }
        picked(); check.lost(); assertEquals(Why.REFUSED, check.why)
        picked(); check.waited(); assertEquals(Why.SILENT, check.why)
        picked(); check.offered("fff0/fff4 10"); check.frame("fff0/fff4", byteArrayOf(1, 2, 0xff.toByte())); check.waited()
        assertEquals(Why.OTHER, check.why)
        assertEquals(Stage.NOT_YET, check.stage)
        val url = check.report("0.1.1", 20)
        val text = URLDecoder.decode(url.substringAfter("body="), "UTF-8")
        assertTrue(text, "Kitchen & co" in text && "fff0/fff4 0102ff" in text && "fff0/fff4 10" in text)
        assertFalse("its address stays here", "11:22" in URLDecoder.decode(url, "UTF-8"))
        val mail = check.mail("a@b.dev", "0.1.1", 20)
        assertTrue(mail, mail.startsWith("mailto:a@b.dev?subject=") && '+' !in mail)
        assertEquals(text, URLDecoder.decode(mail.substringAfter("body="), "UTF-8"))
        picked(); check.frame(ScaleKind.HUAJUN.channel, weight(300)); assertNull(check.same(false)); assertEquals(Why.WRONG, check.why)
        // Numbers came through, then it fell asleep: look again rather than say no.
        picked(); check.frame(ScaleKind.HUAJUN.channel, weight(300)); check.lost(); assertEquals(Stage.LOOKING, check.stage)
    }

    /** Twenty-byte messages and a long list of characteristics still make a code a phone can read. */
    @Test fun theReportFitsACode() {
        check.look(); check.pick(ScaleCheck.Near("C", "A scale with a long name"))
        repeat(30) { check.offered("0000fff0-1212-efde-1523-785feabcd123/ff$it 3e") }
        repeat(60) { i -> check.frame("fff0/fff4", ByteArray(20) { (i + it).toByte() }) }
        check.waited()
        val url = check.report("0.1.112", 6)
        assertTrue("${url.length}", url.length < 1600)
        com.google.zxing.qrcode.QRCodeWriter().encode(url, com.google.zxing.BarcodeFormat.QR_CODE, 0, 0)
    }
}
