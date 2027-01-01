package com.tiendatv.player.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.tiendatv.player.config.AppConfig
import com.tiendatv.player.data.local.CategoryEntity
import com.tiendatv.player.data.local.EpgProgramEntity
import com.tiendatv.player.data.local.FavoriteEntity
import com.tiendatv.player.data.local.MediaItemEntity
import com.tiendatv.player.data.local.MediaType
import com.tiendatv.player.data.local.ProfileEntity
import com.tiendatv.player.data.local.ProfileType
import com.tiendatv.player.data.local.TiendaTvDatabase
import com.tiendatv.player.data.local.WatchHistoryEntity
import com.tiendatv.player.data.network.EpgParser
import com.tiendatv.player.data.network.M3uParser
import com.tiendatv.player.data.network.MovieDetails
import com.tiendatv.player.data.network.SeriesDetails
import com.tiendatv.player.data.network.TrendingClient
import com.tiendatv.player.data.network.XtreamApiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

enum class SortMode {
    RECENT,
    AZ,
    ZA,
    RATING
}

data class CatalogCounts(
    val liveCount: Int = 0,
    val movieCount: Int = 0,
    val seriesCount: Int = 0,
    val favoriteCount: Int = 0
)

data class SyncProgress(
    val isSyncing: Boolean = false,
    val stage: String = "",
    val progressFraction: Float = 0f,
    val error: String? = null,
    val isBackground: Boolean = false
)

class CatalogRepository(
    private val db: TiendaTvDatabase,
    private val xtreamClient: XtreamApiClient = XtreamApiClient(),
    private val m3uParser: M3uParser = M3uParser(),
    private val epgParser: EpgParser = EpgParser()
) {
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val profileDao = db.profileDao()
    private val categoryDao = db.categoryDao()
    private val mediaDao = db.mediaItemDao()

    @Volatile
    private var ftsIndexReady: Boolean = false

    /**
     * Populates the FTS4 search index asynchronously on Dispatchers.IO once after upgrade so
     * startup never blocks on 80k-100k+ existing rows. While false, searches transparently use LIKE.
     */
    suspend fun ensureFtsIndexReady(context: Context) = withContext(Dispatchers.IO) {
        if (ftsIndexReady) return@withContext
        val prefs = context.applicationContext.getSharedPreferences("tiendatv_fts_prefs", Context.MODE_PRIVATE)
        if (prefs.getBoolean("fts_index_ready_v3", false)) {
            ftsIndexReady = true
            return@withContext
        }
        runCatching {
            db.openHelper.writableDatabase.execSQL(
                "INSERT INTO media_items_fts(media_items_fts) VALUES('rebuild')"
            )
            prefs.edit().putBoolean("fts_index_ready_v3", true).apply()
            ftsIndexReady = true
        }
    }

    private fun buildFtsPrefixQuery(raw: String): String {
        val tokens = raw.trim()
            .lowercase(java.util.Locale.ROOT)
            .split(Regex("[^\\p{L}\\p{Nd}]+"))
            .filter { it.isNotEmpty() }
            .take(6)
        if (tokens.isEmpty()) return ""
        return tokens.joinToString(" ") { "$it*" }
    }
    private val favoriteDao = db.favoriteDao()
    private val historyDao = db.watchHistoryDao()
    private val epgDao = db.epgDao()

    fun observeProfiles(): Flow<List<ProfileEntity>> = profileDao.observeAll()
    fun observeActiveProfile(): Flow<ProfileEntity?> = profileDao.observeActive()
    fun observeFavoriteUids(profileId: Long): Flow<List<String>> = favoriteDao.observeFavoriteUids(profileId)
    fun observeContinueWatching(profileId: Long): Flow<List<WatchHistoryEntity>> =
        historyDao.observeContinueWatching(profileId)
    fun observeRecentlyWatched(profileId: Long): Flow<List<WatchHistoryEntity>> =
        historyDao.observeRecentlyWatched(profileId)

    suspend fun updateProfileBackupUrls(profile: ProfileEntity, backupServerUrls: String) = withContext(Dispatchers.IO) {
        profileDao.update(profile.copy(backupServerUrls = backupServerUrls.trim()))
    }

    suspend fun addXtreamProfile(
        name: String,
        serverUrl: String,
        username: String,
        password: String,
        backupServerUrls: String = ""
    ): Result<ProfileEntity> = withContext(Dispatchers.IO) {
        val normalized = xtreamClient.normalizeServerUrl(serverUrl)
        val auth = xtreamClient.authenticate(normalized, username, password)
        if (!auth.isAuthenticated) {
            return@withContext Result.failure(
                IllegalStateException(auth.errorMessage ?: "Authentication failed")
            )
        }
        val cleanUser = username.trim()
        val cleanPass = password.trim()
        val cleanName = name.trim().ifBlank { cleanUser }
        val profileId = db.withTransaction {
            val existing = profileDao.getAll().firstOrNull {
                it.type == ProfileType.XTREAM &&
                    it.serverUrl.equals(normalized, ignoreCase = true) &&
                    it.username.equals(cleanUser, ignoreCase = true)
            }
            profileDao.deactivateAll()
            if (existing != null) {
                profileDao.update(
                    existing.copy(
                        name = cleanName,
                        serverUrl = normalized,
                        username = cleanUser,
                        password = cleanPass,
                        epgUrl = xtreamClient.buildXmltvUrl(normalized, cleanUser, cleanPass),
                        isActive = true,
                        expirationDate = auth.expirationDate,
                        backupServerUrls = backupServerUrls.trim().ifBlank { existing.backupServerUrls }
                    )
                )
                existing.id
            } else {
                profileDao.insert(
                    ProfileEntity(
                        name = cleanName,
                        type = ProfileType.XTREAM,
                        serverUrl = normalized,
                        username = cleanUser,
                        password = cleanPass,
                        epgUrl = xtreamClient.buildXmltvUrl(normalized, cleanUser, cleanPass),
                        isActive = true,
                        expirationDate = auth.expirationDate,
                        backupServerUrls = backupServerUrls.trim()
                    )
                )
            }
        }
        val saved = profileDao.getById(profileId)
            ?: return@withContext Result.failure(IllegalStateException("Failed to save profile"))
        Result.success(saved)
    }

    suspend fun addM3uProfile(
        name: String,
        playlistUrl: String,
        epgUrl: String
    ): Result<ProfileEntity> = withContext(Dispatchers.IO) {
        val cleanUrl = playlistUrl.trim()
        if (!cleanUrl.startsWith("http://", ignoreCase = true) &&
            !cleanUrl.startsWith("https://", ignoreCase = true)
        ) {
            return@withContext Result.failure(IllegalArgumentException("Playlist URL must start with http:// or https://"))
        }
        val profileId = db.withTransaction {
            profileDao.deactivateAll()
            profileDao.insert(
                ProfileEntity(
                    name = name.trim().ifBlank { "M3U Playlist" },
                    type = ProfileType.M3U,
                    serverUrl = cleanUrl,
                    epgUrl = epgUrl.trim(),
                    isActive = true
                )
            )
        }
        val saved = profileDao.getById(profileId)
            ?: return@withContext Result.failure(IllegalStateException("Failed to save profile"))
        Result.success(saved)
    }

    suspend fun switchProfile(profileId: Long) = withContext(Dispatchers.IO) {
        db.withTransaction {
            profileDao.deactivateAll()
            profileDao.activate(profileId)
        }
    }

    /**
     * If MAC activation previously created a duplicate ProfileEntity for the same username,
     * switch back to the original (lowest-ID) profile so Continue Watching & My List are restored.
     */
    suspend fun recoverOriginalProfileIfDuplicated(): Boolean = withContext(Dispatchers.IO) {
        val all = profileDao.getAll()
        val active = all.firstOrNull { it.isActive } ?: return@withContext false
        if (active.type != ProfileType.XTREAM || active.username.isBlank()) return@withContext false
        val original = all.firstOrNull {
            it.type == ProfileType.XTREAM &&
                it.username.equals(active.username, ignoreCase = true) &&
                it.id < active.id
        } ?: return@withContext false
        db.withTransaction {
            profileDao.deactivateAll()
            profileDao.update(
                original.copy(
                    name = active.name.ifBlank { original.name },
                    serverUrl = active.serverUrl.ifBlank { original.serverUrl },
                    password = active.password.ifBlank { original.password },
                    epgUrl = active.epgUrl.ifBlank { original.epgUrl },
                    isActive = true,
                    expirationDate = active.expirationDate.ifBlank { original.expirationDate }
                )
            )
            mediaDao.deleteByProfile(active.id)
            titleIndexCache.clear()
            categoryDao.deleteByProfile(active.id)
            favoriteDao.deleteByProfile(active.id)
            historyDao.clearProfileHistory(active.id)
            epgDao.deleteByProfile(active.id)
            profileDao.deleteById(active.id)
        }
        true
    }

    suspend fun deleteProfile(profileId: Long) = withContext(Dispatchers.IO) {
        titleIndexCache.clear()
        clearDetailCaches()
        // Delete the profile row FIRST (~2ms) so the playlist vanishes immediately from the UI
        // instead of blocking for 30-60s while FTS4 deletes 100k+ media_items rows.
        db.withTransaction {
            profileDao.deleteById(profileId)
            val remaining = profileDao.getAll()
            if (remaining.isNotEmpty() && remaining.none { it.isActive }) {
                profileDao.activate(remaining.first().id)
            }
        }
        titleIndexCache.clear()
        // Sweep orphaned catalog rows asynchronously in the background without blocking UI/reads
        cleanupScope.launch {
            runCatching { categoryDao.deleteByProfile(profileId) }
            runCatching { favoriteDao.deleteByProfile(profileId) }
            runCatching { historyDao.clearProfileHistory(profileId) }
            runCatching { epgDao.deleteByProfile(profileId) }
            runCatching { mediaDao.deleteByProfile(profileId) }
        }
    }

    suspend fun syncProfileCatalog(
        profile: ProfileEntity,
        isBackgroundRefresh: Boolean = false,
        onProgress: (stage: String, fraction: Float) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (profile.type == ProfileType.XTREAM) {
                syncXtreamParallel(profile, isBackgroundRefresh, onProgress)
                profileDao.updateSyncInfo(profile.id, System.currentTimeMillis(), profile.expirationDate)
            } else {
                onProgress("M3U", 0.20f)
                if (!isBackgroundRefresh) {
                    categoryDao.deleteByProfile(profile.id)
                    mediaDao.deleteByProfile(profile.id)
                    titleIndexCache.clear()
                }
                val summary = m3uParser.parseUrl(
                    profileId = profile.id,
                    playlistUrl = profile.serverUrl,
                    onCategoriesReady = { cats -> categoryDao.insertAll(cats) },
                    onMediaBatch = { batch -> mediaDao.insertBatch(batch) }
                )
                val finalEpgUrl = profile.epgUrl.ifBlank { summary.detectedEpgUrl }
                if (finalEpgUrl != profile.epgUrl) {
                    profileDao.update(profile.copy(epgUrl = finalEpgUrl, lastSyncedAt = System.currentTimeMillis()))
                } else {
                    profileDao.updateSyncInfo(profile.id, System.currentTimeMillis(), "")
                }
            }
            onProgress("DONE", 1.0f)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * High-speed parallel Xtream catalog sync:
     * 1. Fetches Live, Movie & Series categories concurrently.
     * 2. Streams all 3 catalog JSON endpoints in parallel into a bounded Channel (low Firestick RAM).
     * 3. Commits batches to Room in chunked transactions (up to 10,000 rows per fsync).
     */
    private suspend fun syncXtreamParallel(
        profile: ProfileEntity,
        isBackgroundRefresh: Boolean = false,
        onProgress: (stage: String, fraction: Float) -> Unit
    ) = coroutineScope {
        onProgress("LIVE", 0.08f)
        val types = listOf(MediaType.LIVE, MediaType.MOVIE, MediaType.SERIES)
        val catsByType = types.map { type ->
            async(Dispatchers.IO) {
                type to xtreamClient.fetchCategories(
                    profileId = profile.id,
                    serverUrl = profile.serverUrl,
                    username = profile.username,
                    password = profile.password,
                    type = type
                )
            }
        }.awaitAll().toMap()

        val allCategories = catsByType.values.flatten()
        db.withTransaction {
            if (!isBackgroundRefresh) {
                categoryDao.deleteByProfile(profile.id)
            }
            if (allCategories.isNotEmpty()) {
                categoryDao.insertAll(allCategories)
            }
            if (!isBackgroundRefresh) {
                mediaDao.deleteByProfile(profile.id)
                    titleIndexCache.clear()
            }
        }

        onProgress("LIVE", 0.18f)
        val batchChannel = Channel<List<MediaItemEntity>>(capacity = 8)
        val writerJob = launch(Dispatchers.IO) {
            val pending = ArrayList<List<MediaItemEntity>>(5)
            for (batch in batchChannel) {
                pending.add(batch)
                if (pending.size >= 5) {
                    db.withTransaction {
                        pending.forEach { mediaDao.insertBatch(it) }
                    }
                    pending.clear()
                }
            }
            if (pending.isNotEmpty()) {
                db.withTransaction {
                    pending.forEach { mediaDao.insertBatch(it) }
                }
                pending.clear()
            }
        }

        try {
            // Stream Live -> Movies -> Series cleanly one connection at a time (never trips IPTV provider rate limits)
            // while Room writes concurrently in the background in 10,000-row transactions
            val stages = listOf(
                Triple(MediaType.LIVE, "LIVE", 0.35f),
                Triple(MediaType.MOVIE, "MOVIE", 0.72f),
                Triple(MediaType.SERIES, "SERIES", 0.95f)
            )
            for ((type, stageLabel, doneFraction) in stages) {
                val adultCatIds = catsByType[type].orEmpty()
                    .filter { it.isAdult }
                    .map { it.categoryId }
                    .toSet()
                xtreamClient.streamCatalogItems(
                    profileId = profile.id,
                    serverUrl = profile.serverUrl,
                    username = profile.username,
                    password = profile.password,
                    type = type,
                    adultCategoryIds = adultCatIds
                ) { batch ->
                    batchChannel.send(batch)
                }
                onProgress(stageLabel, doneFraction)
            }
        } finally {
            batchChannel.close()
        }
        writerJob.join()
    }

    suspend fun refreshXmltvEpg(profile: ProfileEntity): Int = withContext(Dispatchers.IO) {
        if (profile.epgUrl.isBlank()) return@withContext 0
        epgDao.deleteExpired(profile.id, System.currentTimeMillis() - 3600_000L)
        epgParser.importXmltv(profile.id, profile.epgUrl) { batch ->
            epgDao.insertBatch(batch)
        }
    }

    suspend fun getEpgForChannel(
        profile: ProfileEntity,
        channel: MediaItemEntity
    ): List<EpgProgramEntity> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val channelKey = channel.epgChannelId.ifBlank { channel.streamId }
        val cached = epgDao.getUpcomingPrograms(profile.id, channelKey, now)
        if (cached.isNotEmpty() || profile.type != ProfileType.XTREAM) {
            return@withContext cached
        }
        val fetched = xtreamClient.fetchShortEpg(
            profileId = profile.id,
            serverUrl = profile.serverUrl,
            username = profile.username,
            password = profile.password,
            streamId = channel.streamId,
            channelKey = channelKey
        )
        if (fetched.isNotEmpty()) {
            epgDao.insertBatch(fetched)
        }
        fetched
    }

    suspend fun getCurrentProgramsMap(
        profileId: Long,
        channels: List<MediaItemEntity>
    ): Map<String, EpgProgramEntity> = withContext(Dispatchers.IO) {
        val keys = channels.map { it.epgChannelId.ifBlank { it.streamId } }.distinct().take(150)
        if (keys.isEmpty()) return@withContext emptyMap()
        val now = System.currentTimeMillis()
        epgDao.getCurrentProgramsForChannels(profileId, keys, now).associateBy { it.channelId }
    }

    suspend fun getCounts(profileId: Long, includeAdult: Boolean): CatalogCounts = withContext(Dispatchers.IO) {
        CatalogCounts(
            liveCount = mediaDao.countByType(profileId, MediaType.LIVE, includeAdult),
            movieCount = mediaDao.countByType(profileId, MediaType.MOVIE, includeAdult),
            seriesCount = mediaDao.countByType(profileId, MediaType.SERIES, includeAdult),
            favoriteCount = favoriteDao.countFavorites(profileId)
        )
    }

    suspend fun getCategories(profileId: Long, type: String, includeAdult: Boolean): List<CategoryEntity> =
        withContext(Dispatchers.IO) {
            categoryDao.getCategories(profileId, type, includeAdult)
        }

    companion object {
        const val CAT_FAVORITES = "__FAVORITES__"
        const val CAT_HISTORY = "__HISTORY__"
        const val CAT_RECOMMENDED = "__RECOMMENDED__"
        const val CAT_RECENTLY_ADDED = "__RECENT__"

        private val KEYWORD_SPLIT_REGEX = Regex("[^a-z0-9áéíóúñü]+")

        private val STOP_WORDS = setOf(
            "the", "and", "for", "with", "from", "that", "this", "into", "their", "have", "will", "when", "what",
            "para", "con", "los", "las", "una", "uno", "por", "del", "que", "como", "pero", "sobre", "entre",
            "sus", "esta", "este", "cuando", "donde", "hacia", "desde", "tiene", "vida", "mundo", "historia",
            "cast", "latino", "sub", "4k", "hd", "fhd", "uhd", "2024", "2025", "2026"
        )
    }

    private fun extractKeywords(text: String): Set<String> {
        if (text.isBlank()) return emptySet()
        return text.lowercase()
            .split(KEYWORD_SPLIT_REGEX)
            .asSequence()
            .filter { it.length >= 4 && it !in STOP_WORDS }
            .take(18)
            .toSet()
    }

    private fun isAgeAppropriateForChild(item: MediaItemEntity, childAge: Int?): Boolean {
        if (childAge == null || childAge >= 13) return true
        val text = "${item.name} ${item.plot}".lowercase()
        val matureKeywords = listOf(
            "terror", "horror", "crimen", "narco", "zombie", "murder", "killer",
            "gore", "asesin", "sangre", "slasher", "violencia", "cartel", "droga", "sicario"
        )
        if (matureKeywords.any { text.contains(it) }) return false
        if (childAge <= 7) {
            val scaryKeywords = listOf("guerra", "thriller", "suspenso", "demonio", "fantasma", "infierno", "muerte")
            if (scaryKeywords.any { text.contains(it) }) return false
        }
        return true
    }

    private data class NormalizedTitleIndex(
        val exactMap: HashMap<String, ArrayList<com.tiendatv.player.data.local.MediaTitleRef>>,
        val wordMap: HashMap<String, ArrayList<Pair<String, com.tiendatv.player.data.local.MediaTitleRef>>>
    )

    private val titleIndexCache = ConcurrentHashMap<String, NormalizedTitleIndex>()

    private fun extractAnchorWord(normTitle: String): String {
        val parts = normTitle.split(' ')
        var best = ""
        for (w in parts) {
            if (w.length < 3) continue
            if (w == "the" || w == "and" || w == "for" || w == "las" || w == "los" || w == "una" || w == "del" || w == "con") continue
            if (w.length > best.length) best = w
        }
        return best.ifEmpty { parts.firstOrNull().orEmpty() }
    }

    suspend fun prewarmTitleIndex(profileId: Long, includeAdult: Boolean) {
        withContext(Dispatchers.IO) {
            runCatching { getOrBuildTitleIndex(profileId, MediaType.MOVIE, includeAdult) }
            runCatching { getOrBuildTitleIndex(profileId, MediaType.SERIES, includeAdult) }
        }
    }

    private suspend fun getOrBuildTitleIndex(
        profileId: Long,
        type: String,
        includeAdult: Boolean
    ): NormalizedTitleIndex {
        val cacheKey = "$profileId|$type|$includeAdult"
        titleIndexCache[cacheKey]?.let { return it }

        val allRefs = mediaDao.getTitleRefs(profileId, type, includeAdult)
        val exactMap = HashMap<String, ArrayList<com.tiendatv.player.data.local.MediaTitleRef>>(allRefs.size)
        val wordMap = HashMap<String, ArrayList<Pair<String, com.tiendatv.player.data.local.MediaTitleRef>>>(allRefs.size / 2 + 16)

        for (ref in allRefs) {
            val normCand = TrendingClient.normalizeTitle(ref.name)
            if (normCand.length < 3) continue
            val exactBucket = exactMap.getOrPut(normCand) { ArrayList(2) }
            if (exactBucket.size < 4) exactBucket.add(ref)

            // Index by every significant word (>= 4 chars) so word-boundary partial lookups check ~15 items instead of 40,000!
            val seenWords = HashSet<String>(4)
            for (w in normCand.split(' ')) {
                if (w.length >= 4 && w != "with" && w != "from" && w != "that" && w != "this" && w != "para" && seenWords.add(w)) {
                    val wb = wordMap.getOrPut(w) { ArrayList(4) }
                    if (wb.size < 250) wb.add(normCand to ref)
                }
            }
        }

        val built = NormalizedTitleIndex(exactMap, wordMap)
        if (titleIndexCache.size >= 2) titleIndexCache.clear()
        titleIndexCache[cacheKey] = built
        return built
    }

    suspend fun getTrendingCatalogMatches(
        profileId: Long,
        type: String,
        trendingTitles: List<String>,
        includeAdult: Boolean,
        hiddenCategoryIds: Set<String> = emptySet(),
        limit: Int = 14
    ): List<MediaItemEntity> = withContext(Dispatchers.IO) {
        if (trendingTitles.isEmpty()) return@withContext emptyList()

        val index = getOrBuildTitleIndex(profileId, type, includeAdult)
        if (index.exactMap.isEmpty()) return@withContext emptyList()

        val seenTargets = HashSet<String>(trendingTitles.size)
        val rankToUids = LinkedHashMap<Int, List<String>>()
        val candidateUids = ArrayList<String>(minOf(limit * 3, 240))
        var rankCounter = 0

        for (rawTitle in trendingTitles) {
            if (rankToUids.size >= limit) break
            val normTarget = TrendingClient.normalizeTitle(rawTitle)
            if (normTarget.length < 3 || !seenTargets.add(normTarget)) continue

            // 1. O(1) exact normalized title match
            val exactRefs = index.exactMap[normTarget]?.filter { it.categoryId !in hiddenCategoryIds }
            if (!exactRefs.isNullOrEmpty()) {
                val uids = exactRefs.map { it.uid }
                rankToUids[rankCounter++] = uids
                candidateUids.addAll(uids)
                continue
            }

            // 2. Fast word-indexed partial match (checks ~15 candidates instead of scanning 40,000 titles!)
            if (normTarget.length >= 6) {
                val anchor = extractAnchorWord(normTarget)
                if (anchor.length >= 4) {
                    val bucket = index.wordMap[anchor]
                    if (!bucket.isNullOrEmpty()) {
                        val partialUids = ArrayList<String>(3)
                        for ((normCand, ref) in bucket) {
                            if (ref.categoryId in hiddenCategoryIds) continue
                            val idx = normCand.indexOf(normTarget)
                            if (idx >= 0) {
                                val leftOk = idx == 0 || normCand[idx - 1] == ' '
                                val endIdx = idx + normTarget.length
                                val rightOk = endIdx == normCand.length || normCand[endIdx] == ' '
                                if (leftOk && rightOk) {
                                    partialUids.add(ref.uid)
                                    if (partialUids.size >= 3) break
                                }
                            }
                        }
                        if (partialUids.isNotEmpty()) {
                            rankToUids[rankCounter++] = partialUids
                            candidateUids.addAll(partialUids)
                        }
                    }
                }
            }
        }

        if (candidateUids.isEmpty()) return@withContext emptyList()

        // Fetch full MediaItemEntity rows in a single IN(...) query
        val byUid = HashMap<String, MediaItemEntity>(candidateUids.size)
        for (chunk in candidateUids.chunked(200)) {
            for (item in mediaDao.getByUids(chunk)) {
                byUid[item.uid] = item
            }
        }

        val matched = ArrayList<MediaItemEntity>(rankToUids.size)
        val seenUids = HashSet<String>()
        for ((_, uids) in rankToUids) {
            if (matched.size >= limit) break
            val best = uids.mapNotNull { byUid[it] }
                .maxByOrNull { cand ->
                    var score = 0
                    if (cand.backdropUrl.startsWith("http", ignoreCase = true)) score += 6
                    if (cand.logoUrl.startsWith("http", ignoreCase = true)) score += 4
                    if (cand.plot.length >= 25) score += 2
                    if (cand.rating >= 6.0) score += 1
                    score
                }
            if (best != null && seenUids.add(best.uid)) {
                matched.add(best)
            }
        }
        matched
    }

    suspend fun getRecommendedItems(
        profileId: Long,
        userProfileId: Long,
        type: String,
        includeAdult: Boolean,
        hiddenCategoryIds: Set<String> = emptySet(),
        isKidsMode: Boolean = false,
        childAge: Int? = null,
        limit: Int = 48
    ): List<MediaItemEntity> = withContext(Dispatchers.IO) {
        val watched = mediaDao.getHistoryItems(userProfileId, type, includeAdult, 30)
        val favs = mediaDao.getFavoriteItems(userProfileId, type, includeAdult, 30)
        val watchedUids = watched.map { it.uid }.toSet()

        val catWeights = LinkedHashMap<String, Double>()
        val keywordWeights = LinkedHashMap<String, Double>()

        fun absorb(item: MediaItemEntity, weight: Double) {
            if (item.categoryId.isNotBlank() && item.categoryId !in hiddenCategoryIds) {
                catWeights[item.categoryId] = (catWeights[item.categoryId] ?: 0.0) + weight
            }
            extractKeywords("${item.name} ${item.plot}").forEach { kw ->
                keywordWeights[kw] = (keywordWeights[kw] ?: 0.0) + weight
            }
        }

        favs.forEachIndexed { idx, item -> absorb(item, (3.2 - idx * 0.06).coerceAtLeast(1.2)) }
        watched.forEachIndexed { idx, item -> absorb(item, (2.6 - idx * 0.05).coerceAtLeast(0.8)) }

        val topCats = catWeights.entries
            .sortedByDescending { it.value }
            .take(5)
            .map { it.key }

        if (topCats.isEmpty()) {
            if (isKidsMode) {
                val kidsKeywords = when {
                    childAge != null && childAge <= 7 ->
                        listOf("kids", "infantil", "niño", "nino", "disney", "pixar", "dibujo", "cartoon", "animac", "preescolar")
                    childAge != null && childAge in 8..12 ->
                        listOf("kids", "infantil", "niño", "nino", "animac", "disney", "pixar", "cartoon", "familia", "family", "aventura", "comedia", "dibujo")
                    childAge != null && childAge >= 13 ->
                        listOf("animac", "anime", "aventura", "accion", "acción", "ciencia", "sci-fi", "comedia", "familia", "family", "deporte", "kids")
                    else ->
                        listOf("kids", "infantil", "niño", "nino", "animac", "disney", "pixar", "cartoon", "familia", "family", "dibujo")
                }
                val kidsCats = categoryDao.getCategories(profileId, type, includeAdult = false)
                    .filter { cat ->
                        cat.categoryId !in hiddenCategoryIds &&
                            kidsKeywords.any { kw -> cat.name.contains(kw, ignoreCase = true) }
                    }
                    .take(5)
                if (kidsCats.isNotEmpty()) {
                    val kidsPool = ArrayList<MediaItemEntity>(limit)
                    val seenKids = HashSet<String>()
                    kidsCats.forEach { cat ->
                        mediaDao.queryCatalog(
                            profileId = profileId,
                            type = type,
                            categoryId = cat.categoryId,
                            query = "",
                            sortMode = SortMode.RATING.name,
                            includeAdult = false,
                            limit = 16,
                            offset = 0
                        ).forEach { item ->
                            if (isAgeAppropriateForChild(item, childAge) && seenKids.add(item.uid) && kidsPool.size < limit) {
                                kidsPool.add(item)
                            }
                        }
                    }
                    if (kidsPool.isNotEmpty()) return@withContext kidsPool
                }
            }
            return@withContext mediaDao.getFeatured(profileId, type, includeAdult, limit)
                .filter { it.categoryId !in hiddenCategoryIds }
        }

        val perCatCandidates = LinkedHashMap<String, List<MediaItemEntity>>()
        topCats.forEach { catId ->
            val pool = mediaDao.queryCatalog(
                profileId = profileId,
                type = type,
                categoryId = catId,
                query = "",
                sortMode = SortMode.RATING.name,
                includeAdult = includeAdult,
                limit = 40,
                offset = 0
            ).filter { it.uid !in watchedUids && it.categoryId !in hiddenCategoryIds && isAgeAppropriateForChild(it, childAge) }

            val scored = pool.sortedByDescending { cand ->
                val catScore = (catWeights[cand.categoryId] ?: 0.0) * 1.5
                val kwScore = extractKeywords("${cand.name} ${cand.plot}")
                    .sumOf { keywordWeights[it] ?: 0.0 }
                val ratingScore = cand.rating.coerceIn(0.0, 10.0) * 0.65
                catScore + kwScore + ratingScore
            }
            if (scored.isNotEmpty()) perCatCandidates[catId] = scored
        }

        // Round-robin interleave across top matched categories for rich variety
        val result = ArrayList<MediaItemEntity>(limit)
        val seen = HashSet<String>()
        var round = 0
        while (result.size < limit) {
            var addedAny = false
            for (list in perCatCandidates.values) {
                if (round < list.size) {
                    val item = list[round]
                    if (seen.add(item.uid)) {
                        result.add(item)
                        if (result.size >= limit) break
                    }
                    addedAny = true
                }
            }
            if (!addedAny) break
            round++
        }

        if (result.size < 12) {
            mediaDao.getFeatured(profileId, type, includeAdult, limit)
                .filter { it.uid !in watchedUids && it.categoryId !in hiddenCategoryIds && seen.add(it.uid) }
                .forEach { if (result.size < limit) result.add(it) }
        }
        result
    }

    suspend fun queryCatalog(
        profileId: Long,
        type: String,
        categoryId: String,
        query: String,
        sortMode: SortMode,
        includeAdult: Boolean,
        offset: Int,
        limit: Int = AppConfig.CATALOG_PAGE_SIZE,
        userProfileId: Long = profileId,
        hiddenCategoryIds: Set<String> = emptySet(),
        isKidsMode: Boolean = false,
        childAge: Int? = null
    ): Pair<Int, List<MediaItemEntity>> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (categoryId == CAT_FAVORITES || categoryId == CAT_HISTORY || categoryId == CAT_RECOMMENDED || categoryId == CAT_RECENTLY_ADDED) {
            val base = when (categoryId) {
                CAT_FAVORITES -> mediaDao.getFavoriteItems(userProfileId, type, includeAdult, 250)
                CAT_HISTORY -> mediaDao.getHistoryItems(userProfileId, type, includeAdult, 250)
                CAT_RECOMMENDED -> getRecommendedItems(profileId, userProfileId, type, includeAdult, hiddenCategoryIds, isKidsMode, childAge, 48)
                else -> mediaDao.getFeatured(profileId, type, includeAdult, 30)
            }
            val filtered = if (q.isBlank()) base else base.filter { it.name.contains(q, ignoreCase = true) || it.plot.contains(q, ignoreCase = true) }
            val page = if (offset >= filtered.size) emptyList() else filtered.subList(offset, minOf(offset + limit, filtered.size))
            return@withContext filtered.size to page
        }
        val ftsQuery = if (q.isNotBlank() && ftsIndexReady) buildFtsPrefixQuery(q) else ""
        if (ftsQuery.isNotBlank()) {
            val ftsResult = runCatching {
                val totalFts = mediaDao.countFilteredFts(profileId, type, categoryId, ftsQuery, includeAdult)
                val itemsFts = mediaDao.queryCatalogFts(
                    profileId = profileId,
                    type = type,
                    categoryId = categoryId,
                    ftsQuery = ftsQuery,
                    sortMode = sortMode.name,
                    includeAdult = includeAdult,
                    limit = limit,
                    offset = offset
                )
                totalFts to itemsFts
            }.getOrNull()
            if (ftsResult != null && ftsResult.first > 0) return@withContext ftsResult
        }
        if (q.isEmpty()) {
            if (categoryId.isNotEmpty()) {
                val total = mediaDao.countByCategory(profileId, type, categoryId, includeAdult)
                val items = mediaDao.queryByCategory(
                    profileId = profileId,
                    type = type,
                    categoryId = categoryId,
                    sortMode = sortMode.name,
                    includeAdult = includeAdult,
                    limit = limit,
                    offset = offset
                )
                return@withContext total to items
            } else if (type != MediaType.LIVE) {
                val total = mediaDao.countByType(profileId, type, includeAdult)
                val items = when (sortMode) {
                    SortMode.RECENT -> mediaDao.queryAllRecent(profileId, type, includeAdult, limit, offset)
                    SortMode.RATING -> mediaDao.queryAllRating(profileId, type, includeAdult, limit, offset)
                    SortMode.AZ -> mediaDao.queryAllAz(profileId, type, includeAdult, limit, offset)
                    SortMode.ZA -> mediaDao.queryAllZa(profileId, type, includeAdult, limit, offset)
                }
                return@withContext total to items
            }
        }
        val total = mediaDao.countFiltered(profileId, type, categoryId, q, includeAdult)
        val items = mediaDao.queryCatalog(
            profileId = profileId,
            type = type,
            categoryId = categoryId,
            query = q,
            sortMode = sortMode.name,
            includeAdult = includeAdult,
            limit = limit,
            offset = offset
        )
        total to items
    }

    suspend fun searchGlobal(
        profileId: Long,
        type: String,
        query: String,
        includeAdult: Boolean
    ): List<MediaItemEntity> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext emptyList()
        val ftsQuery = if (ftsIndexReady) buildFtsPrefixQuery(clean) else ""
        if (ftsQuery.isNotBlank()) {
            val ftsHits = runCatching {
                mediaDao.searchGlobalFts(profileId, type, ftsQuery, clean, includeAdult)
            }.getOrNull()
            if (!ftsHits.isNullOrEmpty()) return@withContext ftsHits
        }
        mediaDao.searchGlobal(profileId, type, clean, includeAdult)
    }

    suspend fun getFeatured(profileId: Long, type: String, includeAdult: Boolean, limit: Int = 18): List<MediaItemEntity> =
        withContext(Dispatchers.IO) {
            mediaDao.getFeatured(profileId, type, includeAdult, limit)
        }

    suspend fun getRandomShowcase(profileId: Long, type: String, includeAdult: Boolean, limit: Int = 30): List<MediaItemEntity> =
        withContext(Dispatchers.IO) {
            mediaDao.getRandomShowcase(profileId, type, includeAdult, limit)
        }

    suspend fun getFavorites(profileId: Long, includeAdult: Boolean): List<MediaItemEntity> =
        withContext(Dispatchers.IO) {
            mediaDao.getFavoriteItems(profileId, "", includeAdult)
        }

    suspend fun toggleFavorite(profileId: Long, item: MediaItemEntity, currentlyFavorite: Boolean) =
        withContext(Dispatchers.IO) {
            if (currentlyFavorite) {
                favoriteDao.delete(item.uid)
            } else {
                favoriteDao.insert(
                    FavoriteEntity(
                        uid = item.uid,
                        profileId = profileId,
                        type = item.type
                    )
                )
            }
        }

    private val seriesDetailsCache = ConcurrentHashMap<String, Pair<Long, SeriesDetails>>()
    private val movieDetailsCache = ConcurrentHashMap<String, Pair<Long, MovieDetails>>()
    private val detailCacheTtlMs = 15L * 60L * 1000L

    fun clearDetailCaches() {
        seriesDetailsCache.clear()
        movieDetailsCache.clear()
    }

    fun trimMemoryCaches() {
        titleIndexCache.clear()
        seriesDetailsCache.clear()
        movieDetailsCache.clear()
    }

    suspend fun getSeriesDetails(profile: ProfileEntity, seriesId: String): SeriesDetails? {
        val key = "${profile.id}:$seriesId"
        val now = System.currentTimeMillis()
        seriesDetailsCache[key]?.let { (ts, cached) ->
            if (now - ts < detailCacheTtlMs) return cached
            seriesDetailsCache.remove(key)
        }
        val fetched = xtreamClient.fetchSeriesDetails(profile.serverUrl, profile.username, profile.password, seriesId)
        if (fetched != null) {
            if (seriesDetailsCache.size >= 40) seriesDetailsCache.clear()
            seriesDetailsCache[key] = System.currentTimeMillis() to fetched
        }
        return fetched
    }

    suspend fun getMovieDetails(profile: ProfileEntity, vodId: String): MovieDetails? {
        val key = "${profile.id}:$vodId"
        val now = System.currentTimeMillis()
        movieDetailsCache[key]?.let { (ts, cached) ->
            if (now - ts < detailCacheTtlMs) return cached
            movieDetailsCache.remove(key)
        }
        val fetched = xtreamClient.fetchMovieDetails(profile.serverUrl, profile.username, profile.password, vodId)
        if (fetched != null) {
            if (movieDetailsCache.size >= 60) movieDetailsCache.clear()
            movieDetailsCache[key] = System.currentTimeMillis() to fetched
        }
        return fetched
    }

    suspend fun saveWatchProgress(entry: WatchHistoryEntity) = withContext(Dispatchers.IO) {
        historyDao.upsert(entry)
    }

    suspend fun getWatchProgress(uid: String): WatchHistoryEntity? = withContext(Dispatchers.IO) {
        historyDao.getByUid(uid)
    }

    suspend fun clearHistory(profileId: Long) = withContext(Dispatchers.IO) {
        historyDao.clearProfileHistory(profileId)
    }

    suspend fun removeHistoryItem(uid: String) = withContext(Dispatchers.IO) {
        historyDao.deleteByUid(uid)
    }

    suspend fun removeMediaFromHistory(profileId: Long, mediaUid: String) = withContext(Dispatchers.IO) {
        historyDao.deleteByMediaUid(profileId, mediaUid)
    }

    suspend fun getSeriesHistory(profileId: Long, mediaUid: String): List<WatchHistoryEntity> = withContext(Dispatchers.IO) {
        historyDao.getSeriesHistory(profileId, mediaUid)
    }

    suspend fun getMediaItemByUid(uid: String): MediaItemEntity? = withContext(Dispatchers.IO) {
        mediaDao.getByUid(uid)
    }
}
