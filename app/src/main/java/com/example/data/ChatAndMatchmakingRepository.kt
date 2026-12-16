package com.example.data

import android.content.Context
import com.example.R
import com.example.model.ChatMessage
import com.example.model.ChatRoom
import com.example.model.MatchmakingQueueEntry
import com.example.model.MediaItem
import com.example.model.PhotoExpiryMode
import com.example.model.UserAccount
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class ChatAndMatchmakingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    suspend fun enterQueueAndTryMatch(
        account: UserAccount,
        blockedUids: Set<String>,
        relaxPreferences: Boolean
    ): Result<String?> {
        return try {
            val uid = requireUserId()
            check(uid == account.userId)
            val queueRef = db.collection("matchmakingQueue").document(uid)

            val queuePayload = mapOf(
                "userId" to uid,
                "anonymousName" to account.anonymousName,
                "avatarId" to account.avatarId,
                "interests" to account.interests.take(5),
                "preferredLanguage" to account.preferredLanguage,
                "country" to account.country,
                "gender" to account.gender,
                "preferredGender" to account.preferredGender,
                "relaxPreferences" to relaxPreferences,
                "blockedUids" to blockedUids.take(100),
                "recentMatchedUids" to account.recentMatchedUids.take(10),
                "status" to "waiting",
                "enteredAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            queueRef.set(queuePayload).await()

            val matchedRoomId = attemptAtomicMatch(account, blockedUids, relaxPreferences)
            Result.success(matchedRoomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "matchmakingQueue")
            Result.failure(e)
        }
    }

    suspend fun attemptAtomicMatch(
        account: UserAccount,
        blockedUids: Set<String>,
        relaxPreferences: Boolean
    ): String? {
        val uid = requireUserId()
        val candidatesSnap = db.collection("matchmakingQueue")
            .whereEqualTo("status", "waiting")
            .limit(30)
            .get()
            .await()

        val nowMs = System.currentTimeMillis()
        val staleThresholdMs = 120_000L // Ignore stale entries older than 2 minutes

        val scoredCandidates = candidatesSnap.documents.mapNotNull { doc ->
            val candidate = doc.toObject(MatchmakingQueueEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return@mapNotNull null
            if (candidate.userId == uid || candidate.status != "waiting") return@mapNotNull null
            if (candidate.userId in blockedUids || uid in candidate.blockedUids) return@mapNotNull null
            val enteredMs = candidate.enteredAt?.toDate()?.time ?: nowMs
            if (nowMs - enteredMs > staleThresholdMs) return@mapNotNull null

            val isImmediateRepeat = candidate.userId in account.recentMatchedUids || uid in candidate.recentMatchedUids
            if (isImmediateRepeat && !relaxPreferences) return@mapNotNull null

            // Check optional filters unless relaxed
            val langCompatible = account.preferredLanguage == "any" ||
                candidate.preferredLanguage == "any" ||
                account.preferredLanguage == candidate.preferredLanguage
            if (!langCompatible && !relaxPreferences && !candidate.relaxPreferences) return@mapNotNull null

            val genderMatchA = account.preferredGender == "Any" || account.preferredGender == candidate.gender
            val genderMatchB = candidate.preferredGender == "Any" || candidate.preferredGender == account.gender
            if ((!genderMatchA || !genderMatchB) && !relaxPreferences && !candidate.relaxPreferences) return@mapNotNull null

            val sharedInterests = account.interests.intersect(candidate.interests.toSet())
            var score = sharedInterests.size * 25
            if (account.preferredLanguage == candidate.preferredLanguage) score += 20
            if (account.country == candidate.country) score += 10
            if (!isImmediateRepeat) score += 15
            candidate to score
        }.sortedByDescending { it.second }

        for ((partner, _) in scoredCandidates) {
            val roomId = "room_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val myQueueRef = db.collection("matchmakingQueue").document(uid)
            val partnerQueueRef = db.collection("matchmakingQueue").document(partner.userId)
            val roomRef = db.collection("chatRooms").document(roomId)

            val sharedInterests = account.interests.intersect(partner.interests.toSet()).toList().take(5)
            val committed = try {
                db.runTransaction { tx ->
                    val myDoc = tx.get(myQueueRef)
                    val partnerDoc = tx.get(partnerQueueRef)
                    if (!myDoc.exists() || !partnerDoc.exists()) return@runTransaction false
                    if (myDoc.getString("status") != "waiting" || partnerDoc.getString("status") != "waiting") {
                        return@runTransaction false
                    }

                    val roomPayload = mapOf(
                        "participantUids" to listOf(uid, partner.userId),
                        "participantNames" to mapOf(uid to account.anonymousName, partner.userId to partner.anonymousName),
                        "participantAvatars" to mapOf(uid to account.avatarId, partner.userId to partner.avatarId),
                        "sharedInterests" to sharedInterests,
                        "roomType" to "stranger",
                        "status" to "active",
                        "mediaConsent" to mapOf(uid to "none", partner.userId to "none"),
                        "typingUids" to emptyList<String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    tx.set(roomRef, roomPayload)
                    tx.update(
                        myQueueRef,
                        mapOf(
                            "status" to "matched",
                            "matchedRoomId" to roomId,
                            "matchedPartnerUid" to partner.userId,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.update(
                        partnerQueueRef,
                        mapOf(
                            "status" to "matched",
                            "matchedRoomId" to roomId,
                            "matchedPartnerUid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    true
                }.await()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                false
            }

            if (committed) {
                // Record recent match history on owner doc
                val updatedRecents = (listOf(partner.userId) + account.recentMatchedUids).distinct().take(10)
                db.collection("users").document(uid).update(
                    mapOf(
                        "recentMatchedUids" to updatedRecents,
                        "totalChats" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                return roomId
            }
        }
        return null
    }

    suspend fun relaxQueuePreferences(): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("matchmakingQueue").document(uid).update(
                mapOf(
                    "relaxPreferences" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "matchmakingQueue")
            Result.failure(e)
        }
    }

    suspend fun cancelMatchmaking(): Result<Unit> {
        return try {
            val uid = auth.currentUser?.uid ?: return Result.success(Unit)
            db.collection("matchmakingQueue").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "matchmakingQueue")
            Result.failure(e)
        }
    }

    fun observeQueueEntry(uid: String): Flow<MatchmakingQueueEntry?> = flow {
        val path = "matchmakingQueue/$uid"
        emitAll(
            db.collection("matchmakingQueue").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(MatchmakingQueueEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeChatRoom(roomId: String): Flow<ChatRoom?> = flow {
        val uid = requireUserId()
        val path = "chatRooms/$roomId"
        emitAll(
            db.collection("chatRooms").document(roomId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(roomId: String, uid: String): Flow<List<ChatMessage>> = flow {
        val path = "chatRooms/$roomId/messages"
        emitAll(
            db.collection("chatRooms").document(roomId)
                .collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendMessage(
        roomId: String,
        memberUids: List<String>,
        type: String,
        text: String,
        mediaId: String? = null,
        mediaDurationSec: Long? = null,
        photoExpiryMode: String? = null,
        replyToId: String? = null,
        replyToPreview: String? = null,
        flaggedLink: Boolean = false
    ): Result<Unit> {
        var path = "chatRooms/$roomId/messages"
        return try {
            val uid = requireUserId()
            val msgRef = db.collection("chatRooms").document(roomId).collection("messages").document()
            path = msgRef.path
            val payload = mapOf(
                "roomId" to roomId,
                "senderId" to uid,
                "memberUids" to memberUids,
                "type" to type,
                "text" to text.take(1000),
                "mediaId" to mediaId,
                "mediaDurationSec" to mediaDurationSec,
                "photoExpiryMode" to photoExpiryMode,
                "replyToId" to replyToId,
                "replyToPreview" to replyToPreview?.take(140),
                "reactions" to emptyMap<String, String>(),
                "readBy" to listOf(uid),
                "deleted" to false,
                "flaggedLink" to flaggedLink,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            msgRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteOwnMessage(roomId: String, messageId: String): Result<Unit> {
        val path = "chatRooms/$roomId/messages/$messageId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "deleted" to true,
                    "text" to "",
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

    suspend fun toggleReaction(roomId: String, message: ChatMessage, emoji: String): Result<Unit> {
        val path = "chatRooms/$roomId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            val updated = message.reactions.toMutableMap()
            if (updated[uid] == emoji) updated.remove(uid) else updated[uid] = emoji
            db.document(path).update(
                mapOf(
                    "reactions" to updated,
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

    suspend fun markMessagesRead(roomId: String, unreadMessages: List<ChatMessage>): Result<Unit> {
        return try {
            val uid = requireUserId()
            if (unreadMessages.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            unreadMessages.take(15).forEach { msg ->
                if (uid !in msg.readBy) {
                    val ref = db.collection("chatRooms").document(roomId).collection("messages").document(msg.id)
                    batch.update(
                        ref,
                        mapOf(
                            "readBy" to (msg.readBy + uid).distinct().take(2),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chatRooms/$roomId/messages")
            Result.failure(e)
        }
    }

    suspend fun setTypingStatus(roomId: String, currentTypingUids: List<String>, isTyping: Boolean): Result<Unit> {
        val path = "chatRooms/$roomId"
        return try {
            val uid = requireUserId()
            val updated = if (isTyping) (currentTypingUids + uid).distinct().take(2)
            else currentTypingUids.filter { it != uid }
            if (updated == currentTypingUids) return Result.success(Unit)
            db.document(path).update(
                mapOf(
                    "typingUids" to updated,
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

    suspend fun updateMediaConsent(roomId: String, currentMap: Map<String, String>, newState: String): Result<Unit> {
        val path = "chatRooms/$roomId"
        return try {
            val uid = requireUserId()
            val updated = currentMap.toMutableMap().apply { put(uid, newState) }
            db.document(path).update(
                mapOf(
                    "mediaConsent" to updated,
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

    suspend fun uploadMediaItem(
        roomId: String,
        memberUids: List<String>,
        mediaType: String,
        payloadBase64: String,
        caption: String?,
        expiryMode: String,
        durationSec: Long
    ): Result<String> {
        var path = "media"
        return try {
            val uid = requireUserId()
            val ref = db.collection("media").document()
            path = ref.path
            val payload = mapOf(
                "roomId" to roomId,
                "senderId" to uid,
                "memberUids" to memberUids,
                "mediaType" to mediaType,
                "payloadBase64" to payloadBase64,
                "caption" to caption?.take(200)?.takeIf { it.isNotBlank() },
                "expiryMode" to expiryMode,
                "durationSec" to durationSec.coerceIn(0L, 60L),
                "viewedBy" to emptyList<String>(),
                "expired" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchMediaItem(mediaId: String): Result<MediaItem?> {
        val path = "media/$mediaId"
        return try {
            requireUserId()
            val snap = db.document(path).get().await()
            val item = if (snap.exists()) snap.toObject(MediaItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) else null
            Result.success(item)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun markMediaViewed(media: MediaItem): Result<Unit> {
        val path = "media/${media.id}"
        return try {
            val uid = requireUserId()
            val updatedViewed = (media.viewedBy + uid).distinct().take(2)
            db.document(path).update(
                mapOf(
                    "viewedBy" to updatedViewed,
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

    suspend fun expireAndWipeMedia(mediaId: String): Result<Unit> {
        val path = "media/$mediaId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "expired" to true,
                    "payloadBase64" to "",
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

    suspend fun endChatRoomAndRevokeMedia(roomId: String): Result<Unit> {
        val path = "chatRooms/$roomId"
        return try {
            val uid = requireUserId()
            db.document(path).update(
                mapOf(
                    "status" to "ended",
                    "endedBy" to uid,
                    "typingUids" to emptyList<String>(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Immediately revoke/delete ephemeral media for this room
            val mediaSnap = db.collection("media")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
            val batch = db.batch()
            mediaSnap.documents.forEach { doc ->
                if (doc.getString("roomId") == roomId) {
                    batch.delete(doc.reference)
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun reopenReconnectedRoom(roomId: String): Result<Unit> {
        val path = "chatRooms/$roomId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "status" to "active",
                    "typingUids" to emptyList<String>(),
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

    suspend fun startRoomGame(roomId: String, gameType: String, promptText: String, promptId: String): Result<Unit> {
        val path = "chatRooms/$roomId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "activeGame" to gameType,
                    "gamePrompt" to promptText.take(500),
                    "gamePromptId" to promptId.take(64),
                    "mysteryAnswers" to emptyMap<String, String>(),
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

    suspend fun submitMysteryAnswer(roomId: String, currentAnswers: Map<String, String>, answer: String): Result<Unit> {
        val path = "chatRooms/$roomId"
        return try {
            val uid = requireUserId()
            val updated = currentAnswers.toMutableMap().apply { put(uid, answer.trim().take(240)) }
            db.document(path).update(
                mapOf(
                    "mysteryAnswers" to updated,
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

    /**
     * Sends a private reconnect request. Never reveals one-sided interest unless reciprocal request exists.
     * Returns true if a mutual connection was created!
     */
    suspend fun requestMutualReconnect(
        partnerUid: String,
        myName: String,
        myAvatar: String,
        partnerName: String,
        partnerAvatar: String,
        sourceRoomId: String
    ): Result<Boolean> {
        return try {
            val uid = requireUserId()
            val myReqId = "${uid}__${partnerUid}"
            db.collection("connectionRequests").document(myReqId).set(
                mapOf(
                    "fromUid" to uid,
                    "toUid" to partnerUid,
                    "fromName" to myName.take(30),
                    "fromAvatar" to myAvatar,
                    "roomId" to sourceRoomId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Check if partner already sent reciprocal request (rule allows read ONLY now that myReq exists!)
            val reverseReqId = "${partnerUid}__${uid}"
            val reverseSnap = try {
                db.collection("connectionRequests").document(reverseReqId).get().await()
            } catch (_: Exception) {
                null
            }

            if (reverseSnap != null && reverseSnap.exists()) {
                val sorted = listOf(uid, partnerUid).sorted()
                val connectionId = "${sorted[0]}__${sorted[1]}"
                val persistentRoomId = "conn_${sorted[0].take(8)}_${sorted[1].take(8)}"

                val batch = db.batch()
                batch.set(
                    db.collection("chatRooms").document(persistentRoomId),
                    mapOf(
                        "participantUids" to sorted,
                        "participantNames" to mapOf(uid to myName, partnerUid to partnerName),
                        "participantAvatars" to mapOf(uid to myAvatar, partnerUid to partnerAvatar),
                        "sharedInterests" to emptyList<String>(),
                        "roomType" to "reconnected",
                        "status" to "active",
                        "mediaConsent" to mapOf(uid to "none", partnerUid to "none"),
                        "typingUids" to emptyList<String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    db.collection("connections").document(connectionId),
                    mapOf(
                        "memberUids" to sorted,
                        "memberNames" to mapOf(uid to myName, partnerUid to partnerName),
                        "memberAvatars" to mapOf(uid to myAvatar, partnerUid to partnerAvatar),
                        "nicknames" to emptyMap<String, String>(),
                        "roomId" to persistentRoomId,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
                Result.success(true)
            } else {
                Result.success(false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "connectionRequests")
            Result.failure(e)
        }
    }
}
