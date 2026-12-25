package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.BoardMode
import com.example.data.BoardTheme
import com.example.data.ClubStats
import com.example.data.Difficulty
import com.example.data.Formation
import com.example.data.GameMode
import com.example.data.MatchFormat
import com.example.data.UserPreferences
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CharcoalPanel
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.IvoryChalk
import com.example.ui.theme.MutedSage
import com.example.ui.theme.OnBrassGold

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchSetupSheet(
    mode: GameMode,
    initialPrefs: UserPreferences,
    onDismiss: () -> Unit,
    onKickOff: (BoardMode, Difficulty, MatchFormat, Formation, BoardTheme) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var boardMode by remember { mutableStateOf(initialPrefs.boardMode) }
    var difficulty by remember { mutableStateOf(initialPrefs.difficulty) }
    var format by remember { mutableStateOf(initialPrefs.matchFormat) }
    var formation by remember { mutableStateOf(initialPrefs.formation) }
    var boardTheme by remember { mutableStateOf(initialPrefs.boardTheme) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CharcoalPanel,
        contentColor = IvoryChalk
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.setup_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = IvoryChalk
                    )
                    Text(
                        text = if (mode == GameMode.VS_AI) "Solo Match vs Tabletop AI" else "Local 2-Player Pass & Play",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSage
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close), tint = MutedSage)
                }
            }

            SetupOptionRow(
                label = stringResource(R.string.mode_label),
                options = BoardMode.entries,
                selected = boardMode,
                optionLabel = { it.label },
                onSelect = { boardMode = it }
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (mode == GameMode.VS_AI) {
                    Box(modifier = Modifier.weight(1f)) {
                        SetupOptionRow(
                            label = stringResource(R.string.difficulty_label),
                            options = Difficulty.entries,
                            selected = difficulty,
                            optionLabel = { it.label },
                            onSelect = { difficulty = it }
                        )
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
                    SetupOptionRow(
                        label = stringResource(R.string.match_length_label),
                        options = MatchFormat.entries,
                        selected = format,
                        optionLabel = { it.label },
                        onSelect = { format = it }
                    )
                }
            }

            if (boardMode == BoardMode.FLICK) {
                SetupOptionRow(
                    label = stringResource(R.string.formation_label),
                    options = Formation.entries,
                    selected = formation,
                    optionLabel = { it.label },
                    onSelect = { formation = it }
                )
            }

            SetupOptionRow(
                label = stringResource(R.string.board_style_label),
                options = BoardTheme.entries,
                selected = boardTheme,
                optionLabel = { it.label },
                onSelect = { boardTheme = it }
            )

            Button(
                onClick = { onKickOff(boardMode, difficulty, format, formation, boardTheme) },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = OnBrassGold),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("kick_off_button")
            ) {
                Icon(Icons.Filled.SportsSoccer, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.kick_off),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun <T> SetupOptionRow(
    label: String,
    options: List<T>,
    selected: T,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
            color = BrassGold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) BrassGold else CharcoalSurface)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) BrassGold else HairlineBorder,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onSelect(option) }
                        .padding(vertical = 10.dp, horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = optionLabel(option),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = if (isSelected) OnBrassGold else IvoryChalk
                    )
                }
            }
        }
    }
}

@Composable
fun ClubStatsDialog(
    stats: ClubStats,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CharcoalPanel,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, HairlineBorder, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(BrassGold.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = BrassGold, modifier = Modifier.size(18.dp))
                        }
                        Text(stringResource(R.string.stats_title), style = MaterialTheme.typography.headlineSmall, color = IvoryChalk)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close), tint = MutedSage)
                    }
                }

                if (stats.matchesPlayed == 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(CharcoalSurface)
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.SportsSoccer, contentDescription = null, tint = BrassGold, modifier = Modifier.size(28.dp))
                        Column {
                            Text("No matches logged yet", style = MaterialTheme.typography.titleSmall, color = IvoryChalk)
                            Text("Finish a match to track wins, goals, and streaks.", style = MaterialTheme.typography.bodySmall, color = MutedSage)
                        }
                    }
                } else {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile(stringResource(R.string.stat_matches), stats.matchesPlayed.toString(), Modifier.weight(1f))
                        StatTile(stringResource(R.string.stat_wins), stats.wins.toString(), Modifier.weight(1f))
                        StatTile(stringResource(R.string.stat_goals), stats.goalsScored.toString(), Modifier.weight(1f))
                        StatTile(stringResource(R.string.stat_streak), stats.bestStreak.toString(), Modifier.weight(1f))
                    }
                    TextButton(
                        onClick = onReset,
                        modifier = Modifier.align(Alignment.End).testTag("reset_stats_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = MutedSage)
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.reset_stats), color = MutedSage)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(CharcoalSurface)
            .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp), color = BrassGold)
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = MutedSage)
    }
}

@Composable
fun SettingsDialog(
    preferences: UserPreferences,
    onToggleSound: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CharcoalPanel,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, HairlineBorder, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall, color = IvoryChalk)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close), tint = MutedSage)
                    }
                }

                SettingSwitchRow(
                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                    title = stringResource(R.string.sound_effects),
                    checked = preferences.soundEnabled,
                    onCheckedChange = onToggleSound,
                    testTag = "sound_toggle"
                )

                SettingSwitchRow(
                    icon = Icons.Filled.Vibration,
                    title = stringResource(R.string.haptic_feedback),
                    checked = preferences.hapticsEnabled,
                    onCheckedChange = onToggleHaptics,
                    testTag = "haptics_toggle"
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(CharcoalSurface)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(stringResource(R.string.how_to_play_title), style = MaterialTheme.typography.titleSmall, color = BrassGold)
                    Text(stringResource(R.string.how_to_play_hint), style = MaterialTheme.typography.bodySmall, color = MutedSage)
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CharcoalSurface)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, contentDescription = null, tint = BrassGold, modifier = Modifier.size(18.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, color = IvoryChalk)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = OnBrassGold,
                checkedTrackColor = BrassGold,
                uncheckedThumbColor = MutedSage,
                uncheckedTrackColor = Color(0xFF2B3530)
            )
        )
    }
}
