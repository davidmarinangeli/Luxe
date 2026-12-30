package com.luxe.scalelab

import android.app.Application
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel

enum class Screen { INTRO, SCAN, TESTS, END }

enum class StepKind { WEIGH, NEGATIVE, UNIT, POUR, OFF }

class Step(val id: String, val title: Int, val body: Int, val kind: StepKind = StepKind.WEIGH)

val STEPS = listOf(
    Step("zero", R.string.zero_t, R.string.zero_b),
    Step("coin", R.string.coin_t, R.string.coin_b),
    Step("glass", R.string.glass_t, R.string.glass_b),
    Step("full", R.string.full_t, R.string.full_b),
    Step("heavy", R.string.heavy_t, R.string.heavy_b),
    Step("tare", R.string.tare_t, R.string.tare_b),
    Step("minus", R.string.minus_t, R.string.minus_b, StepKind.NEGATIVE),
    Step("unit", R.string.unit_t, R.string.unit_b, StepKind.UNIT),
    Step("pour", R.string.pour_t, R.string.pour_b, StepKind.POUR),
    Step("off", R.string.off_t, R.string.off_b, StepKind.OFF),
)
val EXTRA = Step("extra", R.string.extra_t, R.string.extra_b)

/** What the screens draw. */
data class LabState(
    val screen: Screen = Screen.INTRO,
    val devices: List<Heard> = emptyList(),
    val scanFailed: Boolean = false,
    val link: Link = Link.OFF,
    val listening: Boolean = false,
    val silent: Boolean = false,
    val messages: Int = 0,
    val lastHex: String = "",
    val step: Int = 0,
    val extra: Boolean = false,
    val weighed: Int = 0,
    val solved: Boolean = false,
    val reading: Double? = null,
) {
    val current get() = if (extra) EXTRA else STEPS[step]
}

class LabViewModel(app: Application) : AndroidViewModel(app), ScaleLink.Listener {
    val log = LabLog(app)
    private val link = ScaleLink(app, log, this)
    private val main = Handler(Looper.getMainLooper())

    var state by mutableStateOf(LabState())
        private set

    private val devices = LinkedHashMap<String, Heard>()
    private val smooth = HashMap<String, Double>()
    private var address: String? = null
    private var quietSince = 0L
    private var everReady = false
    private var failures = 0

    private class Recent(val at: Long, val bytes: ByteArray)
    private val recent = HashMap<String, ArrayDeque<Recent>>()
    private val samples = ArrayList<Sample>()
    private var formula: Formula? = null

    init {
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            log.add("CRASH", e.stackTraceToString())
            before?.uncaughtException(t, e)
        }
    }

    val bluetoothOn get() = link.bluetoothOn

    // ---- scan

    fun scan() {
        state = state.copy(screen = Screen.SCAN, scanFailed = false)
        link.startScan()
        main.removeCallbacks(refresh)
        main.post(refresh)
    }

    /** The list is redrawn once every 2 s, so rows do not jump under a finger. */
    private val refresh = object : Runnable {
        override fun run() {
            if (state.screen != Screen.SCAN) return
            val now = SystemClock.elapsedRealtime()
            state = state.copy(devices = devices.values.filter { now - it.lastSeen < 15000 }
                .sortedWith(compareByDescending<Heard> { likely(it) }.thenByDescending { it.rssi }).take(12))
            main.postDelayed(this, 2000)
        }
    }

    override fun onHeard(device: Heard) {
        val s = smooth[device.address]?.let { it * .7 + device.rssi * .3 } ?: device.rssi.toDouble()
        smooth[device.address] = s
        val known = devices[device.address]
        devices[device.address] = device.copy(rssi = s.toInt(), name = device.name ?: known?.name, services = device.services.ifEmpty { known?.services.orEmpty() })
    }

    override fun onScanFailed(code: Int) { state = state.copy(scanFailed = true) }

    fun pick(device: Heard) {
        log.add("PICK", "${device.address} name=${device.name ?: "-"}")
        address = device.address
        failures = 0
        everReady = false
        state = state.copy(screen = Screen.TESTS, listening = false, silent = false, messages = 0, lastHex = "")
        link.stopScan()
        main.removeCallbacks(tick)
        main.postDelayed(tick, 1000)
        connect()
    }

    fun wrongScale() {
        address = null
        main.removeCallbacks(reconnect)
        main.removeCallbacks(tick)
        link.forget()
        // What another device said must not take part in the sums.
        recent.clear(); samples.clear(); formula = null
        state = state.copy(step = 0, extra = false, weighed = 0, solved = false, reading = null)
        link.stopScan()
        scan()
    }

    // ---- link

    private fun connect() { address?.let { link.connect(it) } }

    private val reconnect = Runnable { if (!state.listening) connect() }

    override fun onLink(state: Link) {
        this.state = this.state.copy(link = state)
        when (state) {
            Link.READY -> { everReady = true; failures = 0; quietSince = SystemClock.elapsedRealtime() }
            Link.LOST -> {
                failures++
                // Never got in: it may be a scale that only advertises.
                if (!everReady && failures >= 3) listenOnly()
                else { main.removeCallbacks(reconnect); main.postDelayed(reconnect, 3000) }
            }
            else -> Unit
        }
    }

    fun listenOnly() {
        main.removeCallbacks(reconnect)
        state = state.copy(listening = true, silent = false)
        quietSince = SystemClock.elapsedRealtime()
        link.listenOnly()
    }

    fun wake(): Boolean = link.wake()

    fun command(text: String): Boolean = link.command(text)

    /** Says "silent" after 8 s without a message while we could be hearing some. */
    private val tick = object : Runnable {
        override fun run() {
            val now = SystemClock.elapsedRealtime()
            val open = state.link == Link.READY || state.listening
            val silent = open && state.messages == 0 && now - quietSince > 8000
            if (silent != state.silent) { if (silent) log.add("SILENT"); state = state.copy(silent = silent) }
            main.postDelayed(this, 1000)
        }
    }

    override fun onFrame(key: String, bytes: ByteArray) {
        // The length is part of the kind: many scales mix weight messages with shorter status ones.
        val kind = "$key#${bytes.size}"
        val list = recent.getOrPut(kind) { ArrayDeque() }
        list.addLast(Recent(SystemClock.elapsedRealtime(), bytes))
        while (list.size > 40) list.removeFirst()
        val g = formula?.takeIf { it.key == kind }?.grams(bytes)
        state = state.copy(messages = state.messages + 1, lastHex = bytes.hex(), reading = g ?: state.reading)
    }

    // ---- tests

    /** [shown] is the number on the display; only grams take part in the sums. */
    fun save(shown: Double, unit: String = "g") {
        val now = SystemClock.elapsedRealtime()
        // Everything of the last 2 s, or the last one said: some scales only speak when the weight changes.
        val frames = recent.mapValues { (_, list) ->
            list.filter { now - it.at < 2000 }.ifEmpty { listOf(list.last()) }.map { it.bytes }
        }
        log.add("WEIGHT", "step=${state.current.id} shown=$shown unit=$unit last=" +
            frames.entries.joinToString(" ") { "${it.key}:${it.value.last().hex()}" })
        if (unit == "g") {
            samples += Sample(shown, frames)
            val r = Solver.solve(samples)
            formula = r?.formula
            log.add("FORMULA", if (r == null) "none yet" else "${r.formula.describe()} matched=${r.matched}/${r.total}")
        }
        val f = formula
        state = state.copy(
            weighed = state.weighed + 1,
            solved = f != null,
            reading = f?.let { recent[it.key]?.lastOrNull()?.let { r -> it.grams(r.bytes) } },
        )
        advance()
    }

    fun skip() { log.add("SKIP", state.current.id); advance() }

    fun note(what: String) = log.add("NOTE", what)

    fun offDone() { log.add("NOTE", "off confirmed"); advance() }

    private fun advance() {
        state = if (state.extra || state.step == STEPS.lastIndex) state.copy(screen = Screen.END, extra = false)
        else state.copy(step = state.step + 1)
        if (state.screen == Screen.TESTS) log.add("STEP", state.current.id)
    }

    fun back() {
        when {
            state.screen == Screen.SCAN -> { link.stopScan(); state = state.copy(screen = Screen.INTRO) }
            state.extra -> state = state.copy(screen = Screen.END, extra = false)
            state.screen == Screen.TESTS && state.step > 0 -> { state = state.copy(step = state.step - 1); log.add("BACK", state.current.id) }
            state.screen == Screen.TESTS -> wrongScale()
            state.screen == Screen.END -> state = state.copy(screen = Screen.TESTS)
        }
    }

    fun another() { log.add("STEP", "extra"); state = state.copy(screen = Screen.TESTS, extra = true) }

    override fun onCleared() {
        main.removeCallbacksAndMessages(null)
        link.close()
    }

    companion object {
        private val words = listOf("scale", "kitchen", "food", "nutri", "canny", "smartapple", "weigh", "lefu", "bilancia", "sdic", "chipsea", "huajun", "kt")
        private val services = setOf("fff0", "ffb0", "ffe0", "1910", "181d")

        fun likely(d: Heard): Boolean {
            val n = d.name?.lowercase().orEmpty()
            return d.services.any { it in services } || (n.isNotEmpty() && words.any { if (it == "kt") n.startsWith(it) else it in n })
        }
    }
}
