package com.example.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DominoPreferencesRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.random.Random

enum class HapticCue { PLAY, PASS, WIN, ERROR }

data class GameUiState(
    val currentScreen: AppScreen = AppScreen.HOME,
    val preferences: UserPreferences = UserPreferences(),
    val stats: SavedStats = SavedStats(),
    val players: List<PlayerSeat> = DominoRoster.initialPlayers(),
    val boardChain: List<ChainTile> = emptyList(),
    val anchorIndex: Int = 0,
    val lastPlacedOrder: Int = 0,
    val currentTurnPlayerId: Int = 0,
    val roundNumber: Int = 1,
    val previousRoundWinnerId: Int? = null,
    val mustPlayDoubleSix: Boolean = true,
    val consecutivePasses: Int = 0,
    val selectedTile: DominoTile? = null,
    val selectedTileSides: List<BoardSide> = emptyList(),
    val isRoundOver: Boolean = false,
    val revealOpponents: Boolean = false,
    val showRoundResultDialog: Boolean = false,
    val roundSummary: RoundSummary? = null,
    val roundHistory: List<RoundRecord> = emptyList(),
    val matchBestPlayerRoundPoints: Int = 0,
    val handSortMode: HandSortMode = HandSortMode.HIGHEST_FIRST,
    val statusMessage: String = "",
    val hasActiveMatch: Boolean = false,
    val activeGameFormat: GameFormat = GameFormat.SOLO,
    val activeDifficulty: Difficulty = Difficulty.MEDIUM,
    val activeScoringMode: ScoringMode = ScoringMode.TARGET_POINTS,
    val activeTargetScore: Int = 0,
    val teamScores: Map<Int, Int> = mapOf(
        DominoTeams.HUMAN_TEAM_ID to 0,
        DominoTeams.OPPONENT_TEAM_ID to 0,
    ),
    val showScoreboardDialog: Boolean = false,
    val showRulesDialog: Boolean = false,
    val showExitConfirmDialog: Boolean = false,
    val hapticEventId: Long = 0L,
    val hapticCue: HapticCue = HapticCue.PLAY,
    val isAiThinking: Boolean = false,
) {
    val isTeamMode: Boolean get() = activeGameFormat == GameFormat.TEAM_2V2
    val humanTeamScore: Int get() = teamScores[DominoTeams.HUMAN_TEAM_ID] ?: 0
    val opponentTeamScore: Int get() = teamScores[DominoTeams.OPPONENT_TEAM_ID] ?: 0
    val humanSeat: PlayerSeat get() = players.first()
    val isHumanTurn: Boolean get() = !isRoundOver && currentTurnPlayerId == 0 && hasActiveMatch
    val leftOpenEnd: Int? get() = boardChain.firstOrNull()?.outerLeft
    val rightOpenEnd: Int? get() = boardChain.lastOrNull()?.outerRight
    val humanLegalMoves: List<DominoMove>
        get() = if (isHumanTurn) {
            DominoScoringEngine.legalMovesForHand(
                hand = humanSeat.hand,
                boardChain = boardChain,
                mustPlayDoubleSix = mustPlayDoubleSix,
            )
        } else {
            emptyList()
        }
    val humanMustPass: Boolean
        get() = isHumanTurn && humanLegalMoves.isEmpty()
}

class DominoGameViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = DominoPreferencesRepository(application.applicationContext)
    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var aiJob: Job? = null
    private var placedCounter = 0

    init {
        DominoSoundPlayer.init(application.applicationContext)
        viewModelScope.launch {
            repo.preferencesFlow.collect { prefs ->
                _uiState.update { it.copy(preferences = prefs) }
            }
        }
        viewModelScope.launch {
            repo.statsFlow.collect { stats ->
                _uiState.update { it.copy(stats = stats) }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        DominoSoundPlayer.shutdown()
    }

    // --- Preferences & Navigation ---

    fun setGameFormat(format: GameFormat) {
        viewModelScope.launch { repo.updateGameFormat(format) }
    }

    fun setDifficulty(difficulty: Difficulty) {
        viewModelScope.launch { repo.updateDifficulty(difficulty) }
    }

    fun setScoringMode(mode: ScoringMode) {
        viewModelScope.launch { repo.updateScoringMode(mode) }
    }

    fun setTargetScore(target: Int) {
        viewModelScope.launch { repo.updateTargetScore(target) }
    }

    fun toggleSound() {
        val next = !_uiState.value.preferences.soundEnabled
        viewModelScope.launch { repo.updateSoundEnabled(next) }
    }

    fun toggleHaptics() {
        val next = !_uiState.value.preferences.hapticsEnabled
        viewModelScope.launch { repo.updateHapticsEnabled(next) }
    }

    fun openStats() {
        _uiState.update { it.copy(currentScreen = AppScreen.STATS) }
    }

    fun openOnline() {
        aiJob?.cancel()
        _uiState.update {
            it.copy(
                currentScreen = AppScreen.ONLINE,
                showExitConfirmDialog = false,
                showScoreboardDialog = false,
                showRulesDialog = false,
                showRoundResultDialog = false,
            )
        }
    }

    fun returnHome() {
        aiJob?.cancel()
        _uiState.update {
            it.copy(
                currentScreen = AppScreen.HOME,
                showExitConfirmDialog = false,
                showScoreboardDialog = false,
                showRulesDialog = false,
                showRoundResultDialog = false,
            )
        }
    }

    fun resumeActiveMatch() {
        val s = _uiState.value
        if (!s.hasActiveMatch) return
        _uiState.update { it.copy(currentScreen = AppScreen.GAME) }
        if (!s.isRoundOver && s.currentTurnPlayerId != 0) {
            scheduleAiTurnIfNeeded()
        }
    }

    fun setShowScoreboard(show: Boolean) {
        _uiState.update { it.copy(showScoreboardDialog = show) }
    }

    fun setShowRules(show: Boolean) {
        _uiState.update { it.copy(showRulesDialog = show) }
    }

    fun setShowExitConfirm(show: Boolean) {
        _uiState.update { it.copy(showExitConfirmDialog = show) }
    }

    fun resetAllStats() {
        viewModelScope.launch { repo.resetStats() }
    }

    fun toggleSortHand() {
        _uiState.update { s ->
            val nextMode = if (s.handSortMode == HandSortMode.HIGHEST_FIRST) {
                HandSortMode.SUIT_GROUPED
            } else {
                HandSortMode.HIGHEST_FIRST
            }
            val updatedPlayers = s.players.map { seat ->
                seat.copy(hand = DominoScoringEngine.sortHand(seat.hand, nextMode))
            }
            s.copy(
                handSortMode = nextMode,
                players = updatedPlayers,
                statusMessage = if (nextMode == HandSortMode.HIGHEST_FIRST) {
                    "Kartu diurutkan: Titik tertinggi"
                } else {
                    "Kartu diurutkan: Kelompok angka"
                },
            )
        }
    }

    // --- Match & Round Lifecycle ---

    fun startNewMatch() {
        val prefs = _uiState.value.preferences
        aiJob?.cancel()
        placedCounter = 0

        val freshPlayers = DominoRoster.initialPlayers()
        _uiState.update {
            it.copy(
                currentScreen = AppScreen.GAME,
                players = freshPlayers,
                boardChain = emptyList(),
                anchorIndex = 0,
                lastPlacedOrder = 0,
                roundNumber = 1,
                previousRoundWinnerId = null,
                roundHistory = emptyList(),
                matchBestPlayerRoundPoints = 0,
                roundSummary = null,
                isRoundOver = false,
                revealOpponents = false,
                showRoundResultDialog = false,
                selectedTile = null,
                selectedTileSides = emptyList(),
                hasActiveMatch = true,
                activeGameFormat = prefs.gameFormat,
                activeDifficulty = prefs.difficulty,
                activeScoringMode = prefs.scoringMode,
                activeTargetScore = prefs.targetScore,
                teamScores = mapOf(
                    DominoTeams.HUMAN_TEAM_ID to 0,
                    DominoTeams.OPPONENT_TEAM_ID to 0,
                ),
                showScoreboardDialog = false,
                showExitConfirmDialog = false,
                showRulesDialog = false,
            )
        }
        dealRound(roundNumber = 1, previousWinnerId = null)
    }

    fun startNextRound() {
        val s = _uiState.value
        val summary = s.roundSummary ?: return
        if (summary.isMatchFinished) {
            startNewMatch()
            return
        }
        aiJob?.cancel()
        val nextRoundNum = s.roundNumber + 1
        dealRound(roundNumber = nextRoundNum, previousWinnerId = summary.winnerId)
    }

    private fun dealRound(roundNumber: Int, previousWinnerId: Int?) {
        val s = _uiState.value
        val deck = DominoTile.fullDoubleSixSet().shuffled()
        val dealtPlayers = s.players.mapIndexed { idx, seat ->
            val rawHand = deck.subList(idx * 7, (idx + 1) * 7)
            val hand = DominoScoringEngine.sortHand(rawHand, s.handSortMode)
            seat.copy(
                hand = hand,
                missingSuits = emptySet(),
                speechBubble = null,
            )
        }

        val (starterId, mustDoubleSix) = DominoScoringEngine.findStartingPlayer(
            players = dealtPlayers,
            roundNumber = roundNumber,
            previousRoundWinnerId = previousWinnerId,
        )
        placedCounter = 0

        val starterName = dealtPlayers[starterId].name
        val status = when {
            starterId == 0 && mustDoubleSix -> "Ronde $roundNumber • Giliran Anda mulai dengan Balak 6|6"
            starterId == 0 -> "Ronde $roundNumber • Giliran Anda membuka meja"
            mustDoubleSix -> "Ronde $roundNumber • $starterName memegang Balak 6|6"
            else -> "Ronde $roundNumber • $starterName membuka meja"
        }

        _uiState.update {
            it.copy(
                players = dealtPlayers,
                boardChain = emptyList(),
                anchorIndex = 0,
                lastPlacedOrder = 0,
                currentTurnPlayerId = starterId,
                roundNumber = roundNumber,
                mustPlayDoubleSix = mustDoubleSix,
                consecutivePasses = 0,
                selectedTile = null,
                selectedTileSides = emptyList(),
                isRoundOver = false,
                revealOpponents = false,
                showRoundResultDialog = false,
                roundSummary = null,
                statusMessage = status,
                isAiThinking = false,
            )
        }

        if (s.preferences.soundEnabled) {
            DominoSoundPlayer.playDealShuffle()
        }

        if (starterId != 0) {
            scheduleAiTurnIfNeeded()
        }
    }

    // --- Human Interaction ---

    fun onHumanTapTile(tile: DominoTile) {
        val s = _uiState.value
        if (!s.isHumanTurn) return

        val sides = DominoScoringEngine.canPlayTile(
            tile = tile,
            boardChain = s.boardChain,
            mustPlayDoubleSix = s.mustPlayDoubleSix,
        )
        if (sides.isEmpty()) {
            emitHaptic(HapticCue.ERROR)
            return
        }

        // If user taps the already selected tile again, deselect it
        if (s.selectedTile?.key == tile.key) {
            _uiState.update { it.copy(selectedTile = null, selectedTileSides = emptyList()) }
            return
        }

        if (sides.size == 1) {
            executeMove(seatIndex = 0, move = DominoMove(tile, sides.first()))
        } else {
            // Fits both ends with different values -> ask Left or Right (or tap board end marker)
            _uiState.update {
                it.copy(
                    selectedTile = tile,
                    selectedTileSides = sides,
                    statusMessage = "Pilih ujung: Kiri (${s.leftOpenEnd}) atau Kanan (${s.rightOpenEnd})",
                )
            }
        }
    }

    fun onHumanChooseSide(side: BoardSide) {
        val s = _uiState.value
        val selected = s.selectedTile ?: return
        if (!s.isHumanTurn || side !in s.selectedTileSides) return
        executeMove(seatIndex = 0, move = DominoMove(selected, side))
    }

    fun cancelSelection() {
        _uiState.update {
            it.copy(
                selectedTile = null,
                selectedTileSides = emptyList(),
                statusMessage = if (it.isHumanTurn) "Giliran Anda" else it.statusMessage,
            )
        }
    }

    fun onHumanPass() {
        val s = _uiState.value
        if (!s.isHumanTurn || !s.humanMustPass) return
        executePass(seatIndex = 0)
    }

    // --- Core Move & Pass Execution ---

    private fun executeMove(seatIndex: Int, move: DominoMove) {
        val s = _uiState.value
        if (s.isRoundOver || s.currentTurnPlayerId != seatIndex) return

        val prevEndsEqual = s.boardChain.isNotEmpty() &&
            s.boardChain.first().outerLeft == s.boardChain.last().outerRight

        placedCounter += 1
        val (updatedChain, anchorShift) = DominoScoringEngine.placeTile(
            boardChain = s.boardChain,
            move = move,
            playerId = seatIndex,
            placedOrder = placedCounter,
        )
        val newAnchor = s.anchorIndex + anchorShift

        val now = System.currentTimeMillis()
        val actingPlayer = s.players[seatIndex]
        val newHand = actingPlayer.hand.filterNot { it.key == move.tile.key }

        val tileTag = "[${move.tile.left}|${move.tile.right}]"
        val bubbleText = when {
            newHand.isEmpty() -> "Menang!"
            move.tile.isDouble -> "Balak ${move.tile.left}"
            else -> tileTag
        }

        val updatedPlayers = s.players.mapIndexed { idx, seat ->
            if (idx == seatIndex) {
                seat.copy(
                    hand = newHand,
                    speechBubble = bubbleText,
                    speechTimestamp = now,
                )
            } else {
                // Keep other seats' recent cues visible longer so players can trace moves
                seat.copy(speechBubble = if (now - seat.speechTimestamp > 4000L) null else seat.speechBubble)
            }
        }

        if (s.preferences.soundEnabled) {
            DominoSoundPlayer.playClack()
        }
        if (seatIndex == 0) emitHaptic(HapticCue.PLAY)

        // Check DOMINO OUT win condition
        if (newHand.isEmpty()) {
            _uiState.update {
                it.copy(
                    players = updatedPlayers,
                    boardChain = updatedChain,
                    anchorIndex = newAnchor,
                    lastPlacedOrder = placedCounter,
                    mustPlayDoubleSix = false,
                    consecutivePasses = 0,
                    selectedTile = null,
                    selectedTileSides = emptyList(),
                    isAiThinking = false,
                )
            }
            finishRound(
                reason = RoundEndReason.DOMINO_OUT,
                winnerId = seatIndex,
                winningTile = move.tile,
                previousEndsEqual = prevEndsEqual,
                blockerId = null,
            )
            return
        }

        val nextSeatId = (seatIndex + 1) % s.players.size
        val nextName = updatedPlayers[nextSeatId].name
        val moveDesc = "${actingPlayer.name} menaruh [${move.tile.left}|${move.tile.right}]"
        val turnDesc = if (nextSeatId == 0) "$moveDesc • Giliran Anda" else "$moveDesc • Giliran $nextName"

        _uiState.update {
            it.copy(
                players = updatedPlayers,
                boardChain = updatedChain,
                anchorIndex = newAnchor,
                lastPlacedOrder = placedCounter,
                currentTurnPlayerId = nextSeatId,
                mustPlayDoubleSix = false,
                consecutivePasses = 0,
                selectedTile = null,
                selectedTileSides = emptyList(),
                statusMessage = turnDesc,
                isAiThinking = nextSeatId != 0,
            )
        }

        if (nextSeatId != 0) {
            scheduleAiTurnIfNeeded()
        }
    }

    private fun executePass(seatIndex: Int) {
        val s = _uiState.value
        if (s.isRoundOver || s.currentTurnPlayerId != seatIndex) return

        val now = System.currentTimeMillis()
        val actingPlayer = s.players[seatIndex]
        val openSuits = buildSet {
            s.leftOpenEnd?.let { add(it) }
            s.rightOpenEnd?.let { add(it) }
        }

        val updatedPlayers = s.players.mapIndexed { idx, seat ->
            if (idx == seatIndex) {
                seat.copy(
                    missingSuits = seat.missingSuits + openSuits,
                    speechBubble = "Lewat!",
                    speechTimestamp = now,
                )
            } else {
                seat.copy(speechBubble = if (now - seat.speechTimestamp > 4000L) null else seat.speechBubble)
            }
        }

        if (s.preferences.soundEnabled) {
            DominoSoundPlayer.playPassKnock(seatIndex)
        }
        if (seatIndex == 0) emitHaptic(HapticCue.PASS)

        val newPassCount = s.consecutivePasses + 1
        if (newPassCount >= s.players.size) {
            _uiState.update {
                it.copy(
                    players = updatedPlayers,
                    consecutivePasses = newPassCount,
                    selectedTile = null,
                    selectedTileSides = emptyList(),
                    statusMessage = "Buntu! Menghitung sisa titik otomatis...",
                    isAiThinking = false,
                )
            }
            val blockerId = s.boardChain.maxByOrNull { it.placedOrder }?.placedByPlayerId
            finishRound(
                reason = RoundEndReason.BLOCKED_LOWEST,
                winnerId = null,
                winningTile = null,
                previousEndsEqual = false,
                blockerId = blockerId,
            )
            return
        }

        val nextSeatId = (seatIndex + 1) % s.players.size
        val nextName = updatedPlayers[nextSeatId].name
        val status = if (nextSeatId == 0) {
            "${actingPlayer.name} lewat • Giliran Anda"
        } else {
            "${actingPlayer.name} lewat • Giliran $nextName"
        }

        _uiState.update {
            it.copy(
                players = updatedPlayers,
                currentTurnPlayerId = nextSeatId,
                consecutivePasses = newPassCount,
                selectedTile = null,
                selectedTileSides = emptyList(),
                statusMessage = status,
                isAiThinking = nextSeatId != 0,
            )
        }

        if (nextSeatId != 0) {
            scheduleAiTurnIfNeeded()
        }
    }

    private fun finishRound(
        reason: RoundEndReason,
        winnerId: Int?,
        winningTile: DominoTile?,
        previousEndsEqual: Boolean,
        blockerId: Int?,
    ) {
        val s = _uiState.value
        val summary = DominoScoringEngine.computeRoundSummary(
            roundNumber = s.roundNumber,
            players = s.players,
            reason = reason,
            winnerId = winnerId,
            winningTile = winningTile,
            previousEndsEqual = previousEndsEqual,
            scoringMode = s.activeScoringMode,
            targetScore = s.activeTargetScore,
            gameFormat = s.activeGameFormat,
            currentTeamScores = s.teamScores,
            blockerId = blockerId,
        )

        val updatedPlayers = s.players.map { seat ->
            val pSum = summary.playerSummaries.first { it.playerId == seat.id }
            val didWinRound = if (s.isTeamMode) {
                summary.winningTeamId == DominoTeams.teamIdForSeat(seat.id)
            } else {
                summary.winnerId == seat.id
            }
            seat.copy(
                totalScore = pSum.newTotalScore,
                roundWins = seat.roundWins + if (didWinRound) 1 else 0,
            )
        }

        val updatedTeamScores = if (s.isTeamMode && summary.teamSummaries.isNotEmpty()) {
            summary.teamSummaries.associate { it.teamId to it.newTeamScore }
        } else {
            s.teamScores
        }

        val record = RoundRecord(
            roundNumber = summary.roundNumber,
            winnerName = summary.winnerName,
            reason = summary.reason,
            deltasByPlayerId = summary.playerSummaries.associate { it.playerId to it.roundPointsDelta },
            gameFormat = s.activeGameFormat,
            teamDeltasByTeamId = if (s.isTeamMode) {
                summary.teamSummaries.associate { it.teamId to it.roundPointsDelta }
            } else {
                emptyMap()
            },
            outcomeLabel = summary.outcomeType?.label.orEmpty(),
        )

        val humanDelta = if (s.isTeamMode) {
            summary.teamSummaries.firstOrNull { it.isHumanTeam }?.roundPointsDelta ?: 0
        } else {
            summary.playerSummaries.first { it.isHuman }.roundPointsDelta
        }
        val bestRoundPts = maxOf(s.matchBestPlayerRoundPoints, humanDelta.coerceAtLeast(0))

        val isHumanRoundWin = if (s.isTeamMode) {
            summary.winningTeamId == DominoTeams.HUMAN_TEAM_ID
        } else {
            summary.winnerId == 0
        }
        val isHumanMatchWin = if (s.isTeamMode) {
            summary.matchWinnerTeamId == DominoTeams.HUMAN_TEAM_ID
        } else {
            summary.matchWinnerId == 0
        }

        if (s.preferences.soundEnabled) {
            if (reason == RoundEndReason.DOMINO_OUT && summary.winnerId != null) {
                DominoSoundPlayer.speakMenang(summary.winnerId)
            }
            if (isHumanRoundWin) DominoSoundPlayer.playWinChime()
            else DominoSoundPlayer.playSoftLose()
        }
        emitHaptic(if (isHumanRoundWin) HapticCue.WIN else HapticCue.PLAY)

        viewModelScope.launch {
            repo.recordRoundWin(
                points = if (humanDelta > 0) humanDelta else 0,
                isPlayerWin = isHumanRoundWin,
            )
            if (summary.isMatchFinished) {
                val matchRecord = MatchRecord(
                    id = UUID.randomUUID().toString(),
                    timestampMillis = System.currentTimeMillis(),
                    difficulty = s.activeDifficulty,
                    scoringMode = s.activeScoringMode,
                    targetScore = s.activeTargetScore,
                    winnerName = summary.matchWinnerName.orEmpty(),
                    isPlayerWin = isHumanMatchWin,
                    playerScore = if (s.isTeamMode) {
                        updatedTeamScores[DominoTeams.HUMAN_TEAM_ID] ?: 0
                    } else {
                        updatedPlayers.first().totalScore
                    },
                    roundsPlayed = summary.roundNumber,
                    bestRoundPoints = bestRoundPts,
                    gameFormat = s.activeGameFormat,
                )
                repo.recordCompletedMatch(matchRecord)
            }
        }

        val currentRound = summary.roundNumber
        _uiState.update {
            it.copy(
                players = updatedPlayers,
                teamScores = updatedTeamScores,
                roundSummary = summary,
                roundHistory = it.roundHistory + record,
                matchBestPlayerRoundPoints = bestRoundPts,
                previousRoundWinnerId = summary.winnerId ?: it.previousRoundWinnerId,
                isRoundOver = true,
                revealOpponents = true,
                showRoundResultDialog = false,
                hasActiveMatch = !summary.isMatchFinished,
                statusMessage = when {
                    s.isTeamMode && summary.winningTeamId != null ->
                        "${DominoTeams.teamName(summary.winningTeamId)} menang ronde ${summary.roundNumber}!"
                    summary.winnerName != null -> "${summary.winnerName} menang ronde ${summary.roundNumber}!"
                    else -> "Ronde ${summary.roundNumber} berakhir seri!"
                },
            )
        }
        viewModelScope.launch {
            delay(1350L)
            _uiState.update { cur ->
                if (cur.isRoundOver && cur.roundNumber == currentRound && cur.currentScreen == AppScreen.GAME) {
                    cur.copy(showRoundResultDialog = true)
                } else {
                    cur
                }
            }
        }
    }

    // --- AI Scheduling ---

    private fun scheduleAiTurnIfNeeded() {
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            val s = _uiState.value
            if (s.isRoundOver || s.currentTurnPlayerId == 0) return@launch

            _uiState.update { it.copy(isAiThinking = true) }
            val thinkMs = when (s.activeDifficulty) {
                Difficulty.EASY -> Random.nextLong(1400L, 1800L)
                Difficulty.MEDIUM -> Random.nextLong(1550L, 1950L)
                Difficulty.HARD -> Random.nextLong(1700L, 2150L)
            }
            delay(thinkMs)

            val fresh = _uiState.value
            if (fresh.isRoundOver || fresh.currentTurnPlayerId == 0 || fresh.currentScreen != AppScreen.GAME) {
                _uiState.update { it.copy(isAiThinking = false) }
                return@launch
            }

            val seatIdx = fresh.currentTurnPlayerId
            val chosen = DominoAiEngine.chooseMove(
                seatIndex = seatIdx,
                players = fresh.players,
                boardChain = fresh.boardChain,
                mustPlayDoubleSix = fresh.mustPlayDoubleSix,
                difficulty = fresh.activeDifficulty,
                scoringMode = fresh.activeScoringMode,
                gameFormat = fresh.activeGameFormat,
            )

            if (chosen == null) {
                executePass(seatIdx)
            } else {
                executeMove(seatIdx, chosen)
            }
        }
    }

    private fun emitHaptic(cue: HapticCue) {
        if (!_uiState.value.preferences.hapticsEnabled) return
        _uiState.update { it.copy(hapticCue = cue, hapticEventId = it.hapticEventId + 1L) }
    }
}
