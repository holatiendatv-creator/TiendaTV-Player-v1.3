package com.tiendatv.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.platform.LocalContext
import coil.request.ImageRequest
import coil.size.Precision
import com.tiendatv.player.data.local.MediaItemEntity
import com.tiendatv.player.data.local.WatchHistoryEntity
import com.tiendatv.player.ui.theme.LocalTiendaColors
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * TiviMate-inspired clean borderless poster card with bottom-left rating badge and title underneath.
 */
@Composable
fun PosterMediaCard(
    item: MediaItemEntity,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 148.dp,
    progressFraction: Float = 0f,
    onFocused: (() -> Unit)? = null
) {
    val c = LocalTiendaColors.current
    val posterShape = RoundedCornerShape(14.dp)
    var posterFocused by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.width(cardWidth),
        horizontalAlignment = Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .onFocusChanged { posterFocused = it.hasFocus }
                .tvFocusable(
                    shape = posterShape,
                    focusScale = 1.04f,
                    focusBorderColor = Color.Transparent,
                    onFocused = onFocused,
                    onLongClick = onToggleFavorite,
                    onClick = onClick
                )
                .clip(posterShape)
                .background(if (c.isDark) Color(0xFF0D0E12) else Color(0xFFDCE3EE))
        ) {
            if (item.logoUrl.isNotBlank()) {
                val ctx = LocalContext.current
                var imageLoaded by remember(item.logoUrl) { mutableStateOf(false) }
                val posterReq = remember(item.logoUrl, ctx) {
                    ImageRequest.Builder(ctx)
                        .data(item.logoUrl)
                        .size(260, 390)
                        .precision(Precision.INEXACT)
                        .crossfade(180)
                        .build()
                }
                if (!imageLoaded) {
                    val shimmerTransition = rememberInfiniteTransition(label = "posterShimmer")
                    val shimmerAlpha by shimmerTransition.animateFloat(
                        initialValue = 0.06f,
                        targetValue = 0.16f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 850),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "posterShimmerAlpha"
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White.copy(alpha = shimmerAlpha))
                    )
                }
                AsyncImage(
                    model = posterReq,
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    onSuccess = { imageLoaded = true },
                    onError = { imageLoaded = true },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = item.name.take(2).uppercase(Locale.ROOT),
                        color = c.textSecondary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (progressFraction > 0.02f && progressFraction < 0.97f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(3.5.dp)
                        .background(Color(0x99000000))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressFraction.coerceIn(0.03f, 1f))
                            .height(3.5.dp)
                            .background(Brush.horizontalGradient(listOf(c.accent, c.badgeGold)))
                    )
                }
            }

            if (posterFocused) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(2.5.dp, c.focusRing.copy(alpha = 0.92f), posterShape)
                )
            }

            if (item.rating > 0.0) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(7.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(c.accent)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(10.dp)
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f", item.rating),
                        color = Color.White,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (isFavorite) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color(0xB30B0D11)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = "Favorite",
                        tint = c.accent,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = item.name,
            color = c.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Start,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
        )
    }
}

@Composable
fun LandscapeHighlightCard(
    item: MediaItemEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFocused: (() -> Unit)? = null
) {
    val c = LocalTiendaColors.current
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier
            .width(228.dp)
            .height(128.dp)
            .tvFocusable(
                shape = shape,
                focusScale = 1.03f,
                onFocused = onFocused,
                onClick = onClick
            )
            .clip(shape)
            .background(if (c.isDark) Color(0xFF0D0E12) else Color(0xFFCBD5E1))
    ) {
        val img = item.backdropUrl.ifBlank { item.logoUrl }
        if (img.isNotBlank()) {
            val ctx = LocalContext.current
            val cardReq = remember(img) {
                ImageRequest.Builder(ctx).data(img).size(480, 270).precision(Precision.INEXACT).build()
            }
            AsyncImage(
                model = cardReq,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color(0xCC0B0D11))
                    )
                )
        )
        Text(
            text = item.name,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        )
    }
}

/**
 * Clean, zen Continue Watching / Recently Watched card.
 * Hold OK (long-press) or press Menu on the Firestick remote to discreetly remove the item.
 */
@Composable
fun ContinueWatchingCard(
    entry: WatchHistoryEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFocused: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    removeLabel: String = "Remove",
    cancelLabel: String = "Cancel"
) {
    val c = LocalTiendaColors.current
    val shape = RoundedCornerShape(16.dp)
    var showRemoveMenu by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .width(224.dp)
            .height(124.dp)
            .tvFocusable(
                shape = shape,
                focusScale = 1.03f,
                onFocused = onFocused,
                onLongClick = if (onRemove != null) {
                    { showRemoveMenu = true }
                } else null,
                onClick = onClick
            )
            .clip(shape)
            .background(if (c.isDark) Color(0xFF0D0E12) else Color(0xFFCBD5E1))
    ) {
        if (entry.posterUrl.isNotBlank()) {
            val ctx = LocalContext.current
            val histReq = remember(entry.posterUrl) {
                ImageRequest.Builder(ctx).data(entry.posterUrl).size(480, 270).precision(Precision.INEXACT).build()
            }
            AsyncImage(
                model = histReq,
                contentDescription = entry.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0x22000000), Color(0xDD0B0D11))
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(9.dp)
                .size(28.dp)
                .clip(CircleShape)
                .background(c.accent),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(17.dp)
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(10.dp)
        ) {
            Text(
                text = entry.title,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (entry.subtitle.isNotBlank()) {
                Text(
                    text = entry.subtitle,
                    color = Color(0xCCFFFFFF),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (entry.progressFraction > 0f) {
                Spacer(modifier = Modifier.height(5.dp))
                LinearProgressIndicator(
                    progress = { entry.progressFraction },
                    color = c.accent,
                    trackColor = Color(0x55FFFFFF),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.5.dp)
                        .clip(RoundedCornerShape(2.dp))
                )
            }
        }
    }

    if (showRemoveMenu && onRemove != null) {
        val removeFocus = remember { FocusRequester() }
        val openedAtMs = remember { System.currentTimeMillis() }
        LaunchedEffect(Unit) {
            delay(180L)
            try {
                removeFocus.requestFocus()
            } catch (_: Exception) {
            }
        }
        Dialog(onDismissRequest = { showRemoveMenu = false }) {
            Column(
                modifier = Modifier
                    .width(360.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xF5050507))
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(18.dp))
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = entry.title,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassPillButton(
                        text = removeLabel,
                        icon = Icons.Rounded.Delete,
                        primary = true,
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(removeFocus),
                        onClick = {
                            if (System.currentTimeMillis() - openedAtMs > 450L) {
                                showRemoveMenu = false
                                onRemove()
                            }
                        }
                    )
                    GlassPillButton(
                        text = cancelLabel,
                        darkGlass = true,
                        onClick = {
                            if (System.currentTimeMillis() - openedAtMs > 450L) {
                                showRemoveMenu = false
                            }
                        }
                    )
                }
            }
        }
    }
}
