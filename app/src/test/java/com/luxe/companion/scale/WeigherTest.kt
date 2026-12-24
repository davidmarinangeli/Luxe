package com.luxe.companion.scale

import com.luxe.companion.scale.WeighTask.Label
import com.luxe.companion.scale.Weigher.Event
import com.luxe.companion.scale.Weigher.Stage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeigherTest {
    /** Feeds a ramp from [from] to [to], then [still] still readings; returns what was heard. */
    private fun Weigher.go(from: Double, to: Double, steps: Int = 4, still: Int = 4): List<Event> {
        val heard = (1..steps).mapNotNull { on(from + (to - from) * it / steps, false) }
        return heard + (1..still).mapNotNull { on(to, true) }
    }

    @Test fun doseNeedsNoTare() {
        val empty = Weigher(WeighTask.EmptyPortafilter)
        assertEquals(listOf(Event.SETTLED), empty.go(0.0, 512.4))
        assertEquals(512.4, empty.net, .01)
        assertEquals(listOf(Event.LIFTED), empty.go(512.4, 0.0))

        val dose = Weigher(WeighTask.Dose(listOf(512.4), 9.0))
        assertEquals(listOf(Event.SETTLED), dose.go(0.0, 521.3))
        assertEquals(8.9, dose.net, .01)
        assertEquals(listOf(Event.LIFTED), dose.go(521.3, 0.0))
        assertEquals(8.9, dose.net, .01)
    }

    @Test fun theEmptyPortafilterIsNoDose() {
        val w = Weigher(WeighTask.Dose(listOf(512.4), 9.0))
        assertEquals(emptyList<Event>(), w.go(0.0, 512.6))
        assertEquals(Stage.LIVE, w.stage)
        // Taken away to grind: nothing was done, so the guide must not move on.
        assertEquals(emptyList<Event>(), w.go(512.6, 0.0))
    }

    @Test fun aDoseTaredOnTheScaleItselfCounts() {
        val w = Weigher(WeighTask.Dose(listOf(512.4), 9.0))
        assertEquals(listOf(Event.SETTLED), w.go(0.0, 9.1))
        assertEquals(9.1, w.net, .01)
    }

    @Test fun unknownPortafilterSaysNothing() {
        val w = Weigher(WeighTask.Dose(emptyList(), 18.0))
        assertEquals(emptyList<Event>(), w.go(0.0, 530.0))
        assertEquals(0.0, w.net, .0)
        assertTrue(w.unknown)
    }

    /** Weighed empty with the funnel (512.4), dosed without it, and the other way round: a 40 g funnel. */
    @Test fun theFunnelIsNoCoffee() {
        for ((empty, nominal) in listOf(512.4 to 9.0, 512.4 to 18.0, 512.4 to null)) {
            val dose = nominal ?: 22.0
            val off = Weigher(WeighTask.Dose(listOf(empty), nominal))
            assertEquals(emptyList<Event>(), off.go(0.0, empty - 40 + dose))
            assertEquals(1, off.funnel)
            assertEquals("$nominal", listOf(Event.SETTLED), off.go(0.0, empty + dose))
            assertEquals(dose, off.net, .01)
            assertEquals(empty - 40, off.learned!!, .01)

            // Known both ways from now on.
            val both = listOf(empty, off.learned!!)
            for (e in both) {
                val w = Weigher(WeighTask.Dose(both, nominal))
                assertEquals(listOf(Event.SETTLED), w.go(0.0, e + dose))
                assertEquals(dose, w.net, .01)
                assertEquals(emptyList<Event>(), Weigher(WeighTask.Dose(both, nominal)).go(0.0, e))
            }
        }
        val on = Weigher(WeighTask.Dose(listOf(472.4), 9.0))
        assertEquals(emptyList<Event>(), on.go(0.0, 521.4))
        assertEquals(-1, on.funnel)
        assertEquals(listOf(Event.SETTLED), on.go(521.4, 481.4))
        assertEquals(512.4, on.learned!!, .01)
    }

    /** With a funnel lighter than the coffee, what is left over must not pass for a dose. */
    @Test fun aLightFunnelIsNotADoseEither() {
        val w = Weigher(WeighTask.Dose(listOf(512.4), 18.0))
        assertEquals(emptyList<Event>(), w.go(0.0, 512.4 - 14 + 18))
    }

    @Test fun emptyWeightsAreKeptTwoAtMost() {
        assertEquals(listOf(512.4), Weigher.remember(emptyList(), 512.4))
        assertEquals(listOf(511.9), Weigher.remember(listOf(512.4), 511.9))
        assertEquals(listOf(472.0, 511.9), Weigher.remember(listOf(511.9), 472.0))
        assertEquals(listOf(600.0, 472.0), Weigher.remember(listOf(472.0, 511.9), 600.0))
    }

    @Test fun theCupAfterTheShot() {
        val y = WeighTask.Yield(214.0, 34.0, maxG = 85.0)
        val same = Weigher(y)
        assertEquals(listOf(Event.SETTLED), same.go(0.0, 248.2))
        assertEquals(34.2, same.net, .01)
        for (other in listOf(180.0, 420.0)) {
            val w = Weigher(y)
            assertEquals("another cup, $other g", emptyList<Event>(), w.go(0.0, other))
            assertTrue(w.unknown)
            w.go(other, 0.0)
            assertFalse(w.unknown)
        }
    }

    @Test fun somethingLeftOnTheScaleIsNoShot() {
        val m = CupMeter()
        repeat(4) { m.on(300.0, true, false, it * 225L) }
        m.start()
        repeat(100) { assertNull(m.on(300.0, true, true, 1000 + it * 225L)) }
        m.stop()
        assertFalse(m.pouring)
    }

    @Test fun aFingerIsNotAPortafilter() {
        assertEquals(emptyList<Event>(), Weigher(WeighTask.EmptyPortafilter).go(0.0, 40.0))
    }

    @Test fun topUpSettlesAgain() {
        val w = Weigher(WeighTask.Dose(listOf(500.0), 18.0))
        w.go(0.0, 517.0)
        assertEquals(listOf(Event.SETTLED), w.go(517.0, 518.2))
        assertEquals(18.2, w.net, .01)
    }

    @Test fun pourIntoAGlassTakesTheGlassOff() {
        val w = Weigher(WeighTask.Fill(Label.MILK, 100.0, inJug = false))
        assertEquals(emptyList<Event>(), w.go(0.0, 280.0))
        assertEquals(0.0, w.net, .01)
        assertEquals("a pause halfway is not the end", emptyList<Event>(), w.go(280.0, 330.0, 15))
        assertEquals(50.0, w.net, .01)
        assertEquals(listOf(Event.SETTLED), w.go(330.0, 379.0, 15))
        assertEquals(99.0, w.net, .01)
        assertEquals(listOf(Event.LIFTED), w.go(379.0, 0.0))
    }

    @Test fun aGlassTaredByHandWorksToo() {
        val w = Weigher(WeighTask.Fill(Label.MILK, 100.0, inJug = true))
        assertEquals(listOf(Event.SETTLED), w.go(0.0, 100.0, 25))
        assertEquals(100.0, w.net, 8.0)
    }

    @Test fun theJugFilledAwayFromTheScale() {
        val w = Weigher(WeighTask.Fill(Label.MILK, 100.0, inJug = true))
        w.go(0.0, 300.0); w.go(300.0, 0.0)
        assertEquals(listOf(Event.SETTLED), w.go(0.0, 401.0))
        assertEquals(101.0, w.net, .01)
    }

    @Test fun theCupUnderTheSpouts() {
        val m = CupMeter()
        var t = 0L
        fun on(g: Double, still: Boolean, started: Boolean) = m.on(g, still, started, t).also { t += 225 }
        repeat(4) { on(214.0, true, false) }
        m.cupG = 214.0
        m.start()
        assertTrue(m.under)
        assertFalse(m.pouring)
        repeat(40) { assertNull(on(214.0 + (it % 2) * .1, false, true)) } // pre-infusion, the pump shaking it
        val heard = (1..90).mapNotNull { on(214.0 + it * .38, false, true) }
        assertEquals(listOf(CupMeter.Event.FIRST_DRIP), heard)
        assertEquals(.38 / .225, m.flow, .1)
        assertTrue(m.pouring)
        m.stop()
        assertEquals(listOf(CupMeter.Event.SETTLED), (1..6).mapNotNull { on(249.0, true, true) })
        assertEquals(35.0, m.net, .01)
        on(0.0, false, true)
        assertEquals("the number stays once the cup is gone", 35.0, m.net, .01)
        m.reset()
        assertEquals(214.0, m.cupG!!, .01)
    }

    @Test fun noCupNoLiveShot() {
        val m = CupMeter()
        repeat(4) { m.on(0.0, true, false, 0) }
        m.start()
        assertFalse(m.under)
        assertNull(m.on(30.0, false, true, 1000))
        assertNull(m.cupG)
    }

    @Test fun anotherKnownCupIsRecognised() {
        fun weigh(gross: Double, vararg others: Double): Weigher {
            val w = Weigher(WeighTask.Yield(214.0, 34.0, maxG = 85.0, others = others.toList()))
            repeat(4) { w.on(gross, true) }
            return w
        }
        assertEquals(34.0, weigh(248.0, 96.0).net, .01)
        val small = weigh(130.0, 96.0)
        assertEquals(34.0, small.net, .01)
        assertEquals(96.0, small.cup!!, .01)
        val big = weigh(424.0, 96.0, 390.0)
        assertEquals(34.0, big.net, .01)
        assertEquals(390.0, big.cup!!, .01)
        // Far from the usual shot, or two that would fit: no guess.
        assertTrue(weigh(180.0, 96.0).unknown)
        assertTrue(weigh(424.0, 390.0, 380.0).unknown)
        assertEquals(listOf(215.0, 96.0), Weigher.rememberCup(listOf(96.0, 214.0), 215.0))
    }
}
