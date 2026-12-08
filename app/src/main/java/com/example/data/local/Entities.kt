package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val phoneOrHandle: String = "",
    val about: String = "Encrypted on Call-Viper",
    val avatarColorArgb: Long = 0xFF0B6E4FL,
    val avatarUri: String? = null,
    val isSelfVault: Boolean = false,
    val isGroup: Boolean = false,
    val memberNames: String = "",
    val pinned: Boolean = false,
    val muted: Boolean = false,
    val unreadCount: Int = 0,
    val disappearingSeconds: Long = 0L,
    val myPublicKey: String,
    val myPrivateKey: String,
    val peerPublicKey: String,
    val peerPrivateKey: String,
    val securityVerified: Boolean = false,
    val lastMessageCiphertext: String = "",
    val lastMessageIv: String = "",
    val lastMessageDeleted: Boolean = false,
    val lastMessageFromMe: Boolean = true,
    val lastMessageType: String = "TEXT",
    val lastMessageStatus: String = "READ",
    val lastMessageTimestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("conversationId"), Index("timestamp")]
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val conversationId: Long,
    val senderName: String,
    val fromMe: Boolean,
    val ciphertext: String,
    val iv: String,
    val messageType: String = "TEXT", // TEXT, IMAGE, VOICE, SYSTEM
    val mediaUri: String? = null,
    val audioDurationSec: Int = 0,
    val replyToId: Long? = null,
    val replySenderName: String? = null,
    val replyCiphertext: String? = null,
    val replyIv: String? = null,
    val reaction: String? = null,
    val starred: Boolean = false,
    val deletedForEveryone: Boolean = false,
    val status: String = "READ", // SENT, DELIVERED, READ
    val timestamp: Long = System.currentTimeMillis(),
    val expiresAt: Long? = null
)

@Entity(tableName = "statuses")
data class StatusEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val authorName: String,
    val mine: Boolean = true,
    val conversationId: Long? = null,
    val avatarColorArgb: Long = 0xFF0B6E4FL,
    val backgroundStartArgb: Long = 0xFF0B4F3AL,
    val backgroundEndArgb: Long = 0xFF16A36DL,
    val caption: String,
    val imageUri: String? = null,
    val viewed: Boolean = false,
    val viewCount: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val expiresAt: Long = System.currentTimeMillis() + 24L * 60L * 60L * 1000L
)

@Entity(tableName = "call_logs")
data class CallLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val conversationId: Long?,
    val contactName: String,
    val avatarColorArgb: Long = 0xFF0B6E4FL,
    val avatarUri: String? = null,
    val videoCall: Boolean = false,
    val direction: String = "OUTGOING", // OUTGOING, INCOMING, MISSED
    val durationSeconds: Int = 0,
    val encrypted: Boolean = true,
    val timestamp: Long = System.currentTimeMillis()
)
