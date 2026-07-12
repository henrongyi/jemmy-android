package com.alloy.chat.core.database.dao

import androidx.room.*
import com.alloy.chat.core.database.entity.MessageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE conversation_id = :conversationId ORDER BY created_at ASC")
    fun getByConversation(conversationId: Long): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE conversation_id = :conversationId ORDER BY created_at ASC")
    suspend fun getByConversationOnce(conversationId: Long): List<MessageEntity>

    @Insert
    suspend fun insert(message: MessageEntity): Long

    @Update
    suspend fun update(message: MessageEntity)

    @Query("UPDATE messages SET content = :content, reasoning = :reasoning, parts_json = :partsJson WHERE id = :id")
    suspend fun updateContent(id: Long, content: String, reasoning: String = "", partsJson: String = "")

    @Query("UPDATE messages SET is_streaming = 0 WHERE id = :id")
    suspend fun markStreamingDone(id: Long)

    @Query("UPDATE messages SET content = :content, reasoning = :reasoning, parts_json = :partsJson, is_streaming = 0 WHERE id = :id")
    suspend fun finalizeStreaming(id: Long, content: String, reasoning: String, partsJson: String)

    @Query("DELETE FROM messages WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COUNT(*) FROM messages WHERE conversation_id = :conversationId")
    suspend fun count(conversationId: Long): Int
}
