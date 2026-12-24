package com.luxe.companion.data

/**
 * "What to buy" on the Luxe site (web/gear.html). Shop links live only there: Amazon allows affiliate links on a public
 * web page, not in an app that is in no app store. Never put one in this app.
 */
object Gear {
    private const val PAGE = "https://davidmarinangeli.github.io/Luxe/gear.html"
    fun url(modelId: String, lang: String): String = "$PAGE?m=$modelId&lang=$lang"
}
