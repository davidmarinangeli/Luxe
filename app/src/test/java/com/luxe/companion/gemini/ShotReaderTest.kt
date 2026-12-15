package com.luxe.companion.gemini

import com.luxe.companion.data.machine.BrewTemp
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ShotReaderTest {
    private val cur = Current(grind = 12, strengthDots = 2, temp = BrewTemp.M)
    private val full = """{"agrees": false, "reading": "Corto e acido.", "causes": [{"label": "21,8 s", "warn": true}],
        "change": {"lever": "temp", "to": "HI"}, "tip": {"text": "Scalda la tazza.", "source": "Gemini"}}"""

    @Test fun partialShowsOnlyClosedPieces() {
        assertNull(ShotReader.partial("""{"agr"""))
        val a = ShotReader.partial("""{"agrees": false, "reading": "Corto e ac""")!!
        assertEquals(false, a.agrees)
        assertNull(a.reading)
        val b = ShotReader.partial("""{"agrees": false, "reading": "Corto, e acido.", "causes": [{"label": "21,8 s", "wa""")!!
        assertEquals("Corto, e acido.", b.reading)
        assertTrue(b.causes.isEmpty())
        val c = ShotReader.partial(full)!!
        assertEquals(Change(Lever.TEMP, "HI"), c.change)
        assertEquals("Scalda la tazza.", c.tip?.text)
    }

    @Test fun checkKeepsOneValidChange() {
        val r = ShotReader.pieces(JSONObject(full))
        assertEquals(Change(Lever.TEMP, "HI"), ShotReader.check(r, cur, Change(Lever.GRIND, "11"))!!.change)
        // The same change as the coach's is agreement.
        val same = ShotReader.check(r, cur, Change(Lever.TEMP, "HI"))!!
        assertEquals(true, same.agrees); assertNull(same.change)
        // A setting the machine does not have, or no change at all, breaks the rules.
        assertNull(ShotReader.check(r.copy(change = Change(Lever.GRIND, "30")), cur, null))
        assertNull(ShotReader.check(r.copy(change = Change(Lever.TEMP, "M")), cur, null))
        assertNull(ShotReader.check(r.copy(change = null), cur, null))
        assertNull(ShotReader.check(r.copy(reading = " "), cur, null))
        // Agreeing drops any change; intensity can come as dots.
        assertNull(ShotReader.check(r.copy(agrees = true), cur, null)!!.change)
        assertEquals("3", ShotReader.valid(Change(Lever.STRENGTH, "•••"), cur)?.to)
        assertEquals("LO", ShotReader.valid(Change(Lever.TEMP, "bassa"), cur)?.to)
    }

    @Test fun roundTripsForTheKeptReading() {
        val r = ShotReader.check(ShotReader.pieces(JSONObject(full)), cur, null)!!
        assertEquals(r, ShotReading.fromJson(r.toJson()))
    }

    @Test fun lookupReadsTheFourLinesAndSources() {
        val j = JSONObject(
            """{"candidates":[{"content":{"parts":[{"text":"specie: 100% arabica\ntostatura: media\norigine: miscela\nnote: sconosciute"}]},
               "groundingMetadata":{"groundingChunks":[{"web":{"uri":"https://x","title":"mokador.it"}}]}}]}""",
        )
        val info = ShotReader.parseLookup(j)!!
        assertEquals("100% arabica", info.species)
        assertEquals("media", info.roast)
        assertNull(info.notes)
        assertEquals(listOf("mokador.it"), info.sources)
        assertEquals(info, BeanInfo.fromJson(info.toJson()))
    }

    @Test fun tasteLeadsTheChange() {
        val r = ShotReader.pieces(JSONObject(full))
        // Balanced: no change, whatever Gemini says.
        assertNull(ShotReader.check(r.copy(change = Change(Lever.GRIND, "10")), cur, null, com.luxe.companion.data.Taste.BALANCED))
        // Bitter wants coarser / shorter / cooler; sour the opposite.
        assertNull(ShotReader.check(r.copy(change = Change(Lever.GRIND, "10")), cur, null, com.luxe.companion.data.Taste.BITTER))
        assertEquals(Change(Lever.GRIND, "13"), ShotReader.check(r.copy(change = Change(Lever.GRIND, "13")), cur, null, com.luxe.companion.data.Taste.BITTER)!!.change)
        assertEquals(Change(Lever.TEMP, "LO"), ShotReader.check(r.copy(change = Change(Lever.TEMP, "LO")), cur, null, com.luxe.companion.data.Taste.BITTER)!!.change)
        assertNull(ShotReader.check(r.copy(change = Change(Lever.TEMP, "LO")), cur, null, com.luxe.companion.data.Taste.SOUR))
        assertEquals(Change(Lever.STRENGTH, "1"), ShotReader.check(r.copy(change = Change(Lever.STRENGTH, "1")), cur, null, com.luxe.companion.data.Taste.SOUR)!!.change)
    }
}
