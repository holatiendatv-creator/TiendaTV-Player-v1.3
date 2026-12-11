package com.tiendatv.player.data.network

import com.tiendatv.player.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight, session-cached TMDB v3 backdrop resolver for Home showcase items
 * that lack a true 16:9 widescreen backdrop from the IPTV panel.
 */
object TmdbBackdropClient {
    private val cache = ConcurrentHashMap<String, String>()
    private val client: OkHttpClient get() = NetworkModule.apiClient

    private val PREFIX_TAG_REGEX = Regex("""^(\[[^\]]*\]|\([^)]*\)|[A-Z]{2,4}\s*[:|\-]\s*)+""")
    private val QUALITY_NOISE_REGEX = Regex("""\b(4K|UHD|FHD|HD|SD|1080P|720P|2160P|LAT|ESP|ENG|SUB|DUAL|MULTI|HEVC|H265|H264|CAM|TS)\b""", RegexOption.IGNORE_CASE)
    private val YEAR_REGEX = Regex("""\b(19\d{2}|20\d{2})\b""")

    fun getCached(uid: String): String? = cache[uid]

    suspend fun fetchBackdropUrl(
        uid: String,
        rawTitle: String,
        isSeries: Boolean,
        yearHint: String = "",
        highRam: Boolean = false
    ): String = withContext(Dispatchers.IO) {
        cache[uid]?.let { return@withContext it }
        val apiKey = BuildConfig.TMDB_API_KEY.trim()
        if (apiKey.isBlank() || rawTitle.isBlank()) {
            cache[uid] = ""
            return@withContext ""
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
            cache[uid] = ""
            return@withContext ""
        }

        val endpoint = if (isSeries) "tv" else "movie"
        val encodedQuery = URLEncoder.encode(cleanTitle, "UTF-8")
        val yearParam = if (extractedYear.isNotBlank()) {
            if (isSeries) "&first_air_date_year=$extractedYear" else "&year=$extractedYear"
        } else ""

        val url = "https://api.themoviedb.org/3/search/$endpoint?api_key=$apiKey&query=$encodedQuery$yearParam&include_adult=false"
        val result = runCatching {
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use ""
                val body = resp.body?.string().orEmpty()
                val arr = JSONObject(body).optJSONArray("results") ?: return@use ""
                for (i in 0 until minOf(arr.length(), 4)) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val path = obj.optString("backdrop_path", "").trim()
                    if (path.startsWith("/") && path.length > 4) {
                        val size = if (highRam) "w1280" else "w780"
                        return@use "https://image.tmdb.org/t/p/$size$path"
                    }
                }
                ""
            }
        }.getOrDefault("")

        cache[uid] = result
        result
    }
}
