package com.example.network

import com.example.model.CardColor
import com.example.model.CardValue
import com.example.model.PendingPenalty
import com.example.model.PlayDirection
import com.example.network.dto.AcceptMessageDto
import com.example.network.dto.AddBotMessageDto
import com.example.network.dto.BackToLobbyMessageDto
import com.example.network.dto.CatchMessageDto
import com.example.network.dto.ChallengeMessageDto
import com.example.network.dto.ChooseColorMessageDto
import com.example.network.dto.ClientMessageSerializer
import com.example.network.dto.CreateRoomMessageDto
import com.example.network.dto.DrawMessageDto
import com.example.network.dto.JoinRoomMessageDto
import com.example.network.dto.KickMessageDto
import com.example.network.dto.LeaveMessageDto
import com.example.network.dto.NextRoundMessageDto
import com.example.network.dto.ParsedServerEvent
import com.example.network.dto.PassMessageDto
import com.example.network.dto.PingMessageDto
import com.example.network.dto.PlayMessageDto
import com.example.network.dto.ReadyMessageDto
import com.example.network.dto.ResumeMessageDto
import com.example.network.dto.ServerAckEnvelopeDto
import com.example.network.dto.ServerMessage
import com.example.network.dto.ServerMessageParser
import com.example.network.dto.SettingsMessageDto
import com.example.network.dto.StartMessageDto
import com.example.network.dto.UnoMessageDto
import com.example.network.dto.UnoMoshiProvider
import com.example.network.mapper.RoomPhase
import com.example.network.mapper.UnoDtoMapper
import com.squareup.moshi.Types
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM unit tests derived verbatim from docs/ORIGINAL_PROTOCOL.md.
 * Requires no online server or Android emulator.
 */
class UnoProtocolSerializationTest {

    private val serializer = ClientMessageSerializer()
    private val parser = ServerMessageParser()
    private val mapAdapter = UnoMoshiProvider.moshi.adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java),
    )

    private fun decode(json: String): Map<String, Any?> = mapAdapter.fromJson(json)!!

    @Test
    fun `server config normalizes ws wss http https URLs and rejects invalid ones`() {
        val local = UnoServerConfig.fromBaseUrl("http://10.0.2.2:3000/")
        assertEquals("ws://10.0.2.2:3000/ws", local?.webSocketUrl)
        assertEquals("http://10.0.2.2:3000/health", local?.healthCheckUrl)

        val secure = UnoServerConfig.fromBaseUrl("wss://example.org/ws")
        assertEquals("wss://example.org/ws", secure?.webSocketUrl)
        assertEquals("https://example.org/health", secure?.healthCheckUrl)

        assertNull(UnoServerConfig.fromBaseUrl(""))
        assertNull(UnoServerConfig.fromBaseUrl("   "))
        assertNull(UnoServerConfig.fromBaseUrl("ftp://example.org"))
        assertNull(UnoServerConfig.fromBaseUrl("not a url"))
    }

    @Test
    fun `room code and display name helpers match server rules`() {
        assertTrue(UnoServerConfig.isValidRoomCode("K7M2P"))
        assertFalse(UnoServerConfig.isValidRoomCode("K7M2")) // too short
        assertFalse(UnoServerConfig.isValidRoomCode("O0I1A")) // ambiguous excluded chars
        assertEquals("K7M2P", UnoServerConfig.normalizeRoomCode(" k7-m2p99 "))
        assertEquals("Aarav Gupta", UnoServerConfig.sanitizeDisplayName("  <Aarav>   Gupta\n"))
        assertEquals(16, UnoServerConfig.sanitizeDisplayName("A".repeat(30)).length)
    }

    @Test
    fun `all 20 client messages serialize with exact protocol keys`() {
        val ping = decode(serializer.toJson(PingMessageDto(clientTime = 14231.5)))
        assertEquals("ping", ping["t"])
        assertEquals(14231.5, ping["clientTime"])

        val create = decode(serializer.toJson(CreateRoomMessageDto(rid = 1, name = "Aarav", avatar = "fox", maxPlayers = 6)))
        assertEquals("create", create["t"])
        assertEquals(1.0, create["rid"])
        assertEquals("Aarav", create["name"])
        assertEquals("fox", create["avatar"])
        assertEquals(6.0, create["maxPlayers"])

        val join = decode(serializer.toJson(JoinRoomMessageDto(rid = 2, name = "Maya", avatar = "panda", code = "K7M2P")))
        assertEquals("join", join["t"])
        assertEquals("K7M2P", join["code"])

        val resume = decode(serializer.toJson(ResumeMessageDto(rid = 3, token = "tok_secret")))
        assertEquals("resume", resume["t"])
        assertEquals("tok_secret", resume["token"])

        assertEquals("leave", decode(serializer.toJson(LeaveMessageDto(rid = 4)))["t"])

        val ready = decode(serializer.toJson(ReadyMessageDto(rid = 5, ready = true)))
        assertEquals("ready", ready["t"])
        assertEquals(true, ready["ready"])

        val settings = decode(serializer.toJson(SettingsMessageDto(rid = 6, maxPlayers = 8, turnTime = 30, targetScore = 200)))
        assertEquals("settings", settings["t"])
        assertEquals(8.0, settings["maxPlayers"])
        assertEquals(30.0, settings["turnTime"])
        assertEquals(200.0, settings["targetScore"])

        val partialSettings = decode(serializer.toJson(SettingsMessageDto(rid = 60, turnTime = 15)))
        assertFalse(partialSettings.containsKey("maxPlayers"))
        assertEquals(15.0, partialSettings["turnTime"])

        val kick = decode(serializer.toJson(KickMessageDto(rid = 7, playerId = "abc123")))
        assertEquals("kick", kick["t"])
        assertEquals("abc123", kick["playerId"])

        assertEquals("addBot", decode(serializer.toJson(AddBotMessageDto(rid = 8)))["t"])
        assertEquals("start", decode(serializer.toJson(StartMessageDto(rid = 9)))["t"])
        assertEquals("nextRound", decode(serializer.toJson(NextRoundMessageDto(rid = 10)))["t"])
        assertEquals("backToLobby", decode(serializer.toJson(BackToLobbyMessageDto(rid = 11)))["t"])

        val regularPlay = decode(serializer.toJson(PlayMessageDto(rid = 12, cardId = "a3f90c12bd")))
        assertEquals("play", regularPlay["t"])
        assertEquals("a3f90c12bd", regularPlay["cardId"])
        assertFalse(regularPlay.containsKey("color"))

        val wildPlay = decode(serializer.toJson(PlayMessageDto(rid = 13, cardId = "77ab019e4f", color = "blue")))
        assertEquals("play", wildPlay["t"])
        assertEquals("blue", wildPlay["color"])

        assertEquals("draw", decode(serializer.toJson(DrawMessageDto(rid = 14)))["t"])
        assertEquals("pass", decode(serializer.toJson(PassMessageDto(rid = 15)))["t"])
        assertEquals("uno", decode(serializer.toJson(UnoMessageDto(rid = 16)))["t"])

        val catchMsg = decode(serializer.toJson(CatchMessageDto(rid = 17, targetId = "9f1c2e4a8b0d")))
        assertEquals("catch", catchMsg["t"])
        assertEquals("9f1c2e4a8b0d", catchMsg["targetId"])

        assertEquals("challenge", decode(serializer.toJson(ChallengeMessageDto(rid = 18)))["t"])
        assertEquals("accept", decode(serializer.toJson(AcceptMessageDto(rid = 19)))["t"])

        val chooseColor = decode(serializer.toJson(ChooseColorMessageDto(rid = 20, color = "green")))
        assertEquals("chooseColor", chooseColor["t"])
        assertEquals("green", chooseColor["color"])
    }

    @Test
    fun `session tokens are redacted in toString outputs`() {
        val secret = "SUPER_SECRET_TOKEN_12345"
        assertFalse(ResumeMessageDto(rid = 1, token = secret).toString().contains(secret))
        assertFalse(ServerAckEnvelopeDto(t = "ack", rid = 1, ok = true, token = secret).toString().contains(secret))
        assertFalse(ServerMessage.Ack(rid = 1, ok = true, token = secret).toString().contains(secret))
        assertFalse(AckResult.Success(rid = 1, token = secret).toString().contains(secret))
    }

    @Test
    fun `parses ack success ack error pong kicked replaced envelopes`() {
        val ackOk = parser.parse("""{"t":"ack","rid":1,"ok":true,"code":"K7M2P","playerId":"9f1c2e4a8b0d","token":"tok123"}""")
        assertTrue(ackOk is ServerMessage.Ack)
        ackOk as ServerMessage.Ack
        assertTrue(ackOk.ok)
        assertEquals(1, ackOk.rid)
        assertEquals("K7M2P", ackOk.code)
        assertEquals("9f1c2e4a8b0d", ackOk.playerId)
        assertEquals("tok123", ackOk.token)

        val ackErr = parser.parse("""{"t":"ack","rid":2,"ok":false,"error":{"code":"NOT_YOUR_TURN","message":"It is not your turn"}}""")
        assertTrue(ackErr is ServerMessage.Ack)
        ackErr as ServerMessage.Ack
        assertFalse(ackErr.ok)
        assertEquals("NOT_YOUR_TURN", ackErr.error?.code)

        val pong = parser.parse("""{"t":"pong","rid":null,"serverNow":1798389236945,"clientTime":14231.5}""")
        assertTrue(pong is ServerMessage.Pong)
        assertEquals(1798389236945L, (pong as ServerMessage.Pong).serverNow)

        assertEquals(ServerMessage.Kicked, parser.parse("""{"t":"kicked"}"""))
        assertEquals(ServerMessage.Replaced, parser.parse("""{"t":"replaced"}"""))
    }

    @Test
    fun `parses full state fixture and maps domain models authoritatively`() {
        val json = """
        {
          "t": "state",
          "state": {
            "code": "K7M2P",
            "phase": "PLAYING",
            "hostId": "9f1c2e4a8b0d",
            "youId": "9f1c2e4a8b0d",
            "settings": { "maxPlayers": 4, "turnTime": 30, "targetScore": 200 },
            "round": 1,
            "serverNow": 1798389236945,
            "startsAt": null,
            "version": 14,
            "players": [
              {
                "id": "9f1c2e4a8b0d",
                "name": "Aarav",
                "avatar": "fox",
                "isBot": false,
                "connected": true,
                "ready": true,
                "isHost": true,
                "score": 0,
                "cardCount": 6,
                "unoCalled": false
              },
              {
                "id": "3d8a1f2c9e01",
                "name": "Maya",
                "avatar": "panda",
                "isBot": false,
                "connected": true,
                "ready": true,
                "isHost": false,
                "score": 0,
                "cardCount": 1,
                "unoCalled": false
              }
            ],
            "log": [],
            "roundResult": null,
            "game": {
              "order": ["9f1c2e4a8b0d", "3d8a1f2c9e01"],
              "currentPlayerId": "9f1c2e4a8b0d",
              "direction": -1,
              "currentColor": "red",
              "topCard": { "id": "b1c2d3e4f5", "color": "red", "value": "5" },
              "discardTail": [{ "id": "b1c2d3e4f5", "color": "red", "value": "5" }],
              "discardCount": 3,
              "drawCount": 95,
              "pending": { "type": "challenge", "playerId": "9f1c2e4a8b0d", "offenderId": "3d8a1f2c9e01", "prevColor": "blue" },
              "unoVulnerableId": "3d8a1f2c9e01",
              "turnEndsAt": 1798389266945,
              "turnDuration": 30000,
              "drawnCardId": null,
              "winnerId": null
            },
            "hand": [
              { "id": "a3f90c12bd", "color": "red", "value": "draw2" }
            ],
            "actions": {
              "isMyTurn": true,
              "playable": ["a3f90c12bd"],
              "canDraw": false,
              "canPass": false,
              "canCallUno": false,
              "canChallenge": true,
              "mustChooseColor": false,
              "canCatch": true
            }
          },
          "events": [
            { "type": "play", "playerId": "3d8a1f2c9e01", "card": { "id": "b1c2d3e4f5", "color": "red", "value": "5" }, "color": "red" },
            { "type": "wild4Pending", "playerId": "9f1c2e4a8b0d", "offenderId": "3d8a1f2c9e01" }
          ]
        }
        """.trimIndent()

        val msg = parser.parse(json) as ServerMessage.State
        val mapped = UnoDtoMapper.toMappedSnapshot(msg.snapshot)

        assertEquals(RoomPhase.PLAYING, mapped.phase)
        assertEquals("K7M2P", mapped.roomConfig.roomCode)
        assertEquals(PlayDirection.COUNTER_CLOCKWISE, mapped.direction)
        assertEquals(CardColor.RED, mapped.activeColor)
        assertEquals(CardValue.DRAW_TWO, mapped.hand.single().value)
        assertEquals(setOf("a3f90c12bd"), mapped.actions.playableCardIds)
        assertTrue(mapped.actions.canChallenge)
        assertTrue(mapped.actions.canCatch)
        assertTrue(mapped.pendingPenalty is PendingPenalty.DrawFour)
        assertEquals("Maya", (mapped.pendingPenalty as PendingPenalty.DrawFour).sourceName)
        assertTrue(mapped.players.first { it.id == "3d8a1f2c9e01" }.isCatchable)
        assertFalse(mapped.roomConfig.stackDrawCards)

        val events = msg.parsedEventsForViewer()
        assertEquals(2, events.size)
        assertTrue(events[0] is ParsedServerEvent.Play)
        assertTrue(events[1] is ParsedServerEvent.Wild4Pending)
    }

    @Test
    fun `private reveal event is exposed only to addressed challenger and draw cards stripped for others`() {
        val json = """
        {
          "t": "state",
          "state": {
            "code": "K7M2P",
            "phase": "PLAYING",
            "hostId": "viewer_1",
            "youId": "viewer_1",
            "settings": { "maxPlayers": 2, "turnTime": 30, "targetScore": 200 },
            "round": 1,
            "serverNow": 1000,
            "version": 5,
            "players": [
              { "id": "viewer_1", "name": "Aarav", "avatar": "fox", "isBot": false, "connected": true, "ready": true, "isHost": true, "score": 0, "cardCount": 4, "unoCalled": false },
              { "id": "other_2", "name": "Maya", "avatar": "owl", "isBot": false, "connected": true, "ready": true, "isHost": false, "score": 0, "cardCount": 3, "unoCalled": false }
            ],
            "hand": [],
            "events": []
          },
          "events": [
            { "type": "reveal", "to": "viewer_1", "playerId": "other_2", "cards": [{ "id": "c1", "color": "blue", "value": "7" }] },
            { "type": "reveal", "to": "other_2", "playerId": "viewer_1", "cards": [{ "id": "secret", "color": "green", "value": "9" }] },
            { "type": "draw", "playerId": "other_2", "count": 2, "reason": "draw2", "cards": [{ "id": "leak", "color": "yellow", "value": "1" }] }
          ]
        }
        """.trimIndent()

        val msg = parser.parse(json) as ServerMessage.State
        val parsed = msg.parsedEventsForViewer()

        // Second reveal addressed to other_2 must be suppressed completely
        assertEquals(2, parsed.size)
        val reveal = parsed[0] as ParsedServerEvent.Reveal
        assertEquals("viewer_1", reveal.to)
        assertEquals("c1", reveal.cards.single().id)

        val mapped = UnoDtoMapper.toMappedSnapshot(msg.snapshot)
        val revealedHand = UnoDtoMapper.toPrivateReveal(reveal, "viewer_1", mapped.players.associateBy { it.id })
        assertNotNull(revealedHand)
        assertEquals("Maya", revealedHand?.targetPlayerName)
        assertNull(UnoDtoMapper.toPrivateReveal(reveal, "other_2", mapped.players.associateBy { it.id }))

        // Non-owner draw cards stripped defensively
        val drawEvent = parsed[1] as ParsedServerEvent.Draw
        assertNull(drawEvent.cards)
    }

    @Test
    fun `parses unknown message types and handles malformed JSON gracefully`() {
        val unknown = parser.parse("""{"t":"futureEvent","foo":"bar"}""")
        assertEquals(ServerMessage.Unknown("futureEvent"), unknown)

        assertTrue(parser.parse("") is ServerMessage.Malformed)
        assertTrue(parser.parse("{not json") is ServerMessage.Malformed)
        assertTrue(parser.parse("""{"noTypeField":123}""") is ServerMessage.Malformed)
        assertTrue(parser.parse("""{"t":"state","state":"wrongShape"}""") is ServerMessage.Malformed)
        assertTrue(parser.parse("null") is ServerMessage.Malformed)
    }

    @Test
    fun `parses roundResult standings accurately`() {
        val json = """
        {
          "t": "state",
          "state": {
            "code": "K7M2P",
            "phase": "ROUND_END",
            "hostId": "p1",
            "youId": "p1",
            "settings": { "maxPlayers": 2, "turnTime": 30, "targetScore": 200 },
            "round": 1,
            "serverNow": 2000,
            "version": 22,
            "players": [],
            "roundResult": {
              "winnerId": "p1",
              "winnerName": "Aarav",
              "points": 70,
              "reason": "empty_hand",
              "targetScore": 200,
              "gameOver": false,
              "standings": [
                { "id": "p1", "name": "Aarav", "avatar": "fox", "score": 70, "cards": [], "handPoints": 0 },
                { "id": "p2", "name": "Maya", "avatar": "panda", "score": 0, "cards": [{ "id": "aa", "color": "wild", "value": "wild" }], "handPoints": 50 }
              ]
            }
          },
          "events": [
            { "type": "roundEnd", "winnerId": "p1", "points": 70, "reason": "empty_hand" }
          ]
        }
        """.trimIndent()

        val msg = parser.parse(json) as ServerMessage.State
        val mapped = UnoDtoMapper.toMappedSnapshot(msg.snapshot)
        assertEquals(RoomPhase.ROUND_END, mapped.phase)
        assertEquals(70, mapped.roundResult?.points)
        assertEquals(2, mapped.roundResult?.standings?.size)
        assertTrue(mapped.roundResult?.standings?.first()?.isWinner == true)
        assertEquals(1, mapped.roundResult?.standings?.last()?.cardsRemaining)
    }
}
