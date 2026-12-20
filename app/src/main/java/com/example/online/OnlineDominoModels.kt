package com.example.online

import androidx.annotation.Keep
import com.example.R
import com.example.game.ChainTile
import com.example.game.Difficulty
import com.example.game.DominoScoringEngine
import com.example.game.DominoTeams
import com.example.game.DominoTile
import com.example.game.GameFormat
import com.example.game.GameUiState
import com.example.game.HandSortMode
import com.example.game.PlayerRoundSummary
import com.example.game.PlayerSeat
import com.example.game.RoundEndReason
import com.example.game.RoundRecord
import com.example.game.RoundSummary
import com.example.game.ScoringMode
import com.example.game.TeamRoundSummary
import com.example.game.WinOutcomeType
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.IgnoreExtraProperties

enum class OnlineRoomStatus {
    WAITING,
    PLAYING,
    ROUND_OVER,
}

@Keep
@IgnoreExtraProperties
data class OnlineRoom(
    val roomCode: String = "",
    val hostUid: String = "",
    val gameFormat: String = "SOLO",
    val status: String = "WAITING",
    val memberUids: List<String> = emptyList(),
    val seatUids: List<String> = listOf("", "", "", ""),
    val seatNames: List<String> = listOf("", "", "", ""),
    val seatIsBot: List<Boolean> = listOf(false, false, false, false),
    val seatScores: List<Int> = listOf(0, 0, 0, 0),
    val seatRoundWins: List<Int> = listOf(0, 0, 0, 0),
    val teamScores: List<Int> = listOf(0, 0),
    val roundNumber: Int = 0,
    val currentTurnSeat: Int = 0,
    val anchorIndex: Int = 0,
    val lastPlacedOrder: Int = 0,
    val mustPlayDoubleSix: Boolean = true,
    val consecutivePasses: Int = 0,
    val previousRoundWinnerSeat: Int = -1,
    val boardChain: List<String> = emptyList(),
    val hand0: List<String> = emptyList(),
    val hand1: List<String> = emptyList(),
    val hand2: List<String> = emptyList(),
    val hand3: List<String> = emptyList(),
    val lastActionText: String = "",
    val lastActionSeat: Int = -1,
    val lastActionType: String = "NONE",
    val lastTileKey: String = "",
    val roundOutcomeLabel: String = "",
    val roundOutcomeType: String = "",
    val roundWinnerSeat: Int = -1,
    val roundBlockerSeat: Int = -1,
    val roundDeltas: List<Int> = listOf(0, 0, 0, 0),
    val roundTeamDeltas: List<Int> = listOf(0, 0),
    val roundBadges: List<String> = listOf("", "", "", ""),
    val roundHistory: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val parsedFormat: GameFormat
        get() = GameFormat.entries.firstOrNull { it.name == gameFormat } ?: GameFormat.SOLO

    val parsedStatus: OnlineRoomStatus
        get() = OnlineRoomStatus.entries.firstOrNull { it.name == status } ?: OnlineRoomStatus.WAITING

    fun seatOf(uid: String): Int = seatUids.indexOf(uid)

    fun isHost(uid: String): Boolean = hostUid == uid

    fun handForSeat(seat: Int): List<DominoTile> {
        val raw = when (seat) {
            0 -> hand0
            1 -> hand1
            2 -> hand2
            3 -> hand3
            else -> emptyList()
        }
        return raw.mapNotNull(OnlineDominoCodec::decodeTile)
    }

    fun decodedChain(): List<ChainTile> =
        boardChain.mapNotNull(OnlineDominoCodec::decodeChainTile)
}

object OnlineDominoCodec {
    private val BOT_NAMES = listOf("Anda", "Siti", "Raka", "Budi")
    private val BOT_AVATARS = listOf<Int?>(
        null,
        R.drawable.img_avatar_siti,
        R.drawable.img_avatar_raka,
        R.drawable.img_avatar_budi,
    )

    fun encodeTile(tile: DominoTile): String = "${tile.left}-${tile.right}"

    fun decodeTile(raw: String): DominoTile? {
        val parts = raw.split("-")
        if (parts.size != 2) return null
        val l = parts[0].toIntOrNull() ?: return null
        val r = parts[1].toIntOrNull() ?: return null
        return if (l in 0..6 && r in 0..6) DominoTile(l, r) else null
    }

    fun encodeChainTile(chainTile: ChainTile): String =
        "${chainTile.tile.left},${chainTile.tile.right},${chainTile.outerLeft},${chainTile.outerRight},${chainTile.placedOrder},${chainTile.placedByPlayerId}"

    fun decodeChainTile(raw: String): ChainTile? {
        val parts = raw.split(",")
        if (parts.size != 6) return null
        val left = parts[0].toIntOrNull() ?: return null
        val right = parts[1].toIntOrNull() ?: return null
        val outerLeft = parts[2].toIntOrNull() ?: return null
        val outerRight = parts[3].toIntOrNull() ?: return null
        val placedOrder = parts[4].toIntOrNull() ?: return null
        val placedBy = parts[5].toIntOrNull() ?: return null
        if (left !in 0..6 || right !in 0..6 || outerLeft !in 0..6 || outerRight !in 0..6) return null
        if (placedBy !in 0..3) return null
        return ChainTile(
            tile = DominoTile(left, right),
            outerLeft = outerLeft,
            outerRight = outerRight,
            placedOrder = placedOrder,
            placedByPlayerId = placedBy,
        )
    }

    fun encodeRoundHistory(
        roundNumber: Int,
        winnerName: String?,
        reason: RoundEndReason,
        deltas: List<Int>,
        teamDeltas: List<Int>,
        outcomeLabel: String,
    ): String {
        val cleanWinner = (winnerName ?: "-").replace("|", " ").take(20)
        val cleanLabel = outcomeLabel.replace("|", " ").take(60)
        return listOf(
            roundNumber.toString(),
            cleanWinner,
            reason.name,
            deltas.joinToString(","),
            teamDeltas.joinToString(","),
            cleanLabel,
        ).joinToString("|")
    }

    fun decodeRoundHistory(raw: String, format: GameFormat, mySeat: Int): RoundRecord? {
        val parts = raw.split("|")
        if (parts.size < 6) return null
        val roundNum = parts[0].toIntOrNull() ?: return null
        val winner = parts[1].takeIf { it != "-" && it.isNotBlank() }
        val reason = RoundEndReason.entries.firstOrNull { it.name == parts[2] } ?: RoundEndReason.DOMINO_OUT
        val deltasRaw = parts[3].split(",").map { it.toIntOrNull() ?: 0 }
        val teamDeltasRaw = parts[4].split(",").map { it.toIntOrNull() ?: 0 }
        val rotatedDeltas = HashMap<Int, Int>()
        for (absSeat in 0..3) {
            val relSeat = (absSeat - mySeat + 4) % 4
            rotatedDeltas[relSeat] = deltasRaw.getOrElse(absSeat) { 0 }
        }
        val myTeam = DominoTeams.teamIdForSeat(mySeat)
        val rotatedTeamDeltas = mapOf(
            0 to teamDeltasRaw.getOrElse(myTeam) { 0 },
            1 to teamDeltasRaw.getOrElse(1 - myTeam) { 0 },
        )
        return RoundRecord(
            roundNumber = roundNum,
            winnerName = winner,
            reason = reason,
            deltasByPlayerId = rotatedDeltas,
            gameFormat = format,
            teamDeltasByTeamId = rotatedTeamDeltas,
            outcomeLabel = parts[5],
        )
    }

    fun botNameForSeat(seat: Int): String = BOT_NAMES.getOrElse(seat) { "Komputer $seat" }

    fun botAvatarForSeat(seat: Int): Int? = BOT_AVATARS.getOrNull(seat)

    fun generateRoomCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) {
                append(alphabet.random())
            }
        }
    }

    fun fromSnapshot(doc: DocumentSnapshot): OnlineRoom? {
        if (!doc.exists()) return null
        val data = doc.data ?: return null
        fun intList(key: String, size: Int): List<Int> {
            val raw = (data[key] as? List<*>) ?: emptyList<Any>()
            return List(size) { i -> (raw.getOrNull(i) as? Number)?.toInt() ?: 0 }
        }
        fun strList(key: String, size: Int? = null): List<String> {
            val raw = (data[key] as? List<*>) ?: emptyList<Any>()
            return if (size != null) {
                List(size) { i -> raw.getOrNull(i) as? String ?: "" }
            } else {
                raw.mapNotNull { it as? String }
            }
        }
        fun boolList(key: String, size: Int): List<Boolean> {
            val raw = (data[key] as? List<*>) ?: emptyList<Any>()
            return List(size) { i -> raw.getOrNull(i) as? Boolean ?: false }
        }
        return OnlineRoom(
            roomCode = (data["roomCode"] as? String).orEmpty().ifBlank { doc.id },
            hostUid = (data["hostUid"] as? String).orEmpty(),
            gameFormat = (data["gameFormat"] as? String) ?: "SOLO",
            status = (data["status"] as? String) ?: "WAITING",
            memberUids = strList("memberUids"),
            seatUids = strList("seatUids", 4),
            seatNames = strList("seatNames", 4),
            seatIsBot = boolList("seatIsBot", 4),
            seatScores = intList("seatScores", 4),
            seatRoundWins = intList("seatRoundWins", 4),
            teamScores = intList("teamScores", 2),
            roundNumber = (data["roundNumber"] as? Number)?.toInt() ?: 0,
            currentTurnSeat = (data["currentTurnSeat"] as? Number)?.toInt() ?: 0,
            anchorIndex = (data["anchorIndex"] as? Number)?.toInt() ?: 0,
            lastPlacedOrder = (data["lastPlacedOrder"] as? Number)?.toInt() ?: 0,
            mustPlayDoubleSix = data["mustPlayDoubleSix"] as? Boolean ?: true,
            consecutivePasses = (data["consecutivePasses"] as? Number)?.toInt() ?: 0,
            previousRoundWinnerSeat = (data["previousRoundWinnerSeat"] as? Number)?.toInt() ?: -1,
            boardChain = strList("boardChain"),
            hand0 = strList("hand0"),
            hand1 = strList("hand1"),
            hand2 = strList("hand2"),
            hand3 = strList("hand3"),
            lastActionText = (data["lastActionText"] as? String).orEmpty(),
            lastActionSeat = (data["lastActionSeat"] as? Number)?.toInt() ?: -1,
            lastActionType = (data["lastActionType"] as? String) ?: "NONE",
            lastTileKey = (data["lastTileKey"] as? String).orEmpty(),
            roundOutcomeLabel = (data["roundOutcomeLabel"] as? String).orEmpty(),
            roundOutcomeType = (data["roundOutcomeType"] as? String).orEmpty(),
            roundWinnerSeat = (data["roundWinnerSeat"] as? Number)?.toInt() ?: -1,
            roundBlockerSeat = (data["roundBlockerSeat"] as? Number)?.toInt() ?: -1,
            roundDeltas = intList("roundDeltas", 4),
            roundTeamDeltas = intList("roundTeamDeltas", 2),
            roundBadges = strList("roundBadges", 4),
            roundHistory = strList("roundHistory"),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
        )
    }
}

/**
 * Projects a shared [OnlineRoom] into the existing [GameUiState] so that we reuse
 * [com.example.ui.screens.GameTableScreen] and dialogs with the local player ALWAYS at seat 0.
 */
fun OnlineRoom.toGameUiState(
    myUid: String,
    sortMode: HandSortMode,
    selectedTile: DominoTile?,
    pendingSideChoices: List<com.example.game.BoardSide>,
    showRoundResultDialog: Boolean,
    showScoreboardDialog: Boolean,
    showRulesDialog: Boolean,
    showExitConfirmDialog: Boolean,
    soundEnabled: Boolean,
    speechTimestamp: Long,
): GameUiState {
    val mySeat = seatOf(myUid).takeIf { it >= 0 } ?: 0
    val format = parsedFormat
    val isPlaying = parsedStatus == OnlineRoomStatus.PLAYING
    val isRoundOver = parsedStatus == OnlineRoomStatus.ROUND_OVER

    fun toRelative(absSeat: Int): Int = (absSeat - mySeat + 4) % 4

    val rotatedPlayers = List(4) { relSeat ->
        val absSeat = (mySeat + relSeat) % 4
        val rawName = seatNames.getOrElse(absSeat) { "" }.ifBlank { OnlineDominoCodec.botNameForSeat(absSeat) }
        val displayName = if (relSeat == 0) "Anda" else rawName
        val handRaw = handForSeat(absSeat)
        val sortedHand = DominoScoringEngine.sortHand(handRaw, sortMode)
        val isBot = seatIsBot.getOrElse(absSeat) { false }
        val avatarRes = if (isBot) OnlineDominoCodec.botAvatarForSeat(absSeat) else null
        val bubble = when {
            lastActionSeat != absSeat -> null
            lastActionType == "PASS" -> "Lewat!"
            lastActionType == "WIN" -> "Menang!"
            lastActionType == "PLAY" && lastTileKey.isNotBlank() -> {
                val t = OnlineDominoCodec.decodeTile(lastTileKey)
                when {
                    t == null -> null
                    t.isDouble -> "Balak ${t.left}"
                    else -> "[${t.left}|${t.right}]"
                }
            }
            else -> null
        }

        PlayerSeat(
            id = relSeat,
            name = displayName,
            isHuman = !isBot,
            avatarRes = avatarRes,
            hand = sortedHand,
            totalScore = seatScores.getOrElse(absSeat) { 0 },
            roundWins = seatRoundWins.getOrElse(absSeat) { 0 },
            speechBubble = bubble,
            speechTimestamp = if (bubble != null) speechTimestamp else 0L,
        )
    }

    val rotatedChain = decodedChain().map { ct ->
        ct.copy(placedByPlayerId = toRelative(ct.placedByPlayerId))
    }

    val relTurnSeat = toRelative(currentTurnSeat)
    val isMyTurn = isPlaying && currentTurnSeat == mySeat
    val myHand = rotatedPlayers[0].hand
    val myLegalMoves = if (isMyTurn) {
        DominoScoringEngine.legalMovesForHand(myHand, rotatedChain, mustPlayDoubleSix)
    } else {
        emptyList()
    }

    val myTeam = DominoTeams.teamIdForSeat(mySeat)
    val rotatedTeamScores = mapOf(
        DominoTeams.HUMAN_TEAM_ID to teamScores.getOrElse(myTeam) { 0 },
        DominoTeams.OPPONENT_TEAM_ID to teamScores.getOrElse(1 - myTeam) { 0 },
    )

    val roundSummary = if (isRoundOver) {
        buildRoundSummary(
            room = this,
            mySeat = mySeat,
            rotatedPlayers = rotatedPlayers,
            rotatedTeamScores = rotatedTeamScores,
        )
    } else {
        null
    }

    val history = roundHistory.mapNotNull {
        OnlineDominoCodec.decodeRoundHistory(it, format, mySeat)
    }

    val statusText = when {
        isRoundOver -> roundOutcomeLabel.ifBlank { "Ronde $roundNumber selesai!" }
        isMyTurn && myLegalMoves.isEmpty() -> "Tidak ada kartu cocok — ketuk Lewat!"
        isMyTurn -> "Giliran Anda! (${rotatedChain.size}/28 kartu di meja)"
        else -> lastActionText.ifBlank { "Giliran ${rotatedPlayers[relTurnSeat].name}..." }
    }

    return GameUiState(
        hasActiveMatch = isPlaying || isRoundOver,
        preferences = com.example.game.UserPreferences(
            gameFormat = format,
            difficulty = Difficulty.MEDIUM,
            scoringMode = ScoringMode.TARGET_POINTS,
            targetScore = 0,
            soundEnabled = soundEnabled,
        ),
        activeGameFormat = format,
        activeDifficulty = Difficulty.MEDIUM,
        activeScoringMode = ScoringMode.TARGET_POINTS,
        activeTargetScore = 0,
        roundNumber = roundNumber,
        players = rotatedPlayers,
        teamScores = rotatedTeamScores,
        boardChain = rotatedChain,
        anchorIndex = anchorIndex,
        currentTurnPlayerId = relTurnSeat,
        mustPlayDoubleSix = mustPlayDoubleSix,
        consecutivePasses = consecutivePasses,
        selectedTile = selectedTile,
        selectedTileSides = pendingSideChoices,
        handSortMode = sortMode,
        statusMessage = statusText,
        lastPlacedOrder = lastPlacedOrder,
        isRoundOver = isRoundOver,
        showRoundResultDialog = showRoundResultDialog,
        roundSummary = roundSummary,
        roundHistory = history,
        showScoreboardDialog = showScoreboardDialog,
        showRulesDialog = showRulesDialog,
        showExitConfirmDialog = showExitConfirmDialog,
        revealOpponents = isRoundOver,
    )
}

private fun buildRoundSummary(
    room: OnlineRoom,
    mySeat: Int,
    rotatedPlayers: List<PlayerSeat>,
    rotatedTeamScores: Map<Int, Int>,
): RoundSummary {
    val format = room.parsedFormat
    val outcome = WinOutcomeType.entries.firstOrNull { it.name == room.roundOutcomeType }
    val reason = when (outcome) {
        WinOutcomeType.DOMI_BIASA,
        WinOutcomeType.DOMI_DOBEL,
        WinOutcomeType.DOMI_CAKI,
        WinOutcomeType.PALANG,
        -> RoundEndReason.DOMINO_OUT
        WinOutcomeType.MATI_SERI,
        WinOutcomeType.MATI_KALAH_SERI,
        -> RoundEndReason.BLOCKED_TIE
        else -> RoundEndReason.BLOCKED_LOWEST
    }
    val relWinner = room.roundWinnerSeat.takeIf { it in 0..3 }?.let { (it - mySeat + 4) % 4 }
    val relBlocker = room.roundBlockerSeat.takeIf { it in 0..3 }?.let { (it - mySeat + 4) % 4 }
    val winnerName = relWinner?.let { rotatedPlayers[it].name }

    val playerSummaries = rotatedPlayers.map { seat ->
        val absSeat = (mySeat + seat.id) % 4
        val delta = room.roundDeltas.getOrElse(absSeat) { 0 }
        val badge = room.roundBadges.getOrElse(absSeat) { "" }.ifBlank { null }
        PlayerRoundSummary(
            playerId = seat.id,
            playerName = seat.name,
            isHuman = seat.isHuman,
            remainingTiles = seat.hand.sortedByDescending { it.pipSum },
            remainingPips = seat.handPipSum,
            basePoints = delta,
            balakBonus = 0,
            doubleCloseBonus = 0,
            roundPointsDelta = delta,
            newTotalScore = seat.totalScore,
            outcomeBadge = badge,
            isBlocker = seat.id == relBlocker && reason != RoundEndReason.DOMINO_OUT,
        )
    }

    val myTeam = DominoTeams.teamIdForSeat(mySeat)
    val teamSummaries = if (format == GameFormat.TEAM_2V2) {
        listOf(DominoTeams.HUMAN_TEAM_ID, DominoTeams.OPPONENT_TEAM_ID).map { relTeam ->
            val absTeam = if (relTeam == DominoTeams.HUMAN_TEAM_ID) myTeam else 1 - myTeam
            val members = playerSummaries.filter { DominoTeams.teamIdForSeat(it.playerId) == relTeam }
            val tDelta = room.roundTeamDeltas.getOrElse(absTeam) { 0 }
            val badge = members.firstOrNull()?.outcomeBadge
            TeamRoundSummary(
                teamId = relTeam,
                teamName = DominoTeams.teamName(relTeam),
                isHumanTeam = relTeam == DominoTeams.HUMAN_TEAM_ID,
                memberIds = members.map { it.playerId },
                memberSummaries = members,
                totalRemainingPips = members.sumOf { it.remainingPips },
                roundPointsDelta = tDelta,
                balakBonus = 0,
                doubleCloseBonus = 0,
                newTeamScore = rotatedTeamScores[relTeam] ?: 0,
                outcomeBadge = badge,
                isBlockerTeam = relBlocker != null && DominoTeams.teamIdForSeat(relBlocker) == relTeam,
            )
        }
    } else {
        emptyList()
    }

    return RoundSummary(
        roundNumber = room.roundNumber,
        winnerId = relWinner,
        winnerName = winnerName,
        reason = reason,
        winningTile = OnlineDominoCodec.decodeTile(room.lastTileKey),
        scoringMode = ScoringMode.TARGET_POINTS,
        targetScore = 0,
        playerSummaries = playerSummaries,
        isMatchFinished = false,
        matchWinnerId = null,
        matchWinnerName = null,
        gameFormat = format,
        winningTeamId = relWinner?.let(DominoTeams::teamIdForSeat),
        matchWinnerTeamId = null,
        teamSummaries = teamSummaries,
        outcomeType = outcome,
        blockerId = relBlocker,
        blockerTeamId = relBlocker?.let(DominoTeams::teamIdForSeat),
        outcomeDetailLabel = room.roundOutcomeLabel,
    )
}
