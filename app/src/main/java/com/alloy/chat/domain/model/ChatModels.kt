package com.alloy.chat.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class ChatMessage(
    val role: String,
    val content: String,
    val attachments: List<String> = emptyList()
)

@Serializable
data class ChatRequest(
    val model: String,
    val messages: List<ChatMessage>,
    val stream: Boolean = false,
    val temperature: Float = 0.7f,
    val top_p: Float = 1.0f,
    val max_tokens: Int = 4096,
    val system: String? = null,
    val include_reasoning: Boolean? = null
)

@Serializable
data class ChatResponse(
    val id: String? = "",
    val model: String? = "",
    val choices: List<Choice> = emptyList()
) {
    @Serializable
    data class Choice(val index: Int = 0, val message: ChatMessage? = null,
                       val finish_reason: String? = null)
}

@Serializable
data class ModelEntry(
    val id: String,
    val `object`: String = "model",
    val owned_by: String? = null
)

@Serializable
data class ModelsResponse(val `data`: List<ModelEntry> = emptyList())

// SSE 流式块 — 兼容 OpenAI / Anthropic / Gemini 三种格式
@Serializable
data class StreamChunk(
    val id: String? = null, val model: String? = null,
    val choices: List<StreamChoice>? = null,
    // Anthropic
    val type: String? = null, val delta: StreamDelta? = null,
    val content_block: ContentBlock? = null,
    // Gemini
    val candidates: List<GeminiCandidate>? = null
)

@Serializable
data class StreamChoice(val index: Int = 0, val delta: StreamDelta? = null,
                         val finish_reason: String? = null)

@Serializable
data class StreamDelta(
    val role: String? = null,
    val content: String? = null,
    val reasoning_content: String? = null,
    val reasoning: String? = null,
    val text: String? = null,
    val stop_reason: String? = null
)

@Serializable
data class ContentBlock(val type: String? = null, val text: String? = null)

@Serializable
data class GeminiCandidate(val content: GeminiContent? = null)

@Serializable
data class GeminiContent(val parts: List<GeminiPart>? = null)

@Serializable
data class GeminiPart(val text: String? = null)

// 统一的流式提取结果
data class StreamContent(
    val text: String = "",
    val isComplete: Boolean = false,
    val finishReason: String? = null
)
