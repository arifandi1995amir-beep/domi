package com.example.online

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class LeaderboardTab(val label: String, val shortLabel: String) {
    DAILY_WINS("Harian", "Hari Ini"),
    MONTHLY_WINS("Bulanan", "Bulan Ini"),
    YEARLY_WINS("Tahunan", "Tahun Ini"),
    MOST_LOSSES("Terbanyak Kalah", "Kalah"),
}

enum class OnlineRoundOutcome {
    WIN,
    LOSS,
    DRAW,
}

@Keep
@IgnoreExtraProperties
data class OnlineLeaderboardEntry(
    @DocumentId val userId: String = "",
    val displayName: String = "Pemain",
    val dayKey: String = "",
    val monthKey: String = "",
    val yearKey: String = "",
    val dailyWins: Int = 0,
    val monthlyWins: Int = 0,
    val yearlyWins: Int = 0,
    val totalWins: Int = 0,
    val totalLosses: Int = 0,
    val totalDraws: Int = 0,
    val lastRecordedRoomRound: String = "",
    val updatedAt: Timestamp? = null,
) {
    fun primaryMetric(tab: LeaderboardTab): Int = when (tab) {
        LeaderboardTab.DAILY_WINS -> dailyWins
        LeaderboardTab.MONTHLY_WINS -> monthlyWins
        LeaderboardTab.YEARLY_WINS -> yearlyWins
        LeaderboardTab.MOST_LOSSES -> totalLosses
    }

    fun metricUnit(tab: LeaderboardTab): String = when (tab) {
        LeaderboardTab.MOST_LOSSES -> "kalah"
        else -> "menang"
    }
}

object PeriodKeyHelper {
    private val utc = TimeZone.getTimeZone("UTC")

    fun dayKey(date: Date = Date()): String = format("yyyy-MM-dd", date)
    fun monthKey(date: Date = Date()): String = format("yyyy-MM", date)
    fun yearKey(date: Date = Date()): String = format("yyyy", date)

    private fun format(pattern: String, date: Date): String =
        SimpleDateFormat(pattern, Locale.US).apply { timeZone = utc }.format(date)
}

class OnlineLeaderboardRepository(context: Context) {

    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id),
    )

    private val collection = db.collection(COLLECTION_LEADERBOARD)

    fun observeLeaderboard(tab: LeaderboardTab): Flow<List<OnlineLeaderboardEntry>> {
        val now = Date()
        val query = when (tab) {
            LeaderboardTab.DAILY_WINS -> collection
                .whereEqualTo("dayKey", PeriodKeyHelper.dayKey(now))
                .limit(50)

            LeaderboardTab.MONTHLY_WINS -> collection
                .whereEqualTo("monthKey", PeriodKeyHelper.monthKey(now))
                .limit(50)

            LeaderboardTab.YEARLY_WINS -> collection
                .whereEqualTo("yearKey", PeriodKeyHelper.yearKey(now))
                .limit(50)

            LeaderboardTab.MOST_LOSSES -> collection
                .limit(50)
        }

        return query.snapshots()
            .map { snapshot ->
                val entries = snapshot.documents.mapNotNull(::fromSnapshot)
                when (tab) {
                    LeaderboardTab.DAILY_WINS -> entries
                        .filter { it.dailyWins > 0 }
                        .sortedWith(compareByDescending<OnlineLeaderboardEntry> { it.dailyWins }.thenByDescending { it.totalWins })

                    LeaderboardTab.MONTHLY_WINS -> entries
                        .filter { it.monthlyWins > 0 }
                        .sortedWith(compareByDescending<OnlineLeaderboardEntry> { it.monthlyWins }.thenByDescending { it.totalWins })

                    LeaderboardTab.YEARLY_WINS -> entries
                        .filter { it.yearlyWins > 0 }
                        .sortedWith(compareByDescending<OnlineLeaderboardEntry> { it.yearlyWins }.thenByDescending { it.totalWins })

                    LeaderboardTab.MOST_LOSSES -> entries
                        .filter { it.totalLosses > 0 }
                        .sortedWith(compareByDescending<OnlineLeaderboardEntry> { it.totalLosses }.thenBy { it.totalWins })
                }
            }
            .catch { cause ->
                if (cause is CancellationException) throw cause
                val wrapped = handleFirestoreError(cause, OperationType.LIST, COLLECTION_LEADERBOARD)
                emit(emptyList())
                throw wrapped
            }
    }

    suspend fun recordOnlineRoundResult(
        uid: String,
        displayName: String,
        roomCode: String,
        roundNumber: Int,
        outcome: OnlineRoundOutcome,
    ): Result<Unit> {
        val roundKey = "${roomCode.uppercase()}_$roundNumber".take(32)
        val safeName = displayName.trim().ifBlank { "Pemain" }.take(24)
        val now = Date()
        val curDay = PeriodKeyHelper.dayKey(now)
        val curMonth = PeriodKeyHelper.monthKey(now)
        val curYear = PeriodKeyHelper.yearKey(now)
        val ref = collection.document(uid)

        return try {
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                val existing = fromSnapshot(snap)
                if (existing?.lastRecordedRoomRound == roundKey) {
                    return@runTransaction
                }

                val isWin = outcome == OnlineRoundOutcome.WIN
                val isLoss = outcome == OnlineRoundOutcome.LOSS
                val isDraw = outcome == OnlineRoundOutcome.DRAW

                val prevDaily = if (existing?.dayKey == curDay) existing.dailyWins else 0
                val prevMonthly = if (existing?.monthKey == curMonth) existing.monthlyWins else 0
                val prevYearly = if (existing?.yearKey == curYear) existing.yearlyWins else 0
                val prevTotalWins = existing?.totalWins ?: 0
                val prevTotalLosses = existing?.totalLosses ?: 0
                val prevTotalDraws = existing?.totalDraws ?: 0

                val payload = hashMapOf<String, Any>(
                    "displayName" to safeName,
                    "dayKey" to curDay,
                    "monthKey" to curMonth,
                    "yearKey" to curYear,
                    "dailyWins" to (prevDaily + if (isWin) 1 else 0),
                    "monthlyWins" to (prevMonthly + if (isWin) 1 else 0),
                    "yearlyWins" to (prevYearly + if (isWin) 1 else 0),
                    "totalWins" to (prevTotalWins + if (isWin) 1 else 0),
                    "totalLosses" to (prevTotalLosses + if (isLoss) 1 else 0),
                    "totalDraws" to (prevTotalDraws + if (isDraw) 1 else 0),
                    "lastRecordedRoomRound" to roundKey,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                tx.set(ref, payload)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.WRITE, "$COLLECTION_LEADERBOARD/$uid"))
        }
    }

    private fun fromSnapshot(doc: DocumentSnapshot): OnlineLeaderboardEntry? {
        if (!doc.exists()) return null
        val data = doc.data ?: return null
        return OnlineLeaderboardEntry(
            userId = doc.id,
            displayName = (data["displayName"] as? String).orEmpty().ifBlank { "Pemain" },
            dayKey = (data["dayKey"] as? String).orEmpty(),
            monthKey = (data["monthKey"] as? String).orEmpty(),
            yearKey = (data["yearKey"] as? String).orEmpty(),
            dailyWins = (data["dailyWins"] as? Number)?.toInt() ?: 0,
            monthlyWins = (data["monthlyWins"] as? Number)?.toInt() ?: 0,
            yearlyWins = (data["yearlyWins"] as? Number)?.toInt() ?: 0,
            totalWins = (data["totalWins"] as? Number)?.toInt() ?: 0,
            totalLosses = (data["totalLosses"] as? Number)?.toInt() ?: 0,
            totalDraws = (data["totalDraws"] as? Number)?.toInt() ?: 0,
            lastRecordedRoomRound = (data["lastRecordedRoomRound"] as? String).orEmpty(),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
        )
    }

    companion object {
        const val COLLECTION_LEADERBOARD = "onlineLeaderboard"
    }
}
