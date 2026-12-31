package com.tiendatv.player

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Send
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import com.tiendatv.player.config.AppConfig
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Person
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.DialogProperties
import com.tiendatv.player.ui.components.tvFocusable
import com.tiendatv.player.ui.components.GlassPillButton
import kotlinx.coroutines.delay
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tiendatv.player.data.local.MediaType
import com.tiendatv.player.player.PlayerScreen
import com.tiendatv.player.player.TiendaPlayerController
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import com.tiendatv.player.ui.components.FrostedCanvasBackground
import com.tiendatv.player.ui.components.NavTab
import com.tiendatv.player.ui.components.ProfileAvatarBadge
import com.tiendatv.player.ui.components.ArrowPinDialog
import com.tiendatv.player.ui.components.PinEntryDialog
import com.tiendatv.player.ui.components.ProvideSmoothTvScrolling
import com.tiendatv.player.ui.components.TiendaNavigationRail
import com.tiendatv.player.ui.components.WhatsAppQrDialog
import com.tiendatv.player.ui.i18n.stringsFor
import com.tiendatv.player.ui.screens.CatalogGridScreen
import com.tiendatv.player.ui.screens.HomeScreen
import com.tiendatv.player.ui.screens.LiveTvScreen
import com.tiendatv.player.ui.screens.LoginScreen
import com.tiendatv.player.ui.screens.MacActivationScreen
import com.tiendatv.player.ui.screens.SearchScreen
import com.tiendatv.player.ui.screens.MovieDetailScreen
import com.tiendatv.player.ui.screens.SeriesDetailScreen
import com.tiendatv.player.ui.screens.SettingsScreen
import com.tiendatv.player.ui.state.MainViewModel
import com.tiendatv.player.ui.theme.LocalTiendaColors
import com.tiendatv.player.ui.theme.TiendaTvTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TiendaTvRoot(viewModel = viewModel)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppForegrounded()
    }

    override fun onPause() {
        TiendaPlayerController.pauseAnyActive()
        super.onPause()
    }

    override fun onStop() {
        TiendaPlayerController.pauseAnyActive()
        super.onStop()
    }

    override fun onDestroy() {
        TiendaPlayerController.releaseAnyActive()
        super.onDestroy()
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun TiendaTvRoot(viewModel: MainViewModel) {
    val state by viewModel.state.collectAsState()
    val strings = remember(state.settings.language) { stringsFor(state.settings.language) }

    TiendaTvTheme(darkCinemaMode = state.settings.darkCinemaMode, themeId = state.settings.themeId) {
        ProvideSmoothTvScrolling {
            val moviesScrollMemory = remember { mutableStateMapOf<String, Triple<String?, Int, Int>>() }
            val seriesScrollMemory = remember { mutableStateMapOf<String, Triple<String?, Int, Int>>() }
            val searchScrollMemory = remember { mutableStateMapOf<String, Triple<String?, Int, Int>>() }
            val liveScrollMemory = remember { mutableStateMapOf<String, Triple<String?, Int, Int>>() }
            val activePlayback = state.activePlayback
            val appContext = LocalContext.current.applicationContext
            val liveScope = rememberCoroutineScope()
            val isMacBlockedRoot = state.macStatus == "paused" || state.macStatus == "expired"
            val canHostLiveSurface = !state.isInitializing &&
                state.activeProfile != null &&
                !isMacBlockedRoot &&
                !state.showManualLoginFallback &&
                !state.showAddProfileModal
            val keepLiveController = canHostLiveSurface &&
                (state.selectedTab == NavTab.LIVE || activePlayback?.isLive == true)
            val sharedLiveController = if (keepLiveController) {
                remember(
                    state.settings.bufferPreset,
                    state.settings.liveStreamFormat,
                    state.settings.preferSoftwareDecoder,
                    state.settings.language,
                    state.settings.defaultAudioLang,
                    state.settings.defaultSubtitleLang
                ) {
                    TiendaPlayerController(
                        context = appContext,
                        scope = liveScope,
                        bufferPreset = state.settings.bufferPreset,
                        liveStreamFormat = state.settings.liveStreamFormat,
                        preferSoftwareDecoder = state.settings.preferSoftwareDecoder,
                        preferredLanguage = state.settings.language,
                        defaultAudioLang = state.settings.defaultAudioLang,
                        defaultSubtitleLang = state.settings.defaultSubtitleLang,
                        initialAspectMode = state.settings.defaultAspectMode,
                        isLiveMode = true,
                        onProgressPersist = { _, _ -> }
                    )
                }
            } else null

            DisposableEffect(sharedLiveController) {
                onDispose {
                    sharedLiveController?.release()
                }
            }

            var rootBounds by remember { mutableStateOf<Rect?>(null) }
            var livePreviewBounds by remember { mutableStateOf<Rect?>(null) }
            var isLivePreviewFocused by remember { mutableStateOf(false) }
            var pendingRestoreLiveChannelFocus by remember { mutableStateOf(false) }
            var pendingLiveSidebarFocus by remember { mutableStateOf(false) }
            var prevSelectedTab by remember { mutableStateOf(state.selectedTab) }
            LaunchedEffect(state.selectedTab) {
                if (state.selectedTab == NavTab.LIVE && prevSelectedTab != NavTab.LIVE) {
                    pendingLiveSidebarFocus = true
                }
                prevSelectedTab = state.selectedTab
            }
            val isLiveFullscreen = activePlayback?.isLive == true
            val liveExpandProgress by animateFloatAsState(
                targetValue = if (isLiveFullscreen) 1f else 0f,
                animationSpec = tween(
                    durationMillis = if (isLiveFullscreen) 320 else 280,
                    easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
                ),
                label = "liveSingleSurfaceExpand"
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .onGloballyPositioned { rootBounds = it.boundsInRoot() }
            ) {
                // LAYER 1: Main App UI (Guide, Movies, Series, Settings) when not in fullscreen player
                if (activePlayback == null) {
                FrostedCanvasBackground(modifier = Modifier.safeDrawingPadding()) {
                    val activity = LocalContext.current as? Activity
                    var showExitDialog by remember { mutableStateOf(false) }
                    var activeWhatsAppQr by remember { mutableStateOf<Pair<String, String>?>(null) }
                    val isMacBlocked = state.macStatus == "paused" || state.macStatus == "expired"
                    val showMacScreen = !state.isInitializing &&
                        (state.activeProfile == null || isMacBlocked) &&
                        !state.showManualLoginFallback &&
                        !state.showAddProfileModal
                    val showLogin = !state.isInitializing && (state.showAddProfileModal || state.showManualLoginFallback)
                    if (state.isInitializing) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black)
                        )
                    } else if (showMacScreen) {
                        MacActivationScreen(
                            macId = state.deviceMacId,
                            macStatus = state.macStatus,
                            isBusy = state.macBusy,
                            statusMessage = state.macMessage,
                            strings = strings,
                            onCheckNow = { viewModel.checkMacActivation(silent = false) },
                            onSecretManualLogin = { viewModel.openManualLoginFallback(true) }
                        )
                    } else if (showLogin) {
                        LoginScreen(
                            profiles = state.profiles,
                            isBusy = state.loginBusy,
                            errorMessage = state.loginError,
                            strings = strings,
                            onAddXtream = { name, url, user, pass ->
                                viewModel.addXtreamProfile(name, url, user, pass)
                                viewModel.openManualLoginFallback(false)
                            },
                            onAddM3u = { name, m3uUrl, epgUrl ->
                                viewModel.addM3uProfile(name, m3uUrl, epgUrl)
                                viewModel.openManualLoginFallback(false)
                            },
                            onSelectProfile = {
                                viewModel.switchProfile(it)
                                viewModel.openAddProfileModal(false)
                                viewModel.openManualLoginFallback(false)
                            },
                            onCancel = {
                                viewModel.openAddProfileModal(false)
                                viewModel.openManualLoginFallback(false)
                            }
                        )
                    } else {
                        val railFocusRequester = remember { FocusRequester() }
                        val homeFocusRequester = remember { FocusRequester() }
                        val settingsEntryFocus = remember { FocusRequester() }
                        val searchEntryFocus = remember { FocusRequester() }
                        var isRailFocused by remember { mutableStateOf(false) }
                        var settingsResetTick by remember { mutableStateOf(0) }
                        var collapseCatalogSidebars by remember { mutableStateOf(false) }
                        var pendingRailFocusOnEntry by remember { mutableStateOf(false) }
                        LaunchedEffect(pendingRailFocusOnEntry, state.selectedTab) {
                            if (pendingRailFocusOnEntry && (state.selectedTab == NavTab.MOVIES || state.selectedTab == NavTab.SERIES)) {
                                delay(40L)
                                runCatching { railFocusRequester.requestFocus() }
                                delay(120L)
                                pendingRailFocusOnEntry = false
                            }
                        }
                        LaunchedEffect(state.selectedTab, state.activeSeries, state.activeMovie, collapseCatalogSidebars) {
                            if (collapseCatalogSidebars || state.activeMovie != null) {
                                isRailFocused = false
                            }
                            if (state.selectedTab != NavTab.MOVIES && state.selectedTab != NavTab.SERIES) {
                                collapseCatalogSidebars = false
                            }
                        }

                        val isBlockingSync = state.syncProgress.isSyncing && !state.syncProgress.isBackground
                        BackHandler(enabled = state.activeSeries == null && state.activeMovie == null && !collapseCatalogSidebars && !isBlockingSync) {
                            when {
                                showExitDialog -> showExitDialog = false
                                state.selectedTab != NavTab.HOME -> {
                                    if (!isRailFocused) {
                                        try { railFocusRequester.requestFocus() } catch (_: Exception) {
                                            viewModel.selectTab(NavTab.HOME)
                                        }
                                    } else {
                                        viewModel.selectTab(NavTab.HOME)
                                    }
                                }
                                isRailFocused -> {
                                    try { homeFocusRequester.requestFocus() } catch (_: Exception) {}
                                }
                                else -> showExitDialog = true
                            }
                        }

                        val openMovie = state.activeMovie
                        val openSeries = state.activeSeries
                        if (isBlockingSync) {
                            CleanFullScreenSync(
                                stage = state.syncProgress.stage,
                                progress = state.syncProgress.progressFraction,
                                title = strings.syncingCatalog
                            )
                        } else if (openMovie != null) {
                            MovieDetailScreen(
                                movie = openMovie,
                                details = state.activeMovieDetails,
                                savedPositionMs = state.activeMovieSavedPosMs,
                                savedDurationMs = state.activeMovieSavedDurationMs,
                                isFavorite = openMovie.uid in state.favoriteUids,
                                strings = strings,
                                onPlay = { startOver -> viewModel.playActiveMovie(startOver) },
                                onToggleFavorite = { viewModel.toggleFavorite(openMovie) },
                                onBack = { viewModel.closeMovieDetail() }
                            )
                        } else if (openSeries != null) {
                            SeriesDetailScreen(
                                series = openSeries,
                                details = state.activeSeriesDetails,
                                episodeHistory = state.activeSeriesHistory,
                                lastWatchedEpisodeUid = state.lastWatchedSeriesEpisodeUid,
                                isLoading = state.loadingSeriesDetails,
                                isFavorite = openSeries.uid in state.favoriteUids,
                                strings = strings,
                                onPlayEpisode = { ep -> viewModel.playSeriesEpisode(openSeries, ep) },
                                onToggleFavorite = { viewModel.toggleFavorite(openSeries) },
                                onBack = { viewModel.closeSeriesDetail() }
                            )
                        } else {
                            val isHomeMode = state.selectedTab == NavTab.HOME && state.activeSeries == null
                            val watchProgressMap = remember(state.recentlyWatched) {
                                state.recentlyWatched.associate { it.mediaUid to it.progressFraction }
                            }
                            AnimatedContent(
                                targetState = isHomeMode,
                                transitionSpec = {
                                    fadeIn(tween(160, easing = FastOutSlowInEasing)) togetherWith
                                        fadeOut(tween(110))
                                },
                                label = "homeContentCinemaTransition"
                            ) { showingHome ->
                                if (showingHome) {
                                    HomeScreen(
                                        counts = state.counts,
                                        heroItem = state.heroItem,
                                        continueWatching = state.continueWatching,
                                        recentlyWatched = state.recentlyWatched,
                                        favorites = state.favoriteItems,
                                        featuredMovies = state.featuredMovies,
                                        featuredSeries = state.featuredSeries,
                                        favoriteUids = state.favoriteUids,
                                        activePromos = state.activePromos,
                                        strings = strings,
                                        onNavigateTab = { tab ->
                                            collapseCatalogSidebars = false
                                            if (tab == NavTab.MOVIES || tab == NavTab.SERIES) {
                                                pendingRailFocusOnEntry = true
                                            }
                                            viewModel.selectTab(tab)
                                        },
                                        onOpenMedia = { viewModel.openMedia(it) },
                                        onResumeHistory = { viewModel.resumeHistory(it) },
                                        onRemoveHistory = { viewModel.removeHistoryItem(it) },
                                        onClearHistory = { viewModel.clearHistory() },
                                        onToggleFavorite = { viewModel.toggleFavorite(it) },
                                        onReloadCatalog = { viewModel.syncActiveProfile() },
                                        onRefreshPromos = { viewModel.refreshPromoFlyers() },
                                        onExitApp = { showExitDialog = true },
                                        activeProfileName = state.settings.activeViewerProfile.name,
                                        activeProfileSlot = state.settings.activeViewerProfile.slotIndex,
                                        activeProfileAvatarId = state.settings.activeViewerProfile.avatarId,
                                        trendingUids = state.trendingUids,
                                        onOpenProfilePicker = if (state.settings.viewerProfiles.size > 1) {
                                            { viewModel.openStartupProfilePicker() }
                                        } else null,
                                        primaryFocusRequester = homeFocusRequester
                                    )
                                } else {
                                    val isOverlayCatalogMode = (state.selectedTab == NavTab.MOVIES || state.selectedTab == NavTab.SERIES) &&
                                        state.activeSeries == null
                                    val railFloatyEasing = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
                                    val railSpaceDp by animateDpAsState(
                                        targetValue = if (isRailFocused && !pendingLiveSidebarFocus) 150.dp else 56.dp,
                                        animationSpec = tween(durationMillis = 420, easing = railFloatyEasing),
                                        label = "contentRailLockstep"
                                    )
                                    val focusManager = LocalFocusManager.current
                                    var autoCollapseFocusTick by remember { mutableIntStateOf(0) }
                                    LaunchedEffect(autoCollapseFocusTick) {
                                        if (autoCollapseFocusTick > 0) {
                                            delay(120L)
                                            when (state.selectedTab) {
                                                NavTab.SETTINGS -> {
                                                    if (!runCatching { settingsEntryFocus.requestFocus(); true }.getOrDefault(false)) {
                                                        runCatching { focusManager.moveFocus(FocusDirection.Right) }
                                                    }
                                                }
                                                NavTab.SEARCH -> {
                                                    if (!runCatching { searchEntryFocus.requestFocus(); true }.getOrDefault(false)) {
                                                        runCatching { focusManager.moveFocus(FocusDirection.Right) }
                                                    }
                                                }
                                                NavTab.LIVE, NavTab.MOVIES, NavTab.SERIES -> {
                                                    runCatching { focusManager.moveFocus(FocusDirection.Right) }
                                                }
                                                else -> {}
                                            }
                                        }
                                    }
                                    val contentStartPadding = if (isOverlayCatalogMode) 0.dp else railSpaceDp
                                    Box(modifier = Modifier.fillMaxSize()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(start = contentStartPadding)
                                    ) {
                                            when (state.selectedTab) {
                                                    NavTab.HOME -> HomeScreen(
                                                        counts = state.counts,
                                                        heroItem = state.heroItem,
                                                        continueWatching = state.continueWatching,
                                                        recentlyWatched = state.recentlyWatched,
                                                        favorites = state.favoriteItems,
                                                        featuredMovies = state.featuredMovies,
                                                        featuredSeries = state.featuredSeries,
                                                        favoriteUids = state.favoriteUids,
                                                        activePromos = state.activePromos,
                                                        strings = strings,
                                                        onNavigateTab = { viewModel.selectTab(it) },
                                                        onOpenMedia = { viewModel.openMedia(it) },
                                                        onResumeHistory = { viewModel.resumeHistory(it) },
                                                        onRemoveHistory = { viewModel.removeHistoryItem(it) },
                                                        onClearHistory = { viewModel.clearHistory() },
                                                        onToggleFavorite = { viewModel.toggleFavorite(it) },
                                                        onReloadCatalog = { viewModel.syncActiveProfile() },
                                        onRefreshPromos = { viewModel.refreshPromoFlyers() },
                                                        onExitApp = { activity?.finish() }
                                                    )

                                                    NavTab.LIVE -> {
                                                        val liveSaved = liveScrollMemory[state.liveSlice.selectedCategoryId]
                                                        LiveTvScreen(
                                                        categories = state.liveSlice.categories,
                                                        selectedCategoryId = state.liveSlice.selectedCategoryId,
                                                        searchQuery = state.liveSlice.searchQuery,
                                                        totalCount = state.liveSlice.totalCount,
                                                        sortMode = state.liveSlice.sortMode,
                                                        channels = state.liveSlice.items,
                                                        hasMore = state.liveSlice.hasMore,
                                                        focusedChannel = state.focusedLiveChannel,
                                                        currentPrograms = state.currentProgramsMap,
                                                        focusedChannelEpg = state.focusedChannelEpg,
                                                        favoriteUids = state.favoriteUids,
                                                        strings = strings,
                                                        onSelectCategory = { viewModel.updateSliceCategory(MediaType.LIVE, it) },
                                                        onSearchQueryChange = { viewModel.updateSliceQuery(MediaType.LIVE, it) },
                                                        onCycleSort = { viewModel.cycleSliceSort(MediaType.LIVE) },
                                                        onLoadMore = { viewModel.loadMoreSlice(MediaType.LIVE) },
                                                        onFocusChannel = { viewModel.focusLiveChannel(it) },
                                                        onPlayChannel = { viewModel.openMedia(it) },
                                                        onToggleFavorite = { viewModel.toggleFavorite(it) },
                                                        onRefreshEpg = { viewModel.refreshEpg() },
                                                        onRemoveFromHistory = { viewModel.removeMediaFromHistory(it) },
                                                        sharedController = sharedLiveController,
                                                        onPreviewBoundsChanged = { livePreviewBounds = it },
                                                        onPreviewFocusChanged = { isLivePreviewFocused = it },
                                                        restoreChannelFocus = pendingRestoreLiveChannelFocus,
                                                        onConsumedRestoreChannelFocus = { pendingRestoreLiveChannelFocus = false },
                                                        focusSidebarOnEntry = pendingLiveSidebarFocus,
                                                        onConsumedFocusSidebarOnEntry = { pendingLiveSidebarFocus = false },
                                                        initialScrollIndex = liveSaved?.second ?: 0,
                                                        initialScrollOffset = liveSaved?.third ?: 0,
                                                        onSaveScrollFocus = { catId, uid, idx, off ->
                                                            liveScrollMemory[catId] = Triple(uid, idx, off)
                                                        }
                                                    )
                                                    }

                                                    NavTab.MOVIES -> {
                                                        val movieSaved = moviesScrollMemory[state.moviesSlice.selectedCategoryId]
                                                        CatalogGridScreen(
                                                            categories = state.moviesSlice.categories,
                                                            selectedCategoryId = state.moviesSlice.selectedCategoryId,
                                                            searchQuery = state.moviesSlice.searchQuery,
                                                            totalCount = state.moviesSlice.totalCount,
                                                            sortMode = state.moviesSlice.sortMode,
                                                            items = state.moviesSlice.items,
                                                            hasMore = state.moviesSlice.hasMore,
                                                            favoriteUids = state.favoriteUids,
                                                            strings = strings,
                                                            onSelectCategory = { viewModel.updateSliceCategory(MediaType.MOVIE, it) },
                                                            onSearchQueryChange = { viewModel.updateSliceQuery(MediaType.MOVIE, it) },
                                                            onCycleSort = { viewModel.cycleSliceSort(MediaType.MOVIE) },
                                                            onLoadMore = { viewModel.loadMoreSlice(MediaType.MOVIE) },
                                                            onOpenItem = { viewModel.openMedia(it) },
                                                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                                                            watchProgressByMediaUid = watchProgressMap,
                                                            onRemoveFromHistory = { viewModel.removeMediaFromHistory(it) },
                                                            initialFocusedUid = movieSaved?.first,
                                                            initialScrollIndex = movieSaved?.second ?: 0,
                                                            initialScrollOffset = movieSaved?.third ?: 0,
                                                            onSaveScrollFocus = { catId, uid, idx, off ->
                                                                moviesScrollMemory[catId] = Triple(uid, idx, off)
                                                            },
                                                            sidebarsCollapsed = collapseCatalogSidebars,
                                                            onSetSidebarsCollapsed = { collapseCatalogSidebars = it },
                                                            railExpanded = isRailFocused,
                                                            startFocusOnRail = pendingRailFocusOnEntry,
                                                            isCategoryLoaded = state.moviesSlice.loadedCategoryId == state.moviesSlice.selectedCategoryId
                                                        )
                                                    }

                                                    NavTab.SERIES -> {
                                                        val seriesSaved = seriesScrollMemory[state.seriesSlice.selectedCategoryId]
                                                        CatalogGridScreen(
                                                            categories = state.seriesSlice.categories,
                                                            selectedCategoryId = state.seriesSlice.selectedCategoryId,
                                                            searchQuery = state.seriesSlice.searchQuery,
                                                            totalCount = state.seriesSlice.totalCount,
                                                            sortMode = state.seriesSlice.sortMode,
                                                            items = state.seriesSlice.items,
                                                            hasMore = state.seriesSlice.hasMore,
                                                            favoriteUids = state.favoriteUids,
                                                            strings = strings,
                                                            onSelectCategory = { viewModel.updateSliceCategory(MediaType.SERIES, it) },
                                                            onSearchQueryChange = { viewModel.updateSliceQuery(MediaType.SERIES, it) },
                                                            onCycleSort = { viewModel.cycleSliceSort(MediaType.SERIES) },
                                                            onLoadMore = { viewModel.loadMoreSlice(MediaType.SERIES) },
                                                            onOpenItem = { viewModel.openMedia(it) },
                                                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                                                            watchProgressByMediaUid = watchProgressMap,
                                                            onRemoveFromHistory = { viewModel.removeMediaFromHistory(it) },
                                                            initialFocusedUid = seriesSaved?.first,
                                                            initialScrollIndex = seriesSaved?.second ?: 0,
                                                            initialScrollOffset = seriesSaved?.third ?: 0,
                                                            onSaveScrollFocus = { catId, uid, idx, off ->
                                                                seriesScrollMemory[catId] = Triple(uid, idx, off)
                                                            },
                                                            sidebarsCollapsed = collapseCatalogSidebars,
                                                            onSetSidebarsCollapsed = { collapseCatalogSidebars = it },
                                                            railExpanded = isRailFocused,
                                                            startFocusOnRail = pendingRailFocusOnEntry,
                                                            isCategoryLoaded = state.seriesSlice.loadedCategoryId == state.seriesSlice.selectedCategoryId
                                                        )
                                                    }

                                                    NavTab.SEARCH -> {
                                                        val searchKey = "${state.globalSearchQuery}|${state.globalSearchTypeFilter}"
                                                        val searchSaved = searchScrollMemory[searchKey]
                                                        SearchScreen(
                                                            query = state.globalSearchQuery,
                                                            selectedTypeFilter = state.globalSearchTypeFilter,
                                                            results = state.globalSearchResults,
                                                            favoriteUids = state.favoriteUids,
                                                            strings = strings,
                                                            onQueryChange = { viewModel.updateGlobalSearch(it) },
                                                            onSelectTypeFilter = {
                                                                viewModel.updateGlobalSearch(state.globalSearchQuery, it)
                                                            },
                                                            onOpenItem = { viewModel.openMedia(it) },
                                                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                                                            entryFocusRequester = searchEntryFocus,
                                                            initialFocusedUid = searchSaved?.first,
                                                            initialScrollIndex = searchSaved?.second ?: 0,
                                                            initialScrollOffset = searchSaved?.third ?: 0,
                                                            onSaveScrollFocus = { uid, idx, off ->
                                                                searchScrollMemory[searchKey] = Triple(uid, idx, off)
                                                            },
                                                            isSearching = state.globalSearchLoading
                                                        )
                                                    }

                                                    NavTab.SETTINGS -> SettingsScreen(
                                                        settings = state.settings,
                                                        profiles = state.profiles,
                                                        activeProfile = state.activeProfile,
                                                        accountDetails = state.accountDetails,
                                                        networkDiag = state.networkDiag,
                                                        runningNetworkDiag = state.runningNetworkDiag,
                                                        allRawCategoriesByType = state.allRawCategoriesByType,
                                                        syncBusy = state.syncBusy,
                                                        syncStatusMessage = state.syncStatusMessage,
                                                        posterCacheSizeMb = state.posterCacheSizeMb,
                                                        strings = strings,
                                                        onSelectTheme = { viewModel.setThemeId(it) },
                                                        onSelectLanguage = { viewModel.setLanguage(it) },
                                                        onSelectBuffer = { viewModel.setBufferPreset(it) },
                                                        onSelectLiveFormat = { viewModel.setLiveStreamFormat(it) },
                                                        onSelectSecureDns = { viewModel.setSecureDnsMode(it) },
                                                        onToggleSoftwareDecoder = { viewModel.setSoftwareDecoder(it) },
                                                        onSelectAspectMode = { viewModel.setDefaultAspectMode(it) },
                                                        onToggleOpenOnLastChannel = { viewModel.setOpenOnLastChannel(it) },
                                                        onToggleAutoPlayNext = { viewModel.setAutoPlayNextEpisode(it) },
                                                        onSelectSleepTimer = { viewModel.setSleepTimerMinutes(it) },
                                                        onSelectStillWatchingHours = { viewModel.setStillWatchingHours(it) },
                                                        onToggleRequirePinForPrincipal = { viewModel.setRequirePinForPrincipal(it) },
                                                        onToggleUseArrowPin = { viewModel.setUseArrowPin(it) },
                                                        onUpdateArrowPinCode = { viewModel.setArrowPinCode(it) },
                                                        onSelectResumeBehavior = { viewModel.setResumeBehavior(it) },
                                                        onSelectDefaultAudioLang = { viewModel.setDefaultAudioLang(it) },
                                                        onSelectDefaultSubtitleLang = { viewModel.setDefaultSubtitleLang(it) },
                                                        onSelectSubtitleScale = { viewModel.setSubtitleScale(it) },
                                                        onToggleEpgOnlyWithProgram = { viewModel.setEpgOnlyWithProgram(it) },
                                                        onToggleUse24HourClock = { viewModel.setUse24HourClock(it) },
                                                        onSelectCatalogSyncFrequency = { viewModel.setCatalogSyncFrequency(it) },
                                                        onRefreshEpg = { viewModel.refreshEpg() },
                                                        onUpdateParental = { enabled, pin ->
                                                            viewModel.setParentalControl(enabled, pin)
                                                        },
                                                        onClearHistory = { viewModel.clearHistory() },
                                                        onSyncActiveProfile = { viewModel.syncActiveProfile() },
                                                        onSwitchProfile = { viewModel.switchProfile(it) },
                                                        onDeleteProfile = { viewModel.deleteProfile(it) },
                                                        onOpenAddProfile = { viewModel.openAddProfileModal(true) },
                                                        onSelectViewerProfile = { viewModel.selectViewerProfile(it) },
                                                        onAddViewerProfile = { name, kids, age -> viewModel.addViewerProfile(name, kids, age) },
                                                        onDeleteViewerProfile = { viewModel.deleteViewerProfile(it) },
                                                        onToggleAskProfileOnLaunch = { viewModel.setAskProfileOnLaunch(it) },
                                                        onToggleCategoryHidden = { type, catId -> viewModel.toggleCategoryHidden(type, catId) },
                                                        onShowAllCategoriesForType = { type -> viewModel.showAllCategoriesForType(type) },
                                                        onSelectContentLanguage = { viewModel.setContentLanguageFilter(it) },
                                                        onRefreshAccount = { viewModel.refreshAccountDetails() },
                                                        onRunNetworkDiagnostics = { viewModel.runNetworkDiagnostics() },
                                                        onSetShowStatsOverlay = { viewModel.setShowStatsOverlay(it) },
                                                        onGenerateSyncCode = { viewModel.generateAndPushSyncCode() },
                                                        onLinkWithSyncCode = { viewModel.linkWithSyncCode(it) },
                                                        onClearCache = { viewModel.clearAppCache() },
                                                        onSetViewerProfilePin = { viewModel.setActiveViewerProfilePin(it) },
                                                        onSelectViewerAvatar = { viewModel.setActiveViewerProfileAvatar(it) },
                                                        onUpdateViewerProfile = { id, age, pin -> viewModel.updateViewerProfileByPrincipal(id, age, pin) },
                                                        onPreviewExpirationReminder = { viewModel.previewExpirationReminder() },
                                                        resetToMainTick = settingsResetTick,
                                                        entryFocusRequester = settingsEntryFocus,
                                                        onExitLeft = { runCatching { railFocusRequester.requestFocus() } }
                                                    )
                                                }
                                    }
                                    AnimatedVisibility(
                                        visible = !isOverlayCatalogMode || !collapseCatalogSidebars,
                                        enter = slideInHorizontally(tween(340, easing = FastOutSlowInEasing)) { -it } + fadeIn(tween(240)),
                                        exit = slideOutHorizontally(tween(340, easing = FastOutSlowInEasing)) { -it } + fadeOut(tween(200)),
                                        modifier = Modifier.align(Alignment.CenterStart)
                                    ) {
                                        TiendaNavigationRail(
                                            selectedTab = state.selectedTab,
                                            strings = strings,
                                            onSelectTab = { tab ->
                                                collapseCatalogSidebars = false
                                                if (tab == NavTab.SETTINGS && state.selectedTab == NavTab.SETTINGS) {
                                                    settingsResetTick++
                                                } else {
                                                    viewModel.selectTab(tab)
                                                }
                                                if (tab != NavTab.HOME) {
                                                    autoCollapseFocusTick++
                                                }
                                            },
                                            floatingOverlay = true,
                                            railFocusRequester = railFocusRequester,
                                            onFocusStateChanged = { isRailFocused = it },
                                            suppressExpand = pendingLiveSidebarFocus,
                                            onExitRight = when (state.selectedTab) {
                                                NavTab.SETTINGS -> { { runCatching { settingsEntryFocus.requestFocus(); true }.getOrDefault(false) } }
                                                NavTab.SEARCH -> { { runCatching { searchEntryFocus.requestFocus(); true }.getOrDefault(false) } }
                                                else -> null
                                            }
                                        )
                                    }
                                    }
                            }
                        }
                        if (state.syncProgress.isSyncing && state.syncProgress.isBackground) {
                            BackgroundSyncPill(
                                stage = state.syncProgress.stage,
                                progress = state.syncProgress.progressFraction,
                                title = strings.syncingCatalog,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 24.dp, bottom = 20.dp)
                            )
                        }
                    }
                    }

                    if (showExitDialog) {
                        val cancelFocus = remember { FocusRequester() }
                        val hasMultipleProfiles = state.settings.viewerProfiles.size > 1
                        LaunchedEffect(Unit) {
                            delay(60L)
                            try { cancelFocus.requestFocus() } catch (_: Exception) {}
                        }
                        Dialog(
                            onDismissRequest = { showExitDialog = false },
                            properties = DialogProperties(usePlatformDefaultWidth = false)
                        ) {
                            Column(
                                modifier = Modifier
                                    .width(if (hasMultipleProfiles) 440.dp else 350.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(0xEB141822), Color(0xF2080A10))
                                        )
                                    )
                                    .border(
                                        1.dp,
                                        Brush.verticalGradient(listOf(Color(0x52FFFFFF), Color(0x14FFFFFF))),
                                        RoundedCornerShape(22.dp)
                                    )
                                    .padding(horizontal = 24.dp, vertical = 22.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Text(
                                    text = strings.exitAppPrompt,
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    GlassPillButton(
                                        text = strings.cancel,
                                        darkGlass = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .focusRequester(cancelFocus),
                                        onClick = { showExitDialog = false }
                                    )
                                    if (hasMultipleProfiles) {
                                        GlassPillButton(
                                            text = strings.switchViewerProfile,
                                            icon = Icons.Rounded.Group,
                                            darkGlass = true,
                                            modifier = Modifier.weight(1.25f),
                                            onClick = {
                                                showExitDialog = false
                                                viewModel.openStartupProfilePicker()
                                            }
                                        )
                                    }
                                    GlassPillButton(
                                        text = strings.exitApp,
                                        primary = true,
                                        modifier = Modifier.weight(1f),
                                        onClick = { activity?.finish() }
                                    )
                                }
                            }
                        }
                    }

                    // Resume Choice Prompt (when Settings -> Resume choice = Ask)
                    val pendingResume = state.pendingResumeChoice
                    if (pendingResume != null) {
                        val resumeFocus = remember { FocusRequester() }
                        LaunchedEffect(pendingResume.uid) {
                            delay(60L)
                            runCatching { resumeFocus.requestFocus() }
                        }
                        Dialog(onDismissRequest = { viewModel.dismissResumeChoice() }) {
                            Column(
                                modifier = Modifier
                                    .width(400.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color(0xF5050507))
                                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(18.dp))
                                    .padding(22.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Text(
                                    text = pendingResume.title,
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = strings.resumePromptTitle,
                                    color = Color(0xCCFFFFFF),
                                    fontSize = 14.sp
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    GlassPillButton(
                                        text = strings.resumeEpisode,
                                        primary = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .focusRequester(resumeFocus),
                                        onClick = { viewModel.confirmResumeChoice(true) }
                                    )
                                    GlassPillButton(
                                        text = strings.startOver,
                                        darkGlass = true,
                                        modifier = Modifier.weight(1f),
                                        onClick = { viewModel.confirmResumeChoice(false) }
                                    )
                                }
                            }
                        }
                    }

                    // Startup "Who's watching?" Horizontal Firestick-Style Profile Picker
                    if (state.showStartupProfilePicker && state.settings.viewerProfiles.size > 1) {
                        val initialProfFocus = remember { FocusRequester() }
                        val activeIdx = remember(state.settings.viewerProfiles, state.settings.activeViewerProfileId) {
                            state.settings.viewerProfiles
                                .indexOfFirst { it.id == state.settings.activeViewerProfileId }
                                .coerceAtLeast(0)
                        }
                        val avatarGradients = remember {
                            listOf(
                                listOf(Color(0xFFFF5A1F), Color(0xFFF5B041)), // Principal (TiendaTV Orange-Gold)
                                listOf(Color(0xFF00A8E8), Color(0xFF3A86FF)), // Blue-Cyan
                                listOf(Color(0xFF9B5DE5), Color(0xFFF15BB5)), // Purple-Pink
                                listOf(Color(0xFF00B894), Color(0xFF00CEC9)), // Emerald-Teal
                                listOf(Color(0xFFE63946), Color(0xFFFF9F1C)), // Crimson-Amber
                                listOf(Color(0xFF4361EE), Color(0xFF7209B7))  // Indigo-Violet
                            )
                        }
                        LaunchedEffect(Unit) {
                            delay(90L)
                            runCatching { initialProfFocus.requestFocus() }
                        }
                        Dialog(
                            onDismissRequest = { viewModel.dismissStartupProfilePicker() },
                            properties = DialogProperties(usePlatformDefaultWidth = false)
                        ) {
                            Column(
                                modifier = Modifier
                                    .padding(horizontal = 24.dp)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(0xE8161B26), Color(0xF0090B12))
                                        )
                                    )
                                    .border(
                                        1.dp,
                                        Brush.verticalGradient(listOf(Color(0x59FFFFFF), Color(0x16FFFFFF))),
                                        RoundedCornerShape(24.dp)
                                    )
                                    .padding(horizontal = 36.dp, vertical = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = strings.whoIsWatching,
                                    color = Color(0xE6FFFFFF),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.6.sp
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(26.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    itemsIndexed(state.settings.viewerProfiles, key = { _, vp -> vp.id }) { idx, vp ->
                                        val isCurrent = vp.id == state.settings.activeViewerProfileId
                                        var tileFocused by remember { mutableStateOf(false) }
                                        val avatarScale by animateFloatAsState(
                                            targetValue = if (tileFocused) 1.13f else 1.0f,
                                            animationSpec = tween(150),
                                            label = "appleAvatarScale"
                                        )
                                        val grad = avatarGradients[idx % avatarGradients.size]
                                        val interactionSource = remember { MutableInteractionSource() }
                                        Column(
                                            modifier = Modifier
                                                .width(86.dp)
                                                .then(if (idx == activeIdx) Modifier.focusRequester(initialProfFocus) else Modifier)
                                                .onFocusChanged { tileFocused = it.isFocused }
                                                .clickable(
                                                    interactionSource = interactionSource,
                                                    indication = null,
                                                    onClick = { viewModel.selectViewerProfile(vp) }
                                                ),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(58.dp)
                                                    .graphicsLayer {
                                                        scaleX = avatarScale
                                                        scaleY = avatarScale
                                                    }
                                                    .shadow(
                                                        elevation = if (tileFocused) 16.dp else 4.dp,
                                                        shape = CircleShape,
                                                        ambientColor = if (tileFocused) Color.White else Color.Black,
                                                        spotColor = if (tileFocused) Color.White else Color.Black
                                                    )
                                                    .clip(CircleShape)
                                                    .border(
                                                        width = if (tileFocused) 2.5.dp else if (isCurrent) 1.5.dp else 1.dp,
                                                        color = when {
                                                            tileFocused -> Color.White
                                                            isCurrent -> Color(0x99FF5A1F)
                                                            else -> Color(0x33FFFFFF)
                                                        },
                                                        shape = CircleShape
                                                    )
                                                    .padding(3.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                ProfileAvatarBadge(
                                                    avatarId = vp.avatarId,
                                                    fallbackSlot = vp.slotIndex,
                                                    size = 52.dp,
                                                    iconSize = 28.dp
                                                )
                                            }
                                            Text(
                                                text = vp.name,
                                                color = if (tileFocused) Color.White else Color(0xB8FFFFFF),
                                                fontSize = 13.sp,
                                                fontWeight = if (tileFocused) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Proactive Apple-Glass Expiration Reminder (once per day when <= 7 days left; skipped in Kids mode)
                    val expDays = state.previewExpirationDays ?: state.accountDetails?.daysLeft
                    if (state.showExpirationReminder && !state.showStartupProfilePicker && expDays != null) {
                        val renewFocus = remember { FocusRequester() }
                        val ctx = LocalContext.current
                        LaunchedEffect(Unit) {
                            delay(90L)
                            runCatching { renewFocus.requestFocus() }
                        }
                        val headline = when {
                            expDays < 0 -> strings.planExpired
                            expDays == 0 -> strings.planExpiresToday
                            else -> String.format(strings.planExpiresInDays, expDays)
                        }
                        Dialog(
                            onDismissRequest = { viewModel.dismissExpirationReminder() },
                            properties = DialogProperties(usePlatformDefaultWidth = false)
                        ) {
                            val isUrgentToday = expDays <= 0
                            val cardBg = if (isUrgentToday) {
                                listOf(Color(0xF22D1016), Color(0xF714070A)) // Deep Crimson-Ruby Glass (Expiry day)
                            } else {
                                listOf(Color(0xF22A1C0E), Color(0xF7140C06)) // Warm Amber Glass (Day 7 / Day 3)
                            }
                            val cardRim = if (isUrgentToday) {
                                listOf(Color(0x99FF5A5F), Color(0x24FF5A5F))
                            } else {
                                listOf(Color(0xA6F5B041), Color(0x26F5B041))
                            }
                            val badgeGrad = if (isUrgentToday) {
                                listOf(Color(0xFFFF4D5A), Color(0xFFFF7A59))
                            } else {
                                listOf(Color(0xFFF5B041), Color(0xFFFF6B2C))
                            }
                            Column(
                                modifier = Modifier
                                    .width(436.dp)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(Brush.verticalGradient(cardBg))
                                    .border(1.2.dp, Brush.verticalGradient(cardRim), RoundedCornerShape(24.dp))
                                    .padding(horizontal = 26.dp, vertical = 22.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(Brush.linearGradient(badgeGrad)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = headline,
                                            color = Color.White,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${strings.expiresLabel} ${state.accountDetails?.expiresFormatted ?: "-"}",
                                            color = Color(0xB8FFFFFF),
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    GlassPillButton(
                                        text = strings.remindLater,
                                        darkGlass = true,
                                        modifier = Modifier.weight(1f),
                                        onClick = { viewModel.dismissExpirationReminder() }
                                    )
                                    GlassPillButton(
                                        text = strings.renewButton,
                                        icon = Icons.Rounded.Send,
                                        primary = true,
                                        modifier = Modifier
                                            .weight(1.2f)
                                            .focusRequester(renewFocus),
                                        onClick = {
                                            viewModel.dismissExpirationReminder()
                                            val msg = "Hola TiendaTV, quiero renovar mi cuenta: ${state.activeProfile?.username.orEmpty()} (${state.accountDetails?.expiresFormatted.orEmpty()})."
                                            activeWhatsAppQr = strings.renewButton to msg
                                        }
                                    )
                                }
                            }
                        }
                    }

                    activeWhatsAppQr?.let { (qrTitle, qrMsg) ->
                        WhatsAppQrDialog(
                            title = qrTitle,
                            message = qrMsg,
                            strings = strings,
                            onDismiss = { activeWhatsAppQr = null }
                        )
                    }

                    if (state.pendingParentalItem != null || state.pendingViewerProfileSwitch != null || state.pendingSettingsAccess) {
                        val pendingTarget = state.pendingViewerProfileSwitch
                        val isKidsOwnNumericPin = pendingTarget != null && pendingTarget.id != "principal" && !pendingTarget.pin.isNullOrBlank()
                        val dialogTitle = if (pendingTarget != null || state.pendingSettingsAccess) strings.kidsPinRequired else strings.enterPinTitle
                        if (state.settings.useArrowPin && !isKidsOwnNumericPin) {
                            ArrowPinDialog(
                                title = dialogTitle,
                                strings = strings,
                                errorText = if (state.pinError) strings.wrongPin else null,
                                onConfirm = { viewModel.verifyParentalPin(it) },
                                onDismiss = { viewModel.dismissParentalPrompt() }
                            )
                        } else {
                            PinEntryDialog(
                                title = dialogTitle,
                                strings = strings,
                                errorText = if (state.pinError) strings.wrongPin else null,
                                onConfirm = { viewModel.verifyParentalPin(it) },
                                onDismiss = { viewModel.dismissParentalPrompt() }
                            )
                        }
                    }
                }
                }

                // LAYER 2: Single continuous Live TV PlayerView surface (never destroyed or swapped
                // between 16:9 preview and fullscreen, eliminating MediaTek decoder blackouts/reloads)
                if (keepLiveController && sharedLiveController != null) {
                    val liveUiState by sharedLiveController.uiState.collectAsState()
                    val rBounds = rootBounds
                    val pBounds = livePreviewBounds
                    val hasRects = rBounds != null && pBounds != null &&
                        rBounds.width > 0f && rBounds.height > 0f &&
                        pBounds.width > 0f && pBounds.height > 0f
                    val density = LocalDensity.current
                    val p = liveExpandProgress
                    val boxModifier = when {
                        isLiveFullscreen && !hasRects -> Modifier.fillMaxSize()
                        hasRects && pBounds != null && rBounds != null -> {
                            val startLeft = pBounds.left - rBounds.left
                            val startTop = pBounds.top - rBounds.top
                            val curLeft = startLeft * (1f - p)
                            val curTop = startTop * (1f - p)
                            val curW = pBounds.width + (rBounds.width - pBounds.width) * p
                            val curH = pBounds.height + (rBounds.height - pBounds.height) * p
                            val cornerDp = (14f * (1f - p)).dp
                            Modifier
                                .offset { IntOffset(curLeft.toInt(), curTop.toInt()) }
                                .width(with(density) { curW.toDp() })
                                .height(with(density) { curH.toDp() })
                                .clip(RoundedCornerShape(cornerDp))
                        }
                        else -> Modifier.size(0.dp)
                    }

                    val liveFocusColor = LocalTiendaColors.current.focusRing
                    val showPreviewFocusRing = !isLiveFullscreen && isLivePreviewFocused && p < 0.05f && hasRects
                    Box(
                        modifier = boxModifier
                            .background(Color.Black)
                            .then(
                                if (showPreviewFocusRing) {
                                    Modifier.border(2.5.dp, liveFocusColor, RoundedCornerShape(14.dp))
                                } else Modifier
                            )
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                (LayoutInflater.from(ctx).inflate(
                                    R.layout.view_live_texture_player,
                                    null,
                                    false
                                ) as PlayerView).apply {
                                    isFocusable = false
                                    isFocusableInTouchMode = false
                                    descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                                    useController = false
                                    player = sharedLiveController.exoPlayer
                                    resizeMode = if (isLiveFullscreen) {
                                        liveUiState.aspectMode.toMedia3ResizeMode()
                                    } else {
                                        AspectRatioFrameLayout.RESIZE_MODE_FIT
                                    }
                                }
                            },
                            update = { view ->
                                if (view.player !== sharedLiveController.exoPlayer) {
                                    view.player = sharedLiveController.exoPlayer
                                }
                                view.resizeMode = if (isLiveFullscreen) {
                                    liveUiState.aspectMode.toMedia3ResizeMode()
                                } else {
                                    AspectRatioFrameLayout.RESIZE_MODE_FIT
                                }
                                view.subtitleView?.setFractionalTextSize(
                                    SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * state.settings.subtitleScale
                                )
                            },
                            onRelease = { view ->
                                view.player = null
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        val previewTarget = state.focusedLiveChannel ?: state.liveSlice.items.firstOrNull()
                        val badgeAlpha = (1f - p * 4f).coerceIn(0f, 1f)
                        if (badgeAlpha > 0.01f && hasRects && previewTarget != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(10.dp)
                                    .graphicsLayer { alpha = badgeAlpha }
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xCCEF4444))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = strings.liveBadge,
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(10.dp)
                                    .graphicsLayer { alpha = badgeAlpha }
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xB30B0D11))
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = strings.pressOkFullscreen,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                // LAYER 3: Fullscreen PlayerScreen (transparent HUD over Layer 2 for Live TV; self-contained for VOD)
                if (activePlayback != null) {
                    val liveList = state.liveSlice.items
                    val liveIdx = remember(activePlayback.uid, liveList) {
                        liveList.indexOfFirst { it.uid == activePlayback.uid }
                    }
                    val nowEpg = remember(activePlayback.uid, state.currentProgramsMap, liveList) {
                        val ch = liveList.getOrNull(liveIdx)
                        val key = ch?.epgChannelId?.ifBlank { ch.streamId }
                        if (key != null) state.currentProgramsMap[key]?.title else null
                    }
                    val seriesEpisodes = remember(state.activeSeriesDetails) {
                        state.activeSeriesDetails?.seasons?.toSortedMap()?.values?.flatten().orEmpty()
                    }
                    val seriesEpIdx = remember(activePlayback.uid, state.activeSeries?.uid, seriesEpisodes) {
                        val sUid = state.activeSeries?.uid
                        if (sUid != null && activePlayback.type == MediaType.SERIES) {
                            seriesEpisodes.indexOfFirst { "${sUid}_ep_${it.id}" == activePlayback.uid }
                        } else -1
                    }

                    PlayerScreen(
                        request = activePlayback,
                        settings = state.settings,
                        strings = strings,
                        epgNowTitle = nowEpg,
                        hasPrevChannel = activePlayback.isLive && liveIdx > 0,
                        hasNextChannel = activePlayback.isLive && liveIdx >= 0 && liveIdx < liveList.lastIndex,
                        hasPrevEpisode = !activePlayback.isLive && seriesEpIdx > 0,
                        hasNextEpisode = !activePlayback.isLive && seriesEpIdx >= 0 && seriesEpIdx < seriesEpisodes.lastIndex,
                        onPrevEpisode = { viewModel.switchSeriesEpisodeByOffset(-1) },
                        onNextEpisode = { viewModel.switchSeriesEpisodeByOffset(1) },
                        seriesSeasons = if (!activePlayback.isLive && activePlayback.type == MediaType.SERIES) {
                            state.activeSeriesDetails?.seasons.orEmpty()
                        } else emptyMap(),
                        seriesUid = state.activeSeries?.uid ?: "",
                        seriesFallbackThumbUrl = state.activeSeriesDetails?.backdropUrl
                            ?.ifBlank { state.activeSeriesDetails?.coverUrl.orEmpty() }
                            ?.ifBlank { state.activeSeries?.backdropUrl?.ifBlank { state.activeSeries?.logoUrl.orEmpty() }.orEmpty() }
                            ?: state.activeSeries?.backdropUrl?.ifBlank { state.activeSeries?.logoUrl.orEmpty() }.orEmpty(),
                        seriesHistory = state.activeSeriesHistory,
                        onSelectEpisode = { ep ->
                            state.activeSeries?.let { s -> viewModel.playSeriesEpisode(s, ep) }
                        },
                        liveCategories = state.liveSlice.categories,
                        selectedLiveCategoryId = state.liveSlice.selectedCategoryId,
                        liveChannels = liveList,
                        currentPrograms = state.currentProgramsMap,
                        onSelectLiveCategory = { viewModel.updateSliceCategory(MediaType.LIVE, it) },
                        onSelectLiveChannel = { ch ->
                            viewModel.focusLiveChannel(ch)
                            viewModel.openMedia(ch)
                        },
                        onPrevChannel = { viewModel.switchLiveChannelByOffset(-1) },
                        onNextChannel = { viewModel.switchLiveChannelByOffset(1) },
                        sharedController = if (activePlayback.isLive) sharedLiveController else null,
                        useExternalVideoSurface = activePlayback.isLive,
                        onSaveProgress = { pos, dur -> viewModel.savePlaybackProgress(pos, dur) },
                        onClose = {
                            if (activePlayback.isLive) {
                                pendingRestoreLiveChannelFocus = true
                            }
                            viewModel.closePlayer()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CleanFullScreenSync(stage: String, progress: Float, title: String) {
    val c = LocalTiendaColors.current
    val stageLabel = when (stage) {
        "LIVE" -> "TV en vivo"
        "MOVIE" -> "Películas"
        "SERIES" -> "Series"
        else -> stage
    }
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.width(420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_launcher_fg),
                contentDescription = "TiendaTV+",
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
            )
            Text(
                text = "TiendaTV+",
                color = c.textPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = if (stageLabel.isNotBlank()) "$title • $stageLabel" else title,
                color = c.textSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                color = c.accent,
                trackColor = c.glassBorder,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
        }
    }
}

@Composable
private fun BackgroundSyncPill(
    stage: String,
    progress: Float,
    title: String,
    modifier: Modifier = Modifier
) {
    val c = LocalTiendaColors.current
    val stageLabel = when (stage) {
        "LIVE" -> "Live TV"
        "MOVIE" -> "Movies"
        "SERIES" -> "Series"
        else -> ""
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(c.glassSurfaceElevated.copy(alpha = 0.88f))
            .border(1.dp, c.glassBorder.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .width(210.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = if (stageLabel.isNotBlank()) "$title • $stageLabel" else title,
            color = c.textSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        LinearProgressIndicator(
            progress = { progress.coerceIn(0.05f, 1f) },
            color = c.accent,
            trackColor = c.glassBorder.copy(alpha = 0.45f),
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
        )
    }
}
