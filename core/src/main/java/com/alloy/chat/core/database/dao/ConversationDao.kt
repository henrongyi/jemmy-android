package com.alloy.chat.core.database.dao

import androidx.room.*
import com.alloy.chat.core.database.entity.ConversationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {
    @Query("""
        SELECT * FROM conversations
        WHERE is_archived = 0
          AND EXISTS (
              SELECT 1 FROM messages m
              WHERE m.conversation_id = conversations.id
          )
        ORDER BY is_pinned DESC, sort_order ASC, updated_at DESC
    """)
    fun getAllActive(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE is_archived = 1 ORDER BY updated_at DESC")
    fun getArchived(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :id")
    suspend fun getById(id: Long): ConversationEntity?

    @Query("""
        SELECT * FROM conversations 
        WHERE is_archived = 0
          AND EXISTS (
                SELECT 1 FROM messages m0
                WHERE m0.conversation_id = conversations.id
          )
          AND (
            title LIKE '%' || :query || '%'
            OR EXISTS (
                SELECT 1 FROM messages m
                WHERE m.conversation_id = conversations.id
                  AND m.content LIKE '%' || :query || '%'
            )
          )
        ORDER BY is_pinned DESC, sort_order ASC, updated_at DESC
    """)
    fun search(query: String): Flow<List<ConversationEntity>>

    @Insert
    suspend fun insert(conversation: ConversationEntity): Long

    @Update
    suspend fun update(conversation: ConversationEntity)

    @Query("UPDATE conversations SET updated_at = :timestamp WHERE id = :id")
    suspend fun updateTimestamp(id: Long, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE conversations SET title = :title WHERE id = :id")
    suspend fun updateTitle(id: Long, title: String)

    @Query("UPDATE conversations SET model_provider = :provider, model_id = :modelId WHERE id = :id")
    suspend fun updateModel(id: Long, provider: String, modelId: String)

    @Query("UPDATE conversations SET folder_name = :folderName WHERE id = :id")
    suspend fun updateFolder(id: Long, folderName: String)

    @Query("UPDATE conversations SET sort_order = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: Long, sortOrder: Long)

    @Query("UPDATE conversations SET is_pinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)

    @Query("UPDATE conversations SET is_archived = 1 WHERE id = :id")
    suspend fun archive(id: Long)

    @Query("DELETE FROM conversations WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun delete(id: Long)
}
