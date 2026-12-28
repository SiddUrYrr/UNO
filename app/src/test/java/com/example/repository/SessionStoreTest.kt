package com.example.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class SessionStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createStore(scope: TestScope): SessionStore {
        val file = tempFolder.newFile("test_uno_session_${System.nanoTime()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope.backgroundScope,
            produceFile = { file },
        )
        return SessionStore(dataStore)
    }

    @Test
    fun `persists room code player id and token then clears cleanly`() = runTest(UnconfinedTestDispatcher()) {
        val store = createStore(this)
        assertNull(store.getSession())

        store.saveSession(roomCode = "k7m2p", playerId = "p_abc", token = "secret_tok_123")
        val saved = store.getSession()
        assertEquals("K7M2P", saved?.roomCode)
        assertEquals("p_abc", saved?.playerId)
        assertEquals("secret_tok_123", saved?.token)

        // toString must never leak the raw token
        val rendered = saved.toString()
        assertFalse(rendered.contains("secret_tok_123"))
        assertTrue(rendered.contains("<REDACTED>"))

        // Flow reflects saved value
        assertEquals(saved, store.sessionFlow.first())

        store.clearSession()
        assertNull(store.getSession())
        assertNull(store.sessionFlow.first())
    }

    @Test
    fun `saving blank fields clears existing session`() = runTest(UnconfinedTestDispatcher()) {
        val store = createStore(this)
        store.saveSession(roomCode = "K7M2P", playerId = "p1", token = "tok_valid")
        assertEquals("K7M2P", store.getSession()?.roomCode)

        store.saveSession(roomCode = "K7M2P", playerId = "p1", token = "   ")
        assertNull(store.getSession())
    }
}
