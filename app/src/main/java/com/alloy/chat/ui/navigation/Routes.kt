package com.alloy.chat.ui.navigation

object Routes {
    const val BOOT = "boot"
    const val HOME = "home"
    const val CONVERSATION = "conversation/{conversationId}?initialText={initialText}&provider={provider}&modelId={modelId}&attachments={attachments}&incognito={incognito}"
    const val HISTORY = "history"
    const val DEBATE = "debate"
    const val MEMORY = "memory"
    const val SETTINGS = "settings"
    const val SETTINGS_APPEARANCE = "settings/appearance"
    const val SETTINGS_GENERAL = "settings/general"
    const val SETTINGS_SEARCH = "settings/search"
    const val SETTINGS_PROFILE = "settings/profile"
    const val SETTINGS_GLOBAL_INSTRUCTION = "settings/global_instruction"
    const val SETTINGS_AUXILIARY_MODELS = "settings/auxiliary_models"
    const val SETTINGS_MCP = "settings/mcp"
    const val SETTINGS_VOICE = "settings/voice"
    const val SETTINGS_PRIVACY = "settings/privacy"
    const val SETTINGS_ABOUT = "settings/about"
    const val SKILLS = "skills"
    const val PROVIDER_LIST = "provider_list"
    const val PROVIDER_DETAIL = "provider_detail/{providerId}"

    fun conversation(
        id: Long,
        initialText: String? = null,
        provider: String? = null,
        modelId: String? = null,
        attachments: List<String> = emptyList(),
        incognito: Boolean = false
    ) =
        "conversation/$id" + buildString {
            val params = mutableListOf<String>()
            initialText?.let {
                val encoded = java.net.URLEncoder.encode(it, "UTF-8")
                params.add("initialText=$encoded")
            }
            provider?.let {
                val encoded = java.net.URLEncoder.encode(it, "UTF-8")
                params.add("provider=$encoded")
            }
            modelId?.let {
                val encoded = java.net.URLEncoder.encode(it, "UTF-8")
                params.add("modelId=$encoded")
            }
            if (attachments.isNotEmpty()) {
                val encoded = java.net.URLEncoder.encode(attachments.joinToString("\n"), "UTF-8")
                params.add("attachments=$encoded")
            }
            if (incognito) params.add("incognito=true")
            if (params.isNotEmpty()) append("?" + params.joinToString("&"))
        }
    fun providerDetail(providerId: String) = "provider_detail/$providerId"
}
