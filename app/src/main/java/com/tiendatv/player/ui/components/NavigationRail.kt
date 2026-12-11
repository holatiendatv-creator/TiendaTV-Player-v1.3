package com.tiendatv.player.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tiendatv.player.R
import com.tiendatv.player.ui.i18n.AppStrings
import com.tiendatv.player.ui.theme.LocalTiendaColors

enum class NavTab {
    HOME,
    LIVE,
    MOVIES,
    SERIES,
    SEARCH,
    SETTINGS
}

/**
 * Floating frosted-glass pill navigation rail matching HomeScreen's exact button style:
 * No solid vertical slab or hard divider line—clean floating glass pills over the dark cinema canvas.
 */
@Composable
fun TiendaNavigationRail(
    selectedTab: NavTab,
    strings: AppStrings,
    onSelectTab: (NavTab) -> Unit,
    modifier: Modifier = Modifier,
    floatingOverlay: Boolean = false,
    railFocusRequester: FocusRequester? = null,
    onExitRight: (() -> Boolean)? = null,
    onFocusStateChanged: ((Boolean) -> Unit)? = null,
    suppressExpand: Boolean = false
) {
    val c = LocalTiendaColors.current
    var isRailFocused by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { onFocusStateChanged?.invoke(false) }
    }
    val isExpanded = isRailFocused && !suppressExpand
    val floatyEasing = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
    val railWidth by animateDpAsState(
        targetValue = if (isExpanded) 150.dp else 56.dp,
        animationSpec = tween(durationMillis = 420, easing = floatyEasing),
        label = "railWidth"
    )
    val labelAlpha by animateFloatAsState(
        targetValue = if (isExpanded) 1f else 0f,
        animationSpec = tween(durationMillis = if (isExpanded) 300 else 220, easing = floatyEasing),
        label = "railLabelAlpha"
    )

    val items = listOf(
        Triple(NavTab.HOME, Icons.Rounded.Home, strings.navHome),
        Triple(NavTab.LIVE, Icons.Rounded.LiveTv, strings.navLive),
        Triple(NavTab.MOVIES, Icons.Rounded.Movie, strings.navMovies),
        Triple(NavTab.SERIES, Icons.Rounded.Tv, strings.navSeries),
        Triple(NavTab.SEARCH, Icons.Rounded.Search, strings.navSearch),
        Triple(NavTab.SETTINGS, Icons.Rounded.Settings, strings.navSettings)
    )

    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(railWidth)
            .background(
                if (c.isDark) {
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xD6080C18),
                            Color(0xCC060912)
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(c.glassRail, c.glassRail.copy(alpha = 0.92f))
                    )
                }
            )
    ) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth()
            .onFocusChanged {
                val focused = it.hasFocus
                if (focused != isRailFocused) {
                    isRailFocused = focused
                    onFocusStateChanged?.invoke(focused)
                }
            }
            .onPreviewKeyEvent { event ->
                if (onExitRight != null &&
                    event.type == KeyEventType.KeyDown &&
                    event.key == Key.DirectionRight
                ) {
                    onExitRight()
                } else {
                    false
                }
            }
            .verticalScroll(rememberScrollState())
            .padding(vertical = 16.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_launcher_fg),
                contentDescription = "TiendaTV+",
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
            )
            if (labelAlpha > 0.02f) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = c.textPrimary)) { append("Tienda") }
                        withStyle(SpanStyle(color = c.accent)) { append("TV+") }
                    },
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .graphicsLayer { alpha = labelAlpha }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        items.forEach { (tab, icon, label) ->
            val selected = tab == selectedTab
            var itemFocused by remember(tab) { mutableStateOf(false) }
            val shape = RoundedCornerShape(12.dp)
            val pillBg by animateColorAsState(
                targetValue = when {
                    itemFocused -> c.accent.copy(alpha = 0.24f)
                    selected -> Color(0x16FFFFFF)
                    else -> Color.Transparent
                },
                animationSpec = tween(220),
                label = "railItemBg"
            )
            val tint by animateColorAsState(
                targetValue = when {
                    itemFocused -> Color.White
                    selected -> c.accent
                    else -> Color(0xA6FFFFFF)
                },
                animationSpec = tween(200),
                label = "railItemTint"
            )
            val indicatorColor by animateColorAsState(
                targetValue = when {
                    itemFocused -> c.accent
                    selected -> c.accent.copy(alpha = 0.65f)
                    else -> Color.Transparent
                },
                animationSpec = tween(200),
                label = "railIndicator"
            )
            val itemMod = if (selected && railFocusRequester != null) {
                Modifier.focusRequester(railFocusRequester)
            } else {
                Modifier
            }

            Box(
                modifier = itemMod
                    .fillMaxWidth()
                    .onFocusChanged { itemFocused = it.isFocused }
                    .tvFocusable(
                        shape = shape,
                        focusScale = 1.0f,
                        focusBorderColor = Color.Transparent,
                        onClick = { onSelectTab(tab) }
                    )
                    .clip(shape)
                    .background(pillBg)
            ) {
                // Calm TiviMate-style left accent indicator bar (zero outer border jitter)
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
                        .height(42.dp)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (c.isDark) tint else if (itemFocused || selected) c.accent else c.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    if (labelAlpha > 0.02f) {
                        Text(
                            text = label,
                            color = if (c.isDark) tint else if (itemFocused || selected) c.accent else c.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = if (itemFocused || selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier
                                .padding(start = 10.dp)
                                .graphicsLayer { alpha = labelAlpha }
                        )
                    }
                }
            }
        }
    }
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(1.dp)
                .background(if (c.isDark) Color(0x18FFFFFF) else c.glassBorder)
        )
    }
}
