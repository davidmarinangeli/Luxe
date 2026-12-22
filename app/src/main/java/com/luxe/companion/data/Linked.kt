package com.luxe.companion.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** A phone paired with this dock. [added]: how many of its own drinks came along when it was linked just now. */
data class LinkedPhone(val name: String, val syncedMinutesAgo: Int, val added: Int? = null)

/**
 * Dock and phones kept in step (owner, 2026-12-22): what the screens show. Screens first: nothing fills this yet, the
 * relay and the pairing come once the design is approved.
 */
object Linked {
    /** Address the pairing QR opens, and the short code for a phone where Luxe is already installed. */
    data class Offer(val url: String, val code: String)

    var offer: Offer? by mutableStateOf(null)
    var phones: List<LinkedPhone> by mutableStateOf(emptyList())

    /** Drinks that came from another device and were not opened here yet: id to the phone they came from. */
    var fresh: Map<String, String> by mutableStateOf(emptyMap())

    /** The name shared recipes are signed with; null until the first share asks for it. */
    var signature: String? by mutableStateOf(null)
}
