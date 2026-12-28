package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.MockGameData
import com.example.model.Player
import com.example.model.RoomConfig
import com.example.ui.components.PlayerAvatar
import com.example.ui.components.StatusPill
import com.example.ui.components.UnoPrimaryButton
import com.example.ui.components.UnoSecondaryButton
import com.example.ui.components.UnoTopBar
import com.example.ui.theme.NavyBackground
import com.example.ui.theme.NavyStroke
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceHigh
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UnoBlue
import com.example.ui.theme.UnoGold
import com.example.ui.theme.UnoGreen
import com.example.ui.theme.UnoMobileTheme
import com.example.ui.theme.UnoRed
import com.example.ui.theme.UnoRedDeep
import com.example.ui.theme.UnoYellow
import kotlinx.coroutines.launch

@Composable
fun LobbyScreen(
    roomConfig: RoomConfig,
    players: List<Player>,
    canStartGame: Boolean,
    onToggleReady: () -> Unit,
    onAddDemoPlayer: () -> Unit,
    onRemoveDemoPlayer: () -> Unit,
    onStartGame: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    isRemoteMode: Boolean = false,
    isLocalHost: Boolean = true,
    isActionInFlight: Boolean = false,
    connectionState: com.example.network.ConnectionState = com.example.network.ConnectionState.Disconnected,
    phase: com.example.network.mapper.RoomPhase = com.example.network.mapper.RoomPhase.LOBBY,
    targetScore: Int = 0,
    lastError: String? = null,
    sessionTerminatedReason: com.example.network.DisconnectReason? = null,
    onMaxPlayersChange: (Int) -> Unit = {},
    onTurnTimerChange: (Int) -> Unit = {},
    onTargetScoreChange: (Int) -> Unit = {},
    onKickPlayer: (String) -> Unit = {},
    onRetryConnect: () -> Unit = {},
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val localPlayer = players.firstOrNull { it.isLocalPlayer }
    val copiedTemplate = stringResource(R.string.lobby_copied_feedback, roomConfig.roomCode)
    val shareText = stringResource(R.string.lobby_share_text, roomConfig.roomCode)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NavyBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("lobby_screen"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
        ) {
            UnoTopBar(
                title = stringResource(R.string.lobby_title),
                onBackClick = onBackClick,
                trailing = {
                    StatusPill(
                        text = if (roomConfig.turnTimerSeconds == 0) {
                            stringResource(R.string.create_room_timer_off)
                        } else {
                            "${roomConfig.turnTimerSeconds}s"
                        },
                        containerColor = NavySurfaceHigh,
                        contentColor = UnoYellow,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                },
            )

            if (isRemoteMode) {
                com.example.ui.components.ConnectionStatusBanner(
                    connectionState = connectionState,
                    errorMessage = lastError,
                    terminatedReason = sessionTerminatedReason,
                    showWhenConnected = true,
                    onRetry = onRetryConnect,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }

            // Room Code Banner with Copy & Share
            Surface(
                color = NavySurface,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
                    .border(1.2.dp, NavyStroke, RoundedCornerShape(22.dp)),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isRemoteMode) roomConfig.roomCode else roomConfig.roomName,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (isRemoteMode) {
                                    val targetLabel = if (targetScore == 0) stringResource(R.string.create_room_score_single) else "$targetScore"
                                    val timerLabel = if (roomConfig.turnTimerSeconds == 0) stringResource(R.string.create_room_timer_off) else "${roomConfig.turnTimerSeconds}s"
                                    stringResource(R.string.lobby_remote_settings_summary, targetLabel, timerLabel)
                                } else {
                                    stringResource(R.string.lobby_mock_note)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                            )
                        }
                        if (!isRemoteMode && roomConfig.stackDrawCards) {
                            StatusPill(
                                text = "STACK +2/+4",
                                containerColor = UnoRed.copy(alpha = 0.2f),
                                contentColor = UnoRed,
                            )
                        } else if (isRemoteMode && phase == com.example.network.mapper.RoomPhase.STARTING) {
                            StatusPill(
                                text = stringResource(R.string.lobby_starting),
                                containerColor = UnoGreen.copy(alpha = 0.2f),
                                contentColor = UnoGreen,
                            )
                        }
                    }
                    if (isRemoteMode && isLocalHost) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.lobby_host_settings_note),
                                style = MaterialTheme.typography.labelSmall,
                                color = UnoGold,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(
                                    onClick = {
                                        val next = when (roomConfig.turnTimerSeconds) {
                                            0 -> 15
                                            15 -> 30
                                            30 -> 45
                                            45 -> 60
                                            else -> 0
                                        }
                                        onTurnTimerChange(next)
                                    },
                                    enabled = !isActionInFlight,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("lobby_cycle_timer_button"),
                                ) {
                                    Text(
                                        text = if (roomConfig.turnTimerSeconds == 0) "Timer: Off" else "Timer: ${roomConfig.turnTimerSeconds}s",
                                        color = UnoYellow,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        val next = when (targetScore) {
                                            0 -> 100
                                            100 -> 200
                                            200 -> 500
                                            else -> 0
                                        }
                                        onTargetScoreChange(next)
                                    },
                                    enabled = !isActionInFlight,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("lobby_cycle_target_button"),
                                ) {
                                    Text(
                                        text = if (targetScore == 0) "Score: 1 Rd" else "Score: $targetScore",
                                        color = UnoGreen,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(NavySurfaceHigh, RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.lobby_room_code_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                            )
                            Text(
                                text = roomConfig.roomCode,
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 26.sp,
                                letterSpacing = 4.sp,
                                color = UnoGold,
                                modifier = Modifier.testTag("lobby_room_code_text"),
                            )
                        }
                        TextButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(ClipData.newPlainText("UNO Room Code", roomConfig.roomCode))
                                scope.launch { snackbarHostState.showSnackbar(copiedTemplate) }
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("lobby_copy_code_button"),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = UnoBlue, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.lobby_copy_code), color = UnoBlue, fontWeight = FontWeight.Bold)
                        }
                        TextButton(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Room Code"))
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("lobby_share_button"),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, tint = UnoGreen, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.lobby_share_invite), color = UnoGreen, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Players header + demo seat buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.lobby_players_header, players.size, roomConfig.maxPlayers),
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                if (!isRemoteMode) {
                    TextButton(
                        onClick = onRemoveDemoPlayer,
                        enabled = players.size > 1,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("lobby_remove_seat_button"),
                    ) {
                        Text(stringResource(R.string.lobby_remove_demo_player), color = TextSecondary, style = MaterialTheme.typography.labelLarge)
                    }
                }
                if (!isRemoteMode || isLocalHost) {
                    TextButton(
                        onClick = onAddDemoPlayer,
                        enabled = players.size < roomConfig.maxPlayers && !isActionInFlight,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("lobby_add_seat_button"),
                    ) {
                        Text(
                            text = stringResource(if (isRemoteMode) R.string.lobby_add_bot else R.string.lobby_add_demo_player),
                            color = UnoYellow,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }

            // 2–8 Player Slots Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(roomConfig.maxPlayers) { slotIndex ->
                    val player = players.getOrNull(slotIndex)
                    if (player != null) {
                        LobbyPlayerSlotCard(
                            player = player,
                            canKick = isRemoteMode && isLocalHost && !player.isLocalPlayer && !isActionInFlight,
                            onKick = { onKickPlayer(player.id) },
                        )
                    } else {
                        EmptyLobbySlotCard(seatNumber = slotIndex + 1)
                    }
                }
            }

            // Bottom action bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!isRemoteMode || !isLocalHost) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val isReady = localPlayer?.isReady == true
                        UnoSecondaryButton(
                            text = if (isReady) stringResource(R.string.lobby_toggle_ready_off) else stringResource(R.string.lobby_toggle_ready_on),
                            onClick = onToggleReady,
                            enabled = !isActionInFlight && phase == com.example.network.mapper.RoomPhase.LOBBY,
                            icon = Icons.Rounded.CheckCircle,
                            borderColor = if (isReady) UnoGreen else NavyStroke,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("lobby_ready_button"),
                        )
                    }
                }
                val startButtonLabel = when {
                    isRemoteMode && phase == com.example.network.mapper.RoomPhase.STARTING ->
                        stringResource(R.string.lobby_starting)
                    isRemoteMode && !isLocalHost ->
                        stringResource(R.string.lobby_waiting_for_host)
                    canStartGame ->
                        stringResource(R.string.lobby_start_game)
                    isRemoteMode ->
                        stringResource(R.string.lobby_waiting_all_ready)
                    else ->
                        stringResource(R.string.lobby_need_more_players)
                }
                UnoPrimaryButton(
                    text = startButtonLabel,
                    onClick = onStartGame,
                    enabled = canStartGame && !isActionInFlight,
                    icon = Icons.Rounded.PlayArrow,
                    accentStart = UnoRed,
                    accentEnd = UnoRedDeep,
                    modifier = Modifier.testTag("lobby_start_game_button"),
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 120.dp),
        )
    }
}

@Composable
private fun LobbyPlayerSlotCard(
    player: Player,
    canKick: Boolean = false,
    onKick: () -> Unit = {},
) {
    Surface(
        color = NavySurface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 104.dp)
            .border(
                width = if (player.isLocalPlayer) 1.6.dp else 1.dp,
                color = if (player.isLocalPlayer) UnoBlue else NavyStroke,
                shape = RoundedCornerShape(18.dp),
            ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PlayerAvatar(
                    color = player.avatarColor,
                    icon = player.avatarIcon,
                    contentDescription = player.name,
                    size = 40.dp,
                    isHost = player.isHost,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (player.isLocalPlayer) "${player.name} (You)" else player.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "LVL ${player.level}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (player.isHost) {
                    StatusPill(
                        text = stringResource(R.string.lobby_host_badge),
                        containerColor = UnoGold.copy(alpha = 0.2f),
                        contentColor = UnoGold,
                    )
                }
                StatusPill(
                    text = if (player.isReady) stringResource(R.string.lobby_ready) else stringResource(R.string.lobby_not_ready),
                    containerColor = if (player.isReady) UnoGreen.copy(alpha = 0.2f) else NavySurfaceHigh,
                    contentColor = if (player.isReady) UnoGreen else TextSecondary,
                )
            }
            if (canKick) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = onKick,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("lobby_kick_${player.id}"),
                    ) {
                        Text(
                            text = stringResource(R.string.lobby_kick_player),
                            color = UnoRed,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyLobbySlotCard(seatNumber: Int) {
    Surface(
        color = NavySurface.copy(alpha = 0.45f),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 104.dp)
            .border(1.dp, NavyStroke.copy(alpha = 0.55f), RoundedCornerShape(18.dp)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PersonAdd,
                contentDescription = null,
                tint = TextMuted,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${stringResource(R.string.lobby_empty_slot)} #$seatNumber",
                style = MaterialTheme.typography.labelMedium,
                color = TextMuted,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LobbyScreenPreview() {
    UnoMobileTheme {
        LobbyScreen(
            roomConfig = RoomConfig(maxPlayers = 6),
            players = MockGameData.defaultLobbyPlayers,
            canStartGame = true,
            onToggleReady = {},
            onAddDemoPlayer = {},
            onRemoveDemoPlayer = {},
            onStartGame = {},
            onBackClick = {},
        )
    }
}
