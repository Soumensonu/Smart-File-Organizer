package com.smartfileorganizer.feature.media

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.os.Build
import android.util.Rational
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.smartfileorganizer.core.utils.FileActionHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class VideoAspectMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    ZOOM("Zoom")
}

/**
 * Lightweight SharedPreferences store for saving and resuming video playback position per file path.
 */
object VideoPlaybackPreferences {
    private const val PREFS_NAME = "video_playback_prefs"

    fun getLastPosition(context: Context, filePath: String): Int {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(filePath, 0).coerceAtLeast(0)
    }

    fun savePosition(context: Context, filePath: String, positionMs: Int) {
        if (filePath.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putInt(filePath, positionMs.coerceAtLeast(0)).apply()
    }

    fun clearPosition(context: Context, filePath: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove(filePath).apply()
    }
}

private val VIDEO_SPEED_OPTIONS = listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f)

private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

internal fun formatMediaTimeMs(ms: Int): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

internal fun formatSeekDeltaMs(deltaMs: Int): String {
    val sign = if (deltaMs >= 0) "+" else "-"
    val totalSeconds = abs(deltaMs) / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return if (minutes > 0) {
        "${sign}${minutes}m ${seconds}s"
    } else {
        "${sign}${seconds}s"
    }
}

/**
 * Modern lightweight built-in Video Player powered by native Android `VideoView`/`MediaPlayer`.
 * Supports:
 * - Right-half vertical drag for Volume (`AudioManager`) with indicator overlay
 * - Left-half vertical drag for Brightness (`WindowManager.LayoutParams.screenBrightness`)
 * - Double-tap left/right to skip -10s / +10s with animated indicator
 * - Play/Pause, SeekBar, Playback Speed (0.5x–2x), Child/Touch Lock, Orientation & Aspect Ratio toggles
 * - Picture-in-Picture (PiP), Resume Playback from SharedPreferences, and Open Externally fallback
 */
@Composable
fun InAppVideoPlayerScreen(
    filePath: String,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val maxVolume = remember(audioManager) {
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    }
    val coroutineScope = rememberCoroutineScope()

    val fileName = remember(filePath) { File(filePath).name.ifBlank { "Video" } }
    val videoFile = remember(filePath) { File(filePath) }

    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }

    var isPrepared by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var durationMs by remember { mutableIntStateOf(0) }
    var currentPositionMs by remember { mutableIntStateOf(0) }
    var isSeekingByUser by remember { mutableStateOf(false) }
    var sliderDragPosition by remember { mutableFloatStateOf(0f) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var isLandscape by remember { mutableStateOf(false) }
    var aspectMode by remember { mutableStateOf(VideoAspectMode.FIT) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var showSpeedMenu by remember { mutableStateOf(false) }

    var videoNaturalWidth by remember { mutableIntStateOf(16) }
    var videoNaturalHeight by remember { mutableIntStateOf(9) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    // Gesture overlay indicators
    var brightnessLevel by remember {
        val current = activity?.window?.attributes?.screenBrightness ?: -1f
        mutableFloatStateOf(if (current in 0f..1f) current else 0.55f)
    }
    var volumeFraction by remember {
        val currVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        mutableFloatStateOf(currVol.toFloat() / maxVolume.toFloat())
    }
    var showBrightnessOverlay by remember { mutableStateOf(false) }
    var showVolumeOverlay by remember { mutableStateOf(false) }
    var doubleTapSeekBadge by remember { mutableStateOf<String?>(null) }
    var doubleTapBadgeToken by remember { mutableIntStateOf(0) }
    var isHorizontalSeeking by remember { mutableStateOf(false) }
    var horizontalSeekDeltaMs by remember { mutableIntStateOf(0) }
    var horizontalSeekTargetMs by remember { mutableIntStateOf(0) }

    val initialOrientation = remember { activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    val initialBrightness = remember { activity?.window?.attributes?.screenBrightness ?: -1f }

    fun applySpeed(speed: Float) {
        playbackSpeed = speed
        val mp = mediaPlayerRef ?: return
        runCatching {
            val params = PlaybackParams().setSpeed(speed)
            mp.playbackParams = params
            if (!isPlaying) {
                mp.pause()
            }
        }
    }

    fun seekBy(deltaMs: Int) {
        val vv = videoViewRef ?: return
        val target = (vv.currentPosition + deltaMs).coerceIn(0, durationMs.coerceAtLeast(0))
        vv.seekTo(target)
        currentPositionMs = target
        doubleTapSeekBadge = if (deltaMs < 0) "-10s" else "+10s"
        val token = ++doubleTapBadgeToken
        coroutineScope.launch {
            delay(700L)
            if (doubleTapBadgeToken == token) {
                doubleTapSeekBadge = null
            }
        }
    }

    fun togglePlayPause() {
        val vv = videoViewRef ?: return
        if (vv.isPlaying) {
            vv.pause()
            isPlaying = false
            VideoPlaybackPreferences.savePosition(context, filePath, vv.currentPosition)
        } else {
            vv.start()
            isPlaying = true
            applySpeed(playbackSpeed)
        }
    }

    fun toggleOrientation() {
        isLandscape = !isLandscape
        activity?.requestedOrientation = if (isLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }

    fun enterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
            val ratio = if (videoNaturalWidth > 0 && videoNaturalHeight > 0) {
                Rational(
                    videoNaturalWidth.coerceIn(1, 239),
                    videoNaturalHeight.coerceIn(1, 239)
                )
            } else {
                Rational(16, 9)
            }
            controlsVisible = false
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(ratio)
                    .build()
                activity.enterPictureInPictureMode(params)
            }
        }
    }

    val isInPip = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        activity?.isInPictureInPictureMode == true
    } else {
        false
    }

    BackHandler {
        videoViewRef?.let { vv ->
            if (isPrepared && vv.currentPosition > 0 && vv.currentPosition < durationMs - 2000) {
                VideoPlaybackPreferences.savePosition(context, filePath, vv.currentPosition)
            }
        }
        onBackClick()
    }

    // Periodically update timeline & persist resume position
    LaunchedEffect(isPrepared, isPlaying) {
        var tick = 0
        while (isPrepared) {
            val vv = videoViewRef
            if (vv != null && !isSeekingByUser) {
                currentPositionMs = runCatching { vv.currentPosition }.getOrDefault(currentPositionMs)
                isPlaying = runCatching { vv.isPlaying }.getOrDefault(isPlaying)
                tick++
                if (tick % 6 == 0 && currentPositionMs > 1000) {
                    VideoPlaybackPreferences.savePosition(context, filePath, currentPositionMs)
                }
            }
            delay(500L)
        }
    }

    // Auto-hide controls after 3.5s while playing
    LaunchedEffect(controlsVisible, isPlaying, isLocked, showSpeedMenu) {
        if (controlsVisible && isPlaying && !isLocked && !showSpeedMenu) {
            delay(3500L)
            controlsVisible = false
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current

    // Pause video cleanly on ON_PAUSE (unless in Picture-in-Picture mode) to save battery
    DisposableEffect(lifecycleOwner, isInPip) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                val currentlyInPip = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    activity?.isInPictureInPictureMode == true
                } else {
                    false
                }
                if (!currentlyInPip) {
                    videoViewRef?.let { vv ->
                        runCatching {
                            if (vv.isPlaying) {
                                val pos = vv.currentPosition
                                vv.pause()
                                isPlaying = false
                                if (pos > 1000 && durationMs > 0 && pos < durationMs - 2000) {
                                    VideoPlaybackPreferences.savePosition(context, filePath, pos)
                                }
                            }
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Restore orientation and window brightness and release native players on exit
    DisposableEffect(Unit) {
        onDispose {
            videoViewRef?.let { vv ->
                runCatching {
                    val pos = vv.currentPosition
                    if (pos > 1000 && durationMs > 0 && pos < durationMs - 2000) {
                        VideoPlaybackPreferences.savePosition(context, filePath, pos)
                    }
                    vv.stopPlayback()
                }
            }
            videoViewRef = null
            mediaPlayerRef = null
            activity?.requestedOrientation = initialOrientation
            activity?.window?.let { window ->
                val attrs = window.attributes
                attrs.screenBrightness = initialBrightness
                window.attributes = attrs
            }
        }
    }

    val (videoScaleX, videoScaleY) = remember(aspectMode, videoNaturalWidth, videoNaturalHeight, containerSize) {
        if (containerSize.width <= 0 || containerSize.height <= 0 || videoNaturalWidth <= 0 || videoNaturalHeight <= 0) {
            1f to 1f
        } else {
            val containerRatio = containerSize.width.toFloat() / containerSize.height.toFloat()
            val videoRatio = videoNaturalWidth.toFloat() / videoNaturalHeight.toFloat()
            when (aspectMode) {
                VideoAspectMode.FIT -> 1f to 1f
                VideoAspectMode.FILL -> {
                    if (videoRatio > containerRatio) {
                        (videoRatio / containerRatio) to 1f
                    } else {
                        1f to (containerRatio / videoRatio)
                    }
                }
                VideoAspectMode.ZOOM -> 1.35f to 1.35f
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { containerSize = it }
            .testTag("in_app_video_player_screen")
    ) {
        if (!videoFile.exists()) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Video file not found",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    onClick = onBackClick,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = "Go Back",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                    )
                }
            }
            return@Box
        }

        // Native VideoView inside AndroidView
        AndroidView(
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    setBackgroundColor(android.graphics.Color.BLACK)
                    val vv = VideoView(ctx).apply {
                        layoutParams = FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            Gravity.CENTER
                        )
                        setVideoURI(Uri.fromFile(videoFile))
                        setOnPreparedListener { mp ->
                            mediaPlayerRef = mp
                            videoNaturalWidth = mp.videoWidth.coerceAtLeast(1)
                            videoNaturalHeight = mp.videoHeight.coerceAtLeast(1)
                            durationMs = mp.duration.coerceAtLeast(0)
                            isPrepared = true

                            val savedPos = VideoPlaybackPreferences.getLastPosition(ctx, filePath)
                            if (savedPos in 1000..(durationMs - 2000).coerceAtLeast(1000)) {
                                seekTo(savedPos)
                                currentPositionMs = savedPos
                            }
                            start()
                            isPlaying = true
                            applySpeed(playbackSpeed)
                        }
                        setOnCompletionListener {
                            isPlaying = false
                            currentPositionMs = durationMs
                            VideoPlaybackPreferences.clearPosition(ctx, filePath)
                            controlsVisible = true
                        }
                        setOnErrorListener { _, _, _ ->
                            errorMessage = "Couldn't play this video format inside the app."
                            true
                        }
                    }
                    videoViewRef = vv
                    addView(vv)
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = videoScaleX
                    scaleY = videoScaleY
                }
        )

        // Gesture layer (Tap, Double-Tap -10/+10, axis-locked Horizontal Slide-to-Seek & Vertical Brightness/Volume)
        if (!isInPip) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isLocked, isPrepared, durationMs) {
                        detectTapGestures(
                            onTap = {
                                controlsVisible = !controlsVisible
                            },
                            onDoubleTap = { offset ->
                                if (!isLocked && isPrepared) {
                                    if (offset.x < size.width / 2f) {
                                        seekBy(-10_000)
                                    } else {
                                        seekBy(10_000)
                                    }
                                }
                            }
                        )
                    }
                    .pointerInput(isLocked, isPrepared, durationMs, maxVolume) {
                        if (!isLocked) {
                            val touchSlop = viewConfiguration.touchSlop
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val pointerId = down.id
                                val isLeftHalf = down.position.x < size.width / 2f
                                var totalDx = 0f
                                var totalDy = 0f
                                var lastPos = down.position

                                // 0 = undecided, 1 = horizontal seek, 2 = vertical brightness/volume
                                var lockedAxis = 0
                                var startSeekMs = 0
                                var completedCleanly = false

                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                        if (!change.pressed) {
                                            completedCleanly = true
                                            break
                                        }

                                        val stepX = change.position.x - lastPos.x
                                        val stepY = change.position.y - lastPos.y
                                        lastPos = change.position
                                        totalDx += stepX
                                        totalDy += stepY

                                        if (lockedAxis == 0) {
                                            if (abs(totalDx) > touchSlop || abs(totalDy) > touchSlop) {
                                                if (abs(totalDx) > abs(totalDy)) {
                                                    if (isPrepared && durationMs > 0) {
                                                        lockedAxis = 1
                                                        startSeekMs = runCatching {
                                                            videoViewRef?.currentPosition ?: currentPositionMs
                                                        }.getOrDefault(currentPositionMs)
                                                        isSeekingByUser = true
                                                        isHorizontalSeeking = true
                                                        horizontalSeekStartPreview(
                                                            totalDx = totalDx,
                                                            containerWidth = size.width,
                                                            startSeekMs = startSeekMs,
                                                            durationMs = durationMs
                                                        ).let { (targetMs, deltaMs) ->
                                                            horizontalSeekTargetMs = targetMs
                                                            horizontalSeekDeltaMs = deltaMs
                                                        }
                                                        showBrightnessOverlay = false
                                                        showVolumeOverlay = false
                                                        change.consume()
                                                    } else {
                                                        // Video not ready to seek; abort tracking horizontal drag
                                                        break
                                                    }
                                                } else {
                                                    lockedAxis = 2
                                                }
                                            }
                                        }

                                        if (lockedAxis == 1) {
                                            change.consume()
                                            val (targetMs, deltaMs) = horizontalSeekStartPreview(
                                                totalDx = totalDx,
                                                containerWidth = size.width,
                                                startSeekMs = startSeekMs,
                                                durationMs = durationMs
                                            )
                                            horizontalSeekTargetMs = targetMs
                                            horizontalSeekDeltaMs = deltaMs
                                        } else if (lockedAxis == 2) {
                                            change.consume()
                                            val delta = -stepY / size.height.coerceAtLeast(1)
                                            if (isLeftHalf) {
                                                val nextBrightness = (brightnessLevel + delta * 1.4f).coerceIn(0.05f, 1.0f)
                                                brightnessLevel = nextBrightness
                                                activity?.window?.let { window ->
                                                    val attrs = window.attributes
                                                    attrs.screenBrightness = nextBrightness
                                                    window.attributes = attrs
                                                }
                                                showBrightnessOverlay = true
                                                showVolumeOverlay = false
                                            } else {
                                                val nextVolFrac = (volumeFraction + delta * 1.4f).coerceIn(0f, 1f)
                                                volumeFraction = nextVolFrac
                                                val volIndex = (nextVolFrac * maxVolume).toInt().coerceIn(0, maxVolume)
                                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, volIndex, 0)
                                                showVolumeOverlay = true
                                                showBrightnessOverlay = false
                                            }
                                        }
                                    }
                                } finally {
                                    if (lockedAxis == 1) {
                                        if (completedCleanly) {
                                            val finalTarget = horizontalSeekTargetMs.coerceIn(0, durationMs.coerceAtLeast(0))
                                            videoViewRef?.seekTo(finalTarget)
                                            currentPositionMs = finalTarget
                                        }
                                        isHorizontalSeeking = false
                                        isSeekingByUser = false
                                    }
                                    showBrightnessOverlay = false
                                    showVolumeOverlay = false
                                }
                            }
                        }
                    }
            )
        }

        // Loading / Error States
        if (!isPrepared && errorMessage == null) {
            CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        errorMessage?.let { err ->
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.78f), RoundedCornerShape(18.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = err,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Surface(
                    onClick = { FileActionHelper.openFile(context, filePath) },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = "Open in External Player",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }

        // Brightness / Volume Gesture Overlays
        AnimatedVisibility(
            visible = showBrightnessOverlay,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 28.dp)
        ) {
            GestureMetricPill(
                icon = Icons.Default.BrightnessHigh,
                label = "${(brightnessLevel * 100).toInt()}%",
                fraction = brightnessLevel
            )
        }

        AnimatedVisibility(
            visible = showVolumeOverlay,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 28.dp)
        ) {
            GestureMetricPill(
                icon = Icons.AutoMirrored.Filled.VolumeUp,
                label = "${(volumeFraction * 100).toInt()}%",
                fraction = volumeFraction
            )
        }

        // Horizontal slide-to-seek center overlay
        AnimatedVisibility(
            visible = isHorizontalSeeking && !isInPip && !isLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            SlideToSeekOverlay(
                deltaMs = horizontalSeekDeltaMs,
                targetPositionMs = horizontalSeekTargetMs,
                durationMs = durationMs
            )
        }

        // Double-tap seek indicator
        AnimatedVisibility(
            visible = doubleTapSeekBadge != null && !isHorizontalSeeking,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.72f)
            ) {
                Text(
                    text = doubleTapSeekBadge.orEmpty(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                )
            }
        }

        // Child / Touch Lock floating unlock button
        if (!isInPip && isLocked && controlsVisible) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Black.copy(alpha = 0.72f),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 20.dp)
                    .testTag("video_unlock_button")
            ) {
                IconButton(onClick = { isLocked = false }) {
                    Icon(
                        imageVector = Icons.Default.LockOpen,
                        contentDescription = "Unlock Screen Controls",
                        tint = Color.White
                    )
                }
            }
        }

        // Full playback HUD overlay
        AnimatedVisibility(
            visible = !isInPip && controlsVisible && !isLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top gradient bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("video_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }

                    Text(
                        text = fileName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    // PiP button
                    IconButton(
                        onClick = { enterPip() },
                        modifier = Modifier.testTag("video_pip_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PictureInPictureAlt,
                            contentDescription = "Picture in Picture",
                            tint = Color.White
                        )
                    }

                    // Open in external player fallback
                    IconButton(
                        onClick = { FileActionHelper.openFile(context, filePath) },
                        modifier = Modifier.testTag("video_open_external_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open in External Player",
                            tint = Color.White
                        )
                    }
                }

                // Center Transport Controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { seekBy(-10_000) },
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.48f))
                            .testTag("video_rewind_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Replay10,
                            contentDescription = "Back 10 seconds",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    IconButton(
                        onClick = { togglePlayPause() },
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .testTag("video_play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(38.dp)
                        )
                    }

                    IconButton(
                        onClick = { seekBy(10_000) },
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.48f))
                            .testTag("video_forward_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Forward10,
                            contentDescription = "Forward 10 seconds",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                // Bottom Controls Bar (SeekBar + Time + Action Pills)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                            )
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val displayedPositionMs = when {
                            isHorizontalSeeking -> horizontalSeekTargetMs
                            isSeekingByUser -> sliderDragPosition.toInt()
                            else -> currentPositionMs
                        }
                        Text(
                            text = formatMediaTimeMs(displayedPositionMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Slider(
                            value = displayedPositionMs.toFloat(),
                            onValueChange = {
                                isSeekingByUser = true
                                sliderDragPosition = it
                            },
                            onValueChangeFinished = {
                                val seekToMs = sliderDragPosition.toInt()
                                videoViewRef?.seekTo(seekToMs)
                                currentPositionMs = seekToMs
                                isSeekingByUser = false
                            },
                            valueRange = 0f..durationMs.coerceAtLeast(1).toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("video_seek_bar")
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formatMediaTimeMs(durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Lock touch controls
                        VideoHudActionChip(
                            icon = Icons.Default.Lock,
                            label = "Lock",
                            testTag = "video_lock_button",
                            onClick = {
                                isLocked = true
                                controlsVisible = true
                            }
                        )

                        // Speed selector
                        Box {
                            VideoHudActionChip(
                                icon = Icons.Default.Speed,
                                label = "${playbackSpeed}x",
                                testTag = "video_speed_button",
                                onClick = { showSpeedMenu = true }
                            )
                            DropdownMenu(
                                expanded = showSpeedMenu,
                                onDismissRequest = { showSpeedMenu = false }
                            ) {
                                VIDEO_SPEED_OPTIONS.forEach { spd ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "${spd}x",
                                                fontWeight = if (spd == playbackSpeed) FontWeight.ExtraBold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            showSpeedMenu = false
                                            applySpeed(spd)
                                        }
                                    )
                                }
                            }
                        }

                        // Aspect ratio cycle (Fit / Fill / Zoom)
                        VideoHudActionChip(
                            icon = Icons.Default.AspectRatio,
                            label = aspectMode.label,
                            testTag = "video_aspect_button",
                            onClick = {
                                val all = VideoAspectMode.entries
                                aspectMode = all[(aspectMode.ordinal + 1) % all.size]
                            }
                        )

                        // Orientation toggle
                        VideoHudActionChip(
                            icon = Icons.Default.ScreenRotation,
                            label = if (isLandscape) "Portrait" else "Landscape",
                            testTag = "video_rotate_button",
                            onClick = { toggleOrientation() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GestureMetricPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    fraction: Float
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.Black.copy(alpha = 0.72f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
            LinearProgressIndicator(
                progress = { fraction.coerceIn(0f, 1f) },
                modifier = Modifier
                    .width(68.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.White.copy(alpha = 0.28f)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}

@Composable
private fun VideoHudActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.14f),
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun horizontalSeekStartPreview(
    totalDx: Float,
    containerWidth: Int,
    startSeekMs: Int,
    durationMs: Int
): Pair<Int, Int> {
    val maxSpanMs = durationMs.coerceIn(30_000, 120_000)
    val rawDeltaMs = ((totalDx / containerWidth.coerceAtLeast(1)) * maxSpanMs).roundToInt()
    val targetMs = (startSeekMs + rawDeltaMs).coerceIn(0, durationMs.coerceAtLeast(0))
    return targetMs to (targetMs - startSeekMs)
}

@Composable
private fun SlideToSeekOverlay(
    deltaMs: Int,
    targetPositionMs: Int,
    durationMs: Int
) {
    val isForward = deltaMs >= 0
    val progress = if (durationMs > 0) {
        (targetPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.Black.copy(alpha = 0.78f),
        modifier = Modifier.testTag("video_slide_seek_overlay")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isForward) Icons.Default.FastForward else Icons.Default.FastRewind,
                    contentDescription = if (isForward) "Seeking forward" else "Seeking backward",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
                Text(
                    text = formatSeekDeltaMs(deltaMs),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
            }

            Text(
                text = "${formatMediaTimeMs(targetPositionMs)} / ${formatMediaTimeMs(durationMs)}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.9f)
            )

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .width(148.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.White.copy(alpha = 0.25f)
            )
        }
    }
}

