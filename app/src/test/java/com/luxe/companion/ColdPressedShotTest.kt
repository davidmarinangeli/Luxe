package com.luxe.companion

import android.app.Application
import android.os.Looper
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.Strength
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** The heard timer on a drink pumped in bursts (issue #46), and on an espresso, which must not have changed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class ColdPressedShotTest {
    private val vm by lazy { LuxeViewModel(ApplicationProvider.getApplicationContext<Application>()) }

    private fun wait(s: Double) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis((s * 1000).toLong()))
    private fun pump(s: Double) {
        vm.onPump(true, SystemClock.elapsedRealtime()); wait(s)
        vm.onPump(false, SystemClock.elapsedRealtime())
    }
    private fun arm(id: String) = vm.startTimerFor(BrewSetup(MachineFacts.drink(id)!!, 4, 3, Strength.TWO, null))

    @Test fun `bursts with pauses are one shot, ended by silence at the last burst`() {
        arm("cold_pressed_double")
        pump(5.3); wait(12.0)
        assertEquals(TimerPhase.RUNNING, vm.phase)
        repeat(4) { pump(8.0); wait(12.0) }
        pump(20.0)
        wait(62.0) // 179.3 s in: a brew may still be going
        assertEquals(TimerPhase.RUNNING, vm.phase)
        wait(1.0)
        assertEquals(TimerPhase.DONE, vm.phase)
        assertEquals(5.3 + 12 + 4 * 20 + 20, vm.elapsedS, 0.05)
        assertEquals(17.3, vm.mainStartS!!, 0.05)
    }

    /** The recording on issue #46, and the 2 min 22 s its owner counted on the machine. */
    private fun recorded() { arm("cold_pressed_double"); pump(5.4); wait(14.6); pump(4.0) }

    @Test fun `the long silence of a recorded brew does not end it, and Stop keeps the whole time`() {
        recorded(); wait(142.0 - 24.0)
        assertEquals(TimerPhase.RUNNING, vm.phase)
        vm.stopShot()
        assertEquals(142.0, vm.elapsedS, 0.05)
    }

    @Test fun `a burst after the long silence still belongs to the shot`() {
        recorded(); wait(80.0); pump(6.0)
        wait(69.0)
        assertEquals(TimerPhase.RUNNING, vm.phase)
        wait(2.0)
        assertEquals(TimerPhase.DONE, vm.phase)
        assertEquals(110.0, vm.elapsedS, 0.05)
    }

    @Test fun `past the usual brew, half a minute of silence ends it`() {
        arm("cold_pressed_double")
        pump(5.4); wait(170.0); pump(10.0)
        wait(29.0)
        assertEquals(TimerPhase.RUNNING, vm.phase)
        wait(2.0)
        assertEquals(TimerPhase.DONE, vm.phase)
        assertEquals(185.4, vm.elapsedS, 0.05)
    }

    @Test fun `Stop by hand in a pause ends it there, and the silence does not touch the next shot`() {
        arm("cold_pressed_double")
        pump(5.3); wait(10.0)
        vm.stopShot()
        assertEquals(15.3, vm.elapsedS, 0.05)
        arm("cold_pressed_double")
        vm.startShot(); wait(25.0)
        assertEquals(TimerPhase.RUNNING, vm.phase)
    }

    @Test fun `an espresso still ends with its main run`() {
        arm("espresso_double")
        pump(1.3); wait(9.0); pump(18.0)
        assertEquals(TimerPhase.DONE, vm.phase)
        assertEquals(28.3, vm.elapsedS, 0.05)
    }

    /** A noise taken for a pulse used to put the soak into the extraction: 30 s instead of 20. */
    @Test fun `a noise before the pulse does not count the soak as extraction`() {
        arm("espresso_double")
        pump(0.6); wait(3.4); pump(1.3); wait(9.0); pump(20.0)
        assertEquals(TimerPhase.DONE, vm.phase)
        assertEquals(20.0, vm.elapsedS - vm.mainStartS!!, 0.05)
    }

    /** The pump as it ran on one of the dock's recordings: two short runs, then the shot 51 s later. */
    @Test fun `a shot starts again after a noise long before it`() {
        arm("espresso_double")
        pump(3.5); wait(0.4); pump(1.0); wait(50.9); pump(1.4); wait(9.0); pump(13.8)
        assertEquals(TimerPhase.DONE, vm.phase)
        assertEquals(24.2, vm.elapsedS, 0.05)
        assertEquals(10.4, vm.mainStartS!!, 0.05)
    }

    @Test fun `a short gap in the hearing keeps the start of the main run`() {
        arm("espresso_double")
        pump(1.3); wait(9.0); pump(3.0); wait(0.5); pump(17.0)
        assertEquals(20.5, vm.elapsedS - vm.mainStartS!!, 0.05)
    }
}
