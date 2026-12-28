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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.RoomConfig
import com.example.ui.components.UnoPrimaryButton
import com.example.ui.components.UnoTopBar
import com.example.ui.theme.NavyBackground
import com.example.ui.theme.NavyStroke
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceHigh
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UnoBlue
import com.example.ui.theme.UnoBlueDeep
import com.example.ui.theme.UnoGreen
import com.example.ui.theme.UnoMobileTheme
import com.example.ui.theme.UnoYellow

@Composable
fun CreateRoomScreen(
    roomConfig: RoomConfig,
    onRoomNameChange: (String) -> Unit,
    onMaxPlayersChange: (Int) -> Unit,
    onTurnTimerChange: (Int) -> Unit,
    onToggleStack: () -> Unit,
    onToggleJumpIn: () -> Unit,
    onToggleSevenZero: () -> Unit,
    onTogglePrivate: () -> Unit,
    onCreateClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    isRemoteMode: Boolean = false,
    isSubmitting: Boolean = false,
    connectionState: com.example.network.ConnectionState = com.example.network.ConnectionState.Disconnected,
    errorMessage: String? = null,
    targetScore: Int = 0,
    onTargetScoreChange: (Int) -> Unit = {},
    onRetryConnect: () -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NavyBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("create_room_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        UnoTopBar(
            title = stringResource(R.string.create_room_title),
            onBackClick = onBackClick,
            modifier = Modifier.widthIn(max = 600.dp),
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (isRemoteMode) {
                com.example.ui.components.ConnectionStatusBanner(
                    connectionState = connectionState,
                    errorMessage = errorMessage,
                    showWhenConnected = false,
                    onRetry = onRetryConnect,
                )
            }

            Text(
                text = stringResource(
                    if (isRemoteMode) R.string.create_room_subtitle_remote else R.string.create_room_subtitle,
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary,
            )

            // Room Name Card (mock mode only; server generates 5-character codes)
            if (!isRemoteMode) {
                Surface(
                    color = NavySurface,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NavyStroke, RoundedCornerShape(20.dp)),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.create_room_name_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = roomConfig.roomName,
                            onValueChange = onRoomNameChange,
                            singleLine = true,
                            placeholder = {
                                Text(stringResource(R.string.create_room_name_hint), color = TextSecondary.copy(alpha = 0.6f))
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = UnoBlue,
                                unfocusedBorderColor = NavyStroke,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                focusedContainerColor = NavySurfaceHigh,
                                unfocusedContainerColor = NavySurfaceHigh,
                                cursorColor = UnoYellow,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_room_name_input"),
                        )
                    }
                }
            }

            // Max Players Stepper (2–8)
            Surface(
                color = NavySurface,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NavyStroke, RoundedCornerShape(20.dp)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .background(UnoBlue.copy(alpha = 0.18f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Groups, contentDescription = null, tint = UnoBlue)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.create_room_max_players),
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        Text(
                            text = "Supports 2 to 8 seats",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                    IconButton(
                        onClick = { onMaxPlayersChange(roomConfig.maxPlayers - 1) },
                        enabled = roomConfig.maxPlayers > 2,
                        modifier = Modifier.testTag("max_players_minus"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(NavySurfaceHigh, RoundedCornerShape(10.dp))
                                .border(1.dp, NavyStroke, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease players", tint = TextPrimary)
                        }
                    }
                    Text(
                        text = "${roomConfig.maxPlayers}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = UnoYellow,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                    IconButton(
                        onClick = { onMaxPlayersChange(roomConfig.maxPlayers + 1) },
                        enabled = roomConfig.maxPlayers < 8,
                        modifier = Modifier.testTag("max_players_plus"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(NavySurfaceHigh, RoundedCornerShape(10.dp))
                                .border(1.dp, NavyStroke, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase players", tint = TextPrimary)
                        }
                    }
                }
            }

            // Turn timer selector
            Surface(
                color = NavySurface,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NavyStroke, RoundedCornerShape(20.dp)),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Timer, contentDescription = null, tint = UnoYellow, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.create_room_turn_timer),
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val timerOptions = if (isRemoteMode) listOf(0, 15, 30, 45, 60) else listOf(15, 30, 45, 60)
                        timerOptions.forEach { seconds ->
                            val selected = roomConfig.turnTimerSeconds == seconds
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) UnoYellow else NavySurfaceHigh)
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) UnoYellow else NavyStroke,
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    .testTag("timer_option_$seconds")
                                    .clickable(enabled = !isSubmitting) { onTurnTimerChange(seconds) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (seconds == 0) stringResource(R.string.create_room_timer_off) else "${seconds}s",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) NavyVoid else TextPrimary,
                                )
                            }
                        }
                    }
                }
            }

            if (isRemoteMode) {
                Surface(
                    color = NavySurface,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NavyStroke, RoundedCornerShape(20.dp)),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.create_room_target_score),
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(0, 100, 200, 500).forEach { score ->
                                val selected = targetScore == score
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (selected) UnoGreen else NavySurfaceHigh)
                                        .border(
                                            width = 1.dp,
                                            color = if (selected) UnoGreen else NavyStroke,
                                            shape = RoundedCornerShape(14.dp),
                                        )
                                        .testTag("target_score_option_$score")
                                        .clickable(enabled = !isSubmitting) { onTargetScoreChange(score) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (score == 0) stringResource(R.string.create_room_score_single) else "$score",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) NavyVoid else TextPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // House rules (mock mode only — unsupported on jackerle/uno backend)
            if (!isRemoteMode) {
                Surface(
                    color = NavySurface,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NavyStroke, RoundedCornerShape(20.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.create_room_house_rules),
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        RuleSwitchRow(
                            title = stringResource(R.string.create_room_rule_stacking),
                            subtitle = stringResource(R.string.create_room_rule_stacking_sub),
                            checked = roomConfig.stackDrawCards,
                            onToggle = onToggleStack,
                        )
                        RuleSwitchRow(
                            title = stringResource(R.string.create_room_rule_jump_in),
                            subtitle = stringResource(R.string.create_room_rule_jump_in_sub),
                            checked = roomConfig.jumpInEnabled,
                            onToggle = onToggleJumpIn,
                        )
                        RuleSwitchRow(
                            title = stringResource(R.string.create_room_rule_seven_zero),
                            subtitle = stringResource(R.string.create_room_rule_seven_zero_sub),
                            checked = roomConfig.sevenZeroSwap,
                            onToggle = onToggleSevenZero,
                        )
                        RuleSwitchRow(
                            title = stringResource(R.string.create_room_private_label),
                            subtitle = stringResource(R.string.create_room_private_sub),
                            checked = roomConfig.isPrivate,
                            onToggle = onTogglePrivate,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }

        Box(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            val canSubmit = !isSubmitting && (!isRemoteMode || connectionState is com.example.network.ConnectionState.Connected)
            UnoPrimaryButton(
                text = stringResource(if (isSubmitting) R.string.create_room_submitting else R.string.create_room_cta),
                onClick = onCreateClick,
                enabled = canSubmit,
                icon = Icons.Rounded.AddCircle,
                accentStart = UnoBlue,
                accentEnd = UnoBlueDeep,
                modifier = Modifier.testTag("create_room_submit_button"),
            )
        }
    }
}

@Composable
private fun RuleSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = NavyVoid,
                checkedTrackColor = UnoGreen,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = NavySurfaceHigh,
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun CreateRoomScreenPreview() {
    UnoMobileTheme {
        CreateRoomScreen(
            roomConfig = RoomConfig(),
            onRoomNameChange = {},
            onMaxPlayersChange = {},
            onTurnTimerChange = {},
            onToggleStack = {},
            onToggleJumpIn = {},
            onToggleSevenZero = {},
            onTogglePrivate = {},
            onCreateClick = {},
            onBackClick = {},
        )
    }
}
