package com.example.repository

import com.example.model.CardColor
import com.example.network.ConnectionState
import com.example.network.DisconnectReason
import com.example.network.UnoServerConfig
import com.example.network.UnoWebSocketClient
import com.example.network.WebSocketHandle
import com.example.network.dto.ParsedServerEvent
import com.example.network.dto.UnoMoshiProvider
import com.example.network.mapper.RoomPhase
import com.squareup.moshi.Types
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RemoteUnoRepositoryAndModeTest {

    private val mapAdapter = UnoMoshiProvider.moshi.adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java),
    )

    private class FakeSessionStore : UnoSessionStore {
        private val flow = MutableStateFlow<SavedSession?>(null)
        override val sessionFlow: Flow<SavedSession?> = flow.asStateFlow()
        var clearCount = 0

        override suspend fun getSession(): SavedSession? = flow.value

        override suspend fun saveSession(roomCode: String, playerId: String, token: String) {
            flow.value = SavedSession(roomCode.trim().uppercase(), playerId.trim(), token.trim())
        }

        override suspend fun clearSession() {
            clearCount += 1
            flow.value = null
        }
    }

    private class FakeWebSocketHandle : WebSocketHandle {
        val sentFrames = mutableListOf<String>()
        var closedCode: Int? = null
        var closedReason: String? = null

        override fun send(text: String): Boolean {
            sentFrames.add(text)
            return true
        }

        override fun close(code: Int, reason: String?): Boolean {
            closedCode = code
            closedReason = reason
            return true
        }

        override fun cancel() = Unit

        fun lastCommand(type: String, adapter: com.squareup.moshi.JsonAdapter<Map<String, Any?>>): Map<String, Any?> =
            sentFrames.map { adapter.fromJson(it)!! }.last { it["t"] == type }

        fun countCommand(type: String, adapter: com.squareup.moshi.JsonAdapter<Map<String, Any?>>): Int =
            sentFrames.map { adapter.fromJson(it)!! }.count { it["t"] == type }
    }

    private data class RemoteHarness(
        val client: UnoWebSocketClient,
        val repo: RemoteUnoRepository,
        val store: FakeSessionStore,
        val handles: MutableList<FakeWebSocketHandle>,
    )

    private fun newRemoteHarness(scope: TestScope): RemoteHarness {
        val config = UnoServerConfig.fromBaseUrl("ws://127.0.0.1:3000")!!
        val handles = mutableListOf<FakeWebSocketHandle>()
        val store = FakeSessionStore()
        val tokenHolder = SessionTokenHolder()
        val client = UnoWebSocketClient(
            serverConfig = config,
            savedTokenProvider = { tokenHolder.token },
            scope = scope.backgroundScope,
            socketFactory = { _, _ -> FakeWebSocketHandle().also { handles.add(it) } },
            jitterMs = { 0L },
        )
        val repo = RemoteUnoRepository(
            webSocketClient = client,
            sessionStore = store,
            scope = scope.backgroundScope,
            tokenHolder = tokenHolder,
        )
        return RemoteHarness(client, repo, store, handles)
    }

    private fun playingStateJson(
        version: Int,
        youId: String = "p1",
        code: String = "K7M2P",
        phase: String = "PLAYING",
        eventsJson: String = "[]",
        playable: String = """["c1","w1"]""",
    ): String = """
        {
          "t": "state",
          "state": {
            "code": "$code",
            "phase": "$phase",
            "hostId": "p1",
            "youId": "$youId",
            "settings": { "maxPlayers": 4, "turnTime": 30, "targetScore": 200 },
            "round": 1,
            "serverNow": 1700000000000,
            "startsAt": null,
            "version": $version,
            "players": [
              { "id": "p1", "name": "Aarav", "avatar": "fox", "isBot": false, "connected": true, "ready": true, "isHost": true, "score": 0, "cardCount": 2, "unoCalled": false },
              { "id": "p2", "name": "Maya", "avatar": "panda", "isBot": false, "connected": true, "ready": true, "isHost": false, "score": 0, "cardCount": 3, "unoCalled": false }
            ],
            "log": [],
            "roundResult": null,
            "game": {
              "order": ["p1", "p2"],
              "currentPlayerId": "p1",
              "direction": 1,
              "currentColor": "red",
              "topCard": { "id": "top1", "color": "red", "value": "5" },
              "discardTail": [{ "id": "top1", "color": "red", "value": "5" }],
              "discardCount": 1,
              "drawCount": 90,
              "pending": null,
              "unoVulnerableId": null,
              "turnEndsAt": 1700000030000,
              "turnDuration": 30000,
              "drawnCardId": null,
              "winnerId": null
            },
            "hand": [
              { "id": "c1", "color": "red", "value": "7" },
              { "id": "w1", "color": "wild", "value": "wild" }
            ],
            "actions": {
              "isMyTurn": true,
              "playable": $playable,
              "canDraw": true,
              "canPass": false,
              "canCallUno": true,
              "canChallenge": false,
              "mustChooseColor": false,
              "canCatch": false
            }
          },
          "events": $eventsJson
        }
    """.trimIndent()

    @Test
    fun `factory requires explicit valid URL and never silently falls back to mock`() {
        val store = FakeSessionStore()

        val blankResult = UnoRepositoryFactory.create(RepositorySelection.Remote("   "), store)
        assertTrue(blankResult is RepositoryCreateResult.Error)

        val badScheme = UnoRepositoryFactory.create(RepositorySelection.Remote("ftp://example.com"), store)
        assertTrue(badScheme is RepositoryCreateResult.Error)

        val validRemote = UnoRepositoryFactory.create(
            RepositorySelection.Remote("wss://uno.example.test"),
            store,
        )
        assertTrue(validRemote is RepositoryCreateResult.Success)
        assertEquals(RepositoryMode.REMOTE, (validRemote as RepositoryCreateResult.Success).repository.mode)

        val mockResult = UnoRepositoryFactory.create(RepositorySelection.Mock, store)
        assertTrue(mockResult is RepositoryCreateResult.Success)
        assertEquals(RepositoryMode.MOCK, (mockResult as RepositoryCreateResult.Success).repository.mode)
    }

    @Test
    fun `mock repository supports full offline room and match lifecycle`() = runTest {
        val repo = MockUnoRepository()
        assertEquals(RepositoryMode.MOCK, repo.mode)

        val created = repo.createRoom("Aarav", "fox", 6) as RepositoryCommandResult.SessionEstablished
        assertTrue(created.roomCode.isNotBlank())
        assertEquals(RoomPhase.LOBBY, repo.snapshot.value?.phase)

        assertTrue(repo.updateSettings(maxPlayers = 5, turnTime = 15) is RepositoryCommandResult.Success)
        assertEquals(5, repo.snapshot.value?.roomConfig?.maxPlayers)
        assertEquals(15, repo.snapshot.value?.roomConfig?.turnTimerSeconds)

        assertTrue(repo.addBot() is RepositoryCommandResult.Success)
        assertEquals(5, repo.snapshot.value?.players?.size)

        val nonLocalId = repo.snapshot.value!!.players.first { !it.isLocalPlayer }.id
        assertTrue(repo.kickPlayer(nonLocalId) is RepositoryCommandResult.Success)
        assertEquals(4, repo.snapshot.value?.players?.size)

        assertTrue(repo.startGame() is RepositoryCommandResult.Success)
        assertEquals(RoomPhase.PLAYING, repo.snapshot.value?.phase)
        val playableCardId = repo.snapshot.value!!.actions.playableCardIds.first()
        val card = repo.snapshot.value!!.hand.first { it.id == playableCardId }
        val chosenColor = if (card.value.isWild) CardColor.GREEN else null
        assertTrue(repo.playCard(playableCardId, chosenColor) is RepositoryCommandResult.Success)
        assertTrue(repo.drawCard() is RepositoryCommandResult.Success)
        assertTrue(repo.passTurn() is RepositoryCommandResult.Success)
        assertTrue(repo.callUno() is RepositoryCommandResult.Success)
        assertTrue(repo.backToLobby() is RepositoryCommandResult.Success)
        assertEquals(RoomPhase.LOBBY, repo.snapshot.value?.phase)
        assertTrue(repo.leaveRoom() is RepositoryCommandResult.Success)
        assertNull(repo.snapshot.value)
    }

    @Test
    fun `create and join persist session without exposing token and guard duplicate in-flight actions`() =
        runTest(StandardTestDispatcher()) {
            val h = newRemoteHarness(this)
            h.repo.connect()
            runCurrent()
            h.client.handleOpen(h.handles.last())
            runCurrent()

            val createJob = async { h.repo.createRoom("Aarav", "fox", 6) }
            runCurrent()

            // Second concurrent command must be blocked locally without sending a second frame
            val dupResult = h.repo.createRoom("Aarav", "fox", 6)
            assertTrue(dupResult is RepositoryCommandResult.Failure)
            assertEquals(RemoteUnoRepository.CODE_IN_FLIGHT, (dupResult as RepositoryCommandResult.Failure).code)
            assertEquals(1, h.handles.last().countCommand("create", mapAdapter))

            val rid = (h.handles.last().lastCommand("create", mapAdapter)["rid"] as Double).toInt()
            h.client.handleIncomingText(
                """{"t":"ack","rid":$rid,"ok":true,"code":"K7M2P","playerId":"p1","token":"secret_token_xyz"}""",
            )
            val result = createJob.await()
            assertTrue(result is RepositoryCommandResult.SessionEstablished)
            assertEquals("K7M2P", (result as RepositoryCommandResult.SessionEstablished).roomCode)
            assertFalse(result.toString().contains("secret_token_xyz"))

            val saved = h.store.getSession()
            assertEquals("K7M2P", saved?.roomCode)
            assertEquals("p1", saved?.playerId)
            assertEquals("secret_token_xyz", saved?.token)

            // Invalid room code is rejected locally without touching socket
            val invalidJoin = h.repo.joinRoom("Aarav", "fox", "12")
            assertTrue(invalidJoin is RepositoryCommandResult.Failure)
            assertEquals(0, h.handles.last().countCommand("join", mapAdapter))

            h.repo.disconnect()
        }

    @Test
    fun `reconnect automatically sends resume with stored token and ignores stale snapshot versions`() =
        runTest(StandardTestDispatcher()) {
            val h = newRemoteHarness(this)
            h.store.saveSession("K7M2P", "p1", "persisted_tok")
            h.repo.connect()
            runCurrent()
            h.client.handleOpen(h.handles.last())
            runCurrent()

            val resumeCmd = h.handles.last().lastCommand("resume", mapAdapter)
            assertEquals("persisted_tok", resumeCmd["token"])

            // Newer snapshot version 5 accepted
            h.client.handleIncomingText(playingStateJson(version = 5))
            runCurrent()
            assertEquals(5, h.repo.snapshot.value?.version)

            // Stale snapshot version 4 ignored
            h.client.handleIncomingText(playingStateJson(version = 4))
            runCurrent()
            assertEquals(5, h.repo.snapshot.value?.version)

            // Drop connection and verify reconnect resumes again
            h.client.handleClosedOrFailed(h.handles.last(), code = 1006)
            assertTrue(h.repo.connectionState.value is ConnectionState.Reconnecting)
            advanceTimeBy(401L)
            runCurrent()
            h.client.handleOpen(h.handles.last())
            runCurrent()

            assertEquals("persisted_tok", h.handles.last().lastCommand("resume", mapAdapter)["token"])
            h.repo.disconnect()
        }

    @Test
    fun `private reveal is only exposed to viewer and cleared outside PLAYING`() =
        runTest(StandardTestDispatcher()) {
            val h = newRemoteHarness(this)
            h.repo.connect()
            runCurrent()
            h.client.handleOpen(h.handles.last())
            runCurrent()

            val otherReveal = """[{"type":"reveal","to":"p2","playerId":"p1","cards":[{"id":"x1","color":"blue","value":"9"}]}]"""
            h.client.handleIncomingText(playingStateJson(version = 1, youId = "p1", eventsJson = otherReveal))
            runCurrent()
            assertNull(h.repo.revealedHand.value)

            val ownReveal = """[{"type":"reveal","to":"p1","playerId":"p2","cards":[{"id":"x2","color":"green","value":"skip"}]}]"""
            h.client.handleIncomingText(playingStateJson(version = 2, youId = "p1", eventsJson = ownReveal))
            runCurrent()
            assertNotNull(h.repo.revealedHand.value)
            assertEquals("p2", h.repo.revealedHand.value?.targetPlayerId)
            assertEquals(1, h.repo.revealedHand.value?.cards?.size)

            h.client.handleIncomingText(playingStateJson(version = 3, youId = "p1", phase = "ROUND_END"))
            runCurrent()
            assertNull(h.repo.revealedHand.value)

            h.repo.disconnect()
        }

    @Test
    fun `kicked and replaced events clear session and do not reconnect`() =
        runTest(StandardTestDispatcher()) {
            // Kicked
            val h1 = newRemoteHarness(this)
            h1.store.saveSession("K7M2P", "p1", "tok1")
            h1.repo.connect()
            runCurrent()
            h1.client.handleOpen(h1.handles.last())
            runCurrent()

            h1.client.handleIncomingText("""{"t":"kicked"}""")
            runCurrent()
            assertEquals(ConnectionState.Terminated(DisconnectReason.KICKED), h1.repo.connectionState.value)
            assertNull(h1.store.getSession())
            assertTrue(h1.store.clearCount >= 1)
            advanceTimeBy(10_000L)
            runCurrent()
            assertEquals(1, h1.handles.size)

            // Replaced
            val h2 = newRemoteHarness(this)
            h2.store.saveSession("K7M2P", "p1", "tok2")
            h2.repo.connect()
            runCurrent()
            h2.client.handleOpen(h2.handles.last())
            runCurrent()

            h2.client.handleIncomingText("""{"t":"replaced"}""")
            runCurrent()
            assertEquals(
                ConnectionState.Terminated(DisconnectReason.REPLACED_ELSEWHERE),
                h2.repo.connectionState.value,
            )
            assertNull(h2.store.getSession())
            advanceTimeBy(10_000L)
            runCurrent()
            assertEquals(1, h2.handles.size)
        }

    @Test
    fun `SESSION_EXPIRED clears session resets snapshot and emits sessionExpired once`() =
        runTest(StandardTestDispatcher()) {
            val h = newRemoteHarness(this)
            h.store.saveSession("K7M2P", "p1", "old_tok")
            var expiredEvents = 0
            backgroundScope.launch { h.repo.sessionExpired.collect { expiredEvents += 1 } }

            h.repo.connect()
            runCurrent()
            h.client.handleOpen(h.handles.last())
            runCurrent()

            h.client.handleIncomingText(playingStateJson(version = 1))
            runCurrent()
            assertNotNull(h.repo.snapshot.value)

            val resumeRid = (h.handles.last().lastCommand("resume", mapAdapter)["rid"] as Double).toInt()
            h.client.handleIncomingText(
                """{"t":"ack","rid":$resumeRid,"ok":false,"error":{"code":"SESSION_EXPIRED","message":"Expired"}}""",
            )
            runCurrent()

            assertNull(h.store.getSession())
            assertNull(h.repo.snapshot.value)
            assertEquals(1, expiredEvents)

            h.repo.disconnect()
        }

    @Test
    fun `playCard rejects WILD as color and leaveRoom clears session even on error`() =
        runTest(StandardTestDispatcher()) {
            val h = newRemoteHarness(this)
            h.store.saveSession("K7M2P", "p1", "tok_leave")
            h.repo.connect()
            runCurrent()
            h.client.handleOpen(h.handles.last())
            runCurrent()

            val badColor = h.repo.playCard("w1", CardColor.WILD)
            assertTrue(badColor is RepositoryCommandResult.Failure)
            assertEquals(0, h.handles.last().countCommand("play", mapAdapter))

            val leaveJob = async { h.repo.leaveRoom() }
            runCurrent()
            val leaveRid = (h.handles.last().lastCommand("leave", mapAdapter)["rid"] as Double).toInt()
            h.client.handleIncomingText(
                """{"t":"ack","rid":$leaveRid,"ok":false,"error":{"code":"NOT_IN_ROOM","message":"Already gone"}}""",
            )
            leaveJob.await()
            assertNull(h.store.getSession())
            assertNull(h.repo.snapshot.value)

            h.repo.disconnect()
        }
}
