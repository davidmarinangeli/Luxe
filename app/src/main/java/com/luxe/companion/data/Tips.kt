package com.luxe.companion.data

/**
 * Tips: what the app says by itself, once, at the thing it is about. Twin: web/src/tips.ts; the cases in web/src/tipvectors.json hold for both.
 * Two belong to the first coffee, each in its own place. Then at most one a day, and only about something not used yet.
 */
enum class Tip {
    START, GRIND, BEANS, KITCHEN, SCALE, PUCK, PHONE, FILTER;

    val id get() = name.lowercase()
    val key get() = "tip.$id"
    val firstCoffee get() = this == START || this == GRIND

    companion object {
        /** The day of the last one that was not part of the first coffee. */
        const val LAST = "tip.last"
    }
}

/** A version for an app store says nothing about Gemini: no key, no puck photo (its terms in Europe). Twin: web/src/edition.ts. */
const val STORE = com.luxe.companion.Edition.PLAY

data class TipFacts(
    /** "android" or "web". */
    val app: String,
    /** AppPrefs.PLACE. */
    val place: String?,
    val shots: Int, val beans: Int,
    /** Used already: something ticked in My kitchen, a linked phone, a paired scale, a Gemini key, the filter's day. */
    val kitchen: Boolean, val linked: Boolean, val scale: Boolean, val key: Boolean, val filter: Boolean,
    val mini: Boolean, val store: Boolean,
    /** Tips already closed, the day of the last one, and today. */
    val seen: Set<String>, val last: Long?, val today: Long,
)

object Tips {
    private fun Tip.fits(f: TipFacts) = when (this) {
        Tip.START, Tip.GRIND -> f.shots == 0
        Tip.BEANS -> f.shots >= 1 && f.beans == 0
        Tip.KITCHEN -> f.shots >= 2 && !f.kitchen
        // Bluetooth is not for the web app; a phone that joins needs one that stays by the machine, and that is this app.
        Tip.SCALE -> f.app == "android" && f.shots >= 2 && !f.scale
        Tip.PUCK -> !f.store && f.shots >= 3 && !f.key
        Tip.PHONE -> f.app == "android" && f.place == "dock" && f.shots >= 2 && !f.linked
        Tip.FILTER -> f.shots >= 5 && !f.mini && !f.filter
    }

    /** The tips that may speak now, first things first: the screen shows the first whose thing is on it. */
    fun due(f: TipFacts): List<Tip> = Tip.entries.filter { it.id !in f.seen && (it.firstCoffee || f.last != f.today) && it.fits(f) }
}
