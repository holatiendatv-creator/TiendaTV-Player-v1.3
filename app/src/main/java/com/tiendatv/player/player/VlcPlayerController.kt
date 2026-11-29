package com.tiendatv.player.player

import android.content.Context
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.PowerManager
import com.tiendatv.player.config.AppConfig
import com.tiendatv.player.data.local.AppLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout
import java.util.Locale

/**
 * Production-tuned native libVLC (C/FFmpeg) player engine for Firestick & Android TV:
 * - Native C TCP reconnection (--http-reconnect + --http-continuous) & deep network caching
 * - Explicit High-Perf WifiLock + Partial WakeLock so Firestick Wi-Fi never sleeps mid-stream
 * - Native Android AudioTrack output (no OpenSL ES underruns) + HW MediaCodec decoding
 * - Surface-ready startup guard (never starts video before VLCVideoLayout is attached)
 * - Full Audio & Subtitle track switching, auto ES/EN selection, resume, and auto-next episode
 */
class VlcPlayerController(
    context: Context,
    private val scope: CoroutineScope,
    private val bufferPreset: BufferPreset,
    private val preferSoftwareDecoder: Boolean,
    private val preferredLanguage: AppLanguage,
    initialAspectMode: VideoAspectMode,
    private val isLiveMode: Boolean = false,
    private val onProgressPersist: (positionMs: Long, durationMs: Long) -> Unit
) : VideoPlayerEngine {

    companion object {
        @Volatile
        private var activeController: VlcPlayerController? = null

        @Synchronized
        fun releaseAnyActive() {
            activeController?.release()
            activeController = null
        }
    }

    private val _uiState = MutableStateFlow(
        PlayerUiState(
            aspectMode = initialAspectMode,
            maxReconnectAttempts = AppConfig.MAX_PLAYER_RETRIES
        )
    )
    override val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val libVlc: LibVLC
    private val mediaPlayer: MediaPlayer
    private var wifiLock: WifiManager.WifiLock? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private var currentRequest: PlaybackRequest? = null
    private var pendingPlayRequest: PlaybackRequest? = null
    private var attachedLayout: VLCVideoLayout? = null
    private var pendingSeekMs: Long = 0L
    private var retryCount = 0
    private var retryJob: Job? = null
    private var tickerJob: Job? = null
    private var lastSavedAtMs = 0L
    private var appliedAutoAudioForCurrentItem = false

    @Volatile
    private var isReleased = false

    @Volatile
    private var hudVisible = true

    private val networkCacheMs: Int = if (isLiveMode) {
        3_500
    } else {
        when (bufferPreset) {
            BufferPreset.LOW -> 4_000
            BufferPreset.BALANCED -> 8_000
            BufferPreset.HIGH -> 12_000
            BufferPreset.MAX -> 20_000
        }
    }

    init {
        TiendaPlayerController.releaseAnyActive()
        synchronized(Companion) {
            activeController?.takeIf { it !== this }?.release()
            activeController = this
        }

        val appCtx = context.applicationContext
        runCatching {
            val wm = appCtx.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            @Suppress("DEPRECATION")
            wifiLock = wm?.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "TiendaTV:VlcWifi")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }
        runCatching {
            val pm = appCtx.getSystemService(Context.POWER_SERVICE) as? PowerManager
            wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TiendaTV:VlcWake")?.apply {
                setReferenceCounted(false)
                acquire(6 * 60 * 60 * 1000L)
            }
        }

        val options = ArrayList<String>().apply {
            add("--http-reconnect")
            add("--http-continuous")
            add("--network-caching=$networkCacheMs")
            add("--live-caching=3500")
            add("--file-caching=3000")
            add("--sout-mux-caching=3000")
            add("--drop-late-frames")
            add("--skip-frames")
            add("--http-user-agent=${AppConfig.STREAM_USER_AGENT}")
            add("--aout=android_audiotrack")
            add("--audio-time-stretch")
            if (preferSoftwareDecoder) {
                add("--avcodec-hw=none")
            }
        }

        libVlc = LibVLC(appCtx, options)
        mediaPlayer = MediaPlayer(libVlc)
        applyScaleType(initialAspectMode)

        mediaPlayer.setEventListener { event ->
            if (isReleased) return@setEventListener
            when (event.type) {
                MediaPlayer.Event.Buffering -> {
                    val pct = event.buffering
                    _uiState.update { it.copy(isBuffering = pct < 98.0f) }
                }
                MediaPlayer.Event.TimeChanged -> {
                    if (_uiState.value.isBuffering) {
                        _uiState.update { it.copy(isBuffering = false) }
                    }
                }
                MediaPlayer.Event.Playing -> {
                    retryCount = 0
                    retryJob?.cancel()
                    if (pendingSeekMs > 5_000L && currentRequest?.isLive != true) {
                        val seekTarget = pendingSeekMs
                        pendingSeekMs = 0L
                        scope.launch(Dispatchers.Main) {
                            if (!isReleased) {
                                runCatching { mediaPlayer.time = seekTarget }
                            }
                        }
                    }
                    _uiState.update {
                        it.copy(
                            isPlaying = true,
                            isBuffering = false,
                            isEnded = false,
                            isReconnecting = false,
                            reconnectAttempt = 0,
                            errorMessage = null,
                            durationMs = mediaPlayer.length.coerceAtLeast(0L)
                        )
                    }
                    scope.launch(Dispatchers.Main) {
                        delay(350L)
                        if (!isReleased) {
                            if (!appliedAutoAudioForCurrentItem) {
                                applyAutoAudioPreference()
                            }
                            refreshTracks()
                        }
                    }
                }
                MediaPlayer.Event.Paused -> {
                    _uiState.update { it.copy(isPlaying = false) }
                }
                MediaPlayer.Event.Stopped -> {
                    _uiState.update { it.copy(isPlaying = false) }
                }
                MediaPlayer.Event.EndReached -> {
                    val req = currentRequest
                    if (req != null && req.isLive) {
                        scheduleReconnect("Stream ended unexpectedly")
                    } else {
                        _uiState.update {
                            it.copy(isBuffering = false, isPlaying = false, isEnded = true)
                        }
                        persistProgressNow()
                    }
                }
                MediaPlayer.Event.EncounteredError -> {
                    scheduleReconnect("VLC playback error")
                }
                MediaPlayer.Event.ESAdded, MediaPlayer.Event.ESSelected -> {
                    scope.launch(Dispatchers.Main) {
                        if (!isReleased) {
                            if (!appliedAutoAudioForCurrentItem) {
                                applyAutoAudioPreference()
                            }
                            refreshTracks()
                        }
                    }
                }
                MediaPlayer.Event.Vout -> {
                    scope.launch(Dispatchers.Main) {
                        if (!isReleased) {
                            updateVideoQualityBadge()
                        }
                    }
                }
            }
        }

        startPositionTicker()
    }

    fun attachLayout(layout: VLCVideoLayout) {
        if (isReleased) return
        if (attachedLayout === layout) return
        runCatching {
            if (attachedLayout != null) {
                mediaPlayer.detachViews()
            }
            attachedLayout = layout
            mediaPlayer.attachViews(layout, null, true, false)
            applyScaleType(_uiState.value.aspectMode)
        }
        val queued = pendingPlayRequest
        if (queued != null) {
            pendingPlayRequest = null
            playNow(queued)
        }
    }

    fun detachLayout() {
        if (isReleased) return
        runCatching {
            if (attachedLayout != null) {
                mediaPlayer.detachViews()
                attachedLayout = null
            }
        }
    }

    private fun applyScaleType(mode: VideoAspectMode) {
        if (isReleased) return
        val scale = when (mode) {
            VideoAspectMode.FIT -> MediaPlayer.ScaleType.SURFACE_BEST_FIT
            VideoAspectMode.ZOOM -> MediaPlayer.ScaleType.SURFACE_FIT_SCREEN
            VideoAspectMode.FILL -> MediaPlayer.ScaleType.SURFACE_FILL
            VideoAspectMode.FIXED_WIDTH -> MediaPlayer.ScaleType.SURFACE_16_9
        }
        runCatching { mediaPlayer.videoScale = scale }
    }

    private fun updateVideoQualityBadge() {
        val vTrack = runCatching { mediaPlayer.currentVideoTrack }.getOrNull() ?: return
        val h = vTrack.height
        if (h > 0) {
            val badge = when {
                h >= 2160 -> "4K UHD"
                h >= 1080 -> "1080p HD"
                h >= 720 -> "720p HD"
                else -> "${h}p"
            }
            _uiState.update { it.copy(videoInfoBadge = badge) }
        }
    }

    private fun applyAutoAudioPreference() {
        if (isReleased) return
        val tracks = runCatching { mediaPlayer.audioTracks }.getOrNull() ?: return
        val valid = tracks.filter { it.id >= 0 }
        if (valid.isEmpty()) return

        appliedAutoAudioForCurrentItem = true
        val keywords = when (preferredLanguage) {
            AppLanguage.EN -> listOf("en", "eng", "english", "inglés", "ingles", "usa", "original")
            AppLanguage.ES -> listOf("es", "spa", "español", "espanol", "latino", "lat", "castellano", "spanish")
        }
        val currentId = runCatching { mediaPlayer.audioTrack }.getOrDefault(-1)
        val match = valid.firstOrNull { tr ->
            val name = (tr.name ?: "").lowercase(Locale.ROOT)
            keywords.any { kw -> name.contains(kw) }
        }
        if (match != null && match.id != currentId) {
            runCatching { mediaPlayer.setAudioTrack(match.id) }
        }
    }

    private fun refreshTracks() {
        if (isReleased) return
        val currentAudio = runCatching { mediaPlayer.audioTrack }.getOrDefault(-1)
        val currentSpu = runCatching { mediaPlayer.spuTrack }.getOrDefault(-1)

        val audioList = runCatching { mediaPlayer.audioTracks }.getOrNull()
            ?.filter { it.id >= 0 }
            ?.mapIndexed { idx, tr ->
                val rawLabel = tr.name?.takeIf { it.isNotBlank() } ?: "Track ${idx + 1}"
                TrackOption(
                    id = "vlc_a_${tr.id}",
                    label = rawLabel,
                    language = "",
                    isSelected = tr.id == currentAudio,
                    trackGroup = null,
                    trackIndex = idx,
                    vlcTrackId = tr.id
                )
            }
            .orEmpty()

        val subList = runCatching { mediaPlayer.spuTracks }.getOrNull()
            ?.filter { it.id >= 0 }
            ?.mapIndexed { idx, tr ->
                val rawLabel = tr.name?.takeIf { it.isNotBlank() } ?: "Sub ${idx + 1}"
                TrackOption(
                    id = "vlc_s_${tr.id}",
                    label = rawLabel,
                    language = "",
                    isSelected = tr.id == currentSpu,
                    trackGroup = null,
                    trackIndex = idx,
                    vlcTrackId = tr.id
                )
            }
            .orEmpty()

        _uiState.update { it.copy(audioTracks = audioList, subtitleTracks = subList) }
    }

    override fun play(request: PlaybackRequest) {
        if (isReleased) return
        if (attachedLayout == null) {
            pendingPlayRequest = request
            currentRequest = request
            _uiState.update {
                it.copy(
                    isBuffering = true,
                    isEnded = false,
                    isReconnecting = false,
                    reconnectAttempt = 0,
                    errorMessage = null,
                    videoInfoBadge = ""
                )
            }
            return
        }
        playNow(request)
    }

    private fun playNow(request: PlaybackRequest) {
        if (isReleased) return
        currentRequest = request
        pendingPlayRequest = null
        retryCount = 0
        appliedAutoAudioForCurrentItem = false
        pendingSeekMs = if (!request.isLive && request.resumePositionMs > 5_000L) request.resumePositionMs else 0L
        retryJob?.cancel()

        runCatching { mediaPlayer.stop() }

        _uiState.update {
            it.copy(
                isBuffering = true,
                isEnded = false,
                isReconnecting = false,
                reconnectAttempt = 0,
                errorMessage = null,
                videoInfoBadge = ""
            )
        }

        startMediaUri(request.streamUrl)
    }

    private fun startMediaUri(url: String) {
        if (isReleased) return
        runCatching {
            val media = Media(libVlc, Uri.parse(url))
            media.setHWDecoderEnabled(!preferSoftwareDecoder, false)
            media.addOption(":network-caching=$networkCacheMs")
            media.addOption(":http-reconnect")
            media.addOption(":http-continuous")
            if (preferSoftwareDecoder) {
                media.addOption(":codec=avcodec,all")
            }
            mediaPlayer.media = media
            media.release()
            mediaPlayer.play()
        }.onFailure { err ->
            scheduleReconnect(err.localizedMessage ?: "Failed to open stream")
        }
    }

    override fun pauseForBackground() {
        if (isReleased) return
        retryJob?.cancel()
        if (runCatching { mediaPlayer.isPlaying }.getOrDefault(false)) {
            persistProgressNow()
            runCatching { mediaPlayer.pause() }
        }
    }

    override fun retryManual() {
        if (isReleased) return
        val req = currentRequest ?: return
        val pos = runCatching { mediaPlayer.time }.getOrDefault(0L)
        val resumeAt = if (req.isLive) 0L else pos.coerceAtLeast(req.resumePositionMs)
        play(req.copy(resumePositionMs = resumeAt))
    }

    private fun scheduleReconnect(reason: String) {
        if (isReleased) return
        val req = currentRequest ?: return
        if (retryCount >= AppConfig.MAX_PLAYER_RETRIES) {
            _uiState.update {
                it.copy(
                    isBuffering = false,
                    isReconnecting = false,
                    errorMessage = reason
                )
            }
            return
        }
        retryCount++
        val delayMs = when (retryCount) {
            1 -> 1_500L
            2 -> 3_000L
            3 -> 5_000L
            4 -> 8_000L
            else -> 12_000L
        }
        _uiState.update {
            it.copy(
                isBuffering = true,
                isReconnecting = true,
                reconnectAttempt = retryCount,
                errorMessage = null
            )
        }
        retryJob?.cancel()
        retryJob = scope.launch(Dispatchers.Main) {
            delay(delayMs)
            if (isReleased) return@launch
            val curTime = runCatching { mediaPlayer.time }.getOrDefault(0L)
            val resumeAt = if (req.isLive) 0L else curTime.coerceAtLeast(req.resumePositionMs)
            pendingSeekMs = if (!req.isLive && resumeAt > 5_000L) resumeAt else 0L
            runCatching { mediaPlayer.stop() }
            startMediaUri(req.streamUrl)
        }
    }

    override fun togglePlayPause() {
        if (isReleased) return
        if (runCatching { mediaPlayer.isPlaying }.getOrDefault(false)) {
            runCatching { mediaPlayer.pause() }
            persistProgressNow()
        } else {
            runCatching { mediaPlayer.play() }
        }
    }

    override fun seekBy(deltaMs: Long) {
        if (isReleased || currentRequest?.isLive == true) return
        val dur = runCatching { mediaPlayer.length }.getOrDefault(0L).coerceAtLeast(0L)
        val cur = runCatching { mediaPlayer.time }.getOrDefault(0L).coerceAtLeast(0L)
        val target = (cur + deltaMs).coerceIn(0L, dur.coerceAtLeast(1L))
        runCatching { mediaPlayer.time = target }
        _uiState.update { it.copy(currentPositionMs = target) }
    }

    override fun seekTo(positionMs: Long) {
        if (isReleased || currentRequest?.isLive == true) return
        val dur = runCatching { mediaPlayer.length }.getOrDefault(0L).coerceAtLeast(0L)
        val target = positionMs.coerceIn(0L, dur.coerceAtLeast(1L))
        runCatching { mediaPlayer.time = target }
        _uiState.update { it.copy(currentPositionMs = target) }
    }

    override fun cycleAspectMode(): VideoAspectMode {
        val next = _uiState.value.aspectMode.next()
        applyScaleType(next)
        _uiState.update { it.copy(aspectMode = next) }
        return next
    }

    override fun selectAudioTrack(option: TrackOption) {
        if (isReleased || option.vlcTrackId < 0) return
        runCatching { mediaPlayer.setAudioTrack(option.vlcTrackId) }
        refreshTracks()
    }

    override fun selectSubtitleTrack(option: TrackOption?) {
        if (isReleased) return
        if (option == null || option.vlcTrackId < 0) {
            runCatching { mediaPlayer.setSpuTrack(-1) }
        } else {
            runCatching { mediaPlayer.setSpuTrack(option.vlcTrackId) }
        }
        refreshTracks()
    }

    override fun setHudVisible(visible: Boolean) {
        hudVisible = visible
        if (visible && !isReleased) {
            val pos = runCatching { mediaPlayer.time }.getOrDefault(0L).coerceAtLeast(0L)
            val dur = runCatching { mediaPlayer.length }.getOrDefault(0L).coerceAtLeast(0L)
            _uiState.update { it.copy(currentPositionMs = pos, durationMs = dur) }
        }
    }

    private fun startPositionTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (!isReleased) {
                val pos = runCatching { mediaPlayer.time }.getOrDefault(0L).coerceAtLeast(0L)
                val dur = runCatching { mediaPlayer.length }.getOrDefault(0L).coerceAtLeast(0L)
                if (hudVisible) {
                    _uiState.update { it.copy(currentPositionMs = pos, durationMs = dur) }
                }
                val now = System.currentTimeMillis()
                val playing = runCatching { mediaPlayer.isPlaying }.getOrDefault(false)
                if (playing && now - lastSavedAtMs >= 15_000L) {
                    lastSavedAtMs = now
                    onProgressPersist(pos, dur)
                }
                delay(1_000L)
            }
        }
    }

    override fun persistProgressNow() {
        if (isReleased) return
        val pos = runCatching { mediaPlayer.time }.getOrDefault(0L).coerceAtLeast(0L)
        val dur = runCatching { mediaPlayer.length }.getOrDefault(0L).coerceAtLeast(0L)
        onProgressPersist(pos, dur)
    }

    override fun release() {
        if (isReleased) return
        persistProgressNow()
        isReleased = true
        retryJob?.cancel()
        tickerJob?.cancel()
        runCatching {
            if (wifiLock?.isHeld == true) wifiLock?.release()
            wifiLock = null
        }
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
            wakeLock = null
        }
        runCatching {
            mediaPlayer.setEventListener(null)
            mediaPlayer.stop()
            if (attachedLayout != null) {
                mediaPlayer.detachViews()
                attachedLayout = null
            }
            mediaPlayer.release()
            libVlc.release()
        }
        synchronized(Companion) {
            if (activeController === this) {
                activeController = null
            }
        }
    }
}
