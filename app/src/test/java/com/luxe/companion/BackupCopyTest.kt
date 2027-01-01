package com.luxe.companion

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.luxe.companion.data.db.BeanEntity
import com.luxe.companion.data.db.LuxeDatabase
import com.luxe.companion.data.db.SettingEntity
import com.luxe.companion.data.db.ShotEntity
import com.luxe.companion.ui.screens.runUp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

/** What Android's own backup carries to a new phone, from the app leaving the screen to the first start over there. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class BackupCopyTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val dao = LuxeDatabase.get(app).dao()

    private fun until(what: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!what() && System.currentTimeMillis() < end) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(20) }
        assertTrue(what())
    }

    @Test fun aNewPhoneStartsWithTheLog() {
        val copy = File(app.filesDir, "copy/luxe.json")
        val photo = File(app.filesDir, "beans/bag_1.jpg").apply { parentFile!!.mkdirs(); writeBytes(byteArrayOf(1, 2, 3)) }
        val bean = BeanEntity(1, "Mokador", -1, true)
        runBlocking {
            dao.insertBean(bean)
            dao.insertShot(ShotEntity(id = 4, atMillis = 9, drinkId = "espresso_single", beanId = 1, grindUsed = 15, grindRec = null, strengthDots = 2, brewTemp = null, seconds = 30.0, firstDripSeconds = null, yieldMl = null, taste = null))
            dao.putAll(listOf(SettingEntity("app.onboarding", "1"), SettingEntity("gemini.key", "SECRET"), SettingEntity("bean.meta.1", """{"photo":"bag_1.jpg"}""")))
        }
        LuxeViewModel(app).keepCopy()
        until { copy.exists() }
        assertFalse("SECRET" in copy.readText())

        // The new phone: only the copy came along.
        photo.delete()
        runBlocking {
            dao.clearBeans(); dao.clearShots(); dao.clearSettings("")
        }
        LuxeViewModel(app)
        until { runBlocking { dao.shots().first().size == 1 } }
        runBlocking {
            assertEquals(listOf(bean), dao.beans().first())
            val s = dao.settings().first().associate { it.name to it.value }
            assertEquals("1", s["app.onboarding"])
            assertTrue("bag_1.jpg" in s.getValue("bean.meta.1"))
        }
        assertArrayEquals(byteArrayOf(1, 2, 3), photo.readBytes())
    }

    @Test fun deletingRecordingsLeavesNothing() {
        val dir = File(app.filesDir, "audio").apply { mkdirs() }
        listOf("grind_1.wav", "grind_1.json", "grind_1.motion.csv").forEach { File(dir, it).writeText("x") }
        val vm = LuxeViewModel(app)
        val zip = vm.recordingsZip()!!
        assertEquals(1, vm.recordingsCount())
        vm.deleteRecordings()
        assertEquals(0, vm.recordingsCount())
        assertEquals(0, dir.listFiles()!!.size)
        assertFalse(zip.exists())
    }

    @Test fun theGrindCountStartsAtZeroAndCatchesUp() {
        assertEquals(0.0, runUp(now = 12_000, startedAt = 10_000, shownAt = 12_000), 0.0)
        assertEquals(1375.0, runUp(now = 12_750, startedAt = 10_000, shownAt = 12_000), 0.0)
        assertEquals(5_000.0, runUp(now = 15_000, startedAt = 10_000, shownAt = 12_000), 0.0)
    }
}
