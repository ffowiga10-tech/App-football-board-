package com.example.ui.screens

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Stadium
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.BoardMode
import com.example.data.BoardTheme
import com.example.data.GameMode
import com.example.data.GraphicsQuality
import com.example.data.MatchSnapshot
import com.example.data.StadiumCatalog
import com.example.data.StadiumSpec
import com.example.data.Team
import com.example.data.toPalette
import com.example.ui.BoardCanvas3D
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CharcoalPanel
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.IvoryChalk
import com.example.ui.theme.MutedSage
import com.example.ui.theme.ObsidianSlate
import com.example.ui.theme.OnBrassGold
import com.example.ui.theme.SuccessMint

@Composable
fun HomeScreen(
    snapshot: MatchSnapshot,
    selectedTheme: BoardTheme,
    selectedBoardMode: BoardMode,
    graphicsQuality: GraphicsQuality,
    equippedStadium: StadiumSpec,
    coins: Long,
    isSignedIn: Boolean,
    userDisplayName: String?,
    tiltDeg: Float,
    yawDeg: Float,
    zoom: Float,
    pulsePhase: Float,
    onSelectTheme: (BoardTheme) -> Unit,
    onSelectBoardMode: (BoardMode) -> Unit,
    onPlayClick: (GameMode) -> Unit,
    onOpenOnlineLobby: () -> Unit,
    onOpenStadiums: () -> Unit,
    onOpenAiCoach: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = StadiumCatalog.resolvePalette(equippedStadium.id, selectedTheme)
    val backdropPreview = if (LocalInspectionMode.current) {
        painterResource(equippedStadium.backdropResId)
    } else null

    Box(modifier = modifier.fillMaxSize().background(ObsidianSlate)) {
        AsyncImage(
            model = equippedStadium.backdropResId,
            contentDescription = stringResource(R.string.cd_backdrop),
            placeholder = backdropPreview,
            error = backdropPreview,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Full-bleed live orbiting 3D foosball cabinet / board preview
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

        // Subtle vignette keeping the 3D table sharp and legible in the center
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to ObsidianSlate.copy(alpha = 0.80f),
                        0.28f to ObsidianSlate.copy(alpha = 0.12f),
                        0.68f to ObsidianSlate.copy(alpha = 0.14f),
                        1.0f to ObsidianSlate.copy(alpha = 0.90f)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Compact landscape header row: title + brand tag on left, account pill + records + settings on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "PITCH 3D",
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontSize = 40.sp,
                            letterSpacing = 3.sp
                        ),
                        color = IvoryChalk
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CharcoalPanel.copy(alpha = 0.80f)
                    ) {
                        Row(
                            modifier = Modifier
                                .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SportsSoccer,
                                contentDescription = null,
                                tint = BrassGold,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.tagline),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 1.sp),
                                color = BrassGold
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Coin balance + Stadiums gallery pill
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = CharcoalPanel.copy(alpha = 0.88f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(20.dp))
                            .border(1.dp, BrassGold.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                            .clickable(onClick = onOpenStadiums)
                            .testTag("open_stadiums_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MonetizationOn,
                                contentDescription = stringResource(R.string.cd_coin_icon),
                                tint = BrassGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "$coins",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = BrassGold
                            )
                            Icon(
                                imageVector = Icons.Filled.Stadium,
                                contentDescription = stringResource(R.string.cd_stadiums),
                                tint = IvoryChalk,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = stringResource(R.string.stadiums_nav),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = IvoryChalk
                            )
                        }
                    }

                    // Linked Google account pill (opens Online Arena)
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = CharcoalPanel.copy(alpha = 0.85f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(20.dp))
                            .border(
                                1.dp,
                                if (isSignedIn) SuccessMint.copy(alpha = 0.55f) else HairlineBorder,
                                RoundedCornerShape(20.dp)
                            )
                            .clickable(onClick = onOpenOnlineLobby)
                            .testTag("home_account_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (isSignedIn) Icons.Filled.VerifiedUser else Icons.Filled.AccountCircle,
                                contentDescription = null,
                                tint = if (isSignedIn) SuccessMint else BrassGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isSignedIn) (userDisplayName?.take(14) ?: "Linked") else "Sign In",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = IvoryChalk
                            )
                        }
                    }

                    Surface(shape = CircleShape, color = CharcoalPanel.copy(alpha = 0.85f)) {
                        IconButton(onClick = onOpenAiCoach, modifier = Modifier.testTag("open_ai_coach_button")) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = stringResource(R.string.cd_ai_coach), tint = BrassGold, modifier = Modifier.size(20.dp))
                        }
                    }
                    Surface(shape = CircleShape, color = CharcoalPanel.copy(alpha = 0.85f)) {
                        IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("open_settings_button")) {
                            Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.cd_settings), tint = IvoryChalk, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            // Compact bottom landscape deck: mode & theme pills on one row, 3 play CTAs cleanly below
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Board Mode Selector: Rod Foosball vs Flick Disc
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = CharcoalPanel.copy(alpha = 0.88f)
                    ) {
                        Row(
                            modifier = Modifier
                                .border(1.dp, HairlineBorder, RoundedCornerShape(20.dp))
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            BoardMode.entries.forEach { mode ->
                                val active = mode == selectedBoardMode
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (active) BrassGold else Color.Transparent)
                                        .clickable { onSelectBoardMode(mode) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                        .testTag("home_mode_${mode.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (active) OnBrassGold else IvoryChalk
                                    )
                                }
                            }
                        }
                    }

                    // Table Finish Swatch Selector (Classic Club) or Custom Stadium indicator
                    if (equippedStadium.id == StadiumCatalog.STARTER_ID) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = CharcoalPanel.copy(alpha = 0.88f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .border(1.dp, HairlineBorder, RoundedCornerShape(20.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BoardTheme.entries.forEach { theme ->
                                    val active = theme == selectedTheme
                                    val swatch = theme.toPalette().frameTop
                                    Row(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(if (active) BrassGold.copy(alpha = 0.22f) else Color.Transparent)
                                            .border(
                                                width = if (active) 1.dp else 0.dp,
                                                color = if (active) BrassGold else Color.Transparent,
                                                shape = RoundedCornerShape(16.dp)
                                            )
                                            .clickable { onSelectTheme(theme) }
                                            .padding(horizontal = 10.dp, vertical = 8.dp)
                                            .testTag("home_theme_${theme.name.lowercase()}"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(swatch)
                                                .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                        )
                                        Text(
                                            text = theme.label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (active) IvoryChalk else MutedSage
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = CharcoalPanel.copy(alpha = 0.88f),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(20.dp))
                                .border(1.dp, equippedStadium.previewAccent.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
                                .clickable(onClick = onOpenStadiums)
                                .testTag("home_active_stadium_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Stadium,
                                    contentDescription = null,
                                    tint = equippedStadium.previewAccent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = equippedStadium.name,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = IvoryChalk
                                )
                            }
                        }
                    }
                }

                // Primary Action Row: Play Online | Play vs AI | 2P Local
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onOpenOnlineLobby,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrassGold,
                            contentColor = OnBrassGold
                        ),
                        modifier = Modifier
                            .weight(1.25f)
                            .height(52.dp)
                            .testTag("play_online_button")
                    ) {
                        Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.play_online),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    OutlinedButton(
                        onClick = { onPlayClick(GameMode.VS_AI) },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.2.dp, BrassGold.copy(alpha = 0.78f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = CharcoalPanel.copy(alpha = 0.88f),
                            contentColor = IvoryChalk
                        ),
                        modifier = Modifier
                            .weight(1.05f)
                            .height(52.dp)
                            .testTag("play_vs_ai_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = BrassGold, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.play_vs_ai),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    OutlinedButton(
                        onClick = { onPlayClick(GameMode.PASS_AND_PLAY) },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, HairlineBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = CharcoalPanel.copy(alpha = 0.85f),
                            contentColor = IvoryChalk
                        ),
                        modifier = Modifier
                            .weight(0.9f)
                            .height(52.dp)
                            .testTag("play_local_2p_button")
                    ) {
                        Icon(Icons.Filled.People, contentDescription = null, tint = MutedSage, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.play_pass_and_play),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}
