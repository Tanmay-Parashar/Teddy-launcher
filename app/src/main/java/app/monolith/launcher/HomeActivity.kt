package app.monolith.launcher

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import app.monolith.launcher.lock.startLockService

/**
 * Teddy Lock registers as a home app only so Android lets it open the lock screen from the
 * background. It has no home screen: it hands straight over to the phone's own launcher.
 */
class HomeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("teddy", MODE_PRIVATE)
        if (prefs.getBoolean("lock_enabled", false) && Settings.canDrawOverlays(this)) {
            startLockService(this)
        }
        val target = stockLauncher()
        if (target != null) {
            startActivity(
                Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME)
                    .setComponent(target)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            )
        }
        finish()
    }

    /** The phone's own launcher: a home app that is not us, preferring the one built into the system. */
    private fun stockLauncher(): ComponentName? {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val found = packageManager
            .queryIntentActivities(home, PackageManager.MATCH_ALL)
            .map { it.activityInfo }
            .filter { it.packageName != packageName }
        val pick = found.firstOrNull { it.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0 }
            ?: found.firstOrNull()
        return pick?.let { ComponentName(it.packageName, it.name) }
    }
}
