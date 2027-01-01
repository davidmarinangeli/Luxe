package com.luxe.companion.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.luxe.companion.data.db.BeanEntity
import com.luxe.companion.data.db.LuxeDao
import com.luxe.companion.data.db.LuxeDatabase
import com.luxe.companion.data.db.PuckEntity
import com.luxe.companion.data.db.SettingEntity
import com.luxe.companion.data.db.ShotEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29], application = android.app.Application::class)
class BackupTest {
    private fun shot(id: Long, at: Long = id * 1000, bean: Long? = 1) =
        ShotEntity(id = id, atMillis = at, drinkId = "espresso_single", beanId = bean, grindUsed = 15, grindRec = 9, strengthDots = 2, brewTemp = "LO", seconds = 31.4, firstDripSeconds = null, yieldMl = 34.0, taste = "bitter", notes = null, recipeId = null, mainStartS = 9.5, doseG = 9.1, grindMax = 25)
    private val bean = BeanEntity(1, "Mokador", -1, true)

    private fun <T> withDao(f: suspend (LuxeDao) -> T): T {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LuxeDatabase::class.java).allowMainThreadQueries().build()
        try { return runBlocking { f(db.dao()) } } finally { db.close() }
    }

    @Test fun everythingComesBackAndNothingPrivateLeaves() {
        val own = listOf("gemini.key", "link.state", "link.items", "link.fresh", "update.tokenExp", "scale.addr", "guest.on", "probe.audio", "count.day")
        val kept = mapOf("grind.mine.1.espresso_single" to "15", "mydrink.a" to "{}", "scale.empty.single" to "399", "bean.meta.1" to """{"roaster":"Mokador","photo":"bag_1.jpg"}""")
        val text = Backup.write(listOf(bean), listOf(shot(2), shot(1)), kept + own.associateWith { "SECRET" }, photo = { "data:image/jpeg;base64,QUJD" })
        assertTrue("SECRET" !in text)
        val b = Backup.read(text)!!
        assertEquals(listOf(bean), b.beans)
        assertEquals(listOf(shot(1), shot(2)), b.shots)
        val back = b.settings.associate { it.name to it.value }
        assertEquals(kept.keys, back.keys)
        assertEquals("data:image/jpeg;base64,QUJD", JSONObject(back.getValue("bean.meta.1")).getString("photo"))
        // A photo that is gone is left out, not named.
        assertTrue("bag_1.jpg" !in Backup.write(emptyList(), emptyList(), kept))
    }

    /** web/src/backupvector.json is also read by the web's own test: one file, both apps. */
    @Test fun aFileFromTheWebOpens() {
        val b = Backup.read(File("../web/src/backupvector.json").readText())!!
        assertEquals(listOf("Mokador", "Hoppenworth"), b.beans.map { it.name })
        assertEquals(listOf(1L, 2L), b.shots.map { it.id })
        assertEquals(null, b.shots[1].beanId)
        assertEquals(34.0, b.shots[0].yieldMl!!, .0)
        // An old web file with a key in it still gives it back; what belongs to one browser does not come along.
        assertEquals(setOf("gemini.key", "strength.espresso_single"), b.settings.map { it.name }.toSet())
    }

    @Test fun aBrokenFileIsRefused() {
        assertNull(Backup.read("holiday.jpg"))
        assertNull(Backup.read("""{"app":"other","data":{}}"""))
        val good = Backup.write(listOf(bean), listOf(shot(1)), emptyMap())
        assertNotNull(Backup.read(good))
        assertNull(Backup.read(good.replace("grindUsed", "grind")))
        assertNull(Backup.read(good.dropLast(20)))
    }

    @Test fun restoringReplacesShotsAndKeepsPhotosOffOtherShots() = withDao { dao ->
        dao.insertBean(bean.copy(name = "Old"))
        listOf(shot(1, at = 5), shot(2), shot(3)).forEach { dao.insertShot(it) }
        listOf(1L, 2L, 3L).forEach { dao.insertPuck(PuckEntity(atMillis = it, shotId = it, stage = "after", path = "$it.jpg")) }
        dao.putAll(listOf(SettingEntity("gem.3", "old"), SettingEntity("grind.mine.1.x", "3"), SettingEntity("theme", "dark"), SettingEntity("gemini.key", "k"), SettingEntity("sound.on", "on")))

        dao.restore(Backup.read(Backup.write(listOf(bean), listOf(shot(1), shot(2)), mapOf("sound.on" to "off")))!!)

        assertEquals(listOf(bean), dao.beans().first())
        assertEquals(setOf(shot(1), shot(2)), dao.shots().first().toSet())
        assertEquals(mapOf("theme" to "dark", "gemini.key" to "k", "sound.on" to "off"), dao.settings().first().associate { it.name to it.value })
        assertEquals(mapOf("1.jpg" to -1L, "2.jpg" to 2L, "3.jpg" to -1L), dao.pucks().first().associate { it.path to it.shotId })
    }
}
