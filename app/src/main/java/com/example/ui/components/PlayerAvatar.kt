package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.AvatarBadgeIcon
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.UnoGold

fun AvatarBadgeIcon.toVector(): ImageVector = when (this) {
    AvatarBadgeIcon.BOLT -> Icons.Rounded.Bolt
    AvatarBadgeIcon.STAR -> Icons.Rounded.Star
    AvatarBadgeIcon.CROWN -> Icons.Rounded.AutoAwesome
    AvatarBadgeIcon.FLAME -> Icons.Rounded.LocalFireDepartment
    AvatarBadgeIcon.SHIELD -> Icons.Rounded.Shield
    AvatarBadgeIcon.DIAMOND -> Icons.Rounded.Diamond
    AvatarBadgeIcon.ROCKET -> Icons.Rounded.RocketLaunch
    AvatarBadgeIcon.MOON -> Icons.Rounded.DarkMode
}

@Composable
fun PlayerAvatar(
    color: Color,
    icon: AvatarBadgeIcon,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    isActiveTurn: Boolean = false,
    isHost: Boolean = false,
) {
    val pulseTransition = rememberInfiniteTransition(label = "avatar_turn_pulse")
    val ringAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(750),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "ring_alpha",
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(size)
                .border(
                    width = if (isActiveTurn) 3.dp else 1.5.dp,
                    color = if (isActiveTurn) UnoGold.copy(alpha = ringAlpha) else Color.White.copy(alpha = 0.35f),
                    shape = CircleShape,
                )
                .padding(2.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(color, color.copy(alpha = 0.65f)),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon.toVector(),
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(size * 0.52f),
            )
        }

        if (isHost) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 3.dp, y = (-3).dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(UnoGold)
                    .border(1.5.dp, NavyVoid, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "Room Host",
                    tint = NavyVoid,
                    modifier = Modifier.size(11.dp),
                )
            }
        }
    }
}
