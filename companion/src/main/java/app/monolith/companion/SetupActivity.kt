package app.monolith.companion

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Two steps: allow restricted settings (sideloaded app), then turn on notification access. */
class SetupActivity : Activity() {

    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (24 * resources.displayMetrics.density).toInt()
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            setPadding(pad, pad * 2, pad, pad)
            gravity = Gravity.TOP
        }
        fun text(t: String, size: Float, color: Int) = TextView(this).apply {
            this.text = t
            textSize = size
            setTextColor(color)
            setPadding(0, 0, 0, pad / 2)
        }
        col.addView(text("Teddy Companion", 22f, Color.WHITE))
        col.addView(
            text(
                "Feeds notification counts and the playing track to Teddy's Launcher. " +
                    "It never leaves your phone.",
                14f, 0xFFB0B0B0.toInt(),
            )
        )
        status = text("", 15f, 0xFF6AB7FF.toInt())
        col.addView(status)

        col.addView(text("1. If the next step is greyed out", 13f, 0xFF8A8A8A.toInt()))
        col.addView(Button(this).apply {
            text = "Open app info"
            setOnClickListener {
                startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
                )
            }
        })
        col.addView(text("Tap the three dots at the top right, then Allow restricted settings.", 12f, 0xFF8A8A8A.toInt()))

        col.addView(text("2. Turn on notification access", 13f, 0xFF8A8A8A.toInt()))
        col.addView(Button(this).apply {
            text = "Open notification access"
            setOnClickListener { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        })
        col.addView(text("Switch on Teddy Companion in the list.", 12f, 0xFF8A8A8A.toInt()))
        col.addView(text("3. Optional: double-tap to lock", 13f, 0xFF8A8A8A.toInt()))
        col.addView(Button(this).apply {
            text = "Open accessibility"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })
        col.addView(text("Open Installed apps, then switch on Teddy double-tap lock. It only locks the screen.", 12f, 0xFF8A8A8A.toInt()))
        setContentView(col)
    }

    override fun onResume() {
        super.onResume()
        val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
            ?.contains(packageName) == true
        val acc = Settings.Secure.getString(contentResolver, "enabled_accessibility_services")
            ?.contains(packageName) == true
        status.text = (if (enabled) "Notification access: ON" else "Notification access: OFF") +
            "\n" + (if (acc) "Double-tap lock: ON" else "Double-tap lock: OFF")
    }
}
