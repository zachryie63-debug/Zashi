package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.CallType
import com.example.data.ChatMessage
import com.example.data.ChatThread
import com.example.data.ChatType
import com.example.data.DirectoryEntry
import com.example.data.MessageType
import com.example.data.UiState
import com.example.ui.components.ZashiAvatar
import com.example.ui.components.ZashiMessageBubble
import com.example.ui.theme.ZashiBluePrimary
import com.example.ui.theme.ZashiCyanAccent
import com.example.ui.theme.ZashiErrorRed
import com.example.ui.theme.ZashiOnlineGreen
import com.example.util.MediaHelper
import com.example.util.RecordedVoiceClip
import com.example.util.VoicePlaybackManager
import com.example.util.VoiceRecorderHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ChatDetailScreen(
    chat: ChatThread,
    currentUserId: String,
    peerEntry: DirectoryEntry?,
    messagesState: UiState<List<ChatMessage>>,
    compactBubbles: Boolean,
    onBack: () -> Unit,
    onSendText: (String, ChatMessage?) -> Unit,
    onSendImage: (caption: String, name: String, mime: String, size: Long, base64: String) -> Unit,
    onSendAttachment: (MessageType, name: String, mime: String, size: Long) -> Unit,
    onSendVoice: (RecordedVoiceClip) -> Unit,
    onEditMessage: (messageId: String, newText: String) -> Unit,
    onDeleteMessage: (messageId: String) -> Unit,
    onDeleteChat: () -> Unit,
    onStartCall: (CallType) -> Unit,
    onNotifyUser: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val isGroup = chat.chatType == ChatType.GROUP
    val headerTitle = if (isGroup) {
        chat.title.ifBlank { "Group Chat" }
    } else {
        peerEntry?.displayName ?: chat.peerDisplayName?.ifBlank { null } ?: "ZASHI Contact"
    }
    val headerPhoto = if (isGroup) chat.photoUrl else peerEntry?.photoUrl ?: chat.peerPhotoUrl
    val headerSubtitle = when {
        isGroup -> "${chat.memberUids.size} members"
        peerEntry?.online == true -> "Online"
        peerEntry != null -> "Offline"
        else -> "Direct message"
    }

    var inputText by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var selectedMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var editingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var editBuffer by remember { mutableStateOf("") }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var isCompressingMedia by remember { mutableStateOf(false) }

    // Real voice recording & playback
    val voiceRecorder = remember(context) { VoiceRecorderHelper(context) }
    val voicePlayer = remember(context) { VoicePlaybackManager(context) }
    var isRecordingVoice by remember { mutableStateOf(false) }
    var recordElapsedMs by remember { mutableLongStateOf(0L) }
    val liveWaveform = remember { mutableStateListOf<Float>() }
    var playingMessageId by remember { mutableStateOf<String?>(null) }
    var playingProgress by remember { mutableFloatStateOf(0f) }

    DisposableEffect(Unit) {
        onDispose {
            voiceRecorder.stopAndCancel()
            voicePlayer.stop()
        }
    }

    LaunchedEffect(isRecordingVoice) {
        if (isRecordingVoice) {
            recordElapsedMs = 0L
            liveWaveform.clear()
            while (isRecordingVoice) {
                delay(120L)
                recordElapsedMs += 120L
                liveWaveform.add(voiceRecorder.sampleNormalizedAmplitude())
                if (liveWaveform.size > 26) liveWaveform.removeAt(0)
            }
        }
    }

    LaunchedEffect(playingMessageId) {
        while (playingMessageId != null) {
            playingProgress = voicePlayer.progressFraction()
            delay(100L)
        }
        playingProgress = 0f
    }

    // Zero-permission Android Photo Picker (Image)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isCompressingMedia = true
                val compressed = MediaHelper.compressImageToBase64(context, uri, isAvatar = false)
                isCompressingMedia = false
                if (compressed?.base64Data != null) {
                    onSendImage(
                        inputText.trim(),
                        compressed.displayName,
                        compressed.mimeType,
                        compressed.sizeBytes,
                        compressed.base64Data
                    )
                    inputText = ""
                } else {
                    onNotifyUser("Could not compress that photo. Try a smaller image.")
                }
            }
        }
    }

    // Zero-permission Android Photo Picker (Video)
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val meta = MediaHelper.queryUriMetadata(context, uri)
            onSendAttachment(MessageType.VIDEO, meta.displayName, meta.mimeType, meta.sizeBytes)
        }
    }

    // Zero-permission Storage Access Framework (Documents)
    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val meta = MediaHelper.queryUriMetadata(context, uri)
            onSendAttachment(MessageType.DOCUMENT, meta.displayName, meta.mimeType, meta.sizeBytes)
        }
    }

    // Runtime RECORD_AUDIO permission for real voice notes
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (voiceRecorder.startRecording()) {
                isRecordingVoice = true
            } else {
                onNotifyUser("Could not start microphone recording.")
            }
        } else {
            onNotifyUser("Microphone permission is required to record voice messages.")
        }
    }

    val messageCount = (messagesState as? UiState.Success)?.data?.size ?: 0
    LaunchedEffect(messageCount) {
        if (messageCount > 0) {
            listState.animateScrollToItem(messageCount - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        // Top App Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("chat_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to chats",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                ZashiAvatar(
                    name = headerTitle,
                    photoUrl = headerPhoto,
                    size = 42.dp,
                    online = if (isGroup) null else peerEntry?.online,
                    isGroup = isGroup
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = headerTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = headerSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (!isGroup && peerEntry?.online == true) ZashiOnlineGreen
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                if (!isGroup) {
                    IconButton(
                        onClick = { onStartCall(CallType.AUDIO) },
                        modifier = Modifier.testTag("chat_audio_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = "Audio call",
                            tint = ZashiCyanAccent
                        )
                    }
                    IconButton(
                        onClick = { onStartCall(CallType.VIDEO) },
                        modifier = Modifier.testTag("chat_video_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = "Video call",
                            tint = ZashiCyanAccent
                        )
                    }
                }
                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Chat options",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        if (chat.createdBy == currentUserId) {
                            DropdownMenuItem(
                                text = { Text("Delete chat") },
                                leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                                onClick = {
                                    showMenu = false
                                    onDeleteChat()
                                }
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text("Back to Chats") },
                                onClick = {
                                    showMenu = false
                                    onBack()
                                }
                            )
                        }
                    }
                }
            }
        }

        // Messages list
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (messagesState) {
                is UiState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                is UiState.Error -> {
                    Text(
                        text = messagesState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                    )
                }
                is UiState.Success -> {
                    if (messagesState.data.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ZashiAvatar(name = headerTitle, photoUrl = headerPhoto, size = 72.dp, isGroup = isGroup)
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "Say hello to $headerTitle",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Messages sync instantly with read receipts and support photos, docs, and voice notes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 10.dp)
                        ) {
                            items(messagesState.data, key = { it.id }) { msg ->
                                ZashiMessageBubble(
                                    message = msg,
                                    isOutgoing = msg.senderId == currentUserId,
                                    showSenderName = isGroup,
                                    compact = compactBubbles,
                                    isPlayingVoice = playingMessageId == msg.id,
                                    voiceProgress = if (playingMessageId == msg.id) playingProgress else 0f,
                                    onToggleVoicePlay = { target ->
                                        if (playingMessageId == target.id) {
                                            voicePlayer.stop()
                                            playingMessageId = null
                                        } else {
                                            val audio = target.mediaDataBase64
                                            if (!audio.isNullOrBlank()) {
                                                playingMessageId = target.id
                                                voicePlayer.playBase64(
                                                    messageId = target.id,
                                                    base64Audio = audio,
                                                    onComplete = { playingMessageId = null },
                                                    onError = {
                                                        playingMessageId = null
                                                        onNotifyUser("Could not play this voice note.")
                                                    }
                                                )
                                            }
                                        }
                                    },
                                    onLongPress = { selectedMessage = it }
                                )
                            }
                        }
                    }
                }
            }

            if (isCompressingMedia) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Optimizing photo...", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Attachment bar (expandable)
        AnimatedVisibility(
            visible = showAttachSheet,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    AttachmentOption(Icons.Rounded.Image, "Photo", ZashiBluePrimary) {
                        showAttachSheet = false
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                    AttachmentOption(Icons.Rounded.Videocam, "Video", ZashiCyanAccent) {
                        showAttachSheet = false
                        videoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    }
                    AttachmentOption(Icons.Rounded.Description, "Document", Color(0xFF6366F1)) {
                        showAttachSheet = false
                        docPickerLauncher.launch(arrayOf("*/*"))
                    }
                }
            }
        }

        // Reply banner
        AnimatedVisibility(visible = replyTarget != null) {
            replyTarget?.let { target ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(32.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(ZashiCyanAccent)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Replying to ${target.senderName}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = ZashiCyanAccent
                            )
                            Text(
                                text = target.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { replyTarget = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel reply")
                        }
                    }
                }
            }
        }

        // Input bar (handles IME + Navigation bars safely)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
        ) {
            if (isRecordingVoice) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        isRecordingVoice = false
                        voiceRecorder.stopAndCancel()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Cancel recording",
                            tint = ZashiErrorRed
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(ZashiErrorRed)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = MediaHelper.formatDurationMs(recordElapsedMs),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.width(12.dp))
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        liveWaveform.takeLast(20).forEach { amp ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height((24f * amp).dp.coerceAtLeast(4.dp))
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(ZashiCyanAccent)
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        onClick = {
                            isRecordingVoice = false
                            val clip = voiceRecorder.stopAndFinish()
                            if (clip != null) onSendVoice(clip)
                        },
                        shape = CircleShape,
                        color = ZashiBluePrimary,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("stop_send_voice_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Stop, contentDescription = "Send voice note", tint = Color.White)
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    IconButton(
                        onClick = { showAttachSheet = !showAttachSheet },
                        modifier = Modifier.testTag("chat_attach_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AttachFile,
                            contentDescription = "Attach photo, video, or document",
                            tint = if (showAttachSheet) ZashiCyanAccent else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { if (it.length <= 4000) inputText = it },
                        placeholder = { Text("Message...") },
                        maxLines = 4,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )
                    Spacer(Modifier.width(6.dp))
                    if (inputText.isNotBlank()) {
                        Surface(
                            onClick = {
                                val text = inputText
                                val reply = replyTarget
                                inputText = ""
                                replyTarget = null
                                onSendText(text, reply)
                            },
                            shape = CircleShape,
                            color = ZashiBluePrimary,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_send_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send message",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    } else {
                        Surface(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    if (voiceRecorder.startRecording()) {
                                        isRecordingVoice = true
                                    } else {
                                        onNotifyUser("Microphone is unavailable.")
                                    }
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_mic_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = "Record voice message",
                                    tint = ZashiCyanAccent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Long-press Message Action Dialog
    selectedMessage?.let { target ->
        val mine = target.senderId == currentUserId
        AlertDialog(
            onDismissRequest = { selectedMessage = null },
            title = { Text("Message options") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            replyTarget = target
                            selectedMessage = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Reply", modifier = Modifier.fillMaxWidth())
                    }
                    if (mine && target.messageType == MessageType.TEXT) {
                        TextButton(
                            onClick = {
                                editBuffer = target.text
                                editingMessage = target
                                selectedMessage = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Edit message", modifier = Modifier.weight(1f))
                        }
                    }
                    if (mine) {
                        TextButton(
                            onClick = {
                                onDeleteMessage(target.id)
                                selectedMessage = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Delete, null, tint = ZashiErrorRed, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Delete", color = ZashiErrorRed, modifier = Modifier.weight(1f))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedMessage = null }) { Text("Close") }
            }
        )
    }

    editingMessage?.let { target ->
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            title = { Text("Edit message") },
            text = {
                OutlinedTextField(
                    value = editBuffer,
                    onValueChange = { if (it.length <= 4000) editBuffer = it },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onEditMessage(target.id, editBuffer)
                        editingMessage = null
                    },
                    enabled = editBuffer.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AttachmentOption(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
