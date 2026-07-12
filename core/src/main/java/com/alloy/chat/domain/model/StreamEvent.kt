package com.alloy.chat.domain.model

sealed class StreamEvent {
    data class Token(val text: String) : StreamEvent()
    data class Thought(val text: String) : StreamEvent()
    data class ToolCall(val call: ChatToolCall) : StreamEvent()
    data class Done(val finishReason: String? = null) : StreamEvent()
    data class Error(val message: String, val code: Int? = null) : StreamEvent()
}
