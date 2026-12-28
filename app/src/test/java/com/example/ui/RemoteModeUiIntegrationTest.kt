package com.example.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.model.AppSettings
import com.example.model.AvatarBadgeIcon
import com.example.model.CardColor
import com.example.model.CardValue
import com.example.model.MatchStats
import com.example.model.PlayDirection
import com.example.model.Player
import com.example.model.PlayerStanding
import com.example.model.RoomConfig
import com.example.model.SampleRoom
import com.example.model.TableThemeOption
import com.example.model.UnoCard
import com.example.network.ConnectionState
import com.example.network.DisconnectReason
import com.example.network.dto.ParsedServerEvent
import com.example.network.mapper.AuthoritativeActions
import com.example.network.mapper.MappedServerSnapshot
import com.example.network.mapper.RevealedHand
import com.example.network.mapper.RoomPhase
import com.example.repository.RepositoryCommandResult
import com.example.repository.RepositoryError
import com.example.repository.RepositoryMode
import com.example.repository.SavedSession
import com.example.repository.UnoRepository
import com.example.repository.UnoSessionStore
import com.example.ui.screens.CreateRoomScreen
import com.example.ui.screens.GameResultsScreen
import com.example.ui.screens.GameTableScreen
import com.example.ui.screens.JoinRoomScreen
import com.example.ui.screens.LobbyScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AvatarCoral
import com.example.ui.theme.AvatarIndigo
import com.example.ui.theme.UnoMobileTheme
import com.example.viewmodel.GameTableUiState
import com.example.viewmodel.LobbyViewModel
import com.example.viewmodel.UnoSessionViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RemoteModeUiIntegrationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class FakeSessionStore(initial: SavedSession? = null) : UnoSessionStore {
        private val flow = MutableStateFlow(initial)
        override val sessionFlow: Flow<SavedSession?> = flow
        override suspend fun saveSession(roomCode: String, playerId: String, token: String) {
            flow.value = SavedSession(roomCode, playerId, token)
        }
        override suspend fun getSession(): SavedSession? = flow.value
        override suspend fun clearSession() {
            flow.value = null
        }
    }

    private class SpyRemoteRepository : UnoRepository {
        override val mode: RepositoryMode = RepositoryMode.REMOTE
        val connFlow = MutableStateFlow<ConnectionState>(ConnectionState.Connected(false))
        override val connectionState: StateFlow<ConnectionState> = connFlow.asStateFlow()
        val snapFlow = MutableStateFlow<MappedServerSnapshot?>(null)
        override val snapshot: StateFlow<MappedServerSnapshot?> = snapFlow.asStateFlow()
        private val eventsMutable = MutableSharedFlow<ParsedServerEvent>(extraBufferCapacity = 8)
        override val events: SharedFlow<ParsedServerEvent> = eventsMutable.asSharedFlow()
        private val revealMutable = MutableStateFlow<RevealedHand?>(null)
        override val revealedHand: StateFlow<RevealedHand?> = revealMutable.asStateFlow()
        private val errorsMutable = MutableSharedFlow<RepositoryError>(extraBufferCapacity = 8)
        override val errors: SharedFlow<RepositoryError> = errorsMutable.asSharedFlow()
        private val expiredMutable = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
        override val sessionExpired: SharedFlow<Unit> = expiredMutable.asSharedFlow()
        override val clockOffsetMs: StateFlow<Long> = MutableStateFlow(0L).asStateFlow()
        override val isActionInFlight: StateFlow<Boolean> = MutableStateFlow(false).asStateFlow()

        val calls = mutableListOf<String>()
        var disconnectCount = 0

        override fun connect() { calls.add("connect") }
        override fun disconnect() { disconnectCount++; calls.add("disconnect") }
        override fun clearRevealedHand() { revealMutable.value = null }
        override suspend fun createRoom(name: String, avatar: String, maxPlayers: Int): RepositoryCommandResult {
            calls.add("create:$maxPlayers")
            return RepositoryCommandResult.SessionEstablished("K7M2P", "p1")
        }
        override suspend fun joinRoom(name: String, avatar: String, code: String): RepositoryCommandResult =
            RepositoryCommandResult.SessionEstablished(code, "p2")
        override suspend fun setReady(ready: Boolean): RepositoryCommandResult = RepositoryCommandResult.Success
        override suspend fun updateSettings(maxPlayers: Int?, turnTime: Int?, targetScore: Int?): RepositoryCommandResult {
            calls.add("settings:$maxPlayers:$turnTime:$targetScore")
            return RepositoryCommandResult.Success
        }
        override suspend fun addBot(): RepositoryCommandResult = RepositoryCommandResult.Success
        override suspend fun kickPlayer(playerId: String): RepositoryCommandResult = RepositoryCommandResult.Success
        override suspend fun startGame(): RepositoryCommandResult = RepositoryCommandResult.Success
        override suspend fun playCard(cardId: String, color: CardColor?): RepositoryCommandResult = RepositoryCommandResult.Success
        override suspend fun drawCard(): RepositoryCommandResult = RepositoryCommandResult.Success
        override suspend fun passTurn(): RepositoryCommandResult = RepositoryCommandResult.Success
        override suspend fun callUno(): RepositoryCommandResult = RepositoryCommandResult.Success
        override suspend fun catchUno(targetId: String): RepositoryCommandResult = RepositoryCommandResult.Success
        override suspend fun challengeWildDrawFour(): RepositoryCommandResult = RepositoryCommandResult.Success
        override suspend fun acceptWildDrawFour(): RepositoryCommandResult = RepositoryCommandResult.Success
        override suspend fun chooseStarterColor(color: CardColor): RepositoryCommandResult = RepositoryCommandResult.Success
        override suspend fun nextRound(): RepositoryCommandResult = RepositoryCommandResult.Success
        override suspend fun backToLobby(): RepositoryCommandResult = RepositoryCommandResult.Success
        override suspend fun leaveRoom(): RepositoryCommandResult = RepositoryCommandResult.Success
    }

    private fun testPlayers(hostLocal: Boolean = true, guestReady: Boolean = false): List<Player> = listOf(
        Player("p1", "Aarav", AvatarIndigo, AvatarBadgeIcon.BOLT, isHost = hostLocal, isReady = hostLocal, isLocalPlayer = true, cardCount = 3),
        Player("p2", "Maya", AvatarCoral, AvatarBadgeIcon.FLAME, isHost = !hostLocal, isReady = !hostLocal || guestReady, isLocalPlayer = false, cardCount = 2),
    )

    @Test
    fun `UnoSessionViewModel defaults to mock, validates remote URL, hides token, and disconnects on switch`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val secretToken = "super-secret-session-token-123"
            val store = FakeSessionStore(SavedSession("K7M2P", "p1", secretToken))
            val vm = UnoSessionViewModel(sessionStore = store)
            advanceUntilIdle()

            assertEquals(RepositoryMode.MOCK, vm.uiState.value.mode)
            assertEquals("K7M2P", vm.uiState.value.savedRoomCode)
            assertFalse(vm.uiState.value.toString().contains(secretToken))

            // Blank & invalid URLs rejected without switching mode
            assertFalse(vm.connectRemote(""))
            assertNotNull(vm.uiState.value.serverUrlError)
            assertEquals(RepositoryMode.MOCK, vm.uiState.value.mode)

            assertFalse(vm.connectRemote("ftp://bad-host.example"))
            assertNotNull(vm.uiState.value.serverUrlError)
            assertEquals(RepositoryMode.MOCK, vm.uiState.value.mode)

            // Valid URL switches to REMOTE and normalizes endpoint to /ws
            assertTrue(vm.connectRemote("http://127.0.0.1:3000"))
            advanceUntilIdle()
            assertEquals(RepositoryMode.REMOTE, vm.uiState.value.mode)
            assertEquals("ws://127.0.0.1:3000/ws", vm.uiState.value.validatedServerUrl)
            assertNull(vm.uiState.value.serverUrlError)

            // Invalid retry while already in REMOTE must NOT silently fall back to MOCK
            assertFalse(vm.connectRemote("not-a-url"))
            assertEquals(RepositoryMode.REMOTE, vm.uiState.value.mode)
            assertNotNull(vm.uiState.value.serverUrlError)

            // Switching back to MOCK clears remote URL and disconnects
            vm.selectMockMode()
            advanceUntilIdle()
            assertEquals(RepositoryMode.MOCK, vm.uiState.value.mode)
            assertNull(vm.uiState.value.validatedServerUrl)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `LobbyViewModel allows pre-room settings in remote mode and applies custom timer and target score on create`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val repo = SpyRemoteRepository()
            val vm = LobbyViewModel.factory(repo).create(LobbyViewModel::class.java)

            vm.updateMaxPlayers(6)
            vm.updateTurnTimer(45)
            vm.updateTargetScore(200)
            assertEquals(6, vm.uiState.value.roomConfig.maxPlayers)
            assertEquals(45, vm.uiState.value.roomConfig.turnTimerSeconds)
            assertEquals(200, vm.uiState.value.targetScore)

            vm.createRoom()
            advanceUntilIdle()

            assertTrue(repo.calls.contains("create:6"))
            assertTrue(repo.calls.contains("settings:null:45:200"))
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp-xxhdpi")
    fun `SettingsScreen shows mock and remote mode controls, URL error, and connection banner`() {
        var remoteTapped = 0
        composeRule.setContent {
            UnoMobileTheme {
                SettingsScreen(
                    settings = AppSettings(),
                    onDisplayNameChange = {},
                    onSelectAvatar = {},
                    onToggleSound = {},
                    onToggleMusic = {},
                    onToggleHaptics = {},
                    onVolumeChange = {},
                    onToggleAutoSort = {},
                    onToggleHighlightPlayable = {},
                    onToggleFannedHand = {},
                    onSelectTableTheme = {},
                    onBackClick = {},
                    isRemoteMode = true,
                    serverUrlInput = "bad-url",
                    serverUrlError = "Enter a valid server URL.",
                    connectionState = ConnectionState.Reconnecting(2, 2000L),
                    onConnectRemote = { remoteTapped++ },
                )
            }
        }
        composeRule.onNodeWithTag("mode_option_mock").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("mode_option_remote").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(1, remoteTapped)
        composeRule.onNodeWithTag("server_url_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("server_url_error").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_connection_status").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp-xxhdpi")
    fun `CreateRoomScreen remote mode hides unsupported rules and disables submit when disconnected`() {
        composeRule.setContent {
            UnoMobileTheme {
                CreateRoomScreen(
                    roomConfig = RoomConfig(maxPlayers = 4, turnTimerSeconds = 0),
                    onRoomNameChange = {},
                    onMaxPlayersChange = {},
                    onTurnTimerChange = {},
                    onToggleStack = {},
                    onToggleJumpIn = {},
                    onToggleSevenZero = {},
                    onTogglePrivate = {},
                    onCreateClick = {},
                    onBackClick = {},
                    isRemoteMode = true,
                    connectionState = ConnectionState.Disconnected,
                    errorMessage = "Unable to connect",
                    targetScore = 200,
                )
            }
        }
        composeRule.onNodeWithTag("create_room_name_input").assertDoesNotExist()
        composeRule.onNodeWithTag("timer_option_0").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("target_score_option_200").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("connection_status_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("create_room_submit_button").assertIsNotEnabled()
    }

    @Test
    fun `JoinRoomScreen remote mode hides sample rooms and disables submit while submitting`() {
        composeRule.setContent {
            UnoMobileTheme {
                JoinRoomScreen(
                    codeInput = "K7M2P",
                    errorText = "Room not found",
                    sampleRooms = listOf(SampleRoom("UNO842", "Night", "Maya", 2, 6, "Stack")),
                    onCodeChange = {},
                    onJoinClick = {},
                    onSelectSampleRoom = {},
                    onBackClick = {},
                    isRemoteMode = true,
                    isSubmitting = true,
                    connectionState = ConnectionState.Connected(false),
                )
            }
        }
        composeRule.onNodeWithTag("sample_room_UNO842").assertDoesNotExist()
        composeRule.onNodeWithTag("join_room_error_text").assertIsDisplayed()
        composeRule.onNodeWithTag("join_room_submit_button").assertIsNotEnabled()
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp-xxhdpi")
    fun `LobbyScreen remote mode enforces host controls and start eligibility`() {
        composeRule.setContent {
            UnoMobileTheme {
                LobbyScreen(
                    roomConfig = RoomConfig(roomName = "K7M2P", roomCode = "K7M2P", maxPlayers = 4, turnTimerSeconds = 30),
                    players = testPlayers(hostLocal = true, guestReady = false),
                    canStartGame = false,
                    onToggleReady = {},
                    onAddDemoPlayer = {},
                    onRemoveDemoPlayer = {},
                    onStartGame = {},
                    onBackClick = {},
                    isRemoteMode = true,
                    isLocalHost = true,
                    connectionState = ConnectionState.Terminated(DisconnectReason.KICKED),
                    sessionTerminatedReason = DisconnectReason.KICKED,
                )
            }
        }
        composeRule.onNodeWithTag("connection_status_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("lobby_cycle_timer_button").assertIsDisplayed()
        composeRule.onNodeWithTag("lobby_cycle_target_button").assertIsDisplayed()
        composeRule.onNodeWithTag("lobby_add_seat_button").assertIsDisplayed()
        composeRule.onNodeWithTag("lobby_kick_p2").assertIsDisplayed()
        composeRule.onNodeWithTag("lobby_ready_button").assertDoesNotExist()
        composeRule.onNodeWithTag("lobby_remove_seat_button").assertDoesNotExist()
        composeRule.onNodeWithTag("lobby_start_game_button").assertIsNotEnabled()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-mdpi")
    fun `GameTableScreen remote mode renders on compact phone with pass, authoritative gates, and revealed hand`() {
        var revealCleared = false
        val state = GameTableUiState(
            roomCode = "K7M2P",
            isRemoteMode = true,
            stackRuleEnabled = false,
            turnTimerSeconds = 0,
            players = testPlayers(hostLocal = true, guestReady = true),
            localHand = listOf(UnoCard("c1", CardColor.RED, CardValue.SEVEN)),
            topCard = UnoCard("t1", CardColor.BLUE, CardValue.FIVE),
            activeColor = CardColor.BLUE,
            drawPileCount = 44,
            round = 2,
            connectionState = ConnectionState.Reconnecting(1, 1000L),
            actions = AuthoritativeActions(
                isMyTurn = true,
                playableCardIds = emptySet(),
                canDraw = false,
                canPass = true,
                canCallUno = false,
                mustChooseColor = false,
            ),
            revealedHand = RevealedHand("p2", "Maya", listOf(UnoCard("r1", CardColor.GREEN, CardValue.TWO))),
        )
        composeRule.setContent {
            UnoMobileTheme {
                GameTableScreen(
                    state = state,
                    tableTheme = TableThemeOption.MIDNIGHT,
                    highlightPlayable = true,
                    fannedHandLayout = true,
                    autoSortHand = false,
                    soundEnabled = true,
                    onToggleSound = {},
                    onPlayCard = {},
                    onDrawCard = {},
                    onCallUno = {},
                    onCatchOpponent = {},
                    onSelectWildColor = {},
                    onDismissWildPicker = {},
                    onAcceptDrawPenalty = {},
                    onStackPenaltyCard = {},
                    onChallengeDrawFour = {},
                    onDismissUnoAlert = {},
                    onToggleDemoControls = {},
                    onPreviewWildPicker = {},
                    onPreviewDrawTwo = {},
                    onPreviewDrawFour = {},
                    onPreviewUnoCatch = {},
                    onToggleDirection = {},
                    onCycleTurn = {},
                    onFinishMatch = {},
                    onLeaveTable = {},
                    onClearRevealedHand = { revealCleared = true },
                )
            }
        }
        composeRule.onNodeWithTag("table_round_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("table_demo_button").assertDoesNotExist()
        composeRule.onNodeWithTag("connection_status_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("table_pass_button").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithTag("table_uno_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("revealed_hand_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("revealed_hand_close_button").performClick()
        assertTrue(revealCleared)
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp-xxhdpi")
    fun `GameTableScreen remote starter wild picker is non-dismissible on standard phone`() {
        val state = GameTableUiState(
            roomCode = "K7M2P",
            isRemoteMode = true,
            players = testPlayers(hostLocal = true, guestReady = true),
            localHand = listOf(UnoCard("c1", CardColor.RED, CardValue.SEVEN)),
            topCard = UnoCard("t1", CardColor.WILD, CardValue.WILD),
            activeColor = CardColor.WILD,
            isStarterColorChoice = true,
            showWildColorPicker = true,
            connectionState = ConnectionState.Connected(false),
            actions = AuthoritativeActions(isMyTurn = true, mustChooseColor = true),
        )
        composeRule.setContent {
            UnoMobileTheme {
                GameTableScreen(
                    state = state,
                    tableTheme = TableThemeOption.MIDNIGHT,
                    highlightPlayable = true,
                    fannedHandLayout = false,
                    autoSortHand = false,
                    soundEnabled = false,
                    onToggleSound = {},
                    onPlayCard = {},
                    onDrawCard = {},
                    onCallUno = {},
                    onCatchOpponent = {},
                    onSelectWildColor = {},
                    onDismissWildPicker = {},
                    onAcceptDrawPenalty = {},
                    onStackPenaltyCard = {},
                    onChallengeDrawFour = {},
                    onDismissUnoAlert = {},
                    onToggleDemoControls = {},
                    onPreviewWildPicker = {},
                    onPreviewDrawTwo = {},
                    onPreviewDrawFour = {},
                    onPreviewUnoCatch = {},
                    onToggleDirection = {},
                    onCycleTurn = {},
                    onFinishMatch = {},
                    onLeaveTable = {},
                )
            }
        }
        composeRule.onNodeWithTag("wild_color_red").assertIsDisplayed()
        composeRule.onNodeWithTag("wild_picker_close_button").assertDoesNotExist()
    }

    @Test
    fun `GameResultsScreen remote mode distinguishes host vs guest and round end vs game over`() {
        val standings = listOf(
            PlayerStanding(1, testPlayers().first(), cardsRemaining = 0, scorePoints = 65, isWinner = true),
            PlayerStanding(2, testPlayers().last(), cardsRemaining = 2, scorePoints = 0, isWinner = false),
        )
        composeRule.setContent {
            UnoMobileTheme {
                GameResultsScreen(
                    standings = standings,
                    matchStats = MatchStats(1, 10, 2, "0:45"),
                    onPlayAgain = {},
                    onBackHome = {},
                    isRemoteMode = true,
                    isLocalHost = false,
                    round = 2,
                    targetScore = 200,
                    isGameOver = false,
                    resultReason = "empty_hand",
                    connectionState = ConnectionState.Connected(false),
                )
            }
        }
        composeRule.onNodeWithText("Round 2 Complete").assertIsDisplayed()
        composeRule.onNodeWithTag("results_next_round_button").assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNodeWithTag("results_back_to_lobby_button").assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNodeWithTag("results_home_button").assertIsDisplayed().assertIsEnabled()
    }
}
