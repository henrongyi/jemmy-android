package com.alloy.chat.domain.repository

import com.alloy.chat.domain.model.ChatMessage
import com.alloy.chat.domain.model.ChatTool
import com.alloy.chat.domain.model.StreamEvent
import kotlinx.coroutines.flow.Flow

interface ChatRepository {
    fun chatStream(
        providerId: String, modelId: String, apiKey: String, baseUrl: String,
        messages: List<ChatMessage>, systemPrompt: String
    ): Flow<StreamEvent>

    fun chatStream(
        providerId: String,
        modelId: String,
        apiKey: String,
        baseUrl: String,
        messages: List<ChatMessage>,
        systemPrompt: String,
        tools: List<ChatTool>,
        reasoningEffort: String? = null
    ): Flow<StreamEvent> = chatStream(providerId, modelId, apiKey, baseUrl, messages, systemPrompt)
}
