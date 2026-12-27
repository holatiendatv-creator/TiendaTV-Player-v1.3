package com.tiendatv.player.player

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

data class StreamDiagSnapshot(
    val title: String = "",
    val isLive: Boolean = false,
    val bufferPreset: String = "",
    val engineFormat: String = "",
    val serverHost: String = "",
    val videoInfo: String = "",
    val audioInfo: String = "",
    val decoderName: String = "",
    val videoFps: Int = 0,
    val streamBitrateMbps: Double = 0.0,
    val lastSpeedMbps: Double = 0.0,
    val peakSpeedMbps: Double = 0.0,
    val droppedFrames: Int = 0,
    val stallCount: Int = 0,
    val reconnectCount: Int = 0,
    val loadErrorCount: Int = 0,
    val heapUsedMb: Int = 0,
    val heapMaxMb: Int = 0,
    val events: List<String> = emptyList()
)

/**
 * Lightweight in-memory forensic stream diagnostics recorder (zero disk bloat, no credentials logged).
 * Captures exact engine/format (.ts / .m3u8 / LibVLC), stream vs download Mbps, FPS, video/audio codecs,
 * HW/SW decoder, buffer seconds at each stall, dropped frames, HTTP/TCP errors, and Firestick heap RAM.
 */
object StreamDiagnostics {
    private const val MAX_EVENTS = 30
    private val _snapshot = MutableStateFlow(StreamDiagSnapshot())
    val snapshot: StateFlow<StreamDiagSnapshot> = _snapshot.asStateFlow()

    /**
     * Converts a server hostname/IP into a consistent, unreadable 4-char ID (e.g. "SRV-7C2A")
     * so redirects and host-specific issues stay diagnosable without ever exposing the URL.
     */
    fun maskHost(rawHost: String): String {
        val clean = rawHost.trim().lowercase()
        if (clean.isBlank()) return "-"
        var h = 2166136261L
        for (ch in clean) {
            h = (h xor ch.code.toLong()) * 16777619L
        }
        val code = (h and 0xFFFFL).toString(16).uppercase().padStart(4, '0')
        return "SRV-$code"
    }

    @Synchronized
    fun startSession(title: String, isLive: Boolean, bufferPreset: String, host: String) {
        val rt = Runtime.getRuntime()
        val usedMb = ((rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L)).toInt()
        val maxMb = (rt.maxMemory() / (1024L * 1024L)).toInt()
        _snapshot.value = StreamDiagSnapshot(
            title = title,
            isLive = isLive,
            bufferPreset = bufferPreset,
            serverHost = maskHost(host),
            heapUsedMb = usedMb,
            heapMaxMb = maxMb,
            events = listOf("[00:00] START (${if (isLive) "LIVE" else "VOD"} / $bufferPreset) srv=${maskHost(host)}")
        )
    }

    @Synchronized
    fun updateEngineFormat(format: String) {
        if (format.isBlank()) return
        _snapshot.update { it.copy(engineFormat = format) }
    }

    @Synchronized
    fun updateVideoMetrics(fps: Int, bitrateMbps: Double) {
        _snapshot.update { cur ->
            cur.copy(
                videoFps = if (fps > 0) fps else cur.videoFps,
                streamBitrateMbps = if (bitrateMbps > 0.0) bitrateMbps else cur.streamBitrateMbps
            )
        }
    }

    @Synchronized
    fun updateHost(host: String) {
        if (host.isBlank()) return
        val masked = maskHost(host)
        val prev = _snapshot.value.serverHost
        if (prev != masked) {
            _snapshot.update { it.copy(serverHost = masked) }
            addEvent(0L, "REDIRECT srv=$masked")
        }
    }

    @Synchronized
    fun updateVideoInfo(info: String) {
        _snapshot.update { it.copy(videoInfo = info) }
    }

    @Synchronized
    fun updateAudioInfo(info: String) {
        _snapshot.update { it.copy(audioInfo = info) }
    }

    @Synchronized
    fun updateDecoder(name: String) {
        _snapshot.update { it.copy(decoderName = name) }
    }

    @Synchronized
    fun updateSpeed(mbps: Double) {
        _snapshot.update { cur ->
            cur.copy(
                lastSpeedMbps = mbps,
                peakSpeedMbps = maxOf(cur.peakSpeedMbps, mbps)
            )
        }
    }

    @Synchronized
    fun addDroppedFrames(count: Int) {
        if (count <= 0) return
        _snapshot.update { it.copy(droppedFrames = it.droppedFrames + count) }
    }

    @Synchronized
    fun recordStall(positionMs: Long, bufferedSec: Int, speedMbps: Double) {
        val rt = Runtime.getRuntime()
        val usedMb = ((rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L)).toInt()
        val maxMb = (rt.maxMemory() / (1024L * 1024L)).toInt()
        val nextCount = _snapshot.value.stallCount + 1
        val drop = _snapshot.value.droppedFrames
        val spd = String.format(Locale.US, "%.1f", speedMbps)
        _snapshot.update {
            it.copy(
                stallCount = nextCount,
                heapUsedMb = usedMb,
                heapMaxMb = maxMb
            )
        }
        addEvent(
            positionMs,
            "STALL #$nextCount | buf=${bufferedSec}s | net=${spd}Mbps | drop=$drop | ram=${usedMb}/${maxMb}MB"
        )
    }

    @Synchronized
    fun recordRecovered(positionMs: Long, stallDurationMs: Long, bufferedSec: Int, speedMbps: Double) {
        val durS = String.format(Locale.US, "%.1f", stallDurationMs / 1000.0)
        val spd = String.format(Locale.US, "%.1f", speedMbps)
        addEvent(positionMs, "RECOVERED (${durS}s) | buf=${bufferedSec}s | net=${spd}Mbps")
    }

    @Synchronized
    fun recordAudioTracks(positionMs: Long, summary: String) {
        addEvent(positionMs, "AUDIO_TRACKS $summary")
    }

    @Synchronized
    fun recordVideoTracks(positionMs: Long, summary: String) {
        addEvent(positionMs, "VIDEO_TRACKS $summary")
    }

    @Synchronized
    fun recordEngineSwitch(positionMs: Long, engine: String) {
        addEvent(positionMs, "ENGINE_SWITCH $engine")
    }

    @Synchronized
    fun recordReconnect(positionMs: Long, attempt: Int, reason: String) {
        _snapshot.update { it.copy(reconnectCount = it.reconnectCount + 1) }
        val cleanReason = reason.trim().ifBlank { "auto" }
        addEvent(positionMs, "RECONNECT #$attempt ($cleanReason)")
    }

    @Synchronized
    fun recordLoadError(positionMs: Long, summary: String) {
        _snapshot.update { it.copy(loadErrorCount = it.loadErrorCount + 1) }
        addEvent(positionMs, "NET_ERR $summary")
    }

    @Synchronized
    fun clear() {
        _snapshot.value = StreamDiagSnapshot()
    }

    private fun addEvent(positionMs: Long, text: String) {
        val totalSec = (positionMs / 1000L).coerceAtLeast(0L)
        val m = totalSec / 60L
        val s = totalSec % 60L
        val stamp = String.format(Locale.US, "[%02d:%02d] %s", m, s, text)
        _snapshot.update { cur ->
            val updated = (listOf(stamp) + cur.events).take(MAX_EVENTS)
            cur.copy(events = updated)
        }
    }
}
