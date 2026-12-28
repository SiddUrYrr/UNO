package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.MockGameData
import com.example.model.MatchStats
import com.example.model.PlayerStanding
import com.example.ui.components.PlayerAvatar
import com.example.ui.components.StatusPill
import com.example.ui.components.UnoColorStrip
import com.example.ui.components.UnoPrimaryButton
import com.example.ui.components.UnoSecondaryButton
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

@Composable
fun GameResultsScreen(
    standings: List<PlayerStanding>,
    matchStats: MatchStats,
    onPlayAgain: () -> Unit,
    onBackHome: () -> Unit,
    modifier: Modifier = Modifier,
    isRemoteMode: Boolean = false,
    isLocalHost: Boolean = true,
    round: Int = 1,
    targetScore: Int = 0,
    isGameOver: Boolean = true,
    resultReason: String? = null,
    connectionState: com.example.network.ConnectionState = com.example.network.ConnectionState.Disconnected,
    isActionInFlight: Boolean = false,
    onNextRound: () -> Unit = {},
    onBackToLobby: () -> Unit = {},
    onRetryConnect: () -> Unit = {},
) {
    val effectiveStandings = if (standings.isNotEmpty() || isRemoteMode) {
        standings
    } else {
        MockGameData.buildMockStandings(MockGameData.defaultLobbyPlayers, localHandCount = 0)
    }
    val winner = effectiveStandings.firstOrNull()
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_results_banner_1798389237419)
    } else {
        null
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NavyBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("results_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (isRemoteMode) {
                com.example.ui.components.ConnectionStatusBanner(
                    connectionState = connectionState,
                    onRetry = onRetryConnect,
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
            Text(
                text = if (isRemoteMode && !isGameOver) {
                    stringResource(R.string.results_round_title, round)
                } else {
                    stringResource(R.string.results_title)
                },
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary,
            )
            if (isRemoteMode && !resultReason.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (resultReason == "forfeit") {
                        stringResource(R.string.results_reason_forfeit)
                    } else {
                        stringResource(R.string.results_reason_empty)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            UnoColorStrip()
            Spacer(modifier = Modifier.height(16.dp))

            // Celebratory trophy hero banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.5.dp, UnoGold.copy(alpha = 0.55f), RoundedCornerShape(24.dp)),
            ) {
                AsyncImage(
                    model = R.drawable.img_results_banner_1798389237419,
                    contentDescription = "Victory Trophy",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, NavyVoid.copy(alpha = 0.88f)),
                            ),
                        ),
                )
                if (winner != null) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlayerAvatar(
                            color = winner.player.avatarColor,
                            icon = winner.player.avatarIcon,
                            contentDescription = winner.player.name,
                            size = 48.dp,
                            isActiveTurn = true,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            StatusPill(
                                text = stringResource(R.string.results_winner_label),
                                containerColor = UnoGold,
                                contentColor = NavyVoid,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = winner.player.name,
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                            )
                        }
                        Text(
                            text = "+${winner.scorePoints} pts",
                            fontFamily = RubikFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.titleLarge,
                            color = UnoGold,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Quick Match Stats Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (isRemoteMode) {
                    StatChip(
                        label = stringResource(R.string.results_stat_rounds),
                        value = "$round",
                        accent = UnoBlue,
                        modifier = Modifier.weight(1f),
                    )
                    StatChip(
                        label = stringResource(R.string.results_stat_target),
                        value = if (targetScore == 0) "1 Rd" else "$targetScore",
                        accent = UnoGreen,
                        modifier = Modifier.weight(1f),
                    )
                    StatChip(
                        label = stringResource(R.string.results_stat_players),
                        value = "${effectiveStandings.size}",
                        accent = UnoRed,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    StatChip(
                        label = stringResource(R.string.results_stat_rounds),
                        value = "${matchStats.roundsPlayed}",
                        accent = UnoBlue,
                        modifier = Modifier.weight(1f),
                    )
                    StatChip(
                        label = stringResource(R.string.results_stat_cards),
                        value = "${matchStats.cardsPlayed}",
                        accent = UnoGreen,
                        modifier = Modifier.weight(1f),
                    )
                    StatChip(
                        label = stringResource(R.string.results_stat_special),
                        value = "${matchStats.specialCardsPlayed}",
                        accent = UnoRed,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = stringResource(R.string.results_standings),
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                effectiveStandings.forEach { standing ->
                    StandingRow(standing = standing)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (isRemoteMode) {
                if (!isGameOver) {
                    UnoPrimaryButton(
                        text = if (isLocalHost) {
                            stringResource(R.string.results_next_round)
                        } else {
                            stringResource(R.string.results_waiting_host)
                        },
                        onClick = onNextRound,
                        enabled = isLocalHost && !isActionInFlight,
                        icon = Icons.Rounded.Replay,
                        accentStart = UnoGreen,
                        accentEnd = UnoGreenDeep,
                        contentColor = NavyVoid,
                        modifier = Modifier.testTag("results_next_round_button"),
                    )
                }
                UnoSecondaryButton(
                    text = if (isLocalHost) {
                        stringResource(R.string.results_back_lobby)
                    } else {
                        stringResource(R.string.results_waiting_host)
                    },
                    onClick = onBackToLobby,
                    enabled = isLocalHost && !isActionInFlight,
                    borderColor = UnoBlue,
                    modifier = Modifier.testTag("results_back_to_lobby_button"),
                )
                UnoSecondaryButton(
                    text = stringResource(R.string.results_leave_room),
                    onClick = onBackHome,
                    icon = Icons.Rounded.Home,
                    modifier = Modifier.testTag("results_home_button"),
                )
            } else {
                UnoPrimaryButton(
                    text = stringResource(R.string.results_play_again),
                    onClick = onPlayAgain,
                    icon = Icons.Rounded.Replay,
                    accentStart = UnoGreen,
                    accentEnd = UnoGreenDeep,
                    contentColor = NavyVoid,
                    modifier = Modifier.testTag("results_play_again_button"),
                )
                UnoSecondaryButton(
                    text = stringResource(R.string.results_back_home),
                    onClick = onBackHome,
                    icon = Icons.Rounded.Home,
                    modifier = Modifier.testTag("results_home_button"),
                )
            }
        }
    }
}

@Composable
private fun StatChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = NavySurface,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.border(1.dp, NavyStroke, RoundedCornerShape(16.dp)),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                fontFamily = RubikFontFamily,
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.headlineMedium,
                color = accent,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
            )
        }
    }
}

@Composable
private fun StandingRow(standing: PlayerStanding) {
    val rankColor = when (standing.rank) {
        1 -> UnoGold
        2 -> Color(0xFFD0D8E8)
        3 -> Color(0xFFDF8B55)
        else -> NavySurfaceHigh
    }
    Surface(
        color = NavySurface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (standing.isWinner) 1.5.dp else 1.dp,
                color = if (standing.isWinner) UnoGold.copy(alpha = 0.7f) else NavyStroke,
                shape = RoundedCornerShape(18.dp),
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .background(rankColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${standing.rank}",
                    fontFamily = RubikFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (standing.rank <= 3) NavyVoid else TextPrimary,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            PlayerAvatar(
                color = standing.player.avatarColor,
                icon = standing.player.avatarIcon,
                contentDescription = standing.player.name,
                size = 38.dp,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = standing.player.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Text(
                    text = if (standing.cardsRemaining == 0) "Cleared hand" else "${standing.cardsRemaining} cards left",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
            Text(
                text = "${standing.scorePoints} pts",
                fontFamily = RubikFontFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                color = if (standing.isWinner) UnoGold else UnoBlue,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun GameResultsScreenPreview() {
    UnoMobileTheme {
        GameResultsScreen(
            standings = MockGameData.buildMockStandings(MockGameData.defaultLobbyPlayers, 0),
            matchStats = MockGameData.buildMatchStats(32, 9),
            onPlayAgain = {},
            onBackHome = {},
        )
    }
}
