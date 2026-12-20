package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.game.Difficulty
import com.example.game.GameFormat
import com.example.game.MatchRecord
import com.example.game.SavedStats
import com.example.game.ScoringMode
import com.example.game.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dominoDataStore: DataStore<Preferences> by preferencesDataStore(name = "domino_gaple_prefs")

class DominoPreferencesRepository(private val context: Context) {

    private object Keys {
        val GAME_FORMAT = stringPreferencesKey("game_format")
        val DIFFICULTY = stringPreferencesKey("difficulty")
        val SCORING_MODE = stringPreferencesKey("scoring_mode")
        val TARGET_SCORE = intPreferencesKey("target_score")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")

        val MATCHES_PLAYED = intPreferencesKey("matches_played")
        val MATCHES_WON = intPreferencesKey("matches_won")
        val ROUNDS_WON = intPreferencesKey("rounds_won")
        val BEST_ROUND_POINTS = intPreferencesKey("best_round_points")
        val RECENT_MATCHES_JSON = stringPreferencesKey("recent_matches_json")

        val PROFILE_NICKNAME = stringPreferencesKey("profile_nickname")
        val PROFILE_PLAYER_CODE = stringPreferencesKey("profile_player_code")
        val PROFILE_AVATAR_PRESET = intPreferencesKey("profile_avatar_preset")
        val PROFILE_PHOTO_PATH = stringPreferencesKey("profile_photo_path")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dominoDataStore.data.map { prefs ->
        UserPreferences(
            gameFormat = prefs[Keys.GAME_FORMAT]?.let { name ->
                GameFormat.entries.firstOrNull { it.name == name }
            } ?: GameFormat.SOLO,
            difficulty = prefs[Keys.DIFFICULTY]?.let { name ->
                Difficulty.entries.firstOrNull { it.name == name }
            } ?: Difficulty.MEDIUM,
            scoringMode = ScoringMode.TARGET_POINTS,
            targetScore = 0,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
        )
    }

    val statsFlow: Flow<SavedStats> = context.dominoDataStore.data.map { prefs ->
        val raw = prefs[Keys.RECENT_MATCHES_JSON].orEmpty()
        SavedStats(
            matchesPlayed = prefs[Keys.MATCHES_PLAYED] ?: 0,
            matchesWon = prefs[Keys.MATCHES_WON] ?: 0,
            roundsWon = prefs[Keys.ROUNDS_WON] ?: 0,
            bestRoundPoints = prefs[Keys.BEST_ROUND_POINTS] ?: 0,
            recentMatches = decodeMatches(raw),
        )
    }

    val profileFlow: Flow<PlayerProfile> = context.dominoDataStore.data.map { prefs ->
        PlayerProfile(
            nickname = prefs[Keys.PROFILE_NICKNAME].orEmpty(),
            playerCode = prefs[Keys.PROFILE_PLAYER_CODE].orEmpty(),
            avatarPresetId = prefs[Keys.PROFILE_AVATAR_PRESET] ?: 0,
            localPhotoPath = prefs[Keys.PROFILE_PHOTO_PATH].orEmpty(),
        )
    }

    suspend fun ensurePlayerCode(): String {
        var assigned = ""
        context.dominoDataStore.edit { prefs ->
            val current = prefs[Keys.PROFILE_PLAYER_CODE].orEmpty()
            assigned = if (current.isNotBlank()) {
                current
            } else {
                PlayerCodeGenerator.generate().also { prefs[Keys.PROFILE_PLAYER_CODE] = it }
            }
        }
        return assigned
    }

    suspend fun updateProfileNickname(nickname: String) {
        context.dominoDataStore.edit { it[Keys.PROFILE_NICKNAME] = nickname.trim().take(20) }
    }

    suspend fun updateProfileAvatarPreset(presetId: Int) {
        context.dominoDataStore.edit { it[Keys.PROFILE_AVATAR_PRESET] = presetId.coerceIn(0, 3) }
    }

    suspend fun updateProfilePhotoPath(path: String) {
        context.dominoDataStore.edit { it[Keys.PROFILE_PHOTO_PATH] = path }
    }

    suspend fun updateGameFormat(format: GameFormat) {
        context.dominoDataStore.edit { it[Keys.GAME_FORMAT] = format.name }
    }

    suspend fun updateDifficulty(difficulty: Difficulty) {
        context.dominoDataStore.edit { it[Keys.DIFFICULTY] = difficulty.name }
    }

    suspend fun updateScoringMode(mode: ScoringMode) {
        context.dominoDataStore.edit { it[Keys.SCORING_MODE] = mode.name }
    }

    suspend fun updateTargetScore(target: Int) {
        context.dominoDataStore.edit { it[Keys.TARGET_SCORE] = target }
    }

    suspend fun updateSoundEnabled(enabled: Boolean) {
        context.dominoDataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun updateHapticsEnabled(enabled: Boolean) {
        context.dominoDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun recordRoundWin(points: Int, isPlayerWin: Boolean) {
        context.dominoDataStore.edit { prefs ->
            if (isPlayerWin) {
                prefs[Keys.ROUNDS_WON] = (prefs[Keys.ROUNDS_WON] ?: 0) + 1
                val currentBest = prefs[Keys.BEST_ROUND_POINTS] ?: 0
                if (points > currentBest) {
                    prefs[Keys.BEST_ROUND_POINTS] = points
                }
            }
        }
    }

    suspend fun recordCompletedMatch(record: MatchRecord) {
        context.dominoDataStore.edit { prefs ->
            prefs[Keys.MATCHES_PLAYED] = (prefs[Keys.MATCHES_PLAYED] ?: 0) + 1
            if (record.isPlayerWin) {
                prefs[Keys.MATCHES_WON] = (prefs[Keys.MATCHES_WON] ?: 0) + 1
            }
            val currentBest = prefs[Keys.BEST_ROUND_POINTS] ?: 0
            if (record.bestRoundPoints > currentBest) {
                prefs[Keys.BEST_ROUND_POINTS] = record.bestRoundPoints
            }
            val existing = decodeMatches(prefs[Keys.RECENT_MATCHES_JSON].orEmpty())
            val updated = (listOf(record) + existing).take(15)
            prefs[Keys.RECENT_MATCHES_JSON] = encodeMatches(updated)
        }
    }

    suspend fun resetStats() {
        context.dominoDataStore.edit { prefs ->
            prefs[Keys.MATCHES_PLAYED] = 0
            prefs[Keys.MATCHES_WON] = 0
            prefs[Keys.ROUNDS_WON] = 0
            prefs[Keys.BEST_ROUND_POINTS] = 0
            prefs[Keys.RECENT_MATCHES_JSON] = "[]"
        }
    }

    private fun encodeMatches(list: List<MatchRecord>): String {
        val arr = JSONArray()
        for (m in list) {
            val obj = JSONObject()
                .put("id", m.id)
                .put("ts", m.timestampMillis)
                .put("fmt", m.gameFormat.name)
                .put("diff", m.difficulty.name)
                .put("mode", m.scoringMode.name)
                .put("target", m.targetScore)
                .put("winner", m.winnerName)
                .put("win", m.isPlayerWin)
                .put("score", m.playerScore)
                .put("rounds", m.roundsPlayed)
                .put("bestRound", m.bestRoundPoints)
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun decodeMatches(raw: String): List<MatchRecord> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val fmt = GameFormat.entries.firstOrNull { it.name == obj.optString("fmt") }
                        ?: GameFormat.SOLO
                    val diff = Difficulty.entries.firstOrNull { it.name == obj.optString("diff") }
                        ?: Difficulty.MEDIUM
                    val mode = ScoringMode.entries.firstOrNull { it.name == obj.optString("mode") }
                        ?: ScoringMode.TARGET_POINTS
                    add(
                        MatchRecord(
                            id = obj.optString("id"),
                            timestampMillis = obj.optLong("ts"),
                            difficulty = diff,
                            scoringMode = mode,
                            targetScore = obj.optInt("target", 20),
                            winnerName = obj.optString("winner"),
                            isPlayerWin = obj.optBoolean("win"),
                            playerScore = obj.optInt("score"),
                            roundsPlayed = obj.optInt("rounds", 1),
                            bestRoundPoints = obj.optInt("bestRound", 0),
                            gameFormat = fmt,
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
