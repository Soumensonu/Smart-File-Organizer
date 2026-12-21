package com.smartfileorganizer.feature.media

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.MediaMetadata
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.smartfileorganizer.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Repeat modes for the built-in native audio player.
 */
enum class AudioRepeatMode(val label: String) {
    OFF("Off"),
    ALL("All"),
    ONE("One");

    fun next(): AudioRepeatMode {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }
}

/**
 * Sleep timer presets for automatic audio playback stop.
 */
enum class SleepTimerOption(val label: String, val durationMinutes: Int) {
    OFF("Off", 0),
    MIN_15("15 min", 15),
    MIN_30("30 min", 30),
    MIN_60("60 min", 60)
}

/**
 * Extracted display metadata for an audio track.
 */
data class AudioTrackMetadata(
    val path: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Int = 0,
    val albumArt: Bitmap? = null
)

/**
 * Reactive playback snapshot shared between [AudioPlaybackService] and [InAppAudioPlayerScreen].
 */
data class AudioPlaybackState(
    val playlist: List<String> = emptyList(),
    val currentIndex: Int = 0,
    val currentTrack: AudioTrackMetadata? = null,
    val isPlaying: Boolean = false,
    val isPrepared: Boolean = false,
    val currentPositionMs: Int = 0,
    val durationMs: Int = 0,
    val isShuffleEnabled: Boolean = false,
    val repeatMode: AudioRepeatMode = AudioRepeatMode.OFF,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerOption: SleepTimerOption = SleepTimerOption.OFF,
    val sleepTimerRemainingSec: Int = 0,
    val errorMessage: String? = null
) {
    val currentFilePath: String?
        get() = playlist.getOrNull(currentIndex)
}

/**
 * Lightweight background foreground [Service] powered by native Android [MediaPlayer] and [MediaSession].
 * Publishes a lock-screen/shade media notification with Previous, Play/Pause, and Next actions.
 */
class AudioPlaybackService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var mediaSession: MediaSession? = null
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var metadataJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        activeService = this
        ensureNotificationChannel()
        setupMediaSession()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_PLAYLIST -> {
                val startIdx = _state.value.currentIndex
                loadAndPlayIndex(startIdx)
            }
            ACTION_PLAY_PAUSE -> togglePlayPauseInternal()
            ACTION_NEXT -> playNextInternal(userInitiated = true)
            ACTION_PREVIOUS -> playPreviousInternal()
            ACTION_STOP -> stopAndRelease()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        progressJob?.cancel()
        sleepTimerJob?.cancel()
        metadataJob?.cancel()
        releaseMediaPlayer()
        mediaSession?.release()
        mediaSession = null
        serviceScope.cancel()
        if (activeService === this) {
            activeService = null
        }
        super.onDestroy()
    }

    private fun setupMediaSession() {
        val session = MediaSession(this, "SmartFileOrganizerAudio").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    if (!_state.value.isPlaying) {
                        togglePlayPauseInternal()
                    }
                }

                override fun onPause() {
                    if (_state.value.isPlaying) {
                        togglePlayPauseInternal()
                    }
                }

                override fun onSkipToNext() {
                    playNextInternal(userInitiated = true)
                }

                override fun onSkipToPrevious() {
                    playPreviousInternal()
                }

                override fun onSeekTo(pos: Long) {
                    seekToInternal(pos.toInt())
                }

                override fun onStop() {
                    stopAndRelease()
                }
            })
            isActive = true
        }
        mediaSession = session
    }

    private fun loadAndPlayIndex(index: Int) {
        val list = _state.value.playlist
        if (list.isEmpty()) {
            stopAndRelease()
            return
        }
        val safeIndex = index.coerceIn(0, list.lastIndex)
        val path = list[safeIndex]
        val file = File(path)

        if (!file.exists()) {
            _state.update {
                it.copy(
                    currentIndex = safeIndex,
                    isPlaying = false,
                    isPrepared = false,
                    errorMessage = "Audio file not found."
                )
            }
            return
        }

        val fallbackTitle = file.nameWithoutExtension.ifBlank { file.name }
        _state.update {
            it.copy(
                currentIndex = safeIndex,
                currentTrack = AudioTrackMetadata(
                    path = path,
                    title = fallbackTitle,
                    artist = file.parentFile?.name ?: "Local Audio"
                ),
                isPrepared = false,
                isPlaying = false,
                currentPositionMs = 0,
                durationMs = 0,
                errorMessage = null
            )
        }

        // Load rich metadata & embedded album art asynchronously
        metadataJob?.cancel()
        metadataJob = serviceScope.launch {
            val extracted = extractMetadata(path)
            if (_state.value.currentFilePath == path) {
                _state.update { state ->
                    state.copy(
                        currentTrack = extracted,
                        durationMs = if (state.durationMs > 0) state.durationMs else extracted.durationMs
                    )
                }
                updateMediaSessionMetadataAndState()
                updateForegroundNotification()
            }
        }

        releaseMediaPlayer()
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(path)
                setOnPreparedListener { player ->
                    val dur = player.duration.coerceAtLeast(0)
                    _state.update {
                        it.copy(
                            isPrepared = true,
                            isPlaying = true,
                            durationMs = dur,
                            currentPositionMs = 0,
                            errorMessage = null
                        )
                    }
                    player.start()
                    applyPlaybackSpeedInternal(_state.value.playbackSpeed)
                    startProgressLoop()
                    updateMediaSessionMetadataAndState()
                    startAsForegroundWithNotification()
                }
                setOnCompletionListener {
                    handleTrackCompleted()
                }
                setOnErrorListener { _, _, _ ->
                    _state.update {
                        it.copy(
                            isPlaying = false,
                            isPrepared = false,
                            errorMessage = "Couldn't play this audio file."
                        )
                    }
                    updateMediaSessionMetadataAndState()
                    updateForegroundNotification()
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    isPlaying = false,
                    isPrepared = false,
                    errorMessage = "Couldn't open this audio file."
                )
            }
        }
    }

    private fun handleTrackCompleted() {
        val current = _state.value
        when (current.repeatMode) {
            AudioRepeatMode.ONE -> {
                mediaPlayer?.seekTo(0)
                mediaPlayer?.start()
                _state.update { it.copy(currentPositionMs = 0, isPlaying = true) }
                updateMediaSessionMetadataAndState()
                updateForegroundNotification()
            }
            AudioRepeatMode.ALL -> {
                playNextInternal(userInitiated = false)
            }
            AudioRepeatMode.OFF -> {
                if (current.isShuffleEnabled && current.playlist.size > 1) {
                    playNextInternal(userInitiated = false)
                } else if (current.currentIndex < current.playlist.lastIndex) {
                    loadAndPlayIndex(current.currentIndex + 1)
                } else {
                    _state.update { it.copy(isPlaying = false, currentPositionMs = it.durationMs) }
                    updateMediaSessionMetadataAndState()
                    updateForegroundNotification()
                    stopForeground(STOP_FOREGROUND_DETACH)
                }
            }
        }
    }

    private fun togglePlayPauseInternal() {
        val mp = mediaPlayer
        if (mp == null) {
            val idx = _state.value.currentIndex
            if (_state.value.playlist.isNotEmpty()) {
                loadAndPlayIndex(idx)
            }
            return
        }
        if (!_state.value.isPrepared) return

        val nowPlaying: Boolean
        if (mp.isPlaying) {
            mp.pause()
            nowPlaying = false
            _state.update { it.copy(isPlaying = false, currentPositionMs = mp.currentPosition.coerceAtLeast(0)) }
        } else {
            mp.start()
            applyPlaybackSpeedInternal(_state.value.playbackSpeed)
            nowPlaying = true
            _state.update { it.copy(isPlaying = true) }
            startProgressLoop()
        }
        updateMediaSessionMetadataAndState()
        if (nowPlaying) {
            startAsForegroundWithNotification()
        } else {
            updateForegroundNotification()
            stopForeground(STOP_FOREGROUND_DETACH)
        }
    }

    private fun playNextInternal(userInitiated: Boolean) {
        val current = _state.value
        if (current.playlist.isEmpty()) return

        val nextIndex = if (current.isShuffleEnabled && current.playlist.size > 1) {
            val candidates = current.playlist.indices.filter { it != current.currentIndex }
            candidates.random()
        } else if (current.currentIndex < current.playlist.lastIndex) {
            current.currentIndex + 1
        } else {
            if (current.repeatMode == AudioRepeatMode.ALL || userInitiated) 0 else current.currentIndex
        }
        loadAndPlayIndex(nextIndex)
    }

    private fun playPreviousInternal() {
        val current = _state.value
        if (current.playlist.isEmpty()) return

        // Restart current track if past 3 seconds
        val mp = mediaPlayer
        if (mp != null && current.isPrepared && mp.currentPosition > 3000) {
            seekToInternal(0)
            return
        }

        val prevIndex = if (current.currentIndex > 0) {
            current.currentIndex - 1
        } else {
            current.playlist.lastIndex
        }
        loadAndPlayIndex(prevIndex)
    }

    private fun seekToInternal(positionMs: Int) {
        val mp = mediaPlayer ?: return
        if (!_state.value.isPrepared) return
        val clamped = positionMs.coerceIn(0, _state.value.durationMs.coerceAtLeast(0))
        runCatching { mp.seekTo(clamped) }
        _state.update { it.copy(currentPositionMs = clamped) }
        updateMediaSessionMetadataAndState()
    }

    private fun applyPlaybackSpeedInternal(speed: Float) {
        _state.update { it.copy(playbackSpeed = speed) }
        val mp = mediaPlayer ?: return
        if (!_state.value.isPrepared) return
        runCatching {
            val wasPlaying = mp.isPlaying
            mp.playbackParams = PlaybackParams().setSpeed(speed)
            if (!wasPlaying) {
                mp.pause()
            }
        }
        updateMediaSessionMetadataAndState()
    }

    private fun setSleepTimerInternal(option: SleepTimerOption) {
        sleepTimerJob?.cancel()
        if (option == SleepTimerOption.OFF) {
            _state.update {
                it.copy(
                    sleepTimerOption = SleepTimerOption.OFF,
                    sleepTimerRemainingSec = 0
                )
            }
            return
        }

        val totalSeconds = option.durationMinutes * 60
        _state.update {
            it.copy(
                sleepTimerOption = option,
                sleepTimerRemainingSec = totalSeconds
            )
        }
        sleepTimerJob = serviceScope.launch {
            var remaining = totalSeconds
            while (remaining > 0) {
                delay(1000L)
                remaining--
                _state.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            // Pause gracefully when sleep timer ends
            if (_state.value.isPlaying) {
                togglePlayPauseInternal()
            }
            _state.update {
                it.copy(
                    sleepTimerOption = SleepTimerOption.OFF,
                    sleepTimerRemainingSec = 0
                )
            }
        }
    }

    private fun stopAndRelease() {
        progressJob?.cancel()
        sleepTimerJob?.cancel()
        releaseMediaPlayer()
        _state.update {
            it.copy(
                isPlaying = false,
                isPrepared = false,
                currentPositionMs = 0,
                sleepTimerOption = SleepTimerOption.OFF,
                sleepTimerRemainingSec = 0
            )
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun releaseMediaPlayer() {
        mediaPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.reset()
                mp.release()
            }
        }
        mediaPlayer = null
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = serviceScope.launch {
            while (_state.value.isPlaying) {
                val mp = mediaPlayer
                if (mp != null && _state.value.isPrepared) {
                    val pos = runCatching { mp.currentPosition }.getOrDefault(_state.value.currentPositionMs)
                    val dur = runCatching { mp.duration }.getOrDefault(_state.value.durationMs)
                    _state.update {
                        it.copy(
                            currentPositionMs = pos.coerceAtLeast(0),
                            durationMs = dur.coerceAtLeast(it.durationMs)
                        )
                    }
                }
                delay(400L)
            }
        }
    }

    private fun updateMediaSessionMetadataAndState() {
        val session = mediaSession ?: return
        val s = _state.value
        val track = s.currentTrack

        val metaBuilder = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, track?.title ?: "Audio Track")
            .putString(MediaMetadata.METADATA_KEY_ARTIST, track?.artist ?: "Local Audio")
            .putLong(MediaMetadata.METADATA_KEY_DURATION, s.durationMs.toLong())
        track?.albumArt?.let { art ->
            metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art)
        }
        session.setMetadata(metaBuilder.build())

        val playbackStateValue = if (s.isPlaying) {
            PlaybackState.STATE_PLAYING
        } else {
            PlaybackState.STATE_PAUSED
        }
        val stateObj = PlaybackState.Builder()
            .setActions(
                PlaybackState.ACTION_PLAY or
                    PlaybackState.ACTION_PAUSE or
                    PlaybackState.ACTION_PLAY_PAUSE or
                    PlaybackState.ACTION_SKIP_TO_NEXT or
                    PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                    PlaybackState.ACTION_SEEK_TO or
                    PlaybackState.ACTION_STOP
            )
            .setState(playbackStateValue, s.currentPositionMs.toLong(), s.playbackSpeed)
            .build()
        session.setPlaybackState(stateObj)
    }

    private fun startAsForegroundWithNotification() {
        val notification = buildNotification()
        runCatching {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateForegroundNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val s = _state.value
        val track = s.currentTrack

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentPending = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevIntent = servicePendingIntent(ACTION_PREVIOUS, 101)
        val playPauseIntent = servicePendingIntent(ACTION_PLAY_PAUSE, 102)
        val nextIntent = servicePendingIntent(ACTION_NEXT, 103)
        val stopDeleteIntent = servicePendingIntent(ACTION_STOP, 104)

        val playPauseIcon = if (s.isPlaying) {
            android.R.drawable.ic_media_pause
        } else {
            android.R.drawable.ic_media_play
        }
        val playPauseTitle = if (s.isPlaying) "Pause" else "Play"

        val prevActionIcon = android.graphics.drawable.Icon.createWithResource(
            this,
            android.R.drawable.ic_media_previous
        )
        val playPauseActionIcon = android.graphics.drawable.Icon.createWithResource(
            this,
            playPauseIcon
        )
        val nextActionIcon = android.graphics.drawable.Icon.createWithResource(
            this,
            android.R.drawable.ic_media_next
        )

        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(track?.title ?: "Playing Audio")
            .setContentText(track?.artist ?: "Smart File Organizer")
            .setContentIntent(contentPending)
            .setDeleteIntent(stopDeleteIntent)
            .setOngoing(s.isPlaying)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(
                Notification.Action.Builder(
                    prevActionIcon,
                    "Previous",
                    prevIntent
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    playPauseActionIcon,
                    playPauseTitle,
                    playPauseIntent
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    nextActionIcon,
                    "Next",
                    nextIntent
                ).build()
            )

        track?.albumArt?.let { art ->
            builder.setLargeIcon(art)
        }

        val mediaStyle = Notification.MediaStyle()
            .setMediaSession(mediaSession?.sessionToken)
            .setShowActionsInCompactView(0, 1, 2)
        builder.style = mediaStyle

        return builder.build()
    }

    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, AudioPlaybackService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = nm.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Audio Playback",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Controls for audio playing inside Smart File Organizer"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    companion object {
        private const val CHANNEL_ID = "audio_playback_channel"
        private const val NOTIFICATION_ID = 4401

        const val ACTION_START_PLAYLIST = "com.smartfileorganizer.audio.START_PLAYLIST"
        const val ACTION_PLAY_PAUSE = "com.smartfileorganizer.audio.PLAY_PAUSE"
        const val ACTION_NEXT = "com.smartfileorganizer.audio.NEXT"
        const val ACTION_PREVIOUS = "com.smartfileorganizer.audio.PREVIOUS"
        const val ACTION_STOP = "com.smartfileorganizer.audio.STOP"

        private val _state = MutableStateFlow(AudioPlaybackState())
        val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

        @Volatile
        private var activeService: AudioPlaybackService? = null

        /**
         * Prepares and starts playing [trackPaths] starting at [startPath] inside [AudioPlaybackService].
         */
        fun playPlaylist(context: Context, trackPaths: List<String>, startPath: String) {
            val effectiveList = if (trackPaths.isNotEmpty()) trackPaths else listOf(startPath)
            val startIdx = effectiveList.indexOfFirst { it == startPath }.takeIf { it >= 0 } ?: 0

            val alreadyPlayingSame = _state.value.currentFilePath == startPath &&
                _state.value.isPrepared &&
                activeService != null
            if (alreadyPlayingSame) {
                return
            }

            _state.update {
                it.copy(
                    playlist = effectiveList,
                    currentIndex = startIdx,
                    errorMessage = null
                )
            }

            val intent = Intent(context.applicationContext, AudioPlaybackService::class.java).apply {
                action = ACTION_START_PLAYLIST
            }
            ContextCompat.startForegroundService(context.applicationContext, intent)
        }

        fun playTrackAt(index: Int) {
            activeService?.loadAndPlayIndex(index)
        }

        fun togglePlayPause() {
            activeService?.togglePlayPauseInternal()
        }

        fun playNext() {
            activeService?.playNextInternal(userInitiated = true)
        }

        fun playPrevious() {
            activeService?.playPreviousInternal()
        }

        fun seekTo(positionMs: Int) {
            activeService?.seekToInternal(positionMs)
        }

        fun toggleShuffle() {
            _state.update { it.copy(isShuffleEnabled = !it.isShuffleEnabled) }
        }

        fun cycleRepeatMode() {
            _state.update { it.copy(repeatMode = it.repeatMode.next()) }
        }

        fun setPlaybackSpeed(speed: Float) {
            val service = activeService
            if (service != null) {
                service.applyPlaybackSpeedInternal(speed)
            } else {
                _state.update { it.copy(playbackSpeed = speed) }
            }
        }

        fun setSleepTimer(option: SleepTimerOption) {
            activeService?.setSleepTimerInternal(option)
        }

        fun stopPlayback() {
            activeService?.stopAndRelease()
        }

        /**
         * Extracts title, artist, album, duration, and embedded album art using native [MediaMetadataRetriever].
         */
        suspend fun extractMetadata(filePath: String): AudioTrackMetadata = withContext(Dispatchers.IO) {
            currentCoroutineContext().ensureActive()
            val file = File(filePath)
            val fallbackTitle = file.nameWithoutExtension.ifBlank { file.name }
            val fallbackArtist = file.parentFile?.name?.ifBlank { "Local Audio" } ?: "Local Audio"

            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(filePath)
                val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackTitle
                val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackArtist
                val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                    ?.trim().orEmpty()
                val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toIntOrNull()?.coerceAtLeast(0) ?: 0
                val artBytes = runCatching { retriever.embeddedPicture }.getOrNull()
                val artBitmap = if (artBytes != null && artBytes.isNotEmpty()) {
                    BitmapFactory.decodeByteArray(artBytes, 0, artBytes.size)
                } else {
                    null
                }
                AudioTrackMetadata(
                    path = filePath,
                    title = title,
                    artist = artist,
                    album = album,
                    durationMs = dur,
                    albumArt = artBitmap
                )
            } catch (e: Exception) {
                AudioTrackMetadata(
                    path = filePath,
                    title = fallbackTitle,
                    artist = fallbackArtist
                )
            } finally {
                runCatching { retriever.release() }
            }
        }

        /**
         * Formats remaining sleep timer seconds into `MM:SS`.
         */
        fun formatRemainingTimer(seconds: Int): String {
            val clamped = seconds.coerceAtLeast(0)
            val mins = clamped / 60
            val secs = clamped % 60
            return String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
        }
    }
}
