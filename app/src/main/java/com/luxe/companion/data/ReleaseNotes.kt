package com.luxe.companion.data

import android.content.Context
import java.time.LocalDate

/** One thing that changed: what it is, in one sentence, and what it means. [points]: a list, as in 0.2.0. */
data class Note(val title: String, val body: String, val points: List<String> = emptyList())

data class VersionNotes(val version: String, val date: LocalDate?, val notes: List<Note>)

/**
 * "What's new": the same files GitHub shows with each release (`docs/releases/<version>.md`), built into the app so they open
 * without a network. The web reads them too (`web/src/news.ts`, same rules: change both).
 *
 * The first line of a file is `<!-- 2026-12-30 -->`, or `<!-- 2026-12-30 android -->` for a version that changes nothing on the web.
 * A paragraph can have a line of its own above it: `<!-- android -->`, `<!-- web -->` or `<!-- github -->` (in neither app).
 * GitHub shows none of these. Translations sit in a folder per language (`docs/releases/de/0.2.18.md`); without one it is English.
 */
object ReleaseNotes {
    /** The newest version whose notes were opened. */
    const val SEEN = "news.seen"

    private val FILE = Regex("""\d+\.\d+\.\d+\.md""")
    private val MARK = Regex("""^<!--\s*(.*?)\s*-->\s*""")
    private val TITLED = Regex("""^\*\*(.+?)\*\*\s*(.*)$""", RegexOption.DOT_MATCHES_ALL)
    private val LINK = Regex("""\[([^\]]+)]\([^)]+\)""")
    private val SCOPES = setOf("android", "web", "github")

    private val cache = mutableMapOf<String, List<VersionNotes>>()

    /** Every version this build knows, newest first. */
    @Synchronized
    fun all(ctx: Context, lang: String): List<VersionNotes> = cache.getOrPut(lang) {
        val assets = ctx.assets
        fun names(dir: String) = assets.list(dir).orEmpty().filter { FILE.matches(it) }
        val translated = if (lang == "en") emptySet() else names(lang).toSet()
        names("").map { f ->
            val text = assets.open(if (f in translated) "$lang/$f" else f).bufferedReader().use { it.readText() }
            parse(f.removeSuffix(".md"), text)
        }.filter { it.notes.isNotEmpty() }.sortedWith { a, b -> compare(b.version, a.version) }
    }

    /** The text of one version: also a GitHub release's, where the list of commits follows the notes. */
    fun parse(version: String, text: String, app: String = "android"): VersionNotes {
        var rest = text.replace("\r", "").substringBefore("\nChanges:").let { if (it.startsWith("Changes:")) "" else it }.trim()
        val head = MARK.find(rest)?.groupValues?.get(1).orEmpty().split(' ')
        val date = runCatching { LocalDate.parse(head[0]) }.getOrNull()
        if (date != null) rest = rest.replaceFirst(MARK, "")
        fun here(words: List<String>) = words.filter { it in SCOPES }.let { it.isEmpty() || app in it }
        val notes = mutableListOf<Note>()
        if (date == null || here(head)) for (raw in rest.split(Regex("""\n\s*\n"""))) {
            val mark = MARK.find(raw.trim())
            if (mark != null && !here(mark.groupValues[1].split(' '))) continue
            val block = raw.trim().replaceFirst(MARK, "").replace(LINK, "$1").trim()
            // How to update is for who reads this on GitHub.
            if (block.isEmpty() || block.startsWith("**To update:**")) continue
            val titled = TITLED.find(block)
            if (titled != null) { notes.add(Note(titled.groupValues[1].removeSuffix("."), titled.groupValues[2])); continue }
            // More about the last note: words, a list, or words that lead to a list.
            val (points, words) = block.split("\n").partition { it.startsWith("- ") }
            val n = if (notes.isEmpty()) Note("", "") else notes.removeAt(notes.size - 1)
            notes.add(n.copy(
                body = listOf(n.body, words.joinToString("\n")).filter { it.isNotEmpty() }.joinToString("\n\n"),
                points = n.points + points.map { it.removePrefix("- ").trim() },
            ))
        }
        return VersionNotes(version, date, notes)
    }

    /** "0.2.10" comes after "0.2.9". */
    fun compare(a: String, b: String): Int {
        val x = a.split('.').map { it.toIntOrNull() ?: 0 }
        val y = b.split('.').map { it.toIntOrNull() ?: 0 }
        return (0 until maxOf(x.size, y.size)).firstNotNullOfOrNull { i -> (x.getOrElse(i) { 0 } compareTo y.getOrElse(i) { 0 }).takeIf { it != 0 } } ?: 0
    }

    /** Is [version] news for who last read the notes of [seen]? Who never opened them gets only the [newest] one marked. */
    fun isNew(version: String, seen: String?, newest: String?) = if (seen.isNullOrEmpty()) version == newest else compare(version, seen) > 0
}
