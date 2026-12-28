package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class ZashiRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing ZASHI." }
        return uid
    }

    private fun <T> Flow<T>.logFirestoreErrors(
        uid: String,
        operation: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operation, path)
        }
        throw error
    }

    // --- Profile & Directory ---

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        val privateRef = db.collection("users").document(uid)
        val dirRef = db.collection("directory").document(uid)
        return try {
            val existingSnap = privateRef.get().await()
            if (!existingSnap.exists()) {
                val rawName = user.displayName?.trim().takeUnless { it.isNullOrBlank() }
                    ?: user.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
                    ?: "ZASHI User"
                val safeDisplayName = rawName.take(80)
                val baseHandle = safeDisplayName
                    .lowercase(Locale.ROOT)
                    .replace(Regex("[^a-z0-9_]"), "")
                    .ifBlank { "zashi" }
                    .take(28)
                val suffix = uid.take(4).lowercase(Locale.ROOT)
                val handle = "${baseHandle}_$suffix".take(40)

                val privatePayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeDisplayName,
                    "username" to handle,
                    "email" to user.email?.take(254),
                    "phone" to user.phoneNumber?.take(40),
                    "statusText" to "Available on ZASHI",
                    "photoUrl" to user.photoUrl?.toString()?.take(1000),
                    "online" to true,
                    "discoverable" to true,
                    "notificationsEnabled" to true,
                    "readReceiptsEnabled" to true,
                    "showOnlineStatus" to true,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }

                val dirPayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeDisplayName,
                    "username" to handle,
                    "usernameLower" to handle.lowercase(Locale.ROOT),
                    "statusText" to "Available on ZASHI",
                    "photoUrl" to user.photoUrl?.toString()?.take(1000),
                    "online" to true,
                    "discoverable" to true,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }

                privateRef.set(privatePayload).await()
                dirRef.set(dirPayload).await()
            } else {
                val showOnline = existingSnap.getBoolean("showOnlineStatus") ?: true
                privateRef.update(
                    mapOf(
                        "online" to true,
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                val dirSnap = dirRef.get().await()
                if (dirSnap.exists()) {
                    dirRef.update(
                        mapOf(
                            "online" to showOnline,
                            "lastSeen" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    fun observeProfile(userId: String): Flow<UserPrivateProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snap -> snap.toObject(UserPrivateProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logFirestoreErrors(userId, OperationType.GET, "users/$userId")

    fun observeDirectory(currentUserId: String): Flow<List<DirectoryEntry>> =
        db.collection("directory")
            .whereEqualTo("discoverable", true)
            .limit(30)
            .snapshots()
            .map { snap ->
                snap.toObjects(DirectoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.displayName.lowercase(Locale.ROOT) }
            }
            .logFirestoreErrors(currentUserId, OperationType.LIST, "directory")

    suspend fun updateProfile(
        displayName: String,
        username: String,
        statusText: String,
        phone: String?,
        photoUrl: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val cleanName = displayName.trim().ifBlank { "ZASHI User" }.take(80)
            val cleanHandle = username.trim()
                .lowercase(Locale.ROOT)
                .replace(Regex("[^a-z0-9_.]"), "")
                .take(40)
            require(cleanHandle.length >= 2) { "Username must be at least 2 characters." }
            val cleanStatus = statusText.trim().take(200)
            val cleanPhone = phone?.trim()?.take(40)?.ifBlank { null }

            val privateUpdate = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "username" to cleanHandle,
                "statusText" to cleanStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanPhone != null) privateUpdate["phone"] = cleanPhone
            if (photoUrl != null) privateUpdate["photoUrl"] = photoUrl.take(99_000)

            val dirUpdate = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "username" to cleanHandle,
                "usernameLower" to cleanHandle.lowercase(Locale.ROOT),
                "statusText" to cleanStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (photoUrl != null) dirUpdate["photoUrl"] = photoUrl.take(99_000)

            db.collection("users").document(uid).update(privateUpdate).await()
            db.collection("directory").document(uid).update(dirUpdate).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun setOnlineStatus(online: Boolean, showOnline: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "online" to online,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("directory").document(uid).update(
                mapOf(
                    "online" to (online && showOnline),
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updatePrivacySettings(
        discoverable: Boolean,
        notificationsEnabled: Boolean,
        readReceiptsEnabled: Boolean,
        showOnlineStatus: Boolean,
        currentlyOnline: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "discoverable" to discoverable,
                    "notificationsEnabled" to notificationsEnabled,
                    "readReceiptsEnabled" to readReceiptsEnabled,
                    "showOnlineStatus" to showOnlineStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("directory").document(uid).update(
                mapOf(
                    "discoverable" to discoverable,
                    "online" to (currentlyOnline && showOnlineStatus),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    // --- Friends ---

    fun observeFriends(userId: String): Flow<List<FriendEntry>> =
        db.collection("users").document(userId).collection("friends")
            .snapshots()
            .map { snap ->
                snap.toObjects(FriendEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { (it.nickname ?: it.displayName).lowercase(Locale.ROOT) }
            }
            .logFirestoreErrors(userId, OperationType.LIST, "users/$userId/friends")

    suspend fun addFriend(entry: DirectoryEntry): Result<Unit> {
        val uid = requireUserId()
        if (entry.userId == uid) return Result.failure(IllegalArgumentException("You cannot add yourself."))
        val path = "users/$uid/friends/${entry.userId}"
        return try {
            val payload = mapOf(
                "friendUid" to entry.userId,
                "displayName" to entry.displayName.take(80),
                "username" to entry.username.take(40),
                "statusText" to entry.statusText.take(200),
                "photoUrl" to entry.photoUrl?.take(99_000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("users").document(uid).collection("friends").document(entry.userId)
                .set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeFriend(friendUid: String): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/friends/$friendUid"
        return try {
            db.collection("users").document(uid).collection("friends").document(friendUid)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Chats ---

    fun observeChats(userId: String): Flow<List<ChatThread>> =
        db.collection("chats")
            .whereArrayContains("memberUids", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { (it.lastMessageAt ?: it.updatedAt ?: it.createdAt)?.toDate()?.time ?: 0L }
            }
            .logFirestoreErrors(userId, OperationType.LIST, "chats")

    suspend fun getOrCreatePrivateChat(
        myName: String,
        peerUid: String,
        peerName: String,
        peerPhoto: String?
    ): Result<String> {
        val uid = requireUserId()
        val sortedPair = listOf(uid, peerUid).sorted()
        val chatId = "dm_${sortedPair[0]}_${sortedPair[1]}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val path = "chats/$chatId"
        return try {
            val ref = db.collection("chats").document(chatId)
            val existing = ref.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "type" to ChatType.PRIVATE.name,
                    "title" to "",
                    "peerDisplayName" to peerName.take(80),
                    "peerPhotoUrl" to peerPhoto?.take(99_000),
                    "createdBy" to uid,
                    "memberUids" to sortedPair,
                    "readByUids" to listOf(uid),
                    "lastMessageText" to "Started a conversation",
                    "lastMessageType" to MessageType.SYSTEM.name,
                    "lastMessageSenderId" to uid,
                    "lastMessageSenderName" to myName.take(80),
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createGroupChat(
        myName: String,
        title: String,
        description: String?,
        memberUids: List<String>
    ): Result<String> {
        val uid = requireUserId()
        val cleanTitle = title.trim().take(80)
        if (cleanTitle.isBlank()) return Result.failure(IllegalArgumentException("Group name is required."))
        val uniqueMembers = (memberUids + uid).distinct().take(50)
        val docRef = db.collection("chats").document()
        return try {
            val payload = mapOf(
                "type" to ChatType.GROUP.name,
                "title" to cleanTitle,
                "description" to description?.trim()?.take(300)?.ifBlank { null },
                "createdBy" to uid,
                "memberUids" to uniqueMembers,
                "readByUids" to listOf(uid),
                "lastMessageText" to "$myName created group \"$cleanTitle\"",
                "lastMessageType" to MessageType.SYSTEM.name,
                "lastMessageSenderId" to uid,
                "lastMessageSenderName" to myName.take(80),
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()

            val sysMsgRef = docRef.collection("messages").document()
            sysMsgRef.set(
                mapOf(
                    "chatId" to docRef.id,
                    "senderId" to uid,
                    "senderName" to myName.take(80),
                    "memberUids" to uniqueMembers,
                    "type" to MessageType.SYSTEM.name,
                    "text" to "$myName created \"$cleanTitle\"",
                    "status" to MessageStatus.READ.name,
                    "deliveredToUids" to listOf(uid),
                    "readByUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteChat(chatId: String): Result<Unit> {
        requireUserId()
        return try {
            db.collection("chats").document(chatId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "chats/$chatId")
            Result.failure(e)
        }
    }

    suspend fun markChatRead(chat: ChatThread, userId: String, sendReadReceipts: Boolean): Result<Unit> {
        if (!sendReadReceipts || chat.id.isBlank()) return Result.success(Unit)
        if (userId in chat.readByUids) return Result.success(Unit)
        return try {
            val updated = (chat.readByUids + userId).distinct().take(50)
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "readByUids" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/${chat.id}")
            Result.failure(e)
        }
    }

    // --- Messages ---

    fun observeMessages(chatId: String, currentUserId: String): Flow<List<ChatMessage>> =
        db.collection("chats").document(chatId).collection("messages")
            .whereArrayContains("memberUids", currentUserId)
            .snapshots()
            .map { snap ->
                snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { (it.createdAt)?.toDate()?.time ?: Long.MAX_VALUE }
            }
            .logFirestoreErrors(currentUserId, OperationType.LIST, "chats/$chatId/messages")

    suspend fun sendMessage(
        chat: ChatThread,
        senderName: String,
        type: MessageType,
        text: String,
        mediaName: String? = null,
        mediaMimeType: String? = null,
        mediaSizeBytes: Long? = null,
        mediaDataBase64: String? = null,
        mediaDurationMs: Long? = null,
        waveform: String? = null,
        replyTo: ChatMessage? = null
    ): Result<Unit> {
        val uid = requireUserId()
        val msgRef = db.collection("chats").document(chat.id).collection("messages").document()
        val members = (chat.memberUids + uid).distinct().take(50)
        val previewText = when (type) {
            MessageType.IMAGE -> text.ifBlank { "Photo" }
            MessageType.VIDEO -> "Video: ${mediaName ?: "clip"}"
            MessageType.DOCUMENT -> "Doc: ${mediaName ?: "file"}"
            MessageType.VOICE -> "Voice message"
            MessageType.TEXT, MessageType.SYSTEM -> text
        }.take(500)

        return try {
            val payload = mapOf(
                "chatId" to chat.id,
                "senderId" to uid,
                "senderName" to senderName.ifBlank { "ZASHI User" }.take(80),
                "memberUids" to members,
                "type" to type.name,
                "text" to text.take(4000),
                "mediaName" to mediaName?.take(255),
                "mediaMimeType" to mediaMimeType?.take(128),
                "mediaSizeBytes" to mediaSizeBytes?.coerceAtLeast(0L),
                "mediaDataBase64" to mediaDataBase64?.take(345_000),
                "mediaDurationMs" to mediaDurationMs?.coerceAtLeast(0L),
                "waveform" to waveform?.take(290),
                "replyToText" to replyTo?.text?.take(200),
                "replyToSender" to replyTo?.senderName?.take(80),
                "status" to MessageStatus.SENT.name,
                "deliveredToUids" to listOf(uid),
                "readByUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            msgRef.set(payload).await()

            db.collection("chats").document(chat.id).update(
                mapOf(
                    "lastMessageText" to previewText,
                    "lastMessageType" to type.name,
                    "lastMessageSenderId" to uid,
                    "lastMessageSenderName" to senderName.ifBlank { "ZASHI User" }.take(80),
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "readByUids" to listOf(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun markMessagesRead(
        chatId: String,
        messages: List<ChatMessage>,
        currentUserId: String,
        sendReadReceipts: Boolean
    ): Result<Unit> {
        val toMark = messages.filter {
            it.senderId != currentUserId &&
                it.id.isNotBlank() &&
                (currentUserId !in it.deliveredToUids || (sendReadReceipts && currentUserId !in it.readByUids))
        }.take(20)
        if (toMark.isEmpty()) return Result.success(Unit)

        return try {
            for (msg in toMark) {
                val delivered = (msg.deliveredToUids + currentUserId).distinct().take(50)
                val read = if (sendReadReceipts) (msg.readByUids + currentUserId).distinct().take(50) else msg.readByUids
                val status = if (sendReadReceipts) MessageStatus.READ.name else MessageStatus.DELIVERED.name
                db.collection("chats").document(chatId).collection("messages").document(msg.id)
                    .update(
                        mapOf(
                            "status" to status,
                            "deliveredToUids" to delivered,
                            "readByUids" to read,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages")
            Result.failure(e)
        }
    }

    suspend fun editMessageText(chatId: String, messageId: String, newText: String): Result<Unit> {
        requireUserId()
        val clean = newText.trim().take(4000)
        if (clean.isBlank()) return Result.failure(IllegalArgumentException("Message cannot be empty."))
        return try {
            db.collection("chats").document(chatId).collection("messages").document(messageId)
                .update(
                    mapOf(
                        "text" to clean,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(chatId: String, messageId: String): Result<Unit> {
        requireUserId()
        return try {
            db.collection("chats").document(chatId).collection("messages").document(messageId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "chats/$chatId/messages/$messageId")
            Result.failure(e)
        }
    }

    // --- Calls ---

    fun observeCalls(userId: String): Flow<List<CallRecord>> =
        db.collection("calls")
            .whereArrayContains("participantUids", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(CallRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .logFirestoreErrors(userId, OperationType.LIST, "calls")

    suspend fun startCall(
        callerName: String,
        callerPhoto: String?,
        calleeUid: String,
        calleeName: String,
        calleePhoto: String?,
        callType: CallType
    ): Result<CallRecord> {
        val uid = requireUserId()
        val ref = db.collection("calls").document()
        return try {
            val payload = mapOf(
                "callerId" to uid,
                "callerName" to callerName.ifBlank { "ZASHI User" }.take(80),
                "callerPhoto" to callerPhoto?.take(99_000),
                "calleeId" to calleeUid,
                "calleeName" to calleeName.ifBlank { "Contact" }.take(80),
                "calleePhoto" to calleePhoto?.take(99_000),
                "participantUids" to listOf(uid, calleeUid),
                "callType" to callType.name,
                "status" to CallStatus.RINGING.name,
                "durationSeconds" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(
                CallRecord(
                    id = ref.id,
                    callerId = uid,
                    callerName = callerName,
                    callerPhoto = callerPhoto,
                    calleeId = calleeUid,
                    calleeName = calleeName,
                    calleePhoto = calleePhoto,
                    participantUids = listOf(uid, calleeUid),
                    callType = callType.name,
                    status = CallStatus.RINGING.name,
                    durationSeconds = 0L
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun updateCallStatus(callId: String, status: CallStatus, durationSeconds: Long = 0L): Result<Unit> {
        requireUserId()
        return try {
            db.collection("calls").document(callId).update(
                mapOf(
                    "status" to status.name,
                    "durationSeconds" to durationSeconds.coerceIn(0L, 86400L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "calls/$callId")
            Result.failure(e)
        }
    }

    suspend fun deleteCallRecord(callId: String): Result<Unit> {
        requireUserId()
        return try {
            db.collection("calls").document(callId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "calls/$callId")
            Result.failure(e)
        }
    }

    // --- AI Chat History ---

    fun observeAiMessages(userId: String): Flow<List<AiChatMessage>> =
        db.collection("users").document(userId).collection("ai_messages")
            .snapshots()
            .map { snap ->
                snap.toObjects(AiChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }
            .logFirestoreErrors(userId, OperationType.LIST, "users/$userId/ai_messages")

    suspend fun saveAiMessage(role: AiRole, text: String): Result<Unit> {
        val uid = requireUserId()
        val ref = db.collection("users").document(uid).collection("ai_messages").document()
        return try {
            ref.set(
                mapOf(
                    "role" to role.name,
                    "text" to text.take(16_000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun clearAiHistory(messages: List<AiChatMessage>): Result<Unit> {
        val uid = requireUserId()
        return try {
            val col = db.collection("users").document(uid).collection("ai_messages")
            for (msg in messages) {
                if (msg.id.isNotBlank()) col.document(msg.id).delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/ai_messages")
            Result.failure(e)
        }
    }

    // --- Account Cleanup ---

    suspend fun deleteAccountData(): Result<Unit> {
        val uid = requireUserId()
        return try {
            db.collection("directory").document(uid).delete().await()
            db.collection("users").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            Result.failure(e)
        }
    }
}
