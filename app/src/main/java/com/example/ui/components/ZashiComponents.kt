package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ChatMessage
import com.example.data.MessageStatus
import com.example.data.MessageType
import com.example.ui.theme.OutgoingBubbleDarkBottom
import com.example.ui.theme.OutgoingBubbleDarkTop
import com.example.ui.theme.ZashiBlueBright
import com.example.ui.theme.ZashiBluePrimary
import com.example.ui.theme.ZashiCyanAccent
import com.example.ui.theme.ZashiOnlineGreen
import com.example.ui.theme.ZashiReadCyan
import com.example.util.MediaHelper
import kotlin.math.abs

@Composable
fun ZashiAvatar(
    name: String,
    photoUrl: String? = null,
    size: Dp = 48.dp,
    online: Boolean? = null,
    isGroup: Boolean = false,
    isAi: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = listOf(
        Color(0xFF1D4ED8),
        Color(0xFF0284C7),
        Color(0xFF0E7490),
        Color(0xFF2563EB),
        Color(0xFF4338CA),
        Color(0xFF0F766E)
    )
    val bgColor = remember(name) { palette[abs(name.hashCode()) % palette.size] }
    val initials = remember(name) {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        when {
            parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "Z"
        }
    }
    val dataBitmap = remember(photoUrl) {
        if (photoUrl != null && photoUrl.startsWith("data:image")) {
            MediaHelper.decodeBase64Bitmap(photoUrl)
        } else null
    }
    val previewAiPainter = if (LocalInspectionMode.current && isAi) {
        painterResource(R.drawable.img_ai_avatar)
    } else null

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(
                    if (isAi) Brush.linearGradient(listOf(ZashiBluePrimary, ZashiCyanAccent))
                    else Brush.linearGradient(listOf(bgColor, bgColor.copy(alpha = 0.78f)))
                )
                .border(
                    width = if (isAi) 1.5.dp else 1.dp,
                    color = if (isAi) ZashiCyanAccent.copy(alpha = 0.75f)
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            when {
                isAi -> {
                    AsyncImage(
                        model = R.drawable.img_ai_avatar,
                        contentDescription = "ZASHI AI Assistant",
                        placeholder = previewAiPainter,
                        error = previewAiPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                dataBitmap != null -> {
                    Image(
                        bitmap = dataBitmap.asImageBitmap(),
                        contentDescription = "$name avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                !photoUrl.isNullOrBlank() && photoUrl.startsWith("http") -> {
                    AsyncImage(
                        model = photoUrl,
                        contentDescription = "$name avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                isGroup -> {
                    Icon(
                        imageVector = Icons.Rounded.Group,
                        contentDescription = "$name group",
                        tint = Color.White,
                        modifier = Modifier.size(size * 0.5f)
                    )
                }
                else -> {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = (size.value * 0.36f).sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White
                    )
                }
            }
        }
        if (online == true) {
            val dotSize = (size * 0.27f).coerceIn(10.dp, 16.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(ZashiOnlineGreen)
                    .border(2.dp, MaterialTheme.colorScheme.background, CircleShape)
            )
        }
    }
}

@Composable
fun ZashiSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    testTag: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}

@Composable
fun ZashiEmptyState(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_chat_empty)
    } else null

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AsyncImage(
            model = R.drawable.img_chat_empty,
            contentDescription = title,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .widthIn(max = 220.dp)
                .fillMaxWidth(0.7f)
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(24.dp))
        )
        Spacer(Modifier.height(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(max = 300.dp)
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(18.dp))
            Surface(
                onClick = onAction,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.height(48.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 24.dp)
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ZashiMessageBubble(
    message: ChatMessage,
    isOutgoing: Boolean,
    showSenderName: Boolean,
    compact: Boolean,
    isPlayingVoice: Boolean,
    voiceProgress: Float,
    onToggleVoicePlay: (ChatMessage) -> Unit,
    onLongPress: (ChatMessage) -> Unit,
    modifier: Modifier = Modifier
) {
    if (message.messageType == MessageType.SYSTEM) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
        return
    }

    val bubbleShape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = if (isOutgoing) 20.dp else 6.dp,
        bottomEnd = if (isOutgoing) 6.dp else 20.dp
    )
    val contentColor = if (isOutgoing) Color.White else MaterialTheme.colorScheme.onSurface
    val metaColor = if (isOutgoing) Color.White.copy(alpha = 0.76f) else MaterialTheme.colorScheme.onSurfaceVariant
    val decodedImage = remember(message.mediaDataBase64, message.messageType) {
        if (message.messageType == MessageType.IMAGE) {
            MediaHelper.decodeBase64Bitmap(message.mediaDataBase64)
        } else null
    }
    val waveformBars = remember(message.waveform) {
        message.waveform
            ?.split(",")
            ?.mapNotNull { it.trim().toFloatOrNull()?.div(100f)?.coerceIn(0.18f, 1f) }
            ?.takeIf { it.isNotEmpty() }
            ?: List(22) { idx -> 0.28f + ((idx * 19) % 62) / 100f }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = if (compact) 2.dp else 4.dp),
        horizontalArrangement = if (isOutgoing) Arrangement.End else Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(min = 84.dp, max = 296.dp)
                .clip(bubbleShape)
                .then(
                    if (isOutgoing) {
                        Modifier.background(
                            Brush.linearGradient(listOf(OutgoingBubbleDarkTop, OutgoingBubbleDarkBottom))
                        )
                    } else {
                        Modifier
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, bubbleShape)
                    }
                )
                .combinedClickable(
                    onClick = {},
                    onLongClick = { onLongPress(message) }
                )
                .padding(horizontal = 12.dp, vertical = if (compact) 7.dp else 10.dp)
        ) {
            Column {
                if (showSenderName && !isOutgoing) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = ZashiBlueBright,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(3.dp))
                }

                if (!message.replyToText.isNullOrBlank()) {
                    Surface(
                        color = if (isOutgoing) Color.White.copy(alpha = 0.14f)
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                    ) {
                        Row(modifier = Modifier.padding(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(ZashiCyanAccent)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = message.replyToSender ?: "Reply",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isOutgoing) ZashiCyanAccent else ZashiBlueBright,
                                    maxLines = 1
                                )
                                Text(
                                    text = message.replyToText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = contentColor.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                when (message.messageType) {
                    MessageType.IMAGE -> {
                        if (decodedImage != null) {
                            Image(
                                bitmap = decodedImage.asImageBitmap(),
                                contentDescription = message.mediaName ?: "Shared photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                            Spacer(Modifier.height(6.dp))
                        }
                        if (message.text.isNotBlank()) {
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = contentColor
                            )
                        }
                    }

                    MessageType.VIDEO, MessageType.DOCUMENT -> {
                        Surface(
                            color = if (isOutgoing) Color.White.copy(alpha = 0.14f)
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (message.messageType == MessageType.VIDEO)
                                                ZashiCyanAccent.copy(alpha = 0.22f)
                                            else ZashiBluePrimary.copy(alpha = 0.24f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (message.messageType == MessageType.VIDEO)
                                            Icons.Rounded.Videocam else Icons.Rounded.Description,
                                        contentDescription = message.mediaName,
                                        tint = if (isOutgoing) Color.White else ZashiBlueBright
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = message.mediaName ?: message.text,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = contentColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = MediaHelper.formatFileSize(message.mediaSizeBytes) +
                                            if (message.mediaMimeType != null) " • ${message.mediaMimeType.substringAfter("/")}" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = metaColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    MessageType.VOICE -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.widthIn(min = 210.dp)
                        ) {
                            IconButton(
                                onClick = { onToggleVoicePlay(message) },
                                enabled = !message.mediaDataBase64.isNullOrBlank()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isOutgoing) Color.White.copy(alpha = 0.22f)
                                            else ZashiBluePrimary
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isPlayingVoice) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isPlayingVoice) "Pause voice note" else "Play voice note",
                                        tint = Color.White
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(28.dp),
                                    horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    waveformBars.forEachIndexed { idx, amp ->
                                        val frac = idx.toFloat() / waveformBars.size.coerceAtLeast(1)
                                        val active = isPlayingVoice && frac <= voiceProgress
                                        val barColor by animateColorAsState(
                                            targetValue = when {
                                                active -> ZashiCyanAccent
                                                isOutgoing -> Color.White.copy(alpha = 0.6f)
                                                else -> ZashiBlueBright.copy(alpha = 0.55f)
                                            },
                                            animationSpec = tween(120),
                                            label = "waveBar"
                                        )
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height((24f * amp).dp.coerceAtLeast(4.dp))
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(barColor)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = MediaHelper.formatDurationMs(message.mediaDurationMs) +
                                        if (message.mediaDataBase64.isNullOrBlank()) " • Preview" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = metaColor
                                )
                            }
                        }
                    }

                    else -> {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = contentColor
                        )
                    }
                }

                Spacer(Modifier.height(3.dp))
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = MediaHelper.formatMessageTime(message.createdAt).ifBlank { "Sending" },
                        style = MaterialTheme.typography.labelSmall,
                        color = metaColor
                    )
                    if (isOutgoing) {
                        val statusIcon = when (message.messageStatus) {
                            MessageStatus.SENT -> Icons.Rounded.Done
                            MessageStatus.DELIVERED, MessageStatus.READ -> Icons.Rounded.DoneAll
                        }
                        val tint = if (message.messageStatus == MessageStatus.READ) ZashiReadCyan else metaColor
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = "Message status ${message.messageStatus.name.lowercase()}",
                            tint = tint,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}
