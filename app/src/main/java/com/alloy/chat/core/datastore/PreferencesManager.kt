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
enum class ThemePalette { CLAUDE, DEEPSEEK }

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
        when (it[THEME_PALETTE] ?: "CLAUDE") {
            "DEEPSEEK" -> ThemePalette.DEEPSEEK
            else -> ThemePalette.CLAUDE
        }
    }
    val defaultProvider: Flow<String> = prefs.data.map { it[DEFAULT_PROVIDER] ?: "DEEPSEEK" }
    val defaultModel: Flow<String> = prefs.data.map { it[DEFAULT_MODEL] ?: "deepseek-chat" }
    val showDebate: Flow<Boolean> = prefs.data.map { it[SHOW_DEBATE] ?: true }
    val showMemory: Flow<Boolean> = prefs.data.map { it[SHOW_MEMORY] ?: true }
    val showExport: Flow<Boolean> = prefs.data.map { it[SHOW_EXPORT] ?: true }
    val showSearch: Flow<Boolean> = prefs.data.map { it[SHOW_SEARCH] ?: true }
    val showReasoning: Flow<Boolean> = prefs.data.map { it[SHOW_REASONING] ?: true }
    val globalInstruction: Flow<String> = prefs.data.map { it[GLOBAL_INSTRUCTION] ?: "" }
    val workspaceUri: Flow<String> = prefs.data.map { it[WORKSPACE_URI] ?: "" }
    val installedSkillsJson: Flow<String> = prefs.data.map { it[INSTALLED_SKILLS_JSON] ?: "[]" }
    val disabledBuiltInSkillIdsJson: Flow<String> = prefs.data.map { it[DISABLED_BUILT_IN_SKILL_IDS_JSON] ?: "[]" }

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
    suspend fun setShowReasoning(value: Boolean) { prefs.edit { it[SHOW_REASONING] = value } }
    suspend fun setGlobalInstruction(value: String) { prefs.edit { it[GLOBAL_INSTRUCTION] = value } }
    suspend fun setWorkspaceUri(value: String) { prefs.edit { it[WORKSPACE_URI] = value } }
    suspend fun setInstalledSkillsJson(value: String) { prefs.edit { it[INSTALLED_SKILLS_JSON] = value } }
    suspend fun setDisabledBuiltInSkillIdsJson(value: String) { prefs.edit { it[DISABLED_BUILT_IN_SKILL_IDS_JSON] = value } }

    companion object {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_PALETTE = stringPreferencesKey("theme_palette")
        val DEFAULT_PROVIDER = stringPreferencesKey("default_provider")
        val DEFAULT_MODEL = stringPreferencesKey("default_model")
        val SHOW_DEBATE = booleanPreferencesKey("feature_debate")
        val SHOW_MEMORY = booleanPreferencesKey("feature_memory")
        val SHOW_EXPORT = booleanPreferencesKey("feature_export")
        val SHOW_SEARCH = booleanPreferencesKey("feature_search")
        val SHOW_REASONING = booleanPreferencesKey("feature_reasoning")
        val GLOBAL_INSTRUCTION = stringPreferencesKey("global_instruction")
        val WORKSPACE_URI = stringPreferencesKey("workspace_uri")
        val INSTALLED_SKILLS_JSON = stringPreferencesKey("installed_skills_json")
        val DISABLED_BUILT_IN_SKILL_IDS_JSON = stringPreferencesKey("disabled_builtin_skill_ids_json")
    }
}
