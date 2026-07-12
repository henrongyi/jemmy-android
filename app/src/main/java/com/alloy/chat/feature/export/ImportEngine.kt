package com.alloy.chat.feature.export

import android.content.Context
import android.net.Uri
import com.alloy.chat.core.database.dao.ConversationDao
import com.alloy.chat.core.database.dao.MessageDao
import com.alloy.chat.core.database.entity.ConversationEntity
import com.alloy.chat.core.database.entity.MessageEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.InputStreamReader
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ImportEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val conversationDao: ConversationDao,
    private val messageDao: MessageDao
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun importFromJson(uri: Uri): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val content = readUri(uri)
            val data = json.decodeFromString<ExportData>(content)

            val newConv = ConversationEntity(
                title = data.conversation.title + " (导入)",
                modelProvider = data.conversation.modelProvider ?: "",
                modelId = data.conversation.modelId ?: "",
                systemPrompt = data.conversation.systemPrompt,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            val convId = conversationDao.insert(newConv)

            data.messages.forEach { msg ->
                messageDao.insert(
                    MessageEntity(
                        conversationId = convId,
                        role = msg.role,
                        content = msg.content,
                        modelProvider = msg.modelProvider,
                        modelId = msg.modelId,
                        tokenCount = msg.tokenCount,
                        createdAt = msg.createdAt
                    )
                )
            }
            convId
        }
    }

    suspend fun importFromMarkdown(uri: Uri): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val content = readUri(uri)
            val lines = content.lines()
            var title = "导入的对话"
            var currentRole = "USER"
            val messages = mutableListOf<MessageEntity>()
            val contentBuf = StringBuilder()

            fun commitMessage() {
                val text = contentBuf.toString().trimEnd()
                if (text.isNotBlank()) {
                    messages.add(MessageEntity(
                        conversationId = 0, role = currentRole, content = text,
                        createdAt = System.currentTimeMillis()
                    ))
                }
                contentBuf.clear()
            }

            for (line in lines) {
                when {
                    line.startsWith("# ") -> {
                        if (contentBuf.isNotEmpty()) commitMessage()
                        title = line.removePrefix("# ").trim()
                    }
                    line.startsWith("**你**") -> {
                        if (contentBuf.isNotEmpty()) commitMessage()
                        currentRole = "USER"
                    }
                    line.startsWith("**AI**") -> {
                        if (contentBuf.isNotEmpty()) commitMessage()
                        currentRole = "ASSISTANT"
                    }
                    line == "---" || line.startsWith(">") -> { /* skip metadata */ }
                    else -> {
                        if (line.isNotBlank() || contentBuf.isNotEmpty()) {
                            contentBuf.appendLine(line)
                        }
                    }
                }
            }
            if (contentBuf.isNotEmpty()) commitMessage()

            if (messages.isEmpty()) throw IllegalStateException("No messages found in file")

            val newConv = ConversationEntity(
                title = title,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            val convId = conversationDao.insert(newConv)
            messages.forEach { messageDao.insert(it.copy(conversationId = convId)) }
            convId
        }
    }

    suspend fun importFromText(uri: Uri): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val content = readUri(uri)
            val lines = content.lines()
            var title = "导入的对话"
            var currentRole = "USER"
            val messages = mutableListOf<MessageEntity>()
            val contentBuf = StringBuilder()

            fun commitMessage() {
                val text = contentBuf.toString().trimEnd()
                if (text.isNotBlank()) {
                    messages.add(MessageEntity(
                        conversationId = 0, role = currentRole, content = text,
                        createdAt = System.currentTimeMillis()
                    ))
                }
                contentBuf.clear()
            }

            for (line in lines) {
                when {
                    line == "=".repeat(40) || line.startsWith("=".repeat(40)) -> { /* title separator */ }
                    line == "-".repeat(20) || line.startsWith("-".repeat(20)) -> {
                        if (contentBuf.isNotEmpty()) commitMessage()
                    }
                    line.endsWith(":") && !line.startsWith(" ") -> {
                        if (contentBuf.isNotEmpty()) commitMessage()
                        currentRole = if (line.trimEnd(':') == "你") "USER" else "ASSISTANT"
                    }
                    else -> contentBuf.appendLine(line)
                }
            }
            if (contentBuf.isNotEmpty()) commitMessage()

            val newConv = ConversationEntity(
                title = title,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            val convId = conversationDao.insert(newConv)
            messages.forEach { messageDao.insert(it.copy(conversationId = convId)) }
            convId
        }
    }

    private fun readUri(uri: Uri): String {
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BufferedReader(InputStreamReader(stream)).readText()
        } ?: throw IllegalStateException("Cannot read file")
    }
}
