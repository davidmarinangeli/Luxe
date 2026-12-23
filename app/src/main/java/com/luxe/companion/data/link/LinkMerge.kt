package com.luxe.companion.data.link

/** One shared setting as last agreed or changed here. [v] null: deleted. [pending]: not yet taken by the relay. */
data class LinkItem(val v: String?, val t: Long, val by: String, val rev: Int, val pending: Boolean = false)

/** A row as another device wrote it. */
data class LinkRow(val k: String, val v: String?, val t: Long, val by: String, val rev: Int)

/** Which side wins: linkmerge.ts on the web, same cases in linkvectors.json. Pure: no storage, no network. */
object LinkMerge {
    /** Stage one: the owner's drinks and the inventory. Beans, settings and the log follow. */
    private val SHARED = Regex("^(mydrink\\.[A-Za-z0-9_]{1,40}|inv\\.[a-z0-9_]{1,40}(\\.note)?)$")
    const val MAX_VALUE = 8000
    fun shared(k: String) = SHARED.matches(k)

    /** Notes what changed here since the last look: edits, new ones, deletions. True when something did. */
    fun scan(values: Map<String, String>, items: MutableMap<String, LinkItem>, me: String, now: Long): Boolean {
        var changed = false
        fun note(k: String, v: String?) {
            val old = items[k]
            items[k] = LinkItem(v, maxOf(now, (old?.t ?: 0) + 1), me, old?.rev ?: 0, pending = true)
            changed = true
        }
        for ((k, v) in values) if (shared(k) && v.length <= MAX_VALUE && items[k]?.v != v) note(k, v)
        for ((k, i) in items.toMap()) if (i.v != null && k !in values) note(k, null)
        return changed
    }

    /**
     * Takes a row from the relay into [items]: the latest edit wins, the higher device id on a tie. Returns true when the
     * value here must follow. A row that loses keeps ours, to be sent again on top of it.
     */
    fun take(items: MutableMap<String, LinkItem>, r: LinkRow): Boolean {
        val mine = items[r.k]
        if (mine != null && (mine.t > r.t || (mine.t == r.t && mine.by > r.by))) {
            items[r.k] = mine.copy(rev = r.rev, pending = true)
            return false
        }
        items[r.k] = LinkItem(r.v, r.t, r.by, r.rev)
        return mine?.v != r.v
    }
}
