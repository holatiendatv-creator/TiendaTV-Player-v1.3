package com.tiendatv.player.player

import androidx.annotation.OptIn
import androidx.media3.common.TrackGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout

enum class BufferPreset(
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val bufferForPlaybackMs: Int,
    val bufferForPlaybackAfterRebufferMs: Int
) {
    LOW(
        minBufferMs = 25_000,
        maxBufferMs = 30_000,
        bufferForPlaybackMs = 1_500,
        bufferForPlaybackAfterRebufferMs = 3_500
    ),
    BALANCED(
        minBufferMs = 55_000,
        maxBufferMs = 60_000,
        bufferForPlaybackMs = 2_000,
        bufferForPlaybackAfterRebufferMs = 7_500
    ),
    HIGH(
        minBufferMs = 85_000,
        maxBufferMs = 90_000,
        bufferForPlaybackMs = 2_500,
        bufferForPlaybackAfterRebufferMs = 10_000
    ),
    MAX(
        minBufferMs = 115_000,
        maxBufferMs = 120_000,
        bufferForPlaybackMs = 3_000,
        bufferForPlaybackAfterRebufferMs = 12_000
    );

    companion object {
        fun fromName(name: String?): BufferPreset =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: BALANCED
    }
}

enum class LiveStreamFormat {
    AUTO,
    TS,
    HLS;

    companion object {
        fun fromName(name: String?): LiveStreamFormat =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: AUTO
    }
}

enum class SecureDnsMode {
    AUTO,
    CLOUDFLARE,
    GOOGLE,
    ADGUARD;

    companion object {
        fun fromName(name: String?): SecureDnsMode =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: AUTO
    }
}

enum class VideoAspectMode {
    FIT,
    ZOOM,
    FILL,
    FIXED_WIDTH;

    @OptIn(UnstableApi::class)
    fun toMedia3ResizeMode(): Int = when (this) {
        FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        FIXED_WIDTH -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
    }

    fun next(): VideoAspectMode {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    companion object {
        fun fromName(name: String?): VideoAspectMode =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: FIT
    }
}

data class PlaybackRequest(
    val uid: String,
    val mediaUid: String,
    val type: String,
    val title: String,
    val subtitle: String = "",
    val posterUrl: String = "",
    val streamUrl: String,
    val resumePositionMs: Long = 0L,
    val isLive: Boolean = false
)

data class TrackOption(
    val id: String,
    val label: String,
    val language: String,
    val isSelected: Boolean,
    val trackGroup: TrackGroup?,
    val trackIndex: Int
)

enum class PlaybackErrorKind {
    NONE,
    NOT_FOUND,
    ACCESS_LIMIT,
    SERVER_ERROR,
    NETWORK,
    FORMAT,
    UNKNOWN
}

data class PlayerUiState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = true,
    val isEnded: Boolean = false,
    val isReconnecting: Boolean = false,
    val reconnectAttempt: Int = 0,
    val maxReconnectAttempts: Int = 5,
    val errorMessage: String? = null,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val aspectMode: VideoAspectMode = VideoAspectMode.FIT,
    val audioTracks: List<TrackOption> = emptyList(),
    val subtitleTracks: List<TrackOption> = emptyList(),
    val videoInfoBadge: String = "",
    val bufferedSeconds: Int = 0,
    val hasUnsupportedVideoTrack: Boolean = false,
    val unsupportedVideoUid: String? = null,
    val errorHttpCode: Int? = null,
    val errorKind: PlaybackErrorKind = PlaybackErrorKind.NONE,
    val siblingFallbackTrigger: Int = 0
)
