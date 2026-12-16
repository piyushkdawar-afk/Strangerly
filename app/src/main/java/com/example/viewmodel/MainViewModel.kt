package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatAndMatchmakingRepository
import com.example.data.PreferencesRepository
import com.example.data.UserAndSafetyRepository
import com.example.data.UserSettings
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.BlockedUser
import com.example.model.Connection
import com.example.model.ModerationAction
import com.example.model.SafetyReport
import com.example.model.SubscriptionRecord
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

sealed interface MatchmakingState {
    data object Idle : MatchmakingState
    data class Searching(
        val elapsedSec: Int = 0,
        val showRelaxPrompt: Boolean = false,
        val relaxed: Boolean = false
    ) : MatchmakingState
    data class Matched(val roomId: String) : MatchmakingState
    data class Error(val message: String) : MatchmakingState
}

class MainViewModel(
    private val userRepo: UserAndSafetyRepository,
    private val chatRepo: ChatAndMatchmakingRepository,
    private val prefsRepo: PreferencesRepository,
    private val currentUserId: String
) : ViewModel() {

    private companion object {
        const val TAG = "MainViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }

    private fun Throwable.unwrapFirestoreError(): Throwable {
        val fsErr = generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsErr == null && this is CancellationException) throw this
        return fsErr ?: this
    }

    val settings: StateFlow<UserSettings> = prefsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UserSettings())

    val accountState: StateFlow<UiState<UserAccount?>> = userRepo.observeUserAccount(currentUserId)
        .map<UserAccount?, UiState<UserAccount?>> { UiState.Success(it) }
        .catch { err ->
            val root = err.unwrapFirestoreError()
            Log.w(TAG, "Error observing user account", root)
            emit(UiState.Error(root.message ?: "Failed to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val onlineCount: StateFlow<Int> = userRepo.observeOnlineUsersCount()
        .catch { err ->
            err.unwrapFirestoreError()
            emit(1)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 1)

    val blockedUsers: StateFlow<List<BlockedUser>> = userRepo.observeBlockedUsers(currentUserId)
        .catch { err ->
            err.unwrapFirestoreError()
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val connections: StateFlow<List<Connection>> = userRepo.observeConnections(currentUserId)
        .catch { err ->
            err.unwrapFirestoreError()
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val subscription: StateFlow<SubscriptionRecord?> = userRepo.observeSubscription(currentUserId)
        .catch { err ->
            err.unwrapFirestoreError()
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _matchmakingState = MutableStateFlow<MatchmakingState>(MatchmakingState.Idle)
    val matchmakingState: StateFlow<MatchmakingState> = _matchmakingState.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    // Admin streams (loaded on demand only if isAdmin == true)
    private val _adminReports = MutableStateFlow<List<SafetyReport>>(emptyList())
    val adminReports: StateFlow<List<SafetyReport>> = _adminReports.asStateFlow()

    private val _adminUsers = MutableStateFlow<List<UserAccount>>(emptyList())
    val adminUsers: StateFlow<List<UserAccount>> = _adminUsers.asStateFlow()

    private val _adminActions = MutableStateFlow<List<ModerationAction>>(emptyList())
    val adminActions: StateFlow<List<ModerationAction>> = _adminActions.asStateFlow()

    private val _adminActiveRoomsCount = MutableStateFlow(0)
    val adminActiveRoomsCount: StateFlow<Int> = _adminActiveRoomsCount.asStateFlow()

    private var searchJob: Job? = null
    private var queueListenerJob: Job? = null
    private var adminJob: Job? = null

    init {
        viewModelScope.launch {
            userRepo.setOnlinePresence(true)
            val admin = userRepo.checkIsAdmin()
            _isAdmin.value = admin
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun completeOnboarding(
        anonymousName: String,
        avatarId: String,
        appLanguage: AppLanguage,
        country: String,
        gender: String,
        interests: List<String>
    ) {
        viewModelScope.launch {
            prefsRepo.setAppLanguage(appLanguage)
            val res = userRepo.completeOnboarding(
                anonymousName = anonymousName,
                avatarId = avatarId,
                appLanguage = appLanguage.code,
                country = country,
                gender = gender,
                interests = interests
            )
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to save profile"
            }
        }
    }

    fun updatePreferences(
        anonymousName: String,
        avatarId: String,
        preferredLanguage: String,
        appLanguage: AppLanguage,
        country: String,
        gender: String,
        preferredGender: String,
        interests: List<String>
    ) {
        viewModelScope.launch {
            prefsRepo.setAppLanguage(appLanguage)
            val res = userRepo.updateProfilePreferences(
                anonymousName = anonymousName,
                avatarId = avatarId,
                preferredLanguage = preferredLanguage,
                appLanguage = appLanguage.code,
                country = country,
                gender = gender,
                preferredGender = preferredGender,
                interests = interests
            )
            _statusBanner.value = if (res.isSuccess) "Preferences saved" else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to update preferences"
            }
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch { prefsRepo.setAppLanguage(language) }
    }

    fun setConfirmBeforeNext(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setConfirmBeforeNext(enabled) }
    }

    fun setReadReceipts(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setReadReceipts(enabled) }
    }

    fun setNotifications(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setNotifications(enabled) }
    }

    fun setLateNightMode(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setLateNightMode(enabled) }
    }

    fun startMatchmaking(account: UserAccount) {
        if (account.suspended) {
            _statusBanner.value = "Account suspended due to policy violations."
            return
        }
        cancelMatchmakingInternal(deleteDoc = false)
        _matchmakingState.value = MatchmakingState.Searching(elapsedSec = 0)
        val blockedSet = blockedUsers.value.map { it.blockedUid }.toSet()

        queueListenerJob = viewModelScope.launch {
            chatRepo.observeQueueEntry(currentUserId)
                .catch { err ->
                    val root = err.unwrapFirestoreError()
                    Log.w(TAG, "Queue listener error", root)
                }
                .collect { entry ->
                    if (entry != null && entry.status == "matched" && !entry.matchedRoomId.isNullOrBlank()) {
                        searchJob?.cancel()
                        _matchmakingState.value = MatchmakingState.Matched(entry.matchedRoomId)
                    }
                }
        }

        searchJob = viewModelScope.launch {
            val initialRes = chatRepo.enterQueueAndTryMatch(account, blockedSet, relaxPreferences = false)
            if (initialRes.isFailure) {
                _matchmakingState.value = MatchmakingState.Error(
                    initialRes.exceptionOrNull()?.localizedMessage ?: "Matchmaking failed"
                )
                return@launch
            }
            val directRoom = initialRes.getOrNull()
            if (!directRoom.isNullOrBlank()) {
                _matchmakingState.value = MatchmakingState.Matched(directRoom)
                return@launch
            }

            var sec = 0
            while (isActive && _matchmakingState.value is MatchmakingState.Searching) {
                delay(1000L)
                sec += 1
                val current = _matchmakingState.value as? MatchmakingState.Searching ?: break
                _matchmakingState.value = current.copy(
                    elapsedSec = sec,
                    showRelaxPrompt = sec >= 15 && !current.relaxed
                )
                if (sec % 3 == 0) {
                    val found = try {
                        chatRepo.attemptAtomicMatch(account, blockedSet, current.relaxed)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    }
                    if (!found.isNullOrBlank()) {
                        _matchmakingState.value = MatchmakingState.Matched(found)
                        break
                    }
                }
            }
        }
    }

    fun acceptRelaxPreferences(account: UserAccount) {
        val current = _matchmakingState.value as? MatchmakingState.Searching ?: return
        _matchmakingState.value = current.copy(showRelaxPrompt = false, relaxed = true)
        viewModelScope.launch {
            chatRepo.relaxQueuePreferences()
            val blockedSet = blockedUsers.value.map { it.blockedUid }.toSet()
            val found = try {
                chatRepo.attemptAtomicMatch(account, blockedSet, relaxPreferences = true)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (!found.isNullOrBlank()) {
                _matchmakingState.value = MatchmakingState.Matched(found)
            }
        }
    }

    fun resetMatchmakingToIdle() {
        cancelMatchmakingInternal(deleteDoc = true)
        _matchmakingState.value = MatchmakingState.Idle
    }

    fun consumeMatchedRoom() {
        cancelMatchmakingInternal(deleteDoc = false)
        _matchmakingState.value = MatchmakingState.Idle
    }

    fun setOnlinePresence(online: Boolean) {
        viewModelScope.launch { userRepo.setOnlinePresence(online) }
    }

    private fun cancelMatchmakingInternal(deleteDoc: Boolean) {
        searchJob?.cancel()
        searchJob = null
        queueListenerJob?.cancel()
        queueListenerJob = null
        if (deleteDoc) {
            viewModelScope.launch { chatRepo.cancelMatchmaking() }
        }
    }

    fun unblockUser(blockedUid: String) {
        viewModelScope.launch { userRepo.unblockUser(blockedUid) }
    }

    fun blockAndRemoveConnection(partnerUid: String, partnerName: String, connectionId: String) {
        viewModelScope.launch {
            if (partnerUid.isNotBlank()) {
                userRepo.blockUser(partnerUid, partnerName)
            }
            userRepo.removeConnection(connectionId)
        }
    }

    fun updateConnectionNickname(connection: Connection, partnerUid: String, nickname: String) {
        viewModelScope.launch {
            userRepo.updateConnectionNickname(connection.id, connection.nicknames, partnerUid, nickname)
        }
    }

    fun removeConnection(connectionId: String) {
        viewModelScope.launch { userRepo.removeConnection(connectionId) }
    }

    fun openReconnectedRoom(roomId: String, onReady: (String) -> Unit) {
        viewModelScope.launch {
            chatRepo.reopenReconnectedRoom(roomId)
            onReady(roomId)
        }
    }

    fun loadAdminStreams() {
        if (!_isAdmin.value || adminJob != null) return
        adminJob = viewModelScope.launch {
            launch {
                userRepo.observeAdminReports()
                    .catch { it.unwrapFirestoreError() }
                    .collect { _adminReports.value = it }
            }
            launch {
                userRepo.observeAdminUsers()
                    .catch { it.unwrapFirestoreError() }
                    .collect { _adminUsers.value = it }
            }
            launch {
                userRepo.observeAdminModerationActions()
                    .catch { it.unwrapFirestoreError() }
                    .collect { _adminActions.value = it }
            }
            launch {
                userRepo.observeAdminActiveRoomsCount()
                    .catch { it.unwrapFirestoreError() }
                    .collect { _adminActiveRoomsCount.value = it }
            }
        }
    }

    fun adminResolveReport(report: SafetyReport, status: String, suspendUser: Boolean, reason: String) {
        viewModelScope.launch {
            val res = userRepo.adminResolveReport(report, status, suspendUser, reason)
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Admin action failed"
            }
        }
    }

    fun adminToggleSuspend(targetUid: String, suspend: Boolean, reason: String) {
        viewModelScope.launch {
            val res = userRepo.adminToggleSuspend(targetUid, suspend, reason)
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Update failed"
            }
        }
    }

    suspend fun prepareSignOut() {
        cancelMatchmakingInternal(deleteDoc = true)
        userRepo.setOnlinePresence(false)
    }

    fun deleteAccount(onComplete: () -> Unit) {
        viewModelScope.launch {
            cancelMatchmakingInternal(deleteDoc = true)
            val res = userRepo.deleteAccountData()
            if (res.isSuccess) {
                onComplete()
            } else {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Delete failed"
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        searchJob?.cancel()
        queueListenerJob?.cancel()
        adminJob?.cancel()
    }
}
