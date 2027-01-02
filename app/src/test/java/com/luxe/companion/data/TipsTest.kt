package com.luxe.companion.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** When a tip may speak: the same cases as tips.test.ts on the web. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class TipsTest {
    @Test fun sameAsTheWeb() {
        val v = JSONObject(listOf(File("../web/src/tipvectors.json"), File("web/src/tipvectors.json")).first { it.exists() }.readText())
        val cases = v.getJSONArray("cases")
        for (i in 0 until cases.length()) {
            val case = cases.getJSONObject(i)
            val f = JSONObject(v.getJSONObject("base").toString())
            case.getJSONObject("with").let { w -> w.keys().forEach { f.put(it, w.get(it)) } }
            fun strings(o: JSONObject, k: String) = o.getJSONArray(k).let { a -> (0 until a.length()).map(a::getString) }
            val facts = TipFacts(
                f.getString("app"), if (f.isNull("place")) null else f.getString("place"), f.getInt("shots"), f.getInt("beans"), f.getBoolean("kitchen"), f.getBoolean("linked"),
                f.getBoolean("scale"), f.getBoolean("key"), f.getBoolean("filter"), f.getBoolean("mini"), f.getBoolean("store"), strings(f, "seen").toSet(),
                if (f.isNull("last")) null else f.getLong("last"), f.getLong("today"),
            )
            assertEquals(case.getString("why"), strings(case, "due"), Tips.due(facts).map { it.id })
        }
    }
}
