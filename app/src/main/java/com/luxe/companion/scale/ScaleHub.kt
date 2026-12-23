package com.luxe.companion.scale

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.luxe.companion.audio.Chime
import kotlin.math.abs

/**
 * The scale as the screens see it: connected or not, and the weighing the open step asked for. Compose state,
 * main thread only. Without a paired scale [link] stays OFF and nothing in the app shows.
 */
class ScaleHub(context: Context) : ScaleLink.Listener {
    enum class Link { OFF, SEARCHING, ON }

    /** What the full-screen weight shows. */
    data class Shown(val task: WeighTask, val stage: Weigher.Stage, val net: Double, val unknown: Boolean = false, val funnel: Int = 0, val learned: Double? = null)

    private val radio = ScaleLink(context, this)

    var link by mutableStateOf(Link.OFF)
        private set
    val on get() = link == Link.ON
    /** Counts drops, so the island can say it once. */
    var losses by mutableIntStateOf(0)
        private set
    /** The scale is set to ml, oz…: it must go back to grams. */
    var wrongUnit by mutableStateOf(false)
        private set
    var shown by mutableStateOf<Shown?>(null)
        private set
    /** The guide clip is open for the current weighing. */
    var teaching by mutableStateOf(false)
    /** Tapped away until the scale is empty again. */
    var hidden by mutableStateOf(false)

    var cup by mutableStateOf(CupShown())
        private set

    data class CupShown(val cupG: Double? = null, val pouring: Boolean = false, val net: Double = 0.0, val flow: Double = 0.0, val settled: Boolean = false)

    val bluetoothOn get() = radio.bluetoothOn
    val locationMissing get() = radio.locationMissing

    var onCup: (CupMeter.Event) -> Unit = {}
    /** The empty cup was weighed: worth keeping for the shots to come. */
    var onCupWeighed: (Double) -> Unit = {}
    /** Something was put on or taken off: counts as use, like a touch. */
    var onMoved: () -> Unit = {}
    /** Connected, a weight that settled, gone. */
    var onSound: (Chime) -> Unit = {}
    /** -1 before the shot, 0 while it runs, 1 after. */
    var shotPhase: () -> Int = { -1 }

    private var weigher: Weigher? = null
    private var onEvent: (Weigher.Event, Double) -> Unit = { _, _ -> }
    private val meter = CupMeter()
    private var lastGross = 0.0

    // ---- connection

    /** The app is in front: wait for the paired scale. */
    fun listen(address: String) {
        if (link == Link.OFF) link = Link.SEARCHING
        radio.listen(address)
    }

    /** The app left the screen, or the scale was forgotten. */
    fun close() { radio.close(); link = Link.OFF }

    override fun onConnected() { link = Link.ON; onSound(Chime.SCALE_ON) }
    override fun onGone() { link = Link.SEARCHING; losses++; wrongUnit = false; onSound(Chime.SCALE_OFF) }

    override fun onBytes(bytes: ByteArray) {
        val r = NScale.parse(bytes) ?: return
        wrongUnit = r.grams == null
        read(r.grams ?: return, r.still)
    }

    // ---- weighing

    /** The open step wants [task]; [event] hears it settle (with the grams) and be lifted off. */
    fun begin(task: WeighTask, teach: Boolean, event: (Weigher.Event, Double) -> Unit): Weigher {
        val w = Weigher(task)
        weigher = w
        onEvent = event
        // The cup was weighed on the step before and still stands there: no need to say it again.
        hidden = task == WeighTask.Cup && lastGross >= 15 && abs(lastGross - (meter.cupG ?: 0.0)) < 1
        teaching = teach && !hidden
        shown = Shown(task, w.stage, w.net)
        return w
    }

    /** [w] from [begin]: while one screen slides over another, the next one has already begun its own. */
    fun end(w: Weigher) {
        if (weigher !== w) return
        weigher = null
        shown = null
        teaching = false
    }

    /** The empty cup's weight, from last time or just weighed. */
    fun setCup(grams: Double?) { meter.cupG = grams; publish() }

    fun shotStarted() { meter.start(); publish() }
    fun shotStopped() { meter.stop() }
    fun newShot() { meter.reset(); publish() }

    /** One reading, from the radio or the pretend scale. */
    fun read(gross: Double, still: Boolean, t: Long = SystemClock.elapsedRealtime()) {
        if (abs(gross - lastGross) > 3) onMoved()
        lastGross = gross
        val e = meter.on(gross, still, shotPhase() >= 0, t)
        publish()
        if (e != null) onCup(e)
        if (e == CupMeter.Event.SETTLED) onSound(Chime.STEADY)

        val w = weigher ?: return
        val ev = w.on(gross, still)
        if (gross < 3) hidden = false
        if (w.stage != Weigher.Stage.WAITING) teaching = false
        shown = Shown(w.task, w.stage, w.net, w.unknown, w.funnel, w.learned)
        if (ev == Weigher.Event.SETTLED && w.task == WeighTask.Cup) { setCup(w.net); onCupWeighed(w.net) }
        if (ev == Weigher.Event.SETTLED && !hidden) onSound(Chime.STEADY)
        if (ev != null) onEvent(ev, w.net)
    }

    private fun publish() { cup = CupShown(meter.cupG, meter.pouring, meter.net, meter.flow, meter.settled) }

    // ---- the pretend scale of the test build, and the tests

    fun pretend(on: Boolean) { link = if (on) Link.ON else Link.OFF }
}
