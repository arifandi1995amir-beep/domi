package com.example.online

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.DominoPreferencesRepository
import com.example.data.PlayerProfile
import com.example.game.DominoTeams
import com.example.game.GameFormat
import com.example.ui.components.EditPlayerProfileDialog
import com.example.ui.components.PlayerProfileCard
import com.example.ui.screens.ExitConfirmDialog
import com.example.ui.screens.GameTableScreen
import com.example.ui.screens.RoundResultDialog
import com.example.ui.screens.RulesDialog
import com.example.ui.screens.ScoreboardDialog
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CreamMuted
import com.example.ui.theme.CreamText
import com.example.ui.theme.DividerSubtle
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
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@Composable
fun OnlineEntryScreen(
    soundEnabled: Boolean,
    onBackHome: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsRepo = remember(context) { DominoPreferencesRepository(context.applicationContext) }
    val profile by prefsRepo.profileFlow.collectAsStateWithLifecycle(initialValue = PlayerProfile())

    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var showProfileEditor by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        prefsRepo.ensurePlayerCode()
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            isSigningIn = true
            val user = GoogleAuthHelper.attemptAutoSignIn(context)
            if (user != null) {
                currentUser = user
            }
            isSigningIn = false
        }
    }

    val effectiveProfile = if (profile.nickname.isBlank() && currentUser != null) {
        profile.copy(nickname = GoogleAuthHelper.safeDisplayName(currentUser))
    } else {
        profile
    }

    val user = currentUser
    if (user == null) {
        OnlineAuthScreen(
            profile = effectiveProfile,
            isSigningIn = isSigningIn,
            errorMessage = authError,
            onEditProfile = { showProfileEditor = true },
            onBack = onBackHome,
            onSignInClick = {
                if (isSigningIn) return@OnlineAuthScreen
                scope.launch {
                    isSigningIn = true
                    authError = null
                    when (val result = GoogleAuthHelper.signInInteractive(context)) {
                        is GoogleAuthResult.Success -> {
                            currentUser = result.user
                            if (profile.nickname.isBlank()) {
                                prefsRepo.updateProfileNickname(GoogleAuthHelper.safeDisplayName(result.user))
                            }
                        }
                        GoogleAuthResult.Cancelled -> Unit
                        GoogleAuthResult.NoCredential -> {
                            authError = "Tidak ada akun Google yang tersedia di perangkat ini."
                        }
                        is GoogleAuthResult.Error -> {
                            authError = result.message
                        }
                    }
                    isSigningIn = false
                }
            },
        )
    } else {
        key(user.uid) {
            val vm: OnlineDominoViewModel = viewModel(
                key = "online_${user.uid}",
                factory = viewModelFactory {
                    initializer {
                        OnlineDominoViewModel(
                            repository = OnlineDominoRepository(context.applicationContext),
                            leaderboardRepository = OnlineLeaderboardRepository(context.applicationContext),
                            currentUserId = user.uid,
                            initialUserName = effectiveProfile.displayName,
                            initialPlayerCode = effectiveProfile.playerCode,
                            initialSoundEnabled = soundEnabled,
                        )
                    }
                },
            )
            LaunchedEffect(effectiveProfile.displayName, effectiveProfile.playerCode) {
                vm.updateIdentity(effectiveProfile.displayName, effectiveProfile.playerCode)
            }
            OnlineAuthenticatedFlow(
                vm = vm,
                profile = effectiveProfile,
                onEditProfile = { showProfileEditor = true },
                onBackHome = onBackHome,
                onSignOut = {
                    scope.launch {
                        vm.closeRoomViewKeepMembership()
                        GoogleAuthHelper.signOut(context)
                        currentUser = null
                    }
                },
            )
        }
    }

    if (showProfileEditor) {
        EditPlayerProfileDialog(
            profile = effectiveProfile,
            onSave = { name, presetId, photoPath ->
                scope.launch {
                    prefsRepo.updateProfileNickname(name)
                    prefsRepo.updateProfileAvatarPreset(presetId)
                    prefsRepo.updateProfilePhotoPath(photoPath)
                }
                showProfileEditor = false
            },
            onDismiss = { showProfileEditor = false },
        )
    }
}

@Composable
private fun OnlineAuthenticatedFlow(
    vm: OnlineDominoViewModel,
    profile: PlayerProfile,
    onEditProfile: () -> Unit,
    onBackHome: () -> Unit,
    onSignOut: () -> Unit,
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val room = state.activeRoom

    if (state.showLeaderboard) {
        OnlineLeaderboardScreen(
            currentUserId = vm.currentUserId,
            selectedTab = state.selectedLeaderboardTab,
            entries = state.leaderboardEntries,
            isLoading = state.isLeaderboardLoading,
            errorMessage = state.leaderboardError,
            onSelectTab = vm::selectLeaderboardTab,
            onBack = vm::closeLeaderboard,
        )
        return
    }

    if (room == null) {
        OnlineLobbyScreen(
            profile = profile,
            onEditProfile = onEditProfile,
            state = state,
            onBack = onBackHome,
            onSignOut = onSignOut,
            onSelectFormat = vm::setSelectedFormat,
            onJoinCodeChanged = vm::updateJoinCode,
            onCreateRoom = vm::createRoom,
            onJoinRoom = { vm.joinRoom() },
            onOpenRoom = vm::openExistingRoom,
            onOpenLeaderboard = { vm.openLeaderboard() },
            onDismissMessage = vm::clearMessages,
        )
        return
    }

    if (room.parsedStatus == OnlineRoomStatus.WAITING) {
        OnlineWaitingRoomScreen(
            room = room,
            myUid = vm.currentUserId,
            isBusy = state.isBusy,
            errorMessage = state.errorMessage,
            onStartMatch = vm::startOrNextRound,
            onBackToLobby = vm::closeRoomViewKeepMembership,
            onLeaveOrDeleteRoom = vm::leaveActiveRoom,
        )
        return
    }

    val gameState = state.asGameUiState(vm.currentUserId)
    if (gameState != null) {
        GameTableScreen(
            state = gameState,
            onBackClick = { vm.setShowExitConfirm(true) },
            onTapTile = vm::onLocalTapTile,
            onChooseSide = vm::onLocalChooseSide,
            onCancelSelection = vm::cancelSelection,
            onPass = vm::onLocalPass,
            onSortHand = vm::toggleSortHand,
            onOpenScoreboard = { vm.setShowScoreboard(true) },
            onOpenRules = { vm.setShowRules(true) },
            onToggleSound = vm::toggleSound,
        )

        val summary = gameState.roundSummary
        if (summary != null && gameState.showRoundResultDialog && !gameState.showScoreboardDialog) {
            val isHost = room.isHost(vm.currentUserId)
            val hostName = room.seatNames.getOrElse(0) { "Host" }.ifBlank { "Host" }
            RoundResultDialog(
                summary = summary,
                onNextRound = vm::startOrNextRound,
                onReturnHome = vm::closeRoomViewKeepMembership,
                onOpenFullScoreboard = { vm.setShowScoreboard(true) },
                canStartNextRound = isHost,
                waitingMessage = "Menunggu $hostName memulai ronde berikutnya...",
                exitLabel = "Lobi",
            )
        }

        if (gameState.showScoreboardDialog) {
            ScoreboardDialog(
                players = gameState.players,
                roundHistory = gameState.roundHistory,
                scoringMode = gameState.activeScoringMode,
                targetScore = 0,
                gameFormat = gameState.activeGameFormat,
                teamScores = gameState.teamScores,
                onDismiss = { vm.setShowScoreboard(false) },
            )
        }

        if (gameState.showRulesDialog) {
            RulesDialog(onDismiss = { vm.setShowRules(false) })
        }

        if (gameState.showExitConfirmDialog) {
            ExitConfirmDialog(
                onConfirmExit = vm::closeRoomViewKeepMembership,
                onDismiss = { vm.setShowExitConfirm(false) },
            )
        }
    }
}

@Composable
private fun OnlineAuthScreen(
    profile: PlayerProfile,
    isSigningIn: Boolean,
    errorMessage: String?,
    onEditProfile: () -> Unit,
    onBack: () -> Unit,
    onSignInClick: () -> Unit,
) {
    BackHandler(onBack = onBack)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(FeltCenter, FeltMid, FeltDeep), radius = 1200f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("online_auth_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = CreamText)
                }
                Text(
                    text = "Profil & Mode Online",
                    style = MaterialTheme.typography.titleLarge.copy(color = BrassGoldBright),
                )
            }

            PlayerProfileCard(
                profile = profile,
                onEditClick = onEditProfile,
            )

            Spacer(modifier = Modifier.height(6.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = FeltCard.copy(alpha = 0.94f),
                border = BorderStroke(1.5.dp, BrassGold.copy(alpha = 0.45f)),
                shadowElevation = 10.dp,
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = BrassGold.copy(alpha = 0.18f),
                        modifier = Modifier.size(58.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Public,
                                contentDescription = null,
                                tint = BrassGoldBright,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }

                    Text(
                        text = "Main Bareng Teman",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            color = BrassGoldBright,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                        textAlign = TextAlign.Center,
                    )

                    Text(
                        text = "Atur nama, foto, dan kode unik aplikasi Anda di atas. Untuk keamanan server daring & papan peringkat, hubungkan sekali dengan Google (masuk otomatis untuk kunjungan berikutnya).",
                        style = MaterialTheme.typography.bodyMedium.copy(color = CreamMuted),
                        textAlign = TextAlign.Center,
                    )

                    if (errorMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CoralAlert.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, CoralAlert.copy(alpha = 0.45f)),
                        ) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodyMedium.copy(color = CoralAlert),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }

                    Button(
                        onClick = onSignInClick,
                        enabled = !isSigningIn,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("google_sign_in_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrassGold,
                            contentColor = OnBrass,
                        ),
                    ) {
                        if (isSigningIn) {
                            CircularProgressIndicator(
                                color = OnBrass,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Menghubungkan...", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Filled.Login, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Masuk dengan Google",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = OnBrass,
                                    fontWeight = FontWeight.ExtraBold,
                                ),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1.2f))
        }
    }
}

@Composable
private fun OnlineLobbyScreen(
    profile: PlayerProfile,
    onEditProfile: () -> Unit,
    state: OnlineLobbyUiState,
    onBack: () -> Unit,
    onSignOut: () -> Unit,
    onSelectFormat: (GameFormat) -> Unit,
    onJoinCodeChanged: (String) -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoom: () -> Unit,
    onOpenRoom: (String) -> Unit,
    onOpenLeaderboard: () -> Unit,
    onDismissMessage: () -> Unit,
) {
    BackHandler(onBack = onBack)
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("online_lobby_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = CreamText)
                    }
                    Column {
                        Text(
                            text = "Lobi Online",
                            style = MaterialTheme.typography.titleLarge.copy(color = BrassGoldBright),
                        )
                        Text(
                            text = "Halo, ${profile.displayName}",
                            style = MaterialTheme.typography.bodyMedium.copy(color = CreamMuted),
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenLeaderboard,
                        modifier = Modifier.testTag("open_online_leaderboard_icon"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = "Peringkat Online",
                            tint = BrassGoldBright,
                        )
                    }
                    IconButton(onClick = onSignOut, modifier = Modifier.testTag("online_sign_out_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Keluar akun Google",
                            tint = CoralAlert,
                        )
                    }
                }
            }

            PlayerProfileCard(
                profile = profile,
                onEditClick = onEditProfile,
            )

            // Prominent Leaderboard Banner
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenLeaderboard)
                    .testTag("open_online_leaderboard_button"),
                shape = RoundedCornerShape(16.dp),
                color = TeakDark,
                border = BorderStroke(1.2.dp, BrassGold.copy(alpha = 0.6f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = BrassGold.copy(alpha = 0.2f),
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = null,
                                tint = BrassGoldBright,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Peringkat Online",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = BrassGoldBright,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        Text(
                            text = "Menang harian, bulanan, tahunan & terbanyak kalah",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = CreamMuted,
                                fontSize = 11.sp,
                            ),
                        )
                    }
                    Text(
                        text = "Lihat",
                        style = MaterialTheme.typography.labelLarge.copy(color = EmeraldPositive),
                    )
                }
            }

            state.errorMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CoralAlert.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, CoralAlert.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onDismissMessage),
                ) {
                    Text(
                        text = msg,
                        color = CoralAlert,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            // Create Room Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = FeltCard.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.35f)),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Buat Ruang Baru",
                        style = MaterialTheme.typography.titleMedium.copy(color = BrassGoldBright),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GameFormat.entries.forEach { format ->
                            val selected = state.selectedFormat == format
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectFormat(format) }
                                    .testTag("online_format_${format.name.lowercase()}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) TeakLight else FeltDeep.copy(alpha = 0.6f),
                                border = BorderStroke(
                                    if (selected) 1.5.dp else 1.dp,
                                    if (selected) BrassGoldBright else BrassGold.copy(alpha = 0.22f),
                                ),
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = if (format == GameFormat.TEAM_2V2) Icons.Filled.Groups else Icons.Filled.Person,
                                        contentDescription = null,
                                        tint = if (selected) BrassGoldBright else CreamMuted,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = format.shortLabel,
                                        color = if (selected) CreamText else CreamMuted,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = onCreateRoom,
                        enabled = !state.isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("create_room_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrassGold,
                            contentColor = OnBrass,
                        ),
                    ) {
                        Icon(Icons.Filled.AddCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (state.isBusy) "Membuat Ruang..." else "Buat Meja Online",
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }

            // Join Room Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = FeltCard.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.3f)),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Gabung dengan Kode Ruang",
                        style = MaterialTheme.typography.titleMedium.copy(color = BrassGoldBright),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = state.joinCodeInput,
                            onValueChange = onJoinCodeChanged,
                            singleLine = true,
                            placeholder = { Text("CONTOH: AB12CD", color = CreamMuted.copy(alpha = 0.6f)) },
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BrassGoldBright,
                                unfocusedBorderColor = BrassGold.copy(alpha = 0.35f),
                                focusedTextColor = CreamText,
                                unfocusedTextColor = CreamText,
                                cursorColor = BrassGoldBright,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("join_room_code_input"),
                        )
                        Button(
                            onClick = onJoinRoom,
                            enabled = !state.isBusy && state.joinCodeInput.length == 6,
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("join_room_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldPositive,
                                contentColor = FeltDeep,
                            ),
                            contentPadding = PaddingValues(horizontal = 18.dp),
                        ) {
                            Text("Gabung", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Active Rooms List
            if (state.myRooms.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Ruang Aktif Anda",
                        style = MaterialTheme.typography.titleMedium.copy(color = BrassGoldBright),
                    )
                    state.myRooms.forEach { room ->
                        val statusText = when (room.parsedStatus) {
                            OnlineRoomStatus.WAITING -> "Menunggu (${room.memberUids.size}/4)"
                            OnlineRoomStatus.PLAYING -> "Ronde ${room.roundNumber} • Berlangsung"
                            OnlineRoomStatus.ROUND_OVER -> "Ronde ${room.roundNumber} selesai"
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onOpenRoom(room.roomCode) }
                                .testTag("room_item_${room.roomCode}"),
                            shape = RoundedCornerShape(16.dp),
                            color = FeltCardHigh.copy(alpha = 0.86f),
                            border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.3f)),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text(
                                        text = "Kode: ${room.roomCode}",
                                        style = ScoreNumberStyle.copy(fontSize = 16.sp, color = BrassGoldBright),
                                    )
                                    Text(
                                        text = "${room.parsedFormat.shortLabel} • $statusText",
                                        style = MaterialTheme.typography.bodyMedium.copy(color = CreamMuted),
                                    )
                                }
                                Text(
                                    text = "Masuk",
                                    style = MaterialTheme.typography.labelLarge.copy(color = EmeraldPositive),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnlineWaitingRoomScreen(
    room: OnlineRoom,
    myUid: String,
    isBusy: Boolean,
    errorMessage: String?,
    onStartMatch: () -> Unit,
    onBackToLobby: () -> Unit,
    onLeaveOrDeleteRoom: () -> Unit,
) {
    BackHandler(onBack = onBackToLobby)
    val context = LocalContext.current
    val isHost = room.isHost(myUid)
    val isTeam = room.parsedFormat == GameFormat.TEAM_2V2
    var copiedNotice by remember { mutableStateOf(false) }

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBackToLobby) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali ke Lobi", tint = CreamText)
                    }
                    Text(
                        text = "Ruang Tunggu",
                        style = MaterialTheme.typography.titleLarge.copy(color = BrassGoldBright),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = TeakMid,
                    border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.45f)),
                ) {
                    Text(
                        text = room.parsedFormat.shortLabel,
                        style = MaterialTheme.typography.labelLarge.copy(color = BrassGoldBright),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
            }

            // Room Code Share Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = TeakDark,
                border = BorderStroke(1.5.dp, BrassGold),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Bagikan kode ini ke teman",
                        style = MaterialTheme.typography.bodyMedium.copy(color = CreamMuted),
                    )
                    Text(
                        text = room.roomCode,
                        style = ScoreNumberStyle.copy(
                            fontSize = 32.sp,
                            letterSpacing = 6.sp,
                            color = BrassGoldBright,
                        ),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Kode Ruang", room.roomCode))
                                copiedNotice = true
                            },
                            modifier = Modifier.height(48.dp).testTag("copy_room_code_button"),
                            border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.6f)),
                        ) {
                            Icon(Icons.Filled.ContentCopy, null, tint = BrassGoldBright, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (copiedNotice) "Tersalin!" else "Salin", color = BrassGoldBright)
                        }
                        OutlinedButton(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Ayo main Domino Gaple bareng! Masuk ke ruang dengan kode: ${room.roomCode}",
                                    )
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Bagikan kode ruang"))
                            },
                            modifier = Modifier.height(48.dp).testTag("share_room_code_button"),
                            border = BorderStroke(1.dp, EmeraldPositive.copy(alpha = 0.65f)),
                        ) {
                            Icon(Icons.Filled.Share, null, tint = EmeraldPositive, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Bagikan", color = EmeraldPositive)
                        }
                    }
                }
            }

            // 4 Seat Cards
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Pemain di Meja (${room.memberUids.size}/4)",
                    style = MaterialTheme.typography.titleMedium.copy(color = BrassGoldBright),
                )
                for (seat in 0..3) {
                    val uid = room.seatUids.getOrElse(seat) { "" }
                    val filled = uid.isNotBlank()
                    val name = room.seatNames.getOrElse(seat) { "" }.ifBlank {
                        "${OnlineDominoCodec.botNameForSeat(seat)} (Komputer saat mulai)"
                    }
                    val teamTag = if (isTeam) {
                        if (DominoTeams.teamIdForSeat(seat) == 0) "Tim A" else "Tim B"
                    } else {
                        null
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = if (filled) FeltCard else FeltDeep.copy(alpha = 0.55f),
                        border = BorderStroke(
                            1.dp,
                            if (uid == myUid) BrassGoldBright else if (filled) EmeraldPositive.copy(alpha = 0.5f) else DividerSubtle,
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
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(if (filled) TeakMid else FeltCard)
                                        .border(1.dp, if (filled) BrassGold else DividerSubtle, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (filled) Icons.Filled.Person else Icons.Filled.SmartToy,
                                        contentDescription = null,
                                        tint = if (filled) BrassGoldBright else CreamMuted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Column {
                                    Text(
                                        text = when {
                                            uid == myUid -> "$name (Anda)"
                                            else -> name
                                        },
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            color = if (filled) CreamText else CreamMuted,
                                            fontSize = 14.sp,
                                        ),
                                    )
                                    Text(
                                        text = if (seat == 0) "Pembuat Ruang" else if (filled) "Siap bermain" else "Kursi kosong",
                                        style = MaterialTheme.typography.bodyMedium.copy(color = CreamMuted, fontSize = 11.sp),
                                    )
                                }
                            }
                            if (teamTag != null) {
                                Text(
                                    text = teamTag,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = if (DominoTeams.teamIdForSeat(seat) == 0) EmeraldPositive else BrassGoldBright,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            errorMessage?.let { msg ->
                Text(text = msg, color = CoralAlert, style = MaterialTheme.typography.bodyMedium)
            }

            Text(
                text = "Kursi kosong akan otomatis diisi pemain komputer saat pembuat ruang menekan Mulai.",
                style = MaterialTheme.typography.bodyMedium.copy(color = CreamMuted),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            if (isHost) {
                Button(
                    onClick = onStartMatch,
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("start_online_match_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = OnBrass),
                ) {
                    Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isBusy) "Membagikan Kartu..." else "Mulai Permainan",
                        style = MaterialTheme.typography.titleMedium.copy(color = OnBrass, fontWeight = FontWeight.ExtraBold),
                    )
                }
            } else {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = FeltDeep.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.35f)),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Menunggu pembuat ruang memulai...",
                            style = MaterialTheme.typography.titleMedium.copy(color = BrassGoldBright),
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onLeaveOrDeleteRoom,
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("leave_online_room_button"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, CoralAlert.copy(alpha = 0.6f)),
            ) {
                Text(
                    text = if (isHost) "Tutup Ruang" else "Keluar dari Ruang",
                    color = CoralAlert,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
