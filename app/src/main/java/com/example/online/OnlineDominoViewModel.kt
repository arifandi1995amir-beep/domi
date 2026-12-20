package com.example.online

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.BoardSide
import com.example.game.Difficulty
import com.example.game.DominoAiEngine
import com.example.game.DominoMove
import com.example.game.DominoScoringEngine
import com.example.game.DominoSoundPlayer
import com.example.game.DominoTeams
import com.example.game.DominoTile
import com.example.game.GameFormat
import com.example.game.GameUiState
import com.example.game.HandSortMode
import com.example.game.PlayerSeat
import com.example.game.ScoringMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OnlineLobbyUiState(
    val myRooms: List<OnlineRoom> = emptyList(),
    val activeRoom: OnlineRoom? = null,
    val selectedFormat: GameFormat = GameFormat.SOLO,
    val joinCodeInput: String = "",
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val sortMode: HandSortMode = HandSortMode.HIGHEST_FIRST,
    val selectedTile: DominoTile? = null,
    val pendingSideChoices: List<BoardSide> = emptyList(),
    val showRoundResultDialog: Boolean = false,
    val showScoreboardDialog: Boolean = false,
    val showRulesDialog: Boolean = false,
    val showExitConfirmDialog: Boolean = false,
    val soundEnabled: Boolean = true,
    val speechTimestamp: Long = 0L,
    val showLeaderboard: Boolean = false,
    val selectedLeaderboardTab: LeaderboardTab = LeaderboardTab.DAILY_WINS,
    val leaderboardEntries: List<OnlineLeaderboardEntry> = emptyList(),
    val isLeaderboardLoading: Boolean = false,
    val leaderboardError: String? = null,
) {
    fun asGameUiState(myUid: String): GameUiState? = activeRoom?.toGameUiState(
        myUid = myUid,
        sortMode = sortMode,
        selectedTile = selectedTile,
        pendingSideChoices = pendingSideChoices,
        showRoundResultDialog = showRoundResultDialog,
        showScoreboardDialog = showScoreboardDialog,
        showRulesDialog = showRulesDialog,
        showExitConfirmDialog = showExitConfirmDialog,
        soundEnabled = soundEnabled,
        speechTimestamp = speechTimestamp,
    )
}

class OnlineDominoViewModel(
    private val repository: OnlineDominoRepository,
    private val leaderboardRepository: OnlineLeaderboardRepository,
    val currentUserId: String,
    initialUserName: String,
    initialPlayerCode: String,
    initialSoundEnabled: Boolean = true,
) : ViewModel() {

    var currentUserName: String = initialUserName.trim().ifBlank { "Pemain" }.take(20)
        private set

    var currentPlayerCode: String = initialPlayerCode.trim()
        private set

    private val leaderboardName: String
        get() {
            val shortCode = currentPlayerCode.removePrefix("DG-").take(6)
            return if (shortCode.isNotBlank()) {
                "${currentUserName.take(15)} #$shortCode".take(24)
            } else {
                currentUserName.take(24)
            }
        }

    fun updateIdentity(nickname: String, playerCode: String) {
        currentUserName = nickname.trim().ifBlank { "Pemain" }.take(20)
        currentPlayerCode = playerCode.trim()
    }

    private val _uiState = MutableStateFlow(OnlineLobbyUiState(soundEnabled = initialSoundEnabled))
    val uiState: StateFlow<OnlineLobbyUiState> = _uiState.asStateFlow()

    private var roomObserverJob: Job? = null
    private var botTurnJob: Job? = null
    private var roundDialogJob: Job? = null
    private var leaderboardObserverJob: Job? = null
    private val recordedRoundKeys = mutableSetOf<String>()
    private var lastObservedOrder: Int = -1
    private var lastObservedActionKey: String = ""
    private var lastObservedStatus: OnlineRoomStatus? = null
    private var lastObservedRound: Int = -1

    init {
        observeMyRooms()
    }

    private fun observeMyRooms() {
        viewModelScope.launch {
            repository.observeMyRooms(currentUserId)
                .catch { e ->
                    if (e is CancellationException) throw e
                    _uiState.update {
                        it.copy(errorMessage = "Gagal memuat daftar ruang online.")
                    }
                }
                .collect { rooms ->
                    _uiState.update { it.copy(myRooms = rooms) }
                }
        }
    }

    fun setSelectedFormat(format: GameFormat) {
        _uiState.update { it.copy(selectedFormat = format, errorMessage = null) }
    }

    fun updateJoinCode(raw: String) {
        val cleaned = raw.uppercase().filter { it.isLetterOrDigit() }.take(6)
        _uiState.update { it.copy(joinCodeInput = cleaned, errorMessage = null) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    fun createRoom() {
        if (_uiState.value.isBusy) return
        val format = _uiState.value.selectedFormat
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, infoMessage = null) }
            repository.createRoom(currentUserId, currentUserName, format)
                .onSuccess { room ->
                    _uiState.update { it.copy(isBusy = false, infoMessage = "Ruang ${room.roomCode} siap!") }
                    attachToRoom(room.roomCode)
                }
                .onFailure {
                    _uiState.update {
                        it.copy(isBusy = false, errorMessage = "Gagal membuat ruang. Periksa koneksi internet Anda.")
                    }
                }
        }
    }

    fun joinRoom(codeOverride: String? = null) {
        if (_uiState.value.isBusy) return
        val code = OnlineDominoRepository.normalizeCode(codeOverride ?: _uiState.value.joinCodeInput)
        if (code.length != 6) {
            _uiState.update { it.copy(errorMessage = "Masukkan 6 karakter kode ruang.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, infoMessage = null) }
            repository.joinRoom(code, currentUserId, currentUserName)
                .onSuccess { room ->
                    _uiState.update { it.copy(isBusy = false, joinCodeInput = "") }
                    attachToRoom(room.roomCode)
                }
                .onFailure { e ->
                    val msg = e.message?.takeIf { it.startsWith("Ruang ") || it.startsWith("Permainan ") || it.startsWith("Kode ") }
                        ?: "Gagal bergabung ke ruang. Pastikan kode benar dan koneksi stabil."
                    _uiState.update {
                        it.copy(isBusy = false, errorMessage = msg)
                    }
                }
        }
    }

    fun openExistingRoom(roomCode: String) {
        attachToRoom(roomCode)
    }

    fun leaveActiveRoom() {
        val room = _uiState.value.activeRoom ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, showExitConfirmDialog = false) }
            val result = repository.leaveOrDeleteRoom(room.roomCode, currentUserId)
            detachFromRoom()
            _uiState.update {
                it.copy(
                    isBusy = false,
                    errorMessage = if (result.isFailure) "Gagal keluar dari ruang." else null,
                )
            }
        }
    }

    fun closeRoomViewKeepMembership() {
        detachFromRoom()
    }

    fun startOrNextRound() {
        val room = _uiState.value.activeRoom ?: return
        if (!room.isHost(currentUserId) || _uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, showRoundResultDialog = false) }
            repository.startOrNextRound(room.roomCode, currentUserId)
                .onFailure {
                    _uiState.update { it.copy(errorMessage = "Gagal memulai ronde. Silakan coba lagi.") }
                }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun onLocalTapTile(tile: DominoTile) {
        val room = _uiState.value.activeRoom ?: return
        if (room.parsedStatus != OnlineRoomStatus.PLAYING) return
        val mySeat = room.seatOf(currentUserId)
        if (mySeat < 0 || room.currentTurnSeat != mySeat) return

        val chain = room.decodedChain()
        val sides = DominoScoringEngine.canPlayTile(tile, chain, room.mustPlayDoubleSix)
        if (sides.isEmpty()) return

        if (sides.size == 1) {
            submitMove(mySeat, DominoMove(tile, sides.first()))
        } else {
            _uiState.update { it.copy(selectedTile = tile, pendingSideChoices = sides) }
        }
    }

    fun onLocalChooseSide(side: BoardSide) {
        val room = _uiState.value.activeRoom ?: return
        val tile = _uiState.value.selectedTile ?: return
        val mySeat = room.seatOf(currentUserId)
        if (mySeat < 0 || room.currentTurnSeat != mySeat) return
        submitMove(mySeat, DominoMove(tile, side))
    }

    fun cancelSelection() {
        _uiState.update { it.copy(selectedTile = null, pendingSideChoices = emptyList()) }
    }

    fun onLocalPass() {
        val room = _uiState.value.activeRoom ?: return
        if (room.parsedStatus != OnlineRoomStatus.PLAYING) return
        val mySeat = room.seatOf(currentUserId)
        if (mySeat < 0 || room.currentTurnSeat != mySeat) return
        val chain = room.decodedChain()
        val legal = DominoScoringEngine.legalMovesForHand(room.handForSeat(mySeat), chain, room.mustPlayDoubleSix)
        if (legal.isNotEmpty()) return
        viewModelScope.launch {
            repository.submitPass(room.roomCode, mySeat)
                .onFailure {
                    _uiState.update { it.copy(errorMessage = "Gagal mengirim lewat. Silakan coba lagi.") }
                }
        }
    }

    private fun submitMove(seat: Int, move: DominoMove) {
        val room = _uiState.value.activeRoom ?: return
        _uiState.update { it.copy(selectedTile = null, pendingSideChoices = emptyList()) }
        viewModelScope.launch {
            repository.submitMove(room.roomCode, seat, move)
                .onFailure {
                    _uiState.update { it.copy(errorMessage = "Gagal menaruh kartu. Silakan coba lagi.") }
                }
        }
    }

    fun toggleSortHand() {
        _uiState.update {
            val next = if (it.sortMode == HandSortMode.HIGHEST_FIRST) HandSortMode.SUIT_GROUPED else HandSortMode.HIGHEST_FIRST
            it.copy(sortMode = next)
        }
    }

    fun toggleSound() {
        _uiState.update { it.copy(soundEnabled = !it.soundEnabled) }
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

    fun openLeaderboard(initialTab: LeaderboardTab = _uiState.value.selectedLeaderboardTab) {
        _uiState.update {
            it.copy(
                showLeaderboard = true,
                selectedLeaderboardTab = initialTab,
                leaderboardError = null,
            )
        }
        observeLeaderboard(initialTab)
    }

    fun closeLeaderboard() {
        leaderboardObserverJob?.cancel()
        leaderboardObserverJob = null
        _uiState.update { it.copy(showLeaderboard = false, leaderboardError = null) }
    }

    fun selectLeaderboardTab(tab: LeaderboardTab) {
        _uiState.update { it.copy(selectedLeaderboardTab = tab, leaderboardError = null) }
        observeLeaderboard(tab)
    }

    private fun observeLeaderboard(tab: LeaderboardTab) {
        leaderboardObserverJob?.cancel()
        _uiState.update { it.copy(isLeaderboardLoading = true, leaderboardError = null) }
        leaderboardObserverJob = viewModelScope.launch {
            leaderboardRepository.observeLeaderboard(tab)
                .catch { e ->
                    if (e is CancellationException) throw e
                    _uiState.update {
                        it.copy(
                            isLeaderboardLoading = false,
                            leaderboardError = "Gagal memuat peringkat online.",
                        )
                    }
                }
                .collect { entries ->
                    _uiState.update {
                        it.copy(
                            leaderboardEntries = entries,
                            isLeaderboardLoading = false,
                        )
                    }
                }
        }
    }

    private fun attachToRoom(roomCode: String) {
        detachFromRoom()
        roomObserverJob = viewModelScope.launch {
            repository.observeRoom(roomCode)
                .catch { e ->
                    if (e is CancellationException) throw e
                    _uiState.update {
                        it.copy(errorMessage = "Koneksi ruang terputus.", activeRoom = null)
                    }
                }
                .collect { room ->
                    if (room == null) {
                        detachFromRoom()
                        _uiState.update {
                            it.copy(infoMessage = "Ruang telah ditutup oleh pembuat ruang.")
                        }
                        return@collect
                    }
                    handleRoomUpdate(room)
                }
        }
    }

    private fun detachFromRoom() {
        roomObserverJob?.cancel()
        roomObserverJob = null
        botTurnJob?.cancel()
        botTurnJob = null
        roundDialogJob?.cancel()
        roundDialogJob = null
        lastObservedOrder = -1
        lastObservedActionKey = ""
        lastObservedStatus = null
        lastObservedRound = -1
        _uiState.update {
            it.copy(
                activeRoom = null,
                selectedTile = null,
                pendingSideChoices = emptyList(),
                showRoundResultDialog = false,
                showScoreboardDialog = false,
                showExitConfirmDialog = false,
            )
        }
    }

    private fun handleRoomUpdate(room: OnlineRoom) {
        val prevOrder = lastObservedOrder
        val prevStatus = lastObservedStatus
        val prevRound = lastObservedRound
        val actionKey = "${room.roundNumber}:${room.lastPlacedOrder}:${room.consecutivePasses}:${room.lastActionSeat}:${room.lastActionType}"
        val isFirstSnapshot = prevStatus == null
        val soundOn = _uiState.value.soundEnabled
        val mySeat = room.seatOf(currentUserId).takeIf { it >= 0 } ?: 0

        if (!isFirstSnapshot && actionKey != lastObservedActionKey && soundOn) {
            when (room.lastActionType) {
                "ROUND_START" -> DominoSoundPlayer.playDealShuffle()
                "PLAY" -> if (room.lastPlacedOrder > prevOrder) DominoSoundPlayer.playClack()
                "PASS" -> DominoSoundPlayer.playPassKnock((room.lastActionSeat - mySeat + 4) % 4)
                "WIN" -> {
                    DominoSoundPlayer.playClack()
                    DominoSoundPlayer.speakMenang((room.lastActionSeat - mySeat + 4) % 4)
                }
            }
        }

        if (room.parsedStatus == OnlineRoomStatus.ROUND_OVER && prevStatus != OnlineRoomStatus.ROUND_OVER) {
            recordRoundResultIfNeeded(room, mySeat)
            roundDialogJob?.cancel()
            roundDialogJob = viewModelScope.launch {
                val delayMs = if (isFirstSnapshot) 0L else 1350L
                if (delayMs > 0L) delay(delayMs)
                if (soundOn && !isFirstSnapshot) {
                    val iWon = room.roundWinnerSeat == mySeat
                    if (iWon) DominoSoundPlayer.playWinChime() else DominoSoundPlayer.playSoftLose()
                }
                _uiState.update { it.copy(showRoundResultDialog = true) }
            }
        } else if (room.parsedStatus == OnlineRoomStatus.PLAYING && prevRound != room.roundNumber) {
            roundDialogJob?.cancel()
            _uiState.update { it.copy(showRoundResultDialog = false, selectedTile = null, pendingSideChoices = emptyList()) }
        }

        val actionChanged = actionKey != lastObservedActionKey
        lastObservedOrder = room.lastPlacedOrder
        lastObservedActionKey = actionKey
        lastObservedStatus = room.parsedStatus
        lastObservedRound = room.roundNumber

        _uiState.update {
            it.copy(
                activeRoom = room,
                speechTimestamp = if (actionChanged) System.currentTimeMillis() else it.speechTimestamp,
            )
        }

        maybeScheduleHostBotTurn(room)
    }

    private fun maybeScheduleHostBotTurn(room: OnlineRoom) {
        botTurnJob?.cancel()
        if (room.parsedStatus != OnlineRoomStatus.PLAYING) return
        if (!room.isHost(currentUserId)) return
        val activeSeat = room.currentTurnSeat
        if (activeSeat !in 0..3) return
        if (!room.seatIsBot.getOrElse(activeSeat) { false }) return

        val snapshotOrder = room.lastPlacedOrder
        val snapshotPasses = room.consecutivePasses
        val snapshotRound = room.roundNumber

        botTurnJob = viewModelScope.launch {
            delay(1450L)
            val latest = _uiState.value.activeRoom ?: return@launch
            if (latest.parsedStatus != OnlineRoomStatus.PLAYING ||
                latest.roundNumber != snapshotRound ||
                latest.currentTurnSeat != activeSeat ||
                latest.lastPlacedOrder != snapshotOrder ||
                latest.consecutivePasses != snapshotPasses
            ) {
                return@launch
            }
            val chain = latest.decodedChain()
            val hand = latest.handForSeat(activeSeat)
            val legal = DominoScoringEngine.legalMovesForHand(hand, chain, latest.mustPlayDoubleSix)
            if (legal.isEmpty()) {
                repository.submitPass(latest.roomCode, activeSeat)
            } else {
                val seatModels = List(4) { seat ->
                    PlayerSeat(
                        id = seat,
                        name = latest.seatNames.getOrElse(seat) { OnlineDominoCodec.botNameForSeat(seat) },
                        isHuman = !latest.seatIsBot.getOrElse(seat) { false },
                        avatarRes = null,
                        hand = latest.handForSeat(seat),
                        totalScore = latest.seatScores.getOrElse(seat) { 0 },
                        roundWins = latest.seatRoundWins.getOrElse(seat) { 0 },
                    )
                }
                val chosen = DominoAiEngine.chooseMove(
                    seatIndex = activeSeat,
                    players = seatModels,
                    boardChain = chain,
                    mustPlayDoubleSix = latest.mustPlayDoubleSix,
                    difficulty = Difficulty.MEDIUM,
                    scoringMode = ScoringMode.TARGET_POINTS,
                    gameFormat = latest.parsedFormat,
                )
                if (chosen != null) {
                    repository.submitMove(latest.roomCode, activeSeat, chosen)
                } else {
                    repository.submitPass(latest.roomCode, activeSeat)
                }
            }
        }
    }

    private fun recordRoundResultIfNeeded(room: OnlineRoom, mySeat: Int) {
        if (room.roundNumber <= 0 || room.seatOf(currentUserId) < 0) return
        val roundKey = "${room.roomCode}_${room.roundNumber}"
        if (!recordedRoundKeys.add(roundKey)) return

        val outcome = if (room.parsedFormat == GameFormat.TEAM_2V2) {
            val winningTeam = room.roundWinnerSeat.takeIf { it in 0..3 }?.let(DominoTeams::teamIdForSeat)
            val myTeam = DominoTeams.teamIdForSeat(mySeat)
            when {
                winningTeam == null -> OnlineRoundOutcome.DRAW
                winningTeam == myTeam -> OnlineRoundOutcome.WIN
                else -> OnlineRoundOutcome.LOSS
            }
        } else {
            when {
                room.roundWinnerSeat !in 0..3 -> OnlineRoundOutcome.DRAW
                room.roundWinnerSeat == mySeat -> OnlineRoundOutcome.WIN
                else -> OnlineRoundOutcome.LOSS
            }
        }

        viewModelScope.launch {
            leaderboardRepository.recordOnlineRoundResult(
                uid = currentUserId,
                displayName = leaderboardName,
                roomCode = room.roomCode,
                roundNumber = room.roundNumber,
                outcome = outcome,
            )
        }
    }

    override fun onCleared() {
        leaderboardObserverJob?.cancel()
        detachFromRoom()
        super.onCleared()
    }
}
