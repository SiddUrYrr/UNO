package com.example.repository

import com.example.model.CardColor
import com.example.network.AckResult
import com.example.network.ConnectionState
import com.example.network.DisconnectReason
import com.example.network.UnoServerConfig
import com.example.network.UnoWebSocketClient
import com.example.network.dto.ParsedServerEvent
import com.example.network.dto.ServerMessage
import com.example.network.mapper.MappedServerSnapshot
import com.example.network.mapper.RevealedHand
import com.example.network.mapper.RoomPhase
import com.example.network.mapper.UnoDtoMapper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Internal volatile holder allowing [UnoWebSocketClient]'s `savedTokenProvider`
 * to read the latest session token without exposing it anywhere publicly.
 */
internal class SessionTokenHolder {
    @Volatile
    var token: String? = null
}

/**
 * Remote implementation of [UnoRepository] built directly on top of the existing
 * Phase 2A [UnoWebSocketClient] and [UnoDtoMapper].
 *
 * Security & reliability invariants:
 * - Never creates a second WebSocket implementation.
 * - Never silently falls back to [MockUnoRepository].
 * - Never hardcodes a production server URL.
 * - Never logs or exposes session tokens in UI state, results, errors, or `toString()`.
 * - Guards against duplicate in-flight requests (`create`, `join`, `play`, `draw`, etc.).
 * - Clears persisted session on explicit leave, `kicked`, `replaced` (code 4000), or `SESSION_EXPIRED`.
 * - Enforces monotonic snapshot versions so stale frames never overwrite newer state.
 * - Strictly scopes private `reveal` events to `snapshot.youId`.
 */
class RemoteUnoRepository internal constructor(
    private val webSocketClient: UnoWebSocketClient,
    private val sessionStore: UnoSessionStore,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val tokenHolder: SessionTokenHolder = SessionTokenHolder(),
) : UnoRepository {

    constructor(
        webSocketClient: UnoWebSocketClient,
        sessionStore: UnoSessionStore,
        scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    ) : this(
        webSocketClient = webSocketClient,
        sessionStore = sessionStore,
        scope = scope,
        tokenHolder = SessionTokenHolder(),
    )

    override val mode: RepositoryMode = RepositoryMode.REMOTE

    override val connectionState: StateFlow<ConnectionState> = webSocketClient.connectionState
    override val clockOffsetMs: StateFlow<Long> = webSocketClient.clockOffsetMs

    private val _snapshot = MutableStateFlow<MappedServerSnapshot?>(null)
    override val snapshot: StateFlow<MappedServerSnapshot?> = _snapshot.asStateFlow()

    private val _events = MutableSharedFlow<ParsedServerEvent>(extraBufferCapacity = 64)
    override val events: SharedFlow<ParsedServerEvent> = _events.asSharedFlow()

    private val _revealedHand = MutableStateFlow<RevealedHand?>(null)
    override val revealedHand: StateFlow<RevealedHand?> = _revealedHand.asStateFlow()

    private val _errors = MutableSharedFlow<RepositoryError>(extraBufferCapacity = 32)
    override val errors: SharedFlow<RepositoryError> = _errors.asSharedFlow()

    private val _sessionExpired = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    override val sessionExpired: SharedFlow<Unit> = _sessionExpired.asSharedFlow()

    private val _isActionInFlight = MutableStateFlow(false)
    override val isActionInFlight: StateFlow<Boolean> = _isActionInFlight.asStateFlow()

    private val actionInFlightGuard = AtomicBoolean(false)
    private val sessionExpiredHandled = AtomicBoolean(false)

    init {
        scope.launch {
            sessionStore.sessionFlow.collect { saved ->
                tokenHolder.token = saved?.token
            }
        }
        scope.launch {
            webSocketClient.messages.collect(::handleServerMessage)
        }
        scope.launch {
            webSocketClient.connectionState.collect(::handleConnectionStateChange)
        }
    }

    override fun connect() {
        scope.launch {
            val saved = sessionStore.getSession()
            tokenHolder.token = saved?.token
            webSocketClient.connect()
        }
    }

    override fun disconnect() {
        webSocketClient.disconnect(DisconnectReason.MANUAL_DISCONNECT)
    }

    override fun clearRevealedHand() {
        _revealedHand.value = null
    }

    private fun handleConnectionStateChange(state: ConnectionState) {
        if (state is ConnectionState.Terminated &&
            (state.reason == DisconnectReason.KICKED || state.reason == DisconnectReason.REPLACED_ELSEWHERE)
        ) {
            scope.launch { clearLocalSessionAndState() }
        }
    }

    private suspend fun handleServerMessage(message: ServerMessage) {
        when (message) {
            is ServerMessage.State -> {
                val mapped = UnoDtoMapper.toMappedSnapshot(message.snapshot)
                val current = _snapshot.value
                val isStale = current != null &&
                    current.roomConfig.roomCode == mapped.roomConfig.roomCode &&
                    mapped.version < current.version
                if (isStale) return

                _snapshot.value = mapped
                if (mapped.phase != RoomPhase.PLAYING) {
                    _revealedHand.value = null
                }

                val playersById = mapped.players.associateBy { it.id }
                val parsedEvents = message.parsedEventsForViewer()
                for (event in parsedEvents) {
                    _events.tryEmit(event)
                    val reveal = UnoDtoMapper.toPrivateReveal(
                        event = event,
                        viewerId = mapped.youId,
                        playersById = playersById,
                    )
                    if (reveal != null) {
                        _revealedHand.value = reveal
                    }
                }
            }
            is ServerMessage.Ack -> {
                if (!message.ok && message.error?.code == CODE_SESSION_EXPIRED) {
                    handleSessionExpired(
                        message = message.error.message.ifBlank { "Your session expired. Please join again." },
                    )
                }
            }
            ServerMessage.Kicked -> {
                clearLocalSessionAndState()
                _errors.tryEmit(RepositoryError(CODE_KICKED, "You were kicked from the room."))
            }
            ServerMessage.Replaced -> {
                clearLocalSessionAndState()
                _errors.tryEmit(
                    RepositoryError(
                        CODE_REPLACED,
                        "Your session was resumed on another device.",
                    ),
                )
            }
            is ServerMessage.Pong,
            is ServerMessage.Unknown,
            is ServerMessage.Malformed,
            -> Unit
        }
    }

    private suspend fun handleSessionExpired(message: String) {
        clearLocalSessionAndState()
        if (sessionExpiredHandled.compareAndSet(false, true)) {
            _errors.tryEmit(RepositoryError(CODE_SESSION_EXPIRED, message))
            _sessionExpired.tryEmit(Unit)
        }
    }

    private suspend fun clearLocalSessionAndState() {
        tokenHolder.token = null
        sessionStore.clearSession()
        _snapshot.value = null
        _revealedHand.value = null
    }

    private suspend fun executeGuarded(
        action: String,
        call: suspend () -> AckResult,
        onSuccess: suspend (AckResult.Success) -> RepositoryCommandResult = { RepositoryCommandResult.Success },
    ): RepositoryCommandResult {
        if (!actionInFlightGuard.compareAndSet(false, true)) {
            return RepositoryCommandResult.Failure(
                code = CODE_IN_FLIGHT,
                message = "Another request is already in progress.",
            )
        }
        _isActionInFlight.value = true
        return try {
            when (val ack = call()) {
                is AckResult.Success -> onSuccess(ack)
                is AckResult.Failure -> {
                    if (ack.code == CODE_SESSION_EXPIRED) {
                        handleSessionExpired(ack.message)
                    } else {
                        _errors.tryEmit(RepositoryError(ack.code, ack.message, action = action))
                    }
                    RepositoryCommandResult.Failure(ack.code, ack.message)
                }
            }
        } finally {
            _isActionInFlight.value = false
            actionInFlightGuard.set(false)
        }
    }

    private suspend fun persistSessionFromAck(ack: AckResult.Success): RepositoryCommandResult {
        val code = ack.code?.takeIf { it.isNotBlank() }
        val playerId = ack.playerId?.takeIf { it.isNotBlank() }
        val token = ack.token?.takeIf { it.isNotBlank() }
        if (code == null || playerId == null || token == null) {
            val err = RepositoryError(
                code = "BAD_RESPONSE",
                message = "Server did not return valid session credentials.",
            )
            _errors.tryEmit(err)
            return RepositoryCommandResult.Failure(err.code, err.message)
        }
        tokenHolder.token = token
        sessionExpiredHandled.set(false)
        sessionStore.saveSession(roomCode = code, playerId = playerId, token = token)
        return RepositoryCommandResult.SessionEstablished(roomCode = code, playerId = playerId)
    }

    // --------------------------------------------------------- 18 Protocol Commands

    override suspend fun createRoom(
        name: String,
        avatar: String,
        maxPlayers: Int,
    ): RepositoryCommandResult = executeGuarded(
        action = "create",
        call = { webSocketClient.createRoom(name = name, avatar = avatar, maxPlayers = maxPlayers) },
        onSuccess = ::persistSessionFromAck,
    )

    override suspend fun joinRoom(
        name: String,
        avatar: String,
        code: String,
    ): RepositoryCommandResult {
        val normalized = UnoServerConfig.normalizeRoomCode(code)
        if (!UnoServerConfig.isValidRoomCode(normalized)) {
            val err = RepositoryError(
                code = "BAD_REQUEST",
                message = "Enter a valid 5-character room code.",
                action = "join",
            )
            _errors.tryEmit(err)
            return RepositoryCommandResult.Failure(err.code, err.message)
        }
        return executeGuarded(
            action = "join",
            call = { webSocketClient.joinRoom(name = name, avatar = avatar, code = normalized) },
            onSuccess = ::persistSessionFromAck,
        )
    }

    override suspend fun setReady(ready: Boolean): RepositoryCommandResult = executeGuarded(
        action = "ready",
        call = { webSocketClient.setReady(ready) },
    )

    override suspend fun updateSettings(
        maxPlayers: Int?,
        turnTime: Int?,
        targetScore: Int?,
    ): RepositoryCommandResult = executeGuarded(
        action = "settings",
        call = {
            webSocketClient.updateSettings(
                maxPlayers = maxPlayers,
                turnTime = turnTime,
                targetScore = targetScore,
            )
        },
    )

    override suspend fun addBot(): RepositoryCommandResult = executeGuarded(
        action = "addBot",
        call = { webSocketClient.addBot() },
    )

    override suspend fun kickPlayer(playerId: String): RepositoryCommandResult = executeGuarded(
        action = "kick",
        call = { webSocketClient.kickPlayer(playerId) },
    )

    override suspend fun startGame(): RepositoryCommandResult = executeGuarded(
        action = "start",
        call = { webSocketClient.startGame() },
    )

    override suspend fun playCard(cardId: String, color: CardColor?): RepositoryCommandResult {
        val serverColor = if (color != null) {
            UnoDtoMapper.toServerColor(color)
                ?: return RepositoryCommandResult.Failure(
                    code = "COLOR_REQUIRED",
                    message = "Select Red, Yellow, Green, or Blue.",
                )
        } else {
            null
        }
        return executeGuarded(
            action = "play",
            call = { webSocketClient.playCard(cardId = cardId, color = serverColor) },
        )
    }

    override suspend fun drawCard(): RepositoryCommandResult = executeGuarded(
        action = "draw",
        call = { webSocketClient.drawCard() },
    )

    override suspend fun passTurn(): RepositoryCommandResult = executeGuarded(
        action = "pass",
        call = { webSocketClient.passTurn() },
    )

    override suspend fun callUno(): RepositoryCommandResult = executeGuarded(
        action = "uno",
        call = { webSocketClient.callUno() },
    )

    override suspend fun catchUno(targetId: String): RepositoryCommandResult = executeGuarded(
        action = "catch",
        call = { webSocketClient.catchUno(targetId) },
    )

    override suspend fun challengeWildDrawFour(): RepositoryCommandResult = executeGuarded(
        action = "challenge",
        call = { webSocketClient.challengeWildDrawFour() },
    )

    override suspend fun acceptWildDrawFour(): RepositoryCommandResult = executeGuarded(
        action = "accept",
        call = { webSocketClient.acceptWildDrawFour() },
    )

    override suspend fun chooseStarterColor(color: CardColor): RepositoryCommandResult {
        val serverColor = UnoDtoMapper.toServerColor(color)
            ?: return RepositoryCommandResult.Failure(
                code = "COLOR_REQUIRED",
                message = "Select Red, Yellow, Green, or Blue.",
            )
        return executeGuarded(
            action = "chooseColor",
            call = { webSocketClient.chooseStarterColor(serverColor) },
        )
    }

    override suspend fun nextRound(): RepositoryCommandResult = executeGuarded(
        action = "nextRound",
        call = { webSocketClient.nextRound() },
    )

    override suspend fun backToLobby(): RepositoryCommandResult = executeGuarded(
        action = "backToLobby",
        call = { webSocketClient.backToLobby() },
    )

    override suspend fun leaveRoom(): RepositoryCommandResult = executeGuarded(
        action = "leave",
        call = { webSocketClient.leaveRoom() },
        onSuccess = {
            clearLocalSessionAndState()
            RepositoryCommandResult.Success
        },
    ).also { result ->
        if (result is RepositoryCommandResult.Failure &&
            result.code != CODE_IN_FLIGHT
        ) {
            clearLocalSessionAndState()
        }
    }

    companion object {
        const val CODE_SESSION_EXPIRED = "SESSION_EXPIRED"
        const val CODE_KICKED = "KICKED"
        const val CODE_REPLACED = "REPLACED_ELSEWHERE"
        const val CODE_IN_FLIGHT = "IN_FLIGHT"

        /**
         * Creates a [RemoteUnoRepository] wired to a single [UnoWebSocketClient]
         * using the supplied explicit [serverConfig] (no hardcoded URL).
         */
        fun create(
            serverConfig: UnoServerConfig,
            sessionStore: UnoSessionStore,
            scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
        ): RemoteUnoRepository {
            val tokenHolder = SessionTokenHolder()
            val client = UnoWebSocketClient(
                serverConfig = serverConfig,
                savedTokenProvider = { tokenHolder.token },
                scope = scope,
            )
            return RemoteUnoRepository(
                webSocketClient = client,
                sessionStore = sessionStore,
                scope = scope,
                tokenHolder = tokenHolder,
            )
        }
    }
}
