package com.alloy.chat.data.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

/**
 * 会话实体
 */
@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,

    @ColumnInfo(name = "model_provider")
    val modelProvider: String?,

    @ColumnInfo(name = "model_id")
    val modelId: String?,

    @ColumnInfo(name = "system_prompt")
    val systemPrompt: String,

    @ColumnInfo(name = "is_archived")
    val isArchived: Boolean,

    @ColumnInfo(name = "is_pinned")
    val isPinned: Boolean,

    @ColumnInfo(name = "folder_name")
    val folderName: String,

    @ColumnInfo(name = "sort_order")
    val sortOrder: Long,

    @ColumnInfo(name = "assistant_id")
    val assistantId: String?
)

/**
 * 消息实体
 */
@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversation_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("conversation_id"), Index("timestamp")]
)
data class MessageEntity(
    @PrimaryKey
    val id: String,

    @ColumnInfo(name = "conversation_id")
    val conversationId: Long,

    @ColumnInfo(name = "role")
    val role: String,

    @ColumnInfo(name = "content")
    val content: String,

    @ColumnInfo(name = "timestamp")
    val timestamp: Long,

    @ColumnInfo(name = "model_id")
    val modelId: String?,

    @ColumnInfo(name = "metadata")
    val metadata: String?, // JSON 字符串

    @ColumnInfo(name = "token_count")
    val tokenCount: Int?
)

/**
 * 助手实体
 */
@Entity(tableName = "assistants")
data class AssistantEntity(
    @PrimaryKey
    val id: String,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "description")
    val description: String,

    @ColumnInfo(name = "system_prompt")
    val systemPrompt: String,

    @ColumnInfo(name = "model_provider")
    val modelProvider: String?,

    @ColumnInfo(name = "model_id")
    val modelId: String?,

    @ColumnInfo(name = "temperature")
    val temperature: Float,

    @ColumnInfo(name = "top_p")
    val topP: Float,

    @ColumnInfo(name = "max_tokens")
    val maxTokens: Int?,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,

    @ColumnInfo(name = "is_default")
    val isDefault: Boolean,

    @ColumnInfo(name = "is_pinned")
    val isPinned: Boolean,

    @ColumnInfo(name = "enable_tools")
    val enableTools: Boolean,

    @ColumnInfo(name = "enable_search")
    val enableSearch: Boolean,

    @ColumnInfo(name = "config_json")
    val configJson: String? // 其他配置的 JSON
)

/**
 * 会话 DAO
 */
@Dao
interface ConversationDao {

    @Query("SELECT * FROM conversations WHERE is_archived = 0 ORDER BY is_pinned DESC, updated_at DESC")
    fun getAllActive(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE is_archived = 1 ORDER BY updated_at DESC")
    fun getAllArchived(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :id")
    suspend fun getById(id: Long): ConversationEntity?

    @Query("SELECT * FROM conversations WHERE id = :id")
    fun getByIdFlow(id: Long): Flow<ConversationEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(conversation: ConversationEntity): Long

    @Update
    suspend fun update(conversation: ConversationEntity)

    @Delete
    suspend fun delete(conversation: ConversationEntity)

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE conversations SET is_archived = 1 WHERE id = :id")
    suspend fun archive(id: Long)

    @Query("UPDATE conversations SET is_pinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)

    @Query("SELECT * FROM conversations WHERE title LIKE '%' || :query || '%' ORDER BY updated_at DESC")
    fun search(query: String): Flow<List<ConversationEntity>>

    @Query("SELECT COUNT(*) FROM conversations WHERE is_archived = 0")
    fun getActiveCount(): Flow<Int>
}

/**
 * 消息 DAO
 */
@Dao
interface MessageDao {

    @Query("SELECT * FROM messages WHERE conversation_id = :conversationId ORDER BY timestamp ASC")
    fun getByConversationId(conversationId: Long): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE id = :id")
    suspend fun getById(id: String): MessageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: MessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(messages: List<MessageEntity>)

    @Update
    suspend fun update(message: MessageEntity)

    @Delete
    suspend fun delete(message: MessageEntity)

    @Query("DELETE FROM messages WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM messages WHERE conversation_id = :conversationId")
    suspend fun deleteByConversationId(conversationId: Long)

    @Query("SELECT COUNT(*) FROM messages WHERE conversation_id = :conversationId")
    suspend fun getCountByConversationId(conversationId: Long): Int

    @Query("SELECT SUM(token_count) FROM messages WHERE conversation_id = :conversationId")
    suspend fun getTotalTokens(conversationId: Long): Int?
}

/**
 * 助手 DAO
 */
@Dao
interface AssistantDao {

    @Query("SELECT * FROM assistants ORDER BY is_pinned DESC, is_default DESC, updated_at DESC")
    fun getAll(): Flow<List<AssistantEntity>>

    @Query("SELECT * FROM assistants WHERE id = :id")
    suspend fun getById(id: String): AssistantEntity?

    @Query("SELECT * FROM assistants WHERE is_default = 1 LIMIT 1")
    suspend fun getDefault(): AssistantEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(assistant: AssistantEntity)

    @Update
    suspend fun update(assistant: AssistantEntity)

    @Delete
    suspend fun delete(assistant: AssistantEntity)

    @Query("DELETE FROM assistants WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE assistants SET is_default = 0")
    suspend fun clearAllDefaults()

    @Query("UPDATE assistants SET is_default = 1 WHERE id = :id")
    suspend fun setAsDefault(id: String)
}

/**
 * 数据库
 */
@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
        AssistantEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun assistantDao(): AssistantDao

    companion object {
        const val DATABASE_NAME = "jemmy_database"
    }
}
