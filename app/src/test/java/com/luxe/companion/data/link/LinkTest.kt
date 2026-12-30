package com.luxe.companion.data.link

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.luxe.companion.data.db.LuxeDatabase
import com.luxe.companion.data.db.SettingEntity
import com.luxe.companion.data.link.LinkCrypto.b64
import com.luxe.companion.data.link.LinkCrypto.unb64
import com.luxe.companion.data.machine.MyDrink
import com.luxe.companion.data.machine.MyDrinks
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Dock and phone must agree to the byte: linkvectors.json is also read by web/src/link.test.ts. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class LinkTest {
    private val v by lazy { JSONObject(generateSequence(File("").absoluteFile) { it.parentFile }.map { File(it, "web/src/linkvectors.json") }.first { it.exists() }.readText()) }
    private fun JSONObject.objects(key: String) = getJSONArray(key).let { a -> (0 until a.length()).map(a::getJSONObject) }
    private fun JSONObject.strings() = keys().asSequence().associateWith { getString(it) }
    private fun items(o: JSONObject) = o.keys().asSequence().associateWithTo(mutableMapOf()) { k ->
        val i = o.getJSONObject(k)
        LinkItem(if (i.isNull("v")) null else i.getString("v"), i.getLong("t"), i.getString("by"), i.getInt("rev"), i.has("p"))
    }

    @Test fun derivesSealsAndPacksTheSame() {
        val secret = unb64(v.getString("secret"))
        val k = LinkCrypto.RoomKeys(secret)
        val id = v.getString("rowId")
        assertEquals(id, k.rowId(v.getString("rowName")))
        assertEquals(v.getString("sealed"), LinkCrypto.seal(k.text, id, v.getString("plain"), unb64(v.getString("iv"))))
        assertEquals(v.getString("plain"), LinkCrypto.open(k.text, id, v.getString("sealed")))
        assertTrue(runCatching { LinkCrypto.open(k.text, "another row", v.getString("sealed")) }.isFailure)
        assertEquals(v.getString("qr"), LinkCrypto.packInvite(v.getString("room"), secret, v.getString("invite")))
        val s = LinkCrypto.stretch(v.getString("code"))
        assertEquals(v.getString("stretched"), b64(s.key))
        assertEquals(v.getString("slot"), s.slot)
        val a = LinkCrypto.agree(unb64(v.getString("exchange")), s.key, unb64(v.getString("dockPub")), unb64(v.getString("phonePub")))
        assertEquals(v.getString("proof"), a.proof)
        assertEquals(v.getString("box"), b64(a.box))
    }

    @Test fun exchangesKeysAndRefusesPointsOffTheCurve() {
        val a = LinkCrypto.Exchange()
        val b = LinkCrypto.Exchange()
        assertArrayEquals(a.with(b.pub), b.with(a.pub))
        assertTrue(runCatching { a.with(b.pub.copyOf().also { it[40] = (it[40] + 1).toByte() }) }.isFailure)
        assertTrue(runCatching { a.with(ByteArray(65)) }.isFailure)
        repeat(50) { assertTrue(LinkCrypto.newCode().matches(Regex("[${LinkCrypto.CODE_CHARS}]{8}"))) }
    }

    @Test fun sharesAndSettlesTheSame() {
        val s = v.getJSONObject("shared")
        s.getJSONArray("yes").let { a -> (0 until a.length()).forEach { assertTrue(a.getString(it), LinkMerge.shared(a.getString(it))) } }
        s.getJSONArray("no").let { a -> (0 until a.length()).forEach { assertFalse(a.getString(it), LinkMerge.shared(a.getString(it))) } }
        for (c in v.objects("scan")) {
            val m = items(c.getJSONObject("items"))
            assertEquals(c.getString("name"), c.getBoolean("changed"), LinkMerge.scan(c.getJSONObject("values").strings(), m, c.getString("me"), c.getLong("now")))
            assertEquals(c.getString("name"), items(c.getJSONObject("after")), m)
        }
        for (c in v.objects("take")) {
            val m = items(c.getJSONObject("items"))
            val r = c.getJSONObject("row")
            val row = LinkRow(r.getString("k"), if (r.isNull("v")) null else r.getString("v"), r.getLong("t"), r.getString("by"), r.getInt("rev"))
            assertEquals(c.getString("name"), c.getBoolean("follow"), LinkMerge.take(m, row))
            assertEquals(c.getString("name"), items(c.getJSONObject("after")), m)
        }
    }

    @Test fun signsAndKeepsTheFirstAuthor() {
        val d = MyDrink("my_a", "Latte", milkMl = 100)
        assertEquals(null, MyDrinks.fromShareCode(MyDrinks.shareCode(d))!!.by)
        val got = MyDrinks.fromShareCode(MyDrinks.shareCode(d, " Giulia "))!!
        assertEquals("Giulia", got.by)
        assertEquals("Giulia", MyDrinks.fromShareCode(MyDrinks.shareCode(got, "David"))!!.by)
        assertEquals(got, MyDrinks.decode(got.id, MyDrinks.encode(got)))
    }

    /**
     * The real dock against a real relay and the real web app: started by web/scripts/link-check.mjs with -Prelay=<url>.
     * Writes the offer to a file, and follows the words the script leaves in another.
     */
    @Test fun dockForTheWebCheck() = runBlocking {
        val url = System.getProperty("luxe.relay").orEmpty()
        assumeTrue(url.isNotEmpty())
        val dir = File(System.getProperty("luxe.relay.dir")!!)
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LuxeDatabase::class.java).build()
        val dao = db.dao()
        val sync = LinkSync(dao, url)
        dao.putAll(listOf(
            SettingEntity(MyDrinks.key("my_dock"), MyDrinks.encode(MyDrink("my_dock", "Dock latte", milkMl = 150))),
            SettingEntity("inv.oat", "1"), SettingEntity("gemini.key", "SECRET"),
        ))
        val end = System.currentTimeMillis() + 180_000
        while (System.currentTimeMillis() < end) {
            val say = File(dir, "say").takeIf { it.exists() }?.readText().orEmpty()
            when (say) {
                "stop" -> break
                "edit" -> dao.put(SettingEntity(MyDrinks.key("my_dock"), MyDrinks.encode(MyDrink("my_dock", "Dock latte, longer", milkMl = 200))))
                "new" -> dao.put(SettingEntity(MyDrinks.key("my_dock2"), MyDrinks.encode(MyDrink("my_dock2", "Dock mocha", milkMl = 90))))
                "unlink" -> Linked.phones.forEach { sync.unlink(it) }
            }
            if (say.isNotEmpty()) File(dir, "say").delete()
            sync.attend()
            val out = JSONObject().put("offline", Linked.offline).put("qr", Linked.offer?.url.orEmpty()).put("code", Linked.offer?.code.orEmpty())
                .put("phones", org.json.JSONArray(Linked.phones.map { "${it.name}|${it.added}" }))
                .put("settings", JSONObject(dao.settings().first().associate { it.name to it.value }.filterKeys { !it.startsWith("link.state") && !it.startsWith("link.items") }))
            File(dir, "dock.tmp").apply { writeText(out.toString()); renameTo(File(dir, "dock.json")) }
            delay(400)
        }
        db.close()
    }
}
