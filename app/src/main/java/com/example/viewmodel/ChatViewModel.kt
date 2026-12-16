package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiModerationService
import com.example.data.ChatAndMatchmakingRepository
import com.example.data.UserAndSafetyRepository
import com.example.media.ImageSanitizer
import com.example.model.ChatMessage
import com.example.model.ChatRoom
import com.example.model.MediaItem
import com.example.model.PhotoExpiryMode
import com.example.model.UiState
import com.example.model.UserAccount
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class ActivePhotoViewerState(
    val media: MediaItem,
    val bitmap: Bitmap?,
    val blurredBitmap: Bitmap? = null,
    val remainingSec: Int = 10,
    val isRevealed: Boolean = false
)

data class IceBreakerSuggestion(
    val category: String,
    val question: String,
    val triggeredBySilence: Boolean = true
)

data class MessageTranslationState(
    val isLoading: Boolean = false,
    val detectedLanguage: String = "",
    val translatedText: String = "",
    val visible: Boolean = true
)

fun languageNameFromCode(code: String?): String = when (code?.lowercase()) {
    "hi" -> "Hindi"
    "hinglish" -> "Hinglish"
    "th" -> "Thai"
    "es" -> "Spanish"
    "fr" -> "French"
    "de" -> "German"
    "ja" -> "Japanese"
    "ko" -> "Korean"
    "ar" -> "Arabic"
    else -> "English"
}

class ChatViewModel(
    private val chatRepo: ChatAndMatchmakingRepository,
    private val userRepo: UserAndSafetyRepository,
    private val aiService: AiModerationService,
    private val roomId: String,
    private val currentUserId: String
) : ViewModel() {

    private companion object {
        const val TAG = "ChatViewModel"
        const val STOP_TIMEOUT_MS = 5000L
        const val SILENCE_THRESHOLD_MS = 25_000L
        val TRUTH_PROMPTS = listOf(
            "What is a small decision you made that unexpectedly changed your year?",
            "What is your most embarrassing college or school memory?",
            "What song are you listening to on repeat these days?",
            "What would you do first with ₹1 crore?",
            "What is your biggest unpopular opinion?"
        )
        val DARE_PROMPTS = listOf(
            "Describe your current mood using only 3 emojis and zero explanation.",
            "Share the weirdest food combination you secretly enjoy.",
            "Send a 5-second voice note humming your favorite tune.",
            "Write a two-line poem about whatever is right in front of you."
        )
        val MYSTERY_QUESTIONS = listOf(
            "If you could teleport anywhere for the next 2 hours, where would you go?",
            "What is one habit you are proud of building?",
            "Midnight tea/coffee or early morning sunrise walk — and why?",
            "What movie or series would you wipe from memory just to watch fresh again?"
        )
    }

    private fun Throwable.unwrapFirestoreError(): Throwable {
        val fsErr = generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsErr == null && this is CancellationException) throw this
        return fsErr ?: this
    }

    val roomState: StateFlow<UiState<ChatRoom?>> = chatRepo.observeChatRoom(roomId)
        .map<ChatRoom?, UiState<ChatRoom?>> { UiState.Success(it) }
        .catch { err ->
            val root = err.unwrapFirestoreError()
            Log.w(TAG, "Error observing room", root)
            emit(UiState.Error(root.message ?: "Failed to load chat room"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = chatRepo.observeMessages(roomId, currentUserId)
        .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
        .catch { err ->
            val root = err.unwrapFirestoreError()
            Log.w(TAG, "Error observing messages", root)
            emit(UiState.Error(root.message ?: "Failed to load messages"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val _replyTarget = MutableStateFlow<ChatMessage?>(null)
    val replyTarget: StateFlow<ChatMessage?> = _replyTarget.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _chatNotice = MutableStateFlow<String?>(null)
    val chatNotice: StateFlow<String?> = _chatNotice.asStateFlow()

    private val _iceBreakerState = MutableStateFlow<UiState<String>>(UiState.Success(""))
    val iceBreakerState: StateFlow<UiState<String>> = _iceBreakerState.asStateFlow()

    private val _photoViewerState = MutableStateFlow<ActivePhotoViewerState?>(null)
    val photoViewerState: StateFlow<ActivePhotoViewerState?> = _photoViewerState.asStateFlow()

    private val _reconnectState = MutableStateFlow<String>("none") // "none", "sent", "mutual"
    val reconnectState: StateFlow<String> = _reconnectState.asStateFlow()

    private val _voiceCache = MutableStateFlow<Map<String, MediaItem>>(emptyMap())
    val voiceCache: StateFlow<Map<String, MediaItem>> = _voiceCache.asStateFlow()

    private val _activeIceBreakerSuggestion = MutableStateFlow<IceBreakerSuggestion?>(null)
    val activeIceBreakerSuggestion: StateFlow<IceBreakerSuggestion?> = _activeIceBreakerSuggestion.asStateFlow()

    private val _isGeneratingIceBreaker = MutableStateFlow(false)
    val isGeneratingIceBreaker: StateFlow<Boolean> = _isGeneratingIceBreaker.asStateFlow()

    private val _messageTranslations = MutableStateFlow<Map<String, MessageTranslationState>>(emptyMap())
    val messageTranslations: StateFlow<Map<String, MessageTranslationState>> = _messageTranslations.asStateFlow()

    private val _isTranslatingDraft = MutableStateFlow(false)
    val isTranslatingDraft: StateFlow<Boolean> = _isTranslatingDraft.asStateFlow()

    private val _composeTargetLanguage = MutableStateFlow("English")
    val composeTargetLanguage: StateFlow<String> = _composeTargetLanguage.asStateFlow()

    private val _partnerRegionHint = MutableStateFlow<String?>(null)
    val partnerRegionHint: StateFlow<String?> = _partnerRegionHint.asStateFlow()

    private val recentMessageTimestamps = ArrayDeque<Long>()
    private var typingDebounceJob: Job? = null
    private var photoTimerJob: Job? = null
    private var silenceMonitorJob: Job? = null
    private var loadedPartnerProfileUid: String? = null
    private var currentLanguageCode: String = "en"
    private var lastActivityMs: Long = System.currentTimeMillis()
    private var lastActivityCount: Int = -1
    private var promptedForCurrentSilenceWindow: Boolean = false
    private var styleToggleIndex: Int = 0

    init {
        startSilenceMonitor()
    }

    fun updateLanguageCode(code: String) {
        currentLanguageCode = code
    }

    fun loadPartnerLanguageIfNeeded(partnerUid: String) {
        if (partnerUid.isBlank() || loadedPartnerProfileUid == partnerUid) return
        loadedPartnerProfileUid = partnerUid
        viewModelScope.launch {
            val profile = userRepo.getPublicProfile(partnerUid) ?: return@launch
            _composeTargetLanguage.value = languageNameFromCode(profile.preferredLanguage)
            _partnerRegionHint.value = profile.country.takeIf { it.isNotBlank() && it != "Any" && it != "Global" }
        }
    }

    fun setComposeTargetLanguage(languageName: String) {
        _composeTargetLanguage.value = languageName
    }

    private fun startSilenceMonitor() {
        silenceMonitorJob?.cancel()
        silenceMonitorJob = viewModelScope.launch {
            while (isActive) {
                delay(2000L)
                val room = (roomState.value as? UiState.Success)?.data ?: continue
                if (room.status != "active") {
                    _activeIceBreakerSuggestion.value = null
                    continue
                }
                val messages = (messagesState.value as? UiState.Success)?.data ?: continue

                // Reset silence window whenever message count changes or someone is typing
                if (messages.size != lastActivityCount || room.typingUids.isNotEmpty()) {
                    lastActivityCount = messages.size
                    val latestMsgTime = messages.lastOrNull()?.createdAt?.toDate()?.time
                    lastActivityMs = maxOf(latestMsgTime ?: 0L, System.currentTimeMillis() - 1000L)
                    if (room.typingUids.isNotEmpty()) {
                        lastActivityMs = System.currentTimeMillis()
                    }
                    promptedForCurrentSilenceWindow = false
                    if (room.typingUids.isNotEmpty() && _activeIceBreakerSuggestion.value != null) {
                        // Keep card visible until user sends or dismisses, unless they already started chatting
                    }
                    continue
                }

                val silentElapsed = System.currentTimeMillis() - lastActivityMs
                if (silentElapsed >= SILENCE_THRESHOLD_MS &&
                    !promptedForCurrentSilenceWindow &&
                    _activeIceBreakerSuggestion.value == null &&
                    !_isGeneratingIceBreaker.value
                ) {
                    promptedForCurrentSilenceWindow = true
                    fetchIceBreakerSuggestion(
                        sharedInterests = room.sharedInterests,
                        languageCode = currentLanguageCode,
                        triggeredBySilence = true,
                        showErrorNotice = false
                    )
                }
            }
        }
    }

    fun clearNotice() {
        _chatNotice.value = null
    }

    fun setReplyTarget(message: ChatMessage?) {
        _replyTarget.value = message
    }

    fun onDraftChanged(text: String) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        if (room.status != "active") return
        val currentlyTyping = currentUserId in room.typingUids
        val wantsTyping = text.isNotBlank()
        if (wantsTyping != currentlyTyping) {
            viewModelScope.launch {
                chatRepo.setTypingStatus(roomId, room.typingUids, wantsTyping)
            }
        }
        typingDebounceJob?.cancel()
        if (wantsTyping) {
            typingDebounceJob = viewModelScope.launch {
                delay(3500L)
                val latestRoom = (roomState.value as? UiState.Success)?.data ?: return@launch
                chatRepo.setTypingStatus(roomId, latestRoom.typingUids, false)
            }
        }
    }

    fun markVisibleUnreadAsRead(messages: List<ChatMessage>, readReceiptsEnabled: Boolean) {
        if (!readReceiptsEnabled) return
        val unread = messages.filter { it.senderId != currentUserId && currentUserId !in it.readBy }
        if (unread.isEmpty()) return
        viewModelScope.launch {
            chatRepo.markMessagesRead(roomId, unread)
        }
    }

    fun sendTextMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        val room = (roomState.value as? UiState.Success)?.data ?: return
        if (room.status != "active") {
            _chatNotice.value = "Chat has ended."
            return
        }

        // Anti-spam rate limit: max 8 messages per 10s
        val now = System.currentTimeMillis()
        while (recentMessageTimestamps.isNotEmpty() && now - recentMessageTimestamps.first() > 10_000L) {
            recentMessageTimestamps.removeFirst()
        }
        if (recentMessageTimestamps.size >= 8) {
            _chatNotice.value = "Slow down! Anti-spam rate limit reached."
            return
        }
        recentMessageTimestamps.addLast(now)

        viewModelScope.launch {
            _isSending.value = true
            try {
                val modResult = aiService.moderateText(text)
                if (modResult.isFailure) {
                    val err = modResult.exceptionOrNull()
                    _chatNotice.value = "Safety check failed: ${err?.localizedMessage ?: "Try again"}"
                    return@launch
                }
                val verdict = modResult.getOrThrow()
                if (!verdict.allowed) {
                    userRepo.logAiAutoBlock("Blocked message (${verdict.category}): ${verdict.reason}")
                    _chatNotice.value = "Message blocked by safety moderation (${verdict.category})."
                    return@launch
                }

                val reply = _replyTarget.value
                val res = chatRepo.sendMessage(
                    roomId = roomId,
                    memberUids = room.participantUids,
                    type = "text",
                    text = text,
                    replyToId = reply?.id,
                    replyToPreview = reply?.text?.take(80),
                    flaggedLink = verdict.containsSuspiciousLink
                )
                if (res.isSuccess) {
                    _replyTarget.value = null
                    chatRepo.setTypingStatus(roomId, room.typingUids, false)
                } else {
                    _chatNotice.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to send message"
                }
            } finally {
                _isSending.value = false
            }
        }
    }

    fun deleteMessage(message: ChatMessage) {
        if (message.senderId != currentUserId) return
        viewModelScope.launch {
            chatRepo.deleteOwnMessage(roomId, message.id)
        }
    }

    fun toggleReaction(message: ChatMessage, emoji: String) {
        viewModelScope.launch {
            chatRepo.toggleReaction(roomId, message, emoji)
        }
    }

    fun updateMediaConsent(newState: String) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            val res = chatRepo.updateMediaConsent(roomId, room.mediaConsent, newState)
            if (res.isFailure) {
                _chatNotice.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to update media permission"
            }
        }
    }

    fun sendDisappearingPhoto(bitmap: Bitmap, caption: String, expiryMode: PhotoExpiryMode) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        if (room.status != "active") return
        viewModelScope.launch {
            _isSending.value = true
            try {
                val modResult = aiService.moderateImage(bitmap, caption.takeIf { it.isNotBlank() })
                if (modResult.isFailure) {
                    _chatNotice.value = "Photo moderation failed: ${modResult.exceptionOrNull()?.localizedMessage ?: "Error"}"
                    return@launch
                }
                val verdict = modResult.getOrThrow()
                if (!verdict.allowed) {
                    userRepo.logAiAutoBlock("Blocked photo (${verdict.category}): ${verdict.reason}")
                    _chatNotice.value = "Photo blocked by safety moderation (${verdict.category})."
                    return@launch
                }

                val base64 = ImageSanitizer.compressToBase64(bitmap)
                val mediaRes = chatRepo.uploadMediaItem(
                    roomId = roomId,
                    memberUids = room.participantUids,
                    mediaType = "photo",
                    payloadBase64 = base64,
                    caption = caption,
                    expiryMode = expiryMode.wireValue,
                    durationSec = expiryMode.seconds.toLong()
                )
                if (mediaRes.isFailure) {
                    _chatNotice.value = mediaRes.exceptionOrNull()?.localizedMessage ?: "Failed to upload photo"
                    return@launch
                }
                val mediaId = mediaRes.getOrThrow()
                chatRepo.sendMessage(
                    roomId = roomId,
                    memberUids = room.participantUids,
                    type = "photo",
                    text = caption.ifBlank { "Disappearing photo" },
                    mediaId = mediaId,
                    mediaDurationSec = expiryMode.seconds.toLong(),
                    photoExpiryMode = expiryMode.wireValue
                )
            } finally {
                _isSending.value = false
            }
        }
    }

    fun openDisappearingPhoto(mediaId: String) {
        viewModelScope.launch {
            val res = chatRepo.fetchMediaItem(mediaId)
            val item = res.getOrNull()
            if (item == null || item.expired || item.payloadBase64.isBlank()) {
                _chatNotice.value = "Photo expired and auto-deleted."
                return@launch
            }
            val bitmap = ImageSanitizer.decodeBase64ToBitmap(item.payloadBase64)
            if (bitmap == null) {
                _chatNotice.value = "Unable to decode photo"
                return@launch
            }
            val blurred = ImageSanitizer.createFastBlurBitmap(bitmap, 14)
            chatRepo.markMediaViewed(item)
            _photoViewerState.value = ActivePhotoViewerState(
                media = item,
                bitmap = bitmap,
                blurredBitmap = blurred,
                remainingSec = 10,
                isRevealed = false
            )
        }
    }

    fun revealPhotoAndStartCountdown() {
        val current = _photoViewerState.value ?: return
        if (current.isRevealed) return
        _photoViewerState.value = current.copy(isRevealed = true)
        photoTimerJob?.cancel()
        photoTimerJob = viewModelScope.launch {
            var left = 10
            while (isActive && left > 0) {
                delay(1000L)
                left -= 1
                _photoViewerState.value = _photoViewerState.value?.copy(remainingSec = left)
            }
            closeAndExpirePhoto()
        }
    }

    fun closeAndExpirePhoto() {
        photoTimerJob?.cancel()
        photoTimerJob = null
        val active = _photoViewerState.value
        _photoViewerState.value = null
        if (active != null) {
            viewModelScope.launch {
                chatRepo.expireAndWipeMedia(active.media.id)
            }
        }
    }

    fun sendVoiceMessage(bytes: ByteArray, durationSec: Int) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        if (room.status != "active") return
        viewModelScope.launch {
            _isSending.value = true
            try {
                val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                val mediaRes = chatRepo.uploadMediaItem(
                    roomId = roomId,
                    memberUids = room.participantUids,
                    mediaType = "voice",
                    payloadBase64 = base64,
                    caption = null,
                    expiryMode = "voice_60s",
                    durationSec = durationSec.toLong()
                )
                if (mediaRes.isFailure) {
                    _chatNotice.value = mediaRes.exceptionOrNull()?.localizedMessage ?: "Failed to send voice note"
                    return@launch
                }
                chatRepo.sendMessage(
                    roomId = roomId,
                    memberUids = room.participantUids,
                    type = "voice",
                    text = "Voice message (${durationSec}s)",
                    mediaId = mediaRes.getOrThrow(),
                    mediaDurationSec = durationSec.toLong()
                )
            } finally {
                _isSending.value = false
            }
        }
    }

    fun loadVoiceMedia(mediaId: String, onLoaded: (MediaItem) -> Unit) {
        val cached = _voiceCache.value[mediaId]
        if (cached != null) {
            onLoaded(cached)
            return
        }
        viewModelScope.launch {
            val res = chatRepo.fetchMediaItem(mediaId)
            val item = res.getOrNull()
            if (item != null && !item.expired && item.payloadBase64.isNotBlank()) {
                _voiceCache.value = _voiceCache.value + (mediaId to item)
                onLoaded(item)
            } else {
                _chatNotice.value = "Voice message expired or unavailable."
            }
        }
    }

    private suspend fun fetchIceBreakerSuggestion(
        sharedInterests: List<String>,
        languageCode: String,
        triggeredBySilence: Boolean,
        showErrorNotice: Boolean
    ) {
        _isGeneratingIceBreaker.value = true
        _iceBreakerState.value = UiState.Loading
        val styleHint = if (styleToggleIndex % 2 == 0) "unpopular_opinion" else "hypothetical"
        styleToggleIndex += 1
        try {
            val res = aiService.generateIceBreaker(sharedInterests, languageCode, styleHint)
            if (res.isSuccess) {
                val prompt = res.getOrThrow()
                _iceBreakerState.value = UiState.Success(prompt.question)
                _activeIceBreakerSuggestion.value = IceBreakerSuggestion(
                    category = prompt.category,
                    question = prompt.question,
                    triggeredBySilence = triggeredBySilence
                )
            } else {
                val msg = res.exceptionOrNull()?.localizedMessage ?: "Could not generate Ice Breaker"
                _iceBreakerState.value = UiState.Error(msg)
                if (showErrorNotice) {
                    _chatNotice.value = msg
                }
            }
        } finally {
            _isGeneratingIceBreaker.value = false
        }
    }

    fun triggerIceBreaker(languageCode: String) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            fetchIceBreakerSuggestion(
                sharedInterests = room.sharedInterests,
                languageCode = languageCode,
                triggeredBySilence = false,
                showErrorNotice = true
            )
        }
    }

    fun shuffleIceBreaker(languageCode: String) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            fetchIceBreakerSuggestion(
                sharedInterests = room.sharedInterests,
                languageCode = languageCode,
                triggeredBySilence = false,
                showErrorNotice = true
            )
        }
    }

    fun sendSuggestedIceBreaker() {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        val suggestion = _activeIceBreakerSuggestion.value ?: return
        _activeIceBreakerSuggestion.value = null
        lastActivityMs = System.currentTimeMillis()
        promptedForCurrentSilenceWindow = false
        viewModelScope.launch {
            chatRepo.sendMessage(
                roomId = roomId,
                memberUids = room.participantUids,
                type = "icebreaker",
                text = "[${suggestion.category}] ${suggestion.question}"
            )
        }
    }

    fun dismissIceBreaker() {
        _activeIceBreakerSuggestion.value = null
        lastActivityMs = System.currentTimeMillis()
        promptedForCurrentSilenceWindow = true
    }

    fun startTruthOrDare(isTruth: Boolean) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        val prompt = if (isTruth) "Truth: ${TRUTH_PROMPTS.random()}" else "Dare: ${DARE_PROMPTS.random()}"
        viewModelScope.launch {
            chatRepo.startRoomGame(roomId, "truth_or_dare", prompt, System.currentTimeMillis().toString())
            chatRepo.sendMessage(roomId, room.participantUids, "game", prompt)
        }
    }

    fun startMysteryQuestion() {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        val prompt = MYSTERY_QUESTIONS.random()
        viewModelScope.launch {
            chatRepo.startRoomGame(roomId, "mystery_question", prompt, System.currentTimeMillis().toString())
        }
    }

    fun submitMysteryAnswer(answer: String) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        if (answer.isBlank()) return
        viewModelScope.launch {
            chatRepo.submitMysteryAnswer(roomId, room.mysteryAnswers.orEmpty(), answer)
        }
    }

    fun disconnectChat(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            chatRepo.endChatRoomAndRevokeMedia(roomId)
            onDone()
        }
    }

    fun reportPartner(
        account: UserAccount,
        partnerUid: String,
        partnerName: String,
        category: String,
        details: String,
        recentMessages: List<ChatMessage>
    ) {
        viewModelScope.launch {
            val snippet = recentMessages
                .filter { it.senderId == partnerUid && !it.deleted }
                .takeLast(3)
                .joinToString(" | ") { it.text.take(120) }
                .ifBlank { "Reported during active session" }
            val res = userRepo.submitReport(
                reportedUid = partnerUid,
                reportedName = partnerName,
                roomId = roomId,
                category = category,
                details = details,
                evidenceSnippet = snippet
            )
            _chatNotice.value = if (res.isSuccess) {
                "Report submitted safely. Moderation team will review."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to submit report"
            }
        }
    }

    fun blockPartnerAndDisconnect(partnerUid: String, partnerName: String) {
        viewModelScope.launch {
            userRepo.blockUser(partnerUid, partnerName)
            chatRepo.endChatRoomAndRevokeMedia(roomId)
        }
    }

    fun requestReconnect(account: UserAccount, partnerUid: String, partnerName: String, partnerAvatar: String) {
        viewModelScope.launch {
            val res = chatRepo.requestMutualReconnect(
                partnerUid = partnerUid,
                myName = account.anonymousName,
                myAvatar = account.avatarId,
                partnerName = partnerName,
                partnerAvatar = partnerAvatar,
                sourceRoomId = roomId
            )
            if (res.isSuccess) {
                _reconnectState.value = if (res.getOrThrow()) "mutual" else "sent"
            } else {
                _chatNotice.value = res.exceptionOrNull()?.localizedMessage ?: "Reconnect failed"
            }
        }
    }

    fun translateDraft(
        draftText: String,
        targetLanguageName: String = _composeTargetLanguage.value,
        onTranslated: (String) -> Unit
    ) {
        val clean = draftText.trim()
        if (clean.isEmpty() || _isTranslatingDraft.value) return
        viewModelScope.launch {
            _isTranslatingDraft.value = true
            try {
                val res = aiService.translateText(clean, targetLanguageName)
                if (res.isSuccess) {
                    onTranslated(res.getOrThrow().translatedText)
                } else {
                    _chatNotice.value = res.exceptionOrNull()?.localizedMessage ?: "Could not translate message"
                }
            } finally {
                _isTranslatingDraft.value = false
            }
        }
    }

    fun translateOrToggleMessage(message: ChatMessage, targetLanguageName: String) {
        if (message.text.isBlank() || message.deleted) return
        val existing = _messageTranslations.value[message.id]
        if (existing != null && existing.translatedText.isNotBlank()) {
            _messageTranslations.value = _messageTranslations.value + (
                message.id to existing.copy(visible = !existing.visible)
            )
            return
        }
        if (existing?.isLoading == true) return

        viewModelScope.launch {
            _messageTranslations.value = _messageTranslations.value + (
                message.id to MessageTranslationState(isLoading = true, visible = true)
            )
            val res = aiService.translateText(message.text, targetLanguageName)
            if (res.isSuccess) {
                val tr = res.getOrThrow()
                _messageTranslations.value = _messageTranslations.value + (
                    message.id to MessageTranslationState(
                        isLoading = false,
                        detectedLanguage = tr.detectedLanguage,
                        translatedText = tr.translatedText,
                        visible = true
                    )
                )
            } else {
                _messageTranslations.value = _messageTranslations.value - message.id
                _chatNotice.value = res.exceptionOrNull()?.localizedMessage ?: "Translation unavailable"
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        typingDebounceJob?.cancel()
        photoTimerJob?.cancel()
        silenceMonitorJob?.cancel()
    }
}
