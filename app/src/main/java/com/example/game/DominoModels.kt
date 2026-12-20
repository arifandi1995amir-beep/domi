package com.example.game

import androidx.annotation.DrawableRes
import com.example.R

data class DominoTile(
    val left: Int,
    val right: Int,
) {
    init {
        require(left in 0..6 && right in 0..6) { "Nilai titik domino harus 0..6" }
    }

    val isDouble: Boolean get() = left == right
    val pipSum: Int get() = left + right
    val key: String
        get() = if (left <= right) "$left-$right" else "$right-$left"

    fun matches(value: Int): Boolean = left == value || right == value

    fun otherSide(value: Int): Int = if (left == value) right else left

    companion object {
        fun fullDoubleSixSet(): List<DominoTile> {
            val tiles = ArrayList<DominoTile>(28)
            for (i in 0..6) {
                for (j in i..6) {
                    tiles.add(DominoTile(i, j))
                }
            }
            return tiles
        }
    }
}

enum class BoardSide { LEFT, RIGHT }

data class ChainTile(
    val tile: DominoTile,
    val outerLeft: Int,
    val outerRight: Int,
    val placedOrder: Int,
    val placedByPlayerId: Int,
)

data class DominoMove(
    val tile: DominoTile,
    val side: BoardSide,
)

enum class Difficulty(
    val label: String,
    val subtitle: String,
) {
    EASY("Santai", "Cocok untuk pemanasan & belajar membaca kartu"),
    MEDIUM("Menantang", "Cermat membuang balak & mengingat kartu lewat"),
    HARD("Master", "Hitung kartu penuh & strategi mengunci giliran"),
}

enum class ScoringMode(
    val label: String,
    val shortLabel: String,
    val description: String,
) {
    TARGET_POINTS(
        label = "Poin Gaple",
        shortLabel = "Target",
        description = "Domi Biasa +1 • Dobel +2 • Caki +3 • Palang +4 • Mati +2 / -5 (+5 atau +2 lawan) • Seri -4.",
    ),
    PENALTY_LIMIT(
        label = "Poin Gaple",
        shortLabel = "Target",
        description = "Domi Biasa +1 • Dobel +2 • Caki +3 • Palang +4 • Mati +2 / -5 (+5 atau +2 lawan) • Seri -4.",
    ),
}

enum class WinOutcomeType(
    val label: String,
    val pointsTag: String,
) {
    DOMI_BIASA("Domi Biasa", "+1"),
    DOMI_DOBEL("Domi Dobel", "+2"),
    DOMI_CAKI("Domi Caki", "+3"),
    PALANG("Palang", "+4"),
    MATI_MENANG("Mati & Menang", "+2"),
    MATI_KALAH("Mati & Kalah", "-5 / +5"),
    MATI_KALAH_SERI("Mati & Kalah (Pemenang Seri)", "-5 / +2"),
    MATI_SERI("Seri", "-4"),
}

enum class GameFormat(
    val label: String,
    val shortLabel: String,
    val description: String,
) {
    SOLO(
        label = "Solo (1 vs 3)",
        shortLabel = "Solo",
        description = "Masing-masing pemain bersaing mengumpulkan poin sendiri.",
    ),
    TEAM_2V2(
        label = "Berteman (2 vs 2)",
        shortLabel = "Tim 2v2",
        description = "Anda & Raka (seberang) setim melawan Siti & Budi. Poin dihitung per tim otomatis.",
    ),
}

enum class HandSortMode {
    HIGHEST_FIRST,
    SUIT_GROUPED,
}

enum class RoundEndReason(val label: String) {
    DOMINO_OUT("Menang!"),
    BLOCKED_LOWEST("Buntu — Titik Terendah"),
    BLOCKED_TIE("Buntu — Seri"),
}

enum class AppScreen {
    HOME,
    GAME,
    STATS,
    ONLINE,
}

data class PlayerSeat(
    val id: Int,
    val name: String,
    val isHuman: Boolean,
    @param:DrawableRes val avatarRes: Int?,
    val hand: List<DominoTile> = emptyList(),
    val totalScore: Int = 0,
    val roundWins: Int = 0,
    val missingSuits: Set<Int> = emptySet(),
    val speechBubble: String? = null,
    val speechTimestamp: Long = 0L,
) {
    val handPipSum: Int get() = hand.sumOf { it.pipSum }
}

data class PlayerRoundSummary(
    val playerId: Int,
    val playerName: String,
    val isHuman: Boolean,
    val remainingTiles: List<DominoTile>,
    val remainingPips: Int,
    val basePoints: Int,
    val balakBonus: Int,
    val doubleCloseBonus: Int,
    val roundPointsDelta: Int,
    val newTotalScore: Int,
    val outcomeBadge: String? = null,
    val isBlocker: Boolean = false,
)

data class RoundRecord(
    val roundNumber: Int,
    val winnerName: String?,
    val reason: RoundEndReason,
    val deltasByPlayerId: Map<Int, Int>,
    val gameFormat: GameFormat = GameFormat.SOLO,
    val teamDeltasByTeamId: Map<Int, Int> = emptyMap(),
    val outcomeLabel: String = "",
)

data class TeamRoundSummary(
    val teamId: Int,
    val teamName: String,
    val isHumanTeam: Boolean,
    val memberIds: List<Int>,
    val memberSummaries: List<PlayerRoundSummary>,
    val totalRemainingPips: Int,
    val roundPointsDelta: Int,
    val balakBonus: Int,
    val doubleCloseBonus: Int,
    val newTeamScore: Int,
    val outcomeBadge: String? = null,
    val isBlockerTeam: Boolean = false,
)

data class RoundSummary(
    val roundNumber: Int,
    val winnerId: Int?,
    val winnerName: String?,
    val reason: RoundEndReason,
    val winningTile: DominoTile?,
    val scoringMode: ScoringMode,
    val targetScore: Int,
    val playerSummaries: List<PlayerRoundSummary>,
    val isMatchFinished: Boolean,
    val matchWinnerId: Int?,
    val matchWinnerName: String?,
    val gameFormat: GameFormat = GameFormat.SOLO,
    val winningTeamId: Int? = null,
    val matchWinnerTeamId: Int? = null,
    val teamSummaries: List<TeamRoundSummary> = emptyList(),
    val outcomeType: WinOutcomeType? = null,
    val blockerId: Int? = null,
    val blockerTeamId: Int? = null,
    val outcomeDetailLabel: String = "",
)

data class MatchStanding(
    val playerId: Int,
    val name: String,
    val isHuman: Boolean,
    val totalScore: Int,
    val roundWins: Int,
)

data class MatchRecord(
    val id: String,
    val timestampMillis: Long,
    val difficulty: Difficulty,
    val scoringMode: ScoringMode,
    val targetScore: Int,
    val winnerName: String,
    val isPlayerWin: Boolean,
    val playerScore: Int,
    val roundsPlayed: Int,
    val bestRoundPoints: Int,
    val gameFormat: GameFormat = GameFormat.SOLO,
)

data class SavedStats(
    val matchesPlayed: Int = 0,
    val matchesWon: Int = 0,
    val roundsWon: Int = 0,
    val bestRoundPoints: Int = 0,
    val recentMatches: List<MatchRecord> = emptyList(),
)

data class UserPreferences(
    val gameFormat: GameFormat = GameFormat.SOLO,
    val difficulty: Difficulty = Difficulty.MEDIUM,
    val scoringMode: ScoringMode = ScoringMode.TARGET_POINTS,
    val targetScore: Int = 0,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
)

object DominoTeams {
    const val HUMAN_TEAM_ID = 0
    const val OPPONENT_TEAM_ID = 1

    fun teamIdForSeat(seatId: Int): Int = seatId % 2

    fun partnerSeatId(seatId: Int): Int = (seatId + 2) % 4

    fun teamName(teamId: Int): String = if (teamId == HUMAN_TEAM_ID) "Tim Anda" else "Tim Lawan"
}

object DominoRoster {
    fun initialPlayers(): List<PlayerSeat> = listOf(
        PlayerSeat(
            id = 0,
            name = "Anda",
            isHuman = true,
            avatarRes = null,
        ),
        PlayerSeat(
            id = 1,
            name = "Siti",
            isHuman = false,
            avatarRes = R.drawable.img_avatar_siti,
        ),
        PlayerSeat(
            id = 2,
            name = "Raka",
            isHuman = false,
            avatarRes = R.drawable.img_avatar_raka,
        ),
        PlayerSeat(
            id = 3,
            name = "Budi",
            isHuman = false,
            avatarRes = R.drawable.img_avatar_budi,
        ),
    )
}
