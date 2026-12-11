package com.tiendatv.player.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.tiendatv.player.data.local.MediaItemEntity
import com.tiendatv.player.data.network.MovieDetails
import com.tiendatv.player.ui.components.GlassPillButton
import com.tiendatv.player.ui.i18n.AppStrings
import com.tiendatv.player.ui.theme.LocalTiendaColors
import kotlinx.coroutines.delay
import java.net.URLEncoder
import java.util.Locale

/**
 * Full-bleed cinematic Movie Detail screen (TiviMate-inspired):
 * Poster grid drops out of view so the widescreen backdrop fills 100% of the TV screen
 * with title, year, duration, genre, rating, cast, director, synopsis, and Play / Trailer / My List pills.
 */
@Composable
fun MovieDetailScreen(
    movie: MediaItemEntity,
    details: MovieDetails?,
    savedPositionMs: Long,
    savedDurationMs: Long,
    isFavorite: Boolean,
    strings: AppStrings,
    onPlay: (startOver: Boolean) -> Unit,
    onToggleFavorite: () -> Unit,
    onBack: () -> Unit
) {
    val c = LocalTiendaColors.current
    val context = LocalContext.current
    BackHandler(onBack = onBack)

    val playFocus = remember { FocusRequester() }
    LaunchedEffect(movie.uid) {
        delay(90L)
        try {
            playFocus.requestFocus()
        } catch (_: Exception) {
        }
    }

    val backdropUrl = remember(details, movie) {
        listOf(details?.backdropUrl, details?.coverUrl, movie.backdropUrl, movie.logoUrl)
            .firstOrNull { !it.isNullOrBlank() }
            .orEmpty()
    }
    val title = remember(details, movie) {
        details?.title?.ifBlank { movie.name } ?: movie.name
    }
    val year = remember(details, movie) {
        val raw = details?.releaseDate?.ifBlank { movie.year } ?: movie.year
        raw.take(4).takeIf { it.length == 4 && it.all(Char::isDigit) }.orEmpty()
    }
    val duration = remember(details) {
        formatMovieDuration(details?.duration.orEmpty())
    }
    val genre = remember(details) { details?.genre?.trim().orEmpty() }
    val cast = remember(details) { details?.cast?.trim().orEmpty() }
    val director = remember(details) { details?.director?.trim().orEmpty() }
    val plot = remember(details, movie) {
        details?.plot?.ifBlank { movie.plot } ?: movie.plot
    }
    val ratingText = remember(details, movie) {
        val fromDetails = details?.rating?.replace(",", ".")?.toDoubleOrNull()
        val raw = when {
            fromDetails != null && fromDetails > 0.0 -> fromDetails
            movie.rating > 0.0 -> movie.rating
            else -> 0.0
        }
        if (raw > 0.0) String.format(Locale.US, "%.1f", raw) else ""
    }
    val youtubeTrailer = remember(details) { details?.youtubeTrailer?.trim().orEmpty() }
    val hasResume = savedPositionMs > 15_000L
    val progressFraction = if (hasResume && savedDurationMs > 0L) {
        (savedPositionMs.toFloat() / savedDurationMs.toFloat()).coerceIn(0.02f, 0.98f)
    } else 0f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF05070D))
    ) {
        // Full-bleed cinematic backdrop
        if (backdropUrl.isNotBlank()) {
            Crossfade(
                targetState = backdropUrl,
                animationSpec = tween(550),
                label = "movieDetailBackdrop",
                modifier = Modifier.fillMaxSize()
            ) { url ->
                val bgReq = remember(url) {
                    ImageRequest.Builder(context).data(url).size(960, 540).precision(Precision.INEXACT).build()
                }
                AsyncImage(
                    model = bgReq,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Left-to-right cinema scrim so metadata is razor-sharp while backdrop shines on the right
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color(0xF505070D),
                        0.42f to Color(0xD905070D),
                        0.68f to Color(0x6605070D),
                        1.0f to Color(0x1F05070D)
                    )
                )
        )
        // Bottom-to-top cinema vignette for crisp action buttons
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0x4D05070D),
                        0.45f to Color(0x1A05070D),
                        0.76f to Color(0xCC05070D),
                        1.0f to Color(0xFA05070D)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 44.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: Back pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassPillButton(
                    text = strings.back,
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    darkGlass = true,
                    onClick = onBack,
                    horizontalPadding = 16.dp,
                    verticalPadding = 9.dp
                )
            }

            // Center-left metadata block + bottom action row
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(0.58f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 34.sp,
                        lineHeight = 40.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Year • Duration • Genre • Rating row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val metaParts = buildList {
                            if (year.isNotBlank()) add(year)
                            if (duration.isNotBlank()) add(duration)
                            if (genre.isNotBlank()) add(genre)
                        }
                        if (metaParts.isNotEmpty()) {
                            Text(
                                text = metaParts.joinToString("  •  "),
                                color = Color(0xD9FFFFFF),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                        if (ratingText.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0x33FFB020))
                                    .border(1.dp, Color(0x66FFB020), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = Color(0xFFFFB020),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = ratingText,
                                    color = Color(0xFFFFE4A3),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Cast & Director lines
                    if (cast.isNotBlank() || director.isNotBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            if (cast.isNotBlank()) {
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(SpanStyle(color = Color(0x99FFFFFF), fontWeight = FontWeight.SemiBold)) {
                                            append("${strings.castLabel}:  ")
                                        }
                                        withStyle(SpanStyle(color = Color(0xE6FFFFFF), fontWeight = FontWeight.Normal)) {
                                            append(cast)
                                        }
                                    },
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (director.isNotBlank()) {
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(SpanStyle(color = Color(0x99FFFFFF), fontWeight = FontWeight.SemiBold)) {
                                            append("${strings.directorLabel}:  ")
                                        }
                                        withStyle(SpanStyle(color = Color(0xE6FFFFFF), fontWeight = FontWeight.Normal)) {
                                            append(director)
                                        }
                                    },
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Plot synopsis
                    if (plot.isNotBlank()) {
                        Text(
                            text = plot,
                            color = Color(0xD6FFFFFF),
                            fontSize = 14.5.sp,
                            lineHeight = 21.sp,
                            maxLines = 5,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Subtle watch progress bar if partially watched
                    if (progressFraction > 0f) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            LinearProgressIndicator(
                                progress = { progressFraction },
                                color = c.accent,
                                trackColor = Color(0x40FFFFFF),
                                modifier = Modifier
                                    .width(180.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                            )
                            Text(
                                text = "${(progressFraction * 100).toInt()}%",
                                color = Color(0xB3FFFFFF),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Action pills row: Play/Resume, Start Over (if resumed), Trailer, Add to My List
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassPillButton(
                        text = if (hasResume) strings.resumeEpisode else strings.playNow,
                        icon = Icons.Rounded.PlayArrow,
                        primary = true,
                        modifier = Modifier.focusRequester(playFocus),
                        onClick = { onPlay(false) },
                        horizontalPadding = 24.dp,
                        verticalPadding = 12.dp
                    )

                    if (hasResume) {
                        GlassPillButton(
                            text = strings.startOver,
                            icon = Icons.Rounded.RestartAlt,
                            darkGlass = true,
                            onClick = { onPlay(true) },
                            horizontalPadding = 18.dp,
                            verticalPadding = 12.dp
                        )
                    }

                    GlassPillButton(
                        text = strings.trailerLabel,
                        icon = Icons.Rounded.Movie,
                        darkGlass = true,
                        onClick = {
                            openYoutubeTrailer(context, youtubeTrailer, title, year)
                        },
                        horizontalPadding = 20.dp,
                        verticalPadding = 12.dp
                    )

                    GlassPillButton(
                        text = if (isFavorite) strings.inMyList else strings.addToMyList,
                        icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        darkGlass = true,
                        onClick = onToggleFavorite,
                        horizontalPadding = 20.dp,
                        verticalPadding = 12.dp
                    )
                }
            }
        }
    }
}

internal fun openYoutubeTrailer(
    context: android.content.Context,
    youtubeIdOrUrl: String,
    title: String,
    year: String
) {
    val clean = youtubeIdOrUrl.trim()
    val url = when {
        clean.startsWith("http://", ignoreCase = true) || clean.startsWith("https://", ignoreCase = true) -> clean
        clean.isNotBlank() -> "https://www.youtube.com/watch?v=$clean"
        else -> {
            val q = URLEncoder.encode("$title $year official trailer".trim(), "UTF-8")
            "https://www.youtube.com/results?search_query=$q"
        }
    }
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "YouTube app not available on this device", Toast.LENGTH_SHORT).show()
    }
}

private fun formatMovieDuration(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return ""
    // Convert "01:35:00" or "01:35" into clean "1h 35m"
    val parts = trimmed.split(":")
    if (parts.size >= 2) {
        val h = parts[0].toIntOrNull()
        val m = parts[1].toIntOrNull()
        if (h != null && m != null) {
            return when {
                h > 0 && m > 0 -> "${h}h ${m}m"
                h > 0 -> "${h}h"
                m > 0 -> "${m}m"
                else -> ""
            }
        }
    }
    return trimmed
}
