package com.example.network.dto

import com.squareup.moshi.JsonClass

/**
 * Nested payload models received from the jackerle/uno server.
 * Field names match `server/rooms.js` and `server/engine/game.js` verbatim.
 */

@JsonClass(generateAdapter = true)
data class ServerErrorDto(
    val code: String,
    val message: String,
)

@JsonClass(generateAdapter = true)
data class ServerCardDto(
    val id: String,
    val color: String,
    val value: String,
)

@JsonClass(generateAdapter = true)
data class ServerSettingsDto(
    val maxPlayers: Int,
    val turnTime: Int,
    val targetScore: Int,
)

@JsonClass(generateAdapter = true)
data class ServerPlayerDto(
    val id: String,
    val name: String,
    val avatar: String,
    val isBot: Boolean,
    val connected: Boolean,
    val ready: Boolean,
    val isHost: Boolean,
    val score: Int,
    val cardCount: Int,
    val unoCalled: Boolean,
)

@JsonClass(generateAdapter = true)
data class ServerPendingDto(
    val type: String,
    val playerId: String,
    val offenderId: String? = null,
    val prevColor: String? = null,
)

@JsonClass(generateAdapter = true)
data class ServerGameDto(
    val order: List<String> = emptyList(),
    val currentPlayerId: String? = null,
    val direction: Int = 1,
    val currentColor: String? = null,
    val topCard: ServerCardDto? = null,
    val discardTail: List<ServerCardDto> = emptyList(),
    val discardCount: Int = 0,
    val drawCount: Int = 0,
    val pending: ServerPendingDto? = null,
    val unoVulnerableId: String? = null,
    val turnEndsAt: Long? = null,
    val turnDuration: Long = 0L,
    val drawnCardId: String? = null,
    val winnerId: String? = null,
)

@JsonClass(generateAdapter = true)
data class ServerActionsDto(
    val isMyTurn: Boolean = false,
    val playable: List<String> = emptyList(),
    val canDraw: Boolean = false,
    val canPass: Boolean = false,
    val canCallUno: Boolean = false,
    val canChallenge: Boolean = false,
    val mustChooseColor: Boolean = false,
    val canCatch: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class ServerStandingDto(
    val id: String,
    val name: String,
    val avatar: String,
    val score: Int,
    val cards: List<ServerCardDto> = emptyList(),
    val handPoints: Int = 0,
)

@JsonClass(generateAdapter = true)
data class ServerRoundResultDto(
    val winnerId: String? = null,
    val winnerName: String,
    val points: Int,
    val reason: String,
    val targetScore: Int,
    val gameOver: Boolean,
    val standings: List<ServerStandingDto> = emptyList(),
)

/**
 * Union DTO representing any entry in `state.events[]` or `state.log[]`.
 * Use [ParsedServerEvent.fromDto] for type-safe event handling.
 */
@JsonClass(generateAdapter = true)
data class ServerEventDto(
    val type: String,
    val playerId: String? = null,
    val targetId: String? = null,
    val offenderId: String? = null,
    val dealerId: String? = null,
    val winnerId: String? = null,
    val by: String? = null,
    val to: String? = null,
    val name: String? = null,
    val reason: String? = null,
    val card: ServerCardDto? = null,
    val starter: ServerCardDto? = null,
    val cards: List<ServerCardDto>? = null,
    val color: String? = null,
    val count: Int? = null,
    val handSize: Int? = null,
    val round: Int? = null,
    val direction: Int? = null,
    val points: Int? = null,
    val success: Boolean? = null,
    val at: Long? = null,
)

@JsonClass(generateAdapter = true)
data class ServerStateSnapshotDto(
    val code: String,
    val phase: String,
    val hostId: String? = null,
    val youId: String,
    val settings: ServerSettingsDto,
    val round: Int,
    val serverNow: Long,
    val startsAt: Long? = null,
    val version: Int,
    val players: List<ServerPlayerDto> = emptyList(),
    val log: List<ServerEventDto> = emptyList(),
    val roundResult: ServerRoundResultDto? = null,
    val game: ServerGameDto? = null,
    val hand: List<ServerCardDto> = emptyList(),
    val actions: ServerActionsDto? = null,
)

/**
 * Type-safe representation of every verified event in `state.events[]`.
 * See docs/ORIGINAL_PROTOCOL.md Section 6.
 */
sealed class ParsedServerEvent {
    data class Joined(val playerId: String?) : ParsedServerEvent()
    data class PlayerLeft(val playerId: String, val name: String, val reason: String) : ParsedServerEvent()
    data class Disconnected(val playerId: String) : ParsedServerEvent()
    data class Reconnected(val playerId: String) : ParsedServerEvent()
    data class HostChanged(val playerId: String) : ParsedServerEvent()
    data object Lobby : ParsedServerEvent()
    data class RoundStart(val round: Int) : ParsedServerEvent()
    data class Deal(val dealerId: String, val handSize: Int, val starter: ServerCardDto) : ParsedServerEvent()
    data object Go : ParsedServerEvent()
    data class Turn(val playerId: String) : ParsedServerEvent()
    data class Play(val playerId: String, val card: ServerCardDto, val color: String) : ParsedServerEvent()
    data class Draw(
        val playerId: String,
        val count: Int,
        val reason: String,
        val cards: List<ServerCardDto>?,
    ) : ParsedServerEvent()
    data class Pass(val playerId: String) : ParsedServerEvent()
    data class Skip(val playerId: String) : ParsedServerEvent()
    data class Reverse(val direction: Int) : ParsedServerEvent()
    data class Uno(val playerId: String) : ParsedServerEvent()
    data class Caught(val playerId: String, val by: String) : ParsedServerEvent()
    data class Wild4Pending(val playerId: String, val offenderId: String) : ParsedServerEvent()
    data class Challenge(val playerId: String, val offenderId: String, val success: Boolean) : ParsedServerEvent()
    /**
     * Private event: only the challenger (`to`) should receive or display `cards`.
     */
    data class Reveal(val to: String, val playerId: String, val cards: List<ServerCardDto>) : ParsedServerEvent()
    data class ColorChosen(val playerId: String, val color: String) : ParsedServerEvent()
    data class Reshuffle(val count: Int) : ParsedServerEvent()
    data class Timeout(val playerId: String) : ParsedServerEvent()
    data class Left(val playerId: String) : ParsedServerEvent()
    data class RoundEnd(val winnerId: String?, val points: Int, val reason: String) : ParsedServerEvent()
    data class Unknown(val type: String) : ParsedServerEvent()

    companion object {
        /**
         * Parses a raw [ServerEventDto] into a [ParsedServerEvent].
         * If [viewerId] is provided, private [Reveal] events addressed to a different player
         * are suppressed (`null`), and `draw.cards` are stripped if not owned by [viewerId].
         */
        fun fromDto(dto: ServerEventDto, viewerId: String? = null): ParsedServerEvent? = when (dto.type) {
            "joined" -> Joined(playerId = dto.playerId)
            "playerLeft" -> if (dto.playerId != null && dto.name != null && dto.reason != null) {
                PlayerLeft(dto.playerId, dto.name, dto.reason)
            } else Unknown(dto.type)
            "disconnected" -> dto.playerId?.let { Disconnected(it) } ?: Unknown(dto.type)
            "reconnected" -> dto.playerId?.let { Reconnected(it) } ?: Unknown(dto.type)
            "host" -> dto.playerId?.let { HostChanged(it) } ?: Unknown(dto.type)
            "lobby" -> Lobby
            "roundStart" -> dto.round?.let { RoundStart(it) } ?: Unknown(dto.type)
            "deal" -> if (dto.dealerId != null && dto.handSize != null && dto.starter != null) {
                Deal(dto.dealerId, dto.handSize, dto.starter)
            } else Unknown(dto.type)
            "go" -> Go
            "turn" -> dto.playerId?.let { Turn(it) } ?: Unknown(dto.type)
            "play" -> if (dto.playerId != null && dto.card != null && dto.color != null) {
                Play(dto.playerId, dto.card, dto.color)
            } else Unknown(dto.type)
            "draw" -> if (dto.playerId != null && dto.count != null && dto.reason != null) {
                val safeCards = if (viewerId == null || viewerId == dto.playerId) dto.cards else null
                Draw(dto.playerId, dto.count, dto.reason, safeCards)
            } else Unknown(dto.type)
            "pass" -> dto.playerId?.let { Pass(it) } ?: Unknown(dto.type)
            "skip" -> dto.playerId?.let { Skip(it) } ?: Unknown(dto.type)
            "reverse" -> dto.direction?.let { Reverse(it) } ?: Unknown(dto.type)
            "uno" -> dto.playerId?.let { Uno(it) } ?: Unknown(dto.type)
            "caught" -> if (dto.playerId != null && dto.by != null) {
                Caught(dto.playerId, dto.by)
            } else Unknown(dto.type)
            "wild4Pending" -> if (dto.playerId != null && dto.offenderId != null) {
                Wild4Pending(dto.playerId, dto.offenderId)
            } else Unknown(dto.type)
            "challenge" -> if (dto.playerId != null && dto.offenderId != null && dto.success != null) {
                Challenge(dto.playerId, dto.offenderId, dto.success)
            } else Unknown(dto.type)
            "reveal" -> {
                if (dto.to != null && dto.playerId != null) {
                    if (viewerId != null && dto.to != viewerId) {
                        null // Defense-in-depth: never expose another player's private reveal
                    } else {
                        Reveal(to = dto.to, playerId = dto.playerId, cards = dto.cards.orEmpty())
                    }
                } else {
                    Unknown(dto.type)
                }
            }
            "color" -> if (dto.playerId != null && dto.color != null) {
                ColorChosen(dto.playerId, dto.color)
            } else Unknown(dto.type)
            "reshuffle" -> dto.count?.let { Reshuffle(it) } ?: Unknown(dto.type)
            "timeout" -> dto.playerId?.let { Timeout(it) } ?: Unknown(dto.type)
            "left" -> dto.playerId?.let { Left(it) } ?: Unknown(dto.type)
            "roundEnd" -> if (dto.points != null && dto.reason != null) {
                RoundEnd(dto.winnerId, dto.points, dto.reason)
            } else Unknown(dto.type)
            else -> Unknown(dto.type)
        }
    }
}
