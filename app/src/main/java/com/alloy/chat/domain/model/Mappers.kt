package com.alloy.chat.domain.model

import com.alloy.chat.core.database.entity.ConversationEntity
import com.alloy.chat.core.database.entity.MessageEntity

fun ConversationEntity.toDomain() = Conversation(
    id = id, title = title, createdAt = createdAt, updatedAt = updatedAt,
    modelProvider = modelProvider, modelId = modelId,
    systemPrompt = systemPrompt, isArchived = isArchived,
    folderName = folderName, sortOrder = sortOrder
)

fun Conversation.toEntity() = ConversationEntity(
    id = id, title = title, createdAt = createdAt, updatedAt = updatedAt,
    modelProvider = modelProvider, modelId = modelId,
    systemPrompt = systemPrompt, isArchived = isArchived,
    folderName = folderName, sortOrder = sortOrder
)

fun MessageEntity.toDomain() = Message(
    id = id, conversationId = conversationId,
    role = MessageRole.fromString(role), content = content, reasoning = reasoning,
    modelProvider = modelProvider, modelId = modelId,
    isStreaming = isStreaming, createdAt = createdAt,
    attachments = attachments
)

fun Message.toEntity() = MessageEntity(
    id = id, conversationId = conversationId,
    role = role.name, content = content, reasoning = reasoning,
    modelProvider = modelProvider, modelId = modelId,
    isStreaming = isStreaming, createdAt = createdAt,
    attachments = attachments
)
