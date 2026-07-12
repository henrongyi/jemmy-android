package com.alloy.chat.feature.chat

import com.alloy.chat.core.datastore.ReasoningEffort
import com.alloy.chat.domain.model.ChatMessage
import com.alloy.chat.domain.model.ChatTool
import com.alloy.chat.domain.model.ChatToolCall
import com.alloy.chat.domain.model.StreamEvent
import com.alloy.chat.domain.repository.ChatRepository
import kotlinx.coroutines.flow.collect

internal data class GenerationStreamConfig(
    val providerId: String,
    val modelId: String,
    val apiKey: String,
    val baseUrl: String,
    val reasoningEffort: ReasoningEffort,
    val isActive: () -> Boolean,
    val humanizeError: (String) -> String
)

internal data class GenerationStreamResult(
    val ok: Boolean,
    val toolCalls: List<ChatToolCall>,
    val error: String = ""
)

internal class GenerationStreamRunner(
    private val chatRepository: ChatRepository,
    private val config: GenerationStreamConfig
) {
    suspend fun streamInto(
        messagesToSend: List<ChatMessage>,
        prompt: String,
        session: ChatGenerationSession,
        tools: List<ChatTool> = emptyList(),
        resetVisibleContent: Boolean = false,
        onPersist: suspend () -> Unit,
        onError: suspend (String) -> Unit = {}
    ): GenerationStreamResult {
        if (resetVisibleContent) {
            session.resetVisibleContent()
            onPersist()
        }
        var ok = true
        var errorMessage = ""
        val toolCalls = mutableListOf<ChatToolCall>()
        chatRepository.chatStream(
            providerId = config.providerId,
            modelId = config.modelId,
            apiKey = config.apiKey,
            baseUrl = config.baseUrl,
            messages = messagesToSend,
            systemPrompt = prompt,
            tools = tools,
            reasoningEffort = config.reasoningEffort.toApiReasoningEffort()
        ).collect { event ->
            if (!config.isActive()) return@collect
            when (event) {
                is StreamEvent.Token -> {
                    session.appendToken(event.text)
                    onPersist()
                }
                is StreamEvent.Thought -> {
                    session.appendThought(event.text)
                    onPersist()
                }
                is StreamEvent.ToolCall -> {
                    toolCalls += event.call
                }
                is StreamEvent.Done -> Unit
                is StreamEvent.Error -> {
                    ok = false
                    errorMessage = config.humanizeError(event.message)
                    onError(errorMessage)
                }
            }
        }
        return GenerationStreamResult(
            ok = ok,
            toolCalls = toolCalls.distinctBy { it.id.ifBlank { "${it.index}:${it.function.name}" } },
            error = errorMessage
        )
    }
}

private fun ReasoningEffort.toApiReasoningEffort(): String? = when (this) {
    ReasoningEffort.AUTO -> null
    ReasoningEffort.OFF -> null
    ReasoningEffort.LOW -> "low"
    ReasoningEffort.MEDIUM -> "medium"
    ReasoningEffort.HIGH -> "high"
    ReasoningEffort.XHIGH -> "max"
}
