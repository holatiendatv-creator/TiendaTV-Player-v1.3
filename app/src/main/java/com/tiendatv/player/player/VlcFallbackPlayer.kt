package com.tiendatv.player.player

import android.net.Uri
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Subtitles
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.tiendatv.player.config.AppConfig
import com.tiendatv.player.data.local.UserSettings
import com.tiendatv.player.ui.components.GlassPillButton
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
 * Uses SurfaceView (textureView = false) to avoid the MediaTek Firestick U/V chroma-swap bug,
 * includes a built-in stall/error reconnect watchdog, auto-resume, audio/subtitle cycling,
 * periodic progress persistence, and full TV D-pad controls.
 */
@Composable
fun VlcFallbackPlayer(
    request: PlaybackRequest,
    settings: UserSettings,
    strings: AppStrings,
    hasNextEpisode: Boolean,
    onNextEpisode: () -> Unit,
    onSaveProgress: (positionMs: Long, durationMs: Long) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val c = LocalTiendaColors.current

    val latestOnSaveProgress by rememberUpdatedState(onSaveProgress)
    val latestOnNextEpisode by rememberUpdatedState(onNextEpisode)
    val latestHasNextEpisode by rememberUpdatedState(hasNextEpisode)
    val latestAutoNext by rememberUpdatedState(settings.autoPlayNextEpisode)

    var isPlaying by remember(request.uid) { mutableStateOf(false) }
    var isBuffering by remember(request.uid) { mutableStateOf(true) }
    var errorMessage by remember(request.uid) { mutableStateOf<String?>(null) }
    var currentPosMs by remember(request.uid) { mutableLongStateOf(request.resumePositionMs.coerceAtLeast(0L)) }
    var durationMs by remember(request.uid) { mutableLongStateOf(0L) }
    var showHud by remember(request.uid) { mutableStateOf(true) }
    var lastInteractionMs by remember(request.uid) { mutableLongStateOf(System.currentTimeMillis()) }
    var audioTrackLabel by remember(request.uid) { mutableStateOf("") }
    var subtitleTrackLabel by remember(request.uid) { mutableStateOf("") }
    var reconnectCount by remember(request.uid) { mutableIntStateOf(0) }
    var reconnectTrigger by remember(request.uid) { mutableIntStateOf(0) }

    val rootFocus = remember { FocusRequester() }
    val playPauseFocus = remember { FocusRequester() }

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
    var endedHandled by remember(request.uid) { mutableStateOf(false) }

    fun pokeHud() {
        showHud = true
        lastInteractionMs = System.currentTimeMillis()
    }

    fun startStream(resumeAtMs: Long) {
        errorMessage = null
        isBuffering = true
        endedHandled = false
        appliedInitialResume = resumeAtMs <= 5_000L
        runCatching {
            mediaPlayer.stop()
            val media = Media(libVLC, Uri.parse(request.streamUrl)).apply {
                setHWDecoderEnabled(!settings.preferSoftwareDecoder, false)
                addOption(":network-caching=$networkCacheMs")
                addOption(":http-user-agent=${AppConfig.STREAM_USER_AGENT}")
                addOption(":http-reconnect")
            }
            mediaPlayer.media = media
            media.release()
            mediaPlayer.play()
        }.onFailure { err ->
            isBuffering = false
            errorMessage = err.message ?: "Playback error"
        }
    }

    fun seekBy(deltaMs: Long) {
        val dur = mediaPlayer.length.coerceAtLeast(durationMs)
        val cur = mediaPlayer.time.coerceAtLeast(currentPosMs)
        val target = if (dur > 0L) (cur + deltaMs).coerceIn(0L, dur) else (cur + deltaMs).coerceAtLeast(0L)
        runCatching { mediaPlayer.time = target }
        currentPosMs = target
        pokeHud()
    }

    fun cycleAudioTrack() {
        runCatching {
            val tracks = mediaPlayer.audioTracks?.filter { it.id >= 0 } ?: return
            if (tracks.isEmpty()) return
            val curId = mediaPlayer.audioTrack
            val idx = tracks.indexOfFirst { it.id == curId }
            val next = tracks[(idx + 1) % tracks.size]
            mediaPlayer.audioTrack = next.id
            audioTrackLabel = next.name.orEmpty()
        }
        pokeHud()
    }

    fun cycleSubtitleTrack() {
        runCatching {
            val tracks = mediaPlayer.spuTracks?.toList().orEmpty()
            if (tracks.isEmpty()) return
            val curId = mediaPlayer.spuTrack
            val idx = tracks.indexOfFirst { it.id == curId }
            val next = tracks[(idx + 1) % tracks.size]
            mediaPlayer.spuTrack = next.id
            subtitleTrackLabel = if (next.id < 0) strings.off else next.name.orEmpty()
        }
        pokeHud()
    }

    DisposableEffect(mediaPlayer, libVLC) {
        StreamDiagnostics.recordEngineSwitch(
            request.resumePositionMs.coerceAtLeast(0L),
            "Embedded LibVLC (in-app)"
        )
        mediaPlayer.setEventListener { event ->
            when (event.type) {
                MediaPlayer.Event.Playing -> {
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
            val finalPos = runCatching { mediaPlayer.time }.getOrDefault(currentPosMs).coerceAtLeast(0L)
            val finalDur = runCatching { mediaPlayer.length }.getOrDefault(durationMs).coerceAtLeast(0L)
            if (finalPos > 3_000L && finalDur > 0L) {
                latestOnSaveProgress(finalPos, finalDur)
            }
            runCatching {
                mediaPlayer.setEventListener(null)
                mediaPlayer.stop()
                mediaPlayer.detachViews()
                mediaPlayer.release()
            }
            runCatching { libVLC.release() }
        }
    }

    // Automatic reconnect on LibVLC error
    LaunchedEffect(reconnectTrigger) {
        if (reconnectTrigger > 0) {
            delay(1_800L)
            startStream(currentPosMs)
        }
    }

    // Position ticker + 15s progress persistence + 25s stall watchdog
    LaunchedEffect(request.uid, mediaPlayer) {
        var lastSaveMs = System.currentTimeMillis()
        var stallSec = 0
        var lastTickPos = -1L
        while (true) {
            val pos = runCatching { mediaPlayer.time }.getOrDefault(currentPosMs).coerceAtLeast(0L)
            val dur = runCatching { mediaPlayer.length }.getOrDefault(durationMs).coerceAtLeast(0L)
            if (pos > 0L) currentPosMs = pos
            if (dur > 0L) durationMs = dur

            val now = System.currentTimeMillis()
            if (isPlaying && dur > 0L && now - lastSaveMs >= 15_000L) {
                lastSaveMs = now
                latestOnSaveProgress(pos, dur)
            }
            // Watchdog: if stuck buffering with no progress for 25s, reconnect cleanly
            if (isBuffering && errorMessage == null) {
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

    // Auto-hide HUD after 5.5s of inactivity while playing
    LaunchedEffect(showHud, lastInteractionMs, isPlaying) {
        if (showHud && isPlaying && errorMessage == null) {
            delay(5_500L)
            showHud = false
            runCatching { rootFocus.requestFocus() }
        }
    }

    LaunchedEffect(showHud) {
        delay(60L)
        runCatching {
            if (showHud) playPauseFocus.requestFocus() else rootFocus.requestFocus()
        }
    }

    BackHandler {
        if (showHud && errorMessage == null) {
            showHud = false
            runCatching { rootFocus.requestFocus() }
        } else {
            val pos = runCatching { mediaPlayer.time }.getOrDefault(currentPosMs).coerceAtLeast(0L)
            val dur = runCatching { mediaPlayer.length }.getOrDefault(durationMs).coerceAtLeast(0L)
            if (pos > 3_000L && dur > 0L) latestOnSaveProgress(pos, dur)
            onClose()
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
                when (ev.key) {
                    Key.MediaPlayPause, Key.Spacebar -> {
                        if (mediaPlayer.isPlaying) mediaPlayer.pause() else mediaPlayer.play()
                        pokeHud()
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
                    Key.DirectionCenter, Key.Enter, Key.DirectionUp, Key.DirectionDown -> {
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
                            onClick = onClose
                        )
                    }
                }
            }
        }

        // Sleek TiendaTV+ Glass OSD HUD
        AnimatedVisibility(
            visible = showHud && errorMessage == null,
            enter = fadeIn(),
            exit = fadeOut(),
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
                                Color(0xE0000000)
                            )
                        )
                    )
                    .padding(horizontal = 28.dp, vertical = 24.dp)
            ) {
                // Top title bar
                Column(modifier = Modifier.align(Alignment.TopStart)) {
                    Text(
                        text = request.title,
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (request.subtitle.isNotBlank()) {
                        Text(
                            text = request.subtitle,
                            color = Color(0xCCFFFFFF),
                            fontSize = 13.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Bottom progress bar + controls
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val fraction = if (durationMs > 0L) (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0x44FFFFFF))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(c.accent)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatVlcTime(currentPosMs),
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = formatVlcTime(durationMs),
                                color = Color(0xB3FFFFFF),
                                fontSize = 12.sp
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassPillButton(
                            text = strings.playPause,
                            icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            primary = true,
                            modifier = Modifier.focusRequester(playPauseFocus),
                            onClick = {
                                if (mediaPlayer.isPlaying) mediaPlayer.pause() else mediaPlayer.play()
                                pokeHud()
                            }
                        )
                        GlassPillButton(
                            text = "-10s",
                            icon = Icons.Rounded.Replay10,
                            darkGlass = true,
                            onClick = { seekBy(-10_000L) }
                        )
                        GlassPillButton(
                            text = "+10s",
                            icon = Icons.Rounded.Forward10,
                            darkGlass = true,
                            onClick = { seekBy(10_000L) }
                        )
                        GlassPillButton(
                            text = audioTrackLabel.ifBlank { strings.audioTracks },
                            icon = Icons.Rounded.Audiotrack,
                            darkGlass = true,
                            onClick = { cycleAudioTrack() }
                        )
                        GlassPillButton(
                            text = subtitleTrackLabel.ifBlank { strings.subtitles },
                            icon = Icons.Rounded.Subtitles,
                            darkGlass = true,
                            onClick = { cycleSubtitleTrack() }
                        )
                        if (hasNextEpisode) {
                            GlassPillButton(
                                text = strings.nextEpisode,
                                icon = Icons.Rounded.SkipNext,
                                darkGlass = true,
                                onClick = { onNextEpisode() }
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        GlassPillButton(
                            text = strings.back,
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            darkGlass = true,
                            onClick = {
                                val pos = runCatching { mediaPlayer.time }.getOrDefault(currentPosMs).coerceAtLeast(0L)
                                val dur = runCatching { mediaPlayer.length }.getOrDefault(durationMs).coerceAtLeast(0L)
                                if (pos > 3_000L && dur > 0L) latestOnSaveProgress(pos, dur)
                                onClose()
                            }
                        )
                    }
                }
            }
        }
    }
}

private fun formatVlcTime(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSec = ms / 1000L
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
}
