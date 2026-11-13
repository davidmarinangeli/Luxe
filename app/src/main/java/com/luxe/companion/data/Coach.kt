package com.luxe.companion.data

import com.luxe.companion.data.db.ShotEntity
import com.luxe.companion.data.machine.BrewTemp
import com.luxe.companion.data.machine.CommunityAdvice
import com.luxe.companion.data.machine.DrinkKind
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.Strength

enum class Taste(val key: String) {
    SOUR("sour"), BALANCED("balanced"), BITTER("bitter");

    companion object {
        fun of(s: String?): Taste? = entries.firstOrNull { it.key == s }
    }
}

enum class Level { LOW, OK, HIGH }

/**
 * What the shot measured, judged. Time is the main extraction (the ES601EU's own ~10 s
 * pre-infusion is left out: heard by the microphone, or estimated for hand-timed shots) against
 * the community 25–30 s window. Yield is against the manual preset for the strength
 * (dose × ratio for the strengths the manual gives no volume for).
 */
class Reading(
    val mainS: Double?,
    val timeEstimated: Boolean,
    val time: Level?,
    val yieldMl: Double?,
    val targetMl: Double?,
    val yieldPct: Double?,
    val yield: Level?,
)

/** The lever to move next. The manual's order is grind (match RECOMMENDED), strength, temperature. */
enum class CoachStep { MATCH_GRIND, CONFLICT, GRIND_NUDGE, STRENGTH, TEMP, DONE_ALL, KEEP }

/** Where the step comes from, shown as its label. */
enum class Source { MANUAL, COMMUNITY }

/** Why the step was chosen: the clause the screen puts in its "perché" sentence. */
enum class Reason {
    /** Machine's RECOMMENDED differs and goes the way taste/time say. */
    MACHINE_AGREES,
    /** Time out of window, same way as the taste: grind is the strongest lever (community). */
    TIME_AND_TASTE,
    /** Bitter: shorter ratio cuts the late bitter part (community direction). */
    BITTER_SHORTER,
    /** Sour, yield fine: a longer ratio extracts more (community direction). */
    SOUR_LONGER,
    /** Sour but too much in the cup already: more water would make it thinner, temperature instead. */
    SOUR_TOO_MUCH,
    /** The grind the data points to was already tried with the opposite taste. */
    OTHER_SIDE_TRIED,
    /** Temperature direction from taste (community; manual: low/medium for dark roasts). */
    TEMP_FOR_TASTE,
    NONE,
}

/** Extra lines under the step, at most two shown, most useful first. */
enum class CoachNote { MIXED, OVER_YIELD, UNDER_YIELD, STALE, SETTLING, TIME_ESTIMATED }

class CoachAdvice(
    val step: CoachStep,
    val source: Source,
    val reason: Reason,
    val reading: Reading,
    val notes: List<CoachNote>,
    val settlingDone: Int? = null,
    /** Grind to go to (MATCH_GRIND, CONFLICT, GRIND_NUDGE). */
    val grindTo: Int? = null,
    /** Strength to set (STRENGTH). */
    val strengthTo: Strength? = null,
    /** Temperature to set (TEMP). */
    val tempTo: BrewTemp? = null,
    /** Grind already tried on the other side (OTHER_SIDE_TRIED), for the sentence. */
    val triedGrind: Int? = null,
)

object Coach {
    /** The machine's own pre-infusion (1.3 s pump + ~9 s pause), measured on two shots 2026-11-12. */
    const val PRE_INFUSION_S = 10.0
    /** Yield within ±15 % of the preset counts as on target (community). */
    private const val YIELD_TOLERANCE = .15

    fun target(s: ShotEntity): Double? {
        val d = MachineFacts.drink(s.drinkId) ?: return null
        val st = Strength.ofDots(s.strengthDots) ?: return null
        d.outputMl[st]?.let { return it }
        // Espresso: the manual gives the volume at •• only; the other strengths follow its ratios.
        if (d.kind != DrinkKind.ESPRESSO) return null
        return d.doseG?.let { it * MachineFacts.ESPRESSO_RATIO.getValue(st) }
    }

    fun read(s: ShotEntity): Reading {
        val espresso = MachineFacts.drink(s.drinkId)?.kind == DrinkKind.ESPRESSO
        val main = when {
            !espresso -> null
            s.mainStartS != null -> s.seconds - s.mainStartS
            else -> (s.seconds - PRE_INFUSION_S).takeIf { it > 3 }
        }
        val time = main?.let {
            when {
                it < CommunityAdvice.SHOT_MIN_S -> Level.LOW
                it > CommunityAdvice.SHOT_MAX_S -> Level.HIGH
                else -> Level.OK
            }
        }
        val t = target(s)
        val pct = if (t != null && s.yieldMl != null) (s.yieldMl - t) / t else null
        val y = pct?.let {
            when {
                it > YIELD_TOLERANCE -> Level.HIGH
                it < -YIELD_TOLERANCE -> Level.LOW
                else -> Level.OK
            }
        }
        return Reading(main, espresso && s.mainStartS == null && main != null, time, s.yieldMl, t, pct, y)
    }

    /**
     * @param earlier shots of the same bean and drink pulled before [shot], newest first.
     * @param recNow the machine's RECOMMENDED as last entered, for the newest shot only.
     */
    fun advise(
        shot: ShotEntity, taste: Taste, earlier: List<ShotEntity>, settlingDone: Int?, beanDay: Int?,
        kind: DrinkKind?, recNow: Int? = null,
    ): CoachAdvice {
        val r = read(shot)
        val sour = taste == Taste.SOUR
        val notes = buildList {
            if (taste != Taste.BALANCED && ((sour && r.time == Level.HIGH) || (!sour && r.time == Level.LOW))) add(CoachNote.MIXED)
            if (r.yield == Level.HIGH) add(CoachNote.OVER_YIELD)
            if (r.yield == Level.LOW) add(CoachNote.UNDER_YIELD)
            if (beanDay != null && beanDay > MachineFacts.BEAN_FRESH_DAYS) add(CoachNote.STALE)
            if (settlingDone != null && settlingDone < BrewPrefs.SETTLING_SHOTS) add(CoachNote.SETTLING)
            if (r.timeEstimated) add(CoachNote.TIME_ESTIMATED)
        }
        fun advice(step: CoachStep, src: Source, why: Reason, grind: Int? = null, st: Strength? = null, tp: BrewTemp? = null, tried: Int? = null) =
            CoachAdvice(step, src, why, r, notes, settlingDone, grind, st, tp, tried)

        if (taste == Taste.BALANCED) return advice(CoachStep.KEEP, Source.MANUAL, Reason.NONE)

        // 1 = finest, 25 = coarsest. Sour wants finer (lower), bitter coarser (higher).
        val finer = sour
        fun wantedWay(to: Int) = if (finer) to < shot.grindUsed else to > shot.grindUsed

        // Manual step 1: match RECOMMENDED.
        val rec = recNow ?: shot.grindRec
        if (rec != null && rec != shot.grindUsed) {
            return if (wantedWay(rec)) advice(CoachStep.MATCH_GRIND, Source.MANUAL, Reason.MACHINE_AGREES, grind = rec)
            else advice(CoachStep.CONFLICT, Source.MANUAL, Reason.NONE, grind = rec)
        }

        // Grind matches. If the time agrees with the taste, one click is the strongest lever,
        // unless that grind was already tried and tasted the other way.
        val timeAgrees = (finer && r.time == Level.LOW) || (!finer && r.time == Level.HIGH)
        val nudge = (shot.grindUsed + if (finer) -1 else 1).coerceIn(MachineFacts.GRIND_FINEST, MachineFacts.GRIND_COARSEST)
        val opposite = if (sour) Taste.BITTER else Taste.SOUR
        val nudgeTried = earlier.any { it.grindUsed == nudge && Taste.of(it.taste) == opposite }
        if (timeAgrees && !nudgeTried && nudge != shot.grindUsed) {
            return advice(CoachStep.GRIND_NUDGE, Source.COMMUNITY, Reason.TIME_AND_TASTE, grind = nudge)
        }
        val triedNote = if (nudgeTried) nudge else null

        // Manual step 2: strength, in the direction the taste needs, unless already tried for this problem.
        val sameProblem = earlier.takeWhile { Taste.of(it.taste) == taste }
        val triedStrength = sameProblem.any { it.strengthDots != shot.strengthDots }
        val triedTemp = sameProblem.any { it.brewTemp != shot.brewTemp }
        val st = Strength.ofDots(shot.strengthDots)
        if (!triedStrength && st != null && kind != DrinkKind.AMERICANO) {
            val to = if (sour) Strength.ofDots(st.dots - 1) else Strength.ofDots(st.dots + 1)
            val tooMuch = sour && r.yield == Level.HIGH
            if (to != null && !tooMuch) {
                return advice(
                    CoachStep.STRENGTH, Source.MANUAL,
                    if (triedNote != null) Reason.OTHER_SIDE_TRIED else if (sour) Reason.SOUR_LONGER else Reason.BITTER_SHORTER,
                    st = to, tried = triedNote,
                )
            }
        }

        // Manual step 3: brew temperature, one step the way the taste needs.
        val tp = shot.brewTemp?.let { BrewTemp.of(it) }
        if (!triedTemp && tp != null && kind != DrinkKind.COLD_PRESSED) {
            val to = BrewTemp.entries.getOrNull(tp.ordinal + if (sour) 1 else -1)
            if (to != null) {
                val why = when {
                    triedNote != null -> Reason.OTHER_SIDE_TRIED
                    sour && r.yield == Level.HIGH -> Reason.SOUR_TOO_MUCH
                    else -> Reason.TEMP_FOR_TASTE
                }
                return advice(CoachStep.TEMP, Source.MANUAL, why, tp = to, tried = triedNote)
            }
        }

        // Manual levers used up: one click the taste's way (community), if not tried the other side.
        if (!nudgeTried && nudge != shot.grindUsed) return advice(CoachStep.GRIND_NUDGE, Source.COMMUNITY, Reason.NONE, grind = nudge)
        return advice(CoachStep.DONE_ALL, Source.MANUAL, Reason.NONE)
    }

    /** Three or more measured yields in a row that each miss the preset by over 20 %, in both directions. */
    fun yieldSwings(shots: List<ShotEntity>): Boolean {
        val last = shots.filter { it.yieldMl != null }.take(4)
        if (last.size < 3) return false
        val dev = last.mapNotNull { s -> target(s)?.let { (s.yieldMl!! - it) / it } }
        return dev.size >= 3 && dev.all { kotlin.math.abs(it) > .20 } && dev.any { it > 0 } && dev.any { it < 0 }
    }
}
