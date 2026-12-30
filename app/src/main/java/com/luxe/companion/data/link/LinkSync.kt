package com.luxe.companion.data.link

import com.luxe.companion.data.Guest
import com.luxe.companion.data.db.LuxeDao
import com.luxe.companion.data.db.SettingEntity
import com.luxe.companion.data.link.LinkCrypto.b64
import com.luxe.companion.data.link.LinkCrypto.random
import com.luxe.companion.data.link.LinkCrypto.unb64
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * The dock's end of the link: opens the room, offers the QR and the code, and keeps drinks and inventory the same as on
 * the phones. The relay only ever sees encrypted rows (docs/linked-phones.md); linked.ts is the phone's end.
 */
class LinkSync(private val dao: LuxeDao, private val base: String = Linked.RELAY_URL) {
    companion object {
        /** {r: room, k: its secret, d: this device, s: its password, c: last row number seen}. Never leaves the dock. */
        private const val STATE = "link.state"
        private const val ITEMS = "link.items"
        const val EVERY_MS = 20_000L
        /** On the shelf nobody is watching. */
        const val SHELF_EVERY_MS = 60_000L
        const val ALONE_EVERY_MS = 30 * 60_000L
        private const val INVITE_MS = 10 * 60_000L
        private const val JUST_NOW_MS = 10 * 60_000L
        /** The relay keeps an offer ten minutes; a new one is made before it runs out on someone. */
        private const val OFFER_MS = 8 * 60_000L
    }

    private class Refused(val status: Int, val why: String) : IOException("$status $why")
    private data class State(val room: String, val secret: ByteArray, val device: String, val pass: String, val since: Int) {
        val auth get() = "$device.$pass"
        fun json() = JSONObject().put("r", room).put("k", b64(secret)).put("d", device).put("s", pass).put("c", since).toString()
    }

    val available get() = base.isNotBlank()
    private val lock = Mutex()
    private var lastAt = 0L
    private var offeredAt = 0L
    /** Drinks each phone brought since the app started, for "3 drinks added" beside a phone just linked. */
    private val brought = mutableMapOf<String, Int>()

    /* ----- keeping in step ----- */

    /** Called every few seconds while the app is on screen. Does nothing until a phone is linked. */
    suspend fun tick(shelf: Boolean, now: Long = System.currentTimeMillis()) {
        val every = when {
            // Nobody linked and no code out: only a look now and then.
            Linked.phones.isEmpty() && !Linked.offline && lastAt > 0 && now - offeredAt > INVITE_MS -> ALONE_EVERY_MS
            shelf -> SHELF_EVERY_MS
            else -> EVERY_MS
        }
        if (!available || now - lastAt in 0 until every) return
        sync(now)
    }

    /** Something was saved on the dock: sent at once when it is one of the shared things. */
    suspend fun changed(settings: Map<String, String>) {
        val s = available && settings[STATE]?.let(::state) != null
        if (!s) return
        val items = items(settings[ITEMS])
        if (LinkMerge.scan(settings.filterKeys(LinkMerge::shared), items, "", 0)) sync()
    }

    suspend fun sync(now: Long = System.currentTimeMillis()) = lock.withLock {
        lastAt = now
        if (!available) return@withLock
        try {
            exchange()
            Linked.offline = false
        } catch (e: Refused) {
            // The relay no longer knows this dock (its data was cleared): start over, the drinks here stay.
            if (e.status == 410) forget() else Linked.offline = true
        } catch (e: IOException) {
            Linked.offline = true
        }
    }

    private suspend fun exchange() = withContext(Dispatchers.IO) {
        repeat(40) {
            val before = settings()
            val s = before[STATE]?.let(::state) ?: return@withContext
            val keys = LinkCrypto.RoomKeys(s.secret)
            val first = items(before[ITEMS])
            if (LinkMerge.scan(before.filterKeys(LinkMerge::shared), first, s.device, System.currentTimeMillis())) dao.put(SettingEntity(ITEMS, json(first)))
            val sent = first.entries.filter { it.value.pending }.take(50).associate { (k, i) -> keys.rowId(k) to (k to i) }
            val push = JSONArray()
            for ((id, e) in sent) {
                val (k, i) = e
                val row = JSONObject().put("k", k).put("v", i.v ?: JSONObject.NULL).put("t", i.t).put("by", i.by)
                push.put(JSONObject().put("id", id).put("base", i.rev).put("blob", LinkCrypto.seal(keys.text, id, row.toString())))
            }
            val a = post("room/${s.room}/sync", JSONObject().put("since", s.since).put("push", push), s.auth)
            val phones = phones(keys, a.getJSONArray("devices"))
            val rows = rows(keys, a.getJSONArray("items"))

            // What was edited meanwhile is noted first, then the rows are taken.
            val now = settings()
            if (now[STATE]?.let(::state)?.device != s.device) return@withContext
            val items = items(now[ITEMS])
            LinkMerge.scan(now.filterKeys(LinkMerge::shared), items, s.device, System.currentTimeMillis())
            val done = a.getJSONArray("done")
            for (n in 0 until done.length()) {
                val d = done.getJSONObject(n)
                val (k, was) = sent[d.getString("id")] ?: continue
                val i = items[k] ?: continue
                items[k] = i.copy(rev = d.getInt("rev"), pending = i.pending && i.t != was.t)
            }
            val fresh = Linked.fresh(now).toMutableMap()
            val write = mutableListOf<SettingEntity>()
            val gone = mutableListOf<String>()
            for (r in rows) {
                val had = items[r.k]?.v != null
                if (!LinkMerge.take(items, r)) continue
                if (r.v == null) gone += r.k else write += SettingEntity(r.k, r.v)
                if (!r.k.startsWith("mydrink.")) continue
                val id = r.k.removePrefix("mydrink.")
                if (r.v == null) fresh -= id
                else if (!had && r.by != s.device) {
                    fresh[id] = phones.firstOrNull { it.id == r.by }?.name.orEmpty()
                    brought[r.by] = (brought[r.by] ?: 0) + 1
                }
            }
            write += SettingEntity(ITEMS, json(items))
            write += SettingEntity(STATE, s.copy(since = a.getInt("rev")).json())
            write += SettingEntity(Linked.FRESH, JSONObject(fresh as Map<*, *>).toString())
            // Only what differs: every write wakes the whole app's settings.
            gone.forEach { dao.deleteSetting(it) }
            write.filter { now[it.name] != it.value }.takeIf { it.isNotEmpty() }?.let { dao.putAll(it) }
            val just = a.getJSONArray("devices").let { d -> (0 until d.length()).map { d.getJSONObject(it) }.associate { it.getString("id") to it.getLong("joinedAgo") } }
            Linked.phones = phones.map { p -> p.copy(added = brought[p.id]?.takeIf { (just[p.id] ?: Long.MAX_VALUE) < JUST_NOW_MS }) }
            if (items.values.none { it.pending }) return@withContext
        }
    }

    private suspend fun settings() = dao.settings().first().associate { it.name to it.value }

    /** Rows this app cannot read (a newer version's, or damaged) are left alone. */
    private fun rows(keys: LinkCrypto.RoomKeys, a: JSONArray): List<LinkRow> = (0 until a.length()).mapNotNull { n ->
        runCatching {
            val w = a.getJSONObject(n)
            val o = JSONObject(LinkCrypto.open(keys.text, w.getString("id"), w.getString("blob")))
            val k = o.getString("k")
            require(LinkMerge.shared(k) && keys.rowId(k) == w.getString("id"))
            LinkRow(k, if (o.isNull("v")) null else o.get("v") as String, o.getLong("t"), o.getString("by"), w.getInt("rev"))
        }.getOrNull()
    }

    private fun phones(keys: LinkCrypto.RoomKeys, a: JSONArray): List<LinkedPhone> = (0 until a.length()).map { a.getJSONObject(it) }
        .filter { !it.getBoolean("owner") }
        .map { d ->
            val id = d.getString("id")
            LinkedPhone(id, runCatching { LinkCrypto.open(keys.text, "name:$id", d.getString("name")) }.getOrDefault(""), (d.getLong("seenAgo") / 60_000).toInt())
        }

    private fun state(json: String): State? = runCatching {
        val o = JSONObject(json)
        State(o.getString("r"), unb64(o.getString("k")), o.getString("d"), o.getString("s"), o.getInt("c"))
    }.getOrNull()

    private fun items(json: String?): MutableMap<String, LinkItem> = runCatching {
        val o = JSONObject(json ?: "{}")
        o.keys().asSequence().associateWithTo(mutableMapOf()) { k ->
            val i = o.getJSONObject(k)
            LinkItem(if (i.isNull("v")) null else i.getString("v"), i.getLong("t"), i.getString("by"), i.getInt("rev"), i.has("p"))
        }
    }.getOrDefault(mutableMapOf())

    private fun json(items: Map<String, LinkItem>) = JSONObject().apply {
        items.forEach { (k, i) ->
            put(k, JSONObject().put("v", i.v ?: JSONObject.NULL).put("t", i.t).put("by", i.by).put("rev", i.rev).apply { if (i.pending) put("p", 1) })
        }
    }.toString()

    /* ----- linking ----- */

    private class Open(val offer: Linked.Offer, val code: LinkCrypto.Stretched, val exchange: LinkCrypto.Exchange, val pass: String, val invite: String, val at: Long, val phones: Set<String>)
    private var open: Open? = null

    /**
     * One look while Settings → Phones is on screen: makes an offer when there is none (or it was used, or is about to
     * run out), answers a phone that typed the code, and shows who joined. Throws nothing: offline shows as such.
     */
    suspend fun attend() {
        if (!available) return
        try {
            val s = withContext(Dispatchers.IO) { settings()[STATE]?.let(::state) ?: create() }
            sync()
            if (Linked.offline) throw IOException()
            val o = open?.takeIf { System.currentTimeMillis() - it.at in 0 until OFFER_MS && Linked.phones.all { p -> p.id in it.phones } }
                ?: withContext(Dispatchers.IO) { close(); offer(s) }
            open = o
            Linked.offer = o.offer
            withContext(Dispatchers.IO) { answer(s, o) }
        } catch (e: Refused) {
            if (e.status == 410 || e.status == 404 || e.status == 403) open = null else Linked.offline = true
        } catch (e: IOException) {
            Linked.offline = true
        }
        if (Linked.offline) Linked.offer = null
    }

    /** Off the screen: the code stops working. (The QR's invite runs out by itself.) */
    suspend fun leave() {
        if (!available) return
        Linked.offer = null
        withContext(Dispatchers.IO) { close() }
    }

    private fun close() {
        val o = open ?: return
        open = null
        runCatching { post("pair/${o.code.slot}/close", JSONObject(), o.pass) }
    }

    private suspend fun create(): State {
        val s = State(b64(random(16)), random(32), b64(random(16)), b64(random(16)), 0)
        val name = LinkCrypto.seal(LinkCrypto.RoomKeys(s.secret).text, "name:${s.device}", "dock")
        post("room/${s.room}/create", JSONObject().put("device", s.device).put("secret", s.pass).put("name", name))
        dao.put(SettingEntity(STATE, s.json()))
        return s
    }

    private fun offer(s: State): Open {
        val invite = b64(random(16))
        offeredAt = System.currentTimeMillis()
        post("room/${s.room}/invite", JSONObject().put("invite", invite), s.auth)
        val code = LinkCrypto.newCode()
        val o = Open(
            Linked.Offer("${Guest.URL_BASE}#pair=${LinkCrypto.packInvite(s.room, s.secret, invite)}", "${code.take(4)} ${code.drop(4)}"),
            LinkCrypto.stretch(code), LinkCrypto.Exchange(), b64(random(16)), invite, System.currentTimeMillis(), Linked.phones.map { it.id }.toSet(),
        )
        post("pair/${o.code.slot}/create", JSONObject().put("pub", b64(o.exchange.pub)), o.pass)
        return o
    }

    /** A phone typed the code: it gets the same thing the QR carries, once it has proved it knows the code. */
    private fun answer(s: State, o: Open) {
        val claim = post("pair/${o.code.slot}/state", JSONObject(), o.pass).optJSONObject("claim") ?: return
        val theirs = runCatching { unb64(claim.getString("pub")) }.getOrNull()
        val shared = theirs?.let { t -> runCatching { LinkCrypto.agree(o.exchange.with(t), o.code.key, o.exchange.pub, t) }.getOrNull() }
        // A wrong proof burns the code: one guess each.
        if (shared == null || shared.proof != claim.optString("proof")) { close(); return }
        post("pair/${o.code.slot}/answer", JSONObject().put("box", LinkCrypto.seal(shared.box, "invite", LinkCrypto.packInvite(s.room, s.secret, o.invite))), o.pass)
    }

    suspend fun unlink(phone: LinkedPhone) {
        val s = settings()[STATE]?.let(::state) ?: return
        try {
            withContext(Dispatchers.IO) { post("room/${s.room}/remove", JSONObject().put("device", phone.id), s.auth) }
            Linked.phones = Linked.phones.filter { it.id != phone.id }
        } catch (e: IOException) {
            Linked.offline = true
        }
    }

    private suspend fun forget() {
        dao.deleteSetting(STATE)
        dao.deleteSetting(ITEMS)
        Linked.phones = emptyList()
        open = null
    }

    /** Opened on the dock: its dot goes. */
    suspend fun seen(drinkId: String) {
        val f = Linked.fresh(settings())
        if (drinkId in f) lock.withLock { dao.put(SettingEntity(Linked.FRESH, JSONObject((Linked.fresh(settings()) - drinkId) as Map<*, *>).toString())) }
    }

    private fun post(path: String, body: JSONObject, auth: String? = null): JSONObject {
        val c = URL("$base/v1/$path").openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.connectTimeout = 10_000
            c.readTimeout = 15_000
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            if (auth != null) c.setRequestProperty("Authorization", "Bearer $auth")
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            val status = c.responseCode
            val text = (if (status < 400) c.inputStream else c.errorStream)?.use { it.readBytes().decodeToString() }.orEmpty()
            val json = runCatching { JSONObject(text) }.getOrNull()
            if (status != 200) throw Refused(status, json?.optString("error").orEmpty())
            return json ?: throw IOException("not json")
        } finally {
            c.disconnect()
        }
    }
}
