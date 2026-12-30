package com.luxe.companion.scale

import java.util.UUID

/** One weight from a scale. [grams] is null while it is set to another unit: ask for grams rather than convert a rounded number. */
data class ScaleReading(val grams: Double?, val still: Boolean)

/** Turns a scale's messages into weights. One per connection: a message can be cut in two, and "still" can need the last few. */
fun interface ScaleReader {
    fun read(b: ByteArray): List<ScaleReading>
}

/** The scales Luxe can read. What is known of each is in its own file ([NScale], [Timemore], [Bookoo]) and in `docs/scale-lab.md`. */
enum class ScaleKind(
    val service: UUID,
    val notify: UUID,
    /** Sent once it listens: where, and what. */
    val write: UUID? = null,
    val hello: ByteArray? = null,
    /** It only talks to a phone it is paired with. */
    val bonds: Boolean = false,
) {
    HUAJUN(NScale.SERVICE, NScale.NOTIFY),
    TIMEMORE(Timemore.SERVICE, Timemore.NOTIFY, Timemore.WRITE, Timemore.GRAMS, bonds = true),
    BOOKOO(Bookoo.SERVICE, Bookoo.NOTIFY);

    /** "ffb0/ffb2", as [ScaleProbe] names it. */
    val channel get() = "${ScaleProbe.short(service)}/${ScaleProbe.short(notify)}"

    fun reader(): ScaleReader = when (this) {
        HUAJUN -> ScaleReader { listOfNotNull(NScale.parse(it)) }
        TIMEMORE -> Timemore.Reader()
        BOOKOO -> Bookoo.Reader()
    }

    companion object {
        /** By the name it calls itself, which is only a hint: what it says decides. */
        fun named(name: String?): ScaleKind? = when {
            NScale.isScale(name) -> HUAJUN
            Timemore.isScale(name) -> TIMEMORE
            Bookoo.isScale(name) -> BOOKOO
            else -> null
        }
    }
}
