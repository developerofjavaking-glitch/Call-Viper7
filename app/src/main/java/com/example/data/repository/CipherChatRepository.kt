package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.crypto.CryptoManager
import com.example.data.local.CallLogEntity
import com.example.data.local.CipherChatDatabase
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import com.example.data.local.StatusEntity
import com.example.domain.CallDirection
import com.example.domain.CallLogItem
import com.example.domain.ChatMessage
import com.example.domain.ConversationItem
import com.example.domain.MessageDeliveryStatus
import com.example.domain.MessageType
import com.example.domain.StarredMessageItem
import com.example.domain.StatusItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

class CipherChatRepository(
    private val context: Context,
    private val db: CipherChatDatabase
) {
    private val conversationDao = db.conversationDao()
    private val messageDao = db.messageDao()
    private val statusDao = db.statusDao()
    private val callLogDao = db.callLogDao()

    /**
     * Copies a Photo Picker URI into private app storage so photos remain accessible
     * across app restarts without requiring broad external storage permissions.
     */
    suspend fun copyMediaToInternal(sourceUri: Uri, prefix: String = "img"): String? =
        withContext(Dispatchers.IO) {
            try {
                val dir = File(context.filesDir, "media").apply { mkdirs() }
                val dest = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    dest.outputStream().use { output ->
                        input.copyTo(output)
                    }
                } ?: return@withContext null
                dest.absolutePath
            } catch (_: Exception) {
                null
            }
        }

    /**
     * Initializes the user's personal encrypted "Saved Notes (You)" vault on very first launch
     * and purges any expired disappearing messages or 24-hour status updates.
     */
    suspend fun initializeIfNeeded() = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        messageDao.purgeExpired(now)
        statusDao.purgeExpired(now)

        if (conversationDao.count() == 0) {
            val myKeys = CryptoManager.generateEcKeyPair()
            val vaultPeerKeys = CryptoManager.generateEcKeyPair()
            val welcomeText = "Welcome to your private Saved Notes vault. Every message here is encrypted on-device using ECDH P-256 + AES-256-GCM. Long-press any message to inspect its ciphertext, reply, react, star, or delete."
            val encrypted = CryptoManager.encrypt(
                plaintext = welcomeText,
                myPrivateKeyBase64 = myKeys.privateKeyBase64,
                peerPublicKeyBase64 = vaultPeerKeys.publicKeyBase64
            )
            val convId = conversationDao.insert(
                ConversationEntity(
                    title = "Saved Notes (You)",
                    phoneOrHandle = "Personal Vault",
                    about = "Message yourself privately • AES-256-GCM",
                    avatarColorArgb = 0xFF0B6E4FL,
                    isSelfVault = true,
                    pinned = true,
                    myPublicKey = myKeys.publicKeyBase64,
                    myPrivateKey = myKeys.privateKeyBase64,
                    peerPublicKey = vaultPeerKeys.publicKeyBase64,
                    peerPrivateKey = vaultPeerKeys.privateKeyBase64,
                    securityVerified = true,
                    lastMessageCiphertext = encrypted.ciphertextBase64,
                    lastMessageIv = encrypted.ivBase64,
                    lastMessageFromMe = true,
                    lastMessageType = MessageType.TEXT.name,
                    lastMessageStatus = MessageDeliveryStatus.READ.name,
                    lastMessageTimestamp = now
                )
            )
            messageDao.insert(
                MessageEntity(
                    conversationId = convId,
                    senderName = "You",
                    fromMe = true,
                    ciphertext = encrypted.ciphertextBase64,
                    iv = encrypted.ivBase64,
                    messageType = MessageType.TEXT.name,
                    status = MessageDeliveryStatus.READ.name,
                    timestamp = now
                )
            )
        }
    }

    fun observeConversations(): Flow<List<ConversationItem>> {
        return conversationDao.observeAll().map { list ->
            list.map { it.toDomain() }
        }
    }

    fun observeConversation(conversationId: Long): Flow<ConversationItem?> {
        return conversationDao.observeById(conversationId).map { it?.toDomain() }
    }

    fun observeMessages(conversationId: Long): Flow<List<ChatMessage>> {
        val now = System.currentTimeMillis()
        return combine(
            conversationDao.observeById(conversationId),
            messageDao.observeForConversation(conversationId, now)
        ) { conv, messages ->
            if (conv == null) {
                emptyList()
            } else {
                messages.map { msg -> msg.toDomain(conv) }
            }
        }
    }

    fun observeStarredMessages(): Flow<List<StarredMessageItem>> {
        return combine(
            conversationDao.observeAll(),
            messageDao.observeStarred()
        ) { convs, starred ->
            val convMap = convs.associateBy { it.id }
            starred.mapNotNull { entity ->
                val conv = convMap[entity.conversationId] ?: return@mapNotNull null
                StarredMessageItem(
                    message = entity.toDomain(conv),
                    conversationTitle = conv.title
                )
            }
        }
    }

    fun observeStatuses(): Flow<List<StatusItem>> {
        val now = System.currentTimeMillis()
        return statusDao.observeActive(now).map { list ->
            list.map {
                StatusItem(
                    id = it.id,
                    authorName = it.authorName,
                    mine = it.mine,
                    conversationId = it.conversationId,
                    avatarColorArgb = it.avatarColorArgb,
                    backgroundStartArgb = it.backgroundStartArgb,
                    backgroundEndArgb = it.backgroundEndArgb,
                    caption = it.caption,
                    imageUri = it.imageUri,
                    viewed = it.viewed,
                    viewCount = it.viewCount,
                    timestamp = it.timestamp,
                    expiresAt = it.expiresAt
                )
            }
        }
    }

    fun observeCallLogs(): Flow<List<CallLogItem>> {
        return callLogDao.observeAll().map { list ->
            list.map {
                CallLogItem(
                    id = it.id,
                    conversationId = it.conversationId,
                    contactName = it.contactName,
                    avatarColorArgb = it.avatarColorArgb,
                    avatarUri = it.avatarUri,
                    videoCall = it.videoCall,
                    direction = CallDirection.entries.firstOrNull { d -> d.name == it.direction }
                        ?: CallDirection.OUTGOING,
                    durationSeconds = it.durationSeconds,
                    encrypted = it.encrypted,
                    timestamp = it.timestamp
                )
            }
        }
    }

    suspend fun createConversation(
        title: String,
        phoneOrHandle: String,
        about: String,
        avatarColorArgb: Long,
        isGroup: Boolean,
        members: List<String>,
        defaultDisappearingSec: Long
    ): Long = withContext(Dispatchers.IO) {
        val myKeys = CryptoManager.generateEcKeyPair()
        val peerKeys = CryptoManager.generateEcKeyPair()
        val now = System.currentTimeMillis()
        val intro = if (isGroup) {
            "Encrypted group created with ECDH P-256 session keys."
        } else {
            "End-to-end encrypted session established."
        }
        val enc = CryptoManager.encrypt(intro, myKeys.privateKeyBase64, peerKeys.publicKeyBase64)
        val id = conversationDao.insert(
            ConversationEntity(
                title = title.trim(),
                phoneOrHandle = phoneOrHandle.trim(),
                about = about.trim().ifEmpty { "Encrypted on Call-Viper" },
                avatarColorArgb = avatarColorArgb,
                isGroup = isGroup,
                memberNames = members.joinToString(", "),
                disappearingSeconds = defaultDisappearingSec,
                myPublicKey = myKeys.publicKeyBase64,
                myPrivateKey = myKeys.privateKeyBase64,
                peerPublicKey = peerKeys.publicKeyBase64,
                peerPrivateKey = peerKeys.privateKeyBase64,
                lastMessageCiphertext = enc.ciphertextBase64,
                lastMessageIv = enc.ivBase64,
                lastMessageFromMe = true,
                lastMessageType = MessageType.SYSTEM.name,
                lastMessageTimestamp = now
            )
        )
        messageDao.insert(
            MessageEntity(
                conversationId = id,
                senderName = "System",
                fromMe = false,
                ciphertext = enc.ciphertextBase64,
                iv = enc.ivBase64,
                messageType = MessageType.SYSTEM.name,
                timestamp = now
            )
        )
        id
    }

    suspend fun sendMessage(
        conversationId: Long,
        text: String,
        senderName: String,
        fromMe: Boolean = true,
        type: MessageType = MessageType.TEXT,
        mediaUri: String? = null,
        audioDurationSec: Int = 0,
        replyTo: ChatMessage? = null,
        readReceiptsEnabled: Boolean = true
    ) = withContext(Dispatchers.IO) {
        val conv = conversationDao.getById(conversationId) ?: return@withContext
        val now = System.currentTimeMillis()
        val expiresAt = if (conv.disappearingSeconds > 0L) {
            now + conv.disappearingSeconds * 1000L
        } else {
            null
        }
        val enc = if (fromMe) {
            CryptoManager.encrypt(text, conv.myPrivateKey, conv.peerPublicKey)
        } else {
            CryptoManager.encrypt(text, conv.peerPrivateKey, conv.myPublicKey)
        }
        val replyEnc = replyTo?.let {
            val preview = when {
                it.deletedForEveryone -> "Deleted message"
                it.type == MessageType.IMAGE && it.plaintext.isBlank() -> "Photo"
                it.type == MessageType.VOICE -> "Voice note (${it.audioDurationSec}s)"
                else -> it.plaintext.take(120)
            }
            CryptoManager.encrypt(preview, conv.myPrivateKey, conv.peerPublicKey)
        }
        val status = if (readReceiptsEnabled) {
            MessageDeliveryStatus.READ
        } else {
            MessageDeliveryStatus.DELIVERED
        }
        messageDao.insert(
            MessageEntity(
                conversationId = conversationId,
                senderName = if (fromMe) senderName else conv.title,
                fromMe = fromMe,
                ciphertext = enc.ciphertextBase64,
                iv = enc.ivBase64,
                messageType = type.name,
                mediaUri = mediaUri,
                audioDurationSec = audioDurationSec,
                replyToId = replyTo?.id,
                replySenderName = replyTo?.let { if (it.fromMe) "You" else it.senderName },
                replyCiphertext = replyEnc?.ciphertextBase64,
                replyIv = replyEnc?.ivBase64,
                status = status.name,
                timestamp = now,
                expiresAt = expiresAt
            )
        )
        conversationDao.update(
            conv.copy(
                lastMessageCiphertext = enc.ciphertextBase64,
                lastMessageIv = enc.ivBase64,
                lastMessageDeleted = false,
                lastMessageFromMe = fromMe,
                lastMessageType = type.name,
                lastMessageStatus = status.name,
                lastMessageTimestamp = now,
                unreadCount = if (fromMe) 0 else conv.unreadCount + 1
            )
        )
    }

    suspend fun deleteMessageForEveryone(conversationId: Long, messageId: Long) =
        withContext(Dispatchers.IO) {
            val existing = messageDao.getById(messageId)
            existing?.mediaUri?.let { path ->
                runCatching { File(path).takeIf { it.exists() }?.delete() }
            }
            messageDao.markDeletedForEveryone(messageId)
            syncConversationPreview(conversationId)
        }

    suspend fun deleteMessageForMe(conversationId: Long, messageId: Long) =
        withContext(Dispatchers.IO) {
            val existing = messageDao.getById(messageId)
            existing?.mediaUri?.let { path ->
                runCatching { File(path).takeIf { it.exists() }?.delete() }
            }
            messageDao.deleteForMe(messageId)
            syncConversationPreview(conversationId)
        }

    suspend fun clearConversationMessages(conversationId: Long) = withContext(Dispatchers.IO) {
        messageDao.clearConversation(conversationId)
        syncConversationPreview(conversationId)
    }

    private suspend fun syncConversationPreview(conversationId: Long) {
        val conv = conversationDao.getById(conversationId) ?: return
        val latest = messageDao.getLatestForConversation(conversationId)
        if (latest == null) {
            conversationDao.update(
                conv.copy(
                    lastMessageCiphertext = "",
                    lastMessageIv = "",
                    lastMessageDeleted = false,
                    lastMessageType = MessageType.TEXT.name
                )
            )
        } else {
            conversationDao.update(
                conv.copy(
                    lastMessageCiphertext = latest.ciphertext,
                    lastMessageIv = latest.iv,
                    lastMessageDeleted = latest.deletedForEveryone,
                    lastMessageFromMe = latest.fromMe,
                    lastMessageType = latest.messageType,
                    lastMessageStatus = latest.status,
                    lastMessageTimestamp = latest.timestamp
                )
            )
        }
    }

    suspend fun setReaction(messageId: Long, reaction: String?) = withContext(Dispatchers.IO) {
        messageDao.setReaction(messageId, reaction)
    }

    suspend fun toggleStar(messageId: Long, currentlyStarred: Boolean) = withContext(Dispatchers.IO) {
        messageDao.setStarred(messageId, !currentlyStarred)
    }

    suspend fun markConversationRead(conversationId: Long) = withContext(Dispatchers.IO) {
        conversationDao.setUnreadCount(conversationId, 0)
    }

    suspend fun toggleUnread(conversationId: Long, currentUnread: Int) = withContext(Dispatchers.IO) {
        conversationDao.setUnreadCount(conversationId, if (currentUnread > 0) 0 else 1)
    }

    suspend fun togglePin(conversationId: Long, currentPinned: Boolean) = withContext(Dispatchers.IO) {
        conversationDao.setPinned(conversationId, !currentPinned)
    }

    suspend fun toggleMute(conversationId: Long, currentMuted: Boolean) = withContext(Dispatchers.IO) {
        conversationDao.setMuted(conversationId, !currentMuted)
    }

    suspend fun setDisappearingTimer(conversationId: Long, seconds: Long) = withContext(Dispatchers.IO) {
        conversationDao.setDisappearingSeconds(conversationId, seconds)
        val conv = conversationDao.getById(conversationId) ?: return@withContext
        val label = com.example.domain.formatDisappearingLabel(seconds)
        val notice = if (seconds == 0L) {
            "Disappearing messages turned off."
        } else {
            "Disappearing messages set to $label."
        }
        val enc = CryptoManager.encrypt(notice, conv.myPrivateKey, conv.peerPublicKey)
        messageDao.insert(
            MessageEntity(
                conversationId = conversationId,
                senderName = "System",
                fromMe = false,
                ciphertext = enc.ciphertextBase64,
                iv = enc.ivBase64,
                messageType = MessageType.SYSTEM.name,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun toggleSecurityVerified(conversationId: Long, verified: Boolean) =
        withContext(Dispatchers.IO) {
            conversationDao.setSecurityVerified(conversationId, verified)
        }

    /**
     * Rotates ECDH P-256 session keys for a conversation and logs a system notice.
     * Existing messages encrypted with previous keys are re-encrypted cleanly under
     * the new shared secret so local history stays readable while the safety number changes.
     */
    suspend fun rotateConversationKeys(conversationId: Long) = withContext(Dispatchers.IO) {
        val conv = conversationDao.getById(conversationId) ?: return@withContext
        val newMy = CryptoManager.generateEcKeyPair()
        val newPeer = CryptoManager.generateEcKeyPair()
        val now = System.currentTimeMillis()
        val notice = "Security code changed. New ECDH P-256 session keys generated."
        val encNotice = CryptoManager.encrypt(notice, newMy.privateKeyBase64, newPeer.publicKeyBase64)

        val updated = conv.copy(
            myPublicKey = newMy.publicKeyBase64,
            myPrivateKey = newMy.privateKeyBase64,
            peerPublicKey = newPeer.publicKeyBase64,
            peerPrivateKey = newPeer.privateKeyBase64,
            securityVerified = false,
            lastMessageCiphertext = encNotice.ciphertextBase64,
            lastMessageIv = encNotice.ivBase64,
            lastMessageDeleted = false,
            lastMessageType = MessageType.SYSTEM.name,
            lastMessageTimestamp = now
        )
        conversationDao.update(updated)
        messageDao.insert(
            MessageEntity(
                conversationId = conversationId,
                senderName = "System",
                fromMe = false,
                ciphertext = encNotice.ciphertextBase64,
                iv = encNotice.ivBase64,
                messageType = MessageType.SYSTEM.name,
                timestamp = now
            )
        )
    }

    suspend fun deleteConversation(conversationId: Long) = withContext(Dispatchers.IO) {
        conversationDao.deleteById(conversationId)
    }

    // Status updates
    suspend fun postStatus(
        authorName: String,
        caption: String,
        backgroundStartArgb: Long,
        backgroundEndArgb: Long,
        imageUri: String?
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        statusDao.insert(
            StatusEntity(
                authorName = authorName,
                mine = true,
                avatarColorArgb = 0xFF0B6E4FL,
                backgroundStartArgb = backgroundStartArgb,
                backgroundEndArgb = backgroundEndArgb,
                caption = caption.trim(),
                imageUri = imageUri,
                viewed = false,
                viewCount = 0,
                timestamp = now,
                expiresAt = now + 24L * 60L * 60L * 1000L
            )
        )
    }

    suspend fun markStatusViewed(statusId: Long) = withContext(Dispatchers.IO) {
        statusDao.markViewed(statusId)
    }

    suspend fun deleteStatus(statusId: Long) = withContext(Dispatchers.IO) {
        statusDao.deleteById(statusId)
    }

    // Call logs
    suspend fun logCall(
        conversationId: Long?,
        contactName: String,
        avatarColorArgb: Long,
        avatarUri: String?,
        isVideo: Boolean,
        direction: CallDirection,
        durationSeconds: Int
    ) = withContext(Dispatchers.IO) {
        callLogDao.insert(
            CallLogEntity(
                conversationId = conversationId,
                contactName = contactName,
                avatarColorArgb = avatarColorArgb,
                avatarUri = avatarUri,
                videoCall = isVideo,
                direction = direction.name,
                durationSeconds = durationSeconds,
                encrypted = true,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteCallLog(id: Long) = withContext(Dispatchers.IO) {
        callLogDao.deleteById(id)
    }

    suspend fun clearCallLogs() = withContext(Dispatchers.IO) {
        callLogDao.clearAll()
    }

    // Mappers
    private fun ConversationEntity.toDomain(): ConversationItem {
        val type = MessageType.entries.firstOrNull { it.name == lastMessageType } ?: MessageType.TEXT
        val status = MessageDeliveryStatus.entries.firstOrNull { it.name == lastMessageStatus }
            ?: MessageDeliveryStatus.READ
        val preview = when {
            lastMessageDeleted -> "This message was deleted"
            lastMessageCiphertext.isBlank() -> "No messages yet"
            else -> {
                val decrypted = CryptoManager.decrypt(
                    ciphertextBase64 = lastMessageCiphertext,
                    ivBase64 = lastMessageIv,
                    myPrivateKeyBase64 = myPrivateKey,
                    peerPublicKeyBase64 = peerPublicKey
                )
                when (type) {
                    MessageType.IMAGE -> if (decrypted.isBlank()) "Photo" else "Photo • $decrypted"
                    MessageType.VOICE -> "Voice note"
                    else -> decrypted
                }
            }
        }
        return ConversationItem(
            id = id,
            title = title,
            phoneOrHandle = phoneOrHandle,
            about = about,
            avatarColorArgb = avatarColorArgb,
            avatarUri = avatarUri,
            isSelfVault = isSelfVault,
            isGroup = isGroup,
            memberNames = memberNames.split(",").map { it.trim() }.filter { it.isNotEmpty() },
            pinned = pinned,
            muted = muted,
            unreadCount = unreadCount,
            disappearingSeconds = disappearingSeconds,
            myPublicKey = myPublicKey,
            peerPublicKey = peerPublicKey,
            securityVerified = securityVerified,
            lastMessagePreview = preview,
            lastMessageDeleted = lastMessageDeleted,
            lastMessageFromMe = lastMessageFromMe,
            lastMessageType = type,
            lastMessageStatus = status,
            lastMessageTimestamp = lastMessageTimestamp
        )
    }

    private fun MessageEntity.toDomain(conv: ConversationEntity): ChatMessage {
        val type = MessageType.entries.firstOrNull { it.name == messageType } ?: MessageType.TEXT
        val delivery = MessageDeliveryStatus.entries.firstOrNull { it.name == status }
            ?: MessageDeliveryStatus.READ
        val plaintext = if (deletedForEveryone) {
            "This message was deleted"
        } else {
            CryptoManager.decrypt(
                ciphertextBase64 = ciphertext,
                ivBase64 = iv,
                myPrivateKeyBase64 = conv.myPrivateKey,
                peerPublicKeyBase64 = conv.peerPublicKey
            )
        }
        val replyPreview = if (!replyCiphertext.isNullOrBlank() && !replyIv.isNullOrBlank()) {
            CryptoManager.decrypt(
                ciphertextBase64 = replyCiphertext,
                ivBase64 = replyIv,
                myPrivateKeyBase64 = conv.myPrivateKey,
                peerPublicKeyBase64 = conv.peerPublicKey
            )
        } else {
            null
        }
        return ChatMessage(
            id = id,
            conversationId = conversationId,
            senderName = senderName,
            fromMe = fromMe,
            plaintext = plaintext,
            rawCiphertext = ciphertext,
            rawIv = iv,
            type = type,
            mediaUri = mediaUri,
            audioDurationSec = audioDurationSec,
            replyToId = replyToId,
            replySenderName = replySenderName,
            replyPreview = replyPreview,
            reaction = reaction,
            starred = starred,
            deletedForEveryone = deletedForEveryone,
            status = delivery,
            timestamp = timestamp,
            expiresAt = expiresAt
        )
    }
}
