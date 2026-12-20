package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.MatchRecord
import com.example.game.SavedStats
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CreamMuted
import com.example.ui.theme.CreamText
import com.example.ui.theme.EmeraldPositive
import com.example.ui.theme.FeltCard
import com.example.ui.theme.FeltCenter
import com.example.ui.theme.FeltDeep
import com.example.ui.theme.FeltMid
import com.example.ui.theme.ScoreNumberStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StatsScreen(
    stats: SavedStats,
    onBack: () -> Unit,
    onResetStats: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var showResetDialog by remember { mutableStateOf(false) }

    val winRate = if (stats.matchesPlayed > 0) {
        ((stats.matchesWon.toFloat() / stats.matchesPlayed.toFloat()) * 100f).toInt()
    } else {
        0
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(colors = listOf(FeltCenter, FeltMid, FeltDeep), radius = 1200f),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .padding(horizontal = 16.dp),
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("stats_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = CreamText,
                        )
                    }
                    Text(
                        text = "Statistik & Riwayat",
                        style = MaterialTheme.typography.headlineMedium.copy(color = BrassGoldBright),
                    )
                }

                if (stats.matchesPlayed > 0 || stats.roundsWon > 0) {
                    IconButton(
                        onClick = { showResetDialog = true },
                        modifier = Modifier.testTag("stats_reset_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Hapus Statistik",
                            tint = CreamMuted,
                        )
                    }
                }
            }

            // 2x2 KPI Summary Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatMetricCard(
                    label = "Total Main",
                    value = stats.matchesPlayed.toString(),
                    accentColor = CreamText,
                    modifier = Modifier.weight(1f),
                )
                StatMetricCard(
                    label = "Menang",
                    value = stats.matchesWon.toString(),
                    accentColor = EmeraldPositive,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatMetricCard(
                    label = "Rasio Menang",
                    value = "$winRate%",
                    accentColor = BrassGoldBright,
                    modifier = Modifier.weight(1f),
                )
                StatMetricCard(
                    label = "Rekor Ronde",
                    value = "+${stats.bestRoundPoints}",
                    accentColor = BrassGold,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Riwayat Pertandingan Terakhir",
                style = MaterialTheme.typography.titleMedium.copy(color = CreamText),
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))

            if (stats.recentMatches.isEmpty()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = FeltCard.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.2f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp, horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Casino,
                            contentDescription = null,
                            tint = BrassGold.copy(alpha = 0.65f),
                            modifier = Modifier.size(48.dp),
                        )
                        Text(
                            text = "Belum ada riwayat pertandingan",
                            style = MaterialTheme.typography.titleMedium.copy(color = CreamText),
                        )
                        Text(
                            text = "Selesaikan satu pertandingan untuk melihat rekor skor otomatis dan kemenangan Anda.",
                            style = MaterialTheme.typography.bodyMedium.copy(color = CreamMuted),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(stats.recentMatches, key = { it.id }) { match ->
                        MatchHistoryRow(match = match)
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = FeltCard,
            title = { Text("Hapus Semua Statistik?", color = BrassGoldBright) },
            text = {
                Text(
                    "Semua catatan kemenangan, rekor ronde, dan riwayat pertandingan akan dikosongkan.",
                    color = CreamText,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        onResetStats()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = CoralAlert),
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Batal", color = CreamMuted)
                }
            },
        )
    }
}

@Composable
private fun StatMetricCard(
    label: String,
    value: String,
    accentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = FeltCard.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.25f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(color = CreamMuted),
            )
            Text(
                text = value,
                style = ScoreNumberStyle.copy(
                    fontSize = 26.sp,
                    color = accentColor,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
    }
}

@Composable
private fun MatchHistoryRow(match: MatchRecord) {
    val dateFmt = remember { SimpleDateFormat("dd MMM • HH:mm", Locale.forLanguageTag("id-ID")) }
    val dateStr = remember(match.timestampMillis) {
        if (match.timestampMillis > 0) dateFmt.format(Date(match.timestampMillis)) else "-"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = FeltCard.copy(alpha = 0.85f),
        border = BorderStroke(
            1.dp,
            if (match.isPlayerWin) EmeraldPositive.copy(alpha = 0.4f) else BrassGold.copy(alpha = 0.18f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (match.isPlayerWin) {
                        EmeraldPositive.copy(alpha = 0.16f)
                    } else {
                        CoralAlert.copy(alpha = 0.14f)
                    },
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (match.isPlayerWin) Icons.Filled.EmojiEvents else Icons.Filled.SportsEsports,
                            contentDescription = null,
                            tint = if (match.isPlayerWin) EmeraldPositive else CoralAlert,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (match.isPlayerWin) "Menang • Juara 1" else "Juara: ${match.winnerName}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = if (match.isPlayerWin) EmeraldPositive else CreamText,
                        ),
                    )
                    Text(
                        text = "${match.gameFormat.shortLabel} • ${match.difficulty.label} • ${match.roundsPlayed} Ronde",
                        style = MaterialTheme.typography.bodyMedium.copy(color = CreamMuted),
                    )
                    Text(
                        text = dateStr,
                        style = MaterialTheme.typography.labelMedium.copy(color = CreamMuted.copy(alpha = 0.72f)),
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${match.playerScore}",
                    style = ScoreNumberStyle.copy(
                        fontSize = 20.sp,
                        color = BrassGoldBright,
                    ),
                )
                Text(
                    text = if (match.gameFormat == com.example.game.GameFormat.TEAM_2V2) "poin tim" else "poin Anda",
                    style = MaterialTheme.typography.labelMedium.copy(color = CreamMuted),
                )
            }
        }
    }
}
