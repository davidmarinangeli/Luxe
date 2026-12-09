package com.luxe.companion.data

import com.luxe.companion.data.db.ShotEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The after-brew puck photo in the coach's advice. */
class CoachPuckTest {
    /** A single espresso: 12 matches RECOMMENDED, main run 18 s (fast), so sour + fast → grind nudge without a puck. */
    private fun shot(drink: String = "espresso_single", seconds: Double = 28.0) = ShotEntity(
        atMillis = 10, drinkId = drink, beanId = 1, grindUsed = 12, grindRec = 12, strengthDots = 2,
        brewTemp = "M", seconds = seconds, firstDripSeconds = null, yieldMl = null, mainStartS = 10.0,
    )

    private fun advise(taste: Taste, puck: PuckIssue?, s: ShotEntity = shot()) =
        Coach.advise(s, taste, emptyList(), null, null, null, puck = puck)

    @Test fun withoutPuckFastSourShotGetsAGrindClick() {
        assertEquals(CoachStep.GRIND_NUDGE, advise(Taste.SOUR, null).step)
    }

    @Test fun channelingComesBeforeTheGrind() {
        val a = advise(Taste.SOUR, PuckIssue.CHANNELING)
        assertEquals(CoachStep.PUCK_PREP, a.step)
        assertEquals(Source.COMMUNITY, a.source)
        assertEquals(PuckIssue.CHANNELING, a.puck)
    }

    @Test fun unevenTampAlsoComesFirst() {
        assertEquals(CoachStep.PUCK_PREP, advise(Taste.BITTER, PuckIssue.UNEVEN).step)
    }

    @Test fun goodPuckKeepsTheUsualOrder() {
        assertEquals(CoachStep.GRIND_NUDGE, advise(Taste.SOUR, PuckIssue.OK).step)
    }

    @Test fun balancedButChanneledKeepsSettingsWithANote() {
        val a = advise(Taste.BALANCED, PuckIssue.CHANNELING)
        assertEquals(CoachStep.KEEP, a.step)
        assertEquals(CoachNote.PUCK_CHANNELING, a.notes.first())
    }

    @Test fun mixedSignalNoteDropsWhenThePuckIsFine() {
        // Sour but slow (main run 32 s): without a photo the coach suspects channeling.
        val slow = shot(seconds = 42.0)
        assertTrue(advise(Taste.SOUR, null, slow).notes.contains(CoachNote.MIXED))
        assertFalse(advise(Taste.SOUR, PuckIssue.OK, slow).notes.contains(CoachNote.MIXED))
    }

    @Test fun wetQuadPuckIsNormal() {
        // Manual: a quad may leave water on the puck.
        assertFalse(advise(Taste.BITTER, PuckIssue.WET, shot("espresso_quad")).notes.contains(CoachNote.PUCK_WET))
        assertTrue(advise(Taste.BITTER, PuckIssue.WET).notes.contains(CoachNote.PUCK_WET))
    }

    @Test fun beansAreStaleOnlyAfterTheOwnersThreeMonths() {
        val s = shot()
        assertFalse(Coach.advise(s, Taste.SOUR, emptyList(), null, 60, null).notes.contains(CoachNote.STALE))
        assertTrue(Coach.advise(s, Taste.SOUR, emptyList(), null, 91, null).notes.contains(CoachNote.STALE))
    }
}
