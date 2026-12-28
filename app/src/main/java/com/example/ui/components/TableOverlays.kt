package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.CardColor
import com.example.model.PendingPenalty
import com.example.model.UnoAlertState
import com.example.ui.theme.NavyStroke
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.NavySurfaceHigh
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.RubikFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UnoAmber
import com.example.ui.theme.UnoBlue
import com.example.ui.theme.UnoGold
import com.example.ui.theme.UnoGreen
import com.example.ui.theme.UnoRed
import com.example.ui.theme.UnoRedDeep
import com.example.ui.theme.UnoYellow

@Composable
fun WildColorOverlay(
    visible: Boolean,
    onColorSelected: (CardColor) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    isStarterChoice: Boolean = false,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.88f),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(NavyVoid.copy(alpha = 0.82f))
                .clickable(enabled = !isStarterChoice, onClick = onDismiss)
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                color = NavySurface,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .border(1.5.dp, NavyStroke, RoundedCornerShape(28.dp))
                    .clickable(enabled = false) {},
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    if (isStarterChoice) R.string.wild_starter_title else R.string.wild_picker_title,
                                ),
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary,
                            )
                            Text(
                                text = stringResource(
                                    if (isStarterChoice) R.string.wild_starter_subtitle else R.string.wild_picker_subtitle,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                        }
                        if (!isStarterChoice) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("wild_picker_close_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.action_close),
                                    tint = TextSecondary,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    val options = listOf(
                        listOf(CardColor.RED to stringResource(R.string.color_red), CardColor.YELLOW to stringResource(R.string.color_yellow)),
                        listOf(CardColor.GREEN to stringResource(R.string.color_green), CardColor.BLUE to stringResource(R.string.color_blue)),
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        options.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                pair.forEach { (cardColor, label) ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(104.dp)
                                            .clip(RoundedCornerShape(22.dp))
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(cardColor.primaryColor, cardColor.deepColor),
                                                ),
                                            )
                                            .border(2.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                                            .testTag("wild_color_${cardColor.name.lowercase()}")
                                            .clickable { onColorSelected(cardColor) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = label,
                                            fontFamily = RubikFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 18.sp,
                                            color = cardColor.onCardColor,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DrawPenaltyOverlay(
    penalty: PendingPenalty?,
    canStackPlusTwo: Boolean,
    canStackPlusFour: Boolean,
    onAcceptDraw: () -> Unit,
    onStackCard: () -> Unit,
    onChallengeBluff: () -> Unit,
    modifier: Modifier = Modifier,
    canChallenge: Boolean = true,
    isActionInFlight: Boolean = false,
) {
    AnimatedVisibility(
        visible = penalty != null,
        enter = fadeIn() + scaleIn(initialScale = 0.9f),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        if (penalty != null) {
            val isFour = penalty is PendingPenalty.DrawFour
            val accent = if (isFour) UnoAmber else UnoRed
            val title = if (isFour) {
                stringResource(R.string.draw_penalty_four_title)
            } else {
                stringResource(R.string.draw_penalty_two_title)
            }
            val canStack = if (isFour) canStackPlusFour else canStackPlusTwo
            val sourceName = when (penalty) {
                is PendingPenalty.DrawTwo -> penalty.sourceName
                is PendingPenalty.DrawFour -> penalty.sourceName
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(NavyVoid.copy(alpha = 0.84f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = NavySurface,
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .fillMaxWidth()
                        .border(2.dp, accent.copy(alpha = 0.8f), RoundedCornerShape(28.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .background(accent.copy(alpha = 0.2f), CircleShape)
                                .border(2.dp, accent, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "+${penalty.drawCount}",
                                fontFamily = RubikFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 28.sp,
                                color = accent,
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "$sourceName played a ${if (isFour) "Wild Draw Four" else "Draw Two"} on you.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(22.dp))

                        if (canStack) {
                            UnoPrimaryButton(
                                text = stringResource(R.string.draw_penalty_stack, penalty.drawCount + if (isFour) 4 else 2),
                                onClick = onStackCard,
                                enabled = !isActionInFlight,
                                icon = Icons.Rounded.Layers,
                                accentStart = UnoYellow,
                                accentEnd = UnoAmber,
                                contentColor = NavyVoid,
                                modifier = Modifier.testTag("penalty_stack_button"),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        if (isFour && (penalty as PendingPenalty.DrawFour).canChallenge && canChallenge) {
                            UnoSecondaryButton(
                                text = stringResource(R.string.draw_penalty_challenge),
                                onClick = onChallengeBluff,
                                enabled = !isActionInFlight,
                                icon = Icons.Rounded.Warning,
                                borderColor = UnoGold.copy(alpha = 0.65f),
                                modifier = Modifier.testTag("penalty_challenge_button"),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        UnoPrimaryButton(
                            text = stringResource(R.string.draw_penalty_accept, penalty.drawCount),
                            onClick = onAcceptDraw,
                            enabled = !isActionInFlight,
                            accentStart = UnoRed,
                            accentEnd = UnoRedDeep,
                            modifier = Modifier.testTag("penalty_accept_button"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RevealedHandOverlay(
    revealedHand: com.example.network.mapper.RevealedHand?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = revealedHand != null,
        enter = fadeIn() + scaleIn(initialScale = 0.92f),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        if (revealedHand != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(NavyVoid.copy(alpha = 0.82f))
                    .clickable(onClick = onDismiss)
                    .padding(20.dp)
                    .testTag("revealed_hand_overlay"),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = NavySurface,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .widthIn(max = 380.dp)
                        .fillMaxWidth()
                        .border(1.5.dp, UnoGold.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
                        .clickable(enabled = false) {},
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.reveal_hand_title, revealedHand.targetPlayerName),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = UnoGold,
                                )
                                Text(
                                    text = stringResource(R.string.reveal_hand_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                )
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("revealed_hand_close_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.action_close),
                                    tint = TextSecondary,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        androidx.compose.foundation.lazy.LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            items(revealedHand.cards.size) { index ->
                                UnoCardView(
                                    card = revealedHand.cards[index],
                                    width = 64.dp,
                                    height = 94.dp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UnoAlertBanner(
    alert: UnoAlertState,
    onCatchClick: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = alert != UnoAlertState.None,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        val bannerConfig = when (alert) {
            is UnoAlertState.PlayerCalledUno -> Triple(UnoGreen, stringResource(R.string.uno_banner_called, alert.playerName), null)
            is UnoAlertState.OpponentForgotUno -> Triple(UnoRed, stringResource(R.string.uno_banner_forgot, alert.playerName), alert.playerId)
            is UnoAlertState.PlayerCaught -> Triple(UnoGold, "${alert.catcherName} caught ${alert.caughtName}! (+2)", null)
            UnoAlertState.None -> Triple(UnoBlue, "", null)
        }
        val (accent, message, catchTargetId) = bannerConfig

        Surface(
            color = NavySurfaceElevated,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, accent, RoundedCornerShape(16.dp))
                .clickable(onClick = onDismiss),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PriorityHigh,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                if (catchTargetId != null && catchTargetId != "local") {
                    Surface(
                        color = UnoRed,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .testTag("banner_catch_button")
                            .clickable { onCatchClick(catchTargetId) },
                    ) {
                        Text(
                            text = stringResource(R.string.table_catch_button),
                            fontFamily = RubikFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DemoControlsSheet(
    onDismiss: () -> Unit,
    onWildColor: () -> Unit,
    onDrawTwo: () -> Unit,
    onDrawFour: () -> Unit,
    onUnoCatch: () -> Unit,
    onToggleDirection: () -> Unit,
    onCycleTurn: () -> Unit,
    onShowResults: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = NavySurface,
        contentColor = TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.table_preview_sheet_title),
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
            )
            Text(
                text = stringResource(R.string.table_preview_sheet_sub),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
            Spacer(modifier = Modifier.height(6.dp))

            DemoSheetRow(
                icon = Icons.Rounded.Palette,
                tint = UnoBlue,
                label = "Wild Colour Selection",
                tag = "demo_wild_picker",
                onClick = onWildColor,
            )
            DemoSheetRow(
                icon = Icons.Rounded.Layers,
                tint = UnoRed,
                label = "Incoming Draw Two (+2)",
                tag = "demo_draw_two",
                onClick = onDrawTwo,
            )
            DemoSheetRow(
                icon = Icons.Rounded.Bolt,
                tint = UnoAmber,
                label = "Incoming Wild Draw Four (+4)",
                tag = "demo_draw_four",
                onClick = onDrawFour,
            )
            DemoSheetRow(
                icon = Icons.Rounded.Warning,
                tint = UnoYellow,
                label = "UNO Forgot / Catch Alert",
                tag = "demo_uno_catch",
                onClick = onUnoCatch,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                UnoSecondaryButton(
                    text = "Flip Direction",
                    onClick = { onToggleDirection(); onDismiss() },
                    modifier = Modifier.weight(1f),
                )
                UnoSecondaryButton(
                    text = "Next Turn",
                    onClick = { onCycleTurn(); onDismiss() },
                    modifier = Modifier.weight(1f),
                )
            }
            UnoPrimaryButton(
                text = "Preview Game Results",
                onClick = onShowResults,
                icon = Icons.Rounded.EmojiEvents,
                accentStart = UnoGreen,
                accentEnd = Color(0xFF0E9F5E),
                contentColor = NavyVoid,
                modifier = Modifier.testTag("demo_show_results"),
            )
        }
    }
}

@Composable
private fun DemoSheetRow(
    icon: ImageVector,
    tint: Color,
    label: String,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        color = NavySurfaceHigh,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .border(1.dp, NavyStroke, RoundedCornerShape(14.dp))
            .testTag(tag)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(tint.copy(alpha = 0.2f), RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
            )
        }
    }
}
