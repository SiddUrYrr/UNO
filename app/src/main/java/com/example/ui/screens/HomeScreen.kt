package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.MockGameData
import com.example.model.CardColor
import com.example.model.CardValue
import com.example.model.UnoCard
import com.example.ui.components.PhaseBadge
import com.example.ui.components.PlayerAvatar
import com.example.ui.components.StatusPill
import com.example.ui.components.UnoCardView
import com.example.ui.components.UnoColorStrip
import com.example.ui.theme.NavyBackground
import com.example.ui.theme.NavyStroke
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceHigh
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.RubikFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UnoBlue
import com.example.ui.theme.UnoGold
import com.example.ui.theme.UnoGreen
import com.example.ui.theme.UnoGreenDeep
import com.example.ui.theme.UnoMobileTheme
import com.example.ui.theme.UnoRed
import com.example.ui.theme.UnoRedDeep
import com.example.ui.theme.UnoYellow

@Composable
fun HomeScreen(
    playerName: String,
    avatarIndex: Int,
    onPlayOnline: () -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoom: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDemoTable: () -> Unit,
    modifier: Modifier = Modifier,
    isRemoteMode: Boolean = false,
    connectionState: com.example.network.ConnectionState = com.example.network.ConnectionState.Disconnected,
    savedRoomCode: String? = null,
    onResumeRoom: () -> Unit = {},
    onRetryConnect: () -> Unit = {},
) {
    var showBotsPlaceholder by remember { mutableStateOf(false) }
    val (avatarColor, avatarIcon) = MockGameData.avatarPalette.getOrElse(avatarIndex) {
        MockGameData.avatarPalette.first()
    }
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_home_hero_bg_1798389236945)
    } else {
        null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NavyBackground)
            .testTag("home_screen"),
    ) {
        AsyncImage(
            model = R.drawable.img_home_hero_bg_1798389236945,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(NavyVoid.copy(alpha = 0.25f), NavyBackground),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            // Top profile & settings row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(NavySurface.copy(alpha = 0.85f))
                        .border(1.dp, NavyStroke, RoundedCornerShape(50))
                        .clickable(onClick = onOpenSettings)
                        .padding(start = 6.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayerAvatar(
                        color = avatarColor,
                        icon = avatarIcon,
                        contentDescription = playerName,
                        size = 34.dp,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = playerName.ifBlank { "Player" },
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                        )
                        Text(
                            text = if (isRemoteMode) "REMOTE PROFILE" else "LVL 12 · MOCK PROFILE",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isRemoteMode) UnoGreen else UnoGold,
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("home_settings_icon_button"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(NavySurface.copy(alpha = 0.88f), CircleShape)
                            .border(1.dp, NavyStroke, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.home_settings),
                            tint = TextPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Hero brand lockup card
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    PhaseBadge(
                        text = stringResource(if (isRemoteMode) R.string.badge_remote_mode else R.string.badge_mock_mode),
                        accentColor = if (isRemoteMode) UnoGreen else UnoYellow,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "UNO",
                        fontFamily = RubikFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 46.sp,
                        letterSpacing = 2.sp,
                        color = TextPrimary,
                    )
                    Text(
                        text = "MOBILE ARENA",
                        style = MaterialTheme.typography.labelLarge,
                        letterSpacing = 3.sp,
                        color = UnoGold,
                        modifier = Modifier.offset(y = (-6).dp),
                    )
                    UnoColorStrip()
                }
                Box(
                    modifier = Modifier
                        .width(136.dp)
                        .height(126.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    UnoCardView(
                        card = UnoCard("h_red", CardColor.RED, CardValue.SKIP),
                        width = 62.dp,
                        height = 92.dp,
                        rotationDegrees = -18f,
                        modifier = Modifier.offset(x = (-28).dp, y = 8.dp),
                    )
                    UnoCardView(
                        card = UnoCard("h_yellow", CardColor.YELLOW, CardValue.DRAW_TWO),
                        width = 64.dp,
                        height = 96.dp,
                        rotationDegrees = 14f,
                        modifier = Modifier.offset(x = 24.dp, y = 2.dp),
                    )
                    UnoCardView(
                        card = UnoCard("h_green", CardColor.GREEN, CardValue.SEVEN),
                        width = 62.dp,
                        height = 92.dp,
                        rotationDegrees = -2f,
                        isPlayable = true,
                        modifier = Modifier.offset(x = 0.dp, y = (-6).dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (isRemoteMode) {
                com.example.ui.components.ConnectionStatusBanner(
                    connectionState = connectionState,
                    showWhenConnected = true,
                    onRetry = onRetryConnect,
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (!savedRoomCode.isNullOrBlank()) {
                    HomeListCard(
                        title = stringResource(R.string.home_resume_room, savedRoomCode),
                        subtitle = stringResource(R.string.home_resume_room_sub),
                        icon = Icons.Rounded.MeetingRoom,
                        accent = UnoGreen,
                        badgeText = savedRoomCode,
                        tag = "home_resume_room_button",
                        onClick = onResumeRoom,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // Primary CTA: Play Online
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 96.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(listOf(UnoRed, UnoRedDeep)),
                    )
                    .border(1.5.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(24.dp))
                    .testTag("home_play_online_button")
                    .clickable(onClick = onPlayOnline),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.home_play_online),
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                        )
                        Text(
                            text = stringResource(
                                if (isRemoteMode) R.string.home_play_online_remote_sub else R.string.home_play_online_sub,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Secondary row: Create Room & Join Room
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HomeActionTile(
                    title = stringResource(R.string.home_create_room),
                    subtitle = stringResource(R.string.home_create_room_sub),
                    icon = Icons.Rounded.AddCircle,
                    accent = UnoBlue,
                    tag = "home_create_room_button",
                    onClick = onCreateRoom,
                    modifier = Modifier.weight(1f),
                )
                HomeActionTile(
                    title = stringResource(R.string.home_join_room),
                    subtitle = stringResource(R.string.home_join_room_sub),
                    icon = Icons.Rounded.MeetingRoom,
                    accent = UnoGreen,
                    tag = "home_join_room_button",
                    onClick = onJoinRoom,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Play with Bots (placeholder only)
            HomeListCard(
                title = stringResource(R.string.home_play_bots),
                subtitle = stringResource(R.string.home_play_bots_sub),
                icon = Icons.Rounded.SmartToy,
                accent = UnoYellow,
                badgeText = "SOON",
                tag = "home_bots_button",
                onClick = { showBotsPlaceholder = true },
            )

            if (!isRemoteMode) {
                Spacer(modifier = Modifier.height(10.dp))

                // Direct Demo Table preview shortcut (mock mode only)
                HomeListCard(
                    title = stringResource(R.string.home_preview_table),
                    subtitle = "Jump straight into the interactive UNO table UI",
                    icon = Icons.Rounded.PlayArrow,
                    accent = UnoGreenDeep,
                    badgeText = "UI",
                    tag = "home_demo_table_button",
                    onClick = onOpenDemoTable,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            HomeListCard(
                title = stringResource(R.string.home_settings),
                subtitle = "Audio, table felt, hand layout & player profile",
                icon = Icons.Rounded.Settings,
                accent = NavyStroke,
                badgeText = null,
                tag = "home_settings_button",
                onClick = onOpenSettings,
            )

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showBotsPlaceholder) {
        AlertDialog(
            onDismissRequest = { showBotsPlaceholder = false },
            containerColor = NavySurface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = {
                Text(
                    text = stringResource(R.string.home_bots_dialog_title),
                    style = MaterialTheme.typography.headlineMedium,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.home_bots_dialog_body),
                    style = MaterialTheme.typography.bodyLarge,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showBotsPlaceholder = false
                    onOpenDemoTable()
                }) {
                    Text("Open Table", color = UnoYellow, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBotsPlaceholder = false }) {
                    Text(stringResource(R.string.action_close), color = TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun HomeActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = NavySurface,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .heightIn(min = 126.dp)
            .border(1.2.dp, NavyStroke, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .testTag(tag)
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(accent.copy(alpha = 0.18f), RoundedCornerShape(13.dp))
                    .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
        }
    }
}

@Composable
private fun HomeListCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    badgeText: String?,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        color = NavySurface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .border(1.dp, NavyStroke, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .testTag(tag)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(accent.copy(alpha = 0.2f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (accent == NavyStroke) TextPrimary else accent,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
            if (badgeText != null) {
                StatusPill(
                    text = badgeText,
                    containerColor = NavySurfaceHigh,
                    contentColor = UnoYellow,
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = TextSecondary,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    UnoMobileTheme {
        HomeScreen(
            playerName = "Aarav",
            avatarIndex = 0,
            onPlayOnline = {},
            onCreateRoom = {},
            onJoinRoom = {},
            onOpenSettings = {},
            onOpenDemoTable = {},
        )
    }
}
