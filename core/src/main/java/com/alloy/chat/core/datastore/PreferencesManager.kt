package com.alloy.chat.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "alloy_prefs")

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class ThemePalette { NEUTRAL, MATERIAL, BLUE, GREEN, ORANGE, RED }
enum class ChatFontPreset { SANS, SERIF, MONO, ROUNDED }
enum class SearchServicePreset { BING, DUCKDUCKGO, JINA, TAVILY, BRAVE, SEARXNG }
enum class ReasoningEffort { OFF, AUTO, LOW, MEDIUM, HIGH, XHIGH }

@Singleton
class PreferencesManager @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.dataStore

    val themeMode: Flow<ThemeMode> = prefs.data.map {
        when (it[THEME_MODE] ?: "SYSTEM") {
            "LIGHT" -> ThemeMode.LIGHT
            "DARK" -> ThemeMode.DARK
            else -> ThemeMode.SYSTEM
        }
    }
    val themePalette: Flow<ThemePalette> = prefs.data.map {
        when (it[THEME_PALETTE] ?: "NEUTRAL") {
            "MATERIAL" -> ThemePalette.MATERIAL
            "BLUE" -> ThemePalette.BLUE
            "GREEN" -> ThemePalette.GREEN
            "ORANGE" -> ThemePalette.ORANGE
            "RED" -> ThemePalette.RED
            else -> ThemePalette.NEUTRAL
        }
    }
    val defaultProvider: Flow<String> = prefs.data.map { it[DEFAULT_PROVIDER] ?: "" }
    val defaultModel: Flow<String> = prefs.data.map { it[DEFAULT_MODEL] ?: "" }
    val showDebate: Flow<Boolean> = prefs.data.map { it[SHOW_DEBATE] ?: true }
    val showMemory: Flow<Boolean> = prefs.data.map { it[SHOW_MEMORY] ?: true }
    val showExport: Flow<Boolean> = prefs.data.map { it[SHOW_EXPORT] ?: true }
    val showSearch: Flow<Boolean> = prefs.data.map { it[SHOW_SEARCH] ?: true }
    val searchServicePreset: Flow<SearchServicePreset> = prefs.data.map {
        when (it[SEARCH_SERVICE_PRESET] ?: "BING") {
            "DUCKDUCKGO" -> SearchServicePreset.DUCKDUCKGO
            "JINA" -> SearchServicePreset.JINA
            "TAVILY" -> SearchServicePreset.TAVILY
            "BRAVE" -> SearchServicePreset.BRAVE
            "SEARXNG" -> SearchServicePreset.SEARXNG
            else -> SearchServicePreset.BING
        }
    }
    val searchResultSize: Flow<Int> = prefs.data.map { (it[SEARCH_RESULT_SIZE] ?: 5).coerceIn(3, 10) }
    val searchTavilyApiKey: Flow<String> = prefs.data.map { it[SEARCH_TAVILY_API_KEY] ?: "" }
    val searchBraveApiKey: Flow<String> = prefs.data.map { it[SEARCH_BRAVE_API_KEY] ?: "" }
    val searchSearxngUrl: Flow<String> = prefs.data.map { it[SEARCH_SEARXNG_URL] ?: "" }
    val searchSearxngUsername: Flow<String> = prefs.data.map { it[SEARCH_SEARXNG_USERNAME] ?: "" }
    val searchSearxngPassword: Flow<String> = prefs.data.map { it[SEARCH_SEARXNG_PASSWORD] ?: "" }
    val searchServicesJson: Flow<String> = prefs.data.map { it[SEARCH_SERVICES_JSON] ?: "" }
    val showReasoning: Flow<Boolean> = prefs.data.map { it[SHOW_REASONING] ?: true }
    val reasoningEffort: Flow<ReasoningEffort> = prefs.data.map {
        when (it[REASONING_EFFORT] ?: "OFF") {
            "HIGH", "XHIGH" -> ReasoningEffort.HIGH
            else -> ReasoningEffort.OFF
        }
    }
    val showSearchTrace: Flow<Boolean> = prefs.data.map { it[SHOW_SEARCH_TRACE] ?: true }
    val enableMessageGenerationHapticEffect: Flow<Boolean> = prefs.data.map { it[ENABLE_MESSAGE_GENERATION_HAPTIC_EFFECT] ?: false }
    val enableModelMemoryTool: Flow<Boolean> = prefs.data.map { it[ENABLE_MODEL_MEMORY_TOOL] ?: true }
    val enableRecentChatsReference: Flow<Boolean> = prefs.data.map { it[ENABLE_RECENT_CHATS_REFERENCE] ?: true }
    val enablePromptInjection: Flow<Boolean> = prefs.data.map { it[ENABLE_PROMPT_INJECTION] ?: false }
    val promptInjectionText: Flow<String> = prefs.data.map { it[PROMPT_INJECTION_TEXT] ?: "" }
    val globalInstruction: Flow<String> = prefs.data.map { it[GLOBAL_INSTRUCTION] ?: "" }
    val workspaceUri: Flow<String> = prefs.data.map { it[WORKSPACE_URI] ?: "" }
    val userName: Flow<String> = prefs.data.map { it[USER_NAME] ?: "" }
    val userAvatarUri: Flow<String> = prefs.data.map { it[USER_AVATAR_URI] ?: "" }
    val enableLatex: Flow<Boolean> = prefs.data.map { it[ENABLE_LATEX] ?: true }
    val chatFontPreset: Flow<ChatFontPreset> = prefs.data.map {
        when (it[CHAT_FONT_PRESET] ?: "SANS") {
            "SERIF" -> ChatFontPreset.SERIF
            "MONO" -> ChatFontPreset.MONO
            "ROUNDED" -> ChatFontPreset.ROUNDED
            else -> ChatFontPreset.SANS
        }
    }
    val chatFontSizePercent: Flow<Int> = prefs.data.map { (it[CHAT_FONT_SIZE_PERCENT] ?: 100).coerceIn(80, 130) }
    val customChatFontUri: Flow<String> = prefs.data.map { it[CUSTOM_CHAT_FONT_URI] ?: "" }
    val installedSkillsJson: Flow<String> = prefs.data.map { it[INSTALLED_SKILLS_JSON] ?: "[]" }
    val disabledBuiltInSkillIdsJson: Flow<String> = prefs.data.map { it[DISABLED_BUILT_IN_SKILL_IDS_JSON] ?: "[]" }
    val titleModel: Flow<String> = prefs.data.map { it[AUX_TITLE_MODEL] ?: "" }
    val translationModel: Flow<String> = prefs.data.map { it[AUX_TRANSLATION_MODEL] ?: "" }
    val ocrModel: Flow<String> = prefs.data.map { it[AUX_OCR_MODEL] ?: "" }
    val compressionModel: Flow<String> = prefs.data.map { it[AUX_COMPRESSION_MODEL] ?: "" }
    val imageGenerationModel: Flow<String> = prefs.data.map { it[AUX_IMAGE_GENERATION_MODEL] ?: "" }
    val ttsModel: Flow<String> = prefs.data.map { it[AUX_TTS_MODEL] ?: "" }
    val sttModel: Flow<String> = prefs.data.map { it[AUX_STT_MODEL] ?: "" }
    val realtimeModel: Flow<String> = prefs.data.map { it[AUX_REALTIME_MODEL] ?: "" }
    val mcpServersJson: Flow<String> = prefs.data.map { it[MCP_SERVERS_JSON] ?: "" }
    val ttsProvider: Flow<String> = prefs.data.map { it[TTS_PROVIDER] ?: "OpenAI" }
    val ttsBaseUrl: Flow<String> = prefs.data.map { it[TTS_BASE_URL] ?: "https://api.openai.com/v1" }
    val ttsApiKey: Flow<String> = prefs.data.map { it[TTS_API_KEY] ?: "" }
    val ttsRealtimeModel: Flow<String> = prefs.data.map { it[TTS_REALTIME_MODEL] ?: "gpt-4o-mini-tts" }
    val voiceServicesJson: Flow<String> = prefs.data.map { it[VOICE_SERVICES_JSON] ?: "" }

    suspend fun setThemeMode(mode: ThemeMode) {
        prefs.edit { it[THEME_MODE] = mode.name }
    }
    suspend fun setThemePalette(palette: ThemePalette) {
        prefs.edit { it[THEME_PALETTE] = palette.name }
    }
    suspend fun setDefaultProvider(value: String) { prefs.edit { it[DEFAULT_PROVIDER] = value } }
    suspend fun setDefaultModel(value: String) { prefs.edit { it[DEFAULT_MODEL] = value } }
    suspend fun setShowDebate(value: Boolean) { prefs.edit { it[SHOW_DEBATE] = value } }
    suspend fun setShowMemory(value: Boolean) { prefs.edit { it[SHOW_MEMORY] = value } }
    suspend fun setShowExport(value: Boolean) { prefs.edit { it[SHOW_EXPORT] = value } }
    suspend fun setShowSearch(value: Boolean) { prefs.edit { it[SHOW_SEARCH] = value } }
    suspend fun setSearchServicePreset(value: SearchServicePreset) { prefs.edit { it[SEARCH_SERVICE_PRESET] = value.name } }
    suspend fun setSearchResultSize(value: Int) { prefs.edit { it[SEARCH_RESULT_SIZE] = value.coerceIn(3, 10) } }
    suspend fun setSearchTavilyApiKey(value: String) { prefs.edit { it[SEARCH_TAVILY_API_KEY] = value.trim() } }
    suspend fun setSearchBraveApiKey(value: String) { prefs.edit { it[SEARCH_BRAVE_API_KEY] = value.trim() } }
    suspend fun setSearchSearxngUrl(value: String) { prefs.edit { it[SEARCH_SEARXNG_URL] = value.trim().trimEnd('/') } }
    suspend fun setSearchSearxngUsername(value: String) { prefs.edit { it[SEARCH_SEARXNG_USERNAME] = value.trim() } }
    suspend fun setSearchSearxngPassword(value: String) { prefs.edit { it[SEARCH_SEARXNG_PASSWORD] = value } }
    suspend fun setSearchServicesJson(value: String) { prefs.edit { it[SEARCH_SERVICES_JSON] = value.trim().take(40_000) } }
    suspend fun setShowReasoning(value: Boolean) { prefs.edit { it[SHOW_REASONING] = value } }
    suspend fun setReasoningEffort(value: ReasoningEffort) { prefs.edit { it[REASONING_EFFORT] = value.name } }
    suspend fun setShowSearchTrace(value: Boolean) { prefs.edit { it[SHOW_SEARCH_TRACE] = value } }
    suspend fun setEnableMessageGenerationHapticEffect(value: Boolean) { prefs.edit { it[ENABLE_MESSAGE_GENERATION_HAPTIC_EFFECT] = value } }
    suspend fun setEnableModelMemoryTool(value: Boolean) { prefs.edit { it[ENABLE_MODEL_MEMORY_TOOL] = value } }
    suspend fun setEnableRecentChatsReference(value: Boolean) { prefs.edit { it[ENABLE_RECENT_CHATS_REFERENCE] = value } }
    suspend fun setEnablePromptInjection(value: Boolean) { prefs.edit { it[ENABLE_PROMPT_INJECTION] = value } }
    suspend fun setPromptInjectionText(value: String) { prefs.edit { it[PROMPT_INJECTION_TEXT] = value.take(12_000) } }
    suspend fun setGlobalInstruction(value: String) { prefs.edit { it[GLOBAL_INSTRUCTION] = value } }
    suspend fun setWorkspaceUri(value: String) { prefs.edit { it[WORKSPACE_URI] = value } }
    suspend fun setUserName(value: String) { prefs.edit { it[USER_NAME] = value.trim().take(40) } }
    suspend fun setUserAvatarUri(value: String) { prefs.edit { it[USER_AVATAR_URI] = value } }
    suspend fun setEnableLatex(value: Boolean) { prefs.edit { it[ENABLE_LATEX] = value } }
    suspend fun setChatFontPreset(value: ChatFontPreset) { prefs.edit { it[CHAT_FONT_PRESET] = value.name } }
    suspend fun setChatFontSizePercent(value: Int) { prefs.edit { it[CHAT_FONT_SIZE_PERCENT] = value.coerceIn(80, 130) } }
    suspend fun setCustomChatFontUri(value: String) { prefs.edit { it[CUSTOM_CHAT_FONT_URI] = value } }
    suspend fun setInstalledSkillsJson(value: String) { prefs.edit { it[INSTALLED_SKILLS_JSON] = value } }
    suspend fun setDisabledBuiltInSkillIdsJson(value: String) { prefs.edit { it[DISABLED_BUILT_IN_SKILL_IDS_JSON] = value } }
    suspend fun setAuxiliaryModelConfig(
        title: String,
        translation: String,
        ocr: String,
        compression: String,
        imageGeneration: String = "",
        tts: String = "",
        stt: String = "",
        realtime: String = ""
    ) {
        prefs.edit {
            it[AUX_TITLE_MODEL] = title.trim()
            it[AUX_TRANSLATION_MODEL] = translation.trim()
            it[AUX_OCR_MODEL] = ocr.trim()
            it[AUX_COMPRESSION_MODEL] = compression.trim()
            it[AUX_IMAGE_GENERATION_MODEL] = imageGeneration.trim()
            it[AUX_TTS_MODEL] = tts.trim()
            it[AUX_STT_MODEL] = stt.trim()
            it[AUX_REALTIME_MODEL] = realtime.trim()
        }
    }
    suspend fun setMcpServersJson(value: String) { prefs.edit { it[MCP_SERVERS_JSON] = value.trim().take(40_000) } }
    suspend fun setTtsConfig(provider: String, baseUrl: String, apiKey: String, realtimeModel: String) {
        prefs.edit {
            it[TTS_PROVIDER] = provider.trim().ifBlank { "OpenAI" }
            it[TTS_BASE_URL] = baseUrl.trim().trimEnd('/')
            it[TTS_API_KEY] = apiKey.trim()
            it[TTS_REALTIME_MODEL] = realtimeModel.trim().ifBlank { "gpt-4o-mini-tts" }
        }
    }
    suspend fun setVoiceServicesJson(value: String) { prefs.edit { it[VOICE_SERVICES_JSON] = value.trim().take(40_000) } }

    companion object {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_PALETTE = stringPreferencesKey("theme_palette")
        val DEFAULT_PROVIDER = stringPreferencesKey("default_provider")
        val DEFAULT_MODEL = stringPreferencesKey("default_model")
        val SHOW_DEBATE = booleanPreferencesKey("feature_debate")
        val SHOW_MEMORY = booleanPreferencesKey("feature_memory")
        val SHOW_EXPORT = booleanPreferencesKey("feature_export")
        val SHOW_SEARCH = booleanPreferencesKey("feature_search")
        val SEARCH_SERVICE_PRESET = stringPreferencesKey("search_service_preset")
        val SEARCH_RESULT_SIZE = intPreferencesKey("search_result_size")
        val SEARCH_TAVILY_API_KEY = stringPreferencesKey("search_tavily_api_key")
        val SEARCH_BRAVE_API_KEY = stringPreferencesKey("search_brave_api_key")
        val SEARCH_SEARXNG_URL = stringPreferencesKey("search_searxng_url")
        val SEARCH_SEARXNG_USERNAME = stringPreferencesKey("search_searxng_username")
        val SEARCH_SEARXNG_PASSWORD = stringPreferencesKey("search_searxng_password")
        val SEARCH_SERVICES_JSON = stringPreferencesKey("search_services_json")
        val SHOW_REASONING = booleanPreferencesKey("feature_reasoning")
        val REASONING_EFFORT = stringPreferencesKey("reasoning_effort")
        val SHOW_SEARCH_TRACE = booleanPreferencesKey("show_search_trace")
        val ENABLE_MESSAGE_GENERATION_HAPTIC_EFFECT = booleanPreferencesKey("enable_message_generation_haptic_effect")
        val ENABLE_MODEL_MEMORY_TOOL = booleanPreferencesKey("enable_model_memory_tool")
        val ENABLE_RECENT_CHATS_REFERENCE = booleanPreferencesKey("enable_recent_chats_reference")
        val ENABLE_PROMPT_INJECTION = booleanPreferencesKey("enable_prompt_injection")
        val PROMPT_INJECTION_TEXT = stringPreferencesKey("prompt_injection_text")
        val GLOBAL_INSTRUCTION = stringPreferencesKey("global_instruction")
        val WORKSPACE_URI = stringPreferencesKey("workspace_uri")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_AVATAR_URI = stringPreferencesKey("user_avatar_uri")
        val ENABLE_LATEX = booleanPreferencesKey("enable_latex")
        val CHAT_FONT_PRESET = stringPreferencesKey("chat_font_preset")
        val CHAT_FONT_SIZE_PERCENT = intPreferencesKey("chat_font_size_percent")
        val CUSTOM_CHAT_FONT_URI = stringPreferencesKey("custom_chat_font_uri")
        val INSTALLED_SKILLS_JSON = stringPreferencesKey("installed_skills_json")
        val DISABLED_BUILT_IN_SKILL_IDS_JSON = stringPreferencesKey("disabled_builtin_skill_ids_json")
        val AUX_TITLE_MODEL = stringPreferencesKey("aux_title_model")
        val AUX_TRANSLATION_MODEL = stringPreferencesKey("aux_translation_model")
        val AUX_OCR_MODEL = stringPreferencesKey("aux_ocr_model")
        val AUX_COMPRESSION_MODEL = stringPreferencesKey("aux_compression_model")
        val AUX_IMAGE_GENERATION_MODEL = stringPreferencesKey("aux_image_generation_model")
        val AUX_TTS_MODEL = stringPreferencesKey("aux_tts_model")
        val AUX_STT_MODEL = stringPreferencesKey("aux_stt_model")
        val AUX_REALTIME_MODEL = stringPreferencesKey("aux_realtime_model")
        val MCP_SERVERS_JSON = stringPreferencesKey("mcp_servers_json")
        val TTS_PROVIDER = stringPreferencesKey("tts_provider")
        val TTS_BASE_URL = stringPreferencesKey("tts_base_url")
        val TTS_API_KEY = stringPreferencesKey("tts_api_key")
        val TTS_REALTIME_MODEL = stringPreferencesKey("tts_realtime_model")
        val VOICE_SERVICES_JSON = stringPreferencesKey("voice_services_json")
    }
}
