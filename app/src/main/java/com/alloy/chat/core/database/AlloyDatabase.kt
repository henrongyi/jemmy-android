package com.alloy.chat.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.alloy.chat.core.database.dao.*
import com.alloy.chat.core.database.entity.*

@Database(
    entities = [
        ConversationEntity::class, MessageEntity::class, MemoryCardEntity::class,
        ProviderConfigEntity::class, CachedModelEntity::class,
        DebateEntity::class, DebateParticipantEntity::class
    ],
    version = 5,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AlloyDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun memoryCardDao(): MemoryCardDao
    abstract fun providerConfigDao(): ProviderConfigDao
    abstract fun cachedModelDao(): CachedModelDao
    abstract fun debateDao(): DebateDao
    abstract fun debateParticipantDao(): DebateParticipantDao
}
