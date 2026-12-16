package com.luxe.companion.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.luxe.companion.data.db.BeanEntity
import com.luxe.companion.data.db.LuxeDatabase
import com.luxe.companion.data.db.PuckEntity
import com.luxe.companion.data.db.SettingEntity
import com.luxe.companion.data.db.ShotEntity
import java.io.File
import java.time.LocalDate

/**
 * A lived-in kitchen: two coffees, a few days of shots with tastes, a puck photo, care dates and an
 * inventory. The screenshot tests (AllScreensShots) render on it, and "Luxe beta" offers it in Care so a
 * fresh install on the owner's phone looks like the dock instead of an empty app.
 */
object DemoData {
    /** Returns the id of the newest shot (the one with the puck). */
    suspend fun seed(ctx: Context, now: Long = System.currentTimeMillis()): Long {
        val dao = LuxeDatabase.get(ctx).dao()
        val photo = File(File(ctx.filesDir, "pucks").apply { mkdirs() }, "puck_demo.jpg")
        Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888).also { b ->
            val cv = Canvas(b)
            cv.drawColor(Color.rgb(60, 60, 62))
            cv.drawCircle(200f, 200f, 170f, Paint().apply { color = Color.rgb(74, 52, 38) })
            photo.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        }
        val day = 86_400_000L
        dao.insertBean(BeanEntity(name = "Lavazza Tierra", roastEpochDay = LocalDate.now().minusDays(60).toEpochDay(), active = false))
        val bean = dao.insertBean(BeanEntity(name = "Mokador 100% Arabica", roastEpochDay = LocalDate.now().minusDays(24).toEpochDay(), active = true))
        val tastes = listOf("sour", "sour", "balanced", "bitter", "balanced", "balanced", null)
        var last = 0L
        tastes.forEachIndexed { i, t ->
            last = dao.insertShot(
                ShotEntity(
                    atMillis = now - (tastes.size - i) * day / 2, drinkId = if (i % 3 == 2) "espresso_double" else "espresso_single",
                    beanId = bean, grindUsed = 14 - i / 2, grindRec = 12, strengthDots = 2, brewTemp = "M",
                    seconds = 33.0 + i * 1.7, firstDripSeconds = 13.5, yieldMl = 26.0 + i, taste = t, mainStartS = 10.4,
                ),
            )
        }
        dao.insertPuck(
            PuckEntity(
                atMillis = now, shotId = last, stage = "after", path = photo.path,
                verdict = "Compact puck", checks = "+Dry surface\n!Dirty rim at 3 o'clock", source = "gemini", issue = "ok",
            ),
        )
        listOf("espresso_single" to (13 to 12), "espresso_double" to (11 to 10), "americano_single" to (null to 14)).forEach { (d, g) ->
            g.first?.let { dao.put(SettingEntity("grind.mine.$bean.$d", it.toString())) }
            dao.put(SettingEntity("grind.rec.$bean.$d", g.second.toString()))
        }
        val today = LocalDate.now().toEpochDay()
        dao.put(SettingEntity("care.filter", (today - 40).toString()))
        dao.put(SettingEntity("care.clean", (today - 12).toString()))
        dao.put(SettingEntity("care.hd", "3"))
        // A kitchen: oat milk and a few sauces in, vanilla syrup not (the Menu's unlock line names it).
        listOf("oat", "caramel", "chocolate", "honey", "cinnamon", "cocoa", "cream", "tonic").forEach { dao.put(SettingEntity("inv.$it", "1")) }
        dao.put(SettingEntity("inv.oat.note", "Oatly Barista"))
        dao.put(SettingEntity("inv.chocolate.note", "Lindt 70%"))
        dao.put(SettingEntity(SEEDED, now.toString()))
        return last
    }

    /** Set once the demo data went in (beta builds only offer it once). */
    const val SEEDED = "demo.seeded"
}
