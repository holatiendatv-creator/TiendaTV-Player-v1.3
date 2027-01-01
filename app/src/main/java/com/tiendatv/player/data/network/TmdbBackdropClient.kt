package com.tiendatv.player.data.network

import com.tiendatv.player.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

data class TmdbShowcaseMeta(
    val backdropUrl: String = "",
    val overview: String = "",
    val year: String = "",
    val rating: Double = 0.0
)

/**
 * Lightweight, session-cached TMDB v3 metadata & backdrop resolver for Home showcase items.
 * Fetches 16:9 HD backdrop, localized synopsis, release year, and rating in a single request.
 */
object TmdbBackdropClient {
    private const val MAX_CACHE_ENTRIES = 250
    private val cache = ConcurrentHashMap<String, TmdbShowcaseMeta>()

    fun clearCache() {
        cache.clear()
    }

    private fun putCache(key: String, value: TmdbShowcaseMeta) {
        if (cache.size >= MAX_CACHE_ENTRIES) {
            cache.clear()
        }
        cache[key] = value
    }
    private val client: OkHttpClient get() = NetworkModule.apiClient

    private val PREFIX_TAG_REGEX = Regex("""^(\[[^\]]*\]|\([^)]*\)|[A-Z]{2,4}\s*[:|\-]\s*)+""")
    private val QUALITY_NOISE_REGEX = Regex("""\b(4K|UHD|FHD|HD|SD|1080P|720P|2160P|LAT|ESP|ENG|SUB|DUAL|MULTI|HEVC|H265|H264|CAM|TS)\b""", RegexOption.IGNORE_CASE)
    private val YEAR_REGEX = Regex("""\b(19\d{2}|20\d{2})\b""")

    private fun cacheKey(uid: String, language: String): String = "$uid|$language"

    fun getCachedMeta(uid: String, language: String = "en-US"): TmdbShowcaseMeta? =
        cache[cacheKey(uid, language)]

    suspend fun fetchShowcaseMeta(
        uid: String,
        rawTitle: String,
        isSeries: Boolean,
        yearHint: String = "",
        highRam: Boolean = false,
        language: String = "en-US"
    ): TmdbShowcaseMeta = withContext(Dispatchers.IO) {
        val key = cacheKey(uid, language)
        cache[key]?.let { return@withContext it }

        val apiKey = BuildConfig.TMDB_API_KEY.trim()
        if (apiKey.isBlank() || rawTitle.isBlank()) {
            val empty = TmdbShowcaseMeta()
            putCache(key, empty)
            return@withContext empty
        }

        val extractedYear = yearHint.trim().take(4).takeIf { it.length == 4 && it.all(Char::isDigit) }
            ?: YEAR_REGEX.find(rawTitle)?.value.orEmpty()

        val cleanTitle = rawTitle
            .replace(PREFIX_TAG_REGEX, "")
            .replace(Regex("""[\(\[\{].*?[\)\]\}]"""), " ")
            .replace(QUALITY_NOISE_REGEX, " ")
            .replace(YEAR_REGEX, " ")
            .replace(Regex("""[|_\-]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

        if (cleanTitle.length < 2) {
            val empty = TmdbShowcaseMeta()
            putCache(key, empty)
            return@withContext empty
        }

        val endpoint = if (isSeries) "tv" else "movie"
        val encodedQuery = URLEncoder.encode(cleanTitle, "UTF-8")
        val yearParam = if (extractedYear.isNotBlank()) {
            if (isSeries) "&first_air_date_year=$extractedYear" else "&year=$extractedYear"
        } else ""

        val url = "https://api.themoviedb.org/3/search/$endpoint?api_key=$apiKey&language=$language&query=$encodedQuery$yearParam&include_adult=false"
        val result = runCatching {
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use TmdbShowcaseMeta()
                val body = resp.body?.string().orEmpty()
                val arr = JSONObject(body).optJSONArray("results") ?: return@use TmdbShowcaseMeta()
                val limit = minOf(arr.length(), 4)
                var chosen: JSONObject? = null
                for (i in 0 until limit) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val path = obj.optString("backdrop_path", "").trim()
                    if (path.startsWith("/") && path.length > 4) {
                        chosen = obj
                        break
                    }
                    if (chosen == null) chosen = obj
                }
                if (chosen == null) return@use TmdbShowcaseMeta()
                val path = chosen.optString("backdrop_path", "").trim()
                val size = if (highRam) "w1280" else "w780"
                val backdropUrl = if (path.startsWith("/") && path.length > 4) {
                    "https://image.tmdb.org/t/p/$size$path"
                } else ""
                val overview = chosen.optString("overview", "").trim()
                val rawDate = if (isSeries) {
                    chosen.optString("first_air_date", "")
                } else {
                    chosen.optString("release_date", "")
                }.trim()
                val year = rawDate.take(4).takeIf { it.length == 4 && it.all(Char::isDigit) }.orEmpty()
                val rating = chosen.optDouble("vote_average", 0.0).takeIf { !it.isNaN() && it > 0.0 } ?: 0.0
                TmdbShowcaseMeta(
                    backdropUrl = backdropUrl,
                    overview = overview,
                    year = year,
                    rating = rating
                )
            }
        }.getOrDefault(TmdbShowcaseMeta())

        putCache(key, result)
        result
    }
}
