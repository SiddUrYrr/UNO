package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.CardColor
import com.example.model.PlayDirection
import com.example.model.Player
import com.example.model.TableThemeOption
import com.example.model.UnoCard
import com.example.ui.components.DemoControlsSheet
import com.example.ui.components.DrawPenaltyOverlay
import com.example.ui.components.PlayerAvatar
import com.example.ui.components.StatusPill
import com.example.ui.components.UnoAlertBanner
import com.example.ui.components.UnoCardBack
import com.example.ui.components.UnoCardView
import com.example.ui.components.WildColorOverlay
import com.example.ui.theme.NavyBackground
import com.example.ui.theme.NavyStroke
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceHigh
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.RubikFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UnoAmber
import com.example.ui.theme.UnoBlue
import com.example.ui.theme.UnoGold
import com.example.ui.theme.UnoGreen
import com.example.ui.theme.UnoMobileTheme
import com.example.ui.theme.UnoRed
import com.example.ui.theme.UnoRedDeep
import com.example.ui.theme.UnoYellow
import com.example.viewmodel.GameTableUiState
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun GameTableScreen(
    state: GameTableUiState,
    tableTheme: TableThemeOption,
    highlightPlayable: Boolean,
    fannedHandLayout: Boolean,
    autoSortHand: Boolean,
    soundEnabled: Boolean,
    onToggleSound: () -> Unit,
    onPlayCard: (UnoCard) -> Unit,
    onDrawCard: () -> Unit,
    onCallUno: () -> Unit,
    onCatchOpponent: (String) -> Unit,
    onSelectWildColor: (CardColor) -> Unit,
    onDismissWildPicker: () -> Unit,
    onAcceptDrawPenalty: () -> Unit,
    onStackPenaltyCard: () -> Unit,
    onChallengeDrawFour: () -> Unit,
    onDismissUnoAlert: () -> Unit,
    onToggleDemoControls: (Boolean) -> Unit,
    onPreviewWildPicker: () -> Unit,
    onPreviewDrawTwo: () -> Unit,
    onPreviewDrawFour: () -> Unit,
    onPreviewUnoCatch: () -> Unit,
    onToggleDirection: () -> Unit,
    onCycleTurn: () -> Unit,
    onFinishMatch: () -> Unit,
    onLeaveTable: () -> Unit,
    modifier: Modifier = Modifier,
    onPassTurn: () -> Unit = {},
    onClearRevealedHand: () -> Unit = {},
    onRetryConnect: () -> Unit = {},
) {
    val displayedHand = if (autoSortHand) {
        state.localHand.sortedWith(compareBy({ it.color.ordinal }, { it.value.ordinal }))
    } else {
        state.localHand
    }
    val remainingTurnSeconds = if (state.isRemoteMode && state.turnEndsAt != null) {
        val timerState = androidx.compose.runtime.produceState(
            initialValue = ((state.turnEndsAt - (System.currentTimeMillis() + state.clockOffsetMs)) / 1000L).toInt().coerceAtLeast(0),
            key1 = state.turnEndsAt,
            key2 = state.clockOffsetMs,
        ) {
            while (true) {
                val secs = ((state.turnEndsAt - (System.currentTimeMillis() + state.clockOffsetMs)) / 1000L).toInt().coerceAtLeast(0)
                value = secs
                if (secs <= 0) break
                kotlinx.coroutines.delay(500L)
            }
        }
        timerState.value
    } else {
        state.turnTimerSeconds
    }
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_table_felt_1798389238088)
    } else {
        null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(tableTheme.tintColor)
            .testTag("game_table_screen"),
    ) {
        // Textured velvet felt table backdrop
        AsyncImage(
            model = R.drawable.img_table_felt_1798389238088,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            alpha = 0.55f,
            modifier = Modifier.fillMaxSize(),
        )
        // Subtle vignette matching active table theme + active card color ambient glow
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            state.activeColor.primaryColor.copy(alpha = 0.16f),
                            tableTheme.tintColor.copy(alpha = 0.65f),
                            NavyVoid.copy(alpha = 0.92f),
                        ),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            // Compact Top Table HUD
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onLeaveTable,
                    modifier = Modifier.testTag("table_exit_button"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(NavySurface.copy(alpha = 0.9f), CircleShape)
                            .border(1.dp, NavyStroke, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Leave Table",
                            tint = TextPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                StatusPill(
                    text = state.roomCode,
                    containerColor = NavySurface.copy(alpha = 0.9f),
                    contentColor = UnoGold,
                    modifier = Modifier.border(1.dp, NavyStroke, RoundedCornerShape(50)),
                )

                Spacer(modifier = Modifier.width(6.dp))

                StatusPill(
                    text = if (state.isRemoteMode && state.turnTimerSeconds == 0) {
                        "∞"
                    } else {
                        "${remainingTurnSeconds}s"
                    },
                    containerColor = NavySurface.copy(alpha = 0.9f),
                    contentColor = if (state.isRemoteMode && remainingTurnSeconds <= 5 && state.turnTimerSeconds > 0) UnoRed else TextPrimary,
                    modifier = Modifier
                        .border(1.dp, NavyStroke, RoundedCornerShape(50))
                        .testTag("table_turn_timer_pill"),
                )

                if (state.isRemoteMode) {
                    Spacer(modifier = Modifier.width(6.dp))
                    StatusPill(
                        text = stringResource(R.string.table_round_badge, state.round),
                        containerColor = NavySurface.copy(alpha = 0.9f),
                        contentColor = UnoBlue,
                        modifier = Modifier
                            .border(1.dp, NavyStroke, RoundedCornerShape(50))
                            .testTag("table_round_pill"),
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                IconButton(
                    onClick = onToggleSound,
                    modifier = Modifier.testTag("table_sound_toggle"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(NavySurface.copy(alpha = 0.9f), CircleShape)
                            .border(1.dp, NavyStroke, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (soundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                            contentDescription = "Toggle Sound",
                            tint = if (soundEnabled) UnoGreen else TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                if (!state.isRemoteMode) {
                    Surface(
                        color = NavySurfaceHigh,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .border(1.dp, UnoYellow.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .testTag("table_demo_controls_button")
                            .clickable { onToggleDemoControls(true) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = UnoYellow,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.table_preview_controls),
                                style = MaterialTheme.typography.labelLarge,
                                color = UnoYellow,
                            )
                        }
                    }
                }
            }

            if (state.isRemoteMode) {
                Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)) {
                    com.example.ui.components.ConnectionStatusBanner(
                        connectionState = state.connectionState,
                        errorMessage = state.errorMessage,
                        terminatedReason = state.sessionTerminatedReason,
                        showWhenConnected = false,
                        onRetry = onRetryConnect,
                    )
                }
            }

            // UNO Call / Catch Alert Banner
            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)) {
                UnoAlertBanner(
                    alert = state.unoAlert,
                    onCatchClick = onCatchOpponent,
                    onDismiss = onDismissUnoAlert,
                )
            }

            // Opponent Seats Arc (supports 1–7 opponents smoothly across phone widths)
            OpponentSeatsRow(
                opponents = state.opponents,
                activePlayerId = state.activePlayer?.id,
                onCatchOpponent = onCatchOpponent,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 4.dp),
            )

            // Center Play Area: Direction Ring, Draw Pile, Discard Pile, Active Color Gem
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                val compact = maxHeight < 220.dp
                val pileWidth = if (compact) 70.dp else 86.dp
                val pileHeight = if (compact) 104.dp else 128.dp
                val ringSize = if (compact) 210.dp else 264.dp

                // Animated turn direction ring
                DirectionArcRing(
                    direction = state.direction,
                    accentColor = state.activeColor.primaryColor,
                    modifier = Modifier.size(ringSize),
                )

                // Piles side by side
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // Active color & direction indicator badge
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(NavySurface.copy(alpha = 0.88f))
                            .border(1.dp, state.activeColor.primaryColor.copy(alpha = 0.75f), RoundedCornerShape(50))
                            .clickable(enabled = !state.isRemoteMode, onClick = onToggleDirection)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .background(state.activeColor.primaryColor, CircleShape)
                                .border(1.dp, Color.White.copy(alpha = 0.8f), CircleShape),
                        )
                        Text(
                            text = if (state.direction == PlayDirection.CLOCKWISE) {
                                "${state.activeColor.displayName.uppercase()} · ↻ CW"
                            } else {
                                "${state.activeColor.displayName.uppercase()} · ↺ CCW"
                            },
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = TextPrimary,
                        )
                    }

                    Spacer(modifier = Modifier.height(if (compact) 10.dp else 14.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(if (compact) 18.dp else 26.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Draw Pile (stacked)
                        Box(
                            modifier = Modifier.testTag("table_draw_pile"),
                            contentAlignment = Alignment.Center,
                        ) {
                            UnoCardBack(
                                width = pileWidth,
                                height = pileHeight,
                                rotationDegrees = -4f,
                                modifier = Modifier.offset(x = (-4).dp, y = 4.dp),
                            )
                            UnoCardBack(
                                width = pileWidth,
                                height = pileHeight,
                                rotationDegrees = 0f,
                                label = "${state.drawPileCount}",
                                onClick = if (state.canDraw && !state.isActionInFlight) onDrawCard else null,
                            )
                        }

                        // Discard Pile (previous angled + active top card)
                        Box(
                            modifier = Modifier.testTag("table_discard_pile"),
                            contentAlignment = Alignment.Center,
                        ) {
                            UnoCardView(
                                card = state.previousCard,
                                width = pileWidth,
                                height = pileHeight,
                                rotationDegrees = -14f,
                                modifier = Modifier.offset(x = (-10).dp, y = 4.dp),
                            )
                            UnoCardView(
                                card = state.topCard,
                                width = pileWidth,
                                height = pileHeight,
                                rotationDegrees = 5f,
                                isPlayable = true,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(if (compact) 8.dp else 12.dp))

                    // Live action feedback pill
                    Surface(
                        color = NavyVoid.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.border(1.dp, NavyStroke.copy(alpha = 0.7f), RoundedCornerShape(12.dp)),
                    ) {
                        Text(
                            text = state.lastActionMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            // Player Turn Indicator + Draw Card + UNO! Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    color = if (state.isLocalTurn) UnoGreen.copy(alpha = 0.2f) else NavySurface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .border(
                            1.2.dp,
                            if (state.isLocalTurn) UnoGreen else NavyStroke,
                            RoundedCornerShape(14.dp),
                        ),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = if (state.isLocalTurn) {
                                stringResource(R.string.table_your_turn)
                            } else {
                                stringResource(R.string.table_waiting_turn, state.activePlayer?.name ?: "Player")
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = if (state.isLocalTurn) UnoGreen else TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (state.isRemoteMode && !state.isLocalTurn) {
                                stringResource(R.string.table_waiting_server)
                            } else {
                                stringResource(R.string.table_playable_count, state.playableCardIds.size)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = UnoGold,
                        )
                    }
                }

                // Draw Card OR Pass Button (in remote mode, show Pass when drawn playable card allows passing)
                if (state.isRemoteMode && state.canPass) {
                    Button(
                        onClick = onPassTurn,
                        enabled = !state.isActionInFlight,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = UnoAmber,
                            contentColor = NavyVoid,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("table_pass_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.table_pass_button),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                } else {
                    Button(
                        onClick = onDrawCard,
                        enabled = state.canDraw && !state.isActionInFlight,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NavySurfaceHigh,
                            contentColor = TextPrimary,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .border(
                                1.2.dp,
                                if (state.canDraw) UnoBlue else NavyStroke,
                                RoundedCornerShape(14.dp),
                            )
                            .testTag("table_draw_button"),
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = null,
                            tint = if (state.canDraw) UnoBlue else TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.table_draw_button),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }

                // UNO! Button
                val unoCalled = state.hasCalledUnoLocal
                Button(
                    onClick = onCallUno,
                    enabled = state.canCallUno && !state.isActionInFlight,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (unoCalled) UnoGreen else UnoRed,
                        contentColor = if (unoCalled) NavyVoid else Color.White,
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .border(
                            1.5.dp,
                            when {
                                unoCalled -> UnoGreen
                                state.canCallUno -> UnoGold
                                else -> NavyStroke
                            },
                            RoundedCornerShape(14.dp),
                        )
                        .testTag("table_uno_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PriorityHigh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = if (unoCalled) "SAFE" else stringResource(R.string.table_uno_button),
                        fontFamily = RubikFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                    )
                }
            }

            // Player's Scrollable / Fanned Hand Tray
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, NavyVoid.copy(alpha = 0.85f)),
                        ),
                    )
                    .navigationBarsPadding()
                    .padding(top = 6.dp, bottom = 10.dp),
            ) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (fannedHandLayout) (-14).dp else 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("table_player_hand"),
                ) {
                    itemsIndexed(displayedHand, key = { _, card -> card.id }) { index, card ->
                        val isPlayable = card.id in state.playableCardIds
                        val center = (displayedHand.size - 1) / 2f
                        val fanAngle = if (fannedHandLayout) {
                            ((index - center) * 3.2f).coerceIn(-12f, 12f)
                        } else 0f
                        val arcOffsetY = if (fannedHandLayout) {
                            val dist = kotlin.math.abs(index - center)
                            (dist * dist * 1.1f).dp
                        } else 0.dp
                        val liftY = if (highlightPlayable && isPlayable) (-12).dp else 0.dp

                        val cardClickable = !state.isActionInFlight &&
                            (!state.isRemoteMode || (isPlayable && !state.mustChooseColor))

                        UnoCardView(
                            card = card,
                            width = 78.dp,
                            height = 114.dp,
                            isPlayable = highlightPlayable && isPlayable,
                            dimUnplayable = highlightPlayable,
                            rotationDegrees = fanAngle,
                            onClick = if (cardClickable) ({ onPlayCard(card) }) else null,
                            modifier = Modifier
                                .offset(y = arcOffsetY + liftY)
                                .testTag("hand_card_${card.id}"),
                        )
                    }
                }
            }
        }

        // Overlays: Wild Colour Selection (hand Wild or non-dismissible starter Wild)
        WildColorOverlay(
            visible = state.showWildColorPicker,
            isStarterChoice = state.isStarterColorChoice,
            onColorSelected = onSelectWildColor,
            onDismiss = onDismissWildPicker,
        )

        // Overlays: Draw Two / Draw Four Penalty
        DrawPenaltyOverlay(
            penalty = state.pendingPenalty,
            canStackPlusTwo = state.canStackPlusTwo,
            canStackPlusFour = state.canStackPlusFour,
            canChallenge = state.canChallenge,
            isActionInFlight = state.isActionInFlight,
            onAcceptDraw = onAcceptDrawPenalty,
            onStackCard = onStackPenaltyCard,
            onChallengeBluff = onChallengeDrawFour,
        )

        // Overlays: Private +4 Challenge Revealed Hand (visible exclusively to challenger)
        com.example.ui.components.RevealedHandOverlay(
            revealedHand = state.revealedHand,
            onDismiss = onClearRevealedHand,
        )

        // Demo State Controls Sheet (Mock mode only)
        if (!state.isRemoteMode && state.showDemoControls) {
            DemoControlsSheet(
                onDismiss = { onToggleDemoControls(false) },
                onWildColor = onPreviewWildPicker,
                onDrawTwo = onPreviewDrawTwo,
                onDrawFour = onPreviewDrawFour,
                onUnoCatch = onPreviewUnoCatch,
                onToggleDirection = onToggleDirection,
                onCycleTurn = onCycleTurn,
                onShowResults = onFinishMatch,
            )
        }
    }
}

@Composable
private fun OpponentSeatsRow(
    opponents: List<Player>,
    activePlayerId: String?,
    onCatchOpponent: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        opponents.forEach { opponent ->
            val isTurn = opponent.id == activePlayerId
            Surface(
                color = NavySurface.copy(alpha = 0.92f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .width(92.dp)
                    .border(
                        width = if (opponent.isCatchable) 2.dp else if (isTurn) 1.8.dp else 1.dp,
                        color = when {
                            opponent.isCatchable -> UnoRed
                            isTurn -> UnoGold
                            else -> NavyStroke
                        },
                        shape = RoundedCornerShape(16.dp),
                    ),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        PlayerAvatar(
                            color = opponent.avatarColor,
                            icon = opponent.avatarIcon,
                            contentDescription = opponent.name,
                            size = 38.dp,
                            isActiveTurn = isTurn,
                            isHost = opponent.isHost,
                        )
                        // Card count badge
                        Box(
                            modifier = Modifier
                                .offset(x = 8.dp, y = (-2).dp)
                                .background(
                                    if (opponent.cardCount <= 1) UnoRed else UnoBlue,
                                    RoundedCornerShape(8.dp),
                                )
                                .border(1.dp, NavyVoid, RoundedCornerShape(8.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        ) {
                            Text(
                                text = "${opponent.cardCount}",
                                fontFamily = RubikFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp,
                                color = Color.White,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = opponent.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (opponent.isCatchable) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            color = UnoRed,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("catch_opponent_${opponent.id}")
                                .clickable { onCatchOpponent(opponent.id) },
                        ) {
                            Text(
                                text = stringResource(R.string.table_catch_button),
                                fontFamily = RubikFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 9.sp,
                                color = Color.White,
                                maxLines = 1,
                                modifier = Modifier
                                    .padding(vertical = 3.dp)
                                    .align(Alignment.CenterHorizontally),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectionArcRing(
    direction: PlayDirection,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val rotationTransition = rememberInfiniteTransition(label = "direction_ring")
    val angle by rotationTransition.animateFloat(
        initialValue = 0f,
        targetValue = if (direction == PlayDirection.CLOCKWISE) 360f else -360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ring_angle",
    )

    Canvas(modifier = modifier) {
        val strokeWidth = 3.dp.toPx()
        val inset = strokeWidth * 2
        val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
        val topLeft = Offset(inset, inset)
        val radius = arcSize.width / 2f
        val center = Offset(size.width / 2f, size.height / 2f)

        // Subtle base guide ring
        drawCircle(
            color = Color.White.copy(alpha = 0.08f),
            radius = radius,
            center = center,
            style = Stroke(width = 1.5.dp.toPx()),
        )

        rotate(degrees = angle) {
            listOf(0f, 180f).forEach { startAngle ->
                drawArc(
                    color = accentColor.copy(alpha = 0.55f),
                    startAngle = startAngle,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )

                val tipAngleDeg = if (direction == PlayDirection.CLOCKWISE) startAngle + 110f else startAngle
                val tipRad = Math.toRadians(tipAngleDeg.toDouble())
                val tipX = center.x + (radius * cos(tipRad)).toFloat()
                val tipY = center.y + (radius * sin(tipRad)).toFloat()
                val arrowDir = if (direction == PlayDirection.CLOCKWISE) tipAngleDeg + 90f else tipAngleDeg - 90f
                val arrowRad = Math.toRadians(arrowDir.toDouble())
                val len = 9.dp.toPx()
                val p1 = Offset(
                    tipX - (len * cos(arrowRad - 0.55)).toFloat(),
                    tipY - (len * sin(arrowRad - 0.55)).toFloat(),
                )
                val p2 = Offset(
                    tipX - (len * cos(arrowRad + 0.55)).toFloat(),
                    tipY - (len * sin(arrowRad + 0.55)).toFloat(),
                )
                val head = Path().apply {
                    moveTo(tipX, tipY)
                    lineTo(p1.x, p1.y)
                    lineTo(p2.x, p2.y)
                    close()
                }
                drawPath(head, color = accentColor.copy(alpha = 0.85f))
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun GameTableScreenPreview() {
    UnoMobileTheme {
        GameTableScreen(
            state = GameTableUiState(),
            tableTheme = TableThemeOption.MIDNIGHT,
            highlightPlayable = true,
            fannedHandLayout = true,
            autoSortHand = true,
            soundEnabled = true,
            onToggleSound = {},
            onPlayCard = {},
            onDrawCard = {},
            onCallUno = {},
            onCatchOpponent = {},
            onSelectWildColor = {},
            onDismissWildPicker = {},
            onAcceptDrawPenalty = {},
            onStackPenaltyCard = {},
            onChallengeDrawFour = {},
            onDismissUnoAlert = {},
            onToggleDemoControls = {},
            onPreviewWildPicker = {},
            onPreviewDrawTwo = {},
            onPreviewDrawFour = {},
            onPreviewUnoCatch = {},
            onToggleDirection = {},
            onCycleTurn = {},
            onFinishMatch = {},
            onLeaveTable = {},
        )
    }
}
