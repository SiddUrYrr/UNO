package com.example.network

import com.example.network.dto.AcceptMessageDto
import com.example.network.dto.AddBotMessageDto
import com.example.network.dto.BackToLobbyMessageDto
import com.example.network.dto.CatchMessageDto
import com.example.network.dto.ChallengeMessageDto
import com.example.network.dto.ChooseColorMessageDto
import com.example.network.dto.ClientMessageDto
import com.example.network.dto.ClientMessageSerializer
import com.example.network.dto.CreateRoomMessageDto
import com.example.network.dto.DrawMessageDto
import com.example.network.dto.JoinRoomMessageDto
import com.example.network.dto.KickMessageDto
import com.example.network.dto.LeaveMessageDto
import com.example.network.dto.NextRoundMessageDto
import com.example.network.dto.PassMessageDto
import com.example.network.dto.PingMessageDto
import com.example.network.dto.PlayMessageDto
import com.example.network.dto.ReadyMessageDto
import com.example.network.dto.ResumeMessageDto
import com.example.network.dto.ServerErrorDto
import com.example.network.dto.ServerMessage
import com.example.network.dto.ServerMessageParser
import com.example.network.dto.SettingsMessageDto
import com.example.network.dto.StartMessageDto
import com.example.network.dto.UnoMessageDto
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.min
import kotlin.random.Random

enum class DisconnectReason {
    KICKED,
    REPLACED_ELSEWHERE,
    MANUAL_DISCONNECT,
    INVALID_CONFIG,
}

sealed class ConnectionState {
    data object Disconnected : ConnectionState()
    data object Connecting : ConnectionState()
    data class Connected(val isReconnecting: Boolean) : ConnectionState()
    data class Reconnecting(val attempt: Int, val nextRetryMs: Long) : ConnectionState()
    data class Terminated(val reason: DisconnectReason) : ConnectionState()
}

sealed class AckResult {
    data class Success(
        val rid: Int?,
        val code: String? = null,
        val playerId: String? = null,
        val token: String? = null,
    ) : AckResult() {
        override fun toString(): String =
            "Success(rid=$rid, code=$code, playerId=$playerId, token=${if (token != null) "<REDACTED>" else "null"})"
    }

    data class Failure(
        val code: String,
        val message: String,
        val rid: Int? = null,
    ) : AckResult()
}

/** Minimal socket handle abstraction enabling deterministic unit tests without a live server. */
interface WebSocketHandle {
    fun send(text: String): Boolean
    fun close(code: Int, reason: String?): Boolean
    fun cancel()
}

fun interface WebSocketFactory {
    fun open(url: String, listener: WebSocketListener): WebSocketHandle
}

private class OkHttpWebSocketFactory(
    private val client: OkHttpClient,
) : WebSocketFactory {
    override fun open(url: String, listener: WebSocketListener): WebSocketHandle {
        val request = Request.Builder().url(url).build()
        val socket = client.newWebSocket(request, listener)
        return object : WebSocketHandle {
            override fun send(text: String): Boolean = socket.send(text)
            override fun close(code: Int, reason: String?): Boolean = socket.close(code, reason)
            override fun cancel() = socket.cancel()
        }
    }
}

/**
 * Low-level RFC 6455 WebSocket client for jackerle/uno.
 *
 * Security & correctness invariants:
 * - Never logs raw JSON frames or session tokens.
 * - Uses unique `rid` values correlated to 10-second `ack` timeouts.
 * - Configured with OkHttp 10-second RFC 6455 WebSocket ping interval.
 * - Sends application-level JSON `ping` every 15 seconds while connected.
 * - Exponential backoff with jitter (matches `public/js/core/net.js:65-66`).
 * - Stops reconnecting on explicit `kicked` or `replaced` (code 4000).
 * - Never sends `resume` automatically unless [savedTokenProvider] supplies a non-blank token.
 */
class UnoWebSocketClient(
    private val serverConfig: UnoServerConfig,
    private val serializer: ClientMessageSerializer = ClientMessageSerializer(),
    private val parser: ServerMessageParser = ServerMessageParser(),
    private val savedTokenProvider: () -> String? = { null },
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val socketFactory: WebSocketFactory = OkHttpWebSocketFactory(defaultOkHttpClient()),
    private val ackTimeoutMs: Long = UnoServerConfig.ACK_TIMEOUT_MS,
    private val appPingIntervalMs: Long = UnoServerConfig.APP_PING_INTERVAL_MS,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
    private val jitterMs: () -> Long = { Random.nextLong(0L, 301L) },
    private val onMalformedMessage: (String) -> Unit = {},
    private val onUnknownMessage: (String) -> Unit = {},
) {
    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _messages = MutableSharedFlow<ServerMessage>(extraBufferCapacity = 64)
    val messages: SharedFlow<ServerMessage> = _messages.asSharedFlow()

    private val _clockOffsetMs = MutableStateFlow(0L)
    val clockOffsetMs: StateFlow<Long> = _clockOffsetMs.asStateFlow()

    private val ridCounter = AtomicInteger(0)
    private val pendingAcks = ConcurrentHashMap<Int, CompletableDeferred<AckResult>>()
    private val everOpened = AtomicBoolean(false)
    private val shouldReconnect = AtomicBoolean(false)
    private val terminated = AtomicBoolean(false)
    private val retryAttempt = AtomicInteger(0)

    @Volatile
    private var activeSocket: WebSocketHandle? = null

    @Volatile
    private var pingJob: Job? = null

    @Volatile
    private var reconnectJob: Job? = null

    fun connect() {
        terminated.set(false)
        shouldReconnect.set(true)
        reconnectJob?.cancel()
        openSocket(isRetry = false)
    }

    fun disconnect(reason: DisconnectReason = DisconnectReason.MANUAL_DISCONNECT) {
        shouldReconnect.set(false)
        terminated.set(true)
        reconnectJob?.cancel()
        reconnectJob = null
        stopAppPingLoop()
        val socket = activeSocket
        activeSocket = null
        socket?.close(1000, reason.name)
        failAllPendingAcks("CONNECTION_LOST", "Disconnected from server")
        _connectionState.value = ConnectionState.Terminated(reason)
    }

    private fun openSocket(isRetry: Boolean) {
        if (terminated.get()) return
        _connectionState.value = if (isRetry) {
            ConnectionState.Reconnecting(
                attempt = retryAttempt.get(),
                nextRetryMs = 0L,
            )
        } else {
            ConnectionState.Connecting
        }

        var openedSocket: WebSocketHandle? = null
        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                handleOpen(openedSocket)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleIncomingText(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(code, reason)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                handleClosedOrFailed(openedSocket, code)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                handleClosedOrFailed(openedSocket, code = null)
            }
        }

        openedSocket = socketFactory.open(serverConfig.webSocketUrl, listener)
        activeSocket = openedSocket
    }

    internal fun handleOpen(socket: WebSocketHandle?) {
        if (socket != null && socket !== activeSocket) return
        val wasEverOpened = everOpened.getAndSet(true)
        retryAttempt.set(0)
        _connectionState.value = ConnectionState.Connected(isReconnecting = wasEverOpened)
        startAppPingLoop()
        sendAppPing()

        // Never automatically resume unless a valid saved session token exists.
        val savedToken = savedTokenProvider()?.takeIf { it.isNotBlank() }
        if (savedToken != null) {
            scope.launch {
                resumeSession(savedToken)
            }
        }
    }

    internal fun handleIncomingText(rawText: String) {
        val message = parser.parse(rawText)
        when (message) {
            is ServerMessage.Ack -> {
                val result = if (message.ok) {
                    AckResult.Success(
                        rid = message.rid,
                        code = message.code,
                        playerId = message.playerId,
                        token = message.token,
                    )
                } else {
                    val err: ServerErrorDto? = message.error
                    AckResult.Failure(
                        code = err?.code ?: "UNKNOWN_ERROR",
                        message = err?.message ?: "Request failed",
                        rid = message.rid,
                    )
                }
                message.rid?.let { rid ->
                    pendingAcks.remove(rid)?.complete(result)
                }
                _messages.tryEmit(message)
            }
            is ServerMessage.Pong -> {
                val localNow = nowMs()
                val rtt = message.clientTime?.let { (localNow.toDouble() - it).coerceAtLeast(0.0) } ?: 0.0
                updateClockOffset(serverNow = message.serverNow, rttMs = rtt)
                _messages.tryEmit(message)
            }
            is ServerMessage.State -> {
                updateClockOffset(serverNow = message.snapshot.serverNow, rttMs = 0.0)
                _messages.tryEmit(message)
            }
            ServerMessage.Kicked -> {
                terminateFromServer(DisconnectReason.KICKED, message)
            }
            ServerMessage.Replaced -> {
                terminateFromServer(DisconnectReason.REPLACED_ELSEWHERE, message)
            }
            is ServerMessage.Unknown -> {
                onUnknownMessage(message.type)
                _messages.tryEmit(message)
            }
            is ServerMessage.Malformed -> {
                onMalformedMessage(message.reason)
            }
        }
    }

    internal fun handleClosedOrFailed(socket: WebSocketHandle?, code: Int?) {
        if (socket != null && socket !== activeSocket) return
        activeSocket = null
        stopAppPingLoop()
        failAllPendingAcks("CONNECTION_LOST", "Connection lost")

        if (code == UnoServerConfig.SESSION_REPLACED_CLOSE_CODE) {
            shouldReconnect.set(false)
            terminated.set(true)
            _connectionState.value = ConnectionState.Terminated(DisconnectReason.REPLACED_ELSEWHERE)
            return
        }

        if (terminated.get() || !shouldReconnect.get()) {
            if (!terminated.get()) {
                _connectionState.value = ConnectionState.Disconnected
            }
            return
        }

        val attempt = retryAttempt.getAndIncrement()
        val delayMs = computeBackoffDelayMs(attempt, jitterMs())
        _connectionState.value = ConnectionState.Reconnecting(attempt = attempt + 1, nextRetryMs = delayMs)
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(delayMs)
            if (isActive && shouldReconnect.get() && !terminated.get()) {
                openSocket(isRetry = true)
            }
        }
    }

    private fun terminateFromServer(reason: DisconnectReason, terminalMessage: ServerMessage) {
        shouldReconnect.set(false)
        terminated.set(true)
        reconnectJob?.cancel()
        stopAppPingLoop()
        val socket = activeSocket
        activeSocket = null
        failAllPendingAcks("CONNECTION_LOST", "Session terminated: ${reason.name}")
        _messages.tryEmit(terminalMessage)
        _connectionState.value = ConnectionState.Terminated(reason)
        socket?.close(1000, reason.name)
    }

    private fun startAppPingLoop() {
        stopAppPingLoop()
        pingJob = scope.launch {
            while (isActive) {
                delay(appPingIntervalMs)
                sendAppPing()
            }
        }
    }

    private fun stopAppPingLoop() {
        pingJob?.cancel()
        pingJob = null
    }

    fun sendAppPing(): Boolean {
        val socket = activeSocket ?: return false
        val json = serializer.toJson(PingMessageDto(clientTime = nowMs().toDouble()))
        return socket.send(json)
    }

    private fun updateClockOffset(serverNow: Long, rttMs: Double) {
        val sample = (serverNow - nowMs() + (rttMs / 2.0)).toLong()
        val current = _clockOffsetMs.value
        _clockOffsetMs.value = if (current == 0L) {
            sample
        } else {
            ((current * 0.7) + (sample * 0.3)).toLong()
        }
    }

    private fun failAllPendingAcks(code: String, message: String) {
        val entries = pendingAcks.keys.toList()
        for (rid in entries) {
            pendingAcks.remove(rid)?.complete(AckResult.Failure(code = code, message = message, rid = rid))
        }
    }

    private suspend fun sendRequest(buildMessage: (rid: Int) -> ClientMessageDto): AckResult {
        val socket = activeSocket
            ?: return AckResult.Failure("CONNECTION_LOST", "Not connected to the server")

        val rid = ridCounter.incrementAndGet()
        val deferred = CompletableDeferred<AckResult>()
        pendingAcks[rid] = deferred

        val payload = serializer.toJson(buildMessage(rid))
        val enqueued = try {
            socket.send(payload)
        } catch (_: Exception) {
            false
        }

        if (!enqueued) {
            pendingAcks.remove(rid)
            return AckResult.Failure("CONNECTION_LOST", "Failed to send request", rid = rid)
        }

        return try {
            withTimeoutOrNull(ackTimeoutMs) {
                deferred.await()
            } ?: AckResult.Failure("TIMEOUT", "The server did not respond", rid = rid)
        } finally {
            pendingAcks.remove(rid)
        }
    }

    // --------------------------------------------------------- Protocol Commands

    suspend fun createRoom(name: String, avatar: String, maxPlayers: Int): AckResult {
        val cleanName = UnoServerConfig.sanitizeDisplayName(name)
        val clamped = maxPlayers.coerceIn(UnoServerConfig.MIN_PLAYERS, UnoServerConfig.MAX_PLAYERS)
        return sendRequest { rid ->
            CreateRoomMessageDto(rid = rid, name = cleanName, avatar = avatar, maxPlayers = clamped)
        }
    }

    suspend fun joinRoom(name: String, avatar: String, code: String): AckResult {
        val cleanName = UnoServerConfig.sanitizeDisplayName(name)
        val cleanCode = UnoServerConfig.normalizeRoomCode(code)
        return sendRequest { rid ->
            JoinRoomMessageDto(rid = rid, name = cleanName, avatar = avatar, code = cleanCode)
        }
    }

    suspend fun resumeSession(token: String): AckResult =
        sendRequest { rid -> ResumeMessageDto(rid = rid, token = token) }

    suspend fun leaveRoom(): AckResult =
        sendRequest { rid -> LeaveMessageDto(rid = rid) }

    suspend fun setReady(ready: Boolean): AckResult =
        sendRequest { rid -> ReadyMessageDto(rid = rid, ready = ready) }

    suspend fun updateSettings(
        maxPlayers: Int? = null,
        turnTime: Int? = null,
        targetScore: Int? = null,
    ): AckResult = sendRequest { rid ->
        SettingsMessageDto(
            rid = rid,
            maxPlayers = maxPlayers?.coerceIn(UnoServerConfig.MIN_PLAYERS, UnoServerConfig.MAX_PLAYERS),
            turnTime = turnTime,
            targetScore = targetScore,
        )
    }

    suspend fun kickPlayer(playerId: String): AckResult =
        sendRequest { rid -> KickMessageDto(rid = rid, playerId = playerId) }

    suspend fun addBot(): AckResult =
        sendRequest { rid -> AddBotMessageDto(rid = rid) }

    suspend fun startGame(): AckResult =
        sendRequest { rid -> StartMessageDto(rid = rid) }

    suspend fun nextRound(): AckResult =
        sendRequest { rid -> NextRoundMessageDto(rid = rid) }

    suspend fun backToLobby(): AckResult =
        sendRequest { rid -> BackToLobbyMessageDto(rid = rid) }

    /**
     * Plays a card. For Wild / Wild Draw Four cards, [color] MUST be supplied inline.
     */
    suspend fun playCard(cardId: String, color: String? = null): AckResult =
        sendRequest { rid -> PlayMessageDto(rid = rid, cardId = cardId, color = color) }

    suspend fun drawCard(): AckResult =
        sendRequest { rid -> DrawMessageDto(rid = rid) }

    suspend fun passTurn(): AckResult =
        sendRequest { rid -> PassMessageDto(rid = rid) }

    suspend fun callUno(): AckResult =
        sendRequest { rid -> UnoMessageDto(rid = rid) }

    suspend fun catchUno(targetId: String): AckResult =
        sendRequest { rid -> CatchMessageDto(rid = rid, targetId = targetId) }

    suspend fun challengeWildDrawFour(): AckResult =
        sendRequest { rid -> ChallengeMessageDto(rid = rid) }

    suspend fun acceptWildDrawFour(): AckResult =
        sendRequest { rid -> AcceptMessageDto(rid = rid) }

    /**
     * Used ONLY for the starter Wild card scenario (`pending.type == "chooseColor"`).
     */
    suspend fun chooseStarterColor(color: String): AckResult =
        sendRequest { rid -> ChooseColorMessageDto(rid = rid, color = color) }

    companion object {
        fun computeBackoffDelayMs(attempt: Int, jitterMs: Long): Long {
            val clampedShift = attempt.coerceIn(0, 4)
            val base = min(5_000L, 400L * (1L shl clampedShift))
            return base + jitterMs.coerceIn(0L, 300L)
        }

        fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .pingInterval(UnoServerConfig.WS_PING_INTERVAL_SECONDS, TimeUnit.SECONDS)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .build()
    }
}
