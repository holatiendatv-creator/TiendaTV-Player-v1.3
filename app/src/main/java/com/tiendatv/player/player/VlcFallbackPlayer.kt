package com.tiendatv.player.player

import android.content.Context
import android.net.Uri
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tiendatv.player.config.AppConfig
import com.tiendatv.player.data.local.UserSettings
import com.tiendatv.player.data.local.WatchStatsStore
import com.tiendatv.player.data.local.WatchHistoryEntity
import com.tiendatv.player.data.network.SeriesEpisode
import com.tiendatv.player.ui.components.GlassPillButton
import com.tiendatv.player.ui.components.tvFocusable
import com.tiendatv.player.ui.i18n.AppStrings
import com.tiendatv.player.ui.theme.LocalTiendaColors
import kotlinx.coroutines.delay
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

/**
 * Silent In-App Embedded LibVLC Fallback Player:
 * Seamlessly takes over inside TiendaTV+ whenever ExoPlayer encounters a legacy VOD codec
 * (.avi, DivX, XviD, WMV, FLV, MPEG-2, VOB) — completely eliminating the External Player prompt.
 *
 * Uses the exact same TiendaTV+ HUD components (TvTimelineScrubber, 3-Zone Transport Row,
 * D-pad Down Tools Drawer, TrackPickerOverlay, EpisodesDrawerOverlay, Sleep Timer, Aspect Ratio),
 * SurfaceView (textureView = false) to avoid MediaTek chroma-swap, lifecycle ON_PAUSE/ON_STOP
 * audio-leak protection, stall/error reconnect watchdog, auto-resume, and 15s progress saving.
 */
@Composable
fun VlcFallbackPlayer(
    request: PlaybackRequest,
    settings: UserSettings,
    strings: AppStrings,
    hasPrevEpisode: Boolean = false,
    onPrevEpisode: () -> Unit = {},
    hasNextEpisode: Boolean = false,
    onNextEpisode: () -> Unit = {},
    seriesSeasons: Map<Int, List<SeriesEpisode>> = emptyMap(),
    seriesUid: String = "",
    seriesFallbackThumbUrl: String = "",
    seriesHistory: Map<String, WatchHistoryEntity> = emptyMap(),
    onSelectEpisode: (SeriesEpisode) -> Unit = {},
    onSaveProgress: (positionMs: Long, durationMs: Long) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val c = LocalTiendaColors.current

    val latestOnSaveProgress by rememberUpdatedState(onSaveProgress)
    val latestOnNextEpisode by rememberUpdatedState(onNextEpisode)
    val latestHasNextEpisode by rememberUpdatedState(hasNextEpisode)
    val latestAutoNext by rememberUpdatedState(settings.autoPlayNextEpisode)
    val latestOnClose by rememberUpdatedState(onClose)

    val hasEpisodesList = remember(seriesSeasons) {
        seriesSeasons.values.any { it.isNotEmpty() }
    }

    // Series Skip Intro + End-Credits Next Episode state (shared auto-learning prefs with ExoPlayer)
    val introPrefs = remember(context) {
        context.getSharedPreferences("tiendatv_intro_prefs", Context.MODE_PRIVATE)
    }
    val introSeriesKey = remember(seriesUid, request.title) {
        if (seriesUid.isNotBlank()) "intro_ms_$seriesUid" else ""
    }
    var learnedIntroMs by remember(introSeriesKey) {
        mutableLongStateOf(
            if (introSeriesKey.isNotBlank()) introPrefs.getLong(introSeriesKey, 85_000L).coerceIn(25_000L, 180_000L)
            else 85_000L
        )
    }
    var skipIntroDismissed by remember(request.uid) { mutableStateOf(false) }
    var creditsNextDismissed by remember(request.uid) { mutableStateOf(false) }
    var skipIntroOriginMs by remember(request.uid) { mutableLongStateOf(-1L) }
    var skipIntroLearnUntilMs by remember(request.uid) { mutableLongStateOf(0L) }
    var skipIntroFeedback by remember(request.uid) { mutableStateOf<String?>(null) }

    LaunchedEffect(skipIntroFeedback) {
        if (skipIntroFeedback != null) {
            delay(2_200L)
            skipIntroFeedback = null
        }
    }

    var isPlaying by remember(request.uid) { mutableStateOf(false) }
    var isBuffering by remember(request.uid) { mutableStateOf(true) }
    var errorMessage by remember(request.uid) { mutableStateOf<String?>(null) }
    var currentPosMs by remember(request.uid) { mutableLongStateOf(request.resumePositionMs.coerceAtLeast(0L)) }
    var durationMs by remember(request.uid) { mutableLongStateOf(0L) }
    var showHud by remember(request.uid) { mutableStateOf(true) }
    var showToolsDrawer by remember(request.uid) { mutableStateOf(false) }
    var showAudioDialog by remember(request.uid) { mutableStateOf(false) }
    var showSubtitleDialog by remember(request.uid) { mutableStateOf(false) }
    var showEpisodesDrawer by remember(request.uid) { mutableStateOf(false) }
    var lastInteractionMs by remember(request.uid) { mutableLongStateOf(System.currentTimeMillis()) }
    var aspectMode by remember(request.uid) { mutableStateOf(settings.defaultAspectMode) }
    var sessionSleepMinutes by remember(request.uid) { mutableIntStateOf(settings.sleepTimerMinutes) }
    var sleepRemainingSec by remember(request.uid, sessionSleepMinutes) { mutableIntStateOf(sessionSleepMinutes * 60) }
    var reconnectCount by remember(request.uid) { mutableIntStateOf(0) }
    var reconnectTrigger by remember(request.uid) { mutableIntStateOf(0) }
    var audioTracks by remember(request.uid) { mutableStateOf<List<TrackOption>>(emptyList()) }
    var subtitleTracks by remember(request.uid) { mutableStateOf<List<TrackOption>>(emptyList()) }
    var isBackgrounded by remember { mutableStateOf(false) }

    val rootFocus = remember { FocusRequester() }
    val playPauseFocus = remember { FocusRequester() }
    val episodesButtonFocus = remember { FocusRequester() }
    val audioButtonFocus = remember { FocusRequester() }

    val networkCacheMs = remember(settings.bufferPreset) {
        when (settings.bufferPreset) {
            BufferPreset.LOW -> 2000
            BufferPreset.BALANCED -> 3500
            BufferPreset.HIGH -> 5500
            BufferPreset.MAX -> 8000
        }
    }

    val libVLC = remember(request.uid, networkCacheMs) {
        val options = arrayListOf(
            "--network-caching=$networkCacheMs",
            "--file-caching=$networkCacheMs",
            "--live-caching=$networkCacheMs",
            "--http-reconnect",
            "--clock-jitter=0",
            "--clock-synchro=0",
            "--avcodec-skiploopfilter=1",
            "--avcodec-skip-frame=0",
            "--avcodec-skip-idct=0"
        )
        LibVLC(context.applicationContext, options)
    }

    val mediaPlayer = remember(libVLC) {
        MediaPlayer(libVLC)
    }

    var appliedInitialResume by remember(request.uid) { mutableStateOf(false) }
    var pendingResumeMs by remember(request.uid) { mutableLongStateOf(request.resumePositionMs.coerceAtLeast(0L)) }
    var pendingResumeAttempts by remember(request.uid) { mutableIntStateOf(0) }
    var endedHandled by remember(request.uid) { mutableStateOf(false) }

    fun pokeHud() {
        showHud = true
        lastInteractionMs = System.currentTimeMillis()
    }

    fun applyAspectMode(mode: VideoAspectMode) {
        aspectMode = mode
        runCatching {
            mediaPlayer.videoScale = when (mode) {
                VideoAspectMode.FIT -> MediaPlayer.ScaleType.SURFACE_BEST_FIT
                VideoAspectMode.ZOOM -> MediaPlayer.ScaleType.SURFACE_FIT_SCREEN
                VideoAspectMode.FILL -> MediaPlayer.ScaleType.SURFACE_FILL
                VideoAspectMode.FIXED_WIDTH -> MediaPlayer.ScaleType.SURFACE_16_9
            }
        }
    }

    fun refreshTracks() {
        runCatching {
            val curAudio = mediaPlayer.audioTrack
            val aList = mediaPlayer.audioTracks
                ?.filter { it.id >= 0 }
                ?.map { desc ->
                    val label = desc.name?.takeIf { it.isNotBlank() } ?: "Audio #${desc.id}"
                    TrackOption(
                        id = desc.id.toString(),
                        label = label,
                        language = "",
                        isSelected = desc.id == curAudio,
                        trackGroup = null,
                        trackIndex = desc.id
                    )
                }
                .orEmpty()
            audioTracks = aList

            val curSub = mediaPlayer.spuTrack
            val sList = mediaPlayer.spuTracks
                ?.filter { it.id >= 0 }
                ?.map { desc ->
                    val label = desc.name?.takeIf { it.isNotBlank() } ?: "Subtitle #${desc.id}"
                    TrackOption(
                        id = desc.id.toString(),
                        label = label,
                        language = "",
                        isSelected = desc.id == curSub,
                        trackGroup = null,
                        trackIndex = desc.id
                    )
                }
                .orEmpty()
            subtitleTracks = sList
        }
    }

    fun saveProgressNow() {
        val livePos = runCatching { mediaPlayer.time }.getOrDefault(-1L)
        val liveDur = runCatching { mediaPlayer.length }.getOrDefault(-1L)
        val pos = if (livePos > 0L) livePos else currentPosMs.coerceAtLeast(0L)
        val dur = if (liveDur > 0L) liveDur else durationMs.coerceAtLeast(0L)
        if (pos > 3_000L && dur > 0L) {
            latestOnSaveProgress(pos, dur)
        }
    }

    fun startStream(resumeAtMs: Long) {
        if (isBackgrounded) return
        errorMessage = null
        isBuffering = true
        endedHandled = false
        appliedInitialResume = resumeAtMs <= 5_000L
        pendingResumeMs = if (resumeAtMs > 5_000L) resumeAtMs else 0L
        pendingResumeAttempts = 0
        runCatching {
            mediaPlayer.stop()
            val media = Media(libVLC, Uri.parse(request.streamUrl)).apply {
                setHWDecoderEnabled(!settings.preferSoftwareDecoder, false)
                addOption(":network-caching=$networkCacheMs")
                addOption(":http-user-agent=${AppConfig.STREAM_USER_AGENT}")
                addOption(":http-reconnect")
                if (resumeAtMs > 5_000L) {
                    addOption(":start-time=${resumeAtMs / 1000L}")
                }
            }
            mediaPlayer.media = media
            media.release()
            applyAspectMode(aspectMode)
            mediaPlayer.play()
        }.onFailure { err ->
            isBuffering = false
            errorMessage = err.message ?: strings.playbackError
        }
    }

    fun doSeekTo(targetMs: Long) {
        val dur = mediaPlayer.length.coerceAtLeast(durationMs)
        val clamped = if (dur > 0L) targetMs.coerceIn(0L, dur) else targetMs.coerceAtLeast(0L)
        runCatching { mediaPlayer.time = clamped }
        currentPosMs = clamped
        pokeHud()
    }

    fun triggerSkipIntro() {
        val origin = runCatching { mediaPlayer.time }.getOrDefault(currentPosMs).coerceAtLeast(0L)
        val dur = runCatching { mediaPlayer.length }.getOrDefault(durationMs).coerceAtLeast(durationMs)
        val jumpMs = learnedIntroMs.coerceIn(25_000L, 180_000L)
        val maxTarget = if (dur > 15_000L) (dur - 15_000L).coerceAtLeast(origin) else origin + jumpMs
        val target = (origin + jumpMs).coerceAtMost(maxTarget)
        runCatching { mediaPlayer.time = target }
        WatchStatsStore.recordSkipIntro(context, jumpMs)
        currentPosMs = target
        skipIntroDismissed = true
        skipIntroOriginMs = origin
        skipIntroLearnUntilMs = System.currentTimeMillis() + 12_000L
        skipIntroFeedback = strings.skipIntro
    }

    fun seekBy(deltaMs: Long) {
        val cur = runCatching { mediaPlayer.time }.getOrDefault(currentPosMs).coerceAtLeast(0L)
        val newPos = (cur + deltaMs).coerceAtLeast(0L)
        doSeekTo(newPos)
        // Auto-learn exact intro duration per series if user fine-tunes right after skipping intro
        if (introSeriesKey.isNotBlank() && skipIntroOriginMs >= 0L && System.currentTimeMillis() <= skipIntroLearnUntilMs) {
            val refined = (newPos - skipIntroOriginMs).coerceIn(25_000L, 180_000L)
            learnedIntroMs = refined
            introPrefs.edit().putLong(introSeriesKey, refined).apply()
        }
    }

    fun togglePlayPause() {
        runCatching {
            if (mediaPlayer.isPlaying) {
                mediaPlayer.pause()
                isPlaying = false
            } else {
                mediaPlayer.play()
                isPlaying = true
            }
        }
        pokeHud()
    }

    // Pause LibVLC immediately when the user presses Home, turns off TV, or switches apps (prevents background audio leak)
    DisposableEffect(lifecycleOwner, mediaPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    isBackgrounded = true
                    saveProgressNow()
                    runCatching {
                        if (mediaPlayer.isPlaying) {
                            mediaPlayer.pause()
                        }
                        isPlaying = false
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    isBackgrounded = false
                }
                Lifecycle.Event.ON_DESTROY -> {
                    isBackgrounded = true
                    saveProgressNow()
                    runCatching { mediaPlayer.stop() }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(mediaPlayer, libVLC) {
        val host = runCatching { Uri.parse(request.streamUrl).host.orEmpty() }.getOrDefault("")
        if (StreamDiagnostics.snapshot.value.title != request.title) {
            StreamDiagnostics.startSession(
                title = request.title,
                isLive = request.isLive,
                bufferPreset = settings.bufferPreset.name,
                host = host
            )
        }
        StreamDiagnostics.updateDecoder("Embedded LibVLC")
        StreamDiagnostics.updateEngineFormat("Embedded LibVLC")
        StreamDiagnostics.recordEngineSwitch(
            request.resumePositionMs.coerceAtLeast(0L),
            "Embedded LibVLC (in-app)"
        )
        mediaPlayer.setEventListener { event ->
            when (event.type) {
                MediaPlayer.Event.Playing -> {
                    if (isBackgrounded) {
                        runCatching { mediaPlayer.pause() }
                        isPlaying = false
                        return@setEventListener
                    }
                    isPlaying = true
                    isBuffering = false
                    errorMessage = null
                    reconnectCount = 0
                    val dur = mediaPlayer.length
                    if (dur > 0L) durationMs = dur
                    if (!appliedInitialResume && request.resumePositionMs > 5_000L) {
                        appliedInitialResume = true
                        runCatching { mediaPlayer.time = request.resumePositionMs }
                    }
                    refreshTracks()
                }
                MediaPlayer.Event.Paused -> {
                    isPlaying = false
                }
                MediaPlayer.Event.Buffering -> {
                    isBuffering = event.buffering < 99.5f
                }
                MediaPlayer.Event.EndReached -> {
                    isPlaying = false
                    isBuffering = false
                    if (!endedHandled) {
                        endedHandled = true
                        val dur = mediaPlayer.length.coerceAtLeast(durationMs)
                        if (dur > 0L) latestOnSaveProgress(dur, dur)
                        if (latestHasNextEpisode && latestAutoNext) {
                            latestOnNextEpisode()
                        }
                    }
                }
                MediaPlayer.Event.EncounteredError -> {
                    isPlaying = false
                    if (isBackgrounded) return@setEventListener
                    if (reconnectCount < 3) {
                        reconnectCount++
                        StreamDiagnostics.recordReconnect(
                            currentPosMs,
                            reconnectCount,
                            "LibVLC error — reconnecting"
                        )
                        reconnectTrigger++
                    } else {
                        isBuffering = false
                        errorMessage = strings.playbackError
                    }
                }
            }
        }
        onDispose {
            saveProgressNow()
            runCatching {
                mediaPlayer.setEventListener(null)
                mediaPlayer.detachViews()
            }
            // Never block Android UI thread on LibVLC native stop()/release()
            Thread {
                runCatching { mediaPlayer.stop() }
                runCatching { mediaPlayer.release() }
                runCatching { libVLC.release() }
            }.start()
        }
    }

    // Automatic reconnect on LibVLC error
    LaunchedEffect(reconnectTrigger) {
        if (reconnectTrigger > 0 && !isBackgrounded) {
            delay(1_800L)
            startStream(currentPosMs)
        }
    }

    // Sleep timer countdown
    LaunchedEffect(sessionSleepMinutes) {
        if (sessionSleepMinutes <= 0) {
            sleepRemainingSec = 0
        } else {
            sleepRemainingSec = sessionSleepMinutes * 60
            while (sleepRemainingSec > 0) {
                delay(1_000L)
                sleepRemainingSec--
            }
            saveProgressNow()
            runCatching { mediaPlayer.pause() }
            latestOnClose()
        }
    }

    // Position ticker + 15s progress persistence + 25s stall watchdog
    LaunchedEffect(request.uid, mediaPlayer) {
        var lastSaveMs = System.currentTimeMillis()
        var watchSecAccum = 0L
        var stallSec = 0
        var lastTickPos = -1L
        while (true) {
            val rawPos = runCatching { mediaPlayer.time }.getOrDefault(-1L)
            val rawDur = runCatching { mediaPlayer.length }.getOrDefault(-1L)
            val pos = if (rawPos > 0L) rawPos else currentPosMs.coerceAtLeast(0L)
            val dur = if (rawDur > 0L) rawDur else durationMs.coerceAtLeast(0L)
            if (rawPos > 0L) currentPosMs = rawPos
            if (rawDur > 0L) durationMs = rawDur

            // Verified resume fallback for legacy .avi HTTP streams where Event.Playing fires before demuxer is seekable
            if (pendingResumeMs > 5_000L && isPlaying && dur > 0L) {
                if (rawPos >= pendingResumeMs - 4_000L) {
                    pendingResumeMs = 0L
                    appliedInitialResume = true
                } else if (pendingResumeAttempts < 4) {
                    pendingResumeAttempts++
                    val target = pendingResumeMs.coerceAtMost((dur - 10_000L).coerceAtLeast(0L))
                    runCatching {
                        mediaPlayer.time = target
                        if (dur > 0L) {
                            val frac = (target.toFloat() / dur.toFloat()).coerceIn(0f, 0.98f)
                            if (pendingResumeAttempts >= 2) mediaPlayer.position = frac
                        }
                    }
                    currentPosMs = target
                } else {
                    pendingResumeMs = 0L
                }
            }

            val now = System.currentTimeMillis()
            if (isPlaying && !isBuffering && !isBackgrounded) {
                watchSecAccum++
                if (watchSecAccum >= 15L) {
                    WatchStatsStore.addWatchSeconds(context, request.type, request.uid, watchSecAccum)
                    watchSecAccum = 0L
                }
            }
            if (isPlaying && dur > 0L && now - lastSaveMs >= 15_000L) {
                lastSaveMs = now
                latestOnSaveProgress(pos, dur)
            }
            // Watchdog: if stuck buffering with no progress for 25s, reconnect cleanly
            if (isBuffering && errorMessage == null && !isBackgrounded) {
                if (pos == lastTickPos) {
                    stallSec++
                    if (stallSec >= 25 && reconnectCount < 3) {
                        stallSec = 0
                        reconnectCount++
                        StreamDiagnostics.recordReconnect(pos, reconnectCount, "LibVLC stalled — reconnecting")
                        startStream(pos)
                    }
                } else {
                    stallSec = 0
                    lastTickPos = pos
                }
            } else {
                stallSec = 0
                lastTickPos = pos
            }
            delay(1_000L)
        }
    }

    // Auto-hide HUD after 6s of true inactivity (never hides while modals are open or while navigating D-pad)
    LaunchedEffect(showHud, lastInteractionMs, isPlaying, showAudioDialog, showSubtitleDialog, showEpisodesDrawer) {
        if (showHud && isPlaying && errorMessage == null && !showAudioDialog && !showSubtitleDialog && !showEpisodesDrawer) {
            delay(6_000L)
            showHud = false
            showToolsDrawer = false
            runCatching { rootFocus.requestFocus() }
        }
    }

    // Focus Play/Pause when HUD opens, or root when HUD hides
    LaunchedEffect(showHud, showAudioDialog, showSubtitleDialog, showEpisodesDrawer) {
        delay(60L)
        val modalOpen = showAudioDialog || showSubtitleDialog || showEpisodesDrawer
        if (!modalOpen) {
            runCatching {
                if (showHud) playPauseFocus.requestFocus() else rootFocus.requestFocus()
            }
        }
    }

    // Focus first tool when Tools Drawer expands via D-pad Down
    LaunchedEffect(showToolsDrawer) {
        if (showToolsDrawer) {
            delay(50L)
            runCatching {
                if (hasEpisodesList) episodesButtonFocus.requestFocus() else audioButtonFocus.requestFocus()
            }
        }
    }

    val isSeriesEpisode = !request.isLive && (seriesUid.isNotBlank() || hasEpisodesList || hasNextEpisode || hasPrevEpisode)
    val showSkipIntro = isSeriesEpisode &&
        !skipIntroDismissed &&
        !endedHandled &&
        errorMessage == null &&
        durationMs > 300_000L &&
        currentPosMs in 4_000L..180_000L &&
        !showEpisodesDrawer && !showAudioDialog && !showSubtitleDialog

    LaunchedEffect(showSkipIntro) {
        if (showSkipIntro) {
            delay(45_000L)
            skipIntroDismissed = true
        }
    }

    val showCreditsNextEpisode = !request.isLive &&
        hasNextEpisode &&
        !creditsNextDismissed &&
        !endedHandled &&
        errorMessage == null &&
        durationMs > 300_000L &&
        (durationMs - currentPosMs) in 2_000L..45_000L &&
        !showEpisodesDrawer && !showAudioDialog && !showSubtitleDialog

    BackHandler {
        when {
            showAudioDialog -> {
                showAudioDialog = false
                pokeHud()
            }
            showSubtitleDialog -> {
                showSubtitleDialog = false
                pokeHud()
            }
            showEpisodesDrawer -> {
                showEpisodesDrawer = false
                pokeHud()
            }
            showToolsDrawer -> {
                showToolsDrawer = false
                pokeHud()
                runCatching { playPauseFocus.requestFocus() }
            }
            showHud && errorMessage == null -> {
                showHud = false
                runCatching { rootFocus.requestFocus() }
            }
            showSkipIntro -> skipIntroDismissed = true
            showCreditsNextEpisode -> creditsNextDismissed = true
            else -> {
                saveProgressNow()
                onClose()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                // Always reset the auto-hide timer whenever the user presses any key while HUD is visible
                if (showHud) {
                    lastInteractionMs = System.currentTimeMillis()
                }
                if (showAudioDialog || showSubtitleDialog || showEpisodesDrawer) {
                    return@onPreviewKeyEvent false
                }
                when (ev.key) {
                    Key.MediaPlayPause, Key.Spacebar -> {
                        togglePlayPause()
                        true
                    }
                    Key.DirectionLeft -> {
                        if (!showHud) {
                            seekBy(-10_000L)
                            true
                        } else false
                    }
                    Key.DirectionRight -> {
                        if (!showHud) {
                            seekBy(10_000L)
                            true
                        } else false
                    }
                    Key.DirectionCenter, Key.Enter -> {
                        if (!showHud && showSkipIntro) {
                            triggerSkipIntro()
                            true
                        } else if (!showHud && showCreditsNextEpisode) {
                            saveProgressNow()
                            onNextEpisode()
                            true
                        } else if (!showHud) {
                            pokeHud()
                            true
                        } else false
                    }
                    Key.DirectionUp, Key.DirectionDown -> {
                        if (!showHud) {
                            pokeHud()
                            true
                        } else false
                    }
                    else -> {
                        if (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_MEDIA_REWIND) {
                            seekBy(-10_000L)
                            true
                        } else if (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD) {
                            seekBy(10_000L)
                            true
                        } else false
                    }
                }
            }
    ) {
        // Embedded LibVLC SurfaceView (textureView = false avoids MediaTek chroma-swap bug)
        AndroidView(
            factory = { ctx ->
                VLCVideoLayout(ctx).also { layout ->
                    mediaPlayer.attachViews(layout, null, true, false)
                    startStream(request.resumePositionMs.coerceAtLeast(0L))
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Buffering spinner
        if (isBuffering && errorMessage == null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = c.accent,
                    strokeWidth = 3.5.dp,
                    modifier = Modifier.size(46.dp)
                )
            }
        }

        // Error overlay with Retry & Back
        val err = errorMessage
        if (err != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xD9060912)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xF2101626))
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(20.dp))
                        .padding(horizontal = 28.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = err,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        GlassPillButton(
                            text = strings.retry,
                            icon = Icons.Rounded.Refresh,
                            primary = true,
                            onClick = {
                                reconnectCount = 0
                                startStream(currentPosMs)
                            }
                        )
                        GlassPillButton(
                            text = strings.back,
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            darkGlass = true,
                            onClick = {
                                saveProgressNow()
                                runCatching { mediaPlayer.stop() }
                                onClose()
                            }
                        )
                    }
                }
            }
        }

        // Full TiendaTV+ Main VOD HUD (1-to-1 parity with ExoPlayer PlayerScreen HUD)
        AnimatedVisibility(
            visible = showHud && errorMessage == null && !showAudioDialog && !showSubtitleDialog && !showEpisodesDrawer,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(220)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x99000000),
                                Color.Transparent,
                                Color.Transparent,
                                Color(0xE8000000)
                            )
                        )
                    )
            ) {
                // Bottom Controls Container matching PlayerScreen.kt
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp, vertical = 22.dp)
                ) {
                    // Title & Subtitle
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                    ) {
                        Text(
                            text = request.title,
                            color = Color.White,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (request.subtitle.isNotBlank()) {
                            Text(
                                text = request.subtitle,
                                color = Color(0xCCFFFFFF),
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Scrubbable TV Timeline
                    if (durationMs > 0L) {
                        TvTimelineScrubber(
                            positionMs = currentPosMs,
                            durationMs = durationMs,
                            scrubHint = strings.scrubHint,
                            onSeekTo = { targetMs -> doSeekTo(targetMs) }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    // 3-Zone Transport Row: Left Timecode | Center 5-Button Transport | Right Start Over
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown && !showToolsDrawer) {
                                    pokeHud()
                                    showToolsDrawer = true
                                    true
                                } else {
                                    false
                                }
                            }
                    ) {
                        // Far Left: Timecode
                        Row(
                            modifier = Modifier.align(Alignment.CenterStart),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (durationMs > 0L) {
                                Text(
                                    text = "${formatDuration(currentPosMs)} / ${formatDuration(durationMs)}",
                                    color = Color(0xE6FFFFFF),
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        // Dead Center: [Prev] [Rew] [Play/Pause] [Fwd] [Next]
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            if (hasPrevEpisode) {
                                PlayerIconButton(
                                    icon = Icons.Rounded.SkipPrevious,
                                    contentDescription = strings.prevEpisode,
                                    onClick = {
                                        pokeHud()
                                        saveProgressNow()
                                        onPrevEpisode()
                                    }
                                )
                            }
                            PlayerIconButton(
                                icon = Icons.Rounded.FastRewind,
                                contentDescription = "-10s",
                                onClick = { seekBy(-10_000L) }
                            )
                            PlayerIconButton(
                                icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = strings.playPause,
                                modifier = Modifier.focusRequester(playPauseFocus),
                                emphasized = true,
                                onClick = { togglePlayPause() }
                            )
                            PlayerIconButton(
                                icon = Icons.Rounded.FastForward,
                                contentDescription = "+10s",
                                onClick = { seekBy(10_000L) }
                            )
                            if (hasNextEpisode) {
                                PlayerIconButton(
                                    icon = Icons.Rounded.SkipNext,
                                    contentDescription = strings.nextEpisode,
                                    onClick = {
                                        pokeHud()
                                        saveProgressNow()
                                        onNextEpisode()
                                    }
                                )
                            }
                        }

                        // Far Right: Start Over
                        Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                            PlayerIconButton(
                                icon = Icons.Rounded.RestartAlt,
                                contentDescription = strings.startOver,
                                onClick = {
                                    doSeekTo(0L)
                                    if (!isPlaying) togglePlayPause()
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Chevron indicator for Tools Drawer (D-pad Down reveals Episodes, Audio, Subtitles, Sleep, Aspect)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusProperties { canFocus = false },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (showToolsDrawer) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = Color(0xBBFFFFFF),
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    AnimatedVisibility(
                        visible = showToolsDrawer,
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(140))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .onPreviewKeyEvent { event ->
                                    if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionUp) {
                                        pokeHud()
                                        showToolsDrawer = false
                                        runCatching { playPauseFocus.requestFocus() }
                                        true
                                    } else {
                                        false
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
                        ) {
                            if (hasEpisodesList) {
                                PlayerActionPill(
                                    label = strings.episodes,
                                    icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                                    modifier = Modifier.focusRequester(episodesButtonFocus),
                                    onClick = {
                                        pokeHud()
                                        showEpisodesDrawer = true
                                    }
                                )
                            }
                            PlayerActionPill(
                                label = strings.audioTracks,
                                icon = Icons.Rounded.Audiotrack,
                                modifier = Modifier.focusRequester(audioButtonFocus),
                                onClick = {
                                    pokeHud()
                                    refreshTracks()
                                    showAudioDialog = true
                                }
                            )
                            PlayerActionPill(
                                label = strings.subtitles,
                                icon = Icons.Rounded.Subtitles,
                                onClick = {
                                    pokeHud()
                                    refreshTracks()
                                    showSubtitleDialog = true
                                }
                            )
                            PlayerActionPill(
                                label = strings.startOver,
                                icon = Icons.Rounded.RestartAlt,
                                onClick = {
                                    doSeekTo(0L)
                                    if (!isPlaying) togglePlayPause()
                                }
                            )
                            val sleepLabel = if (sessionSleepMinutes <= 0) {
                                "${strings.sleepCounterShort}: ${strings.off}"
                            } else {
                                val remMin = ((sleepRemainingSec + 59) / 60).coerceAtLeast(1)
                                "${strings.sleepCounterShort}: ${remMin}m"
                            }
                            PlayerActionPill(
                                label = sleepLabel,
                                icon = Icons.Rounded.Timer,
                                onClick = {
                                    pokeHud()
                                    val steps = listOf(0, 15, 30, 60, 90)
                                    val nextIdx = (steps.indexOf(sessionSleepMinutes) + 1) % steps.size
                                    sessionSleepMinutes = steps[nextIdx]
                                }
                            )
                            PlayerActionPill(
                                label = aspectModeLabel(aspectMode, strings),
                                icon = Icons.Rounded.AspectRatio,
                                onClick = {
                                    pokeHud()
                                    val all = VideoAspectMode.entries
                                    val next = all[(all.indexOf(aspectMode) + 1) % all.size]
                                    applyAspectMode(next)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Floating "Skip Intro" Pill for Series Episodes (1-press OK on remote, auto-learns per series)
        AnimatedVisibility(
            visible = showSkipIntro,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 36.dp, bottom = if (showHud) 154.dp else 44.dp)
        ) {
            Row(
                modifier = Modifier
                    .tvFocusable(
                        shape = RoundedCornerShape(14.dp),
                        focusScale = 1.05f,
                        onClick = { triggerSkipIntro() }
                    )
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xE80A0D16))
                    .border(1.5.dp, c.accent, RoundedCornerShape(14.dp))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = null,
                    tint = c.accent,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = strings.skipIntro,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "OK",
                    color = c.accent,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(c.accent.copy(alpha = 0.18f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        // Floating "Next Episode" Pill during End Credits (last 45s before end)
        AnimatedVisibility(
            visible = showCreditsNextEpisode,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 36.dp, bottom = if (showHud) 154.dp else 44.dp)
        ) {
            Row(
                modifier = Modifier
                    .tvFocusable(
                        shape = RoundedCornerShape(14.dp),
                        focusScale = 1.05f,
                        onClick = {
                            saveProgressNow()
                            onNextEpisode()
                        }
                    )
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xE80A0D16))
                    .border(1.5.dp, c.accent, RoundedCornerShape(14.dp))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = null,
                    tint = c.accent,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = strings.nextEpisode,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "OK",
                    color = c.accent,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(c.accent.copy(alpha = 0.18f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        // Brief Skip Intro confirmation pill
        AnimatedVisibility(
            visible = skipIntroFeedback != null,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(250)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 34.dp, end = 36.dp)
        ) {
            Text(
                text = skipIntroFeedback.orEmpty(),
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xDD0A0D16))
                    .border(1.dp, c.accent.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }

        // Audio Track Picker Overlay
        if (showAudioDialog) {
            TrackPickerOverlay(
                title = strings.audioTracks,
                tracks = audioTracks,
                includeOffOption = false,
                offLabel = strings.off,
                emptyLabel = strings.noTracksAvailable,
                onSelect = { opt ->
                    if (opt != null) {
                        runCatching { mediaPlayer.audioTrack = opt.trackIndex }
                        refreshTracks()
                    }
                    showAudioDialog = false
                    pokeHud()
                },
                onDismiss = {
                    showAudioDialog = false
                    pokeHud()
                }
            )
        }

        // Subtitle Track Picker Overlay
        if (showSubtitleDialog) {
            TrackPickerOverlay(
                title = strings.subtitles,
                tracks = subtitleTracks,
                includeOffOption = true,
                offLabel = strings.off,
                emptyLabel = strings.noTracksAvailable,
                onSelect = { opt ->
                    runCatching {
                        mediaPlayer.spuTrack = opt?.trackIndex ?: -1
                    }
                    refreshTracks()
                    showSubtitleDialog = false
                    pokeHud()
                },
                onDismiss = {
                    showSubtitleDialog = false
                    pokeHud()
                }
            )
        }

        // In-Player Series Episodes Drawer Overlay
        if (showEpisodesDrawer && hasEpisodesList) {
            EpisodesDrawerOverlay(
                seriesSeasons = seriesSeasons,
                seriesUid = seriesUid,
                fallbackThumbUrl = seriesFallbackThumbUrl,
                currentEpisodeUid = request.uid,
                seriesHistory = seriesHistory,
                strings = strings,
                onSelectEpisode = { ep ->
                    showEpisodesDrawer = false
                    showHud = false
                    saveProgressNow()
                    onSelectEpisode(ep)
                },
                onDismiss = {
                    showEpisodesDrawer = false
                    pokeHud()
                    runCatching {
                        if (showToolsDrawer && hasEpisodesList) {
                            episodesButtonFocus.requestFocus()
                        } else {
                            playPauseFocus.requestFocus()
                        }
                    }
                }
            )
        }
    }
}
