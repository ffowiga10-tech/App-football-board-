package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.BoardMode
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CharcoalPanel
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.IvoryChalk
import com.example.ui.theme.MutedSage
import com.example.ui.theme.OnBrassGold

/**
 * Ergonomic translucent 4-button landscape controller split cleanly into left and right thumb zones:
 * - Rod Foosball mode: Slide Up, Slide Down (left) + Kick, Switch Rod (right)
 * - Flick Disc mode: Aim Left, Aim Right (left) + Hold-to-Flick, Next Pawn (right)
 */
@Composable
fun LandscapeControllerPad(
    boardMode: BoardMode,
    activeBadge: String,
    teamAccent: Color,
    enabled: Boolean,
    flickChargePower: Float,
    isChargingFlick: Boolean,
    onUpDownChanged: (dir: Int) -> Unit,
    onKickPressed: () -> Unit,
    onKickHoldChanged: (charging: Boolean) -> Unit,
    onSwitchRod: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isFoosball = boardMode == BoardMode.FOOSBALL

    val upLabel = stringResource(if (isFoosball) R.string.ctrl_up else R.string.ctrl_left)
    val downLabel = stringResource(if (isFoosball) R.string.ctrl_down else R.string.ctrl_right)
    val kickLabel = stringResource(if (isFoosball) R.string.ctrl_kick else R.string.ctrl_flick)
    val switchLabel = stringResource(if (isFoosball) R.string.ctrl_rod else R.string.ctrl_next)

    val cdUp = stringResource(R.string.cd_ctrl_up)
    val cdDown = stringResource(R.string.cd_ctrl_down)
    val cdKick = stringResource(R.string.cd_ctrl_kick)
    val cdRod = stringResource(R.string.cd_ctrl_rod)

    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        // Left thumb cluster: UP / DOWN (or LEFT / RIGHT)
        Column(
            modifier = Modifier.align(Alignment.BottomStart),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            HoldControllerButton(
                label = upLabel,
                icon = if (isFoosball) Icons.Filled.KeyboardArrowUp else Icons.AutoMirrored.Filled.RotateLeft,
                accentColor = teamAccent,
                enabled = enabled,
                contentDescription = cdUp,
                testTag = "ctrl_up_button",
                onPressChanged = { pressed -> onUpDownChanged(if (pressed) 1 else 0) }
            )
            HoldControllerButton(
                label = downLabel,
                icon = if (isFoosball) Icons.Filled.KeyboardArrowDown else Icons.AutoMirrored.Filled.RotateRight,
                accentColor = teamAccent,
                enabled = enabled,
                contentDescription = cdDown,
                testTag = "ctrl_down_button",
                onPressChanged = { pressed -> onUpDownChanged(if (pressed) -1 else 0) }
            )
        }

        // Right thumb cluster: SWITCH ROD (above) + KICK (primary bold action button)
        Column(
            modifier = Modifier.align(Alignment.BottomEnd),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TapControllerButton(
                label = switchLabel,
                badgeText = activeBadge,
                icon = Icons.Filled.SwapHoriz,
                accentColor = BrassGold,
                enabled = enabled,
                size = 64.dp,
                contentDescription = cdRod,
                testTag = "ctrl_switch_rod_button",
                onClick = onSwitchRod
            )

            // Primary Kick / Charge-Flick button
            KickActionButton(
                label = kickLabel,
                icon = if (isFoosball) Icons.Filled.SportsSoccer else Icons.Filled.Bolt,
                accentColor = teamAccent,
                enabled = enabled,
                isFoosball = isFoosball,
                chargePower = if (isChargingFlick) flickChargePower else 0f,
                contentDescription = cdKick,
                testTag = "ctrl_kick_button",
                onTapKick = onKickPressed,
                onChargeChanged = onKickHoldChanged
            )
        }
    }
}

@Composable
private fun HoldControllerButton(
    label: String,
    icon: ImageVector,
    accentColor: Color,
    enabled: Boolean,
    contentDescription: String,
    testTag: String,
    onPressChanged: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 700f),
        label = "hold_btn_scale"
    )
    val bgAlpha = if (!enabled) 0.35f else if (pressed) 0.92f else 0.72f
    val borderColor = if (pressed && enabled) accentColor else HairlineBorder.copy(alpha = 0.95f)

    Box(
        modifier = Modifier
            .size(66.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(
                if (pressed && enabled) accentColor.copy(alpha = 0.85f)
                else CharcoalPanel.copy(alpha = bgAlpha)
            )
            .border(width = if (pressed && enabled) 2.dp else 1.2.dp, color = borderColor, shape = CircleShape)
            .semantics { this.contentDescription = contentDescription }
            .testTag(testTag)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        pressed = true
                        onPressChanged(true)
                        try {
                            tryAwaitRelease()
                        } finally {
                            pressed = false
                            onPressChanged(false)
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (pressed && enabled) IvoryChalk else if (enabled) IvoryChalk else MutedSage,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                ),
                color = if (pressed && enabled) IvoryChalk else MutedSage
            )
        }
    }
}

@Composable
private fun TapControllerButton(
    label: String,
    badgeText: String,
    icon: ImageVector,
    accentColor: Color,
    enabled: Boolean,
    size: Dp,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.91f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 700f),
        label = "tap_btn_scale"
    )

    Box(
        modifier = Modifier
            .size(size)
            .scale(scale)
            .semantics { this.contentDescription = contentDescription }
            .testTag(testTag)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        pressed = true
                        try {
                            val released = tryAwaitRelease()
                            if (released) onClick()
                        } finally {
                            pressed = false
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(
                    if (pressed && enabled) accentColor.copy(alpha = 0.85f)
                    else CharcoalPanel.copy(alpha = if (enabled) 0.78f else 0.35f)
                )
                .border(
                    width = 1.4.dp,
                    color = if (enabled) accentColor.copy(alpha = 0.78f) else HairlineBorder,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (pressed && enabled) OnBrassGold else accentColor,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (pressed && enabled) OnBrassGold else IvoryChalk
                )
            }
        }

        // Small active rod badge pill (GK / DEF / MID / ATK or #1..#5)
        if (badgeText.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = accentColor,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .border(1.dp, CharcoalPanel, RoundedCornerShape(8.dp))
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = OnBrassGold,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun KickActionButton(
    label: String,
    icon: ImageVector,
    accentColor: Color,
    enabled: Boolean,
    isFoosball: Boolean,
    chargePower: Float,
    contentDescription: String,
    testTag: String,
    onTapKick: () -> Unit,
    onChargeChanged: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 700f),
        label = "kick_btn_scale"
    )

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (!isFoosball && chargePower > 0.02f) {
            // Compact horizontal charge meter when charging a flick shot
            Box(
                modifier = Modifier
                    .width(68.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(CharcoalPanel.copy(alpha = 0.85f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(chargePower.coerceIn(0f, 1f))
                        .height(6.dp)
                        .background(
                            Brush.horizontalGradient(listOf(BrassGold, accentColor))
                        )
                )
            }
            Spacer(Modifier.height(4.dp))
        }

        Box(
            modifier = Modifier
                .size(78.dp)
                .scale(scale)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = if (enabled) listOf(
                            accentColor.copy(alpha = if (pressed) 1f else 0.92f),
                            accentColor.copy(alpha = 0.68f)
                        ) else listOf(
                            CharcoalPanel.copy(alpha = 0.45f),
                            CharcoalPanel.copy(alpha = 0.30f)
                        )
                    )
                )
                .border(
                    width = 2.dp,
                    color = if (pressed && enabled) IvoryChalk else BrassGold.copy(alpha = if (enabled) 0.88f else 0.3f),
                    shape = CircleShape
                )
                .semantics { this.contentDescription = contentDescription }
                .testTag(testTag)
                .pointerInput(enabled, isFoosball) {
                    if (!enabled) return@pointerInput
                    detectTapGestures(
                        onPress = {
                            pressed = true
                            if (isFoosball) {
                                onTapKick()
                                try {
                                    tryAwaitRelease()
                                } finally {
                                    pressed = false
                                }
                            } else {
                                onChargeChanged(true)
                                try {
                                    tryAwaitRelease()
                                } finally {
                                    pressed = false
                                    onChargeChanged(false)
                                }
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) IvoryChalk else MutedSage,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    ),
                    color = if (enabled) IvoryChalk else MutedSage
                )
            }
        }
    }
}
