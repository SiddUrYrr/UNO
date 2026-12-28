package com.example.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.unoSessionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "uno_session",
)

/**
 * Minimal credentials persisted strictly for session resumption (`resume`).
 * `token` is redacted in [toString] so it cannot leak into logs or debug output.
 */
data class SavedSession(
    val roomCode: String,
    val playerId: String,
    val token: String,
) {
    override fun toString(): String =
        "SavedSession(roomCode=$roomCode, playerId=$playerId, token=<REDACTED>)"
}

/**
 * Persistence contract for resumable multiplayer sessions.
 * Enables deterministic in-memory test doubles without weakening production storage.
 */
interface UnoSessionStore {
    val sessionFlow: Flow<SavedSession?>
    suspend fun getSession(): SavedSession?
    suspend fun saveSession(roomCode: String, playerId: String, token: String)
    suspend fun clearSession()
}

/**
 * Preferences DataStore implementation of [UnoSessionStore].
 * Stores ONLY room code, player ID, and session token.
 * Never logs session tokens or exposes them to UI state.
 */
class SessionStore(
    private val dataStore: DataStore<Preferences>,
) : UnoSessionStore {

    override val sessionFlow: Flow<SavedSession?> = dataStore.data.map { prefs ->
        val roomCode = prefs[KEY_ROOM_CODE]
        val playerId = prefs[KEY_PLAYER_ID]
        val token = prefs[KEY_SESSION_TOKEN]
        if (roomCode.isNullOrBlank() || playerId.isNullOrBlank() || token.isNullOrBlank()) {
            null
        } else {
            SavedSession(
                roomCode = roomCode,
                playerId = playerId,
                token = token,
            )
        }
    }

    override suspend fun getSession(): SavedSession? = sessionFlow.first()

    override suspend fun saveSession(roomCode: String, playerId: String, token: String) {
        val cleanCode = roomCode.trim().uppercase()
        val cleanPlayerId = playerId.trim()
        val cleanToken = token.trim()
        if (cleanCode.isEmpty() || cleanPlayerId.isEmpty() || cleanToken.isEmpty()) {
            clearSession()
            return
        }
        dataStore.edit { prefs ->
            prefs[KEY_ROOM_CODE] = cleanCode
            prefs[KEY_PLAYER_ID] = cleanPlayerId
            prefs[KEY_SESSION_TOKEN] = cleanToken
        }
    }

    override suspend fun clearSession() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_ROOM_CODE)
            prefs.remove(KEY_PLAYER_ID)
            prefs.remove(KEY_SESSION_TOKEN)
        }
    }

    companion object {
        private val KEY_ROOM_CODE = stringPreferencesKey("room_code")
        private val KEY_PLAYER_ID = stringPreferencesKey("player_id")
        private val KEY_SESSION_TOKEN = stringPreferencesKey("session_token")

        fun create(context: Context): SessionStore =
            SessionStore(context.applicationContext.unoSessionDataStore)
    }
}
