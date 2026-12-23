package com.luxe.companion.data

/**
 * A weight typed on the timer's keypad: up to 999.9 g with one decimal, as kitchen scales show it. The text always uses a
 * dot; the screen shows the language's own separator. The web's rules are in web/src/typedweight.ts.
 */
object TypedWeight {
    const val SEPARATOR = '.'
    const val DELETE = '<'

    /** [text] after one key: a digit, [SEPARATOR] or [DELETE]. A key that does not fit changes nothing. */
    fun press(text: String, key: Char): String = when {
        key == DELETE -> text.dropLast(1)
        key == SEPARATOR -> if (SEPARATOR in text) text else text.ifEmpty { "0" } + SEPARATOR
        !key.isDigit() -> text
        SEPARATOR in text -> if (text.substringAfter(SEPARATOR).isEmpty()) text + key else text
        text == "0" -> key.toString()
        text.length >= 3 -> text
        else -> text + key
    }

    /** Grams, or null while there is nothing to save. */
    fun grams(text: String): Double? = text.toDoubleOrNull()?.takeIf { it > 0 }
}
