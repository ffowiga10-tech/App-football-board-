package com.example.firebase

import android.content.Context
import com.example.R
import com.example.data.BoardDimensions
import com.example.data.BoardMode
import com.example.data.Team
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class OnlineRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to play online.")

    fun currentDisplayName(): String {
        val raw = auth.currentUser?.displayName?.trim().orEmpty()
        return if (raw.isNotEmpty()) raw.take(36) else "Player"
    }

    suspend fun ensureUserProfile(): Result<OnlineUserProfile> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                val profile = snap.toObject(OnlineUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: OnlineUserProfile(id = uid, userId = uid, displayName = currentDisplayName())
                Result.success(profile)
            } else {
                val name = currentDisplayName()
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to name,
                    "provider" to "google",
                    "avatarColor" to "#D9262B",
                    "matchesPlayed" to 0L,
                    "wins" to 0L,
                    "goalsScored" to 0L,
                    "coins" to 0L,
                    "unlockedStadiums" to listOf("classic_club"),
                    "equippedStadiumId" to "classic_club",
                    "stadiumAdProgress" to emptyMap<String, Long>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
                Result.success(OnlineUserProfile(id = uid, userId = uid, displayName = name))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordOnlineStats(won: Boolean, goalsScored: Int): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            val updates = mutableMapOf<String, Any>(
                "matchesPlayed" to FieldValue.increment(1L),
                "wins" to FieldValue.increment(if (won) 1L else 0L),
                "goalsScored" to FieldValue.increment(goalsScored.toLong().coerceAtLeast(0L)),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            // Strictly 1 Online Win = 1 Coin
            if (won) {
                updates["coins"] = FieldValue.increment(1L)
            }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun grantAdCoin(): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "coins" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun unlockStadiumWithCoins(stadiumId: String, costCoins: Int): Result<OnlineUserProfile> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            val updated = db.runTransaction { tx ->
                val snap = tx.get(ref)
                val profile = snap.toObject(OnlineUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Profile not found.")
                val owned = profile.unlockedStadiums.ifEmpty { listOf("classic_club") }.toMutableList()
                if (stadiumId in owned) {
                    tx.update(ref, mapOf("equippedStadiumId" to stadiumId, "updatedAt" to FieldValue.serverTimestamp()))
                    return@runTransaction profile.copy(unlockedStadiums = owned, equippedStadiumId = stadiumId)
                }
                if (profile.coins < costCoins.toLong()) {
                    throw IllegalStateException("Need ${costCoins - profile.coins} more coin(s) to unlock.")
                }
                val newCoins = (profile.coins - costCoins.toLong()).coerceAtLeast(0L)
                owned.add(stadiumId)
                tx.update(
                    ref,
                    mapOf(
                        "coins" to newCoins,
                        "unlockedStadiums" to owned.distinct(),
                        "equippedStadiumId" to stadiumId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                profile.copy(coins = newCoins, unlockedStadiums = owned.distinct(), equippedStadiumId = stadiumId)
            }.await()
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordStadiumAdWatch(stadiumId: String, requiredAds: Int): Result<Pair<OnlineUserProfile, Boolean>> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            val result = db.runTransaction { tx ->
                val snap = tx.get(ref)
                val profile = snap.toObject(OnlineUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Profile not found.")
                val owned = profile.unlockedStadiums.ifEmpty { listOf("classic_club") }.toMutableList()
                if (stadiumId in owned) {
                    return@runTransaction profile.copy(unlockedStadiums = owned) to true
                }
                val progressMap = profile.stadiumAdProgress.toMutableMap()
                val nextCount = (progressMap[stadiumId] ?: 0L) + 1L
                progressMap[stadiumId] = nextCount
                val unlockedNow = nextCount >= requiredAds.toLong()
                val updates = mutableMapOf<String, Any>(
                    "stadiumAdProgress" to progressMap,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val nextEquipped = if (unlockedNow) {
                    owned.add(stadiumId)
                    updates["unlockedStadiums"] = owned.distinct()
                    updates["equippedStadiumId"] = stadiumId
                    stadiumId
                } else profile.equippedStadiumId
                tx.update(ref, updates)
                profile.copy(
                    unlockedStadiums = owned.distinct(),
                    equippedStadiumId = nextEquipped,
                    stadiumAdProgress = progressMap
                ) to unlockedNow
            }.await()
            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun equipStadium(stadiumId: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "equippedStadiumId" to stadiumId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createRoom(boardMode: BoardMode, targetGoals: Int): Result<OnlineMatchDoc> {
        val code = generateRoomCode()
        val path = "matches/$code"
        return try {
            val uid = requireUserId()
            val name = currentDisplayName()
            val safeGoals = targetGoals.coerceIn(1, 15).toLong()
            val payload = mapOf(
                "roomCode" to code,
                "boardMode" to boardMode.id,
                "status" to "waiting",
                "hostUid" to uid,
                "hostName" to name,
                "memberUids" to listOf(uid),
                "targetGoals" to safeGoals,
                "homeScore" to 0L,
                "awayScore" to 0L,
                "ballX" to 0.0,
                "ballY" to 0.0,
                "ballZ" to 0.0,
                "ballVx" to 0.0,
                "ballVy" to 0.0,
                "homeRodOffsets" to listOf(0.0, 0.0, 0.0, 0.0),
                "homeRodKick" to listOf(0.0, 0.0, 0.0, 0.0),
                "awayRodOffsets" to listOf(0.0, 0.0, 0.0, 0.0),
                "awayRodKick" to listOf(0.0, 0.0, 0.0, 0.0),
                "guestSlideDir" to 0L,
                "guestActiveRod" to 2L,
                "guestKickSeq" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("matches").document(code).set(payload).await()
            Result.success(
                OnlineMatchDoc(
                    id = code,
                    roomCode = code,
                    boardMode = boardMode.id,
                    status = "waiting",
                    hostUid = uid,
                    hostName = name,
                    memberUids = listOf(uid),
                    targetGoals = safeGoals
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinRoomByCode(rawCode: String): Result<OnlineMatchDoc> {
        val code = rawCode.trim().uppercase().filter { it.isLetterOrDigit() }
        if (code.length < 4 || code.length > 8) {
            return Result.failure(IllegalArgumentException("Enter a valid 6-character room code."))
        }
        val path = "matches/$code"
        return try {
            val uid = requireUserId()
            val name = currentDisplayName()
            val ref = db.collection("matches").document(code)
            val snap = ref.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("Room $code not found."))
            }
            val match = snap.toObject(OnlineMatchDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Unable to read room data."))
            if (match.status != "waiting" || match.guestUid != null) {
                return Result.failure(IllegalStateException("Room $code is already full."))
            }
            if (match.hostUid == uid) {
                return Result.failure(IllegalStateException("You are already hosting room $code."))
            }
            val members = listOf(match.hostUid, uid)
            ref.update(
                mapOf(
                    "guestUid" to uid,
                    "guestName" to name,
                    "memberUids" to members,
                    "status" to "active",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(match.copy(guestUid = uid, guestName = name, memberUids = members, status = "active"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun findQuickMatchOrCreate(boardMode: BoardMode, targetGoals: Int): Result<OnlineMatchDoc> {
        val path = "matches"
        return try {
            val uid = requireUserId()
            val querySnap = db.collection("matches")
                .whereEqualTo("status", "waiting")
                .limit(20)
                .get()
                .await()

            val candidate = querySnap.documents
                .mapNotNull { it.toObject(OnlineMatchDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .firstOrNull {
                    it.hostUid != uid &&
                        it.guestUid == null &&
                        it.boardMode == boardMode.id &&
                        it.id.isNotBlank()
                }

            if (candidate != null) {
                joinRoomByCode(candidate.id)
            } else {
                createRoom(boardMode, targetGoals)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun cancelWaitingRoom(matchId: String): Result<Unit> {
        val path = "matches/$matchId"
        return try {
            requireUserId()
            db.collection("matches").document(matchId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeMatch(matchId: String): Flow<OnlineMatchDoc?> = flow {
        val uid = requireUserId()
        val path = "matches/$matchId"
        emitAll(
            db.collection("matches").document(matchId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(OnlineMatchDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun pushHostState(
        matchId: String,
        ballX: Float,
        ballY: Float,
        ballZ: Float,
        ballVx: Float,
        ballVy: Float,
        homeRodOffsets: List<Float>,
        homeRodKick: List<Float>,
        awayRodOffsets: List<Float>,
        awayRodKick: List<Float>,
        homeScore: Int,
        awayScore: Int,
        status: String = "active",
        winnerUid: String? = null,
        flickSync: String? = null
    ): Result<Unit> {
        val safeBallX = if (ballX.isFinite()) ballX.coerceIn(-4f, 4f).toDouble() else 0.0
        val safeBallY = if (ballY.isFinite()) ballY.coerceIn(-4f, 4f).toDouble() else 0.0
        val safeBallZ = if (ballZ.isFinite()) ballZ.coerceIn(0f, 3f).toDouble() else 0.0
        val safeBallVx = if (ballVx.isFinite()) ballVx.coerceIn(-15f, 15f).toDouble() else 0.0
        val safeBallVy = if (ballVy.isFinite()) ballVy.coerceIn(-15f, 15f).toDouble() else 0.0
        fun safeRodList(values: List<Float>): List<Double> = List(4) { idx ->
            val v = values.getOrElse(idx) { 0f }
            if (v.isFinite()) v.coerceIn(-2f, 2f).toDouble() else 0.0
        }
        val path = "matches/$matchId"
        return try {
            requireUserId()
            val payload = mutableMapOf<String, Any>(
                "ballX" to safeBallX,
                "ballY" to safeBallY,
                "ballZ" to safeBallZ,
                "ballVx" to safeBallVx,
                "ballVy" to safeBallVy,
                "homeRodOffsets" to safeRodList(homeRodOffsets),
                "homeRodKick" to safeRodList(homeRodKick),
                "awayRodOffsets" to safeRodList(awayRodOffsets),
                "awayRodKick" to safeRodList(awayRodKick),
                "homeScore" to homeScore.coerceIn(0, 30).toLong(),
                "awayScore" to awayScore.coerceIn(0, 30).toLong(),
                "status" to status,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (winnerUid != null) payload["winnerUid"] = winnerUid
            if (flickSync != null) payload["flickSync"] = flickSync.take(380)
            db.collection("matches").document(matchId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun pushGuestInput(
        matchId: String,
        slideDir: Int,
        activeRod: Int,
        kickSeq: Long,
        awayRodOffsets: List<Float>? = null,
        awayRodKick: List<Float>? = null,
        flickSync: String? = null
    ): Result<Unit> {
        fun safeRodList(values: List<Float>): List<Double> = List(4) { idx ->
            val v = values.getOrElse(idx) { 0f }
            if (v.isFinite()) v.coerceIn(-2f, 2f).toDouble() else 0.0
        }
        val path = "matches/$matchId"
        return try {
            requireUserId()
            val payload = mutableMapOf<String, Any>(
                "guestSlideDir" to slideDir.coerceIn(-1, 1).toLong(),
                "guestActiveRod" to activeRod.coerceIn(0, 3).toLong(),
                "guestKickSeq" to kickSeq.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (awayRodOffsets != null) payload["awayRodOffsets"] = safeRodList(awayRodOffsets)
            if (awayRodKick != null) payload["awayRodKick"] = safeRodList(awayRodKick)
            if (flickSync != null) payload["flickSync"] = flickSync.take(380)
            db.collection("matches").document(matchId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun finishMatch(matchId: String, winnerUid: String?): Result<Unit> {
        val path = "matches/$matchId"
        return try {
            requireUserId()
            val payload = mutableMapOf<String, Any>(
                "status" to "finished",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (winnerUid != null) payload["winnerUid"] = winnerUid
            db.collection("matches").document(matchId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeMessages(matchId: String): Flow<List<ChatMessageDoc>> = flow {
        val uid = requireUserId()
        val path = "matches/$matchId/messages"
        emitAll(
            db.collection("matches").document(matchId).collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessageDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendMessage(matchId: String, memberUids: List<String>, rawText: String): Result<Unit> {
        val text = rawText.trim().take(160)
        if (text.isEmpty() || memberUids.size != 2) {
            return Result.failure(IllegalArgumentException("Message cannot be empty."))
        }
        val path = "matches/$matchId/messages"
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "memberUids" to memberUids,
                "senderUid" to uid,
                "senderName" to currentDisplayName(),
                "text" to text,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("matches").document(matchId).collection("messages").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeReactions(matchId: String): Flow<List<EmojiReactionDoc>> = flow {
        val uid = requireUserId()
        val path = "matches/$matchId/reactions"
        emitAll(
            db.collection("matches").document(matchId).collection("reactions")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap -> snap.toObjects(EmojiReactionDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendReaction(matchId: String, memberUids: List<String>, team: Team, emoji: String): Result<Unit> {
        if (emoji !in BoardDimensions.ALLOWED_EMOJIS || memberUids.size != 2) {
            return Result.failure(IllegalArgumentException("Unsupported emoji."))
        }
        val path = "matches/$matchId/reactions"
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "memberUids" to memberUids,
                "senderUid" to uid,
                "team" to team.name,
                "emoji" to emoji,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("matches").document(matchId).collection("reactions").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(chars[Random.nextInt(chars.length)]) }
        }
    }
}
