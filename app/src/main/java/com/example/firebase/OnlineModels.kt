package com.example.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class OnlineUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Player",
    val provider: String = "google",
    val avatarColor: String = "#DC3E45",
    val matchesPlayed: Long = 0L,
    val wins: Long = 0L,
    val goalsScored: Long = 0L,
    val coins: Long = 0L,
    val unlockedStadiums: List<String> = listOf("classic_club"),
    val equippedStadiumId: String = "classic_club",
    val stadiumAdProgress: Map<String, Long> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OnlineMatchDoc(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val boardMode: String = "foosball",
    val status: String = "waiting",
    val hostUid: String = "",
    val hostName: String = "Home",
    val guestUid: String? = null,
    val guestName: String? = null,
    val memberUids: List<String> = emptyList(),
    val targetGoals: Long = 5L,
    val homeScore: Long = 0L,
    val awayScore: Long = 0L,
    val winnerUid: String? = null,
    val ballX: Double = 0.0,
    val ballY: Double = 0.0,
    val ballZ: Double = 0.0,
    val ballVx: Double = 0.0,
    val ballVy: Double = 0.0,
    val homeRodOffsets: List<Double> = listOf(0.0, 0.0, 0.0, 0.0),
    val homeRodKick: List<Double> = listOf(0.0, 0.0, 0.0, 0.0),
    val awayRodOffsets: List<Double> = listOf(0.0, 0.0, 0.0, 0.0),
    val awayRodKick: List<Double> = listOf(0.0, 0.0, 0.0, 0.0),
    val guestSlideDir: Long = 0L,
    val guestActiveRod: Long = 2L,
    val guestKickSeq: Long = 0L,
    val flickSync: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessageDoc(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val senderUid: String = "",
    val senderName: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EmojiReactionDoc(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val senderUid: String = "",
    val team: String = "HOME",
    val emoji: String = "⚽",
    @ServerTimestamp val createdAt: Timestamp? = null
)
