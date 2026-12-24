package com.luxe.scalelab

import java.util.UUID

fun ByteArray.hex(): String = joinToString("") { "%02x".format(it.toInt() and 0xff) }

/** "FD 00 04", "fd0004" or "fd:00:04" → bytes; null when it is not whole bytes of hex. */
fun parseHex(text: String): ByteArray? {
    val clean = text.replace(Regex("[\\s:,-]|0x"), "")
    if (clean.isEmpty() || clean.length % 2 != 0 || !clean.all { it in '0'..'9' || it.lowercaseChar() in 'a'..'f' }) return null
    return ByteArray(clean.length / 2) { clean.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
}

/** The 16-bit name of a standard-base UUID ("fff1"), the whole UUID otherwise. */
fun UUID.short(): String {
    val s = toString()
    return if (s.startsWith("0000") && s.endsWith("-0000-1000-8000-00805f9b34fb")) s.substring(4, 8) else s
}
