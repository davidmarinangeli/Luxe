package com.luxe.companion.scale

/** What a step wants on the scale. */
sealed interface WeighTask {
    val label: Label

    enum class Label { PORTAFILTER, DOSE, CUP, YIELD, MILK, CREAM, TONIC, GELATO, SPREAD }

    /** The portafilter with its basket, before grinding: remembered, so the dose needs no tare. */
    data object EmptyPortafilter : WeighTask { override val label = Label.PORTAFILTER }

    /** The same portafilter after grinding. [emptyG] null: never weighed empty. */
    data class Dose(val emptyG: Double?, val nominalG: Double?) : WeighTask { override val label = Label.DOSE }

    /** The empty cup before the shot. */
    data object Cup : WeighTask { override val label = Label.CUP }

    /**
     * The full cup after the shot: most scales do not fit under the spouts. More than [maxG] of coffee means it is not the cup
     * that was weighed empty.
     */
    data class Yield(val cupG: Double?, val usualG: Double?, val maxG: Double) : WeighTask { override val label = Label.YIELD }

    /** Pour until [targetG]; the container's own weight is taken off by itself. */
    data class Fill(override val label: Label, val targetG: Double, val inJug: Boolean) : WeighTask
}

/**
 * Turns the scale's readings into the one number a step is about, with no button to press: the
 * container is tared by remembering it. Pure, one reading at a time (about 4.4 a second).
 */
class Weigher(val task: WeighTask) {
    enum class Stage {
        /** Nothing (useful) on the scale yet. */
        WAITING,
        /** On the scale, number moving or not there yet. */
        LIVE,
        /** Still and plausible: done. */
        OK,
    }

    enum class Event { SETTLED, LIFTED }

    var stage = Stage.WAITING
        private set
    /** Grams of what matters: the coffee, the milk, the cup. Keeps its last value once lifted. */
    var net = 0.0
        private set

    /** Something is on the scale, but not the container whose empty weight is known. */
    var unknown = false
        private set

    private var base: Double? = null
    private var lifted = true
    private var stillRun = 0
    private var last: Double? = null
    private var slowRise = 0
    /** On its way off after being done: the readings in between are nobody's weight. */
    private var leaving = false

    fun on(gross: Double, still: Boolean): Event? {
        val before = last ?: 0.0
        last = gross
        stillRun = if (still) stillRun + 1 else 0
        if (stage == Stage.OK && (gross < before - 20 || gross < 3)) {
            stage = Stage.WAITING
            leaving = true
            lifted = true
            return Event.LIFTED
        }
        if (leaving) {
            if (gross >= 3 && stillRun < 2) return null
            leaving = false
        }
        if (task is WeighTask.Fill) return fill(task, gross, before)

        val min = when (task) {
            WeighTask.EmptyPortafilter -> 120.0
            WeighTask.Cup -> 15.0
            else -> 3.0
        }
        val value = when (task) {
            is WeighTask.Dose -> less(gross, task.emptyG)
            is WeighTask.Yield -> less(gross, task.cupG)
            else -> gross
        }
        if (gross < 3) {
            stage = Stage.WAITING
            unknown = false
            return null
        }
        val max = when (task) {
            is WeighTask.Dose -> 60.0
            is WeighTask.Yield -> task.maxG
            else -> 5000.0
        }
        if (value > max) {
            // Not the container that was weighed empty: any number would be a guess, and the screen says how to fix it. Only once
            // it stands still, though: on its way down every weight passes by.
            if (stillRun >= 2) { stage = Stage.LIVE; unknown = true; net = 0.0 }
            return null
        }
        unknown = false
        return settle(value.coerceAtLeast(0.0), value >= min, .4)
    }

    /** Off comes the remembered container; a load lighter than it was tared on the scale itself. */
    private fun less(gross: Double, container: Double?) = if (container != null && gross > container - 3) gross - container else gross

    private fun fill(t: WeighTask.Fill, gross: Double, before: Double): Event? {
        val b = base
        // A container set down jumps; a pour climbs. Climbing slowly from zero = tared with the scale's own button.
        slowRise = if (gross > before + .3 && gross - before < 15 && (slowRise > 0 || before in -1.0..1.0)) slowRise + 1 else 0
        if (b != null && gross < b - 20) {
            lifted = true
            stage = Stage.WAITING
            return null
        }
        if (lifted) {
            if (slowRise >= 4) base = 0.0
            else {
                if (gross < 5 || stillRun < 2) return null
                // The same container back, maybe filled away from the scale: carry on. Anything else starts again.
                if (b == null || gross < b - 2 || gross > b + roof(t)) base = gross
            }
            lifted = false
        } else if (b != null && gross > b + roof(t) && stillRun >= 2) base = gross
        val value = (gross - (base ?: gross)).coerceAtLeast(0.0)
        if (value > roof(t)) return null
        return settle(value, value >= t.targetG * .93, 1.5)
    }

    private fun roof(t: WeighTask.Fill) = t.targetG * 1.6 + 10

    private fun settle(value: Double, enough: Boolean, slack: Double): Event? {
        if (stage == Stage.OK) {
            if (kotlin.math.abs(value - net) <= slack) return null
            stage = Stage.LIVE
            stillRun = minOf(stillRun, 1)
        } else stage = Stage.LIVE
        net = value
        if (!enough || stillRun < 2) return null
        stage = Stage.OK
        return Event.SETTLED
    }
}

/**
 * The cup during the shot. Where the scale fits under the spouts and the cup stands on it, the coffee is followed live;
 * mostly it does not, and the cup weighed empty is taken off afterwards ([WeighTask.Yield]).
 */
class CupMeter {
    /** The empty cup, from the last [WeighTask.Cup]: kept from one shot to the next. */
    var cupG: Double? = null
    /** Something stood on the scale when the shot began: the cup, or anything left there. */
    var under = false
        private set
    /** It is the cup under the spouts: coffee is coming down on the scale. */
    val pouring get() = under && dripped
    var net = 0.0
        private set
    /** Grams a second over the last two seconds. */
    var flow = 0.0
        private set
    var settled = false
        private set

    enum class Event { FIRST_DRIP, SETTLED }

    private var running = false
    private var last = 0.0
    private var base = 0.0
    private var dripRun = 0
    private var dripped = false
    private var stillRun = 0
    private var gone = false
    private val recent = ArrayDeque<Pair<Long, Double>>()

    fun reset(cup: Double? = cupG) {
        cupG = cup; under = false; net = 0.0; flow = 0.0; settled = false; running = false; dripRun = 0; dripped = false; gone = false
        recent.clear()
    }

    fun start() {
        val cup = cupG
        reset(cup)
        running = true
        under = last >= 15
        base = last
    }

    fun stop() { running = false; stillRun = 0 }

    /** [started]: the shot has begun (running or over). */
    fun on(gross: Double, still: Boolean, started: Boolean, t: Long): Event? {
        last = gross
        stillRun = if (still) stillRun + 1 else 0
        if (!started || !under || gone) return null
        // Lifted: the last number stays.
        if (gross < base + net - 15) { gone = true; flow = 0.0; return null }
        net = (gross - base).coerceAtLeast(0.0)
        recent.addLast(t to net)
        while (recent.size > 2 && t - recent.first().first > 2000) recent.removeFirst()
        val (t0, n0) = recent.first()
        flow = if (t - t0 > 800) ((net - n0) * 1000 / (t - t0)).coerceAtLeast(0.0) else 0.0
        // Two readings in a row: the pump alone can shake one.
        dripRun = if (net >= .5) dripRun + 1 else 0
        if (running) {
            if (!dripped && dripRun >= 2) { dripped = true; return Event.FIRST_DRIP }
            return null
        }
        if (net < 3 || stillRun < 3) { if (stillRun == 0) settled = false; return null }
        if (settled) return null
        settled = true
        return Event.SETTLED
    }
}
