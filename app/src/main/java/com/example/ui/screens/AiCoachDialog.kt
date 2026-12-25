package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ai.AiCoachUiState
import com.example.ai.CoachChatMessage
import com.example.ai.CoachMatchContext
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CharcoalPanel
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.IvoryChalk
import com.example.ui.theme.MutedSage
import com.example.ui.theme.OnBrassGold

@Composable
fun AiCoachDialog(
    messages: List<CoachChatMessage>,
    uiState: AiCoachUiState,
    matchContext: CoachMatchContext,
    onAsk: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val isBusy = uiState is AiCoachUiState.Loading || uiState is AiCoachUiState.Streaming

    val quickPrompts = listOf(
        stringResource(R.string.ai_coach_chip_match),
        stringResource(R.string.ai_coach_chip_beat_ai),
        stringResource(R.string.ai_coach_chip_formation)
    )

    // Auto-scroll to the newest message or streaming chunk.
    val streamingLen = (uiState as? AiCoachUiState.Streaming)?.partialText?.length ?: 0
    LaunchedEffect(messages.size, streamingLen, uiState) {
        val totalItems = messages.size +
            (if (uiState is AiCoachUiState.Loading || uiState is AiCoachUiState.Streaming || uiState is AiCoachUiState.Error) 1 else 0)
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CharcoalPanel.copy(alpha = 0.97f),
            border = BorderStroke(1.2.dp, BrassGold.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .widthIn(max = 680.dp)
                .heightIn(max = 380.dp)
                .testTag("ai_coach_dialog")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(BrassGold.copy(alpha = 0.18f))
                                .border(1.dp, BrassGold.copy(alpha = 0.6f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = BrassGold,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.ai_coach_title).uppercase(),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp
                                ),
                                color = IvoryChalk
                            )
                            Text(
                                text = "${stringResource(R.string.ai_coach_subtitle)}  •  ${matchContext.boardModeLabel}  •  ${matchContext.stadiumName}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = MutedSage
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (messages.isNotEmpty() && !isBusy) {
                            IconButton(
                                onClick = onClear,
                                modifier = Modifier.testTag("ai_coach_clear_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = stringResource(R.string.ai_coach_clear),
                                    tint = MutedSage,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("ai_coach_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.cd_close),
                                tint = IvoryChalk
                            )
                        }
                    }
                }

                // Quick-prompt chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickPrompts.forEachIndexed { idx, label ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = CharcoalSurface,
                            border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(enabled = !isBusy) { onAsk(label) }
                                .testTag("ai_coach_chip_$idx")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isBusy) MutedSage else BrassGold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                // Scrollable conversation pane
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(CharcoalSurface.copy(alpha = 0.65f))
                        .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    if (messages.isEmpty() && uiState is AiCoachUiState.Idle) {
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 22.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = stringResource(R.string.ai_coach_welcome),
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSage
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                CoachBubble(text = msg.text, isUser = msg.isUser)
                            }

                            when (uiState) {
                                is AiCoachUiState.Loading -> {
                                    item(key = "loading") {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(vertical = 4.dp)
                                        ) {
                                            CircularProgressIndicator(
                                                color = BrassGold,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Coach is analyzing…",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MutedSage
                                            )
                                        }
                                    }
                                }
                                is AiCoachUiState.Streaming -> {
                                    item(key = "streaming") {
                                        CoachBubble(text = uiState.partialText, isUser = false)
                                    }
                                }
                                is AiCoachUiState.Error -> {
                                    item(key = "error") {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = DangerCoral.copy(alpha = 0.16f),
                                            border = BorderStroke(1.dp, DangerCoral.copy(alpha = 0.6f)),
                                            modifier = Modifier.fillMaxWidth().testTag("ai_coach_error_banner")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.ErrorOutline,
                                                    contentDescription = null,
                                                    tint = DangerCoral,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = uiState.message,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = IvoryChalk,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                TextButton(
                                                    onClick = { onAsk(uiState.failedPrompt) },
                                                    modifier = Modifier.testTag("ai_coach_retry_button")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Refresh,
                                                        contentDescription = null,
                                                        tint = BrassGold,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Spacer(Modifier.width(3.dp))
                                                    Text(
                                                        text = stringResource(R.string.ai_coach_retry),
                                                        color = BrassGold,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                else -> Unit
                            }
                        }
                    }
                }

                // Bottom prompt input bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.ai_coach_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSage,
                                maxLines = 1
                            )
                        },
                        singleLine = true,
                        enabled = !isBusy,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = IvoryChalk),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (inputText.isNotBlank() && !isBusy) {
                                    onAsk(inputText)
                                    inputText = ""
                                }
                            }
                        ),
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
                            .height(50.dp)
                            .testTag("ai_coach_input")
                    )

                    Surface(
                        shape = CircleShape,
                        color = if (inputText.isNotBlank() && !isBusy) BrassGold else CharcoalSurface
                    ) {
                        IconButton(
                            onClick = {
                                if (inputText.isNotBlank() && !isBusy) {
                                    onAsk(inputText)
                                    inputText = ""
                                }
                            },
                            enabled = inputText.isNotBlank() && !isBusy,
                            modifier = Modifier.testTag("ai_coach_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = stringResource(R.string.cd_ai_send),
                                tint = if (inputText.isNotBlank() && !isBusy) OnBrassGold else MutedSage,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CoachBubble(text: String, isUser: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 14.dp,
                topEnd = 14.dp,
                bottomStart = if (isUser) 14.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 14.dp
            ),
            color = if (isUser) BrassGold.copy(alpha = 0.22f) else CharcoalPanel,
            border = BorderStroke(
                1.dp,
                if (isUser) BrassGold.copy(alpha = 0.55f) else HairlineBorder
            ),
            modifier = Modifier.widthIn(max = 460.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = IvoryChalk,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}
