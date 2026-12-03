package app.monolith.companion

import android.app.Notification
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.io.ByteArrayOutputStream

const val LAUNCHER_PKG = "app.monolith.launcher"
const val PERM = "app.monolith.launcher.permission.COMPANION"
const val ACTION_STATE = "app.monolith.companion.STATE"

class CompanionListener : NotificationListenerService() {

    companion object {
        @Volatile
        var instance: CompanionListener? = null
    }

    private val handler = Handler(Looper.getMainLooper())
    private var msm: MediaSessionManager? = null
    private var hooked: List<MediaController> = emptyList()
    private val me by lazy { ComponentName(this, CompanionListener::class.java) }

    private val publishRunnable = Runnable { publishNow() }

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = publishSoon()
        override fun onMetadataChanged(metadata: MediaMetadata?) = publishSoon()
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        hook(list ?: emptyList())
        publishSoon()
    }

    override fun onListenerConnected() {
        instance = this
        msm = getSystemService(MediaSessionManager::class.java)
        runCatching {
            msm?.addOnActiveSessionsChangedListener(sessionsListener, me, handler)
            hook(msm?.getActiveSessions(me) ?: emptyList())
        }
        publishNow()
    }

    override fun onListenerDisconnected() {
        instance = null
        runCatching { msm?.removeOnActiveSessionsChangedListener(sessionsListener) }
        hook(emptyList())
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) = publishSoon()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = publishSoon()

    private fun hook(list: List<MediaController>) {
        hooked.forEach { runCatching { it.unregisterCallback(callback) } }
        hooked = list
        list.forEach { runCatching { it.registerCallback(callback, handler) } }
    }

    private fun publishSoon() {
        handler.removeCallbacks(publishRunnable)
        handler.postDelayed(publishRunnable, 150L)
    }

    fun publishNow() {
        val counts = LinkedHashMap<String, Int>()
        var total = 0
        val active = runCatching { activeNotifications }.getOrNull() ?: emptyArray()
        val ranking = Ranking()
        val rm = runCatching { currentRanking }.getOrNull()
        for (sbn in active) {
            val n = sbn.notification
            if (sbn.packageName == packageName || sbn.packageName == LAUNCHER_PKG) continue
            if (sbn.isOngoing) continue
            if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) continue
            if (n.flags and Notification.FLAG_FOREGROUND_SERVICE != 0) continue
            if (n.category == Notification.CATEGORY_TRANSPORT) continue
            if (rm != null && rm.getRanking(sbn.key, ranking) && ranking.importance <= android.app.NotificationManager.IMPORTANCE_MIN) continue
            counts[sbn.packageName] = (counts[sbn.packageName] ?: 0) + 1
            total++
        }

        val i = Intent(ACTION_STATE)
            .setComponent(ComponentName(LAUNCHER_PKG, "$LAUNCHER_PKG.CompanionReceiver"))
            .putExtra("total", total)
            .putExtra("pkgs", counts.keys.toTypedArray())
            .putExtra("counts", counts.values.toIntArray())

        val c = pickController()
        if (c != null) {
            val md = c.metadata
            val st = c.playbackState
            val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: ""
            val artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: ""
            val art = md?.let { artFrom(it) } ?: largeIconFor(c.packageName, active)
            i.putExtra("has_media", true)
                .putExtra("playing", st?.state == PlaybackState.STATE_PLAYING)
                .putExtra("media_pkg", c.packageName)
                .putExtra("title", title)
                .putExtra("artist", artist)
                .putExtra("dur", md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L)
                .putExtra("pos", st?.position ?: 0L)
                .putExtra("pos_ts", st?.lastPositionUpdateTime ?: 0L)
                .putExtra("speed", st?.playbackSpeed ?: 1f)
            if (art != null) i.putExtra("art", encode(art))
        } else {
            i.putExtra("has_media", false)
        }
        runCatching { sendBroadcast(i, PERM) }
    }

    private fun pickController(): MediaController? {
        val list = runCatching { msm?.getActiveSessions(me) }.getOrNull() ?: return null
        return list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: list.firstOrNull { it.metadata != null }
    }

    private fun artFrom(md: MediaMetadata): Bitmap? =
        md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)

    /** Fallback: the large icon of that app's media notification usually is the cover. */
    private fun largeIconFor(pkg: String, active: Array<StatusBarNotification>): Bitmap? {
        for (sbn in active) {
            if (sbn.packageName != pkg) continue
            val n = sbn.notification
            val b = runCatching {
                n.getLargeIcon()?.loadDrawable(this)?.let { toBitmap(it) }
            }.getOrNull() ?: (n.extras.getParcelable<Bitmap>(Notification.EXTRA_LARGE_ICON))
            if (b != null) return b
        }
        return null
    }

    private fun toBitmap(d: Drawable): Bitmap {
        if (d is BitmapDrawable && d.bitmap != null) return d.bitmap
        val w = d.intrinsicWidth.coerceAtLeast(1)
        val h = d.intrinsicHeight.coerceAtLeast(1)
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, w, h)
        d.draw(Canvas(b))
        return b
    }

    /** Keep the broadcast small: 320px JPEG is plenty for the lock screen. */
    private fun encode(src: Bitmap): ByteArray {
        val max = 320
        val s = minOf(1f, max.toFloat() / maxOf(src.width, src.height))
        val bmp = if (s < 1f) Bitmap.createScaledBitmap(
            src, (src.width * s).toInt().coerceAtLeast(1), (src.height * s).toInt().coerceAtLeast(1), true
        ) else src
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
        return out.toByteArray()
    }
}
