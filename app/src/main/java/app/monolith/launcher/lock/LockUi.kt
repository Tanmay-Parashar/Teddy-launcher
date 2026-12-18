package app.monolith.launcher.lock

import app.monolith.launcher.*

import android.app.PendingIntent
import android.content.Context
import android.content.res.Configuration
import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.delay
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
fun LockScreen(
    userLandscape: Boolean,
    onUserLandscape: (Boolean) -> Unit,
    onOrientation: (Boolean) -> Unit,
    onUnlock: () -> Unit,
    onOpen: (PendingIntent?) -> Unit,
) {
    val ctx = LocalContext.current
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val battery = rememberBattery()
    val prefs = remember { ctx.getSharedPreferences("teddy", Context.MODE_PRIVATE) }
    var drag by remember { mutableFloatStateOf(0f) }
    val keepOnPref = prefs.getBoolean("lock_keepon", true)
    val media = CompanionState.media
    val playing = media?.playing == true
    var manualNow by remember { mutableStateOf(false) }
    LaunchedEffect(playing) { if (!playing) manualNow = false }
    val charging = keepOnPref && battery.charging
    val showNow = playing && (charging || manualNow)
    val wantLandscape = (keepOnPref && battery.charging) || userLandscape
    LaunchedEffect(wantLandscape) { onOrientation(wantLandscape) }
    val thresholdPx = with(LocalDensity.current) { 140.dp.toPx() }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { d -> drag = (drag + d).coerceAtMost(0f) },
                onDragStopped = { v ->
                    if (drag < -thresholdPx || v < -1500f) onUnlock()
                    drag = 0f
                },
            )
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = drag * 0.5f
                    alpha = (1f + drag / 900f).coerceIn(0.2f, 1f)
                }
        ) {
            LockClock(
                battery,
                stacked = !landscape,
                onRotate = { onUserLandscape(true) },
                onBack = { onUserLandscape(false) },
                track = if (showNow) media else null,
            )
        }
        if (playing && !charging) {
            val c = Cream
            val shape = RoundedCornerShape(50)
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 12.dp)
                    .size(44.dp)
                    .clip(shape)
                    .background(if (manualNow) c.copy(alpha = 0.22f) else Color.Transparent)
                    .border(1.dp, c.copy(alpha = if (manualNow) 0.9f else 0.45f), shape)
                    .clickable { manualNow = !manualNow },
                contentAlignment = Alignment.Center,
            ) {
                Text("\u266A", style = TextStyle(color = c, fontSize = 20.sp))
            }
        }
    }
}

internal val Cream = Color(0xFFFFF4E6)
private val Accent = Color(0xFFE61623)

private val CondensedBold = androidx.compose.ui.text.font.FontFamily(
    androidx.compose.ui.text.font.Font(R.font.barlow_condensed_bold, FontWeight.Bold)
)

@Composable
private fun LockClock(
    battery: Battery,
    stacked: Boolean,
    onRotate: () -> Unit,
    onBack: () -> Unit,
    track: NowPlaying?,
) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("teddy", Context.MODE_PRIVATE) }
    val hc = Cream
    val mc = Cream
    val keepOn = prefs.getBoolean("lock_keepon", true)

    var showSec by remember { mutableStateOf(false) }
    var tapTick by remember { mutableIntStateOf(0) }
    var now by remember { mutableStateOf(LocalDateTime.now()) }

    // Timers don't run while the phone sleeps, so refresh the moment the screen comes back.
    var wake by remember { mutableIntStateOf(0) }
    val owner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) wake++
        }
        owner.lifecycle.addObserver(obs)
        val rcv = object : android.content.BroadcastReceiver() {
            override fun onReceive(c: Context, i: android.content.Intent) { wake++ }
        }
        androidx.core.content.ContextCompat.registerReceiver(
            ctx,
            rcv,
            android.content.IntentFilter().apply {
                addAction(android.content.Intent.ACTION_SCREEN_ON)
                addAction(android.content.Intent.ACTION_TIME_TICK)
                addAction(android.content.Intent.ACTION_TIME_CHANGED)
                addAction(android.content.Intent.ACTION_TIMEZONE_CHANGED)
            },
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose {
            owner.lifecycle.removeObserver(obs)
            runCatching { ctx.unregisterReceiver(rcv) }
        }
    }
    LaunchedEffect(showSec, wake) {
        while (true) {
            now = LocalDateTime.now()
            val ms = System.currentTimeMillis()
            delay(if (showSec) 1_000L - (ms % 1_000L) + 5L else 60_000L - (ms % 60_000L) + 50L)
        }
    }
    LaunchedEffect(showSec, tapTick) {
        if (showSec) {
            delay(5_000L)
            showSec = false
        }
    }

    val awake = (keepOn && battery.charging) || track != null
    DisposableEffect(awake) {
        val w = ctx.findActivity()?.window
        if (awake && w != null) {
            w.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val level = prefs.getInt("lock_bright", 0)
            val b = when (level) { 1 -> 0.08f; 2 -> 0.3f; else -> -1f }
            if (b > 0f) {
                val lp = w.attributes
                lp.screenBrightness = b
                w.attributes = lp
            }
        }
        onDispose {
            if (w != null) {
                w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val lp = w.attributes
                lp.screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                w.attributes = lp
            }
        }
    }

    val cfg = LocalConfiguration.current
    val w = cfg.screenWidthDp.toFloat()
    val h = cfg.screenHeightDp.toFloat()
    val size by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (stacked) w * 0.42f else minOf(h * 0.55f, w * 0.22f),
        animationSpec = androidx.compose.animation.core.tween(450, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "size",
    )
    val digit = TextStyle(
        fontFamily = CondensedBold,
        fontWeight = FontWeight.Bold,
        fontSize = size.sp,
        lineHeight = size.sp,
        letterSpacing = (-2).sp,
        fontFeatureSettings = "tnum",
        color = hc,
    )
    // Slow float so no pixel holds the same edge for hours (OLED burn-in).
    val tr = androidx.compose.animation.core.rememberInfiniteTransition(label = "float")
    val fy by tr.animateFloat(
        -8f, 8f,
        androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(41_000, easing = androidx.compose.animation.core.LinearEasing),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "fy",
    )
    val fx by tr.animateFloat(
        -5f, 5f,
        androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(29_000, easing = androidx.compose.animation.core.LinearEasing),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "fx",
    )
    val floatMod = Modifier.graphicsLayer {
        translationX = fx.dp.toPx()
        translationY = fy.dp.toPx()
    }
    val tap = Modifier.clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
    ) {
        // Portrait: tapping the time rotates the lock screen to landscape. Landscape: tap shows seconds.
        if (stacked) onRotate() else {
            showSec = true
            tapTick++
        }
    }
    val dateText = now.format(DateTimeFormatter.ofPattern("EEE, MMM d")).uppercase()
    val unread = CompanionState.total
    val notifText = if (unread == 1) "1 NEW NOTIFICATION" else "$unread NEW NOTIFICATIONS"
    val small = TextStyle(color = Cream.copy(alpha = 0.85f), fontSize = 12.sp, letterSpacing = 3.sp)

    Box(Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(if (stacked) R.drawable.lock_bg else R.drawable.lock_land_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        BeamSweep(if (stacked) R.drawable.lock_beam else R.drawable.lock_land_beam)
        if (track != null) {
            Box(Modifier.fillMaxSize().background(Color(0xB0050810)))
            Box(Modifier.fillMaxSize().then(floatMod)) {
                NowPlayingView(track, now.format(DateTimeFormatter.ofPattern("HH:mm")), hc, stacked)
            }
        } else {
            val place = if (stacked) {
                Modifier.align(Alignment.TopCenter).padding(top = (h * 0.372f - size * 0.15f - 24f).dp)
            } else {
                Modifier.align(Alignment.CenterStart).padding(start = (w * 0.06f).dp)
            }
            Column(
                place.then(floatMod),
                horizontalAlignment = if (stacked) Alignment.CenterHorizontally else Alignment.Start,
            ) {
                Text(
                    dateText,
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onBack() }
                        .padding(vertical = 6.dp),
                    style = TextStyle(
                        color = Cream,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 3.sp,
                    ),
                )
                if (stacked) {
                    Text(
                        now.format(DateTimeFormatter.ofPattern("HH:mm")),
                        modifier = tap.offset(y = (-size * 0.24f).dp),
                        style = digit,
                    )
                } else {
                    Row(modifier = tap.offset(y = (-size * 0.24f).dp), verticalAlignment = Alignment.Bottom) {
                        Text(now.format(DateTimeFormatter.ofPattern("HH:mm")), style = digit)
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showSec,
                            enter = androidx.compose.animation.expandHorizontally() + androidx.compose.animation.fadeIn(),
                            exit = androidx.compose.animation.shrinkHorizontally() + androidx.compose.animation.fadeOut(),
                        ) {
                            val s = size * 0.3f
                            Text(
                                ":" + now.format(DateTimeFormatter.ofPattern("ss")),
                                modifier = Modifier.padding(bottom = (size * 0.12f).dp),
                                style = digit.copy(fontSize = s.sp, lineHeight = s.sp, color = Accent),
                            )
                        }
                    }
                }
            }
            if (stacked) {
                Image(
                    painter = painterResource(R.drawable.lock_cut),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        if (stacked) {
            if (unread > 0) {
                Text(
                    notifText,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 46.dp),
                    style = small.copy(fontSize = 11.sp),
                )
            }
        } else {
            Column(Modifier.align(Alignment.BottomStart).padding(start = (w * 0.06f).dp, bottom = 28.dp)) {
                if (battery.charging) Text("${battery.level}%  CHARGING", style = small.copy(fontSize = 13.sp))
                if (unread > 0) Text(notifText, style = small.copy(fontSize = 11.sp))
            }
        }
    }
}

/** Slow band of light sweeping through the spotlight beam; keeps the picture alive and spreads OLED wear. */
@Composable
private fun BeamSweep(res: Int) {
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "beam")
    val p by t.animateFloat(
        0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(14_000, easing = androidx.compose.animation.core.LinearEasing),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "p",
    )
    Image(
        painter = painterResource(res),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val cx = size.width * (-0.25f + 1.5f * p)
                val half = size.width * 0.38f
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color(0x00FFB27A), Color(0x55FFB27A), Color(0x00FFB27A)),
                        startX = cx - half,
                        endX = cx + half,
                    ),
                    blendMode = BlendMode.SrcIn,
                )
            },
    )
}

@Composable
private fun AnimatedArt(art: androidx.compose.ui.graphics.ImageBitmap?, dim: androidx.compose.ui.unit.Dp, ring: Color) {
    val tr = androidx.compose.animation.core.rememberInfiniteTransition(label = "art")
    val drift by tr.animateFloat(
        0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(9000, easing = androidx.compose.animation.core.LinearEasing),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "drift",
    )
    val r1 by tr.animateFloat(
        0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(3200, easing = androidx.compose.animation.core.LinearOutSlowInEasing),
        ),
        label = "r1",
    )
    val r2 by tr.animateFloat(
        0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(3200, easing = androidx.compose.animation.core.LinearOutSlowInEasing),
            initialStartOffset = androidx.compose.animation.core.StartOffset(1600),
        ),
        label = "r2",
    )
    val corner = dim * 0.14f
    Box(
        Modifier
            .size(dim)
            .drawBehind {
                for (p in floatArrayOf(r1, r2)) {
                    val grow = p * 0.2f * this.size.width
                    drawRoundRect(
                        color = ring.copy(alpha = 0.45f * (1f - p)),
                        topLeft = Offset(-grow, -grow),
                        size = Size(this.size.width + grow * 2, this.size.height + grow * 2),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(corner.toPx() + grow),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()),
                    )
                }
            }
            .clip(RoundedCornerShape(corner))
            .background(Color(0xFF1A1A1A)),
        contentAlignment = Alignment.Center,
    ) {
        if (art != null) {
            Image(
                bitmap = art,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    val s = 1.06f + 0.12f * drift
                    scaleX = s
                    scaleY = s
                    translationX = -size.width * 0.04f * drift
                    translationY = -size.height * 0.03f * drift
                },
            )
        } else {
            Text("\u266A", style = TextStyle(color = ring, fontSize = (dim.value * 0.4f).sp))
        }
    }
}

@Composable
private fun BoxScope.NowPlayingView(track: NowPlaying, time: String, hc: Color, stacked: Boolean) {
    val cfg = LocalConfiguration.current
    val w = cfg.screenWidthDp.toFloat()
    val h = cfg.screenHeightDp.toFloat()
    var tick by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            tick = android.os.SystemClock.elapsedRealtime()
            delay(1_000L)
        }
    }
    val frac = if (track.durMs > 0 && tick >= 0) (track.position().toFloat() / track.durMs).coerceIn(0f, 1f) else 0f
    val timeStyle = TextStyle(
        fontFamily = CondensedBold,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-1).sp,
        color = hc,
    )
    val title = @Composable {
        Text(
            track.title,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            style = TextStyle(color = Color(0xFFF2F2F2), fontSize = 22.sp, fontWeight = FontWeight.Medium),
        )
        if (track.artist.isNotBlank()) {
            Text(
                track.artist.uppercase(),
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                style = TextStyle(color = Color(0xFF9A9A9A), fontSize = 12.sp, letterSpacing = 2.sp),
            )
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(2.dp).background(Color.White.copy(alpha = 0.14f))) {
            Box(Modifier.fillMaxWidth(frac).height(2.dp).background(hc))
        }
    }
    if (stacked) {
        val art = minOf(w * 0.62f, h * 0.36f)
        Column(
            Modifier.align(Alignment.Center).padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedArt(track.art, art.dp, hc)
            Spacer(Modifier.height(28.dp))
            val ts = minOf(h * 0.11f, w * 0.3f)
            Text(time, style = timeStyle.copy(fontSize = ts.sp, lineHeight = ts.sp))
            Spacer(Modifier.height(10.dp))
            Column(Modifier.fillMaxWidth()) { title() }
        }
    } else {
        val art = minOf(h * 0.60f, w * 0.30f)
        Row(
            Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedArt(track.art, art.dp, hc)
            Spacer(Modifier.width(44.dp))
            Column(Modifier.width((w * 0.42f).dp)) {
                val ts = minOf(h * 0.26f, w * 0.13f)
                Text(time, style = timeStyle.copy(fontSize = ts.sp, lineHeight = ts.sp))
                Spacer(Modifier.height(8.dp))
                title()
            }
        }
    }
}
