package com.tiendatv.player.player

import android.net.Uri
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Zero-Drop Multi-DNS Failover Manager:
 * Holds the primary Xtream server origin plus 1-2 alternate DNS origins of the same Xtream server
 * (same username/password, e.g. configured in the MAC Panel).
 *
 * When a stream stalls repeatedly or hits a server/network error, TiendaPlayerController rotates
 * seamlessly to the next DNS origin while keeping the exact stream path (/live/... or /movie/...).
 * Once an alternate origin reaches STATE_READY cleanly, it becomes session-sticky so channel zapping
 * stays on the fastest working route.
 */
object MultiDnsFailover {
    private val configuredOrigins = CopyOnWriteArrayList<String>()

    @Volatile
    private var stickyOrigin: String? = null

    fun normalizeOrigin(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isBlank()) return ""
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) trimmed else "http://$trimmed"
        val uri = runCatching { Uri.parse(withScheme) }.getOrNull() ?: return ""
        val scheme = uri.scheme?.lowercase() ?: return ""
        val host = uri.host?.lowercase()?.takeIf { it.isNotBlank() } ?: return ""
        val port = uri.port
        return if (port > 0) "$scheme://$host:$port" else "$scheme://$host"
    }

    fun parseBackupList(rawCsv: String): List<String> {
        if (rawCsv.isBlank()) return emptyList()
        return rawCsv.split(',', ';', '\n', ' ')
            .map { normalizeOrigin(it) }
            .filter { it.isNotBlank() }
            .distinct()
    }

    @Synchronized
    fun configure(primaryServerUrl: String, backupCsv: String) {
        val list = LinkedHashSet<String>()
        val primary = normalizeOrigin(primaryServerUrl)
        if (primary.isNotBlank()) list.add(primary)
        parseBackupList(backupCsv).forEach { list.add(it) }
        val nextList = list.toList()
        if (configuredOrigins.toList() != nextList) {
            configuredOrigins.clear()
            configuredOrigins.addAll(nextList)
            if (stickyOrigin != null && stickyOrigin !in nextList) {
                stickyOrigin = null
            }
        }
    }

    fun hasBackups(): Boolean = configuredOrigins.size >= 2

    fun getBackupOrigins(): List<String> = if (configuredOrigins.size >= 2) {
        configuredOrigins.drop(1)
    } else emptyList()

    fun extractOrigin(url: String): String {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return ""
        val scheme = uri.scheme?.lowercase() ?: return ""
        val host = uri.host?.lowercase()?.takeIf { it.isNotBlank() } ?: return ""
        val port = uri.port
        return if (port > 0) "$scheme://$host:$port" else "$scheme://$host"
    }

    /** Rewrites [url] to use [targetOrigin] while preserving path, query, and fragment verbatim. */
    fun rewriteToOrigin(url: String, targetOrigin: String): String {
        val normTarget = normalizeOrigin(targetOrigin)
        if (normTarget.isBlank()) return url
        val currentOrigin = extractOrigin(url)
        if (currentOrigin.isBlank() || currentOrigin.equals(normTarget, ignoreCase = true)) return url
        val idx = url.indexOf("://")
        if (idx < 0) return url
        val pathStart = url.indexOf('/', idx + 3)
        val suffix = if (pathStart >= 0) url.substring(pathStart) else ""
        return normTarget + suffix
    }

    /** If a backup DNS rescued an earlier stream this session, start new streams on that winning origin. */
    fun applyStickyOrigin(url: String): String {
        val sticky = stickyOrigin ?: return url
        val currentOrigin = extractOrigin(url)
        if (currentOrigin.isBlank() || currentOrigin !in configuredOrigins) return url
        return rewriteToOrigin(url, sticky)
    }

    /** Returns the next alternate DNS origin after [currentUrl]'s origin, or null if no backup exists. */
    fun nextOriginFor(currentUrl: String): String? {
        val origins = configuredOrigins.toList()
        if (origins.size < 2) return null
        val cur = extractOrigin(currentUrl)
        val idx = origins.indexOfFirst { it.equals(cur, ignoreCase = true) }
        val nextIdx = if (idx < 0) 1 else (idx + 1) % origins.size
        val next = origins[nextIdx]
        return if (next.equals(cur, ignoreCase = true)) null else next
    }

    fun markHealthy(url: String) {
        val origin = extractOrigin(url)
        if (origin.isNotBlank() && origin in configuredOrigins) {
            stickyOrigin = origin
        }
    }
}
