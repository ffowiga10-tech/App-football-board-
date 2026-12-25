package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.BoardDimensions
import com.example.data.FloatingEmoji
import com.example.data.Team
import com.example.firebase.ChatMessageDoc
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CharcoalPanel
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CharcoalSurfaceHigh
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.IvoryChalk
import com.example.ui.theme.MutedSage
import com.example.ui.theme.OnBrassGold
import kotlin.math.roundToInt
import kotlin.math.sin

/** Compact floating emoji reaction bar positioned neatly in the landscape top bar. */
@Composable
fun EmojiReactionBar(
    unreadChatCount: Int,
    onEmojiTap: (String) -> Unit,
    onToggleChat: () -> Unit,
    showChatButton: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = CharcoalPanel.copy(alpha = 0.84f)
    ) {
        Row(
            modifier = Modifier
                .border(1.dp, HairlineBorder.copy(alpha = 0.9f), RoundedCornerShape(24.dp))
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            BoardDimensions.ALLOWED_EMOJIS.forEachIndexed { idx, emoji ->
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable { onEmojiTap(emoji) }
                        .testTag("emoji_btn_$idx"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = emoji,
                        fontSize = 18.sp
                    )
                }
            }

            if (showChatButton) {
                Box(
                    modifier = Modifier
                        .padding(start = 2.dp)
                        .height(22.dp)
                        .width(1.dp)
                        .background(HairlineBorder)
                )
                Box(modifier = Modifier.testTag("open_chat_button")) {
                    IconButton(onClick = onToggleChat) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = stringResource(R.string.cd_chat),
                            tint = if (unreadChatCount > 0) BrassGold else IvoryChalk,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (unreadChatCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 6.dp, end = 6.dp)
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(BrassGold),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = unreadChatCount.coerceAtMost(9).toString(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = OnBrassGold
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Rising animated emoji reaction bubbles floating over the sender's side of the 3D table. */
@Composable
fun FloatingEmojiLayer(
    emojis: List<FloatingEmoji>,
    modifier: Modifier = Modifier
) {
    if (emojis.isEmpty()) return
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wPx = constraints.maxWidth.toFloat()
        val hPx = constraints.maxHeight.toFloat()
        emojis.forEach { item ->
            val p = item.progress.coerceIn(0f, 1f)
            val baseX = if (item.team == Team.HOME) 0.22f else 0.78f
            val sway = sin(p * 8f) * 22f
            val xPx = wPx * (baseX + item.xOffsetFraction * 0.08f) + sway
            val yPx = hPx * (0.72f - p * 0.56f)
            val alpha = (1f - p * p).coerceIn(0f, 1f)
            val scale = if (p < 0.16f) 0.5f + (p / 0.16f) * 0.75f else 1.25f - p * 0.25f

            Text(
                text = item.emoji,
                fontSize = 36.sp,
                modifier = Modifier
                    .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
                    .scale(scale)
                    .alpha(alpha)
            )
        }
    }
}

/** Expandable right-side live chat drawer for online multiplayer matches in landscape view. */
@Composable
fun LiveChatDrawer(
    visible: Boolean,
    messages: List<ChatMessageDoc>,
    currentUserUid: String?,
    onSendMessage: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
        exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
        modifier = modifier
    ) {
        var draft by remember { mutableStateOf("") }
        val listState = rememberLazyListState()

        LaunchedEffect(messages.size) {
            if (messages.isNotEmpty()) {
                listState.animateScrollToItem(messages.lastIndex)
            }
        }

        val sendCurrent = {
            val cleaned = draft.trim()
            if (cleaned.isNotEmpty()) {
                onSendMessage(cleaned)
                draft = ""
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            // Subtle dismiss scrim on left side
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f))
                    .clickable(onClick = onDismiss)
            )

            Surface(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(300.dp)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding(),
                shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp),
                color = CharcoalPanel.copy(alpha = 0.96f),
                tonalElevation = 10.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(
                            1.dp,
                            HairlineBorder,
                            RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp)
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Header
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
                                imageVector = Icons.AutoMirrored.Filled.Chat,
                                contentDescription = null,
                                tint = BrassGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.chat_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = IvoryChalk
                            )
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_chat_button")) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.cd_close),
                                tint = MutedSage
                            )
                        }
                    }

                    // Messages list
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(CharcoalSurface)
                            .padding(8.dp)
                    ) {
                        if (messages.isEmpty()) {
                            Text(
                                text = stringResource(R.string.chat_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSage,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        } else {
                            LazyColumn(
                                state = listState,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(messages, key = { it.id.ifEmpty { "${it.senderUid}-${it.text}-${it.createdAt}" } }) { msg ->
                                    val isMine = currentUserUid != null && msg.senderUid == currentUserUid
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
                                    ) {
                                        Text(
                                            text = if (isMine) "You" else msg.senderName,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = if (isMine) BrassGold else MutedSage,
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isMine) BrassGold.copy(alpha = 0.24f) else CharcoalSurfaceHigh
                                        ) {
                                            Text(
                                                text = msg.text,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = IvoryChalk,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Quick preset phrases row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BoardDimensions.QUICK_CHAT_PHRASES.forEachIndexed { idx, phrase ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = CharcoalSurfaceHigh,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSendMessage(phrase) }
                                    .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                                    .testTag("quick_chat_$idx")
                            ) {
                                Text(
                                    text = phrase,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = IvoryChalk,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    // Message input row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it.take(160) },
                            placeholder = {
                                Text(
                                    stringResource(R.string.chat_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedSage
                                )
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodySmall.copy(color = IvoryChalk),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { sendCurrent() }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BrassGold,
                                unfocusedBorderColor = HairlineBorder,
                                cursorColor = BrassGold,
                                focusedContainerColor = CharcoalSurface,
                                unfocusedContainerColor = CharcoalSurface
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_input")
                        )

                        Surface(
                            shape = CircleShape,
                            color = BrassGold,
                            modifier = Modifier.testTag("chat_send_button")
                        ) {
                            IconButton(onClick = sendCurrent) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = stringResource(R.string.cd_send_message),
                                    tint = OnBrassGold,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
