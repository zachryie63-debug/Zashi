package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AiChatMessage
import com.example.data.AiRole
import com.example.data.UiState
import com.example.ui.components.ZashiAvatar
import com.example.ui.theme.OutgoingBubbleDarkBottom
import com.example.ui.theme.OutgoingBubbleDarkTop
import com.example.ui.theme.ZashiBluePrimary
import com.example.ui.theme.ZashiCyanAccent
import com.example.ui.viewmodel.AiStreamState

private val QUICK_PROMPTS = listOf(
    "Draft a friendly intro message",
    "Translate 'See you soon!' to Japanese",
    "Give me 5 group chat name ideas",
    "Help me summarize meeting notes"
)

@Composable
fun AiAssistantScreen(
    historyState: UiState<List<AiChatMessage>>,
    streamState: AiStreamState,
    onBack: () -> Unit,
    onSendPrompt: (String) -> Unit,
    onClearHistory: () -> Unit,
    onDismissError: () -> Unit
) {
    BackHandler(onBack = onBack)

    var promptText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val messages = (historyState as? UiState.Success)?.data ?: emptyList()

    LaunchedEffect(messages.size, streamState) {
        val total = messages.size + if (streamState is AiStreamState.Streaming || streamState is AiStreamState.Thinking) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem((total - 1).coerceAtLeast(0))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        // Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("ai_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                ZashiAvatar(name = "ZASHI AI", size = 44.dp, online = true, isAi = true)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "ZASHI AI",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = ZashiCyanAccent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "Always ready • Synced chat history",
                        style = MaterialTheme.typography.labelSmall,
                        color = ZashiCyanAccent
                    )
                }
                IconButton(
                    onClick = onClearHistory,
                    enabled = messages.isNotEmpty(),
                    modifier = Modifier.testTag("ai_clear_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = "Clear AI history",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Conversation list
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (historyState is UiState.Loading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else if (messages.isEmpty() && streamState is AiStreamState.Idle) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ZashiAvatar(name = "ZASHI AI", size = 92.dp, isAi = true)
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "Meet your ZASHI AI Assistant",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Ask questions, craft smarter replies, translate languages, or organize your day — saved right in your private cloud history.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.widthIn(max = 320.dp)
                    )
                    Spacer(Modifier.height(20.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp)
                    ) {
                        items(QUICK_PROMPTS) { idea ->
                            SuggestionChip(
                                onClick = { onSendPrompt(idea) },
                                label = { Text(idea, style = MaterialTheme.typography.labelLarge) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 12.dp, horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        AiBubble(
                            text = msg.text,
                            isUser = msg.roleEnum == AiRole.USER
                        )
                    }
                    when (streamState) {
                        is AiStreamState.Thinking -> {
                            item(key = "ai_thinking") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = ZashiCyanAccent
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "ZASHI AI is thinking...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ZashiCyanAccent
                                    )
                                }
                            }
                        }
                        is AiStreamState.Streaming -> {
                            item(key = "ai_streaming") {
                                AiBubble(text = streamState.text, isUser = false)
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }

        AnimatedVisibility(visible = streamState is AiStreamState.Error) {
            if (streamState is AiStreamState.Error) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = streamState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDismissError) {
                            Text("Dismiss")
                        }
                    }
                }
            }
        }

        // Input bar
        val isSending = streamState is AiStreamState.Thinking || streamState is AiStreamState.Streaming
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                OutlinedTextField(
                    value = promptText,
                    onValueChange = { if (it.length <= 4000) promptText = it },
                    placeholder = { Text("Ask ZASHI AI anything...") },
                    maxLines = 4,
                    enabled = !isSending,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ZashiCyanAccent,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_prompt_input")
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    onClick = {
                        if (promptText.isNotBlank() && !isSending) {
                            val toSend = promptText
                            promptText = ""
                            onSendPrompt(toSend)
                        }
                    },
                    enabled = promptText.isNotBlank() && !isSending,
                    shape = CircleShape,
                    color = if (promptText.isNotBlank() && !isSending) ZashiBluePrimary
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("ai_send_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send prompt to ZASHI AI",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiBubble(text: String, isUser: Boolean) {
    val shape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = if (isUser) 20.dp else 6.dp,
        bottomEnd = if (isUser) 6.dp else 20.dp
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clip(shape)
                .then(
                    if (isUser) {
                        Modifier.background(
                            Brush.linearGradient(listOf(OutgoingBubbleDarkTop, OutgoingBubbleDarkBottom))
                        )
                    } else {
                        Modifier
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .border(1.dp, ZashiCyanAccent.copy(alpha = 0.28f), shape)
                    }
                )
                .padding(horizontal = 14.dp, vertical = 11.dp)
        ) {
            Column {
                if (!isUser) {
                    Text(
                        text = "ZASHI AI",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = ZashiCyanAccent
                    )
                    Spacer(Modifier.height(3.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
