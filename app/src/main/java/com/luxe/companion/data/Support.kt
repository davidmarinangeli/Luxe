package com.luxe.companion.data

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Optional voluntary tip link ("Buy me a coffee").
 *
 * Change [URL] here to point to your live Ko-fi, Buy Me a Coffee, GitHub Sponsors, or PayPal.me page,
 * then run `./gradlew testDebugUnitTest -Pwebdata` so the web app picks up the exact same link.
 * Set [URL] to "" to hide all support entry points on both Android and Web.
 */
object Support {
    const val URL: String = "https://ko-fi.com/davidmarinangeli"
    /** Where people ask for their scale by email ("" = only the public report on GitHub). It is public: the owner picks it. */
    const val MAIL: String = "luxe@marinangeli.dev"
    /** The privacy policy, one page for every Luxe (web/privacy.html). */
    const val PRIVACY: String = "https://davidmarinangeli.github.io/Luxe/privacy.html"
    const val NUDGE_KEY: String = "support.nudge"
    const val MILESTONE_BALANCED: Int = 3

    fun isValidUrl(url: String): Boolean =
        url.startsWith("https://") || url.startsWith("http://")

    val enabled: Boolean get() = isValidUrl(URL)

    /**
     * Show the gentle milestone pill on Coach Verdict once the user has reached at least
     * [MILESTONE_BALANCED] balanced shots, until dismissed or opened once.
     */
    fun shouldShowMilestone(balancedCount: Int, settings: Map<String, String>, url: String = URL): Boolean =
        isValidUrl(url) && balancedCount >= MILESTONE_BALANCED && settings[NUDGE_KEY] != "dismissed"

    /** A mail ready to send, in the phone's own mail app; false when there is none. */
    fun openMail(ctx: Context, mailto: String): Boolean =
        runCatching { ctx.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse(mailto)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess

    /**
     * Opens [url] in the system browser; false when there is none (the screen shows the QR then). [ctx] may be the locale-wrapped context from
     * createConfigurationContext (not an Activity), so [Intent.FLAG_ACTIVITY_NEW_TASK] is always set.
     */
    fun openInBrowser(ctx: Context, url: String = URL): Boolean {
        if (!isValidUrl(url)) return false
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { ctx.startActivity(intent) }.isSuccess
    }
}
