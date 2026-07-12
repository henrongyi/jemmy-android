package com.alloy.chat.core.model

import java.util.Locale

data class ModelCapabilityHint(
    val serviceType: String,
    val inputModalities: String,
    val outputModalities: String,
    val abilities: String,
    val supportsVision: Boolean
)

object ModelCapabilityInference {
    fun infer(provider: String, modelId: String): ModelCapabilityHint {
        val haystack = "$provider $modelId".lowercase(Locale.ROOT)
        val serviceType = inferServiceType(haystack)
        val vision = inferVisionSupport(haystack, serviceType)
        val inputs = linkedSetOf("text")
        val outputs = linkedSetOf<String>()
        val abilities = linkedSetOf<String>()

        when (serviceType) {
            "image_generation" -> {
                inputs += "text"
                if (vision || any(haystack, "edit", "variation", "inpaint", "image-edit")) inputs += "image"
                outputs += "image"
            }
            "tts" -> {
                inputs += "text"
                outputs += "audio"
                abilities += "tts"
            }
            "stt" -> {
                inputs += "audio"
                outputs += "text"
                abilities += "stt"
            }
            "realtime" -> {
                inputs += listOf("text", "audio")
                outputs += listOf("text", "audio")
                abilities += listOf("tts", "stt", "realtime")
            }
            "embedding" -> {
                outputs += "embedding"
            }
            "rerank" -> {
                outputs += "score"
            }
            else -> outputs += "text"
        }

        if (vision) {
            inputs += "image"
            abilities += "ocr"
        }
        if (any(haystack, "gemini", "video", "sora", "veo")) inputs += "video"
        if (any(haystack, "gemini", "claude", "file", "pdf", "document")) inputs += "file"
        if (inferToolSupport(haystack, serviceType)) abilities += "tool"
        if (inferReasoningSupport(haystack)) abilities += "reasoning"
        if (serviceType == "chat") abilities += "json"
        if (any(haystack, "sonar", "perplexity", "search", "web-search", "web_search")) abilities += "web_search"

        return ModelCapabilityHint(
            serviceType = serviceType,
            inputModalities = inputs.normalizedCsv(),
            outputModalities = outputs.ifEmpty { linkedSetOf("text") }.normalizedCsv(),
            abilities = abilities.normalizedCsv(),
            supportsVision = vision
        )
    }

    private fun inferServiceType(haystack: String): String = when {
        any(haystack, "realtime", "omni-realtime", "live", "gemini-live", "audio-preview") -> "realtime"
        any(haystack, "whisper", "transcribe", "transcription", "speech-to-text", "stt", "asr", "sensevoice") -> "stt"
        any(haystack, "tts", "text-to-speech", "speech", "voice", "kokoro", "cosyvoice", "fish-speech", "elevenlabs") &&
            !any(haystack, "speech-to-text", "transcribe") -> "tts"
        any(haystack, "rerank", "ranker") -> "rerank"
        any(haystack, "embedding", "embed", "text-embedding", "bge-", "gte-") -> "embedding"
        any(haystack, "image-edit", "edit-image", "inpaint", "variation", "image-to-image", "img2img") -> "image_generation"
        any(
            haystack,
            "gpt-image", "dall-e", "dalle", "imagen", "flux", "stable-diffusion", "sdxl",
            "midjourney", "recraft", "ideogram", "image-generation", "text-to-image",
            "txt2img", "wanx", "kolors", "seedream", "jimeng"
        ) -> "image_generation"
        hasImageOutputName(haystack) -> "image_generation"
        else -> "chat"
    }

    private fun inferVisionSupport(haystack: String, serviceType: String): Boolean {
        if (serviceType in setOf("tts", "stt", "embedding", "rerank")) return false
        if (any(haystack, "text-", "embedding", "whisper", "tts", "rerank")) return false
        return any(
            haystack,
            "gpt-4o", "gpt-4.1", "gpt-5", "o1", "o3", "o4",
            "claude-3", "claude-4", "sonnet", "opus",
            "gemini", "qwen-vl", "qwen2-vl", "qwen2.5-vl", "qwen-omni",
            "glm-4v", "glm-4.1v", "grok-vision", "grok-4", "llava", "minicpm-v",
            "pixtral", "vision", "vl", "omni"
        )
    }

    private fun inferToolSupport(haystack: String, serviceType: String): Boolean {
        if (serviceType != "chat" && serviceType != "realtime") return false
        return any(haystack, "gpt", "o1", "o3", "o4", "claude", "gemini", "qwen", "glm", "grok", "minimax", "deepseek-v3", "mistral")
    }

    private fun inferReasoningSupport(haystack: String): Boolean = any(
        haystack,
        "reasoner", "reasoning", "thinking", "think", "r1",
        "o1", "o3", "o4", "gpt-5",
        "claude-3.7", "claude-4", "sonnet-4", "opus-4",
        "gemini-2.5", "deepseek-reasoner"
    )

    private fun hasImageOutputName(haystack: String): Boolean =
        any(haystack, "image") && !any(haystack, "vision", "vl", "ocr")

    private fun any(haystack: String, vararg needles: String): Boolean =
        needles.any { it in haystack }

    private fun LinkedHashSet<String>.normalizedCsv(): String =
        map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(",")
}
