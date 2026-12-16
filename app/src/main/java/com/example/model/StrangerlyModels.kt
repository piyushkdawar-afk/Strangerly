package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AppThemeMode(val id: String) {
    DARK("dark"),
    LIGHT("light")
}

enum class AppLanguage(val code: String, val displayName: String) {
    ENGLISH("en", "English"),
    HINDI("hi", "हिंदी"),
    HINGLISH("hinglish", "Hinglish")
}

enum class PhotoExpiryMode(val wireValue: String, val seconds: Int) {
    VIEW_ONCE("once", 0),
    FIVE_SEC("5s", 5),
    TEN_SEC("10s", 10),
    THIRTY_SEC("30s", 30)
}

data class AvatarOption(
    val id: String,
    val label: String,
    val primaryHex: Long,
    val secondaryHex: Long
)

val AVATAR_CATALOG = listOf(
    AvatarOption("fox", "Midnight Fox", 0xFF8B5CF6, 0xFFEC4899),
    AvatarOption("panda", "Silent Panda", 0xFF6366F1, 0xFF06B6D4),
    AvatarOption("cat", "Cosmic Cat", 0xFFEC4899, 0xFFF59E0B),
    AvatarOption("berry", "Blue Berry", 0xFF3B82F6, 0xFF8B5CF6),
    AvatarOption("astronaut", "Lost Astronaut", 0xFF14B8A6, 0xFF6366F1),
    AvatarOption("owl", "Neon Owl", 0xFFA855F7, 0xFF10B981),
    AvatarOption("wolf", "Velvet Wolf", 0xFF64748B, 0xFF8B5CF6),
    AvatarOption("rabbit", "Lunar Rabbit", 0xFFF43F5E, 0xFF8B5CF6)
)

val INTEREST_TAGS = listOf(
    "Music",
    "Movies",
    "Gaming",
    "Photography",
    "Fitness",
    "Medical",
    "Travel",
    "Relationships",
    "Anime",
    "Memes",
    "Technology",
    "Late Night Talks",
    "Random",
    "Deep Conversations",
    "Study Partner"
)

val COUNTRY_OPTIONS = listOf("Any", "India", "USA", "UK", "Canada", "Germany", "Singapore", "Global")
val GENDER_OPTIONS = listOf("Prefer not to say", "Female", "Male", "Non-binary")
val PREFERRED_GENDER_OPTIONS = listOf("Any", "Female", "Male", "Non-binary")
val LANGUAGE_PREF_OPTIONS = listOf("any" to "Any", "en" to "English", "hi" to "Hindi", "hinglish" to "Hinglish")

val REPORT_CATEGORIES = listOf(
    "Harassment",
    "Nudity or sexual content",
    "Suspected underage user",
    "Spam",
    "Scam",
    "Hate speech",
    "Threats",
    "Other"
)

val USERNAME_PREFIXES = listOf(
    "MidnightFox", "SilentPanda", "CosmicCat", "BlueBerry",
    "LostAstronaut", "NeonOwl", "VelvetWolf", "LunarRabbit",
    "StarlightJay", "EchoRaven", "ShadowLynx", "PixelKoala"
)

fun generateRandomAnonymousName(): String {
    val prefix = USERNAME_PREFIXES.random()
    val suffix = (10..99).random()
    return "$prefix$suffix"
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val anonymousName: String = "",
    val avatarId: String = "fox",
    val ageConfirmed: Boolean = false,
    val guidelinesAccepted: Boolean = false,
    val privacyAccepted: Boolean = false,
    val preferredLanguage: String = "en",
    val appLanguage: String = "en",
    val country: String = "India",
    val gender: String = "Prefer not to say",
    val preferredGender: String = "Any",
    val interests: List<String> = emptyList(),
    val recentMatchedUids: List<String> = emptyList(),
    val suspended: Boolean = false,
    val strikes: Long = 0L,
    val totalChats: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val anonymousName: String = "",
    val avatarId: String = "fox",
    val interests: List<String> = emptyList(),
    val preferredLanguage: String = "en",
    val country: String = "India",
    val gender: String = "Prefer not to say",
    val online: Boolean = false,
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchmakingQueueEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val anonymousName: String = "",
    val avatarId: String = "fox",
    val interests: List<String> = emptyList(),
    val preferredLanguage: String = "en",
    val country: String = "India",
    val gender: String = "Prefer not to say",
    val preferredGender: String = "Any",
    val relaxPreferences: Boolean = false,
    val blockedUids: List<String> = emptyList(),
    val recentMatchedUids: List<String> = emptyList(),
    val status: String = "waiting",
    val matchedRoomId: String? = null,
    val matchedPartnerUid: String? = null,
    @ServerTimestamp val enteredAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatRoom(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantAvatars: Map<String, String> = emptyMap(),
    val sharedInterests: List<String> = emptyList(),
    val roomType: String = "stranger",
    val status: String = "active",
    val endedBy: String? = null,
    val mediaConsent: Map<String, String> = emptyMap(),
    val typingUids: List<String> = emptyList(),
    val activeGame: String? = null,
    val gamePrompt: String? = null,
    val gamePromptId: String? = null,
    val mysteryAnswers: Map<String, String>? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val senderId: String = "",
    val memberUids: List<String> = emptyList(),
    val type: String = "text",
    val text: String = "",
    val mediaId: String? = null,
    val mediaDurationSec: Long? = null,
    val photoExpiryMode: String? = null,
    val replyToId: String? = null,
    val replyToPreview: String? = null,
    val reactions: Map<String, String> = emptyMap(),
    val readBy: List<String> = emptyList(),
    val deleted: Boolean = false,
    val flaggedLink: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MediaItem(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val senderId: String = "",
    val memberUids: List<String> = emptyList(),
    val mediaType: String = "photo",
    val payloadBase64: String = "",
    val caption: String? = null,
    val expiryMode: String = "once",
    val durationSec: Long = 0L,
    val viewedBy: List<String> = emptyList(),
    val expired: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Connection(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val memberAvatars: Map<String, String> = emptyMap(),
    val nicknames: Map<String, String> = emptyMap(),
    val roomId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BlockedUser(
    @DocumentId val id: String = "",
    val blockerUid: String = "",
    val blockedUid: String = "",
    val blockedName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SafetyReport(
    @DocumentId val id: String = "",
    val reporterUid: String = "",
    val reportedUid: String = "",
    val reportedName: String = "",
    val roomId: String = "",
    val category: String = "",
    val details: String = "",
    val evidenceSnippet: String = "",
    val status: String = "open",
    val reviewedBy: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ModerationAction(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val targetUid: String = "",
    val actionType: String = "",
    val reason: String = "",
    val reportId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SubscriptionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val plan: String = "free",
    val status: String = "inactive",
    val provider: String = "none",
    @ServerTimestamp val updatedAt: Timestamp? = null
)
