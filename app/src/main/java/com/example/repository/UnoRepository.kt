package com.example.repository

import com.example.model.CardColor
import com.example.network.ConnectionState
import com.example.network.dto.ParsedServerEvent
import com.example.network.mapper.MappedServerSnapshot
import com.example.network.mapper.RevealedHand
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

enum class RepositoryMode {
    MOCK,
    REMOTE,
}

data class RepositoryError(
    val code: String,
    val message: String,
    val action: String? = null,
)

/**
 * Outcome returned by repository commands.
 * Deliberately excludes session tokens so credentials never leak into ViewModels or UI state.
 */
sealed class RepositoryCommandResult {
    data object Success : RepositoryCommandResult()
    data class SessionEstablished(val roomCode: String, val playerId: String) : RepositoryCommandResult()
    data class Failure(val code: String, val message: String) : RepositoryCommandResult()
}

/**
 * Abstraction over mock (offline) and remote (`jackerle/uno` WebSocket) game data sources.
 * Keeps ViewModels decoupled from transport details and ensures authoritative server state
 * drives remote mode without leaking session tokens.
 */
interface UnoRepository {
    val mode: RepositoryMode
    val connectionState: StateFlow<ConnectionState>
    val snapshot: StateFlow<MappedServerSnapshot?>
    val events: SharedFlow<ParsedServerEvent>
    val revealedHand: StateFlow<RevealedHand?>
    val errors: SharedFlow<RepositoryError>
    val sessionExpired: SharedFlow<Unit>
    val clockOffsetMs: StateFlow<Long>
    val isActionInFlight: StateFlow<Boolean>

    fun connect()
    fun disconnect()
    fun clearRevealedHand()

    suspend fun createRoom(name: String, avatar: String, maxPlayers: Int): RepositoryCommandResult
    suspend fun joinRoom(name: String, avatar: String, code: String): RepositoryCommandResult
    suspend fun setReady(ready: Boolean): RepositoryCommandResult
    suspend fun updateSettings(
        maxPlayers: Int? = null,
        turnTime: Int? = null,
        targetScore: Int? = null,
    ): RepositoryCommandResult
    suspend fun addBot(): RepositoryCommandResult
    suspend fun kickPlayer(playerId: String): RepositoryCommandResult
    suspend fun startGame(): RepositoryCommandResult
    suspend fun playCard(cardId: String, color: CardColor? = null): RepositoryCommandResult
    suspend fun drawCard(): RepositoryCommandResult
    suspend fun passTurn(): RepositoryCommandResult
    suspend fun callUno(): RepositoryCommandResult
    suspend fun catchUno(targetId: String): RepositoryCommandResult
    suspend fun challengeWildDrawFour(): RepositoryCommandResult
    suspend fun acceptWildDrawFour(): RepositoryCommandResult
    suspend fun chooseStarterColor(color: CardColor): RepositoryCommandResult
    suspend fun nextRound(): RepositoryCommandResult
    suspend fun backToLobby(): RepositoryCommandResult
    suspend fun leaveRoom(): RepositoryCommandResult
}
