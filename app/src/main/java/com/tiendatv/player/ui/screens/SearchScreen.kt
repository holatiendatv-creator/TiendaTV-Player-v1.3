package com.tiendatv.player.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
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
import com.tiendatv.player.data.local.MediaItemEntity
import com.tiendatv.player.data.local.MediaType
import com.tiendatv.player.ui.components.GlassPillButton
import com.tiendatv.player.ui.components.PosterMediaCard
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

    var isEditingSearch by remember { mutableStateOf(false) }
    var editRequestTick by remember { mutableIntStateOf(0) }
    var hadEditFocus by remember { mutableStateOf(false) }
    var pendingFocusTarget by remember { mutableStateOf<String?>(null) } // "pill" | "filters"
    val searchPillFocus = remember { FocusRequester() }
    val searchFieldFocus = remember { FocusRequester() }
    val filterAllFocus = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val view = LocalView.current

    fun forceShowKeyboard() {
        keyboardController?.show()
        val imm = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT)
    }

    fun enterEditMode() {
        pendingFocusTarget = null
        isEditingSearch = true
        editRequestTick++
    }

    fun exitEditMode(target: String = "pill") {
        keyboardController?.hide()
        pendingFocusTarget = target
        isEditingSearch = false
    }

    // Intercept Back while typing so it cleanly closes the keyboard & returns focus to the search bar
    // instead of letting MainActivity jump focus away.
    BackHandler(enabled = isEditingSearch) {
        exitEditMode("pill")
    }

    LaunchedEffect(isEditingSearch, editRequestTick, pendingFocusTarget) {
        if (isEditingSearch) {
            hadEditFocus = false
            repeat(4) {
                delay(40L)
                if (runCatching { searchFieldFocus.requestFocus() }.isSuccess) {
                    delay(90L)
                    forceShowKeyboard()
                    return@LaunchedEffect
                }
            }
            forceShowKeyboard()
        } else {
            keyboardController?.hide()
            val target = pendingFocusTarget
            if (target != null) {
                val requester = if (target == "filters") filterAllFocus else searchPillFocus
                repeat(5) {
                    delay(45L)
                    if (runCatching { requester.requestFocus() }.isSuccess) {
                        pendingFocusTarget = null
                        return@LaunchedEffect
                    }
                }
                pendingFocusTarget = null
            }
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

        // Click-to-edit Search bar with deterministic D-pad focus handback (never traps or drops focus)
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
                        .then(if (entryFocusRequester != null) Modifier.focusRequester(entryFocusRequester) else Modifier)
                        .focusProperties { down = filterAllFocus }
                        .tvFocusable(
                            shape = RoundedCornerShape(16.dp),
                            focusScale = 1.01f,
                            onClick = { enterEditMode() }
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
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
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
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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
                                onSearch = { exitEditMode("filters") },
                                onDone = { exitEditMode("filters") },
                                onGo = { exitEditMode("filters") },
                                onNext = { exitEditMode("filters") }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(searchFieldFocus)
                                .onFocusChanged { state ->
                                    if (state.isFocused) {
                                        hadEditFocus = true
                                    } else if (hadEditFocus && isEditingSearch) {
                                        exitEditMode("pill")
                                    }
                                }
                                .onPreviewKeyEvent { ev ->
                                    if (ev.type == KeyEventType.KeyDown) {
                                        when (ev.key) {
                                            Key.DirectionCenter, Key.Enter -> {
                                                forceShowKeyboard()
                                                false
                                            }
                                            Key.DirectionDown -> {
                                                exitEditMode("filters")
                                                true
                                            }
                                            Key.Back, Key.Escape, Key.DirectionUp -> {
                                                exitEditMode("pill")
                                                true
                                            }
                                            else -> false
                                        }
                                    } else false
                                }
                        )
                    }
                }
            }

            if (query.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .focusProperties { down = filterAllFocus }
                        .tvFocusable(
                            shape = RoundedCornerShape(12.dp),
                            onClick = {
                                onQueryChange("")
                                enterEditMode()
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
