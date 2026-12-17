package com.tiendatv.player.ui.components

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tiendatv.player.data.local.CategoryEntity
import com.tiendatv.player.data.repository.CatalogRepository
import com.tiendatv.player.ui.i18n.AppStrings
import com.tiendatv.player.ui.theme.LocalTiendaColors

/**
 * Floating frosted-glass pill Categories sidebar:
 * - Order: All -> Favorites / My List -> Continue Watching -> Recently Added -> Xtream categories
 * - Race-free focusGroup + focusProperties(enter) so moving D-pad Left from content back into the sidebar
 *   ALWAYS lands cleanly on the active selected category (including My List / Continue Watching) without scrolling.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun CategorySidebar(
    categories: List<CategoryEntity>,
    selectedCategoryId: String,
    strings: AppStrings,
    onSelectCategory: (String) -> Unit,
    modifier: Modifier = Modifier,
    favoritesLabel: String = strings.favorites,
    showRecommended: Boolean = false,
    focusRestoreTick: Int = 0,
    showPanelBackground: Boolean = false
) {
    val c = LocalTiendaColors.current
    val normalizedSelectedKey = selectedCategoryId.ifBlank { "" }
    val selectedListIndex = remember(normalizedSelectedKey, categories, showRecommended) {
        val recOffset = if (showRecommended) 1 else 0
        when (normalizedSelectedKey) {
            "" -> 0
            CatalogRepository.CAT_FAVORITES -> 1
            CatalogRepository.CAT_HISTORY -> 2
            CatalogRepository.CAT_RECOMMENDED -> if (showRecommended) 3 else 0
            CatalogRepository.CAT_RECENTLY_ADDED -> 3 + recOffset
            else -> {
                val idx = categories.indexOfFirst { it.categoryId == normalizedSelectedKey }
                if (idx >= 0) 4 + recOffset + idx else 0
            }
        }
    }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = (selectedListIndex - 2).coerceAtLeast(0)
    )
    val selectedCatFocus = remember { FocusRequester() }
    var composedSelectedKey by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(focusRestoreTick) {
        if (focusRestoreTick > 0) {
            val visible = listState.layoutInfo.visibleItemsInfo
            if (selectedListIndex >= 0 && visible.none { it.index == selectedListIndex }) {
                listState.scrollToItem((selectedListIndex - 2).coerceAtLeast(0))
            }
            withFrameNanos {}
            withFrameNanos {}
            if (composedSelectedKey == normalizedSelectedKey) {
                runCatching { selectedCatFocus.requestFocus() }
            } else {
                delay(40L)
                if (composedSelectedKey == normalizedSelectedKey) {
                    runCatching { selectedCatFocus.requestFocus() }
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(228.dp)
            .background(if (c.isDark) (if (showPanelBackground) Color(0xE6090C15) else Color.Transparent) else c.glassRail)
    ) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth()
            .padding(top = 16.dp, bottom = 14.dp, start = 10.dp, end = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = strings.categoriesHeader.uppercase(),
                color = c.textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 20.dp),
            modifier = Modifier
                .fillMaxHeight()
                .focusGroup()
                .focusProperties {
                    enter = {
                        if (composedSelectedKey == normalizedSelectedKey) selectedCatFocus else FocusRequester.Default
                    }
                }
        ) {
            // 1. All / Todas at the very top
            item(key = "all_categories") {
                val isSelected = normalizedSelectedKey == ""
                if (isSelected) {
                    DisposableEffect(Unit) {
                        composedSelectedKey = ""
                        onDispose {
                            if (composedSelectedKey == "") composedSelectedKey = null
                        }
                    }
                }
                CategorySidebarRow(
                    label = strings.allCategories,
                    icon = if (isSelected) Icons.Rounded.FolderOpen else Icons.Rounded.Folder,
                    selected = isSelected,
                    modifier = if (isSelected) Modifier.focusRequester(selectedCatFocus) else Modifier,
                    onClick = { onSelectCategory("") }
                )
            }
            // 2. Favorites / My List (directly under All)
            item(key = "cat_favorites") {
                val isSelected = normalizedSelectedKey == CatalogRepository.CAT_FAVORITES
                if (isSelected) {
                    DisposableEffect(Unit) {
                        composedSelectedKey = CatalogRepository.CAT_FAVORITES
                        onDispose {
                            if (composedSelectedKey == CatalogRepository.CAT_FAVORITES) composedSelectedKey = null
                        }
                    }
                }
                CategorySidebarRow(
                    label = favoritesLabel,
                    icon = Icons.Rounded.Favorite,
                    selected = isSelected,
                    modifier = if (isSelected) Modifier.focusRequester(selectedCatFocus) else Modifier,
                    onClick = { onSelectCategory(CatalogRepository.CAT_FAVORITES) }
                )
            }
            // 3. Continue Watching
            item(key = "cat_history") {
                val isSelected = normalizedSelectedKey == CatalogRepository.CAT_HISTORY
                if (isSelected) {
                    DisposableEffect(Unit) {
                        composedSelectedKey = CatalogRepository.CAT_HISTORY
                        onDispose {
                            if (composedSelectedKey == CatalogRepository.CAT_HISTORY) composedSelectedKey = null
                        }
                    }
                }
                CategorySidebarRow(
                    label = strings.continueWatching,
                    icon = Icons.Rounded.PlayCircle,
                    selected = isSelected,
                    modifier = if (isSelected) Modifier.focusRequester(selectedCatFocus) else Modifier,
                    onClick = { onSelectCategory(CatalogRepository.CAT_HISTORY) }
                )
            }
            // 3b. Recommended For You (Movies & Series based on watch history & favorites)
            if (showRecommended) {
                item(key = "cat_recommended") {
                    val isSelected = normalizedSelectedKey == CatalogRepository.CAT_RECOMMENDED
                    if (isSelected) {
                        DisposableEffect(Unit) {
                            composedSelectedKey = CatalogRepository.CAT_RECOMMENDED
                            onDispose {
                                if (composedSelectedKey == CatalogRepository.CAT_RECOMMENDED) composedSelectedKey = null
                            }
                        }
                    }
                    CategorySidebarRow(
                        label = strings.recommendedForYou,
                        icon = Icons.Rounded.AutoAwesome,
                        selected = isSelected,
                        modifier = if (isSelected) Modifier.focusRequester(selectedCatFocus) else Modifier,
                        onClick = { onSelectCategory(CatalogRepository.CAT_RECOMMENDED) }
                    )
                }
            }
            // 4. Recently Added (Top 30)
            item(key = "cat_recent") {
                val isSelected = normalizedSelectedKey == CatalogRepository.CAT_RECENTLY_ADDED
                if (isSelected) {
                    DisposableEffect(Unit) {
                        composedSelectedKey = CatalogRepository.CAT_RECENTLY_ADDED
                        onDispose {
                            if (composedSelectedKey == CatalogRepository.CAT_RECENTLY_ADDED) composedSelectedKey = null
                        }
                    }
                }
                CategorySidebarRow(
                    label = strings.recentlyAddedCategory,
                    icon = Icons.Rounded.NewReleases,
                    selected = isSelected,
                    modifier = if (isSelected) Modifier.focusRequester(selectedCatFocus) else Modifier,
                    onClick = { onSelectCategory(CatalogRepository.CAT_RECENTLY_ADDED) }
                )
            }
            // 5. All Xtream/M3U Categories
            items(categories, key = { it.uid }) { cat ->
                val isSelected = cat.categoryId == normalizedSelectedKey
                if (isSelected) {
                    DisposableEffect(cat.categoryId) {
                        composedSelectedKey = cat.categoryId
                        onDispose {
                            if (composedSelectedKey == cat.categoryId) composedSelectedKey = null
                        }
                    }
                }
                CategorySidebarRow(
                    label = cat.name,
                    icon = if (isSelected) Icons.Rounded.FolderOpen else Icons.Rounded.Folder,
                    selected = isSelected,
                    modifier = if (isSelected) Modifier.focusRequester(selectedCatFocus) else Modifier,
                    onClick = { onSelectCategory(cat.categoryId) }
                )
            }
        }
    }
        if (!c.isDark) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(1.dp)
                    .background(c.glassBorder)
            )
        }
    }
}

@Composable
private fun CategorySidebarRow(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalTiendaColors.current
    var rowFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    val bgColor by animateColorAsState(
        targetValue = when {
            rowFocused -> c.accent.copy(alpha = 0.24f)
            selected -> Color(0x16FFFFFF)
            else -> Color.Transparent
        },
        animationSpec = tween(200),
        label = "catRowBg"
    )
    val indicatorColor by animateColorAsState(
        targetValue = when {
            rowFocused -> c.accent
            selected -> c.accent.copy(alpha = 0.65f)
            else -> Color.Transparent
        },
        animationSpec = tween(200),
        label = "catRowIndicator"
    )
    val textColor by animateColorAsState(
        targetValue = when {
            rowFocused -> if (c.isDark) Color.White else c.accent
            selected -> c.accent
            else -> if (c.isDark) Color(0xB3FFFFFF) else c.textPrimary
        },
        animationSpec = tween(200),
        label = "catRowText"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .onFocusChanged { rowFocused = it.hasFocus }
            .tvFocusable(
                shape = shape,
                focusScale = 1.0f,
                focusBorderColor = Color.Transparent,
                onClick = onClick
            )
            .clip(shape)
            .background(bgColor)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(3.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(indicatorColor)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.CenterStart)
                .padding(start = 12.dp, end = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = label,
                color = textColor,
                fontSize = 13.sp,
                fontWeight = if (rowFocused || selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
