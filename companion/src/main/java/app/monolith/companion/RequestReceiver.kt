package app.monolith.companion

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** The launcher asks for a fresh snapshot (for example when the lock screen opens). */
class RequestReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        CompanionListener.instance?.publishNow()
    }
}
