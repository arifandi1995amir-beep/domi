package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.game.AppScreen
import com.example.game.DominoGameViewModel
import com.example.game.HapticCue
import com.example.online.OnlineEntryScreen
import com.example.ui.screens.ExitConfirmDialog
import com.example.ui.screens.GameTableScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.RoundResultDialog
import com.example.ui.screens.RulesDialog
import com.example.ui.screens.ScoreboardDialog
import com.example.ui.screens.StatsScreen
import com.example.ui.theme.DominoGapleTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            DominoGapleTheme {
                val vm: DominoGameViewModel = viewModel()
                val state by vm.uiState.collectAsStateWithLifecycle()
                val haptics = LocalHapticFeedback.current

                LaunchedEffect(state.hapticEventId) {
                    if (state.hapticEventId == 0L || !state.preferences.hapticsEnabled) return@LaunchedEffect
                    val type = when (state.hapticCue) {
                        HapticCue.PLAY -> HapticFeedbackType.TextHandleMove
                        HapticCue.PASS -> HapticFeedbackType.LongPress
                        HapticCue.WIN -> HapticFeedbackType.LongPress
                        HapticCue.ERROR -> HapticFeedbackType.TextHandleMove
                    }
                    haptics.performHapticFeedback(type)
                }

                Crossfade(
                    targetState = state.currentScreen,
                    animationSpec = tween(220),
                    label = "screenTransition",
                ) { screen ->
                    when (screen) {
                        AppScreen.HOME -> HomeScreen(
                            state = state,
                            onSelectGameFormat = vm::setGameFormat,
                            onSelectDifficulty = vm::setDifficulty,
                            onSelectScoringMode = vm::setScoringMode,
                            onSelectTargetScore = vm::setTargetScore,
                            onStartMatch = vm::startNewMatch,
                            onResumeMatch = vm::resumeActiveMatch,
                            onOpenOnline = vm::openOnline,
                            onOpenStats = vm::openStats,
                            onOpenRules = { vm.setShowRules(true) },
                            onToggleSound = vm::toggleSound,
                        )

                        AppScreen.GAME -> GameTableScreen(
                            state = state,
                            onBackClick = {
                                if (state.hasActiveMatch && !state.isRoundOver) {
                                    vm.setShowExitConfirm(true)
                                } else {
                                    vm.returnHome()
                                }
                            },
                            onTapTile = vm::onHumanTapTile,
                            onChooseSide = vm::onHumanChooseSide,
                            onCancelSelection = vm::cancelSelection,
                            onPass = vm::onHumanPass,
                            onSortHand = vm::toggleSortHand,
                            onOpenScoreboard = { vm.setShowScoreboard(true) },
                            onOpenRules = { vm.setShowRules(true) },
                            onToggleSound = vm::toggleSound,
                        )

                        AppScreen.STATS -> StatsScreen(
                            stats = state.stats,
                            onBack = vm::returnHome,
                            onResetStats = vm::resetAllStats,
                        )

                        AppScreen.ONLINE -> OnlineEntryScreen(
                            soundEnabled = state.preferences.soundEnabled,
                            onBackHome = vm::returnHome,
                        )
                    }
                }

                // Active Round Result Overlay
                val roundSummary = state.roundSummary
                if (state.currentScreen == AppScreen.GAME && roundSummary != null && state.showRoundResultDialog && !state.showScoreboardDialog) {
                    RoundResultDialog(
                        summary = roundSummary,
                        onNextRound = vm::startNextRound,
                        onReturnHome = vm::returnHome,
                        onOpenFullScoreboard = { vm.setShowScoreboard(true) },
                    )
                }

                if (state.showScoreboardDialog) {
                    ScoreboardDialog(
                        players = state.players,
                        roundHistory = state.roundHistory,
                        scoringMode = state.activeScoringMode,
                        targetScore = state.activeTargetScore,
                        gameFormat = state.activeGameFormat,
                        teamScores = state.teamScores,
                        onDismiss = { vm.setShowScoreboard(false) },
                    )
                }

                if (state.showRulesDialog) {
                    RulesDialog(onDismiss = { vm.setShowRules(false) })
                }

                if (state.showExitConfirmDialog) {
                    ExitConfirmDialog(
                        onConfirmExit = vm::returnHome,
                        onDismiss = { vm.setShowExitConfirm(false) },
                    )
                }
            }
        }
    }
}
