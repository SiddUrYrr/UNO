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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.MockGameData
import com.example.model.SampleRoom
import com.example.ui.components.StatusPill
import com.example.ui.components.UnoPrimaryButton
import com.example.ui.components.UnoTopBar
import com.example.ui.theme.NavyBackground
import com.example.ui.theme.NavyStroke
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceHigh
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UnoGreen
import com.example.ui.theme.UnoGreenDeep
import com.example.ui.theme.UnoMobileTheme
import com.example.ui.theme.UnoRed
import com.example.ui.theme.UnoYellow

@Composable
fun JoinRoomScreen(
    codeInput: String,
    errorText: String?,
    sampleRooms: List<SampleRoom>,
    onCodeChange: (String) -> Unit,
    onJoinClick: () -> Unit,
    onSelectSampleRoom: (String) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    isRemoteMode: Boolean = false,
    isSubmitting: Boolean = false,
    connectionState: com.example.network.ConnectionState = com.example.network.ConnectionState.Disconnected,
    onRetryConnect: () -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NavyBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("join_room_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        UnoTopBar(
            title = stringResource(R.string.join_room_title),
            onBackClick = onBackClick,
            modifier = Modifier.widthIn(max = 600.dp),
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            if (isRemoteMode) {
                com.example.ui.components.ConnectionStatusBanner(
                    connectionState = connectionState,
                    errorMessage = null,
                    showWhenConnected = false,
                    onRetry = onRetryConnect,
                )
            }

            Text(
                text = stringResource(
                    if (isRemoteMode) R.string.join_room_subtitle_remote else R.string.join_room_subtitle,
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary,
            )

            Surface(
                color = NavySurface,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.2.dp, NavyStroke, RoundedCornerShape(22.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.join_room_code_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = UnoYellow,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = onCodeChange,
                        enabled = !isSubmitting,
                        singleLine = true,
                        isError = errorText != null,
                        textStyle = MaterialTheme.typography.headlineLarge.copy(
                            fontFamily = SpaceGroteskFontFamily,
                            letterSpacing = 6.sp,
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Bold,
                        ),
                        placeholder = {
                            Text(
                                text = stringResource(
                                    if (isRemoteMode) R.string.join_room_code_hint_remote else R.string.join_room_code_hint,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center,
                                color = TextSecondary.copy(alpha = 0.5f),
                            )
                        },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Go,
                        ),
                        keyboardActions = KeyboardActions(onGo = { if (!isSubmitting) onJoinClick() }),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = UnoGreen,
                            unfocusedBorderColor = NavyStroke,
                            errorBorderColor = UnoRed,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedContainerColor = NavySurfaceHigh,
                            unfocusedContainerColor = NavySurfaceHigh,
                            cursorColor = UnoYellow,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("join_room_code_input"),
                    )
                    if (errorText != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = errorText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = UnoRed,
                            modifier = Modifier.testTag("join_room_error_text"),
                        )
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    val canSubmit = !isSubmitting && (!isRemoteMode || connectionState is com.example.network.ConnectionState.Connected)
                    UnoPrimaryButton(
                        text = stringResource(if (isSubmitting) R.string.join_room_submitting else R.string.join_room_cta),
                        onClick = onJoinClick,
                        enabled = canSubmit,
                        icon = Icons.Rounded.MeetingRoom,
                        accentStart = UnoGreen,
                        accentEnd = UnoGreenDeep,
                        contentColor = NavyVoid,
                        modifier = Modifier.testTag("join_room_submit_button"),
                    )
                }
            }

            if (!isRemoteMode && sampleRooms.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.join_room_sample_rooms),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    sampleRooms.forEach { room ->
                        Surface(
                            color = NavySurface,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 74.dp)
                                .border(1.dp, NavyStroke, RoundedCornerShape(18.dp))
                                .clip(RoundedCornerShape(18.dp))
                                .testTag("sample_room_${room.code}")
                                .clickable { onSelectSampleRoom(room.code) },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = room.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                    )
                                    Text(
                                        text = "Host: ${room.hostName} · ${room.rulesTag}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    StatusPill(
                                        text = room.code,
                                        containerColor = NavySurfaceHigh,
                                        contentColor = UnoYellow,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${room.currentPlayers}/${room.maxPlayers} seats",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = UnoGreen,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
        Spacer(modifier = Modifier.navigationBarsPadding())
    }
}

@Preview(showBackground = true)
@Composable
private fun JoinRoomScreenPreview() {
    UnoMobileTheme {
        JoinRoomScreen(
            codeInput = "UNO",
            errorText = null,
            sampleRooms = MockGameData.sampleRooms,
            onCodeChange = {},
            onJoinClick = {},
            onSelectSampleRoom = {},
            onBackClick = {},
        )
    }
}
