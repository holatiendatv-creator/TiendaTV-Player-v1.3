package com.tiendatv.player.player

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import android.view.WindowManager
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.tiendatv.player.data.local.AppLanguage
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import coil.compose.AsyncImage
import coil.size.Precision
import coil.imageLoader
import coil.request.ImageRequest
import com.tiendatv.player.data.local.CategoryEntity
import com.tiendatv.player.data.local.EpgProgramEntity
import com.tiendatv.player.data.local.MediaItemEntity
import com.tiendatv.player.data.local.UserSettings
import com.tiendatv.player.data.local.WatchStatsStore
import com.tiendatv.player.data.local.WatchHistoryEntity
import com.tiendatv.player.data.network.SeriesEpisode
import com.tiendatv.player.ui.components.GlassCard
import com.tiendatv.player.ui.components.GlassPillButton
import com.tiendatv.player.ui.components.tvFocusable
import com.tiendatv.player.ui.i18n.AppStrings
import com.tiendatv.player.ui.theme.LocalTiendaColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@androidx.annotation.OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalComposeUiApi::class)
@Composable
fun PlayerScreen(
    request: PlaybackRequest,
    settings: UserSettings,
    strings: AppStrings,
    epgNowTitle: String?,
    hasPrevChannel: Boolean,
    hasNextChannel: Boolean,
    hasPrevEpisode: Boolean = false,
    hasNextEpisode: Boolean = false,
    onPrevEpisode: () -> Unit = {},
    onNextEpisode: () -> Unit = {},
    seriesSeasons: Map<Int, List<SeriesEpisode>> = emptyMap(),
    seriesUid: String = "",
    seriesFallbackThumbUrl: String = "",
    seriesHistory: Map<String, WatchHistoryEntity> = emptyMap(),
    onSelectEpisode: (SeriesEpisode) -> Unit = {},
    liveCategories: List<CategoryEntity> = emptyList(),
    selectedLiveCategoryId: String = "",
    liveChannels: List<MediaItemEntity> = emptyList(),
    currentPrograms: Map<String, EpgProgramEntity> = emptyMap(),
    onSelectLiveCategory: (String) -> Unit = {},
    onSelectLiveChannel: (MediaItemEntity) -> Unit = {},
    onPrevChannel: () -> Unit,
    onNextChannel: () -> Unit,
    sharedController: TiendaPlayerController? = null,
    useExternalVideoSurface: Boolean = false,
    onSaveProgress: (positionMs: Long, durationMs: Long) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = LocalTiendaColors.current

    // Free in-memory poster/backdrop cache while watching fullscreen video (disk cache stays intact)
    LaunchedEffect(Unit) {
        runCatching { context.imageLoader.memoryCache?.clear() }
    }

    val isSharedController = sharedController != null
    val controller = sharedController ?: remember(
        settings.bufferPreset,
        settings.liveStreamFormat,
        settings.preferSoftwareDecoder,
        settings.language,
        settings.defaultAudioLang,
        settings.defaultSubtitleLang,
        request.isLive
    ) {
        TiendaPlayerController(
            context = context.applicationContext,
            scope = scope,
            bufferPreset = settings.bufferPreset,
            liveStreamFormat = settings.liveStreamFormat,
            preferSoftwareDecoder = settings.preferSoftwareDecoder,
            preferredLanguage = settings.language,
            defaultAudioLang = settings.defaultAudioLang,
            defaultSubtitleLang = settings.defaultSubtitleLang,
            initialAspectMode = settings.defaultAspectMode,
            isLiveMode = request.isLive,
            onProgressPersist = onSaveProgress
        )
    }

    // In-player Sleep Timer (controlled from D-pad Down tools drawer: Off / 15m / 30m / 60m / 90m)
    var sessionSleepMinutes by remember { mutableIntStateOf(0) }
    var sleepRemainingSec by remember { mutableIntStateOf(0) }
    LaunchedEffect(sessionSleepMinutes) {
        if (sessionSleepMinutes > 0) {
            sleepRemainingSec = sessionSleepMinutes * 60
            while (sleepRemainingSec > 0) {
                delay(1_000L)
                sleepRemainingSec--
            }
            controller.persistProgressNow()
            onClose()
        } else {
            sleepRemainingSec = 0
        }
    }

    // "Are you still watching?" idle check (configured in Settings -> Playback: Off / 2h / 3h / 4h / 6h)
    var lastRemoteActivityMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showStillWatchingDialog by remember { mutableStateOf(false) }
    var stillWatchingSeconds by remember { mutableIntStateOf(60) }
    val stillWatchingKeepFocus = remember { FocusRequester() }
    LaunchedEffect(settings.stillWatchingHours, lastRemoteActivityMs, showStillWatchingDialog) {
        if (settings.stillWatchingHours > 0 && !showStillWatchingDialog) {
            delay(settings.stillWatchingHours * 3_600_000L)
            stillWatchingSeconds = 60
            showStillWatchingDialog = true
        }
    }
    LaunchedEffect(showStillWatchingDialog) {
        if (showStillWatchingDialog) {
            delay(80L)
            try {
                stillWatchingKeepFocus.requestFocus()
            } catch (_: Exception) {
            }
            while (stillWatchingSeconds > 0 && showStillWatchingDialog) {
                delay(1_000L)
                stillWatchingSeconds--
            }
            if (showStillWatchingDialog && stillWatchingSeconds <= 0) {
                controller.persistProgressNow()
                onClose()
            }
        }
    }

    val state by controller.uiState.collectAsState()
    val liveDiagSnapshot by StreamDiagnostics.snapshot.collectAsState()
    val triedSiblingUids = remember(ChannelSiblingFinder.normalizeChannelBase(request.title)) { mutableSetOf<String>() }
    var siblingSwitchToast by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(state.siblingFallbackTrigger) {
        if (request.isLive && state.siblingFallbackTrigger > 0 && liveChannels.size > 1) {
            triedSiblingUids.add(request.uid)
            val sibling = ChannelSiblingFinder.findBetterSibling(
                currentUid = request.uid,
                currentTitle = request.title,
                liveChannels = liveChannels,
                excludedUids = triedSiblingUids
            )
            if (sibling != null) {
                triedSiblingUids.add(sibling.uid)
                StreamDiagnostics.recordEngineSwitch(0L, "Auto-Fallback -> ${sibling.name}")
                siblingSwitchToast = when (settings.language) {
                    AppLanguage.ES -> "Cambiado a respaldo: ${sibling.name}"
                    AppLanguage.PT -> "Trocado para reserva: ${sibling.name}"
                    else -> "Switched to backup feed: ${sibling.name}"
                }
                onSelectLiveChannel(sibling)
            }
        }
    }

    LaunchedEffect(siblingSwitchToast) {
        if (siblingSwitchToast != null) {
            delay(3_800L)
            siblingSwitchToast = null
        }
    }
    var manualVlcFallback by remember(request.uid) { mutableStateOf(false) }
    val useEmbeddedVlcFallback = !request.isLive && (
        manualVlcFallback || (
            state.hasUnsupportedVideoTrack &&
            state.unsupportedVideoUid == request.uid
        )
    )

    val latestRequest by rememberUpdatedState(request)
    val latestHasNextEpisode by rememberUpdatedState(hasNextEpisode)
    val latestOnNextEpisode by rememberUpdatedState(onNextEpisode)
    val latestOnSaveProgress by rememberUpdatedState(onSaveProgress)

    // Receives playback completion & progress when VLC / MX Player / Nova closes
    val externalPlayerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        val extras = data?.extras
        val vlcPos = (extras?.get("extra_position") as? Number)?.toLong()
        val vlcDur = (extras?.get("extra_duration") as? Number)?.toLong() ?: 0L
        val mxEndBy = data?.getStringExtra("end_by")
        val mxPos = (extras?.get("position") as? Number)?.toLong()
        val mxDur = (extras?.get("duration") as? Number)?.toLong() ?: 0L

        val reportedDurMs = when {
            vlcDur > 0L -> vlcDur
            mxDur > 0L -> mxDur
            else -> 0L
        }
        val reportedPosMs = when {
            vlcPos != null -> vlcPos
            mxPos != null -> mxPos
            else -> Long.MIN_VALUE
        }

        val finishedByVlc = result.resultCode == Activity.RESULT_OK && vlcPos == -1L
        val finishedByMx = mxEndBy == "playback_completion"
        val finishedByRatio = reportedPosMs > 0L && reportedDurMs > 30_000L &&
            reportedPosMs >= (reportedDurMs * 0.90).toLong()
        val isCompleted = finishedByVlc || finishedByMx || finishedByRatio

        if (isCompleted && reportedDurMs > 0L) {
            latestOnSaveProgress(reportedDurMs, reportedDurMs)
        } else if (reportedPosMs > 5_000L && reportedDurMs > 0L) {
            latestOnSaveProgress(reportedPosMs, reportedDurMs)
        }

        if (isCompleted && !latestRequest.isLive && latestHasNextEpisode) {
            latestOnNextEpisode()
        }
    }

    fun openInExternalPlayer(streamUrl: String, title: String): Boolean {
        val videoIntent = buildExternalVideoIntent(streamUrl, title)
        return try {
            externalPlayerLauncher.launch(Intent.createChooser(videoIntent, title))
            true
        } catch (_: Exception) {
            try {
                externalPlayerLauncher.launch(videoIntent)
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    LaunchedEffect(useEmbeddedVlcFallback) {
        if (useEmbeddedVlcFallback) {
            controller.stopPreview()
        }
    }

    val introPrefs = remember(context) { context.getSharedPreferences("tiendatv_intro_prefs", Context.MODE_PRIVATE) }
    val introSeriesKey = remember(seriesUid, request.uid) {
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

    fun triggerSkipIntro() {
        val origin = state.currentPositionMs.coerceAtLeast(0L)
        val jumpMs = learnedIntroMs.coerceIn(25_000L, 180_000L)
        val maxTarget = (state.durationMs - 15_000L).coerceAtLeast(origin)
        val target = (origin + jumpMs).coerceAtMost(maxTarget)
        controller.seekTo(target)
        WatchStatsStore.recordSkipIntro(context, jumpMs)
        skipIntroDismissed = true
        skipIntroOriginMs = origin
        skipIntroLearnUntilMs = System.currentTimeMillis() + 12_000L
        skipIntroFeedback = strings.skipIntro
    }

    fun doTogglePlayPause() = controller.togglePlayPause()
    fun doSeekBy(deltaMs: Long) {
        controller.seekBy(deltaMs)
        // Auto-learn exact intro duration per series if user fine-tunes right after skipping intro
        if (introSeriesKey.isNotBlank() && skipIntroOriginMs >= 0L && System.currentTimeMillis() <= skipIntroLearnUntilMs) {
            val newPos = (state.currentPositionMs + deltaMs).coerceAtLeast(0L)
            val refined = (newPos - skipIntroOriginMs).coerceIn(25_000L, 180_000L)
            learnedIntroMs = refined
            introPrefs.edit().putLong(introSeriesKey, refined).apply()
        }
    }
    fun doSeekTo(targetMs: Long) = controller.seekTo(targetMs)
    var controlsVisible by remember { mutableStateOf(false) }
    var showChannelOverlay by remember { mutableStateOf(false) }
    var showZapBanner by remember { mutableStateOf(false) }
    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var overlayLastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showToolsDrawer by remember { mutableStateOf(false) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var showSubtitleDialog by remember { mutableStateOf(false) }
    var showEpisodesDrawer by remember { mutableStateOf(false) }
    val hasEpisodesList = !request.isLive && seriesSeasons.values.any { it.isNotEmpty() }
    val playPauseFocus = remember { FocusRequester() }
    val audioButtonFocus = remember { FocusRequester() }
    val episodesButtonFocus = remember { FocusRequester() }
    val rootPlayerFocus = remember { FocusRequester() }
    val overlayFocus = remember { FocusRequester() }
    val overlayCatFocus = remember { FocusRequester() }
    val errorRetryFocus = remember { FocusRequester() }
    var overlayHasFocus by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current

    // Keep screen awake, pause ExoPlayer on Home/background, and release owned controllers on dispose
    DisposableEffect(controller, lifecycleOwner, isSharedController) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                controller.pauseForBackground()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (!isSharedController) {
                controller.release()
            }
        }
    }

    LaunchedEffect(request) {
        controller.playIfNotActive(request)
        if (request.isLive) {
            if (!showChannelOverlay) {
                controlsVisible = false
                showZapBanner = true
            }
        } else {
            controlsVisible = true
            showZapBanner = false
        }
        lastInteractionMs = System.currentTimeMillis()
    }

    // Minimal 3-second Zap Info Banner auto-hide
    LaunchedEffect(showZapBanner, request.uid) {
        if (showZapBanner) {
            delay(3_200L)
            showZapBanner = false
        }
    }

    // Auto-hide full HUD controls after 6 seconds of inactivity while playing
    LaunchedEffect(controlsVisible, lastInteractionMs, state.isPlaying, showAudioDialog, showSubtitleDialog, showChannelOverlay, showEpisodesDrawer) {
        if (controlsVisible && state.isPlaying && !showAudioDialog && !showSubtitleDialog && !showChannelOverlay && !showEpisodesDrawer) {
            delay(6_000L)
            controlsVisible = false
        }
    }

    LaunchedEffect(controlsVisible, showChannelOverlay, showAudioDialog, showSubtitleDialog, showEpisodesDrawer) {
        controller.setHudVisible(controlsVisible)
        val hudActive = controlsVisible && !showChannelOverlay && !showAudioDialog &&
            !showSubtitleDialog && !showEpisodesDrawer && state.errorMessage == null
        if (hudActive) {
            delay(60L)
            runCatching {
                if (showToolsDrawer && hasEpisodesList) {
                    episodesButtonFocus.requestFocus()
                } else if (showToolsDrawer) {
                    audioButtonFocus.requestFocus()
                } else {
                    playPauseFocus.requestFocus()
                }
            }
        } else if (!controlsVisible) {
            showToolsDrawer = false
        }
    }

    LaunchedEffect(showToolsDrawer) {
        if (showToolsDrawer && controlsVisible) {
            delay(60L)
            try {
                if (hasEpisodesList) {
                    episodesButtonFocus.requestFocus()
                } else {
                    audioButtonFocus.requestFocus()
                }
            } catch (_: Exception) {
            }
        }
    }

    val isCleanFullscreen = !showChannelOverlay && !controlsVisible && !showAudioDialog &&
        !showSubtitleDialog && !showEpisodesDrawer && !showStillWatchingDialog &&
        state.errorMessage == null && !state.isEnded

    LaunchedEffect(isCleanFullscreen) {
        if (isCleanFullscreen) {
            delay(60L)
            runCatching { rootPlayerFocus.requestFocus() }
        }
    }

    LaunchedEffect(showChannelOverlay) {
        if (showChannelOverlay) {
            controlsVisible = false
            showZapBanner = false
            overlayLastInteractionMs = System.currentTimeMillis()
        } else {
            overlayHasFocus = false
        }
    }

    // Auto-hide the live channel overlay after 12s of inactivity so it never stays stuck on screen
    LaunchedEffect(showChannelOverlay, overlayLastInteractionMs) {
        if (showChannelOverlay) {
            delay(12_000L)
            showChannelOverlay = false
        }
    }

    LaunchedEffect(state.errorMessage, useEmbeddedVlcFallback) {
        if (state.errorMessage != null && !useEmbeddedVlcFallback) {
            controlsVisible = false
            showZapBanner = false
            delay(60L)
            runCatching { errorRetryFocus.requestFocus() }
        }
    }

    // TiviMate-style Back behavior:
    // 1st Back on Live TV opens the translucent channel browser overlay while video keeps playing!
    // 2nd Back (or Back on VOD) exits the player.
    val isSeriesEpisode = !request.isLive && (seriesUid.isNotBlank() || hasEpisodesList || hasNextEpisode || hasPrevEpisode)
    val showSkipIntro = isSeriesEpisode &&
        !skipIntroDismissed &&
        !state.isEnded &&
        state.errorMessage == null &&
        state.durationMs > 300_000L &&
        state.currentPositionMs in 4_000L..180_000L &&
        !showEpisodesDrawer && !showAudioDialog && !showSubtitleDialog && !showStillWatchingDialog
    LaunchedEffect(showSkipIntro) {
        if (showSkipIntro) {
            delay(45_000L)
            skipIntroDismissed = true
        }
    }

    val showCreditsNextEpisode = !request.isLive &&
        hasNextEpisode &&
        !creditsNextDismissed &&
        !state.isEnded &&
        state.errorMessage == null &&
        state.durationMs > 300_000L &&
        (state.durationMs - state.currentPositionMs) in 2_000L..45_000L &&
        !showEpisodesDrawer && !showAudioDialog && !showSubtitleDialog && !showStillWatchingDialog

    BackHandler(enabled = !useEmbeddedVlcFallback) {
        when {
            showStillWatchingDialog -> {
                showStillWatchingDialog = false
                lastRemoteActivityMs = System.currentTimeMillis()
            }
            showAudioDialog -> showAudioDialog = false
            showSubtitleDialog -> showSubtitleDialog = false
            showEpisodesDrawer -> showEpisodesDrawer = false
            showChannelOverlay -> showChannelOverlay = false
            controlsVisible -> controlsVisible = false
            showSkipIntro -> skipIntroDismissed = true
            showCreditsNextEpisode -> creditsNextDismissed = true
            else -> onClose()
        }
    }

    fun pokeControls() {
        showZapBanner = false
        controlsVisible = true
        lastInteractionMs = System.currentTimeMillis()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (useExternalVideoSurface) Color.Transparent else Color.Black)
            .onPreviewKeyEvent { event ->
                if (useEmbeddedVlcFallback) return@onPreviewKeyEvent false
                if (event.type == KeyEventType.KeyDown) {
                    if (!showStillWatchingDialog) {
                        lastRemoteActivityMs = System.currentTimeMillis()
                    }
                    if (showStillWatchingDialog || showChannelOverlay || showAudioDialog || showSubtitleDialog || showEpisodesDrawer || state.errorMessage != null || state.isEnded) {
                        if (showChannelOverlay) {
                            overlayLastInteractionMs = System.currentTimeMillis()
                            if (!overlayHasFocus && (
                                event.key == Key.DirectionUp ||
                                event.key == Key.DirectionDown ||
                                event.key == Key.DirectionLeft ||
                                event.key == Key.DirectionRight ||
                                event.key == Key.DirectionCenter ||
                                event.key == Key.Enter
                            )) {
                                if (runCatching { overlayFocus.requestFocus() }.isFailure) {
                                    runCatching { overlayCatFocus.requestFocus() }
                                }
                                return@onPreviewKeyEvent true
                            }
                        }
                        false
                    } else {
                        when (event.key) {
                            Key.MediaPlayPause, Key.Spacebar -> {
                                pokeControls()
                                doTogglePlayPause()
                                true
                            }
                            Key.ChannelUp -> {
                                if (request.isLive && hasNextChannel) {
                                    controlsVisible = false
                                    showZapBanner = true
                                    onNextChannel()
                                    true
                                } else false
                            }
                            Key.ChannelDown -> {
                                if (request.isLive && hasPrevChannel) {
                                    controlsVisible = false
                                    showZapBanner = true
                                    onPrevChannel()
                                    true
                                } else false
                            }
                            Key.DirectionUp -> {
                                if (!controlsVisible && request.isLive && hasNextChannel) {
                                    showZapBanner = true
                                    onNextChannel()
                                    true
                                } else {
                                    if (!controlsVisible) {
                                        pokeControls()
                                        true
                                    } else {
                                        lastInteractionMs = System.currentTimeMillis()
                                        false
                                    }
                                }
                            }
                            Key.DirectionDown -> {
                                if (!controlsVisible && request.isLive && hasPrevChannel) {
                                    showZapBanner = true
                                    onPrevChannel()
                                    true
                                } else {
                                    if (!controlsVisible) {
                                        pokeControls()
                                        true
                                    } else {
                                        lastInteractionMs = System.currentTimeMillis()
                                        false
                                    }
                                }
                            }
                            Key.DirectionLeft -> {
                                if (!controlsVisible && request.isLive && liveChannels.isNotEmpty()) {
                                    showZapBanner = false
                                    showChannelOverlay = true
                                    true
                                } else if (!controlsVisible && !request.isLive) {
                                    pokeControls()
                                    doSeekBy(-15_000L)
                                    true
                                } else {
                                    lastInteractionMs = System.currentTimeMillis()
                                    false
                                }
                            }
                            Key.DirectionRight -> {
                                if (!controlsVisible && !request.isLive) {
                                    pokeControls()
                                    doSeekBy(15_000L)
                                    true
                                } else {
                                    lastInteractionMs = System.currentTimeMillis()
                                    false
                                }
                            }
                            Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                                if (!controlsVisible && showSkipIntro) {
                                    triggerSkipIntro()
                                    true
                                } else if (!controlsVisible && showCreditsNextEpisode) {
                                    onNextEpisode()
                                    true
                                } else if (!controlsVisible) {
                                    pokeControls()
                                    true
                                } else {
                                    lastInteractionMs = System.currentTimeMillis()
                                    false
                                }
                            }
                            else -> {
                                if (controlsVisible) lastInteractionMs = System.currentTimeMillis()
                                false
                            }
                        }
                    }
                } else {
                    false
                }
            }
            .focusRequester(rootPlayerFocus)
            .focusProperties { canFocus = isCleanFullscreen }
            .focusable()
            .pointerInput(Unit) {
                detectTapGestures {
                    if (showChannelOverlay) {
                        showChannelOverlay = false
                    } else {
                        controlsVisible = !controlsVisible
                        if (controlsVisible) {
                            showZapBanner = false
                            lastInteractionMs = System.currentTimeMillis()
                        }
                    }
                }
            }
    ) {
        // Media3 Video Surface (skipped when MainActivity owns the single live surface)
        if (!useExternalVideoSurface) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        isFocusable = false
                        isFocusableInTouchMode = false
                        descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                        useController = false
                        player = controller.exoPlayer
                        resizeMode = state.aspectMode.toMedia3ResizeMode()
                    }
                },
                update = { view ->
                    if (view.player !== controller.exoPlayer) {
                        view.player = controller.exoPlayer
                    }
                    view.resizeMode = state.aspectMode.toMedia3ResizeMode()
                    view.subtitleView?.setFractionalTextSize(
                        SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * settings.subtitleScale
                    )
                },
                onRelease = { view ->
                    view.player = null
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Debounced Buffering / Reconnecting indicator (avoids flicker on brief <450ms micro-refills)
        var showBufferingSpinner by remember { mutableStateOf(false) }
        LaunchedEffect(state.isBuffering, state.isReconnecting) {
            if (state.isReconnecting) {
                showBufferingSpinner = true
            } else if (state.isBuffering) {
                delay(450L)
                showBufferingSpinner = true
            } else {
                showBufferingSpinner = false
            }
        }
        if ((showBufferingSpinner || state.isReconnecting) && state.errorMessage == null && !useEmbeddedVlcFallback) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xCC0B0D11))
                    .padding(horizontal = 28.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(
                    color = Color(0xFFFF5A1F),
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = if (state.isReconnecting) {
                        "${strings.reconnecting} (${state.reconnectAttempt}/${state.maxReconnectAttempts})"
                    } else {
                        "${strings.buffering} (${state.bufferedSeconds}s)"
                    },
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Option 3: Helpful Diagnostic Pill error overlay (plain language + Connection/Server pill + Next Episode)
        if (state.errorMessage != null && !useEmbeddedVlcFallback) {
            val isEs = settings.language == AppLanguage.ES
            val isPt = settings.language == AppLanguage.PT
            val errKind = state.errorKind
            val httpCode = state.errorHttpCode

            val friendlyTitle = when (errKind) {
                PlaybackErrorKind.NOT_FOUND -> when {
                    isEs -> if (request.isLive) "Canal no disponible" else "Video no disponible"
                    isPt -> if (request.isLive) "Canal indisponível" else "Vídeo indisponível"
                    else -> if (request.isLive) "Channel Unavailable" else "Can't Play This Video"
                }
                PlaybackErrorKind.ACCESS_LIMIT -> when {
                    isEs -> "Límite de pantallas o acceso"
                    isPt -> "Limite de telas ou acesso"
                    else -> "Access or Screen Limit"
                }
                PlaybackErrorKind.SERVER_ERROR -> when {
                    isEs -> "Servidor temporalmente ocupado"
                    isPt -> "Servidor temporariamente ocupado"
                    else -> "Server Temporarily Busy"
                }
                PlaybackErrorKind.NETWORK -> when {
                    isEs -> "Sin respuesta del servidor"
                    isPt -> "Sem resposta do servidor"
                    else -> "Connection Issue"
                }
                PlaybackErrorKind.FORMAT -> when {
                    isEs -> "Formato no compatible"
                    isPt -> "Formato não compatível"
                    else -> "Unsupported Format"
                }
                else -> when {
                    isEs -> "No se pudo reproducir"
                    isPt -> "Não foi possível reproduzir"
                    else -> "Can't Play This Video"
                }
            }

            val friendlySubtitle = when (errKind) {
                PlaybackErrorKind.NOT_FOUND -> when {
                    isEs -> if (hasNextEpisode) "Este episodio no está disponible en el servidor en este momento. Prueba el siguiente episodio." else "Este video no está disponible en el servidor en este momento."
                    isPt -> if (hasNextEpisode) "Este episódio não está disponível no servidor agora. Tente o próximo episódio." else "Este vídeo não está disponível no servidor no momento."
                    else -> if (hasNextEpisode) "This episode link is currently offline on the server. Try the next episode." else "This video link is currently offline on the server."
                }
                PlaybackErrorKind.ACCESS_LIMIT -> when {
                    isEs -> "Todas las pantallas de tu plan pueden estar en uso o la sesión necesita refrescarse."
                    isPt -> "Todas as telas do seu plano podem estar em uso ou a sessão precisa ser atualizada."
                    else -> "Your plan's screen limit may be full, or your stream session needs a quick refresh."
                }
                PlaybackErrorKind.SERVER_ERROR -> when {
                    isEs -> "El servidor de transmisión tuvo un fallo temporal. Intenta de nuevo en unos segundos."
                    isPt -> "O servidor teve uma falha temporária. Tente novamente em alguns segundos."
                    else -> "The streaming server hit a temporary issue. Try again in a few seconds."
                }
                PlaybackErrorKind.NETWORK -> when {
                    isEs -> "No se pudo conectar al servidor. Revisa tu internet y presiona Reintentar."
                    isPt -> "Não foi possível conectar ao servidor. Verifique sua internet e tente novamente."
                    else -> "Could not reach the server. Check your internet connection and tap Retry."
                }
                PlaybackErrorKind.FORMAT -> when {
                    isEs -> "Este archivo usa un formato que no se pudo abrir en esta TV."
                    isPt -> "Este arquivo usa um formato que não pôde ser aberto nesta TV."
                    else -> "This video uses a format that could not be opened on this TV."
                }
                else -> when {
                    isEs -> "El servidor no pudo enviar este video ahora mismo. Intenta de nuevo o prueba otro."
                    isPt -> "O servidor não conseguiu enviar este vídeo agora. Tente novamente ou escolha outro."
                    else -> "The server could not load this stream right now. Tap Retry or try another title."
                }
            }

            val connOk = errKind != PlaybackErrorKind.NETWORK
            val connText = when {
                isEs -> if (connOk) "Conexión: OK" else "Conexión: Error"
                isPt -> if (connOk) "Conexão: OK" else "Conexão: Erro"
                else -> if (connOk) "Connection: OK" else "Connection: Issue"
            }
            val serverStatusText = when {
                httpCode != null -> if (isEs || isPt) "Servidor: $httpCode" else "Server: $httpCode"
                errKind == PlaybackErrorKind.FORMAT -> if (isEs || isPt) "Formato" else "Format"
                errKind == PlaybackErrorKind.NETWORK -> if (isEs || isPt) "Sin señal" else "Timeout"
                else -> if (isEs || isPt) "Servidor: Error" else "Server: Error"
            }
            val nextEpLabel = when {
                isEs -> "Siguiente"
                isPt -> "Próximo"
                else -> "Next Episode"
            }

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(min = 380.dp, max = 520.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xF2111622))
                    .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(20.dp))
                    .padding(horizontal = 28.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFF4D2D))
                    )
                    Text(
                        text = friendlyTitle,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = friendlySubtitle,
                    color = Color(0xD8D7E0F0),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(14.dp))
                // Compact diagnostic status pill: Connection: OK · Server: 404
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xFF0A0E17))
                        .border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(999.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (connOk) Color(0xFF22C55E) else Color(0xFFF87171))
                    )
                    Text(
                        text = connText,
                        color = Color(0xFFCBD5E1),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "·",
                        color = Color(0x66FFFFFF),
                        fontSize = 12.sp
                    )
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFF5B841))
                    )
                    Text(
                        text = serverStatusText,
                        color = Color(0xFFCBD5E1),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PlayerActionPill(
                        label = strings.retry,
                        icon = Icons.Rounded.Refresh,
                        modifier = Modifier.focusRequester(errorRetryFocus),
                        onClick = { controller.retryManual(request) }
                    )
                    if (!request.isLive && hasNextEpisode) {
                        PlayerActionPill(
                            label = nextEpLabel,
                            icon = Icons.Rounded.SkipNext,
                            onClick = { onNextEpisode() }
                        )
                    }
                    if (!request.isLive && errKind != PlaybackErrorKind.NOT_FOUND) {
                        val backupLabel = when (settings.language) {
                            AppLanguage.ES -> "Motor alternativo"
                            AppLanguage.PT -> "Player alternativo"
                            else -> "Backup Player"
                        }
                        PlayerActionPill(
                            label = backupLabel,
                            icon = Icons.Rounded.PlayArrow,
                            onClick = { manualVlcFallback = true }
                        )
                    }
                    PlayerActionPill(
                        label = strings.back,
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        onClick = onClose
                    )
                }
            }
        }

        // Seamless In-App Embedded LibVLC Fallback (replaces legacy External Player popup)
        if (useEmbeddedVlcFallback) {
            val vlcResumeMs = maxOf(request.resumePositionMs, state.currentPositionMs)
            VlcFallbackPlayer(
                request = if (vlcResumeMs > request.resumePositionMs) request.copy(resumePositionMs = vlcResumeMs) else request,
                settings = settings,
                strings = strings,
                hasPrevEpisode = hasPrevEpisode,
                onPrevEpisode = onPrevEpisode,
                hasNextEpisode = hasNextEpisode,
                onNextEpisode = onNextEpisode,
                seriesSeasons = seriesSeasons,
                seriesUid = seriesUid,
                seriesFallbackThumbUrl = seriesFallbackThumbUrl,
                seriesHistory = seriesHistory,
                onSelectEpisode = onSelectEpisode,
                onSaveProgress = onSaveProgress,
                onClose = onClose
            )
        }

        // Minimal 3-second Zen Zap Info Banner (when flipping live channels with Up/Down)
        AnimatedVisibility(
            visible = showZapBanner && !controlsVisible && !showChannelOverlay && state.errorMessage == null,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(350)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 32.dp, vertical = 28.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xD90B0D11))
                    .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(18.dp))
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFF5A1F))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = request.title,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val sub = epgNowTitle?.takeIf { it.isNotBlank() } ?: strings.liveBadge
                    Text(
                        text = sub,
                        color = Color(0xCCFFFFFF),
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (state.videoInfoBadge.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x33FFFFFF))
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = state.videoInfoBadge,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // TiviMate-Style Translucent Live Channels & Categories Overlay (Browse While Watching!)
        AnimatedVisibility(
            visible = showChannelOverlay && request.isLive,
            enter = slideInHorizontally(tween(220)) { -it / 2 } + fadeIn(tween(200)),
            exit = slideOutHorizontally(tween(180)) { -it / 2 } + fadeOut(tween(150)),
            modifier = Modifier.fillMaxSize()
        ) {
            val overlayCatListState = rememberLazyListState()
            val overlayChListState = rememberLazyListState()
            var composedOverlayCatKey by remember { mutableStateOf<String?>(null) }
            val normalizedOverlayCat = selectedLiveCategoryId.ifBlank { "" }
            var lastOverlayChannelUid by remember(selectedLiveCategoryId) { mutableStateOf<String?>(request.uid) }
            var composedOverlayChUid by remember(selectedLiveCategoryId) { mutableStateOf<String?>(null) }

            val targetChIdx = remember(liveChannels, lastOverlayChannelUid, request.uid) {
                if (liveChannels.isEmpty()) -1
                else {
                    val wanted = lastOverlayChannelUid ?: request.uid
                    val found = liveChannels.indexOfFirst { it.uid == wanted }
                    if (found >= 0) found else 0
                }
            }
            val targetCatIdx = remember(liveCategories, normalizedOverlayCat) {
                if (normalizedOverlayCat.isEmpty()) 0
                else {
                    val found = liveCategories.indexOfFirst { it.categoryId == normalizedOverlayCat }
                    if (found >= 0) found + 1 else 0
                }
            }

            // Guarantee focus lands inside the drawer whenever it opens (even if playing channel is off-screen or in another category)
            LaunchedEffect(Unit) {
                if (targetCatIdx > 0) {
                    runCatching { overlayCatListState.scrollToItem((targetCatIdx - 2).coerceAtLeast(0)) }
                }
                if (targetChIdx >= 0) {
                    runCatching { overlayChListState.scrollToItem((targetChIdx - 2).coerceAtLeast(0)) }
                }
                delay(70L)
                val focused = if (targetChIdx >= 0) {
                    runCatching { overlayFocus.requestFocus() }.isSuccess
                } else {
                    runCatching { overlayCatFocus.requestFocus() }.isSuccess
                }
                if (!focused || !overlayHasFocus) {
                    delay(140L)
                    if (!overlayHasFocus) {
                        if (targetChIdx >= 0) {
                            if (runCatching { overlayFocus.requestFocus() }.isFailure) {
                                runCatching { overlayCatFocus.requestFocus() }
                            }
                        } else {
                            runCatching { overlayCatFocus.requestFocus() }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .onFocusChanged { overlayHasFocus = it.hasFocus }
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xEC0B0D11),
                                Color(0xCC0B0D11),
                                Color(0x330B0D11),
                                Color.Transparent
                            )
                        )
                    )
            ) {

                // Column 1: Categories (remembers active category when moving Left from Channels)
                Column(
                    modifier = Modifier
                        .width(218.dp)
                        .fillMaxHeight()
                        .background(Color(0xD90B0D11))
                        .padding(top = 20.dp, bottom = 16.dp, start = 12.dp, end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = strings.categoriesHeader.uppercase(),
                        color = Color(0xAAFFFFFF),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    LazyColumn(
                        state = overlayCatListState,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .focusGroup()
                            .focusProperties {
                                enter = {
                                    if (composedOverlayCatKey == normalizedOverlayCat) {
                                        overlayCatFocus
                                    } else {
                                        FocusRequester.Default
                                    }
                                }
                            }
                    ) {
                        item(key = "overlay_all") {
                            val isSelected = normalizedOverlayCat == ""
                            if (isSelected) {
                                DisposableEffect(Unit) {
                                    composedOverlayCatKey = ""
                                    onDispose {
                                        if (composedOverlayCatKey == "") composedOverlayCatKey = null
                                    }
                                }
                            }
                            OverlayCategoryRow(
                                label = strings.allCategories,
                                selected = isSelected,
                                modifier = if (isSelected) Modifier.focusRequester(overlayCatFocus) else Modifier,
                                onClick = { onSelectLiveCategory("") }
                            )
                        }
                        items(liveCategories, key = { it.uid }) { cat ->
                            val isSelected = cat.categoryId == normalizedOverlayCat
                            if (isSelected) {
                                DisposableEffect(cat.categoryId) {
                                    composedOverlayCatKey = cat.categoryId
                                    onDispose {
                                        if (composedOverlayCatKey == cat.categoryId) composedOverlayCatKey = null
                                    }
                                }
                            }
                            OverlayCategoryRow(
                                label = cat.name,
                                selected = isSelected,
                                modifier = if (isSelected) Modifier.focusRequester(overlayCatFocus) else Modifier,
                                onClick = { onSelectLiveCategory(cat.categoryId) }
                            )
                        }
                    }

                    PlayerActionPill(
                        label = strings.exitPlayer,
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        onClick = onClose
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                        .background(Color(0x26FFFFFF))
                )

                // Column 2: Channels (remembers last focused channel + pressing Right closes overlay back to fullscreen!)
                Column(
                    modifier = Modifier
                        .width(300.dp)
                        .fillMaxHeight()
                        .background(Color(0xBF0E1118))
                        .padding(top = 20.dp, bottom = 16.dp, start = 10.dp, end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.channelsHeader.uppercase(),
                            color = Color(0xAAFFFFFF),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp
                        )
                        Text(
                            text = "${liveChannels.size}",
                            color = Color(0x88FFFFFF),
                            fontSize = 11.sp
                        )
                    }

                    LazyColumn(
                        state = overlayChListState,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        contentPadding = PaddingValues(bottom = 20.dp),
                        modifier = Modifier
                            .fillMaxHeight()
                            .focusGroup()
                            .focusProperties {
                                enter = {
                                    if (targetChIdx >= 0 && composedOverlayChUid == liveChannels.getOrNull(targetChIdx)?.uid) {
                                        overlayFocus
                                    } else {
                                        FocusRequester.Default
                                    }
                                }
                            }
                            .onKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionRight) {
                                    showChannelOverlay = false
                                    true
                                } else false
                            }
                    ) {
                        items(liveChannels.size, key = { idx -> liveChannels[idx].uid }) { idx ->
                            val ch = liveChannels[idx]
                            val isPlayingNow = ch.uid == request.uid
                            val isTargetCh = idx == targetChIdx
                            if (isTargetCh) {
                                DisposableEffect(ch.uid) {
                                    composedOverlayChUid = ch.uid
                                    onDispose {
                                        if (composedOverlayChUid == ch.uid) composedOverlayChUid = null
                                    }
                                }
                            }
                            val key = ch.epgChannelId.ifBlank { ch.streamId }
                            val prog = currentPrograms[key]
                            val shape = RoundedCornerShape(12.dp)
                            val itemMod = if (isTargetCh) {
                                Modifier.focusRequester(overlayFocus)
                            } else {
                                Modifier
                            }

                            var rowFocused by remember(ch.uid) { mutableStateOf(false) }
                            Row(
                                modifier = itemMod
                                    .fillMaxWidth()
                                    .onFocusChanged { rowFocused = it.isFocused }
                                    .tvFocusable(
                                        shape = shape,
                                        focusScale = 1.02f,
                                        focusBorderWidth = 2.dp,
                                        focusBorderColor = if (isPlayingNow) Color.White else Color(0xFFFF7A45),
                                        onFocused = {
                                            lastOverlayChannelUid = ch.uid
                                            overlayLastInteractionMs = System.currentTimeMillis()
                                        },
                                        onClick = {
                                            if (isPlayingNow) {
                                                showChannelOverlay = false
                                            } else {
                                                onSelectLiveChannel(ch)
                                            }
                                        }
                                    )
                                    .clip(shape)
                                    .background(
                                        when {
                                            isPlayingNow && rowFocused -> Color(0x5CFF5A1F)
                                            isPlayingNow -> Color(0x44FF5A1F)
                                            rowFocused -> Color(0x30FFFFFF)
                                            else -> Color(0x18FFFFFF)
                                        }
                                    )
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0x550B0D11)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (ch.logoUrl.isNotBlank()) {
                                        val logoCtx = LocalContext.current
                                        val logoReq = remember(ch.logoUrl) {
                                            ImageRequest.Builder(logoCtx)
                                                .data(ch.logoUrl)
                                                .size(96, 96)
                                                .precision(Precision.INEXACT)
                                                .build()
                                        }
                                        AsyncImage(
                                            model = logoReq,
                                            contentDescription = ch.name,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(3.dp)
                                        )
                                    } else {
                                        Text(
                                            text = "${ch.channelNumber}",
                                            color = Color(0xCCFFFFFF),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ch.name,
                                        color = Color.White,
                                        fontSize = 13.5.sp,
                                        fontWeight = if (isPlayingNow) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = prog?.title ?: strings.epgUnavailable,
                                        color = Color(0xAAFFFFFF),
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Transparent tap area on the right to return to fullscreen (touch-only; never steals TV D-pad focus)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pointerInput(Unit) {
                            detectTapGestures { showChannelOverlay = false }
                        }
                )
            }
        }

        // Sleek tvOS-inspired Full HUD Overlay
        AnimatedVisibility(
            visible = controlsVisible && !showChannelOverlay && !showAudioDialog && !showSubtitleDialog && !showEpisodesDrawer && state.errorMessage == null && !useEmbeddedVlcFallback,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xB3000000),
                                Color.Transparent,
                                Color.Transparent,
                                Color(0xD9000000)
                            )
                        )
                    )
                    .padding(24.dp)
            ) {
                // Top-Right: Clean Date & Time Clock (+ HD/4K badge if available)
                val clockFormat = remember(settings.use24HourClock) {
                    SimpleDateFormat(if (settings.use24HourClock) "EEE, MMM d, HH:mm" else "EEE, MMM d, h:mm a", Locale.getDefault())
                }
                val clockText = remember(lastInteractionMs, controlsVisible, clockFormat) {
                    clockFormat.format(Date())
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 4.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state.videoInfoBadge.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0x38FFFFFF))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "${state.videoInfoBadge} • ${state.bufferedSeconds}s",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Text(
                        text = clockText,
                        color = Color(0xE6FFFFFF),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // Bottom Cinema Controls Layout:
                // 1. Title & Subtitle directly above full-width progress bar
                // 2. Full-width orange progress scrubber
                // 3. 3-zone row: [Timecode / Live]  ---  [Prev | Rew | Play/Pause | Fwd | Next]  ---  [Start Over]
                // 4. Centered chevron (D-pad Down -> Audio / Subtitles / Aspect drawer)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                ) {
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
                        val sub = epgNowTitle?.takeIf { it.isNotBlank() } ?: request.subtitle
                        if (sub.isNotBlank()) {
                            Text(
                                text = sub,
                                color = Color(0xCCFFFFFF),
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!request.isLive && state.durationMs > 0L) {
                        TvTimelineScrubber(
                            positionMs = state.currentPositionMs,
                            durationMs = state.durationMs,
                            scrubHint = strings.scrubHint,
                            onSeekTo = { targetMs ->
                                pokeControls()
                                doSeekTo(targetMs)
                            }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    } else if (request.isLive) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color(0xFFFF5A1F))
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    // 3-Zone Transport Row: Left Timecode | Center 5-Button Transport | Right Start Over
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown && !showToolsDrawer) {
                                    pokeControls()
                                    showToolsDrawer = true
                                    true
                                } else {
                                    false
                                }
                            }
                    ) {
                        // Far Left: Timecode (VOD) or LIVE Badge + Channels (Live TV)
                        Row(
                            modifier = Modifier.align(Alignment.CenterStart),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (!request.isLive && state.durationMs > 0L) {
                                Text(
                                    text = "${formatDuration(state.currentPositionMs)} / ${formatDuration(state.durationMs)}",
                                    color = Color(0xE6FFFFFF),
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            } else if (request.isLive) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFFEF4444))
                                        .padding(horizontal = 9.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = strings.liveBadge,
                                        color = Color.White,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (liveChannels.isNotEmpty()) {
                                    PlayerActionPill(
                                        label = strings.channelsHeader,
                                        icon = Icons.Rounded.LiveTv,
                                        onClick = {
                                            controlsVisible = false
                                            showChannelOverlay = true
                                        }
                                    )
                                }
                            }
                        }

                        // Dead Center: [Prev] [Rew] [Play/Pause] [Fwd] [Next]
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            if (request.isLive && hasPrevChannel) {
                                PlayerIconButton(
                                    icon = Icons.Rounded.SkipPrevious,
                                    contentDescription = strings.prevChannel,
                                    onClick = {
                                        pokeControls()
                                        onPrevChannel()
                                    }
                                )
                            } else if (!request.isLive && hasPrevEpisode) {
                                PlayerIconButton(
                                    icon = Icons.Rounded.SkipPrevious,
                                    contentDescription = strings.prevEpisode,
                                    onClick = {
                                        pokeControls()
                                        onPrevEpisode()
                                    }
                                )
                            }
                            if (!request.isLive) {
                                PlayerIconButton(
                                    icon = Icons.Rounded.FastRewind,
                                    contentDescription = "-10s",
                                    onClick = {
                                        pokeControls()
                                        doSeekBy(-10_000L)
                                    }
                                )
                            }
                            PlayerIconButton(
                                icon = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = strings.playPause,
                                modifier = Modifier.focusRequester(playPauseFocus),
                                emphasized = true,
                                onClick = {
                                    pokeControls()
                                    doTogglePlayPause()
                                }
                            )
                            if (!request.isLive) {
                                PlayerIconButton(
                                    icon = Icons.Rounded.FastForward,
                                    contentDescription = "+10s",
                                    onClick = {
                                        pokeControls()
                                        doSeekBy(10_000L)
                                    }
                                )
                            }
                            if (request.isLive && hasNextChannel) {
                                PlayerIconButton(
                                    icon = Icons.Rounded.SkipNext,
                                    contentDescription = strings.nextChannel,
                                    onClick = {
                                        pokeControls()
                                        onNextChannel()
                                    }
                                )
                            } else if (!request.isLive && hasNextEpisode) {
                                PlayerIconButton(
                                    icon = Icons.Rounded.SkipNext,
                                    contentDescription = strings.nextEpisode,
                                    onClick = {
                                        pokeControls()
                                        onNextEpisode()
                                    }
                                )
                            }
                        }

                        // Far Right: Start Over (Restart from 0:00) for VOD
                        if (!request.isLive) {
                            Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                                PlayerIconButton(
                                    icon = Icons.Rounded.RestartAlt,
                                    contentDescription = strings.startOver,
                                    onClick = {
                                        pokeControls()
                                        doSeekTo(0L)
                                        if (!state.isPlaying) doTogglePlayPause()
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Subtle non-focusable chevron indicator; D-pad Down reveals tools, D-pad Up returns to Play/Pause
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
                                        pokeControls()
                                        showToolsDrawer = false
                                        try {
                                            playPauseFocus.requestFocus()
                                        } catch (_: Exception) {
                                        }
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
                                        pokeControls()
                                        showEpisodesDrawer = true
                                    }
                                )
                            }
                            PlayerActionPill(
                                label = strings.audioTracks,
                                icon = Icons.Rounded.Audiotrack,
                                modifier = Modifier.focusRequester(audioButtonFocus),
                                onClick = {
                                    pokeControls()
                                    showAudioDialog = true
                                }
                            )
                            PlayerActionPill(
                                label = strings.subtitles,
                                icon = Icons.Rounded.Subtitles,
                                onClick = {
                                    pokeControls()
                                    showSubtitleDialog = true
                                }
                            )
                            if (!request.isLive) {
                                PlayerActionPill(
                                    label = strings.startOver,
                                    icon = Icons.Rounded.RestartAlt,
                                    onClick = {
                                        pokeControls()
                                        doSeekTo(0L)
                                        if (!state.isPlaying) doTogglePlayPause()
                                    }
                                )
                            }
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
                                    pokeControls()
                                    val steps = listOf(0, 15, 30, 60, 90)
                                    val nextIdx = (steps.indexOf(sessionSleepMinutes) + 1) % steps.size
                                    sessionSleepMinutes = steps[nextIdx]
                                }
                            )
                            PlayerActionPill(
                                label = aspectModeLabel(state.aspectMode, strings),
                                icon = Icons.Rounded.AspectRatio,
                                onClick = {
                                    pokeControls()
                                    controller.cycleAspectMode()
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
                .padding(end = 36.dp, bottom = if (controlsVisible) 154.dp else 44.dp)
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
                .padding(end = 36.dp, bottom = if (controlsVisible) 154.dp else 44.dp)
        ) {
            Row(
                modifier = Modifier
                    .tvFocusable(
                        shape = RoundedCornerShape(14.dp),
                        focusScale = 1.05f,
                        onClick = { onNextEpisode() }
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

        // Auto-Play Next Episode 5-Second Countdown Card
        var autoNextCancelled by remember(request.uid) { mutableStateOf(false) }
        var autoNextSeconds by remember(request.uid) { mutableIntStateOf(5) }
        val showAutoNext = state.isEnded && !request.isLive && hasNextEpisode && settings.autoPlayNextEpisode && !autoNextCancelled

        LaunchedEffect(showAutoNext, request.uid) {
            if (showAutoNext) {
                autoNextSeconds = 5
                while (autoNextSeconds > 0) {
                    delay(1_000L)
                    autoNextSeconds--
                }
                if (!autoNextCancelled) {
                    onNextEpisode()
                }
            }
        }

        if (showAutoNext) {
            val nextFocus = remember { FocusRequester() }
            LaunchedEffect(Unit) {
                delay(60L)
                try { nextFocus.requestFocus() } catch (_: Exception) {}
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(32.dp)
                    .width(320.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xF0050507))
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(18.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "${strings.nextEpisodeIn} ${autoNextSeconds}s",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PlayerActionPill(
                        label = strings.nextEpisode,
                        icon = Icons.Rounded.SkipNext,
                        modifier = Modifier.focusRequester(nextFocus),
                        onClick = { onNextEpisode() }
                    )
                    PlayerActionPill(
                        label = strings.cancel,
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        onClick = { autoNextCancelled = true }
                    )
                }
            }
        }

        // Auto-Fallback Sibling Channel Toast (3.8s non-blocking banner)
        AnimatedVisibility(
            visible = siblingSwitchToast != null,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(260)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xE60B101C))
                    .border(1.dp, c.accent, RoundedCornerShape(999.dp))
                    .padding(horizontal = 18.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = c.accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = siblingSwitchToast.orEmpty(),
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Live "Stats for Nerds" Corner HUD (OFF by default; toggled in Diagnostics)
        if (settings.showStatsOverlay) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 18.dp, end = 22.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xCC060912))
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val fmtLabel = liveDiagSnapshot.engineFormat.ifBlank { if (useEmbeddedVlcFallback) "Embedded LibVLC" else "ExoPlayer" }
                val fpsPart = if (liveDiagSnapshot.videoFps > 0) " @${liveDiagSnapshot.videoFps}fps" else ""
                val brPart = if (liveDiagSnapshot.streamBitrateMbps > 0.1) " (${String.format(Locale.US, "%.1f", liveDiagSnapshot.streamBitrateMbps)}M)" else ""
                Text(
                    text = "$fmtLabel · ${liveDiagSnapshot.serverHost.ifBlank { "-" }}",
                    color = c.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${liveDiagSnapshot.videoInfo.ifBlank { "-" }}$fpsPart$brPart",
                    color = Color.White,
                    fontSize = 10.5.sp
                )
                Text(
                    text = "Buf: ${state.bufferedSeconds}s · Net: ${String.format(Locale.US, "%.1f", liveDiagSnapshot.lastSpeedMbps)} Mbps · Drop: ${liveDiagSnapshot.droppedFrames}",
                    color = Color(0xFFD8E0F0),
                    fontSize = 10.5.sp
                )
                Text(
                    text = "Stalls: ${liveDiagSnapshot.stallCount} · Reconn: ${liveDiagSnapshot.reconnectCount} · RAM: ${liveDiagSnapshot.heapUsedMb}/${liveDiagSnapshot.heapMaxMb}M",
                    color = Color(0xFFB4C0D8),
                    fontSize = 10.5.sp
                )
            }
        }

        // Audio Track Picker Overlay
        if (showAudioDialog) {
            TrackPickerOverlay(
                title = strings.audioTracks,
                tracks = state.audioTracks,
                includeOffOption = false,
                offLabel = strings.off,
                emptyLabel = strings.noTracksAvailable,
                onSelect = { opt ->
                    if (opt != null) controller.selectAudioTrack(opt)
                    showAudioDialog = false
                },
                onDismiss = { showAudioDialog = false }
            )
        }

        // Subtitle Track Picker Overlay
        if (showSubtitleDialog) {
            TrackPickerOverlay(
                title = strings.subtitles,
                tracks = state.subtitleTracks,
                includeOffOption = true,
                offLabel = strings.off,
                emptyLabel = strings.noTracksAvailable,
                onSelect = { opt ->
                    controller.selectSubtitleTrack(opt)
                    showSubtitleDialog = false
                },
                onDismiss = { showSubtitleDialog = false }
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
                    controlsVisible = false
                    onSelectEpisode(ep)
                },
                onDismiss = {
                    showEpisodesDrawer = false
                    pokeControls()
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

        // "Are you still watching?" 60-Second Idle Prompt Overlay
        if (showStillWatchingDialog) {
            val c = LocalTiendaColors.current
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xAA05060A)),
                contentAlignment = Alignment.Center
            ) {
                GlassCard(
                    modifier = Modifier.width(440.dp),
                    elevated = true
                ) {
                    Column(
                        modifier = Modifier.padding(26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = c.accent,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = strings.stillWatchingLabel,
                            color = c.textPrimary,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${strings.stillWatchingStoppingIn} ${stillWatchingSeconds}s...",
                            color = c.textSecondary,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(22.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            GlassPillButton(
                                text = strings.stillWatchingKeepWatching,
                                primary = true,
                                modifier = Modifier.focusRequester(stillWatchingKeepFocus),
                                onClick = {
                                    showStillWatchingDialog = false
                                    lastRemoteActivityMs = System.currentTimeMillis()
                                }
                            )
                            GlassPillButton(
                                text = strings.stillWatchingStop,
                                onClick = {
                                    showStillWatchingDialog = false
                                    controller.persistProgressNow()
                                    onClose()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * D-pad focusable + touch-friendly movie/series timeline scrubber.
 * Move D-pad onto the bar and press/hold Left or Right to scrub smoothly forward or backward.
 */
@Composable
internal fun TvTimelineScrubber(
    positionMs: Long,
    durationMs: Long,
    scrubHint: String,
    onSeekTo: (Long) -> Unit
) {
    var isBarFocused by remember { mutableStateOf(false) }
    var repeatStreak by remember { mutableIntStateOf(0) }
    var lastKeyMs by remember { mutableLongStateOf(0L) }
    val barPadding by animateDpAsState(
        targetValue = if (isBarFocused) 10.dp else 4.dp,
        label = "scrubberPad"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        if (isBarFocused) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = scrubHint,
                    color = Color(0xFFFF7A45),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${formatDuration(positionMs)} / ${formatDuration(durationMs)}",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (isBarFocused) Color(0x44FF5A1F) else Color.Transparent)
                .border(
                    width = if (isBarFocused) 2.dp else 0.dp,
                    color = if (isBarFocused) Color(0xFFFF5A1F) else Color.Transparent,
                    shape = RoundedCornerShape(12.dp)
                )
                .onFocusChanged {
                    isBarFocused = it.isFocused
                    if (!it.isFocused) repeatStreak = 0
                }
                .onKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown &&
                        (event.key == Key.DirectionLeft || event.key == Key.DirectionRight)
                    ) {
                        val now = System.currentTimeMillis()
                        repeatStreak = if (now - lastKeyMs < 450L) (repeatStreak + 1).coerceAtMost(30) else 1
                        lastKeyMs = now
                        val stepMs = when {
                            repeatStreak >= 12 -> 60_000L
                            repeatStreak >= 5 -> 30_000L
                            else -> 15_000L
                        }
                        val delta = if (event.key == Key.DirectionRight) stepMs else -stepMs
                        val next = (positionMs + delta).coerceIn(0L, durationMs)
                        onSeekTo(next)
                        true
                    } else {
                        false
                    }
                }
                .focusable()
                .padding(horizontal = 10.dp, vertical = barPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Slider(
                value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat().coerceAtLeast(1f)),
                onValueChange = { onSeekTo(it.toLong()) },
                valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f),
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color(0xFFFF5A1F),
                    inactiveTrackColor = Color(0x55FFFFFF)
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun OverlayCategoryRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    var catFocused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { catFocused = it.isFocused }
            .tvFocusable(
                shape = shape,
                focusScale = 1.02f,
                focusBorderWidth = 2.dp,
                focusBorderColor = if (selected) Color.White else Color(0xFFFF7A45),
                onClick = onClick
            )
            .clip(shape)
            .background(
                when {
                    selected && catFocused -> Color(0x5CFF5A1F)
                    selected -> Color(0x44FF5A1F)
                    catFocused -> Color(0x28FFFFFF)
                    else -> Color.Transparent
                }
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (selected) Icons.Rounded.FolderOpen else Icons.Rounded.Folder,
            contentDescription = null,
            tint = if (selected) Color(0xFFFF7A45) else Color(0xAAFFFFFF),
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            color = if (selected) Color.White else Color(0xCCFFFFFF),
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
internal fun PlayerIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false
) {
    val size = if (emphasized) 54.dp else 44.dp
    Box(
        modifier = modifier
            .size(size)
            .tvFocusable(
                shape = CircleShape,
                focusBorderColor = if (emphasized) Color.White else Color(0xFFFF7A45),
                onClick = onClick
            )
            .clip(CircleShape)
            .background(if (emphasized) Color(0xFFFF5A1F) else Color(0x55FFFFFF)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(if (emphasized) 28.dp else 22.dp)
        )
    }
}

@Composable
internal fun PlayerActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .tvFocusable(
                shape = RoundedCornerShape(12.dp),
                focusBorderColor = Color(0xFFFF7A45),
                onClick = onClick
            )
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x55182234))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        Text(text = label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
internal fun TrackPickerOverlay(
    title: String,
    tracks: List<TrackOption>,
    includeOffOption: Boolean,
    offLabel: String,
    emptyLabel: String,
    onSelect: (TrackOption?) -> Unit,
    onDismiss: () -> Unit
) {
    val firstFocus = remember { FocusRequester() }
    val trackListState = rememberLazyListState()
    val selectedTrackIdx = remember(tracks) { tracks.indexOfFirst { it.isSelected } }

    LaunchedEffect(tracks, includeOffOption) {
        val scrollTarget = if (selectedTrackIdx >= 0) {
            selectedTrackIdx + if (includeOffOption) 1 else 0
        } else 0
        runCatching { trackListState.scrollToItem((scrollTarget - 1).coerceAtLeast(0)) }
        delay(70L)
        runCatching { firstFocus.requestFocus() }
    }

    BackHandler(enabled = true) {
        onDismiss()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB3000000))
            .focusProperties { canFocus = false }
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown &&
                    (ev.key == Key.DirectionLeft || ev.key == Key.Escape || ev.key == Key.Back)
                ) {
                    onDismiss()
                    true
                } else {
                    false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(420.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xF50B0D11))
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(20.dp))
                .padding(22.dp)
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(14.dp))
            if (tracks.isEmpty() && !includeOffOption) {
                Text(text = emptyLabel, color = Color(0xAAFFFFFF), fontSize = 14.sp)
            } else {
                val selectedIdx = tracks.indexOfFirst { it.isSelected }
                LazyColumn(state = trackListState, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (includeOffOption) {
                        item(key = "track_off") {
                            val noneSelected = tracks.none { it.isSelected }
                            val mod = if (noneSelected) Modifier.focusRequester(firstFocus) else Modifier
                            TrackRowItem(
                                label = offLabel,
                                selected = noneSelected,
                                modifier = mod,
                                onClick = { onSelect(null) }
                            )
                        }
                    }
                    items(tracks.size, key = { tracks[it].id }) { idx ->
                        val track = tracks[idx]
                        val shouldFocus = if (selectedIdx >= 0) idx == selectedIdx else (!includeOffOption && idx == 0)
                        val mod = if (shouldFocus) Modifier.focusRequester(firstFocus) else Modifier
                        TrackRowItem(
                            label = track.label,
                            selected = track.isSelected,
                            modifier = mod,
                            onClick = { onSelect(track) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackRowItem(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .tvFocusable(
                shape = RoundedCornerShape(12.dp),
                focusBorderColor = if (selected) Color.White else Color(0xFFFF7A45),
                onClick = onClick
            )
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Color(0xFFFF5A1F) else Color(0x26FFFFFF))
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Text(text = "✓", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

internal fun aspectModeLabel(mode: VideoAspectMode, strings: AppStrings): String = when (mode) {
    VideoAspectMode.FIT -> strings.aspectFit
    VideoAspectMode.ZOOM -> strings.aspectZoom
    VideoAspectMode.FILL -> strings.aspectFill
    VideoAspectMode.FIXED_WIDTH -> strings.aspectWidth
}

internal fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}


@Composable
internal fun EpisodesDrawerOverlay(
    seriesSeasons: Map<Int, List<SeriesEpisode>>,
    seriesUid: String,
    fallbackThumbUrl: String,
    currentEpisodeUid: String,
    seriesHistory: Map<String, WatchHistoryEntity>,
    strings: AppStrings,
    onSelectEpisode: (SeriesEpisode) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalTiendaColors.current
    val sortedSeasons = remember(seriesSeasons) {
        seriesSeasons.entries
            .filter { it.value.isNotEmpty() }
            .sortedBy { it.key }
    }
    val initialSeason = remember(sortedSeasons, seriesUid, currentEpisodeUid) {
        sortedSeasons.firstOrNull { (_, eps) ->
            eps.any { "${seriesUid}_ep_${it.id}" == currentEpisodeUid }
        }?.key ?: sortedSeasons.firstOrNull()?.key ?: 1
    }
    var selectedSeason by remember(initialSeason) { mutableIntStateOf(initialSeason) }
    val episodes = remember(sortedSeasons, selectedSeason) {
        sortedSeasons.firstOrNull { it.key == selectedSeason }?.value.orEmpty()
    }
    val listState = rememberLazyListState()
    val targetEpFocus = remember { FocusRequester() }
    val activeIdx = remember(episodes, seriesUid, currentEpisodeUid) {
        val found = episodes.indexOfFirst { "${seriesUid}_ep_${it.id}" == currentEpisodeUid }
        if (found >= 0) found else 0
    }

    LaunchedEffect(selectedSeason, episodes.size) {
        if (episodes.isNotEmpty()) {
            runCatching { listState.scrollToItem(activeIdx.coerceAtLeast(0)) }
            delay(70L)
            runCatching { targetEpFocus.requestFocus() }
        }
    }

    BackHandler(enabled = true) {
        onDismiss()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xB805070B),
                        0.45f to Color(0x6605070B),
                        0.72f to Color.Transparent
                    )
                )
            )
            .focusProperties { canFocus = false }
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown &&
                    (ev.key == Key.Escape || ev.key == Key.Back)
                ) {
                    onDismiss()
                    true
                } else {
                    false
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(460.dp)
                .padding(16.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0x94090C12))
                .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(20.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.episodes,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "${episodes.size}",
                    color = Color(0xB3FFFFFF),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (sortedSeasons.size > 1) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(sortedSeasons, key = { it.key }) { (seasonNum, _) ->
                        val isSelected = seasonNum == selectedSeason
                        Box(
                            modifier = Modifier
                                .tvFocusable(
                                    shape = RoundedCornerShape(999.dp),
                                    focusScale = 1.04f,
                                    focusBorderColor = Color.White,
                                    onClick = { selectedSeason = seasonNum }
                                )
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (isSelected) c.accent else Color(0x22FFFFFF))
                                .border(
                                    1.dp,
                                    if (isSelected) c.accent else Color(0x30FFFFFF),
                                    RoundedCornerShape(999.dp)
                                )
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = "${strings.season} $seasonNum",
                                color = if (isSelected) Color.White else Color(0xDDFFFFFF),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionRight) {
                            onDismiss()
                            true
                        } else {
                            false
                        }
                    },
                verticalArrangement = Arrangement.spacedBy(9.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(episodes.size, key = { idx -> episodes[idx].id }) { idx ->
                    val ep = episodes[idx]
                    val epUid = "${seriesUid}_ep_${ep.id}"
                    val isCurrent = epUid == currentEpisodeUid
                    val hist = seriesHistory[epUid]
                    val pct = if (hist != null && hist.durationMs > 0L) {
                        (hist.positionMs.toFloat() / hist.durationMs.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    val thumbUrl = ep.thumbnailUrl.ifBlank { fallbackThumbUrl }
                    val rowMod = if (idx == activeIdx) {
                        Modifier
                            .fillMaxWidth()
                            .focusRequester(targetEpFocus)
                    } else {
                        Modifier.fillMaxWidth()
                    }
                    Row(
                        modifier = rowMod
                            .tvFocusable(
                                shape = RoundedCornerShape(14.dp),
                                focusScale = 1.02f,
                                focusBorderColor = Color.White,
                                onClick = { onSelectEpisode(ep) }
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isCurrent) c.accentSoft else Color(0x1CFFFFFF))
                            .border(
                                1.dp,
                                if (isCurrent) c.accent else Color(0x26FFFFFF),
                                RoundedCornerShape(14.dp)
                            )
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(106.dp)
                                .height(60.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0x38000000))
                        ) {
                            if (thumbUrl.isNotBlank()) {
                                val thumbContext = LocalContext.current
                                val thumbRequest = remember(thumbUrl) {
                                    ImageRequest.Builder(thumbContext)
                                        .data(thumbUrl)
                                        .size(212, 120)
                                        .crossfade(false)
                                        .build()
                                }
                                AsyncImage(
                                    model = thumbRequest,
                                    contentDescription = ep.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(5.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xB8000000))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "E${ep.episodeNumber}",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            if (pct > 0.02f) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .background(Color(0x55000000))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(pct)
                                            .fillMaxHeight()
                                            .background(c.accent)
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = ep.title.ifBlank { "${strings.episode} ${ep.episodeNumber}" },
                                color = Color.White,
                                fontSize = 13.5.sp,
                                fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isCurrent) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(c.accent)
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "PLAYING",
                                            color = Color.White,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                                if (ep.duration.isNotBlank()) {
                                    Text(
                                        text = ep.duration,
                                        color = Color(0xB3FFFFFF),
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildExternalVideoIntent(streamUrl: String, title: String): Intent {
    val uri = Uri.parse(streamUrl)
    return Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "video/*")
        putExtra("title", title)
        putExtra(Intent.EXTRA_TITLE, title)
        putExtra("return_result", true)
        putExtra("from_start", false)
    }
}
