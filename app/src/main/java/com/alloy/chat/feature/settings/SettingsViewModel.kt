package com.alloy.chat.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alloy.chat.core.datastore.PreferencesManager
import com.alloy.chat.core.datastore.ChatFontPreset
import com.alloy.chat.core.datastore.SearchServicePreset
import com.alloy.chat.core.datastore.ThemeMode
import com.alloy.chat.core.datastore.ThemePalette
import com.alloy.chat.core.security.ApiKeyManager
import com.alloy.chat.core.database.dao.ProviderConfigDao
import com.alloy.chat.core.database.dao.CachedModelDao
import com.alloy.chat.core.database.entity.ProviderConfigEntity
import com.alloy.chat.ai.providers.ProviderRegistry
import com.alloy.chat.core.database.entity.CachedModelEntity
import com.alloy.chat.core.model.ModelCapabilityInference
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
    val displayOrder: Int = 0,
    val models: List<CachedModelEntity> = emptyList()
)

data class CustomProviderUiState(
    val providerId: String,
    val displayName: String,
    val isConfigured: Boolean,
    val baseUrl: String,
    val displayOrder: Int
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
    val searchServicePreset = prefsManager.searchServicePreset.stateIn(viewModelScope, SharingStarted.Eagerly, SearchServicePreset.BING)
    val searchResultSize = prefsManager.searchResultSize.stateIn(viewModelScope, SharingStarted.Eagerly, 5)
    val searchTavilyApiKey = prefsManager.searchTavilyApiKey.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val searchBraveApiKey = prefsManager.searchBraveApiKey.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val searchSearxngUrl = prefsManager.searchSearxngUrl.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val searchSearxngUsername = prefsManager.searchSearxngUsername.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val searchSearxngPassword = prefsManager.searchSearxngPassword.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val searchServicesJson = prefsManager.searchServicesJson.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val showReasoning = prefsManager.showReasoning.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val reasoningEffort = prefsManager.reasoningEffort.stateIn(viewModelScope, SharingStarted.Eagerly, com.alloy.chat.core.datastore.ReasoningEffort.OFF)
    val showSearchTrace = prefsManager.showSearchTrace.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val enableMessageGenerationHapticEffect = prefsManager.enableMessageGenerationHapticEffect.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val enableModelMemoryTool = prefsManager.enableModelMemoryTool.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val enableRecentChatsReference = prefsManager.enableRecentChatsReference.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val enablePromptInjection = prefsManager.enablePromptInjection.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val promptInjectionText = prefsManager.promptInjectionText.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val themeMode = prefsManager.themeMode.stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)
    val themePalette = prefsManager.themePalette.stateIn(viewModelScope, SharingStarted.Eagerly, ThemePalette.NEUTRAL)
    val globalInstruction = prefsManager.globalInstruction.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val workspaceUri = prefsManager.workspaceUri.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val userName = prefsManager.userName.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val userAvatarUri = prefsManager.userAvatarUri.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val enableLatex = prefsManager.enableLatex.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val chatFontPreset = prefsManager.chatFontPreset.stateIn(viewModelScope, SharingStarted.Eagerly, ChatFontPreset.SANS)
    val chatFontSizePercent = prefsManager.chatFontSizePercent.stateIn(viewModelScope, SharingStarted.Eagerly, 100)
    val customChatFontUri = prefsManager.customChatFontUri.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val visibleModels = cachedModelDao.getAllVisible().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val titleModel = prefsManager.titleModel.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val translationModel = prefsManager.translationModel.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val ocrModel = prefsManager.ocrModel.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val compressionModel = prefsManager.compressionModel.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val imageGenerationModel = prefsManager.imageGenerationModel.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val ttsModel = prefsManager.ttsModel.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val sttModel = prefsManager.sttModel.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val realtimeModel = prefsManager.realtimeModel.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val mcpServersJson = prefsManager.mcpServersJson.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val ttsProvider = prefsManager.ttsProvider.stateIn(viewModelScope, SharingStarted.Eagerly, "OpenAI")
    val ttsBaseUrl = prefsManager.ttsBaseUrl.stateIn(viewModelScope, SharingStarted.Eagerly, "https://api.openai.com/v1")
    val ttsApiKey = prefsManager.ttsApiKey.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val ttsRealtimeModel = prefsManager.ttsRealtimeModel.stateIn(viewModelScope, SharingStarted.Eagerly, "gpt-4o-mini-tts")
    val voiceServicesJson = prefsManager.voiceServicesJson.stateIn(viewModelScope, SharingStarted.Eagerly, "")

    init {
        loadProviders()
    }

    private fun loadProviders() {
        viewModelScope.launch {
            providerConfigDao.getAll().collect { configs ->
                val states = ProviderId.entries.mapIndexed { index, pid ->
                    val cfg = configs.find { it.provider == pid.name }
                    ProviderUiState(
                        provider = pid,
                        isEnabled = cfg?.isEnabled ?: true,
                        isConfigured = apiKeyManager.isConfigured(pid.name),
                        baseUrl = pid.effectiveBaseUrl(cfg?.baseUrl),
                        isCustom = pid == ProviderId.CUSTOM_OPENAI || pid == ProviderId.CUSTOM_ANTHROPIC,
                        displayOrder = cfg?.displayOrder ?: (1000 + index)
                    )
                }.sortedBy { it.displayOrder }
                _providers.value = states
                _customProviders.value = configs
                    .filter { it.isCustom && runCatching { ProviderId.valueOf(it.provider) }.isFailure }
                    .sortedBy { it.displayOrder }
                    .map { cfg ->
                        CustomProviderUiState(
                            providerId = cfg.provider,
                            displayName = cfg.provider.removePrefix("CUSTOM_")
                                .replace('_', ' ')
                                .trim()
                                .ifBlank { cfg.provider },
                            isConfigured = apiKeyManager.isConfigured(cfg.provider),
                            baseUrl = cfg.baseUrl,
                            displayOrder = cfg.displayOrder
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
                val existing = cachedModelDao.getByProviderAll(providerId.name).first()
                    .associateBy { it.modelId }
                val entities = models.map { m ->
                    val preserved = existing[m.id]
                    val inferred = ModelCapabilityInference.infer(providerId.name, m.id)
                    CachedModelEntity(
                        modelId = m.id, provider = providerId.name,
                        displayName = m.id,
                        supportsVision = preserved?.supportsVision ?: inferred.supportsVision,
                        serviceType = preserved?.serviceType ?: inferred.serviceType,
                        inputModalities = preserved?.inputModalities ?: inferred.inputModalities,
                        outputModalities = preserved?.outputModalities ?: inferred.outputModalities,
                        abilities = preserved?.abilities ?: inferred.abilities,
                        lastFetched = System.currentTimeMillis()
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

    fun updateProviderOrder(providerIds: List<String>) {
        viewModelScope.launch {
            val existing = providerConfigDao.getAll().first().associateBy { it.provider }
            val configs = providerIds.distinct().mapIndexed { index, provider ->
                val current = existing[provider]
                val pid = runCatching { ProviderId.valueOf(provider) }.getOrNull()
                ProviderConfigEntity(
                    provider = provider,
                    baseUrl = current?.baseUrl ?: pid?.defaultBaseUrl.orEmpty(),
                    isCustom = current?.isCustom ?: (pid == null),
                    displayOrder = index,
                    isEnabled = current?.isEnabled ?: true,
                    lastTestTime = current?.lastTestTime
                )
            }
            providerConfigDao.upsertAll(configs)
        }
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
                "searchTrace" -> prefsManager.setShowSearchTrace(value)
                "messageGenerationHaptic" -> prefsManager.setEnableMessageGenerationHapticEffect(value)
                "modelMemoryTool" -> prefsManager.setEnableModelMemoryTool(value)
                "recentChatsReference" -> prefsManager.setEnableRecentChatsReference(value)
                "promptInjection" -> prefsManager.setEnablePromptInjection(value)
            }
        }
    }

    fun setPromptInjectionText(value: String) {
        viewModelScope.launch { prefsManager.setPromptInjectionText(value) }
    }

    fun setGlobalInstruction(value: String) {
        viewModelScope.launch { prefsManager.setGlobalInstruction(value) }
    }

    fun setWorkspaceUri(value: String) {
        viewModelScope.launch { prefsManager.setWorkspaceUri(value) }
    }

    fun setUserProfile(name: String, avatarUri: String) {
        viewModelScope.launch {
            prefsManager.setUserName(name)
            prefsManager.setUserAvatarUri(avatarUri)
        }
    }

    fun setChatFontPreset(preset: ChatFontPreset) {
        viewModelScope.launch { prefsManager.setChatFontPreset(preset) }
    }

    fun setChatFontSizePercent(value: Int) {
        viewModelScope.launch { prefsManager.setChatFontSizePercent(value) }
    }

    fun setEnableLatex(value: Boolean) {
        viewModelScope.launch { prefsManager.setEnableLatex(value) }
    }

    fun setReasoningEffort(value: com.alloy.chat.core.datastore.ReasoningEffort) {
        viewModelScope.launch { prefsManager.setReasoningEffort(value) }
    }

    fun setSearchServicePreset(preset: SearchServicePreset) {
        viewModelScope.launch { prefsManager.setSearchServicePreset(preset) }
    }

    fun setSearchResultSize(value: Int) {
        viewModelScope.launch { prefsManager.setSearchResultSize(value) }
    }

    fun setSearchTavilyApiKey(value: String) {
        viewModelScope.launch { prefsManager.setSearchTavilyApiKey(value) }
    }

    fun setSearchBraveApiKey(value: String) {
        viewModelScope.launch { prefsManager.setSearchBraveApiKey(value) }
    }

    fun setSearchSearxngUrl(value: String) {
        viewModelScope.launch { prefsManager.setSearchSearxngUrl(value) }
    }

    fun setSearchSearxngAuth(username: String, password: String) {
        viewModelScope.launch {
            prefsManager.setSearchSearxngUsername(username)
            prefsManager.setSearchSearxngPassword(password)
        }
    }

    fun setSearchServicesJson(value: String) {
        viewModelScope.launch { prefsManager.setSearchServicesJson(value) }
    }

    fun setCustomChatFontUri(uri: String) {
        viewModelScope.launch { prefsManager.setCustomChatFontUri(uri) }
    }

    fun setAuxiliaryModelConfig(
        title: String,
        translation: String,
        ocr: String,
        compression: String,
        imageGeneration: String,
        tts: String,
        stt: String,
        realtime: String
    ) {
        viewModelScope.launch {
            prefsManager.setAuxiliaryModelConfig(
                title = title,
                translation = translation,
                ocr = ocr,
                compression = compression,
                imageGeneration = imageGeneration,
                tts = tts,
                stt = stt,
                realtime = realtime
            )
        }
    }

    fun setMcpServersJson(value: String) {
        viewModelScope.launch { prefsManager.setMcpServersJson(value) }
    }

    fun setTtsConfig(provider: String, baseUrl: String, apiKey: String, realtimeModel: String) {
        viewModelScope.launch { prefsManager.setTtsConfig(provider, baseUrl, apiKey, realtimeModel) }
    }

    fun setVoiceServicesJson(value: String) {
        viewModelScope.launch { prefsManager.setVoiceServicesJson(value) }
    }

}
