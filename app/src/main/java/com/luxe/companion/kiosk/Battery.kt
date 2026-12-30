package com.luxe.companion.kiosk

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/**
 * The phone's own battery, shown on the shelf (issue #63): the app hides the status bar, so a phone that has Luxe as its
 * launcher shows it nowhere else. [plugged] is "on the charger", also when a full or capped battery takes no current.
 */
data class Battery(val percent: Int, val plugged: Boolean) {
    companion object {
        /** Null when the phone does not say, or says nonsense. */
        fun of(i: Intent?): Battery? {
            val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: return null
            val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (level < 0 || scale <= 0) return null
            return Battery((level * 100 / scale).coerceAtMost(100), i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0)
        }
    }
}

/** Follows the battery for as long as it is on screen. Android sends the last reading at once, then every change. */
@Composable
fun rememberBattery(): Battery? {
    val app = LocalContext.current.applicationContext
    var battery by remember { mutableStateOf<Battery?>(null) }
    DisposableEffect(app) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, i: Intent) { battery = Battery.of(i) }
        }
        battery = Battery.of(app.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))
        onDispose { app.unregisterReceiver(receiver) }
    }
    return battery
}
