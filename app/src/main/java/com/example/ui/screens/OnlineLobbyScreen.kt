package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.BoardMode
import com.example.data.BoardTheme
import com.example.data.GraphicsQuality
import com.example.data.MatchSnapshot
import com.example.data.StadiumCatalog
import com.example.data.StadiumSpec
import com.example.firebase.OnlineMatchDoc
import com.example.firebase.OnlineUserProfile
import com.example.ui.BoardCanvas3D
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CharcoalPanel
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.IvoryChalk
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MutedSage
import com.example.ui.theme.ObsidianSlate
import com.example.ui.theme.OnBrassGold
import com.example.ui.theme.SuccessMint
import com.example.data.Team

/**
 * Landscape Online Arena lobby backed by Firebase Firestore & Google Sign-In.
 * Supports Quick Matchmaking, Private Room Creation, Room Code Joining, and Waiting Room.
 */
@Composable
fun OnlineLobbyScreen(
    snapshot: MatchSnapshot,
    selectedTheme: BoardTheme,
    selectedBoardMode: BoardMode,
    graphicsQuality: GraphicsQuality,
    equippedStadium: StadiumSpec,
    coins: Long,
    tiltDeg: Float,
    yawDeg: Float,
    zoom: Float,
    pulsePhase: Float,
    isSignedIn: Boolean,
    userDisplayName: String?,
    profile: OnlineUserProfile?,
    activeMatch: OnlineMatchDoc?,
    isBusy: Boolean,
    errorMessage: String?,
    onSelectBoardMode: (BoardMode) -> Unit,
    onOpenStadiums: () -> Unit,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onQuickMatch: () -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoom: (String) -> Unit,
    onCancelWaiting: () -> Unit,
    onClearError: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = StadiumCatalog.resolvePalette(equippedStadium.id, selectedTheme)
    var joinCode by remember { mutableStateOf("") }
    val backdropPreview = if (LocalInspectionMode.current) {
        painterResource(equippedStadium.backdropResId)
    } else null

    BackHandler { onBack() }

    Box(modifier = modifier.fillMaxSize().background(ObsidianSlate)) {
        AsyncImage(
            model = equippedStadium.backdropResId,
            contentDescription = null,
            placeholder = backdropPreview,
            error = backdropPreview,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        BoardCanvas3D(
            snapshot = snapshot,
            palette = palette,
            tiltDeg = tiltDeg,
            yawDeg = yawDeg,
            zoom = zoom,
            pulsePhase = pulsePhase,
            localTeam = Team.HOME,
            canInteract = false,
            showTurnHalo = false,
            graphicsQuality = graphicsQuality,
            onCameraUpdated = {},
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to ObsidianSlate.copy(alpha = 0.88f),
                        0.5f to ObsidianSlate.copy(alpha = 0.72f),
                        1f to ObsidianSlate.copy(alpha = 0.88f)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 22.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(shape = CircleShape, color = CharcoalPanel.copy(alpha = 0.88f)) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("online_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = IvoryChalk)
                        }
                    }
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Public, contentDescription = null, tint = BrassGold, modifier = Modifier.size(18.dp))
                            Text(
                                text = stringResource(R.string.online_lobby_title).uppercase(),
                                style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 1.5.sp),
                                color = IvoryChalk
                            )
                        }
                        Text(
                            text = stringResource(R.string.online_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSage
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Compact coin balance pill (opens Stadiums)
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = CharcoalPanel.copy(alpha = 0.9f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(20.dp))
                            .border(1.dp, BrassGold.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                            .clickable(onClick = onOpenStadiums)
                            .testTag("online_coin_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MonetizationOn,
                                contentDescription = stringResource(R.string.cd_coin_icon),
                                tint = BrassGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "$coins",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                                color = BrassGold
                            )
                        }
                    }

                    // Linked account pill + sign-out
                    if (isSignedIn) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = CharcoalPanel.copy(alpha = 0.9f),
                            modifier = Modifier.border(1.dp, SuccessMint.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = SuccessMint, modifier = Modifier.size(16.dp))
                                Column {
                                    Text(
                                        text = userDisplayName?.take(18) ?: "Player",
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                        color = IvoryChalk
                                    )
                                    Text(
                                        text = stringResource(R.string.account_linked),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        color = SuccessMint
                                    )
                                }
                                IconButton(onClick = onSignOutClick, modifier = Modifier.testTag("sign_out_button")) {
                                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = stringResource(R.string.sign_out), tint = MutedSage, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    Surface(shape = CircleShape, color = CharcoalPanel.copy(alpha = 0.88f)) {
                        IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("online_settings_button")) {
                            Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.cd_settings), tint = IvoryChalk, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            if (errorMessage != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = DangerCoral.copy(alpha = 0.18f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, DangerCoral.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .clickable { onClearError() }
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = IvoryChalk,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            // Main content area: 3 states (Sign-In Gate | Waiting Room | Lobby Actions)
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when {
                    !isSignedIn -> {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = CharcoalPanel.copy(alpha = 0.94f),
                            modifier = Modifier
                                .width(460.dp)
                                .border(1.dp, BrassGold.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Filled.AccountCircle, contentDescription = null, tint = BrassGold, modifier = Modifier.size(44.dp))
                                Text(
                                    text = "Sign in to play live matches",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = IvoryChalk,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = onSignInClick,
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = OnBrassGold),
                                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("google_sign_in_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.sign_in_google),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.account_linking_note),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedSage,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    activeMatch != null && activeMatch.status == "waiting" -> {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = CharcoalPanel.copy(alpha = 0.94f),
                            modifier = Modifier
                                .width(440.dp)
                                .border(1.5.dp, BrassGold.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(color = BrassGold, strokeWidth = 3.dp, modifier = Modifier.size(32.dp))
                                Text(
                                    text = stringResource(R.string.waiting_opponent),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = IvoryChalk
                                )
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = CharcoalSurface,
                                    modifier = Modifier.border(1.dp, BrassGold, RoundedCornerShape(16.dp))
                                ) {
                                    Text(
                                        text = activeMatch.roomCode,
                                        style = MaterialTheme.typography.displayMedium.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            letterSpacing = 6.sp,
                                            fontSize = 36.sp
                                        ),
                                        color = BrassGold,
                                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp)
                                    )
                                }
                                Text(
                                    text = "${BoardMode.fromId(activeMatch.boardMode).label}  •  ${stringResource(R.string.share_room_hint)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedSage,
                                    textAlign = TextAlign.Center
                                )
                                OutlinedButton(
                                    onClick = onCancelWaiting,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, HairlineBorder),
                                    modifier = Modifier.height(48.dp).testTag("cancel_waiting_button")
                                ) {
                                    Text(stringResource(R.string.cancel_room), color = IvoryChalk)
                                }
                            }
                        }
                    }

                    else -> {
                        // Two-column landscape lobby deck!
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Left column: Mode toggle + Account stats + Quick Match
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = CharcoalPanel.copy(alpha = 0.92f),
                                modifier = Modifier
                                    .weight(1.1f)
                                    .border(1.dp, HairlineBorder, RoundedCornerShape(22.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.mode_label).uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                                        color = BrassGold
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        BoardMode.entries.forEach { mode ->
                                            val active = mode == selectedBoardMode
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(if (active) BrassGold else CharcoalSurface)
                                                    .border(1.dp, if (active) BrassGold else HairlineBorder, RoundedCornerShape(14.dp))
                                                    .clickable { onSelectBoardMode(mode) }
                                                    .padding(vertical = 10.dp)
                                                    .testTag("online_mode_${mode.id}"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = mode.label,
                                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                                    color = if (active) OnBrassGold else IvoryChalk
                                                )
                                            }
                                        }
                                    }

                                    // Compact online record strip
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(CharcoalSurface)
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceAround
                                    ) {
                                        MiniStat("Played", (profile?.matchesPlayed ?: 0L).toString())
                                        MiniStat("Wins", (profile?.wins ?: 0L).toString())
                                        MiniStat("Goals", (profile?.goalsScored ?: 0L).toString())
                                    }

                                    Button(
                                        onClick = onQuickMatch,
                                        enabled = !isBusy,
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = OnBrassGold),
                                        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("quick_match_button")
                                    ) {
                                        if (isBusy) {
                                            CircularProgressIndicator(color = OnBrassGold, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                                        } else {
                                            Icon(Icons.Filled.FlashOn, contentDescription = null)
                                            Spacer(Modifier.width(6.dp))
                                            Text(stringResource(R.string.quick_match), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                        }
                                    }
                                }
                            }

                            // Right column: Create / Join Private Room
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = CharcoalPanel.copy(alpha = 0.92f),
                                modifier = Modifier
                                    .weight(1f)
                                    .border(1.dp, HairlineBorder, RoundedCornerShape(22.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "PRIVATE ROOM",
                                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                                        color = BrassGold
                                    )
                                    OutlinedButton(
                                        onClick = onCreateRoom,
                                        enabled = !isBusy,
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(1.2.dp, BrassGold.copy(alpha = 0.72f)),
                                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("create_room_button")
                                    ) {
                                        Icon(Icons.Filled.AddCircleOutline, contentDescription = null, tint = BrassGold)
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.create_room), color = IvoryChalk, fontWeight = FontWeight.Bold)
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = joinCode,
                                            onValueChange = { joinCode = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(8) },
                                            placeholder = {
                                                Text(stringResource(R.string.room_code_hint), color = MutedSage, style = MaterialTheme.typography.bodySmall)
                                            },
                                            singleLine = true,
                                            textStyle = MaterialTheme.typography.titleMedium.copy(
                                                color = IvoryChalk,
                                                fontFamily = JetBrainsMonoFamily,
                                                letterSpacing = 2.sp
                                            ),
                                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = BrassGold,
                                                unfocusedBorderColor = HairlineBorder,
                                                cursorColor = BrassGold,
                                                focusedContainerColor = CharcoalSurface,
                                                unfocusedContainerColor = CharcoalSurface
                                            ),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.weight(1f).testTag("room_code_input")
                                        )

                                        Button(
                                            onClick = { onJoinRoom(joinCode) },
                                            enabled = !isBusy && joinCode.length >= 4,
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = OnBrassGold),
                                            modifier = Modifier.height(54.dp).testTag("join_room_button")
                                        ) {
                                            Icon(Icons.Filled.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(stringResource(R.string.join_room), fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    Text(
                                        text = stringResource(R.string.account_linking_note),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = MutedSage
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

@Composable
private fun MiniStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = BrassGold)
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MutedSage)
    }
}
