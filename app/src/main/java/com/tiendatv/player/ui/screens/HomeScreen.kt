package com.tiendatv.player.ui.screens

import android.app.ActivityManager
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.material.icons.rounded.Person
import coil.imageLoader
import coil.request.ImageRequest
import coil.size.Precision
import com.tiendatv.player.R
import com.tiendatv.player.data.local.MediaItemEntity
import com.tiendatv.player.data.local.MediaType
import com.tiendatv.player.data.local.WatchHistoryEntity
import com.tiendatv.player.data.network.TmdbBackdropClient
import com.tiendatv.player.data.network.TmdbShowcaseMeta
import java.util.Locale
import com.tiendatv.player.data.repository.CatalogCounts
import com.tiendatv.player.ui.components.NavTab
import com.tiendatv.player.ui.components.ProfileAvatarBadge
import com.tiendatv.player.ui.components.tvFocusable
import com.tiendatv.player.ui.i18n.AppStrings
import com.tiendatv.player.ui.theme.LocalTiendaColors
import kotlinx.coroutines.delay

private val TMDB_SIZE_REGEX = Regex("/t/p/(w\\d+|original)/", RegexOption.IGNORE_CASE)

/**
 * Clean, IBO-inspired pure cinema Home screen:
 * - 100% edge-to-edge full-bleed rotating Movies & Series showcase
 * - Cycles through 5 lightweight GPU-accelerated cinema transitions (Blinds, Wipe, Depth Dissolve, Split Shutter, Fade-Through-Black)
 * - Choreographed 3-beat reveal: Backdrop -> Mini Poster -> Title & Description
 * - Fixed, zero-trap left vertical menu with circular TIENDA TV emblem
 */
@Composable
fun HomeScreen(
    counts: CatalogCounts,
    heroItem: MediaItemEntity?,
    continueWatching: List<WatchHistoryEntity>,
    recentlyWatched: List<WatchHistoryEntity>,
    favorites: List<MediaItemEntity>,
    featuredMovies: List<MediaItemEntity>,
    featuredSeries: List<MediaItemEntity>,
    favoriteUids: Set<String>,
    strings: AppStrings,
    onNavigateTab: (NavTab) -> Unit,
    onOpenMedia: (MediaItemEntity) -> Unit,
    onResumeHistory: (WatchHistoryEntity) -> Unit,
    onRemoveHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onReloadCatalog: () -> Unit,
    onExitApp: () -> Unit,
    activeProfileName: String = "",
    activeProfileSlot: Int = 0,
    activeProfileAvatarId: Int? = null,
    trendingUids: Set<String> = emptySet(),
    onOpenProfilePicker: (() -> Unit)? = null,
    primaryFocusRequester: FocusRequester? = null
) {
    val c = LocalTiendaColors.current
    val context = LocalContext.current
    val isHighRamDevice = remember(context) {
        runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(mi)
            mi.totalMem >= 2L * 1024L * 1024L * 1024L
        }.getOrDefault(false)
    }

    // Auto-select full HD w1280/w500 on high-RAM devices (Shield/4K TVs) & w780/w342 on Firesticks
    fun upgradeArtworkUrl(url: String, forBackdrop: Boolean): String {
        if (url.isBlank()) return ""
        if (url.contains("image.tmdb.org/t/p/", ignoreCase = true)) {
            val target = when {
                forBackdrop && isHighRamDevice -> "/t/p/w1280/"
                forBackdrop -> "/t/p/w780/"
                isHighRamDevice -> "/t/p/w500/"
                else -> "/t/p/w342/"
            }
            return url.replace(TMDB_SIZE_REGEX, target)
        }
        return url
    }

    // Score artwork quality: prefer real widescreen HD backdrops + crisp posters + plot synopsis
    fun artworkQualityScore(item: MediaItemEntity): Int {
        var score = 0
        val bd = item.backdropUrl.trim()
        val poster = item.logoUrl.trim()
        if (bd.startsWith("http", ignoreCase = true)) score += 6
        if (bd.contains("tmdb.org", ignoreCase = true)) score += 5
        if (poster.startsWith("http", ignoreCase = true)) score += 4
        if (poster.contains("tmdb.org", ignoreCase = true)) score += 3
        if (bd.isNotBlank() && poster.isNotBlank() && bd != poster) score += 3
        if (item.plot.trim().length >= 30) score += 2
        if (item.rating >= 6.5) score += 1
        return score
    }

    // Build curated showcase list prioritizing high-quality posters & HD widescreen backdrops
    val showcaseItems = remember(featuredMovies, featuredSeries, heroItem) {
        val mixed = buildList {
            val max = maxOf(featuredMovies.size, featuredSeries.size)
            for (i in 0 until minOf(max, 20)) {
                featuredMovies.getOrNull(i)?.let { add(it) }
                featuredSeries.getOrNull(i)?.let { add(it) }
            }
        }.distinctBy { it.uid }
        val hdCandidates = mixed
            .filter { it.backdropUrl.startsWith("http", ignoreCase = true) || it.logoUrl.startsWith("http", ignoreCase = true) }
            .sortedByDescending { artworkQualityScore(it) }
        val topPool = hdCandidates.take(16).ifEmpty { mixed.take(16) }
        val base = if (topPool.isNotEmpty()) topPool else listOfNotNull(heroItem)
        base.shuffled()
    }

    var currentIdx by remember(showcaseItems) { mutableIntStateOf(0) }
    var previousIdx by remember(showcaseItems) { mutableIntStateOf(0) }
    val transitionAnim = remember { Animatable(1f) }

    // Choreographed 3-beat reveal state: Backdrop -> Mini Poster -> Title & Description
    var posterVisible by remember { mutableStateOf(true) }
    var descVisible by remember { mutableStateOf(true) }

    val currentItem = showcaseItems.getOrNull(currentIdx) ?: heroItem
    val previousItem = showcaseItems.getOrNull(previousIdx)
    val transitionStyle = currentIdx % 7

    val tmdbLang = when (strings.playNow) {
        "Reproducir" -> "es-MX"
        "Reproduzir" -> "pt-BR"
        else -> "en-US"
    }
    val watchNowLabel = when (tmdbLang) {
        "es-MX" -> "Ver"
        "pt-BR" -> "Assistir"
        else -> "Play"
    }

    // Session-cached TMDB v3 metadata (16:9 HD backdrop + localized synopsis + year + rating)
    val tmdbMetaMap = remember(tmdbLang) { mutableStateMapOf<String, TmdbShowcaseMeta>() }

    fun hasDistinctPanelBackdrop(item: MediaItemEntity?): Boolean {
        if (item == null) return false
        val bd = item.backdropUrl.trim()
        val poster = item.logoUrl.trim()
        return bd.startsWith("http", ignoreCase = true) && bd != poster
    }

    fun resolveMeta(item: MediaItemEntity?): TmdbShowcaseMeta? {
        if (item == null) return null
        return tmdbMetaMap[item.uid] ?: TmdbBackdropClient.getCachedMeta(item.uid, tmdbLang)
    }

    fun resolveBackdrop(item: MediaItemEntity?): Pair<String, Boolean> {
        if (item == null) return "" to false
        val tmdbUrl = resolveMeta(item)?.backdropUrl.orEmpty()
        if (tmdbUrl.isNotBlank()) return tmdbUrl to true
        if (hasDistinctPanelBackdrop(item)) {
            return upgradeArtworkUrl(item.backdropUrl, forBackdrop = true) to true
        }
        return upgradeArtworkUrl(item.backdropUrl.ifBlank { item.logoUrl }, forBackdrop = true) to false
    }

    // Bounded decode: sharp 1280x720 (960x540 on Firestick) for real backdrops,
    // or zero-GPU-cost 160x90 soft ambient downsample for poster-only fallbacks
    fun buildBackdropRequest(url: String, isLandscape: Boolean): ImageRequest {
        val w = if (!isLandscape) 160 else if (isHighRamDevice) 1280 else 960
        val h = if (!isLandscape) 90 else if (isHighRamDevice) 720 else 540
        return ImageRequest.Builder(context)
            .data(url)
            .size(w, h)
            .precision(Precision.INEXACT)
            .crossfade(false)
            .build()
    }

    // Lazily resolve TMDB backdrop + synopsis/year/rating for current + upcoming slide only (zero playback impact)
    LaunchedEffect(currentIdx, showcaseItems, tmdbLang) {
        val candidates = listOfNotNull(
            currentItem,
            showcaseItems.takeIf { it.size > 1 }?.getOrNull((currentIdx + 1) % showcaseItems.size)
        )
        for (item in candidates) {
            if (item.type == MediaType.LIVE) continue
            val needsEnrichment = !hasDistinctPanelBackdrop(item) ||
                item.plot.isBlank() ||
                item.year.isBlank() ||
                item.rating <= 0.0
            if (!needsEnrichment) continue
            if (tmdbMetaMap.containsKey(item.uid)) continue
            val cached = TmdbBackdropClient.getCachedMeta(item.uid, tmdbLang)
            if (cached != null) {
                tmdbMetaMap[item.uid] = cached
                continue
            }
            val fetched = TmdbBackdropClient.fetchShowcaseMeta(
                uid = item.uid,
                rawTitle = item.name,
                isSeries = item.type == MediaType.SERIES,
                yearHint = item.year,
                highRam = isHighRamDevice,
                language = tmdbLang
            )
            tmdbMetaMap[item.uid] = fetched
            if (fetched.backdropUrl.isNotBlank()) {
                context.imageLoader.enqueue(buildBackdropRequest(fetched.backdropUrl, isLandscape = true))
            }
        }
    }

    // Auto-rotate showcase every 7 seconds with 2-second choreographed poster + description reveal
    LaunchedEffect(showcaseItems) {
        if (showcaseItems.isNotEmpty()) {
            // Initial slide: show backdrop first, then poster & description at ~2s
            posterVisible = false
            descVisible = false
            delay(2_000L)
            posterVisible = true
            delay(350L)
            descVisible = true
        }
        if (showcaseItems.size > 1) {
            while (true) {
                delay(3_650L)
                // Pre-warm upcoming backdrop 1s early so transitions never briefly flash dark
                val upcoming = showcaseItems.getOrNull((currentIdx + 1) % showcaseItems.size)
                val (upcomingUrl, upcomingIsLandscape) = resolveBackdrop(upcoming)
                if (upcomingUrl.isNotBlank()) {
                    context.imageLoader.enqueue(buildBackdropRequest(upcomingUrl, upcomingIsLandscape))
                }
                delay(1_000L) // Total 7s per slide (2s reveal + 4.65s dwell + ~0.35s fade-out)
                posterVisible = false
                descVisible = false
                delay(180L)
                previousIdx = currentIdx
                currentIdx = (currentIdx + 1) % showcaseItems.size
                transitionAnim.snapTo(0f)
                transitionAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 1150, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
                )
                // Wait to reach ~2s from transition start, then reveal poster followed by description card
                delay(850L)
                posterVisible = true
                delay(350L)
                descVisible = true
            }
        }
    }

    // Request initial focus on the top Live TV menu item so D-pad is immediately active
    val defaultMenuFocus = remember { FocusRequester() }
    val menuFocus = primaryFocusRequester ?: defaultMenuFocus
    LaunchedEffect(Unit) {
        delay(80L)
        try {
            menuFocus.requestFocus()
        } catch (_: Exception) {
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clipToBounds()
    ) {
        // LAYER 1: Full-Bleed Rotating Showcase Backdrop with 5 Cycling Transitions
        if (currentItem != null) {
            val (prevUrl, prevIsLandscape) = resolveBackdrop(previousItem)
            val (currUrl, currIsLandscape) = resolveBackdrop(currentItem)
            val p = transitionAnim.value

            // Outgoing backdrop underneath during transition
            if (p < 1f && prevUrl.isNotBlank() && prevUrl != currUrl) {
                val baseOutAlpha = when (transitionStyle) {
                    4 -> (1f - (p * 2f).coerceIn(0f, 1f)) // Fade-Through-Black
                    2, 5 -> (1f - p).coerceIn(0f, 1f)      // Depth Dissolve & Ken Burns
                    6 -> (1f - p * 0.65f).coerceIn(0.2f, 1f) // Parallax Slide & Dim
                    else -> 1f
                }
                val outAlpha = if (prevIsLandscape) baseOutAlpha else baseOutAlpha * 0.42f
                val outShiftX = if (transitionStyle == 6) -90f * p else 0f
                val prevReq = remember(prevUrl, prevIsLandscape) { buildBackdropRequest(prevUrl, prevIsLandscape) }
                AsyncImage(
                    model = prevReq,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = outAlpha
                            translationX = outShiftX
                        }
                )
            }

            // Incoming backdrop with cycling cinema transition
            if (currUrl.isNotBlank()) {
                val incomingModifier = when (transitionStyle) {
                    // 0: Vertical Cinema Blinds (IBO signature staggered vertical strips)
                    0 -> {
                        val blindsShape = GenericShape { size, _ ->
                            val strips = 7
                            val stripW = size.width / strips
                            for (i in 0 until strips) {
                                val stagger = i * 0.06f
                                val localP = ((p - stagger) / (1f - stagger)).coerceIn(0f, 1f)
                                val w = stripW * localP
                                if (w > 0f) {
                                    addRect(Rect(i * stripW, 0f, i * stripW + w, size.height))
                                }
                            }
                        }
                        Modifier
                            .fillMaxSize()
                            .clip(blindsShape)
                    }
                    // 1: Horizontal Curtain Wipe (smooth left-to-right reveal)
                    1 -> {
                        val wipeShape = GenericShape { size, _ ->
                            addRect(Rect(0f, 0f, size.width * p, size.height))
                        }
                        Modifier
                            .fillMaxSize()
                            .clip(wipeShape)
                    }
                    // 2: Depth Dissolve (gentle zoom settle 1.06x -> 1.00x + fade)
                    2 -> {
                        val s = 1.06f - (0.06f * p)
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = p
                                scaleX = s
                                scaleY = s
                            }
                    }
                    // 3: Center Split Shutter (parts smoothly from center outward)
                    3 -> {
                        val splitShape = GenericShape { size, _ ->
                            val halfW = (size.width * 0.5f) * p
                            val cx = size.width * 0.5f
                            addRect(Rect(cx - halfW, 0f, cx + halfW, size.height))
                        }
                        Modifier
                            .fillMaxSize()
                            .clip(splitShape)
                    }
                    // 4: Classic Cinema Fade-Through-Black
                    4 -> {
                        val inAlpha = ((p - 0.45f) / 0.55f).coerceIn(0f, 1f)
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = inAlpha }
                    }
                    // 5: Apple TV+ Ken Burns Drift (gentle horizontal pan + subtle zoom + crossfade)
                    5 -> {
                        val kbScale = 1.045f - (0.045f * p)
                        val kbShiftX = 28f * (1f - p)
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = p
                                scaleX = kbScale
                                scaleY = kbScale
                                translationX = kbShiftX
                            }
                    }
                    // 6: Parallax Slide & Dim (smooth right-to-left glide)
                    else -> {
                        val inShiftX = 90f * (1f - p)
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = p
                                translationX = inShiftX
                            }
                    }
                }

                val styledIncomingModifier = if (currIsLandscape) {
                    incomingModifier
                } else {
                    incomingModifier.graphicsLayer { alpha = 0.42f }
                }
                val currReq = remember(currUrl, currIsLandscape) { buildBackdropRequest(currUrl, currIsLandscape) }
                AsyncImage(
                    model = currReq,
                    contentDescription = currentItem.name,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = styledIncomingModifier
                )
            }
        }

        // Subtle left-side scrim behind the vertical menu + soft bottom shadow
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color(0xD9000000),
                        0.26f to Color(0x88000000),
                        0.45f to Color(0x00000000)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0x18000000),
                        0.62f to Color(0x00000000),
                        1.0f to Color(0xCC000000)
                    )
                )
        )

        // LAYER 2: Clean Fixed Left Vertical Menu + Bottom Showcase Strip
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Left Fixed Vertical Menu (IBO-style, zero collapse, zero focus traps)
            Column(
                modifier = Modifier
                    .width(204.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(9.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Circular TIENDA TV brand logo at top
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp, start = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_fg),
                        contentDescription = "TiendaTV",
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                    )
                    Row {
                        Text(
                            text = "Tienda",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "TV",
                            color = c.accent,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                HomeMenuTile(
                    icon = Icons.Rounded.LiveTv,
                    label = strings.liveChannels,
                    modifier = Modifier.focusRequester(menuFocus),
                    onClick = { onNavigateTab(NavTab.LIVE) }
                )
                HomeMenuTile(
                    icon = Icons.Rounded.Movie,
                    label = strings.movies,
                    onClick = { onNavigateTab(NavTab.MOVIES) }
                )
                HomeMenuTile(
                    icon = Icons.Rounded.Tv,
                    label = strings.series,
                    onClick = { onNavigateTab(NavTab.SERIES) }
                )
                HomeMenuTile(
                    icon = Icons.Rounded.Search,
                    label = strings.navSearch,
                    onClick = { onNavigateTab(NavTab.SEARCH) }
                )
                HomeMenuTile(
                    icon = Icons.Rounded.Settings,
                    label = strings.navSettings,
                    onClick = { onNavigateTab(NavTab.SETTINGS) }
                )
                HomeMenuTile(
                    icon = Icons.Rounded.Refresh,
                    label = strings.reloadPortal,
                    onClick = onReloadCatalog
                )
                HomeMenuTile(
                    icon = Icons.AutoMirrored.Rounded.ExitToApp,
                    label = strings.exitApp,
                    onClick = onExitApp
                )
            }

            // Right Showcase Area: Open top 65%, Choreographed Lower-Third Bar + Mini Poster
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                if (currentItem != null) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(bottom = 14.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        // Beat 3: Clean translucent dark bar with compact title + description
                        Box(modifier = Modifier.weight(1f)) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = descVisible,
                                enter = fadeIn(tween(560, easing = FastOutSlowInEasing)) + slideInVertically(tween(560, easing = FastOutSlowInEasing)) { it / 5 },
                                exit = fadeOut(tween(180))
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // Floating Principal-style dark glass Play pill above the description card
                                    var watchBtnFocused by remember { mutableStateOf(false) }
                                    val playPillShape = RoundedCornerShape(999.dp)
                                    Row(
                                        modifier = Modifier
                                            .onFocusChanged { watchBtnFocused = it.isFocused }
                                            .tvFocusable(
                                                shape = playPillShape,
                                                focusScale = 1.06f,
                                                focusBorderColor = Color.White,
                                                onClick = { onOpenMedia(currentItem) }
                                            )
                                            .clip(playPillShape)
                                            .background(
                                                if (watchBtnFocused) c.accent.copy(alpha = 0.28f)
                                                else Color(0xCC0E152C)
                                            )
                                            .border(
                                                width = if (watchBtnFocused) 1.6.dp else 1.2.dp,
                                                color = if (watchBtnFocused) Color.White else c.badgeGold.copy(alpha = 0.65f),
                                                shape = playPillShape
                                            )
                                            .padding(start = 5.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(Brush.horizontalGradient(listOf(c.accent, c.badgeGold))),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = null,
                                                tint = Color(0xFF0A0D14),
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                        Text(
                                            text = watchNowLabel,
                                            color = Color.White,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.3.sp
                                        )
                                    }

                                    // Compact, text-only frosted description card aligned cleanly with poster
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color(0xA805070B))
                                            .padding(horizontal = 18.dp, vertical = 14.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        val tmdbMeta = resolveMeta(currentItem)
                                        val displayYear = currentItem.year.trim().ifBlank { tmdbMeta?.year.orEmpty() }
                                        val displayRating = if (currentItem.rating > 0.0) currentItem.rating else (tmdbMeta?.rating ?: 0.0)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (trendingUids.contains(currentItem.uid)) {
                                                Text(
                                                    text = "TRENDING",
                                                    color = Color.White,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    letterSpacing = 0.8.sp,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(Brush.horizontalGradient(listOf(c.accent, c.badgeGold)))
                                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                            Text(
                                                text = currentItem.name,
                                                color = Color.White,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (displayYear.isNotBlank()) {
                                                Text(
                                                    text = displayYear,
                                                    color = Color(0xE6FFFFFF),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(Color(0x24FFFFFF))
                                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                            if (displayRating >= 1.0) {
                                                Text(
                                                    text = "★ ${String.format(Locale.US, "%.1f", displayRating)}",
                                                    color = c.badgeGold,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(Color(0x28F59E0B))
                                                        .border(0.8.dp, c.badgeGold.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        val synopsis = currentItem.plot.trim().ifBlank { tmdbMeta?.overview.orEmpty() }
                                        if (synopsis.isNotBlank()) {
                                            Text(
                                                text = synopsis,
                                                color = Color(0xE6FFFFFF),
                                                fontSize = 13.5.sp,
                                                lineHeight = 19.sp,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Beat 2: Crisp Poster on bottom-right (larger & uncropped when using ambient blur fallback)
                        val currHasLandscape = resolveBackdrop(currentItem).second
                        val posterUrl = upgradeArtworkUrl(currentItem.logoUrl.ifBlank { currentItem.backdropUrl }, forBackdrop = false)
                        AnimatedVisibility(
                            visible = posterVisible && posterUrl.isNotBlank(),
                            enter = fadeIn(tween(520, easing = FastOutSlowInEasing)) + slideInHorizontally(tween(520, easing = FastOutSlowInEasing)) { it / 4 },
                            exit = fadeOut(tween(180))
                        ) {
                            var miniPosterFocused by remember { mutableStateOf(false) }
                            val miniShape = RoundedCornerShape(12.dp)
                            val posterW = if (currHasLandscape) 126.dp else 188.dp
                            val posterH = if (currHasLandscape) 182.dp else 274.dp
                            Box(
                                modifier = Modifier
                                    .padding(4.dp)
                                    .width(posterW)
                                    .height(posterH)
                                    .onFocusChanged { miniPosterFocused = it.isFocused }
                                    .tvFocusable(
                                        shape = miniShape,
                                        focusScale = 1.06f,
                                        focusBorderColor = Color.Transparent,
                                        onClick = { onOpenMedia(currentItem) }
                                    )
                                    .clip(miniShape)
                                    .background(Color(0xFF0D0E12))
                            ) {
                                val posterReq = remember(posterUrl, currHasLandscape) {
                                    ImageRequest.Builder(context)
                                        .data(posterUrl)
                                        .size(if (currHasLandscape) 300 else 420, if (currHasLandscape) 440 else 620)
                                        .precision(Precision.INEXACT)
                                        .build()
                                }
                                AsyncImage(
                                    model = posterReq,
                                    contentDescription = currentItem.name,
                                    contentScale = if (currHasLandscape) ContentScale.Crop else ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (miniPosterFocused) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .border(2.5.dp, Color(0xF2FFFFFF), miniShape)
                                            .background(Color(0x18FFFFFF))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Top-right Apple frosted-glass Active Profile pill (1-tap profile switcher)
        if (activeProfileName.isNotBlank() && onOpenProfilePicker != null) {
            val pillShape = RoundedCornerShape(999.dp)
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 18.dp, end = 24.dp)
                    .tvFocusable(
                        shape = pillShape,
                        focusScale = 1.06f,
                        focusBorderColor = Color.White,
                        onClick = onOpenProfilePicker
                    )
                    .clip(pillShape)
                    .background(Color(0xB80A0D14))
                    .border(1.dp, Color(0x38FFFFFF), pillShape)
                    .padding(start = 6.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProfileAvatarBadge(
                    avatarId = activeProfileAvatarId,
                    fallbackSlot = activeProfileSlot,
                    size = 26.dp,
                    iconSize = 15.dp
                )
                Text(
                    text = activeProfileName,
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HomeMenuTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalTiendaColors.current
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .tvFocusable(
                shape = shape,
                focusScale = 1.03f,
                focusBorderWidth = 2.dp,
                focusBorderColor = c.accent,
                onClick = onClick
            )
            .clip(shape)
            .background(Color(0xB810131C))
            .border(1.dp, Color(0x26FFFFFF), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.size(21.dp)
        )
        Text(
            text = label,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
