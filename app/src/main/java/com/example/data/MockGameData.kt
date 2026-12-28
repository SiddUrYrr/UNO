package com.example.data

import androidx.compose.ui.graphics.Color
import com.example.model.AvatarBadgeIcon
import com.example.model.CardColor
import com.example.model.CardValue
import com.example.model.MatchStats
import com.example.model.Player
import com.example.model.PlayerStanding
import com.example.model.SampleRoom
import com.example.model.UnoCard
import com.example.ui.theme.AvatarAmber
import com.example.ui.theme.AvatarCoral
import com.example.ui.theme.AvatarIndigo
import com.example.ui.theme.AvatarLime
import com.example.ui.theme.AvatarRose
import com.example.ui.theme.AvatarSky
import com.example.ui.theme.AvatarTeal
import com.example.ui.theme.AvatarViolet
import kotlin.random.Random

/**
 * Pure Phase 1 local mock fixtures.
 * No networking, WebSocket events, or backend schemas live here.
 */
object MockGameData {

    val avatarPalette: List<Pair<Color, AvatarBadgeIcon>> = listOf(
        AvatarIndigo to AvatarBadgeIcon.BOLT,
        AvatarCoral to AvatarBadgeIcon.FLAME,
        AvatarTeal to AvatarBadgeIcon.STAR,
        AvatarAmber to AvatarBadgeIcon.CROWN,
        AvatarSky to AvatarBadgeIcon.ROCKET,
        AvatarViolet to AvatarBadgeIcon.DIAMOND,
        AvatarLime to AvatarBadgeIcon.SHIELD,
        AvatarRose to AvatarBadgeIcon.MOON,
    )

    val sampleRooms: List<SampleRoom> = listOf(
        SampleRoom("UNO842", "Friday Night Cards", "Maya", 4, 6, "Stacking +2/+4"),
        SampleRoom("ACE219", "Quick Turbo Table", "Rohan", 3, 4, "15s Timer"),
        SampleRoom("WLD507", "Full 8-Seat Chaos", "Zara", 6, 8, "7-0 Swap"),
    )

    val defaultLobbyPlayers: List<Player> = listOf(
        Player("p1", "Aarav", AvatarIndigo, AvatarBadgeIcon.BOLT, isHost = true, isReady = true, isLocalPlayer = true, cardCount = 7, level = 12),
        Player("p2", "Maya", AvatarCoral, AvatarBadgeIcon.FLAME, isReady = true, cardCount = 5, level = 9),
        Player("p3", "Rohan", AvatarTeal, AvatarBadgeIcon.STAR, isReady = true, cardCount = 4, level = 15),
        Player("p4", "Zara", AvatarAmber, AvatarBadgeIcon.CROWN, isReady = false, cardCount = 2, level = 7),
    )

    val extraDemoPlayers: List<Player> = listOf(
        Player("p5", "Dev", AvatarSky, AvatarBadgeIcon.ROCKET, isReady = true, cardCount = 6, level = 11),
        Player("p6", "Nia", AvatarViolet, AvatarBadgeIcon.DIAMOND, isReady = true, cardCount = 3, level = 14),
        Player("p7", "Leo", AvatarLime, AvatarBadgeIcon.SHIELD, isReady = false, cardCount = 5, level = 6),
        Player("p8", "Kira", AvatarRose, AvatarBadgeIcon.MOON, isReady = true, cardCount = 1, isCatchable = true, level = 18),
    )

    val initialHand: List<UnoCard> = listOf(
        UnoCard("c1", CardColor.RED, CardValue.SEVEN),
        UnoCard("c2", CardColor.RED, CardValue.SKIP),
        UnoCard("c3", CardColor.RED, CardValue.DRAW_TWO),
        UnoCard("c4", CardColor.BLUE, CardValue.SEVEN),
        UnoCard("c5", CardColor.BLUE, CardValue.REVERSE),
        UnoCard("c6", CardColor.YELLOW, CardValue.FOUR),
        UnoCard("c7", CardColor.GREEN, CardValue.NINE),
        UnoCard("c8", CardColor.WILD, CardValue.WILD),
        UnoCard("c9", CardColor.WILD, CardValue.WILD_DRAW_FOUR),
    )

    val initialTopCard = UnoCard("top_1", CardColor.RED, CardValue.FIVE)
    val initialPreviousCard = UnoCard("prev_1", CardColor.YELLOW, CardValue.FIVE)

    private val drawPool: List<Pair<CardColor, CardValue>> = buildList {
        val colors = listOf(CardColor.RED, CardColor.YELLOW, CardColor.GREEN, CardColor.BLUE)
        val values = listOf(
            CardValue.ZERO, CardValue.ONE, CardValue.TWO, CardValue.THREE,
            CardValue.FOUR, CardValue.FIVE, CardValue.SIX, CardValue.SEVEN,
            CardValue.EIGHT, CardValue.NINE, CardValue.SKIP, CardValue.REVERSE,
            CardValue.DRAW_TWO,
        )
        for (c in colors) {
            for (v in values) add(c to v)
        }
        add(CardColor.WILD to CardValue.WILD)
        add(CardColor.WILD to CardValue.WILD_DRAW_FOUR)
    }

    private var cardCounter = 100

    fun randomMockCard(): UnoCard {
        val (color, value) = drawPool[Random.nextInt(drawPool.size)]
        cardCounter += 1
        return UnoCard(id = "draw_$cardCounter", color = color, value = value)
    }

    fun generateRoomCode(): String {
        val letters = "ABCDEFGHJKLMNPQRSTUVWXYZ"
        val prefix = (1..3).map { letters[Random.nextInt(letters.length)] }.joinToString("")
        val digits = Random.nextInt(100, 999)
        return "$prefix$digits"
    }

    fun buildMockStandings(players: List<Player>, localHandCount: Int): List<PlayerStanding> {
        val normalized = players.mapIndexed { idx, player ->
            val remaining = when {
                player.isLocalPlayer -> localHandCount.coerceAtLeast(0)
                idx == 1 && localHandCount > 0 -> 0
                else -> player.cardCount.coerceAtLeast(1)
            }
            player.copy(cardCount = remaining)
        }
        val sorted = normalized.sortedWith(
            compareBy<Player> { it.cardCount }.thenByDescending { it.isLocalPlayer }
        )
        return sorted.mapIndexed { index, p ->
            val isWinner = index == 0
            val score = if (isWinner) {
                sorted.drop(1).sumOf { it.cardCount * 15 + 25 }
            } else {
                (p.cardCount * 12).coerceAtLeast(10)
            }
            PlayerStanding(
                rank = index + 1,
                player = p,
                cardsRemaining = p.cardCount,
                scorePoints = score,
                isWinner = isWinner,
            )
        }
    }

    fun buildMatchStats(cardsPlayed: Int, specialsPlayed: Int): MatchStats = MatchStats(
        roundsPlayed = 3,
        cardsPlayed = cardsPlayed.coerceAtLeast(24),
        specialCardsPlayed = specialsPlayed.coerceAtLeast(6),
        durationLabel = "05:42",
    )
}
