package com.example

import com.example.game.BoardLayoutEngine
import com.example.game.BoardSide
import com.example.game.ChainTile
import com.example.game.Difficulty
import com.example.game.DominoAiEngine
import com.example.game.DominoMove
import com.example.game.DominoScoringEngine
import com.example.game.DominoTile
import com.example.game.PlayerSeat
import com.example.game.RoundEndReason
import com.example.game.ScoringMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DominoEngineTest {

    @Test
    fun fullDoubleSixSet_has28UniqueTiles() {
        val deck = DominoTile.fullDoubleSixSet()
        assertEquals(28, deck.size)
        assertEquals(28, deck.map { it.key }.toSet().size)
        assertEquals(168, deck.sumOf { it.pipSum })
    }

    @Test
    fun chainPlacement_preservesMatchingPipInvariant() {
        var chain = emptyList<ChainTile>()
        var anchor = 0

        val step1 = DominoScoringEngine.placeTile(chain, DominoMove(DominoTile(6, 6), BoardSide.RIGHT), 0, 1)
        chain = step1.first; anchor += step1.second

        val step2 = DominoScoringEngine.placeTile(chain, DominoMove(DominoTile(2, 6), BoardSide.LEFT), 1, 2)
        chain = step2.first; anchor += step2.second

        val step3 = DominoScoringEngine.placeTile(chain, DominoMove(DominoTile(6, 4), BoardSide.RIGHT), 2, 3)
        chain = step3.first; anchor += step3.second

        assertEquals(2, chain.first().outerLeft)
        assertEquals(4, chain.last().outerRight)
        for (i in 0 until chain.lastIndex) {
            assertEquals(chain[i].outerRight, chain[i + 1].outerLeft)
        }
    }

    @Test
    fun domiRules_awardExactPointsForBiasaDobelCakiAndPalang() {
        val basePlayers = listOf(
            PlayerSeat(0, "Anda", true, null, hand = emptyList(), totalScore = 5),
            PlayerSeat(1, "Siti", false, null, hand = listOf(DominoTile(3, 5)), totalScore = 4),
            PlayerSeat(2, "Raka", false, null, hand = listOf(DominoTile(4, 6)), totalScore = 3),
            PlayerSeat(3, "Budi", false, null, hand = listOf(DominoTile(2, 2)), totalScore = 2),
        )

        // Domi Biasa (+1): non-double, unequal ends
        val biasa = DominoScoringEngine.computeRoundSummary(
            roundNumber = 1,
            players = basePlayers,
            reason = RoundEndReason.DOMINO_OUT,
            winnerId = 0,
            winningTile = DominoTile(2, 5),
            previousEndsEqual = false,
            scoringMode = ScoringMode.TARGET_POINTS,
            targetScore = 20,
        )
        assertEquals(1, biasa.playerSummaries.first { it.playerId == 0 }.roundPointsDelta)
        assertEquals(6, biasa.playerSummaries.first { it.playerId == 0 }.newTotalScore)
        assertEquals(com.example.game.WinOutcomeType.DOMI_BIASA, biasa.outcomeType)

        // Domi Dobel (+2): double, unequal ends
        val dobel = DominoScoringEngine.computeRoundSummary(
            roundNumber = 1,
            players = basePlayers,
            reason = RoundEndReason.DOMINO_OUT,
            winnerId = 0,
            winningTile = DominoTile(5, 5),
            previousEndsEqual = false,
            scoringMode = ScoringMode.TARGET_POINTS,
            targetScore = 20,
        )
        assertEquals(2, dobel.playerSummaries.first { it.playerId == 0 }.roundPointsDelta)
        assertEquals(com.example.game.WinOutcomeType.DOMI_DOBEL, dobel.outcomeType)

        // Domi Caki (+3): non-double, both ends equal
        val caki = DominoScoringEngine.computeRoundSummary(
            roundNumber = 1,
            players = basePlayers,
            reason = RoundEndReason.DOMINO_OUT,
            winnerId = 0,
            winningTile = DominoTile(3, 5),
            previousEndsEqual = true,
            scoringMode = ScoringMode.TARGET_POINTS,
            targetScore = 20,
        )
        assertEquals(3, caki.playerSummaries.first { it.playerId == 0 }.roundPointsDelta)
        assertEquals(com.example.game.WinOutcomeType.DOMI_CAKI, caki.outcomeType)

        // Palang (+4): double AND both ends equal
        val palang = DominoScoringEngine.computeRoundSummary(
            roundNumber = 1,
            players = basePlayers,
            reason = RoundEndReason.DOMINO_OUT,
            winnerId = 0,
            winningTile = DominoTile(5, 5),
            previousEndsEqual = true,
            scoringMode = ScoringMode.TARGET_POINTS,
            targetScore = 20,
        )
        assertEquals(4, palang.playerSummaries.first { it.playerId == 0 }.roundPointsDelta)
        assertEquals(9, palang.playerSummaries.first { it.playerId == 0 }.newTotalScore)
        assertEquals(com.example.game.WinOutcomeType.PALANG, palang.outcomeType)
        assertEquals(0, palang.playerSummaries.first { it.playerId == 1 }.roundPointsDelta)
    }

    @Test
    fun matiRules_handleWinLoseSingleLoseTieAndDrawCorrectly() {
        // 1. Mati & Menang (+2 for blocker)
        val winPlayers = listOf(
            PlayerSeat(0, "Anda", true, null, hand = listOf(DominoTile(1, 0)), totalScore = 18), // 1 (lowest, blocker)
            PlayerSeat(1, "Siti", false, null, hand = listOf(DominoTile(6, 6)), totalScore = 5), // 12
            PlayerSeat(2, "Raka", false, null, hand = listOf(DominoTile(3, 3)), totalScore = 5), // 6
            PlayerSeat(3, "Budi", false, null, hand = listOf(DominoTile(4, 1)), totalScore = 5), // 5
        )
        val matiMenang = DominoScoringEngine.computeRoundSummary(
            roundNumber = 3,
            players = winPlayers,
            reason = RoundEndReason.BLOCKED_LOWEST,
            winnerId = null,
            winningTile = null,
            previousEndsEqual = false,
            scoringMode = ScoringMode.TARGET_POINTS,
            targetScore = 0,
            blockerId = 0,
        )
        assertEquals(com.example.game.WinOutcomeType.MATI_MENANG, matiMenang.outcomeType)
        assertEquals(0, matiMenang.winnerId)
        assertEquals(2, matiMenang.playerSummaries.first { it.playerId == 0 }.roundPointsDelta)
        assertEquals(20, matiMenang.playerSummaries.first { it.playerId == 0 }.newTotalScore)
        assertFalse(matiMenang.isMatchFinished)
        assertEquals(null, matiMenang.matchWinnerId)

        // 2. Mati & Kalah (1 winner): blocker -5, single winner +5
        val loseSingle = DominoScoringEngine.computeRoundSummary(
            roundNumber = 3,
            players = winPlayers,
            reason = RoundEndReason.BLOCKED_LOWEST,
            winnerId = null,
            winningTile = null,
            previousEndsEqual = false,
            scoringMode = ScoringMode.TARGET_POINTS,
            targetScore = 20,
            blockerId = 1, // Siti has 12, loses to Anda (1)
        )
        assertEquals(com.example.game.WinOutcomeType.MATI_KALAH, loseSingle.outcomeType)
        assertEquals(0, loseSingle.winnerId)
        assertEquals(-5, loseSingle.playerSummaries.first { it.playerId == 1 }.roundPointsDelta)
        assertEquals(0, loseSingle.playerSummaries.first { it.playerId == 1 }.newTotalScore)
        assertEquals(5, loseSingle.playerSummaries.first { it.playerId == 0 }.roundPointsDelta)
        assertEquals(0, loseSingle.playerSummaries.first { it.playerId == 2 }.roundPointsDelta)

        // 3. Mati & Kalah (tied winners): blocker -5, each tied opponent +2
        val tieWinPlayers = listOf(
            PlayerSeat(0, "Anda", true, null, hand = listOf(DominoTile(2, 1)), totalScore = 10), // 3
            PlayerSeat(1, "Siti", false, null, hand = listOf(DominoTile(6, 6)), totalScore = 2), // 12 (blocker)
            PlayerSeat(2, "Raka", false, null, hand = listOf(DominoTile(3, 0)), totalScore = 5), // 3 (tied winner)
            PlayerSeat(3, "Budi", false, null, hand = listOf(DominoTile(4, 5)), totalScore = 5), // 9
        )
        val loseTie = DominoScoringEngine.computeRoundSummary(
            roundNumber = 4,
            players = tieWinPlayers,
            reason = RoundEndReason.BLOCKED_LOWEST,
            winnerId = null,
            winningTile = null,
            previousEndsEqual = false,
            scoringMode = ScoringMode.TARGET_POINTS,
            targetScore = 20,
            blockerId = 1,
        )
        assertEquals(com.example.game.WinOutcomeType.MATI_KALAH_SERI, loseTie.outcomeType)
        assertEquals(-5, loseTie.playerSummaries.first { it.playerId == 1 }.roundPointsDelta)
        assertEquals(-3, loseTie.playerSummaries.first { it.playerId == 1 }.newTotalScore)
        assertEquals(2, loseTie.playerSummaries.first { it.playerId == 0 }.roundPointsDelta)
        assertEquals(2, loseTie.playerSummaries.first { it.playerId == 2 }.roundPointsDelta)
        assertEquals(0, loseTie.playerSummaries.first { it.playerId == 3 }.roundPointsDelta)

        // 4. Seri (blocker tied for lowest): blocker -4
        val drawSummary = DominoScoringEngine.computeRoundSummary(
            roundNumber = 4,
            players = tieWinPlayers,
            reason = RoundEndReason.BLOCKED_LOWEST,
            winnerId = null,
            winningTile = null,
            previousEndsEqual = false,
            scoringMode = ScoringMode.TARGET_POINTS,
            targetScore = 20,
            blockerId = 0, // Anda (3) ties with Raka (3)
        )
        assertEquals(com.example.game.WinOutcomeType.MATI_SERI, drawSummary.outcomeType)
        assertEquals(-4, drawSummary.playerSummaries.first { it.playerId == 0 }.roundPointsDelta)
        assertEquals(0, drawSummary.playerSummaries.first { it.playerId == 2 }.roundPointsDelta)
    }

    @Test
    fun hardAi_steersOpenEndTowardNextPlayersMissingSuit() {
        val chain = listOf(ChainTile(DominoTile(3, 5), outerLeft = 3, outerRight = 5, placedOrder = 1, placedByPlayerId = 0))
        val players = listOf(
            PlayerSeat(0, "Anda", true, null, hand = listOf(DominoTile(6, 6))),
            PlayerSeat(
                id = 1,
                name = "Siti",
                isHuman = false,
                avatarRes = null,
                hand = listOf(DominoTile(3, 1), DominoTile(3, 4), DominoTile(1, 2), DominoTile(4, 2)),
            ),
            PlayerSeat(
                id = 2,
                name = "Raka",
                isHuman = false,
                avatarRes = null,
                hand = listOf(DominoTile(0, 0)),
                missingSuits = setOf(4),
            ),
            PlayerSeat(3, "Budi", false, null, hand = listOf(DominoTile(0, 6))),
        )
        val move = DominoAiEngine.chooseMove(
            seatIndex = 1,
            players = players,
            boardChain = chain,
            mustPlayDoubleSix = false,
            difficulty = Difficulty.HARD,
            scoringMode = ScoringMode.TARGET_POINTS,
        )
        assertNotNull(move)
        assertEquals("3-4", move!!.tile.key)
    }

    @Test
    fun serpentineLayout_fitsAll28TilesWithFiniteBounds() {
        var chain = emptyList<ChainTile>()
        var anchor = 0
        val seedMoves = listOf(
            DominoTile(6, 6) to BoardSide.RIGHT,
            DominoTile(6, 5) to BoardSide.RIGHT,
            DominoTile(5, 5) to BoardSide.RIGHT,
            DominoTile(5, 4) to BoardSide.RIGHT,
            DominoTile(4, 4) to BoardSide.RIGHT,
            DominoTile(4, 3) to BoardSide.RIGHT,
            DominoTile(3, 3) to BoardSide.RIGHT,
            DominoTile(3, 2) to BoardSide.RIGHT,
            DominoTile(2, 2) to BoardSide.RIGHT,
            DominoTile(2, 1) to BoardSide.RIGHT,
            DominoTile(6, 4) to BoardSide.LEFT,
            DominoTile(4, 2) to BoardSide.LEFT,
            DominoTile(2, 0) to BoardSide.LEFT,
            DominoTile(0, 0) to BoardSide.LEFT,
            DominoTile(0, 3) to BoardSide.LEFT,
            DominoTile(3, 1) to BoardSide.LEFT,
            DominoTile(1, 1) to BoardSide.LEFT,
            DominoTile(1, 6) to BoardSide.LEFT,
            DominoTile(6, 2) to BoardSide.LEFT,
        )
        seedMoves.forEachIndexed { i, (tile, side) ->
            val (next, shift) = DominoScoringEngine.placeTile(chain, DominoMove(tile, side), i % 4, i + 1)
            chain = next
            anchor += shift
        }
        val layout = BoardLayoutEngine.layout(chain, anchor)
        assertNotNull(layout)
        assertEquals(seedMoves.size, layout!!.tiles.size)
        assertTrue(layout.contentWidth.isFinite() && layout.contentWidth > 0f)
        assertTrue(layout.contentHeight.isFinite() && layout.contentHeight > 0f)
    }

    @Test
    fun boardLayout_keepsBalakVerticalOnHorizontalRowAndCenteredAfterTurn() {
        var chain = emptyList<ChainTile>()
        var anchor = 0
        val moves = listOf(
            DominoTile(6, 6) to BoardSide.RIGHT,
            DominoTile(6, 3) to BoardSide.RIGHT,
            DominoTile(3, 5) to BoardSide.RIGHT,
            DominoTile(5, 5) to BoardSide.RIGHT,
            DominoTile(5, 1) to BoardSide.RIGHT,
        )
        moves.forEachIndexed { i, (tile, side) ->
            val (next, shift) = DominoScoringEngine.placeTile(chain, DominoMove(tile, side), i % 4, i + 1)
            chain = next
            anchor += shift
        }
        val layout = BoardLayoutEngine.layout(chain, anchor)!!
        val sixSix = layout.tiles.first { it.tile == DominoTile(6, 6) }
        val turnTile = layout.tiles.first { it.tile == DominoTile(3, 5) }
        val fiveFive = layout.tiles.first { it.tile == DominoTile(5, 5) }
        val nextTile = layout.tiles.first { it.tile == DominoTile(5, 1) }

        assertTrue(sixSix.isVertical)
        assertTrue(turnTile.isVertical)
        assertEquals(turnTile.centerX, fiveFive.centerX, 0.01f)
        assertTrue(fiveFive.top >= turnTile.bottom)
        assertTrue(nextTile.right <= fiveFive.left)
    }

    @Test
    fun team2v2Scoring_appliesFixedPointDomiAndMatiRules() {
        val domiPlayers = listOf(
            PlayerSeat(0, "Anda", true, null, hand = emptyList(), totalScore = 4),
            PlayerSeat(1, "Siti", false, null, hand = listOf(DominoTile(4, 5)), totalScore = 2),
            PlayerSeat(2, "Raka", false, null, hand = listOf(DominoTile(6, 6)), totalScore = 4),
            PlayerSeat(3, "Budi", false, null, hand = listOf(DominoTile(3, 6)), totalScore = 2),
        )
        val palangTeam = DominoScoringEngine.computeRoundSummary(
            roundNumber = 2,
            players = domiPlayers,
            reason = RoundEndReason.DOMINO_OUT,
            winnerId = 0,
            winningTile = DominoTile(2, 2),
            previousEndsEqual = true,
            scoringMode = ScoringMode.TARGET_POINTS,
            targetScore = 20,
            gameFormat = com.example.game.GameFormat.TEAM_2V2,
            currentTeamScores = mapOf(0 to 4, 1 to 2),
        )
        assertEquals(4, palangTeam.teamSummaries.first { it.isHumanTeam }.roundPointsDelta)
        assertEquals(8, palangTeam.teamSummaries.first { it.isHumanTeam }.newTeamScore)
        assertEquals(0, palangTeam.teamSummaries.first { !it.isHumanTeam }.roundPointsDelta)

        // Team 2v2 Mati & Kalah: Team 0 (blocker Raka) has 12 pips, Team 1 has 9 pips
        val matiLosePlayers = listOf(
            PlayerSeat(0, "Anda", true, null, hand = listOf(DominoTile(2, 1)), totalScore = 8), // 3
            PlayerSeat(1, "Siti", false, null, hand = listOf(DominoTile(4, 0)), totalScore = 2), // 4
            PlayerSeat(2, "Raka", false, null, hand = listOf(DominoTile(4, 5)), totalScore = 8), // 9 -> Team 0 = 12
            PlayerSeat(3, "Budi", false, null, hand = listOf(DominoTile(3, 2)), totalScore = 2), // 5 -> Team 1 = 9
        )
        val matiLoseTeam = DominoScoringEngine.computeRoundSummary(
            roundNumber = 3,
            players = matiLosePlayers,
            reason = RoundEndReason.BLOCKED_LOWEST,
            winnerId = null,
            winningTile = null,
            previousEndsEqual = false,
            scoringMode = ScoringMode.TARGET_POINTS,
            targetScore = 20,
            gameFormat = com.example.game.GameFormat.TEAM_2V2,
            currentTeamScores = mapOf(0 to 8, 1 to 2),
            blockerId = 2,
        )
        assertEquals(-5, matiLoseTeam.teamSummaries.first { it.isHumanTeam }.roundPointsDelta)
        assertEquals(3, matiLoseTeam.teamSummaries.first { it.isHumanTeam }.newTeamScore)
        assertEquals(5, matiLoseTeam.teamSummaries.first { !it.isHumanTeam }.roundPointsDelta)
        assertEquals(7, matiLoseTeam.teamSummaries.first { !it.isHumanTeam }.newTeamScore)
    }

    @Test
    fun team2v2Ai_avoidsBlockingPartnerMissingSuit() {
        val chain = listOf(ChainTile(DominoTile(3, 5), outerLeft = 3, outerRight = 5, placedOrder = 1, placedByPlayerId = 1))
        val players = listOf(
            PlayerSeat(0, "Anda", true, null, hand = listOf(DominoTile(6, 6)), missingSuits = setOf(4)),
            PlayerSeat(1, "Siti", false, null, hand = listOf(DominoTile(0, 6))),
            PlayerSeat(
                id = 2,
                name = "Raka",
                isHuman = false,
                avatarRes = null,
                hand = listOf(DominoTile(3, 4), DominoTile(3, 1), DominoTile(1, 2), DominoTile(4, 2)),
            ),
            PlayerSeat(3, "Budi", false, null, hand = listOf(DominoTile(0, 5))),
        )
        val move = DominoAiEngine.chooseMove(
            seatIndex = 2,
            players = players,
            boardChain = chain,
            mustPlayDoubleSix = false,
            difficulty = Difficulty.HARD,
            scoringMode = ScoringMode.TARGET_POINTS,
            gameFormat = com.example.game.GameFormat.TEAM_2V2,
        )
        assertNotNull(move)
        assertEquals("1-3", move!!.tile.key)
    }
}
