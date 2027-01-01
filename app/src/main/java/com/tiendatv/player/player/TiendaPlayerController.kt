package com.tiendatv.player.player

import android.app.ActivityManager
import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import android.net.Uri
import androidx.media3.common.Format
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import java.io.IOException
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.extractor.ts.TsExtractor
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.upstream.DefaultAllocator
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.AdaptiveTrackSelection
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.tiendatv.player.config.AppConfig
import com.tiendatv.player.data.network.NetworkModule
import com.tiendatv.player.data.local.AppLanguage
import com.tiendatv.player.data.local.WatchStatsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Wraps AndroidX Media3 ExoPlayer with:
 * - Single-instance global audio guard (prevents any overlapping/background zombie streams)
 * - Hardware-accelerated decoding + automatic software decoder fallback
 * - Configurable buffer presets (Low / Balanced / High / Max)
 * - Automatic preferred audio track selection (Spanish default vs. English mode)
 * - Exponential-backoff automatic reconnect on dropped IPTV/VOD streams
 * - Live Audio & Subtitle track inspection and switching
 * - Periodic watch-progress persistence
 */
@OptIn(UnstableApi::class)
class TiendaPlayerController(
    context: Context,
    private val scope: CoroutineScope,
    private val bufferPreset: BufferPreset,
    private val liveStreamFormat: LiveStreamFormat = LiveStreamFormat.AUTO,
    private val preferSoftwareDecoder: Boolean,
    private val preferredLanguage: AppLanguage,
    private val defaultAudioLang: String = "auto",
    private val defaultSubtitleLang: String = "off",
    initialAspectMode: VideoAspectMode,
    private val isLiveMode: Boolean = false,
    private val onProgressPersist: (positionMs: Long, durationMs: Long) -> Unit
) {
    companion object {
        @Volatile
        private var activeController: TiendaPlayerController? = null

        /** Session-sticky set of live channel UIDs where HLS (.m3u8) rescued a stuttering .ts stream. */
        private val preferredHlsUids = java.util.Collections.synchronizedSet(HashSet<String>())
        /** Session-sticky set of live channel UIDs where the server rejected HLS (.m3u8) with 404/403. */
        private val unsupportedHlsUids = java.util.Collections.synchronizedSet(HashSet<String>())

        fun pauseAnyActive() {
            val current = synchronized(this) { activeController }
            current?.pauseForBackground()
        }

        fun releaseAnyActive() {
            val toRelease = synchronized(this) {
                val prev = activeController
                activeController = null
                prev
            }
            toRelease?.release()
        }
    }

    private val _uiState = MutableStateFlow(
        PlayerUiState(
            aspectMode = initialAspectMode,
            maxReconnectAttempts = AppConfig.MAX_PLAYER_RETRIES
        )
    )
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val trackSelector = if (isLiveMode) {
        DefaultTrackSelector(
            context.applicationContext,
            AdaptiveTrackSelection.Factory(
                25_000, // minDurationForQualityIncreaseMs (avoid premature upswitch on jitter)
                6_000,  // maxDurationForQualityDecreaseMs (drop quality fast on dips)
                15_000, // minDurationToRetainAfterDiscardMs
                0.70f   // bandwidthFraction
            )
        )
    } else {
        DefaultTrackSelector(context.applicationContext)
    }
    val exoPlayer: ExoPlayer

    private var currentRequest: PlaybackRequest? = null
    private var retryCount = 0
    private var retryJob: Job? = null
    private var stallWatchdogJob: Job? = null
    private var tickerJob: Job? = null
    private val appContext = context.applicationContext
    private var lastSavedAtMs = 0L
    private var watchSecondsAccum = 0L
    private var appliedAutoAudioForCurrentItem = false

    @Volatile
    private var isReleased = false

    @Volatile
    private var hudVisible = true

    // Forensic rolling throughput & stall tracking
    private var hasReachedReadyOnce = false
    private var hasRenderedFirstVideoFrame = false
    @Volatile
    private var forceSoftwareVideoForItem = preferSoftwareDecoder
    private var stallStartedAtMs = 0L
    private var lastLiveRecoverAtMs = 0L
    private var activeLiveUrl: String = ""
    @Volatile private var lastLoadWasSslError: Boolean = false
    @Volatile private var lastKnownVodPositionMs: Long = 0L
    private var currentLiveSpeed = 1.0f
    private val recentLiveStallTimes = ArrayDeque<Long>()
    private val liveSiblingStallTimes = ArrayDeque<Long>()
    private var bytesWindowCount = 0L
    private var bytesWindowStartMs = 0L
    @Volatile
    private var lastBytesTransferredAtMs = 0L
    @Volatile
    private var latestSpeedMbps = 0.0

    private val transferListener = object : TransferListener {
        override fun onTransferInitializing(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) = Unit

        override fun onTransferStart(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {
            if (!isNetwork) return
            val host = dataSpec.uri.host.orEmpty()
            if (host.isNotBlank()) StreamDiagnostics.updateHost(host)
            bytesWindowStartMs = System.currentTimeMillis()
            bytesWindowCount = 0L
        }

        override fun onBytesTransferred(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean, bytesTransferred: Int) {
            if (!isNetwork || bytesTransferred <= 0) return
            bytesWindowCount += bytesTransferred
            val now = System.currentTimeMillis()
            lastBytesTransferredAtMs = now
            val elapsed = now - bytesWindowStartMs
            if (elapsed >= 1_000L) {
                val mbps = (bytesWindowCount * 8.0) / (elapsed * 1000.0)
                latestSpeedMbps = mbps
                StreamDiagnostics.updateSpeed(mbps)
                bytesWindowStartMs = now
                bytesWindowCount = 0L
            }
        }

        override fun onTransferEnd(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) = Unit
    }

    private val analyticsListener = object : AnalyticsListener {
        override fun onVideoInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: DecoderReuseEvaluation?
        ) {
            val mime = format.sampleMimeType?.substringAfter("/")?.uppercase(Locale.ROOT) ?: "?"
            val fps = if (format.frameRate > 0f) " ${format.frameRate.toInt()}fps" else ""
            val br = if (format.bitrate > 0) String.format(Locale.US, " %.1fMbps", format.bitrate / 1_000_000.0) else ""
            StreamDiagnostics.updateVideoInfo("$mime ${format.width}x${format.height}$fps$br")
        }

        override fun onAudioInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: DecoderReuseEvaluation?
        ) {
            val mime = format.sampleMimeType?.substringAfter("/")?.uppercase(Locale.ROOT) ?: "?"
            val ch = if (format.channelCount > 0) " ${format.channelCount}ch" else ""
            val sr = if (format.sampleRate > 0) " ${format.sampleRate / 1000}kHz" else ""
            StreamDiagnostics.updateAudioInfo("$mime$ch$sr")
        }

        override fun onVideoDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long
        ) {
            StreamDiagnostics.updateDecoder(decoderName)
        }

        override fun onDroppedVideoFrames(
            eventTime: AnalyticsListener.EventTime,
            droppedFrames: Int,
            elapsedMs: Long
        ) {
            StreamDiagnostics.addDroppedFrames(droppedFrames)
        }

        override fun onLoadError(
            eventTime: AnalyticsListener.EventTime,
            loadEventInfo: LoadEventInfo,
            mediaLoadData: MediaLoadData,
            error: IOException,
            wasCanceled: Boolean
        ) {
            if (!wasCanceled) {
                var rootCause: Throwable = error
                while (true) {
                    val next = rootCause.cause
                    if (next == null || next === rootCause) break
                    rootCause = next
                }
                val rootName = rootCause.javaClass.simpleName
                if (rootName.contains("SSL", ignoreCase = true) ||
                    rootCause.message.orEmpty().contains("WRONG_VERSION_NUMBER", ignoreCase = true)
                ) {
                    lastLoadWasSslError = true
                }
                val detail = rootCause.message?.take(60).orEmpty()
                val msg = if (detail.isNotBlank()) "$rootName: $detail" else rootName
                StreamDiagnostics.recordLoadError(exoPlayer.currentPosition, msg)
            }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isReleased) return
            _uiState.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (isReleased) return
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    _uiState.update { it.copy(isBuffering = true) }
                    if (hasReachedReadyOnce && stallStartedAtMs == 0L) {
                        val nowMs = System.currentTimeMillis()
                        stallStartedAtMs = nowMs
                        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                        val bufSec = ((exoPlayer.bufferedPosition - pos).coerceAtLeast(0L) / 1000L).toInt()
                        StreamDiagnostics.recordStall(pos, bufSec, latestSpeedMbps)
                        if (currentRequest?.isLive == true && exoPlayer.playWhenReady && retryJob?.isActive != true) {
                            while (liveSiblingStallTimes.isNotEmpty() && nowMs - liveSiblingStallTimes.first() > 120_000L) {
                                liveSiblingStallTimes.removeFirst()
                            }
                            liveSiblingStallTimes.addLast(nowMs)
                            if (liveSiblingStallTimes.size >= 3) {
                                liveSiblingStallTimes.clear()
                                _uiState.update { it.copy(siblingFallbackTrigger = it.siblingFallbackTrigger + 1) }
                            }
                            while (recentLiveStallTimes.isNotEmpty() && nowMs - recentLiveStallTimes.first() > 90_000L) {
                                recentLiveStallTimes.removeFirst()
                            }
                            recentLiveStallTimes.addLast(nowMs)
                            if (recentLiveStallTimes.size >= 2) {
                                recentLiveStallTimes.clear()
                                scheduleReconnect("Repeated stalls (2 in 90s)")
                                return
                            }
                        }
                    }
                    if (currentRequest?.isLive == true && exoPlayer.playWhenReady) {
                        startLiveStallWatchdog()
                    }
                }
                Player.STATE_READY -> {
                    stallWatchdogJob?.cancel()
                    hasReachedReadyOnce = true
                    if (activeLiveUrl.isNotBlank()) {
                        MultiDnsFailover.markHealthy(activeLiveUrl)
                    }
                    if (currentRequest?.isLive == true && activeLiveUrl.endsWith(".m3u8", ignoreCase = true)) {
                        currentRequest?.uid?.let { preferredHlsUids.add(it) }
                    }
                    if (stallStartedAtMs > 0L) {
                        val nowMs = System.currentTimeMillis()
                        val stallMs = nowMs - stallStartedAtMs
                        stallStartedAtMs = 0L
                        lastLoadWasSslError = false
                        lastLiveRecoverAtMs = nowMs
                        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                        val bufSec = ((exoPlayer.bufferedPosition - pos).coerceAtLeast(0L) / 1000L).toInt()
                        StreamDiagnostics.recordRecovered(pos, stallMs, bufSec, latestSpeedMbps)
                    }
                    retryCount = 0
                    retryJob?.cancel()
                    _uiState.update {
                        it.copy(
                            isBuffering = false,
                            isEnded = false,
                            isReconnecting = false,
                            reconnectAttempt = 0,
                            errorMessage = null,
                            errorHttpCode = null,
                            errorKind = PlaybackErrorKind.NONE,
                            durationMs = exoPlayer.duration.coerceAtLeast(0L)
                        )
                    }
                    refreshTracks(exoPlayer.currentTracks)
                }
                Player.STATE_ENDED -> {
                    stallWatchdogJob?.cancel()
                    val req = currentRequest
                    if (req != null && req.isLive) {
                        scheduleReconnect("Stream ended unexpectedly")
                    } else {
                        _uiState.update { it.copy(isBuffering = false, isPlaying = false, isEnded = true) }
                        persistProgressNow()
                    }
                }
                Player.STATE_IDLE -> Unit
            }
        }

        override fun onRenderedFirstFrame() {
            hasRenderedFirstVideoFrame = true
        }

        override fun onTracksChanged(tracks: Tracks) {
            if (isReleased) return
            if (!appliedAutoAudioForCurrentItem) {
                applyLabelFallbackAudioPreference(tracks)
            }
            inspectVodVideoFallback(tracks)
            refreshTracks(tracks)
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (isReleased) return
            if (videoSize.width > 0 && videoSize.height > 0) {
                val badge = when {
                    videoSize.height >= 2160 -> "4K UHD"
                    videoSize.height >= 1080 -> "1080p HD"
                    videoSize.height >= 720 -> "720p HD"
                    else -> "${videoSize.height}p"
                }
                _uiState.update { it.copy(videoInfoBadge = badge) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (isReleased) return
            var cause: Throwable? = error.cause
            var httpCode: Int? = null
            var depth = 0
            while (cause != null && depth < 6) {
                if (cause is HttpDataSource.InvalidResponseCodeException) {
                    httpCode = cause.responseCode
                    break
                }
                cause = cause.cause
                depth++
            }
            val code = error.errorCode
            val kind = when {
                httpCode == 404 || httpCode == 410 -> PlaybackErrorKind.NOT_FOUND
                httpCode == 401 || httpCode == 403 -> PlaybackErrorKind.ACCESS_LIMIT
                httpCode != null && httpCode in 500..599 -> PlaybackErrorKind.SERVER_ERROR
                code in 3000..4999 -> PlaybackErrorKind.FORMAT
                code in 2000..2999 -> PlaybackErrorKind.NETWORK
                else -> PlaybackErrorKind.UNKNOWN
            }
            val httpTag = if (httpCode != null) " (HTTP $httpCode)" else ""
            val errMsg = "${error.errorCodeName}$httpTag: ${error.localizedMessage ?: "Playback error"}"
            StreamDiagnostics.recordLoadError(exoPlayer.currentPosition.coerceAtLeast(0L), errMsg.take(80))
            _uiState.update { it.copy(errorHttpCode = httpCode, errorKind = kind) }

            val req = currentRequest
            if (req != null && !req.isLive) {
                // Definitive HTTP 404/410 on VOD: show clear plain-language popup right away (no wasted retries)
                if (kind == PlaybackErrorKind.NOT_FOUND) {
                    retryJob?.cancel()
                    stallWatchdogJob?.cancel()
                    exoPlayer.stop()
                    exoPlayer.clearMediaItems()
                    _uiState.update {
                        it.copy(
                            isBuffering = false,
                            isReconnecting = false,
                            errorMessage = errMsg,
                            errorHttpCode = httpCode,
                            errorKind = kind
                        )
                    }
                    return
                }
                if (!_uiState.value.hasUnsupportedVideoTrack && kind == PlaybackErrorKind.FORMAT) {
                    val safePos = maxOf(exoPlayer.currentPosition.coerceAtLeast(0L), lastKnownVodPositionMs)
                    retryJob?.cancel()
                    stallWatchdogJob?.cancel()
                    exoPlayer.stop()
                    exoPlayer.clearMediaItems()
                    _uiState.update {
                        it.copy(
                            isBuffering = false,
                            isReconnecting = false,
                            currentPositionMs = safePos,
                            errorMessage = null,
                            errorHttpCode = httpCode,
                            errorKind = kind,
                            hasUnsupportedVideoTrack = true,
                            unsupportedVideoUid = req.uid
                        )
                    }
                    return
                }
            }
            scheduleReconnect(errMsg)
        }
    }

    init {
        // Atomically swap activeController under lock, then release previous player outside lock
        val previousController = synchronized(Companion) {
            val prev = activeController?.takeIf { it !== this }
            activeController = this
            prev
        }
        previousController?.release()

        val effectiveAudioLang = when (defaultAudioLang.lowercase(Locale.ROOT)) {
            "en" -> AppLanguage.EN
            "es" -> AppLanguage.ES
            "pt" -> AppLanguage.PT
            else -> preferredLanguage
        }
        val preferredAudioCodes = when (effectiveAudioLang) {
            AppLanguage.EN -> arrayOf("en", "eng", "en-US", "en-GB")
            AppLanguage.ES -> arrayOf("es", "spa", "es-419", "es-MX", "es-ES")
            AppLanguage.PT -> arrayOf("pt", "por", "pt-BR", "pt-PT")
        }

        val tsBuilder = trackSelector.buildUponParameters()
            .setPreferredAudioLanguages(*preferredAudioCodes)
            .setExceedAudioConstraintsIfNecessary(true)
            .setExceedVideoConstraintsIfNecessary(true)
            .setExceedRendererCapabilitiesIfNecessary(true)
        if (defaultSubtitleLang.equals("off", ignoreCase = true) || defaultSubtitleLang.isBlank()) {
            tsBuilder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            val subCodes = when (defaultSubtitleLang.lowercase(Locale.ROOT)) {
                "en" -> arrayOf("en", "eng", "en-US", "en-GB")
                "pt" -> arrayOf("pt", "por", "pt-BR", "pt-PT")
                else -> arrayOf("es", "spa", "es-419", "es-MX", "es-ES")
            }
            tsBuilder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            tsBuilder.setPreferredTextLanguages(*subCodes)
        }
        trackSelector.parameters = tsBuilder.build()

        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
            .setAllowedVideoJoiningTimeMs(5_000L)
            .setMediaCodecSelector(MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
                val decoders = MediaCodecSelector.DEFAULT.getDecoderInfos(
                    mimeType,
                    requiresSecureDecoder,
                    requiresTunnelingDecoder
                )
                if (forceSoftwareVideoForItem && mimeType.startsWith("video/")) {
                    decoders.sortedBy { info ->
                        val isSw = info.softwareOnly ||
                            info.name.startsWith("c2.android.", ignoreCase = true) ||
                            info.name.startsWith("OMX.google.", ignoreCase = true)
                        if (isSw) 0 else 1
                    }
                } else {
                    decoders
                }
            })
            .setExtensionRendererMode(
                if (preferSoftwareDecoder) {
                    DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
                } else {
                    DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
                }
            )

        // Dedicated Live TV vs. VOD buffer profiles:
        // - Live TV: fast channel zapping & low live-edge drift
        // - VOD (Movies/Series): deep time-prioritized cushion + 5s back-buffer for instant in-RAM audio switching
        val memClassMb = runCatching {
            (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.memoryClass ?: 256
        }.getOrDefault(256)
        val vodTargetBytes = when {
            memClassMb <= 192 -> 36 * 1024 * 1024
            memClassMb <= 384 -> 64 * 1024 * 1024
            else -> 160 * 1024 * 1024
        }

        val loadControl = if (isLiveMode) {
            val (liveMinMs, liveMaxMs, liveStartMs, liveRebufMs) = when (bufferPreset) {
                BufferPreset.LOW -> intArrayOf(6_000, 14_000, 1_200, 2_500)
                BufferPreset.HIGH -> intArrayOf(14_000, 32_000, 2_200, 5_500)
                BufferPreset.MAX -> intArrayOf(20_000, 45_000, 3_000, 7_000)
                else -> intArrayOf(10_000, 24_000, 1_800, 4_000)
            }
            DefaultLoadControl.Builder()
                .setAllocator(DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE))
                .setBufferDurationsMs(liveMinMs, liveMaxMs, liveStartMs, liveRebufMs)
                .setBackBuffer(3_000, false)
                .setTargetBufferBytes(C.LENGTH_UNSET)
                .setPrioritizeTimeOverSizeThresholds(true)
                .build()
        } else {
            DefaultLoadControl.Builder()
                .setAllocator(DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE))
                .setBufferDurationsMs(
                    bufferPreset.minBufferMs,
                    bufferPreset.maxBufferMs,
                    bufferPreset.bufferForPlaybackMs,
                    bufferPreset.bufferForPlaybackAfterRebufferMs
                )
                .setBackBuffer(5_000, true)
                .setTargetBufferBytes(vodTargetBytes)
                // Keep Firestick (<=384MB heap) strictly byte-capped to prevent OOM; allow full time cushion on Shield (>=512MB)
                .setPrioritizeTimeOverSizeThresholds(memClassMb >= 512)
                .build()
        }

        // OkHttpDataSource with IPv4-first DNS, pooled sockets, and stock VLC User-Agent
        val dataSourceFactory = OkHttpDataSource.Factory(
            if (isLiveMode) NetworkModule.streamClient else NetworkModule.vodStreamClient
        )
            .setUserAgent(AppConfig.STREAM_USER_AGENT)
            .setTransferListener(transferListener)

        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setTsExtractorFlags(
                DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                    DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS
            )
            .setTsExtractorTimestampSearchBytes(TsExtractor.DEFAULT_TIMESTAMP_SEARCH_BYTES * 2)

        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)
            .setLoadErrorHandlingPolicy(
                object : DefaultLoadErrorHandlingPolicy(if (isLiveMode) 10 else 3) {
                    override fun getRetryDelayMsFor(
                        loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo
                    ): Long {
                        val ex = loadErrorInfo.exception
                        val attempt = loadErrorInfo.errorCount.coerceAtLeast(1)
                        if (ex is HttpDataSource.InvalidResponseCodeException) {
                            val code = ex.responseCode
                            if (code == 401 || code == 403 || code == 410) {
                                // Fail out immediately on expired/unauthorized token so watchdog fetches fresh URL
                                return C.TIME_UNSET
                            }
                            // Retry transient IPTV edge 5xx/429 and live HLS rollover 404 in place without flushing RAM buffer
                            val isTransientHttp = code in 500..599 || code == 429 || (isLiveMode && code == 404)
                            if (isTransientHttp) {
                                return when (attempt) {
                                    1 -> 350L
                                    2 -> 700L
                                    3 -> 1_200L
                                    4 -> 2_000L
                                    else -> 3_000L
                                }
                            }
                        }
                        if (ex is HttpDataSource.HttpDataSourceException || ex is IOException) {
                            // Fast in-place socket recovery while existing RAM buffer keeps playing
                            return when (attempt) {
                                1 -> 350L
                                2 -> 700L
                                3 -> 1_200L
                                4 -> 2_000L
                                else -> 3_000L
                            }
                        }
                        return super.getRetryDelayMsFor(loadErrorInfo)
                    }
                }
            )

        exoPlayer = ExoPlayer.Builder(appContext)
            .setRenderersFactory(renderersFactory)
            .setLoadControl(loadControl)
            .setTrackSelector(trackSelector)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.CONTENT_TYPE_MOVIE)
            .build()
        exoPlayer.setAudioAttributes(audioAttributes, true)
        exoPlayer.setWakeMode(C.WAKE_MODE_NETWORK)
        exoPlayer.setHandleAudioBecomingNoisy(true)
        exoPlayer.videoChangeFrameRateStrategy = C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_ONLY_IF_SEAMLESS
        if (!isLiveMode) {
            exoPlayer.setSeekParameters(SeekParameters.CLOSEST_SYNC)
        }
        exoPlayer.playWhenReady = true
        exoPlayer.addListener(playerListener)
        exoPlayer.addAnalyticsListener(analyticsListener)
        startPositionTicker()
    }

    /**
     * Many IPTV movies/series label audio tracks by name ("English", "Latino", "Español")
     * without standard ISO language tags. This zero-overhead check runs once per item and
     * automatically picks the matching track if ExoPlayer's ISO selector couldn't match it.
     */
    private fun applyLabelFallbackAudioPreference(tracks: Tracks) {
        if (isReleased) return
        val keywords = when (preferredLanguage) {
            AppLanguage.EN -> listOf("en", "eng", "english", "inglés", "ingles", "usa", "original")
            AppLanguage.ES -> listOf("es", "spa", "español", "espanol", "latino", "lat", "castellano", "spanish")
            AppLanguage.PT -> listOf("pt", "por", "português", "portugues", "brasil", "br", "brazil")
        }
        val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
        if (audioGroups.isEmpty()) return

        appliedAutoAudioForCurrentItem = true

        // Log all discovered audio tracks (codec, channels, language, support, selected) for diagnostics
        val summaryParts = mutableListOf<String>()
        var anySelected = false
        var firstSupported: Pair<Tracks.Group, Int>? = null
        var preferredMatch: Pair<Tracks.Group, Int>? = null

        for (group in audioGroups) {
            for (i in 0 until group.length) {
                val fmt = group.getTrackFormat(i)
                val supported = group.isTrackSupported(i)
                val selected = group.isTrackSelected(i)
                if (selected) anySelected = true
                val mime = fmt.sampleMimeType?.substringAfter("/")?.uppercase(Locale.ROOT) ?: "?"
                val lang = fmt.language?.ifBlank { "und" } ?: "und"
                summaryParts.add("$mime/${fmt.channelCount}ch/$lang(${if (supported) "ok" else "no"}${if (selected) "*" else ""})")

                if (supported) {
                    if (firstSupported == null) firstSupported = group to i
                    if (preferredMatch == null) {
                        val combined = "${fmt.language.orEmpty()} ${fmt.label.orEmpty()}".lowercase(Locale.ROOT)
                        if (keywords.any { kw -> combined.contains(kw) }) {
                            preferredMatch = group to i
                        }
                    }
                }
            }
        }
        StreamDiagnostics.recordAudioTracks(
            exoPlayer.currentPosition,
            summaryParts.take(4).joinToString(", ")
        )

        // Also log video tracks so unsupported legacy codecs (DivX/XviD/MPEG-2) are immediately visible
        val videoParts = mutableListOf<String>()
        var hasAnyVideoTrack = false
        var anyVideoSupported = false
        tracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }.forEach { group ->
            for (i in 0 until group.length) {
                hasAnyVideoTrack = true
                val fmt = group.getTrackFormat(i)
                val supported = group.isTrackSupported(i)
                if (supported) anyVideoSupported = true
                val selected = group.isTrackSelected(i)
                val mime = fmt.sampleMimeType?.substringAfter("/")?.uppercase(Locale.ROOT) ?: "?"
                val res = if (fmt.width > 0 && fmt.height > 0) "${fmt.width}x${fmt.height}" else "?"
                videoParts.add("$mime/$res(${if (supported) "ok" else "no"}${if (selected) "*" else ""})")
            }
        }
        if (videoParts.isNotEmpty()) {
            StreamDiagnostics.recordVideoTracks(
                exoPlayer.currentPosition,
                videoParts.take(3).joinToString(", ")
            )
        }
        // Trigger dormant LibVLC VOD fallback ONLY when VOD has video track(s) that ExoPlayer/device cannot decode
        val needsExternalPlayer = !(currentRequest?.isLive ?: true) && hasAnyVideoTrack && !anyVideoSupported
        if (needsExternalPlayer) {
            _uiState.update { it.copy(hasUnsupportedVideoTrack = true, unsupportedVideoUid = currentRequest?.uid) }
        }

        // 1. Prefer matching language track if found
        val target = preferredMatch ?: if (!anySelected) firstSupported else null
        if (target != null && !target.first.isTrackSelected(target.second)) {
            val override = TrackSelectionOverride(target.first.mediaTrackGroup, target.second)
            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                .buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                .setOverrideForType(override)
                .build()
        }
    }

    fun isSameStreamActive(uid: String): Boolean {
        if (isReleased) return false
        val req = currentRequest ?: return false
        if (req.uid != uid) return false
        val state = exoPlayer.playbackState
        return state == Player.STATE_READY || state == Player.STATE_BUFFERING
    }

    fun playIfNotActive(request: PlaybackRequest) {
        if (isSameStreamActive(request.uid)) {
            currentRequest = request
            if (!exoPlayer.playWhenReady) {
                exoPlayer.playWhenReady = true
            }
            return
        }
        play(request)
    }

    fun stopPreview() {
        if (isReleased) return
        retryJob?.cancel()
        stallWatchdogJob?.cancel()
        currentRequest = null
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
    }

    fun play(request: PlaybackRequest, skipLegacyExtAutoVlc: Boolean = false) {
        if (isReleased) return
        currentRequest = request
        retryCount = 0
        appliedAutoAudioForCurrentItem = false
        hasReachedReadyOnce = false
        hasRenderedFirstVideoFrame = false
        forceSoftwareVideoForItem = preferSoftwareDecoder
        stallStartedAtMs = 0L
        lastLoadWasSslError = false
        lastKnownVodPositionMs = if (request.isLive) 0L else request.resumePositionMs.coerceAtLeast(0L)
        lastLiveRecoverAtMs = 0L
        recentLiveStallTimes.clear()
        if (currentLiveSpeed != 1.0f) {
            currentLiveSpeed = 1.0f
            exoPlayer.setPlaybackSpeed(1.0f)
        }
        latestSpeedMbps = 0.0
        val initHost = runCatching { Uri.parse(request.streamUrl).host.orEmpty() }.getOrDefault("")
        StreamDiagnostics.startSession(request.title, request.isLive, bufferPreset.name, initHost)
        retryJob?.cancel()
        stallWatchdogJob?.cancel()
        _uiState.update { it.copy(hasUnsupportedVideoTrack = false, unsupportedVideoUid = null) }

        // Cleanly stop previous stream before loading the new one
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .build()

        _uiState.update {
            it.copy(
                isBuffering = true,
                isEnded = false,
                isReconnecting = false,
                reconnectAttempt = 0,
                errorMessage = null,
                errorHttpCode = null,
                errorKind = PlaybackErrorKind.NONE,
                videoInfoBadge = ""
            )
        }

        if (!request.isLive && !skipLegacyExtAutoVlc) {
            val cleanPath = request.streamUrl.substringBefore('?').substringBefore('#').lowercase(Locale.ROOT)
            val legacyExts = listOf(".avi", ".divx", ".wmv", ".flv", ".mpg", ".mpeg", ".vob", ".asf", ".rmvb")
            if (legacyExts.any { cleanPath.endsWith(it) }) {
                _uiState.update { it.copy(isBuffering = false, hasUnsupportedVideoTrack = true, unsupportedVideoUid = request.uid) }
                return
            }
        }

        val resolvedUrl = if (request.isLive) {
            resolveInitialLiveUrl(request.uid, request.streamUrl)
        } else {
            request.streamUrl
        }
        val initialUrl = MultiDnsFailover.applyStickyOrigin(resolvedUrl)
        activeLiveUrl = initialUrl
        val engFmt = when {
            !request.isLive -> "ExoPlayer · VOD"
            initialUrl.endsWith(".m3u8", ignoreCase = true) -> "ExoPlayer · HLS (.m3u8)"
            else -> "ExoPlayer · MPEG-TS (.ts)"
        }
        StreamDiagnostics.updateEngineFormat(engFmt)
        val effectiveHost = runCatching { Uri.parse(initialUrl).host.orEmpty() }.getOrDefault("")
        if (effectiveHost.isNotBlank()) StreamDiagnostics.updateHost(effectiveHost)
        val mediaItem = MediaItem.Builder()
            .setUri(initialUrl)
            .build()

        val startPos = if (!request.isLive && request.resumePositionMs > 5_000L) request.resumePositionMs else C.TIME_UNSET
        exoPlayer.setMediaItem(mediaItem, startPos)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    fun pauseForBackground() {
        if (isReleased) return
        retryJob?.cancel()
        stallWatchdogJob?.cancel()
        if (exoPlayer.isPlaying) {
            persistProgressNow()
            exoPlayer.pause()
        }
    }

    fun retryManual(overrideRequest: PlaybackRequest? = null, forceExo: Boolean = false) {
        if (isReleased) return
        val req = overrideRequest ?: currentRequest ?: return
        val resumeAt = if (req.isLive) 0L else exoPlayer.currentPosition.coerceAtLeast(req.resumePositionMs)
        if (forceExo) {
            play(req.copy(resumePositionMs = resumeAt), skipLegacyExtAutoVlc = true)
        } else {
            play(req.copy(resumePositionMs = resumeAt))
        }
    }

    private fun resolveInitialLiveUrl(uid: String, rawUrl: String): String {
        val wantHls = when (liveStreamFormat) {
            LiveStreamFormat.HLS -> true
            LiveStreamFormat.TS -> false
            LiveStreamFormat.AUTO -> preferredHlsUids.contains(uid)
        }
        return when {
            wantHls && rawUrl.endsWith(".ts", ignoreCase = true) -> rawUrl.dropLast(3) + ".m3u8"
            !wantHls && liveStreamFormat == LiveStreamFormat.TS && rawUrl.endsWith(".m3u8", ignoreCase = true) ->
                rawUrl.dropLast(5) + ".ts"
            else -> rawUrl
        }
    }

    private fun liveRebufferTargetMs(): Long = when (bufferPreset) {
        BufferPreset.LOW -> 2_500L
        BufferPreset.HIGH -> 5_500L
        BufferPreset.MAX -> 7_000L
        else -> 4_000L
    }

    private fun startLiveStallWatchdog() {
        if (stallWatchdogJob?.isActive == true) return
        val timeoutMs = if (hasReachedReadyOnce) (liveRebufferTargetMs() + 8_000L) else 15_000L
        val startBufMs = (exoPlayer.bufferedPosition - exoPlayer.currentPosition).coerceAtLeast(0L)
        stallWatchdogJob = scope.launch {
            delay(timeoutMs)
            if (isReleased) return@launch
            val req = currentRequest ?: return@launch
            if (req.isLive && exoPlayer.playWhenReady && exoPlayer.playbackState == Player.STATE_BUFFERING) {
                val nowBufMs = (exoPlayer.bufferedPosition - exoPlayer.currentPosition).coerceAtLeast(0L)
                // If the buffer is actively growing toward the rebuffer target, grant one 6s grace window
                if (nowBufMs - startBufMs >= 600L) {
                    delay(6_000L)
                    if (isReleased) return@launch
                    if (exoPlayer.playWhenReady && exoPlayer.playbackState == Player.STATE_BUFFERING) {
                        scheduleReconnect("Live stream stalled — reconnecting")
                    }
                } else {
                    scheduleReconnect("Live stream stalled — reconnecting")
                }
            }
        }
    }

    private fun scheduleReconnect(reason: String) {
        if (isReleased) return
        val req = currentRequest ?: return
        stallWatchdogJob?.cancel()
        // For VOD, stop after MAX_PLAYER_RETRIES. For Live TV (e.g., PPV spikes / 403 resets),
        // never give up permanently—keep recovering cleanly every 15s until the stream returns.
        if (!req.isLive && retryCount >= AppConfig.MAX_PLAYER_RETRIES) {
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
        StreamDiagnostics.recordReconnect(
            exoPlayer.currentPosition.coerceAtLeast(0L),
            retryCount,
            reason.take(48)
        )
        val delayMs = when (retryCount) {
            1 -> 1_500L
            2 -> 3_000L
            3 -> 5_000L
            4 -> 8_000L
            5 -> 12_000L
            else -> 15_000L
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
        retryJob = scope.launch {
            delay(delayMs)
            if (isReleased) return@launch
            if (!req.isLive) {
                runCatching { NetworkModule.vodStreamClient.connectionPool.evictAll() }
            }
            val resumeAt = if (req.isLive) 0L else maxOf(
                exoPlayer.currentPosition.coerceAtLeast(0L),
                lastKnownVodPositionMs,
                req.resumePositionMs.coerceAtLeast(0L)
            )
            val baseLiveUrl = if (req.isLive) resolveInitialLiveUrl(req.uid, req.streamUrl) else req.streamUrl
            val reconnectUrl = if (req.isLive && liveStreamFormat == LiveStreamFormat.AUTO) {
                val hlsBlocked = unsupportedHlsUids.contains(req.uid)
                val hlsSticky = preferredHlsUids.contains(req.uid) && !hlsBlocked
                val wantUpgradeToHls = !hlsBlocked && activeLiveUrl.endsWith(".ts", ignoreCase = true) && (
                    reason.startsWith("Repeated stalls") || reason.startsWith("Live video frozen") || retryCount % 2 == 1
                )
                when {
                    wantUpgradeToHls -> activeLiveUrl.dropLast(3) + ".m3u8"
                    hlsSticky && activeLiveUrl.endsWith(".m3u8", ignoreCase = true) -> activeLiveUrl // Keep working HLS sticky (no ping-pong back to .ts)
                    hlsBlocked && activeLiveUrl.endsWith(".m3u8", ignoreCase = true) -> activeLiveUrl.dropLast(5) + ".ts"
                    else -> baseLiveUrl
                }
            } else {
                baseLiveUrl
            }
            if (req.isLive) {
                val proto = if (reconnectUrl.endsWith(".m3u8", ignoreCase = true)) "HLS (.m3u8)" else "MPEG-TS (.ts)"
                StreamDiagnostics.updateEngineFormat("ExoPlayer · $proto")
                if (reconnectUrl != activeLiveUrl) {
                    StreamDiagnostics.recordEngineSwitch(0L, "Live failover -> $proto")
                }
            }
            var finalReconnectUrl = reconnectUrl
            val shouldRotateDns = MultiDnsFailover.hasBackups() && (
                retryCount >= 2 ||
                    unsupportedHlsUids.contains(req.uid) ||
                    preferredHlsUids.contains(req.uid) ||
                    finalReconnectUrl == activeLiveUrl
            )
            if (shouldRotateDns) {
                val nextOrigin = MultiDnsFailover.nextOriginFor(activeLiveUrl.ifBlank { finalReconnectUrl })
                if (nextOrigin != null) {
                    val rotated = MultiDnsFailover.rewriteToOrigin(finalReconnectUrl, nextOrigin)
                    if (rotated != finalReconnectUrl) {
                        finalReconnectUrl = rotated
                        val nextHost = runCatching { Uri.parse(nextOrigin).host.orEmpty() }.getOrDefault("")
                        StreamDiagnostics.updateHost(nextHost)
                        StreamDiagnostics.recordEngineSwitch(0L, "DNS Failover -> ${StreamDiagnostics.maskHost(nextHost)}")
                    }
                }
            }
            // If an https:// stream on a non-443 Xtream port (e.g. :8880) hit an SSL error, fall back to http://
            if (lastLoadWasSslError && finalReconnectUrl.startsWith("https://", ignoreCase = true)) {
                val parsedUri = runCatching { Uri.parse(finalReconnectUrl) }.getOrNull()
                if (parsedUri != null && parsedUri.port > 0 && parsedUri.port != 443) {
                    finalReconnectUrl = "http://" + finalReconnectUrl.substring(8)
                    StreamDiagnostics.recordEngineSwitch(resumeAt, "SSL port fallback -> HTTP")
                }
            }
            lastLoadWasSslError = false
            activeLiveUrl = finalReconnectUrl
            val mediaItem = MediaItem.Builder().setUri(finalReconnectUrl).build()
            val startPos = if (!req.isLive && resumeAt > 5_000L) resumeAt else C.TIME_UNSET
            stallStartedAtMs = 0L
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            exoPlayer.setMediaItem(mediaItem, startPos)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        }
    }

    fun togglePlayPause() {
        if (isReleased) return
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
            persistProgressNow()
        } else {
            exoPlayer.play()
        }
    }

    fun seekBy(deltaMs: Long) {
        if (isReleased || currentRequest?.isLive == true) return
        val duration = exoPlayer.duration.coerceAtLeast(0L)
        val target = (exoPlayer.currentPosition + deltaMs).coerceIn(0L, duration.coerceAtLeast(1L))
        exoPlayer.seekTo(target)
        _uiState.update { it.copy(currentPositionMs = target) }
    }

    fun seekTo(positionMs: Long) {
        if (isReleased || currentRequest?.isLive == true) return
        val duration = exoPlayer.duration.coerceAtLeast(0L)
        val target = positionMs.coerceIn(0L, duration.coerceAtLeast(1L))
        exoPlayer.seekTo(target)
        _uiState.update { it.copy(currentPositionMs = target) }
    }

    fun cycleAspectMode(): VideoAspectMode {
        val next = _uiState.value.aspectMode.next()
        _uiState.update { it.copy(aspectMode = next) }
        return next
    }

    fun selectAudioTrack(option: TrackOption) {
        if (isReleased) return
        val group = option.trackGroup ?: return
        val wasPlaying = exoPlayer.isPlaying
        val override = TrackSelectionOverride(group, option.trackIndex)
        // Switch audio track directly from the active RAM buffer (no seekTo flush / no HTTP reconnect)
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .setOverrideForType(override)
            .build()
        if (wasPlaying) {
            exoPlayer.play()
        }
        refreshTracks(exoPlayer.currentTracks)
    }

    fun selectSubtitleTrack(option: TrackOption?) {
        if (isReleased) return
        if (option == null || option.trackGroup == null) {
            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                .buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
        } else {
            val override = TrackSelectionOverride(option.trackGroup, option.trackIndex)
            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(override)
                .build()
        }
        refreshTracks(exoPlayer.currentTracks)
    }

    /**
     * Checks VOD video tracks on every track update (never runs on Live TV).
     * Immediately triggers dormant LibVLC fallback for legacy codecs (DivX/XviD/MPEG-4 ASP/MPEG-2)
     * or whenever the device reports no supported video decoder.
     */
    private fun inspectVodVideoFallback(tracks: Tracks) {
        val req = currentRequest ?: return
        if (req.isLive || _uiState.value.hasUnsupportedVideoTrack) return
        var hasAnyVideo = false
        var anySupported = false
        tracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }.forEach { group ->
            for (i in 0 until group.length) {
                hasAnyVideo = true
                if (group.isTrackSupported(i)) anySupported = true
            }
        }
        if (hasAnyVideo && !anySupported) {
            StreamDiagnostics.recordEngineSwitch(exoPlayer.currentPosition, "External Player (unsupported video)")
            _uiState.update { it.copy(hasUnsupportedVideoTrack = true, unsupportedVideoUid = currentRequest?.uid) }
        }
    }

    private fun refreshTracks(tracks: Tracks) {
        if (isReleased) return
        val audioList = mutableListOf<TrackOption>()
        val subtitleList = mutableListOf<TrackOption>()

        tracks.groups.forEachIndexed { gIdx, group ->
            if (group.type == C.TRACK_TYPE_AUDIO) {
                for (i in 0 until group.length) {
                    if (group.isTrackSupported(i)) {
                        val fmt = group.getTrackFormat(i)
                        val lang = fmt.language?.uppercase() ?: "UND"
                        val channels = if (fmt.channelCount > 2) " ${fmt.channelCount}.0" else ""
                        val friendlyLang = when (lang.lowercase()) {
                            "es", "spa", "es-419", "es-mx", "es-es" -> "Español"
                            "en", "eng", "en-us", "en-gb" -> "English"
                            "pt", "por", "pt-br" -> "Português"
                            "fr", "fre", "fra" -> "Français"
                            else -> lang
                        }
                        val label = fmt.label?.takeIf { it.isNotBlank() } ?: "$friendlyLang$channels"
                        audioList.add(
                            TrackOption(
                                id = "a_${gIdx}_$i",
                                label = label,
                                language = lang,
                                isSelected = group.isTrackSelected(i),
                                trackGroup = group.mediaTrackGroup,
                                trackIndex = i
                            )
                        )
                    }
                }
            } else if (group.type == C.TRACK_TYPE_TEXT) {
                for (i in 0 until group.length) {
                    if (group.isTrackSupported(i)) {
                        val fmt = group.getTrackFormat(i)
                        val lang = fmt.language?.uppercase() ?: "SUB"
                        val label = fmt.label?.takeIf { it.isNotBlank() } ?: lang
                        subtitleList.add(
                            TrackOption(
                                id = "s_${gIdx}_$i",
                                label = label,
                                language = lang,
                                isSelected = group.isTrackSelected(i),
                                trackGroup = group.mediaTrackGroup,
                                trackIndex = i
                            )
                        )
                    }
                }
            }
        }

        _uiState.update {
            it.copy(audioTracks = audioList, subtitleTracks = subtitleList)
        }
    }

    fun setHudVisible(visible: Boolean) {
        hudVisible = visible
        if (visible && !isReleased) {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val dur = exoPlayer.duration.coerceAtLeast(0L)
            _uiState.update { it.copy(currentPositionMs = pos, durationMs = dur) }
        }
    }

    private fun startPositionTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            var lastLivePosMs = -1L
            var silentFreezeSec = 0
            var vodBlackScreenSec = 0
            var vodSilentStallSec = 0
            var lastVodBufPosMs = -1L
            while (!isReleased) {
                val nowTickMs = System.currentTimeMillis()
                if (lastBytesTransferredAtMs > 0L && nowTickMs - lastBytesTransferredAtMs > 2_500L && latestSpeedMbps > 0.0) {
                    latestSpeedMbps = 0.0
                    StreamDiagnostics.updateSpeed(0.0)
                }
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val dur = exoPlayer.duration.coerceAtLeast(0L)
                if (currentRequest?.isLive == false && pos > 0L) {
                    lastKnownVodPositionMs = pos
                }
                val bufSec = ((exoPlayer.bufferedPosition - pos).coerceAtLeast(0L) / 1000L).toInt()
                val reqForTick = currentRequest
                val inVodCueWindow = reqForTick != null && !reqForTick.isLive && (
                    pos <= 200_000L || (dur > 300_000L && (dur - pos) <= 55_000L)
                )
                // Emit UI position updates while HUD is visible, buffering, or inside VOD Skip-Intro / End-Credits windows
                if (hudVisible || _uiState.value.isBuffering || inVodCueWindow) {
                    _uiState.update {
                        it.copy(currentPositionMs = pos, durationMs = dur, bufferedSeconds = bufSec)
                    }
                }
                // Layer 2 Watchdog: detect silent Live TV freezes (STATE_READY but position stuck & 0 Mbps)
                val req = currentRequest
                if (req != null && req.isLive && exoPlayer.playWhenReady && retryJob?.isActive != true) {
                    val pbState = exoPlayer.playbackState
                    if (pbState == Player.STATE_READY) {
                        // Imperceptible 0.96x live shock-absorber: quietly builds up to 7s of buffer to absorb server bitrate dips
                        if (exoPlayer.isPlaying) {
                            val recentlyRecovered = lastLiveRecoverAtMs > 0L && (System.currentTimeMillis() - lastLiveRecoverAtMs) < 40_000L
                            val desiredSpeed = when {
                                bufSec < 4 || (recentlyRecovered && bufSec < 7) -> 0.96f
                                bufSec >= 7 -> 1.0f
                                else -> currentLiveSpeed
                            }
                            if (desiredSpeed != currentLiveSpeed) {
                                currentLiveSpeed = desiredSpeed
                                exoPlayer.setPlaybackSpeed(desiredSpeed)
                            }
                        }
                        // True video-freeze watchdog: reconnects after 7s if playback position stops advancing (even if packets still trickle in)
                        if (pos == lastLivePosMs) {
                            silentFreezeSec++
                            if (silentFreezeSec >= 7) {
                                silentFreezeSec = 0
                                scheduleReconnect("Live video frozen — reconnecting")
                            }
                        } else {
                            lastLivePosMs = pos
                            silentFreezeSec = 0
                        }
                    } else {
                        silentFreezeSec = 0
                    }
                } else {
                    lastLivePosMs = -1L
                    silentFreezeSec = 0
                    if (currentLiveSpeed != 1.0f) {
                        currentLiveSpeed = 1.0f
                        exoPlayer.setPlaybackSpeed(1.0f)
                    }
                    // VOD silent-stall watchdog: recover cleanly at exact timestamp if buffer stops growing for 10s
                    if (req != null && !req.isLive && exoPlayer.playWhenReady && retryJob?.isActive != true &&
                        exoPlayer.playbackState == Player.STATE_BUFFERING
                    ) {
                        val curBufPos = exoPlayer.bufferedPosition.coerceAtLeast(pos)
                        if (lastVodBufPosMs < 0L || curBufPos - lastVodBufPosMs >= 500L) {
                            lastVodBufPosMs = curBufPos
                            vodSilentStallSec = 0
                        } else {
                            vodSilentStallSec++
                            if (vodSilentStallSec >= 15) {
                                vodSilentStallSec = 0
                                lastVodBufPosMs = -1L
                                runCatching { NetworkModule.vodStreamClient.connectionPool.evictAll() }
                                scheduleReconnect("VOD buffer stalled (15s) — reconnecting")
                            }
                        }
                    } else {
                        vodSilentStallSec = 0
                        lastVodBufPosMs = -1L
                    }
                    // VOD black-screen safety net: if audio advances for 5s with 0 rendered video frames
                    // (e.g. MediaTek OMX HW decoder choking on a specific H.264/HEVC profile), retry once
                    // with Android's built-in software video decoder before offering External Player.
                    if (req != null && !req.isLive && !_uiState.value.hasUnsupportedVideoTrack &&
                        exoPlayer.playbackState == Player.STATE_READY && exoPlayer.isPlaying && pos >= 2_500L && !hasRenderedFirstVideoFrame
                    ) {
                        vodBlackScreenSec++
                        if (vodBlackScreenSec >= 5) {
                            vodBlackScreenSec = 0
                            if (!forceSoftwareVideoForItem) {
                                forceSoftwareVideoForItem = true
                                StreamDiagnostics.recordEngineSwitch(pos, "SW Video fallback")
                                val resumeAt = pos.coerceAtLeast(0L)
                                exoPlayer.stop()
                                exoPlayer.setMediaItem(MediaItem.Builder().setUri(req.streamUrl).build(), resumeAt)
                                exoPlayer.prepare()
                                exoPlayer.playWhenReady = true
                            } else {
                                StreamDiagnostics.recordEngineSwitch(pos, "External Player (black screen)")
                                _uiState.update { it.copy(hasUnsupportedVideoTrack = true, unsupportedVideoUid = currentRequest?.uid) }
                            }
                        }
                    } else {
                        vodBlackScreenSec = 0
                    }
                }
                val now = System.currentTimeMillis()
                if (exoPlayer.isPlaying) {
                    watchSecondsAccum++
                    if (watchSecondsAccum >= 15L) {
                        val req = currentRequest
                        if (req != null) {
                            WatchStatsStore.addWatchSeconds(appContext, req.type, req.uid, watchSecondsAccum)
                        }
                        watchSecondsAccum = 0L
                    }
                }
                if (exoPlayer.isPlaying && now - lastSavedAtMs >= 15_000L) {
                    lastSavedAtMs = now
                    onProgressPersist(pos, dur)
                }
                delay(1_000L)
            }
        }
    }

    fun persistProgressNow() {
        if (isReleased) return
        // Never overwrite Embedded LibVLC's saved progress when ExoPlayer was bypassed/stopped
        if (_uiState.value.hasUnsupportedVideoTrack) return
        val pos = maxOf(exoPlayer.currentPosition.coerceAtLeast(0L), lastKnownVodPositionMs)
        val dur = exoPlayer.duration.coerceAtLeast(0L)
        if (pos > 0L || dur > 0L) {
            onProgressPersist(pos, dur)
        }
    }

    fun release() {
        if (isReleased) return
        if (watchSecondsAccum > 0L) {
            currentRequest?.let { req ->
                WatchStatsStore.addWatchSeconds(appContext, req.type, req.uid, watchSecondsAccum)
            }
            watchSecondsAccum = 0L
        }
        persistProgressNow()
        isReleased = true
        retryJob?.cancel()
        stallWatchdogJob?.cancel()
        tickerJob?.cancel()
        try {
            exoPlayer.removeListener(playerListener)
            exoPlayer.removeAnalyticsListener(analyticsListener)
            exoPlayer.playWhenReady = false
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            exoPlayer.release()
        } catch (_: Exception) {
        }
        synchronized(Companion) {
            if (activeController === this) {
                activeController = null
            }
        }
    }
}
