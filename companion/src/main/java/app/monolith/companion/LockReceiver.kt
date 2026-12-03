package app.monolith.companion

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast

class LockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!LockAccessibilityService.lock()) {
            Toast.makeText(context, "Turn on Teddy Companion in Accessibility to lock", Toast.LENGTH_LONG).show()
        }
    }
}
