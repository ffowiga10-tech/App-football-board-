package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ActiveBanner
import com.example.data.BannerType
import com.example.data.BoardMode
import com.example.data.BoardPalette
import com.example.data.CameraPreset
import com.example.data.GameMode
import com.example.data.MatchFormat
import com.example.data.MatchPhase
import com.example.data.Team
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CharcoalPanel
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.IvoryChalk
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MutedSage

@Composable
fun ScoreboardHud(
    homeScore: Int,
    awayScore: Int,
    homeName: String,
    awayName: String,
    activeTeam: Team,
    boardMode: BoardMode,
    phase: MatchPhase,
    mode: GameMode,
    format: MatchFormat,
    remainingSeconds: Int,
    roomCode: String?,
    palette: BoardPalette,
    onPauseClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = CharcoalPanel.copy(alpha = 0.88f),
        tonalElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .border(1.dp, HairlineBorder.copy(alpha = 0.9f), RoundedCornerShape(22.dp))
                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TeamScoreBadge(
                label = homeName.take(6).uppercase(),
                score = homeScore,
                teamColor = palette.homePrimary,
                isActive = boardMode == BoardMode.FOOSBALL || (activeTeam == Team.HOME && phase != MatchPhase.FULL_TIME)
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val centerText = when {
                    roomCode != null -> "#$roomCode"
                    format.durationSeconds != null -> {
                        val m = remainingSeconds / 60
                        val s = remainingSeconds % 60
                        String.format("%d:%02d", m, s)
                    }
                    else -> "TO ${format.targetGoals}"
                }
                Text(
                    text = centerText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    ),
                    color = BrassGold
                )
                val subLabel = when {
                    roomCode != null -> "LIVE"
                    boardMode == BoardMode.FOOSBALL -> "FOOS"
                    phase == MatchPhase.AI_THINKING -> "AI"
                    activeTeam == Team.HOME -> if (mode == GameMode.PASS_AND_PLAY) "P1" else "YOU"
                    else -> if (mode == GameMode.PASS_AND_PLAY) "P2" else "AI"
                }
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = MutedSage
                )
            }

            TeamScoreBadge(
                label = awayName.take(6).uppercase(),
                score = awayScore,
                teamColor = palette.awayPrimary,
                isActive = boardMode == BoardMode.FOOSBALL || (activeTeam == Team.AWAY && phase != MatchPhase.FULL_TIME),
                reversed = true
            )

            IconButton(
                onClick = onPauseClick,
                modifier = Modifier.testTag("pause_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Pause,
                    contentDescription = stringResource(R.string.cd_pause),
                    tint = IvoryChalk,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun TeamScoreBadge(
    label: String,
    score: Int,
    teamColor: Color,
    isActive: Boolean,
    reversed: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (!reversed) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(teamColor)
                    .border(
                        width = if (isActive) 1.5.dp else 0.dp,
                        color = if (isActive) BrassGold else Color.Transparent,
                        shape = CircleShape
                    )
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = if (isActive) IvoryChalk else MutedSage
            )
            Text(
                text = score.toString(),
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp),
                color = IvoryChalk
            )
        } else {
            Text(
                text = score.toString(),
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp),
                color = IvoryChalk
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = if (isActive) IvoryChalk else MutedSage
            )
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(teamColor)
                    .border(
                        width = if (isActive) 1.5.dp else 0.dp,
                        color = if (isActive) BrassGold else Color.Transparent,
                        shape = CircleShape
                    )
            )
        }
    }
}

@Composable
fun CameraPresetBar(
    selectedPreset: CameraPreset,
    onSelect: (CameraPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = CharcoalPanel.copy(alpha = 0.80f)
    ) {
        Row(
            modifier = Modifier
                .border(1.dp, HairlineBorder, RoundedCornerShape(22.dp))
                .padding(horizontal = 4.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Videocam,
                contentDescription = stringResource(R.string.cd_camera_preset),
                tint = BrassGold,
                modifier = Modifier
                    .padding(start = 6.dp, end = 2.dp)
                    .size(16.dp)
            )
            CameraPreset.entries.forEach { preset ->
                val active = preset == selectedPreset
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (active) BrassGold else Color.Transparent)
                        .clickable { onSelect(preset) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("camera_${preset.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = preset.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (active) Color(0xFF1F1604) else MutedSage
                    )
                }
            }
        }
    }
}

@Composable
fun EventBannerOverlay(
    banner: ActiveBanner?,
    palette: BoardPalette,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = banner != null,
        enter = scaleIn(spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium)) + fadeIn(),
        exit = scaleOut() + fadeOut(),
        modifier = modifier
    ) {
        if (banner != null) {
            val accent = when (banner.type) {
                BannerType.GOAL_HOME -> palette.homePrimary
                BannerType.GOAL_AWAY -> palette.awayPrimary
                BannerType.WOODWORK -> BrassGold
                BannerType.KICKOFF -> palette.accentGold
                BannerType.SAVE -> palette.accentGold
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                CharcoalPanel.copy(alpha = 0.94f),
                                accent.copy(alpha = 0.90f),
                                CharcoalPanel.copy(alpha = 0.94f)
                            )
                        )
                    )
                    .border(1.5.dp, BrassGold.copy(alpha = 0.85f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 32.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = banner.text,
                    style = MaterialTheme.typography.displayMedium.copy(
                        letterSpacing = 3.sp,
                        fontSize = if (banner.type == BannerType.GOAL_HOME || banner.type == BannerType.GOAL_AWAY) 42.sp else 28.sp
                    ),
                    color = IvoryChalk
                )
            }
        }
    }
}

@Composable
fun TurnHintPill(
    phase: MatchPhase,
    activeTeam: Team,
    mode: GameMode,
    palette: BoardPalette,
    modifier: Modifier = Modifier
) {
    val label = when {
        phase == MatchPhase.AI_THINKING -> stringResource(R.string.turn_away_ai)
        phase == MatchPhase.SIMULATING -> null
        phase == MatchPhase.KICKOFF || phase == MatchPhase.GOAL_CELEBRATION || phase == MatchPhase.FULL_TIME -> null
        activeTeam == Team.HOME && mode == GameMode.PASS_AND_PLAY -> stringResource(R.string.turn_p1)
        activeTeam == Team.AWAY && mode == GameMode.PASS_AND_PLAY -> stringResource(R.string.turn_away_p2)
        mode == GameMode.ONLINE_GUEST && activeTeam == Team.AWAY -> stringResource(R.string.turn_home)
        mode == GameMode.ONLINE_GUEST && activeTeam == Team.HOME -> "Opponent Turn"
        mode == GameMode.ONLINE_HOST && activeTeam == Team.AWAY -> "Opponent Turn"
        activeTeam == Team.HOME -> stringResource(R.string.turn_home)
        else -> null
    } ?: return

    val dotColor = if (activeTeam == Team.HOME) palette.homePrimary else palette.awayPrimary

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = CharcoalPanel.copy(alpha = 0.82f)
    ) {
        Row(
            modifier = Modifier
                .border(1.dp, dotColor.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                color = IvoryChalk
            )
        }
    }
}
