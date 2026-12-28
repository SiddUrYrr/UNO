package com.example.network.dto

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types

/**
 * Raw inbound envelope DTOs for deserializing server-to-client frames.
 * Only verified server message types are mapped: ack, pong, state, kicked, replaced.
 */
@JsonClass(generateAdapter = true)
data class ServerAckEnvelopeDto(
    val t: String,
    val rid: Int? = null,
    val ok: Boolean,
    val code: String? = null,
    val playerId: String? = null,
    val token: String? = null,
    val error: ServerErrorDto? = null,
) {
    override fun toString(): String =
        "ServerAckEnvelopeDto(t=$t, rid=$rid, ok=$ok, code=$code, playerId=$playerId, token=${if (token != null) "<REDACTED>" else "null"}, error=$error)"
}

@JsonClass(generateAdapter = true)
data class ServerPongEnvelopeDto(
    val t: String,
    val rid: Int? = null,
    val serverNow: Long,
    val clientTime: Double? = null,
)

@JsonClass(generateAdapter = true)
data class ServerStateEnvelopeDto(
    val t: String,
    val state: ServerStateSnapshotDto,
    val events: List<ServerEventDto> = emptyList(),
)

/**
 * Parsed server-to-client message union returned by [ServerMessageParser].
 */
sealed class ServerMessage {
    data class Ack(
        val rid: Int?,
        val ok: Boolean,
        val code: String? = null,
        val playerId: String? = null,
        val token: String? = null,
        val error: ServerErrorDto? = null,
    ) : ServerMessage() {
        override fun toString(): String =
            "Ack(rid=$rid, ok=$ok, code=$code, playerId=$playerId, token=${if (token != null) "<REDACTED>" else "null"}, error=$error)"
    }

    data class Pong(
        val rid: Int?,
        val serverNow: Long,
        val clientTime: Double?,
    ) : ServerMessage()

    data class State(
        val snapshot: ServerStateSnapshotDto,
        val rawEvents: List<ServerEventDto>,
    ) : ServerMessage() {
        fun parsedEventsForViewer(): List<ParsedServerEvent> =
            rawEvents.mapNotNull { ParsedServerEvent.fromDto(it, viewerId = snapshot.youId) }
    }

    data object Kicked : ServerMessage()
    data object Replaced : ServerMessage()
    data class Unknown(val type: String) : ServerMessage()
    data class Malformed(val reason: String) : ServerMessage()
}

class ServerMessageParser(private val moshi: Moshi = UnoMoshiProvider.moshi) {
    private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)
    private val ackAdapter = moshi.adapter(ServerAckEnvelopeDto::class.java)
    private val pongAdapter = moshi.adapter(ServerPongEnvelopeDto::class.java)
    private val stateAdapter = moshi.adapter(ServerStateEnvelopeDto::class.java)

    fun parse(rawJson: String): ServerMessage {
        if (rawJson.isBlank()) {
            return ServerMessage.Malformed("Empty frame")
        }

        val envelopeMap = try {
            mapAdapter.fromJson(rawJson)
        } catch (e: Exception) {
            return ServerMessage.Malformed("Invalid JSON: ${e.message ?: "parse error"}")
        } ?: return ServerMessage.Malformed("JSON root was null")

        val type = envelopeMap["t"] as? String
            ?: return ServerMessage.Malformed("Missing or non-string 't' field")

        return try {
            when (type) {
                "ack" -> {
                    val dto = ackAdapter.fromJson(rawJson)
                        ?: return ServerMessage.Malformed("Null ack payload")
                    ServerMessage.Ack(
                        rid = dto.rid,
                        ok = dto.ok,
                        code = dto.code,
                        playerId = dto.playerId,
                        token = dto.token,
                        error = dto.error,
                    )
                }
                "pong" -> {
                    val dto = pongAdapter.fromJson(rawJson)
                        ?: return ServerMessage.Malformed("Null pong payload")
                    ServerMessage.Pong(
                        rid = dto.rid,
                        serverNow = dto.serverNow,
                        clientTime = dto.clientTime,
                    )
                }
                "state" -> {
                    val dto = stateAdapter.fromJson(rawJson)
                        ?: return ServerMessage.Malformed("Null state payload")
                    ServerMessage.State(
                        snapshot = dto.state,
                        rawEvents = dto.events,
                    )
                }
                "kicked" -> ServerMessage.Kicked
                "replaced" -> ServerMessage.Replaced
                else -> ServerMessage.Unknown(type)
            }
        } catch (e: Exception) {
            ServerMessage.Malformed("Failed to parse '$type': ${e.message ?: "schema mismatch"}")
        }
    }
}
