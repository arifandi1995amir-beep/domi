package com.example.game

import kotlin.random.Random

/**
 * Fair, card-counting Domino Gaple AI.
 * Only inspects information legally visible to the active seat:
 * its own hand, the public board chain, opponent tile counts, and public pass history.
 */
object DominoAiEngine {

    fun chooseMove(
        seatIndex: Int,
        players: List<PlayerSeat>,
        boardChain: List<ChainTile>,
        mustPlayDoubleSix: Boolean,
        difficulty: Difficulty,
        scoringMode: ScoringMode,
        gameFormat: GameFormat = GameFormat.SOLO,
        random: Random = Random.Default,
    ): DominoMove? {
        val seat = players[seatIndex]
        val legalMoves = DominoScoringEngine.legalMovesForHand(
            hand = seat.hand,
            boardChain = boardChain,
            mustPlayDoubleSix = mustPlayDoubleSix,
        )
        if (legalMoves.isEmpty()) return null
        if (legalMoves.size == 1) return legalMoves.first()

        // Count how many times each pip appears on board + in AI's own hand
        val seenSuitCounts = IntArray(7)
        for (placed in boardChain) {
            val t = placed.tile
            seenSuitCounts[t.left]++
            if (!t.isDouble) seenSuitCounts[t.right]++
        }
        for (t in seat.hand) {
            seenSuitCounts[t.left]++
            if (!t.isDouble) seenSuitCounts[t.right]++
        }

        val isTeamMode = gameFormat == GameFormat.TEAM_2V2
        val partnerId = if (isTeamMode) DominoTeams.partnerSeatId(seatIndex) else -1
        val nextPlayer = players[(seatIndex + 1) % players.size]
        val opponents = players.filter { p ->
            if (isTeamMode) DominoTeams.teamIdForSeat(p.id) != DominoTeams.teamIdForSeat(seatIndex)
            else p.id != seatIndex
        }
        val minOpponentTiles = opponents.minOf { it.hand.size }
        val leaderId = when (scoringMode) {
            ScoringMode.TARGET_POINTS -> opponents.maxByOrNull { it.totalScore }?.id
            ScoringMode.PENALTY_LIMIT -> opponents.minByOrNull { it.totalScore }?.id
        }
        val endgameThreat = minOpponentTiles <= 2 || boardChain.size >= 16

        val scoredMoves = legalMoves.map { move ->
            val score = when (difficulty) {
                Difficulty.EASY -> scoreEasy(move, seat.hand, random)
                Difficulty.MEDIUM -> scoreMedium(
                    move = move,
                    hand = seat.hand,
                    boardChain = boardChain,
                    players = players,
                    nextPlayer = nextPlayer,
                    partnerId = partnerId,
                    endgameThreat = endgameThreat,
                    random = random,
                )
                Difficulty.HARD -> scoreHard(
                    move = move,
                    hand = seat.hand,
                    boardChain = boardChain,
                    players = players,
                    seatIndex = seatIndex,
                    partnerId = partnerId,
                    nextPlayer = nextPlayer,
                    leaderId = leaderId,
                    seenSuitCounts = seenSuitCounts,
                    endgameThreat = endgameThreat,
                )
            }
            move to score
        }

        return scoredMoves.maxByOrNull { it.second }?.first ?: legalMoves.first()
    }

    private fun scoreEasy(
        move: DominoMove,
        hand: List<DominoTile>,
        random: Random,
    ): Double {
        val tile = move.tile
        val doubleBonus = if (tile.isDouble) 3.5 else 0.0
        val pipBonus = tile.pipSum * 0.9
        val remaining = hand.filterNot { it === tile }
        val variety = countDistinctSuits(remaining) * 1.4
        return doubleBonus + pipBonus + variety + random.nextDouble(-6.0, 6.0)
    }

    private fun scoreMedium(
        move: DominoMove,
        hand: List<DominoTile>,
        boardChain: List<ChainTile>,
        players: List<PlayerSeat>,
        nextPlayer: PlayerSeat,
        partnerId: Int,
        endgameThreat: Boolean,
        random: Random,
    ): Double {
        val tile = move.tile
        val remaining = hand.minusSingle(tile)
        val remainingCounts = countSuitOccurrences(remaining)
        val (newLeft, newRight) = resultingEnds(boardChain, move)

        var score = tile.pipSum * (if (endgameThreat) 2.2 else 1.25)

        // Shed doubles early while safe
        if (tile.isDouble) {
            score += 9.0 + tile.left * 1.6
            if (remainingCounts[tile.left] > 0) score += 4.5
        }

        // Preserve suit coverage in hand
        score += countDistinctSuits(remaining) * 4.2
        score += remainingCounts[newLeft] * 3.0
        score += remainingCounts[newRight] * 3.0

        // Basic pass blocking memory against the next player (always an enemy in 2v2!)
        if (newLeft in nextPlayer.missingSuits) score += 16.0
        if (newRight in nextPlayer.missingSuits) score += 16.0

        // In 2v2 partner mode, avoid leaving suits our teammate already passed on
        if (partnerId in players.indices) {
            val partner = players[partnerId]
            if (newLeft in partner.missingSuits) score -= 18.0
            if (newRight in partner.missingSuits) score -= 18.0
        }

        // Slight randomness for varied feel
        score += random.nextDouble(-2.8, 2.8)
        return score
    }

    private fun scoreHard(
        move: DominoMove,
        hand: List<DominoTile>,
        boardChain: List<ChainTile>,
        players: List<PlayerSeat>,
        seatIndex: Int,
        partnerId: Int,
        nextPlayer: PlayerSeat,
        leaderId: Int?,
        seenSuitCounts: IntArray,
        endgameThreat: Boolean,
    ): Double {
        val tile = move.tile
        val remaining = hand.minusSingle(tile)
        val remainingCounts = countSuitOccurrences(remaining)
        val (newLeft, newRight) = resultingEnds(boardChain, move)
        val bothSame = newLeft == newRight

        // Winning move immediately takes absolute priority
        if (remaining.isEmpty()) return 10_000.0

        var score = 0.0

        val partner = if (partnerId in players.indices) players[partnerId] else null
        val partnerAboutToWin = partner != null && partner.hand.size <= 2

        // 1. Shed heavy tiles aggressively (especially in endgame or when partner is close to finishing)
        val myPips = remaining.sumOf { it.pipSum }
        val pipWeight = when {
            partnerAboutToWin -> 2.6
            endgameThreat -> 2.8
            myPips >= 30 -> 2.0
            else -> 1.35
        }
        score += tile.pipSum * pipWeight

        // 2. Strategic Balak (Double) handling
        if (tile.isDouble) {
            val suitLeft = remainingCounts[tile.left]
            val unseenInSuit = (7 - seenSuitCounts[tile.left]).coerceAtLeast(0)
            score += 12.0 + tile.left * 2.2
            if (suitLeft >= 1) {
                score += 6.0
            } else if (unseenInSuit <= 1 && tile.left >= 4) {
                score += 18.0
            }
        } else {
            for (rem in remaining) {
                if (rem.isDouble && remainingCounts[rem.left] == 1 && tile.matches(rem.left)) {
                    val unseenOfDouble = (7 - seenSuitCounts[rem.left]).coerceAtLeast(0)
                    if (unseenOfDouble <= 2) {
                        score -= 10.0
                    }
                }
            }
        }

        // 3. Hand flexibility & suit control
        val distinctSuits = countDistinctSuits(remaining)
        score += distinctSuits * 5.8
        score += remainingCounts[newLeft] * 4.5
        score += remainingCounts[newRight] * 4.5

        if (remainingCounts[newLeft] == 0) score -= 7.5
        if (remainingCounts[newRight] == 0 && !bothSame) score -= 7.5

        // 4. Aggressive squeeze / "Kunci" against next player & enemy team
        if (newLeft in nextPlayer.missingSuits) score += 28.0
        if (newRight in nextPlayer.missingSuits) score += 28.0
        if (bothSame && newLeft in nextPlayer.missingSuits) score += 20.0

        // Team-cooperative play: strongly avoid closing off suits our teammate doesn't have
        if (partner != null) {
            val blockPenalty = if (partnerAboutToWin) 42.0 else 26.0
            if (newLeft in partner.missingSuits) score -= blockPenalty
            if (newRight in partner.missingSuits) score -= blockPenalty
            if (bothSame && newLeft in partner.missingSuits) score -= 22.0
        }

        // Bonus for steering toward suits other opponents lack
        for (p in players) {
            if (p.id == seatIndex || p.id == nextPlayer.id || p.id == partnerId) continue
            val weight = when {
                p.hand.size <= 2 -> 24.0
                p.id == leaderId -> 15.0
                else -> 10.0
            }
            if (newLeft in p.missingSuits) score += weight
            if (newRight in p.missingSuits) score += weight
        }

        // 5. Card counting: prefer leaving scarce/dead ends when we have low pips (force winning Buntu)
        val unseenLeft = (7 - seenSuitCounts[newLeft]).coerceAtLeast(0)
        val unseenRight = (7 - seenSuitCounts[newRight]).coerceAtLeast(0)
        if (myPips <= 12 && remaining.size <= 3) {
            if (unseenLeft == 0) score += 22.0
            if (unseenRight == 0) score += 22.0
            if (bothSame && unseenLeft == 0) score += 32.0
        } else {
            if (remainingCounts[newLeft] >= 2) score += (remainingCounts[newLeft] * 3.0) - unseenLeft * 0.8
            if (remainingCounts[newRight] >= 2) score += (remainingCounts[newRight] * 3.0) - unseenRight * 0.8
        }

        // 6. Control twin ends ("Pintu Kembar") only when holding strong majority
        if (bothSame) {
            val myCount = remainingCounts[newLeft]
            if (myCount >= 2) {
                score += 14.0 + myCount * 3.5
            } else if (myCount == 0 && unseenLeft >= 2) {
                score -= 16.0
            }
        }

        // 7. Opening move: choose our strongest suit (highest count + double backup)
        if (boardChain.isEmpty()) {
            val countsFull = countSuitOccurrences(hand)
            val suitStrength = countsFull[tile.left] + countsFull[tile.right]
            score += suitStrength * 5.0
            if (tile.isDouble && countsFull[tile.left] >= 3) score += 16.0
        }

        return score
    }

    private fun resultingEnds(boardChain: List<ChainTile>, move: DominoMove): Pair<Int, Int> {
        val tile = move.tile
        if (boardChain.isEmpty()) return tile.left to tile.right
        val currentLeft = boardChain.first().outerLeft
        val currentRight = boardChain.last().outerRight
        return when (move.side) {
            BoardSide.LEFT -> tile.otherSide(currentLeft) to currentRight
            BoardSide.RIGHT -> currentLeft to tile.otherSide(currentRight)
        }
    }

    private fun countSuitOccurrences(tiles: List<DominoTile>): IntArray {
        val counts = IntArray(7)
        for (t in tiles) {
            counts[t.left]++
            if (!t.isDouble) counts[t.right]++
        }
        return counts
    }

    private fun countDistinctSuits(tiles: List<DominoTile>): Int {
        var mask = 0
        for (t in tiles) {
            mask = mask or (1 shl t.left)
            mask = mask or (1 shl t.right)
        }
        return Integer.bitCount(mask)
    }

    private fun List<DominoTile>.minusSingle(target: DominoTile): List<DominoTile> {
        val out = ArrayList<DominoTile>(size - 1)
        var removed = false
        for (t in this) {
            if (!removed && t.key == target.key) {
                removed = true
            } else {
                out.add(t)
            }
        }
        return out
    }
}
