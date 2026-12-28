package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.NavyStroke
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.NavySurfaceHigh
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UnoBlue
import com.example.ui.theme.UnoBlueDeep
import com.example.ui.theme.UnoGreen
import com.example.ui.theme.UnoRed
import com.example.ui.theme.UnoYellow

@Composable
fun UnoTopBar(
    title: String,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBackClick,
            modifier = Modifier.testTag("top_bar_back_button"),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(NavySurfaceHigh, CircleShape)
                    .border(1.dp, NavyStroke, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = TextPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
fun UnoPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    accentStart: Color = UnoBlue,
    accentEnd: Color = UnoBlueDeep,
    contentColor: Color = TextPrimary,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = NavySurfaceElevated,
            contentColor = contentColor,
            disabledContentColor = TextSecondary.copy(alpha = 0.55f),
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier
            .heightIn(min = 54.dp)
            .fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .background(
                    brush = if (enabled) {
                        Brush.horizontalGradient(listOf(accentStart, accentEnd))
                    } else {
                        Brush.horizontalGradient(listOf(NavySurfaceElevated, NavySurfaceElevated))
                    },
                    shape = RoundedCornerShape(16.dp),
                )
                .padding(horizontal = 20.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

@Composable
fun UnoSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    borderColor: Color = NavyStroke,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.2.dp,
            if (enabled) borderColor else NavyStroke.copy(alpha = 0.45f),
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = NavySurfaceHigh.copy(alpha = 0.85f),
            contentColor = TextPrimary,
            disabledContainerColor = NavySurfaceElevated.copy(alpha = 0.55f),
            disabledContentColor = TextSecondary.copy(alpha = 0.5f),
        ),
        modifier = modifier
            .heightIn(min = 50.dp)
            .fillMaxWidth(),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
        )
    }
}

@Composable
fun UnoColorStrip(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(UnoRed, UnoYellow, UnoGreen, UnoBlue).forEach { color ->
            Box(
                modifier = Modifier
                    .size(width = 16.dp, height = 4.dp)
                    .background(color, RoundedCornerShape(2.dp)),
            )
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(50),
        modifier = modifier,
    ) {
        Text(
            text = text,
            fontFamily = SpaceGroteskFontFamily,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun PhaseBadge(
    modifier: Modifier = Modifier,
    text: String = stringResource(R.string.phase_one_badge),
    accentColor: Color = UnoYellow,
) {
    StatusPill(
        text = text,
        containerColor = NavyVoid.copy(alpha = 0.7f),
        contentColor = accentColor,
        modifier = modifier.border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(50)),
    )
}

@Composable
fun ConnectionStatusBanner(
    connectionState: com.example.network.ConnectionState,
    modifier: Modifier = Modifier,
    errorMessage: String? = null,
    terminatedReason: com.example.network.DisconnectReason? = null,
    showWhenConnected: Boolean = false,
    onRetry: (() -> Unit)? = null,
) {
    val label: String
    val accent: Color
    var allowRetry = false
    when {
        terminatedReason == com.example.network.DisconnectReason.KICKED ||
            connectionState == com.example.network.ConnectionState.Terminated(com.example.network.DisconnectReason.KICKED) -> {
            label = stringResource(R.string.conn_kicked)
            accent = UnoRed
        }
        terminatedReason == com.example.network.DisconnectReason.REPLACED_ELSEWHERE ||
            connectionState == com.example.network.ConnectionState.Terminated(com.example.network.DisconnectReason.REPLACED_ELSEWHERE) -> {
            label = stringResource(R.string.conn_replaced)
            accent = UnoRed
        }
        !errorMessage.isNullOrBlank() -> {
            label = errorMessage
            accent = UnoRed
            allowRetry = connectionState is com.example.network.ConnectionState.Disconnected ||
                connectionState is com.example.network.ConnectionState.Terminated
        }
        connectionState is com.example.network.ConnectionState.Connecting -> {
            label = stringResource(R.string.conn_connecting)
            accent = UnoYellow
        }
        connectionState is com.example.network.ConnectionState.Reconnecting -> {
            label = stringResource(R.string.conn_reconnecting, connectionState.attempt)
            accent = UnoYellow
        }
        connectionState is com.example.network.ConnectionState.Disconnected -> {
            label = stringResource(R.string.conn_disconnected)
            accent = TextSecondary
            allowRetry = true
        }
        connectionState is com.example.network.ConnectionState.Terminated -> {
            label = stringResource(R.string.conn_disconnected)
            accent = UnoRed
            allowRetry = true
        }
        connectionState is com.example.network.ConnectionState.Connected && showWhenConnected -> {
            label = stringResource(R.string.conn_connected)
            accent = UnoGreen
        }
        else -> return
    }

    Surface(
        color = accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .testTag("connection_status_banner"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(accent, CircleShape),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (allowRetry && onRetry != null) {
                androidx.compose.material3.TextButton(
                    onClick = onRetry,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("connection_retry_button"),
                ) {
                    Text(
                        text = stringResource(R.string.conn_retry),
                        color = UnoYellow,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
