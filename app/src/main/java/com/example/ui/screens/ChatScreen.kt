package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.UserSettings
import com.example.localization.StrangerlyStrings
import com.example.media.ImageSanitizer
import com.example.media.VoicePlayerHelper
import com.example.media.VoiceRecorderHelper
import com.example.model.ChatMessage
import com.example.model.ChatRoom
import com.example.model.UiState
import com.example.model.UserAccount
import com.example.ui.components.AnonymousAvatar
import com.example.ui.components.VoiceWaveformBar
import com.example.ui.theme.OnlineEmerald
import com.example.viewmodel.ChatViewModel
import com.example.viewmodel.languageNameFromCode
import kotlinx.coroutines.delay

private val EMOJI_PALETTE = listOf("😊", "😂", "❤️", "🔥", "✨", "🙌", "🥺", "👀", "🎧", "☕", "🌙", "💜")
private val TRANSLATE_LANGUAGE_OPTIONS = listOf(
    "English", "Hindi", "Hinglish", "Thai", "Spanish", "French", "German", "Japanese", "Korean", "Arabic"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    account: UserAccount,
    settings: UserSettings,
    strings: StrangerlyStrings,
    onToggleLateNightMode: (Boolean) -> Unit,
    onFindNextStranger: () -> Unit,
    onReturnHome: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val roomState by viewModel.roomState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val replyTarget by viewModel.replyTarget.collectAsStateWithLifecycle()
    val isSending by viewModel.isSending.collectAsStateWithLifecycle()
    val chatNotice by viewModel.chatNotice.collectAsStateWithLifecycle()
    val photoViewerState by viewModel.photoViewerState.collectAsStateWithLifecycle()
    val reconnectState by viewModel.reconnectState.collectAsStateWithLifecycle()
    val iceBreakerSuggestion by viewModel.activeIceBreakerSuggestion.collectAsStateWithLifecycle()
    val isGeneratingIceBreaker by viewModel.isGeneratingIceBreaker.collectAsStateWithLifecycle()
    val messageTranslations by viewModel.messageTranslations.collectAsStateWithLifecycle()
    val isTranslatingDraft by viewModel.isTranslatingDraft.collectAsStateWithLifecycle()
    val composeTargetLanguage by viewModel.composeTargetLanguage.collectAsStateWithLifecycle()

    LaunchedEffect(settings.appLanguage) {
        viewModel.updateLanguageCode(settings.appLanguage.code)
    }

    val room = (roomState as? UiState.Success)?.data
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val partnerUid = room?.participantUids?.firstOrNull { it != account.userId } ?: ""
    val partnerName = room?.participantNames?.get(partnerUid) ?: "Stranger"
    val partnerAvatar = room?.participantAvatars?.get(partnerUid) ?: "cat"
    val partnerTyping = partnerUid in room?.typingUids.orEmpty()
    val myReadingLanguage = remember(settings.appLanguage) { languageNameFromCode(settings.appLanguage.code) }

    LaunchedEffect(partnerUid) {
        if (partnerUid.isNotBlank()) {
            viewModel.loadPartnerLanguageIfNeeded(partnerUid)
        }
    }

    var draftText by remember { mutableStateOf("") }
    var originalDraftBeforeTranslate by remember { mutableStateOf<String?>(null) }
    var showTargetLangMenu by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showEmojiPicker by remember { mutableStateOf(false) }
    var showNextConfirm by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showTurnDialog by remember { mutableStateOf(false) }
    var showTruthDareDialog by remember { mutableStateOf(false) }
    var pendingPhotoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showMediaConsentConfirmDialog by remember { mutableStateOf(false) }

    // Voice recording & playback
    val voiceRecorder = remember(context) { VoiceRecorderHelper(context) }
    val voicePlayer = remember(context) { VoicePlayerHelper(context) }
    var isRecordingVoice by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var recordedVoicePreview by remember { mutableStateOf<Pair<ByteArray, Int>?>(null) }
    var playingVoiceId by remember { mutableStateOf<String?>(null) }
    var voiceSpeed by remember { mutableFloatStateOf(1.0f) }

    DisposableEffect(Unit) {
        onDispose {
            voiceRecorder.stopAndDiscard()
            voicePlayer.stop()
        }
    }

    LaunchedEffect(isRecordingVoice) {
        if (isRecordingVoice) {
            recordingSeconds = 0
            while (isRecordingVoice && recordingSeconds < 60) {
                delay(1000L)
                recordingSeconds += 1
            }
            if (isRecordingVoice && recordingSeconds >= 60) {
                isRecordingVoice = false
                recordedVoicePreview = voiceRecorder.stopAndReadBytes()
            }
        }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (voiceRecorder.startRecording()) {
                isRecordingVoice = true
            }
        }
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingPhotoBitmap = ImageSanitizer.decodeAndStripExif(context, uri)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp != null) {
            pendingPhotoBitmap = ImageSanitizer.scaleBitmap(bmp, 720)
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
            viewModel.markVisibleUnreadAsRead(messages, settings.readReceiptsEnabled)
        }
    }

    BackHandler {
        if (room != null && room.status == "active" && room.roomType == "stranger" && settings.confirmBeforeNext) {
            showNextConfirm = true
        } else {
            onReturnHome()
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        topBar = {
            ChatHeaderBar(
                partnerName = partnerName,
                partnerAvatar = partnerAvatar,
                partnerTyping = partnerTyping,
                sharedInterests = room?.sharedInterests.orEmpty(),
                isEnded = room?.status == "ended",
                isReconnectedRoom = room?.roomType == "reconnected",
                strings = strings,
                onBack = onReturnHome,
                onCallClick = { showTurnDialog = true },
                onNextClick = {
                    if (settings.confirmBeforeNext && room?.status == "active") {
                        showNextConfirm = true
                    } else {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.disconnectChat(onDone = onFindNextStranger)
                    }
                },
                showOverflow = showOverflowMenu,
                onToggleOverflow = { showOverflowMenu = it },
                onIceBreaker = {
                    showOverflowMenu = false
                    viewModel.triggerIceBreaker(settings.appLanguage.code)
                },
                onTruthOrDare = {
                    showOverflowMenu = false
                    showTruthDareDialog = true
                },
                onMysteryQuestion = {
                    showOverflowMenu = false
                    viewModel.startMysteryQuestion()
                },
                lateNightMode = settings.lateNightMode,
                onToggleLateNight = {
                    showOverflowMenu = false
                    onToggleLateNightMode(!settings.lateNightMode)
                },
                onRevokeMedia = {
                    showOverflowMenu = false
                    viewModel.updateMediaConsent("declined")
                },
                onReport = {
                    showOverflowMenu = false
                    showReportDialog = true
                },
                onBlock = {
                    showOverflowMenu = false
                    if (partnerUid.isNotBlank()) {
                        viewModel.blockPartnerAndDisconnect(partnerUid, partnerName)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Notice Banner
            AnimatedVisibility(visible = chatNotice != null) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = chatNotice.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.clearNotice() }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss notice", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Media Consent Banner
            if (room != null && room.status == "active") {
                MediaConsentBanner(
                    room = room,
                    currentUserId = account.userId,
                    partnerUid = partnerUid,
                    strings = strings,
                    onRequest = { viewModel.updateMediaConsent("requested") },
                    onRespond = { state -> viewModel.updateMediaConsent(state) }
                )
            }

            // Interactive Mystery Question card
            if (room != null && room.status == "active") {
                MysteryQuestionCard(
                    room = room,
                    currentUserId = account.userId,
                    partnerUid = partnerUid,
                    onSubmitAnswer = { viewModel.submitMysteryAnswer(it) }
                )
            }

            // Messages List
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                items(messages, key = { it.id }) { msg ->
                    MessageBubbleItem(
                        message = msg,
                        isMine = msg.senderId == account.userId,
                        partnerUid = partnerUid,
                        readReceiptsEnabled = settings.readReceiptsEnabled,
                        playingVoiceId = playingVoiceId,
                        voiceSpeed = voiceSpeed,
                        strings = strings,
                        translationState = messageTranslations[msg.id],
                        onTranslate = { viewModel.translateOrToggleMessage(it, myReadingLanguage) },
                        onReply = { viewModel.setReplyTarget(it) },
                        onReact = { m, emoji -> viewModel.toggleReaction(m, emoji) },
                        onDelete = { viewModel.deleteMessage(it) },
                        onOpenPhoto = { mediaId -> viewModel.openDisappearingPhoto(mediaId) },
                        onToggleVoicePlay = { mediaId ->
                            if (playingVoiceId == mediaId) {
                                voicePlayer.stop()
                                playingVoiceId = null
                            } else {
                                viewModel.loadVoiceMedia(mediaId) { mediaItem ->
                                    val started = voicePlayer.playBase64(mediaItem.payloadBase64, voiceSpeed) {
                                        playingVoiceId = null
                                    }
                                    if (started) playingVoiceId = mediaId
                                }
                            }
                        },
                        onCycleVoiceSpeed = {
                            voiceSpeed = when (voiceSpeed) {
                                1.0f -> 1.5f
                                1.5f -> 2.0f
                                else -> 1.0f
                            }
                            voicePlayer.setSpeed(voiceSpeed)
                        }
                    )
                }
            }

            // Disconnected State or Active Composer
            if (room?.status == "ended") {
                DisconnectedPanel(
                    strings = strings,
                    reconnectState = reconnectState,
                    onFindAnother = onFindNextStranger,
                    onReturnHome = onReturnHome,
                    onReport = { showReportDialog = true },
                    onRequestReconnect = {
                        if (partnerUid.isNotBlank()) {
                            viewModel.requestReconnect(account, partnerUid, partnerName, partnerAvatar)
                        }
                    }
                )
            } else {
                // Silence-Aware / AI Ice Breaker Prompt Card
                AnimatedVisibility(visible = iceBreakerSuggestion != null && room?.status == "active") {
                    iceBreakerSuggestion?.let { suggestion ->
                        IceBreakerSuggestionCard(
                            suggestion = suggestion,
                            isRefreshing = isGeneratingIceBreaker,
                            onSendToChat = { viewModel.sendSuggestedIceBreaker() },
                            onShuffle = { viewModel.shuffleIceBreaker(settings.appLanguage.code) },
                            onDismiss = { viewModel.dismissIceBreaker() }
                        )
                    }
                }

                // Reply Bar
                AnimatedVisibility(visible = replyTarget != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Replying: ${replyTarget?.text.orEmpty()}",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { viewModel.setReplyTarget(null) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Cancel reply")
                            }
                        }
                    }
                }

                // Emoji Picker Strip
                AnimatedVisibility(visible = showEmojiPicker) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FlowRow(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            EMOJI_PALETTE.forEach { emoji ->
                                IconButton(onClick = {
                                    draftText += emoji
                                    viewModel.onDraftChanged(draftText)
                                }) {
                                    Text(emoji, style = MaterialTheme.typography.titleLarge)
                                }
                            }
                        }
                    }
                }

                // Voice Recording / Preview Bar
                AnimatedVisibility(visible = isRecordingVoice || recordedVoicePreview != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (isRecordingVoice) {
                                VoiceWaveformBar(isPlaying = true, barColor = MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Recording ${recordingSeconds}s / 60s",
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = {
                                    isRecordingVoice = false
                                    voiceRecorder.stopAndDiscard()
                                }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Cancel voice recording", tint = MaterialTheme.colorScheme.error)
                                }
                                IconButton(onClick = {
                                    isRecordingVoice = false
                                    recordedVoicePreview = voiceRecorder.stopAndReadBytes()
                                }) {
                                    Icon(Icons.Rounded.Stop, contentDescription = "Stop recording")
                                }
                            } else if (recordedVoicePreview != null) {
                                val (bytes, dur) = recordedVoicePreview!!
                                Text("Voice preview (${dur}s)", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                                IconButton(onClick = { recordedVoicePreview = null }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Discard voice", tint = MaterialTheme.colorScheme.error)
                                }
                                Button(
                                    onClick = {
                                        viewModel.sendVoiceMessage(bytes, dur)
                                        recordedVoicePreview = null
                                    },
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text("Send")
                                }
                            }
                        }
                    }
                }

                // Composer
                val mediaAllowed = room != null &&
                    room.mediaConsent[account.userId] == "accepted" &&
                    room.mediaConsent[partnerUid] == "accepted"

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    if (mediaAllowed) {
                                        cameraLauncher.launch(null)
                                    } else {
                                        showMediaConsentConfirmDialog = true
                                    }
                                },
                                modifier = Modifier.testTag("camera_button")
                            ) {
                                Icon(
                                    Icons.Rounded.CameraAlt,
                                    contentDescription = "Camera photo",
                                    tint = if (mediaAllowed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (mediaAllowed) {
                                        galleryPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    } else {
                                        showMediaConsentConfirmDialog = true
                                    }
                                },
                                modifier = Modifier.testTag("gallery_button")
                            ) {
                                Icon(
                                    Icons.Rounded.PhotoLibrary,
                                    contentDescription = "Gallery photo",
                                    tint = if (mediaAllowed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            OutlinedTextField(
                                value = draftText,
                                onValueChange = {
                                    if (it.length <= 1000) {
                                        draftText = it
                                        if (it.isBlank()) originalDraftBeforeTranslate = null
                                        viewModel.onDraftChanged(it)
                                    }
                                },
                                placeholder = { Text(strings.messagePlaceholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                maxLines = 4,
                                shape = RoundedCornerShape(22.dp),
                                trailingIcon = {
                                    IconButton(onClick = { showEmojiPicker = !showEmojiPicker }) {
                                        Icon(Icons.Rounded.EmojiEmotions, contentDescription = "Toggle emojis")
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chat_message_input")
                            )

                            if (draftText.isBlank()) {
                                IconButton(
                                    onClick = {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (!granted) {
                                            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        } else if (!isRecordingVoice) {
                                            if (voiceRecorder.startRecording()) isRecordingVoice = true
                                        } else {
                                            isRecordingVoice = false
                                            recordedVoicePreview = voiceRecorder.stopAndReadBytes()
                                        }
                                    },
                                    modifier = Modifier.testTag("voice_record_button")
                                ) {
                                    Icon(
                                        imageVector = if (isRecordingVoice) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                        contentDescription = "Record voice message",
                                        tint = if (isRecordingVoice) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    )
                                }
                            } else {
                                IconButton(
                                    onClick = {
                                        val msg = draftText
                                        draftText = ""
                                        originalDraftBeforeTranslate = null
                                        viewModel.sendTextMessage(msg)
                                    },
                                    enabled = !isSending,
                                    modifier = Modifier.testTag("send_message_button")
                                ) {
                                    if (isSending) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = "Send message",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        // Live Translate Prompt right below typed text
                        AnimatedVisibility(visible = draftText.isNotBlank() || originalDraftBeforeTranslate != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable(enabled = draftText.isNotBlank() && !isTranslatingDraft) {
                                                val before = draftText
                                                viewModel.translateDraft(before, composeTargetLanguage) { translated ->
                                                    originalDraftBeforeTranslate = before
                                                    draftText = translated
                                                    viewModel.onDraftChanged(translated)
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                            .testTag("translate_draft_prompt")
                                    ) {
                                        if (isTranslatingDraft) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(14.dp),
                                                strokeWidth = 2.dp
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = strings.translatingLabel,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Translate,
                                                contentDescription = strings.translateLabel,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = "${strings.translateLabel} → $composeTargetLanguage",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }

                                    if (originalDraftBeforeTranslate != null && !isTranslatingDraft) {
                                        Spacer(Modifier.width(6.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable {
                                                    draftText = originalDraftBeforeTranslate.orEmpty()
                                                    originalDraftBeforeTranslate = null
                                                    viewModel.onDraftChanged(draftText)
                                                }
                                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                                .testTag("undo_translate_draft_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Undo,
                                                contentDescription = strings.undoLabel,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = strings.undoLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                Box {
                                    TextButton(
                                        onClick = { showTargetLangMenu = true },
                                        modifier = Modifier.testTag("translate_target_lang_button")
                                    ) {
                                        Text(
                                            text = composeTargetLanguage,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showTargetLangMenu,
                                        onDismissRequest = { showTargetLangMenu = false }
                                    ) {
                                        TRANSLATE_LANGUAGE_OPTIONS.forEach { lang ->
                                            DropdownMenuItem(
                                                text = { Text(lang) },
                                                onClick = {
                                                    showTargetLangMenu = false
                                                    viewModel.setComposeTargetLanguage(lang)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialogs & Fullscreen Viewers
    if (pendingPhotoBitmap != null) {
        PhotoPreviewDialog(
            initialBitmap = pendingPhotoBitmap!!,
            onDismiss = { pendingPhotoBitmap = null },
            onSend = { bmp, caption, mode ->
                pendingPhotoBitmap = null
                viewModel.sendDisappearingPhoto(bmp, caption, mode)
            }
        )
    }

    if (photoViewerState != null) {
        FullscreenDisappearingPhotoViewer(
            viewerState = photoViewerState!!,
            strings = strings,
            onReveal = { viewModel.revealPhotoAndStartCountdown() },
            onClose = { viewModel.closeAndExpirePhoto() },
            onReport = {
                viewModel.closeAndExpirePhoto()
                showReportDialog = true
            }
        )
    }

    if (showMediaConsentConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showMediaConsentConfirmDialog = false },
            icon = {
                Icon(
                    Icons.Rounded.CameraAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text("Photo Sharing Consent", fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Photos in Strangerly require mutual consent between both strangers for privacy and safety.\n\n" +
                    "• All received photos are blurred until you tap to reveal\n" +
                    "• Disappearing photos automatically delete permanently 10 seconds after viewing\n" +
                    "• All photos are screened by content safety before delivery\n\n" +
                    "Would you like to send a photo sharing consent request to $partnerName?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showMediaConsentConfirmDialog = false
                        viewModel.updateMediaConsent("requested")
                    },
                    modifier = Modifier.testTag("request_media_consent_dialog_button")
                ) {
                    Text("Request Consent")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showMediaConsentConfirmDialog = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showNextConfirm) {
        AlertDialog(
            onDismissRequest = { showNextConfirm = false },
            title = { Text("End conversation?") },
            text = { Text("This ends your current chat and immediately revokes any shared media.") },
            confirmButton = {
                Button(
                    onClick = {
                        showNextConfirm = false
                        viewModel.disconnectChat(onDone = onFindNextStranger)
                    }
                ) {
                    Text("Next Stranger")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNextConfirm = false }) { Text("Stay") }
            }
        )
    }

    if (showReportDialog && partnerUid.isNotBlank()) {
        ReportUserDialog(
            partnerName = partnerName,
            onDismiss = { showReportDialog = false },
            onSubmit = { cat, details ->
                showReportDialog = false
                viewModel.reportPartner(account, partnerUid, partnerName, cat, details, messages)
            }
        )
    }

    if (showTruthDareDialog) {
        AlertDialog(
            onDismissRequest = { showTruthDareDialog = false },
            title = { Text("Truth or Dare (Safe Mode)") },
            text = { Text("Choose a safe, non-sexual conversation prompt for you and $partnerName.") },
            confirmButton = {
                Button(onClick = {
                    showTruthDareDialog = false
                    viewModel.startTruthOrDare(isTruth = true)
                }) { Text("Truth") }
            },
            dismissButton = {
                OutlinedButton(onClick = {
                    showTruthDareDialog = false
                    viewModel.startTruthOrDare(isTruth = false)
                }) { Text("Dare") }
            }
        )
    }

    if (showTurnDialog) {
        AlertDialog(
            onDismissRequest = { showTurnDialog = false },
            title = { Text("Private Voice Calls (TURN Relay)") },
            text = {
                Text(
                    "Strangerly requires TURN relay mode for stranger WebRTC calls so neither participant's IP address is exposed. " +
                        "Voice calls remain disabled until TURN_SERVER_URL infrastructure is configured."
                )
            },
            confirmButton = {
                TextButton(onClick = { showTurnDialog = false }) { Text("Got it") }
            }
        )
    }
}

@Composable
private fun ChatHeaderBar(
    partnerName: String,
    partnerAvatar: String,
    partnerTyping: Boolean,
    sharedInterests: List<String>,
    isEnded: Boolean,
    isReconnectedRoom: Boolean,
    strings: StrangerlyStrings,
    onBack: () -> Unit,
    onCallClick: () -> Unit,
    onNextClick: () -> Unit,
    showOverflow: Boolean,
    onToggleOverflow: (Boolean) -> Unit,
    onIceBreaker: () -> Unit,
    onTruthOrDare: () -> Unit,
    onMysteryQuestion: () -> Unit,
    lateNightMode: Boolean,
    onToggleLateNight: () -> Unit,
    onRevokeMedia: () -> Unit,
    onReport: () -> Unit,
    onBlock: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                AnonymousAvatar(avatarId = partnerAvatar, size = 40.dp, showRing = true)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = partnerName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = when {
                        isEnded -> "Disconnected"
                        partnerTyping -> "typing..."
                        sharedInterests.isNotEmpty() -> "Vibe Match: ${sharedInterests.take(2).joinToString(", ")}"
                        else -> "Online • Anonymous"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (partnerTyping) OnlineEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(onClick = onCallClick) {
                    Icon(Icons.Rounded.Call, contentDescription = "Voice call status")
                }

                if (!isReconnectedRoom && !isEnded) {
                    Surface(
                        onClick = onNextClick,
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .height(48.dp)
                            .padding(vertical = 4.dp)
                            .testTag("next_stranger_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.nextStranger,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Icon(
                                Icons.Rounded.SkipNext,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Box {
                    IconButton(onClick = { onToggleOverflow(true) }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Chat options")
                    }
                    DropdownMenu(expanded = showOverflow, onDismissRequest = { onToggleOverflow(false) }) {
                        DropdownMenuItem(
                            text = { Text("Ice Breaker (AI)") },
                            leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                            onClick = onIceBreaker
                        )
                        DropdownMenuItem(
                            text = { Text("Truth or Dare") },
                            leadingIcon = { Icon(Icons.Rounded.SportsEsports, contentDescription = null) },
                            onClick = onTruthOrDare
                        )
                        DropdownMenuItem(
                            text = { Text("Mystery Question") },
                            leadingIcon = { Icon(Icons.Rounded.Psychology, contentDescription = null) },
                            onClick = onMysteryQuestion
                        )
                        DropdownMenuItem(
                            text = { Text(if (lateNightMode) "Disable Late Night Mode" else "Late Night Mode") },
                            leadingIcon = { Icon(Icons.Rounded.DarkMode, contentDescription = null) },
                            onClick = onToggleLateNight
                        )
                        DropdownMenuItem(
                            text = { Text("Revoke Photo Sharing") },
                            onClick = onRevokeMedia
                        )
                        DropdownMenuItem(
                            text = { Text("Report User") },
                            leadingIcon = { Icon(Icons.Rounded.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = onReport
                        )
                        DropdownMenuItem(
                            text = { Text("Block User", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Rounded.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = onBlock
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaConsentBanner(
    room: ChatRoom,
    currentUserId: String,
    partnerUid: String,
    strings: StrangerlyStrings,
    onRequest: () -> Unit,
    onRespond: (String) -> Unit
) {
    val myState = room.mediaConsent[currentUserId] ?: "none"
    val partnerState = room.mediaConsent[partnerUid] ?: "none"
    if (myState == "accepted" && partnerState == "accepted") return

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                myState == "never" || partnerState == "never" -> {
                    Text("Photo sharing is permanently disabled for this chat.", style = MaterialTheme.typography.bodySmall)
                }
                partnerState == "requested" && myState != "accepted" -> {
                    Text("Stranger wants to enable disappearing photos.", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onRespond("accepted") }, modifier = Modifier.height(40.dp)) { Text(strings.acceptMedia) }
                        OutlinedButton(onClick = { onRespond("declined") }, modifier = Modifier.height(40.dp)) { Text(strings.declineMedia) }
                        TextButton(onClick = { onRespond("never") }, modifier = Modifier.height(40.dp)) { Text(strings.neverAllowMedia) }
                    }
                }
                myState == "requested" -> {
                    Text("Waiting for stranger to accept photo sharing consent...", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(strings.mediaDisabledNotice, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = onRequest) { Text("Allow Photos") }
                    }
                }
            }
        }
    }
}

@Composable
private fun DisconnectedPanel(
    strings: StrangerlyStrings,
    reconnectState: String,
    onFindAnother: () -> Unit,
    onReturnHome: () -> Unit,
    onReport: () -> Unit,
    onRequestReconnect: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(strings.strangerDisconnected, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            when (reconnectState) {
                "mutual" -> Text(strings.mutualMatchBanner, style = MaterialTheme.typography.bodySmall, color = OnlineEmerald)
                "sent" -> Text(strings.reconnectSent, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onFindAnother,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(strings.findAnotherStranger, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onReturnHome,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(strings.returnHome)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (reconnectState == "none") {
                    OutlinedButton(
                        onClick = onRequestReconnect,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("request_reconnect_button")
                    ) {
                        Icon(Icons.Rounded.Favorite, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.requestReconnect)
                    }
                }
                TextButton(
                    onClick = onReport,
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.reportUser, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
