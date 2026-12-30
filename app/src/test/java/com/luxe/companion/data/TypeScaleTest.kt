package com.luxe.companion.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * Eight sizes of text and no others (owner, 2026-12-26: 22 different ones had crept in): 12, 14, 16, 18, 20, 24, 28, 34. Figures of
 * 40 sp and up are pictures of a number and stay free; so are the sizes a text may shrink to, and line heights.
 * The web has the same rule in web/src/typescale.test.ts.
 */
class TypeScaleTest {
    @Test
    fun onlyTheScale() {
        val scale = setOf(12f, 14f, 16f, 18f, 20f, 24f, 28f, 34f)
        val free = Regex("""(minSize|minFontSize|stepSize|lineHeight|letterSpacing)\s*=\s*(if \([^)]*\)+ -?[\d.]+\.sp else )?-?[\d.]+\.sp""")
        val odd = File("src/main/java").walk().filter { it.extension == "kt" }.flatMap { f ->
            f.readLines().mapIndexed { n, l -> Triple(f.name, n + 1, l.replace(free, "")) }.flatMap { (name, n, l) ->
                Regex("""([\d.]+)\.sp\b""").findAll(l).map { it.groupValues[1].toFloat() }.filter { it < 40f && it !in scale }.map { "$name:$n $it" }
            }
        }.toList()
        assertEquals(emptyList<String>(), odd)
    }
}
