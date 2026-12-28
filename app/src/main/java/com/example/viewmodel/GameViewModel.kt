package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.MockGameData
import com.example.model.CardColor
import com.example.model.CardValue
import com.example.model.MatchStats
import com.example.model.PendingPenalty
import com.example.model.PlayDirection
import com.example.model.Player
import com.example.model.PlayerStanding
import com.example.model.RoomConfig
import com.example.model.UnoAlertState
import com.example.model.UnoCard
import com.example.network.ConnectionState
import com.example.network.DisconnectReason
import com.example.network.dto.ParsedServerEvent
import com.example.network.mapper.AuthoritativeActions
import com.example.network.mapper.MappedServerSnapshot
import com.example.network.mapper.RevealedHand
import com.example.network.mapper.RoomPhase
import com.example.repository.MockUnoRepository
import com.example.repository.RepositoryMode
import com.example.repository.UnoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GameTableUiState(
    val roomCode: String = "UNO842",
    val stackRuleEnabled: Boolean = true,
    val turnTimerSeconds: Int = 24,
    val players: List<Player> = MockGameData.defaultLobbyPlayers,
    val activePlayerIndex: Int = 0,
    val direction: PlayDirection = PlayDirection.CLOCKWISE,
    val topCard: UnoCard = MockGameData.initialTopCard,
    val previousCard: UnoCard = MockGameData.initialPreviousCard,
    val activeColor: CardColor = CardColor.RED,
    val localHand: List<UnoCard> = MockGameData.initialHand,
    val drawPileCount: Int = 64,
    val hasCalledUnoLocal: Boolean = false,
    val showWildColorPicker: Boolean = false,
    val pendingWildCard: UnoCard? = null,
    val pendingPenalty: PendingPenalty? = null,
    val unoAlert: UnoAlertState = UnoAlertState.None,
    val lastActionMessage: String = "Match ready — tap a highlighted card to play.",
    val showDemoControls: Boolean = false,
    val cardsPlayedCount: Int = 18,
    val specialsPlayedCount: Int = 5,
    val standings: List<PlayerStanding> = emptyList(),
    val matchStats: MatchStats = MockGameData.buildMatchStats(18, 5),
    val shouldNavigateToResults: Boolean = false,
    // Phase 2B additive state (preserves all Phase 1 fields and behavior)
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val isRemoteMode: Boolean = false,
    val isActionInFlight: Boolean = false,
    val phase: RoomPhase = RoomPhase.PLAYING,
    val actions: AuthoritativeActions = AuthoritativeActions(),
    val revealedHand: RevealedHand? = null,
    val isStarterColorChoice: Boolean = false,
    val targetScore: Int = 0,
    val round: Int = 1,
    val roundGameOver: Boolean = false,
    val roundWinnerName: String? = null,
    val roundResultReason: String? = null,
    val isLocalHost: Boolean = false,
    val turnEndsAt: Long? = null,
    val clockOffsetMs: Long = 0L,
    val sessionTerminatedReason: DisconnectReason? = null,
    val errorMessage: String? = null,
) {
    val activePlayer: Player? get() = players.getOrNull(activePlayerIndex)
    val isLocalTurn: Boolean
        get() = if (isRemoteMode) actions.isMyTurn else activePlayer?.isLocalPlayer == true
    val opponents: List<Player> get() = players.filterNot { it.isLocalPlayer }
    val playableCardIds: Set<String>
        get() = if (isRemoteMode) {
            actions.playableCardIds
        } else {
            localHand.filter { it.canPlayOn(topCard, activeColor) }.map { it.id }.toSet()
        }
    val canStackPlusTwo: Boolean
        get() = !isRemoteMode && stackRuleEnabled && localHand.any { it.value == CardValue.DRAW_TWO }
    val canStackPlusFour: Boolean
        get() = !isRemoteMode && stackRuleEnabled && localHand.any { it.value == CardValue.WILD_DRAW_FOUR }

    // Server-authoritative action flags for remote mode
    val canDraw: Boolean get() = if (isRemoteMode) actions.canDraw else true
    val canPass: Boolean get() = if (isRemoteMode) actions.canPass else false
    val canCallUno: Boolean get() = if (isRemoteMode) actions.canCallUno else true
    val canChallenge: Boolean
        get() = if (isRemoteMode) actions.canChallenge else (pendingPenalty is PendingPenalty.DrawFour)
    val mustChooseColor: Boolean get() = if (isRemoteMode) actions.mustChooseColor else false
    val canCatch: Boolean
        get() = if (isRemoteMode) actions.canCatch else opponents.any { it.isCatchable }
}

class GameViewModel(
    private val repository: UnoRepository = MockUnoRepository(),
) : ViewModel() {

    private val isRemote: Boolean = repository.mode == RepositoryMode.REMOTE

    private val _uiState = MutableStateFlow(
        GameTableUiState(
            isRemoteMode = isRemote,
            stackRuleEnabled = !isRemote,
            connectionState = repository.connectionState.value,
            phase = if (isRemote) RoomPhase.LOBBY else RoomPhase.PLAYING,
            players = if (isRemote) emptyList() else MockGameData.defaultLobbyPlayers,
            localHand = if (isRemote) emptyList() else MockGameData.initialHand,
            drawPileCount = if (isRemote) 0 else 64,
            cardsPlayedCount = if (isRemote) 0 else 18,
            specialsPlayedCount = if (isRemote) 0 else 5,
            lastActionMessage = if (isRemote) "Waiting for server match state..." else "Match ready — tap a highlighted card to play.",
        ),
    )
    val uiState: StateFlow<GameTableUiState> = _uiState.asStateFlow()

    init {
        if (isRemote) {
            observeRepository()
        }
    }

    private fun observeRepository() {
        viewModelScope.launch {
            repository.connectionState.collect { conn ->
                _uiState.update { state ->
                    val terminatedReason = (conn as? ConnectionState.Terminated)?.reason
                        ?.takeIf {
                            it == DisconnectReason.KICKED || it == DisconnectReason.REPLACED_ELSEWHERE
                        }
                    state.copy(
                        connectionState = conn,
                        sessionTerminatedReason = terminatedReason ?: state.sessionTerminatedReason,
                        lastActionMessage = when (conn) {
                            is ConnectionState.Reconnecting -> "Reconnecting to game (attempt ${conn.attempt})..."
                            is ConnectionState.Terminated -> when (conn.reason) {
                                DisconnectReason.KICKED -> "You were kicked from the room."
                                DisconnectReason.REPLACED_ELSEWHERE -> "Session opened on another device."
                                else -> state.lastActionMessage
                            }
                            else -> state.lastActionMessage
                        },
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.clockOffsetMs.collect { offset ->
                _uiState.update { it.copy(clockOffsetMs = offset) }
            }
        }
        viewModelScope.launch {
            repository.isActionInFlight.collect { inFlight ->
                _uiState.update { it.copy(isActionInFlight = inFlight) }
            }
        }
        viewModelScope.launch {
            repository.revealedHand.collect { reveal ->
                _uiState.update { it.copy(revealedHand = reveal) }
            }
        }
        viewModelScope.launch {
            repository.snapshot.collect { snap ->
                if (snap != null) {
                    applyRemoteSnapshot(snap)
                }
            }
        }
        viewModelScope.launch {
            repository.events.collect { event ->
                applyRemoteEvent(event)
            }
        }
        viewModelScope.launch {
            repository.errors.collect { err ->
                _uiState.update {
                    it.copy(
                        errorMessage = err.message,
                        lastActionMessage = err.message,
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.sessionExpired.collect {
                _uiState.update {
                    it.copy(
                        phase = RoomPhase.LOBBY,
                        actions = AuthoritativeActions(),
                        pendingPenalty = null,
                        pendingWildCard = null,
                        showWildColorPicker = false,
                        revealedHand = null,
                        errorMessage = "Your session expired. Please join again.",
                        lastActionMessage = "Session expired.",
                    )
                }
            }
        }
    }

    private fun applyRemoteSnapshot(snapshot: MappedServerSnapshot) {
        _uiState.update { state ->
            val currentIdx = snapshot.currentPlayerId?.let { currentId ->
                snapshot.players.indexOfFirst { it.id == currentId }
            }?.takeIf { it >= 0 } ?: 0

            val previousTop = if (snapshot.discardTail.size >= 2) {
                snapshot.discardTail[snapshot.discardTail.size - 2]
            } else {
                state.previousCard
            }

            val localPlayer = snapshot.players.firstOrNull { it.isLocalPlayer }
            val result = snapshot.roundResult
            val enteredResults = (snapshot.phase == RoomPhase.ROUND_END || snapshot.phase == RoomPhase.GAME_END) &&
                (state.phase != snapshot.phase) &&
                result != null

            val stillHoldingPendingWild = state.pendingWildCard != null &&
                snapshot.actions.isMyTurn &&
                snapshot.hand.any { it.id == state.pendingWildCard.id }

            val unoVulnerable = snapshot.unoVulnerableId?.let { id ->
                snapshot.players.firstOrNull { it.id == id && !it.isLocalPlayer }
            }
            val unoAlert = when {
                unoVulnerable != null && snapshot.actions.canCatch ->
                    UnoAlertState.OpponentForgotUno(unoVulnerable.id, unoVulnerable.name)
                state.unoAlert is UnoAlertState.OpponentForgotUno && unoVulnerable == null ->
                    UnoAlertState.None
                else -> state.unoAlert
            }

            state.copy(
                roomCode = snapshot.roomConfig.roomCode,
                stackRuleEnabled = false,
                turnTimerSeconds = snapshot.roomConfig.turnTimerSeconds,
                players = snapshot.players,
                activePlayerIndex = currentIdx,
                direction = snapshot.direction,
                topCard = snapshot.topCard ?: state.topCard,
                previousCard = previousTop,
                activeColor = snapshot.activeColor ?: state.activeColor,
                localHand = snapshot.hand,
                drawPileCount = snapshot.drawPileCount,
                hasCalledUnoLocal = localPlayer?.hasCalledUno == true,
                pendingPenalty = snapshot.pendingPenalty,
                actions = snapshot.actions,
                phase = snapshot.phase,
                round = snapshot.round.coerceAtLeast(1),
                targetScore = result?.targetScore ?: state.targetScore,
                roundGameOver = result?.gameOver ?: false,
                roundWinnerName = result?.winnerName,
                roundResultReason = result?.reason,
                standings = result?.standings ?: state.standings,
                isLocalHost = snapshot.hostId != null && snapshot.hostId == snapshot.youId,
                turnEndsAt = snapshot.turnEndsAt,
                isStarterColorChoice = snapshot.actions.mustChooseColor,
                showWildColorPicker = snapshot.actions.mustChooseColor || stillHoldingPendingWild,
                pendingWildCard = if (stillHoldingPendingWild) state.pendingWildCard else null,
                unoAlert = unoAlert,
                shouldNavigateToResults = state.shouldNavigateToResults || enteredResults,
                sessionTerminatedReason = null,
            )
        }
    }

    private fun applyRemoteEvent(event: ParsedServerEvent) {
        _uiState.update { state ->
            val nameOf: (String) -> String = { id ->
                state.players.firstOrNull { it.id == id }?.name ?: "Player"
            }
            when (event) {
                is ParsedServerEvent.Uno -> state.copy(
                    unoAlert = UnoAlertState.PlayerCalledUno(nameOf(event.playerId)),
                    lastActionMessage = "${nameOf(event.playerId)} called UNO!",
                )
                is ParsedServerEvent.Caught -> state.copy(
                    unoAlert = UnoAlertState.PlayerCaught(
                        caughtName = nameOf(event.playerId),
                        catcherName = nameOf(event.by),
                    ),
                    lastActionMessage = "${nameOf(event.by)} caught ${nameOf(event.playerId)}! +2 cards.",
                )
                is ParsedServerEvent.Play -> state.copy(
                    cardsPlayedCount = state.cardsPlayedCount + 1,
                    lastActionMessage = "${nameOf(event.playerId)} played ${event.card.color} ${event.card.value}.",
                )
                is ParsedServerEvent.Draw -> state.copy(
                    lastActionMessage = "${nameOf(event.playerId)} drew ${event.count} card(s).",
                )
                is ParsedServerEvent.Pass -> state.copy(
                    lastActionMessage = "${nameOf(event.playerId)} passed.",
                )
                is ParsedServerEvent.Skip -> state.copy(
                    lastActionMessage = "${nameOf(event.playerId)} was skipped!",
                )
                is ParsedServerEvent.Reverse -> state.copy(
                    lastActionMessage = if (event.direction == -1) {
                        "Direction reversed to counter-clockwise!"
                    } else {
                        "Direction reversed to clockwise!"
                    },
                )
                is ParsedServerEvent.Wild4Pending -> state.copy(
                    lastActionMessage = "${nameOf(event.offenderId)} played Wild Draw Four!",
                )
                is ParsedServerEvent.Challenge -> state.copy(
                    lastActionMessage = if (event.success) {
                        "${nameOf(event.playerId)} won the challenge! ${nameOf(event.offenderId)} draws 4."
                    } else {
                        "Challenge failed! ${nameOf(event.playerId)} draws 6."
                    },
                )
                is ParsedServerEvent.ColorChosen -> state.copy(
                    lastActionMessage = "${nameOf(event.playerId)} chose ${event.color.replaceFirstChar { it.uppercase() }}.",
                )
                is ParsedServerEvent.Timeout -> state.copy(
                    lastActionMessage = "${nameOf(event.playerId)} timed out.",
                )
                is ParsedServerEvent.Reshuffle -> state.copy(
                    lastActionMessage = "Deck reshuffled (${event.count} cards).",
                )
                is ParsedServerEvent.PlayerLeft -> state.copy(
                    lastActionMessage = "${event.name} left (${event.reason}).",
                )
                is ParsedServerEvent.Go -> state.copy(
                    lastActionMessage = "Game started!",
                    errorMessage = null,
                )
                else -> state
            }
        }
    }

    fun startMockMatch(roomConfig: RoomConfig, lobbyPlayers: List<Player>) {
        // Never overwrite authoritative remote state with mock data.
        if (isRemote) return
        val activePlayers = if (lobbyPlayers.size >= 2) lobbyPlayers else MockGameData.defaultLobbyPlayers
        val localIdx = activePlayers.indexOfFirst { it.isLocalPlayer }.coerceAtLeast(0)
        val initialHand = MockGameData.initialHand
        val updatedPlayers = activePlayers.mapIndexed { index, p ->
            when {
                p.isLocalPlayer -> p.copy(cardCount = initialHand.size, isCatchable = false, hasCalledUno = false)
                index == 1 -> p.copy(cardCount = 1, isCatchable = true, hasCalledUno = false)
                else -> p.copy(cardCount = (3 + (index % 4)), isCatchable = false, hasCalledUno = false)
            }
        }
        _uiState.value = GameTableUiState(
            roomCode = roomConfig.roomCode,
            stackRuleEnabled = roomConfig.stackDrawCards,
            turnTimerSeconds = roomConfig.turnTimerSeconds,
            players = updatedPlayers,
            activePlayerIndex = localIdx,
            direction = PlayDirection.CLOCKWISE,
            topCard = MockGameData.initialTopCard,
            previousCard = MockGameData.initialPreviousCard,
            activeColor = MockGameData.initialTopCard.color,
            localHand = initialHand,
            drawPileCount = 72 - updatedPlayers.sumOf { it.cardCount },
            lastActionMessage = "Your turn! Match ${MockGameData.initialTopCard.color.displayName} or ${MockGameData.initialTopCard.value.symbol}.",
        )
    }

    fun playCard(card: UnoCard) {
        val state = _uiState.value
        if (isRemote) {
            if (state.actions.mustChooseColor) {
                _uiState.update { it.copy(lastActionMessage = "Choose the starter color first.") }
                return
            }
            if (card.id !in state.actions.playableCardIds) {
                _uiState.update { it.copy(lastActionMessage = "That card is not playable right now.") }
                return
            }
            if (card.value.isWild) {
                _uiState.update {
                    it.copy(
                        pendingWildCard = card,
                        showWildColorPicker = true,
                        isStarterColorChoice = false,
                        lastActionMessage = "Pick a color for your ${card.value.label}.",
                    )
                }
                return
            }
            viewModelScope.launch {
                repository.playCard(card.id)
            }
            return
        }

        if (state.pendingPenalty != null) {
            _uiState.update { it.copy(lastActionMessage = "Resolve the incoming draw penalty first.") }
            return
        }
        if (!card.canPlayOn(state.topCard, state.activeColor)) {
            _uiState.update { it.copy(lastActionMessage = "Can't play ${card.contentDescriptionText} on ${state.activeColor.displayName} ${state.topCard.value.symbol}.") }
            return
        }

        val remainingHand = state.localHand.filterNot { it.id == card.id }
        if (card.value.isWild) {
            _uiState.update {
                it.copy(
                    previousCard = state.topCard,
                    topCard = card,
                    localHand = remainingHand,
                    showWildColorPicker = true,
                    pendingWildCard = card,
                    cardsPlayedCount = state.cardsPlayedCount + 1,
                    specialsPlayedCount = state.specialsPlayedCount + 1,
                    lastActionMessage = "Pick the next active color!",
                    players = syncLocalCount(state.players, remainingHand.size, state.hasCalledUnoLocal),
                )
            }
            return
        }

        val newDirection = if (card.value == CardValue.REVERSE) state.direction.toggled() else state.direction
        val actionMsg = when (card.value) {
            CardValue.SKIP -> "Played ${card.contentDescriptionText} — next seat skipped!"
            CardValue.REVERSE -> "Direction reversed to ${if (newDirection == PlayDirection.CLOCKWISE) "clockwise" else "counter-clockwise"}!"
            CardValue.DRAW_TWO -> "Played ${card.contentDescriptionText} — +2 sent to next seat!"
            else -> "Played ${card.contentDescriptionText}."
        }
        val unoAlert = if (remainingHand.size == 1 && !state.hasCalledUnoLocal) {
            UnoAlertState.OpponentForgotUno("local", "You")
        } else {
            state.unoAlert
        }

        val nextState = state.copy(
            previousCard = state.topCard,
            topCard = card,
            activeColor = card.color,
            localHand = remainingHand,
            direction = newDirection,
            cardsPlayedCount = state.cardsPlayedCount + 1,
            specialsPlayedCount = state.specialsPlayedCount + if (card.value.isSpecial) 1 else 0,
            lastActionMessage = actionMsg,
            unoAlert = unoAlert,
            players = syncLocalCount(state.players, remainingHand.size, state.hasCalledUnoLocal),
        )
        _uiState.value = if (remainingHand.isEmpty()) finalizeMatch(nextState) else nextState
    }

    fun selectWildColor(color: CardColor) {
        if (!color.isPlayableColorChoice) return
        val state = _uiState.value
        if (isRemote) {
            if (state.isStarterColorChoice || state.actions.mustChooseColor) {
                viewModelScope.launch {
                    repository.chooseStarterColor(color)
                }
                return
            }
            val pendingCard = state.pendingWildCard ?: return
            _uiState.update {
                it.copy(
                    showWildColorPicker = false,
                    pendingWildCard = null,
                )
            }
            viewModelScope.launch {
                repository.playCard(cardId = pendingCard.id, color = color)
            }
            return
        }

        val wasDrawFour = state.pendingWildCard?.value == CardValue.WILD_DRAW_FOUR
        val nextState = state.copy(
            activeColor = color,
            showWildColorPicker = false,
            pendingWildCard = null,
            lastActionMessage = if (wasDrawFour) {
                "Wild Draw Four! Active color set to ${color.displayName}."
            } else {
                "Color changed to ${color.displayName}!"
            },
        )
        _uiState.value = if (nextState.localHand.isEmpty()) finalizeMatch(nextState) else nextState
    }

    fun dismissWildPicker() {
        val state = _uiState.value
        if (isRemote) {
            // Server requires choosing starter color when starter card is Wild.
            if (state.isStarterColorChoice || state.actions.mustChooseColor) return
            _uiState.update { it.copy(showWildColorPicker = false, pendingWildCard = null) }
            return
        }
        val card = state.pendingWildCard
        if (card != null) {
            val restoredHand = listOf(card) + state.localHand
            _uiState.update {
                it.copy(
                    showWildColorPicker = false,
                    pendingWildCard = null,
                    topCard = state.previousCard,
                    localHand = restoredHand,
                    players = syncLocalCount(state.players, restoredHand.size, state.hasCalledUnoLocal),
                    lastActionMessage = "Wild card returned to your hand.",
                )
            }
        } else {
            _uiState.update { it.copy(showWildColorPicker = false) }
        }
    }

    fun drawCard() {
        val state = _uiState.value
        if (isRemote) {
            if (!state.actions.canDraw) return
            viewModelScope.launch {
                repository.drawCard()
            }
            return
        }
        val drawn = MockGameData.randomMockCard()
        val updatedHand = state.localHand + drawn
        _uiState.update {
            it.copy(
                localHand = updatedHand,
                drawPileCount = (state.drawPileCount - 1).coerceAtLeast(1),
                hasCalledUnoLocal = false,
                players = syncLocalCount(state.players, updatedHand.size, false),
                lastActionMessage = "Drew ${drawn.contentDescriptionText}.",
            )
        }
    }

    fun passTurn() {
        val state = _uiState.value
        if (isRemote) {
            if (!state.actions.canPass) return
            viewModelScope.launch {
                repository.passTurn()
            }
            return
        }
        viewModelScope.launch {
            repository.passTurn()
        }
    }

    fun callUno() {
        val state = _uiState.value
        if (isRemote) {
            if (!state.actions.canCallUno) return
            viewModelScope.launch {
                repository.callUno()
            }
            return
        }
        val localName = state.players.firstOrNull { it.isLocalPlayer }?.name ?: "You"
        _uiState.update {
            it.copy(
                hasCalledUnoLocal = true,
                players = it.players.map { p ->
                    if (p.isLocalPlayer) p.copy(hasCalledUno = true, isCatchable = false) else p
                },
                unoAlert = UnoAlertState.PlayerCalledUno(localName),
                lastActionMessage = "UNO called! You are safe from catches.",
            )
        }
    }

    fun catchOpponent(opponentId: String) {
        val state = _uiState.value
        if (isRemote) {
            if (!state.actions.canCatch) return
            viewModelScope.launch {
                repository.catchUno(opponentId)
            }
            return
        }
        val target = state.players.firstOrNull { it.id == opponentId } ?: return
        val localName = state.players.firstOrNull { it.isLocalPlayer }?.name ?: "You"
        _uiState.update {
            it.copy(
                players = it.players.map { p ->
                    if (p.id == opponentId) {
                        p.copy(cardCount = p.cardCount + 2, isCatchable = false, hasCalledUno = false)
                    } else p
                },
                unoAlert = UnoAlertState.PlayerCaught(caughtName = target.name, catcherName = localName),
                lastActionMessage = "Caught ${target.name}! +2 penalty cards applied.",
            )
        }
    }

    fun dismissUnoAlert() {
        _uiState.update { it.copy(unoAlert = UnoAlertState.None) }
    }

    fun acceptDrawPenalty() {
        val state = _uiState.value
        if (isRemote) {
            if (!state.actions.canChallenge) return
            viewModelScope.launch {
                repository.acceptWildDrawFour()
            }
            return
        }
        val count = state.pendingPenalty?.drawCount ?: return
        val newCards = List(count) { MockGameData.randomMockCard() }
        val updatedHand = state.localHand + newCards
        _uiState.update {
            it.copy(
                localHand = updatedHand,
                drawPileCount = (state.drawPileCount - count).coerceAtLeast(1),
                pendingPenalty = null,
                hasCalledUnoLocal = false,
                players = syncLocalCount(state.players, updatedHand.size, false),
                lastActionMessage = "Drew $count penalty cards.",
            )
        }
    }

    fun stackPenaltyCard() {
        if (isRemote) {
            _uiState.update {
                it.copy(lastActionMessage = "Stacking +2/+4 is not supported on this server.")
            }
            return
        }
        val state = _uiState.value
        val penalty = state.pendingPenalty ?: return
        val matchingCard = when (penalty) {
            is PendingPenalty.DrawTwo -> state.localHand.firstOrNull { it.value == CardValue.DRAW_TWO }
            is PendingPenalty.DrawFour -> state.localHand.firstOrNull { it.value == CardValue.WILD_DRAW_FOUR }
        } ?: return

        val updatedHand = state.localHand.filterNot { it.id == matchingCard.id }
        val addedTotal = when (penalty) {
            is PendingPenalty.DrawTwo -> penalty.stackTotal + 2
            is PendingPenalty.DrawFour -> penalty.stackTotal + 4
        }
        _uiState.update {
            it.copy(
                previousCard = state.topCard,
                topCard = matchingCard,
                activeColor = if (matchingCard.color == CardColor.WILD) state.activeColor else matchingCard.color,
                localHand = updatedHand,
                pendingPenalty = null,
                cardsPlayedCount = state.cardsPlayedCount + 1,
                specialsPlayedCount = state.specialsPlayedCount + 1,
                players = syncLocalCount(state.players, updatedHand.size, state.hasCalledUnoLocal),
                lastActionMessage = "Stacked! +$addedTotal passed to next player.",
            )
        }
    }

    fun challengeDrawFour() {
        val state = _uiState.value
        if (isRemote) {
            if (!state.actions.canChallenge) return
            viewModelScope.launch {
                repository.challengeWildDrawFour()
            }
            return
        }
        val penalty = state.pendingPenalty as? PendingPenalty.DrawFour ?: return
        // Mock bluff challenge resolution: alternating deterministic demo feedback
        val bluffCaught = (state.cardsPlayedCount % 2 == 0)
        if (bluffCaught) {
            _uiState.update {
                it.copy(
                    pendingPenalty = null,
                    lastActionMessage = "Challenge succeeded! ${penalty.sourceName} draws 4 instead.",
                )
            }
        } else {
            val penaltyCards = List(penalty.stackTotal + 2) { MockGameData.randomMockCard() }
            val updatedHand = state.localHand + penaltyCards
            _uiState.update {
                it.copy(
                    pendingPenalty = null,
                    localHand = updatedHand,
                    drawPileCount = (state.drawPileCount - penaltyCards.size).coerceAtLeast(1),
                    players = syncLocalCount(state.players, updatedHand.size, false),
                    lastActionMessage = "Legal play! You drew ${penaltyCards.size} cards.",
                )
            }
        }
    }

    fun nextRound() {
        viewModelScope.launch {
            repository.nextRound()
        }
    }

    fun backToLobby() {
        viewModelScope.launch {
            repository.backToLobby()
        }
    }

    fun leaveRoom() {
        viewModelScope.launch {
            repository.leaveRoom()
        }
    }

    fun clearRevealedHand() {
        repository.clearRevealedHand()
    }

    fun toggleDirectionPreview() {
        if (isRemote) return
        _uiState.update {
            val next = it.direction.toggled()
            it.copy(
                direction = next,
                lastActionMessage = "Turn direction: ${if (next == PlayDirection.CLOCKWISE) "Clockwise" else "Counter-Clockwise"}.",
            )
        }
    }

    fun cycleActiveTurnPreview() {
        if (isRemote) return
        _uiState.update { state ->
            val step = if (state.direction == PlayDirection.CLOCKWISE) 1 else -1
            val nextIndex = Math.floorMod(state.activePlayerIndex + step, state.players.size)
            val nextName = state.players.getOrNull(nextIndex)?.name ?: "Player"
            state.copy(
                activePlayerIndex = nextIndex,
                lastActionMessage = "Active turn moved to $nextName.",
            )
        }
    }

    fun setDemoControlsVisible(visible: Boolean) {
        if (isRemote) return
        _uiState.update { it.copy(showDemoControls = visible) }
    }

    fun triggerWildPickerPreview() {
        if (isRemote) return
        _uiState.update { it.copy(showWildColorPicker = true, showDemoControls = false, pendingPenalty = null) }
    }

    fun triggerDrawTwoPreview() {
        if (isRemote) return
        val source = _uiState.value.opponents.firstOrNull()?.name ?: "Maya"
        _uiState.update {
            it.copy(
                pendingPenalty = PendingPenalty.DrawTwo(stackTotal = 2, sourceName = source),
                showDemoControls = false,
                showWildColorPicker = false,
            )
        }
    }

    fun triggerDrawFourPreview() {
        if (isRemote) return
        val source = _uiState.value.opponents.firstOrNull()?.name ?: "Rohan"
        _uiState.update {
            it.copy(
                pendingPenalty = PendingPenalty.DrawFour(stackTotal = 4, sourceName = source, canChallenge = true),
                showDemoControls = false,
                showWildColorPicker = false,
            )
        }
    }

    fun triggerUnoCatchPreview() {
        if (isRemote) return
        val opponent = _uiState.value.opponents.firstOrNull() ?: return
        _uiState.update { state ->
            state.copy(
                players = state.players.map {
                    if (it.id == opponent.id) it.copy(cardCount = 1, isCatchable = true, hasCalledUno = false) else it
                },
                unoAlert = UnoAlertState.OpponentForgotUno(opponent.id, opponent.name),
                showDemoControls = false,
                lastActionMessage = "${opponent.name} forgot to call UNO! Tap CATCH!",
            )
        }
    }

    fun triggerMatchResults() {
        if (isRemote) return
        _uiState.update { finalizeMatch(it.copy(showDemoControls = false, pendingPenalty = null, showWildColorPicker = false)) }
    }

    fun consumeResultsNavigation() {
        _uiState.update { it.copy(shouldNavigateToResults = false) }
    }

    private fun syncLocalCount(players: List<Player>, count: Int, hasCalledUno: Boolean): List<Player> {
        return players.map {
            if (it.isLocalPlayer) {
                it.copy(
                    cardCount = count,
                    hasCalledUno = hasCalledUno && count == 1,
                    isCatchable = count == 1 && !hasCalledUno,
                )
            } else it
        }
    }

    private fun finalizeMatch(state: GameTableUiState): GameTableUiState {
        return state.copy(
            standings = MockGameData.buildMockStandings(state.players, state.localHand.size),
            matchStats = MockGameData.buildMatchStats(state.cardsPlayedCount, state.specialsPlayedCount),
            shouldNavigateToResults = true,
        )
    }

    companion object {
        fun factory(repository: UnoRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(GameViewModel::class.java))
                    return GameViewModel(repository) as T
                }
            }
    }
}
