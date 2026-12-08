package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
        StatusEntity::class,
        CallLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class CipherChatDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun statusDao(): StatusDao
    abstract fun callLogDao(): CallLogDao

    companion object {
        @Volatile
        private var instance: CipherChatDatabase? = null

        fun getInstance(context: Context): CipherChatDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CipherChatDatabase::class.java,
                    "cipherchat_encrypted.db"
                ).build().also { instance = it }
            }
        }
    }
}
