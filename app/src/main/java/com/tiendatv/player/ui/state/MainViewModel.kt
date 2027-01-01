package com.tiendatv.player.ui.state

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tiendatv.player.TiendaTvApp
import com.tiendatv.player.config.AppConfig
import com.tiendatv.player.data.local.AppLanguage
import com.tiendatv.player.data.local.CategoryLanguageFilter
import com.tiendatv.player.data.local.ContentLanguageFilter
import com.tiendatv.player.data.local.CategoryEntity
import com.tiendatv.player.data.local.EpgProgramEntity
import com.tiendatv.player.data.local.MediaItemEntity
import com.tiendatv.player.data.local.MediaType
import com.tiendatv.player.data.local.ProfileEntity
import com.tiendatv.player.data.local.ProfileType
import com.tiendatv.player.data.local.CatalogSyncFrequency
import com.tiendatv.player.data.local.ResumeBehavior
import com.tiendatv.player.data.local.UserSettings
import com.tiendatv.player.data.local.ViewerProfile
import com.tiendatv.player.data.local.WatchHistoryEntity
import com.tiendatv.player.data.network.MovieDetails
import com.tiendatv.player.data.network.SeriesDetails
import com.tiendatv.player.data.network.DeviceSyncClient
import com.tiendatv.player.data.network.SyncPayload
import com.tiendatv.player.data.network.ActorSearchClient
import com.tiendatv.player.data.network.MacActivationClient
import com.tiendatv.player.data.network.NetworkModule
import com.tiendatv.player.data.network.PromoFlyer
import com.tiendatv.player.data.network.TrendingClient
import com.tiendatv.player.data.network.NetworkDiagResult
import com.tiendatv.player.data.network.SeriesEpisode
import com.tiendatv.player.data.network.XtreamAccountDetails
import com.tiendatv.player.data.repository.CatalogCounts
import com.tiendatv.player.data.repository.CatalogRepository
import com.tiendatv.player.data.repository.SortMode
import com.tiendatv.player.data.repository.SyncProgress
import com.tiendatv.player.player.BufferPreset
import com.tiendatv.player.player.LiveStreamFormat
import com.tiendatv.player.player.SecureDnsMode
import com.tiendatv.player.player.PlaybackRequest
import com.tiendatv.player.player.MultiDnsFailover
import com.tiendatv.player.player.TiendaPlayerController
import com.tiendatv.player.player.VideoAspectMode
import com.tiendatv.player.ui.components.NavTab
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class CatalogSliceState(
    val categories: List<CategoryEntity> = emptyList(),
    val selectedCategoryId: String = "",
    val loadedCategoryId: String? = null,
    val searchQuery: String = "",
    val sortMode: SortMode = SortMode.RECENT,
    val totalCount: Int = 0,
    val items: List<MediaItemEntity> = emptyList(),
    val hasMore: Boolean = false
)

data class MainUiState(
    val settings: UserSettings = UserSettings(),
    val profiles: List<ProfileEntity> = emptyList(),
    val isInitializing: Boolean = true,
    val activeProfile: ProfileEntity? = null,
    val selectedTab: NavTab = NavTab.HOME,
    val showAddProfileModal: Boolean = false,
    val deviceMacId: String = "",
    val macStatus: String = "pending",
    val macBusy: Boolean = false,
    val macMessage: String? = null,
    val showManualLoginFallback: Boolean = false,
    val loginBusy: Boolean = false,
    val loginError: String? = null,
    val syncProgress: SyncProgress = SyncProgress(),

    // Home data
    val counts: CatalogCounts = CatalogCounts(),
    val heroItem: MediaItemEntity? = null,
    val continueWatching: List<WatchHistoryEntity> = emptyList(),
    val recentlyWatched: List<WatchHistoryEntity> = emptyList(),
    val favoriteItems: List<MediaItemEntity> = emptyList(),
    val featuredMovies: List<MediaItemEntity> = emptyList(),
    val featuredSeries: List<MediaItemEntity> = emptyList(),
    val trendingUids: Set<String> = emptySet(),
    val favoriteUids: Set<String> = emptySet(),
    val activePromos: List<PromoFlyer> = emptyList(),

    // Per-section catalog slices
    val liveSlice: CatalogSliceState = CatalogSliceState(),
    val moviesSlice: CatalogSliceState = CatalogSliceState(),
    val seriesSlice: CatalogSliceState = CatalogSliceState(),

    // Live TV EPG
    val focusedLiveChannel: MediaItemEntity? = null,
    val currentProgramsMap: Map<String, EpgProgramEntity> = emptyMap(),
    val focusedChannelEpg: List<EpgProgramEntity> = emptyList(),

    // Series detail
    val activeSeries: MediaItemEntity? = null,
    val activeSeriesDetails: SeriesDetails? = null,
    val activeSeriesHistory: Map<String, WatchHistoryEntity> = emptyMap(),
    val lastWatchedSeriesEpisodeUid: String? = null,
    val loadingSeriesDetails: Boolean = false,

    // Movie detail (full-bleed cinematic view)
    val activeMovie: MediaItemEntity? = null,
    val activeMovieDetails: MovieDetails? = null,
    val activeMovieSavedPosMs: Long = 0L,
    val activeMovieSavedDurationMs: Long = 0L,

    // Global search
    val globalSearchQuery: String = "",
    val globalSearchLoading: Boolean = false,
    val globalSearchTypeFilter: String = "",
    val globalSearchResults: List<MediaItemEntity> = emptyList(),

    // Parental PIN unlock session
    val parentalUnlockedSession: Boolean = false,
    val pendingParentalItem: MediaItemEntity? = null,
    val pinError: Boolean = false,

    // Fullscreen player & Resume prompt
    val activePlayback: PlaybackRequest? = null,
    val pendingResumeChoice: PlaybackRequest? = null,

    // v3.0 Settings: Categories, Account, Diagnostics, Sync, Profiles, Storage
    val allRawCategoriesByType: Map<String, List<CategoryEntity>> = emptyMap(),
    val accountDetails: XtreamAccountDetails? = null,
    val networkDiag: NetworkDiagResult? = null,
    val runningNetworkDiag: Boolean = false,
    val syncBusy: Boolean = false,
    val syncStatusMessage: String? = null,
    val showStartupProfilePicker: Boolean = false,
    val showExpirationReminder: Boolean = false,
    val previewExpirationDays: Int? = null,
    val pendingViewerProfileSwitch: ViewerProfile? = null,
    val pendingSettingsAccess: Boolean = false,
    val posterCacheSizeMb: Double = 0.0
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as TiendaTvApp
    private val repo = app.repository
    private val settingsStore = app.settingsStore

    private val _state = MutableStateFlow(MainUiState())
    val state: StateFlow<MainUiState> = _state.asStateFlow()

    private var profileObserversJob: Job? = null
    private var searchDebounceJob: Job? = null
    private var epgFetchJob: Job? = null
    private var autoEpgJob: Job? = null
    private val epgPrefs = application.getSharedPreferences("tiendatv_epg_prefs", android.content.Context.MODE_PRIVATE)
    private var homeRecsJob: Job? = null
    private val categoryCache = ConcurrentHashMap<String, List<CategoryEntity>>()
    private val sliceLoadJobs = ConcurrentHashMap<String, Job>()
    private val sliceLoadingMore = ConcurrentHashMap<String, Boolean>()
    private var cloudSyncPushJob: Job? = null
    private var cloudSyncPullJob: Job? = null
    private var lastCloudPullMs: Long = 0L
    private var lastAutoProgressPushMs: Long = 0L
    private val pendingRemovedHistoryUids = java.util.Collections.synchronizedSet(HashSet<String>())
    private val pendingRemovedFavoriteUids = java.util.Collections.synchronizedSet(HashSet<String>())

    init {
        val myMac = MacActivationClient.getDeviceMacId(application)
        _state.update { it.copy(deviceMacId = myMac) }
        viewModelScope.launch {
            runCatching { repo.recoverOriginalProfileIfDuplicated() }
            delay(900L)
            checkMacActivation(silent = true)
            refreshPromoFlyers()
        }
        viewModelScope.launch(Dispatchers.IO) {
            delay(2_200L)
            runCatching { repo.ensureFtsIndexReady(application) }
        }
        var checkedStartupPrompt = false
        viewModelScope.launch {
            settingsStore.settingsFlow.collectLatest { settings ->
                NetworkModule.secureDnsMode = settings.secureDnsMode
                val isFirstEmission = !checkedStartupPrompt
                val prev = _state.value.settings
                val shouldPromptProfile = isFirstEmission &&
                    settings.askProfileOnLaunch &&
                    settings.viewerProfiles.size > 1
                if (isFirstEmission) checkedStartupPrompt = true
                _state.update {
                    it.copy(
                        settings = settings,
                        showStartupProfilePicker = it.showStartupProfilePicker || shouldPromptProfile
                    )
                }
                val needsRefresh = !isFirstEmission && (
                    prev.parentalEnabled != settings.parentalEnabled ||
                    prev.language != settings.language ||
                    prev.hiddenCategoryKeys != settings.hiddenCategoryKeys ||
                    prev.contentLanguageFilter != settings.contentLanguageFilter ||
                    prev.activeViewerProfileId != settings.activeViewerProfileId ||
                    prev.epgOnlyWithProgram != settings.epgOnlyWithProgram
                )
                if (needsRefresh) {
                    _state.value.activeProfile?.let { prof ->
                        if (prev.activeViewerProfileId != settings.activeViewerProfileId) {
                            _state.update {
                                it.copy(
                                    favoriteUids = emptySet(),
                                    favoriteItems = emptyList(),
                                    continueWatching = emptyList(),
                                    recentlyWatched = emptyList(),
                                    liveSlice = it.liveSlice.copy(selectedCategoryId = "", items = emptyList()),
                                    moviesSlice = it.moviesSlice.copy(selectedCategoryId = "", items = emptyList()),
                                    seriesSlice = it.seriesSlice.copy(selectedCategoryId = "", items = emptyList())
                                )
                            }
                            attachProfileObservers(prof)
                            pullCloudSyncIfLinked(force = true)
                        }
                        refreshAllSections(prof)
                    }
                }
                if (prev.syncCode != settings.syncCode && settings.syncCode.isNotBlank()) {
                    pullCloudSyncIfLinked(force = true)
                }
            }
        }

        viewModelScope.launch {
            repo.observeProfiles().collectLatest { list ->
                _state.update { it.copy(profiles = list) }
            }
        }

        viewModelScope.launch {
            repo.observeActiveProfile().collectLatest { profile ->
                if (profile != null) MultiDnsFailover.configure(profile.serverUrl, profile.backupServerUrls)
                _state.update { it.copy(isInitializing = false, activeProfile = profile) }
                profileObserversJob?.cancel()
                if (profile != null) {
                    if (profile.username.isNotBlank()) {
                        val autoCode = DeviceSyncClient.deriveAutoSyncCodeForUsername(profile.username)
                        if (autoCode.length >= 4 && _state.value.settings.syncCode != autoCode) {
                            settingsStore.setSyncCode(autoCode)
                        }
                    }
                    attachProfileObservers(profile)
                    refreshAllSections(profile)
                    pullCloudSyncIfLinked(force = true)
                }
            }
        }
    }

    private fun includeAdultContent(): Boolean {
        val s = _state.value
        if (s.settings.isKidsModeActive) return false
        return !s.settings.parentalEnabled || s.parentalUnlockedSession
    }

    private fun hiddenCategoryIdsFor(profileId: Long, type: String): Set<String> {
        val userPid = effectiveUserProfileId(profileId)
        val prefix = "$userPid|$type|"
        val manualHidden = _state.value.settings.hiddenCategoryKeys
            .asSequence()
            .filter { it.startsWith(prefix) }
            .map { it.removePrefix(prefix) }
            .toMutableSet()
        val langFilter = _state.value.settings.contentLanguageFilter
        if (type == MediaType.LIVE && langFilter != ContentLanguageFilter.ALL) {
            _state.value.allRawCategoriesByType[type].orEmpty().forEach { cat ->
                if (!CategoryLanguageFilter.isCategoryAllowed(cat.name, langFilter)) {
                    manualHidden.add(cat.categoryId)
                }
            }
        }
        return manualHidden
    }

    private fun effectiveUserProfileId(playlistProfileId: Long): Long =
        _state.value.settings.effectiveUserDataProfileId(playlistProfileId)

    private fun resolvedBaseSyncCode(explicit: String = _state.value.settings.syncCode): String {
        val clean = explicit.trim().uppercase()
        if (clean.length >= 4) return clean
        val user = _state.value.activeProfile?.username.orEmpty()
        return DeviceSyncClient.deriveAutoSyncCodeForUsername(user)
    }

    private fun effectiveSyncCode(baseCode: String = _state.value.settings.syncCode): String {
        val clean = resolvedBaseSyncCode(baseCode)
        if (clean.length < 4) return ""
        val slot = _state.value.settings.activeViewerProfile.slotIndex
        return if (slot <= 0) clean else "${clean}P$slot"
    }

    private fun scopedHistoryUid(rawUid: String): String {
        val slot = _state.value.settings.activeViewerProfile.slotIndex
        if (slot <= 0) return rawUid
        val prefix = "vp${slot}_"
        return if (rawUid.startsWith(prefix)) rawUid else "$prefix$rawUid"
    }

    private fun unscopedHistoryUid(storedUid: String): String {
        val slot = _state.value.settings.activeViewerProfile.slotIndex
        if (slot <= 0) return storedUid
        val prefix = "vp${slot}_"
        return storedUid.removePrefix(prefix)
    }

    private fun attachProfileObservers(profile: ProfileEntity) {
        profileObserversJob?.cancel()
        val userPid = effectiveUserProfileId(profile.id)
        profileObserversJob = viewModelScope.launch {
            launch {
                repo.observeFavoriteUids(userPid).collectLatest { uids ->
                    val set = uids.toSet()
                    val favItems = repo.getFavorites(userPid, includeAdultContent())
                    val counts = repo.getCounts(profile.id, includeAdultContent())
                    _state.update {
                        it.copy(
                            favoriteUids = set,
                            favoriteItems = favItems,
                            counts = counts
                        )
                    }
                    if (_state.value.liveSlice.selectedCategoryId == CatalogRepository.CAT_FAVORITES) {
                        reloadCatalogSlice(MediaType.LIVE, resetOffset = true)
                    }
                    if (_state.value.moviesSlice.selectedCategoryId == CatalogRepository.CAT_FAVORITES) {
                        reloadCatalogSlice(MediaType.MOVIE, resetOffset = true)
                    }
                    if (_state.value.seriesSlice.selectedCategoryId == CatalogRepository.CAT_FAVORITES) {
                        reloadCatalogSlice(MediaType.SERIES, resetOffset = true)
                    }
                }
            }
            launch {
                repo.observeContinueWatching(userPid).collectLatest { cw ->
                    _state.update { it.copy(continueWatching = cw) }
                }
            }
            launch {
                repo.observeRecentlyWatched(userPid).collectLatest { recent ->
                    _state.update { it.copy(recentlyWatched = recent) }
                    if (_state.value.liveSlice.selectedCategoryId == CatalogRepository.CAT_HISTORY) {
                        reloadCatalogSlice(MediaType.LIVE, resetOffset = true)
                    }
                    if (_state.value.moviesSlice.selectedCategoryId == CatalogRepository.CAT_HISTORY) {
                        reloadCatalogSlice(MediaType.MOVIE, resetOffset = true)
                    }
                    if (_state.value.seriesSlice.selectedCategoryId == CatalogRepository.CAT_HISTORY) {
                        reloadCatalogSlice(MediaType.SERIES, resetOffset = true)
                    }
                }
            }
        }
    }

    private var didAutoOpenLastChannel = false
    private var didCheckAutoCatalogSync = false

    private fun refreshAllSections(profile: ProfileEntity) {
        categoryCache.clear()
        viewModelScope.launch {
            val incAdult = includeAdultContent()
            val userPid = effectiveUserProfileId(profile.id)
            val hiddenMovies = hiddenCategoryIdsFor(profile.id, MediaType.MOVIE)
            val hiddenSeries = hiddenCategoryIdsFor(profile.id, MediaType.SERIES)

            val counts = repo.getCounts(profile.id, incAdult)
            val isKids = _state.value.settings.isKidsModeActive
            val freshMovies = repo.getFeatured(profile.id, MediaType.MOVIE, incAdult, 40)
                .filterNot { it.categoryId in hiddenMovies }
            val freshSeries = repo.getFeatured(profile.id, MediaType.SERIES, incAdult, 40)
                .filterNot { it.categoryId in hiddenSeries }
            val featuredMovies = freshMovies.distinctBy { TrendingClient.normalizeTitle(it.name).ifEmpty { it.uid } }.take(30)
            val featuredSeries = freshSeries.distinctBy { TrendingClient.normalizeTitle(it.name).ifEmpty { it.uid } }.take(30)

            // Personalize Home showcase slides asynchronously so startup & navigation stay instant
            homeRecsJob?.cancel()
            homeRecsJob = viewModelScope.launch {
                val recMovies = repo.getRecommendedItems(
                    profileId = profile.id,
                    userProfileId = userPid,
                    type = MediaType.MOVIE,
                    includeAdult = incAdult,
                    hiddenCategoryIds = hiddenMovies,
                    isKidsMode = isKids,
                    childAge = _state.value.settings.activeViewerProfile.childAge,
                    limit = 16
                )
                val recSeries = repo.getRecommendedItems(
                    profileId = profile.id,
                    userProfileId = userPid,
                    type = MediaType.SERIES,
                    includeAdult = incAdult,
                    hiddenCategoryIds = hiddenSeries,
                    isKidsMode = isKids,
                    childAge = _state.value.settings.activeViewerProfile.childAge,
                    limit = 16
                )
                val trendingMovies: List<MediaItemEntity>
                val trendingSeries: List<MediaItemEntity>
                if (!isKids) {
                    val liveTrending = TrendingClient.getTrendingTitles()
                    trendingMovies = repo.getTrendingCatalogMatches(
                        profileId = profile.id,
                        type = MediaType.MOVIE,
                        trendingTitles = liveTrending.movieTitles,
                        includeAdult = incAdult,
                        hiddenCategoryIds = hiddenMovies,
                        limit = 20
                    )
                    trendingSeries = repo.getTrendingCatalogMatches(
                        profileId = profile.id,
                        type = MediaType.SERIES,
                        trendingTitles = liveTrending.seriesTitles,
                        includeAdult = incAdult,
                        hiddenCategoryIds = hiddenSeries,
                        limit = 20
                    )
                } else {
                    trendingMovies = emptyList()
                    trendingSeries = emptyList()
                }
                val randomMovies = if (isKids) emptyList() else repo.getRandomShowcase(profile.id, MediaType.MOVIE, incAdult, 30)
                    .filterNot { it.categoryId in hiddenMovies }
                val randomSeries = if (isKids) emptyList() else repo.getRandomShowcase(profile.id, MediaType.SERIES, incAdult, 30)
                    .filterNot { it.categoryId in hiddenSeries }
                val trendUidSet = (trendingMovies + trendingSeries).map { it.uid }.toSet()

                val blendedMovies = if (isKids && recMovies.isNotEmpty()) {
                    recMovies.distinctBy { TrendingClient.normalizeTitle(it.name).ifEmpty { it.uid } }.take(30)
                } else {
                    (trendingMovies.take(14) + recMovies.take(12) + freshMovies.take(14) + randomMovies.take(20))
                        .distinctBy { TrendingClient.normalizeTitle(it.name).ifEmpty { it.uid } }
                        .take(36)
                }
                val blendedSeries = if (isKids && recSeries.isNotEmpty()) {
                    recSeries.distinctBy { TrendingClient.normalizeTitle(it.name).ifEmpty { it.uid } }.take(30)
                } else {
                    (trendingSeries.take(14) + recSeries.take(12) + freshSeries.take(14) + randomSeries.take(20))
                        .distinctBy { TrendingClient.normalizeTitle(it.name).ifEmpty { it.uid } }
                        .take(36)
                }
                _state.update {
                    it.copy(
                        featuredMovies = blendedMovies,
                        featuredSeries = blendedSeries,
                        trendingUids = trendUidSet,
                        heroItem = blendedMovies.firstOrNull() ?: blendedSeries.firstOrNull() ?: it.heroItem
                    )
                }
                // Pre-warm normalized title index in background so Actor Search responds in ~1s
                repo.prewarmTitleIndex(profile.id, incAdult)
            }
            val favorites = repo.getFavorites(userPid, incAdult)
            val hero = featuredMovies.firstOrNull() ?: featuredSeries.firstOrNull()

            val rawLive = repo.getCategories(profile.id, MediaType.LIVE, incAdult)
            val rawMovies = repo.getCategories(profile.id, MediaType.MOVIE, incAdult)
            val rawSeries = repo.getCategories(profile.id, MediaType.SERIES, incAdult)

            _state.update {
                it.copy(
                    counts = counts,
                    featuredMovies = featuredMovies,
                    featuredSeries = featuredSeries,
                    favoriteItems = favorites,
                    heroItem = hero,
                    allRawCategoriesByType = mapOf(
                        MediaType.LIVE to rawLive,
                        MediaType.MOVIE to rawMovies,
                        MediaType.SERIES to rawSeries
                    )
                )
            }
            reloadCatalogSlice(MediaType.LIVE, resetOffset = true, refreshCategories = true)
            reloadCatalogSlice(MediaType.MOVIE, resetOffset = true, refreshCategories = true)
            reloadCatalogSlice(MediaType.SERIES, resetOffset = true, refreshCategories = true)
            refreshAccountDetails()

            val s = _state.value.settings
            if (!didCheckAutoCatalogSync && !_state.value.syncProgress.isSyncing) {
                didCheckAutoCatalogSync = true
                val nowMs = System.currentTimeMillis()
                val lastSync = s.lastCatalogSyncMs
                if (lastSync <= 0L) {
                    // First launch after update: baseline timestamp so we don't force an immediate resync
                    settingsStore.setLastCatalogSyncMs(nowMs)
                } else if (nowMs - lastSync >= s.catalogSyncFrequency.intervalMs) {
                    syncProfile(profile)
                }
            }
            if (!didAutoOpenLastChannel && s.openOnLastChannel && s.lastLiveChannelUid.isNotBlank() && !s.askProfileOnLaunch) {
                didAutoOpenLastChannel = true
                val lastCh = repo.getMediaItemByUid(s.lastLiveChannelUid)
                if (lastCh != null && lastCh.type == MediaType.LIVE) {
                    openMedia(lastCh)
                }
            }
        }
    }

    fun selectTab(tab: NavTab) {
        _state.update { it.copy(selectedTab = tab, activeSeries = null, activeMovie = null, activeMovieDetails = null) }
        if (tab == NavTab.HOME) {
            refreshPromoFlyers(force = false)
        } else if (tab == NavTab.SETTINGS) {
            refreshCacheSize()
        }
        val mediaType = when (tab) {
            NavTab.LIVE -> MediaType.LIVE
            NavTab.MOVIES -> MediaType.MOVIE
            NavTab.SERIES -> MediaType.SERIES
            else -> null
        }
        if (mediaType != null) {
            val profile = _state.value.activeProfile ?: return
            val includeAdult = includeAdultContent()
            viewModelScope.launch {
                val (histCount, _) = repo.queryCatalog(
                    profileId = profile.id,
                    type = mediaType,
                    categoryId = CatalogRepository.CAT_HISTORY,
                    query = "",
                    sortMode = SortMode.RECENT,
                    includeAdult = includeAdult,
                    offset = 0,
                    limit = 1,
                    userProfileId = effectiveUserProfileId(profile.id)
                )
                val targetCat = if (histCount > 0) CatalogRepository.CAT_HISTORY else ""
                updateSliceCategory(mediaType, targetCat)
            }
        }
    }

    fun openManualLoginFallback(show: Boolean) {
        _state.update { it.copy(showManualLoginFallback = show, loginError = null) }
    }

    fun checkMacActivation(silent: Boolean = false) {
        val mac = _state.value.deviceMacId.ifBlank { MacActivationClient.getDeviceMacId(app) }
        val existing = _state.value.activeProfile
        if (!silent) {
            _state.update { it.copy(macBusy = true, macMessage = null) }
        }
        viewModelScope.launch {
            val res = MacActivationClient.checkActivation(
                macId = mac,
                existingUsername = existing?.username.orEmpty(),
                existingPassword = existing?.password.orEmpty(),
                existingLabel = existing?.name.orEmpty()
            )
            res.onSuccess { resp ->
                when (resp.status) {
                    "active" -> {
                        val cur = _state.value.activeProfile
                        val normCurSrv = cur?.serverUrl?.trim()?.removeSuffix("/").orEmpty()
                        val normRespSrv = resp.serverUrl.trim().removeSuffix("/")
                        val needsApply = cur == null ||
                            (normRespSrv.isNotBlank() && !normCurSrv.equals(normRespSrv, ignoreCase = true)) ||
                            (resp.username.isNotBlank() && !cur.username.equals(resp.username.trim(), ignoreCase = true)) ||
                            (resp.password.isNotBlank() && cur.password != resp.password.trim())
                        _state.update {
                            it.copy(
                                macStatus = "active",
                                macBusy = false,
                                macMessage = null,
                                showManualLoginFallback = false
                            )
                        }
                        val normBackup = resp.backupServerUrls.trim()
                        val panelLang = ContentLanguageFilter.fromCode(resp.contentLanguage).code
                        if (panelLang != _state.value.settings.lastPanelContentLanguage) {
                            if (panelLang != "ALL" || _state.value.settings.lastPanelContentLanguage.isNotBlank()) {
                                settingsStore.applyPanelContentLanguage(panelLang)
                            }
                        }
                        if (needsApply && resp.serverUrl.isNotBlank() && resp.username.isNotBlank() && resp.password.isNotBlank()) {
                            val label = resp.client.ifBlank { "TiendaTV" }
                            addXtreamProfile(label, resp.serverUrl, resp.username, resp.password, normBackup)
                        } else if (cur != null && cur.backupServerUrls.trim() != normBackup) {
                            repo.updateProfileBackupUrls(cur, normBackup)
                            MultiDnsFailover.configure(cur.serverUrl, normBackup)
                        }
                    }
                    "paused" -> {
                        _state.update {
                            it.copy(
                                macStatus = "paused",
                                macBusy = false,
                                activePlayback = null,
                                macMessage = "Pantalla pausada por el administrador."
                            )
                        }
                    }
                    "expired" -> {
                        _state.update {
                            it.copy(
                                macStatus = "expired",
                                macBusy = false,
                                activePlayback = null,
                                macMessage = "Suscripción vencida (${resp.expiresAt})."
                            )
                        }
                    }
                    else -> {
                        _state.update {
                            it.copy(
                                macStatus = "pending",
                                macBusy = false,
                                macMessage = if (!silent) "Aún pendiente de activación en el panel." else it.macMessage
                            )
                        }
                    }
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        macBusy = false,
                        macMessage = if (!silent) "No se pudo conectar: ${err.message ?: "revisa tu internet"}" else it.macMessage
                    )
                }
            }
        }
    }

    fun openAddProfileModal(show: Boolean) {
        if (show) TiendaPlayerController.releaseAnyActive()
        _state.update { it.copy(showAddProfileModal = show, activePlayback = if (show) null else it.activePlayback, loginError = null) }
    }

    fun addXtreamProfile(name: String, serverUrl: String, username: String, password: String, backupServerUrls: String = "") {
        if (serverUrl.isBlank() || username.isBlank() || password.isBlank()) {
            _state.update { it.copy(loginError = "Completa URL, usuario y contraseña / Fill all fields") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loginBusy = true, loginError = null) }
            val result = repo.addXtreamProfile(name, serverUrl, username, password, backupServerUrls)
            result.fold(
                onSuccess = { profile ->
                    _state.update { it.copy(loginBusy = false, showAddProfileModal = false) }
                    syncProfile(profile)
                },
                onFailure = { err ->
                    _state.update { it.copy(loginBusy = false, loginError = err.message ?: "Login error") }
                }
            )
        }
    }

    fun addM3uProfile(name: String, playlistUrl: String, epgUrl: String) {
        if (playlistUrl.isBlank()) {
            _state.update { it.copy(loginError = "Ingresa la URL M3U / Enter M3U URL") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loginBusy = true, loginError = null) }
            val result = repo.addM3uProfile(name, playlistUrl, epgUrl)
            result.fold(
                onSuccess = { profile ->
                    _state.update { it.copy(loginBusy = false, showAddProfileModal = false) }
                    syncProfile(profile)
                },
                onFailure = { err ->
                    _state.update { it.copy(loginBusy = false, loginError = err.message ?: "M3U error") }
                }
            )
        }
    }

    fun switchProfile(profile: ProfileEntity) {
        TiendaPlayerController.releaseAnyActive()
        viewModelScope.launch {
            repo.switchProfile(profile.id)
            _state.update { it.copy(showAddProfileModal = false, activePlayback = null, selectedTab = NavTab.HOME) }
        }
    }

    fun deleteProfile(profile: ProfileEntity) {
        TiendaPlayerController.releaseAnyActive()
        viewModelScope.launch {
            repo.deleteProfile(profile.id)
            _state.update { it.copy(activePlayback = null) }
        }
    }

    @Volatile
    private var lastPromoFetchMs: Long = 0L

    fun refreshPromoFlyers(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && (now - lastPromoFetchMs) < 25_000L) return
        lastPromoFetchMs = now
        viewModelScope.launch {
            val promos = MacActivationClient.fetchActivePromos()
            if (promos != _state.value.activePromos) {
                _state.update { it.copy(activePromos = promos) }
            }
        }
    }

    fun syncActiveProfile() {
        val profile = _state.value.activeProfile ?: return
        refreshPromoFlyers(force = true)
        syncProfile(profile)
    }

    private fun syncProfile(profile: ProfileEntity) {
        viewModelScope.launch {
            val existingCounts = repo.getCounts(profile.id, includeAdult = true)
            val hasExistingCatalog = (existingCounts.liveCount + existingCounts.movieCount + existingCounts.seriesCount) > 0
            _state.update {
                it.copy(
                    syncProgress = SyncProgress(
                        isSyncing = true,
                        stage = "SYNC",
                        progressFraction = 0.05f,
                        isBackground = hasExistingCatalog
                    )
                )
            }
            val res = repo.syncProfileCatalog(profile, isBackgroundRefresh = hasExistingCatalog) { stage, fraction ->
                _state.update {
                    it.copy(
                        syncProgress = SyncProgress(
                            isSyncing = true,
                            stage = stage,
                            progressFraction = fraction,
                            isBackground = hasExistingCatalog
                        )
                    )
                }
            }
            if (res.isSuccess) {
                settingsStore.setLastCatalogSyncMs(System.currentTimeMillis())
            }
            _state.update {
                it.copy(
                    syncProgress = SyncProgress(
                        isSyncing = false,
                        error = res.exceptionOrNull()?.message,
                        isBackground = false
                    )
                )
            }
            repo.clearDetailCaches()
            refreshAllSections(profile)
            triggerBackgroundEpgIfNeeded(profile)
        }
    }

    private fun cancelAutoEpgForPlayback() {
        autoEpgJob?.cancel()
        autoEpgJob = null
    }

    private fun triggerBackgroundEpgIfNeeded(profile: ProfileEntity) {
        if (profile.epgUrl.isBlank()) return
        if (_state.value.activePlayback != null) return
        if (autoEpgJob?.isActive == true) return
        val prefKey = "last_epg_sync_${profile.id}"
        val lastSync = epgPrefs.getLong(prefKey, 0L)
        val now = System.currentTimeMillis()
        if (now - lastSync < 24L * 60L * 60L * 1000L) return
        autoEpgJob = viewModelScope.launch {
            // Wait 30s after startup/sync so launch & initial menu browsing stay 100% instant
            delay(30_000L)
            if (_state.value.activePlayback != null) return@launch
            val res = runCatching { repo.refreshXmltvEpg(profile) }
            if (res.isSuccess) {
                epgPrefs.edit().putLong(prefKey, System.currentTimeMillis()).apply()
                if (_state.value.activePlayback == null) {
                    val channels = _state.value.liveSlice.items
                    val map = repo.getCurrentProgramsMap(profile.id, channels)
                    _state.update { it.copy(currentProgramsMap = map) }
                    _state.value.focusedLiveChannel?.let { focusLiveChannel(it) }
                }
            }
        }
    }

    fun refreshEpg() {
        val profile = _state.value.activeProfile ?: return
        cancelAutoEpgForPlayback()
        viewModelScope.launch {
            val res = runCatching { repo.refreshXmltvEpg(profile) }
            if (res.isSuccess) {
                epgPrefs.edit().putLong("last_epg_sync_${profile.id}", System.currentTimeMillis()).apply()
            }
            val channels = _state.value.liveSlice.items
            val map = repo.getCurrentProgramsMap(profile.id, channels)
            _state.update { it.copy(currentProgramsMap = map) }
            _state.value.focusedLiveChannel?.let { focusLiveChannel(it) }
        }
    }

    fun focusLiveChannel(channel: MediaItemEntity) {
        val profile = _state.value.activeProfile ?: return
        _state.update { it.copy(focusedLiveChannel = channel) }
        epgFetchJob?.cancel()
        epgFetchJob = viewModelScope.launch {
            val programs = repo.getEpgForChannel(profile, channel)
            val now = System.currentTimeMillis()
            val currentProg = programs.firstOrNull { now in it.startMs..it.endMs } ?: programs.firstOrNull()
            val key = channel.epgChannelId.ifBlank { channel.streamId }
            _state.update {
                val updatedMap = if (currentProg != null && key.isNotBlank()) {
                    it.currentProgramsMap + (key to currentProg)
                } else {
                    it.currentProgramsMap
                }
                it.copy(focusedChannelEpg = programs, currentProgramsMap = updatedMap)
            }
        }
    }

    fun updateSliceCategory(type: String, categoryId: String) {
        val current = getSliceState(type)
        val isDynamicCategory = categoryId == CatalogRepository.CAT_HISTORY ||
            categoryId == CatalogRepository.CAT_FAVORITES ||
            categoryId == CatalogRepository.CAT_RECOMMENDED
        if (!isDynamicCategory && current.selectedCategoryId == categoryId && current.loadedCategoryId == categoryId) {
            return
        }
        updateSliceState(type) { it.copy(selectedCategoryId = categoryId) }
        reloadCatalogSlice(type, resetOffset = true, refreshCategories = false)
    }

    fun updateSliceQuery(type: String, query: String) {
        updateSliceState(type) { it.copy(searchQuery = query) }
        searchDebounceJob?.cancel()
        searchDebounceJob = viewModelScope.launch {
            delay(220L)
            reloadCatalogSlice(type, resetOffset = true)
        }
    }

    fun cycleSliceSort(type: String) {
        val current = getSliceState(type).sortMode
        val all = SortMode.entries
        val next = all[(current.ordinal + 1) % all.size]
        updateSliceState(type) { it.copy(sortMode = next) }
        reloadCatalogSlice(type, resetOffset = true)
    }

    fun loadMoreSlice(type: String) {
        reloadCatalogSlice(type, resetOffset = false)
    }

    private fun getSliceState(type: String): CatalogSliceState = when (type) {
        MediaType.LIVE -> _state.value.liveSlice
        MediaType.MOVIE -> _state.value.moviesSlice
        else -> _state.value.seriesSlice
    }

    private fun updateSliceState(type: String, block: (CatalogSliceState) -> CatalogSliceState) {
        _state.update {
            when (type) {
                MediaType.LIVE -> it.copy(liveSlice = block(it.liveSlice))
                MediaType.MOVIE -> it.copy(moviesSlice = block(it.moviesSlice))
                else -> it.copy(seriesSlice = block(it.seriesSlice))
            }
        }
    }

    private fun reloadCatalogSlice(type: String, resetOffset: Boolean, refreshCategories: Boolean = false) {
        val profile = _state.value.activeProfile ?: return
        if (!resetOffset && (sliceLoadingMore[type] == true || sliceLoadJobs[type]?.isActive == true)) {
            return
        }
        if (resetOffset) {
            sliceLoadJobs[type]?.cancel()
            sliceLoadingMore[type] = false
        } else {
            sliceLoadingMore[type] = true
        }
        val job = viewModelScope.launch {
            try {
            val incAdult = includeAdultContent()
            val slice = getSliceState(type)
            val targetCategoryId = slice.selectedCategoryId
            val targetQuery = slice.searchQuery
            val targetSort = slice.sortMode
            val hiddenIds = hiddenCategoryIdsFor(profile.id, type)
            val categories = if ((resetOffset && refreshCategories) || slice.categories.isEmpty()) {
                prioritizeCategoriesByLanguage(
                    repo.getCategories(profile.id, type, incAdult).filterNot { it.categoryId in hiddenIds },
                    _state.value.settings.language
                )
            } else {
                slice.categories
            }
            val offset = if (resetOffset) 0 else slice.items.size
            val (rawTotal, rawPage) = repo.queryCatalog(
                profileId = profile.id,
                type = type,
                categoryId = targetCategoryId,
                query = targetQuery,
                sortMode = targetSort,
                includeAdult = incAdult,
                offset = offset,
                limit = AppConfig.CATALOG_PAGE_SIZE,
                userProfileId = effectiveUserProfileId(profile.id),
                hiddenCategoryIds = hiddenIds,
                isKidsMode = _state.value.settings.isKidsModeActive,
                childAge = _state.value.settings.activeViewerProfile.childAge
            )
            // Discard stale query result if user switched category/query/sort while loading
            val latest = getSliceState(type)
            if (latest.selectedCategoryId != targetCategoryId ||
                latest.searchQuery != targetQuery ||
                latest.sortMode != targetSort
            ) {
                return@launch
            }
            val filteredPage = if (hiddenIds.isEmpty()) rawPage else rawPage.filterNot { it.categoryId in hiddenIds }
            val total = if (hiddenIds.isEmpty()) rawTotal else filteredPage.size.coerceAtLeast(if (rawPage.size == filteredPage.size) rawTotal else filteredPage.size)
            var combined = (if (resetOffset) filteredPage else latest.items + filteredPage).distinctBy { it.uid }
            if (type == MediaType.LIVE && _state.value.settings.epgOnlyWithProgram) {
                val epgPreview = repo.getCurrentProgramsMap(profile.id, combined)
                val withProg = combined.filter { ch ->
                    val k = ch.epgChannelId.ifBlank { ch.streamId }
                    epgPreview.containsKey(k)
                }
                if (withProg.isNotEmpty()) combined = withProg
            }
            updateSliceState(type) {
                it.copy(
                    categories = categories,
                    loadedCategoryId = targetCategoryId,
                    totalCount = total,
                    items = combined,
                    hasMore = combined.size < total
                )
            }
            if (type == MediaType.LIVE) {
                val epgMap = repo.getCurrentProgramsMap(profile.id, combined)
                _state.update { it.copy(currentProgramsMap = epgMap) }
                if (resetOffset && combined.isNotEmpty() && _state.value.focusedLiveChannel == null) {
                    focusLiveChannel(combined.first())
                }
            } else if (resetOffset && slice.searchQuery.trim().length >= 3) {
                val trimmedQuery = slice.searchQuery.trim()
                val actorTitles = ActorSearchClient.findTitlesByActor(trimmedQuery)
                val targetTitles = if (type == MediaType.MOVIE) actorTitles.movieTitles else actorTitles.seriesTitles
                if (targetTitles.isNotEmpty() && getSliceState(type).searchQuery.trim() == trimmedQuery) {
                    val extra = repo.getTrendingCatalogMatches(
                        profileId = profile.id,
                        type = type,
                        trendingTitles = targetTitles,
                        includeAdult = incAdult,
                        hiddenCategoryIds = hiddenIds,
                        limit = 80
                    )
                    if (extra.isNotEmpty() && getSliceState(type).searchQuery.trim() == trimmedQuery) {
                        val seen = combined.mapTo(HashSet()) { it.uid }
                        val merged = combined + extra.filter { seen.add(it.uid) }
                        updateSliceState(type) {
                            it.copy(
                                totalCount = maxOf(it.totalCount, merged.size),
                                items = merged
                            )
                        }
                    }
                }
            }
            } finally {
                if (!resetOffset) sliceLoadingMore[type] = false
            }
        }
        if (resetOffset) {
            sliceLoadJobs[type] = job
        }
    }

    fun updateGlobalSearch(query: String, typeFilter: String = _state.value.globalSearchTypeFilter) {
        val trimmedInput = query.trim()
        val shouldSearch = trimmedInput.length >= 2
        _state.update {
            it.copy(
                globalSearchQuery = query,
                globalSearchTypeFilter = typeFilter,
                globalSearchLoading = shouldSearch,
                globalSearchResults = if (shouldSearch) it.globalSearchResults else emptyList()
            )
        }
        val profile = _state.value.activeProfile ?: return
        searchDebounceJob?.cancel()
        if (!shouldSearch) return
        searchDebounceJob = viewModelScope.launch {
            delay(180L)
            val includeAdult = includeAdultContent()
            val trimmed = query.trim()
            val runActor = trimmed.length >= 3 && typeFilter != MediaType.LIVE

            // Fire local SQL search AND TMDB actor filmography lookup IN PARALLEL so actor results don't wait on SQLite!
            val localJob = async {
                val rawResults = repo.searchGlobal(profile.id, typeFilter, query, includeAdult)
                rawResults.filterNot { item ->
                    item.categoryId in hiddenCategoryIdsFor(profile.id, item.type)
                }
            }
            val actorJob = if (runActor) async { ActorSearchClient.findTitlesByActor(trimmed) } else null

            val titleResults = localJob.await()
            _state.update {
                it.copy(
                    globalSearchResults = titleResults,
                    globalSearchLoading = false
                )
            }

            if (actorJob != null) {
                val actorTitles = actorJob.await()
                val movieJob = if ((typeFilter.isBlank() || typeFilter == MediaType.MOVIE) && actorTitles.movieTitles.isNotEmpty()) {
                    async {
                        repo.getTrendingCatalogMatches(
                            profileId = profile.id,
                            type = MediaType.MOVIE,
                            trendingTitles = actorTitles.movieTitles,
                            includeAdult = includeAdult,
                            hiddenCategoryIds = hiddenCategoryIdsFor(profile.id, MediaType.MOVIE),
                            limit = 80
                        )
                    }
                } else null
                val seriesJob = if ((typeFilter.isBlank() || typeFilter == MediaType.SERIES) && actorTitles.seriesTitles.isNotEmpty()) {
                    async {
                        repo.getTrendingCatalogMatches(
                            profileId = profile.id,
                            type = MediaType.SERIES,
                            trendingTitles = actorTitles.seriesTitles,
                            includeAdult = includeAdult,
                            hiddenCategoryIds = hiddenCategoryIdsFor(profile.id, MediaType.SERIES),
                            limit = 50
                        )
                    }
                } else null

                val extra = ArrayList<MediaItemEntity>()
                movieJob?.await()?.let { extra.addAll(it) }
                seriesJob?.await()?.let { extra.addAll(it) }
                if (extra.isNotEmpty()) {
                    val seen = titleResults.mapTo(HashSet()) { it.uid }
                    val merged = titleResults + extra.filter { seen.add(it.uid) }
                    _state.update { it.copy(globalSearchResults = merged) }
                }
            }
        }
    }

    fun toggleFavorite(item: MediaItemEntity) {
        val profile = _state.value.activeProfile ?: return
        val currentlyFav = _state.value.favoriteUids.contains(item.uid)
        viewModelScope.launch {
            repo.toggleFavorite(effectiveUserProfileId(profile.id), item, currentlyFav)
            scheduleCloudSyncPush(
                delayMs = 1200L,
                removedFavoriteUid = if (currentlyFav) item.uid else null
            )
        }
    }

    fun openMedia(item: MediaItemEntity) {
        if (item.isAdult && _state.value.settings.parentalEnabled && !_state.value.parentalUnlockedSession) {
            _state.update { it.copy(pendingParentalItem = item, pinError = false) }
            return
        }
        proceedOpenMedia(item)
    }

    fun verifyParentalPin(enteredPin: String) {
        val s = _state.value.settings
        val masterPin = s.parentalPin
        val targetProfile = _state.value.pendingViewerProfileSwitch
        val targetItem = _state.value.pendingParentalItem
        val openSettings = _state.value.pendingSettingsAccess

        val isMasterMatch = enteredPin == masterPin || (s.useArrowPin && enteredPin.equals(s.arrowPinCode, ignoreCase = true))
        val isOwnPinMatch = targetProfile != null &&
            targetProfile.id != "principal" &&
            !targetProfile.pin.isNullOrBlank() &&
            enteredPin == targetProfile.pin

        val allowed = if (targetProfile != null) {
            isMasterMatch || isOwnPinMatch
        } else {
            isMasterMatch
        }

        if (allowed) {
            _state.update {
                it.copy(
                    parentalUnlockedSession = if (targetItem != null) true else it.parentalUnlockedSession,
                    pendingParentalItem = null,
                    pendingViewerProfileSwitch = null,
                    pendingSettingsAccess = false,
                    selectedTab = if (openSettings) NavTab.SETTINGS else it.selectedTab,
                    activeSeries = if (openSettings) null else it.activeSeries,
                    activeMovie = if (openSettings) null else it.activeMovie,
                    pinError = false
                )
            }
            if (targetProfile != null) {
                viewModelScope.launch { settingsStore.setActiveViewerProfile(targetProfile.id) }
            }
            if (targetItem != null) {
                _state.value.activeProfile?.let { refreshAllSections(it) }
                proceedOpenMedia(targetItem)
            }
        } else {
            _state.update { it.copy(pinError = true) }
        }
    }

    fun dismissParentalPrompt() {
        _state.update {
            it.copy(
                pendingParentalItem = null,
                pendingViewerProfileSwitch = null,
                pendingSettingsAccess = false,
                pinError = false
            )
        }
    }

    private fun proceedOpenMedia(item: MediaItemEntity) {
        val profile = _state.value.activeProfile ?: return
        if (item.type == MediaType.SERIES && item.streamUrl.isBlank()) {
            _state.update {
                it.copy(
                    activeSeries = item,
                    activeSeriesDetails = null,
                    activeSeriesHistory = emptyMap(),
                    lastWatchedSeriesEpisodeUid = null,
                    loadingSeriesDetails = true
                )
            }
            viewModelScope.launch {
                val (details, histList) = try {
                    coroutineScope {
                        val d = async {
                            try {
                                repo.getSeriesDetails(profile, item.streamId)
                            } catch (t: Throwable) {
                                if (t is CancellationException) throw t
                                null
                            }
                        }
                        val h = async {
                            try {
                                repo.getSeriesHistory(effectiveUserProfileId(profile.id), item.uid)
                            } catch (t: Throwable) {
                                if (t is CancellationException) throw t
                                emptyList()
                            }
                        }
                        d.await() to h.await()
                    }
                } catch (t: Throwable) {
                    if (t is CancellationException) throw t
                    null to emptyList()
                }
                _state.update {
                    if (it.activeSeries?.uid == item.uid) {
                        it.copy(
                            activeSeriesDetails = details,
                            activeSeriesHistory = histList.associateBy { h -> unscopedHistoryUid(h.uid) },
                            lastWatchedSeriesEpisodeUid = histList.firstOrNull()?.let { h -> unscopedHistoryUid(h.uid) },
                            loadingSeriesDetails = false
                        )
                    } else it
                }
            }
        } else if (item.type == MediaType.MOVIE) {
            _state.update {
                it.copy(
                    activeMovie = item,
                    activeMovieDetails = null,
                    activeMovieSavedPosMs = 0L,
                    activeMovieSavedDurationMs = 0L
                )
            }
            viewModelScope.launch {
                val prev = repo.getWatchProgress(scopedHistoryUid(item.uid))
                val savedDur = prev?.durationMs ?: 0L
                val savedPos = effectiveResumePosMs(prev?.positionMs ?: 0L, savedDur)
                _state.update {
                    if (it.activeMovie?.uid == item.uid) {
                        it.copy(activeMovieSavedPosMs = savedPos, activeMovieSavedDurationMs = savedDur)
                    } else it
                }
                if (profile.type == ProfileType.XTREAM && item.streamId.isNotBlank()) {
                    val details = repo.getMovieDetails(profile, item.streamId)
                    _state.update {
                        if (it.activeMovie?.uid == item.uid) it.copy(activeMovieDetails = details) else it
                    }
                }
            }
        } else {
            viewModelScope.launch {
                if (item.type == MediaType.LIVE) {
                    settingsStore.setLastLiveChannelUid(item.uid)
                }
                val prev = repo.getWatchProgress(scopedHistoryUid(item.uid))
                val savedPos = if (item.type == MediaType.LIVE) 0L else effectiveResumePosMs(prev?.positionMs ?: 0L, prev?.durationMs ?: 0L)
                val beh = _state.value.settings.resumeBehavior
                val req = PlaybackRequest(
                    uid = item.uid,
                    mediaUid = item.uid,
                    type = item.type,
                    title = item.name,
                    subtitle = item.year,
                    posterUrl = item.backdropUrl.ifBlank { item.logoUrl },
                    streamUrl = item.streamUrl,
                    resumePositionMs = if (beh == ResumeBehavior.START_OVER) 0L else savedPos,
                    isLive = item.type == MediaType.LIVE
                )
                if (item.type != MediaType.LIVE && beh == ResumeBehavior.ASK && savedPos > 15_000L) {
                    _state.update { it.copy(pendingResumeChoice = req) }
                } else {
                    cancelAutoEpgForPlayback()
                    _state.update { it.copy(activePlayback = req) }
                }
            }
        }
    }

    private fun effectiveResumePosMs(positionMs: Long, durationMs: Long): Long {
        if (positionMs <= 0L) return 0L
        if (durationMs > 0L) {
            val nearEnd = positionMs >= (durationMs - 45_000L).coerceAtLeast(0L)
            val pctWatched = (positionMs.toFloat() / durationMs.toFloat()) >= 0.93f
            if (nearEnd || pctWatched) return 0L
        }
        return positionMs
    }

    fun playSeriesEpisode(series: MediaItemEntity, episode: SeriesEpisode) {
        val epUid = "${series.uid}_ep_${episode.id}"
        viewModelScope.launch {
            val prev = repo.getWatchProgress(scopedHistoryUid(epUid))
            val savedPos = effectiveResumePosMs(prev?.positionMs ?: 0L, prev?.durationMs ?: 0L)
            val beh = _state.value.settings.resumeBehavior
            val req = PlaybackRequest(
                uid = epUid,
                mediaUid = series.uid,
                type = MediaType.SERIES,
                title = series.name,
                subtitle = "S${episode.seasonNumber} E${episode.episodeNumber} • ${episode.title}",
                posterUrl = episode.thumbnailUrl.ifBlank { series.backdropUrl.ifBlank { series.logoUrl } },
                streamUrl = episode.streamUrl,
                resumePositionMs = if (beh == ResumeBehavior.START_OVER) 0L else savedPos,
                isLive = false
            )
            if (beh == ResumeBehavior.ASK && savedPos > 15_000L) {
                _state.update { it.copy(pendingResumeChoice = req) }
            } else {
                cancelAutoEpgForPlayback()
                _state.update { it.copy(activePlayback = req) }
            }
        }
    }

    fun resumeHistory(entry: WatchHistoryEntity) {
        val profile = _state.value.activeProfile
        val beh = _state.value.settings.resumeBehavior
        val savedPos = if (entry.type == MediaType.LIVE) 0L else effectiveResumePosMs(entry.positionMs, entry.durationMs)
        val req = PlaybackRequest(
            uid = unscopedHistoryUid(entry.uid),
            mediaUid = entry.mediaUid,
            type = entry.type,
            title = entry.title,
            subtitle = entry.subtitle,
            posterUrl = entry.posterUrl,
            streamUrl = entry.streamUrl,
            resumePositionMs = if (beh == ResumeBehavior.START_OVER) 0L else savedPos,
            isLive = entry.type == MediaType.LIVE
        )
        if (entry.type != MediaType.LIVE && beh == ResumeBehavior.ASK && savedPos > 15_000L) {
            _state.update { it.copy(pendingResumeChoice = req) }
        } else {
            cancelAutoEpgForPlayback()
            _state.update { it.copy(activePlayback = req) }
        }
        // If resuming a Series episode directly from Home, load series details in background for Prev/Next episode buttons
        if (entry.type == MediaType.SERIES && profile != null && _state.value.activeSeries?.uid != entry.mediaUid) {
            viewModelScope.launch {
                val seriesItem = repo.getMediaItemByUid(entry.mediaUid) ?: return@launch
                val details = repo.getSeriesDetails(profile, seriesItem.streamId)
                val histList = repo.getSeriesHistory(effectiveUserProfileId(profile.id), seriesItem.uid)
                _state.update {
                    it.copy(
                        activeSeries = seriesItem,
                        activeSeriesDetails = details,
                        activeSeriesHistory = histList.associateBy { h -> unscopedHistoryUid(h.uid) },
                        lastWatchedSeriesEpisodeUid = histList.firstOrNull()?.let { h -> unscopedHistoryUid(h.uid) }
                    )
                }
            }
        }
    }

    fun switchSeriesEpisodeByOffset(delta: Int) {
        val playback = _state.value.activePlayback ?: return
        if (playback.type != MediaType.SERIES) return
        val series = _state.value.activeSeries ?: return
        val details = _state.value.activeSeriesDetails ?: return
        val allEpisodes = details.seasons.toSortedMap().values.flatten()
        val idx = allEpisodes.indexOfFirst { "${series.uid}_ep_${it.id}" == playback.uid }
        if (idx < 0) return
        val nextIdx = (idx + delta).coerceIn(0, allEpisodes.lastIndex)
        if (nextIdx != idx) {
            playSeriesEpisode(series, allEpisodes[nextIdx])
        }
    }

    fun switchLiveChannelByOffset(delta: Int) {
        val playback = _state.value.activePlayback ?: return
        if (!playback.isLive) return
        val channels = _state.value.liveSlice.items
        val idx = channels.indexOfFirst { it.uid == playback.uid }
        if (idx < 0) return
        val nextIdx = (idx + delta).coerceIn(0, channels.lastIndex)
        if (nextIdx != idx) {
            val next = channels[nextIdx]
            focusLiveChannel(next)
            proceedOpenMedia(next)
        }
    }

    private var lastClosedPlayback: PlaybackRequest? = null
    private var lastClosedPlaybackAtMs: Long = 0L

    fun savePlaybackProgress(positionMs: Long, durationMs: Long) {
        val profile = _state.value.activeProfile ?: return
        val req = _state.value.activePlayback ?: lastClosedPlayback?.takeIf {
            System.currentTimeMillis() - lastClosedPlaybackAtMs < 5_000L
        } ?: return
        viewModelScope.launch {
            repo.saveWatchProgress(
                WatchHistoryEntity(
                    uid = scopedHistoryUid(req.uid),
                    profileId = effectiveUserProfileId(profile.id),
                    mediaUid = req.mediaUid,
                    type = req.type,
                    title = req.title,
                    subtitle = req.subtitle,
                    posterUrl = req.posterUrl,
                    streamUrl = req.streamUrl,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    lastWatchedAt = System.currentTimeMillis()
                )
            )
            val now = System.currentTimeMillis()
            if (now - lastAutoProgressPushMs >= 20_000L) {
                lastAutoProgressPushMs = now
                scheduleCloudSyncPush(delayMs = 1500L)
            }
        }
    }

    fun closePlayer() {
        val current = _state.value
        current.activePlayback?.let {
            lastClosedPlayback = it
            lastClosedPlaybackAtMs = System.currentTimeMillis()
        }
        val keepLiveShared = current.activePlayback?.isLive == true && current.selectedTab == NavTab.LIVE
        if (!keepLiveShared) {
            TiendaPlayerController.releaseAnyActive()
        }
        _state.update { it.copy(activePlayback = null) }
        val profile = _state.value.activeProfile
        val series = _state.value.activeSeries
        if (profile != null && series != null) {
            viewModelScope.launch {
                val histList = repo.getSeriesHistory(effectiveUserProfileId(profile.id), series.uid)
                _state.update {
                    it.copy(
                        activeSeriesHistory = histList.associateBy { h -> unscopedHistoryUid(h.uid) },
                        lastWatchedSeriesEpisodeUid = histList.firstOrNull()?.let { h -> unscopedHistoryUid(h.uid) }
                    )
                }
            }
        }
        val movie = _state.value.activeMovie
        if (movie != null) {
            viewModelScope.launch {
                val prev = repo.getWatchProgress(scopedHistoryUid(movie.uid))
                val dur = prev?.durationMs ?: 0L
                val pos = effectiveResumePosMs(prev?.positionMs ?: 0L, dur)
                _state.update {
                    if (it.activeMovie?.uid == movie.uid) {
                        it.copy(
                            activeMovieSavedPosMs = pos,
                            activeMovieSavedDurationMs = dur
                        )
                    } else it
                }
            }
        }
        // Immediately sync final watch position to cloud when exiting playback
        scheduleCloudSyncPush(delayMs = 500L)
    }

    fun playActiveMovie(startOver: Boolean = false) {
        val movie = _state.value.activeMovie ?: return
        val details = _state.value.activeMovieDetails
        val savedPos = if (startOver) 0L else effectiveResumePosMs(
            _state.value.activeMovieSavedPosMs,
            _state.value.activeMovieSavedDurationMs
        )
        val req = PlaybackRequest(
            uid = movie.uid,
            mediaUid = movie.uid,
            type = MediaType.MOVIE,
            title = details?.title?.ifBlank { movie.name } ?: movie.name,
            subtitle = details?.releaseDate?.take(4)?.ifBlank { movie.year } ?: movie.year,
            posterUrl = details?.backdropUrl?.ifBlank { movie.backdropUrl.ifBlank { movie.logoUrl } }
                ?: movie.backdropUrl.ifBlank { movie.logoUrl },
            streamUrl = movie.streamUrl,
            resumePositionMs = savedPos,
            isLive = false
        )
        cancelAutoEpgForPlayback()
        _state.update { it.copy(activePlayback = req) }
    }

    fun closeMovieDetail() {
        _state.update {
            it.copy(
                activeMovie = null,
                activeMovieDetails = null,
                activeMovieSavedPosMs = 0L,
                activeMovieSavedDurationMs = 0L
            )
        }
    }

    fun closeSeriesDetail() {
        _state.update { it.copy(activeSeries = null, activeSeriesDetails = null) }
    }

    // Settings mutators
    fun setDarkCinemaMode(enabled: Boolean) = viewModelScope.launch { settingsStore.setDarkCinemaMode(enabled) }
    fun setLanguage(lang: AppLanguage) = viewModelScope.launch {
        val s = _state.value.settings
        val active = s.activeViewerProfile
        val ts = System.currentTimeMillis()
        val updated = s.viewerProfiles.map { vp ->
            if (vp.id == active.id) vp.copy(languageCode = lang.code) else vp
        }
        settingsStore.setViewerProfileLanguage(s.viewerProfiles, active.id, lang, updatedAt = ts)
        pushProfileRosterIfLinked(updated, s.askProfileOnLaunch, ts)
    }
    fun setBufferPreset(preset: BufferPreset) = viewModelScope.launch { settingsStore.setBufferPreset(preset) }
    fun setLiveStreamFormat(format: LiveStreamFormat) = viewModelScope.launch { settingsStore.setLiveStreamFormat(format) }
    fun setSecureDnsMode(mode: SecureDnsMode) = viewModelScope.launch {
        NetworkModule.secureDnsMode = mode
        settingsStore.setSecureDnsMode(mode)
    }
    fun setSoftwareDecoder(prefer: Boolean) = viewModelScope.launch { settingsStore.setPreferSoftwareDecoder(prefer) }
    fun setShowStatsOverlay(show: Boolean) = viewModelScope.launch { settingsStore.setShowStatsOverlay(show) }
    fun setDefaultAspectMode(mode: VideoAspectMode) = viewModelScope.launch { settingsStore.setDefaultAspectMode(mode) }
    fun setParentalControl(enabled: Boolean, pin: String) = viewModelScope.launch {
        val ts = System.currentTimeMillis()
        val s = _state.value.settings
        val cleanPin = if (pin.length == 4) pin else s.parentalPin
        settingsStore.setParentalControl(enabled, cleanPin, updatedAt = ts)
        if (!enabled) _state.update { it.copy(parentalUnlockedSession = false) }
        pushProfileRosterIfLinked(
            profiles = s.viewerProfiles,
            askOnLaunch = s.askProfileOnLaunch,
            updatedAt = ts,
            parentalEnabledOverride = enabled,
            parentalPinOverride = cleanPin
        )
    }
    fun clearHistory() {
        val profile = _state.value.activeProfile ?: return
        viewModelScope.launch { repo.clearHistory(effectiveUserProfileId(profile.id)) }
    }
    fun removeHistoryItem(uid: String) {
        pendingRemovedHistoryUids.add(uid)
        pendingRemovedHistoryUids.add(scopedHistoryUid(uid))
        pendingRemovedHistoryUids.add(unscopedHistoryUid(uid))
        _state.value.recentlyWatched.firstOrNull { it.uid == uid || it.mediaUid == uid }?.let {
            pendingRemovedHistoryUids.add(it.uid)
            pendingRemovedHistoryUids.add(it.mediaUid)
        }
        viewModelScope.launch {
            repo.removeHistoryItem(uid)
            scheduleCloudSyncPush(delayMs = 1200L, removedHistoryUid = uid)
        }
    }

    fun removeMediaFromHistory(media: MediaItemEntity) {
        val profile = _state.value.activeProfile ?: return
        pendingRemovedHistoryUids.add(media.uid)
        pendingRemovedHistoryUids.add(scopedHistoryUid(media.uid))
        _state.value.recentlyWatched.filter { it.mediaUid == media.uid || it.uid == media.uid }.forEach {
            pendingRemovedHistoryUids.add(it.uid)
            pendingRemovedHistoryUids.add(it.mediaUid)
        }
        viewModelScope.launch {
            repo.removeMediaFromHistory(effectiveUserProfileId(profile.id), media.uid)
            reloadCatalogSlice(media.type, resetOffset = true)
            scheduleCloudSyncPush(delayMs = 1200L, removedHistoryUid = media.uid)
        }
    }

    fun confirmResumeChoice(resumeFromSaved: Boolean) {
        val pending = _state.value.pendingResumeChoice ?: return
        cancelAutoEpgForPlayback()
        _state.update {
            it.copy(
                pendingResumeChoice = null,
                activePlayback = if (resumeFromSaved) pending else pending.copy(resumePositionMs = 0L)
            )
        }
    }

    fun dismissResumeChoice() {
        _state.update { it.copy(pendingResumeChoice = null) }
    }

    fun setThemeId(themeId: String) = viewModelScope.launch { settingsStore.setThemeId(themeId) }
    fun setOpenOnLastChannel(enabled: Boolean) = viewModelScope.launch { settingsStore.setOpenOnLastChannel(enabled) }
    fun setAutoPlayNextEpisode(enabled: Boolean) = viewModelScope.launch { settingsStore.setAutoPlayNextEpisode(enabled) }
    fun setSleepTimerMinutes(minutes: Int) = viewModelScope.launch { settingsStore.setSleepTimerMinutes(minutes) }
    fun setStillWatchingHours(hours: Int) = viewModelScope.launch { settingsStore.setStillWatchingHours(hours) }
    fun setRequirePinForPrincipal(enabled: Boolean) = viewModelScope.launch {
        val ts = System.currentTimeMillis()
        val s = _state.value.settings
        settingsStore.setRequirePinForPrincipal(enabled, updatedAt = ts)
        pushProfileRosterIfLinked(
            profiles = s.viewerProfiles,
            askOnLaunch = s.askProfileOnLaunch,
            updatedAt = ts,
            requirePinForPrincipalOverride = enabled
        )
    }
    fun setUseArrowPin(enabled: Boolean) = viewModelScope.launch {
        val ts = System.currentTimeMillis()
        val s = _state.value.settings
        settingsStore.setUseArrowPin(enabled, updatedAt = ts)
        pushProfileRosterIfLinked(
            profiles = s.viewerProfiles,
            askOnLaunch = s.askProfileOnLaunch,
            updatedAt = ts,
            useArrowPinOverride = enabled
        )
    }
    fun setArrowPinCode(code: String) = viewModelScope.launch {
        val clean = code.uppercase().filter { it in "UDLR" }
        if (clean.length != 4) return@launch
        val ts = System.currentTimeMillis()
        val s = _state.value.settings
        settingsStore.setArrowPinCode(clean, updatedAt = ts)
        pushProfileRosterIfLinked(
            profiles = s.viewerProfiles,
            askOnLaunch = s.askProfileOnLaunch,
            updatedAt = ts,
            arrowPinCodeOverride = clean
        )
    }
    fun setResumeBehavior(behavior: ResumeBehavior) = viewModelScope.launch { settingsStore.setResumeBehavior(behavior) }
    fun setDefaultAudioLang(lang: String) = viewModelScope.launch { settingsStore.setDefaultAudioLang(lang) }
    fun setDefaultSubtitleLang(lang: String) = viewModelScope.launch { settingsStore.setDefaultSubtitleLang(lang) }
    fun setSubtitleScale(scale: Float) = viewModelScope.launch { settingsStore.setSubtitleScale(scale) }
    fun setEpgOnlyWithProgram(enabled: Boolean) = viewModelScope.launch { settingsStore.setEpgOnlyWithProgram(enabled) }
    fun setUse24HourClock(enabled: Boolean) = viewModelScope.launch { settingsStore.setUse24HourClock(enabled) }
    fun setCatalogSyncFrequency(freq: CatalogSyncFrequency) = viewModelScope.launch { settingsStore.setCatalogSyncFrequency(freq) }
    fun setAskProfileOnLaunch(enabled: Boolean) = viewModelScope.launch {
        val ts = System.currentTimeMillis()
        settingsStore.setAskProfileOnLaunch(enabled, updatedAt = ts)
        pushProfileRosterIfLinked(
            profiles = _state.value.settings.viewerProfiles,
            askOnLaunch = enabled,
            updatedAt = ts
        )
    }

    fun openStartupProfilePicker() {
        _state.update { it.copy(showStartupProfilePicker = true) }
    }

    fun dismissStartupProfilePicker() {
        _state.update { it.copy(showStartupProfilePicker = false) }
    }

    fun previewExpirationReminder() {
        _state.update { it.copy(showExpirationReminder = true, previewExpirationDays = 3) }
    }

    fun dismissExpirationReminder() {
        val wasPreview = _state.value.previewExpirationDays != null
        _state.update { it.copy(showExpirationReminder = false, previewExpirationDays = null) }
        if (!wasPreview) {
            val today = System.currentTimeMillis() / 86_400_000L
            viewModelScope.launch { settingsStore.setLastRenewalReminderDay(today) }
        }
    }

    fun toggleCategoryHidden(type: String, categoryId: String) {
        val profile = _state.value.activeProfile ?: return
        val userPid = effectiveUserProfileId(profile.id)
        val key = "$userPid|$type|$categoryId"
        viewModelScope.launch { settingsStore.toggleCategoryHidden(key) }
    }

    fun setContentLanguageFilter(filter: ContentLanguageFilter) {
        viewModelScope.launch { settingsStore.setContentLanguageFilter(filter) }
    }

    fun showAllCategoriesForType(type: String) {
        val profile = _state.value.activeProfile ?: return
        val userPid = effectiveUserProfileId(profile.id)
        viewModelScope.launch { settingsStore.clearHiddenCategoriesForPrefix("$userPid|$type|") }
    }

    fun selectViewerProfile(target: ViewerProfile) {
        val s = _state.value.settings
        val current = s.activeViewerProfile
        val hasKidsProfiles = s.viewerProfiles.any { it.isKids }
        val fromPicker = _state.value.showStartupProfilePicker

        val needsPin = when {
            // Entering Principal when other profiles exist -> only requires PIN when enabled in Settings -> Security
            target.id == "principal" && s.requirePinForPrincipal && (current.id != "principal" || (fromPicker && s.viewerProfiles.size > 1)) -> true
            // Entering any non-Principal profile that has its own personal PIN -> requires that profile's PIN or Master PIN
            target.id != "principal" && !target.pin.isNullOrBlank() && (current.id != target.id || fromPicker) -> true
            // Kids trying to enter a non-Kids profile -> only requires PIN when enabled in Settings -> Security
            current.isKids && !target.isKids && s.requirePinForPrincipal -> true
            else -> false
        }

        if (needsPin) {
            _state.update {
                it.copy(
                    pendingViewerProfileSwitch = target,
                    pinError = false,
                    showStartupProfilePicker = false
                )
            }
            return
        }

        _state.update { it.copy(showStartupProfilePicker = false) }
        if (current.id != target.id) {
            viewModelScope.launch { settingsStore.setActiveViewerProfile(target.id) }
        }
    }

    fun setActiveViewerProfilePin(newPin: String) {
        val s = _state.value.settings
        val active = s.activeViewerProfile
        val ts = System.currentTimeMillis()
        val updated = s.viewerProfiles.map { vp ->
            if (vp.id == active.id) vp.copy(pin = newPin.trim().ifBlank { null }) else vp
        }
        viewModelScope.launch {
            settingsStore.setViewerProfilePin(s.viewerProfiles, active.id, newPin, updatedAt = ts)
            pushProfileRosterIfLinked(updated, s.askProfileOnLaunch, ts)
        }
    }

    fun setActiveViewerProfileAvatar(avatarId: Int) {
        val s = _state.value.settings
        val active = s.activeViewerProfile
        val ts = System.currentTimeMillis()
        val updated = s.viewerProfiles.map { vp ->
            if (vp.id == active.id) vp.copy(avatarId = avatarId) else vp
        }
        viewModelScope.launch {
            settingsStore.setViewerProfileAvatar(s.viewerProfiles, active.id, avatarId, updatedAt = ts)
            pushProfileRosterIfLinked(updated, s.askProfileOnLaunch, ts)
        }
    }

    fun updateViewerProfileByPrincipal(targetId: String, childAge: Int?, pin: String?) {
        val s = _state.value.settings
        if (s.activeViewerProfile.id != "principal" || targetId == "principal") return
        val ts = System.currentTimeMillis()
        val updated = s.viewerProfiles.map { vp ->
            if (vp.id == targetId) {
                vp.copy(
                    childAge = if (vp.isKids) childAge?.coerceIn(1, 17) else null,
                    pin = pin?.trim()?.ifBlank { null }
                )
            } else vp
        }
        viewModelScope.launch {
            settingsStore.updateViewerProfile(s.viewerProfiles, targetId, childAge, pin, updatedAt = ts)
            pushProfileRosterIfLinked(updated, s.askProfileOnLaunch, ts)
        }
    }

    fun addViewerProfile(name: String, isKids: Boolean, childAge: Int? = null) {
        val clean = name.trim()
        if (clean.isBlank()) return
        val existing = _state.value.settings.viewerProfiles
        val nextSlot = (existing.maxOfOrNull { it.slotIndex } ?: 0) + 1
        val validAge = if (isKids && childAge != null) childAge.coerceIn(1, 17) else null
        val created = ViewerProfile(
            id = "vp_${System.currentTimeMillis()}",
            name = clean,
            isKids = isKids,
            slotIndex = nextSlot,
            childAge = validAge
        )
        val updated = existing + created
        val ts = System.currentTimeMillis()
        viewModelScope.launch {
            settingsStore.saveViewerProfiles(updated, _state.value.settings.activeViewerProfileId, updatedAt = ts)
            pushProfileRosterIfLinked(updated, _state.value.settings.askProfileOnLaunch, ts)
        }
    }

    fun deleteViewerProfile(profile: ViewerProfile) {
        if (profile.id == "principal") return
        val remaining = _state.value.settings.viewerProfiles.filterNot { it.id == profile.id }
        val nextActive = if (_state.value.settings.activeViewerProfileId == profile.id) "principal" else _state.value.settings.activeViewerProfileId
        val ts = System.currentTimeMillis()
        viewModelScope.launch {
            settingsStore.saveViewerProfiles(remaining, nextActive, updatedAt = ts)
            pushProfileRosterIfLinked(remaining, _state.value.settings.askProfileOnLaunch, ts)
        }
    }

    fun refreshAccountDetails() {
        val profile = _state.value.activeProfile ?: return
        viewModelScope.launch {
            val details = DeviceSyncClient.fetchAccountDetails(profile)
            val s = _state.value.settings
            val today = System.currentTimeMillis() / 86_400_000L
            val days = details.daysLeft
            val shouldRemind = days != null && (days == 7 || days == 3 || days <= 0) && !s.isKidsModeActive && today > s.lastRenewalReminderDay
            _state.update {
                it.copy(
                    accountDetails = details,
                    showExpirationReminder = it.showExpirationReminder || shouldRemind
                )
            }
        }
    }

    fun runNetworkDiagnostics() {
        val profile = _state.value.activeProfile
        viewModelScope.launch {
            _state.update { it.copy(runningNetworkDiag = true) }
            val result = DeviceSyncClient.runNetworkDiagnostics(profile)
            _state.update {
                it.copy(
                    runningNetworkDiag = false,
                    networkDiag = result,
                    accountDetails = result.accountDetails ?: it.accountDetails
                )
            }
        }
    }

    fun onAppForegrounded() {
        pullCloudSyncIfLinked(force = false)
    }

    private fun remapUidToProfile(rawUid: String, profileId: Long): String {
        if (profileId <= 0L || rawUid.isBlank()) return rawUid
        // Remap leading "<oldProfileId>_(LIVE|MOVIE|SERIES)_..." (with optional "vp_<slot>::" prefix) to active profileId
        val vpPrefix = if (rawUid.startsWith("vp_") && rawUid.contains("::")) {
            rawUid.substringBefore("::") + "::"
        } else ""
        val core = if (vpPrefix.isNotEmpty()) rawUid.substringAfter("::") else rawUid
        val remappedCore = core.replaceFirst(Regex("""^\d+_(?=(LIVE|MOVIE|SERIES)_)"""), "${profileId}_")
        return vpPrefix + remappedCore
    }

    private suspend fun applyMergedCloudPayload(userPid: Long, payload: SyncPayload) {
        val activePid = _state.value.activeProfile?.id ?: 0L
        val localFavs = _state.value.favoriteUids
        val skipFavs = synchronized(pendingRemovedFavoriteUids) { pendingRemovedFavoriteUids.toSet() }
        val skipHist = synchronized(pendingRemovedHistoryUids) { pendingRemovedHistoryUids.toSet() }
        payload.favoriteUids.forEach { rawUid ->
            val uid = remapUidToProfile(rawUid, activePid)
            if (!localFavs.contains(uid) && uid !in skipFavs && rawUid !in skipFavs) {
                val item = repo.getMediaItemByUid(uid) ?: repo.getMediaItemByUid(rawUid)
                if (item != null) {
                    repo.toggleFavorite(userPid, item, currentlyFavorite = false)
                }
            }
        }
        val localByUid = _state.value.recentlyWatched.associateBy { it.uid }
        payload.history.forEach { h ->
            val mappedRawUid = remapUidToProfile(h.uid, activePid)
            val mappedMediaUid = remapUidToProfile(h.mediaUid, activePid)
            val targetUid = scopedHistoryUid(mappedRawUid)
            if (h.uid in skipHist || mappedRawUid in skipHist || targetUid in skipHist || h.mediaUid in skipHist || mappedMediaUid in skipHist || unscopedHistoryUid(h.uid) in skipHist) {
                return@forEach
            }
            val local = localByUid[targetUid] ?: localByUid[mappedRawUid] ?: localByUid[h.uid]
            if (local == null || h.lastWatchedAt > local.lastWatchedAt) {
                repo.saveWatchProgress(
                    WatchHistoryEntity(
                        uid = targetUid,
                        profileId = userPid,
                        mediaUid = mappedMediaUid,
                        type = h.type,
                        title = h.title,
                        subtitle = h.subtitle,
                        posterUrl = h.posterUrl,
                        streamUrl = h.streamUrl,
                        positionMs = h.positionMs,
                        durationMs = h.durationMs,
                        lastWatchedAt = h.lastWatchedAt
                    )
                )
            }
        }
    }

    private suspend fun pushProfileRosterIfLinked(
        profiles: List<ViewerProfile>,
        askOnLaunch: Boolean,
        updatedAt: Long,
        parentalEnabledOverride: Boolean? = null,
        parentalPinOverride: String? = null,
        requirePinForPrincipalOverride: Boolean? = null,
        useArrowPinOverride: Boolean? = null,
        arrowPinCodeOverride: String? = null
    ) {
        val s = _state.value.settings
        val baseCode = resolvedBaseSyncCode(s.syncCode)
        if (baseCode.length < 4) return
        DeviceSyncClient.pushProfileRoster(
            endpointUrl = s.syncEndpointUrl,
            baseCode = baseCode,
            viewerProfiles = profiles,
            askProfileOnLaunch = askOnLaunch,
            updatedAt = updatedAt,
            parentalEnabled = parentalEnabledOverride ?: s.parentalEnabled,
            parentalPin = parentalPinOverride ?: s.parentalPin,
            requirePinForPrincipal = requirePinForPrincipalOverride ?: s.requirePinForPrincipal,
            useArrowPin = useArrowPinOverride ?: s.useArrowPin,
            arrowPinCode = arrowPinCodeOverride ?: s.arrowPinCode
        )
    }

    private suspend fun pullAndApplyProfileRoster(endpoint: String, baseCode: String) {
        if (baseCode.length < 4) return
        val remote = DeviceSyncClient.pullProfileRoster(endpoint, baseCode).getOrNull() ?: return
        if (remote.viewerProfiles.isEmpty()) return
        val s = _state.value.settings
        val shouldApply = remote.updatedAt > s.viewerProfilesUpdatedAt ||
            (s.viewerProfiles.size <= 1 && remote.viewerProfiles.size > 1)
        if (shouldApply) {
            val activeStillExists = remote.viewerProfiles.any { it.id == s.activeViewerProfileId }
            val nextActive = if (activeStillExists) s.activeViewerProfileId else "principal"
            settingsStore.saveViewerProfiles(remote.viewerProfiles, nextActive, updatedAt = remote.updatedAt)
            settingsStore.setAskProfileOnLaunch(remote.askProfileOnLaunch, updatedAt = remote.updatedAt)
            if (remote.parentalEnabled != null || !remote.parentalPin.isNullOrBlank()) {
                settingsStore.setParentalControl(
                    enabled = remote.parentalEnabled ?: s.parentalEnabled,
                    pin = remote.parentalPin ?: s.parentalPin,
                    updatedAt = remote.updatedAt
                )
            }
            remote.requirePinForPrincipal?.let {
                settingsStore.setRequirePinForPrincipal(it, updatedAt = remote.updatedAt)
            }
            remote.useArrowPin?.let {
                settingsStore.setUseArrowPin(it, updatedAt = remote.updatedAt)
            }
            remote.arrowPinCode?.takeIf { it.length == 4 }?.let {
                settingsStore.setArrowPinCode(it, updatedAt = remote.updatedAt)
            }
        }
    }

    fun pullCloudSyncIfLinked(force: Boolean = false) {
        val profile = _state.value.activeProfile ?: return
        val baseCode = resolvedBaseSyncCode()
        val code = effectiveSyncCode(baseCode)
        if (code.length < 4) return
        val now = System.currentTimeMillis()
        if (!force && now - lastCloudPullMs < 12_000L) return
        lastCloudPullMs = now
        val endpoint = _state.value.settings.syncEndpointUrl
        val userPid = effectiveUserProfileId(profile.id)

        cloudSyncPullJob?.cancel()
        cloudSyncPullJob = viewModelScope.launch {
            pullAndApplyProfileRoster(endpoint, baseCode)
            val res = DeviceSyncClient.pullSyncSnapshot(endpoint, code)
            res.onSuccess { payload ->
                applyMergedCloudPayload(userPid, payload)
                // If this device has local favorites/history not yet in cloud, push a safe newest-wins merge
                val hasLocalData = _state.value.favoriteUids.isNotEmpty() || _state.value.recentlyWatched.isNotEmpty()
                if (hasLocalData && (payload.favoriteUids.size < _state.value.favoriteUids.size || payload.history.size < _state.value.recentlyWatched.size)) {
                    scheduleCloudSyncPush(delayMs = 2000L)
                }
            }
        }
    }

    private fun scheduleCloudSyncPush(
        delayMs: Long = 1500L,
        removedFavoriteUid: String? = null,
        removedHistoryUid: String? = null
    ) {
        val profile = _state.value.activeProfile ?: return
        val code = effectiveSyncCode()
        if (code.length < 4) return
        val endpoint = _state.value.settings.syncEndpointUrl
        val userPid = effectiveUserProfileId(profile.id)

        if (removedFavoriteUid != null) pendingRemovedFavoriteUids.add(removedFavoriteUid)
        if (removedHistoryUid != null) {
            pendingRemovedHistoryUids.add(removedHistoryUid)
            pendingRemovedHistoryUids.add(scopedHistoryUid(removedHistoryUid))
            pendingRemovedHistoryUids.add(unscopedHistoryUid(removedHistoryUid))
        }

        cloudSyncPushJob?.cancel()
        cloudSyncPushJob = viewModelScope.launch {
            delay(delayMs)
            val removedFavSnap = synchronized(pendingRemovedFavoriteUids) { pendingRemovedFavoriteUids.toSet() }
            val removedHistSnap = synchronized(pendingRemovedHistoryUids) { pendingRemovedHistoryUids.toSet() }
            // Pull & merge newest-wins first (respecting all pending deletions so removed items never resurrect)
            val remote = DeviceSyncClient.pullSyncSnapshot(endpoint, code).getOrNull()
            if (remote != null) {
                applyMergedCloudPayload(userPid, remote)
            }
            val localFavs = _state.value.favoriteUids
            val mergedFavs = buildSet {
                remote?.favoriteUids?.forEach { if (it !in removedFavSnap) add(it) }
                addAll(localFavs)
                removeAll(removedFavSnap)
            }
            val mergedHistoryMap = LinkedHashMap<String, WatchHistoryEntity>()
            remote?.history?.forEach { h ->
                if (h.uid !in removedHistSnap && h.mediaUid !in removedHistSnap && scopedHistoryUid(h.uid) !in removedHistSnap && unscopedHistoryUid(h.uid) !in removedHistSnap) {
                    mergedHistoryMap[h.uid] = WatchHistoryEntity(
                        uid = h.uid,
                        profileId = userPid,
                        mediaUid = h.mediaUid,
                        type = h.type,
                        title = h.title,
                        subtitle = h.subtitle,
                        posterUrl = h.posterUrl,
                        streamUrl = h.streamUrl,
                        positionMs = h.positionMs,
                        durationMs = h.durationMs,
                        lastWatchedAt = h.lastWatchedAt
                    )
                }
            }
            _state.value.recentlyWatched.forEach { local ->
                if (local.uid !in removedHistSnap && local.mediaUid !in removedHistSnap) {
                    val existing = mergedHistoryMap[local.uid]
                    if (existing == null || local.lastWatchedAt >= existing.lastWatchedAt) {
                        mergedHistoryMap[local.uid] = local
                    }
                }
            }
            val mergedHistory = mergedHistoryMap.values
                .sortedByDescending { it.lastWatchedAt }
                .take(60)

            val pushRes = DeviceSyncClient.pushSyncSnapshot(
                endpointUrl = endpoint,
                code = code,
                favoriteUids = mergedFavs,
                history = mergedHistory
            )
            if (pushRes.isSuccess) {
                pendingRemovedFavoriteUids.removeAll(removedFavSnap)
                pendingRemovedHistoryUids.removeAll(removedHistSnap)
            }
            lastCloudPullMs = System.currentTimeMillis()
        }
    }

    fun generateAndPushSyncCode() {
        val profile = _state.value.activeProfile ?: return
        val endpoint = _state.value.settings.syncEndpointUrl
        val baseCode = if (profile.username.isNotBlank()) {
            DeviceSyncClient.deriveAutoSyncCodeForUsername(profile.username).ifBlank { DeviceSyncClient.generateRandomCode() }
        } else {
            _state.value.settings.syncCode.ifBlank { DeviceSyncClient.generateRandomCode() }
        }
        val syncKey = effectiveSyncCode(baseCode)
        val userPid = effectiveUserProfileId(profile.id)
        viewModelScope.launch {
            _state.update { it.copy(syncBusy = true, syncStatusMessage = null) }
            settingsStore.setSyncCode(baseCode)
            val remote = DeviceSyncClient.pullSyncSnapshot(endpoint, syncKey).getOrNull()
            if (remote != null) {
                applyMergedCloudPayload(userPid, remote)
            }
            val mergedFavs = (remote?.favoriteUids.orEmpty() + _state.value.favoriteUids).toSet()
            val mergedMap = LinkedHashMap<String, WatchHistoryEntity>()
            remote?.history?.forEach { h ->
                mergedMap[h.uid] = WatchHistoryEntity(
                    uid = h.uid,
                    profileId = userPid,
                    mediaUid = h.mediaUid,
                    type = h.type,
                    title = h.title,
                    subtitle = h.subtitle,
                    posterUrl = h.posterUrl,
                    streamUrl = h.streamUrl,
                    positionMs = h.positionMs,
                    durationMs = h.durationMs,
                    lastWatchedAt = h.lastWatchedAt
                )
            }
            _state.value.recentlyWatched.forEach { local ->
                val ex = mergedMap[local.uid]
                if (ex == null || local.lastWatchedAt >= ex.lastWatchedAt) {
                    mergedMap[local.uid] = local
                }
            }
            val mergedHistory = mergedMap.values.sortedByDescending { it.lastWatchedAt }.take(60)
            val res = DeviceSyncClient.pushSyncSnapshot(
                endpointUrl = endpoint,
                code = syncKey,
                favoriteUids = mergedFavs,
                history = mergedHistory
            )
            val sNow = _state.value.settings
            DeviceSyncClient.pushProfileRoster(
                endpointUrl = endpoint,
                baseCode = baseCode,
                viewerProfiles = sNow.viewerProfiles,
                askProfileOnLaunch = sNow.askProfileOnLaunch,
                updatedAt = sNow.viewerProfilesUpdatedAt.takeIf { it > 0L } ?: System.currentTimeMillis(),
                parentalEnabled = sNow.parentalEnabled,
                parentalPin = sNow.parentalPin,
                requirePinForPrincipal = sNow.requirePinForPrincipal,
                useArrowPin = sNow.useArrowPin,
                arrowPinCode = sNow.arrowPinCode
            )
            lastCloudPullMs = System.currentTimeMillis()
            _state.update {
                it.copy(
                    syncBusy = false,
                    syncStatusMessage = res.fold(
                        onSuccess = { "Auto-sync active • Code: $baseCode" },
                        onFailure = { "Code $baseCode ready (check tiendatv-sync.php on server)" }
                    )
                )
            }
        }
    }

    fun linkWithSyncCode(inputCode: String) {
        val profile = _state.value.activeProfile ?: return
        val clean = inputCode.trim().uppercase()
        if (clean.length < 4) return
        val endpoint = _state.value.settings.syncEndpointUrl
        val userPid = effectiveUserProfileId(profile.id)
        viewModelScope.launch {
            _state.update { it.copy(syncBusy = true, syncStatusMessage = null) }
            val syncKey = effectiveSyncCode(clean)
            val res = DeviceSyncClient.pullSyncSnapshot(endpoint, syncKey)
            res.fold(
                onSuccess = { payload ->
                    settingsStore.setSyncCode(clean)
                    pullAndApplyProfileRoster(endpoint, clean)
                    applyMergedCloudPayload(userPid, payload)
                    lastCloudPullMs = System.currentTimeMillis()
                    // Push merged state back so both TVs share everything automatically
                    scheduleCloudSyncPush(delayMs = 400L)
                    _state.update {
                        it.copy(
                            syncBusy = false,
                            syncStatusMessage = "Linked & auto-syncing! (${payload.favoriteUids.size} favorites, ${payload.history.size} watched)"
                        )
                    }
                },
                onFailure = { err ->
                    _state.update {
                        it.copy(
                            syncBusy = false,
                            syncStatusMessage = "Could not sync ($clean): ${err.message ?: "check sync server"}"
                        )
                    }
                }
            )
        }
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            val mb = withContext(Dispatchers.IO) {
                val bytes = dirSizeBytes(app.cacheDir)
                bytes / (1024.0 * 1024.0)
            }
            _state.update { it.copy(posterCacheSizeMb = mb) }
        }
    }

    fun clearAppCache() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching { app.cacheDir.resolve("poster_cache").deleteRecursively() }
                runCatching { app.cacheDir.resolve("image_cache").deleteRecursively() }
            }
            refreshCacheSize()
        }
    }

    private fun dirSizeBytes(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var total = 0L
        dir.listFiles()?.forEach { f ->
            total += if (f.isDirectory) dirSizeBytes(f) else f.length()
        }
        return total
    }

    private fun prioritizeCategoriesByLanguage(
        categories: List<CategoryEntity>,
        language: AppLanguage
    ): List<CategoryEntity> {
        if (language == AppLanguage.ES) return categories
        val enTokens = listOf("english", " eng", "eng ", "en |", "| en", "en-", "usa", "us |", "uk |", "canada", "ca |")
        val sorted = categories.sortedBy { cat ->
            val lower = " ${cat.name.lowercase()} "
            if (enTokens.any { lower.contains(it) }) 0 else 1
        }
        if (language != AppLanguage.EN) return sorted
        return sorted.map { cat ->
            if (cat.type == MediaType.MOVIE || cat.type == MediaType.SERIES) {
                cat.copy(name = CategoryLanguageFilter.localizeVodCategoryToEnglish(cat.name))
            } else {
                cat
            }
        }
    }
}
