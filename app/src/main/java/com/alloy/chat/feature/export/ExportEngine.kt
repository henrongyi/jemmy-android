package com.alloy.chat.feature.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.alloy.chat.core.database.dao.ConversationDao
import com.alloy.chat.core.database.dao.MessageDao
import com.alloy.chat.core.database.entity.ConversationEntity
import com.alloy.chat.core.database.entity.MessageEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExportEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val conversationDao: ConversationDao,
    private val messageDao: MessageDao
) {
    enum class Format { MARKDOWN, JSON, TEXT }

    private val json = Json { prettyPrint = true }

    data class ExportResult(val uri: Uri, val format: Format)

    suspend fun export(conversationId: Long, format: Format): Result<ExportResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val conv = conversationDao.getById(conversationId)
                    ?: throw IllegalStateException("Conversation not found")
                val messages = messageDao.getByConversationOnce(conversationId)

                when (format) {
                    Format.MARKDOWN -> exportMarkdown(conv, messages)
                    Format.JSON -> exportJson(conv, messages)
                    Format.TEXT -> exportText(conv, messages)
                }
            }
        }

    fun shareFile(uri: Uri) {
        val shareUri = if (uri.scheme == "file") {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(uri.path!!))
        } else uri

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "*/*"
            putExtra(Intent.EXTRA_STREAM, shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "分享对话"))
    }

    private fun exportMarkdown(conv: ConversationEntity, messages: List<MessageEntity>): ExportResult {
        val content = buildString {
            appendLine("# ${conv.title.ifBlank { "对话" }}")
            appendLine()
            appendLine("> 模型: ${conv.modelProvider ?: "N/A"} / ${conv.modelId ?: "N/A"}")
            appendLine("> 时间: ${formatDate(conv.createdAt)}")
            if (conv.systemPrompt.isNotBlank()) {
                appendLine("> System Prompt: ${conv.systemPrompt}")
            }
            appendLine()
            appendLine("---")
            appendLine()
            messages.forEach { msg ->
                val role = when (msg.role) {
                    "USER" -> "**你**"
                    "ASSISTANT" -> "**AI** (${msg.modelProvider ?: ""}/${msg.modelId ?: ""})"
                    else -> "**系统**"
                }
                appendLine("$role")
                appendLine(msg.content)
                appendLine()
            }
        }
        return writeFile(content, conv.title, "md", Format.MARKDOWN)
    }

    private fun exportJson(conv: ConversationEntity, messages: List<MessageEntity>): ExportResult {
        val data = ExportData(
            conversation = SerializableConversation(
                title = conv.title, modelProvider = conv.modelProvider,
                modelId = conv.modelId, systemPrompt = conv.systemPrompt,
                createdAt = conv.createdAt
            ),
            messages = messages.map { msg ->
                SerializableMessage(
                    role = msg.role, content = msg.content,
                    modelProvider = msg.modelProvider, modelId = msg.modelId,
                    tokenCount = msg.tokenCount, createdAt = msg.createdAt
                )
            },
            exportedAt = System.currentTimeMillis()
        )
        val jsonStr = json.encodeToString(data)
        return writeFile(jsonStr, conv.title, "json", Format.JSON)
    }

    private fun exportText(conv: ConversationEntity, messages: List<MessageEntity>): ExportResult {
        val content = buildString {
            appendLine(conv.title.ifBlank { "对话" })
            appendLine("=".repeat(40))
            messages.forEach { msg ->
                val role = when (msg.role) { "USER" -> "你" else -> msg.modelId ?: "AI" }
                appendLine("$role:")
                appendLine(msg.content)
                appendLine("-".repeat(20))
            }
        }
        return writeFile(content, conv.title, "txt", Format.TEXT)
    }

    private fun writeFile(content: String, title: String, ext: String, format: Format): ExportResult {
        val safeName = title.take(50).replace(Regex("[^a-zA-Z0-9\\u4e00-\\u9fa5_\\-]"), "_")
            .ifBlank { "conversation" }
        val file = File(context.cacheDir, "${safeName}_${System.currentTimeMillis()}.$ext")
        file.writeText(content)
        return ExportResult(Uri.fromFile(file), format)
    }

    private fun formatDate(ts: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(ts))
}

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
    val messages: List<SerializableMessage>,
    val exportedAt: Long
)
