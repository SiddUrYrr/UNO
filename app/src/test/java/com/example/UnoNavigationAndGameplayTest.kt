package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.MockGameData
import com.example.model.CardColor
import com.example.model.CardValue
import com.example.model.PendingPenalty
import com.example.model.PlayDirection
import com.example.model.RoomConfig
import com.example.model.UnoCard
import com.example.ui.navigation.UnoNavHost
import com.example.ui.navigation.UnoRoutes
import com.example.ui.theme.UnoMobileTheme
import com.example.viewmodel.GameViewModel
import com.example.viewmodel.LobbyViewModel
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UnoNavigationAndGameplayTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `app name matches UNO Mobile`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("UNO Mobile", context.getString(R.string.app_name))
    }

    @Test
    fun `navigation flow from home through create room lobby table and settings`() {
        composeRule.setContent {
            UnoMobileTheme {
                UnoNavHost(startDestination = UnoRoutes.HOME)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_screen").assertIsDisplayed()

        // Open Settings and return
        composeRule.onNodeWithTag("home_settings_icon_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("top_bar_back_button").performClick()
        composeRule.waitForIdle()

        // Create Room -> Lobby -> Game Table
        composeRule.onNodeWithTag("home_create_room_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("create_room_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("create_room_submit_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lobby_screen").assertIsDisplayed()

        // Add demo player and start match
        composeRule.onNodeWithTag("lobby_add_seat_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lobby_start_game_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("game_table_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("table_uno_button").assertIsDisplayed()
        composeRule.onNodeWithTag("table_draw_button").assertIsDisplayed()
    }

    @Test
    fun `wild color picker opens and updates active color`() {
        val gameVm = GameViewModel()
        gameVm.startMockMatch(RoomConfig(), MockGameData.defaultLobbyPlayers)
        val wildCard = gameVm.uiState.value.localHand.first { it.value == CardValue.WILD }

        gameVm.playCard(wildCard)
        assertTrue(gameVm.uiState.value.showWildColorPicker)

        gameVm.selectWildColor(CardColor.GREEN)
        assertFalse(gameVm.uiState.value.showWildColorPicker)
        assertEquals(CardColor.GREEN, gameVm.uiState.value.activeColor)
    }

    @Test
    fun `draw two penalty can stack or be accepted`() {
        val gameVm = GameViewModel()
        gameVm.startMockMatch(RoomConfig(stackDrawCards = true), MockGameData.defaultLobbyPlayers)
        val initialSize = gameVm.uiState.value.localHand.size

        gameVm.triggerDrawTwoPreview()
        assertTrue(gameVm.uiState.value.pendingPenalty is PendingPenalty.DrawTwo)

        gameVm.stackPenaltyCard()
        assertNull(gameVm.uiState.value.pendingPenalty)
        assertEquals(initialSize - 1, gameVm.uiState.value.localHand.size)

        gameVm.triggerDrawFourPreview()
        gameVm.acceptDrawPenalty()
        assertNull(gameVm.uiState.value.pendingPenalty)
        assertEquals(initialSize + 3, gameVm.uiState.value.localHand.size)
    }

    @Test
    fun `uno catch adds two cards and reverse flips direction`() {
        val gameVm = GameViewModel()
        gameVm.startMockMatch(RoomConfig(), MockGameData.defaultLobbyPlayers)
        val catchTarget = gameVm.uiState.value.opponents.first()
        val beforeCount = catchTarget.cardCount

        gameVm.catchOpponent(catchTarget.id)
        val afterCount = gameVm.uiState.value.players.first { it.id == catchTarget.id }.cardCount
        assertEquals(beforeCount + 2, afterCount)

        assertEquals(PlayDirection.CLOCKWISE, gameVm.uiState.value.direction)
        gameVm.toggleDirectionPreview()
        assertEquals(PlayDirection.COUNTER_CLOCKWISE, gameVm.uiState.value.direction)
    }

    @Test
    fun `lobby clamps player slots between 2 and 8 and validates join code`() {
        val lobbyVm = LobbyViewModel()
        lobbyVm.updateMaxPlayers(10)
        assertEquals(8, lobbyVm.uiState.value.roomConfig.maxPlayers)
        lobbyVm.updateMaxPlayers(1)
        assertEquals(2, lobbyVm.uiState.value.roomConfig.maxPlayers)

        lobbyVm.updateJoinCode("AB")
        assertFalse(lobbyVm.tryJoinRoom())
        assertNotNull(lobbyVm.uiState.value.joinError)

        lobbyVm.updateJoinCode("UNO842")
        assertTrue(lobbyVm.tryJoinRoom())
        assertNull(lobbyVm.uiState.value.joinError)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-mdpi")
    fun `game table renders on compact phone size`() {
        composeRule.setContent {
            UnoMobileTheme {
                UnoNavHost(startDestination = UnoRoutes.GAME_TABLE)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("game_table_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("table_draw_button").assertIsDisplayed()
        composeRule.onNodeWithTag("table_uno_button").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp-xxhdpi")
    fun `results screen renders on standard phone size`() {
        composeRule.setContent {
            UnoMobileTheme {
                UnoNavHost(startDestination = UnoRoutes.RESULTS)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("results_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("results_play_again_button").assertIsDisplayed()
    }
}
