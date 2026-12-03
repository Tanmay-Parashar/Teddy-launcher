package app.monolith.launcher.lock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings

/** Starts the lock screen service after a restart or an app update, without opening the launcher. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = context.getSharedPreferences("teddy", Context.MODE_PRIVATE)
        if (prefs.getBoolean("lock_enabled", false) && Settings.canDrawOverlays(context)) {
            startLockService(context)
        }
    }
}
