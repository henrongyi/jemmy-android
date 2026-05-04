package com.alloy.chat.data.repository

import com.alloy.chat.core.database.dao.ConversationDao
import com.alloy.chat.core.database.dao.MessageDao
import com.alloy.chat.domain.model.Conversation
import com.alloy.chat.domain.model.Message
import com.alloy.chat.domain.model.toDomain
import com.alloy.chat.domain.model.toEntity
import com.alloy.chat.domain.repository.ConversationRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ConversationRepositoryImpl @Inject constructor(
    private val conversationDao: ConversationDao,
    private val messageDao: MessageDao
) : ConversationRepository {

    override fun getAllConversations(): Flow<List<Conversation>> =
        conversationDao.getAllActive().map { list -> list.map { it.toDomain() } }

    override fun searchConversations(query: String): Flow<List<Conversation>> =
        conversationDao.search(query).map { list -> list.map { it.toDomain() } }

    override suspend fun getById(id: Long): Conversation? =
        conversationDao.getById(id)?.toDomain()

    override suspend fun create(conversation: Conversation): Long =
        conversationDao.insert(conversation.toEntity())

    override suspend fun update(conversation: Conversation) {
        conversationDao.update(conversation.toEntity())
    }

    override suspend fun updateTimestamp(id: Long) {
        conversationDao.updateTimestamp(id)
    }

    override suspend fun updateTitle(id: Long, title: String) {
        conversationDao.updateTitle(id, title)
    }

    override suspend fun updateModel(id: Long, provider: String, modelId: String) {
        conversationDao.updateModel(id, provider, modelId)
    }

    override suspend fun updateFolder(id: Long, folderName: String) {
        conversationDao.updateFolder(id, folderName)
    }

    override suspend fun updateSortOrder(id: Long, sortOrder: Long) {
        conversationDao.updateSortOrder(id, sortOrder)
    }

    override suspend fun archive(id: Long) = conversationDao.archive(id)

    override suspend fun delete(id: Long) = withContext(Dispatchers.IO) { conversationDao.delete(id) }

    override suspend fun deleteByIds(ids: List<Long>) = withContext(Dispatchers.IO) {
        conversationDao.deleteByIds(ids)
    }

    override fun getMessages(conversationId: Long): Flow<List<Message>> =
        messageDao.getByConversation(conversationId).map { list -> list.map { it.toDomain() } }

    override suspend fun getMessagesOnce(conversationId: Long): List<Message> =
        withContext(Dispatchers.IO) {
            messageDao.getByConversationOnce(conversationId).map { it.toDomain() }
        }

    override suspend fun insertMessage(message: Message): Long =
        withContext(Dispatchers.IO) { messageDao.insert(message.toEntity()) }

    override suspend fun updateMessageContent(id: Long, content: String, reasoning: String) =
        withContext(Dispatchers.IO) { messageDao.updateContent(id, content, reasoning) }

    override suspend fun markStreamingDone(id: Long) =
        withContext(Dispatchers.IO) { messageDao.markStreamingDone(id) }

    override suspend fun finalizeStreaming(id: Long, content: String, reasoning: String) =
        withContext(Dispatchers.IO) { messageDao.finalizeStreaming(id, content, reasoning) }

    override suspend fun deleteMessage(id: Long) =
        withContext(Dispatchers.IO) { messageDao.delete(id) }
}
