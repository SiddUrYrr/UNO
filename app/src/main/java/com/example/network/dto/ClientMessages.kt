package com.example.network.dto

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

/**
 * Exact client-to-server JSON envelopes defined by jackerle/uno.
 * See docs/ORIGINAL_PROTOCOL.md Section 5.
 *
 * Security: Session tokens are redacted in `toString()` to prevent accidental logging.
 */
sealed class ClientMessageDto {
    abstract val t: String
    abstract val rid: Int?
}

@JsonClass(generateAdapter = true)
data class PingMessageDto(
    override val t: String = "ping",
    @Json(name = "clientTime") val clientTime: Double,
    override val rid: Int? = null,
) : ClientMessageDto()

@JsonClass(generateAdapter = true)
data class CreateRoomMessageDto(
    override val t: String = "create",
    override val rid: Int,
    val name: String,
    val avatar: String,
    @Json(name = "maxPlayers") val maxPlayers: Int,
) : ClientMessageDto()

@JsonClass(generateAdapter = true)
data class JoinRoomMessageDto(
    override val t: String = "join",
    override val rid: Int,
    val name: String,
    val avatar: String,
    val code: String,
) : ClientMessageDto()

@JsonClass(generateAdapter = true)
data class ResumeMessageDto(
    override val t: String = "resume",
    override val rid: Int,
    val token: String,
) : ClientMessageDto() {
    override fun toString(): String = "ResumeMessageDto(t=$t, rid=$rid, token=<REDACTED>)"
}

@JsonClass(generateAdapter = true)
data class LeaveMessageDto(
    override val t: String = "leave",
    override val rid: Int,
) : ClientMessageDto()

@JsonClass(generateAdapter = true)
data class ReadyMessageDto(
    override val t: String = "ready",
    override val rid: Int,
    val ready: Boolean,
) : ClientMessageDto()

@JsonClass(generateAdapter = true)
data class SettingsMessageDto(
    override val t: String = "settings",
    override val rid: Int,
    @Json(name = "maxPlayers") val maxPlayers: Int? = null,
    @Json(name = "turnTime") val turnTime: Int? = null,
    @Json(name = "targetScore") val targetScore: Int? = null,
) : ClientMessageDto()

@JsonClass(generateAdapter = true)
data class KickMessageDto(
    override val t: String = "kick",
    override val rid: Int,
    @Json(name = "playerId") val playerId: String,
) : ClientMessageDto()

@JsonClass(generateAdapter = true)
data class AddBotMessageDto(
    override val t: String = "addBot",
    override val rid: Int,
) : ClientMessageDto()

@JsonClass(generateAdapter = true)
data class StartMessageDto(
    override val t: String = "start",
    override val rid: Int,
) : ClientMessageDto()

@JsonClass(generateAdapter = true)
data class NextRoundMessageDto(
    override val t: String = "nextRound",
    override val rid: Int,
) : ClientMessageDto()

@JsonClass(generateAdapter = true)
data class BackToLobbyMessageDto(
    override val t: String = "backToLobby",
    override val rid: Int,
) : ClientMessageDto()

/**
 * Plays a card from the player's hand.
 * When playing a Wild or Wild Draw Four, [color] MUST be set inline ("red"|"yellow"|"green"|"blue").
 */
@JsonClass(generateAdapter = true)
data class PlayMessageDto(
    override val t: String = "play",
    override val rid: Int,
    @Json(name = "cardId") val cardId: String,
    val color: String? = null,
) : ClientMessageDto()

@JsonClass(generateAdapter = true)
data class DrawMessageDto(
    override val t: String = "draw",
    override val rid: Int,
) : ClientMessageDto()

@JsonClass(generateAdapter = true)
data class PassMessageDto(
    override val t: String = "pass",
    override val rid: Int,
) : ClientMessageDto()

@JsonClass(generateAdapter = true)
data class UnoMessageDto(
    override val t: String = "uno",
    override val rid: Int,
) : ClientMessageDto()

@JsonClass(generateAdapter = true)
data class CatchMessageDto(
    override val t: String = "catch",
    override val rid: Int,
    @Json(name = "targetId") val targetId: String,
) : ClientMessageDto()

@JsonClass(generateAdapter = true)
data class ChallengeMessageDto(
    override val t: String = "challenge",
    override val rid: Int,
) : ClientMessageDto()

@JsonClass(generateAdapter = true)
data class AcceptMessageDto(
    override val t: String = "accept",
    override val rid: Int,
) : ClientMessageDto()

/**
 * Used ONLY when the starter card flipped at round start is a Wild card (`pending.type == "chooseColor"`).
 * Playing a Wild card from hand uses [PlayMessageDto.color] inline instead.
 */
@JsonClass(generateAdapter = true)
data class ChooseColorMessageDto(
    override val t: String = "chooseColor",
    override val rid: Int,
    val color: String,
) : ClientMessageDto()

object UnoMoshiProvider {
    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
}

class ClientMessageSerializer(private val moshi: Moshi = UnoMoshiProvider.moshi) {
    private val pingAdapter = moshi.adapter(PingMessageDto::class.java)
    private val createAdapter = moshi.adapter(CreateRoomMessageDto::class.java)
    private val joinAdapter = moshi.adapter(JoinRoomMessageDto::class.java)
    private val resumeAdapter = moshi.adapter(ResumeMessageDto::class.java)
    private val leaveAdapter = moshi.adapter(LeaveMessageDto::class.java)
    private val readyAdapter = moshi.adapter(ReadyMessageDto::class.java)
    private val settingsAdapter = moshi.adapter(SettingsMessageDto::class.java)
    private val kickAdapter = moshi.adapter(KickMessageDto::class.java)
    private val addBotAdapter = moshi.adapter(AddBotMessageDto::class.java)
    private val startAdapter = moshi.adapter(StartMessageDto::class.java)
    private val nextRoundAdapter = moshi.adapter(NextRoundMessageDto::class.java)
    private val backToLobbyAdapter = moshi.adapter(BackToLobbyMessageDto::class.java)
    private val playAdapter = moshi.adapter(PlayMessageDto::class.java)
    private val drawAdapter = moshi.adapter(DrawMessageDto::class.java)
    private val passAdapter = moshi.adapter(PassMessageDto::class.java)
    private val unoAdapter = moshi.adapter(UnoMessageDto::class.java)
    private val catchAdapter = moshi.adapter(CatchMessageDto::class.java)
    private val challengeAdapter = moshi.adapter(ChallengeMessageDto::class.java)
    private val acceptAdapter = moshi.adapter(AcceptMessageDto::class.java)
    private val chooseColorAdapter = moshi.adapter(ChooseColorMessageDto::class.java)

    fun toJson(message: ClientMessageDto): String = when (message) {
        is PingMessageDto -> pingAdapter.toJson(message)
        is CreateRoomMessageDto -> createAdapter.toJson(message)
        is JoinRoomMessageDto -> joinAdapter.toJson(message)
        is ResumeMessageDto -> resumeAdapter.toJson(message)
        is LeaveMessageDto -> leaveAdapter.toJson(message)
        is ReadyMessageDto -> readyAdapter.toJson(message)
        is SettingsMessageDto -> settingsAdapter.toJson(message)
        is KickMessageDto -> kickAdapter.toJson(message)
        is AddBotMessageDto -> addBotAdapter.toJson(message)
        is StartMessageDto -> startAdapter.toJson(message)
        is NextRoundMessageDto -> nextRoundAdapter.toJson(message)
        is BackToLobbyMessageDto -> backToLobbyAdapter.toJson(message)
        is PlayMessageDto -> playAdapter.toJson(message)
        is DrawMessageDto -> drawAdapter.toJson(message)
        is PassMessageDto -> passAdapter.toJson(message)
        is UnoMessageDto -> unoAdapter.toJson(message)
        is CatchMessageDto -> catchAdapter.toJson(message)
        is ChallengeMessageDto -> challengeAdapter.toJson(message)
        is AcceptMessageDto -> acceptAdapter.toJson(message)
        is ChooseColorMessageDto -> chooseColorAdapter.toJson(message)
    }
}
