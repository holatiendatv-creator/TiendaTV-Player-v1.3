package com.tiendatv.player.ui.screens

import androidx.annotation.OptIn
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import com.tiendatv.player.config.AppConfig
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.tiendatv.player.data.local.CategoryEntity
import com.tiendatv.player.data.local.EpgProgramEntity
import com.tiendatv.player.data.local.MediaItemEntity
import com.tiendatv.player.data.local.MediaType
import com.tiendatv.player.player.PlaybackRequest
import com.tiendatv.player.player.TiendaPlayerController
import com.tiendatv.player.data.repository.CatalogRepository
import com.tiendatv.player.data.repository.SortMode
import com.tiendatv.player.ui.components.CatalogTopBar
import com.tiendatv.player.ui.components.CategorySidebar
import com.tiendatv.player.ui.components.GlassCard
import com.tiendatv.player.ui.components.GlassPillButton
import com.tiendatv.player.ui.components.tvFocusable
import com.tiendatv.player.ui.i18n.AppStrings
import com.tiendatv.player.ui.theme.LocalTiendaColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@androidx.annotation.OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalComposeUiApi::class)
@Composable
fun LiveTvScreen(
    categories: List<CategoryEntity>,
    selectedCategoryId: String,
    searchQuery: String,
    totalCount: Int,
    sortMode: SortMode,
    channels: List<MediaItemEntity>,
    hasMore: Boolean,
    focusedChannel: MediaItemEntity?,
    currentPrograms: Map<String, EpgProgramEntity>,
    focusedChannelEpg: List<EpgProgramEntity>,
    favoriteUids: Set<String>,
    strings: AppStrings,
    onSelectCategory: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onCycleSort: () -> Unit,
    onLoadMore: () -> Unit,
    onFocusChannel: (MediaItemEntity) -> Unit,
    onPlayChannel: (MediaItemEntity) -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onRefreshEpg: () -> Unit,
    onRemoveFromHistory: (MediaItemEntity) -> Unit = {},
    sharedController: TiendaPlayerController? = null,
    initialScrollIndex: Int = 0,
    initialScrollOffset: Int = 0,
    onSaveScrollFocus: (categoryId: String, focusedUid: String?, index: Int, offset: Int) -> Unit = { _, _, _, _ -> }
) {
    val c = LocalTiendaColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val useCategorySidebar = LocalConfiguration.current.screenWidthDp >= 640
    val target = focusedChannel ?: channels.firstOrNull()
    var historyActionChannel by remember { mutableStateOf<MediaItemEntity?>(null) }
    var historyDialogOpenedAtMs by remember { mutableStateOf(0L) }

    // Shared TiendaPlayerController: zero-reload handoff between 16:9 preview and fullscreen PlayerScreen
    val activePlayer = sharedController?.exoPlayer

    DisposableEffect(sharedController, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                sharedController?.pauseForBackground()
            } else if (event == Lifecycle.Event.ON_RESUME) {
                sharedController?.exoPlayer?.playWhenReady = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Debounce 900ms on channel scroll; skip immediately if returning from fullscreen with same active stream
    LaunchedEffect(target?.uid, sharedController) {
        val ctrl = sharedController ?: return@LaunchedEffect
        val ch = target
        val url = ch?.streamUrl.orEmpty()
        if (ch == null || url.isBlank()) {
            ctrl.stopPreview()
            return@LaunchedEffect
        }
        if (ctrl.isSameStreamActive(ch.uid)) {
            if (!ctrl.exoPlayer.playWhenReady) {
                ctrl.exoPlayer.playWhenReady = true
            }
            return@LaunchedEffect
        }
        delay(900L)
        val epgKey = ch.epgChannelId.ifBlank { ch.streamId }
        ctrl.playIfNotActive(
            PlaybackRequest(
                uid = ch.uid,
                mediaUid = ch.uid,
                type = MediaType.LIVE,
                title = ch.name,
                subtitle = currentPrograms[epgKey]?.title.orEmpty(),
                posterUrl = ch.logoUrl,
                streamUrl = url,
                isLive = true
            )
        )
    }

    var rootBounds by remember { mutableStateOf<Rect?>(null) }
    var previewBounds by remember { mutableStateOf<Rect?>(null) }
    var expandingChannel by remember { mutableStateOf<MediaItemEntity?>(null) }
    val expandAnim = remember { Animatable(0f) }

    fun triggerFullscreenExpand(channel: MediaItemEntity) {
        if (expandingChannel != null) return
        val ctrl = sharedController
        if (ctrl != null && ctrl.isSameStreamActive(channel.uid)) {
            // Stream is already live: quick fade + instant handoff with zero black cover or reload
            expandingChannel = channel
        } else {
            expandingChannel = channel
        }
    }

    LaunchedEffect(expandingChannel?.uid) {
        val ch = expandingChannel ?: return@LaunchedEffect
        expandAnim.snapTo(0f)
        expandAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 160, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
        )
        expandingChannel = null
        onPlayChannel(ch)
    }

    val expandProgress = expandAnim.value
    val isExpanding = expandingChannel != null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { rootBounds = it.boundsInRoot() }
    ) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = if (isExpanding) (1f - expandProgress * 0.92f).coerceIn(0f, 1f) else 1f
            }
    ) {
        if (useCategorySidebar) {
            CategorySidebar(
                categories = categories,
                selectedCategoryId = selectedCategoryId,
                strings = strings,
                onSelectCategory = onSelectCategory
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(top = 14.dp, end = 20.dp, start = 14.dp, bottom = 14.dp)
        ) {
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
                showCategoryDropdown = !useCategorySidebar
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Left: Smooth, zero-glitch channel list (preserves exact row & focus across player returns)
                val listState = rememberLazyListState(
                    initialFirstVisibleItemIndex = initialScrollIndex,
                    initialFirstVisibleItemScrollOffset = initialScrollOffset
                )
                var prevCategoryId by remember { mutableStateOf(selectedCategoryId) }
                LaunchedEffect(selectedCategoryId) {
                    if (prevCategoryId != selectedCategoryId) {
                        prevCategoryId = selectedCategoryId
                        listState.scrollToItem(0)
                    }
                }
                DisposableEffect(selectedCategoryId) {
                    onDispose {
                        onSaveScrollFocus(
                            selectedCategoryId,
                            target?.uid,
                            listState.firstVisibleItemIndex,
                            listState.firstVisibleItemScrollOffset
                        )
                    }
                }
                LaunchedEffect(listState, hasMore, channels.size) {
                    snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
                        .collect { lastVisible ->
                            if (hasMore && channels.isNotEmpty() && lastVisible >= channels.size - 15) {
                                onLoadMore()
                            }
                        }
                }

                val lastFocusedChannelFocus = remember { FocusRequester() }
                var composedChannelUid by remember(selectedCategoryId) { mutableStateOf<String?>(null) }
                LaunchedEffect(Unit) {
                    val restoreUid = focusedChannel?.uid
                    if (restoreUid != null) {
                        val idx = channels.indexOfFirst { it.uid == restoreUid }
                        if (idx >= 0 && listState.layoutInfo.visibleItemsInfo.none { it.index == idx }) {
                            listState.scrollToItem((idx - 2).coerceAtLeast(0))
                        }
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1.25f)
                        .fillMaxHeight()
                        .focusGroup()
                        .focusProperties {
                            enter = {
                                if (target?.uid != null && composedChannelUid == target.uid) {
                                    lastFocusedChannelFocus
                                } else {
                                    FocusRequester.Default
                                }
                            }
                        },
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(channels, key = { it.uid }, contentType = { "channel" }) { channel ->
                        val key = channel.epgChannelId.ifBlank { channel.streamId }
                        val nowProg = currentPrograms[key]
                        val isSelected = target?.uid == channel.uid
                        if (isSelected) {
                            DisposableEffect(channel.uid) {
                                composedChannelUid = channel.uid
                                onDispose {
                                    if (composedChannelUid == channel.uid) composedChannelUid = null
                                }
                            }
                        }
                        val shape = RoundedCornerShape(14.dp)
                        val rowBg by animateColorAsState(
                            targetValue = if (isSelected) c.accentSoft else Color.Transparent,
                            animationSpec = tween(150),
                            label = "chRowBg"
                        )

                        Row(
                            modifier = (if (isSelected) Modifier.focusRequester(lastFocusedChannelFocus) else Modifier)
                                .fillMaxWidth()
                                .tvFocusable(
                                    shape = shape,
                                    focusScale = 1.015f,
                                    onFocused = { onFocusChannel(channel) },
                                    onLongClick = {
                                        if (selectedCategoryId == CatalogRepository.CAT_HISTORY) {
                                            historyDialogOpenedAtMs = System.currentTimeMillis()
                                            historyActionChannel = channel
                                        } else {
                                            onToggleFavorite(channel)
                                        }
                                    },
                                    onClick = { triggerFullscreenExpand(channel) }
                                )
                                .clip(shape)
                                .background(rowBg)
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.pillBackground),
                                contentAlignment = Alignment.Center
                            ) {
                                if (channel.logoUrl.isNotBlank()) {
                                    val ctx = LocalContext.current
                                    val logoReq = remember(channel.logoUrl, ctx) {
                                        ImageRequest.Builder(ctx)
                                            .data(channel.logoUrl)
                                            .size(96, 96)
                                            .precision(Precision.INEXACT)
                                            .build()
                                    }
                                    AsyncImage(
                                        model = logoReq,
                                        contentDescription = channel.name,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(4.dp)
                                    )
                                } else {
                                    Text(
                                        text = "${channel.channelNumber}",
                                        color = c.textSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = channel.name,
                                    color = if (isSelected) c.textPrimary else c.textPrimary.copy(alpha = 0.9f),
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = nowProg?.title ?: strings.epgUnavailable,
                                    color = c.textSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (nowProg != null && nowProg.endMs > nowProg.startMs) {
                                    val nowMs = System.currentTimeMillis()
                                    val epgFrac = ((nowMs - nowProg.startMs).toFloat() /
                                        (nowProg.endMs - nowProg.startMs).toFloat()).coerceIn(0f, 1f)
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 4.dp)
                                            .fillMaxWidth(0.72f)
                                            .height(2.5.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(Color(0x28FFFFFF))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(epgFrac.coerceAtLeast(0.04f))
                                                .height(2.5.dp)
                                                .background(c.accent)
                                        )
                                    }
                                }
                            }

                            if (favoriteUids.contains(channel.uid)) {
                                Text(text = "♥", color = c.accent, fontSize = 14.sp)
                            }
                        }
                    }

                    if (hasMore) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                GlassPillButton(text = strings.loadMore, onClick = onLoadMore)
                            }
                        }
                    }
                }

                // Right: Live Mini-Player Preview + EPG Guide
                GlassCard(
                    modifier = Modifier
                        .weight(1.0f)
                        .fillMaxHeight(),
                    elevated = true
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // 16:9 Live Preview Window
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .onGloballyPositioned { previewBounds = it.boundsInRoot() }
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black)
                                .tvFocusable(
                                    shape = RoundedCornerShape(14.dp),
                                    focusScale = 1.015f,
                                    onClick = {
                                        if (target != null) {
                                            triggerFullscreenExpand(target)
                                        }
                                    }
                                )
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    PlayerView(ctx).apply {
                                        useController = false
                                        player = activePlayer
                                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                    }
                                },
                                update = { view ->
                                    if (view.player !== activePlayer) {
                                        view.player = activePlayer
                                    }
                                },
                                onRelease = { view ->
                                    view.player = null
                                },
                                modifier = Modifier.fillMaxSize()
                            )

                            if (target != null) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(10.dp)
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

                        if (target != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = target.name,
                                    color = c.textPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                val isFav = favoriteUids.contains(target.uid)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GlassPillButton(
                                        text = strings.playNow,
                                        icon = Icons.Rounded.PlayArrow,
                                        primary = true,
                                        horizontalPadding = 12.dp,
                                        verticalPadding = 7.dp,
                                        onClick = {
                                            triggerFullscreenExpand(target)
                                        }
                                    )
                                    GlassPillButton(
                                        text = "",
                                        icon = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        horizontalPadding = 10.dp,
                                        verticalPadding = 7.dp,
                                        onClick = { onToggleFavorite(target) }
                                    )
                                    GlassPillButton(
                                        text = "",
                                        icon = Icons.Rounded.Refresh,
                                        horizontalPadding = 10.dp,
                                        verticalPadding = 7.dp,
                                        onClick = onRefreshEpg
                                    )
                                }
                            }

                            if (focusedChannelEpg.isEmpty()) {
                                Text(
                                    text = strings.epgUnavailable,
                                    color = c.textSecondary,
                                    fontSize = 13.sp
                                )
                            } else {
                                val nowMs = System.currentTimeMillis()
                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(focusedChannelEpg, key = { it.id }) { prog ->
                                        val isCurrent = nowMs in prog.startMs..prog.endMs
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (isCurrent) c.accentSoft else c.glassSurface)
                                                .border(1.dp, c.glassBorder, RoundedCornerShape(12.dp))
                                                .padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = if (isCurrent) strings.epgNow else strings.epgNext,
                                                    color = if (isCurrent) c.accent else c.textSecondary,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "${timeFmt.format(Date(prog.startMs))} - ${timeFmt.format(Date(prog.endMs))}",
                                                    color = c.textSecondary,
                                                    fontSize = 11.sp
                                                )
                                            }
                                            Text(
                                                text = prog.title,
                                                color = c.textPrimary,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (isCurrent && prog.endMs > prog.startMs) {
                                                val frac = ((nowMs - prog.startMs).toFloat() /
                                                    (prog.endMs - prog.startMs).toFloat()).coerceIn(0f, 1f)
                                                LinearProgressIndicator(
                                                    progress = { frac },
                                                    color = c.accent,
                                                    trackColor = c.glassBorder,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(3.5.dp)
                                                        .clip(RoundedCornerShape(2.dp))
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

        // Smooth GPU-driven cinema frame expanding from the 16:9 preview window to full screen
        val expCh = expandingChannel
        val rBounds = rootBounds
        val pBounds = previewBounds
        val streamAlreadyLive = expCh != null && sharedController?.isSameStreamActive(expCh.uid) == true
        if (expCh != null && !streamAlreadyLive && rBounds != null && pBounds != null && rBounds.width > 0f && rBounds.height > 0f) {
            val density = LocalDensity.current
            val p = expandProgress
            val startLeft = pBounds.left - rBounds.left
            val startTop = pBounds.top - rBounds.top
            val curLeft = startLeft * (1f - p)
            val curTop = startTop * (1f - p)
            val curW = pBounds.width + (rBounds.width - pBounds.width) * p
            val curH = pBounds.height + (rBounds.height - pBounds.height) * p
            val cornerDp = (14f * (1f - p)).dp

            Box(
                modifier = Modifier
                    .offset { IntOffset(curLeft.toInt(), curTop.toInt()) }
                    .width(with(density) { curW.toDp() })
                    .height(with(density) { curH.toDp() })
                    .clip(RoundedCornerShape(cornerDp))
                    .background(Color.Black)
                    .border(
                        width = (1.5f * (1f - p)).dp,
                        color = c.accent.copy(alpha = (1f - p) * 0.7f),
                        shape = RoundedCornerShape(cornerDp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.graphicsLayer { alpha = (0.35f + p * 0.65f).coerceIn(0f, 1f) }
                ) {
                    if (expCh.logoUrl.isNotBlank()) {
                        val ctx = LocalContext.current
                        val expLogoReq = remember(expCh.logoUrl, ctx) {
                            ImageRequest.Builder(ctx).data(expCh.logoUrl).size(160, 160).precision(Precision.INEXACT).build()
                        }
                        AsyncImage(
                            model = expLogoReq,
                            contentDescription = expCh.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(72.dp)
                        )
                    }
                    Text(
                        text = expCh.name,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    val targetHistoryCh = historyActionChannel
    if (targetHistoryCh != null) {
        val cancelFocus = remember { FocusRequester() }
        val isFav = favoriteUids.contains(targetHistoryCh.uid)
        LaunchedEffect(targetHistoryCh.uid) {
            delay(80L)
            runCatching { cancelFocus.requestFocus() }
        }
        Dialog(onDismissRequest = { historyActionChannel = null }) {
            GlassCard(
                modifier = Modifier.width(380.dp),
                elevated = true
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = targetHistoryCh.name,
                        color = c.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    GlassPillButton(
                        text = strings.removeFromContinueWatching,
                        icon = Icons.Rounded.Delete,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (System.currentTimeMillis() - historyDialogOpenedAtMs >= 650L) {
                                val ch = targetHistoryCh
                                historyActionChannel = null
                                onRemoveFromHistory(ch)
                            }
                        }
                    )
                    GlassPillButton(
                        text = if (isFav) strings.favorited else strings.favorite,
                        icon = Icons.Rounded.Favorite,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (System.currentTimeMillis() - historyDialogOpenedAtMs >= 650L) {
                                val ch = targetHistoryCh
                                historyActionChannel = null
                                onToggleFavorite(ch)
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
                                historyActionChannel = null
                            }
                        }
                    )
                }
            }
        }
    }
}
