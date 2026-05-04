package com.alloy.chat.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alloy.chat.core.datastore.PreferencesManager
import com.alloy.chat.core.datastore.ThemeMode
import com.alloy.chat.core.datastore.ThemePalette
import com.alloy.chat.core.security.ApiKeyManager
import com.alloy.chat.core.database.dao.ProviderConfigDao
import com.alloy.chat.core.database.dao.CachedModelDao
import com.alloy.chat.core.database.entity.ProviderConfigEntity
import com.alloy.chat.data.remote.provider.ProviderRegistry
import com.alloy.chat.core.database.entity.CachedModelEntity
import com.alloy.chat.domain.model.ProviderId
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProviderUiState(
    val provider: ProviderId,
    val isEnabled: Boolean,
    val isConfigured: Boolean,
    val isTesting: Boolean = false,
    val testResult: String? = null,
    val baseUrl: String = "",
    val isCustom: Boolean = false,
    val models: List<CachedModelEntity> = emptyList()
)

data class CustomProviderUiState(
    val providerId: String,
    val displayName: String,
    val isConfigured: Boolean,
    val baseUrl: String
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefsManager: PreferencesManager,
    private val apiKeyManager: ApiKeyManager,
    private val providerConfigDao: ProviderConfigDao,
    private val cachedModelDao: CachedModelDao,
    private val providerRegistry: ProviderRegistry
) : ViewModel() {

    private val _providers = MutableStateFlow<List<ProviderUiState>>(emptyList())
    val providers: StateFlow<List<ProviderUiState>> = _providers.asStateFlow()
    private val _customProviders = MutableStateFlow<List<CustomProviderUiState>>(emptyList())
    val customProviders: StateFlow<List<CustomProviderUiState>> = _customProviders.asStateFlow()

    val showDebate = prefsManager.showDebate.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val showMemory = prefsManager.showMemory.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val showExport = prefsManager.showExport.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val showSearch = prefsManager.showSearch.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val showReasoning = prefsManager.showReasoning.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val themeMode = prefsManager.themeMode.stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)
    val themePalette = prefsManager.themePalette.stateIn(viewModelScope, SharingStarted.Eagerly, ThemePalette.CLAUDE)
    val globalInstruction = prefsManager.globalInstruction.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val workspaceUri = prefsManager.workspaceUri.stateIn(viewModelScope, SharingStarted.Eagerly, "")

    init {
        loadProviders()
    }

    private fun loadProviders() {
        viewModelScope.launch {
            providerConfigDao.getAll().collect { configs ->
                val states = ProviderId.entries.map { pid ->
                    val cfg = configs.find { it.provider == pid.name }
                    ProviderUiState(
                        provider = pid,
                        isEnabled = cfg?.isEnabled ?: true,
                        isConfigured = apiKeyManager.isConfigured(pid.name),
                        baseUrl = pid.effectiveBaseUrl(cfg?.baseUrl),
                        isCustom = pid == ProviderId.CUSTOM_OPENAI || pid == ProviderId.CUSTOM_ANTHROPIC
                    )
                }
                _providers.value = states
                _customProviders.value = configs
                    .filter { it.isCustom && runCatching { ProviderId.valueOf(it.provider) }.isFailure }
                    .map { cfg ->
                        CustomProviderUiState(
                            providerId = cfg.provider,
                            displayName = cfg.provider.removePrefix("CUSTOM_")
                                .replace('_', ' ')
                                .trim()
                                .ifBlank { cfg.provider },
                            isConfigured = apiKeyManager.isConfigured(cfg.provider),
                            baseUrl = cfg.baseUrl
                        )
                    }
                states.forEach { loadModels(it.provider) }
            }
        }
    }

    fun saveApiKey(providerId: ProviderId, apiKey: String) {
        apiKeyManager.setKey(providerId.name, apiKey)
        viewModelScope.launch {
            val url = providerId.defaultBaseUrl
            providerConfigDao.upsert(ProviderConfigEntity(
                provider = providerId.name, baseUrl = url
            ))
            loadProviders()
        }
    }

    fun saveCustomUrl(providerId: ProviderId, baseUrl: String) {
        viewModelScope.launch {
            providerConfigDao.upsert(ProviderConfigEntity(
                provider = providerId.name, baseUrl = baseUrl.trimEnd('/'), isCustom = true
            ))
        }
    }

    fun testConnection(providerId: ProviderId) {
        viewModelScope.launch {
            _providers.update { list ->
                list.map { if (it.provider == providerId) it.copy(isTesting = true, testResult = null) else it }
            }
            val apiKey = apiKeyManager.getKey(providerId.name) ?: ""
            val config = providerConfigDao.getById(providerId.name)
            val baseUrl = providerId.effectiveBaseUrl(config?.baseUrl)
            val provider = providerRegistry.get(providerId)
            val result = provider.testConnection(apiKey, baseUrl)
            _providers.update { list ->
                list.map {
                    if (it.provider == providerId) it.copy(
                        isTesting = false,
                        testResult = if (result.isSuccess) "success" else "failed: ${result.exceptionOrNull()?.message}"
                    ) else it
                }
            }
            if (result.isSuccess) fetchModels(providerId)
        }
    }

    fun fetchModels(providerId: ProviderId) {
        viewModelScope.launch {
            val apiKey = apiKeyManager.getKey(providerId.name) ?: return@launch
            val config = providerConfigDao.getById(providerId.name)
            val baseUrl = providerId.effectiveBaseUrl(config?.baseUrl)
            val provider = providerRegistry.get(providerId)
            provider.fetchModels(apiKey, baseUrl).onSuccess { models ->
                val entities = models.map { m ->
                    CachedModelEntity(
                        modelId = m.id, provider = providerId.name,
                        displayName = m.id, lastFetched = System.currentTimeMillis()
                    )
                }
                cachedModelDao.upsertAll(entities)
                loadModels(providerId)
            }
        }
    }

    private fun loadModels(providerId: ProviderId) {
        viewModelScope.launch {
            cachedModelDao.getByProvider(providerId.name).collect { models ->
                _providers.update { list ->
                    list.map { if (it.provider == providerId) it.copy(models = models) else it }
                }
            }
        }
    }

    fun toggleProvider(providerId: ProviderId, enabled: Boolean) {
        viewModelScope.launch { providerConfigDao.setEnabled(providerId.name, enabled) }
    }

    fun clearApiKey(providerId: ProviderId) {
        apiKeyManager.clearKey(providerId.name)
        loadProviders()
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsManager.setThemeMode(mode) }
    }

    fun setThemePalette(palette: ThemePalette) {
        viewModelScope.launch { prefsManager.setThemePalette(palette) }
    }

    fun setFeature(key: String, value: Boolean) {
        viewModelScope.launch {
            when (key) {
                "debate" -> prefsManager.setShowDebate(value)
                "memory" -> prefsManager.setShowMemory(value)
                "export" -> prefsManager.setShowExport(value)
                "search" -> prefsManager.setShowSearch(value)
                "reasoning" -> prefsManager.setShowReasoning(value)
            }
        }
    }

    fun setGlobalInstruction(value: String) {
        viewModelScope.launch { prefsManager.setGlobalInstruction(value) }
    }

    fun setWorkspaceUri(value: String) {
        viewModelScope.launch { prefsManager.setWorkspaceUri(value) }
    }
}
