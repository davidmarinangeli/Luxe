package com.luxe.companion.data.machine

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * The web app (web/) reads the machine's drinks from web/src/gen/machine.json, written from MachineFacts,
 * CommunityAdvice and MachineProfile so the phone app and the website never disagree.
 * This test fails when the JSON is out of date; `./gradlew testDebugUnitTest -Pwebdata` rewrites it.
 * Names are string resource names: the web copies strings.xml itself (web/scripts/strings.mjs).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class WebDataExport {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private fun key(res: Int?) = res?.let { ctx.resources.getResourceEntryName(it) }

    private fun drink(d: Drink) = JSONObject().apply {
        put("id", d.id)
        put("name", key(d.nameRes))
        put("category", d.category.name.lowercase())
        put("kind", d.kind.name.lowercase())
        d.basket?.let { put("basket", it.name.lowercase()) }
        d.doseG?.let { put("doseG", it) }
        if (d.outputMl.isNotEmpty()) put("outputMl", JSONObject().apply { d.outputMl.forEach { (s, ml) -> put(s.dots.toString(), ml) } })
        put("defaultStrength", d.defaultStrength.dots)
        put("tempControl", d.tempControl)
        d.froth?.let { put("froth", it.name.lowercase()) }
        d.recipe?.let { r ->
            put("recipe", JSONObject().apply {
                put("base", r.base); r.milkMl?.let { put("milkMl", it) }; put("froth", r.froth.name.lowercase())
                r.creamMl?.let { put("creamMl", it) }
            })
        }
        d.community?.let { c ->
            put("community", JSONObject().apply {
                c.base?.let { put("base", it) }; c.milkMl?.let { put("milkMl", it) }
                key(c.tagRes)?.let { put("tag", it) }; key(c.sourceRes)?.let { put("source", it) }; c.url?.let { put("url", it) }
            })
        }
    }

    private fun json(): String {
        val all = MachineFacts.DRINKS + CommunityAdvice.RECIPES
        val profiles = JSONObject()
        for (m in MachineModel.entries) for (r in MachineRegion.entries) {
            val p = MachineProfile(model = m, region = r)
            profiles.put("${m.id}-${r.id}", JSONObject().apply {
                put("drinks", JSONArray(all.filter { p.supports(it) }.map { it.id }))
                put("singleBasket", p.hasSingleBasket)
                put("integratedTamper", p.hasIntegratedTamper)
                put("jugMinMl", p.jugMinMl)
                put("jugMaxMl", p.jugMaxMl)
            })
        }
        val models = JSONArray(MachineModel.entries.map {
            JSONObject().put("id", it.id).put("code", it.code).put("name", key(it.nameRes)).put("short", key(it.shortRes))
                .put("summary", key(it.summaryRes))
        })
        return JSONObject().apply {
            put("grind", JSONObject().put("finest", MachineFacts.GRIND_FINEST).put("coarsest", MachineFacts.GRIND_COARSEST))
            put("beanFreshDays", MachineFacts.BEAN_FRESH_DAYS)
            put("espressoRatio", JSONObject().apply { MachineFacts.ESPRESSO_RATIO.forEach { (s, r) -> put(s.dots.toString(), r) } })
            put("brewTempDefault", MachineFacts.BREW_TEMP_DEFAULT.name)
            put("filterSizesMl", JSONObject().apply { MachineFacts.FILTER_SIZES_ML.forEach { (k, v) -> put(k, v) } })
            put("hotWaterMl", MachineFacts.HOT_WATER_ML)
            put("community", JSONObject().put("shotMinS", CommunityAdvice.SHOT_MIN_S).put("shotMaxS", CommunityAdvice.SHOT_MAX_S))
            put("baskets", JSONObject().apply { Basket.entries.forEach { put(it.name.lowercase(), JSONObject().put("name", key(it.nameRes)).put("short", key(it.shortRes))) } })
            put("froths", JSONObject().apply { Froth.entries.forEach { put(it.name.lowercase(), key(it.nameRes)) } })
            put("categories", JSONObject().apply { Category.entries.forEach { put(it.name.lowercase(), key(it.nameRes)) } })
            put("models", models)
            put("drinks", JSONArray(all.map { drink(it) }))
            put("profiles", profiles)
        }.toString(1) + "\n"
    }

    @Test fun webDataIsCurrent() {
        val file = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "web/src/gen/machine.json") }.firstOrNull { it.parentFile.isDirectory } ?: return
        val fresh = json()
        if (System.getProperty("luxe.webdata") != null) {
            file.writeText(fresh)
            return
        }
        assertEquals("web/src/gen/machine.json is out of date: run ./gradlew testDebugUnitTest -Pwebdata", fresh, file.readText())
    }
}
