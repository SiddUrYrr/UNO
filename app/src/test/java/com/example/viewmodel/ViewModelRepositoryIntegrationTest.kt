package com.example.viewmodel

import com.example.model.CardColor
import com.example.model.CardValue
import com.example.model.PlayDirection
import com.example.model.Player
import com.example.model.PlayerStanding
import com.example.model.RoomConfig
import com.example.model.UnoCard
import com.example.network.ConnectionState
import com.example.network.DisconnectReason
import com.example.network.dto.ParsedServerEvent
import com.example.network.mapper.AuthoritativeActions
import com.example.network.mapper.MappedRoundResult
import com.example.network.mapper.MappedServerSnapshot
import com.example.network.mapper.RevealedHand
import com.example.network.mapper.RoomPhase
import com.example.repository.RepositoryCommandResult
import com.example.repository.RepositoryError
import com.example.repository.RepositoryMode
import com.example.repository.UnoRepository
import com.example.ui.theme.AvatarCoral
import com.example.ui.theme.AvatarIndigo
import com.example.model.AvatarBadgeIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelRepositoryIntegrationTest {

    private val testDispatcher = StandardTestDispatcher()

    private class FakeRemoteRepository : UnoRepository {
        override val mode: RepositoryMode = RepositoryMode.REMOTE

        val connectionStateFlow = MutableStateFlow<ConnectionState>(ConnectionState.Connected(false))
        override val connectionState: StateFlow<ConnectionState> = connectionStateFlow.asStateFlow()

        val snapshotFlow = MutableStateFlow<MappedServerSnapshot?>(null)
        override val snapshot: StateFlow<MappedServerSnapshot?> = snapshotFlow.asStateFlow()

        val eventsFlow = MutableSharedFlow<ParsedServerEvent>(extraBufferCapacity = 32)
        override val events: SharedFlow<ParsedServerEvent> = eventsFlow.asSharedFlow()

        val revealedHandFlow = MutableStateFlow<RevealedHand?>(null)
        override val revealedHand: StateFlow<RevealedHand?> = revealedHandFlow.asStateFlow()

        val errorsFlow = MutableSharedFlow<RepositoryError>(extraBufferCapacity = 16)
        override val errors: SharedFlow<RepositoryError> = errorsFlow.asSharedFlow()

        val sessionExpiredFlow = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
        override val sessionExpired: SharedFlow<Unit> = sessionExpiredFlow.asSharedFlow()

        val clockOffsetFlow = MutableStateFlow(125L)
        override val clockOffsetMs: StateFlow<Long> = clockOffsetFlow.asStateFlow()

        val inFlightFlow = MutableStateFlow(false)
        override val isActionInFlight: StateFlow<Boolean> = inFlightFlow.asStateFlow()

        val calls = mutableListOf<String>()

        override fun connect() { calls.add("connect") }
        override fun disconnect() { calls.add("disconnect") }
        override fun clearRevealedHand() {
            calls.add("clearRevealedHand")
            revealedHandFlow.value = null
        }

        override suspend fun createRoom(name: String, avatar: String, maxPlayers: Int): RepositoryCommandResult {
            calls.add("create:$name:$avatar:$maxPlayers")
            return RepositoryCommandResult.SessionEstablished("K7M2P", "p1")
        }

        override suspend fun joinRoom(name: String, avatar: String, code: String): RepositoryCommandResult {
            calls.add("join:$name:$avatar:$code")
            return RepositoryCommandResult.SessionEstablished(code, "p2")
        }

        override suspend fun setReady(ready: Boolean): RepositoryCommandResult {
            calls.add("ready:$ready")
            return RepositoryCommandResult.Success
        }

        override suspend fun updateSettings(maxPlayers: Int?, turnTime: Int?, targetScore: Int?): RepositoryCommandResult {
            calls.add("settings:$maxPlayers:$turnTime:$targetScore")
            return RepositoryCommandResult.Success
        }

        override suspend fun addBot(): RepositoryCommandResult {
            calls.add("addBot")
            return RepositoryCommandResult.Success
        }

        override suspend fun kickPlayer(playerId: String): RepositoryCommandResult {
            calls.add("kick:$playerId")
            return RepositoryCommandResult.Success
        }

        override suspend fun startGame(): RepositoryCommandResult {
            calls.add("start")
            return RepositoryCommandResult.Success
        }

        override suspend fun playCard(cardId: String, color: CardColor?): RepositoryCommandResult {
            calls.add("play:$cardId:${color?.name}")
            return RepositoryCommandResult.Success
        }

        override suspend fun drawCard(): RepositoryCommandResult {
            calls.add("draw")
            return RepositoryCommandResult.Success
        }

        override suspend fun passTurn(): RepositoryCommandResult {
            calls.add("pass")
            return RepositoryCommandResult.Success
        }

        override suspend fun callUno(): RepositoryCommandResult {
            calls.add("uno")
            return RepositoryCommandResult.Success
        }

        override suspend fun catchUno(targetId: String): RepositoryCommandResult {
            calls.add("catch:$targetId")
            return RepositoryCommandResult.Success
        }

        override suspend fun challengeWildDrawFour(): RepositoryCommandResult {
            calls.add("challenge")
            return RepositoryCommandResult.Success
        }

        override suspend fun acceptWildDrawFour(): RepositoryCommandResult {
            calls.add("accept")
            return RepositoryCommandResult.Success
        }

        override suspend fun chooseStarterColor(color: CardColor): RepositoryCommandResult {
            calls.add("chooseColor:${color.name}")
            return RepositoryCommandResult.Success
        }

        override suspend fun nextRound(): RepositoryCommandResult {
            calls.add("nextRound")
            return RepositoryCommandResult.Success
        }

        override suspend fun backToLobby(): RepositoryCommandResult {
            calls.add("backToLobby")
            return RepositoryCommandResult.Success
        }

        override suspend fun leaveRoom(): RepositoryCommandResult {
            calls.add("leave")
            return RepositoryCommandResult.Success
        }
    }

    private fun sampleSnapshot(
        phase: RoomPhase = RoomPhase.LOBBY,
        isHost: Boolean = true,
        guestReady: Boolean = false,
        actions: AuthoritativeActions = AuthoritativeActions(),
        hand: List<UnoCard> = listOf(
            UnoCard("c_red7", CardColor.RED, CardValue.SEVEN),
            UnoCard("c_wild", CardColor.WILD, CardValue.WILD),
            UnoCard("c_blue2", CardColor.BLUE, CardValue.TWO),
        ),
        roundResult: MappedRoundResult? = null,
    ): MappedServerSnapshot = MappedServerSnapshot(
        roomConfig = RoomConfig(
            roomName = "K7M2P",
            roomCode = "K7M2P",
            maxPlayers = 4,
            turnTimerSeconds = 30,
            stackDrawCards = false,
        ),
        phase = phase,
        hostId = if (isHost) "p1" else "p2",
        youId = "p1",
        round = 1,
        serverNow = 1700000000000L,
        startsAt = null,
        version = 1,
        players = listOf(
            Player("p1", "Aarav", AvatarIndigo, AvatarBadgeIcon.BOLT, isHost = isHost, isReady = isHost, isLocalPlayer = true, cardCount = hand.size),
            Player("p2", "Maya", AvatarCoral, AvatarBadgeIcon.FLAME, isHost = !isHost, isReady = !isHost || guestReady, isLocalPlayer = false, cardCount = 2),
        ),
        hand = hand,
        actions = actions,
        topCard = UnoCard("top", CardColor.RED, CardValue.FIVE),
        discardTail = listOf(UnoCard("top", CardColor.RED, CardValue.FIVE)),
        discardCount = 1,
        drawPileCount = 80,
        direction = PlayDirection.CLOCKWISE,
        activeColor = CardColor.RED,
        currentPlayerId = if (actions.isMyTurn) "p1" else "p2",
        drawnCardId = null,
        turnEndsAt = 1700000030000L,
        turnDurationMs = 30_000L,
        unoVulnerableId = null,
        pendingPenalty = null,
        roundResult = roundResult,
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `LobbyViewModel wires remote actions and enforces server host and ready rules`() = runTest {
        val repo = FakeRemoteRepository()
        val vm = LobbyViewModel.factory(repo).create(LobbyViewModel::class.java)

        vm.syncLocalPlayerProfile("Aarav", 0)
        vm.createRoom()
        advanceUntilIdle()
        assertTrue(repo.calls.any { it.startsWith("create:Aarav:") })

        // Guest not ready -> host cannot start
        repo.snapshotFlow.value = sampleSnapshot(phase = RoomPhase.LOBBY, isHost = true, guestReady = false)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.canStartGame)
        vm.startGame()
        advanceUntilIdle()
        assertFalse(repo.calls.contains("start"))

        // Guest ready -> host can start
        repo.snapshotFlow.value = sampleSnapshot(phase = RoomPhase.LOBBY, isHost = true, guestReady = true)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.canStartGame)

        vm.updateMaxPlayers(6)
        vm.updateTurnTimer(45)
        vm.updateTargetScore(200)
        vm.addBot()
        vm.kickPlayer("p2")
        vm.startGame()
        vm.leaveRoom()
        advanceUntilIdle()

        assertTrue(repo.calls.contains("settings:6:null:null"))
        assertTrue(repo.calls.contains("settings:null:45:null"))
        assertTrue(repo.calls.contains("settings:null:null:200"))
        assertTrue(repo.calls.contains("addBot"))
        assertTrue(repo.calls.contains("kick:p2"))
        assertTrue(repo.calls.contains("start"))
        assertTrue(repo.calls.contains("leave"))

        // Kicked termination surfaces cleanly
        repo.connectionStateFlow.value = ConnectionState.Terminated(DisconnectReason.KICKED)
        advanceUntilIdle()
        assertEquals(DisconnectReason.KICKED, vm.uiState.value.sessionTerminatedReason)

        // Session expired resets players
        repo.sessionExpiredFlow.emit(Unit)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.players.isEmpty())
    }

    @Test
    fun `GameViewModel obeys server-authoritative actions and disables stacking in remote mode`() = runTest {
        val repo = FakeRemoteRepository()
        val vm = GameViewModel.factory(repo).create(GameViewModel::class.java)

        // Only c_wild is marked playable by server, even though c_red7 matches topCard color locally!
        repo.snapshotFlow.value = sampleSnapshot(
            phase = RoomPhase.PLAYING,
            actions = AuthoritativeActions(
                isMyTurn = true,
                playableCardIds = setOf("c_wild"),
                canDraw = false,
                canPass = false,
                canCallUno = false,
                canChallenge = false,
                mustChooseColor = false,
                canCatch = false,
            ),
        )
        advanceUntilIdle()

        assertEquals(setOf("c_wild"), vm.uiState.value.playableCardIds)
        assertFalse(vm.uiState.value.canStackPlusTwo)
        assertFalse(vm.uiState.value.canStackPlusFour)

        // Non-authorized actions must not hit repository
        vm.playCard(UnoCard("c_red7", CardColor.RED, CardValue.SEVEN))
        vm.drawCard()
        vm.passTurn()
        vm.callUno()
        vm.catchOpponent("p2")
        vm.challengeDrawFour()
        vm.acceptDrawPenalty()
        advanceUntilIdle()
        assertTrue(repo.calls.isEmpty())

        // Wild card from hand opens picker and sends color inline inside play
        vm.playCard(UnoCard("c_wild", CardColor.WILD, CardValue.WILD))
        assertTrue(vm.uiState.value.showWildColorPicker)
        assertFalse(vm.uiState.value.isStarterColorChoice)
        vm.selectWildColor(CardColor.GREEN)
        advanceUntilIdle()
        assertTrue(repo.calls.contains("play:c_wild:GREEN"))

        // Starter Wild card scenario uses chooseStarterColor and blocks dismiss
        repo.snapshotFlow.value = sampleSnapshot(
            phase = RoomPhase.PLAYING,
            actions = AuthoritativeActions(isMyTurn = true, mustChooseColor = true),
        )
        advanceUntilIdle()
        assertTrue(vm.uiState.value.showWildColorPicker)
        assertTrue(vm.uiState.value.isStarterColorChoice)
        vm.dismissWildPicker()
        assertTrue(vm.uiState.value.showWildColorPicker)
        vm.selectWildColor(CardColor.BLUE)
        advanceUntilIdle()
        assertTrue(repo.calls.contains("chooseColor:BLUE"))

        // Authorized draw/pass/uno/catch/challenge/accept all delegate
        repo.snapshotFlow.value = sampleSnapshot(
            phase = RoomPhase.PLAYING,
            actions = AuthoritativeActions(
                isMyTurn = true,
                canDraw = true,
                canPass = true,
                canCallUno = true,
                canChallenge = true,
                canCatch = true,
            ),
        )
        advanceUntilIdle()
        vm.drawCard()
        vm.passTurn()
        vm.callUno()
        vm.catchOpponent("p2")
        vm.challengeDrawFour()
        vm.acceptDrawPenalty()
        advanceUntilIdle()
        assertTrue(repo.calls.containsAll(listOf("draw", "pass", "uno", "catch:p2", "challenge", "accept")))

        // Private reveal flows through and clears
        repo.revealedHandFlow.value = RevealedHand("p2", "Maya", listOf(UnoCard("h1", CardColor.RED, CardValue.ONE)))
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.revealedHand)
        vm.clearRevealedHand()
        advanceUntilIdle()
        assertNull(vm.uiState.value.revealedHand)

        // Round end triggers results navigation with server standings
        val standing = PlayerStanding(
            rank = 1,
            player = Player("p1", "Aarav", AvatarIndigo, AvatarBadgeIcon.BOLT, isLocalPlayer = true, cardCount = 0),
            cardsRemaining = 0,
            scorePoints = 50,
            isWinner = true,
        )
        repo.snapshotFlow.value = sampleSnapshot(
            phase = RoomPhase.ROUND_END,
            roundResult = MappedRoundResult(
                winnerId = "p1",
                winnerName = "Aarav",
                points = 50,
                reason = "empty_hand",
                targetScore = 200,
                gameOver = false,
                standings = listOf(standing),
            ),
        )
        advanceUntilIdle()
        assertTrue(vm.uiState.value.shouldNavigateToResults)
        assertEquals(1, vm.uiState.value.standings.size)
        vm.nextRound()
        vm.backToLobby()
        vm.leaveRoom()
        advanceUntilIdle()
        assertTrue(repo.calls.containsAll(listOf("nextRound", "backToLobby", "leave")))
    }
}
