package com.alloy.chat.feature.export

import kotlinx.serialization.Serializable

@Serializable
data class SerializableConversation(
    val title: String = "",
    val modelProvider: String? = null,
    val modelId: String? = null,
    val systemPrompt: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class SerializableMessage(
    val role: String,
    val content: String,
    val modelProvider: String? = null,
    val modelId: String? = null,
    val tokenCount: Int? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class ExportData(
    val conversation: SerializableConversation,
    val conversations: List<SerializableConversation> = emptyList(), // 兼容字段
    val messages: List<SerializableMessage>,
    val exportedAt: Long
)
