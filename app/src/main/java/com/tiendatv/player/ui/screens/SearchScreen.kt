package com.tiendatv.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tiendatv.player.data.local.MediaItemEntity
import com.tiendatv.player.data.local.MediaType
import com.tiendatv.player.ui.components.GlassPillButton
import com.tiendatv.player.ui.components.PosterMediaCard
import com.tiendatv.player.ui.components.TvSearchInputDialog
import com.tiendatv.player.ui.components.tvFocusable
import com.tiendatv.player.ui.i18n.AppStrings
import com.tiendatv.player.ui.theme.LocalTiendaColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SearchScreen(
    query: String,
    selectedTypeFilter: String,
    results: List<MediaItemEntity>,
    favoriteUids: Set<String>,
    strings: AppStrings,
    onQueryChange: (String) -> Unit,
    onSelectTypeFilter: (String) -> Unit,
    onOpenItem: (MediaItemEntity) -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    entryFocusRequester: FocusRequester? = null
) {
    val c = LocalTiendaColors.current
    val gridState = rememberLazyGridState()

    var showSearchDialog by remember { mutableStateOf(false) }
    var restoreFocusTick by remember { mutableIntStateOf(0) }
    val searchPillFocus = remember { FocusRequester() }
    val filterAllFocus = remember { FocusRequester() }

    // Deterministically restore focus back to the search pill AFTER the dialog window finishes closing
    // so D-pad focus never jumps away and you can search again immediately (2nd, 3rd, 10th search).
    LaunchedEffect(restoreFocusTick) {
        if (restoreFocusTick > 0) {
            delay(85L)
            runCatching { searchPillFocus.requestFocus() }
        }
    }

    // Always scroll results back to the top when query or filter changes
    LaunchedEffect(query, selectedTypeFilter) {
        if (gridState.firstVisibleItemIndex > 0) {
            gridState.scrollToItem(0)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 14.dp, end = 20.dp, start = 12.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = strings.searchTitle,
                color = c.textPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold
            )
            if (query.trim().length >= 2) {
                Text(
                    text = "${results.size}",
                    color = c.accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Stable TV Search Bar pill backed by TvSearchInputDialog (zero focus-jumping, unlimited searches)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(searchPillFocus)
                    .then(if (entryFocusRequester != null) Modifier.focusRequester(entryFocusRequester) else Modifier)
                    .focusProperties { down = filterAllFocus }
                    .tvFocusable(
                        shape = RoundedCornerShape(16.dp),
                        focusScale = 1.01f,
                        onClick = { showSearchDialog = true }
                    )
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.glassSurfaceElevated)
                    .border(
                        1.dp,
                        if (query.isNotEmpty()) c.accent else c.glassBorder,
                        RoundedCornerShape(16.dp)
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = c.accent,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = query.ifEmpty { strings.searchMinChars },
                    color = if (query.isEmpty()) c.textSecondary else c.textPrimary,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            if (query.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .focusProperties { down = filterAllFocus }
                        .tvFocusable(
                            shape = RoundedCornerShape(12.dp),
                            onClick = {
                                onQueryChange("")
                                restoreFocusTick++
                            }
                        )
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.glassSurfaceElevated)
                        .border(1.dp, c.glassBorder, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear",
                        tint = c.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        if (showSearchDialog) {
            TvSearchInputDialog(
                initialQuery = query,
                placeholder = strings.searchMinChars,
                strings = strings,
                onQueryChange = onQueryChange,
                onDismiss = {
                    showSearchDialog = false
                    restoreFocusTick++
                }
            )
        }

        // Type filter pills
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassPillButton(
                text = strings.filterAll,
                primary = selectedTypeFilter.isBlank(),
                onClick = { onSelectTypeFilter("") },
                modifier = Modifier
                    .focusRequester(filterAllFocus)
                    .focusProperties { up = searchPillFocus }
            )
            GlassPillButton(
                text = strings.liveChannels,
                primary = selectedTypeFilter == MediaType.LIVE,
                onClick = { onSelectTypeFilter(MediaType.LIVE) },
                modifier = Modifier.focusProperties { up = searchPillFocus }
            )
            GlassPillButton(
                text = strings.movies,
                primary = selectedTypeFilter == MediaType.MOVIE,
                onClick = { onSelectTypeFilter(MediaType.MOVIE) },
                modifier = Modifier.focusProperties { up = searchPillFocus }
            )
            GlassPillButton(
                text = strings.series,
                primary = selectedTypeFilter == MediaType.SERIES,
                onClick = { onSelectTypeFilter(MediaType.SERIES) },
                modifier = Modifier.focusProperties { up = searchPillFocus }
            )
        }

        if (query.trim().length < 2) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = strings.searchMinChars, color = c.textSecondary, fontSize = 14.sp)
            }
        } else if (results.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = strings.searchNoResults, color = c.textSecondary, fontSize = 14.sp)
            }
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(minSize = 148.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(results, key = { it.uid }) { media ->
                    PosterMediaCard(
                        item = media,
                        isFavorite = favoriteUids.contains(media.uid),
                        onClick = { onOpenItem(media) },
                        onToggleFavorite = { onToggleFavorite(media) }
                    )
                }
            }
        }
    }
}
