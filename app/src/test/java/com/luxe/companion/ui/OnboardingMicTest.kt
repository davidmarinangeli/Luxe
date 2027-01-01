package com.luxe.companion.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.ui.screens.OnboardingScreen
import com.luxe.companion.ui.theme.LocalMicGranted
import com.luxe.companion.ui.theme.LocalRequestMic
import com.luxe.companion.ui.theme.LuxeTheme
import com.luxe.companion.data.machine.AppPrefs
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The first opening: a tap on a card is the answer, and "Not now" goes on without the microphone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29], qualifiers = "w829dp-h393dp-land-xhdpi")
class OnboardingMicTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val vm = LuxeViewModel(app)
    private var granted by mutableStateOf(false)
    private var asked = 0
    private var done = 0

    private fun tap(id: Int) {
        rule.onNodeWithText(app.getString(id), substring = true).performClick()
        settle()
    }
    /** Twice: what was just written reaches the screen only on the pass after it. */
    private fun settle() = repeat(2) { rule.mainClock.advanceTimeBy(600); rule.waitForIdle() }
    private fun shows(id: Int) { rule.onNodeWithText(app.getString(id)).assertIsDisplayed() }
    private fun kept(key: String): String? { runBlocking { withTimeout(5_000) { while (vm.stored(key) == null) delay(20) } }; return runBlocking { vm.stored(key) } }

    private fun openMicStep(place: Int) {
        // The bars never rest: the clock is turned by hand.
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalMicGranted provides granted, LocalRequestMic provides { asked++ }) {
                LuxeTheme(false) { Box(Modifier.size(829.dp, 393.dp)) { OnboardingScreen(vm) { done++ } } }
            }
        }
        rule.mainClock.advanceTimeBy(500)
        tap(R.string.model_es601_short)
        shows(R.string.wel_place_title)
        tap(place)
        shows(R.string.wel_mic_title)
    }

    @Test fun ownPhoneSleepsAsItAlwaysDoes() {
        openMicStep(R.string.wel_hand)
        assertEquals("es601", kept(AppPrefs.MODEL))
        assertEquals(AppPrefs.HAND, kept(AppPrefs.PLACE))
        assertEquals("off", kept(AppPrefs.DOCK_KEEP_ON))
        assertEquals("off", kept(AppPrefs.DOCK_SHELF))
        // Refused: still here, and it can be asked again.
        tap(R.string.wel_mic_on)
        tap(R.string.wel_mic_on)
        assertEquals(2, asked)
        assertEquals(0, done)
        rule.runOnUiThread { granted = true }
        settle()
        shows(R.string.wel_mic_try)
        tap(R.string.wel_go)
        assertEquals(1, done)
    }

    @Test fun besideTheMachineItStaysOnAndNotNowGoesOn() {
        openMicStep(R.string.wel_dock)
        assertEquals("on", kept(AppPrefs.DOCK_KEEP_ON))
        assertEquals("on", kept(AppPrefs.DOCK_SHELF))
        tap(R.string.wel_mic_skip)
        assertEquals(0, asked)
        assertEquals(1, done)
    }
}
