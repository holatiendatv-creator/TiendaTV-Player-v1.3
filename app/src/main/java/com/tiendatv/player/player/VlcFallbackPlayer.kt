package com.tiendatv.player.player

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tiendatv.player.config.AppConfig
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

data class VlcFallbackState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = true,
    val isEnded: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val audioTracks: List<TrackOption> = emptyList(),
    val subtitleTracks: List<TrackOption> = emptyList(),
    val errorMessage: String? = null
)

/**
 * Global safety registry ensuring no LibVLC MediaPlayer can ever leak audio in the background
 * when the user presses Home, switches to another app, or turns off the TV.
 */
object VlcFallbackRegistry {
    @Volatile
    private var activePlayer: MediaPlayer? = null

    @Synchronized
    fun register(player: MediaPlayer) {
        if (activePlayer != null && activePlayer !== player) {
            try { activePlayer?.pause() } catch (_: Exception) {}
        }
        activePlayer = player
    }

    @Synchronized
    fun unregister(player: MediaPlayer) {
        if (activePlayer === player) {
            activePlayer = null
        }
    }

    @Synchronized
    fun pauseAnyActive() {
        try {
            if (activePlayer?.isPlaying == true) {
                activePlayer?.pause()
            }
        } catch (_: Exception) {
        }
    }

    @Synchronized
    fun releaseAnyActive() {
        try {
            activePlayer?.stop()
        } catch (_: Exception) {
        }
        activePlayer = null
    }
}

class VlcFallbackHandle(
    private val mediaPlayer: MediaPlayer,
    private val onTracksUpdated: () -> Unit
) {
    fun togglePlayPause() {
        try {
            if (mediaPlayer.isPlaying) mediaPlayer.pause() else mediaPlayer.play()
        } catch (_: Exception) {
        }
    }

    fun pause() {
        try {
            if (mediaPlayer.isPlaying) mediaPlayer.pause()
        } catch (_: Exception) {
        }
    }

    fun seekTo(targetMs: Long) {
        try {
            val dur = mediaPlayer.length
            val clamped = if (dur > 0L) targetMs.coerceIn(0L, dur) else targetMs.coerceAtLeast(0L)
            mediaPlayer.time = clamped
        } catch (_: Exception) {
        }
    }

    fun seekBy(deltaMs: Long) {
        try {
            val cur = mediaPlayer.time.coerceAtLeast(0L)
            seekTo(cur + deltaMs)
        } catch (_: Exception) {
        }
    }

    fun selectAudioTrack(trackId: Int) {
        try {
            mediaPlayer.audioTrack = trackId
            onTracksUpdated()
        } catch (_: Exception) {
        }
    }

    fun selectSubtitleTrack(trackId: Int) {
        try {
            mediaPlayer.spuTrack = trackId
            onTracksUpdated()
        } catch (_: Exception) {
        }
    }
}

private fun readVlcAudioTracks(mediaPlayer: MediaPlayer): List<TrackOption> {
    return try {
        val currentId = mediaPlayer.audioTrack
        val tracks = mediaPlayer.audioTracks ?: return emptyList()
        tracks.filter { it.id >= 0 }.mapIndexed { idx, desc ->
            val rawName = desc.name?.trim().orEmpty().ifBlank { "Audio ${idx + 1}" }
            TrackOption(
                id = "vlc_a_${desc.id}",
                label = rawName,
                language = rawName,
                isSelected = desc.id == currentId,
                trackGroup = null,
                trackIndex = desc.id
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun readVlcSubtitleTracks(mediaPlayer: MediaPlayer): List<TrackOption> {
    return try {
        val currentId = mediaPlayer.spuTrack
        val tracks = mediaPlayer.spuTracks ?: return emptyList()
        tracks.filter { it.id >= 0 }.mapIndexed { idx, desc ->
            val rawName = desc.name?.trim().orEmpty().ifBlank { "Subtitle ${idx + 1}" }
            TrackOption(
                id = "vlc_s_${desc.id}",
                label = rawName,
                language = rawName,
                isSelected = desc.id == currentId,
                trackGroup = null,
                trackIndex = desc.id
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}

/**
 * Dormant VOD-only LibVLC video surface.
 * Never instantiated during app startup, Live TV, or normal ExoPlayer playback.
 * Uses TextureView inside Compose to avoid SurfaceView black-screen issues on Firestick/MediaTek,
 * exposes full audio/subtitle track pickers, and pauses automatically on Activity backgrounding.
 */
@Composable
fun VlcFallbackVideoSurface(
    streamUrl: String,
    startPositionMs: Long,
    retryNonce: Int = 0,
    onHandleReady: (VlcFallbackHandle?) -> Unit,
    onStateChanged: (VlcFallbackState) -> Unit,
    onProgressPersist: (positionMs: Long, durationMs: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    key(streamUrl, retryNonce) {
        val holder = remember(streamUrl, retryNonce) {
            val args = arrayListOf(
                "--no-drop-late-frames",
                "--no-skip-frames",
                "--network-caching=3000",
                "--http-reconnect",
                "--aout=opensles",
                "--http-user-agent=${AppConfig.STREAM_USER_AGENT}"
            )
            val libVlc = LibVLC(context.applicationContext, args)
            val mediaPlayer = MediaPlayer(libVlc)
            Pair(libVlc, mediaPlayer)
        }

        DisposableEffect(streamUrl, retryNonce, lifecycleOwner) {
            val (libVlc, mediaPlayer) = holder
            var currentState = VlcFallbackState(isBuffering = true)
            var initialSeekDone = startPositionMs <= 3_000L
            var lastPersistMs = 0L

            fun emit(transform: (VlcFallbackState) -> VlcFallbackState) {
                currentState = transform(currentState)
                mainHandler.post { onStateChanged(currentState) }
            }

            fun refreshVlcTracks() {
                val aTracks = readVlcAudioTracks(mediaPlayer)
                val sTracks = readVlcSubtitleTracks(mediaPlayer)
                emit { it.copy(audioTracks = aTracks, subtitleTracks = sTracks) }
            }

            val handle = VlcFallbackHandle(mediaPlayer) { refreshVlcTracks() }
            VlcFallbackRegistry.register(mediaPlayer)

            val lifecycleObserver = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                    try {
                        if (mediaPlayer.isPlaying) mediaPlayer.pause()
                    } catch (_: Exception) {
                    }
                }
            }
            lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

            emit { VlcFallbackState(isBuffering = true, isEnded = false, errorMessage = null) }
            StreamDiagnostics.recordEngineSwitch(startPositionMs, "LibVLC (VOD fallback)")
            onHandleReady(handle)

            mediaPlayer.setEventListener { event ->
                when (event.type) {
                    MediaPlayer.Event.Opening -> {
                        emit { it.copy(isBuffering = true, isEnded = false, errorMessage = null) }
                    }
                    MediaPlayer.Event.Buffering -> {
                        val buffering = event.buffering < 99.5f
                        emit { it.copy(isBuffering = buffering) }
                    }
                    MediaPlayer.Event.ESAdded,
                    MediaPlayer.Event.ESSelected -> {
                        refreshVlcTracks()
                    }
                    MediaPlayer.Event.Playing -> {
                        if (!initialSeekDone) {
                            initialSeekDone = true
                            try {
                                mediaPlayer.time = startPositionMs
                            } catch (_: Exception) {
                            }
                        }
                        val dur = mediaPlayer.length.coerceAtLeast(0L)
                        val aTracks = readVlcAudioTracks(mediaPlayer)
                        val sTracks = readVlcSubtitleTracks(mediaPlayer)
                        emit {
                            it.copy(
                                isPlaying = true,
                                isBuffering = false,
                                isEnded = false,
                                durationMs = dur,
                                audioTracks = aTracks,
                                subtitleTracks = sTracks,
                                errorMessage = null
                            )
                        }
                    }
                    MediaPlayer.Event.Paused -> {
                        emit { it.copy(isPlaying = false, isBuffering = false) }
                    }
                    MediaPlayer.Event.TimeChanged -> {
                        val pos = event.timeChanged.coerceAtLeast(0L)
                        val dur = mediaPlayer.length.coerceAtLeast(0L)
                        emit { it.copy(positionMs = pos, durationMs = dur, isBuffering = false) }
                        val now = System.currentTimeMillis()
                        if (dur > 0L && now - lastPersistMs >= 10_000L) {
                            lastPersistMs = now
                            mainHandler.post { onProgressPersist(pos, dur) }
                        }
                    }
                    MediaPlayer.Event.LengthChanged -> {
                        val dur = event.lengthChanged.coerceAtLeast(0L)
                        emit { it.copy(durationMs = dur) }
                    }
                    MediaPlayer.Event.EncounteredError -> {
                        emit {
                            it.copy(
                                isPlaying = false,
                                isBuffering = false,
                                errorMessage = "LibVLC could not play this stream"
                            )
                        }
                    }
                    MediaPlayer.Event.EndReached -> {
                        emit { it.copy(isPlaying = false, isBuffering = false, isEnded = true) }
                    }
                }
            }

            onDispose {
                lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
                VlcFallbackRegistry.unregister(mediaPlayer)
                val pos = try { mediaPlayer.time.coerceAtLeast(0L) } catch (_: Exception) { 0L }
                val dur = try { mediaPlayer.length.coerceAtLeast(0L) } catch (_: Exception) { 0L }
                if (pos > 0L && dur > 0L) {
                    onProgressPersist(pos, dur)
                }
                onHandleReady(null)
                try {
                    mediaPlayer.setEventListener(null)
                    mediaPlayer.stop()
                    mediaPlayer.detachViews()
                    mediaPlayer.release()
                } catch (_: Exception) {
                }
                try {
                    libVlc.release()
                } catch (_: Exception) {
                }
            }
        }

        AndroidView(
            factory = { ctx ->
                VLCVideoLayout(ctx).also { layout ->
                    layout.isFocusable = false
                    layout.isFocusableInTouchMode = false
                    layout.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    val (libVlc, mediaPlayer) = holder
                    // useTextureView = true avoids SurfaceView Z-order black-screen bug on Firestick/Compose
                    mediaPlayer.attachViews(layout, null, true, true)
                    val media = Media(libVlc, Uri.parse(streamUrl)).apply {
                        setHWDecoderEnabled(true, false)
                        addOption(":network-caching=3000")
                        addOption(":http-reconnect")
                        addOption(":clock-jitter=0")
                    }
                    mediaPlayer.media = media
                    media.release()
                    mediaPlayer.play()
                }
            },
            modifier = modifier.fillMaxSize()
        )
    }
}
