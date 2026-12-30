package com.luxe.companion.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.ui.screens.SettingsScreen
import com.luxe.companion.ui.theme.LuxeTheme
import com.luxe.companion.update.Release
import com.luxe.companion.update.UpdateState
import com.luxe.companion.update.Updater
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals
import com.luxe.companion.BuildConfig
import com.luxe.companion.ui.screens.versionLabel
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29], qualifiers = "w829dp-h393dp-land-xhdpi")
/** Settings renders every update state (a 40 dp Cta used to crash it as soon as a download was ready). */
class UpdateRowTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    @Test fun `a release is called what its own app calls itself`() {
        assertEquals("0.1.110", versionLabel(110))
        assertEquals("0.2.0", versionLabel(114))
        assertEquals("0.2.7", versionLabel(121))
        assertEquals(BuildConfig.VERSION_NAME, versionLabel(BuildConfig.VERSION_CODE))
    }

    @Test fun states() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        @Suppress("UNCHECKED_CAST")
        val f = Updater::class.java.getDeclaredField("_state").apply { isAccessible = true }.get(Updater) as MutableStateFlow<UpdateState>
        val r = Release(25, "Luxe 0.1.25", "x", "u", 7156008)
        val vm = LuxeViewModel(app)
        rule.setContent { LuxeTheme(false) { Box(Modifier.size(829.dp, 393.dp)) { SettingsScreen(vm, {}) } } }
        for (s in listOf(UpdateState.Idle, UpdateState.Checking, UpdateState.UpToDate(0), UpdateState.Available(r), UpdateState.Downloading(r, .5f),
            UpdateState.Ready(r, File("x")), UpdateState.Installing(r), UpdateState.Failed("boom"), UpdateState.Failed("b", UpdateState.Ready(r, File("x"))))) {
            rule.runOnUiThread { f.value = s }
            rule.waitForIdle()
        }
    }
}
