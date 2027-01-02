package com.luxe.companion

/**
 * Which Luxe this is. The one on GitHub has everything; the one on Google Play (`-Pplay`, docs/play-store.md) leaves out:
 * - updating itself and the device-owner kiosk: on Play only Google Play may update an app;
 * - Gemini, and with it the puck check, which says nothing without a verdict: Gemini's terms let an app offered in the EEA,
 *   the UK or Switzerland use paid services only, so "bring your own free key" cannot be offered there;
 * - Ninja's photos and clips: Play asks for permission for other people's material. The painted pictures stay.
 *
 * A constant, so the code behind it is not in the Play build at all.
 */
object Edition {
    const val PLAY: Boolean = BuildConfig.PLAY
}
