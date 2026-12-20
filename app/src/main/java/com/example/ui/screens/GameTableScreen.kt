package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FrontHand
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.BoardLayoutEngine
import com.example.game.BoardSide
import com.example.game.DominoTeams
import com.example.game.DominoTile
import com.example.game.GameUiState
import com.example.game.PlayerSeat
import com.example.ui.components.DominoBackChip
import com.example.ui.components.DominoBoardView
import com.example.ui.components.HandDominoTile
import com.example.ui.components.MiniDominoTile
import com.example.ui.components.computeBoardTransform
import com.example.ui.components.drawDominoFace
import kotlin.math.sin
import com.example.ui.theme.AmberWarn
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
import com.example.ui.theme.OnBrass
import com.example.ui.theme.ScoreNumberStyle
import com.example.ui.theme.TeakDark
import com.example.ui.theme.TeakMid

@Composable
fun GameTableScreen(
    state: GameUiState,
    onBackClick: () -> Unit,
    onTapTile: (DominoTile) -> Unit,
    onChooseSide: (BoardSide) -> Unit,
    onCancelSelection: () -> Unit,
    onPass: () -> Unit,
    onSortHand: () -> Unit,
    onOpenScoreboard: () -> Unit,
    onOpenRules: () -> Unit,
    onToggleSound: () -> Unit,
) {
    BackHandler(onBack = onBackClick)

    val topSeat = state.players[2]    // Raka
    val leftSeat = state.players[1]   // Siti
    val rightSeat = state.players[3]  // Budi
    val humanSeat = state.players[0]  // Anda

    val playableKeys = state.humanLegalMoves.map { it.tile.key }.toSet()
    val density = LocalDensity.current

    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    var boardOrigin by remember { mutableStateOf(Offset.Zero) }
    var boardSize by remember { mutableStateOf(IntSize.Zero) }
    val seatCenters = remember { mutableStateMapOf<Int, Offset>() }

    var activeFlight by remember { mutableStateOf<TileFlight?>(null) }
    val flightProgress = remember { Animatable(0f) }

    LaunchedEffect(state.lastPlacedOrder, state.roundNumber) {
        val order = state.lastPlacedOrder
        if (order <= 0) {
            activeFlight = null
            return@LaunchedEffect
        }
        val chainTile = state.boardChain.firstOrNull { it.placedOrder == order } ?: return@LaunchedEffect
        val layout = BoardLayoutEngine.layout(state.boardChain, state.anchorIndex) ?: return@LaunchedEffect
        val placedPt = layout.tiles.firstOrNull { it.placedOrder == order } ?: return@LaunchedEffect

        if (boardSize.width <= 0 || boardSize.height <= 0) {
            activeFlight = null
            return@LaunchedEffect
        }

        val padPx = with(density) { 14.dp.toPx() }
        val transform = computeBoardTransform(
            layout = layout,
            availW = boardSize.width.toFloat(),
            availH = boardSize.height.toFloat(),
            padPx = padPx,
        )
        val boardCx = boardOrigin.x + boardSize.width / 2f
        val boardCy = boardOrigin.y + boardSize.height / 2f
        val destCenter = Offset(
            x = boardCx + (placedPt.centerX - transform.centerX) * transform.scale,
            y = boardCy + (placedPt.centerY - transform.centerY) * transform.scale,
        )
        val fallbackStart = when (chainTile.placedByPlayerId) {
            1 -> Offset(0f, rootSize.height * 0.45f)
            2 -> Offset(rootSize.width * 0.5f, rootSize.height * 0.12f)
            3 -> Offset(rootSize.width.toFloat(), rootSize.height * 0.45f)
            else -> Offset(rootSize.width * 0.5f, rootSize.height * 0.88f)
        }
        val startCenter = seatCenters[chainTile.placedByPlayerId] ?: fallbackStart

        activeFlight = TileFlight(
            order = order,
            playerId = chainTile.placedByPlayerId,
            startCenter = startCenter,
            destCenter = destCenter,
            destWidth = placedPt.width * transform.scale,
            destHeight = placedPt.height * transform.scale,
            isVertical = placedPt.isVertical,
            pipFirst = placedPt.pipFirst,
            pipSecond = placedPt.pipSecond,
            isHumanMove = chainTile.placedByPlayerId == 0,
        )
        flightProgress.snapTo(0f)
        flightProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = if (chainTile.placedByPlayerId == 0) 360 else 580,
                easing = FastOutSlowInEasing,
            ),
        )
        if (activeFlight?.order == order) {
            activeFlight = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                rootOrigin = coords.positionInRoot()
                rootSize = coords.size
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(FeltCenter, FeltMid, FeltDeep),
                        radius = 1150f,
                    ),
                ),
        ) {
        // --- Top Bar inside status bar insets ---
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(TeakDark.copy(alpha = 0.88f))
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 4.dp, vertical = 2.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("game_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = CreamText,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Ronde ${state.roundNumber}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = BrassGoldBright,
                                fontSize = 14.sp,
                                lineHeight = 16.sp,
                            ),
                        )
                        Text(
                            text = "${state.activeGameFormat.shortLabel} • ${state.activeDifficulty.label}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = CreamMuted,
                                fontSize = 10.sp,
                            ),
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Tappable Scoreboard chip
                    Surface(
                        modifier = Modifier
                            .testTag("game_scoreboard_button")
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onOpenScoreboard),
                        shape = RoundedCornerShape(50),
                        color = FeltCard,
                        border = BorderStroke(
                            1.dp,
                            if (state.isTeamMode) EmeraldPositive.copy(alpha = 0.55f) else BrassGold.copy(alpha = 0.48f),
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = stringResource(R.string.cd_scoreboard),
                                tint = BrassGoldBright,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (state.isTeamMode) {
                                    "K ${state.humanTeamScore} • L ${state.opponentTeamScore}"
                                } else {
                                    "${humanSeat.totalScore}"
                                },
                                style = ScoreNumberStyle.copy(fontSize = 12.sp, color = CreamText),
                            )
                        }
                    }

                    IconButton(
                        onClick = onToggleSound,
                        modifier = Modifier.testTag("game_sound_toggle"),
                    ) {
                        Icon(
                            imageVector = if (state.preferences.soundEnabled) {
                                Icons.AutoMirrored.Filled.VolumeUp
                            } else {
                                Icons.AutoMirrored.Filled.VolumeOff
                            },
                            contentDescription = stringResource(
                                if (state.preferences.soundEnabled) R.string.cd_sound_on else R.string.cd_sound_off,
                            ),
                            tint = if (state.preferences.soundEnabled) BrassGoldBright else CreamMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    IconButton(
                        onClick = onOpenRules,
                        modifier = Modifier.testTag("game_rules_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = stringResource(R.string.cd_rules),
                            tint = CreamText,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        // Brass hairline divider under top rail
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.5.dp)
                .background(BrassGold.copy(alpha = 0.4f)),
        )

        // --- TOP OPPONENT / PARTNER SEAT (Raka) ---
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, start = 12.dp, end = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            HorizontalOpponentSeat(
                seat = topSeat,
                isActive = !state.isRoundOver && state.currentTurnPlayerId == topSeat.id,
                revealHand = state.revealOpponents,
                isTeamMode = state.isTeamMode,
                isPartner = state.isTeamMode && DominoTeams.teamIdForSeat(topSeat.id) == DominoTeams.HUMAN_TEAM_ID,
                displayScore = if (state.isTeamMode) state.humanTeamScore else topSeat.totalScore,
                modifier = Modifier.onGloballyPositioned { coords ->
                    val pos = coords.positionInRoot() - rootOrigin
                    seatCenters[topSeat.id] = Offset(pos.x + coords.size.width / 2f, pos.y + coords.size.height / 2f)
                },
            )
        }

        // --- MIDDLE ARENA: LEFT SEAT + SERPENTINE BOARD + RIGHT SEAT ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left AI Seat (Siti)
            VerticalOpponentSeat(
                seat = leftSeat,
                isActive = !state.isRoundOver && state.currentTurnPlayerId == leftSeat.id,
                revealHand = state.revealOpponents,
                isTeamMode = state.isTeamMode,
                displayScore = if (state.isTeamMode) state.opponentTeamScore else leftSeat.totalScore,
                modifier = Modifier
                    .width(64.dp)
                    .onGloballyPositioned { coords ->
                        val pos = coords.positionInRoot() - rootOrigin
                        seatCenters[leftSeat.id] = Offset(pos.x + coords.size.width / 2f, pos.y + coords.size.height / 2f)
                    },
            )

            // Center Serpentine Felt Board
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .onGloballyPositioned { coords ->
                        boardOrigin = coords.positionInRoot() - rootOrigin
                        boardSize = coords.size
                    },
            ) {
                DominoBoardView(
                    boardChain = state.boardChain,
                    anchorIndex = state.anchorIndex,
                    lastPlacedOrder = state.lastPlacedOrder,
                    selectedTile = state.selectedTile,
                    selectedTileSides = state.selectedTileSides,
                    isPlayerTurn = state.isHumanTurn,
                    mustPlayDoubleSix = state.mustPlayDoubleSix,
                    onTapEndSide = onChooseSide,
                    hideLatestTile = activeFlight != null,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Right AI Seat (Budi)
            VerticalOpponentSeat(
                seat = rightSeat,
                isActive = !state.isRoundOver && state.currentTurnPlayerId == rightSeat.id,
                revealHand = state.revealOpponents,
                isTeamMode = state.isTeamMode,
                displayScore = if (state.isTeamMode) state.opponentTeamScore else rightSeat.totalScore,
                modifier = Modifier
                    .width(64.dp)
                    .onGloballyPositioned { coords ->
                        val pos = coords.positionInRoot() - rootOrigin
                        seatCenters[rightSeat.id] = Offset(pos.x + coords.size.width / 2f, pos.y + coords.size.height / 2f)
                    },
            )
        }

        // --- HUMAN PLAYER DOCK ---
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = TeakDark.copy(alpha = 0.9f),
            border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.38f)),
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(top = 8.dp, bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Floating Side Chooser when tile matches both ends
                AnimatedVisibility(
                    visible = state.selectedTile != null && state.selectedTileSides.size == 2,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                ) {
                    val leftVal = state.leftOpenEnd ?: 0
                    val rightVal = state.rightOpenEnd ?: 0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = { onChooseSide(BoardSide.LEFT) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("choose_left_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrassGold,
                                contentColor = OnBrass,
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Kiri ($leftVal)",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = OnBrass,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }

                        Button(
                            onClick = { onChooseSide(BoardSide.RIGHT) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("choose_right_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrassGold,
                                contentColor = OnBrass,
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                        ) {
                            Text(
                                text = "Kanan ($rightVal)",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = OnBrass,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, modifier = Modifier.size(18.dp))
                        }

                        IconButton(
                            onClick = onCancelSelection,
                            modifier = Modifier.testTag("cancel_selection_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Batal Pilih",
                                tint = CreamMuted,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                // Player status bar + Pass button + Sort button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            state.humanMustPass -> CoralAlert
                                            state.isHumanTurn -> EmeraldPositive
                                            else -> CreamMuted.copy(alpha = 0.45f)
                                        },
                                    ),
                            )
                            Text(
                                text = when {
                                    state.humanMustPass -> "Tidak ada kartu cocok"
                                    state.isHumanTurn && state.isTeamMode -> "Giliran Anda • Tim"
                                    state.isHumanTurn -> "Giliran Anda"
                                    state.isRoundOver -> "Ronde Selesai"
                                    else -> "Giliran ${state.players[state.currentTurnPlayerId].name}..."
                                },
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = if (state.isHumanTurn) BrassGoldBright else CreamText,
                                    fontSize = 14.sp,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = FeltCard,
                                border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.3f)),
                            ) {
                                Text(
                                    text = "Sisa ${humanSeat.handPipSum} titik",
                                    style = ScoreNumberStyle.copy(fontSize = 10.sp, color = CreamMuted),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                        if (state.statusMessage.isNotBlank()) {
                            Text(
                                text = state.statusMessage,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = CreamMuted,
                                    fontSize = 11.sp,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        AnimatedVisibility(visible = state.humanMustPass) {
                            Button(
                                onClick = onPass,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("pass_turn_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CoralAlert,
                                    contentColor = FeltDeep,
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FrontHand,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Lewat",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = FeltDeep,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                            }
                        }

                        IconButton(
                            onClick = onSortHand,
                            modifier = Modifier.testTag("sort_hand_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Sort,
                                contentDescription = stringResource(R.string.cd_sort_hand),
                                tint = BrassGold,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Player's Full Hand Tray (all remaining tiles visible simultaneously)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .padding(horizontal = 10.dp)
                        .onGloballyPositioned { coords ->
                            val pos = coords.positionInRoot() - rootOrigin
                            seatCenters[0] = Offset(pos.x + coords.size.width / 2f, pos.y + coords.size.height / 2f)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    val hand = humanSeat.hand
                    if (hand.isEmpty()) {
                        Text(
                            text = "Kartu Habis — Menang!",
                            style = MaterialTheme.typography.titleMedium.copy(color = BrassGoldBright),
                            modifier = Modifier.padding(vertical = 26.dp),
                        )
                    } else {
                        val gap = 4.dp
                        val tileCount = maxOf(hand.size, 7)
                        val rawTileW = (maxWidth - gap * (tileCount - 1)) / tileCount
                        val tileW: Dp = rawTileW.coerceIn(38.dp, 58.dp)
                        val tileH: Dp = tileW * 1.76f

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 14.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            hand.forEach { tile ->
                                val isPlayable = state.isHumanTurn && tile.key in playableKeys
                                val isSelected = state.selectedTile?.key == tile.key
                                HandDominoTile(
                                    tile = tile,
                                    width = tileW,
                                    height = tileH,
                                    isPlayable = isPlayable,
                                    isSelected = isSelected,
                                    isInteractive = state.isHumanTurn,
                                    onClick = { onTapTile(tile) },
                                )
                            }
                        }
                    }
                }
            }
        }
        }

        // Flying Domino Overlay (shows exact trajectory from player seat to board slot)
        activeFlight?.let { flight ->
            val t = flightProgress.value
            val arcLiftPx = with(density) { (if (flight.isHumanMove) 26.dp else 40.dp).toPx() }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val curX = flight.startCenter.x + (flight.destCenter.x - flight.startCenter.x) * t
                val baseY = flight.startCenter.y + (flight.destCenter.y - flight.startCenter.y) * t
                val lift = sin(t * Math.PI).toFloat()
                val curY = baseY - lift * arcLiftPx

                // Subtle golden motion trail curve locked to the flying tile's exact arc
                val trailPath = Path().apply {
                    moveTo(flight.startCenter.x, flight.startCenter.y)
                    val steps = 20
                    for (i in 1..steps) {
                        val u = (i.toFloat() / steps) * t
                        val px = flight.startCenter.x + (flight.destCenter.x - flight.startCenter.x) * u
                        val py = flight.startCenter.y + (flight.destCenter.y - flight.startCenter.y) * u -
                            sin(u * Math.PI).toFloat() * arcLiftPx
                        lineTo(px, py)
                    }
                }
                drawPath(
                    path = trailPath,
                    color = BrassGoldBright.copy(alpha = (0.58f * (1f - t * 0.45f)).coerceIn(0f, 1f)),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                )

                // Start origin dot pulse
                if (t < 0.7f) {
                    drawCircle(
                        color = BrassGoldBright.copy(alpha = (1f - t / 0.7f) * 0.6f),
                        radius = 7.dp.toPx() * (1f + t * 0.8f),
                        center = flight.startCenter,
                    )
                }

                // Scale lift during flight so AI cards feel easy to read as they travel
                val scaleBoost = if (flight.isHumanMove) 1f + 0.16f * lift else 1f + 0.36f * lift
                val curW = flight.destWidth * scaleBoost
                val curH = flight.destHeight * scaleBoost
                val shadowOffset = (4.dp.toPx() + 14.dp.toPx() * lift)

                // Soft table drop shadow beneath airborne domino
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.28f + 0.14f * lift),
                    topLeft = Offset(curX - curW / 2f + shadowOffset * 0.25f, curY - curH / 2f + shadowOffset),
                    size = Size(curW, curH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                )

                // Glowing aura around the moving tile
                val haloPad = 4.dp.toPx()
                drawRoundRect(
                    color = BrassGoldBright.copy(alpha = 0.32f),
                    topLeft = Offset(curX - curW / 2f - haloPad, curY - curH / 2f - haloPad),
                    size = Size(curW + haloPad * 2f, curH + haloPad * 2f),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                )

                drawDominoFace(
                    topLeft = Offset(curX - curW / 2f, curY - curH / 2f),
                    size = Size(curW, curH),
                    pipFirst = flight.pipFirst,
                    pipSecond = flight.pipSecond,
                    isVertical = flight.isVertical,
                    highlightColor = BrassGoldBright,
                    alpha = 1f,
                    showDepthLip = true,
                )
            }
        }
    }
}

private data class TileFlight(
    val order: Int,
    val playerId: Int,
    val startCenter: Offset,
    val destCenter: Offset,
    val destWidth: Float,
    val destHeight: Float,
    val isVertical: Boolean,
    val pipFirst: Int,
    val pipSecond: Int,
    val isHumanMove: Boolean,
)

@Composable
private fun HorizontalOpponentSeat(
    seat: PlayerSeat,
    isActive: Boolean,
    revealHand: Boolean,
    isTeamMode: Boolean,
    isPartner: Boolean,
    displayScore: Int,
    modifier: Modifier = Modifier,
) {
    val ringColor = when {
        isActive -> BrassGoldBright
        isPartner -> EmeraldPositive.copy(alpha = 0.85f)
        else -> BrassGold.copy(alpha = 0.28f)
    }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AnimatedVisibility(visible = seat.speechBubble != null) {
            SpeechBubbleTag(text = seat.speechBubble.orEmpty())
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isActive) TeakMid else FeltCard.copy(alpha = 0.85f),
            border = BorderStroke(if (isActive || isPartner) 1.8.dp else 1.dp, ringColor),
            shadowElevation = if (isActive) 8.dp else 2.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (seat.avatarRes != null) {
                    Image(
                        painter = painterResource(id = seat.avatarRes),
                        contentDescription = seat.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, ringColor, CircleShape),
                    )
                } else {
                    InitialsAvatarCircle(
                        name = seat.name,
                        borderColor = ringColor,
                        size = 36.dp,
                    )
                }

                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = seat.name,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = if (isActive) BrassGoldBright else CreamText,
                                fontSize = 13.sp,
                                lineHeight = 15.sp,
                            ),
                        )
                        if (isTeamMode && isPartner) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = EmeraldPositive.copy(alpha = 0.22f),
                            ) {
                                Text(
                                    text = "TEMAN",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = EmeraldPositive,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = if (isTeamMode) "Tim: $displayScore" else "Skor: $displayScore",
                        style = ScoreNumberStyle.copy(fontSize = 11.sp, color = CreamMuted),
                    )
                }

                // Tile backs or revealed mini dominoes
                if (revealHand && seat.hand.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        seat.hand.take(7).forEach { tile ->
                            MiniDominoTile(tile = tile, width = 16.dp, height = 30.dp)
                        }
                    }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(seat.hand.size) {
                            DominoBackChip(width = 11.dp, height = 20.dp)
                        }
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "${seat.hand.size}",
                            style = ScoreNumberStyle.copy(fontSize = 12.sp, color = BrassGoldBright),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VerticalOpponentSeat(
    seat: PlayerSeat,
    isActive: Boolean,
    revealHand: Boolean,
    isTeamMode: Boolean,
    displayScore: Int,
    modifier: Modifier = Modifier,
) {
    val ringColor = when {
        isActive -> BrassGoldBright
        isTeamMode -> CoralAlert.copy(alpha = 0.55f)
        else -> BrassGold.copy(alpha = 0.28f)
    }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AnimatedVisibility(visible = seat.speechBubble != null) {
            SpeechBubbleTag(text = seat.speechBubble.orEmpty())
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isActive) TeakMid else FeltCard.copy(alpha = 0.85f),
            border = BorderStroke(if (isActive) 2.dp else 1.dp, ringColor),
            shadowElevation = if (isActive) 8.dp else 2.dp,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (seat.avatarRes != null) {
                    Image(
                        painter = painterResource(id = seat.avatarRes),
                        contentDescription = seat.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, ringColor, CircleShape),
                    )
                } else {
                    InitialsAvatarCircle(
                        name = seat.name,
                        borderColor = ringColor,
                        size = 38.dp,
                    )
                }

                Text(
                    text = seat.name,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = if (isActive) BrassGoldBright else CreamText,
                        fontSize = 11.sp,
                    ),
                    maxLines = 1,
                )

                if (isTeamMode) {
                    Text(
                        text = "LAWAN",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = CoralAlert,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }

                Text(
                    text = "$displayScore",
                    style = ScoreNumberStyle.copy(fontSize = 12.sp, color = BrassGold),
                )

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = FeltDeep.copy(alpha = 0.7f),
                ) {
                    Text(
                        text = if (revealHand) "${seat.handPipSum}t" else "${seat.hand.size} kartu",
                        style = ScoreNumberStyle.copy(fontSize = 9.sp, color = CreamText),
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }

                // Arranged opponent cards in a single line (closed backs during play, sorted faces on reveal)
                if (seat.hand.isNotEmpty()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        seat.hand.take(7).forEach { tile ->
                            if (revealHand) {
                                MiniDominoTile(
                                    tile = tile,
                                    width = 34.dp,
                                    height = 19.dp,
                                    isVertical = false,
                                )
                            } else {
                                DominoBackChip(width = 24.dp, height = 13.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeechBubbleTag(text: String) {
    val isPass = text.contains("Lewat", ignoreCase = true)
    val isSpecial = text.contains("Balak", ignoreCase = true) || text.contains("Menang", ignoreCase = true)
    val bg = when {
        isPass -> CoralAlert
        isSpecial -> BrassGoldBright
        else -> EmeraldPositive
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = bg,
        shadowElevation = 4.dp,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(
                color = FeltDeep,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
            ),
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun InitialsAvatarCircle(
    name: String,
    borderColor: Color,
    size: Dp,
) {
    val initial = name.trim().firstOrNull()?.uppercase() ?: "P"
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(TeakDark)
            .border(1.5.dp, borderColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.titleMedium.copy(
                color = BrassGoldBright,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
            ),
        )
    }
}

