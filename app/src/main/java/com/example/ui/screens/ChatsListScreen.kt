package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChatThread
import com.example.data.ChatType
import com.example.data.DirectoryEntry
import com.example.data.MessageType
import com.example.data.UiState
import com.example.ui.components.ZashiAvatar
import com.example.ui.components.ZashiEmptyState
import com.example.ui.components.ZashiSearchField
import com.example.ui.theme.ZashiBluePrimary
import com.example.ui.theme.ZashiCyanAccent
import com.example.ui.theme.ZashiReadCyan
import com.example.util.MediaHelper

private enum class ChatFilter(val label: String) {
    ALL("All"),
    PRIVATE("Direct"),
    GROUPS("Groups")
}

@Composable
fun ChatsListScreen(
    currentUserId: String,
    chatsState: UiState<List<ChatThread>>,
    directoryState: UiState<List<DirectoryEntry>>,
    onOpenChat: (ChatThread) -> Unit,
    onOpenAiAssistant: () -> Unit,
    onOpenFriends: () -> Unit,
    onCreateGroup: (title: String, description: String?, memberUids: List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(ChatFilter.ALL) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }

    val directoryMap = remember(directoryState) {
        ((directoryState as? UiState.Success)?.data ?: emptyList()).associateBy { it.userId }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "ZASHI",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Real-time messages",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = { showCreateGroupDialog = true },
                        modifier = Modifier.testTag("header_new_group_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GroupAdd,
                            contentDescription = "New group chat",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Surface(
                        onClick = onOpenAiAssistant,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("header_ai_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Open ZASHI AI",
                                tint = ZashiCyanAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "AI",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // Search bar
            ZashiSearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search chats or groups...",
                testTag = "chats_search_input",
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            // Filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChatFilter.entries.forEach { filter ->
                    val selected = activeFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { activeFilter = filter },
                        label = {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        leadingIcon = if (selected) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White,
                            selectedLeadingIconColor = Color.White
                        ),
                        modifier = Modifier.height(48.dp)
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Pinned ZASHI AI Assistant Card
                item(key = "pinned_ai_assistant") {
                    Surface(
                        onClick = onOpenAiAssistant,
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, ZashiCyanAccent.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pinned_ai_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            ZashiBluePrimary.copy(alpha = 0.14f),
                                            Color.Transparent
                                        )
                                    )
                                )
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ZashiAvatar(
                                name = "ZASHI AI",
                                size = 54.dp,
                                online = true,
                                isAi = true
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "ZASHI AI Assistant",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Surface(
                                        color = ZashiCyanAccent.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "GEMINI",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ZashiCyanAccent,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = "Ask anything, draft replies, translate, or summarize chats",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                when (chatsState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }

                    is UiState.Error -> {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = chatsState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }

                    is UiState.Success -> {
                        val filtered = chatsState.data.filter { chat ->
                            val matchesFilter = when (activeFilter) {
                                ChatFilter.ALL -> true
                                ChatFilter.PRIVATE -> chat.chatType == ChatType.PRIVATE
                                ChatFilter.GROUPS -> chat.chatType == ChatType.GROUP
                            }
                            if (!matchesFilter) return@filter false
                            if (searchQuery.isBlank()) return@filter true
                            val peerUid = chat.memberUids.firstOrNull { it != currentUserId }
                            val peerName = directoryMap[peerUid]?.displayName ?: chat.peerDisplayName.orEmpty()
                            val label = if (chat.chatType == ChatType.GROUP) chat.title else peerName
                            label.contains(searchQuery, ignoreCase = true) ||
                                chat.lastMessageText.contains(searchQuery, ignoreCase = true)
                        }

                        if (filtered.isEmpty()) {
                            item {
                                ZashiEmptyState(
                                    title = if (searchQuery.isBlank()) "Start your first conversation" else "No matching chats",
                                    subtitle = if (searchQuery.isBlank())
                                        "Add friends from the Friends tab or spin up a group chat with your team."
                                    else "Try searching with a different name or message.",
                                    actionLabel = if (searchQuery.isBlank()) "Find Friends" else null,
                                    onAction = if (searchQuery.isBlank()) onOpenFriends else null
                                )
                            }
                        } else {
                            items(filtered, key = { it.id }) { chat ->
                                val peerUid = chat.memberUids.firstOrNull { it != currentUserId }
                                val peer = peerUid?.let { directoryMap[it] }
                                val isGroup = chat.chatType == ChatType.GROUP
                                val displayName = if (isGroup) {
                                    chat.title.ifBlank { "Group Chat" }
                                } else {
                                    peer?.displayName ?: chat.peerDisplayName?.ifBlank { null } ?: "ZASHI Contact"
                                }
                                val avatarUrl = if (isGroup) chat.photoUrl else peer?.photoUrl ?: chat.peerPhotoUrl
                                val isUnread = currentUserId !in chat.readByUids &&
                                    chat.lastMessageSenderId.isNotBlank() &&
                                    chat.lastMessageSenderId != currentUserId
                                val isSentByMe = chat.lastMessageSenderId == currentUserId
                                val isReadByOther = chat.readByUids.any { it != currentUserId }

                                ChatThreadRow(
                                    title = displayName,
                                    photoUrl = avatarUrl,
                                    online = if (isGroup) null else peer?.online,
                                    isGroup = isGroup,
                                    lastMessageText = chat.lastMessageText,
                                    lastMessageType = chat.latestMessageType,
                                    timeLabel = MediaHelper.formatChatTime(chat.lastMessageAt ?: chat.updatedAt),
                                    isUnread = isUnread,
                                    isSentByMe = isSentByMe,
                                    isReadByOther = isReadByOther,
                                    memberCount = chat.memberUids.size,
                                    onClick = { onOpenChat(chat) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Primary Create Group FAB
        FloatingActionButton(
            onClick = { showCreateGroupDialog = true },
            containerColor = ZashiBluePrimary,
            contentColor = Color.White,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag("fab_new_group")
        ) {
            Icon(
                imageVector = Icons.Rounded.GroupAdd,
                contentDescription = "Create group chat"
            )
        }
    }

    if (showCreateGroupDialog) {
        val availableUsers = ((directoryState as? UiState.Success)?.data ?: emptyList())
            .filter { it.userId != currentUserId }
        CreateGroupDialog(
            availableUsers = availableUsers,
            onDismiss = { showCreateGroupDialog = false },
            onCreate = { title, desc, selected ->
                showCreateGroupDialog = false
                onCreateGroup(title, desc, selected)
            }
        )
    }
}

@Composable
private fun ChatThreadRow(
    title: String,
    photoUrl: String?,
    online: Boolean?,
    isGroup: Boolean,
    lastMessageText: String,
    lastMessageType: MessageType,
    timeLabel: String,
    isUnread: Boolean,
    isSentByMe: Boolean,
    isReadByOther: Boolean,
    memberCount: Int,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (isUnread) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f),
        border = BorderStroke(
            width = 1.dp,
            color = if (isUnread) ZashiBluePrimary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chat_row_$title")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ZashiAvatar(
                name = title,
                photoUrl = photoUrl,
                size = 54.dp,
                online = online,
                isGroup = isGroup
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUnread) ZashiCyanAccent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isSentByMe) {
                        Icon(
                            imageVector = if (isReadByOther) Icons.Rounded.DoneAll else Icons.Rounded.Done,
                            contentDescription = if (isReadByOther) "Read" else "Sent",
                            tint = if (isReadByOther) ZashiReadCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(15.dp)
                                .padding(end = 4.dp)
                        )
                    }
                    when (lastMessageType) {
                        MessageType.IMAGE -> Icon(Icons.Rounded.Image, null, Modifier.size(14.dp), tint = ZashiCyanAccent)
                        MessageType.VIDEO -> Icon(Icons.Rounded.Videocam, null, Modifier.size(14.dp), tint = ZashiCyanAccent)
                        MessageType.DOCUMENT -> Icon(Icons.Rounded.Description, null, Modifier.size(14.dp), tint = ZashiCyanAccent)
                        MessageType.VOICE -> Icon(Icons.Rounded.Mic, null, Modifier.size(14.dp), tint = ZashiCyanAccent)
                        else -> Unit
                    }
                    if (lastMessageType in listOf(MessageType.IMAGE, MessageType.VIDEO, MessageType.DOCUMENT, MessageType.VOICE)) {
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = lastMessageText.ifBlank { if (isGroup) "$memberCount members" else "Say hello!" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isUnread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    AnimatedVisibility(visible = isUnread) {
                        Box(
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(ZashiCyanAccent)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateGroupDialog(
    availableUsers: List<DirectoryEntry>,
    onDismiss: () -> Unit,
    onCreate: (title: String, description: String?, memberUids: List<String>) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    val selectedUids = remember { mutableStateListOf<String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Create Group Chat",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 80) title = it },
                    label = { Text("Group name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("group_name_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 200) description = it },
                    label = { Text("Description (optional)") },
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Add members (${selectedUids.size} selected)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (availableUsers.isEmpty()) {
                    Text(
                        text = "Other discoverable users will appear here once they join ZASHI. You can still create the group now.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(modifier = Modifier.height(160.dp)) {
                        items(availableUsers, key = { it.userId }) { user ->
                            val isChecked = user.userId in selectedUids
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (isChecked) selectedUids.remove(user.userId)
                                        else selectedUids.add(user.userId)
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        if (checked) {
                                            if (user.userId !in selectedUids) selectedUids.add(user.userId)
                                        } else {
                                            selectedUids.remove(user.userId)
                                        }
                                    }
                                )
                                ZashiAvatar(name = user.displayName, photoUrl = user.photoUrl, size = 34.dp, online = user.online)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = user.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title, description.ifBlank { null }, selectedUids.toList()) },
                enabled = title.trim().isNotBlank(),
                modifier = Modifier.testTag("confirm_create_group_button")
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
