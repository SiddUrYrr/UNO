package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.MockGameData
import com.example.model.Player
import com.example.model.RoomConfig
import com.example.model.SampleRoom
import com.example.network.ConnectionState
import com.example.network.DisconnectReason
import com.example.network.UnoServerConfig
import com.example.network.mapper.MappedServerSnapshot
import com.example.network.mapper.RoomPhase
import com.example.network.mapper.UnoDtoMapper
import com.example.repository.MockUnoRepository
import com.example.repository.RepositoryCommandResult
import com.example.repository.RepositoryMode
import com.example.repository.UnoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LobbyUiState(
    val roomConfig: RoomConfig = RoomConfig(),
    val joinCodeInput: String = "",
    val joinError: String? = null,
    val players: List<Player> = MockGameData.defaultLobbyPlayers,
    val sampleRooms: List<SampleRoom> = MockGameData.sampleRooms,
    val statusBanner: String? = null,
    // Phase 2B additive state (preserves all Phase 1 fields and behavior)
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val isRemoteMode: Boolean = false,
    val isActionInFlight: Boolean = false,
    val phase: RoomPhase = RoomPhase.LOBBY,
    val targetScore: Int = 0,
    val sessionTerminatedReason: DisconnectReason? = null,
    val lastError: String? = null,
) {
    val localPlayer: Player? get() = players.firstOrNull { it.isLocalPlayer }
    val isLocalHost: Boolean get() = localPlayer?.isHost == true
    val readyCount: Int get() = players.count { it.isReady }
    val canStartGame: Boolean
        get() = if (isRemoteMode) {
            isLocalHost &&
                phase == RoomPhase.LOBBY &&
                players.size >= 2 &&
                players.filterNot { it.isHost }.all { it.isReady }
        } else {
            players.size >= 2 && readyCount >= 2
        }
}

class LobbyViewModel(
    private val repository: UnoRepository = MockUnoRepository(),
) : ViewModel() {

    private val isRemote: Boolean = repository.mode == RepositoryMode.REMOTE

    private val _uiState = MutableStateFlow(
        LobbyUiState(
            players = if (isRemote) emptyList() else MockGameData.defaultLobbyPlayers,
            sampleRooms = if (isRemote) emptyList() else MockGameData.sampleRooms,
            isRemoteMode = isRemote,
            connectionState = repository.connectionState.value,
        ),
    )
    val uiState: StateFlow<LobbyUiState> = _uiState.asStateFlow()

    private var localPlayerName: String = "Aarav"
    private var localServerAvatar: String = "fox"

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
                        statusBanner = when (conn) {
                            is ConnectionState.Reconnecting -> "Reconnecting (attempt ${conn.attempt})..."
                            is ConnectionState.Connecting -> "Connecting to server..."
                            is ConnectionState.Connected -> if (conn.isReconnecting) "Reconnected" else state.statusBanner
                            is ConnectionState.Terminated -> when (conn.reason) {
                                DisconnectReason.KICKED -> "Removed from room by host."
                                DisconnectReason.REPLACED_ELSEWHERE -> "Session opened on another device."
                                DisconnectReason.MANUAL_DISCONNECT -> state.statusBanner
                                DisconnectReason.INVALID_CONFIG -> "Invalid server configuration."
                            }
                            ConnectionState.Disconnected -> state.statusBanner
                        },
                    )
                }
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
            repository.isActionInFlight.collect { inFlight ->
                _uiState.update { it.copy(isActionInFlight = inFlight) }
            }
        }
        viewModelScope.launch {
            repository.errors.collect { err ->
                _uiState.update {
                    it.copy(
                        lastError = err.message,
                        joinError = if (err.action == "join") err.message else it.joinError,
                        statusBanner = err.message,
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.sessionExpired.collect {
                _uiState.update {
                    it.copy(
                        players = emptyList(),
                        phase = RoomPhase.LOBBY,
                        lastError = "Your session expired. Please create or join a room.",
                        statusBanner = "Session expired.",
                    )
                }
            }
        }
    }

    private fun applyRemoteSnapshot(snapshot: MappedServerSnapshot) {
        _uiState.update { state ->
            state.copy(
                roomConfig = snapshot.roomConfig,
                players = snapshot.players,
                phase = snapshot.phase,
                joinError = null,
                lastError = null,
                sessionTerminatedReason = null,
            )
        }
    }

    fun connect() {
        repository.connect()
    }

    fun disconnect() {
        repository.disconnect()
    }

    fun syncLocalPlayerProfile(name: String, avatarIndex: Int) {
        val (color, icon) = MockGameData.avatarPalette.getOrElse(avatarIndex) {
            MockGameData.avatarPalette.first()
        }
        val cleanName = if (isRemote) {
            UnoServerConfig.sanitizeDisplayName(name).ifBlank { "Player" }
        } else {
            name.trim().ifBlank { "Player" }
        }
        localPlayerName = cleanName
        localServerAvatar = UnoDtoMapper.toServerAvatar(icon)

        if (!isRemote) {
            _uiState.update { state ->
                state.copy(
                    players = state.players.map {
                        if (it.isLocalPlayer) it.copy(name = cleanName, avatarColor = color, avatarIcon = icon) else it
                    },
                )
            }
        }
    }

    fun updateRoomName(name: String) {
        // Server does not store room names; keep local config editable in mock mode only.
        if (isRemote) return
        _uiState.update { it.copy(roomConfig = it.roomConfig.copy(roomName = name.take(28))) }
    }

    fun updateMaxPlayers(count: Int) {
        val clamped = count.coerceIn(2, 8)
        if (isRemote && _uiState.value.players.isNotEmpty()) {
            if (!_uiState.value.isLocalHost) return
            viewModelScope.launch {
                repository.updateSettings(maxPlayers = clamped)
            }
            return
        }
        _uiState.update { state ->
            val trimmedPlayers = if (!isRemote && state.players.size > clamped) {
                state.players.take(clamped)
            } else {
                state.players
            }
            state.copy(
                roomConfig = state.roomConfig.copy(maxPlayers = clamped),
                players = trimmedPlayers,
            )
        }
    }

    fun updateTurnTimer(seconds: Int) {
        if (isRemote) {
            val valid = if (seconds in UnoServerConfig.ALLOWED_TURN_TIMES) seconds else return
            if (_uiState.value.players.isNotEmpty()) {
                if (!_uiState.value.isLocalHost) return
                viewModelScope.launch {
                    repository.updateSettings(turnTime = valid)
                }
                return
            }
            _uiState.update { it.copy(roomConfig = it.roomConfig.copy(turnTimerSeconds = valid)) }
            return
        }
        _uiState.update { it.copy(roomConfig = it.roomConfig.copy(turnTimerSeconds = seconds)) }
    }

    fun updateTargetScore(score: Int) {
        if (isRemote) {
            val valid = if (score in UnoServerConfig.ALLOWED_TARGET_SCORES) score else return
            if (_uiState.value.players.isNotEmpty()) {
                if (!_uiState.value.isLocalHost) return
                viewModelScope.launch {
                    repository.updateSettings(targetScore = valid)
                }
                return
            }
            _uiState.update { it.copy(targetScore = valid) }
            return
        }
        _uiState.update { it.copy(targetScore = score) }
    }

    fun toggleStackDrawCards() {
        // Unsupported on jackerle/uno backend.
        if (isRemote) return
        _uiState.update {
            it.copy(roomConfig = it.roomConfig.copy(stackDrawCards = !it.roomConfig.stackDrawCards))
        }
    }

    fun toggleJumpIn() {
        // Unsupported on jackerle/uno backend.
        if (isRemote) return
        _uiState.update {
            it.copy(roomConfig = it.roomConfig.copy(jumpInEnabled = !it.roomConfig.jumpInEnabled))
        }
    }

    fun toggleSevenZero() {
        // Unsupported on jackerle/uno backend.
        if (isRemote) return
        _uiState.update {
            it.copy(roomConfig = it.roomConfig.copy(sevenZeroSwap = !it.roomConfig.sevenZeroSwap))
        }
    }

    fun togglePrivateRoom() {
        // Unsupported on jackerle/uno backend.
        if (isRemote) return
        _uiState.update {
            it.copy(roomConfig = it.roomConfig.copy(isPrivate = !it.roomConfig.isPrivate))
        }
    }

    fun createRoom() {
        if (isRemote) {
            val currentState = _uiState.value
            val maxPlayers = currentState.roomConfig.maxPlayers.coerceIn(2, 8)
            val desiredTurnTime = currentState.roomConfig.turnTimerSeconds
                .takeIf { it in UnoServerConfig.ALLOWED_TURN_TIMES }
            val desiredTargetScore = currentState.targetScore
                .takeIf { it in UnoServerConfig.ALLOWED_TARGET_SCORES }
            _uiState.update { it.copy(lastError = null, sessionTerminatedReason = null) }
            viewModelScope.launch {
                val result = repository.createRoom(
                    name = localPlayerName,
                    avatar = localServerAvatar,
                    maxPlayers = maxPlayers,
                )
                if (result is RepositoryCommandResult.SessionEstablished) {
                    _uiState.update {
                        it.copy(
                            roomConfig = it.roomConfig.copy(roomCode = result.roomCode, roomName = result.roomCode),
                            statusBanner = "Room ${result.roomCode} created.",
                        )
                    }
                    if ((desiredTurnTime != null && desiredTurnTime != 30) ||
                        (desiredTargetScore != null && desiredTargetScore != 0)
                    ) {
                        repository.updateSettings(
                            turnTime = desiredTurnTime,
                            targetScore = desiredTargetScore,
                        )
                    }
                }
            }
            return
        }
        val code = MockGameData.generateRoomCode()
        _uiState.update { state ->
            val cleanName = state.roomConfig.roomName.trim().ifBlank { "UNO Night" }
            val updatedPlayers = state.players.map {
                if (it.isLocalPlayer) it.copy(isHost = true, isReady = true) else it
            }
            state.copy(
                roomConfig = state.roomConfig.copy(roomName = cleanName, roomCode = code),
                players = updatedPlayers,
                statusBanner = "Mock room $code created locally",
            )
        }
    }

    fun prepareQuickOnlineLobby() {
        // No public quick-match endpoint exists on jackerle/uno.
        if (isRemote) return
        _uiState.update { state ->
            state.copy(
                roomConfig = RoomConfig(
                    roomName = "Quick Match Lobby",
                    roomCode = "UNO842",
                    maxPlayers = 6,
                    turnTimerSeconds = 30,
                    stackDrawCards = true,
                    isPrivate = false,
                ),
                players = MockGameData.defaultLobbyPlayers,
                statusBanner = null,
            )
        }
    }

    fun updateJoinCode(raw: String) {
        val cleaned = if (isRemote) {
            UnoServerConfig.normalizeRoomCode(raw)
        } else {
            raw.uppercase().filter { it.isLetterOrDigit() }.take(8)
        }
        _uiState.update { it.copy(joinCodeInput = cleaned, joinError = null) }
    }

    fun tryJoinRoom(explicitCode: String? = null): Boolean {
        val targetCode = (explicitCode ?: _uiState.value.joinCodeInput).trim().uppercase()
        if (isRemote) {
            val normalized = UnoServerConfig.normalizeRoomCode(targetCode)
            if (!UnoServerConfig.isValidRoomCode(normalized)) {
                _uiState.update { it.copy(joinError = "Enter a valid 5-character room code.") }
                return false
            }
            _uiState.update {
                it.copy(
                    joinCodeInput = normalized,
                    joinError = null,
                    lastError = null,
                    sessionTerminatedReason = null,
                )
            }
            viewModelScope.launch {
                val result = repository.joinRoom(
                    name = localPlayerName,
                    avatar = localServerAvatar,
                    code = normalized,
                )
                if (result is RepositoryCommandResult.SessionEstablished) {
                    _uiState.update {
                        it.copy(
                            roomConfig = it.roomConfig.copy(roomCode = result.roomCode, roomName = result.roomCode),
                            statusBanner = "Joined room ${result.roomCode}.",
                        )
                    }
                }
            }
            return true
        }

        if (targetCode.length !in 4..8) {
            _uiState.update { it.copy(joinError = "Enter a 4 to 8 character room code.") }
            return false
        }
        val sampleMatch = MockGameData.sampleRooms.firstOrNull { it.code == targetCode }
        _uiState.update { state ->
            val roomName = sampleMatch?.name ?: "Lobby $targetCode"
            val maxPlayers = sampleMatch?.maxPlayers ?: 6
            val players = if (sampleMatch != null) {
                val base = MockGameData.defaultLobbyPlayers + MockGameData.extraDemoPlayers
                base.take(sampleMatch.currentPlayers.coerceIn(2, maxPlayers))
            } else {
                MockGameData.defaultLobbyPlayers
            }
            state.copy(
                joinCodeInput = targetCode,
                joinError = null,
                roomConfig = state.roomConfig.copy(
                    roomName = roomName,
                    roomCode = targetCode,
                    maxPlayers = maxPlayers,
                ),
                players = players,
                statusBanner = "Joined mock lobby $targetCode",
            )
        }
        return true
    }

    fun toggleLocalReady() {
        if (isRemote) {
            val currentlyReady = _uiState.value.localPlayer?.isReady == true
            viewModelScope.launch {
                repository.setReady(!currentlyReady)
            }
            return
        }
        _uiState.update { state ->
            state.copy(
                players = state.players.map {
                    if (it.isLocalPlayer) it.copy(isReady = !it.isReady) else it
                },
            )
        }
    }

    fun addBot() {
        if (isRemote) {
            if (!_uiState.value.isLocalHost) return
            viewModelScope.launch {
                repository.addBot()
            }
            return
        }
        addDemoPlayer()
    }

    fun kickPlayer(playerId: String) {
        if (isRemote) {
            if (!_uiState.value.isLocalHost) return
            viewModelScope.launch {
                repository.kickPlayer(playerId)
            }
            return
        }
        _uiState.update { state ->
            state.copy(players = state.players.filterNot { it.id == playerId && !it.isLocalPlayer })
        }
    }

    fun startGame() {
        if (isRemote) {
            if (!_uiState.value.canStartGame) return
            viewModelScope.launch {
                repository.startGame()
            }
            return
        }
        viewModelScope.launch {
            repository.startGame()
        }
    }

    fun leaveRoom() {
        viewModelScope.launch {
            repository.leaveRoom()
            if (isRemote) {
                _uiState.update {
                    it.copy(
                        players = emptyList(),
                        phase = RoomPhase.LOBBY,
                        statusBanner = null,
                        lastError = null,
                    )
                }
            }
        }
    }

    fun addDemoPlayer() {
        if (isRemote) {
            addBot()
            return
        }
        _uiState.update { state ->
            if (state.players.size >= state.roomConfig.maxPlayers) return@update state
            val existingIds = state.players.map { it.id }.toSet()
            val candidate = MockGameData.extraDemoPlayers.firstOrNull { it.id !in existingIds }
                ?: return@update state
            state.copy(players = state.players + candidate)
        }
    }

    fun removeDemoPlayer() {
        if (isRemote) {
            val nonLocal = _uiState.value.players.filterNot { it.isLocalPlayer }
            val lastRemovableId = nonLocal.lastOrNull()?.id ?: return
            kickPlayer(lastRemovableId)
            return
        }
        _uiState.update { state ->
            val nonLocal = state.players.filterNot { it.isLocalPlayer }
            if (nonLocal.isEmpty()) return@update state
            val lastRemovableId = nonLocal.last().id
            state.copy(players = state.players.filterNot { it.id == lastRemovableId })
        }
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBanner = null, lastError = null) }
    }

    companion object {
        fun factory(repository: UnoRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(LobbyViewModel::class.java))
                    return LobbyViewModel(repository) as T
                }
            }
    }
}
