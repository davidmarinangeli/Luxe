package com.luxe.companion.scale

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.net.URLEncoder

/**
 * "Does your scale work with Luxe?" (owner, 2026-12-23: wanted before the scale is released). It tries the real thing: finds the
 * scale, listens to it and has the owner compare one number with its display. Only then is it paired. What a scale Luxe
 * does not know said goes into a report. The radio is [ScaleProbe]; here are only the rules.
 */
class ScaleCheck(private val radio: Radio) {
    interface Radio {
        fun scan()
        fun connect(address: String)
        fun close()
    }

    enum class Stage { START, LOOKING, TRYING, COMPARE, WORKS, NOT_YET }

    /** Why not: no connection, no messages, messages in another language, or a number unlike the display's. */
    enum class Why { REFUSED, SILENT, OTHER, WRONG }

    data class Near(val address: String, val name: String)

    var stage by mutableStateOf(Stage.START)
        private set
    var why by mutableStateOf(Why.REFUSED)
        private set
    /** In the order they were first heard, so no row moves under a finger. */
    val near = mutableStateListOf<Near>()
    var picked by mutableStateOf<Near?>(null)
        private set
    /** The last weight, null while the scale is set to another unit. */
    var reading by mutableStateOf<ScaleReading?>(null)
        private set

    /** The phone's Bluetooth refuses to search. */
    var deaf by mutableStateOf(false)
        private set

    private val readers = mutableMapOf<ScaleKind, ScaleReader>()
    private val offers = LinkedHashSet<String>()
    private val said = LinkedHashSet<String>()

    fun look() {
        near.clear()
        picked = null
        deaf = false
        stage = Stage.LOOKING
        radio.scan()
    }

    fun leave() {
        radio.close()
        stage = Stage.START
        picked = null
        near.clear()
    }

    fun deaf() { if (stage == Stage.LOOKING) deaf = true }

    /** A device nearby. One that is known to work needs no picking. */
    fun heard(address: String, name: String?, rssi: Int) {
        val label = name?.trim().orEmpty()
        if (stage != Stage.LOOKING || label.isEmpty()) return
        val n = Near(address, label)
        if (ScaleKind.named(label) != null) return pick(n)
        if (rssi >= NEAR_DBM && near.size < MAX_NEAR && near.none { it.address == address }) near += n
    }

    fun pick(n: Near) {
        picked = n
        reading = null
        readers.clear()
        offers.clear()
        said.clear()
        stage = Stage.TRYING
        radio.connect(n.address)
    }

    /** What the scale offers, one line per characteristic: only for the report. */
    fun offered(line: String) { offers += line }

    /** A message from the scale on [channel], "ffb0/ffb2". */
    fun frame(channel: String, bytes: ByteArray) {
        if (stage != Stage.TRYING && stage != Stage.COMPARE) return
        val line = channel + " " + bytes.joinToString("") { "%02x".format(it) }
        said.remove(line)
        said += line
        if (said.size > KEPT) said.remove(said.first())
        val kind = ScaleKind.entries.firstOrNull { it.channel == channel } ?: return
        reading = readers.getOrPut(kind) { kind.reader() }.read(bytes).lastOrNull() ?: return
        stage = Stage.COMPARE
    }

    /** The connection failed or broke. Once numbers came through it is worth looking again; before, it is a no. */
    fun lost() {
        if (stage == Stage.COMPARE) look() else if (stage == Stage.TRYING) no(Why.REFUSED)
    }

    /** Connected for long enough and still no weight. */
    fun waited() { if (stage == Stage.TRYING) no(if (said.isEmpty()) Why.SILENT else Why.OTHER) }

    /** Something is on it, maybe still settling: only now is there a number to ask about. */
    val loaded get() = (reading?.grams ?: 0.0) >= 3

    /** There is something on it and it stands still: the moment to compare. */
    val comparable get() = reading?.let { it.still && (it.grams ?: 0.0) >= 3 } == true

    /** The answer to "is it the number on the display?"; the address to pair if so. */
    fun same(yes: Boolean): String? {
        if (stage != Stage.COMPARE) return null
        if (!yes) { no(Why.WRONG); return null }
        // Let go of it first: a scale talks to one at a time, and the app connects next.
        radio.close()
        stage = Stage.WORKS
        return picked?.address
    }

    private fun no(w: Why) {
        why = w
        radio.close()
        stage = Stage.NOT_YET
    }

    private fun findings(version: String, messages: Int) = buildString {
        append("Scale: ${picked?.name}\nResult: ${why.name.lowercase()}\nLuxe $version\n\n")
        append("Shop link or model:\nNumber on the display while testing:\n\n")
        append("Offers:\n").append(offers.take(MAX_OFFERS).joinToString("\n")).append("\n\nSaid:\n").append(said.toList().takeLast(messages).joinToString("\n"))
    }

    // %20 and not +, which a mail program shows as it is.
    private fun e(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    /**
     * A new issue on the project's GitHub, filled in: the name, what the scale offers and its last [messages]. Never its address.
     * It is a public page, and the owner sends it.
     */
    fun report(version: String, messages: Int): String =
        "https://github.com/davidmarinangeli/Luxe/issues/new?title=${e("Bluetooth scale: ${picked?.name}")}&body=${e(findings(version, messages))}"

    /** The same as an email to [to]: whoever sends it can be answered, and nothing is public. */
    fun mail(to: String, version: String, messages: Int): String =
        "mailto:$to?subject=${e("Bluetooth scale: ${picked?.name}")}&body=${e(findings(version, messages))}"

    companion object {
        /** Weaker than this is another room. */
        private const val NEAR_DBM = -80
        private const val MAX_NEAR = 6
        private const val KEPT = 24
        private const val MAX_OFFERS = 14
    }
}
