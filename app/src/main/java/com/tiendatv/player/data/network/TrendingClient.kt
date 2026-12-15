package com.tiendatv.player.data.network

import com.google.gson.JsonParser
import com.tiendatv.player.config.AppConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.text.Normalizer

data class TrendingTitles(
    val movieTitles: List<String> = emptyList(),
    val seriesTitles: List<String> = emptyList(),
    val fetchedAtMs: Long = 0L
)

/**
 * Fetches live popular/trending movie & TV show titles from public Apple iTunes Top Charts RSS
 * (zero API key required, cached for 6 hours in memory, silent fallback if offline).
 */
object TrendingClient {
    private const val TOP_MOVIES_URL = "https://itunes.apple.com/us/rss/topmovies/limit=40/json"
    private const val TOP_TV_URL = "https://itunes.apple.com/us/rss/toptvseasons/limit=40/json"
    private const val CACHE_TTL_MS = 6L * 60L * 60L * 1000L

    private val SEASON_SUFFIX_REGEX = Regex("[,:\\-]?\\s*(season|temporada|series|part)\\s*\\d+.*$", RegexOption.IGNORE_CASE)
    private val PAREN_YEAR_REGEX = Regex("\\s*\\((19|20)\\d{2}\\).*$")
    private val NON_ALNUM_REGEX = Regex("[^a-z0-9\\s]+")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    @Volatile
    private var cached: TrendingTitles? = null

    private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

    fun normalizeTitle(raw: String): String {
        var s = Normalizer.normalize(raw.trim(), Normalizer.Form.NFD)
        s = DIACRITICS_REGEX.replace(s, "").lowercase()
        // Strip common IPTV prefixes like "ES - ", "EN | ", "US: ", "4K - "
        val sepIdx = s.indexOf(" - ")
        if (sepIdx in 1..6) s = s.substring(sepIdx + 3)
        val pipeIdx = s.indexOf("|")
        if (pipeIdx in 1..8) s = s.substring(pipeIdx + 1)
        s = SEASON_SUFFIX_REGEX.replace(s, "")
        s = PAREN_YEAR_REGEX.replace(s, "")
        s = s.replace(Regex("\\[[^\\]]*]"), " ")
        s = s.replace(Regex("\\([^)]*\\)"), " ")
        s = NON_ALNUM_REGEX.replace(s, " ")
        s = MULTI_SPACE_REGEX.replace(s, " ").trim()
        return s
    }

    private fun fetchRssTitles(url: String): List<String> = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", AppConfig.USER_AGENT)
            .get()
            .build()
        NetworkModule.apiClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching emptyList()
            val body = resp.body?.string().orEmpty()
            if (body.isBlank()) return@runCatching emptyList()
            val root = JsonParser.parseString(body).asJsonObject
            val entries = root.getAsJsonObject("feed")?.getAsJsonArray("entry") ?: return@runCatching emptyList()
            val out = ArrayList<String>(entries.size())
            val seen = HashSet<String>()
            for (el in entries) {
                val obj = el.asJsonObject
                val title = obj.getAsJsonObject("im:name")?.get("label")?.asString
                    ?: obj.getAsJsonObject("title")?.get("label")?.asString
                    ?: continue
                val clean = SEASON_SUFFIX_REGEX.replace(title, "").trim()
                val norm = normalizeTitle(clean)
                if (norm.length >= 3 && seen.add(norm)) {
                    out.add(clean)
                }
            }
            out
        }
    }.getOrDefault(emptyList())

    suspend fun getTrendingTitles(): TrendingTitles = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val snap = cached
        if (snap != null && (now - snap.fetchedAtMs) < CACHE_TTL_MS &&
            (snap.movieTitles.isNotEmpty() || snap.seriesTitles.isNotEmpty())
        ) {
            return@withContext snap
        }
        val moviesJob = async { fetchRssTitles(TOP_MOVIES_URL) }
        val tvJob = async { fetchRssTitles(TOP_TV_URL) }
        val result = TrendingTitles(
            movieTitles = moviesJob.await(),
            seriesTitles = tvJob.await(),
            fetchedAtMs = now
        )
        if (result.movieTitles.isNotEmpty() || result.seriesTitles.isNotEmpty()) {
            cached = result
        }
        result
    }
}
