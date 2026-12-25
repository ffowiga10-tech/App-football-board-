package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Stadium
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.BoardMode
import com.example.data.BoardTheme
import com.example.data.CameraPreset
import com.example.data.ClubStats
import com.example.data.GraphicsQuality
import com.example.data.UserPreferences
import com.example.data.toPalette
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CharcoalPanel
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.IvoryChalk
import com.example.ui.theme.MutedSage
import com.example.ui.theme.OnBrassGold
import com.example.ui.theme.SuccessMint
import kotlin.math.roundToInt

private enum class SettingsTab(val testTag: String) {
    GRAPHICS("settings_tab_graphics"),
    AUDIO("settings_tab_audio"),
    CLUB("settings_tab_club")
}

@Composable
fun UnifiedSettingsDialog(
    preferences: UserPreferences,
    stats: ClubStats,
    isSignedIn: Boolean,
    userDisplayName: String?,
    coins: Long,
    onSelectGraphicsQuality: (GraphicsQuality) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleSfx: (Boolean) -> Unit,
    onToggleWhistle: (Boolean) -> Unit,
    onMasterVolumeChange: (Float) -> Unit,
    onSfxVolumeChange: (Float) -> Unit,
    onWhistleVolumeChange: (Float) -> Unit,
    onTestSound: () -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onSelectCameraPreset: (CameraPreset) -> Unit,
    onSelectBoardMode: (BoardMode) -> Unit,
    onSelectBoardTheme: (BoardTheme) -> Unit,
    onResetStats: () -> Unit,
    onOpenAiCoach: () -> Unit,
    onOpenStadiums: () -> Unit,
    onOpenOnlineLobby: () -> Unit,
    onDismiss: () -> Unit
) {
    var activeTab by remember { mutableStateOf(SettingsTab.GRAPHICS) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CharcoalPanel,
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .widthIn(max = 700.dp)
                .heightIn(max = 390.dp)
                .border(1.2.dp, BrassGold.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
                .testTag("unified_settings_dialog")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header: Title + 3 Horizontal Pill Tabs + Close Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = null, tint = BrassGold, modifier = Modifier.size(20.dp))
                        Text(
                            text = stringResource(R.string.settings_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = IvoryChalk
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(CharcoalSurface)
                            .border(1.dp, HairlineBorder, RoundedCornerShape(18.dp))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        SettingsTabButton(
                            label = stringResource(R.string.settings_tab_graphics),
                            icon = Icons.Filled.Tune,
                            selected = activeTab == SettingsTab.GRAPHICS,
                            tag = SettingsTab.GRAPHICS.testTag,
                            onClick = { activeTab = SettingsTab.GRAPHICS }
                        )
                        SettingsTabButton(
                            label = stringResource(R.string.settings_tab_audio),
                            icon = Icons.Filled.GraphicEq,
                            selected = activeTab == SettingsTab.AUDIO,
                            tag = SettingsTab.AUDIO.testTag,
                            onClick = { activeTab = SettingsTab.AUDIO }
                        )
                        SettingsTabButton(
                            label = stringResource(R.string.settings_tab_club),
                            icon = Icons.Filled.EmojiEvents,
                            selected = activeTab == SettingsTab.CLUB,
                            tag = SettingsTab.CLUB.testTag,
                            onClick = { activeTab = SettingsTab.CLUB }
                        )
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("settings_close_button")) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close), tint = MutedSage)
                    }
                }

                // Tab Body (scrollable safely on compact heights)
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (activeTab) {
                        SettingsTab.GRAPHICS -> GraphicsTabContent(
                            selected = preferences.graphicsQuality,
                            onSelect = onSelectGraphicsQuality
                        )

                        SettingsTab.AUDIO -> AudioTabContent(
                            preferences = preferences,
                            onToggleSound = onToggleSound,
                            onToggleSfx = onToggleSfx,
                            onToggleWhistle = onToggleWhistle,
                            onMasterVolumeChange = onMasterVolumeChange,
                            onSfxVolumeChange = onSfxVolumeChange,
                            onWhistleVolumeChange = onWhistleVolumeChange,
                            onTestSound = onTestSound,
                            onToggleHaptics = onToggleHaptics
                        )

                        SettingsTab.CLUB -> ClubTabContent(
                            preferences = preferences,
                            stats = stats,
                            isSignedIn = isSignedIn,
                            userDisplayName = userDisplayName,
                            coins = coins,
                            onSelectCameraPreset = onSelectCameraPreset,
                            onSelectBoardMode = onSelectBoardMode,
                            onSelectBoardTheme = onSelectBoardTheme,
                            onResetStats = onResetStats,
                            onOpenAiCoach = {
                                onDismiss()
                                onOpenAiCoach()
                            },
                            onOpenStadiums = {
                                onDismiss()
                                onOpenStadiums()
                            },
                            onOpenOnlineLobby = {
                                onDismiss()
                                onOpenOnlineLobby()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) BrassGold else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) OnBrassGold else MutedSage,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (selected) OnBrassGold else IvoryChalk
        )
    }
}

@Composable
private fun GraphicsTabContent(
    selected: GraphicsQuality,
    onSelect: (GraphicsQuality) -> Unit
) {
    Text(
        text = stringResource(R.string.graphics_preset_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MutedSage
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GraphicsQuality.entries.forEach { tier ->
            val active = tier == selected
            val icon = when (tier) {
                GraphicsQuality.QUALITY -> Icons.Filled.AutoAwesome
                GraphicsQuality.BALANCED -> Icons.Filled.Balance
                GraphicsQuality.PERFORMANCE -> Icons.Filled.Bolt
            }
            val shadowsLabel = when (tier.shadowLevel) {
                2 -> "Soft Multi"
                1 -> "Standard"
                else -> "Minimal"
            }
            val reflectionLabel = if (tier.reflectionsEnabled) "Glossy" else "Matte"
            val particleLabel = "${(tier.particleScale * 100).roundToInt()}%"

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (active) BrassGold.copy(alpha = 0.14f) else CharcoalSurface,
                border = BorderStroke(if (active) 2.dp else 1.dp, if (active) BrassGold else HairlineBorder),
                modifier = Modifier
                    .weight(1f)
                    .clickable { onSelect(tier) }
                    .testTag("graphics_preset_${tier.name.lowercase()}")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (active) BrassGold else MutedSage,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = tier.label,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (active) BrassGold else IvoryChalk
                            )
                        }
                        if (active) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Selected",
                                tint = BrassGold,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Text(
                        text = tier.tagline,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MutedSage,
                        minLines = 2
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(CharcoalPanel.copy(alpha = 0.72f))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        SpecRow("Shadows", shadowsLabel)
                        SpecRow("Reflections", reflectionLabel)
                        SpecRow("Particles", particleLabel)
                        SpecRow("Target", tier.specBadge, highlight = active)
                    }
                }
            }
        }
    }
}

@Composable
private fun SpecRow(label: String, value: String, highlight: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MutedSage)
        Text(
            value,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
            color = if (highlight) BrassGold else IvoryChalk
        )
    }
}

@Composable
private fun AudioTabContent(
    preferences: UserPreferences,
    onToggleSound: (Boolean) -> Unit,
    onToggleSfx: (Boolean) -> Unit,
    onToggleWhistle: (Boolean) -> Unit,
    onMasterVolumeChange: (Float) -> Unit,
    onSfxVolumeChange: (Float) -> Unit,
    onWhistleVolumeChange: (Float) -> Unit,
    onTestSound: () -> Unit,
    onToggleHaptics: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Left column: Volume sliders
        Column(
            modifier = Modifier
                .weight(1.2f)
                .clip(RoundedCornerShape(16.dp))
                .background(CharcoalSurface)
                .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            VolumeSliderRow(
                label = stringResource(R.string.audio_master_volume),
                value = preferences.masterVolume,
                enabled = preferences.soundEnabled,
                onValueChange = onMasterVolumeChange,
                tag = "master_volume_slider"
            )
            VolumeSliderRow(
                label = stringResource(R.string.audio_sfx_volume),
                value = preferences.sfxVolume,
                enabled = preferences.soundEnabled && preferences.sfxEnabled,
                onValueChange = onSfxVolumeChange,
                tag = "sfx_volume_slider"
            )
            VolumeSliderRow(
                label = stringResource(R.string.audio_whistle_volume),
                value = preferences.whistleVolume,
                enabled = preferences.soundEnabled && preferences.whistleEnabled,
                onValueChange = onWhistleVolumeChange,
                tag = "whistle_volume_slider"
            )
        }

        // Right column: Channel toggles, Haptics, and Test Sound button
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            CompactToggleRow(
                icon = if (preferences.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                title = stringResource(R.string.audio_master_toggle),
                checked = preferences.soundEnabled,
                onCheckedChange = onToggleSound,
                tag = "sound_toggle"
            )
            CompactToggleRow(
                icon = Icons.Filled.SportsSoccer,
                title = stringResource(R.string.audio_sfx_toggle),
                checked = preferences.sfxEnabled,
                enabled = preferences.soundEnabled,
                onCheckedChange = onToggleSfx,
                tag = "sfx_toggle"
            )
            CompactToggleRow(
                icon = Icons.Filled.GraphicEq,
                title = stringResource(R.string.audio_whistle_toggle),
                checked = preferences.whistleEnabled,
                enabled = preferences.soundEnabled,
                onCheckedChange = onToggleWhistle,
                tag = "whistle_toggle"
            )
            CompactToggleRow(
                icon = Icons.Filled.Vibration,
                title = stringResource(R.string.haptic_feedback),
                checked = preferences.hapticsEnabled,
                onCheckedChange = onToggleHaptics,
                tag = "haptics_toggle"
            )

            Button(
                onClick = onTestSound,
                enabled = preferences.soundEnabled,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = OnBrassGold),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("test_sound_button")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(5.dp))
                Text(stringResource(R.string.audio_test_button), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun VolumeSliderRow(
    label: String,
    value: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    tag: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                color = if (enabled) IvoryChalk else MutedSage
            )
            Text(
                text = "${(value * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (enabled) BrassGold else MutedSage
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = BrassGold,
                activeTrackColor = BrassGold,
                inactiveTrackColor = CharcoalPanel
            ),
            modifier = Modifier.fillMaxWidth().testTag(tag)
        )
    }
}

@Composable
private fun CompactToggleRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CharcoalSurface)
            .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = if (enabled && checked) BrassGold else MutedSage, modifier = Modifier.size(17.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                color = if (enabled) IvoryChalk else MutedSage
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = OnBrassGold,
                checkedTrackColor = BrassGold,
                uncheckedThumbColor = MutedSage,
                uncheckedTrackColor = Color(0xFF2B3530)
            )
        )
    }
}

@Composable
private fun ClubTabContent(
    preferences: UserPreferences,
    stats: ClubStats,
    isSignedIn: Boolean,
    userDisplayName: String?,
    coins: Long,
    onSelectCameraPreset: (CameraPreset) -> Unit,
    onSelectBoardMode: (BoardMode) -> Unit,
    onSelectBoardTheme: (BoardTheme) -> Unit,
    onResetStats: () -> Unit,
    onOpenAiCoach: () -> Unit,
    onOpenStadiums: () -> Unit,
    onOpenOnlineLobby: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Left: Camera, Board Mode, Table Finish
        Column(
            modifier = Modifier.weight(1.1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OptionChipRow(
                label = stringResource(R.string.camera_label),
                options = CameraPreset.entries,
                selected = preferences.cameraPreset,
                optionLabel = { it.label },
                onSelect = onSelectCameraPreset
            )
            OptionChipRow(
                label = stringResource(R.string.mode_label),
                options = BoardMode.entries,
                selected = preferences.boardMode,
                optionLabel = { it.label },
                onSelect = onSelectBoardMode
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.board_style_label).uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                    color = BrassGold
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BoardTheme.entries.forEach { theme ->
                        val active = theme == preferences.boardTheme
                        val swatch = theme.toPalette().frameTop
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) BrassGold.copy(alpha = 0.2f) else CharcoalSurface)
                                .border(1.dp, if (active) BrassGold else HairlineBorder, RoundedCornerShape(10.dp))
                                .clickable { onSelectBoardTheme(theme) }
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = theme.label.take(6),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = if (active) IvoryChalk else MutedSage
                            )
                        }
                    }
                }
            }
        }

        // Right: Club Records, Account/Stadium shortcuts & How to Play
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(CharcoalSurface)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.stats_title).uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                        color = BrassGold
                    )
                    if (stats.matchesPlayed > 0) {
                        TextButton(
                            onClick = onResetStats,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("reset_stats_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(14.dp), tint = MutedSage)
                            Spacer(Modifier.width(3.dp))
                            Text(stringResource(R.string.reset_stats), fontSize = 10.sp, color = MutedSage)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    CompactStat(stringResource(R.string.stat_matches), stats.matchesPlayed.toString())
                    CompactStat(stringResource(R.string.stat_wins), stats.wins.toString())
                    CompactStat(stringResource(R.string.stat_goals), stats.goalsScored.toString())
                    CompactStat("Streak", stats.bestStreak.toString())
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onOpenStadiums,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.65f)),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Filled.Stadium, contentDescription = null, tint = BrassGold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("$coins • Arena", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = IvoryChalk)
                }

                OutlinedButton(
                    onClick = onOpenOnlineLobby,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (isSignedIn) SuccessMint.copy(alpha = 0.6f) else HairlineBorder),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(
                        imageVector = if (isSignedIn) Icons.Filled.VerifiedUser else Icons.Filled.AccountCircle,
                        contentDescription = null,
                        tint = if (isSignedIn) SuccessMint else BrassGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (isSignedIn) (userDisplayName?.take(8) ?: "Linked") else "Sign In",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = IvoryChalk
                    )
                }
            }

            OutlinedButton(
                onClick = onOpenAiCoach,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.72f)),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_ai_coach_button")
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = BrassGold, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${stringResource(R.string.ai_coach_title)} • ${stringResource(R.string.ai_coach_subtitle)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = BrassGold
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CharcoalSurface)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(stringResource(R.string.how_to_play_title), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = BrassGold)
                Text(stringResource(R.string.how_to_play_hint), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MutedSage)
            }
        }
    }
}

@Composable
private fun <T> OptionChipRow(
    label: String,
    options: List<T>,
    selected: T,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
            color = BrassGold
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { option ->
                val active = option == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) BrassGold else CharcoalSurface)
                        .border(1.dp, if (active) BrassGold else HairlineBorder, RoundedCornerShape(10.dp))
                        .clickable { onSelect(option) }
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = optionLabel(option),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = if (active) OnBrassGold else IvoryChalk
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = BrassGold)
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = MutedSage)
    }
}
