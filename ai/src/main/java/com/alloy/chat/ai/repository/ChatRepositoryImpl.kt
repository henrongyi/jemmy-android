package com.alloy.chat.ai.repository

import com.alloy.chat.ai.providers.ProviderRegistry
import com.alloy.chat.domain.model.*
import com.alloy.chat.domain.repository.ChatRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChatRepositoryImpl @Inject constructor(
    private val providerRegistry: ProviderRegistry
) : ChatRepository {

    override fun chatStream(
        providerId: String, modelId: String, apiKey: String, baseUrl: String,
        messages: List<ChatMessage>, systemPrompt: String
    ): Flow<StreamEvent> = chatStream(
        providerId = providerId,
        modelId = modelId,
        apiKey = apiKey,
        baseUrl = baseUrl,
        messages = messages,
        systemPrompt = systemPrompt,
        tools = emptyList()
    )

    override fun chatStream(
        providerId: String,
        modelId: String,
        apiKey: String,
        baseUrl: String,
        messages: List<ChatMessage>,
        systemPrompt: String,
        tools: List<ChatTool>,
        reasoningEffort: String?
    ): Flow<StreamEvent> {
        val typedProvider = runCatching { ProviderId.valueOf(providerId) }.getOrNull()
        val usesNativeSystemField = typedProvider == ProviderId.ANTHROPIC ||
            typedProvider == ProviderId.CUSTOM_ANTHROPIC ||
            typedProvider == ProviderId.GEMINI
        val openAiMessages = if (systemPrompt.isNotBlank() && !usesNativeSystemField) {
            listOf(ChatMessage(role = "system", content = systemPrompt)) + messages
        } else {
            messages
        }

        val wantsReasoning = !reasoningEffort.isNullOrBlank()
        val openAiRequest = ChatRequest(
            model = modelId,
            messages = openAiMessages,
            stream = true,
            include_reasoning = if (wantsReasoning) shouldRequestReasoning(typedProvider) else null,
            reasoning_effort = reasoningEffort,
            system = if (usesNativeSystemField) systemPrompt.takeIf { it.isNotBlank() } else null,
            tools = if (usesNativeSystemField) emptyList() else tools
        )

        val primaryProvider = providerRegistry.getByString(providerId)
        val shouldAutoFallback = typedProvider !in setOf(
            ProviderId.ANTHROPIC,
            ProviderId.CUSTOM_ANTHROPIC,
            ProviderId.GEMINI
        )
        val anthropicRequest = ChatRequest(
            model = modelId,
            messages = messages.filterNot { it.role == "system" },
            stream = true,
            include_reasoning = null,
            reasoning_effort = reasoningEffort,
            system = systemPrompt.takeIf { it.isNotBlank() }
        )

        return flow {
            var emittedContent = false
            var terminalError: StreamEvent.Error? = null
            var terminalDone: StreamEvent.Done? = null

            primaryProvider.chatStream(openAiRequest, apiKey, baseUrl).collect { event ->
                when (event) {
                    is StreamEvent.Token, is StreamEvent.Thought, is StreamEvent.ToolCall -> {
                        emittedContent = true
                        emit(event)
                    }
                    is StreamEvent.Error -> {
                        terminalError = event
                    }
                    is StreamEvent.Done -> {
                        terminalDone = event
                    }
                }
            }

            if (shouldAutoFallback && !emittedContent && looksLikeAnthropicRelay(baseUrl, modelId)) {
                var fallbackEmitted = false
                providerRegistry.get(ProviderId.CUSTOM_ANTHROPIC)
                    .chatStream(anthropicRequest, apiKey, normalizeAnthropicBaseUrl(baseUrl))
                    .collect { event ->
                        if (event is StreamEvent.Token || event is StreamEvent.Thought || event is StreamEvent.ToolCall) fallbackEmitted = true
                        if (event is StreamEvent.Error && !fallbackEmitted) {
                            emit(StreamEvent.Error("OpenAI 兼容与 Anthropic 兼容都失败。OpenAI: ${terminalError?.message}; Anthropic: ${event.message}", event.code))
                        } else {
                            emit(event)
                        }
                    }
            } else if (emittedContent) {
                terminalError?.let { emit(it) } ?: emit(terminalDone ?: StreamEvent.Done())
            } else {
                terminalError?.let { emit(it) }
                    ?: emit(StreamEvent.Error("上游返回了空内容。已尝试 OpenAI 兼容端点；请检查该中转站需要 Chat Completions、Responses 还是 Anthropic Messages 协议。"))
            }
        }
    }

    private fun looksLikeAnthropicRelay(baseUrl: String, modelId: String): Boolean {
        val haystack = "$baseUrl $modelId".lowercase()
        return listOf("claude", "anthropic", "claudecode", "/messages").any { it in haystack }
    }

    private fun normalizeAnthropicBaseUrl(baseUrl: String): String {
        val trimmed = baseUrl.trimEnd('/')
        return when {
            trimmed.endsWith("/messages") -> trimmed.removeSuffix("/messages")
            trimmed.endsWith("/v1/chat/completions") -> trimmed.removeSuffix("/chat/completions")
            trimmed.endsWith("/chat/completions") -> trimmed.removeSuffix("/chat/completions")
            else -> trimmed
        }
    }

    private fun shouldRequestReasoning(provider: ProviderId?): Boolean? {
        return if (provider in setOf(ProviderId.ANTHROPIC, ProviderId.CUSTOM_ANTHROPIC, ProviderId.GEMINI)) {
            null
        } else {
            true
        }
    }
}
