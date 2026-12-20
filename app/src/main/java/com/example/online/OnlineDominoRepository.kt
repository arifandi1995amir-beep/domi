package com.example.online

import android.content.Context
import com.example.R
import com.example.game.DominoMove
import com.example.game.DominoScoringEngine
import com.example.game.DominoTeams
import com.example.game.DominoTile
import com.example.game.GameFormat
import com.example.game.HandSortMode
import com.example.game.PlayerSeat
import com.example.game.RoundEndReason
import com.example.game.ScoringMode
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class OnlineDominoRepository(context: Context) {

    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id),
    )

    private val rooms = db.collection(COLLECTION_ROOMS)

    fun observeMyRooms(uid: String): Flow<List<OnlineRoom>> {
        return rooms
            .whereArrayContains("memberUids", uid)
            .limit(20)
            .snapshots()
            .map { snapshot ->
                snapshot.documents
                    .mapNotNull(OnlineDominoCodec::fromSnapshot)
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
            }
            .catch { cause ->
                if (cause is CancellationException) throw cause
                val wrapped = handleFirestoreError(cause, OperationType.LIST, COLLECTION_ROOMS)
                emit(emptyList())
                throw wrapped
            }
    }

    fun observeRoom(roomCode: String): Flow<OnlineRoom?> {
        val code = normalizeCode(roomCode)
        return rooms.document(code)
            .snapshots()
            .map { snapshot -> OnlineDominoCodec.fromSnapshot(snapshot) }
            .catch { cause ->
                if (cause is CancellationException) throw cause
                throw handleFirestoreError(cause, OperationType.GET, "$COLLECTION_ROOMS/$code")
            }
    }

    suspend fun createRoom(
        hostUid: String,
        hostName: String,
        gameFormat: GameFormat,
    ): Result<OnlineRoom> {
        val safeName = hostName.trim().ifBlank { "Pemain" }.take(20)
        repeat(5) {
            val code = OnlineDominoCodec.generateRoomCode()
            val ref = rooms.document(code)
            val payload = hashMapOf<String, Any>(
                "roomCode" to code,
                "hostUid" to hostUid,
                "gameFormat" to gameFormat.name,
                "status" to OnlineRoomStatus.WAITING.name,
                "memberUids" to listOf(hostUid),
                "seatUids" to listOf(hostUid, "", "", ""),
                "seatNames" to listOf(safeName, "", "", ""),
                "seatIsBot" to listOf(false, false, false, false),
                "seatScores" to listOf(0, 0, 0, 0),
                "seatRoundWins" to listOf(0, 0, 0, 0),
                "teamScores" to listOf(0, 0),
                "roundNumber" to 0,
                "currentTurnSeat" to 0,
                "anchorIndex" to 0,
                "lastPlacedOrder" to 0,
                "mustPlayDoubleSix" to true,
                "consecutivePasses" to 0,
                "previousRoundWinnerSeat" to -1,
                "boardChain" to emptyList<String>(),
                "hand0" to emptyList<String>(),
                "hand1" to emptyList<String>(),
                "hand2" to emptyList<String>(),
                "hand3" to emptyList<String>(),
                "lastActionText" to "Menunggu teman bergabung...",
                "lastActionSeat" to -1,
                "lastActionType" to "NONE",
                "lastTileKey" to "",
                "roundOutcomeLabel" to "",
                "roundOutcomeType" to "",
                "roundWinnerSeat" to -1,
                "roundBlockerSeat" to -1,
                "roundDeltas" to listOf(0, 0, 0, 0),
                "roundTeamDeltas" to listOf(0, 0),
                "roundBadges" to listOf("", "", "", ""),
                "roundHistory" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            try {
                val created = db.runTransaction { tx ->
                    val existing = tx.get(ref)
                    if (existing.exists()) {
                        false
                    } else {
                        tx.set(ref, payload)
                        true
                    }
                }.await()
                if (created) {
                    val doc = ref.get().await()
                    val room = OnlineDominoCodec.fromSnapshot(doc)
                    if (room != null) return Result.success(room)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                return Result.failure(handleFirestoreError(e, OperationType.CREATE, "$COLLECTION_ROOMS/$code"))
            }
        }
        return Result.failure(IllegalStateException("Tidak dapat membuat kode ruang unik. Silakan coba lagi."))
    }

    suspend fun joinRoom(
        roomCode: String,
        uid: String,
        displayName: String,
    ): Result<OnlineRoom> {
        val code = normalizeCode(roomCode)
        if (!CODE_REGEX.matches(code)) {
            return Result.failure(IllegalArgumentException("Kode ruang harus 6 huruf atau angka."))
        }
        val ref = rooms.document(code)
        val safeName = displayName.trim().ifBlank { "Pemain" }.take(20)
        return try {
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                val room = OnlineDominoCodec.fromSnapshot(snap)
                    ?: throw IllegalStateException("Ruang $code tidak ditemukan.")
                if (uid in room.memberUids) {
                    return@runTransaction
                }
                if (room.parsedStatus != OnlineRoomStatus.WAITING) {
                    throw IllegalStateException("Permainan di ruang $code sudah dimulai.")
                }
                val emptySeat = room.seatUids.indexOfFirst { it.isBlank() }
                if (emptySeat !in 0..3 || room.memberUids.size >= 4) {
                    throw IllegalStateException("Ruang $code sudah penuh (4/4 pemain).")
                }
                val newMembers = room.memberUids + uid
                val newSeatUids = room.seatUids.toMutableList().apply { this[emptySeat] = uid }
                val newSeatNames = room.seatNames.toMutableList().apply { this[emptySeat] = safeName }
                val newSeatIsBot = room.seatIsBot.toMutableList().apply { this[emptySeat] = false }
                tx.update(
                    ref,
                    mapOf(
                        "memberUids" to newMembers,
                        "seatUids" to newSeatUids,
                        "seatNames" to newSeatNames,
                        "seatIsBot" to newSeatIsBot,
                        "lastActionText" to "$safeName bergabung ke meja",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            val updated = OnlineDominoCodec.fromSnapshot(ref.get().await())
                ?: throw IllegalStateException("Gagal memuat ruang $code.")
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, "$COLLECTION_ROOMS/$code"))
        }
    }

    suspend fun leaveOrDeleteRoom(roomCode: String, uid: String): Result<Unit> {
        val code = normalizeCode(roomCode)
        val ref = rooms.document(code)
        return try {
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                val room = OnlineDominoCodec.fromSnapshot(snap) ?: return@runTransaction
                if (room.hostUid == uid) {
                    tx.delete(ref)
                } else {
                    val idx = room.seatUids.indexOf(uid)
                    if (idx in 0..3) {
                        val name = room.seatNames.getOrElse(idx) { "Pemain" }.ifBlank { "Pemain" }
                        val newMembers = room.memberUids.filter { it != uid }
                        val newSeatUids = room.seatUids.toMutableList().apply { this[idx] = "" }
                        val newSeatNames = room.seatNames.toMutableList().apply { this[idx] = "" }
                        val newSeatIsBot = room.seatIsBot.toMutableList().apply { this[idx] = false }
                        tx.update(
                            ref,
                            mapOf(
                                "memberUids" to newMembers,
                                "seatUids" to newSeatUids,
                                "seatNames" to newSeatNames,
                                "seatIsBot" to newSeatIsBot,
                                "lastActionText" to "$name meninggalkan meja",
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        )
                    }
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.DELETE, "$COLLECTION_ROOMS/$code"))
        }
    }

    suspend fun startOrNextRound(roomCode: String, hostUid: String): Result<Unit> {
        val code = normalizeCode(roomCode)
        val ref = rooms.document(code)
        return try {
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                val room = OnlineDominoCodec.fromSnapshot(snap)
                    ?: throw IllegalStateException("Ruang tidak ditemukan.")
                if (room.hostUid != hostUid) {
                    throw IllegalStateException("Hanya pembuat ruang yang dapat memulai ronde.")
                }
                if (room.parsedStatus == OnlineRoomStatus.PLAYING) {
                    return@runTransaction
                }

                val filledNames = room.seatNames.toMutableList()
                val filledIsBot = room.seatIsBot.toMutableList()
                for (i in 0..3) {
                    if (room.seatUids[i].isBlank()) {
                        filledIsBot[i] = true
                        if (filledNames[i].isBlank()) {
                            filledNames[i] = "${OnlineDominoCodec.botNameForSeat(i)} (Komputer)"
                        }
                    } else {
                        filledIsBot[i] = false
                    }
                }

                val nextRound = room.roundNumber + 1
                val deck = DominoTile.fullDoubleSixSet().shuffled()
                val dealtHands = List(4) { seat ->
                    DominoScoringEngine.sortHand(
                        deck.subList(seat * 7, (seat + 1) * 7),
                        HandSortMode.HIGHEST_FIRST,
                    )
                }
                val tempPlayers = List(4) { seat ->
                    PlayerSeat(
                        id = seat,
                        name = filledNames[seat],
                        isHuman = !filledIsBot[seat],
                        avatarRes = null,
                        hand = dealtHands[seat],
                    )
                }
                val prevWinner = room.previousRoundWinnerSeat.takeIf { it in 0..3 }
                val (startSeat, mustDoubleSix) = DominoScoringEngine.findStartingPlayer(
                    players = tempPlayers,
                    roundNumber = nextRound,
                    previousRoundWinnerId = prevWinner,
                )

                val starterName = filledNames[startSeat]
                val actionText = if (mustDoubleSix) {
                    "Ronde $nextRound • $starterName membuka [6|6]"
                } else {
                    "Ronde $nextRound dimulai • Giliran $starterName"
                }

                tx.update(
                    ref,
                    mapOf(
                        "status" to OnlineRoomStatus.PLAYING.name,
                        "seatNames" to filledNames,
                        "seatIsBot" to filledIsBot,
                        "roundNumber" to nextRound,
                        "currentTurnSeat" to startSeat,
                        "anchorIndex" to 0,
                        "lastPlacedOrder" to 0,
                        "mustPlayDoubleSix" to mustDoubleSix,
                        "consecutivePasses" to 0,
                        "boardChain" to emptyList<String>(),
                        "hand0" to dealtHands[0].map(OnlineDominoCodec::encodeTile),
                        "hand1" to dealtHands[1].map(OnlineDominoCodec::encodeTile),
                        "hand2" to dealtHands[2].map(OnlineDominoCodec::encodeTile),
                        "hand3" to dealtHands[3].map(OnlineDominoCodec::encodeTile),
                        "lastActionText" to actionText.take(100),
                        "lastActionSeat" to -1,
                        "lastActionType" to "ROUND_START",
                        "lastTileKey" to "",
                        "roundOutcomeLabel" to "",
                        "roundOutcomeType" to "",
                        "roundWinnerSeat" to -1,
                        "roundBlockerSeat" to -1,
                        "roundDeltas" to listOf(0, 0, 0, 0),
                        "roundTeamDeltas" to listOf(0, 0),
                        "roundBadges" to listOf("", "", "", ""),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, "$COLLECTION_ROOMS/$code"))
        }
    }

    suspend fun submitMove(
        roomCode: String,
        actorSeat: Int,
        move: DominoMove,
    ): Result<Unit> {
        val code = normalizeCode(roomCode)
        val ref = rooms.document(code)
        return try {
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                val room = OnlineDominoCodec.fromSnapshot(snap) ?: return@runTransaction
                if (room.parsedStatus != OnlineRoomStatus.PLAYING || room.currentTurnSeat != actorSeat) {
                    return@runTransaction
                }

                val hand = room.handForSeat(actorSeat).toMutableList()
                val removeIdx = hand.indexOfFirst { it.key == move.tile.key }
                if (removeIdx < 0) return@runTransaction
                val chain = room.decodedChain()
                val prevEndsEqual = chain.isNotEmpty() && chain.first().outerLeft == chain.last().outerRight

                val legalSides = DominoScoringEngine.canPlayTile(move.tile, chain, room.mustPlayDoubleSix)
                if (move.side !in legalSides) return@runTransaction

                hand.removeAt(removeIdx)
                val nextOrder = room.lastPlacedOrder + 1
                val (newChain, anchorShift) = DominoScoringEngine.placeTile(
                    boardChain = chain,
                    move = move,
                    playerId = actorSeat,
                    placedOrder = nextOrder,
                )
                val newAnchor = (room.anchorIndex + anchorShift).coerceIn(0, (newChain.size - 1).coerceAtLeast(0))
                val actorName = room.seatNames.getOrElse(actorSeat) { OnlineDominoCodec.botNameForSeat(actorSeat) }

                val updates = hashMapOf<String, Any>(
                    "boardChain" to newChain.map(OnlineDominoCodec::encodeChainTile),
                    "anchorIndex" to newAnchor,
                    "lastPlacedOrder" to nextOrder,
                    "mustPlayDoubleSix" to false,
                    "consecutivePasses" to 0,
                    "hand$actorSeat" to hand.map(OnlineDominoCodec::encodeTile),
                    "lastActionSeat" to actorSeat,
                    "lastTileKey" to move.tile.key,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )

                if (hand.isEmpty()) {
                    val players = buildSeats(room, overrideSeat = actorSeat, overrideHand = hand)
                    applyRoundEndUpdates(
                        room = room,
                        players = players,
                        reason = RoundEndReason.DOMINO_OUT,
                        winnerSeat = actorSeat,
                        blockerSeat = null,
                        winningTile = move.tile,
                        previousEndsEqual = prevEndsEqual,
                        updates = updates,
                    )
                    updates["lastActionType"] = "WIN"
                    updates["lastActionText"] = "$actorName Menang! [${move.tile.left}|${move.tile.right}]".take(100)
                } else {
                    val nextSeat = (actorSeat + 1) % 4
                    updates["currentTurnSeat"] = nextSeat
                    updates["lastActionType"] = "PLAY"
                    updates["lastActionText"] = "$actorName menaruh [${move.tile.left}|${move.tile.right}]".take(100)
                }

                tx.update(ref, updates)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, "$COLLECTION_ROOMS/$code"))
        }
    }

    suspend fun submitPass(
        roomCode: String,
        actorSeat: Int,
    ): Result<Unit> {
        val code = normalizeCode(roomCode)
        val ref = rooms.document(code)
        return try {
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                val room = OnlineDominoCodec.fromSnapshot(snap) ?: return@runTransaction
                if (room.parsedStatus != OnlineRoomStatus.PLAYING || room.currentTurnSeat != actorSeat) {
                    return@runTransaction
                }

                val newPasses = (room.consecutivePasses + 1).coerceAtMost(4)
                val actorName = room.seatNames.getOrElse(actorSeat) { OnlineDominoCodec.botNameForSeat(actorSeat) }
                val updates = hashMapOf<String, Any>(
                    "consecutivePasses" to newPasses,
                    "lastActionSeat" to actorSeat,
                    "lastActionType" to "PASS",
                    "lastTileKey" to "",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )

                if (newPasses >= 4) {
                    val players = buildSeats(room)
                    val lastPlayedSeat = room.decodedChain().maxByOrNull { it.placedOrder }?.placedByPlayerId
                    applyRoundEndUpdates(
                        room = room,
                        players = players,
                        reason = RoundEndReason.BLOCKED_LOWEST,
                        winnerSeat = null,
                        blockerSeat = lastPlayedSeat,
                        winningTile = null,
                        previousEndsEqual = false,
                        updates = updates,
                    )
                    updates["lastActionText"] = "Permainan buntu! Menghitung titik..."
                } else {
                    updates["currentTurnSeat"] = (actorSeat + 1) % 4
                    updates["lastActionText"] = "$actorName lewat!".take(100)
                }

                tx.update(ref, updates)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, "$COLLECTION_ROOMS/$code"))
        }
    }

    private fun buildSeats(
        room: OnlineRoom,
        overrideSeat: Int = -1,
        overrideHand: List<DominoTile> = emptyList(),
    ): List<PlayerSeat> = List(4) { seat ->
        val hand = if (seat == overrideSeat) overrideHand else room.handForSeat(seat)
        PlayerSeat(
            id = seat,
            name = room.seatNames.getOrElse(seat) { OnlineDominoCodec.botNameForSeat(seat) },
            isHuman = !room.seatIsBot.getOrElse(seat) { false },
            avatarRes = null,
            hand = hand,
            totalScore = room.seatScores.getOrElse(seat) { 0 },
            roundWins = room.seatRoundWins.getOrElse(seat) { 0 },
        )
    }

    private fun applyRoundEndUpdates(
        room: OnlineRoom,
        players: List<PlayerSeat>,
        reason: RoundEndReason,
        winnerSeat: Int?,
        blockerSeat: Int?,
        winningTile: DominoTile?,
        previousEndsEqual: Boolean,
        updates: HashMap<String, Any>,
    ) {
        val currentTeamScores = mapOf(
            DominoTeams.HUMAN_TEAM_ID to room.teamScores.getOrElse(0) { 0 },
            DominoTeams.OPPONENT_TEAM_ID to room.teamScores.getOrElse(1) { 0 },
        )
        val summary = DominoScoringEngine.computeRoundSummary(
            roundNumber = room.roundNumber,
            players = players,
            reason = reason,
            winnerId = winnerSeat,
            winningTile = winningTile,
            previousEndsEqual = previousEndsEqual,
            scoringMode = ScoringMode.TARGET_POINTS,
            targetScore = 0,
            gameFormat = room.parsedFormat,
            currentTeamScores = currentTeamScores,
            blockerId = blockerSeat,
        )

        val newSeatScores = summary.playerSummaries.sortedBy { it.playerId }.map { it.newTotalScore }
        val newSeatWins = List(4) { seat ->
            val prev = room.seatRoundWins.getOrElse(seat) { 0 }
            val wonThisRound = if (room.parsedFormat == GameFormat.TEAM_2V2) {
                summary.winningTeamId != null && DominoTeams.teamIdForSeat(seat) == summary.winningTeamId
            } else {
                seat == summary.winnerId
            }
            if (wonThisRound) prev + 1 else prev
        }
        val newTeamScores = if (room.parsedFormat == GameFormat.TEAM_2V2) {
            listOf(
                summary.teamSummaries.firstOrNull { it.teamId == DominoTeams.HUMAN_TEAM_ID }?.newTeamScore ?: room.teamScores.getOrElse(0) { 0 },
                summary.teamSummaries.firstOrNull { it.teamId == DominoTeams.OPPONENT_TEAM_ID }?.newTeamScore ?: room.teamScores.getOrElse(1) { 0 },
            )
        } else {
            room.teamScores
        }
        val deltas = summary.playerSummaries.sortedBy { it.playerId }.map { it.roundPointsDelta }
        val teamDeltas = if (room.parsedFormat == GameFormat.TEAM_2V2) {
            listOf(
                summary.teamSummaries.firstOrNull { it.teamId == DominoTeams.HUMAN_TEAM_ID }?.roundPointsDelta ?: 0,
                summary.teamSummaries.firstOrNull { it.teamId == DominoTeams.OPPONENT_TEAM_ID }?.roundPointsDelta ?: 0,
            )
        } else {
            listOf(0, 0)
        }
        val badges = summary.playerSummaries.sortedBy { it.playerId }.map { it.outcomeBadge.orEmpty() }
        val historyEntry = OnlineDominoCodec.encodeRoundHistory(
            roundNumber = room.roundNumber,
            winnerName = summary.winnerName,
            reason = summary.reason,
            deltas = deltas,
            teamDeltas = teamDeltas,
            outcomeLabel = summary.outcomeDetailLabel,
        )
        val newHistory = (listOf(historyEntry) + room.roundHistory).take(50)

        updates["status"] = OnlineRoomStatus.ROUND_OVER.name
        updates["seatScores"] = newSeatScores
        updates["seatRoundWins"] = newSeatWins
        updates["teamScores"] = newTeamScores
        updates["previousRoundWinnerSeat"] = summary.winnerId ?: room.previousRoundWinnerSeat
        updates["roundOutcomeLabel"] = summary.outcomeDetailLabel.take(140)
        updates["roundOutcomeType"] = summary.outcomeType?.name.orEmpty()
        updates["roundWinnerSeat"] = summary.winnerId ?: -1
        updates["roundBlockerSeat"] = summary.blockerId ?: -1
        updates["roundDeltas"] = deltas
        updates["roundTeamDeltas"] = teamDeltas
        updates["roundBadges"] = badges
        updates["roundHistory"] = newHistory
    }

    companion object {
        const val COLLECTION_ROOMS = "onlineRooms"
        private val CODE_REGEX = Regex("^[A-Z0-9]{6}$")

        fun normalizeCode(raw: String): String =
            raw.trim().uppercase().replace(Regex("[^A-Z0-9]"), "")
    }
}
