package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.BoardMode
import com.example.data.CameraPreset
import com.example.data.FloatingEmoji
import com.example.data.GameMode
import com.example.data.GraphicsQuality
import com.example.data.MatchConfig
import com.example.data.MatchPhase
import com.example.data.MatchSnapshot
import com.example.data.StadiumCatalog
import com.example.data.StadiumSpec
import com.example.data.Team
import com.example.engine.Camera3D
import com.example.firebase.ChatMessageDoc
import com.example.ui.BoardCanvas3D
import com.example.ui.components.CameraPresetBar
import com.example.ui.components.EmojiReactionBar
import com.example.ui.components.EventBannerOverlay
import com.example.ui.components.FloatingEmojiLayer
import com.example.ui.components.LandscapeControllerPad
import com.example.ui.components.LiveChatDrawer
import com.example.ui.components.ScoreboardHud
import com.example.ui.components.TurnHintPill
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CharcoalPanel
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.IvoryChalk
import com.example.ui.theme.MutedSage
import com.example.ui.theme.ObsidianSlate
import com.example.ui.theme.OnBrassGold

@Composable
fun GameScreen(
    snapshot: MatchSnapshot,
    config: MatchConfig,
    graphicsQuality: GraphicsQuality,
    equippedStadium: StadiumSpec,
    earnedCoinThisMatch: Boolean,
    localTeam: Team,
    selectedCamera: CameraPreset,
    tiltDeg: Float,
    yawDeg: Float,
    zoom: Float,
    pulsePhase: Float,
    floatingEmojis: List<FloatingEmoji>,
    chatMessages: List<ChatMessageDoc>,
    unreadChatCount: Int,
    chatDrawerOpen: Boolean,
    currentUserUid: String?,
    onCameraPresetSelect: (CameraPreset) -> Unit,
    onOrbitCamera: (deltaYaw: Float, deltaTilt: Float) -> Unit,
    onTryBeginAim: (worldX: Float, worldY: Float) -> Boolean,
    onUpdateAim: (worldX: Float, worldY: Float) -> Unit,
    onReleaseAim: () -> Unit,
    onCancelAim: () -> Unit,
    onControlUpDown: (Int) -> Unit,
    onControlKickTap: () -> Unit,
    onControlFlickChargeChanged: (Boolean) -> Unit,
    onControlSwitchRod: () -> Unit,
    onEmojiTap: (String) -> Unit,
    onToggleChat: (Boolean) -> Unit,
    onSendMessage: (String) -> Unit,
    onTogglePause: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAiCoach: () -> Unit,
    onRematch: () -> Unit,
    onReturnHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = StadiumCatalog.resolvePalette(equippedStadium.id, config.boardTheme)
    val isOnline = config.mode == GameMode.ONLINE_HOST || config.mode == GameMode.ONLINE_GUEST
    var latestCamera by remember { mutableStateOf<Camera3D?>(null) }
    var isAimingGesture by remember { mutableStateOf(false) }

    val backdropPreview = if (LocalInspectionMode.current) {
        painterResource(equippedStadium.backdropResId)
    } else null

    BackHandler {
        when {
            chatDrawerOpen -> onToggleChat(false)
            snapshot.phase == MatchPhase.FULL_TIME -> onReturnHome()
            else -> onTogglePause()
        }
    }

    val boardCd = stringResource(R.string.cd_game_board)
    val controllerEnabled = snapshot.phase != MatchPhase.PAUSED && snapshot.phase != MatchPhase.FULL_TIME &&
        (snapshot.boardMode == BoardMode.FOOSBALL ||
            (snapshot.phase == MatchPhase.READY || snapshot.phase == MatchPhase.AIMING) &&
            (config.mode == GameMode.PASS_AND_PLAY || snapshot.activeTeam == localTeam))

    val activeBadge = if (snapshot.boardMode == BoardMode.FOOSBALL) {
        val rods = if (localTeam == Team.HOME) snapshot.homeRods else snapshot.awayRods
        val idx = if (localTeam == Team.HOME) snapshot.activeRodHome else snapshot.activeRodAway
        rods.getOrNull(idx)?.label ?: "MID"
    } else {
        val pawn = snapshot.pawns.firstOrNull { it.id == snapshot.selectedFlickPawnId }
        if (pawn != null) "#${pawn.number}" else ""
    }

    val teamAccent = if (localTeam == Team.HOME) palette.homePrimary else palette.awayPrimary

    Box(modifier = modifier.fillMaxSize().background(ObsidianSlate)) {
        AsyncImage(
            model = equippedStadium.backdropResId,
            contentDescription = null,
            placeholder = backdropPreview,
            error = backdropPreview,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Full-bleed interactive 3D pitch canvas
        BoardCanvas3D(
            snapshot = snapshot,
            palette = palette,
            tiltDeg = tiltDeg,
            yawDeg = yawDeg,
            zoom = zoom,
            pulsePhase = pulsePhase,
            localTeam = localTeam,
            canInteract = snapshot.phase == MatchPhase.READY || snapshot.phase == MatchPhase.AIMING,
            showTurnHalo = snapshot.boardMode == BoardMode.FLICK &&
                snapshot.phase == MatchPhase.READY &&
                !(config.mode == GameMode.VS_AI && snapshot.activeTeam == Team.AWAY),
            graphicsQuality = graphicsQuality,
            onCameraUpdated = { latestCamera = it },
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = boardCd }
                .testTag("board_3d_canvas")
                .pointerInput(config.mode, snapshot.boardMode) {
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            val cam = latestCamera
                            val ground = cam?.screenToPlane(startOffset.x, startOffset.y, 0f)
                            if (snapshot.boardMode == BoardMode.FLICK && ground != null && onTryBeginAim(ground.x, ground.y)) {
                                isAimingGesture = true
                            } else {
                                isAimingGesture = false
                            }
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            if (isAimingGesture) {
                                val ground = latestCamera?.screenToPlane(change.position.x, change.position.y, 0f)
                                if (ground != null) onUpdateAim(ground.x, ground.y)
                            } else {
                                onOrbitCamera(-dragAmount.x * 0.14f, dragAmount.y * 0.12f)
                            }
                        },
                        onDragEnd = {
                            if (isAimingGesture) {
                                onReleaseAim()
                                isAimingGesture = false
                            }
                        },
                        onDragCancel = {
                            if (isAimingGesture) {
                                onCancelAim()
                                isAimingGesture = false
                            }
                        }
                    )
                }
        )

        // Floating animated emoji reaction bubbles rising over sender's side
        FloatingEmojiLayer(emojis = floatingEmojis)

        // Top landscape bar: Scoreboard (left/center) + Emoji reaction bar & Chat trigger (right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 6.dp, start = 14.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            ScoreboardHud(
                homeScore = snapshot.homeScore,
                awayScore = snapshot.awayScore,
                homeName = config.homePlayerName,
                awayName = config.awayPlayerName,
                activeTeam = snapshot.activeTeam,
                boardMode = snapshot.boardMode,
                phase = snapshot.phase,
                mode = config.mode,
                format = config.format,
                remainingSeconds = snapshot.remainingSeconds,
                roomCode = config.onlineRoomCode,
                palette = palette,
                onPauseClick = onTogglePause
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                EmojiReactionBar(
                    unreadChatCount = unreadChatCount,
                    onEmojiTap = onEmojiTap,
                    onToggleChat = { onToggleChat(!chatDrawerOpen) },
                    showChatButton = isOnline
                )
                Surface(shape = CircleShape, color = CharcoalPanel.copy(alpha = 0.88f)) {
                    IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("game_settings_button")) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.cd_settings),
                            tint = IvoryChalk,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Turn hint badge (shown only in Flick Disc mode)
        if (snapshot.boardMode == BoardMode.FLICK) {
            TurnHintPill(
                phase = snapshot.phase,
                activeTeam = snapshot.activeTeam,
                mode = config.mode,
                palette = palette,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 56.dp)
            )
        }

        // Dynamic center Event Banner (GOAL! / WOODWORK! / KICK OFF)
        EventBannerOverlay(
            banner = snapshot.banner,
            palette = palette,
            modifier = Modifier.align(Alignment.Center)
        )

        // Compact camera preset switcher anchored bottom-center between thumb zones
        CameraPresetBar(
            selectedPreset = selectedCamera,
            onSelect = onCameraPresetSelect,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 10.dp)
        )

        // 4-button landscape controller pad (left UP/DOWN, right KICK/SWITCH ROD)
        LandscapeControllerPad(
            boardMode = snapshot.boardMode,
            activeBadge = activeBadge,
            teamAccent = teamAccent,
            enabled = controllerEnabled && !chatDrawerOpen,
            flickChargePower = snapshot.flickChargePower,
            isChargingFlick = snapshot.isChargingFlick,
            onUpDownChanged = onControlUpDown,
            onKickPressed = onControlKickTap,
            onKickHoldChanged = onControlFlickChargeChanged,
            onSwitchRod = onControlSwitchRod
        )

        // Expandable right-side live chat drawer (online matches)
        if (isOnline) {
            LiveChatDrawer(
                visible = chatDrawerOpen,
                messages = chatMessages,
                currentUserUid = currentUserUid,
                onSendMessage = onSendMessage,
                onDismiss = { onToggleChat(false) }
            )
        }

        // Pause / Leave Match Overlay
        if (snapshot.phase == MatchPhase.PAUSED) {
            PauseOverlay(
                isOnline = isOnline,
                onResume = onTogglePause,
                onRematch = onRematch,
                onHome = onReturnHome
            )
        }

        // Full-Time Landscape 2-Column Trophy Summary Overlay
        if (snapshot.phase == MatchPhase.FULL_TIME) {
            FullTimeOverlay(
                snapshot = snapshot,
                config = config,
                localTeam = localTeam,
                earnedCoinThisMatch = earnedCoinThisMatch,
                onOpenAiCoach = onOpenAiCoach,
                onRematch = onRematch,
                onHome = onReturnHome
            )
        }
    }
}

@Composable
private fun PauseOverlay(
    isOnline: Boolean,
    onResume: () -> Unit,
    onRematch: () -> Unit,
    onHome: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianSlate.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CharcoalPanel,
            modifier = Modifier
                .width(380.dp)
                .border(1.dp, HairlineBorder, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isOnline) "LIVE MATCH" else "MATCH PAUSED",
                    style = MaterialTheme.typography.headlineMedium,
                    color = IvoryChalk
                )
                Button(
                    onClick = onResume,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = OnBrassGold),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("resume_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.resume_match), fontWeight = FontWeight.Bold)
                }
                if (!isOnline) {
                    OutlinedButton(
                        onClick = onRematch,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("rematch_button")
                    ) {
                        Icon(Icons.Filled.Replay, contentDescription = null, tint = IvoryChalk, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.restart_match), color = IvoryChalk)
                    }
                }
                OutlinedButton(
                    onClick = onHome,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("home_button")
                ) {
                    Icon(Icons.Filled.Home, contentDescription = null, tint = MutedSage, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(if (isOnline) R.string.forfeit_match else R.string.return_home),
                        color = MutedSage
                    )
                }
            }
        }
    }
}

@Composable
private fun FullTimeOverlay(
    snapshot: MatchSnapshot,
    config: MatchConfig,
    localTeam: Team,
    earnedCoinThisMatch: Boolean,
    onOpenAiCoach: () -> Unit,
    onRematch: () -> Unit,
    onHome: () -> Unit
) {
    val trophyPreview = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_soccer_trophy_1798200649370)
    } else null

    val isOnline = config.mode == GameMode.ONLINE_HOST || config.mode == GameMode.ONLINE_GUEST
    val headline = when {
        snapshot.winner == null -> stringResource(R.string.fulltime_draw)
        config.mode == GameMode.PASS_AND_PLAY && snapshot.winner == Team.HOME -> "Home Wins!"
        config.mode == GameMode.PASS_AND_PLAY && snapshot.winner == Team.AWAY -> "Away Wins!"
        snapshot.winner == localTeam -> stringResource(R.string.fulltime_victory)
        else -> stringResource(R.string.fulltime_defeat)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianSlate.copy(alpha = 0.78f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = CharcoalPanel,
            modifier = Modifier
                .width(540.dp)
                .border(1.2.dp, BrassGold.copy(alpha = 0.65f), RoundedCornerShape(26.dp))
        ) {
            Row(
                modifier = Modifier.padding(22.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Left: Trophy badge
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AsyncImage(
                        model = R.drawable.img_soccer_trophy_1798200649370,
                        contentDescription = stringResource(R.string.cd_trophy),
                        placeholder = trophyPreview,
                        error = trophyPreview,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(112.dp)
                            .clip(CircleShape)
                            .border(2.dp, BrassGold.copy(alpha = 0.8f), CircleShape)
                    )
                    Text(
                        text = headline.uppercase(),
                        style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 1.5.sp),
                        color = BrassGold
                    )
                    if (earnedCoinThisMatch) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = BrassGold.copy(alpha = 0.2f),
                            modifier = Modifier
                                .border(1.dp, BrassGold, RoundedCornerShape(12.dp))
                                .testTag("online_win_coin_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MonetizationOn,
                                    contentDescription = stringResource(R.string.cd_coin_icon),
                                    tint = BrassGold,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = stringResource(R.string.online_win_coin_earned),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = BrassGold
                                )
                            }
                        }
                    } else if (!isOnline && snapshot.winner != null) {
                        Text(
                            text = stringResource(R.string.offline_coin_hint),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MutedSage
                        )
                    }
                }

                // Right: Scoreboard + Buttons
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(CharcoalSurface)
                            .padding(vertical = 12.dp, horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(config.homePlayerName.take(8).uppercase(), style = MaterialTheme.typography.labelSmall, color = MutedSage)
                            Text(snapshot.homeScore.toString(), style = MaterialTheme.typography.displayMedium, color = IvoryChalk)
                        }
                        Text("—", style = MaterialTheme.typography.headlineLarge, color = BrassGold)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(config.awayPlayerName.take(8).uppercase(), style = MaterialTheme.typography.labelSmall, color = MutedSage)
                            Text(snapshot.awayScore.toString(), style = MaterialTheme.typography.displayMedium, color = IvoryChalk)
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onHome,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("ft_home_button")
                        ) {
                            Text(stringResource(R.string.return_home), color = IvoryChalk)
                        }
                        Button(
                            onClick = onRematch,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = OnBrassGold),
                            modifier = Modifier.weight(1.1f).height(48.dp).testTag("ft_rematch_button")
                        ) {
                            Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(stringResource(R.string.restart_match), fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = onOpenAiCoach,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ft_ai_coach_button")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = BrassGold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.ai_coach_post_match), color = BrassGold, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
