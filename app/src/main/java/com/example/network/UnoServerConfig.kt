package com.example.network

import java.net.URI

/**
 * Validated configuration for connecting to a jackerle/uno backend server.
 *
 * Intentionally contains NO hardcoded production URL. Callers must supply
 * an explicit base URL (e.g. `wss://your-host.example` or `ws://10.0.2.2:3000`).
 */
data class UnoServerConfig(
    val webSocketUrl: String,
    val healthCheckUrl: String,
) {
    companion object {
        const val WS_PATH = "/ws"
        const val HEALTH_PATH = "/health"
        const val MAX_PAYLOAD_BYTES = 4 * 1024
        const val WS_PING_INTERVAL_SECONDS = 10L
        const val APP_PING_INTERVAL_MS = 15_000L
        const val ACK_TIMEOUT_MS = 10_000L
        const val SESSION_REPLACED_CLOSE_CODE = 4000
        const val ROOM_CODE_LENGTH = 5
        const val ROOM_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        const val MAX_DISPLAY_NAME_LENGTH = 16
        const val MIN_PLAYERS = 2
        const val MAX_PLAYERS = 8

        val ALLOWED_TURN_TIMES = setOf(0, 15, 30, 45, 60)
        val ALLOWED_TARGET_SCORES = setOf(0, 100, 200, 500)
        val ALLOWED_AVATARS = listOf(
            "fox", "panda", "tiger", "lion", "frog", "octopus",
            "unicorn", "dragon", "alien", "robot", "penguin", "owl",
        )
        val PLAYABLE_COLORS = setOf("red", "yellow", "green", "blue")

        /**
         * Parses and validates a server URL, normalizing the WebSocket path to `/ws`
         * and deriving the corresponding HTTP(S) `/health` URL.
         *
         * Returns `null` if the URL is blank, malformed, or uses an unsupported scheme.
         */
        fun fromBaseUrl(rawUrl: String): UnoServerConfig? {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) return null

            val uri = try {
                URI(trimmed)
            } catch (_: Exception) {
                return null
            }

            val scheme = uri.scheme?.lowercase() ?: return null
            val host = uri.host ?: return null
            if (host.isBlank()) return null

            val wsScheme: String
            val httpScheme: String
            when (scheme) {
                "ws", "http" -> {
                    wsScheme = "ws"
                    httpScheme = "http"
                }
                "wss", "https" -> {
                    wsScheme = "wss"
                    httpScheme = "https"
                }
                else -> return null
            }

            val portPart = if (uri.port != -1) ":${uri.port}" else ""
            val cleanPath = uri.path?.trimEnd('/') ?: ""
            val wsPath = if (cleanPath.endsWith(WS_PATH)) cleanPath else "$cleanPath$WS_PATH"
            val healthBasePath = if (cleanPath.endsWith(WS_PATH)) {
                cleanPath.removeSuffix(WS_PATH)
            } else {
                cleanPath
            }

            return UnoServerConfig(
                webSocketUrl = "$wsScheme://$host$portPart$wsPath",
                healthCheckUrl = "$httpScheme://$host$portPart$healthBasePath$HEALTH_PATH",
            )
        }

        fun normalizeRoomCode(raw: String): String =
            raw.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }.take(ROOM_CODE_LENGTH)

        fun isValidRoomCode(raw: String): Boolean {
            val normalized = raw.uppercase()
            return normalized.length == ROOM_CODE_LENGTH && normalized.all { it in ROOM_CODE_ALPHABET }
        }

        /** Mirrors server/rooms.js cleanName() sanitization before sending. */
        fun sanitizeDisplayName(raw: String): String =
            raw
                .replace(Regex("[\\u0000-\\u001F\\u007F<>]"), "")
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(MAX_DISPLAY_NAME_LENGTH)
    }
}
