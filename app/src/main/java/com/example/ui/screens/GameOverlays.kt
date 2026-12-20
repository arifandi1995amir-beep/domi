package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.game.DominoScoringEngine
import com.example.game.DominoTeams
import com.example.game.GameFormat
import com.example.game.PlayerSeat
import com.example.game.RoundRecord
import com.example.game.RoundSummary
import com.example.game.ScoringMode
import com.example.ui.components.MiniDominoTile
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CreamMuted
import com.example.ui.theme.CreamText
import com.example.ui.theme.DividerSubtle
import com.example.ui.theme.EmeraldPositive
import com.example.ui.theme.FeltCard
import com.example.ui.theme.FeltCardHigh
import com.example.ui.theme.FeltDeep
import com.example.ui.theme.OnBrass
import com.example.ui.theme.ScoreNumberStyle
import com.example.ui.theme.TeakMid

@Composable
fun RoundResultDialog(
    summary: RoundSummary,
    onNextRound: () -> Unit,
    onReturnHome: () -> Unit,
    onOpenFullScoreboard: () -> Unit,
    canStartNextRound: Boolean = true,
    waitingMessage: String? = null,
    exitLabel: String = "Beranda",
) {
    val isTeamMode = summary.gameFormat == GameFormat.TEAM_2V2
    val isMatchDone = summary.isMatchFinished
    val isHumanWinner = when {
        isTeamMode && isMatchDone -> summary.matchWinnerTeamId == DominoTeams.HUMAN_TEAM_ID
        isTeamMode -> summary.winningTeamId == DominoTeams.HUMAN_TEAM_ID
        isMatchDone -> summary.matchWinnerId == 0
        else -> summary.winnerId == 0
    }
    val isDraw = !isMatchDone && (if (isTeamMode) summary.winningTeamId == null else summary.winnerId == null)

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false, usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .heightIn(max = 640.dp),
            shape = RoundedCornerShape(24.dp),
            color = FeltCard,
            border = BorderStroke(2.dp, if (isHumanWinner) BrassGoldBright else BrassGold.copy(alpha = 0.5f)),
            shadowElevation = 16.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Header Icon + Title
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = when {
                        isDraw -> AmberWarn.copy(alpha = 0.16f)
                        isHumanWinner -> BrassGold.copy(alpha = 0.2f)
                        else -> CoralAlert.copy(alpha = 0.14f)
                    },
                    modifier = Modifier.size(54.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isDraw) Icons.Filled.Handshake else Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = when {
                                isDraw -> AmberWarn
                                isHumanWinner -> BrassGoldBright
                                else -> CoralAlert
                            },
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = when {
                        isTeamMode && isMatchDone && summary.matchWinnerTeamId == DominoTeams.HUMAN_TEAM_ID ->
                            "Selamat! Tim Anda Juara!"
                        isTeamMode && isMatchDone -> "${summary.matchWinnerName} Juara!"
                        isTeamMode && isDraw -> "Ronde ${summary.roundNumber} Seri!"
                        isTeamMode && summary.winningTeamId == DominoTeams.HUMAN_TEAM_ID ->
                            "Tim Anda Menang Ronde ${summary.roundNumber}!"
                        isTeamMode -> "Tim Lawan Menang Ronde ${summary.roundNumber}"
                        isMatchDone && summary.matchWinnerId == 0 -> "Selamat! Anda Juara!"
                        isMatchDone -> "${summary.matchWinnerName} Juara!"
                        isDraw -> "Ronde ${summary.roundNumber} Seri!"
                        summary.winnerId == 0 -> "Anda Menang Ronde ${summary.roundNumber}!"
                        else -> "${summary.winnerName} Menang Ronde ${summary.roundNumber}"
                    },
                    style = MaterialTheme.typography.headlineMedium.copy(
                        color = if (isHumanWinner) BrassGoldBright else CreamText,
                    ),
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = summary.outcomeDetailLabel.ifBlank {
                        (if (isTeamMode && summary.winnerName != null) "${summary.winnerName} • " else "") +
                            summary.reason.label +
                            if (summary.winningTile != null) {
                                " • Kartu [${summary.winningTile.left}|${summary.winningTile.right}]"
                            } else {
                                ""
                            }
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(color = CreamMuted),
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Automatic Score Breakdown Rows
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isTeamMode && summary.teamSummaries.isNotEmpty()) {
                        val orderedTeams = summary.teamSummaries.sortedByDescending { it.newTeamScore }
                        orderedTeams.forEach { team ->
                            val isWinTeam = team.teamId == summary.winningTeamId
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = if (isWinTeam) TeakMid else FeltDeep.copy(alpha = 0.65f),
                                border = BorderStroke(
                                    width = if (team.isHumanTeam) 1.5.dp else 1.dp,
                                    color = when {
                                        isWinTeam -> BrassGold
                                        team.isHumanTeam -> EmeraldPositive.copy(alpha = 0.55f)
                                        else -> DividerSubtle
                                    },
                                ),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = team.teamName,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    color = if (team.isHumanTeam) EmeraldPositive else CreamText,
                                                ),
                                            )
                                            if (team.outcomeBadge != null) {
                                                OutcomePill(
                                                    text = team.outcomeBadge,
                                                    isNegative = team.roundPointsDelta < 0,
                                                    isNeutral = team.roundPointsDelta == 0,
                                                )
                                            }
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            if (team.roundPointsDelta != 0) {
                                                val deltaStr = if (team.roundPointsDelta > 0) "+${team.roundPointsDelta}" else "${team.roundPointsDelta}"
                                                Text(
                                                    text = deltaStr,
                                                    style = ScoreNumberStyle.copy(
                                                        fontSize = 14.sp,
                                                        color = if (team.roundPointsDelta > 0) EmeraldPositive else CoralAlert,
                                                    ),
                                                )
                                            }
                                            Text(
                                                text = "${team.newTeamScore} poin",
                                                style = ScoreNumberStyle.copy(
                                                    fontSize = 13.sp,
                                                    color = if (team.newTeamScore < 0) CoralAlert else CreamText,
                                                ),
                                            )
                                        }
                                    }

                                    team.memberSummaries.forEach { m ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = m.playerName,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    color = if (m.isHuman) BrassGoldBright else CreamMuted,
                                                ),
                                                modifier = Modifier.width(44.dp),
                                            )
                                            if (m.remainingTiles.isEmpty()) {
                                                Text(
                                                    text = "Kartu habis",
                                                    style = MaterialTheme.typography.labelMedium.copy(color = EmeraldPositive),
                                                    modifier = Modifier.weight(1f),
                                                )
                                            } else {
                                                Row(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .horizontalScroll(rememberScrollState()),
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                ) {
                                                    m.remainingTiles.forEach { tile ->
                                                        MiniDominoTile(tile = tile, width = 16.dp, height = 28.dp)
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "${m.remainingPips}t",
                                                style = ScoreNumberStyle.copy(fontSize = 11.sp, color = CreamMuted),
                                            )
                                        }
                                    }

                                }
                            }
                        }
                    } else {
                    val ordered = summary.playerSummaries.sortedByDescending { it.newTotalScore }

                    ordered.forEach { p ->
                        val isWinnerRow = p.playerId == summary.winnerId
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = if (isWinnerRow) TeakMid else FeltDeep.copy(alpha = 0.65f),
                            border = BorderStroke(
                                1.dp,
                                if (isWinnerRow) BrassGold else DividerSubtle,
                            ),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = p.playerName,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                color = if (p.isHuman) BrassGoldBright else CreamText,
                                            ),
                                        )
                                        if (p.outcomeBadge != null) {
                                            OutcomePill(
                                                text = p.outcomeBadge,
                                                isNegative = p.roundPointsDelta < 0,
                                                isNeutral = p.roundPointsDelta == 0,
                                            )
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        if (p.roundPointsDelta != 0) {
                                            val deltaStr = if (p.roundPointsDelta > 0) "+${p.roundPointsDelta}" else "${p.roundPointsDelta}"
                                            Text(
                                                text = deltaStr,
                                                style = ScoreNumberStyle.copy(
                                                    fontSize = 14.sp,
                                                    color = if (p.roundPointsDelta > 0) EmeraldPositive else CoralAlert,
                                                ),
                                            )
                                        }
                                        Text(
                                            text = "${p.newTotalScore} poin",
                                            style = ScoreNumberStyle.copy(
                                                fontSize = 13.sp,
                                                color = if (p.newTotalScore < 0) CoralAlert else CreamText,
                                            ),
                                        )
                                    }
                                }

                                // Visual remaining cards strip for transparent pip counting
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    if (p.remainingTiles.isEmpty()) {
                                        Text(
                                            text = "Kartu habis (0 titik)",
                                            style = MaterialTheme.typography.labelMedium.copy(color = EmeraldPositive),
                                        )
                                    } else {
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            p.remainingTiles.forEach { tile ->
                                                MiniDominoTile(tile = tile, width = 18.dp, height = 32.dp)
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "${p.remainingPips} titik",
                                            style = ScoreNumberStyle.copy(fontSize = 11.sp, color = CreamMuted),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (canStartNextRound) {
                    Button(
                        onClick = onNextRound,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("next_round_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrassGold,
                            contentColor = OnBrass,
                        ),
                    ) {
                        Icon(
                            imageVector = if (isMatchDone) Icons.Filled.Refresh else Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isMatchDone) "Main Lagi" else "Ronde Berikutnya",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = OnBrass,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                } else {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = FeltDeep.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.35f)),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = waitingMessage ?: "Menunggu pembuat ruang memulai ronde...",
                                style = MaterialTheme.typography.labelLarge.copy(color = BrassGoldBright),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onOpenFullScoreboard,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.45f)),
                    ) {
                        Text("Tabel Skor", color = CreamText, style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = onReturnHome,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, DividerSubtle),
                    ) {
                        Icon(Icons.Filled.Home, null, tint = CreamMuted, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(exitLabel, color = CreamMuted, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun OutcomePill(
    text: String,
    isNegative: Boolean = false,
    isNeutral: Boolean = false,
) {
    val bgColor = when {
        isNegative -> CoralAlert.copy(alpha = 0.22f)
        isNeutral -> AmberWarn.copy(alpha = 0.2f)
        else -> EmeraldPositive.copy(alpha = 0.22f)
    }
    val fgColor = when {
        isNegative -> CoralAlert
        isNeutral -> AmberWarn
        else -> EmeraldPositive
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = bgColor,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(
                color = fgColor,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
            ),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
fun ScoreboardDialog(
    players: List<PlayerSeat>,
    roundHistory: List<RoundRecord>,
    scoringMode: ScoringMode,
    targetScore: Int,
    gameFormat: GameFormat = GameFormat.SOLO,
    teamScores: Map<Int, Int> = emptyMap(),
    onDismiss: () -> Unit,
) {
    val isTeamMode = gameFormat == GameFormat.TEAM_2V2
    val standings = DominoScoringEngine.computeStandings(players, scoringMode)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = FeltCard,
            border = BorderStroke(1.5.dp, BrassGold.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = if (isTeamMode) "Papan Skor Tim 2v2" else "Papan Skor Otomatis",
                            style = MaterialTheme.typography.titleLarge.copy(color = BrassGoldBright),
                        )
                        Text(
                            text = "Poin Otomatis • Tanpa Batas Target",
                            style = MaterialTheme.typography.bodyMedium.copy(color = CreamMuted),
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = CreamMuted)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (isTeamMode) {
                    val t0 = teamScores[DominoTeams.HUMAN_TEAM_ID] ?: 0
                    val t1 = teamScores[DominoTeams.OPPONENT_TEAM_ID] ?: 0
                    val rows = listOf(
                        Triple(DominoTeams.HUMAN_TEAM_ID, "Tim Anda (Anda & Raka)", t0),
                        Triple(DominoTeams.OPPONENT_TEAM_ID, "Tim Lawan (Siti & Budi)", t1),
                    ).sortedByDescending { it.third }
                    rows.forEachIndexed { idx, (tid, label, score) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "#${idx + 1}",
                                    style = ScoreNumberStyle.copy(
                                        fontSize = 14.sp,
                                        color = if (idx == 0) BrassGoldBright else CreamMuted,
                                    ),
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = if (tid == DominoTeams.HUMAN_TEAM_ID) EmeraldPositive else CreamText,
                                    ),
                                )
                            }
                            Text(
                                text = "$score",
                                style = ScoreNumberStyle.copy(
                                    fontSize = 20.sp,
                                    color = if (idx == 0) BrassGoldBright else CreamText,
                                ),
                            )
                        }
                        if (idx == 0) HorizontalDivider(color = DividerSubtle)
                    }
                } else {
                    // Current standings
                    standings.forEachIndexed { index, st ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "#${index + 1}",
                                    style = ScoreNumberStyle.copy(
                                        fontSize = 14.sp,
                                        color = if (index == 0) BrassGoldBright else CreamMuted,
                                    ),
                                )
                                Column {
                                    Text(
                                        text = st.name,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            color = if (st.isHuman) BrassGoldBright else CreamText,
                                        ),
                                    )
                                    Text(
                                        text = "${st.roundWins} ronde menang",
                                        style = MaterialTheme.typography.labelMedium.copy(color = CreamMuted),
                                    )
                                }
                            }
                            Text(
                                text = "${st.totalScore}",
                                style = ScoreNumberStyle.copy(
                                    fontSize = 18.sp,
                                    color = if (index == 0) EmeraldPositive else CreamText,
                                ),
                            )
                        }
                        if (index < standings.lastIndex) {
                            HorizontalDivider(color = DividerSubtle)
                        }
                    }
                }

                if (roundHistory.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Rincian Per Ronde",
                        style = MaterialTheme.typography.labelLarge.copy(color = BrassGold),
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        // Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(FeltDeep.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "R",
                                style = ScoreNumberStyle.copy(fontSize = 11.sp, color = CreamMuted),
                                modifier = Modifier.width(28.dp),
                            )
                            if (isTeamMode) {
                                Text(
                                    text = "Tim Anda",
                                    style = MaterialTheme.typography.labelMedium.copy(color = EmeraldPositive),
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "Tim Lawan",
                                    style = MaterialTheme.typography.labelMedium.copy(color = CreamMuted),
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                players.forEach { p ->
                                    Text(
                                        text = p.name.take(4),
                                        style = MaterialTheme.typography.labelMedium.copy(color = CreamMuted),
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }

                        roundHistory.forEach { rec ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = "${rec.roundNumber}",
                                    style = ScoreNumberStyle.copy(fontSize = 12.sp, color = BrassGold),
                                    modifier = Modifier.width(28.dp),
                                )
                                if (isTeamMode) {
                                    listOf(DominoTeams.HUMAN_TEAM_ID, DominoTeams.OPPONENT_TEAM_ID).forEach { tid ->
                                        val delta = rec.teamDeltasByTeamId[tid] ?: 0
                                        Text(
                                            text = when {
                                                delta > 0 -> "+$delta"
                                                delta < 0 -> "$delta"
                                                else -> "0"
                                            },
                                            style = ScoreNumberStyle.copy(
                                                fontSize = 12.sp,
                                                color = when {
                                                    delta > 0 -> EmeraldPositive
                                                    delta < 0 -> CoralAlert
                                                    else -> CreamMuted
                                                },
                                            ),
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                } else {
                                    players.forEach { p ->
                                        val delta = rec.deltasByPlayerId[p.id] ?: 0
                                        Text(
                                            text = when {
                                                delta > 0 -> "+$delta"
                                                delta < 0 -> "$delta"
                                                else -> "0"
                                            },
                                            style = ScoreNumberStyle.copy(
                                                fontSize = 12.sp,
                                                color = when {
                                                    delta > 0 -> EmeraldPositive
                                                    delta < 0 -> CoralAlert
                                                    else -> CreamMuted
                                                },
                                            ),
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RulesDialog(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = FeltCard,
            border = BorderStroke(1.5.dp, BrassGold.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Aturan Domino Gaple",
                        style = MaterialTheme.typography.titleLarge.copy(color = BrassGoldBright),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = CreamMuted)
                    }
                }

                RuleBullet("Pembagian Kartu", "28 kartu domino dibagikan rata kepada 4 pemain (masing-masing 7 kartu).")
                RuleBullet("Mode Berteman (2 vs 2)", "Anda dan Raka (duduk berhadapan) satu tim melawan Siti dan Budi. Komputer rekan setim berusaha tidak mengunci angka yang Anda lewatkan, dan poin dihitung per tim otomatis.")
                RuleBullet("Pembuka Ronde", "Ronde 1 dibuka oleh pemegang Balak 6|6. Ronde berikutnya dibuka pemenang ronde sebelumnya.")
                RuleBullet("Cara Bermain", "Ketuk kartu menyala yang cocok dengan ujung kiri atau kanan meja. Jika cocok keduanya, pilih Kiri atau Kanan. Jika tidak ada kartu cocok, tekan Lewat.")
                RuleBullet("Aturan Menang — Domi (Kartu Habis)", "• Domi Biasa: +1 poin (habis kartu biasa, ujung berbeda)\n• Domi Dobel: +2 poin (habis dengan kartu balak/dobel)\n• Domi Caki: +3 poin (habis saat kedua sisi ujung sama)\n• Palang: +4 poin (habis dengan balak/dobel saat kedua sisi ujung sama)")
                RuleBullet("Aturan Mati / Buntu (4x Lewat)", "• Mati & Menang: +2 poin jika pemain/tim pemati memiliki sisa titik paling rendah\n• Mati & Kalah: pemati -5 poin, lawan pemenang +5 poin (jika pemenang lebih dari 1 seri, masing-masing +2 poin)\n• Seri: pemati -4 poin jika seri titik terendah")

                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = OnBrass),
                ) {
                    Text("Mengerti", color = OnBrass, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun RuleBullet(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(color = BrassGoldBright, fontSize = 14.sp),
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium.copy(color = CreamText.copy(alpha = 0.9f)),
        )
    }
}

@Composable
fun ExitConfirmDialog(
    onConfirmExit: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FeltCard,
        title = { Text("Kembali ke Beranda?", color = BrassGoldBright) },
        text = {
            Text(
                "Progres pertandingan tetap tersimpan sementara agar bisa Anda lanjutkan dari beranda.",
                color = CreamText,
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirmExit,
                colors = ButtonDefaults.textButtonColors(contentColor = BrassGoldBright),
            ) {
                Text("Ke Beranda")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Lanjut Main", color = CreamMuted)
            }
        },
    )
}
