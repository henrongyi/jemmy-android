package com.alloy.chat.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alloy.chat.core.database.dao.CachedModelDao
import com.alloy.chat.core.database.dao.ProviderConfigDao
import com.alloy.chat.core.database.entity.CachedModelEntity
import com.alloy.chat.core.database.entity.ProviderConfigEntity
import com.alloy.chat.core.security.ApiKeyManager
import com.alloy.chat.core.brand.ModelBrandRegistry
import com.alloy.chat.data.remote.provider.ProviderRegistry
import com.alloy.chat.domain.model.ProviderId
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProviderDetailUiState(
    val providerId: String = "",
    val apiKey: String = "",
    val apiKeyVisible: Boolean = false,
    val baseUrl: String = "",
    val isCustom: Boolean = false,
    val isTesting: Boolean = false,
    val testResult: String? = null,
    val models: List<CachedModelEntity> = emptyList(),
    val isFetchingModels: Boolean = false,
    val providerName: String = "",
    val protocolType: String = "openai"
)

@HiltViewModel
class ProviderSettingsViewModel @Inject constructor(
    private val providerConfigDao: ProviderConfigDao,
    private val cachedModelDao: CachedModelDao,
    private val apiKeyManager: ApiKeyManager,
    private val providerRegistry: ProviderRegistry
) : ViewModel() {

    private val _state = MutableStateFlow(ProviderDetailUiState())
    val state: StateFlow<ProviderDetailUiState> = _state.asStateFlow()

    fun load(providerId: String) {
        val pid = runCatching { ProviderId.valueOf(providerId) }.getOrNull()
        val isCustom = pid == null || pid == ProviderId.CUSTOM_OPENAI || pid == ProviderId.CUSTOM_ANTHROPIC

        viewModelScope.launch {
            val config = providerConfigDao.getById(providerId)
            val key = apiKeyManager.getKey(providerId) ?: ""
            val models = cachedModelDao.getByProviderAll(providerId).first()

            val protoType = when {
                providerId.contains("ANTHROPIC", true) -> "anthropic"
                pid == ProviderId.GEMINI -> "gemini"
                else -> "openai"
            }

            _state.value = ProviderDetailUiState(
                providerId = providerId,
                apiKey = key,
                baseUrl = pid?.effectiveBaseUrl(config?.baseUrl) ?: config?.baseUrl.orEmpty(),
                isCustom = isCustom || config?.isCustom == true,
                models = models,
                providerName = pid?.displayName ?: providerId,
                protocolType = protoType
            )
        }
    }

    fun loadNewCustom() {
        _state.value = ProviderDetailUiState(
            providerId = "",
            isCustom = true,
            providerName = "",
            baseUrl = "",
            protocolType = "openai"
        )
    }

    fun updateApiKey(key: String) {
        _state.update { it.copy(apiKey = key) }
    }

    fun updateBaseUrl(url: String) {
        _state.update { it.copy(baseUrl = url) }
    }

    fun updateProviderName(name: String) {
        _state.update { it.copy(providerName = name) }
        if (name.isNotBlank()) {
            val newId = "CUSTOM_" + name.uppercase().replace(Regex("[^A-Z0-9]"), "_").trimEnd('_')
            _state.update { it.copy(providerId = newId) }
        }
    }

    fun toggleApiKeyVisible() {
        _state.update { it.copy(apiKeyVisible = !it.apiKeyVisible) }
    }

    fun save() {
        viewModelScope.launch {
            val providerId = persistCurrentSettings(_state.value)
            _state.update { it.copy(providerId = providerId) }
        }
    }

    fun testConnection() {
        viewModelScope.launch {
            val s = _state.value
            val providerId = persistCurrentSettings(s)
            _state.update { it.copy(isTesting = true, testResult = null) }
            val apiKey = s.apiKey
            val baseUrl = s.baseUrl

            val pid = runCatching { ProviderId.valueOf(providerId) }.getOrNull()
            if (pid != null) {
                val provider = providerRegistry.get(pid)
                val result = provider.testConnection(apiKey, baseUrl)
                _state.update {
                    it.copy(
                        isTesting = false,
                        testResult = if (result.isSuccess) "success" else "failed: ${result.exceptionOrNull()?.message}"
                    )
                }
                if (result.isSuccess) fetchModels()
            } else {
                // 自定义 provider，用 OpenAI 兼容做测试
                val provider = providerRegistry.get(ProviderId.CUSTOM_OPENAI)
                val result = provider.testConnection(apiKey, baseUrl)
                _state.update {
                    it.copy(
                        isTesting = false,
                        testResult = if (result.isSuccess) "success" else "failed: ${result.exceptionOrNull()?.message}"
                    )
                }
            }
        }
    }

    fun fetchModels() {
        viewModelScope.launch {
            val s = _state.value
            val providerId = persistCurrentSettings(s)
            _state.update { it.copy(isFetchingModels = true) }
            val apiKey = s.apiKey
            val baseUrl = s.baseUrl

            val pid = runCatching { ProviderId.valueOf(providerId) }.getOrNull() ?: ProviderId.CUSTOM_OPENAI
            val provider = providerRegistry.get(pid)
            provider.fetchModels(apiKey, baseUrl).onSuccess { models ->
                val existing = cachedModelDao.getByProviderAll(providerId).first()
                    .associateBy { it.modelId }
                val entities = models.map { m ->
                    val brand = ModelBrandRegistry.resolve(m.id, ownedBy = m.owned_by, provider = providerId)
                    val displayName = if (brand.brandId != "unknown") {
                        "${brand.displayName} · ${m.id.substringAfterLast("/").take(20)}"
                    } else {
                        m.id.substringAfterLast("/")
                    }
                    val preserved = existing[m.id]
                    CachedModelEntity(
                        modelId = m.id,
                        provider = providerId,
                        displayName = displayName,
                        detectedBrand = brand.brandId,
                        lastFetched = System.currentTimeMillis(),
                        isPinned = preserved?.isPinned ?: false,
                        isHidden = preserved?.isHidden ?: false,
                        contextWindow = preserved?.contextWindow ?: 4096,
                        supportsVision = preserved?.supportsVision ?: false
                    )
                }
                cachedModelDao.upsertAll(entities)
                val refreshed = cachedModelDao.getByProviderAll(providerId).first()
                _state.update {
                    it.copy(
                        models = refreshed,
                        isFetchingModels = false,
                        testResult = "success: 拉取到 ${entities.size} 个模型"
                    )
                }
            }.onFailure { err ->
                _state.update { it.copy(isFetchingModels = false, testResult = "failed: ${err.message ?: "拉取失败"}") }
            }
        }
    }

    private suspend fun persistCurrentSettings(s: ProviderDetailUiState): String {
        val providerId = s.providerId.ifBlank {
            "CUSTOM_" + s.providerName.ifBlank { "PROVIDER" }
                .uppercase()
                .replace(Regex("[^A-Z0-9]"), "_")
                .trim('_')
        }
        apiKeyManager.setKey(providerId, s.apiKey)
        providerConfigDao.upsert(
            ProviderConfigEntity(
                provider = providerId,
                baseUrl = s.baseUrl.trimEnd('/'),
                isCustom = s.isCustom
            )
        )
        return providerId
    }

    fun toggleModelPinned(modelId: String, pinned: Boolean) {
        viewModelScope.launch {
            cachedModelDao.setPinned(modelId, _state.value.providerId, pinned)
            val refreshed = cachedModelDao.getByProviderAll(_state.value.providerId).first()
            _state.update { it.copy(models = refreshed) }
        }
    }

    fun toggleModelHidden(modelId: String, hidden: Boolean) {
        viewModelScope.launch {
            cachedModelDao.setHidden(modelId, _state.value.providerId, hidden)
            val refreshed = cachedModelDao.getByProviderAll(_state.value.providerId).first()
            _state.update { it.copy(models = refreshed) }
        }
    }
}
