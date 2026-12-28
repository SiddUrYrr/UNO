package com.example.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.FeltCrimson
import com.example.ui.theme.FeltEmerald
import com.example.ui.theme.FeltObsidian
import com.example.ui.theme.FeltRoyal
import com.example.ui.theme.NavyBackground

enum class AvatarBadgeIcon {
    BOLT, STAR, CROWN, FLAME, SHIELD, DIAMOND, ROCKET, MOON
}

data class Player(
    val id: String,
    val name: String,
    val avatarColor: Color,
    val avatarIcon: AvatarBadgeIcon,
    val isHost: Boolean = false,
    val isReady: Boolean = false,
    val isLocalPlayer: Boolean = false,
    val cardCount: Int = 7,
    val hasCalledUno: Boolean = false,
    val isCatchable: Boolean = false,
    val level: Int = 1,
)

data class RoomConfig(
    val roomName: String = "Midnight Table",
    val roomCode: String = "UNO842",
    val maxPlayers: Int = 6,
    val turnTimerSeconds: Int = 30,
    val stackDrawCards: Boolean = true,
    val jumpInEnabled: Boolean = false,
    val sevenZeroSwap: Boolean = false,
    val isPrivate: Boolean = true,
)

data class SampleRoom(
    val code: String,
    val name: String,
    val hostName: String,
    val currentPlayers: Int,
    val maxPlayers: Int,
    val rulesTag: String,
)

sealed class PendingPenalty {
    data class DrawTwo(val stackTotal: Int, val sourceName: String) : PendingPenalty()
    data class DrawFour(val stackTotal: Int, val sourceName: String, val canChallenge: Boolean = true) : PendingPenalty()

    val drawCount: Int
        get() = when (this) {
            is DrawTwo -> stackTotal
            is DrawFour -> stackTotal
        }
}

sealed class UnoAlertState {
    data object None : UnoAlertState()
    data class PlayerCalledUno(val playerName: String) : UnoAlertState()
    data class OpponentForgotUno(val playerId: String, val playerName: String) : UnoAlertState()
    data class PlayerCaught(val caughtName: String, val catcherName: String) : UnoAlertState()
}

data class PlayerStanding(
    val rank: Int,
    val player: Player,
    val cardsRemaining: Int,
    val scorePoints: Int,
    val isWinner: Boolean,
)

data class MatchStats(
    val roundsPlayed: Int = 1,
    val cardsPlayed: Int = 42,
    val specialCardsPlayed: Int = 11,
    val durationLabel: String = "06:18",
)

enum class TableThemeOption(val label: String, val tintColor: Color) {
    MIDNIGHT("Midnight Navy", NavyBackground),
    EMERALD("Emerald Velvet", FeltEmerald),
    ROYAL("Royal Indigo", FeltRoyal),
    OBSIDIAN("Obsidian Dark", FeltObsidian),
    CRIMSON("Velvet Wine", FeltCrimson),
}

data class AppSettings(
    val displayName: String = "Aarav",
    val selectedAvatarIndex: Int = 0,
    val soundEffects: Boolean = true,
    val ambientMusic: Boolean = false,
    val hapticFeedback: Boolean = true,
    val masterVolume: Float = 0.78f,
    val autoSortHand: Boolean = true,
    val highlightPlayable: Boolean = true,
    val fannedHandLayout: Boolean = true,
    val tableTheme: TableThemeOption = TableThemeOption.MIDNIGHT,
)
