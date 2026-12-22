package com.luxe.scalelab

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasSetTextAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The real activity, tapped through: a weight typed by hand ends up in the file handed to other apps. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h740dp-xhdpi")
class MainActivityTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun typeAndExport() {
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[LabViewModel::class.java]
        rule.runOnUiThread { vm.pick(Heard("AA:BB:CC:DD:EE:01", "Kitchen", -40, emptyList(), true, 0)) }
        rule.waitForIdle()
        rule.onNode(hasSetTextAction()).performTextInput("12,5")
        rule.onNodeWithText("Salva e continua").performClick()
        rule.onNodeWithText("Una moneta").assertExists()
        rule.onNodeWithText("Esporta quello che c'è").performClick()
        val chooser = shadowOf(rule.activity).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION") val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        @Suppress("DEPRECATION") val uri = send.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)!!
        val text = rule.activity.contentResolver.openInputStream(uri)!!.reader().readText()
        assertTrue("WEIGHT\tstep=zero shown=12.5 unit=g" in text)
    }
}
