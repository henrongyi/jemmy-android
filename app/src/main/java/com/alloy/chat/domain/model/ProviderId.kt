package com.alloy.chat.domain.model

enum class ProviderId(val displayName: String, val defaultBaseUrl: String,
                       val chatEndpoint: String, val modelsEndpoint: String,
                       val requiresModelInPath: Boolean = false) {
    OPENAI("OpenAI", "https://api.openai.com/v1", "/chat/completions", "/models"),
    ANTHROPIC("Anthropic", "https://api.anthropic.com/v1", "/messages", "/models"),
    GEMINI("Gemini", "https://generativelanguage.googleapis.com/v1beta",
        "/models/{model}:streamGenerateContent", "/models", requiresModelInPath = true),
    DEEPSEEK("DeepSeek", "https://api.deepseek.com/v1", "/chat/completions", "/models"),
    GROQ("Grok", "https://api.x.ai/v1", "/chat/completions", "/models"),
    OLLAMA("Ollama", "http://localhost:11434/v1", "/chat/completions", "/models"),
    CUSTOM_OPENAI("Custom (OpenAI)", "", "/chat/completions", "/models"),
    CUSTOM_ANTHROPIC("Custom (Anthropic)", "", "/messages", "/models");

    fun effectiveBaseUrl(configuredBaseUrl: String?): String {
        val configured = configuredBaseUrl.orEmpty().trimEnd('/')
        if (this == GROQ && configured.contains("api.groq.com", ignoreCase = true)) {
            return defaultBaseUrl
        }
        return configured.ifBlank { defaultBaseUrl }
    }
}
