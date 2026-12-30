package com.luxe.companion.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.oned.EAN13Writer
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The bag's barcode: read off a photo at any angle, and what Open Food Facts answers (vectors shared with the web). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BagCodeTest {
    private val ean = "8000070025035"

    /** A 1600 × 1200 "photo" of a brown bag with a white label carrying the code, turned by [deg]. */
    private fun photo(deg: Float, code: Boolean = true): File {
        val bag = Bitmap.createBitmap(1600, 1200, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF8C5A36.toInt()) }
        if (code) {
            val m = EAN13Writer().encode(ean, BarcodeFormat.EAN_13, 480, 220)
            val label = Bitmap.createBitmap(m.width, m.height, Bitmap.Config.ARGB_8888)
            for (y in 0 until m.height) for (x in 0 until m.width) label.setPixel(x, y, if (m.get(x, y)) Color.BLACK else Color.WHITE)
            Canvas(bag).apply { rotate(deg, 800f, 600f); drawBitmap(label, 560f, 490f, null) }
        }
        return File.createTempFile("bag", ".jpg").also { f -> f.outputStream().use { bag.compress(Bitmap.CompressFormat.JPEG, 85, it) } }
    }

    @Test fun readsTheCodeAtAnyAngle() {
        for (deg in listOf(0f, 12f, 90f, 180f, -40f)) assertEquals("turned $deg", ean, BagCode.read(photo(deg)))
        assertNull(BagCode.read(photo(0f, code = false)))
    }

    @Test fun checkDigitAndUpc() {
        assertEquals(ean, BagCode.normalise(ean))
        assertNull(BagCode.normalise("8000070025036"))
        assertEquals("0762111206718", BagCode.normalise("762111206718"))
        assertEquals("96385074", BagCode.normalise("96385074"))
        assertNull(BagCode.normalise(null))
    }

    @Test fun databaseAnswers() {
        val cases = JSONArray(javaClass.getResource("/openfoodfacts.json")!!.readText())
        for (i in 0 until cases.length()) {
            val c = cases.getJSONObject(i)
            val why = c.getString("why")
            val p = BagCode.parse(c.getJSONObject("answer").toString(), c.getString("lang"))
            if (c.isNull("scan")) { assertNull(why, p); continue }
            val s = c.getJSONObject("scan")
            fun str(k: String) = if (s.isNull(k)) null else s.getString(k)
            assertEquals(why, BagScan(str("name"), str("roaster"), str("origin"), RoastLevel.of(str("roastLevel")), null, str("notes")), p!!.scan)
            assertEquals(why, c.getBoolean("image"), p.image != null)
        }
    }

    @Test fun namesAndShares() {
        assertEquals("Illycaffè classico", BagCode.tidyName("Illycaffè classico", "Illy"))
        assertEquals("Crema e Aroma", BagCode.tidyName("Crema e Aroma, 1 kg", "Lavazza"))
        assertEquals("Café grain Costa Rica, Finca", BagCode.tidyName("Café grain Costa Rica, Finca Paritilla", ""))
        assertEquals("80% Arabica, 20% Robusta", BagCode.species("Arabica 80%, 20% Robusta"))
        assertNull(BagCode.species("90% arabica 40% robusta"))
    }

    @Test fun theLabelWinsTheDatabaseFillsTheRest() {
        val db = BagScan("Oro", "Lavazza", "Honduras", null, null, "100% Arabica")
        assertEquals(BagScan("A", "Lavazza", "Honduras", RoastLevel.DARK, null, "100% Arabica"), BagCode.merge(BagScan(name = "A", roastLevel = RoastLevel.DARK), db))
        assertEquals(db, BagCode.merge(null, db))
        assertNull(BagCode.merge(null, null))
    }

    @Test fun theBarcodeStaysWithTheCoffee() {
        val m = BeanMeta(roaster = "Mokador", ean = ean)
        assertEquals(m, BeanMeta.fromJson(m.toJson()))
        assertNull(BeanMeta.fromJson("""{"roaster":"x","ean":"123"}""")!!.ean)
    }
}
