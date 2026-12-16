package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.localization.StrangerlyStrings
import com.example.media.ImageSanitizer
import com.example.model.ChatMessage
import com.example.model.ChatRoom
import com.example.model.PhotoExpiryMode
import com.example.model.REPORT_CATEGORIES
import com.example.ui.components.VoiceWaveformBar
import com.example.ui.theme.WarningAmber
import com.example.viewmodel.ActivePhotoViewerState
import com.example.viewmodel.IceBreakerSuggestion
import com.example.viewmodel.MessageTranslationState
import java.text.SimpleDateFormat
import java.util.Locale

private val QUICK_REACTIONS = listOf("❤️", "😂", "🔥", "😮", "👍")

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MessageBubbleItem(
    message: ChatMessage,
    isMine: Boolean,
    partnerUid: String,
    readReceiptsEnabled: Boolean,
    playingVoiceId: String?,
    voiceSpeed: Float,
    strings: StrangerlyStrings,
    translationState: MessageTranslationState? = null,
    onTranslate: (ChatMessage) -> Unit = {},
    onReply: (ChatMessage) -> Unit,
    onReact: (ChatMessage, String) -> Unit,
    onDelete: (ChatMessage) -> Unit,
    onOpenPhoto: (mediaId: String) -> Unit,
    onToggleVoicePlay: (mediaId: String) -> Unit,
    onCycleVoiceSpeed: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    if (message.type == "icebreaker" || message.type == "game" || message.type == "system") {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.widthIn(max = 340.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
        return
    }

    val bubbleColor = if (isMine) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val textColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
    val timeText = remember(message.createdAt) {
        val date = message.createdAt?.toDate()
        if (date != null) SimpleDateFormat("HH:mm", Locale.getDefault()).format(date) else ""
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Box {
            Surface(
                shape = RoundedCornerShape(
                    topStart = 20.dp,
                    topEnd = 20.dp,
                    bottomStart = if (isMine) 20.dp else 6.dp,
                    bottomEnd = if (isMine) 6.dp else 20.dp
                ),
                color = bubbleColor,
                modifier = Modifier
                    .widthIn(max = 300.dp)
                    .combinedClickable(
                        onClick = {
                            if (message.type == "photo" && !message.mediaId.isNullOrBlank()) {
                                onOpenPhoto(message.mediaId)
                            } else if (!message.deleted && message.type == "text" && message.text.isNotBlank()) {
                                onTranslate(message)
                            }
                        },
                        onLongClick = { if (!message.deleted) showMenu = true }
                    )
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    if (!message.replyToPreview.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Black.copy(alpha = 0.22f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                        ) {
                            Text(
                                text = message.replyToPreview,
                                style = MaterialTheme.typography.bodySmall,
                                color = textColor.copy(alpha = 0.85f),
                                maxLines = 2,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }

                    when {
                        message.deleted -> {
                            Text(
                                text = "Message deleted",
                                style = MaterialTheme.typography.bodyMedium,
                                fontStyle = FontStyle.Italic,
                                color = textColor.copy(alpha = 0.7f)
                            )
                        }
                        message.type == "photo" -> {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.Black.copy(alpha = 0.28f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(
                                                        Color(0xFF8B5CF6).copy(alpha = 0.5f),
                                                        Color(0xFFEC4899).copy(alpha = 0.5f)
                                                    )
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.BlurOn,
                                            contentDescription = "Blurred photo",
                                            tint = Color.White,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "🔒 Blurred Photo",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = textColor
                                        )
                                        Text(
                                            text = "Tap to view • Auto-deletes in 10s",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = textColor.copy(alpha = 0.85f)
                                        )
                                        if (message.text.isNotBlank() && message.text != "Disappearing photo") {
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = message.text,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = textColor
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        message.type == "voice" && !message.mediaId.isNullOrBlank() -> {
                            val isPlaying = playingVoiceId == message.mediaId
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { onToggleVoicePlay(message.mediaId) }) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = "Play voice message",
                                        tint = textColor
                                    )
                                }
                                VoiceWaveformBar(
                                    isPlaying = isPlaying,
                                    barColor = textColor.copy(alpha = 0.9f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${message.mediaDurationSec ?: 0}s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = textColor
                                )
                                IconButton(onClick = onCycleVoiceSpeed) {
                                    Text(
                                        text = "${voiceSpeed}x",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = textColor
                                    )
                                }
                            }
                        }
                        else -> {
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = textColor
                            )
                            if (translationState != null && translationState.visible) {
                                Spacer(Modifier.height(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.Black.copy(alpha = if (isMine) 0.22f else 0.14f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                                        if (translationState.isLoading) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(12.dp),
                                                    strokeWidth = 1.8.dp,
                                                    color = textColor
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = strings.translatingLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = textColor.copy(alpha = 0.85f)
                                                )
                                            }
                                        } else if (translationState.translatedText.isNotBlank()) {
                                            Text(
                                                text = "Translated from ${translationState.detectedLanguage}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = textColor.copy(alpha = 0.7f),
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = translationState.translatedText,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = textColor
                                            )
                                        }
                                    }
                                }
                            }
                            if (message.flaggedLink) {
                                Spacer(Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = WarningAmber,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = strings.linkSafetyWarning,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = WarningAmber
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(3.dp))
                    Row(
                        modifier = Modifier.align(Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (timeText.isNotBlank()) {
                            Text(
                                text = timeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = textColor.copy(alpha = 0.72f)
                            )
                        }
                        if (isMine && readReceiptsEnabled) {
                            Spacer(Modifier.width(4.dp))
                            val isRead = partnerUid in message.readBy
                            Icon(
                                imageVector = if (isRead) Icons.Rounded.DoneAll else Icons.Rounded.Done,
                                contentDescription = if (isRead) "Read" else "Delivered",
                                tint = if (isRead) Color(0xFF67E8F9) else textColor.copy(alpha = 0.72f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                    QUICK_REACTIONS.forEach { emoji ->
                        IconButton(
                            onClick = {
                                showMenu = false
                                onReact(message, emoji)
                            }
                        ) {
                            Text(emoji, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                DropdownMenuItem(
                    text = { Text("Reply") },
                    onClick = {
                        showMenu = false
                        onReply(message)
                    }
                )
                if (isMine) {
                    DropdownMenuItem(
                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                        onClick = {
                            showMenu = false
                            onDelete(message)
                        }
                    )
                }
            }
        }

        if (!message.deleted && message.type == "text" && message.text.isNotBlank()) {
            val isShown = translationState?.visible == true && translationState.translatedText.isNotBlank()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onTranslate(message) }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("message_translate_prompt_${message.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Translate,
                    contentDescription = strings.translateLabel,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (isShown) "Hide translation" else strings.translateLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        if (message.reactions.isNotEmpty()) {
            Row(
                modifier = Modifier.padding(top = 2.dp, start = 6.dp, end = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                message.reactions.values.distinct().forEach { emoji ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = emoji,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhotoPreviewDialog(
    initialBitmap: Bitmap,
    onDismiss: () -> Unit,
    onSend: (Bitmap, caption: String, expiryMode: PhotoExpiryMode) -> Unit
) {
    var workingBitmap by remember(initialBitmap) { mutableStateOf(initialBitmap) }
    var caption by remember { mutableStateOf("") }
    var expiryMode by remember { mutableStateOf(PhotoExpiryMode.TEN_SEC) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close preview")
                    }
                    Text("Preview Photo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row {
                        IconButton(onClick = { workingBitmap = ImageSanitizer.cropCenterSquare(workingBitmap) }) {
                            Icon(Icons.Rounded.Crop, contentDescription = "Crop square")
                        }
                        IconButton(onClick = { workingBitmap = ImageSanitizer.rotate90(workingBitmap) }) {
                            Icon(Icons.Rounded.RotateRight, contentDescription = "Rotate 90 degrees")
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = workingBitmap.asImageBitmap(),
                        contentDescription = "Selected photo preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(20.dp))
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "EXIF/GPS stripped • Moderated before delivery",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PhotoExpiryMode.entries.forEach { mode ->
                            val label = when (mode) {
                                PhotoExpiryMode.VIEW_ONCE -> "View once"
                                PhotoExpiryMode.FIVE_SEC -> "5s"
                                PhotoExpiryMode.TEN_SEC -> "10s"
                                PhotoExpiryMode.THIRTY_SEC -> "30s"
                            }
                            FilterChip(
                                selected = expiryMode == mode,
                                onClick = { expiryMode = mode },
                                leadingIcon = { Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(label) }
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = caption,
                            onValueChange = { if (it.length <= 200) caption = it },
                            placeholder = { Text("Add optional caption...") },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { onSend(workingBitmap, caption, expiryMode) },
                            shape = CircleShape,
                            modifier = Modifier.size(52.dp)
                        ) {
                            Icon(Icons.Rounded.Send, contentDescription = "Send disappearing photo")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FullscreenDisappearingPhotoViewer(
    viewerState: ActivePhotoViewerState,
    strings: StrangerlyStrings,
    onReveal: () -> Unit,
    onClose: () -> Unit,
    onReport: () -> Unit
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .safeDrawingPadding()
        ) {
            val displayBitmap = if (viewerState.isRevealed) {
                viewerState.bitmap
            } else {
                viewerState.blurredBitmap ?: viewerState.bitmap
            }

            if (displayBitmap != null) {
                Image(
                    bitmap = displayBitmap.asImageBitmap(),
                    contentDescription = "Disappearing photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = Color.White, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(strings.photoExpired, color = Color.White)
                }
            }

            // If not yet revealed, show blurred overlay and tap to reveal CTA
            if (!viewerState.isRevealed && displayBitmap != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable(onClick = onReveal),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0xFF161622).copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, Color(0xFF8B5CF6).copy(alpha = 0.6f)),
                        modifier = Modifier
                            .padding(24.dp)
                            .testTag("blurred_reveal_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Rounded.BlurOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(42.dp)
                            )
                            Text(
                                text = "🔒 Blurred Disappearing Photo",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Photo is blurred for privacy. Once revealed, it will auto-delete permanently in 10 seconds.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.8f),
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = onReveal,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.testTag("reveal_photo_button")
                            ) {
                                Text("Tap to Reveal (10s)")
                            }
                        }
                    }
                }
            }

            // Top countdown & actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (viewerState.isRevealed) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { (viewerState.remainingSec / 10f).coerceIn(0f, 1f) },
                            color = MaterialTheme.colorScheme.secondary,
                            trackColor = Color.White.copy(alpha = 0.25f),
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "${viewerState.remainingSec}s",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.6f)
                    ) {
                        Text(
                            text = "🔒 Blurred Preview",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Row {
                    IconButton(onClick = onReport) {
                        Icon(Icons.Rounded.Flag, contentDescription = "Report photo", tint = Color.White)
                    }
                    IconButton(onClick = onClose) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close viewer", tint = Color.White)
                    }
                }
            }

            // Bottom caption + auto-delete notice
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!viewerState.media.caption.isNullOrBlank()) {
                    Text(
                        text = viewerState.media.caption,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(Modifier.height(6.dp))
                }
                Text(
                    text = if (viewerState.isRevealed) {
                        "Auto-deletes from server in ${viewerState.remainingSec} seconds"
                    } else {
                        "Disappearing photo: Auto-deletes 10 seconds after reveal"
                    },
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun MysteryQuestionCard(
    room: ChatRoom,
    currentUserId: String,
    partnerUid: String,
    onSubmitAnswer: (String) -> Unit
) {
    if (room.activeGame != "mystery_question" || room.gamePrompt.isNullOrBlank()) return
    val answers = room.mysteryAnswers.orEmpty()
    val myAnswer = answers[currentUserId]
    val partnerAnswer = answers[partnerUid]
    val bothAnswered = !myAnswer.isNullOrBlank() && !partnerAnswer.isNullOrBlank()
    var draft by remember(room.gamePromptId) { mutableStateOf("") }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Mystery Question", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
            Text(room.gamePrompt, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)

            if (myAnswer.isNullOrBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 200) draft = it },
                        placeholder = { Text("Your secret answer...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSubmitAnswer(draft)
                            draft = ""
                        },
                        enabled = draft.isNotBlank()
                    ) {
                        Text("Lock")
                    }
                }
            } else if (!bothAnswered) {
                Text(
                    "Your answer is locked! Waiting for stranger to answer before simultaneous reveal...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text("You: $myAnswer", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                Text("Stranger: $partnerAnswer", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun ReportUserDialog(
    partnerName: String,
    onDismiss: () -> Unit,
    onSubmit: (category: String, details: String) -> Unit
) {
    var selectedCategory by remember { mutableStateOf(REPORT_CATEGORIES.first()) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report $partnerName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Select a reason. Relevant safety evidence will be retained for moderation review.",
                    style = MaterialTheme.typography.bodySmall
                )
                REPORT_CATEGORIES.forEach { cat ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedCategory = cat }
                    ) {
                        RadioButton(selected = selectedCategory == cat, onClick = { selectedCategory = cat })
                        Text(cat, style = MaterialTheme.typography.bodySmall)
                    }
                }
                OutlinedTextField(
                    value = details,
                    onValueChange = { if (it.length <= 400) details = it },
                    label = { Text("Additional details (optional)") },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedCategory, details) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("submit_report_button")
            ) {
                Text("Submit Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun IceBreakerSuggestionCard(
    suggestion: IceBreakerSuggestion,
    isRefreshing: Boolean,
    onSendToChat: () -> Unit,
    onShuffle: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag("icebreaker_suggestion_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (suggestion.triggeredBySilence) {
                            "Break the silence • ${suggestion.category}"
                        } else {
                            "Ice Breaker • ${suggestion.category}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dismiss_icebreaker_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss ice breaker",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = suggestion.question,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onShuffle,
                    enabled = !isRefreshing,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("shuffle_icebreaker_button")
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New Prompt")
                    }
                }
                Button(
                    onClick = onSendToChat,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("send_icebreaker_button")
                ) {
                    Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ask in Chat")
                }
            }
        }
    }
}

