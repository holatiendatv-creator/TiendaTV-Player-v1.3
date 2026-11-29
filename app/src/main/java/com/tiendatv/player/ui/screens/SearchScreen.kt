package com.tiendatv.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tiendatv.player.data.local.MediaItemEntity
import com.tiendatv.player.data.local.MediaType
import com.tiendatv.player.ui.components.GlassPillButton
import com.tiendatv.player.ui.components.PosterMediaCard
import com.tiendatv.player.ui.components.tvFocusable
import com.tiendatv.player.ui.i18n.AppStrings
import com.tiendatv.player.ui.theme.LocalTiendaColors
import kotlinx.coroutines.delay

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
    onToggleFavorite: (MediaItemEntity) -> Unit
) {
    val c = LocalTiendaColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 14.dp, end = 20.dp, start = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = strings.searchTitle,
            color = c.textPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )

        // Click-to-edit Search input box with clean focus handback (never drops D-pad focus after searching!)
        var isEditingSearch by remember { mutableStateOf(false) }
        var hadEditFocus by remember { mutableStateOf(false) }
        var returnFocusToPill by remember { mutableStateOf(false) }
        val searchPillFocus = remember { FocusRequester() }
        val searchFieldFocus = remember { FocusRequester() }
        val keyboardController = LocalSoftwareKeyboardController.current
        LaunchedEffect(isEditingSearch, returnFocusToPill) {
            if (isEditingSearch) {
                hadEditFocus = false
                delay(40L)
                runCatching { searchFieldFocus.requestFocus() }
                keyboardController?.show()
            } else {
                keyboardController?.hide()
                if (returnFocusToPill) {
                    delay(50L)
                    runCatching { searchPillFocus.requestFocus() }
                    returnFocusToPill = false
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!isEditingSearch) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(searchPillFocus)
                        .tvFocusable(
                            shape = RoundedCornerShape(16.dp),
                            focusScale = 1.01f,
                            onClick = { isEditingSearch = true }
                        )
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.glassSurfaceElevated)
                        .border(1.dp, c.glassBorder, RoundedCornerShape(16.dp))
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
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.glassSurfaceElevated)
                        .border(2.dp, c.accent, RoundedCornerShape(16.dp))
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
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                text = strings.searchMinChars,
                                color = c.textSecondary,
                                fontSize = 15.sp
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = onQueryChange,
                            singleLine = true,
                            textStyle = TextStyle(color = c.textPrimary, fontSize = 15.sp),
                            cursorBrush = SolidColor(c.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    keyboardController?.hide()
                                    returnFocusToPill = true
                                    isEditingSearch = false
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(searchFieldFocus)
                                .onFocusChanged { state ->
                                    if (state.isFocused) {
                                        hadEditFocus = true
                                    } else if (hadEditFocus) {
                                        isEditingSearch = false
                                    }
                                }
                                .onPreviewKeyEvent { ev ->
                                    if (ev.type == KeyEventType.KeyDown &&
                                        (ev.key == Key.DirectionDown || ev.key == Key.Back)
                                    ) {
                                        keyboardController?.hide()
                                        returnFocusToPill = true
                                        isEditingSearch = false
                                        true
                                    } else false
                                }
                        )
                    }
                }
            }
            if (query.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .tvFocusable(
                            shape = RoundedCornerShape(12.dp),
                            onClick = {
                                onQueryChange("")
                                returnFocusToPill = true
                                isEditingSearch = false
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

        // Type filter pills
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassPillButton(
                text = strings.filterAll,
                primary = selectedTypeFilter.isBlank(),
                onClick = { onSelectTypeFilter("") }
            )
            GlassPillButton(
                text = strings.liveChannels,
                primary = selectedTypeFilter == MediaType.LIVE,
                onClick = { onSelectTypeFilter(MediaType.LIVE) }
            )
            GlassPillButton(
                text = strings.movies,
                primary = selectedTypeFilter == MediaType.MOVIE,
                onClick = { onSelectTypeFilter(MediaType.MOVIE) }
            )
            GlassPillButton(
                text = strings.series,
                primary = selectedTypeFilter == MediaType.SERIES,
                onClick = { onSelectTypeFilter(MediaType.SERIES) }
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
