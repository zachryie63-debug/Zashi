package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ChatType {
    PRIVATE,
    GROUP;

    companion object {
        fun fromRaw(raw: String?): ChatType =
            entries.firstOrNull { it.name == raw } ?: PRIVATE
    }
}

enum class MessageType {
    TEXT,
    IMAGE,
    VIDEO,
    DOCUMENT,
    VOICE,
    SYSTEM;

    companion object {
        fun fromRaw(raw: String?): MessageType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

enum class MessageStatus {
    SENT,
    DELIVERED,
    READ;

    companion object {
        fun fromRaw(raw: String?): MessageStatus =
            entries.firstOrNull { it.name == raw } ?: SENT
    }
}

enum class CallType {
    AUDIO,
    VIDEO;

    companion object {
        fun fromRaw(raw: String?): CallType =
            entries.firstOrNull { it.name == raw } ?: AUDIO
    }
}

enum class CallStatus {
    RINGING,
    CONNECTED,
    ENDED,
    MISSED,
    DECLINED;

    companion object {
        fun fromRaw(raw: String?): CallStatus =
            entries.firstOrNull { it.name == raw } ?: ENDED
    }
}

enum class AiRole {
    USER,
    MODEL;

    companion object {
        fun fromRaw(raw: String?): AiRole =
            entries.firstOrNull { it.name == raw } ?: MODEL
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserPrivateProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val username: String = "",
    val email: String? = null,
    val phone: String? = null,
    val statusText: String = "Available on ZASHI",
    val photoUrl: String? = null,
    val online: Boolean = true,
    val discoverable: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val readReceiptsEnabled: Boolean = true,
    val showOnlineStatus: Boolean = true,
    @ServerTimestamp val lastSeen: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val username: String = "",
    val usernameLower: String = "",
    val statusText: String = "Available on ZASHI",
    val photoUrl: String? = null,
    val online: Boolean = false,
    val discoverable: Boolean = true,
    @ServerTimestamp val lastSeen: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendEntry(
    @DocumentId val id: String = "",
    val friendUid: String = "",
    val displayName: String = "",
    val username: String = "",
    val statusText: String = "Available on ZASHI",
    val photoUrl: String? = null,
    val nickname: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val type: String = ChatType.PRIVATE.name,
    val title: String = "",
    val description: String? = null,
    val photoUrl: String? = null,
    val peerDisplayName: String? = null,
    val peerPhotoUrl: String? = null,
    val createdBy: String = "",
    val memberUids: List<String> = emptyList(),
    val readByUids: List<String> = emptyList(),
    val lastMessageText: String = "",
    val lastMessageType: String = MessageType.TEXT.name,
    val lastMessageSenderId: String = "",
    val lastMessageSenderName: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val chatType: ChatType get() = ChatType.fromRaw(type)
    val latestMessageType: MessageType get() = MessageType.fromRaw(lastMessageType)
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val memberUids: List<String> = emptyList(),
    val type: String = MessageType.TEXT.name,
    val text: String = "",
    val mediaName: String? = null,
    val mediaMimeType: String? = null,
    val mediaSizeBytes: Long? = null,
    val mediaDataBase64: String? = null,
    val mediaDurationMs: Long? = null,
    val waveform: String? = null,
    val replyToText: String? = null,
    val replyToSender: String? = null,
    val status: String = MessageStatus.SENT.name,
    val deliveredToUids: List<String> = emptyList(),
    val readByUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val messageType: MessageType get() = MessageType.fromRaw(type)
    val messageStatus: MessageStatus get() = MessageStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class CallRecord(
    @DocumentId val id: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val callerPhoto: String? = null,
    val calleeId: String = "",
    val calleeName: String = "",
    val calleePhoto: String? = null,
    val participantUids: List<String> = emptyList(),
    val callType: String = CallType.AUDIO.name,
    val status: String = CallStatus.RINGING.name,
    val durationSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: CallType get() = CallType.fromRaw(callType)
    val statusEnum: CallStatus get() = CallStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class AiChatMessage(
    @DocumentId val id: String = "",
    val role: String = AiRole.USER.name,
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val roleEnum: AiRole get() = AiRole.fromRaw(role)
}
