package com.luxe.companion.kiosk

import android.app.Activity
import android.app.ActivityManager
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.provider.Settings
import com.luxe.companion.MainActivity

/** Device-admin hook. Made device owner once over adb:
 *  `adb shell dpm set-device-owner com.luxe.companion/.kiosk.DockAdminReceiver` */
class DockAdminReceiver : DeviceAdminReceiver()

/**
 * Kiosk mode for the dock phone. Everything is a no-op unless the app is device owner,
 * so debug installs on other phones behave like a normal app.
 */
object Kiosk {
    private fun dpm(ctx: Context) = ctx.getSystemService(DevicePolicyManager::class.java)
    private fun admin(ctx: Context) = ComponentName(ctx, DockAdminReceiver::class.java)

    fun isOwner(ctx: Context) = dpm(ctx).isDeviceOwnerApp(ctx.packageName)

    /** Policies: we are the home app, lock task allowed for us, no keyguard, no shade. */
    fun applyPolicies(ctx: Context) {
        if (!isOwner(ctx)) return
        val dpm = dpm(ctx)
        val admin = admin(ctx)
        dpm.setLockTaskPackages(admin, arrayOf(ctx.packageName))
        // Keep the power menu so the phone can still be restarted by hand.
        dpm.setLockTaskFeatures(admin, DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS)
        val home = IntentFilter(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addCategory(Intent.CATEGORY_DEFAULT)
        }
        dpm.addPersistentPreferredActivity(admin, home, ComponentName(ctx, MainActivity::class.java))
        dpm.setKeyguardDisabled(admin, true)
        dpm.setStatusBarDisabled(admin, true)
    }

    fun enter(activity: Activity) {
        if (!isOwner(activity)) return
        val am = activity.getSystemService(ActivityManager::class.java)
        if (am.lockTaskModeState == ActivityManager.LOCK_TASK_MODE_NONE) activity.startLockTask()
    }

    /**
     * Long idle: turn the screen off. With the keyguard disabled, the power button (or a
     * double tap, when the touch controller's wake gesture is on) brings the app straight back.
     * Not device owner: drop keep-screen-on and let the system timeout do it.
     */
    fun sleep(activity: Activity) {
        val locked = isOwner(activity) && runCatching { dpm(activity).lockNow() }.isSuccess
        if (!locked) activity.window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    /** Hidden exit: leave lock task and open Settings. Pressing Home comes back here. */
    fun leave(activity: Activity) {
        if (!isOwner(activity)) return
        dpm(activity).setStatusBarDisabled(admin(activity), false)
        activity.stopLockTask()
        activity.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
