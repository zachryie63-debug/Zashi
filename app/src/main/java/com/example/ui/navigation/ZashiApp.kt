package com.example.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.AiAssistantRepository
import com.example.data.UiState
import com.example.data.ZashiRepository
import com.example.ui.screens.ActiveCallOverlay
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CallsScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ChatsListScreen
import com.example.ui.screens.FriendsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ZashiCyanAccent
import com.example.ui.viewmodel.ZashiViewModel
import com.example.util.NotificationHelper
import com.example.util.authStateFlow
import com.example.util.signOutUser
import kotlinx.coroutines.launch
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class MainTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    CHATS("chats", "Chats", Icons.Rounded.Forum, Icons.Outlined.Forum),
    CALLS("calls", "Calls", Icons.Rounded.Call, Icons.Outlined.Call),
    FRIENDS("friends", "Friends", Icons.Rounded.Group, Icons.Outlined.Group),
    PROFILE("profile", "Profile", Icons.Rounded.Person, Icons.Outlined.Person)
}

private sealed interface OverlayRoute {
    data object None : OverlayRoute
    data class Chat(val chatId: String) : OverlayRoute
    data object AiAssistant : OverlayRoute
    data object Settings : OverlayRoute
}

@Composable
fun ZashiApp(
    themeMode: ThemeMode,
    compactBubbles: Boolean,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetCompactBubbles: (Boolean) -> Unit,
    auth: FirebaseAuth = Firebase.auth
) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            ZashiAuthenticatedShell(
                user = user,
                themeMode = themeMode,
                compactBubbles = compactBubbles,
                onSetThemeMode = onSetThemeMode,
                onSetCompactBubbles = onSetCompactBubbles
            )
        }
    }
}

@Composable
private fun ZashiAuthenticatedShell(
    user: FirebaseUser,
    themeMode: ThemeMode,
    compactBubbles: Boolean,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetCompactBubbles: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: ZashiViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ZashiViewModel(
                    repository = ZashiRepository(db),
                    aiRepository = AiAssistantRepository(),
                    currentUserId = user.uid,
                    initialUser = user
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val directoryState by viewModel.directoryState.collectAsStateWithLifecycle()
    val friendsState by viewModel.friendsState.collectAsStateWithLifecycle()
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val callsState by viewModel.callsState.collectAsStateWithLifecycle()
    val aiMessagesState by viewModel.aiMessagesState.collectAsStateWithLifecycle()
    val aiStreamState by viewModel.aiStreamState.collectAsStateWithLifecycle()
    val activeMessagesState by viewModel.activeChatMessages.collectAsStateWithLifecycle()
    val activeCall by viewModel.activeCall.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.CHATS) }
    var overlay by remember { mutableStateOf<OverlayRoute>(OverlayRoute.None) }

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.notificationEvent.collect { event ->
            NotificationHelper.showMessageNotification(context, event.title, event.body)
        }
    }

    val chatsList = (chatsState as? UiState.Success)?.data ?: emptyList()
    val directoryList = (directoryState as? UiState.Success)?.data ?: emptyList()
    val friendsList = (friendsState as? UiState.Success)?.data ?: emptyList()
    val callsList = (callsState as? UiState.Success)?.data ?: emptyList()
    val unreadCount = remember(chatsList, user.uid) {
        chatsList.count { chat ->
            user.uid !in chat.readByUids &&
                chat.lastMessageSenderId.isNotBlank() &&
                chat.lastMessageSenderId != user.uid
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (val activeOverlay = overlay) {
            is OverlayRoute.Chat -> {
                val activeChat = chatsList.firstOrNull { it.id == activeOverlay.chatId }
                if (activeChat != null) {
                    val peerUid = activeChat.memberUids.firstOrNull { it != user.uid }
                    val peerEntry = directoryList.firstOrNull { it.userId == peerUid }
                    ChatDetailScreen(
                        chat = activeChat,
                        currentUserId = user.uid,
                        peerEntry = peerEntry,
                        messagesState = activeMessagesState,
                        compactBubbles = compactBubbles,
                        onBack = {
                            viewModel.selectChat(null)
                            overlay = OverlayRoute.None
                        },
                        onSendText = { text, reply -> viewModel.sendTextMessage(activeChat, text, reply) },
                        onSendImage = { caption, name, mime, size, base64 ->
                            viewModel.sendImageMessage(activeChat, caption, name, mime, size, base64)
                        },
                        onSendAttachment = { type, name, mime, size ->
                            viewModel.sendAttachmentMessage(activeChat, type, name, mime, size)
                        },
                        onSendVoice = { clip -> viewModel.sendVoiceMessage(activeChat, clip) },
                        onEditMessage = { msgId, newText -> viewModel.editMessage(activeChat.id, msgId, newText) },
                        onDeleteMessage = { msgId -> viewModel.deleteMessage(activeChat.id, msgId) },
                        onDeleteChat = {
                            viewModel.deleteChat(activeChat.id) { overlay = OverlayRoute.None }
                        },
                        onStartCall = { callType ->
                            if (peerUid != null) {
                                viewModel.startCall(
                                    peerUid = peerUid,
                                    peerName = peerEntry?.displayName ?: activeChat.peerDisplayName ?: "Contact",
                                    peerPhoto = peerEntry?.photoUrl ?: activeChat.peerPhotoUrl,
                                    callType = callType
                                )
                            }
                        },
                        onNotifyUser = { msg -> scope.launchSnackbar(snackbarHostState, msg) }
                    )
                } else {
                    LaunchedEffect(Unit) {
                        viewModel.selectChat(null)
                        overlay = OverlayRoute.None
                    }
                }
            }

            OverlayRoute.AiAssistant -> {
                AiAssistantScreen(
                    historyState = aiMessagesState,
                    streamState = aiStreamState,
                    onBack = { overlay = OverlayRoute.None },
                    onSendPrompt = viewModel::sendAiPrompt,
                    onClearHistory = viewModel::clearAiHistory,
                    onDismissError = viewModel::dismissAiError
                )
            }

            OverlayRoute.Settings -> {
                SettingsScreen(
                    profile = (profileState as? UiState.Success)?.data,
                    compactBubbles = compactBubbles,
                    onBack = { overlay = OverlayRoute.None },
                    onToggleCompactBubbles = onSetCompactBubbles,
                    onUpdatePrivacy = viewModel::updatePrivacySettings,
                    onDeleteAccountData = {
                        viewModel.deleteAccountData {
                            signOutUser(credentialManager, scope)
                        }
                    },
                    onNotifyUser = { msg -> scope.launchSnackbar(snackbarHostState, msg) }
                )
            }

            OverlayRoute.None -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp

                    val mainContent: @Composable (Modifier) -> Unit = { contentMod ->
                        AnimatedContent(
                            targetState = currentTab,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "tabTransition",
                            modifier = contentMod
                        ) { tab ->
                            when (tab) {
                                MainTab.CHATS -> ChatsListScreen(
                                    currentUserId = user.uid,
                                    chatsState = chatsState,
                                    directoryState = directoryState,
                                    onOpenChat = { chat ->
                                        viewModel.selectChat(chat)
                                        overlay = OverlayRoute.Chat(chat.id)
                                    },
                                    onOpenAiAssistant = { overlay = OverlayRoute.AiAssistant },
                                    onOpenFriends = { currentTab = MainTab.FRIENDS },
                                    onCreateGroup = { title, desc, members ->
                                        viewModel.createGroupChat(title, desc, members) { chatId ->
                                            overlay = OverlayRoute.Chat(chatId)
                                        }
                                    }
                                )

                                MainTab.CALLS -> CallsScreen(
                                    currentUserId = user.uid,
                                    callsState = callsState,
                                    onCallBack = { peerUid, peerName, peerPhoto, callType ->
                                        viewModel.startCall(peerUid, peerName, peerPhoto, callType)
                                    },
                                    onDeleteCall = viewModel::deleteCall,
                                    onOpenFriends = { currentTab = MainTab.FRIENDS }
                                )

                                MainTab.FRIENDS -> FriendsScreen(
                                    currentUserId = user.uid,
                                    directoryState = directoryState,
                                    friendsState = friendsState,
                                    onMessageUser = { uid, name, photo ->
                                        viewModel.openPrivateChatWith(uid, name, photo) { chatId ->
                                            overlay = OverlayRoute.Chat(chatId)
                                        }
                                    },
                                    onCallUser = { uid, name, photo, callType ->
                                        viewModel.startCall(uid, name, photo, callType)
                                    },
                                    onAddFriend = viewModel::addFriend,
                                    onRemoveFriend = viewModel::removeFriend
                                )

                                MainTab.PROFILE -> ProfileScreen(
                                    profileState = profileState,
                                    chatsCount = chatsList.size,
                                    friendsCount = friendsList.size,
                                    callsCount = callsList.size,
                                    themeMode = themeMode,
                                    onSetThemeMode = onSetThemeMode,
                                    onUpdateProfile = { name, handle, status, phone, photo ->
                                        viewModel.updateProfile(name, handle, status, phone, photo)
                                    },
                                    onToggleOnline = viewModel::setOnlineStatus,
                                    onOpenSettings = { overlay = OverlayRoute.Settings },
                                    onSignOut = {
                                        signOutUser(
                                            credentialManager = credentialManager,
                                            scope = scope,
                                            onBeforeSignOut = { viewModel.goOfflineBeforeSignOut() }
                                        )
                                    },
                                    onNotifyUser = { msg -> scope.launchSnackbar(snackbarHostState, msg) }
                                )
                            }
                        }
                    }

                    if (useRail) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.statusBars)
                        ) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                            ) {
                                MainTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            TabIconWithBadge(
                                                icon = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                label = tab.label,
                                                badgeCount = if (tab == MainTab.CHATS) unreadCount else 0
                                            )
                                        },
                                        label = { Text(tab.label) },
                                        modifier = Modifier.testTag("nav_${tab.route}")
                                    )
                                }
                            }
                            mainContent(Modifier.weight(1f))
                        }
                    } else {
                        Scaffold(
                            containerColor = MaterialTheme.colorScheme.background,
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            contentWindowInsets = WindowInsets.statusBars,
                            bottomBar = {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 4.dp,
                                    windowInsets = WindowInsets.navigationBars
                                ) {
                                    MainTab.entries.forEach { tab ->
                                        val selected = currentTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            icon = {
                                                TabIconWithBadge(
                                                    icon = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    label = tab.label,
                                                    badgeCount = if (tab == MainTab.CHATS) unreadCount else 0
                                                )
                                            },
                                            label = { Text(tab.label) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = ZashiCyanAccent,
                                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                            ),
                                            modifier = Modifier.testTag("nav_${tab.route}")
                                        )
                                    }
                                }
                            }
                        ) { innerPadding ->
                            mainContent(
                                Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            )
                        }
                    }
                }
            }
        }

        // Floating Snackbar overlay for detail screens
        if (overlay != OverlayRoute.None) {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 56.dp)
            )
        }

        // Full-screen live Call overlay
        activeCall?.let { call ->
            ActiveCallOverlay(
                call = call,
                currentUserId = user.uid,
                onAnswer = { viewModel.answerCall(call) },
                onEnd = { duration, declined -> viewModel.endOrDeclineCall(call, duration, declined) }
            )
        }
    }
}

@Composable
private fun TabIconWithBadge(
    icon: ImageVector,
    label: String,
    badgeCount: Int
) {
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge(containerColor = ZashiCyanAccent) {
                    Text(badgeCount.coerceAtMost(99).toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = label)
    }
}

private fun kotlinx.coroutines.CoroutineScope.launchSnackbar(
    snackbarHostState: SnackbarHostState,
    message: String
) {
    launch { snackbarHostState.showSnackbar(message) }
}
