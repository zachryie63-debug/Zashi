package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiAssistantRepository
import com.example.data.AiChatMessage
import com.example.data.AiRole
import com.example.data.CallRecord
import com.example.data.CallStatus
import com.example.data.CallType
import com.example.data.ChatMessage
import com.example.data.ChatThread
import com.example.data.DirectoryEntry
import com.example.data.FriendEntry
import com.example.data.MessageType
import com.example.data.UiState
import com.example.data.UserPrivateProfile
import com.example.data.ZashiRepository
import com.example.data.friendlyFirestoreMessage
import com.example.util.RecordedVoiceClip
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class IncomingNotificationEvent(
    val title: String,
    val body: String
)

sealed interface AiStreamState {
    data object Idle : AiStreamState
    data object Thinking : AiStreamState
    data class Streaming(val text: String) : AiStreamState
    data class Error(val message: String) : AiStreamState
}

@OptIn(ExperimentalCoroutinesApi::class)
class ZashiViewModel(
    private val repository: ZashiRepository,
    private val aiRepository: AiAssistantRepository,
    val currentUserId: String,
    private val initialUser: FirebaseUser?
) : ViewModel() {

    private companion object {
        const val TAG = "ZashiVM"
        const val STOP_TIMEOUT_MS = 5000L
    }

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val _notificationEvent = MutableSharedFlow<IncomingNotificationEvent>(extraBufferCapacity = 4)
    val notificationEvent: SharedFlow<IncomingNotificationEvent> = _notificationEvent.asSharedFlow()

    private val _activeChatId = MutableStateFlow<String?>(null)
    val activeChatId: StateFlow<String?> = _activeChatId.asStateFlow()

    private val _activeCall = MutableStateFlow<CallRecord?>(null)
    val activeCall: StateFlow<CallRecord?> = _activeCall.asStateFlow()

    private val _aiStreamState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val aiStreamState: StateFlow<AiStreamState> = _aiStreamState.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private var lastKnownChatTimestamp = mutableMapOf<String, Long>()
    private var initialChatsLoaded = false

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(friendlyFirestoreMessage(rootError, "Failed to load $label")))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val profileState: StateFlow<UiState<UserPrivateProfile?>> =
        repository.observeProfile(currentUserId).toUiState("profile")

    val directoryState: StateFlow<UiState<List<DirectoryEntry>>> =
        repository.observeDirectory(currentUserId).toUiState("directory")

    val friendsState: StateFlow<UiState<List<FriendEntry>>> =
        repository.observeFriends(currentUserId).toUiState("friends")

    val chatsState: StateFlow<UiState<List<ChatThread>>> =
        repository.observeChats(currentUserId)
            .map { chats ->
                detectNewMessageNotifications(chats)
                chats
            }
            .toUiState("chats")

    val callsState: StateFlow<UiState<List<CallRecord>>> =
        repository.observeCalls(currentUserId)
            .map { calls ->
                syncIncomingCallState(calls)
                calls
            }
            .toUiState("calls")

    val aiMessagesState: StateFlow<UiState<List<AiChatMessage>>> =
        repository.observeAiMessages(currentUserId).toUiState("AI history")

    val activeChatMessages: StateFlow<UiState<List<ChatMessage>>> =
        _activeChatId.flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeMessages(chatId, currentUserId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { list ->
                        val sendReceipts = currentProfile()?.readReceiptsEnabled ?: true
                        markReadAsync(chatId, list, sendReceipts)
                        UiState.Success(list)
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        emit(UiState.Error(friendlyFirestoreMessage(firestoreError ?: error, "Failed to load messages")))
                    }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    init {
        initialUser?.let { user ->
            viewModelScope.launch {
                val res = repository.ensureUserProfile(user)
                if (res.isFailure) {
                    _toastMessage.tryEmit(
                        friendlyFirestoreMessage(res.exceptionOrNull()!!, "Could not sync your profile.")
                    )
                }
            }
        }
    }

    private fun currentProfile(): UserPrivateProfile? =
        (profileState.value as? UiState.Success)?.data

    private fun currentDisplayName(): String =
        currentProfile()?.displayName?.takeIf { it.isNotBlank() }
            ?: initialUser?.displayName?.takeIf { it.isNotBlank() }
            ?: "ZASHI User"

    private fun detectNewMessageNotifications(chats: List<ChatThread>) {
        val prefsEnabled = currentProfile()?.notificationsEnabled ?: true
        if (!initialChatsLoaded) {
            chats.forEach { chat ->
                val ts = (chat.lastMessageAt ?: chat.updatedAt)?.toDate()?.time ?: 0L
                lastKnownChatTimestamp[chat.id] = ts
            }
            initialChatsLoaded = true
            return
        }
        chats.forEach { chat ->
            val ts = (chat.lastMessageAt ?: chat.updatedAt)?.toDate()?.time ?: 0L
            val prev = lastKnownChatTimestamp[chat.id] ?: 0L
            if (ts > prev) {
                lastKnownChatTimestamp[chat.id] = ts
                val isFromOther = chat.lastMessageSenderId.isNotBlank() && chat.lastMessageSenderId != currentUserId
                val isNotViewing = _activeChatId.value != chat.id
                if (prefsEnabled && isFromOther && isNotViewing) {
                    val title = if (chat.title.isNotBlank()) chat.title else chat.lastMessageSenderName
                    _notificationEvent.tryEmit(
                        IncomingNotificationEvent(
                            title = title.ifBlank { "ZASHI" },
                            body = chat.lastMessageText.ifBlank { "New message" }
                        )
                    )
                }
            }
        }
    }

    private fun syncIncomingCallState(calls: List<CallRecord>) {
        val active = _activeCall.value
        if (active != null) {
            val updated = calls.firstOrNull { it.id == active.id }
            if (updated != null) {
                if (updated.statusEnum in listOf(CallStatus.ENDED, CallStatus.DECLINED, CallStatus.MISSED)) {
                    _activeCall.value = null
                } else {
                    _activeCall.value = updated
                }
            }
        } else {
            val incomingRinging = calls.firstOrNull {
                it.calleeId == currentUserId && it.statusEnum == CallStatus.RINGING
            }
            if (incomingRinging != null) {
                _activeCall.value = incomingRinging
            }
        }
    }

    private fun markReadAsync(chatId: String, messages: List<ChatMessage>, sendReadReceipts: Boolean) {
        viewModelScope.launch {
            repository.markMessagesRead(chatId, messages, currentUserId, sendReadReceipts)
        }
    }

    fun selectChat(chat: ChatThread?) {
        _activeChatId.value = chat?.id
        if (chat != null) {
            val sendReceipts = currentProfile()?.readReceiptsEnabled ?: true
            viewModelScope.launch {
                repository.markChatRead(chat, currentUserId, sendReceipts)
            }
        }
    }

    fun selectChatById(chatId: String?) {
        _activeChatId.value = chatId
    }

    fun openPrivateChatWith(
        peerUid: String,
        peerName: String,
        peerPhoto: String?,
        onOpened: (String) -> Unit
    ) {
        if (peerUid == currentUserId) {
            _toastMessage.tryEmit("That's your own profile.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.getOrCreatePrivateChat(currentDisplayName(), peerUid, peerName, peerPhoto)
            _isBusy.value = false
            res.onSuccess { chatId ->
                _activeChatId.value = chatId
                onOpened(chatId)
            }.onFailure { e ->
                _toastMessage.tryEmit(friendlyFirestoreMessage(e, "Failed to open chat."))
            }
        }
    }

    fun createGroupChat(
        title: String,
        description: String?,
        memberUids: List<String>,
        onCreated: (String) -> Unit
    ) {
        if (title.isBlank()) {
            _toastMessage.tryEmit("Please enter a group name.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createGroupChat(currentDisplayName(), title, description, memberUids)
            _isBusy.value = false
            res.onSuccess { chatId ->
                _activeChatId.value = chatId
                onCreated(chatId)
                _toastMessage.tryEmit("Group \"$title\" created!")
            }.onFailure { e ->
                _toastMessage.tryEmit(friendlyFirestoreMessage(e, "Could not create group."))
            }
        }
    }

    fun deleteChat(chatId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteChat(chatId)
                .onSuccess {
                    if (_activeChatId.value == chatId) _activeChatId.value = null
                    _toastMessage.tryEmit("Chat deleted.")
                    onDeleted()
                }
                .onFailure { e ->
                    _toastMessage.tryEmit(friendlyFirestoreMessage(e, "Only the creator can delete this chat."))
                }
        }
    }

    fun sendTextMessage(chat: ChatThread, text: String, replyTo: ChatMessage? = null) {
        val clean = text.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            repository.sendMessage(
                chat = chat,
                senderName = currentDisplayName(),
                type = MessageType.TEXT,
                text = clean,
                replyTo = replyTo
            ).onFailure { e ->
                _toastMessage.tryEmit(friendlyFirestoreMessage(e, "Failed to send message."))
            }
        }
    }

    fun sendImageMessage(
        chat: ChatThread,
        caption: String,
        displayName: String,
        mimeType: String,
        sizeBytes: Long,
        base64Data: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.sendMessage(
                chat = chat,
                senderName = currentDisplayName(),
                type = MessageType.IMAGE,
                text = caption.trim(),
                mediaName = displayName,
                mediaMimeType = mimeType,
                mediaSizeBytes = sizeBytes,
                mediaDataBase64 = base64Data
            ).onSuccess {
                _toastMessage.tryEmit("Photo sent")
            }.onFailure { e ->
                _toastMessage.tryEmit(friendlyFirestoreMessage(e, "Failed to send photo."))
            }
            _isBusy.value = false
        }
    }

    fun sendAttachmentMessage(
        chat: ChatThread,
        type: MessageType,
        displayName: String,
        mimeType: String,
        sizeBytes: Long
    ) {
        viewModelScope.launch {
            repository.sendMessage(
                chat = chat,
                senderName = currentDisplayName(),
                type = type,
                text = displayName,
                mediaName = displayName,
                mediaMimeType = mimeType,
                mediaSizeBytes = sizeBytes
            ).onSuccess {
                val label = if (type == MessageType.VIDEO) "Video" else "Document"
                _toastMessage.tryEmit("$label details shared")
            }.onFailure { e ->
                _toastMessage.tryEmit(friendlyFirestoreMessage(e, "Failed to share file."))
            }
        }
    }

    fun sendVoiceMessage(chat: ChatThread, clip: RecordedVoiceClip) {
        viewModelScope.launch {
            repository.sendMessage(
                chat = chat,
                senderName = currentDisplayName(),
                type = MessageType.VOICE,
                text = "Voice message",
                mediaName = "voice_note.m4a",
                mediaMimeType = "audio/mp4",
                mediaSizeBytes = clip.sizeBytes,
                mediaDataBase64 = clip.base64Audio,
                mediaDurationMs = clip.durationMs,
                waveform = clip.waveform
            ).onSuccess {
                if (clip.base64Audio == null) {
                    _toastMessage.tryEmit("Voice note was long; metadata shared (enable Firebase Storage for full audio files).")
                }
            }.onFailure { e ->
                _toastMessage.tryEmit(friendlyFirestoreMessage(e, "Failed to send voice message."))
            }
        }
    }

    fun editMessage(chatId: String, messageId: String, newText: String) {
        viewModelScope.launch {
            repository.editMessageText(chatId, messageId, newText)
                .onFailure { e -> _toastMessage.tryEmit(friendlyFirestoreMessage(e, "Could not edit message.")) }
        }
    }

    fun deleteMessage(chatId: String, messageId: String) {
        viewModelScope.launch {
            repository.deleteMessage(chatId, messageId)
                .onFailure { e -> _toastMessage.tryEmit(friendlyFirestoreMessage(e, "Could not delete message.")) }
        }
    }

    // --- Friends ---

    fun addFriend(entry: DirectoryEntry) {
        viewModelScope.launch {
            repository.addFriend(entry)
                .onSuccess { _toastMessage.tryEmit("${entry.displayName} added to Friends") }
                .onFailure { e -> _toastMessage.tryEmit(friendlyFirestoreMessage(e, "Failed to add friend.")) }
        }
    }

    fun removeFriend(friendUid: String, name: String) {
        viewModelScope.launch {
            repository.removeFriend(friendUid)
                .onSuccess { _toastMessage.tryEmit("$name removed from Friends") }
                .onFailure { e -> _toastMessage.tryEmit(friendlyFirestoreMessage(e, "Failed to remove friend.")) }
        }
    }

    // --- Calls ---

    fun startCall(peerUid: String, peerName: String, peerPhoto: String?, callType: CallType) {
        if (peerUid == currentUserId) {
            _toastMessage.tryEmit("You cannot call yourself.")
            return
        }
        viewModelScope.launch {
            val res = repository.startCall(
                callerName = currentDisplayName(),
                callerPhoto = currentProfile()?.photoUrl,
                calleeUid = peerUid,
                calleeName = peerName,
                calleePhoto = peerPhoto,
                callType = callType
            )
            res.onSuccess { call ->
                _activeCall.value = call
            }.onFailure { e ->
                _toastMessage.tryEmit(friendlyFirestoreMessage(e, "Could not start call."))
            }
        }
    }

    fun answerCall(call: CallRecord) {
        viewModelScope.launch {
            repository.updateCallStatus(call.id, CallStatus.CONNECTED, 0L)
                .onSuccess { _activeCall.value = call.copy(status = CallStatus.CONNECTED.name) }
                .onFailure { e -> _toastMessage.tryEmit(friendlyFirestoreMessage(e, "Failed to answer call.")) }
        }
    }

    fun endOrDeclineCall(call: CallRecord, durationSeconds: Long, declined: Boolean = false) {
        viewModelScope.launch {
            val newStatus = when {
                declined -> CallStatus.DECLINED
                call.statusEnum == CallStatus.RINGING && call.callerId == currentUserId -> CallStatus.MISSED
                else -> CallStatus.ENDED
            }
            repository.updateCallStatus(call.id, newStatus, durationSeconds)
            _activeCall.value = null
        }
    }

    fun deleteCall(callId: String) {
        viewModelScope.launch {
            repository.deleteCallRecord(callId)
                .onFailure { e -> _toastMessage.tryEmit(friendlyFirestoreMessage(e, "Failed to remove call record.")) }
        }
    }

    // --- Profile & Settings ---

    fun updateProfile(
        displayName: String,
        username: String,
        statusText: String,
        phone: String?,
        photoUrl: String?,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateProfile(displayName, username, statusText, phone, photoUrl)
                .onSuccess {
                    _toastMessage.tryEmit("Profile updated")
                    onSuccess()
                }
                .onFailure { e ->
                    _toastMessage.tryEmit(friendlyFirestoreMessage(e, "Failed to update profile."))
                }
            _isBusy.value = false
        }
    }

    fun setOnlineStatus(online: Boolean) {
        val showOnline = currentProfile()?.showOnlineStatus ?: true
        viewModelScope.launch {
            repository.setOnlineStatus(online, showOnline)
        }
    }

    fun updatePrivacySettings(
        discoverable: Boolean,
        notificationsEnabled: Boolean,
        readReceiptsEnabled: Boolean,
        showOnlineStatus: Boolean
    ) {
        val currentlyOnline = currentProfile()?.online ?: true
        viewModelScope.launch {
            repository.updatePrivacySettings(
                discoverable = discoverable,
                notificationsEnabled = notificationsEnabled,
                readReceiptsEnabled = readReceiptsEnabled,
                showOnlineStatus = showOnlineStatus,
                currentlyOnline = currentlyOnline
            ).onFailure { e ->
                _toastMessage.tryEmit(friendlyFirestoreMessage(e, "Failed to save setting."))
            }
        }
    }

    suspend fun goOfflineBeforeSignOut() {
        repository.setOnlineStatus(online = false, showOnline = false)
    }

    fun deleteAccountData(onComplete: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteAccountData()
                .onSuccess {
                    _toastMessage.tryEmit("Account data removed.")
                    onComplete()
                }
                .onFailure { e ->
                    _toastMessage.tryEmit(friendlyFirestoreMessage(e, "Could not delete account data."))
                }
            _isBusy.value = false
        }
    }

    // --- AI Assistant ---

    fun sendAiPrompt(prompt: String) {
        val clean = prompt.trim()
        if (clean.isBlank() || _aiStreamState.value is AiStreamState.Thinking || _aiStreamState.value is AiStreamState.Streaming) return
        val existingHistory = (aiMessagesState.value as? UiState.Success)?.data ?: emptyList()

        viewModelScope.launch {
            _aiStreamState.value = AiStreamState.Thinking
            repository.saveAiMessage(AiRole.USER, clean)
            try {
                val reply = aiRepository.streamReply(
                    history = existingHistory,
                    userPrompt = clean,
                    onChunk = { partial ->
                        _aiStreamState.value = AiStreamState.Streaming(partial)
                    }
                )
                if (reply.isNotBlank()) {
                    repository.saveAiMessage(AiRole.MODEL, reply)
                    _aiStreamState.value = AiStreamState.Idle
                } else {
                    _aiStreamState.value = AiStreamState.Error("ZASHI AI returned an empty response. Please try again.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI assistant timed out", e)
                _aiStreamState.value = AiStreamState.Error("ZASHI AI timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI assistant error", e)
                _aiStreamState.value = AiStreamState.Error(
                    e.localizedMessage ?: "ZASHI AI could not respond right now. Check connection and try again."
                )
            }
        }
    }

    fun dismissAiError() {
        if (_aiStreamState.value is AiStreamState.Error) {
            _aiStreamState.value = AiStreamState.Idle
        }
    }

    fun clearAiHistory() {
        val current = (aiMessagesState.value as? UiState.Success)?.data ?: emptyList()
        if (current.isEmpty()) return
        viewModelScope.launch {
            repository.clearAiHistory(current)
                .onSuccess { _toastMessage.tryEmit("AI conversation cleared") }
                .onFailure { e -> _toastMessage.tryEmit(friendlyFirestoreMessage(e, "Could not clear history.")) }
        }
    }
}
