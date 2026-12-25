package com.example.ai

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TAG = "AiCoachViewModel"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class CoachChatMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String
)

sealed interface AiCoachUiState {
    data object Idle : AiCoachUiState
    data object Loading : AiCoachUiState
    data class Streaming(val partialText: String) : AiCoachUiState
    data class Success(val text: String) : AiCoachUiState
    data class Error(val message: String, val failedPrompt: String) : AiCoachUiState
}

/**
 * Snapshot of live Pitch 3D state passed to Gemini Coach so answers stay tailored
 * to the player's current board mode, score, formation, difficulty, and club record.
 */
data class CoachMatchContext(
    val boardModeLabel: String,
    val gameModeLabel: String,
    val difficultyLabel: String,
    val formationLabel: String,
    val stadiumName: String,
    val homeScore: Int,
    val awayScore: Int,
    val isMatchActive: Boolean,
    val isFullTime: Boolean,
    val totalMatches: Int,
    val totalWins: Int,
    val totalGoals: Int,
    val coins: Long
) {
    fun toPromptSummary(): String = buildString {
        append("Board Mode: $boardModeLabel. ")
        append("Match Type: $gameModeLabel (AI: $difficultyLabel, Formation: $formationLabel). ")
        append("Stadium: $stadiumName. ")
        if (isMatchActive || isFullTime) {
            val status = if (isFullTime) "Final Score" else "Live Score"
            append("$status: Home $homeScore - Away $awayScore. ")
        }
        append("Club Record: $totalWins wins in $totalMatches matches, $totalGoals goals scored, $coins coins.")
    }
}

class AiCoachViewModel : ViewModel() {

    private val coachSystemInstruction = content {
        text(
            """
            You are the sharp, encouraging AI Tactical Coach for Pitch 3D, a 3D landscape tabletop football game on Android.
            Pitch 3D has two modes:
            - Rod Foosball: players use 4 buttons (Slide Up, Slide Down, Kick, Switch Rod) to control GK, DEF, MID, and FWD rods.
            - Flick Disc: players drag pawns back to aim/flick or use Left/Right/Charge-Flick/Next buttons. Formations: 1-2-2 (balanced), 1-1-3 (attacking), 2-2-1 (wall defense).
            AI levels: Rookie, Pro, Legend. Formats: First to 3, First to 5, 90s Blitz.
            Coins: 1 Online Win = 1 Coin, plus Rewarded Ads to unlock 4 custom themed stadiums.
            Keep replies concise (3 to 5 sentences max), punchy, practical, and easy to scan in landscape view. No walls of text.
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = coachSystemInstruction
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400; LOW minimizes latency safely.
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val modelHistory = mutableListOf<Content>()
    private var nextMessageId = 1L

    private val _messages = MutableStateFlow<List<CoachChatMessage>>(emptyList())
    val messages: StateFlow<List<CoachChatMessage>> = _messages.asStateFlow()

    private val _uiState = MutableStateFlow<AiCoachUiState>(AiCoachUiState.Idle)
    val uiState: StateFlow<AiCoachUiState> = _uiState.asStateFlow()

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    fun askCoach(userQuestion: String, matchContext: CoachMatchContext) {
        val trimmed = userQuestion.trim()
        if (trimmed.isEmpty()) return
        if (_uiState.value is AiCoachUiState.Loading || _uiState.value is AiCoachUiState.Streaming) {
            return
        }

        val contextualPrompt = "Current Pitch 3D Context: ${matchContext.toPromptSummary()}\n\nPlayer question: $trimmed"

        // Append the visible user message only if this isn't an immediate duplicate retry.
        val currentList = _messages.value
        if (currentList.lastOrNull()?.let { it.isUser && it.text == trimmed } != true) {
            _messages.value = currentList + CoachChatMessage(
                id = nextMessageId++,
                isUser = true,
                text = trimmed
            )
        }

        viewModelScope.launch {
            _uiState.value = AiCoachUiState.Loading
            try {
                val historySnapshot = modelHistory.toList()
                val fullReply = runWithFallback { model ->
                    // Reset back to Loading if a failover attempt restarts streaming.
                    _uiState.value = AiCoachUiState.Loading
                    val chat = model.startChat(history = historySnapshot)
                    val accumulated = StringBuilder()
                    chat.sendMessageStream(contextualPrompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            accumulated.append(delta)
                            _uiState.value = AiCoachUiState.Streaming(accumulated.toString())
                        }
                    }
                    accumulated.toString()
                }

                if (fullReply.isNotBlank()) {
                    modelHistory.add(content("user") { text(contextualPrompt) })
                    modelHistory.add(content("model") { text(fullReply) })
                    _messages.value = _messages.value + CoachChatMessage(
                        id = nextMessageId++,
                        isUser = false,
                        text = fullReply
                    )
                    _uiState.value = AiCoachUiState.Success(fullReply)
                } else {
                    _uiState.value = AiCoachUiState.Error(
                        message = "AI Coach returned an empty response. Please try again.",
                        failedPrompt = trimmed
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI Coach timed out after fallback attempt", e)
                _uiState.value = AiCoachUiState.Error(
                    message = "Request timed out. Please check your connection and retry.",
                    failedPrompt = trimmed
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Coach inference failed", e)
                _uiState.value = AiCoachUiState.Error(
                    message = e.localizedMessage ?: "Unable to reach AI Coach right now.",
                    failedPrompt = trimmed
                )
            }
        }
    }

    fun clearConversation() {
        modelHistory.clear()
        _messages.value = emptyList()
        _uiState.value = AiCoachUiState.Idle
    }
}
