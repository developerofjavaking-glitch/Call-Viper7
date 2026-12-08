package com.example.domain

enum class MainTab { CHATS, UPDATES, CALLS }

enum class ChatFilter { ALL, UNREAD, PINNED, GROUPS }

enum class MessageType { TEXT, IMAGE, VOICE, SYSTEM }

enum class MessageDeliveryStatus { SENT, DELIVERED, READ }

enum class CallDirection { OUTGOING, INCOMING, MISSED }

data class ConversationItem(
    val id: Long,
    val title: String,
    val phoneOrHandle: String,
    val about: String,
    val avatarColorArgb: Long,
    val avatarUri: String?,
    val isSelfVault: Boolean,
    val isGroup: Boolean,
    val memberNames: List<String>,
    val pinned: Boolean,
    val muted: Boolean,
    val unreadCount: Int,
    val disappearingSeconds: Long,
    val myPublicKey: String,
    val peerPublicKey: String,
    val securityVerified: Boolean,
    val lastMessagePreview: String,
    val lastMessageDeleted: Boolean,
    val lastMessageFromMe: Boolean,
    val lastMessageType: MessageType,
    val lastMessageStatus: MessageDeliveryStatus,
    val lastMessageTimestamp: Long
)

data class ChatMessage(
    val id: Long,
    val conversationId: Long,
    val senderName: String,
    val fromMe: Boolean,
    val plaintext: String,
    val rawCiphertext: String,
    val rawIv: String,
    val type: MessageType,
    val mediaUri: String?,
    val audioDurationSec: Int,
    val replyToId: Long?,
    val replySenderName: String?,
    val replyPreview: String?,
    val reaction: String?,
    val starred: Boolean,
    val deletedForEveryone: Boolean,
    val status: MessageDeliveryStatus,
    val timestamp: Long,
    val expiresAt: Long?
)

data class StarredMessageItem(
    val message: ChatMessage,
    val conversationTitle: String
)

data class StatusItem(
    val id: Long,
    val authorName: String,
    val mine: Boolean,
    val conversationId: Long?,
    val avatarColorArgb: Long,
    val backgroundStartArgb: Long,
    val backgroundEndArgb: Long,
    val caption: String,
    val imageUri: String?,
    val viewed: Boolean,
    val viewCount: Int,
    val timestamp: Long,
    val expiresAt: Long
)

data class CallLogItem(
    val id: Long,
    val conversationId: Long?,
    val contactName: String,
    val avatarColorArgb: Long,
    val avatarUri: String?,
    val videoCall: Boolean,
    val direction: CallDirection,
    val durationSeconds: Int,
    val encrypted: Boolean,
    val timestamp: Long
)

data class ActiveCallState(
    val conversationId: Long?,
    val contactName: String,
    val avatarColorArgb: Long,
    val avatarUri: String?,
    val isVideo: Boolean,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isCameraEnabled: Boolean = true,
    val isFrontCamera: Boolean = true,
    val elapsedSeconds: Int = 0,
    val safetyShortCode: String = ""
)

val DisappearingOptions: List<Pair<Long, String>> = listOf(
    0L to "Off",
    24L * 3600L to "24 hours",
    7L * 24L * 3600L to "7 days",
    90L * 24L * 3600L to "90 days"
)

fun formatDisappearingLabel(seconds: Long): String {
    return DisappearingOptions.firstOrNull { it.first == seconds }?.second ?: "Off"
}
