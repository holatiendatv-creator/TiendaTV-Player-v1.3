package com.tiendatv.player.player

import android.net.Uri
import android.view.ViewGroup
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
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
    val errorMessage: String? = null
)

class VlcFallbackHandle(
    private val mediaPlayer: MediaPlayer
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
}

/**
 * Dormant VOD-only LibVLC video surface.
 * Never instantiated during app startup, Live TV, or normal ExoPlayer playback.
 * Uses key(streamUrl, retryNonce) so episode switches and retries always attach a fresh VLCVideoLayout.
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
            val handle = VlcFallbackHandle(mediaPlayer)
            Triple(libVlc, mediaPlayer, handle)
        }

        DisposableEffect(streamUrl, retryNonce) {
            val (libVlc, mediaPlayer, handle) = holder
            var currentState = VlcFallbackState(isBuffering = true)
            var initialSeekDone = startPositionMs <= 3_000L
            var lastPersistMs = 0L

            fun emit(transform: (VlcFallbackState) -> VlcFallbackState) {
                currentState = transform(currentState)
                mainHandler.post { onStateChanged(currentState) }
            }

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
                    MediaPlayer.Event.Playing -> {
                        if (!initialSeekDone) {
                            initialSeekDone = true
                            try {
                                mediaPlayer.time = startPositionMs
                            } catch (_: Exception) {
                            }
                        }
                        val dur = mediaPlayer.length.coerceAtLeast(0L)
                        emit {
                            it.copy(
                                isPlaying = true,
                                isBuffering = false,
                                isEnded = false,
                                durationMs = dur,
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
                    val (libVlc, mediaPlayer, _) = holder
                    mediaPlayer.attachViews(layout, null, true, false)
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
