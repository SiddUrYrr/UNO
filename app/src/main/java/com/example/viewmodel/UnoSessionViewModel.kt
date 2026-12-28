package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.network.ConnectionState
import com.example.network.UnoServerConfig
import com.example.repository.MockUnoRepository
import com.example.repository.RepositoryCreateResult
import com.example.repository.RepositoryMode
import com.example.repository.RepositorySelection
import com.example.repository.UnoRepository
import com.example.repository.UnoRepositoryFactory
import com.example.repository.UnoSessionStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SessionConfigUiState(
    val mode: RepositoryMode = RepositoryMode.MOCK,
    val serverUrlInput: String = "",
    val validatedServerUrl: String? = null,
    val serverUrlError: String? = null,
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val savedRoomCode: String? = null,
    val repositoryVersion: Int = 0,
) {
    val isRemoteMode: Boolean get() = mode == RepositoryMode.REMOTE
}

/**
 * Owns the active [UnoRepository] lifecycle across Compose navigation.
 *
 * - Defaults to [RepositoryMode.MOCK] for offline development.
 * - Requires an explicit, validated server URL for [RepositoryMode.REMOTE].
 * - Never hardcodes a production server URL.
 * - Never silently falls back to mock mode when URL validation or remote connection fails.
 * - Never exposes session tokens in UI state (only the saved room code is surfaced).
 */
class UnoSessionViewModel(
    private val sessionStore: UnoSessionStore? = null,
    initialRepository: UnoRepository = MockUnoRepository(),
) : ViewModel() {

    private val _activeRepository = MutableStateFlow(initialRepository)
    val activeRepository: StateFlow<UnoRepository> = _activeRepository.asStateFlow()

    private val _uiState = MutableStateFlow(
        SessionConfigUiState(
            mode = initialRepository.mode,
            connectionState = initialRepository.connectionState.value,
        ),
    )
    val uiState: StateFlow<SessionConfigUiState> = _uiState.asStateFlow()

    private var connectionObserverJob: Job? = null

    init {
        observeActiveRepository(initialRepository)
        if (sessionStore != null) {
            viewModelScope.launch {
                sessionStore.sessionFlow.collect { saved ->
                    // Surface only room code; never expose session token to UI state.
                    _uiState.update { it.copy(savedRoomCode = saved?.roomCode) }
                }
            }
        }
    }

    private fun observeActiveRepository(repository: UnoRepository) {
        connectionObserverJob?.cancel()
        connectionObserverJob = viewModelScope.launch {
            repository.connectionState.collect { state ->
                _uiState.update { it.copy(connectionState = state) }
            }
        }
    }

    fun updateServerUrlInput(rawUrl: String) {
        _uiState.update {
            it.copy(
                serverUrlInput = rawUrl,
                serverUrlError = null,
            )
        }
    }

    fun selectMockMode() {
        val current = _activeRepository.value
        if (current.mode == RepositoryMode.MOCK) {
            _uiState.update { it.copy(mode = RepositoryMode.MOCK, serverUrlError = null) }
            return
        }
        current.disconnect()
        val mockRepo = UnoRepositoryFactory.createMock()
        _activeRepository.value = mockRepo
        observeActiveRepository(mockRepo)
        _uiState.update {
            it.copy(
                mode = RepositoryMode.MOCK,
                validatedServerUrl = null,
                serverUrlError = null,
                connectionState = mockRepo.connectionState.value,
                repositoryVersion = it.repositoryVersion + 1,
            )
        }
    }

    /**
     * Validates [rawUrl] using [UnoServerConfig] and switches to a remote repository.
     * Returns `true` if a valid remote repository was created and connection started.
     * On invalid URL or missing [sessionStore], stays in error state and NEVER falls back to mock.
     */
    fun connectRemote(rawUrl: String = _uiState.value.serverUrlInput): Boolean {
        val trimmed = rawUrl.trim()
        val config = UnoServerConfig.fromBaseUrl(trimmed)
        if (config == null) {
            _uiState.update {
                it.copy(
                    serverUrlInput = rawUrl,
                    serverUrlError = "Enter a valid server URL (ws://, wss://, http://, or https://).",
                )
            }
            return false
        }

        val store = sessionStore
        if (store == null) {
            _uiState.update {
                it.copy(
                    serverUrlError = "Session storage is unavailable in this environment.",
                )
            }
            return false
        }

        val createResult = UnoRepositoryFactory.create(
            selection = RepositorySelection.Remote(trimmed),
            sessionStore = store,
            scope = viewModelScope,
        )
        return when (createResult) {
            is RepositoryCreateResult.Error -> {
                _uiState.update {
                    it.copy(
                        serverUrlInput = rawUrl,
                        serverUrlError = createResult.message,
                    )
                }
                false
            }
            is RepositoryCreateResult.Success -> {
                val previous = _activeRepository.value
                if (previous.mode == RepositoryMode.REMOTE) {
                    previous.disconnect()
                }
                val newRepo = createResult.repository
                _activeRepository.value = newRepo
                observeActiveRepository(newRepo)
                _uiState.update {
                    it.copy(
                        mode = RepositoryMode.REMOTE,
                        serverUrlInput = trimmed,
                        validatedServerUrl = config.webSocketUrl,
                        serverUrlError = null,
                        connectionState = ConnectionState.Connecting,
                        repositoryVersion = it.repositoryVersion + 1,
                    )
                }
                newRepo.connect()
                true
            }
        }
    }

    fun disconnectRemote() {
        val current = _activeRepository.value
        if (current.mode == RepositoryMode.REMOTE) {
            current.disconnect()
        }
    }

    fun retryRemoteConnect() {
        val current = _activeRepository.value
        if (current.mode == RepositoryMode.REMOTE) {
            current.connect()
        }
    }

    override fun onCleared() {
        connectionObserverJob?.cancel()
        if (_activeRepository.value.mode == RepositoryMode.REMOTE) {
            _activeRepository.value.disconnect()
        }
        super.onCleared()
    }

    companion object {
        fun factory(sessionStore: UnoSessionStore?): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(UnoSessionViewModel::class.java))
                    return UnoSessionViewModel(sessionStore = sessionStore) as T
                }
            }
    }
}
