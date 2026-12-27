package com.luxe.companion.scale

import kotlin.math.abs

/** What a step wants on the scale. */
sealed interface WeighTask {
    val label: Label

    enum class Label { PORTAFILTER, DOSE, CUP, YIELD, MILK, CREAM, TONIC, GELATO, SPREAD }

    /** The portafilter with its basket, before grinding: weighed once and remembered, so the dose needs no tare. */
    data object EmptyPortafilter : WeighTask { override val label = Label.PORTAFILTER }

    /** The same portafilter after grinding. [empties]: what it weighs empty, with and without the funnel as far as known. */
    data class Dose(val empties: List<Double>, val nominalG: Double?) : WeighTask {
        override val label = Label.DOSE
        /** More than this is not coffee: the funnel, or another basket. */
        val maxG get() = nominalG?.let { it * 1.5 + 3 } ?: 60.0
    }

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
 *
 * What was saved stays (owner, 2026-12-27: a portafilter "weighed" 55 g). A hand that takes something off presses it down first and
 * then passes by every weight on the way to zero: 84.9 · 87.0 · 93.7 · 56.2 · 0 on the real scale. So after [Stage.OK] only a
 * weight that stands still for [AGAIN] readings counts, and what was never still is forgotten once the scale is empty.
 *
 * [onIt]: what already stands on the scale as this begins, often the thing of the step before, on its way off.
 */
class Weigher(val task: WeighTask, onIt: Double = 0.0) {
    companion object {
        /** Still readings before a saved weight gives way to another, or something on its way off counts as put back. */
        const val AGAIN = 4
        /** A funnel weighs something in this range (ours, not from the manual): only used to tell it from another object. */
        const val FUNNEL_MIN_G = 5.0
        const val FUNNEL_MAX_G = 150.0
        /** Where the machine states no dose (filter): only picks between two empty weights. */
        private const val LIKELY_DOSE_G = 25.0

        /** [grams] joins the empty weights known for a basket, latest first: with the funnel and without. No funnel weighs more than that. */
        fun remember(known: List<Double>, grams: Double) = (listOf(grams) + known.filter { abs(it - grams) > 4 && abs(it - grams) <= FUNNEL_MAX_G }).take(2)
    }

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
    /** Grams of what matters: the coffee, the milk, the cup. Once lifted, the last value that was saved. */
    var net = 0.0
        private set

    /** Something is on the scale, but not the container whose empty weight is known. */
    var unknown = false
        private set

    /** While [unknown]: the portafilter would fit with the funnel put on (1) or taken off (-1); 0 = neither. */
    var funnel = 0
        private set

    /** The portafilter's other empty weight, learned when the funnel went on or off with the same coffee inside. */
    var learned: Double? = null
        private set

    /** The weight that did not fit, and the empty weight the current dose is counted from. */
    private var odd: Double? = null
    private var from: Double? = null

    private var base: Double? = null
    private var lifted = true
    private var stillRun = 0
    private var last: Double? = null
    private var slowRise = 0
    /** On its way off: the readings in between are nobody's weight. */
    private var leaving = onIt >= 3
    /** The last value that was saved, and what the scale said then. */
    private var saved: Double? = null
    private var savedAt = 0.0
    private var rising = 0
    /** How often a weight was saved: a second one is news again. */
    var times = 0
        private set

    fun on(gross: Double, still: Boolean): Event? {
        val before = last ?: 0.0
        last = gross
        stillRun = if (still) stillRun + 1 else 0
        if (stage == Stage.OK) {
            if (gross < savedAt - 20 || gross < 3) {
                stage = Stage.WAITING
                leaving = true
                lifted = true
                return Event.LIFTED
            }
            // Milk still being poured is followed; a hand on the glass is gone sooner.
            rising = if (task is WeighTask.Fill && gross > savedAt + 1.5) rising + 1 else 0
            if (stillRun < AGAIN && rising < 3) return null
        }
        if (leaving) {
            if (gross >= 3 && stillRun < AGAIN) return null
            leaving = false
        }
        if (task is WeighTask.Fill) return fill(task, gross, before)

        val min = when (task) {
            WeighTask.EmptyPortafilter -> 120.0
            WeighTask.Cup -> 15.0
            is WeighTask.Dose -> maxOf(3.0, (task.nominalG ?: 0.0) * .5)
            else -> 3.0
        }
        val value = when (task) {
            is WeighTask.Dose -> dose(gross, task)
            is WeighTask.Yield -> less(gross, task.cupG)
            else -> gross
        }
        if (gross < 3) {
            stage = Stage.WAITING
            unknown = false
            net = saved ?: 0.0
            return null
        }
        val max = when (task) {
            is WeighTask.Dose -> task.maxG
            is WeighTask.Yield -> task.maxG
            else -> 5000.0
        }
        if (value > max) {
            // Not the container that was weighed empty: any number would be a guess, and the screen says how to fix it. Only once
            // it stands still, though: on its way down every weight passes by.
            if (stillRun >= 2) {
                stage = Stage.LIVE; unknown = true; net = 0.0
                if (task is WeighTask.Dose) {
                    odd = gross
                    val near = task.empties.minByOrNull { abs(gross - it) }?.takeIf { abs(gross - it) < FUNNEL_MAX_G }
                    funnel = if (near == null) 0 else if (gross < near) 1 else -1
                }
            }
            return null
        }
        unknown = false
        val event = settle(gross, value.coerceAtLeast(0.0), value >= min, .4)
        if (event == Event.SETTLED) {
            val o = odd
            val e = from
            if (o != null && e != null && abs(gross - o) in FUNNEL_MIN_G..FUNNEL_MAX_G) learned = e - (gross - o)
        }
        return event
    }

    /**
     * The coffee in a portafilter whose funnel may be on or off: of the empty weights known, the one that leaves the likeliest
     * dose. One of those weights itself is an empty portafilter.
     */
    private fun dose(gross: Double, t: WeighTask.Dose): Double {
        from = null
        if (t.empties.any { abs(gross - it) <= 2 }) return 0.0
        val e = t.empties.filter { gross > it }.minByOrNull { abs(gross - it - (t.nominalG ?: LIKELY_DOSE_G)) } ?: return gross
        from = e
        return gross - e
    }

    /** Off comes the remembered container; a load lighter than it was tared on the scale itself. */
    private fun less(gross: Double, container: Double?) = if (container != null && gross > container - 3) gross - container else gross

    private fun fill(t: WeighTask.Fill, gross: Double, before: Double): Event? {
        val b = base
        // A container set down jumps; a pour climbs. Climbing slowly from zero = tared with the scale's own button.
        slowRise = if (gross > before + .3 && gross - before < 15 && (slowRise > 0 || before in -1.0..1.0)) slowRise + 1 else 0
        if (b != null && gross < b - 20) {
            lifted = true
            net = saved ?: 0.0
            // It was done, and a little more was being poured.
            val done = saved != null && stage == Stage.LIVE
            stage = Stage.WAITING
            return if (done) Event.LIFTED else null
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
        return settle(gross, value, value >= t.targetG * .93, 1.5)
    }

    private fun roof(t: WeighTask.Fill) = t.targetG * 1.6 + 10

    private fun settle(gross: Double, value: Double, enough: Boolean, slack: Double): Event? {
        if (stage == Stage.OK) {
            if (abs(value - net) <= slack) return null
            // Less than a dose left: what was saved stands until it is lifted.
            if (!enough && task !is WeighTask.Fill) return null
        }
        stage = Stage.LIVE
        net = value
        if (!enough || stillRun < 2) return null
        stage = Stage.OK
        saved = value
        savedAt = gross
        rising = 0
        times++
        return Event.SETTLED
    }
}

/**
 * The cup during the shot. Where the scale fits under the spouts and the cup stands on it, the coffee is followed live;
 * mostly it does not, and the cup weighed empty is taken off afterwards ([WeighTask.Yield]).
 */
class CupMeter {
    /** The empty cup, from the last [WeighTask.Cup]: for this shot only. */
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
        // Weighed: a hand taking the cup away passes by every weight, so only one that stands still changes the number.
        if (settled && !running) {
            if (gross < base + net - 15) { gone = true; flow = 0.0; return null }
            if (stillRun < Weigher.AGAIN || abs(gross - base - net) <= .4) return null
            net = (gross - base).coerceAtLeast(0.0)
            return Event.SETTLED
        }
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
        if (net < 3 || stillRun < 3) return null
        settled = true
        return Event.SETTLED
    }
}
