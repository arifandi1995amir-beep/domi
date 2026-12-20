package com.example.online

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.SentimentVeryDissatisfied
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CreamMuted
import com.example.ui.theme.CreamText
import com.example.ui.theme.DividerSubtle
import com.example.ui.theme.EmeraldPositive
import com.example.ui.theme.FeltCard
import com.example.ui.theme.FeltCenter
import com.example.ui.theme.FeltDeep
import com.example.ui.theme.FeltMid
import com.example.ui.theme.ScoreNumberStyle
import com.example.ui.theme.TeakDark
import com.example.ui.theme.TeakLight
import com.example.ui.theme.TeakMid

@Composable
fun OnlineLeaderboardScreen(
    currentUserId: String,
    selectedTab: LeaderboardTab,
    entries: List<OnlineLeaderboardEntry>,
    isLoading: Boolean,
    errorMessage: String?,
    onSelectTab: (LeaderboardTab) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val isLossTab = selectedTab == LeaderboardTab.MOST_LOSSES
    val subtitle = when (selectedTab) {
        LeaderboardTab.DAILY_WINS -> "Pemenang terbanyak hari ini (${PeriodKeyHelper.dayKey()})"
        LeaderboardTab.MONTHLY_WINS -> "Pemenang terbanyak bulan ini (${PeriodKeyHelper.monthKey()})"
        LeaderboardTab.YEARLY_WINS -> "Pemenang terbanyak tahun ini (${PeriodKeyHelper.yearKey()})"
        LeaderboardTab.MOST_LOSSES -> "Total kekalahan terbanyak dari permainan daring"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(FeltCenter, FeltMid, FeltDeep), radius = 1200f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("leaderboard_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali",
                        tint = CreamText,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Peringkat Online",
                        style = MaterialTheme.typography.titleLarge.copy(color = BrassGoldBright),
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = CreamMuted,
                            fontSize = 11.sp,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = if (isLossTab) Icons.Filled.SentimentVeryDissatisfied else Icons.Filled.EmojiEvents,
                    contentDescription = null,
                    tint = if (isLossTab) CoralAlert else BrassGoldBright,
                    modifier = Modifier.size(28.dp),
                )
            }

            // 4 Ranking Tabs: Hari Ini, Bulan Ini, Tahun Ini, Kalah
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LeaderboardTab.entries.forEach { tab ->
                    val selected = selectedTab == tab
                    val accent = if (tab == LeaderboardTab.MOST_LOSSES) CoralAlert else BrassGoldBright
                    val icon = when (tab) {
                        LeaderboardTab.DAILY_WINS -> Icons.Filled.Today
                        LeaderboardTab.MONTHLY_WINS -> Icons.Filled.CalendarToday
                        LeaderboardTab.YEARLY_WINS -> Icons.Filled.CalendarMonth
                        LeaderboardTab.MOST_LOSSES -> Icons.Filled.SentimentVeryDissatisfied
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectTab(tab) }
                            .testTag("leaderboard_tab_${tab.name.lowercase()}"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) TeakLight else FeltCard.copy(alpha = 0.85f),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) accent else BrassGold.copy(alpha = 0.22f),
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) accent else CreamMuted,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = tab.shortLabel,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = if (selected) CreamText else CreamMuted,
                                    fontSize = 12.sp,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            if (errorMessage != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = CoralAlert.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, CoralAlert.copy(alpha = 0.5f)),
                ) {
                    Text(
                        text = errorMessage,
                        color = CoralAlert,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = BrassGoldBright)
                    }
                }

                entries.isEmpty() -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = FeltCard.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.25f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = if (isLossTab) Icons.Filled.SentimentVeryDissatisfied else Icons.Filled.EmojiEvents,
                                contentDescription = null,
                                tint = CreamMuted,
                                modifier = Modifier.size(38.dp),
                            )
                            Text(
                                text = "Belum ada data peringkat",
                                style = MaterialTheme.typography.titleMedium.copy(color = CreamText),
                            )
                            Text(
                                text = if (isLossTab) {
                                    "Belum ada pemain dengan catatan kekalahan online."
                                } else {
                                    "Mainkan dan menangkan ronde online untuk masuk papan peringkat!"
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(color = CreamMuted),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(entries, key = { _, item -> item.userId }) { index, entry ->
                            val rank = index + 1
                            val isMe = entry.userId == currentUserId
                            val metricValue = entry.primaryMetric(selectedTab)
                            val metricColor = if (isLossTab) CoralAlert else EmeraldPositive
                            val rankBg = when (rank) {
                                1 -> BrassGoldBright
                                2 -> Color(0xFFCFD8DC)
                                3 -> Color(0xFFD7A370)
                                else -> FeltDeep
                            }
                            val rankText = if (rank <= 3) TeakDark else CreamMuted

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = if (isMe) TeakMid else FeltCard.copy(alpha = 0.9f),
                                border = BorderStroke(
                                    width = if (isMe || rank == 1) 1.5.dp else 1.dp,
                                    color = when {
                                        isMe -> BrassGoldBright
                                        rank == 1 && !isLossTab -> BrassGold
                                        rank == 1 && isLossTab -> CoralAlert.copy(alpha = 0.65f)
                                        else -> DividerSubtle
                                    },
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(rankBg),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "$rank",
                                            style = ScoreNumberStyle.copy(
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = rankText,
                                            ),
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = entry.displayName,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    color = if (isMe) BrassGoldBright else CreamText,
                                                    fontSize = 14.sp,
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (isMe) {
                                                Surface(
                                                    shape = RoundedCornerShape(50),
                                                    color = BrassGoldBright.copy(alpha = 0.2f),
                                                ) {
                                                    Text(
                                                        text = "ANDA",
                                                        style = MaterialTheme.typography.labelMedium.copy(
                                                            color = BrassGoldBright,
                                                            fontSize = 8.sp,
                                                            fontWeight = FontWeight.Bold,
                                                        ),
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "Total: ${entry.totalWins} menang • ${entry.totalLosses} kalah",
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                color = CreamMuted,
                                                fontSize = 11.sp,
                                            ),
                                        )
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "$metricValue",
                                            style = ScoreNumberStyle.copy(
                                                fontSize = 19.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = metricColor,
                                            ),
                                        )
                                        Text(
                                            text = entry.metricUnit(selectedTab),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                color = CreamMuted,
                                                fontSize = 10.sp,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                        item { Spacer(modifier = Modifier.height(8.dp)) }
                    }
                }
            }
        }
    }
}
