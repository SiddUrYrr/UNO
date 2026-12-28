package com.example.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.UnoBlue
import com.example.ui.theme.UnoBlueDeep
import com.example.ui.theme.UnoGreen
import com.example.ui.theme.UnoGreenDeep
import com.example.ui.theme.UnoRed
import com.example.ui.theme.UnoRedDeep
import com.example.ui.theme.UnoWildCore
import com.example.ui.theme.UnoWildRim
import com.example.ui.theme.UnoYellow
import com.example.ui.theme.UnoYellowDeep

enum class CardColor(
    val displayName: String,
    val primaryColor: Color,
    val deepColor: Color,
    val onCardColor: Color,
) {
    RED("Red", UnoRed, UnoRedDeep, Color.White),
    YELLOW("Yellow", UnoYellow, UnoYellowDeep, Color(0xFF2B1F00)),
    GREEN("Green", UnoGreen, UnoGreenDeep, Color(0xFF052416)),
    BLUE("Blue", UnoBlue, UnoBlueDeep, Color.White),
    WILD("Wild", UnoWildCore, UnoWildRim, Color.White);

    val isPlayableColorChoice: Boolean
        get() = this != WILD
}

enum class CardValue(val symbol: String, val label: String, val points: Int) {
    ZERO("0", "0", 0),
    ONE("1", "1", 1),
    TWO("2", "2", 2),
    THREE("3", "3", 3),
    FOUR("4", "4", 4),
    FIVE("5", "5", 5),
    SIX("6", "6", 6),
    SEVEN("7", "7", 7),
    EIGHT("8", "8", 8),
    NINE("9", "9", 9),
    SKIP("⊘", "Skip", 20),
    REVERSE("⇄", "Reverse", 20),
    DRAW_TWO("+2", "Draw Two", 20),
    WILD("W", "Wild", 50),
    WILD_DRAW_FOUR("+4", "Wild Draw Four", 50);

    val isSpecial: Boolean
        get() = this == SKIP || this == REVERSE || this == DRAW_TWO ||
            this == WILD || this == WILD_DRAW_FOUR

    val isWild: Boolean
        get() = this == WILD || this == WILD_DRAW_FOUR
}

data class UnoCard(
    val id: String,
    val color: CardColor,
    val value: CardValue,
) {
    fun canPlayOn(topCard: UnoCard, activeColor: CardColor): Boolean {
        if (color == CardColor.WILD) return true
        if (color == activeColor) return true
        if (value == topCard.value && !topCard.value.isWild) return true
        return false
    }

    val contentDescriptionText: String
        get() = if (color == CardColor.WILD) {
            value.label
        } else {
            "${color.displayName} ${value.label}"
        }
}

enum class PlayDirection {
    CLOCKWISE,
    COUNTER_CLOCKWISE;

    fun toggled(): PlayDirection = if (this == CLOCKWISE) COUNTER_CLOCKWISE else CLOCKWISE
}
