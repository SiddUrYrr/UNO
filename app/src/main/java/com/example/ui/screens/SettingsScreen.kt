package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MockGameData
import com.example.model.AppSettings
import com.example.model.TableThemeOption
import com.example.ui.components.PhaseBadge
import com.example.ui.components.PlayerAvatar
import com.example.ui.components.UnoTopBar
import com.example.ui.theme.NavyBackground
import com.example.ui.theme.NavyStroke
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceHigh
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UnoBlue
import com.example.ui.theme.UnoGold
import com.example.ui.theme.UnoGreen
import com.example.ui.theme.UnoMobileTheme
import com.example.ui.theme.UnoYellow

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onDisplayNameChange: (String) -> Unit,
    onSelectAvatar: (Int) -> Unit,
    onToggleSound: () -> Unit,
    onToggleMusic: () -> Unit,
    onToggleHaptics: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleAutoSort: () -> Unit,
    onToggleHighlightPlayable: () -> Unit,
    onToggleFannedHand: () -> Unit,
    onSelectTableTheme: (TableThemeOption) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    isRemoteMode: Boolean = false,
    serverUrlInput: String = "",
    serverUrlError: String? = null,
    connectionState: com.example.network.ConnectionState = com.example.network.ConnectionState.Disconnected,
    onSelectMockMode: () -> Unit = {},
    onServerUrlChange: (String) -> Unit = {},
    onConnectRemote: () -> Unit = {},
    onDisconnectRemote: () -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NavyBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("settings_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        UnoTopBar(
            title = stringResource(R.string.settings_title),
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
            // Player Profile Section
            SettingsSectionCard(title = stringResource(R.string.settings_section_profile)) {
                Text(
                    text = stringResource(R.string.settings_display_name),
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = settings.displayName,
                    onValueChange = onDisplayNameChange,
                    singleLine = true,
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
                        .testTag("settings_display_name_input"),
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MockGameData.avatarPalette.forEachIndexed { idx, (color, icon) ->
                        val selected = idx == settings.selectedAvatarIndex
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .border(
                                    width = if (selected) 2.5.dp else 0.dp,
                                    color = if (selected) UnoGold else Color.Transparent,
                                    shape = CircleShape,
                                )
                                .testTag("settings_avatar_$idx")
                                .clickable { onSelectAvatar(idx) },
                            contentAlignment = Alignment.Center,
                        ) {
                            PlayerAvatar(
                                color = color,
                                icon = icon,
                                contentDescription = "Avatar ${idx + 1}",
                                size = 44.dp,
                            )
                        }
                    }
                }
            }

            // Multiplayer Server Mode & URL Configuration
            SettingsSectionCard(title = stringResource(R.string.settings_section_server)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (!isRemoteMode) UnoYellow else NavySurfaceHigh)
                            .border(
                                1.dp,
                                if (!isRemoteMode) UnoYellow else NavyStroke,
                                RoundedCornerShape(14.dp),
                            )
                            .testTag("mode_option_mock")
                            .clickable(onClick = onSelectMockMode),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.settings_mode_mock),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (!isRemoteMode) NavyVoid else TextPrimary,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isRemoteMode) UnoGreen else NavySurfaceHigh)
                            .border(
                                1.dp,
                                if (isRemoteMode) UnoGreen else NavyStroke,
                                RoundedCornerShape(14.dp),
                            )
                            .testTag("mode_option_remote")
                            .clickable(onClick = onConnectRemote),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.settings_mode_remote),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isRemoteMode) NavyVoid else TextPrimary,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.settings_server_url_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = serverUrlInput,
                    onValueChange = onServerUrlChange,
                    singleLine = true,
                    isError = serverUrlError != null,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.settings_server_url_hint),
                            color = TextSecondary.copy(alpha = 0.55f),
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = UnoGreen,
                        unfocusedBorderColor = NavyStroke,
                        errorBorderColor = com.example.ui.theme.UnoRed,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedContainerColor = NavySurfaceHigh,
                        unfocusedContainerColor = NavySurfaceHigh,
                        cursorColor = UnoYellow,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("server_url_input"),
                )
                if (serverUrlError != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = serverUrlError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = com.example.ui.theme.UnoRed,
                        modifier = Modifier.testTag("server_url_error"),
                    )
                } else {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.settings_server_url_help),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                val isActiveConn = connectionState is com.example.network.ConnectionState.Connected ||
                    connectionState is com.example.network.ConnectionState.Connecting ||
                    connectionState is com.example.network.ConnectionState.Reconnecting
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    com.example.ui.components.UnoPrimaryButton(
                        text = stringResource(R.string.settings_server_connect),
                        onClick = onConnectRemote,
                        accentStart = UnoGreen,
                        accentEnd = com.example.ui.theme.UnoGreenDeep,
                        contentColor = NavyVoid,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("server_connect_button"),
                    )
                    if (isRemoteMode && isActiveConn) {
                        com.example.ui.components.UnoSecondaryButton(
                            text = stringResource(R.string.settings_server_disconnect),
                            onClick = onDisconnectRemote,
                            borderColor = com.example.ui.theme.UnoRed,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("server_disconnect_button"),
                        )
                    }
                }
                if (isRemoteMode) {
                    Spacer(modifier = Modifier.height(10.dp))
                    com.example.ui.components.ConnectionStatusBanner(
                        connectionState = connectionState,
                        showWhenConnected = true,
                        onRetry = onConnectRemote,
                        modifier = Modifier.testTag("settings_connection_status"),
                    )
                }
            }

            // Audio & Haptics Section
            SettingsSectionCard(title = stringResource(R.string.settings_section_audio)) {
                SettingsToggleRow(
                    title = stringResource(R.string.settings_sound_fx),
                    checked = settings.soundEffects,
                    onToggle = onToggleSound,
                    tag = "settings_sound_switch",
                )
                SettingsToggleRow(
                    title = stringResource(R.string.settings_music),
                    checked = settings.ambientMusic,
                    onToggle = onToggleMusic,
                    tag = "settings_music_switch",
                )
                SettingsToggleRow(
                    title = stringResource(R.string.settings_haptics),
                    checked = settings.hapticFeedback,
                    onToggle = onToggleHaptics,
                    tag = "settings_haptics_switch",
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.settings_volume),
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                    )
                    Text(
                        text = "${(settings.masterVolume * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = UnoYellow,
                    )
                }
                Slider(
                    value = settings.masterVolume,
                    onValueChange = onVolumeChange,
                    colors = SliderDefaults.colors(
                        thumbColor = UnoGold,
                        activeTrackColor = UnoBlue,
                        inactiveTrackColor = NavySurfaceHigh,
                    ),
                )
            }

            // Gameplay Preferences
            SettingsSectionCard(title = stringResource(R.string.settings_section_gameplay)) {
                SettingsToggleRow(
                    title = stringResource(R.string.settings_auto_sort),
                    checked = settings.autoSortHand,
                    onToggle = onToggleAutoSort,
                    tag = "settings_autosort_switch",
                )
                SettingsToggleRow(
                    title = stringResource(R.string.settings_highlight_playable),
                    checked = settings.highlightPlayable,
                    onToggle = onToggleHighlightPlayable,
                    tag = "settings_highlight_switch",
                )
                SettingsToggleRow(
                    title = stringResource(R.string.settings_fan_layout),
                    checked = settings.fannedHandLayout,
                    onToggle = onToggleFannedHand,
                    tag = "settings_fan_switch",
                )
            }

            // Table Theme Swatches
            SettingsSectionCard(title = stringResource(R.string.settings_section_table)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TableThemeOption.entries.forEach { option ->
                        val selected = settings.tableTheme == option
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) UnoGold else NavyStroke,
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .background(NavySurfaceHigh)
                                .testTag("theme_option_${option.name.lowercase()}")
                                .clickable { onSelectTableTheme(option) }
                                .padding(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 56.dp, height = 36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(option.tintColor)
                                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp)),
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = option.label.split(" ").first(),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) UnoGold else TextSecondary,
                            )
                        }
                    }
                }
            }

            // About Section Card
            SettingsSectionCard(title = stringResource(R.string.settings_section_about)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PhaseBadge(
                        text = stringResource(if (isRemoteMode) R.string.badge_remote_mode else R.string.badge_mock_mode),
                        accentColor = if (isRemoteMode) UnoGreen else UnoYellow,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(
                            if (isRemoteMode) R.string.settings_version_remote_label else R.string.settings_version_label,
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(
                        if (isRemoteMode) R.string.settings_phase_remote_note else R.string.settings_phase_note,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
        Spacer(modifier = Modifier.navigationBarsPadding())
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        color = NavySurface,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, NavyStroke, RoundedCornerShape(20.dp)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = UnoYellow,
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    checked: Boolean,
    onToggle: () -> Unit,
    tag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(tag)
            .clickable(onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = TextPrimary,
            modifier = Modifier.weight(1f),
        )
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
private fun SettingsScreenPreview() {
    UnoMobileTheme {
        SettingsScreen(
            settings = AppSettings(),
            onDisplayNameChange = {},
            onSelectAvatar = {},
            onToggleSound = {},
            onToggleMusic = {},
            onToggleHaptics = {},
            onVolumeChange = {},
            onToggleAutoSort = {},
            onToggleHighlightPlayable = {},
            onToggleFannedHand = {},
            onSelectTableTheme = {},
            onBackClick = {},
        )
    }
}
