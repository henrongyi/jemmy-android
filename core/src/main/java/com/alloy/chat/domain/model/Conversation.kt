package com.alloy.chat.domain.model

data class Conversation(
    val id: Long = 0,
    val title: String = "新对话",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val modelProvider: String? = null,
    val modelId: String? = null,
    val systemPrompt: String = "",
    val isArchived: Boolean = false,
    val folderName: String = "",
    val sortOrder: Long = 0L,
    val isPinned: Boolean = false
)
