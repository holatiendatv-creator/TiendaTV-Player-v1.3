package com.tiendatv.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class ProfileAvatarPreset(
    val id: Int,
    val icon: ImageVector,
    val colors: List<Color>
)

val ProfileAvatarPresets: List<ProfileAvatarPreset> = listOf(
    ProfileAvatarPreset(0, Icons.Rounded.Person, listOf(Color(0xFFFF5A1F), Color(0xFFF5B041))),
    ProfileAvatarPreset(1, Icons.Rounded.RocketLaunch, listOf(Color(0xFF00A8E8), Color(0xFF3A86FF))),
    ProfileAvatarPreset(2, Icons.Rounded.SportsEsports, listOf(Color(0xFF9B5DE5), Color(0xFFF15BB5))),
    ProfileAvatarPreset(3, Icons.Rounded.SportsSoccer, listOf(Color(0xFF00B894), Color(0xFF00CEC9))),
    ProfileAvatarPreset(4, Icons.Rounded.Movie, listOf(Color(0xFFE63946), Color(0xFFFF9F1C))),
    ProfileAvatarPreset(5, Icons.Rounded.AutoAwesome, listOf(Color(0xFF4361EE), Color(0xFF7209B7))),
    ProfileAvatarPreset(6, Icons.Rounded.Pets, listOf(Color(0xFFFF9F1C), Color(0xFFFF5A1F))),
    ProfileAvatarPreset(7, Icons.Rounded.MusicNote, listOf(Color(0xFFEC4899), Color(0xFF8B5CF6))),
    ProfileAvatarPreset(8, Icons.Rounded.Star, listOf(Color(0xFFF59E0B), Color(0xFFEF4444))),
    ProfileAvatarPreset(9, Icons.Rounded.Face, listOf(Color(0xFF06B6D4), Color(0xFF3B82F6))),
    ProfileAvatarPreset(10, Icons.Rounded.Bolt, listOf(Color(0xFFEAB308), Color(0xFFF97316))),
    ProfileAvatarPreset(11, Icons.Rounded.Favorite, listOf(Color(0xFFF43F5E), Color(0xFFEC4899)))
)

fun resolveProfileAvatar(avatarId: Int?, fallbackSlot: Int): ProfileAvatarPreset {
    val idx = if (avatarId != null && avatarId in ProfileAvatarPresets.indices) {
        avatarId
    } else {
        fallbackSlot.coerceAtLeast(0) % ProfileAvatarPresets.size
    }
    return ProfileAvatarPresets[idx]
}

@Composable
fun ProfileAvatarBadge(
    avatarId: Int?,
    fallbackSlot: Int,
    size: Dp = 44.dp,
    iconSize: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    val preset = resolveProfileAvatar(avatarId, fallbackSlot)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(preset.colors)),
        contentAlignment = Alignment.Center
    ) {
        // Subtle Apple glossy sheen
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0x3DFFFFFF), Color.Transparent, Color(0x24000000))
                    )
                )
        )
        Icon(
            imageVector = preset.icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(iconSize)
        )
    }
}
