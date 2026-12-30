package com.luxe.companion.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.TimerPhase
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.ui.screens.GuideScreen
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LuxeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The cup's weight on the timer: typed on the keypad, or run up by holding + (with -Pshots it also saves pictures). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [29], qualifiers = "w829dp-h393dp-land-xhdpi")
class WeightEntryTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val vm by lazy { LuxeViewModel(app) }

    private fun open() {
        // The timer's breathing ring never idles.
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread {
            vm.resetTimer()
        }
        rule.setContent {
            LuxeTheme(false) {
                // As wide as beside the menu, at the step that brews.
                Box(Modifier.size(829.dp, 393.dp).background(LocalLuxe.current.bg0).padding(start = 92.dp)) {
                    GuideScreen(vm, MachineFacts.drink("espresso_single")!!, {}, startStep = 5)
                }
            }
        }
        settle()
        // The guide takes a shot for its own once it sees it running.
        phase(TimerPhase.RUNNING); settle(); phase(TimerPhase.DONE); settle()
        rule.onNodeWithText(app.getString(R.string.yield_measured)).performClick()
        settle()
    }

    private fun phase(p: TimerPhase) = rule.runOnUiThread {
        LuxeViewModel::class.java.getDeclaredMethod("setPhase", TimerPhase::class.java).apply { isAccessible = true }.invoke(vm, p)
    }

    private fun settle() {
        // With the clock held, state changed outside the composition has to be announced by hand.
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(1_000)
    }
    private fun tap(text: String) { rule.onNodeWithText(text).performClick(); settle() }
    private fun tapOn(description: Int) { rule.onNodeWithContentDescription(app.getString(description)).performClick(); settle() }
    private fun shoot(name: String) {
        val dir = File(System.getProperty("luxe.shots") ?: return).apply { mkdirs() }
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(Canvas(bmp)) }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun `a typed weight replaces the value and closes the keypad`() {
        open()
        shoot("weight_card_dark")
        tapOn(R.string.yield_type)
        shoot("weight_pad_empty_dark")
        listOf("4", "1", ".", "3").forEach(::tap)
        shoot("weight_pad_dark")
        tap(app.getString(R.string.inv_note_save))
        assertEquals(41.3, vm.yieldMl, 0.0)
        // Back on the card, still open.
        rule.onNodeWithText("41.3").assertExists()
        tap(app.getString(R.string.dose_add))
        tapOn(R.string.dose_type)
        listOf("9", ".", "4").forEach(::tap)
        shoot("weight_pad_dose_dark")
        tap(app.getString(R.string.inv_note_save))
        assertEquals(9.4, vm.doseG, 0.0)
        assertEquals(41.3, vm.yieldMl, 0.0)
        shoot("weight_card_dose_dark")
    }

    @Test fun `back leaves the weight as it was`() {
        open()
        shoot("weight_card_2")
        val was = vm.yieldMl
        tapOn(R.string.yield_type)
        tap("8")
        shoot("weight_pad_2")
        // The guide has a way back of its own: the keypad's is the last one drawn.
        rule.onAllNodesWithContentDescription(app.getString(R.string.rc_back)).onLast().performClick(); settle()
        assertEquals(was, vm.yieldMl, 0.0)
    }

    @Test fun `a new shot closes the keypad`() {
        open()
        tapOn(R.string.yield_type)
        rule.runOnUiThread { vm.resetTimer() }
        settle()
        rule.onNodeWithContentDescription(app.getString(R.string.key_delete)).assertDoesNotExist()
    }

    @Test fun `holding plus runs up faster and faster`() {
        open()
        val was = vm.yieldMl
        val plus = rule.onNodeWithContentDescription(app.getString(R.string.yield_more))
        plus.performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(1_400)
        val first = vm.yieldMl - was
        rule.mainClock.advanceTimeBy(1_000)
        val second = vm.yieldMl - was - first
        plus.performTouchInput { up() }
        settle()
        val end = vm.yieldMl
        settle()
        assertTrue("$first g, then $second g", first > 3 && second > first)
        assertEquals(end, vm.yieldMl, 0.0)
    }
}
