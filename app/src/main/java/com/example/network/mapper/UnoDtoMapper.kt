package com.example.network.mapper

import androidx.compose.ui.graphics.Color
import com.example.model.AvatarBadgeIcon
import com.example.model.CardColor
import com.example.model.CardValue
import com.example.model.PendingPenalty
import com.example.model.PlayDirection
import com.example.model.Player
import com.example.model.PlayerStanding
import com.example.model.RoomConfig
import com.example.model.UnoCard
import com.example.network.dto.ParsedServerEvent
import com.example.network.dto.ServerActionsDto
import com.example.network.dto.ServerCardDto
import com.example.network.dto.ServerGameDto
import com.example.network.dto.ServerPlayerDto
import com.example.network.dto.ServerRoundResultDto
import com.example.network.dto.ServerStateSnapshotDto
import com.example.ui.theme.AvatarAmber
import com.example.ui.theme.AvatarCoral
import com.example.ui.theme.AvatarIndigo
import com.example.ui.theme.AvatarLime
import com.example.ui.theme.AvatarRose
import com.example.ui.theme.AvatarSky
import com.example.ui.theme.AvatarTeal
import com.example.ui.theme.AvatarViolet

enum class RoomPhase {
    LOBBY,
    STARTING,
    PLAYING,
    ROUND_END,
    GAME_END,
    UNKNOWN;

    companion object {
        fun fromServer(raw: String): RoomPhase = when (raw) {
            "LOBBY" -> LOBBY
            "STARTING" -> STARTING
            "PLAYING" -> PLAYING
            "ROUND_END" -> ROUND_END
            "GAME_END" -> GAME_END
            else -> UNKNOWN
        }
    }
}

/**
 * Authoritative action permissions sent by the server in `state.actions`.
 * In online mode, UI controls should trust these flags rather than recomputing rules locally.
 */
data class AuthoritativeActions(
    val isMyTurn: Boolean = false,
    val playableCardIds: Set<String> = emptySet(),
    val canDraw: Boolean = false,
    val canPass: Boolean = false,
    val canCallUno: Boolean = false,
    val canChallenge: Boolean = false,
    val mustChooseColor: Boolean = false,
    val canCatch: Boolean = false,
)

/** Private hand reveal shown exclusively to the +4 challenger. */
data class RevealedHand(
    val targetPlayerId: String,
    val targetPlayerName: String,
    val cards: List<UnoCard>,
)

data class MappedRoundResult(
    val winnerId: String?,
    val winnerName: String,
    val points: Int,
    val reason: String,
    val targetScore: Int,
    val gameOver: Boolean,
    val standings: List<PlayerStanding>,
)

data class MappedServerSnapshot(
    val roomConfig: RoomConfig,
    val phase: RoomPhase,
    val hostId: String?,
    val youId: String,
    val round: Int,
    val serverNow: Long,
    val startsAt: Long?,
    val version: Int,
    val players: List<Player>,
    val hand: List<UnoCard>,
    val actions: AuthoritativeActions,
    val topCard: UnoCard?,
    val discardTail: List<UnoCard>,
    val discardCount: Int,
    val drawPileCount: Int,
    val direction: PlayDirection,
    val activeColor: CardColor?,
    val currentPlayerId: String?,
    val drawnCardId: String?,
    val turnEndsAt: Long?,
    val turnDurationMs: Long,
    val unoVulnerableId: String?,
    val pendingPenalty: PendingPenalty?,
    val roundResult: MappedRoundResult?,
)

/**
 * Pure stateless mapper converting between verified jackerle/uno DTOs
 * and existing Phase 1 domain models.
 */
object UnoDtoMapper {

    private data class AvatarVisual(val color: Color, val icon: AvatarBadgeIcon)

    // Maps all 12 server avatar IDs onto Phase 1 visual badges without changing AvatarBadgeIcon.
    private val avatarToVisual: Map<String, AvatarVisual> = mapOf(
        "fox" to AvatarVisual(AvatarCoral, AvatarBadgeIcon.FLAME),
        "panda" to AvatarVisual(AvatarIndigo, AvatarBadgeIcon.MOON),
        "tiger" to AvatarVisual(AvatarAmber, AvatarBadgeIcon.BOLT),
        "lion" to AvatarVisual(AvatarAmber, AvatarBadgeIcon.CROWN),
        "frog" to AvatarVisual(AvatarLime, AvatarBadgeIcon.SHIELD),
        "octopus" to AvatarVisual(AvatarRose, AvatarBadgeIcon.DIAMOND),
        "unicorn" to AvatarVisual(AvatarViolet, AvatarBadgeIcon.STAR),
        "dragon" to AvatarVisual(AvatarTeal, AvatarBadgeIcon.ROCKET),
        "alien" to AvatarVisual(AvatarLime, AvatarBadgeIcon.BOLT),
        "robot" to AvatarVisual(AvatarSky, AvatarBadgeIcon.SHIELD),
        "penguin" to AvatarVisual(AvatarIndigo, AvatarBadgeIcon.STAR),
        "owl" to AvatarVisual(AvatarViolet, AvatarBadgeIcon.MOON),
    )

    private val iconToServerAvatar: Map<AvatarBadgeIcon, String> = mapOf(
        AvatarBadgeIcon.BOLT to "tiger",
        AvatarBadgeIcon.STAR to "unicorn",
        AvatarBadgeIcon.CROWN to "lion",
        AvatarBadgeIcon.FLAME to "fox",
        AvatarBadgeIcon.SHIELD to "frog",
        AvatarBadgeIcon.DIAMOND to "octopus",
        AvatarBadgeIcon.ROCKET to "dragon",
        AvatarBadgeIcon.MOON to "panda",
    )

    fun toServerAvatar(icon: AvatarBadgeIcon): String =
        iconToServerAvatar[icon] ?: "fox"

    fun toCardColor(raw: String?): CardColor? = when (raw?.lowercase()) {
        "red" -> CardColor.RED
        "yellow" -> CardColor.YELLOW
        "green" -> CardColor.GREEN
        "blue" -> CardColor.BLUE
        "wild" -> CardColor.WILD
        else -> null
    }

    /** Returns lowercase protocol color name for playable colors; null for WILD or invalid. */
    fun toServerColor(color: CardColor): String? = when (color) {
        CardColor.RED -> "red"
        CardColor.YELLOW -> "yellow"
        CardColor.GREEN -> "green"
        CardColor.BLUE -> "blue"
        CardColor.WILD -> null
    }

    fun toCardValue(raw: String?): CardValue? = when (raw?.lowercase()) {
        "0" -> CardValue.ZERO
        "1" -> CardValue.ONE
        "2" -> CardValue.TWO
        "3" -> CardValue.THREE
        "4" -> CardValue.FOUR
        "5" -> CardValue.FIVE
        "6" -> CardValue.SIX
        "7" -> CardValue.SEVEN
        "8" -> CardValue.EIGHT
        "9" -> CardValue.NINE
        "skip" -> CardValue.SKIP
        "reverse" -> CardValue.REVERSE
        "draw2" -> CardValue.DRAW_TWO
        "wild" -> CardValue.WILD
        "wild4" -> CardValue.WILD_DRAW_FOUR
        else -> null
    }

    fun toDomainCard(dto: ServerCardDto): UnoCard? {
        val color = toCardColor(dto.color) ?: return null
        val value = toCardValue(dto.value) ?: return null
        return UnoCard(id = dto.id, color = color, value = value)
    }

    fun toDirection(raw: Int): PlayDirection =
        if (raw == -1) PlayDirection.COUNTER_CLOCKWISE else PlayDirection.CLOCKWISE

    fun toDomainPlayer(
        dto: ServerPlayerDto,
        youId: String,
        unoVulnerableId: String? = null,
    ): Player {
        val visual = avatarToVisual[dto.avatar] ?: AvatarVisual(AvatarIndigo, AvatarBadgeIcon.BOLT)
        val isLocal = dto.id == youId
        return Player(
            id = dto.id,
            name = dto.name,
            avatarColor = visual.color,
            avatarIcon = visual.icon,
            isHost = dto.isHost,
            isReady = dto.ready,
            isLocalPlayer = isLocal,
            cardCount = dto.cardCount,
            hasCalledUno = dto.unoCalled,
            isCatchable = !isLocal && unoVulnerableId != null && dto.id == unoVulnerableId,
            level = 1,
        )
    }

    fun toAuthoritativeActions(dto: ServerActionsDto?): AuthoritativeActions =
        if (dto == null) {
            AuthoritativeActions()
        } else {
            AuthoritativeActions(
                isMyTurn = dto.isMyTurn,
                playableCardIds = dto.playable.toSet(),
                canDraw = dto.canDraw,
                canPass = dto.canPass,
                canCallUno = dto.canCallUno,
                canChallenge = dto.canChallenge,
                mustChooseColor = dto.mustChooseColor,
                canCatch = dto.canCatch,
            )
        }

    fun toPendingPenalty(
        game: ServerGameDto?,
        actions: ServerActionsDto?,
        playersById: Map<String, Player>,
    ): PendingPenalty? {
        val pending = game?.pending ?: return null
        if (pending.type != "challenge") return null
        if (actions?.canChallenge != true) return null
        val offenderName = pending.offenderId?.let { playersById[it]?.name } ?: "Opponent"
        // Server does not allow stacking +2/+4; +4 challenge is strictly accept vs. challenge.
        return PendingPenalty.DrawFour(
            stackTotal = 4,
            sourceName = offenderName,
            canChallenge = true,
        )
    }

    fun toRoundResult(dto: ServerRoundResultDto, youId: String): MappedRoundResult {
        val standings = dto.standings.mapIndexed { index, s ->
            val visual = avatarToVisual[s.avatar] ?: AvatarVisual(AvatarIndigo, AvatarBadgeIcon.BOLT)
            val player = Player(
                id = s.id,
                name = s.name,
                avatarColor = visual.color,
                avatarIcon = visual.icon,
                isLocalPlayer = s.id == youId,
                cardCount = s.cards.size,
            )
            PlayerStanding(
                rank = index + 1,
                player = player,
                cardsRemaining = s.cards.size,
                scorePoints = s.score,
                isWinner = s.id == dto.winnerId,
            )
        }
        return MappedRoundResult(
            winnerId = dto.winnerId,
            winnerName = dto.winnerName,
            points = dto.points,
            reason = dto.reason,
            targetScore = dto.targetScore,
            gameOver = dto.gameOver,
            standings = standings,
        )
    }

    fun toMappedSnapshot(snapshot: ServerStateSnapshotDto): MappedServerSnapshot {
        val game = snapshot.game
        val players = snapshot.players.map {
            toDomainPlayer(it, youId = snapshot.youId, unoVulnerableId = game?.unoVulnerableId)
        }
        val playersById = players.associateBy { it.id }

        val roomConfig = RoomConfig(
            roomName = snapshot.code,
            roomCode = snapshot.code,
            maxPlayers = snapshot.settings.maxPlayers,
            turnTimerSeconds = snapshot.settings.turnTime,
            // jackerle/uno does not support these Phase 1 house rules.
            stackDrawCards = false,
            jumpInEnabled = false,
            sevenZeroSwap = false,
            isPrivate = true,
        )

        return MappedServerSnapshot(
            roomConfig = roomConfig,
            phase = RoomPhase.fromServer(snapshot.phase),
            hostId = snapshot.hostId,
            youId = snapshot.youId,
            round = snapshot.round,
            serverNow = snapshot.serverNow,
            startsAt = snapshot.startsAt,
            version = snapshot.version,
            players = players,
            hand = snapshot.hand.mapNotNull(::toDomainCard),
            actions = toAuthoritativeActions(snapshot.actions),
            topCard = game?.topCard?.let(::toDomainCard),
            discardTail = game?.discardTail?.mapNotNull(::toDomainCard).orEmpty(),
            discardCount = game?.discardCount ?: 0,
            drawPileCount = game?.drawCount ?: 0,
            direction = toDirection(game?.direction ?: 1),
            activeColor = toCardColor(game?.currentColor),
            currentPlayerId = game?.currentPlayerId,
            drawnCardId = game?.drawnCardId,
            turnEndsAt = game?.turnEndsAt,
            turnDurationMs = game?.turnDuration ?: 0L,
            unoVulnerableId = game?.unoVulnerableId,
            pendingPenalty = toPendingPenalty(game, snapshot.actions, playersById),
            roundResult = snapshot.roundResult?.let { toRoundResult(it, snapshot.youId) },
        )
    }

    /**
     * Extracts a private [RevealedHand] ONLY when addressed to [viewerId].
     * Returns `null` for non-reveal events or reveals addressed to another player.
     */
    fun toPrivateReveal(
        event: ParsedServerEvent,
        viewerId: String,
        playersById: Map<String, Player>,
    ): RevealedHand? {
        if (event !is ParsedServerEvent.Reveal) return null
        if (event.to != viewerId) return null
        val targetName = playersById[event.playerId]?.name ?: "Opponent"
        return RevealedHand(
            targetPlayerId = event.playerId,
            targetPlayerName = targetName,
            cards = event.cards.mapNotNull(::toDomainCard),
        )
    }
}
