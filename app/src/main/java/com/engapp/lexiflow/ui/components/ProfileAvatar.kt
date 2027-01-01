package com.engapp.lexiflow.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.engapp.lexiflow.data.local.ProfileCatalog
import com.engapp.lexiflow.data.local.UserProfile

fun profileAvatarIcon(avatarId: String): ImageVector? = when (avatarId) {
    "school" -> Icons.Default.School
    "rocket" -> Icons.Default.RocketLaunch
    "star" -> Icons.Default.Star
    "explore" -> Icons.Default.Explore
    "menu_book" -> Icons.AutoMirrored.Filled.MenuBook
    "bolt" -> Icons.Default.Bolt
    "auto_awesome" -> Icons.Default.AutoAwesome
    else -> null
}

@Composable
fun ProfileAvatar(
    profile: UserProfile,
    sizeDp: Int = 52,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val palette = ProfileCatalog.paletteByKey(profile.avatarColorKey)
    val icon = profileAvatarIcon(profile.avatarId)
    val a11yLabel = profile.displayName.ifBlank { com.engapp.lexiflow.ui.i18n.tr("Profil", "Profile") }
    val circleContent: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(Color(palette.startHex), Color(palette.endHex))
                    )
                )
                .border(1.5.dp, Color.White.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size((sizeDp * 0.52f).dp)
                )
            } else {
                val baseDensity = LocalDensity.current
                val cappedDensity = remember(baseDensity) {
                    Density(density = baseDensity.density, fontScale = baseDensity.fontScale.coerceAtMost(1.1f))
                }
                CompositionLocalProvider(LocalDensity provides cappedDensity) {
                    Text(
                        text = ProfileCatalog.monogramFor(profile.displayName),
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = (sizeDp * 0.36f).sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
    if (onClick != null) {
        Box(
            modifier = modifier
                .size(maxOf(sizeDp, 44).dp)
                .clip(CircleShape)
                .clickable(onClick = onClick)
                .semantics { contentDescription = a11yLabel },
            contentAlignment = Alignment.Center
        ) {
            circleContent()
        }
    } else {
        Box(
            modifier = modifier.semantics { contentDescription = a11yLabel },
            contentAlignment = Alignment.Center
        ) {
            circleContent()
        }
    }
}
