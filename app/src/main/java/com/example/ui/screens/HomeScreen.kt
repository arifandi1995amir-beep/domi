package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.Difficulty
import com.example.game.GameFormat
import com.example.game.GameUiState
import com.example.game.ScoringMode
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.CreamMuted
import com.example.ui.theme.CreamText
import com.example.ui.theme.EmeraldPositive
import com.example.ui.theme.FeltCard
import com.example.ui.theme.FeltCardHigh
import com.example.ui.theme.FeltCenter
import com.example.ui.theme.FeltDeep
import com.example.ui.theme.FeltMid
import com.example.ui.theme.OnBrass
import com.example.ui.theme.ScoreNumberStyle
import com.example.ui.theme.TeakDark
import com.example.ui.theme.TeakLight
import com.example.ui.theme.TeakMid

@Composable
fun HomeScreen(
    state: GameUiState,
    onSelectGameFormat: (GameFormat) -> Unit,
    onSelectDifficulty: (Difficulty) -> Unit,
    onSelectScoringMode: (ScoringMode) -> Unit,
    onSelectTargetScore: (Int) -> Unit,
    onStartMatch: () -> Unit,
    onResumeMatch: () -> Unit,
    onOpenOnline: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenRules: () -> Unit,
    onToggleSound: () -> Unit,
) {
    val prefs = state.preferences
    val scrollState = rememberScrollState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(FeltCenter, FeltMid, FeltDeep),
                    radius = 1200f,
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top Utility Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = FeltCard.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.35f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = BrassGoldBright,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "${state.stats.matchesWon} Menang",
                            style = ScoreNumberStyle.copy(fontSize = 12.sp, color = BrassGoldBright),
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onToggleSound,
                        modifier = Modifier.testTag("home_sound_toggle"),
                    ) {
                        Icon(
                            imageVector = if (prefs.soundEnabled) {
                                Icons.AutoMirrored.Filled.VolumeUp
                            } else {
                                Icons.AutoMirrored.Filled.VolumeOff
                            },
                            contentDescription = stringResource(
                                if (prefs.soundEnabled) R.string.cd_sound_on else R.string.cd_sound_off,
                            ),
                            tint = if (prefs.soundEnabled) BrassGoldBright else CreamMuted,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    IconButton(
                        onClick = onOpenRules,
                        modifier = Modifier.testTag("home_rules_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = stringResource(R.string.cd_rules),
                            tint = CreamText,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    IconButton(
                        onClick = onOpenStats,
                        modifier = Modifier.testTag("home_stats_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BarChart,
                            contentDescription = "Statistik & Riwayat",
                            tint = CreamText,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Hero Artwork Framed in Teak & Brass
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(178.dp),
                shape = RoundedCornerShape(24.dp),
                color = TeakDark,
                border = BorderStroke(2.dp, BrassGold.copy(alpha = 0.55f)),
                shadowElevation = 10.dp,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_home_hero),
                        contentDescription = stringResource(R.string.cd_hero_table),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    // Bottom gradient overlay for sharp title contrast
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        FeltDeep.copy(alpha = 0.45f),
                                        FeltDeep.copy(alpha = 0.92f),
                                    ),
                                    startY = 80f,
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                    ) {
                        Text(
                            text = "DOMINO GAPLE",
                            style = MaterialTheme.typography.headlineLarge.copy(
                                color = BrassGoldBright,
                                letterSpacing = 1.2.sp,
                                fontWeight = FontWeight.ExtraBold,
                            ),
                        )
                        Text(
                            text = stringResource(R.string.home_subtitle),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = CreamText.copy(alpha = 0.9f),
                            ),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Opponents Preview Strip
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = FeltCard.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.2f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (prefs.gameFormat == GameFormat.TEAM_2V2) {
                                "Berteman • Tim 2 vs 2"
                            } else {
                                "3 Lawan Komputer"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = if (prefs.gameFormat == GameFormat.TEAM_2V2) EmeraldPositive else CreamText,
                            ),
                        )
                        Text(
                            text = if (prefs.gameFormat == GameFormat.TEAM_2V2) {
                                "Anda & Raka vs Siti & Budi"
                            } else {
                                "Siti • Raka • Budi siap menantang"
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(color = CreamMuted),
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OpponentMiniAvatar(R.drawable.img_avatar_siti, R.string.cd_avatar_siti, 0.dp)
                        OpponentMiniAvatar(
                            R.drawable.img_avatar_raka,
                            R.string.cd_avatar_raka,
                            (-10).dp,
                            borderColor = if (prefs.gameFormat == GameFormat.TEAM_2V2) EmeraldPositive else BrassGold.copy(alpha = 0.85f),
                        )
                        OpponentMiniAvatar(R.drawable.img_avatar_budi, R.string.cd_avatar_budi, (-20).dp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Game Setup Panel
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = FeltCard.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.28f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Game Format Selector (Solo vs Berteman 2v2)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Mode Permainan",
                            style = MaterialTheme.typography.labelLarge.copy(color = BrassGoldBright),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            GameFormat.entries.forEach { format ->
                                val selected = prefs.gameFormat == format
                                val icon = if (format == GameFormat.TEAM_2V2) Icons.Filled.Groups else Icons.Filled.Person
                                SelectableOptionChip(
                                    label = format.label,
                                    icon = icon,
                                    selected = selected,
                                    onClick = { onSelectGameFormat(format) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("format_${format.name.lowercase()}"),
                                )
                            }
                        }
                        Text(
                            text = prefs.gameFormat.description,
                            style = MaterialTheme.typography.bodyMedium.copy(color = CreamMuted),
                        )
                    }

                    // Difficulty Selector
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Tingkat Kesulitan Komputer",
                            style = MaterialTheme.typography.labelLarge.copy(color = BrassGoldBright),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Difficulty.entries.forEach { diff ->
                                val selected = prefs.difficulty == diff
                                val icon = when (diff) {
                                    Difficulty.EASY -> Icons.Filled.Speed
                                    Difficulty.MEDIUM -> Icons.Filled.Star
                                    Difficulty.HARD -> Icons.Filled.Psychology
                                }
                                SelectableOptionChip(
                                    label = diff.label,
                                    icon = icon,
                                    selected = selected,
                                    onClick = { onSelectDifficulty(diff) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("diff_${diff.name.lowercase()}"),
                                )
                            }
                        }
                        Text(
                            text = prefs.difficulty.subtitle,
                            style = MaterialTheme.typography.bodyMedium.copy(color = CreamMuted),
                        )
                    }

                    // Aturan Poin Gaple Summary
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Aturan Poin Otomatis",
                            style = MaterialTheme.typography.labelLarge.copy(color = BrassGoldBright),
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = FeltDeep.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.25f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = "Domi Biasa +1 • Dobel +2 • Caki +3 • Palang +4",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = CreamText,
                                        fontSize = 12.sp,
                                    ),
                                )
                                Text(
                                    text = "Mati Menang +2 • Mati Kalah -5 (Lawan +5 / Seri +2) • Seri -4",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = CreamMuted,
                                        fontSize = 11.sp,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Primary Play CTA
            Button(
                onClick = onStartMatch,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("start_game_button"),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrassGold,
                    contentColor = OnBrass,
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (state.hasActiveMatch) "Mulai Pertandingan Baru" else "Main Sekarang",
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = OnBrass,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Online Multiplayer CTA
            OutlinedButton(
                onClick = onOpenOnline,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("open_online_button"),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, EmeraldPositive.copy(alpha = 0.78f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = EmeraldPositive,
                    containerColor = FeltCard.copy(alpha = 0.78f),
                ),
            ) {
                Icon(
                    imageVector = Icons.Filled.Public,
                    contentDescription = null,
                    tint = EmeraldPositive,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Main Online Bareng Teman",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = EmeraldPositive,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }

            AnimatedVisibility(visible = state.hasActiveMatch) {
                Column {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onResumeMatch,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("resume_game_button"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.5.dp, BrassGold.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = BrassGoldBright,
                            containerColor = FeltCardHigh.copy(alpha = 0.45f),
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Lanjutkan Ronde ${state.roundNumber}",
                            style = MaterialTheme.typography.titleMedium.copy(color = BrassGoldBright),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun OpponentMiniAvatar(
    drawableRes: Int,
    contentDescRes: Int,
    xOffset: androidx.compose.ui.unit.Dp,
    borderColor: Color = BrassGold.copy(alpha = 0.85f),
) {
    Image(
        painter = painterResource(id = drawableRes),
        contentDescription = stringResource(id = contentDescRes),
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .offset(x = xOffset)
            .size(38.dp)
            .clip(CircleShape)
            .border(2.dp, borderColor, CircleShape),
    )
}

@Composable
private fun SelectableOptionChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) TeakLight else FeltDeep.copy(alpha = 0.6f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) BrassGoldBright else BrassGold.copy(alpha = 0.2f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) BrassGoldBright else CreamMuted,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = if (selected) CreamText else CreamMuted,
                    fontSize = 12.sp,
                ),
                maxLines = 1,
            )
        }
    }
}
