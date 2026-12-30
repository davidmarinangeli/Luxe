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
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** "Next" on the onboarding's microphone step asks for the permission; only "Skip" goes on without it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29], qualifiers = "w829dp-h393dp-land-xhdpi")
class OnboardingMicTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val app: Application = ApplicationProvider.getApplicationContext()
    private var granted by mutableStateOf(false)
    private var asked = 0

    private fun tap(id: Int) { rule.onNodeWithText(app.getString(id)).performClick(); rule.waitForIdle() }
    private fun shows(id: Int) { rule.onNodeWithText(app.getString(id)).assertIsDisplayed() }

    private fun openMicStep() {
        val vm = LuxeViewModel(app)
        rule.setContent {
            CompositionLocalProvider(LocalMicGranted provides granted, LocalRequestMic provides { asked++ }) {
                LuxeTheme(false) { Box(Modifier.size(829.dp, 393.dp)) { OnboardingScreen(vm) {} } }
            }
        }
        tap(R.string.ob_next)
        tap(R.string.ob_next)
        shows(R.string.onb_mic_title)
    }

    @Test fun nextAsksAndMovesOnOnlyOnceGranted() {
        openMicStep()
        tap(R.string.ob_next)
        assertEquals(1, asked)
        shows(R.string.onb_mic_title)
        // Refused: still here, and Next asks again.
        tap(R.string.ob_next)
        assertEquals(2, asked)
        shows(R.string.onb_mic_title)
        rule.runOnIdle { granted = true }
        rule.waitForIdle()
        shows(R.string.onb_ai_title)
    }

    @Test fun skipGoesOnWithoutAsking() {
        openMicStep()
        tap(R.string.onb_mic_skip)
        assertEquals(0, asked)
        shows(R.string.onb_ai_title)
    }

    @Test fun nextGoesStraightOnWhenAlreadyGranted() {
        granted = true
        openMicStep()
        tap(R.string.ob_next)
        assertEquals(0, asked)
        shows(R.string.onb_ai_title)
    }
}
