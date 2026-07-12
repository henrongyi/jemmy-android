package com.alloy.chat.domain.model

data class Message(
    val id: Long = 0,
    val conversationId: Long,
    val role: MessageRole,
    val content: String,
    val reasoning: String = "",
    val modelProvider: String? = null,
    val modelId: String? = null,
    val isStreaming: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val attachments: List<String> = emptyList(),
    val parts: List<MessagePart> = emptyList(),
    val metadata: Map<String, Any> = emptyMap()
)

enum class MessageRole { USER, ASSISTANT, SYSTEM;
    companion object {
        fun fromString(s: String) = when (s.lowercase()) {
            "user" -> USER; "assistant" -> ASSISTANT; else -> SYSTEM
        }
    }
}
