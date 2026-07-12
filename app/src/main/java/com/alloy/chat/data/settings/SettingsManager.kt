package com.alloy.chat.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * DataStore 扩展
 */
private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/**
 * 设置管理器
 */
class SettingsManager(private val context: Context) {

    private val dataStore = context.settingsDataStore

    // 设置键定义
    private object Keys {
        // 通用设置
        val THEME = stringPreferencesKey("theme")
        val LANGUAGE = stringPreferencesKey("language")
        val DEFAULT_ASSISTANT_ID = stringPreferencesKey("default_assistant_id")

        // AI 设置
        val DEFAULT_PROVIDER = stringPreferencesKey("default_provider")
        val DEFAULT_MODEL = stringPreferencesKey("default_model")
        val DEFAULT_TEMPERATURE = floatPreferencesKey("default_temperature")
        val DEFAULT_TOP_P = floatPreferencesKey("default_top_p")
        val DEFAULT_MAX_TOKENS = intPreferencesKey("default_max_tokens")

        // 功能开关
        val ENABLE_TOOLS = booleanPreferencesKey("enable_tools")
        val ENABLE_SEARCH = booleanPreferencesKey("enable_search")
        val ENABLE_MEMORY = booleanPreferencesKey("enable_memory")
        val ENABLE_MCP = booleanPreferencesKey("enable_mcp")
        val ENABLE_LATEX = booleanPreferencesKey("enable_latex")
        val ENABLE_CODE_HIGHLIGHT = booleanPreferencesKey("enable_code_highlight")

        // UI 设置
        val FONT_SIZE = intPreferencesKey("font_size")
        val ENABLE_ANIMATIONS = booleanPreferencesKey("enable_animations")
        val ENABLE_HAPTIC_FEEDBACK = booleanPreferencesKey("enable_haptic_feedback")
        val MESSAGE_GROUPING = booleanPreferencesKey("message_grouping")

        // 高级设置
        val STREAM_MODE = booleanPreferencesKey("stream_mode")
        val AUTO_SAVE = booleanPreferencesKey("auto_save")
        val EXPORT_FORMAT = stringPreferencesKey("export_format")
        val BACKUP_ENABLED = booleanPreferencesKey("backup_enabled")

        // 隐私设置
        val COLLECT_ANALYTICS = booleanPreferencesKey("collect_analytics")
        val CRASH_REPORTS = booleanPreferencesKey("crash_reports")
    }

    // 主题设置
    val theme: Flow<String> = dataStore.data.map { it[Keys.THEME] ?: "system" }
    suspend fun setTheme(theme: String) = dataStore.edit { it[Keys.THEME] = theme }

    // 语言设置
    val language: Flow<String> = dataStore.data.map { it[Keys.LANGUAGE] ?: "auto" }
    suspend fun setLanguage(language: String) = dataStore.edit { it[Keys.LANGUAGE] = language }

    // 默认助手
    val defaultAssistantId: Flow<String?> = dataStore.data.map { it[Keys.DEFAULT_ASSISTANT_ID] }
    suspend fun setDefaultAssistantId(id: String) = dataStore.edit { it[Keys.DEFAULT_ASSISTANT_ID] = id }

    // AI 设置
    val defaultProvider: Flow<String> = dataStore.data.map { it[Keys.DEFAULT_PROVIDER] ?: "" }
    suspend fun setDefaultProvider(provider: String) = dataStore.edit { it[Keys.DEFAULT_PROVIDER] = provider }

    val defaultModel: Flow<String> = dataStore.data.map { it[Keys.DEFAULT_MODEL] ?: "" }
    suspend fun setDefaultModel(model: String) = dataStore.edit { it[Keys.DEFAULT_MODEL] = model }

    val defaultTemperature: Flow<Float> = dataStore.data.map { it[Keys.DEFAULT_TEMPERATURE] ?: 0.7f }
    suspend fun setDefaultTemperature(temp: Float) = dataStore.edit { it[Keys.DEFAULT_TEMPERATURE] = temp }

    val defaultTopP: Flow<Float> = dataStore.data.map { it[Keys.DEFAULT_TOP_P] ?: 0.95f }
    suspend fun setDefaultTopP(topP: Float) = dataStore.edit { it[Keys.DEFAULT_TOP_P] = topP }

    val defaultMaxTokens: Flow<Int> = dataStore.data.map { it[Keys.DEFAULT_MAX_TOKENS] ?: 2000 }
    suspend fun setDefaultMaxTokens(tokens: Int) = dataStore.edit { it[Keys.DEFAULT_MAX_TOKENS] = tokens }

    // 功能开关
    val enableTools: Flow<Boolean> = dataStore.data.map { it[Keys.ENABLE_TOOLS] ?: true }
    suspend fun setEnableTools(enabled: Boolean) = dataStore.edit { it[Keys.ENABLE_TOOLS] = enabled }

    val enableSearch: Flow<Boolean> = dataStore.data.map { it[Keys.ENABLE_SEARCH] ?: false }
    suspend fun setEnableSearch(enabled: Boolean) = dataStore.edit { it[Keys.ENABLE_SEARCH] = enabled }

    val enableMemory: Flow<Boolean> = dataStore.data.map { it[Keys.ENABLE_MEMORY] ?: false }
    suspend fun setEnableMemory(enabled: Boolean) = dataStore.edit { it[Keys.ENABLE_MEMORY] = enabled }

    val enableMcp: Flow<Boolean> = dataStore.data.map { it[Keys.ENABLE_MCP] ?: false }
    suspend fun setEnableMcp(enabled: Boolean) = dataStore.edit { it[Keys.ENABLE_MCP] = enabled }

    val enableLatex: Flow<Boolean> = dataStore.data.map { it[Keys.ENABLE_LATEX] ?: true }
    suspend fun setEnableLatex(enabled: Boolean) = dataStore.edit { it[Keys.ENABLE_LATEX] = enabled }

    val enableCodeHighlight: Flow<Boolean> = dataStore.data.map { it[Keys.ENABLE_CODE_HIGHLIGHT] ?: true }
    suspend fun setEnableCodeHighlight(enabled: Boolean) = dataStore.edit { it[Keys.ENABLE_CODE_HIGHLIGHT] = enabled }

    // UI 设置
    val fontSize: Flow<Int> = dataStore.data.map { it[Keys.FONT_SIZE] ?: 16 }
    suspend fun setFontSize(size: Int) = dataStore.edit { it[Keys.FONT_SIZE] = size }

    val enableAnimations: Flow<Boolean> = dataStore.data.map { it[Keys.ENABLE_ANIMATIONS] ?: true }
    suspend fun setEnableAnimations(enabled: Boolean) = dataStore.edit { it[Keys.ENABLE_ANIMATIONS] = enabled }

    val enableHapticFeedback: Flow<Boolean> = dataStore.data.map { it[Keys.ENABLE_HAPTIC_FEEDBACK] ?: true }
    suspend fun setEnableHapticFeedback(enabled: Boolean) = dataStore.edit { it[Keys.ENABLE_HAPTIC_FEEDBACK] = enabled }

    val messageGrouping: Flow<Boolean> = dataStore.data.map { it[Keys.MESSAGE_GROUPING] ?: true }
    suspend fun setMessageGrouping(enabled: Boolean) = dataStore.edit { it[Keys.MESSAGE_GROUPING] = enabled }

    // 高级设置
    val streamMode: Flow<Boolean> = dataStore.data.map { it[Keys.STREAM_MODE] ?: true }
    suspend fun setStreamMode(enabled: Boolean) = dataStore.edit { it[Keys.STREAM_MODE] = enabled }

    val autoSave: Flow<Boolean> = dataStore.data.map { it[Keys.AUTO_SAVE] ?: true }
    suspend fun setAutoSave(enabled: Boolean) = dataStore.edit { it[Keys.AUTO_SAVE] = enabled }

    val exportFormat: Flow<String> = dataStore.data.map { it[Keys.EXPORT_FORMAT] ?: "json" }
    suspend fun setExportFormat(format: String) = dataStore.edit { it[Keys.EXPORT_FORMAT] = format }

    val backupEnabled: Flow<Boolean> = dataStore.data.map { it[Keys.BACKUP_ENABLED] ?: false }
    suspend fun setBackupEnabled(enabled: Boolean) = dataStore.edit { it[Keys.BACKUP_ENABLED] = enabled }

    // 隐私设置
    val collectAnalytics: Flow<Boolean> = dataStore.data.map { it[Keys.COLLECT_ANALYTICS] ?: false }
    suspend fun setCollectAnalytics(enabled: Boolean) = dataStore.edit { it[Keys.COLLECT_ANALYTICS] = enabled }

    val crashReports: Flow<Boolean> = dataStore.data.map { it[Keys.CRASH_REPORTS] ?: true }
    suspend fun setCrashReports(enabled: Boolean) = dataStore.edit { it[Keys.CRASH_REPORTS] = enabled }

    /**
     * 重置所有设置
     */
    suspend fun resetAll() {
        dataStore.edit { it.clear() }
    }

    /**
     * 获取所有设置的快照
     */
    suspend fun getAllSettings(): Map<String, Any> {
        val preferences = dataStore.data.map { it.asMap() }
        return preferences.map { prefs ->
            prefs.mapKeys { entry -> entry.key.name }
                .mapValues { entry -> entry.value }
        }.first()
    }
}

/**
 * 设置预设
 */
object SettingsPresets {

    /**
     * 省电模式
     */
    suspend fun applyPowerSavingMode(manager: SettingsManager) {
        manager.setEnableAnimations(false)
        manager.setEnableHapticFeedback(false)
        manager.setStreamMode(false)
    }

    /**
     * 性能模式
     */
    suspend fun applyPerformanceMode(manager: SettingsManager) {
        manager.setEnableAnimations(true)
        manager.setStreamMode(true)
        manager.setMessageGrouping(true)
    }

    /**
     * 隐私模式
     */
    suspend fun applyPrivacyMode(manager: SettingsManager) {
        manager.setCollectAnalytics(false)
        manager.setCrashReports(false)
        manager.setBackupEnabled(false)
    }

    /**
     * 开发者模式
     */
    suspend fun applyDeveloperMode(manager: SettingsManager) {
        manager.setEnableTools(true)
        manager.setEnableMcp(true)
        manager.setCrashReports(true)
    }
}
