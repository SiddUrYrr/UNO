package com.example.repository

import com.example.data.MockGameData
import com.example.model.CardColor
import com.example.model.CardValue
import com.example.model.PendingPenalty
import com.example.model.PlayDirection
import com.example.model.Player
import com.example.model.RoomConfig
import com.example.network.ConnectionState
import com.example.network.dto.ParsedServerEvent
import com.example.network.mapper.AuthoritativeActions
import com.example.network.mapper.MappedRoundResult
import com.example.network.mapper.MappedServerSnapshot
import com.example.network.mapper.RevealedHand
import com.example.network.mapper.RoomPhase
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Offline mock implementation of [UnoRepository] backed by [MockGameData].
 * Preserves Phase 1 local development, Compose previews, and offline unit tests
 * without touching any network sockets or backend servers.
 */
class MockUnoRepository : UnoRepository {

    override val mode: RepositoryMode = RepositoryMode.MOCK

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _snapshot = MutableStateFlow<MappedServerSnapshot?>(null)
    override val snapshot: StateFlow<MappedServerSnapshot?> = _snapshot.asStateFlow()

    private val _events = MutableSharedFlow<ParsedServerEvent>(extraBufferCapacity = 32)
    override val events: SharedFlow<ParsedServerEvent> = _events.asSharedFlow()

    private val _revealedHand = MutableStateFlow<RevealedHand?>(null)
    override val revealedHand: StateFlow<RevealedHand?> = _revealedHand.asStateFlow()

    private val _errors = MutableSharedFlow<RepositoryError>(extraBufferCapacity = 16)
    override val errors: SharedFlow<RepositoryError> = _errors.asSharedFlow()

    private val _sessionExpired = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    override val sessionExpired: SharedFlow<Unit> = _sessionExpired.asSharedFlow()

    private val _clockOffsetMs = MutableStateFlow(0L)
    override val clockOffsetMs: StateFlow<Long> = _clockOffsetMs.asStateFlow()

    private val _isActionInFlight = MutableStateFlow(false)
    override val isActionInFlight: StateFlow<Boolean> = _isActionInFlight.asStateFlow()

    private var versionCounter = 0

    override fun connect() {
        // Offline mock mode never opens a network socket.
        _connectionState.value = ConnectionState.Disconnected
    }

    override fun disconnect() {
        _connectionState.value = ConnectionState.Disconnected
    }

    override fun clearRevealedHand() {
        _revealedHand.value = null
    }

    override suspend fun createRoom(
        name: String,
        avatar: String,
        maxPlayers: Int,
    ): RepositoryCommandResult {
        val code = MockGameData.generateRoomCode()
        val cleanName = name.trim().ifBlank { "Player" }
        val clamped = maxPlayers.coerceIn(2, 8)
        val players = MockGameData.defaultLobbyPlayers.take(clamped).map {
            if (it.isLocalPlayer) it.copy(name = cleanName, isHost = true, isReady = true) else it
        }
        val localId = players.firstOrNull { it.isLocalPlayer }?.id ?: "p1"
        _snapshot.value = MappedServerSnapshot(
            roomConfig = RoomConfig(roomName = code, roomCode = code, maxPlayers = clamped),
            phase = RoomPhase.LOBBY,
            hostId = localId,
            youId = localId,
            round = 0,
            serverNow = System.currentTimeMillis(),
            startsAt = null,
            version = ++versionCounter,
            players = players,
            hand = emptyList(),
            actions = AuthoritativeActions(),
            topCard = null,
            discardTail = emptyList(),
            discardCount = 0,
            drawPileCount = 0,
            direction = PlayDirection.CLOCKWISE,
            activeColor = null,
            currentPlayerId = null,
            drawnCardId = null,
            turnEndsAt = null,
            turnDurationMs = 30_000L,
            unoVulnerableId = null,
            pendingPenalty = null,
            roundResult = null,
        )
        _events.tryEmit(ParsedServerEvent.Joined(localId))
        return RepositoryCommandResult.SessionEstablished(roomCode = code, playerId = localId)
    }

    override suspend fun joinRoom(
        name: String,
        avatar: String,
        code: String,
    ): RepositoryCommandResult {
        val cleanCode = code.trim().uppercase()
        if (cleanCode.length !in 4..8) {
            val err = RepositoryError("BAD_REQUEST", "Enter a 4 to 8 character room code.", "join")
            _errors.tryEmit(err)
            return RepositoryCommandResult.Failure(err.code, err.message)
        }
        val cleanName = name.trim().ifBlank { "Player" }
        val sampleMatch = MockGameData.sampleRooms.firstOrNull { it.code == cleanCode }
        val maxPlayers = sampleMatch?.maxPlayers ?: 6
        val basePlayers = if (sampleMatch != null) {
            (MockGameData.defaultLobbyPlayers + MockGameData.extraDemoPlayers)
                .take(sampleMatch.currentPlayers.coerceIn(2, maxPlayers))
        } else {
            MockGameData.defaultLobbyPlayers
        }
        val players = basePlayers.map {
            if (it.isLocalPlayer) it.copy(name = cleanName) else it
        }
        val localId = players.firstOrNull { it.isLocalPlayer }?.id ?: "p1"
        val hostId = players.firstOrNull { it.isHost }?.id ?: players.firstOrNull()?.id
        _snapshot.value = MappedServerSnapshot(
            roomConfig = RoomConfig(
                roomName = sampleMatch?.name ?: "Lobby $cleanCode",
                roomCode = cleanCode,
                maxPlayers = maxPlayers,
            ),
            phase = RoomPhase.LOBBY,
            hostId = hostId,
            youId = localId,
            round = 0,
            serverNow = System.currentTimeMillis(),
            startsAt = null,
            version = ++versionCounter,
            players = players,
            hand = emptyList(),
            actions = AuthoritativeActions(),
            topCard = null,
            discardTail = emptyList(),
            discardCount = 0,
            drawPileCount = 0,
            direction = PlayDirection.CLOCKWISE,
            activeColor = null,
            currentPlayerId = null,
            drawnCardId = null,
            turnEndsAt = null,
            turnDurationMs = 30_000L,
            unoVulnerableId = null,
            pendingPenalty = null,
            roundResult = null,
        )
        _events.tryEmit(ParsedServerEvent.Joined(localId))
        return RepositoryCommandResult.SessionEstablished(roomCode = cleanCode, playerId = localId)
    }

    override suspend fun setReady(ready: Boolean): RepositoryCommandResult {
        val current = _snapshot.value ?: return requireSnapshotError("ready")
        _snapshot.value = current.copy(
            version = ++versionCounter,
            players = current.players.map {
                if (it.id == current.youId) it.copy(isReady = if (it.isHost) true else ready) else it
            },
        )
        return RepositoryCommandResult.Success
    }

    override suspend fun updateSettings(
        maxPlayers: Int?,
        turnTime: Int?,
        targetScore: Int?,
    ): RepositoryCommandResult {
        val current = _snapshot.value ?: return requireSnapshotError("settings")
        val nextMax = maxPlayers?.coerceIn(2, 8) ?: current.roomConfig.maxPlayers
        val nextTurn = turnTime ?: current.roomConfig.turnTimerSeconds
        val nextPlayers = if (current.players.size > nextMax) {
            current.players.take(nextMax)
        } else {
            current.players
        }
        _snapshot.value = current.copy(
            version = ++versionCounter,
            roomConfig = current.roomConfig.copy(
                maxPlayers = nextMax,
                turnTimerSeconds = nextTurn,
            ),
            players = nextPlayers,
        )
        return RepositoryCommandResult.Success
    }

    override suspend fun addBot(): RepositoryCommandResult {
        val current = _snapshot.value ?: return requireSnapshotError("addBot")
        if (current.players.size >= current.roomConfig.maxPlayers) {
            return RepositoryCommandResult.Failure("ROOM_FULL", "Room is full.")
        }
        val existingIds = current.players.map { it.id }.toSet()
        val candidate = MockGameData.extraDemoPlayers.firstOrNull { it.id !in existingIds }
            ?: Player(
                id = "bot_${current.players.size + 1}",
                name = "Bot ${current.players.size + 1}",
                avatarColor = MockGameData.avatarPalette.first().first,
                avatarIcon = MockGameData.avatarPalette.first().second,
                isReady = true,
            )
        _snapshot.value = current.copy(
            version = ++versionCounter,
            players = current.players + candidate.copy(isReady = true),
        )
        _events.tryEmit(ParsedServerEvent.Joined(candidate.id))
        return RepositoryCommandResult.Success
    }

    override suspend fun kickPlayer(playerId: String): RepositoryCommandResult {
        val current = _snapshot.value ?: return requireSnapshotError("kick")
        val target = current.players.firstOrNull { it.id == playerId }
            ?: return RepositoryCommandResult.Failure("NOT_FOUND", "Player not found.")
        if (target.id == current.youId) {
            return RepositoryCommandResult.Failure("BAD_REQUEST", "Cannot kick yourself.")
        }
        _snapshot.value = current.copy(
            version = ++versionCounter,
            players = current.players.filterNot { it.id == playerId },
        )
        _events.tryEmit(ParsedServerEvent.PlayerLeft(target.id, target.name, "kicked"))
        return RepositoryCommandResult.Success
    }

    override suspend fun startGame(): RepositoryCommandResult {
        val current = _snapshot.value ?: return requireSnapshotError("start")
        if (current.players.size < 2) {
            return RepositoryCommandResult.Failure("NOT_ENOUGH_PLAYERS", "Need at least 2 players.")
        }
        val hand = MockGameData.initialHand
        val topCard = MockGameData.initialTopCard
        val players = current.players.mapIndexed { idx, p ->
            when {
                p.isLocalPlayer -> p.copy(cardCount = hand.size, hasCalledUno = false, isCatchable = false)
                idx == 1 -> p.copy(cardCount = 1, hasCalledUno = false, isCatchable = true)
                else -> p.copy(cardCount = 3 + (idx % 4), hasCalledUno = false, isCatchable = false)
            }
        }
        val playable = hand.filter { it.canPlayOn(topCard, topCard.color) }.map { it.id }.toSet()
        _snapshot.value = current.copy(
            phase = RoomPhase.PLAYING,
            round = current.round.coerceAtLeast(1),
            version = ++versionCounter,
            players = players,
            hand = hand,
            topCard = topCard,
            discardTail = listOf(MockGameData.initialPreviousCard, topCard),
            discardCount = 2,
            drawPileCount = (72 - players.sumOf { it.cardCount }).coerceAtLeast(10),
            direction = PlayDirection.CLOCKWISE,
            activeColor = topCard.color,
            currentPlayerId = current.youId,
            actions = AuthoritativeActions(
                isMyTurn = true,
                playableCardIds = playable,
                canDraw = true,
                canCallUno = hand.size <= 2,
                canCatch = players.any { it.isCatchable },
            ),
            roundResult = null,
        )
        _events.tryEmit(ParsedServerEvent.Go)
        return RepositoryCommandResult.Success
    }

    override suspend fun playCard(cardId: String, color: CardColor?): RepositoryCommandResult {
        val current = _snapshot.value ?: return requireSnapshotError("play")
        val card = current.hand.firstOrNull { it.id == cardId }
            ?: return RepositoryCommandResult.Failure("NOT_IN_HAND", "Card not in hand.")
        val nextColor = when {
            card.value.isWild -> {
                if (color == null || !color.isPlayableColorChoice) {
                    return RepositoryCommandResult.Failure("COLOR_REQUIRED", "Choose a color.")
                }
                color
            }
            else -> card.color
        }
        val remaining = current.hand.filterNot { it.id == cardId }
        val nextDir = if (card.value == CardValue.REVERSE) current.direction.toggled() else current.direction
        val nextPlayers = current.players.map {
            if (it.id == current.youId) it.copy(cardCount = remaining.size) else it
        }
        val nextPhase = if (remaining.isEmpty()) RoomPhase.ROUND_END else current.phase
        val result = if (remaining.isEmpty()) {
            MappedRoundResult(
                winnerId = current.youId,
                winnerName = nextPlayers.firstOrNull { it.id == current.youId }?.name ?: "You",
                points = 50,
                reason = "empty_hand",
                targetScore = 0,
                gameOver = true,
                standings = MockGameData.buildMockStandings(nextPlayers, 0),
            )
        } else null

        _snapshot.value = current.copy(
            phase = nextPhase,
            version = ++versionCounter,
            players = nextPlayers,
            hand = remaining,
            topCard = card,
            discardTail = (current.discardTail + card).takeLast(4),
            discardCount = current.discardCount + 1,
            direction = nextDir,
            activeColor = nextColor,
            pendingPenalty = null,
            roundResult = result,
            actions = current.actions.copy(
                playableCardIds = remaining.filter { it.canPlayOn(card, nextColor) }.map { it.id }.toSet(),
                canCallUno = remaining.size <= 2,
            ),
        )
        return RepositoryCommandResult.Success
    }

    override suspend fun drawCard(): RepositoryCommandResult {
        val current = _snapshot.value ?: return requireSnapshotError("draw")
        val drawn = MockGameData.randomMockCard()
        val updatedHand = current.hand + drawn
        val top = current.topCard ?: MockGameData.initialTopCard
        val activeColor = current.activeColor ?: top.color
        _snapshot.value = current.copy(
            version = ++versionCounter,
            hand = updatedHand,
            drawPileCount = (current.drawPileCount - 1).coerceAtLeast(1),
            players = current.players.map {
                if (it.id == current.youId) it.copy(cardCount = updatedHand.size, hasCalledUno = false) else it
            },
            actions = current.actions.copy(
                playableCardIds = updatedHand.filter { it.canPlayOn(top, activeColor) }.map { it.id }.toSet(),
                canPass = true,
            ),
        )
        return RepositoryCommandResult.Success
    }

    override suspend fun passTurn(): RepositoryCommandResult {
        val current = _snapshot.value ?: return requireSnapshotError("pass")
        _snapshot.value = current.copy(
            version = ++versionCounter,
            actions = current.actions.copy(canPass = false),
        )
        _events.tryEmit(ParsedServerEvent.Pass(current.youId))
        return RepositoryCommandResult.Success
    }

    override suspend fun callUno(): RepositoryCommandResult {
        val current = _snapshot.value ?: return requireSnapshotError("uno")
        _snapshot.value = current.copy(
            version = ++versionCounter,
            players = current.players.map {
                if (it.id == current.youId) it.copy(hasCalledUno = true, isCatchable = false) else it
            },
        )
        _events.tryEmit(ParsedServerEvent.Uno(current.youId))
        return RepositoryCommandResult.Success
    }

    override suspend fun catchUno(targetId: String): RepositoryCommandResult {
        val current = _snapshot.value ?: return requireSnapshotError("catch")
        _snapshot.value = current.copy(
            version = ++versionCounter,
            players = current.players.map {
                if (it.id == targetId) it.copy(cardCount = it.cardCount + 2, isCatchable = false) else it
            },
        )
        _events.tryEmit(ParsedServerEvent.Caught(targetId, current.youId))
        return RepositoryCommandResult.Success
    }

    override suspend fun challengeWildDrawFour(): RepositoryCommandResult {
        val current = _snapshot.value ?: return requireSnapshotError("challenge")
        val penalty = current.pendingPenalty as? PendingPenalty.DrawFour
            ?: return RepositoryCommandResult.Failure("NO_PENDING", "No Wild Draw Four to challenge.")
        _snapshot.value = current.copy(
            version = ++versionCounter,
            pendingPenalty = null,
            actions = current.actions.copy(canChallenge = false),
        )
        _events.tryEmit(ParsedServerEvent.Challenge(current.youId, penalty.sourceName, success = true))
        return RepositoryCommandResult.Success
    }

    override suspend fun acceptWildDrawFour(): RepositoryCommandResult {
        val current = _snapshot.value ?: return requireSnapshotError("accept")
        val extraCards = List(4) { MockGameData.randomMockCard() }
        val updatedHand = current.hand + extraCards
        _snapshot.value = current.copy(
            version = ++versionCounter,
            hand = updatedHand,
            drawPileCount = (current.drawPileCount - 4).coerceAtLeast(1),
            pendingPenalty = null,
            players = current.players.map {
                if (it.id == current.youId) it.copy(cardCount = updatedHand.size, hasCalledUno = false) else it
            },
            actions = current.actions.copy(canChallenge = false),
        )
        return RepositoryCommandResult.Success
    }

    override suspend fun chooseStarterColor(color: CardColor): RepositoryCommandResult {
        if (!color.isPlayableColorChoice) {
            return RepositoryCommandResult.Failure("COLOR_REQUIRED", "Choose Red, Yellow, Green, or Blue.")
        }
        val current = _snapshot.value ?: return requireSnapshotError("chooseColor")
        _snapshot.value = current.copy(
            version = ++versionCounter,
            activeColor = color,
            actions = current.actions.copy(mustChooseColor = false),
        )
        return RepositoryCommandResult.Success
    }

    override suspend fun nextRound(): RepositoryCommandResult = startGame()

    override suspend fun backToLobby(): RepositoryCommandResult {
        val current = _snapshot.value ?: return requireSnapshotError("backToLobby")
        _snapshot.value = current.copy(
            phase = RoomPhase.LOBBY,
            version = ++versionCounter,
            hand = emptyList(),
            topCard = null,
            pendingPenalty = null,
            roundResult = null,
            actions = AuthoritativeActions(),
        )
        _events.tryEmit(ParsedServerEvent.Lobby)
        return RepositoryCommandResult.Success
    }

    override suspend fun leaveRoom(): RepositoryCommandResult {
        _snapshot.value = null
        _revealedHand.value = null
        return RepositoryCommandResult.Success
    }

    private fun requireSnapshotError(action: String): RepositoryCommandResult.Failure =
        RepositoryCommandResult.Failure("NOT_IN_ROOM", "No active mock room for $action.")
}
