package com.tiendatv.player.data.network

import android.net.Uri
import com.google.gson.JsonParser
import com.tiendatv.player.BuildConfig
import com.tiendatv.player.config.AppConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class ActorTitleMatches(
    val movieTitles: List<String> = emptyList(),
    val seriesTitles: List<String> = emptyList(),
    val fetchedAtMs: Long = 0L
)

/**
 * Looks up movies & TV shows starring a given actor/actress using zero-key public APIs:
 * - Apple iTunes Search API (US + MX storefronts, attribute=actorTerm) for English & Spanish titles
 * - TVMaze People & Cast Credits API for TV shows / series
 * Results are cached in memory for 30 minutes and fail silently if offline.
 */
object ActorSearchClient {
    private const val CACHE_TTL_MS = 30L * 60L * 1000L
    private const val MAX_CACHE_ENTRIES = 60
    private val SEASON_SUFFIX_REGEX = Regex("[,:\\-]?\\s*(season|temporada|series|part)\\s*\\d+.*$", RegexOption.IGNORE_CASE)

    private val cache = ConcurrentHashMap<String, ActorTitleMatches>()

    fun clearCache() {
        cache.clear()
    }
    private val fastClient by lazy {
        NetworkModule.apiClient.newBuilder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .callTimeout(7, TimeUnit.SECONDS)
            .build()
    }

    private fun fetchItunesByActor(query: String, media: String, entity: String, country: String, limit: Int): List<String> = runCatching {
        val encoded = Uri.encode(query)
        val url = "https://itunes.apple.com/search?term=$encoded&media=$media&entity=$entity&attribute=actorTerm&country=$country&limit=$limit"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", AppConfig.USER_AGENT)
            .get()
            .build()
        fastClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching emptyList()
            val body = resp.body?.string().orEmpty()
            if (body.isBlank()) return@runCatching emptyList()
            val root = JsonParser.parseString(body).asJsonObject
            val results = root.getAsJsonArray("results") ?: return@runCatching emptyList()
            val out = ArrayList<String>(results.size())
            for (el in results) {
                val obj = el.asJsonObject
                val rawTitle = if (media == "movie") {
                    obj.get("trackName")?.asString
                } else {
                    obj.get("artistName")?.asString?.takeIf { it.isNotBlank() }
                        ?: obj.get("collectionName")?.asString
                } ?: continue
                val clean = SEASON_SUFFIX_REGEX.replace(rawTitle, "").trim()
                if (clean.length >= 2) out.add(clean)
            }
            out
        }
    }.getOrDefault(emptyList())

    private fun fetchTvMazeShowsByActor(query: String): List<String> = runCatching {
        val encoded = Uri.encode(query)
        val peopleReq = Request.Builder()
            .url("https://api.tvmaze.com/search/people?q=$encoded")
            .header("User-Agent", AppConfig.USER_AGENT)
            .get()
            .build()
        val personId: Int = fastClient.newCall(peopleReq).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching emptyList()
            val body = resp.body?.string().orEmpty()
            if (body.isBlank()) return@runCatching emptyList()
            val arr = JsonParser.parseString(body).asJsonArray
            if (arr.size() == 0) return@runCatching emptyList()
            val normQuery = TrendingClient.normalizeTitle(query)
            val best = arr.firstOrNull { el ->
                val person = el.asJsonObject.getAsJsonObject("person")
                val name = person?.get("name")?.asString.orEmpty()
                val normName = TrendingClient.normalizeTitle(name)
                normName.contains(normQuery) || normQuery.contains(normName)
            } ?: arr[0]
            best.asJsonObject.getAsJsonObject("person")?.get("id")?.asInt ?: return@runCatching emptyList()
        }

        val creditsReq = Request.Builder()
            .url("https://api.tvmaze.com/people/$personId/castcredits?embed=show")
            .header("User-Agent", AppConfig.USER_AGENT)
            .get()
            .build()
        fastClient.newCall(creditsReq).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching emptyList()
            val body = resp.body?.string().orEmpty()
            if (body.isBlank()) return@runCatching emptyList()
            val arr = JsonParser.parseString(body).asJsonArray
            val out = ArrayList<String>(arr.size())
            for (el in arr) {
                val showName = el.asJsonObject
                    .getAsJsonObject("_embedded")
                    ?.getAsJsonObject("show")
                    ?.get("name")?.asString
                    ?.trim()
                if (!showName.isNullOrBlank() && showName.length >= 2) {
                    out.add(showName)
                }
            }
            out
        }
    }.getOrDefault(emptyList())

    private suspend fun fetchTmdbCreditsByActor(query: String): Pair<List<String>, List<String>> = kotlinx.coroutines.coroutineScope {
        val emptyResult: Pair<List<String>, List<String>> = emptyList<String>() to emptyList<String>()
        try {
            val apiKey = BuildConfig.TMDB_API_KEY
            if (apiKey.isBlank()) return@coroutineScope emptyResult
            fun lookupPersonId(searchTerm: String): Int? {
                val encoded = Uri.encode(searchTerm)
                val searchReq = Request.Builder()
                    .url("https://api.themoviedb.org/3/search/person?api_key=$apiKey&query=$encoded&include_adult=false")
                    .header("User-Agent", AppConfig.USER_AGENT)
                    .get()
                    .build()
                return fastClient.newCall(searchReq).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) return@use null
                    val results = JsonParser.parseString(body).asJsonObject.getAsJsonArray("results")
                        ?: return@use null
                    if (results.size() == 0) return@use null
                    val normQuery = TrendingClient.normalizeTitle(searchTerm)
                    val best = results.firstOrNull { el ->
                        val nameEl = el.asJsonObject.get("name")
                        val name = if (nameEl != null && !nameEl.isJsonNull) nameEl.asString else ""
                        val normName = TrendingClient.normalizeTitle(name)
                        normName.isNotEmpty() && (normName.contains(normQuery) || normQuery.contains(normName))
                    } ?: results[0]
                    val idEl = best.asJsonObject.get("id")
                    if (idEl != null && !idEl.isJsonNull) idEl.asInt else null
                }
            }
            var personId: Int? = lookupPersonId(query)
            if (personId == null) {
                // Handle minor double-letter typos (e.g. "denzell washington" -> "denzel washington")
                val deduped = query.replace(Regex("([a-zA-Z])\\1+"), "$1")
                if (!deduped.equals(query, ignoreCase = true) && deduped.length >= 3) {
                    personId = lookupPersonId(deduped)
                }
            }
            if (personId == null) return@coroutineScope emptyResult

            fun fetchLangCredits(lang: String): Pair<List<String>, List<String>> {
                val mOut = ArrayList<String>()
                val sOut = ArrayList<String>()
                val creditsReq = Request.Builder()
                    .url("https://api.themoviedb.org/3/person/$personId/combined_credits?api_key=$apiKey&language=$lang")
                    .header("User-Agent", AppConfig.USER_AGENT)
                    .get()
                    .build()
                try {
                    fastClient.newCall(creditsReq).execute().use { resp ->
                        if (!resp.isSuccessful) return@use
                        val body = resp.body?.string().orEmpty()
                        if (body.isBlank()) return@use
                        val castArr = JsonParser.parseString(body).asJsonObject.getAsJsonArray("cast") ?: return@use

                        val movieObjs = ArrayList<com.google.gson.JsonObject>()
                        val tvObjs = ArrayList<com.google.gson.JsonObject>()
                        for (el in castArr) {
                            val obj = el.asJsonObject
                            val mtEl = obj.get("media_type")
                            val mediaType = if (mtEl != null && !mtEl.isJsonNull) mtEl.asString else ""
                            if (mediaType == "movie") movieObjs.add(obj)
                            else if (mediaType == "tv") tvObjs.add(obj)
                        }

                        fun rankScore(obj: com.google.gson.JsonObject): Double {
                            val votes = obj.get("vote_count")?.takeIf { !it.isJsonNull }?.asDouble ?: 0.0
                            val pop = obj.get("popularity")?.takeIf { !it.isJsonNull }?.asDouble ?: 0.0
                            return votes + (pop * 2.0)
                        }

                        for (obj in movieObjs.sortedByDescending { rankScore(it) }.take(120)) {
                            val t1 = obj.get("title")?.takeIf { !it.isJsonNull }?.asString?.trim()
                            val t2 = obj.get("original_title")?.takeIf { !it.isJsonNull }?.asString?.trim()
                            if (!t1.isNullOrBlank() && t1.length >= 2) mOut.add(t1)
                            if (!t2.isNullOrBlank() && t2.length >= 2) mOut.add(t2)
                        }
                        for (obj in tvObjs.sortedByDescending { rankScore(it) }.take(60)) {
                            val s1 = obj.get("name")?.takeIf { !it.isJsonNull }?.asString?.trim()
                            val s2 = obj.get("original_name")?.takeIf { !it.isJsonNull }?.asString?.trim()
                            if (!s1.isNullOrBlank() && s1.length >= 2) sOut.add(s1)
                            if (!s2.isNullOrBlank() && s2.length >= 2) sOut.add(s2)
                        }
                    }
                } catch (_: Throwable) {
                }
                return Pair<List<String>, List<String>>(mOut, sOut)
            }
            val enJob = async { fetchLangCredits("en-US") }
            val esJob = async { fetchLangCredits("es-MX") }
            val (enMovies, enSeries) = enJob.await()
            val (esMovies, esSeries) = esJob.await()
            Pair<List<String>, List<String>>(enMovies + esMovies, enSeries + esSeries)
        } catch (_: Throwable) {
            emptyResult
        }
    }

    private fun dedupeTitles(lists: List<List<String>>, maxItems: Int): List<String> {
        val out = ArrayList<String>(maxItems)
        val seen = HashSet<String>()
        for (list in lists) {
            for (raw in list) {
                if (out.size >= maxItems) return out
                val norm = TrendingClient.normalizeTitle(raw)
                if (norm.length >= 3 && seen.add(norm)) {
                    out.add(raw)
                }
            }
        }
        return out
    }

    suspend fun findTitlesByActor(query: String): ActorTitleMatches = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 3) return@withContext ActorTitleMatches()
        val key = clean.lowercase()
        val now = System.currentTimeMillis()
        cache[key]?.let { hit ->
            if ((now - hit.fetchedAtMs) < CACHE_TTL_MS) return@withContext hit
        }

        val (tmdbMovies, tmdbSeries) = fetchTmdbCreditsByActor(clean)
        val movieTitles: List<String>
        val seriesTitles: List<String>
        if (tmdbMovies.isNotEmpty() || tmdbSeries.isNotEmpty()) {
            movieTitles = dedupeTitles(listOf(tmdbMovies), maxItems = 150)
            seriesTitles = dedupeTitles(listOf(tmdbSeries), maxItems = 80)
        } else {
            val usMoviesJob = async { fetchItunesByActor(clean, "movie", "movie", "us", 30) }
            val mxMoviesJob = async { fetchItunesByActor(clean, "movie", "movie", "mx", 25) }
            val usTvJob = async { fetchItunesByActor(clean, "tvShow", "tvSeason", "us", 20) }
            val tvMazeJob = async { fetchTvMazeShowsByActor(clean) }
            movieTitles = dedupeTitles(listOf(usMoviesJob.await(), mxMoviesJob.await()), maxItems = 80)
            seriesTitles = dedupeTitles(listOf(tvMazeJob.await(), usTvJob.await()), maxItems = 50)
        }

        val result = ActorTitleMatches(
            movieTitles = movieTitles,
            seriesTitles = seriesTitles,
            fetchedAtMs = now
        )
        if (cache.size >= MAX_CACHE_ENTRIES) cache.clear()
        cache[key] = result
        result
    }
}
