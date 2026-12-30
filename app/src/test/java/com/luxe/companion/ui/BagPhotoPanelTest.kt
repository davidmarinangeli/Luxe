package com.luxe.companion.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.ui.screens.BeansScreen
import com.luxe.companion.ui.screens.PreviewHooks
import com.luxe.companion.ui.theme.LuxeTheme
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

/**
 * "Scan the bag" always offers the QR, whether or not this device has a usable camera: a dock that is not a locked
 * kiosk has a camera app, and used to open it with no way to use another phone.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29], qualifiers = "w829dp-h393dp-land-xhdpi")
class BagPhotoPanelTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val app: Application = ApplicationProvider.getApplicationContext()

    @After fun resetHooks() {
        PreviewHooks.forceCamera = null
        PreviewHooks.fakeUrl = null
    }

    private fun s(id: Int, vararg a: Any) = app.getString(id, *a)

    private fun open(camera: Boolean): LuxeViewModel {
        PreviewHooks.forceCamera = camera
        PreviewHooks.fakeUrl = "http://192.168.1.42:8765/p/3f9a1c0be27d45a8e1"
        val vm = LuxeViewModel(app)
        rule.setContent { LuxeTheme(false) { Box(Modifier.size(829.dp, 393.dp)) { BeansScreen(vm, startIn = "new") {} } } }
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Kiambu AA")
        rule.onNodeWithText(s(R.string.scan_bag)).performClick()
        rule.waitForIdle()
        return vm
    }

    @Test fun withACameraBothTheQrAndTheCameraAreOffered() {
        open(camera = true)
        rule.onNodeWithText(s(R.string.pk_same_wifi, "192.168.1.42:8765")).assertIsDisplayed()
        rule.onNodeWithText(s(R.string.pk_this_phone)).assertIsDisplayed()
    }

    @Test fun onTheKioskOnlyTheQr() {
        open(camera = false)
        rule.onNodeWithText(s(R.string.pk_same_wifi, "192.168.1.42:8765")).assertIsDisplayed()
        rule.onAllNodesWithText(s(R.string.pk_this_phone)).assertCountEquals(0)
    }

    @Test fun thePhotoBringsTheEditorBackWithWhatWasTyped() {
        val vm = open(camera = false)
        val f = File(app.cacheDir, "bag.jpg")
        f.outputStream().use { Bitmap.createBitmap(64, 80, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 90, it) }
        rule.runOnUiThread { vm.scanBag(f) }
        rule.waitForIdle()
        rule.onNodeWithText("Kiambu AA").assertIsDisplayed()
        rule.onAllNodesWithText(s(R.string.scan_qr_title)).assertCountEquals(0)
    }

    @Test fun aKnownBarcodeOpensANewBagOfThatCoffee() {
        val vm = open(camera = false)
        vm.addBean("Mokador", -1, com.luxe.companion.data.machine.BrewTemp.LO, com.luxe.companion.data.BeanMeta(ean = "8000070025035"), null)
        rule.waitUntil(5_000) { shadowOf(android.os.Looper.getMainLooper()).idle(); vm.beans.value.any { it.name == "Mokador" } }
        val id = vm.beans.value.first { it.name == "Mokador" }.id
        rule.runOnUiThread { vm.bagScan.value = LuxeViewModel.BagScanUi(seq = 9, ean = "8000070025035", known = id) }
        rule.waitUntil(5_000) { rule.onAllNodesWithText(s(R.string.scan_known)).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText(s(R.string.ed_bag_save)).assertIsDisplayed()
    }
}
