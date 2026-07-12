package com.alloy.chat.domain.model

/**
 * 助手配置
 */
data class Assistant(
    val id: String,
    val name: String,
    val description: String = "",
    val systemPrompt: String = "",
    val modelProvider: String? = null,
    val modelId: String? = null,
    val temperature: Float = 0.7f,
    val topP: Float = 0.95f,
    val maxTokens: Int? = null,
    val avatar: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDefault: Boolean = false,
    val isPinned: Boolean = false,
    val tags: List<String> = emptyList(),

    // 高级配置
    val contextSize: Int? = null,
    val enableTools: Boolean = true,
    val enableSearch: Boolean = false,
    val enableMemory: Boolean = false,
    val customHeaders: Map<String, String> = emptyMap(),

    // 提示词增强
    val prefixPrompt: String? = null,
    val suffixPrompt: String? = null,
    val exampleConversations: List<ExampleMessage> = emptyList(),

    // 输出控制
    val outputRegexTransforms: List<RegexTransform> = emptyList(),
    val enableThinkTag: Boolean = false,
    val enableLatex: Boolean = true
)

/**
 * 示例对话
 */
data class ExampleMessage(
    val role: String, // user / assistant
    val content: String
)

/**
 * 正则转换
 */
data class RegexTransform(
    val pattern: String,
    val replacement: String,
    val enabled: Boolean = true
)

/**
 * 助手仓库
 */
interface AssistantRepository {
    suspend fun getAllAssistants(): List<Assistant>
    suspend fun getAssistant(id: String): Assistant?
    suspend fun createAssistant(assistant: Assistant): String
    suspend fun updateAssistant(assistant: Assistant)
    suspend fun deleteAssistant(id: String)
    suspend fun getDefaultAssistant(): Assistant?
    suspend fun setDefaultAssistant(id: String)
}

/**
 * 内存实现
 */
class AssistantRepositoryImpl : AssistantRepository {

    private val assistants = mutableMapOf<String, Assistant>()
    private var defaultAssistantId: String? = null

    init {
        // 创建默认助手
        val defaultAssistant = Assistant(
            id = "default",
            name = "默认助手",
            description = "通用对话助手",
            systemPrompt = "你是一个有帮助的AI助手。",
            isDefault = true
        )
        assistants[defaultAssistant.id] = defaultAssistant
        defaultAssistantId = defaultAssistant.id
    }

    override suspend fun getAllAssistants(): List<Assistant> {
        return assistants.values.sortedWith(
            compareByDescending<Assistant> { it.isPinned }
                .thenByDescending { it.isDefault }
                .thenByDescending { it.updatedAt }
        )
    }

    override suspend fun getAssistant(id: String): Assistant? {
        return assistants[id]
    }

    override suspend fun createAssistant(assistant: Assistant): String {
        assistants[assistant.id] = assistant
        return assistant.id
    }

    override suspend fun updateAssistant(assistant: Assistant) {
        assistants[assistant.id] = assistant.copy(updatedAt = System.currentTimeMillis())
    }

    override suspend fun deleteAssistant(id: String) {
        if (id != "default") { // 不允许删除默认助手
            assistants.remove(id)
            if (defaultAssistantId == id) {
                defaultAssistantId = "default"
            }
        }
    }

    override suspend fun getDefaultAssistant(): Assistant? {
        return defaultAssistantId?.let { assistants[it] }
    }

    override suspend fun setDefaultAssistant(id: String) {
        assistants[id]?.let {
            // 清除旧默认
            assistants.values.forEach { assistant ->
                if (assistant.isDefault) {
                    assistants[assistant.id] = assistant.copy(isDefault = false)
                }
            }
            // 设置新默认
            assistants[id] = it.copy(isDefault = true)
            defaultAssistantId = id
        }
    }
}
