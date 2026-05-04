package com.alloy.chat.ui.navigation

object Routes {
    const val BOOT = "boot"
    const val HOME = "home"
    const val CONVERSATION = "conversation/{conversationId}?initialText={initialText}&provider={provider}&modelId={modelId}"
    const val HISTORY = "history"
    const val DEBATE = "debate"
    const val MEMORY = "memory"
    const val SETTINGS = "settings"
    const val SKILLS = "skills"
    const val PROVIDER_LIST = "provider_list"
    const val PROVIDER_DETAIL = "provider_detail/{providerId}"

    fun conversation(id: Long, initialText: String? = null, provider: String? = null, modelId: String? = null) =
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
            if (params.isNotEmpty()) append("?" + params.joinToString("&"))
        }
    fun providerDetail(providerId: String) = "provider_detail/$providerId"
}
