package com.luxe.companion.data

import com.luxe.companion.data.db.BeanEntity
import com.luxe.companion.data.db.SettingEntity
import com.luxe.companion.data.db.ShotEntity
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/**
 * Everything the owner would miss, in one JSON file: shots, coffees and settings. The same file the web app saves and
 * restores (store.ts, `backupJson`): `{app, version, at, data}`, where data holds the settings by their own names and the
 * tables as the web keeps them, JSON text under `beans` and `shots`. So a backup moves between the two: change both sides
 * together. Puck photos, recordings and guide clips are not in it.
 */
object Backup {
    /** The name both apps look for; the web app was the first to write one. */
    private const val APP = "luxe-web"
    private const val BEANS = "beans"
    private const val SHOTS = "shots"

    /**
     * Never written and never taken from a file: what belongs to this one install (the link to other phones and its
     * secret, updates, the paired scale, test switches, guest mode being on), and the web's own rows for puck photos.
     */
    private val OWN = Regex("""^(link\.(state|items|fresh)|update\..*|count\..*|scale\.(addr|demo)|probe\.audio|audio\.mic|app\.place|guest\.on|pucks|beans|shots)$""")
    /** A backup gets mailed and put in shared folders: the key stays out. An older web file with one still restores. */
    private const val SECRET = "gemini.key"
    /** Settings that belong to one coffee or one shot, by its number: a leftover would stick to another one after a restore. */
    val SCOPED = listOf("grind.", "good.", "temp.", "bag.", "bean.", "gem.")

    class Contents(val at: Instant?, val beans: List<BeanEntity>, val shots: List<ShotEntity>, val settings: List<SettingEntity>)

    /** [photo] turns a bag photo's file name into the `data:` address the web app shows (null: the photo is left out). */
    fun write(beans: List<BeanEntity>, shots: List<ShotEntity>, settings: Map<String, String>, now: Instant = Instant.now(), photo: (String) -> String? = { null }): String {
        val data = JSONObject()
        settings.toSortedMap().forEach { (k, v) ->
            if (OWN.matches(k) || k == SECRET) return@forEach
            data.put(k, if (k.startsWith("bean.meta.")) withPhoto(v, photo) else v)
        }
        data.put(BEANS, JSONArray().apply { beans.sortedBy { it.id }.forEach { put(bean(it)) } }.toString())
        data.put(SHOTS, JSONArray().apply { shots.sortedBy { it.id }.forEach { put(shot(it)) } }.toString())
        return JSONObject().put("app", APP).put("version", 1).put("at", now.toString()).put("data", data).toString(1)
    }

    /** Null when the text is not a Luxe backup, or a coffee or shot in it cannot be read: half a log is never restored. */
    fun read(text: String): Contents? = runCatching {
        val o = JSONObject(text)
        if (o.optString("app") != APP) return null
        val data = o.getJSONObject("data")
        val beans = rows(data, BEANS).map(::bean)
        val shots = rows(data, SHOTS).map(::shot)
        check(beans.distinctBy { it.id }.size == beans.size && shots.distinctBy { it.id }.size == shots.size)
        val settings = data.keys().asSequence().filter { !OWN.matches(it) }
            .mapNotNull { k -> (data.get(k) as? String)?.let { SettingEntity(k, it) } }.toList()
        Contents(runCatching { Instant.parse(o.getString("at")) }.getOrNull(), beans, shots, settings)
    }.getOrNull()

    private fun rows(data: JSONObject, key: String): List<JSONObject> {
        if (!data.has(key)) return emptyList()
        val a = JSONArray(data.getString(key))
        return (0 until a.length()).map { a.getJSONObject(it) }
    }

    private fun withPhoto(meta: String, photo: (String) -> String?): String = runCatching {
        val o = JSONObject(meta)
        val ref = o.optString("photo")
        if (ref.isEmpty() || ref.startsWith("data:")) return meta
        val data = photo(ref)
        if (data == null) o.remove("photo") else o.put("photo", data)
        o.toString()
    }.getOrDefault(meta)

    private fun bean(b: BeanEntity) = JSONObject().put("id", b.id).put("name", b.name).put("roastEpochDay", b.roastEpochDay).put("active", b.active)
    private fun bean(o: JSONObject) = BeanEntity(id(o), o.getString("name"), o.getLong("roastEpochDay"), o.optBoolean("active"))

    /** The web reads a missing value as null, so nulls are written out. */
    private fun shot(s: ShotEntity) = JSONObject().apply {
        fun set(k: String, v: Any?) = put(k, v ?: JSONObject.NULL)
        set("id", s.id); set("atMillis", s.atMillis); set("drinkId", s.drinkId); set("beanId", s.beanId)
        set("grindUsed", s.grindUsed); set("grindRec", s.grindRec); set("strengthDots", s.strengthDots); set("brewTemp", s.brewTemp)
        set("seconds", s.seconds); set("firstDripSeconds", s.firstDripSeconds); set("yieldMl", s.yieldMl)
        set("taste", s.taste); set("notes", s.notes); set("recipeId", s.recipeId); set("mainStartS", s.mainStartS)
        set("doseG", s.doseG); set("grindMax", s.grindMax)
    }

    private fun shot(o: JSONObject): ShotEntity {
        fun text(k: String) = if (o.isNull(k)) null else o.getString(k)
        fun number(k: String) = if (o.isNull(k)) null else o.getDouble(k)
        fun whole(k: String) = number(k)?.let { Math.round(it).toInt() }
        return ShotEntity(
            id = id(o), atMillis = o.getLong("atMillis"), drinkId = o.getString("drinkId"), beanId = if (o.isNull("beanId")) null else o.getLong("beanId"),
            grindUsed = whole("grindUsed")!!, grindRec = whole("grindRec"), strengthDots = whole("strengthDots")!!, brewTemp = text("brewTemp"),
            seconds = number("seconds")!!, firstDripSeconds = number("firstDripSeconds"), yieldMl = number("yieldMl"),
            taste = text("taste"), notes = text("notes"), recipeId = text("recipeId"), mainStartS = number("mainStartS"),
            doseG = number("doseG"), grindMax = whole("grindMax"),
        )
    }

    /** Room gives a row with the number 0 a new one: such a file is broken. */
    private fun id(o: JSONObject) = o.getLong("id").also { check(it > 0) }
}
