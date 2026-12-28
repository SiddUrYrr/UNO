package com.example.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.network.mapper.RoomPhase
import com.example.ui.screens.CreateRoomScreen
import com.example.ui.screens.GameResultsScreen
import com.example.ui.screens.GameTableScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.JoinRoomScreen
import com.example.ui.screens.LobbyScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.viewmodel.GameViewModel
import com.example.viewmodel.LobbyViewModel
import com.example.viewmodel.SettingsViewModel
import com.example.viewmodel.UnoSessionViewModel

object UnoRoutes {
    const val SPLASH = "splash"
    const val HOME = "home"
    const val CREATE_ROOM = "create_room"
    const val JOIN_ROOM = "join_room"
    const val LOBBY = "lobby"
    const val GAME_TABLE = "game_table"
    const val RESULTS = "results"
    const val SETTINGS = "settings"
}

@Composable
fun UnoNavHost(
    modifier: Modifier = Modifier,
    startDestination: String = UnoRoutes.SPLASH,
    navController: NavHostController = rememberNavController(),
    lobbyViewModel: LobbyViewModel? = null,
    gameViewModel: GameViewModel? = null,
    settingsViewModel: SettingsViewModel = viewModel(),
    sessionViewModel: UnoSessionViewModel = viewModel(),
) {
    val sessionState by sessionViewModel.uiState.collectAsStateWithLifecycle()
    val activeRepo by sessionViewModel.activeRepository.collectAsStateWithLifecycle()

    val resolvedLobbyVm = lobbyViewModel ?: viewModel(
        key = "lobby_${sessionState.repositoryVersion}",
        factory = LobbyViewModel.factory(activeRepo),
    )
    val resolvedGameVm = gameViewModel ?: viewModel(
        key = "game_${sessionState.repositoryVersion}",
        factory = GameViewModel.factory(activeRepo),
    )

    val lobbyState by resolvedLobbyVm.uiState.collectAsStateWithLifecycle()
    val gameState by resolvedGameVm.uiState.collectAsStateWithLifecycle()
    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val isRemoteMode = sessionState.isRemoteMode || lobbyState.isRemoteMode || gameState.isRemoteMode

    LaunchedEffect(settingsState.displayName, settingsState.selectedAvatarIndex, resolvedLobbyVm) {
        resolvedLobbyVm.syncLocalPlayerProfile(settingsState.displayName, settingsState.selectedAvatarIndex)
    }

    LaunchedEffect(gameState.shouldNavigateToResults) {
        if (gameState.shouldNavigateToResults) {
            resolvedGameVm.consumeResultsNavigation()
            navController.navigate(UnoRoutes.RESULTS) {
                launchSingleTop = true
            }
        }
    }

    // Reactive remote navigation driven strictly by authoritative server state snapshots.
    LaunchedEffect(
        isRemoteMode,
        lobbyState.players.size,
        lobbyState.phase,
        gameState.players.size,
        gameState.phase,
        currentRoute,
    ) {
        if (!isRemoteMode) return@LaunchedEffect
        val inRoom = lobbyState.players.isNotEmpty() || gameState.players.isNotEmpty()
        when {
            (lobbyState.phase == RoomPhase.PLAYING || gameState.phase == RoomPhase.PLAYING) &&
                inRoom &&
                (currentRoute == UnoRoutes.LOBBY || currentRoute == UnoRoutes.CREATE_ROOM || currentRoute == UnoRoutes.JOIN_ROOM) -> {
                navController.navigate(UnoRoutes.GAME_TABLE) {
                    popUpTo(UnoRoutes.HOME)
                    launchSingleTop = true
                }
            }
            lobbyState.phase == RoomPhase.LOBBY &&
                lobbyState.players.isNotEmpty() &&
                (currentRoute == UnoRoutes.CREATE_ROOM || currentRoute == UnoRoutes.JOIN_ROOM) -> {
                navController.navigate(UnoRoutes.LOBBY) {
                    popUpTo(UnoRoutes.HOME)
                    launchSingleTop = true
                }
            }
            gameState.phase == RoomPhase.LOBBY &&
                gameState.players.isNotEmpty() &&
                (currentRoute == UnoRoutes.GAME_TABLE || currentRoute == UnoRoutes.RESULTS) -> {
                navController.navigate(UnoRoutes.LOBBY) {
                    popUpTo(UnoRoutes.HOME)
                    launchSingleTop = true
                }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
    ) {
        composable(UnoRoutes.SPLASH) {
            SplashScreen(
                onFinished = {
                    navController.navigate(UnoRoutes.HOME) {
                        popUpTo(UnoRoutes.SPLASH) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(UnoRoutes.HOME) {
            HomeScreen(
                playerName = settingsState.displayName,
                avatarIndex = settingsState.selectedAvatarIndex,
                onPlayOnline = {
                    if (isRemoteMode) {
                        navController.navigate(UnoRoutes.JOIN_ROOM)
                    } else {
                        resolvedLobbyVm.prepareQuickOnlineLobby()
                        navController.navigate(UnoRoutes.LOBBY)
                    }
                },
                onCreateRoom = { navController.navigate(UnoRoutes.CREATE_ROOM) },
                onJoinRoom = { navController.navigate(UnoRoutes.JOIN_ROOM) },
                onOpenSettings = { navController.navigate(UnoRoutes.SETTINGS) },
                onOpenDemoTable = {
                    resolvedLobbyVm.prepareQuickOnlineLobby()
                    resolvedGameVm.startMockMatch(lobbyState.roomConfig, lobbyState.players)
                    navController.navigate(UnoRoutes.GAME_TABLE)
                },
                isRemoteMode = isRemoteMode,
                connectionState = sessionState.connectionState,
                savedRoomCode = sessionState.savedRoomCode,
                onResumeRoom = {
                    sessionViewModel.retryRemoteConnect()
                    val destination = if (gameState.phase == RoomPhase.PLAYING) {
                        UnoRoutes.GAME_TABLE
                    } else {
                        UnoRoutes.LOBBY
                    }
                    navController.navigate(destination) {
                        launchSingleTop = true
                    }
                },
                onRetryConnect = sessionViewModel::retryRemoteConnect,
            )
        }

        composable(UnoRoutes.CREATE_ROOM) {
            CreateRoomScreen(
                roomConfig = lobbyState.roomConfig,
                onRoomNameChange = resolvedLobbyVm::updateRoomName,
                onMaxPlayersChange = resolvedLobbyVm::updateMaxPlayers,
                onTurnTimerChange = resolvedLobbyVm::updateTurnTimer,
                onToggleStack = resolvedLobbyVm::toggleStackDrawCards,
                onToggleJumpIn = resolvedLobbyVm::toggleJumpIn,
                onToggleSevenZero = resolvedLobbyVm::toggleSevenZero,
                onTogglePrivate = resolvedLobbyVm::togglePrivateRoom,
                onCreateClick = {
                    if (isRemoteMode) {
                        resolvedLobbyVm.createRoom()
                    } else {
                        resolvedLobbyVm.createRoom()
                        navController.navigate(UnoRoutes.LOBBY) {
                            popUpTo(UnoRoutes.HOME)
                        }
                    }
                },
                onBackClick = { navController.popBackStack() },
                isRemoteMode = isRemoteMode,
                isSubmitting = lobbyState.isActionInFlight,
                connectionState = lobbyState.connectionState.takeIf { isRemoteMode } ?: sessionState.connectionState,
                errorMessage = lobbyState.lastError,
                targetScore = lobbyState.targetScore,
                onTargetScoreChange = resolvedLobbyVm::updateTargetScore,
                onRetryConnect = sessionViewModel::retryRemoteConnect,
            )
        }

        composable(UnoRoutes.JOIN_ROOM) {
            JoinRoomScreen(
                codeInput = lobbyState.joinCodeInput,
                errorText = lobbyState.joinError,
                sampleRooms = lobbyState.sampleRooms,
                onCodeChange = resolvedLobbyVm::updateJoinCode,
                onJoinClick = {
                    if (isRemoteMode) {
                        resolvedLobbyVm.tryJoinRoom()
                    } else if (resolvedLobbyVm.tryJoinRoom()) {
                        navController.navigate(UnoRoutes.LOBBY) {
                            popUpTo(UnoRoutes.HOME)
                        }
                    }
                },
                onSelectSampleRoom = { code ->
                    if (!isRemoteMode && resolvedLobbyVm.tryJoinRoom(code)) {
                        navController.navigate(UnoRoutes.LOBBY) {
                            popUpTo(UnoRoutes.HOME)
                        }
                    }
                },
                onBackClick = { navController.popBackStack() },
                isRemoteMode = isRemoteMode,
                isSubmitting = lobbyState.isActionInFlight,
                connectionState = lobbyState.connectionState.takeIf { isRemoteMode } ?: sessionState.connectionState,
                onRetryConnect = sessionViewModel::retryRemoteConnect,
            )
        }

        composable(UnoRoutes.LOBBY) {
            LobbyScreen(
                roomConfig = lobbyState.roomConfig,
                players = lobbyState.players,
                canStartGame = lobbyState.canStartGame,
                onToggleReady = resolvedLobbyVm::toggleLocalReady,
                onAddDemoPlayer = {
                    if (isRemoteMode) {
                        resolvedLobbyVm.addBot()
                    } else {
                        resolvedLobbyVm.addDemoPlayer()
                    }
                },
                onRemoveDemoPlayer = resolvedLobbyVm::removeDemoPlayer,
                onStartGame = {
                    if (isRemoteMode) {
                        resolvedLobbyVm.startGame()
                    } else {
                        resolvedGameVm.startMockMatch(lobbyState.roomConfig, lobbyState.players)
                        navController.navigate(UnoRoutes.GAME_TABLE)
                    }
                },
                onBackClick = {
                    if (isRemoteMode) {
                        resolvedLobbyVm.leaveRoom()
                    }
                    navController.popBackStack()
                },
                isRemoteMode = isRemoteMode,
                isLocalHost = lobbyState.isLocalHost,
                isActionInFlight = lobbyState.isActionInFlight,
                connectionState = lobbyState.connectionState.takeIf { isRemoteMode } ?: sessionState.connectionState,
                phase = lobbyState.phase,
                targetScore = lobbyState.targetScore,
                lastError = lobbyState.lastError,
                sessionTerminatedReason = lobbyState.sessionTerminatedReason,
                onMaxPlayersChange = resolvedLobbyVm::updateMaxPlayers,
                onTurnTimerChange = resolvedLobbyVm::updateTurnTimer,
                onTargetScoreChange = resolvedLobbyVm::updateTargetScore,
                onKickPlayer = resolvedLobbyVm::kickPlayer,
                onRetryConnect = sessionViewModel::retryRemoteConnect,
            )
        }

        composable(UnoRoutes.GAME_TABLE) {
            GameTableScreen(
                state = gameState,
                tableTheme = settingsState.tableTheme,
                highlightPlayable = settingsState.highlightPlayable,
                fannedHandLayout = settingsState.fannedHandLayout,
                autoSortHand = settingsState.autoSortHand,
                soundEnabled = settingsState.soundEffects,
                onToggleSound = settingsViewModel::toggleSoundEffects,
                onPlayCard = resolvedGameVm::playCard,
                onDrawCard = resolvedGameVm::drawCard,
                onCallUno = resolvedGameVm::callUno,
                onCatchOpponent = resolvedGameVm::catchOpponent,
                onSelectWildColor = resolvedGameVm::selectWildColor,
                onDismissWildPicker = resolvedGameVm::dismissWildPicker,
                onAcceptDrawPenalty = resolvedGameVm::acceptDrawPenalty,
                onStackPenaltyCard = resolvedGameVm::stackPenaltyCard,
                onChallengeDrawFour = resolvedGameVm::challengeDrawFour,
                onDismissUnoAlert = resolvedGameVm::dismissUnoAlert,
                onToggleDemoControls = resolvedGameVm::setDemoControlsVisible,
                onPreviewWildPicker = resolvedGameVm::triggerWildPickerPreview,
                onPreviewDrawTwo = resolvedGameVm::triggerDrawTwoPreview,
                onPreviewDrawFour = resolvedGameVm::triggerDrawFourPreview,
                onPreviewUnoCatch = resolvedGameVm::triggerUnoCatchPreview,
                onToggleDirection = resolvedGameVm::toggleDirectionPreview,
                onCycleTurn = resolvedGameVm::cycleActiveTurnPreview,
                onFinishMatch = resolvedGameVm::triggerMatchResults,
                onLeaveTable = {
                    if (isRemoteMode) {
                        resolvedGameVm.leaveRoom()
                        navController.navigate(UnoRoutes.HOME) {
                            popUpTo(UnoRoutes.HOME) { inclusive = true }
                            launchSingleTop = true
                        }
                    } else {
                        navController.popBackStack()
                    }
                },
                onPassTurn = resolvedGameVm::passTurn,
                onClearRevealedHand = resolvedGameVm::clearRevealedHand,
                onRetryConnect = sessionViewModel::retryRemoteConnect,
            )
        }

        composable(UnoRoutes.RESULTS) {
            GameResultsScreen(
                standings = gameState.standings,
                matchStats = gameState.matchStats,
                onPlayAgain = {
                    navController.navigate(UnoRoutes.LOBBY) {
                        popUpTo(UnoRoutes.HOME)
                        launchSingleTop = true
                    }
                },
                onBackHome = {
                    if (isRemoteMode) {
                        resolvedGameVm.leaveRoom()
                    }
                    navController.navigate(UnoRoutes.HOME) {
                        popUpTo(UnoRoutes.HOME) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                isRemoteMode = isRemoteMode,
                isLocalHost = gameState.isLocalHost,
                round = gameState.round,
                targetScore = gameState.targetScore,
                isGameOver = gameState.roundGameOver,
                resultReason = gameState.roundResultReason,
                connectionState = gameState.connectionState.takeIf { isRemoteMode } ?: sessionState.connectionState,
                isActionInFlight = gameState.isActionInFlight,
                onNextRound = resolvedGameVm::nextRound,
                onBackToLobby = resolvedGameVm::backToLobby,
                onRetryConnect = sessionViewModel::retryRemoteConnect,
            )
        }

        composable(UnoRoutes.SETTINGS) {
            SettingsScreen(
                settings = settingsState,
                onDisplayNameChange = settingsViewModel::updateDisplayName,
                onSelectAvatar = settingsViewModel::selectAvatar,
                onToggleSound = settingsViewModel::toggleSoundEffects,
                onToggleMusic = settingsViewModel::toggleAmbientMusic,
                onToggleHaptics = settingsViewModel::toggleHaptics,
                onVolumeChange = settingsViewModel::updateMasterVolume,
                onToggleAutoSort = settingsViewModel::toggleAutoSort,
                onToggleHighlightPlayable = settingsViewModel::toggleHighlightPlayable,
                onToggleFannedHand = settingsViewModel::toggleFannedHand,
                onSelectTableTheme = settingsViewModel::selectTableTheme,
                onBackClick = { navController.popBackStack() },
                isRemoteMode = isRemoteMode,
                serverUrlInput = sessionState.serverUrlInput,
                serverUrlError = sessionState.serverUrlError,
                connectionState = sessionState.connectionState,
                onSelectMockMode = sessionViewModel::selectMockMode,
                onServerUrlChange = sessionViewModel::updateServerUrlInput,
                onConnectRemote = { sessionViewModel.connectRemote() },
                onDisconnectRemote = sessionViewModel::disconnectRemote,
            )
        }
    }
}
