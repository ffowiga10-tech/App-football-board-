package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.AiCoachViewModel
import com.example.ai.CoachMatchContext
import com.example.data.AppScreen
import com.example.data.GameMode
import com.example.data.MatchPhase
import com.example.data.StadiumCatalog
import com.example.firebase.attemptAutoSignIn
import com.example.firebase.authStateFlow
import com.example.firebase.configureAppCheck
import com.example.firebase.onGoogleSignInClicked
import com.example.firebase.signOutFromGoogle
import com.example.ui.HapticCue
import com.example.ui.PitchViewModel
import com.example.ui.screens.AiCoachDialog
import com.example.ui.screens.GameScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MatchSetupSheet
import com.example.ui.screens.OnlineLobbyScreen
import com.example.ui.screens.StadiumsScreen
import com.example.ui.screens.UnifiedSettingsDialog
import com.example.ui.theme.Pitch3DTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase operations.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            Pitch3DTheme {
                val vm: PitchViewModel = viewModel()
                val coachVm: AiCoachViewModel = viewModel()
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                val credentialManager = remember { CredentialManager.create(context) }

                val screen by vm.screen.collectAsStateWithLifecycle()
                val prefs by vm.preferences.collectAsStateWithLifecycle()
                val stats by vm.stats.collectAsStateWithLifecycle()
                val config by vm.config.collectAsStateWithLifecycle()
                val snapshot by vm.snapshot.collectAsStateWithLifecycle()
                val camTilt by vm.camTilt.collectAsStateWithLifecycle()
                val camYaw by vm.camYaw.collectAsStateWithLifecycle()
                val camZoom by vm.camZoom.collectAsStateWithLifecycle()
                val pulsePhase by vm.pulsePhase.collectAsStateWithLifecycle()

                val onlineProfile by vm.onlineProfile.collectAsStateWithLifecycle()
                val onlineMatch by vm.onlineMatch.collectAsStateWithLifecycle()
                val onlineMessages by vm.onlineMessages.collectAsStateWithLifecycle()
                val floatingEmojis by vm.floatingEmojis.collectAsStateWithLifecycle()
                val isOnlineBusy by vm.isOnlineBusy.collectAsStateWithLifecycle()
                val onlineError by vm.onlineError.collectAsStateWithLifecycle()
                val unreadChatCount by vm.unreadChatCount.collectAsStateWithLifecycle()
                val chatDrawerOpen by vm.chatDrawerOpen.collectAsStateWithLifecycle()
                val adLoadState by vm.adLoadState.collectAsStateWithLifecycle()
                val lastMatchEarnedCoin by vm.lastMatchEarnedCoin.collectAsStateWithLifecycle()
                val stadiumMessage by vm.stadiumMessage.collectAsStateWithLifecycle()
                val isStadiumBusy by vm.isStadiumBusy.collectAsStateWithLifecycle()

                val equippedStadium = remember(onlineProfile?.equippedStadiumId) {
                    StadiumCatalog.byId(onlineProfile?.equippedStadiumId)
                }
                val coinBalance = onlineProfile?.coins ?: 0L

                val currentUser by remember { Firebase.auth.authStateFlow() }
                    .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

                val coachMessages by coachVm.messages.collectAsStateWithLifecycle()
                val coachUiState by coachVm.uiState.collectAsStateWithLifecycle()

                var pendingSetupMode by remember { mutableStateOf<GameMode?>(null) }
                var showSettingsDialog by remember { mutableStateOf(false) }
                var showAiCoachDialog by remember { mutableStateOf(false) }
                var authError by remember { mutableStateOf<String?>(null) }
                val openSettings = {
                    vm.pauseForSettings()
                    showSettingsDialog = true
                }
                val openAiCoach = {
                    vm.pauseForSettings()
                    showAiCoachDialog = true
                }

                val haptics = LocalHapticFeedback.current

                // Restore Google session silently on startup and preload AdMob rewarded ad
                LaunchedEffect(Unit) {
                    vm.adManager.initializeAndPreload()
                    attemptAutoSignIn(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = { vm.onUserSignedIn() },
                        onUnauthenticated = {},
                        scope = scope
                    )
                }

                // 60fps real-time physics & 3D animation frame clock
                LaunchedEffect(Unit) {
                    var lastNanos = 0L
                    while (true) {
                        withFrameNanos { frameNanos ->
                            if (lastNanos != 0L) {
                                val dtSec = (frameNanos - lastNanos) / 1_000_000_000f
                                vm.onFrame(dtSec)
                            }
                            lastNanos = frameNanos
                        }
                    }
                }

                // Haptic feedback collector
                LaunchedEffect(Unit) {
                    vm.haptics.collect { cue ->
                        when (cue) {
                            HapticCue.GOAL, HapticCue.POST, HapticCue.FLICK ->
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            HapticCue.SELECT, HapticCue.KICK, HapticCue.LIGHT_TICK ->
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                }

                when (screen) {
                    AppScreen.HOME -> {
                        HomeScreen(
                            snapshot = snapshot,
                            selectedTheme = prefs.boardTheme,
                            selectedBoardMode = prefs.boardMode,
                            graphicsQuality = prefs.graphicsQuality,
                            equippedStadium = equippedStadium,
                            coins = coinBalance,
                            isSignedIn = currentUser != null,
                            userDisplayName = currentUser?.displayName,
                            tiltDeg = camTilt,
                            yawDeg = camYaw,
                            zoom = camZoom,
                            pulsePhase = pulsePhase,
                            onSelectTheme = { vm.setBoardTheme(it) },
                            onSelectBoardMode = { vm.setBoardMode(it) },
                            onPlayClick = { mode -> pendingSetupMode = mode },
                            onOpenOnlineLobby = { vm.openOnlineLobby() },
                            onOpenStadiums = { vm.openStadiums() },
                            onOpenAiCoach = openAiCoach,
                            onOpenSettings = openSettings
                        )
                    }

                    AppScreen.STADIUMS -> {
                        StadiumsScreen(
                            snapshot = snapshot,
                            selectedTheme = prefs.boardTheme,
                            graphicsQuality = prefs.graphicsQuality,
                            tiltDeg = camTilt,
                            yawDeg = camYaw,
                            zoom = camZoom,
                            pulsePhase = pulsePhase,
                            isSignedIn = currentUser != null,
                            profile = onlineProfile,
                            adLoadState = adLoadState,
                            isUsingTestAds = vm.adManager.isUsingTestAds,
                            isBusy = isStadiumBusy,
                            statusMessage = stadiumMessage,
                            onEquip = { spec -> vm.equipStadium(spec.id) },
                            onUnlockWithCoins = { spec -> vm.unlockStadiumWithCoins(spec) },
                            onWatchAdForCoin = {
                                val act = context.findActivity()
                                if (act == null) {
                                    vm.showStadiumNotice("Unable to open ad screen.")
                                } else {
                                    vm.adManager.showRewardedAd(
                                        activity = act,
                                        onRewardEarned = { vm.onAdEarnedCoin() },
                                        onDismissedWithoutReward = {
                                            vm.showStadiumNotice("Finish the video to earn +1 Coin.")
                                        },
                                        onUnavailable = { msg -> vm.showStadiumNotice(msg) }
                                    )
                                }
                            },
                            onWatchAdForStadium = { spec ->
                                val act = context.findActivity()
                                if (act == null) {
                                    vm.showStadiumNotice("Unable to open ad screen.")
                                } else {
                                    vm.adManager.showRewardedAd(
                                        activity = act,
                                        onRewardEarned = { vm.onAdEarnedForStadium(spec) },
                                        onDismissedWithoutReward = {
                                            vm.showStadiumNotice("Finish the video to count toward ${spec.name}.")
                                        },
                                        onUnavailable = { msg -> vm.showStadiumNotice(msg) }
                                    )
                                }
                            },
                            onRetryLoadAd = { vm.retryLoadAd() },
                            onSignInClick = {
                                authError = null
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = { vm.onUserSignedIn() },
                                    onAuthError = { vm.showStadiumNotice(it) },
                                    scope = scope
                                )
                            },
                            onClearMessage = { vm.clearStadiumMessage() },
                            onOpenSettings = openSettings,
                            onBack = { vm.closeStadiums() }
                        )
                    }

                    AppScreen.ONLINE_LOBBY -> {
                        OnlineLobbyScreen(
                            snapshot = snapshot,
                            selectedTheme = prefs.boardTheme,
                            selectedBoardMode = prefs.boardMode,
                            graphicsQuality = prefs.graphicsQuality,
                            equippedStadium = equippedStadium,
                            coins = coinBalance,
                            tiltDeg = camTilt,
                            yawDeg = camYaw,
                            zoom = camZoom,
                            pulsePhase = pulsePhase,
                            isSignedIn = currentUser != null,
                            userDisplayName = currentUser?.displayName,
                            profile = onlineProfile,
                            activeMatch = onlineMatch,
                            isBusy = isOnlineBusy,
                            errorMessage = authError ?: onlineError,
                            onSelectBoardMode = { vm.setBoardMode(it) },
                            onOpenStadiums = { vm.openStadiums() },
                            onSignInClick = {
                                authError = null
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = { vm.onUserSignedIn() },
                                    onAuthError = { authError = it },
                                    scope = scope
                                )
                            },
                            onSignOutClick = {
                                authError = null
                                signOutFromGoogle(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onSignOutComplete = { vm.onUserSignedOut() }
                                )
                            },
                            onQuickMatch = { vm.startQuickMatch(prefs.boardMode) },
                            onCreateRoom = { vm.createPrivateRoom(prefs.boardMode) },
                            onJoinRoom = { code -> vm.joinPrivateRoom(code) },
                            onCancelWaiting = { vm.cancelWaitingRoom() },
                            onClearError = {
                                authError = null
                                vm.clearOnlineError()
                            },
                            onOpenSettings = openSettings,
                            onBack = { vm.closeOnlineLobby() }
                        )
                    }

                    AppScreen.PLAYING -> {
                        GameScreen(
                            snapshot = snapshot,
                            config = config,
                            graphicsQuality = prefs.graphicsQuality,
                            equippedStadium = equippedStadium,
                            earnedCoinThisMatch = lastMatchEarnedCoin,
                            localTeam = vm.localTeam(),
                            selectedCamera = prefs.cameraPreset,
                            tiltDeg = camTilt,
                            yawDeg = camYaw,
                            zoom = camZoom,
                            pulsePhase = pulsePhase,
                            floatingEmojis = floatingEmojis,
                            chatMessages = onlineMessages,
                            unreadChatCount = unreadChatCount,
                            chatDrawerOpen = chatDrawerOpen,
                            currentUserUid = currentUser?.uid,
                            onCameraPresetSelect = { vm.setCameraPreset(it) },
                            onOrbitCamera = { dy, dt -> vm.orbitCamera(dy, dt) },
                            onTryBeginAim = { wx, wy -> vm.tryBeginAim(wx, wy) },
                            onUpdateAim = { wx, wy -> vm.updateAim(wx, wy) },
                            onReleaseAim = { vm.releaseAim() },
                            onCancelAim = { vm.cancelAim() },
                            onControlUpDown = { dir -> vm.onControlUpDown(dir) },
                            onControlKickTap = { vm.onControlKickTap() },
                            onControlFlickChargeChanged = { charging -> vm.onControlFlickChargeChanged(charging) },
                            onControlSwitchRod = { vm.onControlSwitchRodOrPawn() },
                            onEmojiTap = { emoji -> vm.sendEmojiReaction(emoji) },
                            onToggleChat = { open -> vm.setChatDrawerOpen(open) },
                            onSendMessage = { msg -> vm.sendChatMessage(msg) },
                            onTogglePause = { vm.togglePause() },
                            onOpenSettings = openSettings,
                            onOpenAiCoach = openAiCoach,
                            onRematch = { vm.rematch() },
                            onReturnHome = { vm.returnHome() }
                        )
                    }
                }

                pendingSetupMode?.let { mode ->
                    MatchSetupSheet(
                        mode = mode,
                        initialPrefs = prefs,
                        onDismiss = { pendingSetupMode = null },
                        onKickOff = { boardMode, diff, format, formation, theme ->
                            pendingSetupMode = null
                            vm.startMatch(mode, boardMode, diff, format, formation, theme)
                        }
                    )
                }

                if (showSettingsDialog) {
                    UnifiedSettingsDialog(
                        preferences = prefs,
                        stats = stats,
                        isSignedIn = currentUser != null,
                        userDisplayName = currentUser?.displayName,
                        coins = coinBalance,
                        onSelectGraphicsQuality = { vm.setGraphicsQuality(it) },
                        onToggleSound = { vm.setSoundEnabled(it) },
                        onToggleSfx = { vm.setSfxEnabled(it) },
                        onToggleWhistle = { vm.setWhistleEnabled(it) },
                        onMasterVolumeChange = { vm.setMasterVolume(it) },
                        onSfxVolumeChange = { vm.setSfxVolume(it) },
                        onWhistleVolumeChange = { vm.setWhistleVolume(it) },
                        onTestSound = { vm.playTestSound() },
                        onToggleHaptics = { vm.setHapticsEnabled(it) },
                        onSelectCameraPreset = { vm.setCameraPreset(it) },
                        onSelectBoardMode = { vm.setBoardMode(it) },
                        onSelectBoardTheme = { vm.setBoardTheme(it) },
                        onResetStats = { vm.resetStats() },
                        onOpenAiCoach = openAiCoach,
                        onOpenStadiums = {
                            showSettingsDialog = false
                            if (screen == AppScreen.PLAYING) vm.returnHome()
                            vm.openStadiums()
                        },
                        onOpenOnlineLobby = {
                            showSettingsDialog = false
                            if (screen == AppScreen.PLAYING) vm.returnHome()
                            vm.openOnlineLobby()
                        },
                        onDismiss = {
                            showSettingsDialog = false
                            vm.resumeFromSettings()
                        }
                    )
                }

                if (showAiCoachDialog) {
                    val matchContext = CoachMatchContext(
                        boardModeLabel = if (screen == AppScreen.PLAYING) snapshot.boardMode.label else prefs.boardMode.label,
                        gameModeLabel = if (screen == AppScreen.PLAYING) config.mode.name else "Clubhouse",
                        difficultyLabel = config.difficulty.label,
                        formationLabel = config.homeFormation.label,
                        stadiumName = equippedStadium.name,
                        homeScore = snapshot.homeScore,
                        awayScore = snapshot.awayScore,
                        isMatchActive = screen == AppScreen.PLAYING && snapshot.phase != MatchPhase.FULL_TIME,
                        isFullTime = screen == AppScreen.PLAYING && snapshot.phase == MatchPhase.FULL_TIME,
                        totalMatches = stats.matchesPlayed,
                        totalWins = stats.wins,
                        totalGoals = stats.goalsScored,
                        coins = coinBalance
                    )
                    AiCoachDialog(
                        messages = coachMessages,
                        uiState = coachUiState,
                        matchContext = matchContext,
                        onAsk = { question -> coachVm.askCoach(question, matchContext) },
                        onClear = { coachVm.clearConversation() },
                        onDismiss = {
                            showAiCoachDialog = false
                            vm.resumeFromSettings()
                        }
                    )
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
