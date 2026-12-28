package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CallType
import com.example.data.DirectoryEntry
import com.example.data.FriendEntry
import com.example.data.UiState
import com.example.ui.components.ZashiAvatar
import com.example.ui.components.ZashiEmptyState
import com.example.ui.components.ZashiSearchField
import com.example.ui.theme.ZashiBluePrimary
import com.example.ui.theme.ZashiCyanAccent
import com.example.ui.theme.ZashiErrorRed
import com.example.ui.theme.ZashiOnlineGreen

private enum class FriendsTab(val label: String) {
    DISCOVER("Discover"),
    FRIENDS("My Friends")
}

@Composable
fun FriendsScreen(
    currentUserId: String,
    directoryState: UiState<List<DirectoryEntry>>,
    friendsState: UiState<List<FriendEntry>>,
    onMessageUser: (uid: String, name: String, photo: String?) -> Unit,
    onCallUser: (uid: String, name: String, photo: String?, callType: CallType) -> Unit,
    onAddFriend: (DirectoryEntry) -> Unit,
    onRemoveFriend: (uid: String, name: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var activeTab by remember { mutableStateOf(FriendsTab.DISCOVER) }

    val friendUids = remember(friendsState) {
        ((friendsState as? UiState.Success)?.data ?: emptyList()).map { it.friendUid }.toSet()
    }
    val directoryByUid = remember(directoryState) {
        ((directoryState as? UiState.Success)?.data ?: emptyList()).associateBy { it.userId }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
            Text(
                text = "Friends",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Search users & manage contacts",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        ZashiSearchField(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Search by name or @username...",
            testTag = "friends_search_input",
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FriendsTab.entries.forEach { tab ->
                val count = if (tab == FriendsTab.FRIENDS) friendUids.size else (directoryByUid.size - 1).coerceAtLeast(0)
                val selected = activeTab == tab
                FilterChip(
                    selected = selected,
                    onClick = { activeTab = tab },
                    label = { Text("${tab.label} ($count)", style = MaterialTheme.typography.labelLarge) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.height(48.dp)
                )
            }
        }

        when (activeTab) {
            FriendsTab.DISCOVER -> {
                when (directoryState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    is UiState.Error -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(directoryState.message, color = MaterialTheme.colorScheme.error)
                    }
                    is UiState.Success -> {
                        val users = directoryState.data.filter { user ->
                            user.userId != currentUserId && (
                                searchQuery.isBlank() ||
                                    user.displayName.contains(searchQuery, ignoreCase = true) ||
                                    user.username.contains(searchQuery.removePrefix("@"), ignoreCase = true)
                                )
                        }
                        if (users.isEmpty()) {
                            ZashiEmptyState(
                                title = "No users found yet",
                                subtitle = "Invite friends to install ZASHI and sign in. Everyone with Search Visibility enabled appears here instantly."
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(users, key = { it.userId }) { user ->
                                    val isFriend = user.userId in friendUids
                                    UserDirectoryCard(
                                        name = user.displayName,
                                        username = user.username,
                                        statusText = user.statusText,
                                        photoUrl = user.photoUrl,
                                        online = user.online,
                                        isFriend = isFriend,
                                        onMessage = { onMessageUser(user.userId, user.displayName, user.photoUrl) },
                                        onAudioCall = { onCallUser(user.userId, user.displayName, user.photoUrl, CallType.AUDIO) },
                                        onVideoCall = { onCallUser(user.userId, user.displayName, user.photoUrl, CallType.VIDEO) },
                                        onToggleFriend = {
                                            if (isFriend) onRemoveFriend(user.userId, user.displayName)
                                            else onAddFriend(user)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            FriendsTab.FRIENDS -> {
                when (friendsState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    is UiState.Error -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(friendsState.message, color = MaterialTheme.colorScheme.error)
                    }
                    is UiState.Success -> {
                        val friends = friendsState.data.filter { friend ->
                            searchQuery.isBlank() ||
                                friend.displayName.contains(searchQuery, ignoreCase = true) ||
                                friend.username.contains(searchQuery.removePrefix("@"), ignoreCase = true)
                        }
                        if (friends.isEmpty()) {
                            ZashiEmptyState(
                                title = "No saved friends yet",
                                subtitle = "Switch to Discover to find ZASHI users and add them to your contacts.",
                                actionLabel = "Browse Discover",
                                onAction = { activeTab = FriendsTab.DISCOVER }
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(friends, key = { it.friendUid }) { friend ->
                                    val live = directoryByUid[friend.friendUid]
                                    UserDirectoryCard(
                                        name = live?.displayName ?: friend.displayName,
                                        username = live?.username ?: friend.username,
                                        statusText = live?.statusText ?: friend.statusText,
                                        photoUrl = live?.photoUrl ?: friend.photoUrl,
                                        online = live?.online,
                                        isFriend = true,
                                        onMessage = {
                                            onMessageUser(
                                                friend.friendUid,
                                                live?.displayName ?: friend.displayName,
                                                live?.photoUrl ?: friend.photoUrl
                                            )
                                        },
                                        onAudioCall = {
                                            onCallUser(
                                                friend.friendUid,
                                                live?.displayName ?: friend.displayName,
                                                live?.photoUrl ?: friend.photoUrl,
                                                CallType.AUDIO
                                            )
                                        },
                                        onVideoCall = {
                                            onCallUser(
                                                friend.friendUid,
                                                live?.displayName ?: friend.displayName,
                                                live?.photoUrl ?: friend.photoUrl,
                                                CallType.VIDEO
                                            )
                                        },
                                        onToggleFriend = { onRemoveFriend(friend.friendUid, friend.displayName) }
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

@Composable
private fun UserDirectoryCard(
    name: String,
    username: String,
    statusText: String,
    photoUrl: String?,
    online: Boolean?,
    isFriend: Boolean,
    onMessage: () -> Unit,
    onAudioCall: () -> Unit,
    onVideoCall: () -> Unit,
    onToggleFriend: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ZashiAvatar(name = name, photoUrl = photoUrl, size = 50.dp, online = online)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (online == true) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "ONLINE",
                                style = MaterialTheme.typography.labelSmall,
                                color = ZashiOnlineGreen
                            )
                        }
                    }
                    Text(
                        text = "@$username",
                        style = MaterialTheme.typography.labelSmall,
                        color = ZashiCyanAccent,
                        maxLines = 1
                    )
                    if (statusText.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onToggleFriend,
                    modifier = Modifier.testTag("toggle_friend_$username")
                ) {
                    Icon(
                        imageVector = if (isFriend) Icons.Rounded.PersonRemove else Icons.Rounded.PersonAdd,
                        contentDescription = if (isFriend) "Remove friend" else "Add friend",
                        tint = if (isFriend) ZashiErrorRed else ZashiBluePrimary
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = onMessage,
                    shape = RoundedCornerShape(12.dp),
                    color = ZashiBluePrimary.copy(alpha = 0.16f),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.ChatBubble, null, tint = ZashiCyanAccent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Message", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
                Surface(
                    onClick = onAudioCall,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Call, contentDescription = "Audio call $name", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                    }
                }
                Surface(
                    onClick = onVideoCall,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Videocam, contentDescription = "Video call $name", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
