package com.luxe.companion.data.link

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject

/** A phone paired with this dock. [added]: how many of its own drinks came along when it was linked just now. */
data class LinkedPhone(val id: String, val name: String, val syncedMinutesAgo: Int, val added: Int? = null)

/** Dock and phones kept in step (owner, 2026-12-22): what the screens show. [LinkSync] fills it. */
object Linked {
    /**
     * Where the devices meet (relay/, docs/linked-phones.md). Blank: linking is hidden everywhere. The web reads it from
     * machine.json (WebDataExport).
     */
    const val RELAY_URL = "https://luxe-relay.david-marinangeli.workers.dev"

    /** Encrypted link, one-time: address the pairing QR opens, and the short code for a phone where Luxe is installed. */
    data class Offer(val url: String, val code: String)

    var offer: Offer? by mutableStateOf(null)
    var phones: List<LinkedPhone> by mutableStateOf(emptyList())

    /** The last exchange failed: no network, or the relay is down. */
    var offline by mutableStateOf(false)

    /** `link.fresh`: drinks that came from another device and were not opened here yet, id to the phone they came from. */
    const val FRESH = "link.fresh"

    /** `link.sign`: the name shared recipes are signed with. */
    const val SIGNATURE = "link.sign"
    const val SIGNATURE_MAX = 24

    fun fresh(settings: Map<String, String>): Map<String, String> = runCatching {
        JSONObject(settings[FRESH] ?: return emptyMap()).let { o -> o.keys().asSequence().associateWith { o.optString(it) } }
    }.getOrDefault(emptyMap())
}
