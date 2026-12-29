package com.luxe.companion.data

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.luxe.companion.R

/** The cups a drink can be served in, in the order of the shelves. The web's twin is web/src/cups.ts; both keep the choice under the same keys. */
enum class Cup(@StringRes val nameRes: Int) {
    GLASS(R.string.cup_glass), CAFE(R.string.cup_cafe), PORCELAIN(R.string.cup_porcelain), DRIP(R.string.cup_drip), DUSK(R.string.cup_dusk), BUBBLE(R.string.cup_bubble),
    LAGOON(R.string.cup_lagoon), MINT(R.string.cup_mint), CELADON(R.string.cup_celadon), STONEWARE(R.string.cup_stoneware), SPECKLED(R.string.cup_speckled), RIBBED(R.string.cup_ribbed),
    FLUTED(R.string.cup_fluted), TERRACOTTA(R.string.cup_terracotta), TWOTONE(R.string.cup_twotone), DIPPED(R.string.cup_dipped), PAPER(R.string.cup_paper), STEEL(R.string.cup_steel);

    val key get() = name.lowercase()

    /** You see through it all the time; the others only while something is poured in. */
    val clear get() = this == GLASS || this == CAFE

    companion object { fun of(key: String?) = entries.firstOrNull { it.key == key } }
}

/** Which cup a drink is served in: `cup.<drink id>`, else `cup` for every drink, else the glass. */
object CupChoice {
    const val ALL = "cup"
    fun key(id: String) = "cup.$id"

    /** Compose state, so every glass on the screen follows a pick. */
    private var picks: Map<String, Cup> by mutableStateOf(emptyMap())

    fun sync(settings: Map<String, String>) {
        val now = settings.entries.filter { it.key == ALL || it.key.startsWith("cup.") }.mapNotNull { (k, v) -> Cup.of(v)?.let { k to it } }.toMap()
        if (now != picks) picks = now
    }

    fun of(id: String): Cup = picks[key(id)] ?: picks[ALL] ?: Cup.GLASS

    /** Right away, before the database round trip. Without an [id] it is for every drink, and the picks made one by one go: their keys are returned. */
    fun pick(id: String?, cup: Cup): List<String> {
        val gone = if (id == null) picks.keys.filter { it != ALL } else emptyList()
        picks = picks - gone.toSet() + ((id?.let(::key) ?: ALL) to cup)
        return gone
    }
}

/**
 * Tapping the cup is the only way to the others, so the first screen says it now and then: on the first, third and fifth opening of the app,
 * and never again once the cups were seen. The web counts the same way (web/src/cupchoice.ts).
 */
class CupNudge {
    private var due: Boolean? = null

    /** Whether this opening is one of those. Counts it, the first time it is asked: [keep] stores the count. */
    fun due(stored: String?, keep: (String) -> Unit): Boolean = due ?: if (stored == DONE) false.also { due = it } else {
        val n = (stored?.toIntOrNull() ?: 0) + 1
        keep(if (n >= 5) DONE else n.toString())
        (n % 2 == 1).also { due = it }
    }

    /** Said once, or the cups were [seen]: not again before the next opening, or never. */
    fun said(seen: Boolean, keep: (String) -> Unit) {
        due = false
        if (seen) keep(DONE)
    }

    companion object {
        const val KEY = "nudge.cup"
        const val DONE = "done"

        /** This opening of the app. */
        val here = CupNudge()
    }
}
