package com.tiendatv.player.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import android.content.Context
import android.view.inputmethod.InputMethodManager
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.tiendatv.player.data.local.CategoryEntity
import com.tiendatv.player.data.local.MediaItemEntity
import com.tiendatv.player.data.local.MediaType
import com.tiendatv.player.data.network.TmdbBackdropClient
import com.tiendatv.player.data.repository.CatalogRepository
import com.tiendatv.player.data.repository.SortMode
import com.tiendatv.player.ui.components.CatalogTopBar
import com.tiendatv.player.ui.components.TvSearchInputDialog
import com.tiendatv.player.ui.components.CategorySidebar
import com.tiendatv.player.ui.components.GlassCard
import com.tiendatv.player.ui.components.GlassPillButton
import com.tiendatv.player.ui.components.PosterMediaCard
import com.tiendatv.player.ui.components.tvFocusable
import com.tiendatv.player.ui.i18n.AppStrings
import com.tiendatv.player.ui.theme.LocalTiendaColors
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale

/**
 * TiviMate-inspired Movies & Series catalog screen:
 * - Left: Unified obsidian Categories sidebar (zero overlap)
 * - Top Right: Cinematic Hero Detail of the focused Movie/Series (title, rating, year, plot, artwork)
 * - Bottom Right: Dense 5-column poster grid with category title & count
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun CatalogGridScreen(
    categories: List<CategoryEntity>,
    selectedCategoryId: String,
    searchQuery: String,
    totalCount: Int,
    sortMode: SortMode,
    items: List<MediaItemEntity>,
    hasMore: Boolean,
    favoriteUids: Set<String>,
    strings: AppStrings,
    onSelectCategory: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onCycleSort: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenItem: (MediaItemEntity) -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    watchProgressByMediaUid: Map<String, Float> = emptyMap(),
    onRemoveFromHistory: (MediaItemEntity) -> Unit = {},
    initialFocusedUid: String? = null,
    initialScrollIndex: Int = 0,
    initialScrollOffset: Int = 0,
    onSaveScrollFocus: (categoryId: String, focusedUid: String?, index: Int, offset: Int) -> Unit = { _, _, _, _ -> },
    sidebarsCollapsed: Boolean = false,
    onSetSidebarsCollapsed: (Boolean) -> Unit = {},
    railExpanded: Boolean = false,
    startFocusOnRail: Boolean = false,
    isCategoryLoaded: Boolean = true
) {
    val c = LocalTiendaColors.current
    val useCategorySidebar = LocalConfiguration.current.screenWidthDp >= 640
    val restoredHero = remember(selectedCategoryId, initialFocusedUid, items) {
        if (initialFocusedUid != null) items.firstOrNull { it.uid == initialFocusedUid } else null
    }
    var pendingFocusedItem by remember(selectedCategoryId) { mutableStateOf<MediaItemEntity?>(restoredHero) }
    var settledFocusedItem by remember(selectedCategoryId) { mutableStateOf<MediaItemEntity?>(restoredHero) }
    LaunchedEffect(pendingFocusedItem) {
        if (pendingFocusedItem != null) {
            delay(220L)
            settledFocusedItem = pendingFocusedItem
        }
    }
    val heroItem = settledFocusedItem ?: items.firstOrNull()

    val selectedCatName = remember(categories, selectedCategoryId, strings) {
        when (selectedCategoryId) {
            "" -> strings.allCategories
            CatalogRepository.CAT_FAVORITES -> strings.myList
            CatalogRepository.CAT_HISTORY -> strings.continueWatching
            CatalogRepository.CAT_RECOMMENDED -> strings.recommendedForYou
            CatalogRepository.CAT_RECENTLY_ADDED -> strings.recentlyAddedCategory
            else -> categories.firstOrNull { it.categoryId == selectedCategoryId }?.name ?: strings.allCategories
        }
    }
    val formattedCount = remember(totalCount) {
        NumberFormat.getIntegerInstance(Locale.getDefault()).format(totalCount)
    }

    fun normalizeCatalogArt(raw: String?): String {
        val t = raw?.trim().orEmpty()
        if (t.isBlank() || t.equals("null", ignoreCase = true) || t == "[]" || t.equals("N/A", ignoreCase = true)) return ""
        if (t.startsWith("/") && t.length > 4) return "https://image.tmdb.org/t/p/w780$t"
        return if (t.startsWith("http://") || t.startsWith("https://")) t else ""
    }

    var heroTmdbBackdrop by remember(heroItem?.uid) {
        mutableStateOf(heroItem?.uid?.let { TmdbBackdropClient.getCachedMeta(it)?.backdropUrl }.orEmpty())
    }
    var heroBgFailed by remember(heroItem?.uid) { mutableStateOf(false) }

    LaunchedEffect(heroItem?.uid) {
        val h = heroItem ?: return@LaunchedEffect
        if (heroTmdbBackdrop.isBlank()) {
            val meta = TmdbBackdropClient.fetchShowcaseMeta(
                uid = h.uid,
                rawTitle = h.name,
                isSeries = h.type == MediaType.SERIES,
                yearHint = h.year
            )
            if (meta.backdropUrl.isNotBlank()) {
                heroTmdbBackdrop = meta.backdropUrl
            }
        }
    }

    val heroSafeLogo = normalizeCatalogArt(heroItem?.logoUrl)
    val heroPrimaryBg = normalizeCatalogArt(heroTmdbBackdrop).ifBlank { normalizeCatalogArt(heroItem?.backdropUrl) }
    val ambientArtUrl = if (!heroBgFailed && heroPrimaryBg.isNotBlank()) heroPrimaryBg else heroSafeLogo
    Box(modifier = Modifier.fillMaxSize()) {
        // Soft full-screen ambient backdrop behind Categories & Grid so floating frosted pills show glass depth
        if (c.isDark && ambientArtUrl.isNotBlank()) {
            Crossfade(
                targetState = ambientArtUrl,
                animationSpec = tween(300),
                label = "catalogFullAmbient",
                modifier = Modifier.fillMaxSize()
            ) { url ->
                val ctx = LocalContext.current
                val req = remember(url) {
                    ImageRequest.Builder(ctx).data(url).size(960, 540).precision(Precision.INEXACT).build()
                }
                AsyncImage(
                    model = req,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    onError = {
                        if (url != heroSafeLogo && heroSafeLogo.isNotBlank()) {
                            heroBgFailed = true
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to Color(0xCC000000),
                            0.42f to Color(0x99000000),
                            0.78f to Color(0x4D000000),
                            1.0f to Color(0x26000000)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color(0x1F000000),
                            0.42f to Color(0x59000000),
                            0.74f to Color(0xCC000000),
                            1.0f to Color(0xEB000000)
                        )
                    )
            )
        }

        val screenWidthDp = LocalConfiguration.current.screenWidthDp
        val density = LocalDensity.current
        var sidebarRestoreTick by remember { mutableIntStateOf(0) }
        var pendingEnterGrid by remember { mutableStateOf(false) }
        val sidebarProgress by animateFloatAsState(
            targetValue = if (useCategorySidebar && !sidebarsCollapsed) 1f else 0f,
            animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
            label = "catalogSidebarSlide"
        )
        val railExtraProgress by animateFloatAsState(
            targetValue = if (useCategorySidebar && !sidebarsCollapsed && railExpanded) 1f else 0f,
            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
            label = "catalogRailLockstepShift"
        )
        val railExtraPx = with(density) { 88.dp.toPx() }
        val totalSidebarShiftPx = with(density) { 284.dp.toPx() }
        val activeShiftPx = if (useCategorySidebar) {
            (totalSidebarShiftPx * sidebarProgress) + (railExtraPx * railExtraProgress)
        } else 0f
        val fixedColumns = when {
            screenWidthDp >= 900 -> 7
            screenWidthDp >= 640 -> 5
            else -> 3
        }

        BackHandler(enabled = useCategorySidebar && sidebarsCollapsed) {
            onSetSidebarsCollapsed(false)
            sidebarRestoreTick++
        }

        Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = activeShiftPx
                }
        ) {
            if (!useCategorySidebar) {
                CatalogTopBar(
                    categories = categories,
                    selectedCategoryId = selectedCategoryId,
                    searchQuery = searchQuery,
                    totalCount = totalCount,
                    sortMode = sortMode,
                    strings = strings,
                    onSelectCategory = onSelectCategory,
                    onSearchQueryChange = onSearchQueryChange,
                    onCycleSort = onCycleSort,
                    showCategoryDropdown = true,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            } else {
                // TiviMate-Style Top Hero Detail Panel (~40% height)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(234.dp)
                        .background(if (c.isDark) Color.Transparent else c.canvasTop)
                ) {
                    val artworkUrl = heroItem?.backdropUrl?.ifBlank { heroItem.logoUrl }.orEmpty()
                    if (!c.isDark && artworkUrl.isNotBlank()) {
                        Crossfade(
                            targetState = artworkUrl,
                            animationSpec = tween(300),
                            label = "catalogHeroArt",
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxWidth(0.68f)
                                .fillMaxHeight()
                        ) { url ->
                            val ctx = LocalContext.current
                            val req = remember(url) {
                                ImageRequest.Builder(ctx).data(url).size(960, 540).precision(Precision.INEXACT).build()
                            }
                            AsyncImage(
                                model = req,
                                contentDescription = heroItem?.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    // Smooth left-to-right and bottom obsidian fade over artwork
                    val fadeBg = if (c.isDark) Color.Transparent else c.canvasTop
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0.0f to fadeBg,
                                    0.36f to fadeBg.copy(alpha = 0.94f),
                                    0.66f to fadeBg.copy(alpha = 0.40f),
                                    1.0f to Color.Transparent
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to fadeBg.copy(alpha = 0.25f),
                                    0.45f to Color.Transparent,
                                    0.78f to fadeBg.copy(alpha = 0.72f),
                                    1.0f to fadeBg
                                )
                            )
                    )

                    // Left: Focused Title, Rating Badge, Year, Plot
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxWidth(0.64f)
                            .padding(start = 22.dp, top = 14.dp, bottom = 10.dp, end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (heroItem != null) {
                            Text(
                                text = heroItem.name,
                                color = c.textPrimary,
                                fontSize = 24.sp,
                                lineHeight = 28.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (heroItem.rating > 0.0) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(c.accent)
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = String.format(Locale.US, "%.1f", heroItem.rating),
                                            color = Color.White,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                if (heroItem.year.isNotBlank()) {
                                    Text(
                                        text = heroItem.year,
                                        color = c.textSecondary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = selectedCatName,
                                    color = c.textSecondary,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (heroItem.plot.isNotBlank()) {
                                Text(
                                    text = heroItem.plot,
                                    color = c.textPrimary.copy(alpha = 0.82f),
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Top-Right Compact Search & Sort Bar (stays pinned inside right edge during sidebar glide)
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .graphicsLayer { translationX = -activeShiftPx }
                            .padding(top = 12.dp, end = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        var showSearchDialog by remember { mutableStateOf(false) }
                        var restoreSearchFocusTick by remember { mutableIntStateOf(0) }
                        val searchPillFocus = remember { FocusRequester() }
                        LaunchedEffect(restoreSearchFocusTick) {
                            if (restoreSearchFocusTick > 0) {
                                delay(85L)
                                runCatching { searchPillFocus.requestFocus() }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .width(200.dp)
                                .focusRequester(searchPillFocus)
                                .tvFocusable(
                                    shape = RoundedCornerShape(12.dp),
                                    focusScale = 1.02f,
                                    onClick = { showSearchDialog = true }
                                )
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xB3000000))
                                .border(
                                    1.dp,
                                    if (searchQuery.isNotEmpty()) c.accent else c.glassBorder,
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = if (searchQuery.isNotEmpty()) c.accent else c.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = searchQuery.ifEmpty { strings.searchPlaceholder },
                                color = if (searchQuery.isEmpty()) c.textSecondary else Color.White,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .tvFocusable(
                                        shape = RoundedCornerShape(10.dp),
                                        onClick = {
                                            onSearchQueryChange("")
                                            runCatching { searchPillFocus.requestFocus() }
                                        }
                                    )
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xB3000000))
                                    .border(1.dp, c.glassBorder, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        if (showSearchDialog) {
                            TvSearchInputDialog(
                                initialQuery = searchQuery,
                                placeholder = strings.searchPlaceholder,
                                strings = strings,
                                onQueryChange = onSearchQueryChange,
                                onDismiss = {
                                    showSearchDialog = false
                                    restoreSearchFocusTick++
                                }
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .tvFocusable(
                                    shape = RoundedCornerShape(10.dp),
                                    onClick = onCycleSort
                                )
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xB3000000))
                                .border(1.dp, c.glassBorder, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapVert,
                                contentDescription = sortMode.name,
                                tint = c.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Category Label + Item Count Bar right above the posters (like TiviMate)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 22.dp, end = 22.dp, top = 4.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = selectedCatName,
                    color = c.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$formattedCount ${strings.itemsLabel}",
                    color = c.textSecondary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.graphicsLayer { translationX = -activeShiftPx }
                )
            }

            // Bottom Dense Poster Grid (preserves exact row & poster focus across Player/SeriesDetail returns)
            val gridState = rememberLazyGridState(
                initialFirstVisibleItemIndex = initialScrollIndex,
                initialFirstVisibleItemScrollOffset = initialScrollOffset
            )
            var lastFocusedMediaUid by remember(selectedCategoryId) { mutableStateOf(initialFocusedUid) }
            val lastFocusedPosterFocus = remember { FocusRequester() }
            var composedPosterUid by remember(selectedCategoryId) { mutableStateOf<String?>(null) }
            var historyActionItem by remember { mutableStateOf<MediaItemEntity?>(null) }
            var historyDialogOpenedAtMs by remember { mutableStateOf(0L) }
            var prevCategoryId by remember { mutableStateOf(selectedCategoryId) }
            var prevSearchQuery by remember { mutableStateOf(searchQuery) }

            LaunchedEffect(selectedCategoryId, searchQuery) {
                if (prevCategoryId != selectedCategoryId || prevSearchQuery != searchQuery) {
                    prevCategoryId = selectedCategoryId
                    prevSearchQuery = searchQuery
                    gridState.scrollToItem(0)
                }
            }
            val firstPosterFocus = remember { FocusRequester() }
            LaunchedEffect(pendingEnterGrid, selectedCategoryId, isCategoryLoaded, items.firstOrNull()?.uid) {
                if (pendingEnterGrid && isCategoryLoaded) {
                    if (items.isNotEmpty()) {
                        if (useCategorySidebar) onSetSidebarsCollapsed(true)
                        withFrameNanos {}
                        withFrameNanos {}
                        runCatching { firstPosterFocus.requestFocus() }
                    }
                    pendingEnterGrid = false
                }
            }
            var guardInitialPosterFocus by remember { mutableStateOf(useCategorySidebar && !sidebarsCollapsed) }
            LaunchedEffect(Unit) {
                if (useCategorySidebar && !sidebarsCollapsed) {
                    // Keep D-pad focus on Sidebar #1 (Navigation Rail) when switching Home/Movies/Series;
                    // Sidebar #2 only highlights the active category until the user deliberately presses Right.
                    delay(280L)
                    guardInitialPosterFocus = false
                } else {
                    guardInitialPosterFocus = false
                    val restoreUid = initialFocusedUid
                    if (restoreUid != null) {
                        val targetIdx = items.indexOfFirst { it.uid == restoreUid }
                        if (targetIdx >= 0) {
                            val isVisible = gridState.layoutInfo.visibleItemsInfo.any { it.index == targetIdx }
                            if (!isVisible) {
                                gridState.scrollToItem((targetIdx - 4).coerceAtLeast(0))
                            }
                            delay(80L)
                            runCatching { lastFocusedPosterFocus.requestFocus() }
                        }
                    }
                }
            }
            DisposableEffect(selectedCategoryId) {
                onDispose {
                    onSaveScrollFocus(
                        selectedCategoryId,
                        lastFocusedMediaUid,
                        gridState.firstVisibleItemIndex,
                        gridState.firstVisibleItemScrollOffset
                    )
                }
            }
            LaunchedEffect(gridState, hasMore, items.size) {
                snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
                    .collect { lastVisible ->
                        if (hasMore && items.isNotEmpty() && lastVisible >= items.size - 18) {
                            onLoadMore()
                        }
                    }
            }

            if (items.isEmpty() && searchQuery.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = strings.searchNoResults,
                        color = c.textSecondary,
                        fontSize = 14.sp
                    )
                }
            } else LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(fixedColumns),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onPreviewKeyEvent { keyEvent ->
                        if (useCategorySidebar &&
                            sidebarsCollapsed &&
                            keyEvent.type == KeyEventType.KeyDown &&
                            keyEvent.key == Key.DirectionLeft
                        ) {
                            val focusedInfo = gridState.layoutInfo.visibleItemsInfo
                                .firstOrNull { it.key == lastFocusedMediaUid }
                            if (focusedInfo == null || focusedInfo.column == 0) {
                                onSetSidebarsCollapsed(false)
                                sidebarRestoreTick++
                                return@onPreviewKeyEvent true
                            }
                        }
                        false
                    }
                    .focusGroup()
                    .focusProperties {
                        enter = {
                            if (lastFocusedMediaUid != null && composedPosterUid == lastFocusedMediaUid) {
                                lastFocusedPosterFocus
                            } else {
                                FocusRequester.Default
                            }
                        }
                    }
            ) {
                items(items, key = { it.uid }, contentType = { "poster" }) { media ->
                    val isLastFocused = media.uid == lastFocusedMediaUid
                    if (isLastFocused) {
                        DisposableEffect(media.uid) {
                            composedPosterUid = media.uid
                            onDispose {
                                if (composedPosterUid == media.uid) composedPosterUid = null
                            }
                        }
                    }
                    val isFirstItem = items.firstOrNull()?.uid == media.uid
                    val cardFocusMod = when {
                        isLastFocused && isFirstItem -> Modifier.focusRequester(lastFocusedPosterFocus).focusRequester(firstPosterFocus)
                        isLastFocused -> Modifier.focusRequester(lastFocusedPosterFocus)
                        isFirstItem -> Modifier.focusRequester(firstPosterFocus)
                        else -> Modifier
                    }
                    PosterMediaCard(
                        item = media,
                        isFavorite = favoriteUids.contains(media.uid),
                        cardWidth = 116.dp,
                        progressFraction = watchProgressByMediaUid[media.uid] ?: 0f,
                        modifier = cardFocusMod,
                        onFocused = {
                            if (useCategorySidebar && !sidebarsCollapsed && !guardInitialPosterFocus) {
                                onSetSidebarsCollapsed(true)
                            }
                            lastFocusedMediaUid = media.uid
                            pendingFocusedItem = media
                            onSaveScrollFocus(
                                selectedCategoryId,
                                media.uid,
                                gridState.firstVisibleItemIndex,
                                gridState.firstVisibleItemScrollOffset
                            )
                        },
                        onClick = {
                            lastFocusedMediaUid = media.uid
                            onSaveScrollFocus(
                                selectedCategoryId,
                                media.uid,
                                gridState.firstVisibleItemIndex,
                                gridState.firstVisibleItemScrollOffset
                            )
                            onOpenItem(media)
                        },
                        onToggleFavorite = {
                            if (selectedCategoryId == CatalogRepository.CAT_HISTORY ||
                                selectedCategoryId == CatalogRepository.CAT_FAVORITES
                            ) {
                                historyDialogOpenedAtMs = System.currentTimeMillis()
                                historyActionItem = media
                            } else {
                                onToggleFavorite(media)
                            }
                        }
                    )
                }

                if (hasMore) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            GlassPillButton(
                                text = strings.loadMore,
                                primary = true,
                                onClick = onLoadMore
                            )
                        }
                    }
                }
            }

            val targetHistoryMedia = historyActionItem
            if (targetHistoryMedia != null) {
                val cancelFocus = remember { FocusRequester() }
                val isFav = favoriteUids.contains(targetHistoryMedia.uid)
                val isHistoryView = selectedCategoryId == CatalogRepository.CAT_HISTORY
                LaunchedEffect(targetHistoryMedia.uid) {
                    delay(80L)
                    runCatching { cancelFocus.requestFocus() }
                }
                Dialog(onDismissRequest = { historyActionItem = null }) {
                    GlassCard(
                        modifier = Modifier.width(380.dp),
                        elevated = true
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = targetHistoryMedia.name,
                                color = c.textPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isHistoryView) {
                                GlassPillButton(
                                    text = strings.removeFromContinueWatching,
                                    icon = Icons.Rounded.Delete,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        if (System.currentTimeMillis() - historyDialogOpenedAtMs >= 650L) {
                                            val item = targetHistoryMedia
                                            historyActionItem = null
                                            onRemoveFromHistory(item)
                                        }
                                    }
                                )
                            }
                            GlassPillButton(
                                text = if (isFav) strings.removeFromMyList else strings.addToMyList,
                                icon = Icons.Rounded.Favorite,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    if (System.currentTimeMillis() - historyDialogOpenedAtMs >= 650L) {
                                        val item = targetHistoryMedia
                                        historyActionItem = null
                                        onToggleFavorite(item)
                                    }
                                }
                            )
                            GlassPillButton(
                                text = strings.cancel,
                                primary = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(cancelFocus),
                                onClick = {
                                    if (System.currentTimeMillis() - historyDialogOpenedAtMs >= 650L) {
                                        historyActionItem = null
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = useCategorySidebar && !sidebarsCollapsed,
            enter = slideInHorizontally(tween(340, easing = FastOutSlowInEasing)) { -it } + fadeIn(tween(240)),
            exit = slideOutHorizontally(tween(340, easing = FastOutSlowInEasing)) { -it } + fadeOut(tween(200)),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 56.dp)
                .graphicsLayer {
                    translationX = railExtraPx * railExtraProgress
                }
        ) {
            CategorySidebar(
                categories = categories,
                selectedCategoryId = selectedCategoryId,
                strings = strings,
                onSelectCategory = { catId ->
                    onSelectCategory(catId)
                    pendingEnterGrid = true
                },
                favoritesLabel = strings.myList,
                showRecommended = true,
                focusRestoreTick = sidebarRestoreTick,
                showPanelBackground = true
            )
        }
    }
    }
}
