package com.example.game

object DominoScoringEngine {

    const val DOMI_BIASA_POINTS = 1
    const val DOMI_DOBEL_POINTS = 2
    const val DOMI_CAKI_POINTS = 3
    const val PALANG_POINTS = 4
    const val MATI_MENANG_POINTS = 2
    const val MATI_KALAH_PENALTY = -5
    const val MATI_KALAH_LAWAN_WIN = 5
    const val MATI_KALAH_LAWAN_SERI = 2
    const val SERI_PENALTY = -4

    val TARGET_SCORE_OPTIONS = listOf(10, 20, 30)

    private fun resolveDominoOutOutcome(
        winningTile: DominoTile?,
        previousEndsEqual: Boolean,
    ): Pair<WinOutcomeType, Int> {
        val isDouble = winningTile?.isDouble == true
        return when {
            isDouble && previousEndsEqual -> WinOutcomeType.PALANG to PALANG_POINTS
            previousEndsEqual -> WinOutcomeType.DOMI_CAKI to DOMI_CAKI_POINTS
            isDouble -> WinOutcomeType.DOMI_DOBEL to DOMI_DOBEL_POINTS
            else -> WinOutcomeType.DOMI_BIASA to DOMI_BIASA_POINTS
        }
    }

    fun findStartingPlayer(
        players: List<PlayerSeat>,
        roundNumber: Int,
        previousRoundWinnerId: Int?,
    ): Pair<Int, Boolean> {
        if (roundNumber == 1) {
            val holder = players.indexOfFirst { seat -> seat.hand.any { it.left == 6 && it.right == 6 } }
            return (if (holder >= 0) holder else 0) to true
        }
        if (previousRoundWinnerId != null && previousRoundWinnerId in players.indices) {
            return previousRoundWinnerId to false
        }
        val sixSixHolder = players.indexOfFirst { seat -> seat.hand.any { it.left == 6 && it.right == 6 } }
        return (if (sixSixHolder >= 0) sixSixHolder else 0) to false
    }

    fun legalMovesForHand(
        hand: List<DominoTile>,
        boardChain: List<ChainTile>,
        mustPlayDoubleSix: Boolean,
    ): List<DominoMove> {
        if (boardChain.isEmpty()) {
            val allowedTiles = if (mustPlayDoubleSix) {
                hand.filter { it.left == 6 && it.right == 6 }.ifEmpty { hand }
            } else {
                hand
            }
            return allowedTiles.map { DominoMove(it, BoardSide.RIGHT) }
        }

        val leftEnd = boardChain.first().outerLeft
        val rightEnd = boardChain.last().outerRight
        val moves = ArrayList<DominoMove>()

        for (tile in hand) {
            val fitsLeft = tile.matches(leftEnd)
            val fitsRight = tile.matches(rightEnd)
            if (fitsLeft) moves.add(DominoMove(tile, BoardSide.LEFT))
            if (fitsRight && leftEnd != rightEnd) moves.add(DominoMove(tile, BoardSide.RIGHT))
        }
        return moves
    }

    fun canPlayTile(
        tile: DominoTile,
        boardChain: List<ChainTile>,
        mustPlayDoubleSix: Boolean,
    ): List<BoardSide> {
        if (boardChain.isEmpty()) {
            if (mustPlayDoubleSix && !(tile.left == 6 && tile.right == 6)) return emptyList()
            return listOf(BoardSide.RIGHT)
        }
        val leftEnd = boardChain.first().outerLeft
        val rightEnd = boardChain.last().outerRight
        val sides = mutableListOf<BoardSide>()
        if (tile.matches(leftEnd)) sides.add(BoardSide.LEFT)
        if (tile.matches(rightEnd) && leftEnd != rightEnd) sides.add(BoardSide.RIGHT)
        return sides
    }

    fun placeTile(
        boardChain: List<ChainTile>,
        move: DominoMove,
        playerId: Int,
        placedOrder: Int,
    ): Pair<List<ChainTile>, Int> {
        val tile = move.tile
        if (boardChain.isEmpty()) {
            val first = ChainTile(
                tile = tile,
                outerLeft = tile.left,
                outerRight = tile.right,
                placedOrder = placedOrder,
                placedByPlayerId = playerId,
            )
            return listOf(first) to 0
        }

        return when (move.side) {
            BoardSide.LEFT -> {
                val leftEnd = boardChain.first().outerLeft
                val newOuterLeft = if (tile.right == leftEnd) tile.left else tile.right
                val newOuterRight = leftEnd
                val chainTile = ChainTile(
                    tile = tile,
                    outerLeft = newOuterLeft,
                    outerRight = newOuterRight,
                    placedOrder = placedOrder,
                    placedByPlayerId = playerId,
                )
                val updated = ArrayList<ChainTile>(boardChain.size + 1)
                updated.add(chainTile)
                updated.addAll(boardChain)
                updated to 1 // anchor shifts right by 1
            }

            BoardSide.RIGHT -> {
                val rightEnd = boardChain.last().outerRight
                val newOuterLeft = rightEnd
                val newOuterRight = if (tile.left == rightEnd) tile.right else tile.left
                val chainTile = ChainTile(
                    tile = tile,
                    outerLeft = newOuterLeft,
                    outerRight = newOuterRight,
                    placedOrder = placedOrder,
                    placedByPlayerId = playerId,
                )
                val updated = ArrayList<ChainTile>(boardChain.size + 1)
                updated.addAll(boardChain)
                updated.add(chainTile)
                updated to 0
            }
        }
    }

    fun computeRoundSummary(
        roundNumber: Int,
        players: List<PlayerSeat>,
        reason: RoundEndReason,
        winnerId: Int?,
        winningTile: DominoTile?,
        previousEndsEqual: Boolean,
        scoringMode: ScoringMode,
        targetScore: Int,
        gameFormat: GameFormat = GameFormat.SOLO,
        currentTeamScores: Map<Int, Int> = emptyMap(),
        blockerId: Int? = null,
    ): RoundSummary {
        if (gameFormat == GameFormat.TEAM_2V2) {
            return computeTeamRoundSummary(
                roundNumber = roundNumber,
                players = players,
                reason = reason,
                winnerId = winnerId,
                winningTile = winningTile,
                previousEndsEqual = previousEndsEqual,
                scoringMode = scoringMode,
                targetScore = targetScore,
                currentTeamScores = currentTeamScores,
                blockerId = blockerId,
            )
        }

        val effectiveWinnerId: Int?
        val effectiveReason: RoundEndReason
        val outcomeType: WinOutcomeType
        val deltas = HashMap<Int, Int>()
        val badges = HashMap<Int, String?>()

        if (reason == RoundEndReason.DOMINO_OUT && winnerId != null) {
            val (dominoOutcome, points) = resolveDominoOutOutcome(winningTile, previousEndsEqual)
            effectiveWinnerId = winnerId
            effectiveReason = RoundEndReason.DOMINO_OUT
            outcomeType = dominoOutcome
            deltas[winnerId] = points
            badges[winnerId] = dominoOutcome.label
        } else {
            val minPips = players.minOf { it.handPipSum }
            val lowestPlayers = players.filter { it.handPipSum == minPips }
            val blockerIsLowest = blockerId != null && lowestPlayers.any { it.id == blockerId }

            when {
                blockerId != null && blockerIsLowest && lowestPlayers.size == 1 -> {
                    // Mati dan Menang: pemati unggul titik terendah sendirian -> +2
                    effectiveWinnerId = blockerId
                    effectiveReason = RoundEndReason.BLOCKED_LOWEST
                    outcomeType = WinOutcomeType.MATI_MENANG
                    deltas[blockerId] = MATI_MENANG_POINTS
                    badges[blockerId] = WinOutcomeType.MATI_MENANG.label
                }

                blockerId != null && blockerIsLowest && lowestPlayers.size > 1 -> {
                    // Seri melibatkan pemati -> pemati -4
                    effectiveWinnerId = null
                    effectiveReason = RoundEndReason.BLOCKED_TIE
                    outcomeType = WinOutcomeType.MATI_SERI
                    deltas[blockerId] = SERI_PENALTY
                    badges[blockerId] = "Seri (Pemati)"
                    lowestPlayers.filter { it.id != blockerId }.forEach { tied ->
                        badges[tied.id] = "Seri"
                    }
                }

                blockerId != null && !blockerIsLowest -> {
                    // Mati dan Kalah: pemati -5, 1 lawan menang +5, atau lawan seri masing-masing +2
                    deltas[blockerId] = MATI_KALAH_PENALTY
                    badges[blockerId] = "Mati Kalah"
                    if (lowestPlayers.size == 1) {
                        val soleWinner = lowestPlayers.first()
                        effectiveWinnerId = soleWinner.id
                        effectiveReason = RoundEndReason.BLOCKED_LOWEST
                        outcomeType = WinOutcomeType.MATI_KALAH
                        deltas[soleWinner.id] = MATI_KALAH_LAWAN_WIN
                        badges[soleWinner.id] = "Menang"
                    } else {
                        effectiveWinnerId = null
                        effectiveReason = RoundEndReason.BLOCKED_TIE
                        outcomeType = WinOutcomeType.MATI_KALAH_SERI
                        lowestPlayers.forEach { tiedWinner ->
                            deltas[tiedWinner.id] = MATI_KALAH_LAWAN_SERI
                            badges[tiedWinner.id] = "Seri (+2)"
                        }
                    }
                }

                else -> {
                    // Fallback tanpa blockerId (tidak terjadi di alur normal)
                    if (lowestPlayers.size == 1) {
                        val soleWinner = lowestPlayers.first()
                        effectiveWinnerId = soleWinner.id
                        effectiveReason = RoundEndReason.BLOCKED_LOWEST
                        outcomeType = WinOutcomeType.MATI_MENANG
                        deltas[soleWinner.id] = MATI_MENANG_POINTS
                        badges[soleWinner.id] = "Menang"
                    } else {
                        effectiveWinnerId = null
                        effectiveReason = RoundEndReason.BLOCKED_TIE
                        outcomeType = WinOutcomeType.MATI_SERI
                        lowestPlayers.forEach { badges[it.id] = "Seri" }
                    }
                }
            }
        }

        val summaries = players.map { player ->
            val delta = deltas[player.id] ?: 0
            val badge = badges[player.id]
            PlayerRoundSummary(
                playerId = player.id,
                playerName = player.name,
                isHuman = player.isHuman,
                remainingTiles = player.hand.sortedByDescending { it.pipSum },
                remainingPips = player.handPipSum,
                basePoints = delta,
                balakBonus = 0,
                doubleCloseBonus = 0,
                roundPointsDelta = delta,
                newTotalScore = player.totalScore + delta,
                outcomeBadge = badge,
                isBlocker = player.id == blockerId && reason != RoundEndReason.DOMINO_OUT,
            )
        }

        val updatedScoreById = summaries.associate { it.playerId to it.newTotalScore }
        val isMatchFinished = targetScore > 0 && updatedScoreById.values.any { it >= targetScore }

        val matchWinnerId: Int? = if (isMatchFinished) {
            players.maxWithOrNull(
                compareBy<PlayerSeat> { updatedScoreById[it.id] ?: 0 }
                    .thenBy { it.roundWins + if (it.id == effectiveWinnerId) 1 else 0 }
                    .thenByDescending { -it.handPipSum },
            )?.id
        } else {
            null
        }

        val winnerName = effectiveWinnerId?.let { id -> players.firstOrNull { it.id == id }?.name }
        val matchWinnerName = matchWinnerId?.let { id -> players.firstOrNull { it.id == id }?.name }
        val blockerName = blockerId?.let { id -> players.firstOrNull { it.id == id }?.name }
        val detailLabel = buildOutcomeDetailLabel(
            outcomeType = outcomeType,
            winnerName = winnerName,
            blockerName = blockerName,
            winningTile = winningTile,
            isTeamMode = false,
        )

        return RoundSummary(
            roundNumber = roundNumber,
            winnerId = effectiveWinnerId,
            winnerName = winnerName,
            reason = effectiveReason,
            winningTile = winningTile,
            scoringMode = ScoringMode.TARGET_POINTS,
            targetScore = targetScore,
            playerSummaries = summaries,
            isMatchFinished = isMatchFinished,
            matchWinnerId = matchWinnerId,
            matchWinnerName = matchWinnerName,
            gameFormat = GameFormat.SOLO,
            outcomeType = outcomeType,
            blockerId = if (reason != RoundEndReason.DOMINO_OUT) blockerId else null,
            outcomeDetailLabel = detailLabel,
        )
    }

    private fun computeTeamRoundSummary(
        roundNumber: Int,
        players: List<PlayerSeat>,
        reason: RoundEndReason,
        winnerId: Int?,
        winningTile: DominoTile?,
        previousEndsEqual: Boolean,
        scoringMode: ScoringMode,
        targetScore: Int,
        currentTeamScores: Map<Int, Int>,
        blockerId: Int?,
    ): RoundSummary {
        val team0Players = players.filter { DominoTeams.teamIdForSeat(it.id) == DominoTeams.HUMAN_TEAM_ID }
        val team1Players = players.filter { DominoTeams.teamIdForSeat(it.id) == DominoTeams.OPPONENT_TEAM_ID }
        val team0Pips = team0Players.sumOf { it.handPipSum }
        val team1Pips = team1Players.sumOf { it.handPipSum }
        val blockerTeamId = if (reason != RoundEndReason.DOMINO_OUT) {
            blockerId?.let(DominoTeams::teamIdForSeat)
        } else {
            null
        }

        val effectiveWinnerId: Int?
        val effectiveWinningTeamId: Int?
        val effectiveReason: RoundEndReason
        val outcomeType: WinOutcomeType
        val teamDeltas = HashMap<Int, Int>()
        val teamBadges = HashMap<Int, String?>()

        if (reason == RoundEndReason.DOMINO_OUT && winnerId != null) {
            val (dominoOutcome, points) = resolveDominoOutOutcome(winningTile, previousEndsEqual)
            effectiveWinnerId = winnerId
            effectiveWinningTeamId = DominoTeams.teamIdForSeat(winnerId)
            effectiveReason = RoundEndReason.DOMINO_OUT
            outcomeType = dominoOutcome
            teamDeltas[effectiveWinningTeamId] = points
            teamBadges[effectiveWinningTeamId] = dominoOutcome.label
        } else {
            when {
                team0Pips < team1Pips -> {
                    val winningTeam = DominoTeams.HUMAN_TEAM_ID
                    val losingTeam = DominoTeams.OPPONENT_TEAM_ID
                    effectiveWinningTeamId = winningTeam
                    effectiveWinnerId = team0Players.minByOrNull { it.handPipSum }?.id
                    effectiveReason = RoundEndReason.BLOCKED_LOWEST

                    if (blockerTeamId == null || blockerTeamId == winningTeam) {
                        outcomeType = WinOutcomeType.MATI_MENANG
                        teamDeltas[winningTeam] = MATI_MENANG_POINTS
                        teamBadges[winningTeam] = WinOutcomeType.MATI_MENANG.label
                    } else {
                        outcomeType = WinOutcomeType.MATI_KALAH
                        teamDeltas[losingTeam] = MATI_KALAH_PENALTY
                        teamDeltas[winningTeam] = MATI_KALAH_LAWAN_WIN
                        teamBadges[losingTeam] = "Mati Kalah"
                        teamBadges[winningTeam] = "Menang"
                    }
                }

                team1Pips < team0Pips -> {
                    val winningTeam = DominoTeams.OPPONENT_TEAM_ID
                    val losingTeam = DominoTeams.HUMAN_TEAM_ID
                    effectiveWinningTeamId = winningTeam
                    effectiveWinnerId = team1Players.minByOrNull { it.handPipSum }?.id
                    effectiveReason = RoundEndReason.BLOCKED_LOWEST

                    if (blockerTeamId == null || blockerTeamId == winningTeam) {
                        outcomeType = WinOutcomeType.MATI_MENANG
                        teamDeltas[winningTeam] = MATI_MENANG_POINTS
                        teamBadges[winningTeam] = WinOutcomeType.MATI_MENANG.label
                    } else {
                        outcomeType = WinOutcomeType.MATI_KALAH
                        teamDeltas[losingTeam] = MATI_KALAH_PENALTY
                        teamDeltas[winningTeam] = MATI_KALAH_LAWAN_WIN
                        teamBadges[losingTeam] = "Mati Kalah"
                        teamBadges[winningTeam] = "Menang"
                    }
                }

                else -> {
                    effectiveWinningTeamId = null
                    effectiveWinnerId = null
                    effectiveReason = RoundEndReason.BLOCKED_TIE
                    outcomeType = WinOutcomeType.MATI_SERI
                    if (blockerTeamId != null) {
                        val otherTeam = if (blockerTeamId == DominoTeams.HUMAN_TEAM_ID) {
                            DominoTeams.OPPONENT_TEAM_ID
                        } else {
                            DominoTeams.HUMAN_TEAM_ID
                        }
                        teamDeltas[blockerTeamId] = SERI_PENALTY
                        teamBadges[blockerTeamId] = "Seri (Pemati)"
                        teamBadges[otherTeam] = "Seri"
                    } else {
                        teamBadges[DominoTeams.HUMAN_TEAM_ID] = "Seri"
                        teamBadges[DominoTeams.OPPONENT_TEAM_ID] = "Seri"
                    }
                }
            }
        }

        val teamSummaries = listOf(
            DominoTeams.HUMAN_TEAM_ID to team0Players,
            DominoTeams.OPPONENT_TEAM_ID to team1Players,
        ).map { (teamId, members) ->
            val myTeamPips = members.sumOf { it.handPipSum }
            val totalDelta = teamDeltas[teamId] ?: 0
            val teamBadge = teamBadges[teamId]
            val prevTeamScore = currentTeamScores[teamId]
                ?: members.firstOrNull()?.totalScore
                ?: 0
            val newTeamScore = prevTeamScore + totalDelta

            val memberSummaries = members.map { p ->
                PlayerRoundSummary(
                    playerId = p.id,
                    playerName = p.name,
                    isHuman = p.isHuman,
                    remainingTiles = p.hand.sortedByDescending { it.pipSum },
                    remainingPips = p.handPipSum,
                    basePoints = totalDelta,
                    balakBonus = 0,
                    doubleCloseBonus = 0,
                    roundPointsDelta = totalDelta,
                    newTotalScore = newTeamScore,
                    outcomeBadge = teamBadge,
                    isBlocker = p.id == blockerId && reason != RoundEndReason.DOMINO_OUT,
                )
            }

            TeamRoundSummary(
                teamId = teamId,
                teamName = DominoTeams.teamName(teamId),
                isHumanTeam = teamId == DominoTeams.HUMAN_TEAM_ID,
                memberIds = members.map { it.id },
                memberSummaries = memberSummaries,
                totalRemainingPips = myTeamPips,
                roundPointsDelta = totalDelta,
                balakBonus = 0,
                doubleCloseBonus = 0,
                newTeamScore = newTeamScore,
                outcomeBadge = teamBadge,
                isBlockerTeam = teamId == blockerTeamId,
            )
        }

        val allPlayerSummaries = teamSummaries
            .flatMap { it.memberSummaries }
            .sortedBy { it.playerId }

        val t0Score = teamSummaries.first { it.teamId == DominoTeams.HUMAN_TEAM_ID }.newTeamScore
        val t1Score = teamSummaries.first { it.teamId == DominoTeams.OPPONENT_TEAM_ID }.newTeamScore
        val isMatchFinished = targetScore > 0 && (t0Score >= targetScore || t1Score >= targetScore)

        val matchWinnerTeamId: Int? = if (isMatchFinished) {
            when {
                t0Score > t1Score -> DominoTeams.HUMAN_TEAM_ID
                t1Score > t0Score -> DominoTeams.OPPONENT_TEAM_ID
                else -> effectiveWinningTeamId ?: DominoTeams.HUMAN_TEAM_ID
            }
        } else {
            null
        }

        val winnerName = effectiveWinnerId?.let { id -> players.firstOrNull { it.id == id }?.name }
        val matchWinnerName = matchWinnerTeamId?.let { DominoTeams.teamName(it) }
        val blockerName = blockerTeamId?.let { DominoTeams.teamName(it) }
        val detailLabel = buildOutcomeDetailLabel(
            outcomeType = outcomeType,
            winnerName = winnerName,
            blockerName = blockerName,
            winningTile = winningTile,
            isTeamMode = true,
        )

        return RoundSummary(
            roundNumber = roundNumber,
            winnerId = effectiveWinnerId,
            winnerName = winnerName,
            reason = effectiveReason,
            winningTile = winningTile,
            scoringMode = ScoringMode.TARGET_POINTS,
            targetScore = targetScore,
            playerSummaries = allPlayerSummaries,
            isMatchFinished = isMatchFinished,
            matchWinnerId = if (matchWinnerTeamId == DominoTeams.HUMAN_TEAM_ID) 0 else if (matchWinnerTeamId == DominoTeams.OPPONENT_TEAM_ID) 1 else null,
            matchWinnerName = matchWinnerName,
            gameFormat = GameFormat.TEAM_2V2,
            winningTeamId = effectiveWinningTeamId,
            matchWinnerTeamId = matchWinnerTeamId,
            teamSummaries = teamSummaries,
            outcomeType = outcomeType,
            blockerId = if (reason != RoundEndReason.DOMINO_OUT) blockerId else null,
            blockerTeamId = blockerTeamId,
            outcomeDetailLabel = detailLabel,
        )
    }

    private fun buildOutcomeDetailLabel(
        outcomeType: WinOutcomeType,
        winnerName: String?,
        blockerName: String?,
        winningTile: DominoTile?,
        isTeamMode: Boolean,
    ): String {
        val tilePart = if (winningTile != null) " • Kartu [${winningTile.left}|${winningTile.right}]" else ""
        val prefix = if (isTeamMode && winnerName != null) "$winnerName • " else ""
        return when (outcomeType) {
            WinOutcomeType.DOMI_BIASA -> "${prefix}Domi Biasa (+1)$tilePart"
            WinOutcomeType.DOMI_DOBEL -> "${prefix}Domi Dobel (+2)$tilePart"
            WinOutcomeType.DOMI_CAKI -> "${prefix}Domi Caki / Sama Kedua Sisi (+3)$tilePart"
            WinOutcomeType.PALANG -> "${prefix}Palang (+4)$tilePart"
            WinOutcomeType.MATI_MENANG -> "Mati & Menang (+2)" + (if (blockerName != null) " • $blockerName" else "")
            WinOutcomeType.MATI_KALAH -> "Mati & Kalah (-5 / +5)" + (if (blockerName != null) " • Pemati: $blockerName" else "")
            WinOutcomeType.MATI_KALAH_SERI -> "Mati & Kalah (-5 / +2 masing-masing)" + (if (blockerName != null) " • Pemati: $blockerName" else "")
            WinOutcomeType.MATI_SERI -> "Buntu Seri (-4)" + (if (blockerName != null) " • Pemati: $blockerName" else "")
        }
    }

    fun sortHand(hand: List<DominoTile>, mode: HandSortMode): List<DominoTile> = when (mode) {
        HandSortMode.HIGHEST_FIRST -> hand.sortedWith(
            compareByDescending<DominoTile> { it.pipSum }
                .thenByDescending { if (it.isDouble) 1 else 0 }
                .thenByDescending { maxOf(it.left, it.right) },
        )

        HandSortMode.SUIT_GROUPED -> hand.sortedWith(
            compareByDescending<DominoTile> { maxOf(it.left, it.right) }
                .thenByDescending { minOf(it.left, it.right) },
        )
    }

    fun computeStandings(players: List<PlayerSeat>, scoringMode: ScoringMode): List<MatchStanding> {
        val comparator = compareByDescending<PlayerSeat> { it.totalScore }
            .thenByDescending { it.roundWins }
        return players.sortedWith(comparator).map {
            MatchStanding(
                playerId = it.id,
                name = it.name,
                isHuman = it.isHuman,
                totalScore = it.totalScore,
                roundWins = it.roundWins,
            )
        }
    }
}
