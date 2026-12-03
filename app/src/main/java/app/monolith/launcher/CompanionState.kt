package app.monolith.launcher

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

const val COMPANION_PKG = "app.monolith.companion"
const val COMPANION_PERM = "app.monolith.launcher.permission.COMPANION"

data class NowPlaying(
    val title: String,
    val artist: String,
    val art: ImageBitmap?,
    val playing: Boolean,
    val pkg: String,
    val durMs: Long,
    val posMs: Long,
    val posTs: Long,
    val speed: Float,
) {
    /** Current position, extrapolated from the last update while playing. */
    fun position(): Long {
        if (!playing || durMs <= 0) return posMs.coerceAtLeast(0)
        val p = posMs + ((SystemClock.elapsedRealtime() - posTs) * speed).toLong()
        return p.coerceIn(0, durMs)
    }
}

/** Latest data from the Teddy Companion app (notification counts and the playing track). */
object CompanionState {
    var total by mutableStateOf(0)
    var counts by mutableStateOf<Map<String, Int>>(emptyMap())
    var media by mutableStateOf<NowPlaying?>(null)
    var lastAt by mutableStateOf(0L)

    fun installed(ctx: Context): Boolean =
        runCatching { ctx.packageManager.getPackageInfo(COMPANION_PKG, 0); true }.getOrDefault(false)

    /** Ask the companion for a fresh snapshot. Silently does nothing if it isn't installed. */
    fun request(ctx: Context) {
        runCatching {
            ctx.sendBroadcast(
                Intent("app.monolith.companion.REQUEST")
                    .setComponent(ComponentName(COMPANION_PKG, "$COMPANION_PKG.RequestReceiver")),
                COMPANION_PERM,
            )
        }
    }
}

class CompanionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pkgs = intent.getStringArrayExtra("pkgs") ?: emptyArray()
        val cnt = intent.getIntArrayExtra("counts") ?: IntArray(0)
        CompanionState.total = intent.getIntExtra("total", 0)
        CompanionState.counts = pkgs.zip(cnt.toList()).toMap()
        CompanionState.lastAt = System.currentTimeMillis()
        CompanionState.media = if (intent.getBooleanExtra("has_media", false)) {
            val art = intent.getByteArrayExtra("art")?.let {
                runCatching { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }.getOrNull()
            }
            NowPlaying(
                title = intent.getStringExtra("title") ?: "",
                artist = intent.getStringExtra("artist") ?: "",
                art = art,
                playing = intent.getBooleanExtra("playing", false),
                pkg = intent.getStringExtra("media_pkg") ?: "",
                durMs = intent.getLongExtra("dur", 0L),
                posMs = intent.getLongExtra("pos", 0L),
                posTs = intent.getLongExtra("pos_ts", 0L),
                speed = intent.getFloatExtra("speed", 1f),
            )
        } else null
    }
}

/** Double-tap lock: the companion's accessibility service does the actual locking. */
fun lockScreenNow(ctx: Context) {
    if (!CompanionState.installed(ctx)) return
    ctx.getSharedPreferences("teddy", Context.MODE_PRIVATE)
        .edit().putLong("deliberate_lock", System.currentTimeMillis()).apply()
    runCatching {
        ctx.sendBroadcast(
            Intent("app.monolith.companion.LOCK")
                .setComponent(ComponentName(COMPANION_PKG, "$COMPANION_PKG.LockReceiver")),
            COMPANION_PERM,
        )
    }
}
