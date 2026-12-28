package com.example.network

import com.example.network.dto.ServerMessage
import com.example.network.dto.UnoMoshiProvider
import com.squareup.moshi.Types
import kotlinx.coroutines.async
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.WebSocketListener
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UnoWebSocketClientTest {

    private val mapAdapter = UnoMoshiProvider.moshi.adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java),
    )

    private class FakeWebSocketHandle(
        var sendResult: Boolean = true,
    ) : WebSocketHandle {
        val sentFrames = mutableListOf<String>()
        var closedCode: Int? = null
        var closedReason: String? = null
        var cancelled = false

        override fun send(text: String): Boolean {
            if (!sendResult) return false
            sentFrames.add(text)
            return true
        }

        override fun close(code: Int, reason: String?): Boolean {
            closedCode = code
            closedReason = reason
            return true
        }

        override fun cancel() {
            cancelled = true
        }
    }

    private fun newClient(
        scope: TestScope,
        handles: MutableList<FakeWebSocketHandle>,
        savedToken: () -> String? = { null },
        ackTimeoutMs: Long = 10_000L,
        appPingIntervalMs: Long = 15_000L,
        nowMs: () -> Long = { 10_000L },
        onMalformed: (String) -> Unit = {},
        onUnknown: (String) -> Unit = {},
    ): UnoWebSocketClient {
        val config = UnoServerConfig.fromBaseUrl("ws://127.0.0.1:3000")!!
        return UnoWebSocketClient(
            serverConfig = config,
            savedTokenProvider = savedToken,
            scope = scope,
            socketFactory = { _, _ ->
                FakeWebSocketHandle().also { handles.add(it) }
            },
            ackTimeoutMs = ackTimeoutMs,
            appPingIntervalMs = appPingIntervalMs,
            nowMs = nowMs,
            jitterMs = { 0L },
            onMalformedMessage = onMalformed,
            onUnknownMessage = onUnknown,
        )
    }

    @Test
    fun `correlates out-of-order acks by unique rid`() = runTest(StandardTestDispatcher()) {
        val handles = mutableListOf<FakeWebSocketHandle>()
        val client = newClient(this, handles)
        client.connect()
        client.handleOpen(handles.last())

        val firstJob = async { client.createRoom("Aarav", "fox", 6) }
        val secondJob = async { client.setReady(true) }
        runCurrent()

        val sent = handles.last().sentFrames.map { mapAdapter.fromJson(it)!! }
        // Frame 0 is immediate app-level JSON ping
        val createFrame = sent.first { it["t"] == "create" }
        val readyFrame = sent.first { it["t"] == "ready" }
        val createRid = (createFrame["rid"] as Double).toInt()
        val readyRid = (readyFrame["rid"] as Double).toInt()
        assertTrue(createRid != readyRid)

        // Reply out of order: ready first, create second
        client.handleIncomingText("""{"t":"ack","rid":$readyRid,"ok":true}""")
        client.handleIncomingText("""{"t":"ack","rid":$createRid,"ok":true,"code":"K7M2P","playerId":"p1","token":"tok_abc"}""")

        val firstRes = firstJob.await() as AckResult.Success
        val secondRes = secondJob.await() as AckResult.Success
        assertEquals("K7M2P", firstRes.code)
        assertEquals(readyRid, secondRes.rid)

        client.disconnect()
    }

    @Test
    fun `request times out after 10 seconds when ack never arrives`() = runTest(StandardTestDispatcher()) {
        val handles = mutableListOf<FakeWebSocketHandle>()
        val client = newClient(this, handles, ackTimeoutMs = 10_000L)
        client.connect()
        client.handleOpen(handles.last())

        val job = async { client.drawCard() }
        runCurrent()
        advanceTimeBy(10_001L)
        runCurrent()

        val res = job.await()
        assertTrue(res is AckResult.Failure)
        assertEquals("TIMEOUT", (res as AckResult.Failure).code)

        client.disconnect()
    }

    @Test
    fun `pending acks fail with CONNECTION_LOST on socket failure and reconnect schedules`() = runTest(StandardTestDispatcher()) {
        val handles = mutableListOf<FakeWebSocketHandle>()
        val client = newClient(this, handles)
        client.connect()
        val firstHandle = handles.last()
        client.handleOpen(firstHandle)
        assertEquals(ConnectionState.Connected(isReconnecting = false), client.connectionState.value)

        val job = async { client.startGame() }
        runCurrent()

        client.handleClosedOrFailed(firstHandle, code = null)
        val res = job.await()
        assertTrue(res is AckResult.Failure)
        assertEquals("CONNECTION_LOST", (res as AckResult.Failure).code)
        assertTrue(client.connectionState.value is ConnectionState.Reconnecting)

        // Advance past first backoff (400ms with 0 jitter)
        advanceTimeBy(450L)
        runCurrent()
        assertEquals(2, handles.size)

        client.disconnect()
    }

    @Test
    fun `kicked and replaced messages terminate permanently without reconnecting`() = runTest(StandardTestDispatcher()) {
        val handlesKicked = mutableListOf<FakeWebSocketHandle>()
        val kickedClient = newClient(this, handlesKicked)
        kickedClient.connect()
        kickedClient.handleOpen(handlesKicked.last())
        kickedClient.handleIncomingText("""{"t":"kicked"}""")
        assertEquals(ConnectionState.Terminated(DisconnectReason.KICKED), kickedClient.connectionState.value)
        kickedClient.handleClosedOrFailed(handlesKicked.last(), code = 1000)
        advanceTimeBy(10_000L)
        assertEquals(1, handlesKicked.size)

        val handlesReplaced = mutableListOf<FakeWebSocketHandle>()
        val replacedClient = newClient(this, handlesReplaced)
        replacedClient.connect()
        replacedClient.handleOpen(handlesReplaced.last())
        replacedClient.handleIncomingText("""{"t":"replaced"}""")
        assertEquals(ConnectionState.Terminated(DisconnectReason.REPLACED_ELSEWHERE), replacedClient.connectionState.value)
        advanceTimeBy(10_000L)
        assertEquals(1, handlesReplaced.size)

        val handlesCode4000 = mutableListOf<FakeWebSocketHandle>()
        val code4000Client = newClient(this, handlesCode4000)
        code4000Client.connect()
        code4000Client.handleOpen(handlesCode4000.last())
        code4000Client.handleClosedOrFailed(handlesCode4000.last(), code = 4000)
        assertEquals(ConnectionState.Terminated(DisconnectReason.REPLACED_ELSEWHERE), code4000Client.connectionState.value)
        advanceTimeBy(10_000L)
        assertEquals(1, handlesCode4000.size)
    }

    @Test
    fun `does not auto-resume without saved token and sends resume when token exists`() = runTest(StandardTestDispatcher()) {
        val noTokenHandles = mutableListOf<FakeWebSocketHandle>()
        val noTokenClient = newClient(this, noTokenHandles, savedToken = { null })
        noTokenClient.connect()
        noTokenClient.handleOpen(noTokenHandles.last())
        runCurrent()
        assertFalse(noTokenHandles.last().sentFrames.any { it.contains(""""t":"resume"""") })
        noTokenClient.disconnect()

        val withTokenHandles = mutableListOf<FakeWebSocketHandle>()
        val withTokenClient = newClient(this, withTokenHandles, savedToken = { "saved_tok_99" })
        withTokenClient.connect()
        withTokenClient.handleOpen(withTokenHandles.last())
        runCurrent()
        assertTrue(withTokenHandles.last().sentFrames.any { it.contains(""""t":"resume"""") })
        withTokenClient.disconnect()
    }

    @Test
    fun `sends app-level JSON ping every 15 seconds and updates clock offset on pong`() = runTest(StandardTestDispatcher()) {
        var fakeNow = 10_000L
        val handles = mutableListOf<FakeWebSocketHandle>()
        val client = newClient(this, handles, appPingIntervalMs = 15_000L, nowMs = { fakeNow })
        client.connect()
        client.handleOpen(handles.last())
        runCurrent()

        val initialPings = handles.last().sentFrames.count { it.contains(""""t":"ping"""") }
        assertEquals(1, initialPings)

        advanceTimeBy(15_000L)
        runCurrent()
        val afterIntervalPings = handles.last().sentFrames.count { it.contains(""""t":"ping"""") }
        assertEquals(2, afterIntervalPings)

        fakeNow = 10_100L
        client.handleIncomingText("""{"t":"pong","rid":null,"serverNow":12100,"clientTime":10000.0}""")
        assertEquals(2050L, client.clockOffsetMs.value)

        client.disconnect()
    }

    @Test
    fun `invokes unknown and malformed callbacks without crashing`() = runTest(StandardTestDispatcher()) {
        val unknownTypes = mutableListOf<String>()
        val malformedReasons = mutableListOf<String>()
        val handles = mutableListOf<FakeWebSocketHandle>()
        val client = newClient(
            this,
            handles,
            onMalformed = { malformedReasons.add(it) },
            onUnknown = { unknownTypes.add(it) },
        )
        client.connect()
        client.handleOpen(handles.last())

        val emittedJob = async { client.messages.first() }
        runCurrent()
        client.handleIncomingText("{broken")
        client.handleIncomingText("""{"t":"mystery"}""")
        val emitted = emittedJob.await()
        assertEquals(ServerMessage.Unknown("mystery"), emitted)
        assertEquals(listOf("mystery"), unknownTypes)
        assertEquals(1, malformedReasons.size)

        client.disconnect()
    }

    @Test
    fun `exponential backoff delay is capped and includes bounded jitter`() {
        assertEquals(400L, UnoWebSocketClient.computeBackoffDelayMs(attempt = 0, jitterMs = 0L))
        assertEquals(800L, UnoWebSocketClient.computeBackoffDelayMs(attempt = 1, jitterMs = 0L))
        assertEquals(1600L, UnoWebSocketClient.computeBackoffDelayMs(attempt = 2, jitterMs = 0L))
        assertEquals(3200L, UnoWebSocketClient.computeBackoffDelayMs(attempt = 3, jitterMs = 0L))
        assertEquals(5000L, UnoWebSocketClient.computeBackoffDelayMs(attempt = 4, jitterMs = 0L))
        assertEquals(5300L, UnoWebSocketClient.computeBackoffDelayMs(attempt = 99, jitterMs = 999L))
    }
}
