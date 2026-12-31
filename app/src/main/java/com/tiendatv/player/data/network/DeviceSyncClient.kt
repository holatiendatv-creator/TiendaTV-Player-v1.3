package com.tiendatv.player.data.network

import android.net.Uri
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.tiendatv.player.config.AppConfig
import com.tiendatv.player.player.MultiDnsFailover
import com.tiendatv.player.data.local.ProfileEntity
import com.tiendatv.player.data.local.ProfileType
import com.tiendatv.player.data.local.ViewerProfile
import com.tiendatv.player.data.local.WatchHistoryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.random.Random

data class XtreamAccountDetails(
    val status: String = "Active",
    val expiresFormatted: String = "-",
    val daysLeft: Int? = null,
    val activeConnections: Int = 0,
    val maxConnections: Int = 1,
    val planName: String = "Personal (1)",
    val createdAtEpochSec: Long? = null
)

data class NetworkDiagResult(
    val internetOk: Boolean = false,
    val internetMs: Long = 0L,
    val internetJitterMs: Long = 0L,
    val tiendatvOk: Boolean = false,
    val tiendatvMs: Long = 0L,
    val playlistOk: Boolean = false,
    val playlistMs: Long = 0L,
    val playlistJitterMs: Long = 0L,
    val downloadMbps: Double = 0.0,
    val backupServerOk: Boolean = false,
    val backupServerMs: Long = 0L,
    val planOk: Boolean = false,
    val planSummary: String = "-",
    val accountDetails: XtreamAccountDetails? = null
)

data class SyncedHistoryEntry(
    val uid: String,
    val mediaUid: String,
    val type: String,
    val title: String,
    val subtitle: String,
    val posterUrl: String,
    val streamUrl: String,
    val positionMs: Long,
    val durationMs: Long,
    val lastWatchedAt: Long
)

data class SyncPayload(
    val code: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val favoriteUids: List<String> = emptyList(),
    val history: List<SyncedHistoryEntry> = emptyList()
)

data class ProfileRosterPayload(
    val code: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val askProfileOnLaunch: Boolean = false,
    val viewerProfiles: List<ViewerProfile> = emptyList(),
    val parentalEnabled: Boolean? = null,
    val parentalPin: String? = null,
    val requirePinForPrincipal: Boolean? = null,
    val useArrowPin: Boolean? = null,
    val arrowPinCode: String? = null
)

object DeviceSyncClient {
    private val expDisplayFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    }
    private val gson = Gson()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private const val CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    fun generateRandomCode(): String =
        (1..6).map { CODE_CHARS[Random.nextInt(CODE_CHARS.length)] }.joinToString("")

    fun deriveAutoSyncCodeForUsername(username: String): String {
        val clean = username.trim().lowercase(Locale.ROOT)
        if (clean.isBlank()) return ""
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest("tiendatv_autosync_v1:$clean".toByteArray(Charsets.UTF_8))
        return (0 until 7).map { i ->
            CODE_CHARS[(digest[i].toInt() and 0xFF) % CODE_CHARS.length]
        }.joinToString("")
    }

    fun planNameForConnections(maxConn: Int): String = when {
        maxConn >= 3 -> "Home ($maxConn)"
        maxConn == 2 -> "Familiar (2)"
        else -> "Personal (1)"
    }

    suspend fun fetchAccountDetails(profile: ProfileEntity): XtreamAccountDetails = withContext(Dispatchers.IO) {
        if (profile.type != ProfileType.XTREAM || profile.serverUrl.isBlank()) {
            return@withContext XtreamAccountDetails(
                status = "Active",
                expiresFormatted = profile.expirationDate.ifBlank { "-" },
                daysLeft = null,
                activeConnections = 0,
                maxConnections = 1,
                planName = "M3U"
            )
        }
        runCatching {
            val base = profile.serverUrl.trimEnd('/')
            val url = "$base/player_api.php?username=${Uri.encode(profile.username)}&password=${Uri.encode(profile.password)}"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", AppConfig.USER_AGENT)
                .get()
                .build()
            NetworkModule.apiClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val root = JsonParser.parseString(body).asJsonObject
                val userInfo = root.getAsJsonObject("user_info")
                val status = userInfo?.get("status")?.asString?.ifBlank { "Active" } ?: "Active"
                val activeCons = userInfo?.get("active_cons")?.asString?.toIntOrNull() ?: 0
                val maxCons = userInfo?.get("max_connections")?.asString?.toIntOrNull() ?: 1
                val expEpoch = userInfo?.get("exp_date")?.takeIf { !it.isJsonNull }?.asString?.toLongOrNull()
                val createdEpoch = userInfo?.get("created_at")?.takeIf { !it.isJsonNull }?.asString?.toLongOrNull()
                val (expFmt, daysLeft) = if (expEpoch != null && expEpoch > 0L) {
                    val expMs = expEpoch * 1000L
                    val fmt = expDisplayFormat.get()?.format(Date(expMs)).orEmpty()
                    val diffDays = TimeUnit.MILLISECONDS.toDays(expMs - System.currentTimeMillis()).toInt()
                    fmt to diffDays
                } else {
                    (profile.expirationDate.ifBlank { "Unlimited" }) to null
                }
                XtreamAccountDetails(
                    status = status,
                    expiresFormatted = expFmt,
                    daysLeft = daysLeft,
                    activeConnections = activeCons,
                    maxConnections = maxCons,
                    planName = planNameForConnections(maxCons),
                    createdAtEpochSec = createdEpoch
                )
            }
        }.getOrElse {
            XtreamAccountDetails(
                status = "Active",
                expiresFormatted = profile.expirationDate.ifBlank { "-" },
                daysLeft = null,
                activeConnections = 0,
                maxConnections = 1,
                planName = "Personal (1)"
            )
        }
    }

    private fun pingUrl(url: String): Pair<Boolean, Long> {
        val start = System.currentTimeMillis()
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", AppConfig.USER_AGENT)
                .head()
                .build()
            NetworkModule.apiClient.newCall(req).execute().use { resp ->
                val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                (resp.code in 200..499) to elapsed
            }
        }.getOrElse {
            false to (System.currentTimeMillis() - start).coerceAtLeast(1L)
        }
    }

    private fun pingWithJitter(url: String, samples: Int = 3): Triple<Boolean, Long, Long> {
        val times = mutableListOf<Long>()
        var anyOk = false
        repeat(samples) {
            val (ok, ms) = pingUrl(url)
            if (ok) {
                anyOk = true
                times.add(ms)
            }
        }
        if (times.isEmpty()) {
            val (ok, ms) = pingUrl(url)
            return Triple(ok, ms, 0L)
        }
        val avg = times.sum() / times.size
        val jitter = if (times.size >= 2) {
            times.sumOf { kotlin.math.abs(it - avg) } / times.size
        } else 0L
        return Triple(anyOk, avg, jitter)
    }

    private fun measureDownloadMbps(): Double = runCatching {
        val burstClient = NetworkModule.apiClient.newBuilder()
            .connectTimeout(4, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(4, java.util.concurrent.TimeUnit.SECONDS)
            .build()
        val req = Request.Builder()
            .url("https://speed.cloudflare.com/__down?bytes=524288")
            .get()
            .build()
        val startNs = System.nanoTime()
        burstClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching 0.0
            val body = resp.body ?: return@runCatching 0.0
            val buf = ByteArray(16 * 1024)
            var totalBytes = 0L
            body.byteStream().use { stream ->
                while (true) {
                    val n = stream.read(buf)
                    if (n <= 0) break
                    totalBytes += n
                }
            }
            val elapsedSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
            if (totalBytes < 16_384L) 0.0 else (totalBytes * 8.0) / (elapsedSec * 1_000_000.0)
        }
    }.getOrDefault(0.0)

    suspend fun runNetworkDiagnostics(activeProfile: ProfileEntity?): NetworkDiagResult = withContext(Dispatchers.IO) {
        val internetJob = async { pingWithJitter("https://www.google.com/generate_204", samples = 3) }
        val tiendaJob = async { pingUrl(AppConfig.MAC_API_URL) }
        val playlistJob = async {
            val target = activeProfile?.serverUrl?.takeIf { it.isNotBlank() }
            if (target != null) pingWithJitter(target, samples = 3) else Triple(false, 0L, 0L)
        }
        val speedJob = async { measureDownloadMbps() }
        val backupJob = async {
            val backupTarget = activeProfile?.backupServerUrls?.let { MultiDnsFailover.parseBackupList(it).firstOrNull() }
                ?: MultiDnsFailover.getBackupOrigins().firstOrNull()
            if (!backupTarget.isNullOrBlank()) pingUrl(backupTarget) else (false to 0L)
        }
        val accountJob = async {
            if (activeProfile != null) fetchAccountDetails(activeProfile) else null
        }

        val (inetOk, inetMs, inetJitter) = internetJob.await()
        val (tOk, tMs) = tiendaJob.await()
        val (pOk, pMs, pJitter) = playlistJob.await()
        val dlMbps = speedJob.await()
        val (bOk, bMs) = backupJob.await()
        val acct = accountJob.await()
        val planText = acct?.let { a ->
            val d = a.daysLeft
            if (d != null) "${a.planName} • ${d}d" else a.planName
        } ?: "-"

        NetworkDiagResult(
            internetOk = inetOk,
            internetMs = inetMs,
            internetJitterMs = inetJitter,
            tiendatvOk = tOk,
            tiendatvMs = tMs,
            playlistOk = pOk,
            playlistMs = pMs,
            playlistJitterMs = pJitter,
            downloadMbps = dlMbps,
            backupServerOk = bOk,
            backupServerMs = bMs,
            planOk = acct != null && acct.status.equals("Active", ignoreCase = true),
            planSummary = planText,
            accountDetails = acct
        )
    }

    suspend fun pushSyncSnapshot(
        endpointUrl: String,
        code: String,
        favoriteUids: Set<String>,
        history: List<WatchHistoryEntity>
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = SyncPayload(
                code = code.uppercase(Locale.ROOT),
                updatedAt = System.currentTimeMillis(),
                favoriteUids = favoriteUids.toList(),
                history = history.take(60).map {
                    SyncedHistoryEntry(
                        uid = it.uid,
                        mediaUid = it.mediaUid,
                        type = it.type,
                        title = it.title,
                        subtitle = it.subtitle,
                        posterUrl = it.posterUrl,
                        streamUrl = it.streamUrl,
                        positionMs = it.positionMs,
                        durationMs = it.durationMs,
                        lastWatchedAt = it.lastWatchedAt
                    )
                }
            )
            val body = gson.toJson(payload).toRequestBody(jsonMediaType)
            val req = Request.Builder()
                .url("$endpointUrl?action=push&code=${Uri.encode(payload.code)}")
                .header("User-Agent", AppConfig.USER_AGENT)
                .post(body)
                .build()
            NetworkModule.apiClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("HTTP ${resp.code}")
                }
                payload.code
            }
        }
    }

    suspend fun pullSyncSnapshot(
        endpointUrl: String,
        code: String
    ): Result<SyncPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = code.trim().uppercase(Locale.ROOT)
            val req = Request.Builder()
                .url("$endpointUrl?action=pull&code=${Uri.encode(clean)}")
                .header("User-Agent", AppConfig.USER_AGENT)
                .get()
                .build()
            NetworkModule.apiClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("HTTP ${resp.code}")
                }
                val raw = resp.body?.string().orEmpty()
                gson.fromJson(raw, SyncPayload::class.java) ?: error("Empty sync response")
            }
        }
    }

    suspend fun pushProfileRoster(
        endpointUrl: String,
        baseCode: String,
        viewerProfiles: List<ViewerProfile>,
        askProfileOnLaunch: Boolean,
        updatedAt: Long = System.currentTimeMillis(),
        parentalEnabled: Boolean? = null,
        parentalPin: String? = null,
        requirePinForPrincipal: Boolean? = null,
        useArrowPin: Boolean? = null,
        arrowPinCode: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = baseCode.trim().uppercase(Locale.ROOT)
            val metaCode = "${cleanBase}META"
            val payload = ProfileRosterPayload(
                code = metaCode,
                updatedAt = updatedAt,
                askProfileOnLaunch = askProfileOnLaunch,
                viewerProfiles = viewerProfiles,
                parentalEnabled = parentalEnabled,
                parentalPin = parentalPin,
                requirePinForPrincipal = requirePinForPrincipal,
                useArrowPin = useArrowPin,
                arrowPinCode = arrowPinCode
            )
            val body = gson.toJson(payload).toRequestBody(jsonMediaType)
            val req = Request.Builder()
                .url("$endpointUrl?action=push&code=${Uri.encode(metaCode)}")
                .header("User-Agent", AppConfig.USER_AGENT)
                .post(body)
                .build()
            NetworkModule.apiClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                metaCode
            }
        }
    }

    suspend fun pullProfileRoster(
        endpointUrl: String,
        baseCode: String
    ): Result<ProfileRosterPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = baseCode.trim().uppercase(Locale.ROOT)
            val metaCode = "${cleanBase}META"
            val req = Request.Builder()
                .url("$endpointUrl?action=pull&code=${Uri.encode(metaCode)}")
                .header("User-Agent", AppConfig.USER_AGENT)
                .get()
                .build()
            NetworkModule.apiClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val raw = resp.body?.string().orEmpty()
                gson.fromJson(raw, ProfileRosterPayload::class.java) ?: error("Empty roster response")
            }
        }
    }
}
