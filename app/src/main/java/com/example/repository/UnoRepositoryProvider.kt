package com.example.repository

import com.example.network.UnoServerConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Explicit runtime mode selector.
 * Remote mode always requires a caller-supplied server URL; there is no hardcoded
 * production endpoint and no silent fallback to mock mode on failure.
 */
sealed class RepositorySelection {
    data object Mock : RepositorySelection()
    data class Remote(val serverUrl: String) : RepositorySelection()
}

sealed class RepositoryCreateResult {
    data class Success(val repository: UnoRepository) : RepositoryCreateResult()
    data class Error(val message: String) : RepositoryCreateResult()
}

object UnoRepositoryFactory {

    fun createMock(): MockUnoRepository = MockUnoRepository()

    fun createRemote(
        rawServerUrl: String,
        sessionStore: UnoSessionStore,
        scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    ): RepositoryCreateResult {
        val config = UnoServerConfig.fromBaseUrl(rawServerUrl)
            ?: return RepositoryCreateResult.Error(
                "A valid server URL (ws://, wss://, http://, or https://) is required for remote mode.",
            )
        return RepositoryCreateResult.Success(
            RemoteUnoRepository.create(
                serverConfig = config,
                sessionStore = sessionStore,
                scope = scope,
            ),
        )
    }

    fun create(
        selection: RepositorySelection,
        sessionStore: UnoSessionStore,
        scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    ): RepositoryCreateResult = when (selection) {
        RepositorySelection.Mock -> RepositoryCreateResult.Success(createMock())
        is RepositorySelection.Remote -> createRemote(
            rawServerUrl = selection.serverUrl,
            sessionStore = sessionStore,
            scope = scope,
        )
    }
}
