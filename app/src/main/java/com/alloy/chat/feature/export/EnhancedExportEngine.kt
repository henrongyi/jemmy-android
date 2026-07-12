package com.alloy.chat.feature.export

import com.alloy.chat.domain.model.Conversation
import com.alloy.chat.domain.model.Message
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import java.io.File

/**
 * 导出格式
 */
enum class ExportFormat {
    JSON,
    MARKDOWN,
    TXT,
    CHATGPT_JSON
}

/**
 * 导出数据结构
 */
@Serializable
data class EnhancedExportData(
    val version: String = "1.0",
    val exportTime: Long = System.currentTimeMillis(),
    val conversations: List<EnhancedExportConversation>
)

@Serializable
data class EnhancedExportConversation(
    val id: Long,
    val title: String,
    val createdAt: Long,
    val messages: List<EnhancedExportMessage>
)

@Serializable
data class EnhancedExportMessage(
    val role: String,
    val content: String,
    val createdAt: Long
)

/**
 * 增强的导出引擎
 */
class EnhancedExportEngine {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    /**
     * 导出对话到 JSON
     */
    suspend fun exportToJson(
        conversations: List<Pair<Conversation, List<Message>>>,
        file: File
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val exportData = EnhancedExportData(
                conversations = conversations.map { (conv, messages) ->
                    EnhancedExportConversation(
                        id = conv.id,
                        title = conv.title,
                        createdAt = conv.createdAt,
                        messages = messages.map { msg ->
                            EnhancedExportMessage(
                                role = msg.role.name.lowercase(),
                                content = msg.content,
                                createdAt = msg.createdAt
                            )
                        }
                    )
                }
            )

            file.writeText(json.encodeToString(exportData))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 导出对话到 Markdown
     */
    suspend fun exportToMarkdown(
        conversations: List<Pair<Conversation, List<Message>>>,
        file: File
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val markdown = buildString {
                appendLine("# 对话导出")
                appendLine()
                appendLine("导出时间: ${formatTimestamp(System.currentTimeMillis())}")
                appendLine("对话数量: ${conversations.size}")
                appendLine()
                appendLine("---")
                appendLine()

                conversations.forEach { (conv, messages) ->
                    appendLine("## ${conv.title}")
                    appendLine()
                    appendLine("创建时间: ${formatTimestamp(conv.createdAt)}")
                    appendLine("消息数量: ${messages.size}")
                    appendLine()

                    messages.forEach { msg ->
                        val role = when (msg.role.name.lowercase()) {
                            "user" -> "👤 用户"
                            "assistant" -> "🤖 助手"
                            "system" -> "⚙️ 系统"
                            else -> msg.role.name
                        }
                        appendLine("### $role")
                        appendLine()
                        appendLine(msg.content)
                        appendLine()
                        appendLine("*${formatTimestamp(msg.createdAt)}*")
                        appendLine()
                        appendLine("---")
                        appendLine()
                    }

                    appendLine()
                }
            }

            file.writeText(markdown)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 导出为 ChatGPT 格式
     */
    suspend fun exportToChatGptFormat(
        conversations: List<Pair<Conversation, List<Message>>>,
        file: File
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val chatGptData = conversations.map { (conv, messages) ->
                mapOf(
                    "title" to conv.title,
                    "create_time" to (conv.createdAt / 1000.0),
                    "mapping" to messages.mapIndexed { index, msg ->
                        "msg_$index" to mapOf(
                            "id" to "msg_$index",
                            "message" to mapOf(
                                "id" to "msg_$index",
                                "author" to mapOf("role" to msg.role.name.lowercase()),
                                "content" to mapOf(
                                    "content_type" to "text",
                                    "parts" to listOf(msg.content)
                                ),
                                "create_time" to (msg.createdAt / 1000.0)
                            )
                        )
                    }.toMap()
                )
            }

            file.writeText(json.encodeToString(chatGptData))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 导出为纯文本
     */
    suspend fun exportToTxt(
        conversations: List<Pair<Conversation, List<Message>>>,
        file: File
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val text = buildString {
                appendLine("=".repeat(60))
                appendLine("对话导出")
                appendLine("=".repeat(60))
                appendLine()
                appendLine("导出时间: ${formatTimestamp(System.currentTimeMillis())}")
                appendLine("对话数量: ${conversations.size}")
                appendLine()

                conversations.forEach { (conv, messages) ->
                    appendLine("=".repeat(60))
                    appendLine(conv.title)
                    appendLine("=".repeat(60))
                    appendLine("创建时间: ${formatTimestamp(conv.createdAt)}")
                    appendLine("消息数量: ${messages.size}")
                    appendLine()

                    messages.forEach { msg ->
                        val role = when (msg.role.name.lowercase()) {
                            "user" -> "[用户]"
                            "assistant" -> "[助手]"
                            "system" -> "[系统]"
                            else -> "[${msg.role.name}]"
                        }
                        appendLine("$role ${formatTimestamp(msg.createdAt)}")
                        appendLine(msg.content)
                        appendLine()
                        appendLine("-".repeat(60))
                        appendLine()
                    }

                    appendLine()
                }
            }

            file.writeText(text)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun formatTimestamp(timestamp: Long): String {
        val date = java.util.Date(timestamp)
        val format = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault())
        return format.format(date)
    }
}

/**
 * 增强的导入引擎
 */
class EnhancedImportEngine {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /**
     * 从 JSON 导入
     */
    suspend fun importFromJson(file: File): Result<EnhancedExportData> = withContext(Dispatchers.IO) {
        try {
            val content = file.readText()
            val data = json.decodeFromString<EnhancedExportData>(content)
            Result.success(data)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 从 ChatGPT JSON 导入
     */
    suspend fun importFromChatGptJson(file: File): Result<EnhancedExportData> = withContext(Dispatchers.IO) {
        try {
            val content = file.readText()
            // TODO: 解析 ChatGPT 格式
            // 这里需要根据 ChatGPT 的实际格式进行解析
            Result.failure(NotImplementedError("ChatGPT import not yet implemented"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 从 Markdown 导入（简化版）
     */
    suspend fun importFromMarkdown(file: File): Result<EnhancedExportData> = withContext(Dispatchers.IO) {
        try {
            val content = file.readText()
            // 简单的 Markdown 解析
            val conversations = mutableListOf<EnhancedExportConversation>()
            var currentTitle = "未命名对话"
            var currentMessages = mutableListOf<EnhancedExportMessage>()

            content.lines().forEach { line ->
                when {
                    line.startsWith("## ") -> {
                        if (currentMessages.isNotEmpty()) {
                            conversations.add(
                                EnhancedExportConversation(
                                    id = System.currentTimeMillis(),
                                    title = currentTitle,
                                    createdAt = System.currentTimeMillis(),
                                    messages = currentMessages.toList()
                                )
                            )
                            currentMessages.clear()
                        }
                        currentTitle = line.substring(3).trim()
                    }
                    // 更多解析逻辑...
                }
            }

            Result.success(EnhancedExportData(conversations = conversations))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
