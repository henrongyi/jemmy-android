package com.alloy.chat.service

import com.alloy.chat.core.tools.ToolCallManager
import com.alloy.chat.core.transformers.TransformerManager
import com.alloy.chat.domain.model.Assistant
import com.alloy.chat.domain.model.Conversation
import com.alloy.chat.domain.model.Message
import com.alloy.chat.domain.model.MessageRole
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * 聊天服务 - 中央消息流管理
 */
class ChatService {

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    // 会话管理
    private val sessions = ConcurrentHashMap<Long, ConversationSession>()

    // 工具和转换器
    private val toolManager = ToolCallManager()
    private val transformerManager = TransformerManager.createDefault()

    /**
     * 创建或获取会话
     */
    fun getOrCreateSession(
        conversationId: Long,
        assistant: Assistant? = null
    ): ConversationSession {
        return sessions.getOrPut(conversationId) {
            ConversationSession(
                conversationId = conversationId,
                assistant = assistant,
                toolManager = toolManager,
                transformerManager = transformerManager,
                scope = scope
            )
        }
    }

    /**
     * 关闭会话
     */
    fun closeSession(conversationId: Long) {
        sessions.remove(conversationId)?.close()
    }

    /**
     * 关闭所有会话
     */
    fun closeAllSessions() {
        sessions.values.forEach { it.close() }
        sessions.clear()
    }

    /**
     * 获取活跃会话数
     */
    fun getActiveSessionCount(): Int = sessions.size
}

/**
 * 会话状态
 */
sealed class SessionState {
    object Idle : SessionState()
    object Generating : SessionState()
    data class Error(val message: String) : SessionState()
    object ToolCalling : SessionState()
}

/**
 * 生成事件
 */
sealed class GenerationEvent {
    data class Started(val messageId: Long) : GenerationEvent()
    data class TextDelta(val delta: String) : GenerationEvent()
    data class ThinkingDelta(val delta: String) : GenerationEvent()
    data class ToolCall(val toolName: String, val arguments: String) : GenerationEvent()
    data class ToolResult(val toolName: String, val result: String) : GenerationEvent()
    data class Completed(val message: Message) : GenerationEvent()
    data class Error(val error: Throwable) : GenerationEvent()
}

/**
 * 对话会话
 */
class ConversationSession(
    val conversationId: Long,
    val assistant: Assistant?,
    private val toolManager: ToolCallManager,
    private val transformerManager: TransformerManager,
    private val scope: CoroutineScope
) {

    // 状态流
    private val _state = MutableStateFlow<SessionState>(SessionState.Idle)
    val state: StateFlow<SessionState> = _state.asStateFlow()

    // 事件通道
    private val _events = Channel<GenerationEvent>(Channel.BUFFERED)
    val events: Flow<GenerationEvent> = _events.receiveAsFlow()

    // 消息历史
    private val messages = mutableListOf<Message>()

    // 当前生成任务
    private var currentJob: kotlinx.coroutines.Job? = null

    /**
     * 发送消息并生成回复
     */
    fun sendMessage(content: String, onComplete: (Message) -> Unit = {}) {
        if (_state.value == SessionState.Generating) {
            return // 已经在生成中
        }

        currentJob = scope.launch {
            try {
                _state.value = SessionState.Generating

                // 创建用户消息
                val userMessage = Message(
                    id = generateMessageId(),
                    conversationId = conversationId,
                    role = MessageRole.USER,
                    content = content,
                    createdAt = System.currentTimeMillis()
                )

                // 应用输入转换器
                val transformedMessage = transformerManager.transformInput(userMessage)
                messages.add(transformedMessage)

                // 发送开始事件
                _events.send(GenerationEvent.Started(transformedMessage.id))

                // 模拟 AI 生成（这里应该调用实际的 AI API）
                val assistantMessage = generateResponse(transformedMessage)

                // 应用输出转换器
                val transformedResponse = transformerManager.transformOutput(assistantMessage)
                messages.add(transformedResponse)

                // 发送完成事件
                _events.send(GenerationEvent.Completed(transformedResponse))
                _state.value = SessionState.Idle

                onComplete(transformedResponse)

            } catch (e: Exception) {
                _state.value = SessionState.Error(e.message ?: "Unknown error")
                _events.send(GenerationEvent.Error(e))
            }
        }
    }

    /**
     * 流式发送消息
     */
    fun sendMessageStreaming(content: String): Flow<String> = flow {
        _state.value = SessionState.Generating

        // 创建用户消息
        val userMessage = Message(
            id = generateMessageId(),
            conversationId = conversationId,
            role = MessageRole.USER,
            content = content,
            createdAt = System.currentTimeMillis()
        )

        val transformedMessage = transformerManager.transformInput(userMessage)
        messages.add(transformedMessage)

        _events.send(GenerationEvent.Started(transformedMessage.id))

        // 模拟流式生成
        val response = "这是一个模拟的流式回复。实际应用中，这里会调用真实的 AI API。"
        val words = response.split("")

        for (word in words) {
            emit(word)
            _events.send(GenerationEvent.TextDelta(word))
            kotlinx.coroutines.delay(50) // 模拟延迟
        }

        _state.value = SessionState.Idle
    }

    /**
     * 停止生成
     */
    fun stopGeneration() {
        currentJob?.cancel()
        _state.value = SessionState.Idle
    }

    /**
     * 重新生成
     */
    fun regenerate(onComplete: (Message) -> Unit = {}) {
        // 移除最后一条助手消息
        val lastAssistantIndex = messages.indexOfLast { it.role == MessageRole.ASSISTANT }
        if (lastAssistantIndex != -1) {
            messages.removeAt(lastAssistantIndex)
        }

        // 获取最后一条用户消息
        val lastUserMessage = messages.lastOrNull { it.role == MessageRole.USER }
        if (lastUserMessage != null) {
            sendMessage(lastUserMessage.content, onComplete)
        }
    }

    /**
     * 获取消息历史
     */
    fun getMessages(): List<Message> = messages.toList()

    /**
     * 清空历史
     */
    fun clearHistory() {
        messages.clear()
    }

    /**
     * 关闭会话
     */
    fun close() {
        currentJob?.cancel()
        _events.close()
    }

    // 辅助方法

    private fun generateMessageId(): Long {
        return System.currentTimeMillis()
    }

    private suspend fun generateResponse(userMessage: Message): Message {
        // 这里应该调用实际的 AI API
        // 现在只是一个模拟实现

        // 模拟延迟
        kotlinx.coroutines.delay(1000)

        // 检查是否需要调用工具
        if (userMessage.content.contains("计算") || userMessage.content.contains("时间")) {
            _state.value = SessionState.ToolCalling
            // 这里应该解析工具调用并执行
        }

        return Message(
            id = generateMessageId(),
            conversationId = conversationId,
            role = MessageRole.ASSISTANT,
            content = "这是对「${userMessage.content}」的回复。",
            createdAt = System.currentTimeMillis(),
            modelId = assistant?.modelId
        )
    }
}

/**
 * 消息管理器
 */
class MessageManager {

    private val messages = ConcurrentHashMap<Long, MutableList<Message>>()

    /**
     * 添加消息
     */
    fun addMessage(conversationId: Long, message: Message) {
        messages.getOrPut(conversationId) { mutableListOf() }.add(message)
    }

    /**
     * 获取消息列表
     */
    fun getMessages(conversationId: Long): List<Message> {
        return messages[conversationId]?.toList() ?: emptyList()
    }

    /**
     * 更新消息
     */
    fun updateMessage(conversationId: Long, messageId: Long, updater: (Message) -> Message) {
        messages[conversationId]?.let { list ->
            val index = list.indexOfFirst { it.id == messageId }
            if (index >= 0) {
                list[index] = updater(list[index])
            }
        }
    }

    /**
     * 删除消息
     */
    fun deleteMessage(conversationId: Long, messageId: Long) {
        messages[conversationId]?.removeIf { it.id == messageId }
    }

    /**
     * 清空会话消息
     */
    fun clearConversation(conversationId: Long) {
        messages.remove(conversationId)
    }

    /**
     * 获取消息数量
     */
    fun getMessageCount(conversationId: Long): Int {
        return messages[conversationId]?.size ?: 0
    }
}
