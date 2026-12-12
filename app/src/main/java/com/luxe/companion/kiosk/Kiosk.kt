package com.luxe.companion.kiosk

import android.app.Activity
import android.app.ActivityManager
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.provider.Settings
import com.luxe.companion.MainActivity

/** Device-admin hook. Made device owner once over adb:
 *  `adb shell dpm set-device-owner com.luxe.companion/.kiosk.DockAdminReceiver` */
class DockAdminReceiver : DeviceAdminReceiver()

/**
 * Kiosk mode for a dedicated dock phone. Device-owner actions are a no-op on normal phones,
 * and the Home launcher alias is opt-in so regular installs never hijack the user's launcher.
 */
object Kiosk {
    private fun dpm(ctx: Context) = ctx.getSystemService(DevicePolicyManager::class.java)
    private fun admin(ctx: Context) = ComponentName(ctx, DockAdminReceiver::class.java)
    private fun homeAlias(ctx: Context) = ComponentName(ctx, "${ctx.packageName}.DockHomeActivity")

    fun isOwner(ctx: Context) = dpm(ctx).isDeviceOwnerApp(ctx.packageName)

    fun isHomeEnabled(ctx: Context): Boolean =
        ctx.packageManager.getComponentEnabledSetting(homeAlias(ctx)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED

    fun setHomeEnabled(ctx: Context, enabled: Boolean) {
        val state = if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        ctx.packageManager.setComponentEnabledSetting(homeAlias(ctx), state, PackageManager.DONT_KILL_APP)
    }

    /** Policies: we are the home app, lock task allowed for us, no keyguard, no shade. */
    fun applyPolicies(ctx: Context) {
        if (!isOwner(ctx)) return
        setHomeEnabled(ctx, true)
        val dpm = dpm(ctx)
        val admin = admin(ctx)
        dpm.setLockTaskPackages(admin, arrayOf(ctx.packageName))
        // Keep the power menu so the phone can still be restarted by hand.
        dpm.setLockTaskFeatures(admin, DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS)
        val home = IntentFilter(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addCategory(Intent.CATEGORY_DEFAULT)
        }
        dpm.addPersistentPreferredActivity(admin, home, homeAlias(ctx))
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
