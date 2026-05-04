package com.alloy.chat.data.remote.provider

import com.alloy.chat.domain.model.ChatRequest
import com.alloy.chat.domain.model.ChatResponse
import com.alloy.chat.domain.model.ModelEntry
import com.alloy.chat.domain.model.StreamEvent
import kotlinx.coroutines.flow.Flow

interface LlmProvider {
    suspend fun fetchModels(apiKey: String, baseUrl: String): Result<List<ModelEntry>>
    suspend fun chat(request: ChatRequest, apiKey: String, baseUrl: String): Result<ChatResponse>
    fun chatStream(request: ChatRequest, apiKey: String, baseUrl: String): Flow<StreamEvent>
    suspend fun testConnection(apiKey: String, baseUrl: String): Result<Boolean>
}
