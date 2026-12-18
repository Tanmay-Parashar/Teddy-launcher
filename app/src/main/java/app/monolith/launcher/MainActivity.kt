package app.monolith.launcher

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import app.monolith.launcher.lock.LockSetupActivity
import app.monolith.launcher.lock.startLockService

/** Teddy Lock has no home screen of its own: the icon just opens the lock screen settings. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CompanionState.request(this)
        val prefs = getSharedPreferences("teddy", MODE_PRIVATE)
        if (prefs.getBoolean("lock_enabled", false) && Settings.canDrawOverlays(this)) {
            startLockService(this)
        }
        startActivity(Intent(this, LockSetupActivity::class.java))
        finish()
    }
}
