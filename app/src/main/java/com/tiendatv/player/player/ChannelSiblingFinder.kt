package com.tiendatv.player.player

import com.tiendatv.player.data.local.MediaItemEntity
import java.util.Locale

/**
 * Single-server Live TV Auto-Fallback helper:
 * Finds a lower-bitrate (4K/FHD -> HD -> SD) or backup sibling copy of the same Live TV channel
 * inside the user's already-synced catalog when the active feed stalls repeatedly.
 */
object ChannelSiblingFinder {
    private val prefixRegex = Regex("^(\\[[^]]+]|\\([^)]+\\)|[A-Z]{2,4}\\s*[:|\\-/>]+)\\s*", RegexOption.IGNORE_CASE)
    private val qualityTokenRegex = Regex(
        "\\b(4K|UHD|2160P|FHD|1080P|HD|720P|SD|480P|HEVC|H265|H\\.265|60FPS|50FPS|RAW|VIP|BACKUP|BK|ALT|LOW|HQ|SERVER\\s*\\d*)\\b",
        RegexOption.IGNORE_CASE
    )
    private val nonAlphaNumRegex = Regex("[^a-z0-9]+")

    /** Higher number = heavier bitrate tier. */
    fun qualityTier(title: String): Int {
        val up = title.uppercase(Locale.ROOT)
        return when {
            up.contains("4K") || up.contains("UHD") || up.contains("2160") -> 4
            up.contains("FHD") || up.contains("1080") || up.contains("RAW") || up.contains("60FPS") -> 3
            up.contains("SD") || up.contains("480") || up.contains("LOW") -> 1
            up.contains("HD") || up.contains("720") -> 2
            else -> 2
        }
    }

    fun normalizeChannelBase(title: String): String {
        var s = title.trim()
        // Strip up to 2 leading country/provider prefixes (e.g., "US | ", "LAT: ")
        repeat(2) {
            s = prefixRegex.replaceFirst(s, "").trim()
        }
        s = qualityTokenRegex.replace(s, " ")
        return nonAlphaNumRegex.replace(s.lowercase(Locale.ROOT), " ").trim()
    }

    /**
     * Returns the best lower-bitrate or alternate backup sibling of [currentTitle] from [liveChannels],
     * excluding [currentUid] and any UIDs already tried in [excludedUids].
     */
    fun findBetterSibling(
        currentUid: String,
        currentTitle: String,
        liveChannels: List<MediaItemEntity>,
        excludedUids: Set<String>
    ): MediaItemEntity? {
        if (liveChannels.size < 2) return null
        val targetBase = normalizeChannelBase(currentTitle)
        if (targetBase.length < 3) return null
        val currentTier = qualityTier(currentTitle)

        val candidates = liveChannels.filter { ch ->
            ch.uid != currentUid &&
                ch.uid !in excludedUids &&
                ch.streamUrl.isNotBlank() &&
                normalizeChannelBase(ch.name) == targetBase
        }
        if (candidates.isEmpty()) return null

        // Prefer strictly lower quality tier (e.g. FHD -> HD -> SD) first, then highest-quality backup below current
        val lowerTier = candidates.filter { qualityTier(it.name) < currentTier }
        if (lowerTier.isNotEmpty()) {
            return lowerTier.maxByOrNull { qualityTier(it.name) }
        }
        // Otherwise return any alternate backup copy of the same channel
        return candidates.minByOrNull { qualityTier(it.name) }
    }
}
