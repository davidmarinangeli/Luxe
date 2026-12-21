package com.luxe.companion.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.luxe.companion.R

/**
 * Optional voluntary tip link ("Buy me a bag of coffee").
 *
 * Change [URL] here to point to your live Ko-fi, Buy Me a Coffee, GitHub Sponsors, or PayPal.me page,
 * then run `./gradlew testDebugUnitTest -Pwebdata` so the web app picks up the exact same link.
 * Set [URL] to "" to hide the support card on both Android and Web.
 */
object Support {
    const val URL: String = "https://ko-fi.com/davidmarinangeli"

    fun isValidUrl(url: String): Boolean =
        url.startsWith("https://") || url.startsWith("http://")

    val enabled: Boolean get() = isValidUrl(URL)

    /**
     * Opens [url] in the system browser. [ctx] may be the locale-wrapped context from
     * createConfigurationContext (not an Activity), so [Intent.FLAG_ACTIVITY_NEW_TASK] is always set.
     */
    fun openInBrowser(ctx: Context, url: String = URL): Boolean {
        if (!isValidUrl(url)) return false
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            ctx.startActivity(intent)
            true
        }.getOrElse {
            Toast.makeText(ctx, ctx.getString(R.string.support_open_failed), Toast.LENGTH_SHORT).show()
            false
        }
    }
}
