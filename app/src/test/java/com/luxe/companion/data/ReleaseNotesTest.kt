package com.luxe.companion.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** "What's new" reads the files of docs/releases out of the app (twin: news.test.ts). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class ReleaseNotesTest {
    private val sample = """
        <!-- 2026-12-30 -->
        **One thing.** It is [here](https://x.y).

        More of it.

        Also:
        - **A** point
        - Another

        <!-- web -->
        **Web only.** No.

        <!-- github -->
        For GitHub.

        **To update:** open Settings.

        Changes:
        - a commit (#1)
    """.trimIndent()

    @Test fun `a file becomes notes`() {
        val v = ReleaseNotes.parse("0.2.18", sample)
        assertEquals(LocalDate.of(2026, 12, 30), v.date)
        assertEquals(listOf(Note("One thing", "It is here.\n\nMore of it.\n\nAlso:", listOf("**A** point", "Another"))), v.notes)
        assertEquals(listOf("One thing", "Web only"), ReleaseNotes.parse("0.2.18", sample, "web").notes.map { it.title })
        assertTrue(ReleaseNotes.parse("0.2.18", "<!-- 2026-12-30 web -->\n**x.** y").notes.isEmpty())
        // A release published without written notes has only its commits.
        assertTrue(ReleaseNotes.parse("0.2.14", "Changes:\n- a commit").notes.isEmpty())
    }

    @Test fun `every language is in the app, newest first`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val en = ReleaseNotes.all(app, "en")
        assertEquals("0.2.0", en.last().version)
        assertEquals(en.sortedWith { a, b -> ReleaseNotes.compare(b.version, a.version) }, en)
        for (l in listOf("it", "de", "cs", "es", "pt", "fr", "sv")) {
            val there = ReleaseNotes.all(app, l)
            assertEquals(en.map { it.version }, there.map { it.version })
            assertFalse("$l is translated", there.last().notes == en.last().notes)
        }
    }

    @Test fun `what is new`() {
        assertTrue(ReleaseNotes.isNew("0.2.10", "0.2.9", "0.2.18"))
        assertFalse(ReleaseNotes.isNew("0.2.9", "0.2.9", "0.2.18"))
        assertTrue(ReleaseNotes.isNew("0.2.18", null, "0.2.18"))
        assertFalse(ReleaseNotes.isNew("0.2.17", null, "0.2.18"))
    }
}
