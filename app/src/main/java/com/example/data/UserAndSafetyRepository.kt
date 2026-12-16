package com.example.data

import android.content.Context
import com.example.R
import com.example.model.BlockedUser
import com.example.model.Connection
import com.example.model.ModerationAction
import com.example.model.PublicProfile
import com.example.model.SafetyReport
import com.example.model.SubscriptionRecord
import com.example.model.UserAccount
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class UserAndSafetyRepository(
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

    fun observeUserAccount(uid: String): Flow<UserAccount?> = flow {
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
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

    suspend fun getPublicProfile(uid: String): PublicProfile? {
        return try {
            requireUserId()
            val snap = db.collection("publicProfiles").document(uid).get().await()
            if (snap.exists()) {
                snap.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "publicProfiles/$uid")
            null
        }
    }

    fun observeOnlineUsersCount(): Flow<Int> = flow {
        val uid = requireUserId()
        val path = "publicProfiles"
        emitAll(
            db.collection("publicProfiles")
                .whereEqualTo("online", true)
                .snapshots()
                .map { snap -> snap.size() }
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

    suspend fun completeOnboarding(
        anonymousName: String,
        avatarId: String,
        appLanguage: String,
        country: String,
        gender: String,
        interests: List<String>
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val cleanName = anonymousName.trim().take(30).let { if (it.length < 3) "Stranger42" else it }
            val cleanInterests = interests.distinct().take(5)
            path = "users/$uid"

            val userPayload = mapOf(
                "userId" to uid,
                "anonymousName" to cleanName,
                "avatarId" to avatarId,
                "ageConfirmed" to true,
                "guidelinesAccepted" to true,
                "privacyAccepted" to true,
                "preferredLanguage" to appLanguage,
                "appLanguage" to appLanguage,
                "country" to country,
                "gender" to gender,
                "preferredGender" to "Any",
                "interests" to cleanInterests,
                "recentMatchedUids" to emptyList<String>(),
                "suspended" to false,
                "strikes" to 0L,
                "totalChats" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val publicPayload = mapOf(
                "userId" to uid,
                "anonymousName" to cleanName,
                "avatarId" to avatarId,
                "interests" to cleanInterests,
                "preferredLanguage" to appLanguage,
                "country" to country,
                "gender" to gender,
                "online" to true,
                "lastActiveAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val subPayload = mapOf(
                "userId" to uid,
                "plan" to "free",
                "status" to "inactive",
                "provider" to "none",
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(db.collection("users").document(uid), userPayload)
            batch.set(db.collection("publicProfiles").document(uid), publicPayload)
            batch.set(db.collection("subscriptions").document(uid), subPayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfilePreferences(
        anonymousName: String,
        avatarId: String,
        preferredLanguage: String,
        appLanguage: String,
        country: String,
        gender: String,
        preferredGender: String,
        interests: List<String>
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val cleanName = anonymousName.trim().take(30).let { if (it.length < 3) "Stranger42" else it }
            val cleanInterests = interests.distinct().take(5)
            path = "users/$uid"

            val batch = db.batch()
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "anonymousName" to cleanName,
                    "avatarId" to avatarId,
                    "preferredLanguage" to preferredLanguage,
                    "appLanguage" to appLanguage,
                    "country" to country,
                    "gender" to gender,
                    "preferredGender" to preferredGender,
                    "interests" to cleanInterests,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("publicProfiles").document(uid),
                mapOf(
                    "anonymousName" to cleanName,
                    "avatarId" to avatarId,
                    "preferredLanguage" to preferredLanguage,
                    "country" to country,
                    "gender" to gender,
                    "interests" to cleanInterests,
                    "online" to true,
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setOnlinePresence(online: Boolean): Result<Unit> {
        var path = "publicProfiles"
        return try {
            val uid = auth.currentUser?.uid ?: return Result.success(Unit)
            path = "publicProfiles/$uid"
            val doc = db.collection("publicProfiles").document(uid).get().await()
            if (doc.exists()) {
                db.collection("publicProfiles").document(uid).update(
                    mapOf(
                        "online" to online,
                        "lastActiveAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeBlockedUsers(uid: String): Flow<List<BlockedUser>> = flow {
        val path = "blockedUsers"
        emitAll(
            db.collection("blockedUsers")
                .whereEqualTo("blockerUid", uid)
                .snapshots()
                .map { snap -> snap.toObjects(BlockedUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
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

    suspend fun blockUser(blockedUid: String, blockedName: String): Result<Unit> {
        var path = "blockedUsers"
        return try {
            val uid = requireUserId()
            require(blockedUid != uid) { "Cannot block self" }
            val blockId = "${uid}__${blockedUid}"
            path = "blockedUsers/$blockId"
            db.collection("blockedUsers").document(blockId).set(
                mapOf(
                    "blockerUid" to uid,
                    "blockedUid" to blockedUid,
                    "blockedName" to blockedName.take(40),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun unblockUser(blockedUid: String): Result<Unit> {
        var path = "blockedUsers"
        return try {
            val uid = requireUserId()
            val blockId = "${uid}__${blockedUid}"
            path = "blockedUsers/$blockId"
            db.collection("blockedUsers").document(blockId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun submitReport(
        reportedUid: String,
        reportedName: String,
        roomId: String,
        category: String,
        details: String,
        evidenceSnippet: String
    ): Result<Unit> {
        var path = "reports"
        return try {
            val uid = requireUserId()
            val ref = db.collection("reports").document()
            path = ref.path
            ref.set(
                mapOf(
                    "reporterUid" to uid,
                    "reportedUid" to reportedUid,
                    "reportedName" to reportedName.take(40),
                    "roomId" to roomId,
                    "category" to category,
                    "details" to details.take(500),
                    "evidenceSnippet" to evidenceSnippet.take(500),
                    "status" to "open",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeConnections(uid: String): Flow<List<Connection>> = flow {
        val path = "connections"
        emitAll(
            db.collection("connections")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap -> snap.toObjects(Connection::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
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

    suspend fun updateConnectionNickname(connectionId: String, currentNicknames: Map<String, String>, targetUid: String, nickname: String): Result<Unit> {
        val path = "connections/$connectionId"
        return try {
            requireUserId()
            val updated = currentNicknames.toMutableMap()
            if (nickname.isBlank()) updated.remove(targetUid) else updated[targetUid] = nickname.trim().take(30)
            db.collection("connections").document(connectionId).update(
                mapOf(
                    "nicknames" to updated,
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

    suspend fun removeConnection(connectionId: String): Result<Unit> {
        val path = "connections/$connectionId"
        return try {
            requireUserId()
            db.collection("connections").document(connectionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeSubscription(uid: String): Flow<SubscriptionRecord?> = flow {
        val path = "subscriptions/$uid"
        emitAll(
            db.collection("subscriptions").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(SubscriptionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    suspend fun checkIsAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        if (user.isEmailVerified && user.email == "piyushkdawar00@gmail.com") return true
        return try {
            db.collection("admins").document(user.uid).get().await().exists()
        } catch (_: Exception) {
            false
        }
    }

    fun observeAdminReports(): Flow<List<SafetyReport>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("reports")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap -> snap.toObjects(SafetyReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, "reports")
                    }
                    throw error
                }
        )
    }

    fun observeAdminUsers(): Flow<List<UserAccount>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users")
                .limit(50)
                .snapshots()
                .map { snap -> snap.toObjects(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, "users")
                    }
                    throw error
                }
        )
    }

    fun observeAdminModerationActions(): Flow<List<ModerationAction>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("moderationActions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap -> snap.toObjects(ModerationAction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, "moderationActions")
                    }
                    throw error
                }
        )
    }

    fun observeAdminActiveRoomsCount(): Flow<Int> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("chatRooms")
                .whereEqualTo("status", "active")
                .snapshots()
                .map { it.size() }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, "chatRooms")
                    }
                    throw error
                }
        )
    }

    suspend fun adminResolveReport(
        report: SafetyReport,
        newStatus: String,
        suspendReportedUser: Boolean,
        reason: String
    ): Result<Unit> {
        return try {
            val adminUid = requireUserId()
            val batch = db.batch()
            batch.update(
                db.collection("reports").document(report.id),
                mapOf(
                    "status" to newStatus,
                    "reviewedBy" to adminUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (suspendReportedUser) {
                batch.update(
                    db.collection("users").document(report.reportedUid),
                    mapOf(
                        "suspended" to true,
                        "strikes" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val actionRef = db.collection("moderationActions").document()
            batch.set(
                actionRef,
                mapOf(
                    "actorUid" to adminUid,
                    "targetUid" to report.reportedUid,
                    "actionType" to if (suspendReportedUser) "suspend" else "dismiss_report",
                    "reason" to reason.ifBlank { "Reviewed by moderator" }.take(500),
                    "reportId" to report.id,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "reports/${report.id}")
            Result.failure(e)
        }
    }

    suspend fun adminToggleSuspend(targetUid: String, suspend: Boolean, reason: String): Result<Unit> {
        return try {
            val adminUid = requireUserId()
            val batch = db.batch()
            batch.update(
                db.collection("users").document(targetUid),
                mapOf(
                    "suspended" to suspend,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("moderationActions").document(),
                mapOf(
                    "actorUid" to adminUid,
                    "targetUid" to targetUid,
                    "actionType" to if (suspend) "suspend" else "unsuspend",
                    "reason" to reason.take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun logAiAutoBlock(reason: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("moderationActions").document().set(
                mapOf(
                    "actorUid" to uid,
                    "targetUid" to uid,
                    "actionType" to "ai_auto_block",
                    "reason" to reason.take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "moderationActions")
            Result.failure(e)
        }
    }

    suspend fun deleteAccountData(): Result<Unit> {
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            batch.delete(db.collection("matchmakingQueue").document(uid))
            batch.delete(db.collection("publicProfiles").document(uid))
            batch.delete(db.collection("users").document(uid))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users")
            Result.failure(e)
        }
    }
}
