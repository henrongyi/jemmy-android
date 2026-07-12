package com.alloy.chat.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alloy.chat.core.database.dao.CachedModelDao
import com.alloy.chat.core.database.dao.ProviderConfigDao
import com.alloy.chat.core.database.entity.CachedModelEntity
import com.alloy.chat.core.database.entity.ProviderConfigEntity
import com.alloy.chat.core.security.ApiKeyManager
import com.alloy.chat.core.brand.ModelBrandRegistry
import com.alloy.chat.core.model.ModelCapabilityInference
import com.alloy.chat.ai.providers.ProviderRegistry
import com.alloy.chat.domain.model.ChatMessage
import com.alloy.chat.domain.model.ChatRequest
import com.alloy.chat.domain.model.ChatTool
import com.alloy.chat.domain.model.ChatToolFunction
import com.alloy.chat.domain.model.ProviderId
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.util.Locale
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
    val protocolType: String = "openai",
    val probingModelIds: Set<String> = emptySet(),
    val modelProbeStatus: Map<String, String> = emptyMap()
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

    fun save(onSaved: (() -> Unit)? = null) {
        viewModelScope.launch {
            val providerId = persistCurrentSettings(_state.value)
            _state.update { it.copy(providerId = providerId) }
            onSaved?.invoke()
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
                    val inferred = ModelCapabilityInference.infer(providerId, m.id)
                    CachedModelEntity(
                        modelId = m.id,
                        provider = providerId,
                        displayName = displayName,
                        detectedBrand = brand.brandId,
                        lastFetched = System.currentTimeMillis(),
                        isPinned = preserved?.isPinned ?: false,
                        isHidden = preserved?.isHidden ?: false,
                        contextWindow = preserved?.contextWindow ?: 4096,
                        supportsVision = preserved?.supportsVision ?: inferred.supportsVision,
                        serviceType = preserved?.serviceType ?: inferred.serviceType,
                        inputModalities = preserved?.inputModalities ?: inferred.inputModalities,
                        outputModalities = preserved?.outputModalities ?: inferred.outputModalities,
                        abilities = preserved?.abilities ?: inferred.abilities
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
        val existing = providerConfigDao.getById(providerId)
        val allConfigs = providerConfigDao.getAll().first()
        val builtInIndex = ProviderId.entries.indexOfFirst { it.name == providerId }
        val displayOrder = existing?.displayOrder ?: when {
            s.isCustom -> (allConfigs.minOfOrNull { it.displayOrder } ?: 0) - 1
            builtInIndex >= 0 -> 1000 + builtInIndex
            else -> 0
        }
        apiKeyManager.setKey(providerId, s.apiKey)
        providerConfigDao.upsert(
            ProviderConfigEntity(
                provider = providerId,
                baseUrl = s.baseUrl.trimEnd('/'),
                isCustom = s.isCustom,
                displayOrder = displayOrder,
                isEnabled = existing?.isEnabled ?: true,
                lastTestTime = existing?.lastTestTime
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

    fun updateModelServiceType(modelId: String, serviceType: String) {
        viewModelScope.launch {
            val model = _state.value.models.firstOrNull { it.modelId == modelId } ?: return@launch
            persistCapabilities(model.withServiceDefaults(serviceType))
        }
    }

    fun toggleModelInput(modelId: String, modality: String) {
        viewModelScope.launch {
            val model = _state.value.models.firstOrNull { it.modelId == modelId } ?: return@launch
            val next = toggleCsvToken(model.inputModalities, modality)
                .ifBlank { "text" }
                .let { if ("image" in csvSet(it)) ensureCsvToken(it, "text") else it }
            persistCapabilities(model.copy(inputModalities = next, supportsVision = "image" in csvSet(next)))
        }
    }

    fun toggleModelOutput(modelId: String, modality: String) {
        viewModelScope.launch {
            val model = _state.value.models.firstOrNull { it.modelId == modelId } ?: return@launch
            val next = toggleCsvToken(model.outputModalities, modality).ifBlank { "text" }
            persistCapabilities(model.copy(outputModalities = next))
        }
    }

    fun toggleModelAbility(modelId: String, ability: String) {
        viewModelScope.launch {
            val model = _state.value.models.firstOrNull { it.modelId == modelId } ?: return@launch
            persistCapabilities(model.copy(abilities = toggleCsvToken(model.abilities, ability)))
        }
    }

    fun inferModelCapabilities(modelId: String) {
        viewModelScope.launch {
            val model = _state.value.models.firstOrNull { it.modelId == modelId } ?: return@launch
            val inferred = ModelCapabilityInference.infer(_state.value.providerId, model.modelId)
            persistCapabilities(
                model.copy(
                    serviceType = inferred.serviceType,
                    inputModalities = inferred.inputModalities,
                    outputModalities = inferred.outputModalities,
                    abilities = inferred.abilities,
                    supportsVision = inferred.supportsVision
                )
            )
            setProbeStatus(modelId, "已按模型名称重新识别")
        }
    }

    fun probeModelCapabilities(modelId: String) {
        viewModelScope.launch {
            val model = _state.value.models.firstOrNull { it.modelId == modelId } ?: return@launch
            val providerId = persistCurrentSettings(_state.value)
            val apiKey = _state.value.apiKey
            val baseUrl = _state.value.baseUrl
            if (baseUrl.isBlank()) {
                setProbeStatus(modelId, "请先配置 Base URL")
                return@launch
            }
            _state.update { it.copy(probingModelIds = it.probingModelIds + modelId) }
            setProbeStatus(modelId, "正在用低成本请求测试")

            val provider = providerRegistry.getByString(providerId)
            val inferred = ModelCapabilityInference.infer(providerId, model.modelId)
            val input = csvSet(inferred.inputModalities).toMutableSet()
            val output = csvSet(inferred.outputModalities).toMutableSet()
            val abilities = csvSet(inferred.abilities).toMutableSet()
            var serviceType = inferred.serviceType
            var okCount = 0

            if (serviceType !in setOf("chat", "realtime")) {
                persistCapabilities(
                    model.copy(
                        serviceType = serviceType,
                        inputModalities = input.normalizedCsv().ifBlank { "text" },
                        outputModalities = output.normalizedCsv().ifBlank { "text" },
                        abilities = abilities.normalizedCsv(),
                        supportsVision = "image" in input
                    )
                )
                _state.update { it.copy(probingModelIds = it.probingModelIds - modelId) }
                setProbeStatus(
                    modelId,
                    "测试结果：${capabilitySummary(serviceType, input, output, abilities)}。当前客户端未接入 ${serviceType} endpoint 的低成本真实探测，请按供应商文档确认。"
                )
                return@launch
            }

            val textOk = provider.chat(
                ChatRequest(
                    model = model.modelId,
                    messages = listOf(ChatMessage(role = "user", content = "Reply OK only.")),
                    temperature = 0f,
                    max_tokens = 4
                ),
                apiKey,
                baseUrl
            ).isSuccess
            if (textOk) {
                okCount += 1
                if (serviceType in setOf("embedding", "rerank")) serviceType = "chat"
                input += "text"
                output += "text"
            }

            val visionOk = provider.chat(
                ChatRequest(
                    model = model.modelId,
                    messages = listOf(
                        ChatMessage(
                            role = "user",
                            content = "Reply OK if image input is accepted.",
                            attachments = listOf(TINY_PNG_DATA_URI)
                        )
                    ),
                    temperature = 0f,
                    max_tokens = 4
                ),
                apiKey,
                baseUrl
            ).isSuccess
            if (visionOk) {
                okCount += 1
                input += "image"
                abilities += "ocr"
            }

            val toolOk = provider.chat(
                ChatRequest(
                    model = model.modelId,
                    messages = listOf(ChatMessage(role = "user", content = "Use the tool if available; otherwise reply OK.")),
                    temperature = 0f,
                    max_tokens = 8,
                    tools = listOf(capabilityProbeTool())
                ),
                apiKey,
                baseUrl
            ).isSuccess
            if (toolOk) {
                okCount += 1
                abilities += "tool"
            }

            val reasoningOk = provider.chat(
                ChatRequest(
                    model = model.modelId,
                    messages = listOf(ChatMessage(role = "user", content = "Reply OK.")),
                    temperature = 0f,
                    max_tokens = 4,
                    include_reasoning = true,
                    reasoning_effort = "low"
                ),
                apiKey,
                baseUrl
            ).isSuccess
            if (reasoningOk) {
                okCount += 1
                abilities += "reasoning"
            }

            persistCapabilities(
                model.copy(
                    serviceType = serviceType,
                    inputModalities = input.normalizedCsv().ifBlank { "text" },
                    outputModalities = output.normalizedCsv().ifBlank { "text" },
                    abilities = abilities.normalizedCsv(),
                    supportsVision = "image" in input
                )
            )
            _state.update { it.copy(probingModelIds = it.probingModelIds - modelId) }
            setProbeStatus(
                modelId,
                if (okCount > 0) {
                    "测试完成：${capabilitySummary(serviceType, input, output, abilities)}。已根据接口响应更新。"
                } else {
                    "测试未确认：${capabilitySummary(serviceType, input, output, abilities)}。已保留名称识别结果。"
                }
            )
        }
    }

    private suspend fun persistCapabilities(model: CachedModelEntity) {
        cachedModelDao.updateCapabilities(
            modelId = model.modelId,
            provider = _state.value.providerId,
            serviceType = model.serviceType,
            inputModalities = normalizeCsv(model.inputModalities).ifBlank { "text" },
            outputModalities = normalizeCsv(model.outputModalities).ifBlank { "text" },
            abilities = normalizeCsv(model.abilities),
            supportsVision = "image" in csvSet(model.inputModalities)
        )
        val refreshed = cachedModelDao.getByProviderAll(_state.value.providerId).first()
        _state.update { it.copy(models = refreshed) }
    }

    private fun setProbeStatus(modelId: String, status: String) {
        _state.update { it.copy(modelProbeStatus = it.modelProbeStatus + (modelId to status)) }
    }
}

private fun csvSet(value: String): Set<String> =
    value.split(',').map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotBlank() }.toSet()

private fun normalizeCsv(value: String): String = csvSet(value).joinToString(",")

private fun toggleCsvToken(value: String, token: String): String {
    val key = token.trim().lowercase(Locale.ROOT)
    if (key.isBlank()) return normalizeCsv(value)
    val next = csvSet(value).toMutableSet()
    if (!next.add(key)) next.remove(key)
    return next.joinToString(",")
}

private fun ensureCsvToken(value: String, token: String): String {
    val next = csvSet(value).toMutableSet()
    next.add(token.trim().lowercase(Locale.ROOT))
    return next.joinToString(",")
}

private fun CachedModelEntity.withServiceDefaults(serviceType: String): CachedModelEntity {
    val normalizedType = if (serviceType == "image") "image_generation" else serviceType
    val currentInput = csvSet(inputModalities)
    return when (normalizedType) {
        "image_generation" -> copy(
            serviceType = normalizedType,
            inputModalities = if ("image" in currentInput) "text,image" else "text",
            outputModalities = "image",
            abilities = normalizeCsv(abilities),
            supportsVision = "image" in currentInput
        )
        "tts" -> copy(serviceType = normalizedType, inputModalities = "text", outputModalities = "audio", abilities = "tts", supportsVision = false)
        "stt" -> copy(serviceType = normalizedType, inputModalities = "audio", outputModalities = "text", abilities = "stt", supportsVision = false)
        "realtime" -> copy(serviceType = normalizedType, inputModalities = "text,audio", outputModalities = "text,audio", abilities = "realtime,tts,stt", supportsVision = false)
        "embedding" -> copy(serviceType = normalizedType, inputModalities = "text", outputModalities = "embedding", abilities = "", supportsVision = false)
        "rerank" -> copy(serviceType = normalizedType, inputModalities = "text", outputModalities = "score", abilities = "", supportsVision = false)
        else -> copy(
            serviceType = "chat",
            inputModalities = if (inputModalities.isBlank()) "text" else normalizeCsv(inputModalities),
            outputModalities = "text",
            abilities = normalizeCsv(abilities)
        )
    }
}

private fun MutableSet<String>.normalizedCsv(): String =
    map { it.trim().lowercase(Locale.ROOT) }
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString(",")

private fun capabilitySummary(
    serviceType: String,
    input: Set<String>,
    output: Set<String>,
    abilities: Set<String>
): String = buildString {
    append(
        when (serviceType) {
            "image_generation" -> "图像生成"
            "tts" -> "TTS 语音合成"
            "stt" -> "STT 语音识别"
            "realtime" -> "Realtime"
            "embedding" -> "向量"
            "rerank" -> "重排"
            else -> "聊天"
        }
    )
    append("；输入：").append(input.sorted().joinToString("/").ifBlank { "未知" })
    append("；输出：").append(output.sorted().joinToString("/").ifBlank { "未知" })
    if (abilities.isNotEmpty()) append("；能力：").append(abilities.sorted().joinToString("/"))
}

private fun capabilityProbeTool(): ChatTool = ChatTool(
    function = ChatToolFunction(
        name = "capability_probe",
        description = "Return OK for capability detection.",
        parameters = buildJsonObject {
            put("type", "object")
            putJsonObject("properties") {}
        }
    )
)

private const val TINY_PNG_DATA_URI =
    "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/p9sAAAAASUVORK5CYII="
