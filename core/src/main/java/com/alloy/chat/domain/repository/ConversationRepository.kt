package com.alloy.chat.domain.repository

import com.alloy.chat.domain.model.Conversation
import com.alloy.chat.domain.model.Message
import com.alloy.chat.domain.model.MessagePart
import kotlinx.coroutines.flow.Flow

interface ConversationRepository {
    fun getAllConversations(): Flow<List<Conversation>>
    fun searchConversations(query: String): Flow<List<Conversation>>
    suspend fun getById(id: Long): Conversation?
    suspend fun create(conversation: Conversation): Long
    suspend fun update(conversation: Conversation)
    suspend fun updateTimestamp(id: Long)
    suspend fun updateTitle(id: Long, title: String)
    suspend fun updateModel(id: Long, provider: String, modelId: String)
    suspend fun updateFolder(id: Long, folderName: String)
    suspend fun updateSortOrder(id: Long, sortOrder: Long)
    suspend fun setPinned(id: Long, pinned: Boolean)
    suspend fun archive(id: Long)
    suspend fun delete(id: Long)
    suspend fun deleteByIds(ids: List<Long>)

    fun getMessages(conversationId: Long): Flow<List<Message>>
    suspend fun getMessagesOnce(conversationId: Long): List<Message>
    suspend fun insertMessage(message: Message): Long
    suspend fun updateMessage(message: Message)
    suspend fun updateMessageContent(
        id: Long,
        content: String,
        reasoning: String = "",
        parts: List<MessagePart> = emptyList()
    )
    suspend fun markStreamingDone(id: Long)
    suspend fun finalizeStreaming(
        id: Long,
        content: String,
        reasoning: String = "",
        parts: List<MessagePart> = emptyList()
    )
    suspend fun deleteMessage(id: Long)
}
