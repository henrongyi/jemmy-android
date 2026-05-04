package com.alloy.chat.data.remote.provider

import com.alloy.chat.domain.model.ProviderId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProviderRegistry @Inject constructor(
    private val openAiProvider: OpenAiCompatibleProvider,
    private val anthropicProvider: AnthropicProvider,
    private val geminiProvider: GeminiProvider
) {
    fun get(providerId: ProviderId): LlmProvider = when (providerId) {
        ProviderId.OPENAI, ProviderId.DEEPSEEK, ProviderId.GROQ,
        ProviderId.OLLAMA, ProviderId.CUSTOM_OPENAI -> openAiProvider
        ProviderId.ANTHROPIC, ProviderId.CUSTOM_ANTHROPIC -> anthropicProvider
        ProviderId.GEMINI -> geminiProvider
    }

    /**
     * 支持自定义 Provider（不在 ProviderId 枚举中的动态 ID）
     * 自定义 Provider 默认使用 OpenAI 兼容协议
     */
    fun getByString(providerId: String): LlmProvider {
        val pid = runCatching { ProviderId.valueOf(providerId) }.getOrNull()
        return if (pid != null) get(pid) else openAiProvider
    }
}
