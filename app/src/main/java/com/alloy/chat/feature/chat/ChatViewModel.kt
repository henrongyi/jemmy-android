package com.alloy.chat.feature.chat

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.speech.tts.TextToSpeech
import android.util.Base64
import android.webkit.WebView
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.qualifiers.ApplicationContext
import com.alloy.chat.AlloyApp
import com.alloy.chat.core.database.dao.CachedModelDao
import com.alloy.chat.core.database.dao.MemoryCardDao
import com.alloy.chat.core.database.dao.ProviderConfigDao
import com.alloy.chat.core.brand.ModelBrandRegistry
import com.alloy.chat.core.datastore.PreferencesManager
import com.alloy.chat.core.datastore.ChatFontPreset
import com.alloy.chat.core.datastore.ReasoningEffort
import com.alloy.chat.core.datastore.SearchServicePreset
import com.alloy.chat.core.security.ApiKeyManager
import com.alloy.chat.core.skills.KimiSkillRegistry
import com.alloy.chat.core.skills.SkillStore
import com.alloy.chat.core.skills.KimiSkill
import com.alloy.chat.ai.providers.ProviderRegistry
import com.alloy.chat.domain.model.*
import com.alloy.chat.domain.repository.ChatRepository
import com.alloy.chat.domain.repository.ConversationRepository
import com.alloy.chat.feature.export.ExportEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Credentials
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.jsoup.Jsoup
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder
import java.net.URLConnection
import java.nio.charset.Charset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.LinkedHashMap
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream
import javax.inject.Inject
import kotlin.coroutines.resume

data class ModelOption(
    val provider: String,
    val modelId: String,
    val displayName: String,
    val providerLabel: String
)
private data class NetworkContext(
    val promptText: String = "",
    val traceText: String = "",
    val sourceCount: Int = 0,
    val query: String = "",
    val service: String = "",
    val searchedAt: String = "",
    val sources: List<NetworkSourceItem> = emptyList()
)
private data class WorkspaceContext(val promptText: String = "", val traceText: String = "")
data class WorkspaceWritePreview(val path: String, val preview: String)
data class WorkspaceDeletePreview(val path: String)
data class WorkspaceDownloadPreview(val url: String, val path: String, val estimatedSizeBytes: Long? = null)
data class SkillInstallPreview(val name: String, val description: String, val sourceUrl: String, val promptPreview: String)
data class ChatAttachmentInfo(val uri: String, val label: String)
private data class WebSource(val title: String, val url: String, val snippet: String = "", val provider: String = "")
private data class SearchProviderPlan(
    val preset: SearchServicePreset?,
    val label: String,
    val unavailableReason: String? = null,
    val fetch: suspend () -> List<WebSource> = { emptyList() }
)
private data class NetworkSourceItem(
    val id: String,
    val title: String,
    val url: String,
    val domain: String,
    val text: String
)
private data class SearchRequest(
    val query: String,
    val topic: String = "general",
    val purpose: String = ""
)
private data class StreamAttemptResult(
    val ok: Boolean,
    val toolCalls: List<ChatToolCall>,
    val error: String = ""
)
private data class SilentCompletionResult(
    val ok: Boolean,
    val text: String,
    val thoughts: String = "",
    val error: String = ""
)
private data class SearchAgentPlan(
    val shouldSearch: Boolean,
    val reason: String = "",
    val queries: List<SearchRequest> = emptyList()
)
private data class ToolExecutionResult(val message: ChatMessage, val traceText: String = "")
private data class WorkspaceWriteAction(val path: String, val body: String)
private data class WorkspaceDownloadAction(val url: String, val path: String, val estimatedSizeBytes: Long?)
private data class ParsedAssistantActions(
    val cleanContent: String,
    val traceText: String,
    val writes: List<WorkspaceWriteAction> = emptyList(),
    val deletes: List<String> = emptyList(),
    val downloads: List<WorkspaceDownloadAction> = emptyList(),
    val skills: List<KimiSkill> = emptyList()
)

private const val MAX_SKILL_DOWNLOAD_BYTES = 512L * 1024L
private const val MAX_DIRECT_SKILLS = 32
private const val SEARCH_PROVIDER_TIMEOUT_MS = 5_500L
private const val SEARCH_DIRECT_URL_TIMEOUT_MS = 4_500L

data class ChatUiState(
    val messages: List<Message> = emptyList(),
    val currentProvider: String = "",
    val currentModel: String = "",
    val availableModels: List<ModelOption> = emptyList(),
    val isStreaming: Boolean = false,
    val streamingContent: String = "",
    val error: String? = null,
    val isLoadingModels: Boolean = false,
    val pendingInput: String = "",
    val draftAttachments: List<String> = emptyList(),
    val networkEnabled: Boolean = true,
    val searchServicePreset: SearchServicePreset = SearchServicePreset.BING,
    val searchResultSize: Int = 5,
    val searchTavilyApiKey: String = "",
    val searchBraveApiKey: String = "",
    val searchSearxngUrl: String = "",
    val searchSearxngUsername: String = "",
    val searchSearxngPassword: String = "",
    val conversationTitle: String = "新对话",
    val conversationPinned: Boolean = false,
    val showReasoning: Boolean = true,
    val reasoningEffort: ReasoningEffort = ReasoningEffort.OFF,
    val showSearchTrace: Boolean = true,
    val enableMessageGenerationHapticEffect: Boolean = false,
    val enableModelMemoryTool: Boolean = true,
    val enableRecentChatsReference: Boolean = true,
    val enablePromptInjection: Boolean = false,
    val promptInjectionText: String = "",
    val globalInstruction: String = "",
    val workspaceUri: String = "",
    val userName: String = "",
    val userAvatarUri: String = "",
    val enableLatex: Boolean = true,
    val isIncognito: Boolean = false,
    val chatFontPreset: ChatFontPreset = ChatFontPreset.SANS,
    val chatFontSizePercent: Int = 100,
    val customChatFontUri: String = "",
    val pendingWorkspaceWrites: List<WorkspaceWritePreview> = emptyList(),
    val pendingWorkspaceDeletes: List<WorkspaceDeletePreview> = emptyList(),
    val pendingWorkspaceDownloads: List<WorkspaceDownloadPreview> = emptyList(),
    val pendingSkillInstalls: List<SkillInstallPreview> = emptyList(),
    val uploadedFiles: List<ChatAttachmentInfo> = emptyList(),
    val workspaceWriteNotice: String = ""
)

@HiltViewModel
class ChatViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    savedStateHandle: SavedStateHandle,
    private val chatRepository: ChatRepository,
    private val conversationRepository: ConversationRepository,
    private val configDao: ProviderConfigDao,
    private val cachedModelDao: CachedModelDao,
    private val memoryCardDao: MemoryCardDao,
    private val prefsManager: PreferencesManager,
    private val apiKeyManager: ApiKeyManager,
    private val providerRegistry: ProviderRegistry,
    private val exportEngine: ExportEngine,
    private val skillStore: SkillStore,
    private val client: OkHttpClient,
    private val json: Json
) : ViewModel() {
    private val appScope = (context.applicationContext as? AlloyApp)?.applicationScope ?: viewModelScope

    private val conversationId: Long = savedStateHandle.get<Long>("conversationId") ?: error("conversationId required")
    private val initialText: String? = savedStateHandle.get<String>("initialText")
    private var initialTextConsumed: Boolean = savedStateHandle.get<Boolean>("initialTextConsumed") ?: false
    private val navProvider: String? = savedStateHandle.get<String>("provider")
    private val navModelId: String? = savedStateHandle.get<String>("modelId")
    private val isIncognito: Boolean = savedStateHandle.get<Boolean>("incognito") ?: false
    private val navAttachments: List<String> = savedStateHandle.get<String>("attachments")
        ?.split('\n')
        ?.map { it.trim() }
        ?.filter { it.isNotBlank() }
        .orEmpty()

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var streamJob: Job? = null
    private var pendingWorkspaceWritePayloads: List<WorkspaceWriteAction> = emptyList()
    private var pendingWorkspaceDeletePayloads: List<String> = emptyList()
    private var pendingWorkspaceDownloadPayloads: List<WorkspaceDownloadAction> = emptyList()
    private var pendingSkillInstallPayloads: List<KimiSkill> = emptyList()
    private var pendingWorkspaceAssistantId: Long? = null
    private var pendingWorkspaceAssistantContent: String = ""
    private var pendingWorkspaceAssistantReasoning: String = ""
    private var activeRequestId: Long = 0L
    private var currentAssistantMessageId: Long? = null
    private val webClient: OkHttpClient = client.newBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .callTimeout(14, TimeUnit.SECONDS)
        .build()
    private val searchClient: OkHttpClient = client.newBuilder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .writeTimeout(4, TimeUnit.SECONDS)
        .callTimeout(6, TimeUnit.SECONDS)
        .build()
    private val downloadClient: OkHttpClient = client.newBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .build()
    private var tts: TextToSpeech? = null

    fun initialScrollPosition(): Pair<Int, Int> = synchronized(scrollPositions) {
        scrollPositions[conversationId] ?: (0 to 0)
    }

    fun saveScrollPosition(index: Int, offset: Int) {
        synchronized(scrollPositions) {
            scrollPositions[conversationId] = index to offset
        }
    }

    companion object {
        private val scrollPositions = object : LinkedHashMap<Long, Pair<Int, Int>>(40, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Pair<Int, Int>>?): Boolean = size > 40
        }
        private val activeGenerationJobs = mutableMapOf<Long, Job>()
    }

    init {
        viewModelScope.launch {
            _uiState.update { it.copy(isIncognito = isIncognito) }
            launch {
                prefsManager.showSearch.collect { enabled ->
                    _uiState.update { it.copy(networkEnabled = enabled) }
                }
            }
            launch {
                prefsManager.searchServicePreset.collect { preset ->
                    _uiState.update { it.copy(searchServicePreset = preset) }
                }
            }
            launch {
                prefsManager.searchResultSize.collect { size ->
                    _uiState.update { it.copy(searchResultSize = size) }
                }
            }
            launch {
                prefsManager.searchTavilyApiKey.collect { key ->
                    _uiState.update { it.copy(searchTavilyApiKey = key) }
                }
            }
            launch {
                prefsManager.searchBraveApiKey.collect { key ->
                    _uiState.update { it.copy(searchBraveApiKey = key) }
                }
            }
            launch {
                prefsManager.searchSearxngUrl.collect { url ->
                    _uiState.update { it.copy(searchSearxngUrl = url) }
                }
            }
            launch {
                prefsManager.searchSearxngUsername.collect { username ->
                    _uiState.update { it.copy(searchSearxngUsername = username) }
                }
            }
            launch {
                prefsManager.searchSearxngPassword.collect { password ->
                    _uiState.update { it.copy(searchSearxngPassword = password) }
                }
            }
            launch {
                prefsManager.showReasoning.collect { enabled ->
                    _uiState.update { it.copy(showReasoning = enabled) }
                }
            }
            launch {
                prefsManager.reasoningEffort.collect { effort ->
                    _uiState.update { it.copy(reasoningEffort = effort) }
                }
            }
            launch {
                prefsManager.showSearchTrace.collect { enabled ->
                    _uiState.update { it.copy(showSearchTrace = enabled) }
                }
            }
            launch {
                prefsManager.enableMessageGenerationHapticEffect.collect { enabled ->
                    _uiState.update { it.copy(enableMessageGenerationHapticEffect = enabled) }
                }
            }
            launch {
                prefsManager.enableModelMemoryTool.collect { enabled ->
                    _uiState.update { it.copy(enableModelMemoryTool = enabled) }
                }
            }
            launch {
                prefsManager.enableRecentChatsReference.collect { enabled ->
                    _uiState.update { it.copy(enableRecentChatsReference = enabled) }
                }
            }
            launch {
                prefsManager.enablePromptInjection.collect { enabled ->
                    _uiState.update { it.copy(enablePromptInjection = enabled) }
                }
            }
            launch {
                prefsManager.promptInjectionText.collect { text ->
                    _uiState.update { it.copy(promptInjectionText = text) }
                }
            }
            launch {
                prefsManager.globalInstruction.collect { instruction ->
                    _uiState.update { it.copy(globalInstruction = instruction) }
                }
            }
            launch {
                prefsManager.workspaceUri.collect { uri ->
                    _uiState.update { it.copy(workspaceUri = uri) }
                }
            }
            launch {
                prefsManager.userName.collect { name ->
                    _uiState.update { it.copy(userName = name) }
                }
            }
            launch {
                prefsManager.userAvatarUri.collect { uri ->
                    _uiState.update { it.copy(userAvatarUri = uri) }
                }
            }
            launch {
                prefsManager.enableLatex.collect { enabled ->
                    _uiState.update { it.copy(enableLatex = enabled) }
                }
            }
            launch {
                prefsManager.chatFontPreset.collect { preset ->
                    _uiState.update { it.copy(chatFontPreset = preset) }
                }
            }
            launch {
                prefsManager.chatFontSizePercent.collect { percent ->
                    _uiState.update { it.copy(chatFontSizePercent = percent) }
                }
            }
            launch {
                prefsManager.customChatFontUri.collect { uri ->
                    _uiState.update { it.copy(customChatFontUri = uri) }
                }
            }
            launch {
                combine(
                    configDao.getAll(),
                    cachedModelDao.getAllVisible()
                ) { configs, visible ->
                    configs.filter { it.isEnabled } to visible
                }.collect { (configs, visible) ->
                    rebuildAvailableModels(configs, visible)
                }
            }
            // 1. 先开始监听消息 Flow（这是热流，越早开始越好）
            launch {
                conversationRepository.getMessages(conversationId).collect { msgs ->
                    _uiState.update {
                        it.copy(
                            messages = msgs,
                            isStreaming = streamJob?.isActive == true || msgs.any { msg -> msg.isStreaming },
                            uploadedFiles = msgs
                                .flatMap { msg -> msg.attachments }
                                .distinct()
                                .map { uri -> ChatAttachmentInfo(uri, context.safeAttachmentLabel(uri)) }
                        )
                    }
                }
            }

            // 2. 加载对话基本信息
            val conv = conversationRepository.getById(conversationId)
            val defaultProvider = prefsManager.defaultProvider.first()
            val defaultModel = prefsManager.defaultModel.first()
            var provider = conv?.modelProvider?.takeIf { it.isNotBlank() }
                ?: navProvider?.takeIf { it.isNotBlank() }
                ?: defaultProvider
            var modelId = conv?.modelId?.takeIf { it.isNotBlank() }
                ?: navModelId?.takeIf { it.isNotBlank() }
                ?: defaultModel

            // 空对话也要立即落库默认模型，避免重启后又回到列表第一个模型。
            if (conv != null && (
                    navProvider != null ||
                    navModelId != null ||
                    conv.modelProvider.isNullOrBlank() ||
                    conv.modelId.isNullOrBlank()
                )
            ) {
                if (provider.isNotBlank() && modelId.isNotBlank()) {
                    conversationRepository.updateModel(conversationId, provider, modelId)
                }
            }

            _uiState.update { it.copy(currentProvider = provider, currentModel = modelId) }
            refreshConversationMeta()

            // 3. 首次触发模型同步
            loadModelsForProviderSuspending(provider)

            // 4. 处理首页带入的首条输入。文本或附件任一存在都应触发发送。
            val existingMessagesForInitialInput = conversationRepository.getMessagesOnce(conversationId)
            val initialContent = initialText.orEmpty()
            val hasInitialInput = initialContent.isNotBlank() || navAttachments.isNotEmpty()
            val canConsumeInitialInput = !initialTextConsumed &&
                existingMessagesForInitialInput.isEmpty() &&
                hasInitialInput
            if (navAttachments.isNotEmpty() && canConsumeInitialInput) {
                _uiState.update { it.copy(draftAttachments = navAttachments.distinct()) }
            }
            if (hasInitialInput) {
                savedStateHandle["initialTextConsumed"] = true
                savedStateHandle["initialText"] = null
                savedStateHandle["attachments"] = null
                initialTextConsumed = true
                if (!canConsumeInitialInput) {
                    return@launch
                }
                val current = _uiState.value
                if (current.currentProvider.isNotBlank() && current.currentModel.isNotBlank()) {
                    // 延迟一帧确保 UI 已准备好
                    delay(200)
                    val sent = sendMessage(initialContent, navAttachments)
                    // 如果发送失败（如 apiKey 为空），保留到 pendingInput 让用户手动重试
                    if (!sent) {
                        _uiState.update { it.copy(pendingInput = initialContent, draftAttachments = navAttachments.distinct()) }
                    }
                } else {
                    _uiState.update { it.copy(pendingInput = initialContent, draftAttachments = navAttachments.distinct()) }
                }
            }
        }
    }

    private suspend fun loadModelsForProviderSuspending(provider: String) {
        _uiState.update { it.copy(isLoadingModels = true) }
        try {
            val configs = configDao.getAll().first()
            val visible = cachedModelDao.getAllVisible().first()
            rebuildAvailableModels(configs, visible)
            _uiState.update { it.copy(isLoadingModels = false) }
        } catch (e: Exception) {
            _uiState.update { it.copy(isLoadingModels = false, error = "加载模型失败: ${e.message}") }
        }
    }

    private suspend fun rebuildAvailableModels(
        configs: List<com.alloy.chat.core.database.entity.ProviderConfigEntity>,
        visibleModels: List<com.alloy.chat.core.database.entity.CachedModelEntity>
    ) {
        val enabledProviders = configs.filter { it.isEnabled }.map { it.provider }.toSet()
        val providerLabels = configs.associate { it.provider to providerDisplayLabel(it.provider) }
        val allModels = visibleModels
            .filter { it.provider in enabledProviders }
            .map {
                val brand = ModelBrandRegistry.getBrand(it.detectedBrand)
                val label = if (brand.brandId != "unknown" && it.detectedBrand.isNotBlank()) {
                    "${brand.shortName} · ${it.displayName.substringAfterLast("·").trim().takeIf { s -> s.isNotBlank() } ?: it.displayName}"
                } else it.displayName
                ModelOption(
                    provider = it.provider,
                    modelId = it.modelId,
                    displayName = label,
                    providerLabel = providerLabels[it.provider] ?: providerDisplayLabel(it.provider)
                )
            }
            .distinctBy { "${it.provider}:${it.modelId}" }

        val finalModels = if (allModels.isEmpty()) {
            listOf(ModelOption("", "", "请先在设置中配置 API 提供商", ""))
        } else allModels

        val cur = _uiState.value
        if (cur.currentProvider.isBlank() || cur.currentModel.isBlank() ||
            finalModels.none { it.provider == cur.currentProvider && it.modelId == cur.currentModel }) {
            val defaultProvider = prefsManager.defaultProvider.first()
            val defaultModel = prefsManager.defaultModel.first()
            val first = finalModels.firstOrNull { it.provider == defaultProvider && it.modelId == defaultModel }
                ?: finalModels.firstOrNull { it.provider.isNotBlank() }
            if (first != null) {
                _uiState.update { it.copy(currentProvider = first.provider, currentModel = first.modelId, availableModels = finalModels) }
                conversationRepository.updateModel(conversationId, first.provider, first.modelId)
                return
            }
        }
        _uiState.update { it.copy(availableModels = finalModels) }
    }

    fun refreshModels() {
        viewModelScope.launch { loadModelsForProviderSuspending(_uiState.value.currentProvider) }
    }

    private suspend fun refreshConversationMeta() {
        val conv = conversationRepository.getById(conversationId)
        _uiState.update {
            it.copy(
                conversationTitle = conv?.title?.ifBlank { "新对话" } ?: "新对话",
                conversationPinned = conv?.isPinned == true
            )
        }
    }

    fun switchModel(provider: String, modelId: String) {
        _uiState.update { it.copy(currentProvider = provider, currentModel = modelId) }
        viewModelScope.launch {
            conversationRepository.updateModel(conversationId, provider, modelId)
            prefsManager.setDefaultProvider(provider)
            prefsManager.setDefaultModel(modelId)
        }
    }

    fun consumePendingInput(): String? {
        val text = _uiState.value.pendingInput
        if (text.isNotBlank()) {
            _uiState.update { it.copy(pendingInput = "") }
            return text
        }
        return null
    }

    fun setDraftAttachments(uris: List<String>) {
        uris.forEach { uriStr ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    Uri.parse(uriStr),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
        _uiState.update { it.copy(draftAttachments = uris) }
    }

    fun sendMessage(
        content: String,
        attachments: List<String> = emptyList(),
        editTargetId: Long? = null
    ): Boolean {
        if (_uiState.value.isStreaming) return false

        val state = _uiState.value
        if (state.currentProvider.isBlank()) {
            _uiState.update { it.copy(error = "请先选择一个模型") }
            return false
        }
        val apiKey = apiKeyManager.getKey(state.currentProvider) ?: ""
        val selectedProviderId = runCatching { ProviderId.valueOf(state.currentProvider) }.getOrNull()
        val allowBlankApiKey = selectedProviderId == ProviderId.OLLAMA ||
            selectedProviderId == ProviderId.CUSTOM_OPENAI ||
            state.currentProvider.startsWith("CUSTOM_")
        if (apiKey.isBlank() && !allowBlankApiKey) {
            _uiState.update { it.copy(error = "请先在设置中配置 ${state.currentProvider} 的 API Key") }
            return false
        }

        synchronized(activeGenerationJobs) {
            activeGenerationJobs.remove(conversationId)?.cancel()
        }
        streamJob?.cancel()
        val requestId = activeRequestId + 1
        activeRequestId = requestId

        val generationJob = appScope.launch {
            val config = configDao.getById(state.currentProvider)
            val pid = runCatching { ProviderId.valueOf(state.currentProvider) }.getOrNull()
            val baseUrl = pid?.effectiveBaseUrl(config?.baseUrl)
                ?: config?.baseUrl.orEmpty().trimEnd('/')
            if (baseUrl.isBlank()) {
                _uiState.update { it.copy(error = "无法获取 ${state.currentProvider} 的 API 地址") }
                return@launch
            }

            val initialMessages = _uiState.value.messages
            val editIndex = editTargetId?.let { id -> initialMessages.indexOfFirst { it.id == id } } ?: -1
            val editUser = initialMessages.getOrNull(editIndex)
                ?.takeIf { editIndex >= 0 && it.role == MessageRole.USER }
            val existingEditReply = editUser?.let {
                initialMessages.getOrNull(editIndex + 1)?.takeIf { next -> next.role == MessageRole.ASSISTANT }
            }
            val previousMessages = if (editUser != null) initialMessages.take(editIndex) else initialMessages
            val userMsg = (editUser ?: Message(
                conversationId = conversationId,
                role = MessageRole.USER,
                content = content,
                modelProvider = state.currentProvider,
                modelId = state.currentModel,
                attachments = attachments,
                parts = fallbackMessageParts(content = content, reasoning = "", attachments = attachments)
            )).copy(
                content = content,
                modelProvider = state.currentProvider,
                modelId = state.currentModel,
                attachments = attachments,
                parts = fallbackMessageParts(content = content, reasoning = "", attachments = attachments)
            )
            if (editUser != null) {
                conversationRepository.updateMessage(userMsg)
            } else {
                conversationRepository.insertMessage(userMsg)
            }

            // 自动生成对话标题（首次发送时）
            val conv = conversationRepository.getById(conversationId)
            if (conv != null && (conv.title.isBlank() || conv.title == "新对话")) {
                val baseTitle = content.trim().replace("\\s+".toRegex(), " ").ifBlank {
                    when {
                        attachments.any { context.guessAttachmentMime(Uri.parse(it), context.safeAttachmentLabel(it), ByteArray(0)).startsWith("image/") } -> "图片提问"
                        attachments.isNotEmpty() -> "文件提问"
                        else -> "新对话"
                    }
                }
                val newTitle = baseTitle.take(24).let { if (baseTitle.length > 24) "$it..." else it }
                conversationRepository.updateTitle(conversationId, newTitle)
                refreshConversationMeta()
            }

            // 先落库用户消息和 AI 占位消息，联网/附件处理较慢时 UI 也能立即反馈。
            conversationRepository.updateTimestamp(conversationId)
            val assistantPlaceholder = Message(
                id = existingEditReply?.id ?: 0L,
                conversationId = conversationId,
                role = MessageRole.ASSISTANT,
                content = "",
                reasoning = "",
                isStreaming = true,
                createdAt = existingEditReply?.createdAt ?: run {
                    val nextAfterUser = initialMessages.getOrNull(editIndex + 1)
                    val candidate = userMsg.createdAt + 1
                    val nextCreatedAt = nextAfterUser?.createdAt
                    if (nextCreatedAt != null && nextCreatedAt > candidate) candidate else candidate
                },
                modelProvider = state.currentProvider,
                modelId = state.currentModel,
                parts = emptyList()
            )
            val assistantId = if (existingEditReply != null) {
                conversationRepository.updateMessage(assistantPlaceholder)
                existingEditReply.id
            } else {
                conversationRepository.insertMessage(assistantPlaceholder)
            }
            currentAssistantMessageId = assistantId
            fun isActiveRequest(): Boolean = activeRequestId == requestId && currentAssistantMessageId == assistantId
            _uiState.update { it.copy(isStreaming = true, streamingContent = "", error = null) }

            maybeDirectSkillInstallActions(content)?.let { skills ->
                pendingSkillInstallPayloads = skills
                pendingWorkspaceAssistantId = assistantId
                pendingWorkspaceAssistantContent = "已识别到 Skill 安装请求。请确认后，我会把这些 Skill 安装到本机并在后续对话中启用。"
                pendingWorkspaceAssistantReasoning = "直接安装 Skills\n来源：${extractUrls(content).firstOrNull().orEmpty()}\n数量：${skills.size}"
                conversationRepository.finalizeStreaming(
                    assistantId,
                    pendingWorkspaceAssistantContent,
                    pendingWorkspaceAssistantReasoning,
                    parts = fallbackMessageParts(
                        content = pendingWorkspaceAssistantContent,
                        reasoning = pendingWorkspaceAssistantReasoning,
                        attachments = emptyList(),
                        isStreaming = false
                    )
                )
                publishPendingActions()
                _uiState.update { it.copy(isStreaming = false) }
                currentAssistantMessageId = null
                return@launch
            }

            maybeDirectDownloadAction(content)?.let { action ->
                pendingWorkspaceDownloadPayloads = listOf(action)
                pendingWorkspaceAssistantId = assistantId
                pendingWorkspaceAssistantContent = "已识别到下载请求。请确认后，我会把文件下载到工作目录：`${action.path}`。"
                pendingWorkspaceAssistantReasoning = "直接下载\nURL：${action.url}\n估算大小：${formatBytes(action.estimatedSizeBytes)}"
                conversationRepository.finalizeStreaming(
                    assistantId,
                    pendingWorkspaceAssistantContent,
                    pendingWorkspaceAssistantReasoning,
                    parts = fallbackMessageParts(
                        content = pendingWorkspaceAssistantContent,
                        reasoning = pendingWorkspaceAssistantReasoning,
                        attachments = emptyList(),
                        isStreaming = false
                    )
                )
                publishPendingActions()
                _uiState.update { it.copy(isStreaming = false) }
                currentAssistantMessageId = null
                return@launch
            }

            val (rawImages, rawFileNoteText) = buildAttachmentPayloads(attachments)
            val currentModelCanReadImages = modelSupportsVision(state.currentProvider, state.currentModel)
            val auxiliaryImageNote = if (rawImages.isNotEmpty() && !currentModelCanReadImages) {
                describeImagesWithAuxiliaryModel(
                    images = rawImages,
                    question = content,
                    currentProvider = state.currentProvider,
                    currentModel = state.currentModel
                )
            } else {
                ""
            }
            val currentImages = if (currentModelCanReadImages) rawImages else emptyList()
            val fileNoteText = listOf(rawFileNoteText, auxiliaryImageNote)
                .filter { it.isNotBlank() }
                .joinToString("\n\n")
            val enabledSkills = skillStore.getEnabledSkills()
            val activeSkill = KimiSkillRegistry.resolve(content, enabledSkills)
            val workspaceContext = runCatching { buildWorkspaceContext(content) }
                .getOrElse { WorkspaceContext(traceText = "工作目录\n状态：准备失败：${it.message ?: "未知错误"}") }
            if (!isActiveRequest()) {
                conversationRepository.deleteMessage(assistantId)
                return@launch
            }
            val finalUserContent = buildString {
                append(content)
                if (currentImages.isNotEmpty()) {
                    append("\n\n[用户已附加 ${currentImages.size} 张图片，图片数据已经作为多模态输入传入本轮请求。请直接观察图片内容并回答，不要声称没有收到图片。]")
                }
                if (fileNoteText.isNotBlank()) {
                    append("\n\n[用户附加文件内容摘录]\n")
                    append(fileNoteText)
                }
                if (workspaceContext.promptText.isNotBlank()) {
                    append("\n\n[基米说工作目录上下文]\n")
                    append(workspaceContext.promptText)
                }
            }
            val skillTrace = activeSkill?.let { "Skill\n已启用：${it.name}\n${it.description}" }.orEmpty()
            val initialReasoning = listOf(skillTrace, workspaceContext.traceText)
                .filter { it.isNotBlank() }
                .joinToString("\n\n")
            if (initialReasoning.isNotBlank()) {
                conversationRepository.updateMessageContent(
                    assistantId,
                    "",
                    initialReasoning,
                    parts = fallbackMessageParts(
                        content = "",
                        reasoning = initialReasoning,
                        attachments = emptyList(),
                        isStreaming = true
                    )
                )
            }

            val memoryCards = memoryCardDao.getEnabled().first()
            val systemPrompt = buildString {
                append("当前客户端正在调用的模型标识：provider=${state.currentProvider}, model=${state.currentModel}。\n")
                append("当用户询问当前模型名称、编号、模型身份或上游模型时，请如实回答这个客户端收到的模型标识；如果不知道真实上游内部编号，请明确说明不知道，不要拒绝或装作无法回答。\n\n")
                append("当前思考深度：${state.reasoningEffort.promptLabel()}。\n\n")
                append("你运行在基米说 App 中，具备受限工作目录、联网搜索、网页读取和本地工具能力。\n")
                append("当用户明确要求创建或修改文件时，你可以在最终回答末尾输出动作块：<workspace_write path=\"相对路径/文件名.txt\">文件完整内容</workspace_write>。\n")
                append("当用户明确要求删除工作目录内文件时，你可以输出：<workspace_delete path=\"相对路径/文件名.txt\"/>。\n")
                append("当用户明确要求下载网络文件到工作目录时，你可以输出：<workspace_download url=\"https://...\" path=\"相对路径/文件名.ext\"/>。客户端会先估算大小并要求用户确认，确认前不得声称已下载。\n")
                append("不要请求 shell 权限，不要越过客户端提供的工作目录上下文。\n\n")
                append("基米说默认使用 Markdown 渲染所有助手消息。请始终用清晰 Markdown 输出：标题、列表、表格、代码块、引用块和必要的 LaTeX。Markdown 是默认消息格式，不是 Skill，也无需调用任何工具来启用。\n\n")
                if (_uiState.value.networkEnabled) {
                    append("联网搜索已开启。你有客户端工具 search_web 和 scrape_web。\n")
                    append("联网开启不等于每个问题都要搜索；稳定常识、普通聊天、翻译、写作、数学/代码推理、用户观点类问题请直接回答。\n")
                    append("需要事实核验或最新信息时生成精准关键词，必要时多轮搜索或读取网页；使用来源时按 [citation,domain](source-id) 引用，不确定就说明缺口。\n")
                    if (!supportsNativeClientTools(state.currentProvider)) {
                        append("如果当前模型环境不支持工具调用，可输出兼容动作：<search_web query=\"精准搜索关键词\"/>。\n")
                    }
                    append("\n")
                } else {
                    append("联网搜索未开启；不要输出 search_web 动作，也不要假装已经搜索。\n\n")
                }
                append("基米说支持手机端 Skills。当前已启用 Skills：\n")
                append(KimiSkillRegistry.summary(enabledSkills).ifBlank { "（无）" })
                append("\n\n")
                if (_uiState.value.userName.isNotBlank()) {
                    append("用户希望你在自然需要称呼对方时称呼 TA 为：${_uiState.value.userName.trim()}。不要每次回复都刻意重复称呼；只在语境自然时使用。\n\n")
                }
                append("如果现有 Skills 不足以完成任务，你可以申请安装新 Skill，但必须输出动作块：<skill_install name=\"名称\" description=\"说明\" keywords=\"关键词1,关键词2\" source_url=\"可选来源\">Skill 的完整系统指令</skill_install>。客户端会展示给用户确认，确认后才安装。\n")
                append("\n\n")
                activeSkill?.let { skill ->
                    append("本轮已启用 Skill：${skill.name}\n")
                    append(skill.systemPrompt)
                    append("\n\n")
                }
                if (_uiState.value.globalInstruction.isNotBlank()) {
                    append("以下是用户设置的全局指令，所有对话和所有模型都必须优先遵守：\n")
                    append(_uiState.value.globalInstruction.trim())
                    append("\n\n")
                }
                if (_uiState.value.enablePromptInjection && _uiState.value.promptInjectionText.isNotBlank()) {
                    append("以下是用户启用的提示词注入。它是本机配置的长期行为规则：\n")
                    append(_uiState.value.promptInjectionText.trim())
                    append("\n\n")
                }
                if (memoryCards.isNotEmpty()) {
                    append("**Memories**\n")
                    append("These are memories stored locally that you can reference in future conversations.\n")
                    append(memoryCards.joinToString("\n") { "- id=${it.id}; ${it.key}: ${it.value}" })
                    append("\n\n")
                }
                if (_uiState.value.enableRecentChatsReference) {
                    val recentChats = conversationRepository.getAllConversations()
                        .first()
                        .filter { it.id != conversationId }
                        .take(10)
                    if (recentChats.isNotEmpty()) {
                        append("**Recent Chats**\n")
                        append("These are some recent conversations. Use them only to infer user preferences, not as guaranteed facts:\n")
                        recentChats.forEach {
                            append("- ${it.title.ifBlank { "未命名对话" }}; updated=${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(it.updatedAt))}\n")
                        }
                        append("\n")
                    }
                }
            }

            // 辅助函数：将 Message 的 URI attachments 转为 Base64 data URI
            fun messageToChatMessage(msg: Message): ChatMessage {
                val (images, fileNotes) = buildAttachmentPayloads(msg.attachments)
                val contentWithFiles = if (fileNotes.isNotBlank()) {
                    "${msg.content}\n\n[用户附加文件内容摘录]\n$fileNotes"
                } else {
                    msg.content
                }
                return ChatMessage(
                    msg.role.name.lowercase(),
                    contentWithFiles,
                    if (currentModelCanReadImages) images else emptyList()
                )
            }

            val history = previousMessages.filter { (it.content.isNotBlank() || it.attachments.isNotEmpty()) && !it.isStreaming }
                .map { messageToChatMessage(it) } + ChatMessage("user", finalUserContent, currentImages)

            val generationSession = ChatGenerationSession(initialReasoning)
            val contentBuilder = generationSession.contentBuilder
            val reasoningBuilder = generationSession.reasoningBuilder
            var workspaceWritesApplied = false
            var responseFinalized = false

            suspend fun persistAssistantDraft() {
                conversationRepository.updateMessageContent(
                    assistantId,
                    contentBuilder.toString(),
                    reasoningBuilder.toString(),
                    parts = generationSession.parts(isStreaming = true)
                )
            }

            suspend fun finalizeAssistantDraft(content: String, reasoning: String = reasoningBuilder.toString()) {
                val parts = if (content == contentBuilder.toString() && reasoning == reasoningBuilder.toString()) {
                    generationSession.parts(isStreaming = false)
                } else {
                    fallbackMessageParts(
                        content = content,
                        reasoning = reasoning,
                        attachments = emptyList(),
                        isStreaming = false
                    )
                }
                conversationRepository.finalizeStreaming(
                    assistantId,
                    content,
                    reasoning,
                    parts = parts
                )
            }

            val generationRunner = GenerationStreamRunner(
                chatRepository = chatRepository,
                config = GenerationStreamConfig(
                    providerId = state.currentProvider,
                    modelId = state.currentModel,
                    apiKey = apiKey,
                    baseUrl = baseUrl,
                    reasoningEffort = state.reasoningEffort,
                    isActive = { isActiveRequest() },
                    humanizeError = ::humanizeChatError
                )
            )

            suspend fun streamIntoBuilders(
                messagesToSend: List<ChatMessage>,
                prompt: String,
                tools: List<ChatTool> = emptyList(),
                resetVisibleContent: Boolean = false,
                finalizeOnError: Boolean = true
            ): StreamAttemptResult {
                val result = generationRunner.streamInto(
                    messagesToSend = messagesToSend,
                    prompt = prompt,
                    session = generationSession,
                    tools = tools,
                    resetVisibleContent = resetVisibleContent,
                    onPersist = { persistAssistantDraft() },
                    onError = { readableError ->
                        if (finalizeOnError) {
                            responseFinalized = true
                            val errContent = if (contentBuilder.isNotEmpty()) {
                                "${contentBuilder}\n\n请求失败：$readableError"
                            } else {
                                "请求失败：$readableError"
                            }
                            finalizeAssistantDraft(errContent)
                            _uiState.update { it.copy(isStreaming = false, error = readableError) }
                        }
                    }
                )
                return StreamAttemptResult(
                    ok = result.ok,
                    toolCalls = result.toolCalls,
                    error = result.error
                )
            }

            suspend fun collectSilentText(
                messagesToSend: List<ChatMessage>,
                prompt: String,
                maxChars: Int = 10_000
            ): SilentCompletionResult {
                val text = StringBuilder()
                val thoughts = StringBuilder()
                var ok = true
                var errorMessage = ""
                chatRepository.chatStream(
                    providerId = state.currentProvider,
                    modelId = state.currentModel,
                    apiKey = apiKey,
                    baseUrl = baseUrl,
                    messages = messagesToSend,
                    systemPrompt = prompt,
                    tools = emptyList(),
                    reasoningEffort = state.reasoningEffort.toApiReasoningEffort()
                ).collect { event ->
                    if (!isActiveRequest()) return@collect
                    when (event) {
                        is StreamEvent.Token -> {
                            if (text.length < maxChars) text.append(event.text)
                        }
                        is StreamEvent.Thought -> {
                            if (thoughts.length < maxChars) thoughts.append(event.text)
                        }
                        is StreamEvent.ToolCall -> Unit
                        is StreamEvent.Done -> Unit
                        is StreamEvent.Error -> {
                            ok = false
                            errorMessage = humanizeChatError(event.message)
                        }
                    }
                }
                return SilentCompletionResult(
                    ok = ok,
                    text = text.toString().take(maxChars),
                    thoughts = thoughts.toString().take(maxChars),
                    error = errorMessage
                )
            }

            suspend fun appendReasoningTrace(trace: String) {
                val clean = trace.trim()
                if (clean.isBlank()) return
                generationSession.appendTrace(clean)
                persistAssistantDraft()
            }

            suspend fun appendStructuredPart(part: MessagePart): Int {
                val index = generationSession.appendStructuredPart(part)
                persistAssistantDraft()
                return index
            }

            suspend fun updateStructuredPart(index: Int, updater: (MessagePart) -> MessagePart) {
                generationSession.updateStructuredPart(index, updater)
                persistAssistantDraft()
            }

            suspend fun executeSearchBatch(requests: List<SearchRequest>): List<NetworkContext> {
                if (requests.isEmpty()) return emptyList()
                val searchStateSnapshot = _uiState.value
                val serviceLabel = searchServiceLabel(searchStateSnapshot.searchServicePreset)
                val stepIndexes = requests.map { request ->
                    generationSession.appendStructuredPart(
                        MessagePart.Search(
                            query = request.query,
                            status = "正在检索",
                            content = buildString {
                                append("服务：$serviceLabel\n")
                                append("关键词：${request.query}")
                                if (request.purpose.isNotBlank()) {
                                    append("\n目的：${request.purpose}")
                                }
                            },
                            finishedAt = null
                        )
                    )
                }
                persistAssistantDraft()
                return supervisorScope {
                    requests.mapIndexed { index, request ->
                        async {
                            val startedAt = System.currentTimeMillis()
                            val context = withTimeoutOrNull(_uiState.value.reasoningEffort.searchToolTimeoutMs()) {
                                runCatching {
                                    fetchNetworkContext(request.query, _uiState.value, request.topic)
                                }.getOrElse {
                                    NetworkContext(
                                        traceText = "搜索网页\n关键词：${request.query}\n状态：失败：${failureLabel(it)}",
                                        query = request.query,
                                        service = searchServiceLabel(_uiState.value.searchServicePreset)
                                    )
                                }
                            } ?: NetworkContext(
                                traceText = "搜索网页\n关键词：${request.query}\n状态：超时，未取得可用来源。",
                                query = request.query,
                                service = searchServiceLabel(_uiState.value.searchServicePreset)
                            )
                            updateStructuredPart(stepIndexes[index]) { existing ->
                                context.toSearchMessagePart(
                                    request = request,
                                    createdAt = (existing as? MessagePart.Search)?.createdAt ?: startedAt
                                )
                            }
                            context
                        }
                    }.awaitAll()
                }
            }

            suspend fun planSearchRound(
                round: Int,
                previousRequests: List<SearchRequest>,
                previousContexts: List<NetworkContext>
            ): SearchAgentPlan {
                val fallback = if (round == 1) fallbackSearchAgentPlan(content, previousMessages) else SearchAgentPlan(false)
                if (
                    round == 1 &&
                    fallback.shouldSearch &&
                    _uiState.value.reasoningEffort in setOf(ReasoningEffort.OFF, ReasoningEffort.LOW)
                ) {
                    return normalizeSearchAgentPlan(
                        plan = fallback,
                        originalQuestion = content,
                        previousQueries = previousRequests.map { it.query }.toSet(),
                        fallback = fallback
                    )
                }
                val modelLabels = currentModelSearchLabels()
                val plannerResult = withTimeoutOrNull(_uiState.value.reasoningEffort.searchPlannerTimeoutMs()) {
                    collectSilentText(
                        messagesToSend = listOf(
                            ChatMessage(
                                role = "user",
                                content = buildSearchPlanningUserPrompt(
                                    originalQuestion = content,
                                    round = round,
                                    previousRequests = previousRequests,
                                    previousContexts = previousContexts,
                                    recentMessages = previousMessages,
                                    currentModelLabels = modelLabels
                                )
                            )
                        ),
                        prompt = buildSearchPlanningSystemPrompt(
                            service = searchServiceLabel(_uiState.value.searchServicePreset),
                            maxQueries = _uiState.value.reasoningEffort.searchQueryLimitForRound(round),
                            currentModelLabels = modelLabels
                        ),
                        maxChars = 6_000
                    )
                } ?: SilentCompletionResult(
                    ok = false,
                    text = "",
                    error = "搜索规划超时"
                )
                val parsed = if (plannerResult.ok) parseSearchAgentPlan(plannerResult.text) else null
                return normalizeSearchAgentPlan(
                    plan = parsed ?: fallback,
                    originalQuestion = content,
                    previousQueries = previousRequests.map { it.query }.toSet(),
                    fallback = fallback
                )
            }

            suspend fun runSearchAgentIfNeeded(): Boolean {
                if (!isActiveRequest()) {
                    return false
                }

                val roundLimit = _uiState.value.reasoningEffort.searchRoundLimit()
                val allRequests = mutableListOf<SearchRequest>()
                val allContexts = mutableListOf<NetworkContext>()
                var round = 1
                val analysisIndex = appendStructuredPart(
                    MessagePart.Reasoning(
                        title = "分析问题",
                        text = buildPreAnswerAnalysisPreview(content, _uiState.value.reasoningEffort, _uiState.value.networkEnabled),
                        finishedAt = null
                    )
                )
                if (!_uiState.value.networkEnabled) {
                    updateStructuredPart(analysisIndex) { existing ->
                        (existing as? MessagePart.Reasoning)?.copy(
                            text = "先判断问题类型：联网未开启，本轮不会搜索网页；直接基于已有上下文生成回答。",
                            finishedAt = System.currentTimeMillis()
                        ) ?: existing
                    }
                    return false
                }
                if (!shouldRunSearchAgent(content)) {
                    updateStructuredPart(analysisIndex) { existing ->
                        (existing as? MessagePart.Reasoning)?.copy(
                            text = "先判断问题类型：没有发现最新信息、指定网页或事实核验需求；本轮不搜索，直接回答。",
                            finishedAt = System.currentTimeMillis()
                        ) ?: existing
                    }
                    return false
                }
                var plan = planSearchRound(round, allRequests, allContexts)

                if (!plan.shouldSearch || plan.queries.isEmpty()) {
                    updateStructuredPart(analysisIndex) { existing ->
                        (existing as? MessagePart.Reasoning)?.copy(
                            text = "分析后判断不需要联网搜索，直接回答。",
                            finishedAt = System.currentTimeMillis()
                        ) ?: existing
                    }
                    return false
                }
                updateStructuredPart(analysisIndex) { existing ->
                    (existing as? MessagePart.Reasoning)?.copy(
                        text = plan.reason.ifBlank { buildSearchAnalysisPreview(content, _uiState.value.reasoningEffort) },
                        finishedAt = System.currentTimeMillis()
                    ) ?: existing
                }
                contentBuilder.clear()
                persistAssistantDraft()

                while (round <= roundLimit && plan.shouldSearch && plan.queries.isNotEmpty() && isActiveRequest()) {
                    val newRequests = plan.queries
                        .filterNot { candidate ->
                            allRequests.any { it.query.equals(candidate.query, ignoreCase = true) }
                        }
                        .take(_uiState.value.reasoningEffort.searchQueryLimitForRound(round))

                    if (newRequests.isEmpty()) break

                    val contexts = executeSearchBatch(newRequests)
                    allRequests += newRequests
                    allContexts += contexts

                    val hasUsefulResults = contexts.any { it.promptText.isNotBlank() }
                    val nextPlan = if (round < roundLimit) {
                        planSearchRound(
                            round = round + 1,
                            previousRequests = allRequests,
                            previousContexts = allContexts
                        )
                    } else {
                        SearchAgentPlan(false, reason = "已达到当前思考深度允许的搜索轮数。")
                    }
                    val reviewIndex = appendStructuredPart(
                        MessagePart.Reasoning(
                            title = "阅读结果",
                            text = "正在阅读本轮搜索结果，并判断是否需要继续查证。",
                            finishedAt = null
                        )
                    )
                    updateStructuredPart(reviewIndex) { existing ->
                        (existing as? MessagePart.Reasoning)?.copy(
                            text = buildSearchRoundReviewText(
                                round = round,
                                contexts = contexts,
                                nextPlan = nextPlan,
                                reachedLimit = round >= roundLimit
                            ),
                            finishedAt = System.currentTimeMillis()
                        ) ?: existing
                    }

                    if (round >= roundLimit) break

                    if (nextPlan.queries.isNotEmpty()) {
                        round += 1
                        plan = nextPlan
                        continue
                    }

                    if (!hasUsefulResults) break

                    break
                }

                val toolPrompt = buildSearchToolResultPrompt(
                    originalQuestion = content,
                    requests = allRequests,
                    contexts = allContexts,
                    allowFollowUpSearch = false
                )

                if (toolPrompt.isBlank()) {
                    contentBuilder.clear()
                    contentBuilder.append(searchFailureMessage(allContexts, _uiState.value.searchServicePreset))
                    persistAssistantDraft()
                    return true
                }

                val followUpMessages = history +
                    ChatMessage("assistant", "我已按搜索计划完成 ${allRequests.size} 次网页查询。") +
                    ChatMessage("user", toolPrompt)
                val followUpPrompt = "$systemPrompt\n\n你已经收到客户端执行的 search_web 结果。综合回答用户，不解释内部协议，不再输出工具动作。引用来源用 [citation,domain](source-id)，需要结构化时使用 Markdown。"
                val followUpResult = streamIntoBuilders(
                    messagesToSend = followUpMessages,
                    prompt = followUpPrompt,
                    resetVisibleContent = true,
                    finalizeOnError = false
                )
                if (!followUpResult.ok || contentBuilder.isBlank()) {
                    val fallback = buildSearchFallbackAnswer(content, allContexts)
                    contentBuilder.clear()
                    contentBuilder.append(
                        fallback.ifBlank {
                            "搜索流程已执行，但当前模型没有生成可显示的最终回答。请换一个模型或搜索服务后重试。"
                        }
                    )
                    persistAssistantDraft()
                }
                return true
            }

            suspend fun runSearchRounds(): Boolean {
                var rounds = 0
                while (rounds < _uiState.value.reasoningEffort.searchRoundLimit() && _uiState.value.networkEnabled && isActiveRequest()) {
                    val requestText = contentBuilder.toString()
                    val searchRequests = buildSearchRequestsForRound(
                        userText = content,
                        assistantText = requestText,
                        forceOriginal = false
                    ).take(3)
                    if (searchRequests.isEmpty()) break

                    contentBuilder.clear()
                    persistAssistantDraft()
                    appendReasoningTrace(
                        buildString {
                            append("搜索网页\n")
                            append("模型请求：\n")
                            searchRequests.forEachIndexed { index, request ->
                                append("${index + 1}. ${request.query}\n")
                            }
                        }
                    )

                    val contexts = searchRequests.map { request ->
                        withTimeoutOrNull(_uiState.value.reasoningEffort.searchToolTimeoutMs()) {
                            runCatching { fetchNetworkContext(request.query, _uiState.value, request.topic) }
                                .getOrElse {
                                    NetworkContext(
                                        traceText = "搜索网页\n关键词：${request.query}\n状态：失败：${failureLabel(it)}"
                                    )
                                }
                        } ?: NetworkContext(
                            traceText = "搜索网页\n关键词：${request.query}\n状态：超时，未取得可用来源。"
                        )
                    }
                    contexts.map { it.traceText }.filter { it.isNotBlank() }.forEach { appendReasoningTrace(it) }
                    val toolPrompt = buildSearchToolResultPrompt(
                        originalQuestion = content,
                        requests = searchRequests,
                        contexts = contexts
                    )
                    if (toolPrompt.isBlank()) {
                        contentBuilder.clear()
                        val failureSummary = contexts.joinToString("\n\n") { it.traceText }
                            .lineSequence()
                            .filter { line ->
                                line.startsWith("失败记录") ||
                                    line.startsWith("原因") ||
                                    line.startsWith("状态") ||
                                    line.contains("无法") ||
                                    line.contains("未配置") ||
                                    line.contains("超时")
                            }
                            .distinct()
                            .joinToString("\n")
                            .take(700)
                        contentBuilder.append("没有拿到可用的搜索结果。请检查网络或在设置里更换搜索服务后再试。")
                        if (failureSummary.isNotBlank()) {
                            contentBuilder.append("\n\n")
                            contentBuilder.append(failureSummary)
                        }
                        persistAssistantDraft()
                        break
                    }

                    val followUpMessages = history +
                        ChatMessage("assistant", requestText) +
                        ChatMessage("user", toolPrompt)
                    val followUpPrompt = "$systemPrompt\n\n你已经收到 search_web 工具返回的搜索结果。直接回答用户，不解释工具协议；使用来源时按 [citation,domain](source-id) 引用。"
                    val followUpResult = streamIntoBuilders(
                        messagesToSend = followUpMessages,
                        prompt = followUpPrompt,
                        resetVisibleContent = true,
                        finalizeOnError = false
                    )
                    if (!followUpResult.ok || contentBuilder.isBlank()) {
                        val fallback = buildSearchFallbackAnswer(content, contexts)
                        if (fallback.isNotBlank()) {
                            contentBuilder.clear()
                            contentBuilder.append(fallback)
                            persistAssistantDraft()
                        } else if (!followUpResult.ok) {
                            return false
                        }
                    }
                    rounds += 1
                }

                val leftoverSearchRequests = parseSearchRequests(contentBuilder.toString())
                if (leftoverSearchRequests.isNotEmpty()) {
                    val cleaned = stripSearchRequests(contentBuilder.toString()).trim()
                    contentBuilder.clear()
                    contentBuilder.append(cleaned.ifBlank { "搜索已完成，但模型没有生成最终回答。请重试，或换一个更支持工具调用的模型。" })
                    persistAssistantDraft()
                }
                return true
            }

            suspend fun finalizeAssistantResponse() {
                if (responseFinalized || !isActiveRequest()) return
                val visibleContent = stripSearchRequests(contentBuilder.toString())
                if (visibleContent != contentBuilder.toString()) {
                    contentBuilder.clear()
                    contentBuilder.append(visibleContent)
                    persistAssistantDraft()
                }
                if (!workspaceWritesApplied) {
                    val (cleanContent, trace) = applyAssistantActionsFromResponse(contentBuilder.toString(), assistantId)
                    contentBuilder.clear()
                    contentBuilder.append(cleanContent)
                    appendReasoningTrace(trace)
                    workspaceWritesApplied = true
                }
                finalizeAssistantDraft(contentBuilder.toString())
                if (hasPendingActions()) {
                    pendingWorkspaceAssistantId = assistantId
                    pendingWorkspaceAssistantContent = contentBuilder.toString()
                    pendingWorkspaceAssistantReasoning = reasoningBuilder.toString()
                    publishPendingActions()
                } else {
                    clearPendingWorkspaceWrites()
                }
                responseFinalized = true
                _uiState.update { it.copy(isStreaming = false) }
            }

            suspend fun runNativeToolLoop(): Boolean {
                if (!shouldOfferNativeTools(content)) return false
                val supportsOpenAiTools = runCatching { ProviderId.valueOf(state.currentProvider) }.getOrNull() !in
                    setOf(ProviderId.ANTHROPIC, ProviderId.CUSTOM_ANTHROPIC, ProviderId.GEMINI)
                if (!supportsOpenAiTools) return false
                val tools = buildChatTools(enabledSkills)
                if (tools.isEmpty()) return false
                val toolMessages = history.toMutableList()
                var handledAnyTool = false
                repeat(_uiState.value.reasoningEffort.nativeToolRoundLimit()) { round ->
                    val attempt = streamIntoBuilders(
                        messagesToSend = toolMessages,
                        prompt = systemPrompt,
                        tools = if (round == 0) tools else tools,
                        resetVisibleContent = round > 0,
                        finalizeOnError = false
                    )
                    if (!attempt.ok) {
                        contentBuilder.clear()
                        persistAssistantDraft()
                        return false
                    }
                    val calls = attempt.toolCalls
                    if (calls.isEmpty()) {
                        return contentBuilder.isNotBlank() || handledAnyTool
                    }
                    handledAnyTool = true
                    val assistantToolMessage = ChatMessage(
                        role = "assistant",
                        content = contentBuilder.toString(),
                        toolCalls = calls
                    )
                    toolMessages += assistantToolMessage
                    contentBuilder.clear()
                    persistAssistantDraft()
                    calls.forEach { call ->
                        if (call.function.name == "ask_user") {
                            val question = parseToolArguments(call.function.arguments)["question"]
                                .orEmpty()
                                .ifBlank { "请补充必要信息。" }
                            appendReasoningTrace("询问用户\n问题：$question")
                            contentBuilder.clear()
                            contentBuilder.append(question)
                            persistAssistantDraft()
                            return true
                        }
                        if (call.function.name !in setOf("search_web", "scrape_web")) {
                            appendReasoningTrace(
                                buildString {
                                    append("工具调用\n")
                                    append("名称：${call.function.name}\n")
                                    append("参数：${call.function.arguments.take(500)}")
                                }
                            )
                        } else {
                            val args = parseToolArguments(call.function.arguments)
                            when (call.function.name) {
                                "search_web" -> {
                                    val query = args["query"].orEmpty().ifBlank { args["q"].orEmpty() }.trim()
                                    appendReasoningTrace(
                                        buildString {
                                            append("搜索网页\n")
                                            append("关键词：")
                                            append(query.ifBlank { "待模型补全关键词" })
                                            append("\n状态：正在检索")
                                        }
                                    )
                                }
                                "scrape_web" -> {
                                    val url = args["url"].orEmpty().trim()
                                    appendReasoningTrace(
                                        buildString {
                                            append("浏览网页\n")
                                            append("URL：")
                                            append(url.ifBlank { "待模型补全网址" })
                                            append("\n状态：正在读取")
                                        }
                                    )
                                }
                            }
                        }
                        val result = runCatching { executeToolCall(call) }
                            .getOrElse { error ->
                                ToolExecutionResult(
                                    message = ChatMessage(
                                        role = "tool",
                                        content = buildJsonObject {
                                            put("error", error.message ?: "tool failed")
                                        }.toString(),
                                        toolCallId = call.id,
                                        name = call.function.name
                                    ),
                                    traceText = "工具调用\n名称：${call.function.name}\n状态：失败：${failureLabel(error)}"
                                )
                            }
                        if (result.traceText.isNotBlank()) appendReasoningTrace(result.traceText)
                        toolMessages += result.message
                    }
                }
                contentBuilder.clear()
                contentBuilder.append("工具调用轮次过多，已停止继续执行。请缩小问题范围后重试。")
                persistAssistantDraft()
                return true
            }

            try {
                val usedSearchAgent = runSearchAgentIfNeeded()
                val usedNativeTools = if (!usedSearchAgent && !_uiState.value.networkEnabled) {
                    runNativeToolLoop()
                } else {
                    false
                }
                if (!usedSearchAgent && !usedNativeTools) {
                    val attempt = streamIntoBuilders(history, systemPrompt)
                    if (!attempt.ok) return@launch
                }
                if (_uiState.value.isStreaming && isActiveRequest()) {
                    finalizeAssistantResponse()
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                if (!isActiveRequest()) {
                    conversationRepository.deleteMessage(assistantId)
                    clearPendingWorkspaceWrites()
                    _uiState.update { it.copy(isStreaming = false) }
                    return@launch
                }
                if (!responseFinalized) {
                    finalizeAssistantDraft(contentBuilder.toString())
                    _uiState.update { it.copy(isStreaming = false) }
                }
            } catch (e: Exception) {
                if (!isActiveRequest()) {
                    conversationRepository.deleteMessage(assistantId)
                    clearPendingWorkspaceWrites()
                    _uiState.update { it.copy(isStreaming = false) }
                    return@launch
                }
                val readableError = humanizeChatError(e.message ?: "未知错误")
                val errContent = if (contentBuilder.isNotEmpty()) {
                    "${contentBuilder}\n\n请求失败：$readableError"
                } else {
                    "请求失败：$readableError"
                }
                if (!responseFinalized) {
                    finalizeAssistantDraft(errContent)
                    _uiState.update { it.copy(isStreaming = false, error = readableError) }
                }
            } finally {
                if (currentAssistantMessageId == assistantId) {
                    currentAssistantMessageId = null
                }
                synchronized(activeGenerationJobs) {
                    if (activeGenerationJobs[conversationId] == coroutineContext[Job]) {
                        activeGenerationJobs.remove(conversationId)
                    }
                }
            }
        }
        streamJob = generationJob
        synchronized(activeGenerationJobs) {
            activeGenerationJobs[conversationId] = generationJob
        }
        if (editTargetId == null) {
            _uiState.update { it.copy(draftAttachments = emptyList(), pendingInput = "") }
        }
        return true
    }

    private fun shouldOfferNativeTools(text: String): Boolean {
        val raw = text.trim()
        if (raw.isBlank()) return false
        val lower = raw.lowercase(Locale.getDefault())
        if (_uiState.value.networkEnabled) {
            return true
        }
        if (_uiState.value.enableModelMemoryTool) {
            val memorySignals = listOf(
                "记住", "记忆", "以后叫我", "我的名字", "我的偏好", "忘记", "不要记",
                "remember", "memory", "my name", "preference", "forget"
            )
            if (memorySignals.any { it in lower }) return true
        }
        val markdownOutputRequest = KimiSkillRegistry.isMarkdownOutputRequest(raw)
        val skillSignals = listOf("skill", "skills", "技能", "插件", "use skill")
        val localToolSignals = listOf(
            "现在几点", "今天几号", "日期", "时间", "星期", "时区",
            "剪贴板", "复制到剪贴板", "读取剪贴板", "朗读", "读出来",
            "time", "date", "timezone", "clipboard", "read aloud", "speak", "tts",
            "javascript", "js", "计算这段代码", "执行代码"
        )
        return localToolSignals.any { it in lower } ||
            (!markdownOutputRequest && skillSignals.any { it in lower })
    }

    private fun supportsNativeClientTools(providerId: String): Boolean {
        val typedProvider = runCatching { ProviderId.valueOf(providerId) }.getOrNull()
        return typedProvider !in setOf(ProviderId.ANTHROPIC, ProviderId.CUSTOM_ANTHROPIC, ProviderId.GEMINI)
    }

    fun stopStreaming() {
        val assistantId = currentAssistantMessageId
            ?: _uiState.value.messages.lastOrNull { it.role == MessageRole.ASSISTANT && it.isStreaming }?.id
        activeRequestId += 1
        currentAssistantMessageId = null
        synchronized(activeGenerationJobs) {
            activeGenerationJobs.remove(conversationId)?.cancel()
        }
        streamJob?.cancel()
        streamJob = null
        clearPendingWorkspaceWrites()
        _uiState.update { it.copy(isStreaming = false, streamingContent = "", error = null) }
        assistantId?.let { id ->
            viewModelScope.launch { conversationRepository.deleteMessage(id) }
        }
    }

    fun regenerateFromMessage(messageId: Long) {
        if (_uiState.value.isStreaming) return
        val messages = _uiState.value.messages
        val index = messages.indexOfFirst { it.id == messageId }
        if (index < 0) return
        val target = messages[index]
        val user = if (target.role == MessageRole.USER) target else messages.take(index).lastOrNull { it.role == MessageRole.USER } ?: return
        val userIndex = messages.indexOfFirst { it.id == user.id }
        val removeIds = messages.drop(userIndex).map { it.id }
        val content = user.content
        val attachments = user.attachments
        viewModelScope.launch {
            removeIds.forEach { conversationRepository.deleteMessage(it) }
            delay(80)
            sendMessage(content, attachments)
        }
    }

    fun editMessageAndRegenerate(messageId: Long, newContent: String, attachments: List<String>) {
        if (_uiState.value.isStreaming) return
        val clean = newContent.trim()
        if (clean.isBlank() && attachments.isEmpty()) return
        val messages = _uiState.value.messages
        val index = messages.indexOfFirst { it.id == messageId }
        if (index < 0) return
        val target = messages[index]
        if (target.role != MessageRole.USER) return
        sendMessage(clean, attachments, editTargetId = messageId)
    }

    fun clearError() { _uiState.update { it.copy(error = null) } }
    fun confirmPendingActions() {
        val writePayloads = pendingWorkspaceWritePayloads
        val deletePayloads = pendingWorkspaceDeletePayloads
        val downloadPayloads = pendingWorkspaceDownloadPayloads
        val skillPayloads = pendingSkillInstallPayloads
        val assistantId = pendingWorkspaceAssistantId
        if (!hasPendingActions() || assistantId == null) return
        viewModelScope.launch(Dispatchers.IO) {
            val trace = StringBuilder("确认执行动作\n")
            writePayloads.forEach { action ->
                writeWorkspaceFile(action.path, action.body)
                    .onSuccess { trace.append("已写入/修改：$it\n") }
                    .onFailure { trace.append("写入失败：${action.path} - ${it.message}\n") }
            }
            deletePayloads.forEach { path ->
                deleteWorkspaceFile(path)
                    .onSuccess { trace.append("已删除：$it\n") }
                    .onFailure { trace.append("删除失败：$path - ${it.message}\n") }
            }
            downloadPayloads.forEach { action ->
                downloadWorkspaceFile(action.url, action.path)
                    .onSuccess { trace.append("已下载：${action.url} -> $it\n") }
                    .onFailure { trace.append("下载失败：${action.url} - ${it.message}\n") }
            }
            skillPayloads.forEach { skill ->
                runCatching { skillStore.upsertSkill(skill) }
                    .onSuccess { trace.append("已安装 Skill：${skill.name}\n") }
                    .onFailure { trace.append("安装 Skill 失败：${skill.name} - ${it.message}\n") }
            }
            val updatedReasoning = buildString {
                append(pendingWorkspaceAssistantReasoning)
                if (isNotBlank()) append("\n\n")
                append(trace.toString().trim())
            }
            conversationRepository.updateMessageContent(
                assistantId,
                pendingWorkspaceAssistantContent,
                updatedReasoning,
                parts = fallbackMessageParts(
                    content = pendingWorkspaceAssistantContent,
                    reasoning = updatedReasoning,
                    attachments = emptyList(),
                    isStreaming = false
                )
            )
            clearPendingWorkspaceWrites()
        }
    }

    fun confirmWorkspaceWrites() {
        confirmPendingActions()
    }

    fun cancelWorkspaceWrites() {
        clearPendingWorkspaceWrites()
    }

    fun toggleNetworkEnabled() {
        viewModelScope.launch { prefsManager.setShowSearch(!_uiState.value.networkEnabled) }
    }

    fun toggleReasoningEnabled() {
        viewModelScope.launch { prefsManager.setShowReasoning(!_uiState.value.showReasoning) }
    }

    fun setReasoningEffort(value: ReasoningEffort) {
        viewModelScope.launch { prefsManager.setReasoningEffort(value) }
    }

    fun toggleConversationPinned() {
        viewModelScope.launch {
            val next = !_uiState.value.conversationPinned
            conversationRepository.setPinned(conversationId, next)
            refreshConversationMeta()
        }
    }

    fun deleteMessage(messageId: Long) {
        viewModelScope.launch { conversationRepository.deleteMessage(messageId) }
    }

    fun deleteConversation() {
        if (_uiState.value.isStreaming) return
        viewModelScope.launch {
            conversationRepository.delete(conversationId)
        }
    }

    fun deleteUserMessageWithReply(messageId: Long) {
        if (_uiState.value.isStreaming) return
        val messages = _uiState.value.messages
        val index = messages.indexOfFirst { it.id == messageId }
        if (index < 0) return
        val target = messages[index]
        if (target.role != MessageRole.USER) return
        val removeIds = mutableListOf(target.id)
        val next = messages.getOrNull(index + 1)
        if (next?.role == MessageRole.ASSISTANT) {
            removeIds += next.id
        }
        viewModelScope.launch {
            removeIds.forEach { conversationRepository.deleteMessage(it) }
        }
    }

    fun export(format: String, onResult: (Uri?) -> Unit) {
        viewModelScope.launch {
            val fmt = when (format) {
                "markdown" -> ExportEngine.Format.MARKDOWN
                "json" -> ExportEngine.Format.JSON
                else -> ExportEngine.Format.TEXT
            }
            exportEngine.export(conversationId, fmt)
                .onSuccess { onResult(it.uri) }
                .onFailure { onResult(null) }
        }
    }

    fun shareFile(uri: Uri) { exportEngine.shareFile(uri) }

    private suspend fun buildWorkspaceContext(userText: String): WorkspaceContext = withContext(Dispatchers.IO) {
        val lower = userText.lowercase()
        val wantsWorkspace = listOf(
            "工作目录", "workspace", "文件", "读取", "列出", "目录", "保存", "写入", "创建", "修改"
        ).any { it in lower }
        if (!wantsWorkspace) return@withContext WorkspaceContext()

        ensurePrivateWorkspace()
        val listing = listWorkspaceFiles()
        val requestedPath = extractWorkspacePath(userText)
        val fileText = requestedPath?.let { readWorkspaceFile(it).getOrNull() }
        val prompt = buildString {
            append("工作目录位置：")
            append(workspaceLabel())
            append("\n")
            append("当前文件列表：\n")
            append(listing.ifBlank { "（空）" })
            if (!requestedPath.isNullOrBlank()) {
                append("\n\n用户提到的文件：")
                append(requestedPath)
                append("\n")
                append(if (fileText != null) "文件内容：\n$fileText" else "未读取到该文件。")
            }
        }
        WorkspaceContext(promptText = prompt, traceText = "工作目录\n${workspaceLabel()}\n已注入文件列表。")
    }

    private fun clearPendingWorkspaceWrites() {
        pendingWorkspaceWritePayloads = emptyList()
        pendingWorkspaceDeletePayloads = emptyList()
        pendingWorkspaceDownloadPayloads = emptyList()
        pendingSkillInstallPayloads = emptyList()
        pendingWorkspaceAssistantId = null
        pendingWorkspaceAssistantContent = ""
        pendingWorkspaceAssistantReasoning = ""
        _uiState.update {
            it.copy(
                pendingWorkspaceWrites = emptyList(),
                pendingWorkspaceDeletes = emptyList(),
                pendingWorkspaceDownloads = emptyList(),
                pendingSkillInstalls = emptyList(),
                workspaceWriteNotice = ""
            )
        }
    }

    private fun hasPendingActions(): Boolean =
        pendingWorkspaceWritePayloads.isNotEmpty() ||
            pendingWorkspaceDeletePayloads.isNotEmpty() ||
            pendingWorkspaceDownloadPayloads.isNotEmpty() ||
            pendingSkillInstallPayloads.isNotEmpty()

    private fun publishPendingActions() {
        val total = pendingWorkspaceWritePayloads.size +
            pendingWorkspaceDeletePayloads.size +
            pendingWorkspaceDownloadPayloads.size +
            pendingSkillInstallPayloads.size
        _uiState.update {
            it.copy(
                pendingWorkspaceWrites = pendingWorkspaceWritePayloads.map { action ->
                    WorkspaceWritePreview(path = action.path, preview = action.body.lineSequence().take(3).joinToString(" ").take(120))
                },
                pendingWorkspaceDeletes = pendingWorkspaceDeletePayloads.map { WorkspaceDeletePreview(it) },
                pendingWorkspaceDownloads = pendingWorkspaceDownloadPayloads.map {
                    WorkspaceDownloadPreview(url = it.url, path = it.path, estimatedSizeBytes = it.estimatedSizeBytes)
                },
                pendingSkillInstalls = pendingSkillInstallPayloads.map {
                    SkillInstallPreview(
                        name = it.name,
                        description = it.description,
                        sourceUrl = it.sourceUrl,
                        promptPreview = it.systemPrompt.lineSequence().take(3).joinToString(" ").take(140)
                    )
                },
                workspaceWriteNotice = "检测到 $total 个需要确认的动作"
            )
        }
    }

    private suspend fun applyAssistantActionsFromResponse(content: String, assistantId: Long): Pair<String, String> {
        val parsed = parseAssistantActions(content)
        if (parsed.writes.isEmpty() && parsed.deletes.isEmpty() && parsed.downloads.isEmpty() && parsed.skills.isEmpty()) {
            clearPendingWorkspaceWrites()
            return content to ""
        }

        pendingWorkspaceWritePayloads = parsed.writes
        pendingWorkspaceDeletePayloads = parsed.deletes
        pendingWorkspaceDownloadPayloads = parsed.downloads
        pendingSkillInstallPayloads = parsed.skills
        pendingWorkspaceAssistantId = assistantId
        pendingWorkspaceAssistantContent = parsed.cleanContent
        pendingWorkspaceAssistantReasoning = ""
        publishPendingActions()
        return parsed.cleanContent to parsed.traceText
    }

    private suspend fun parseAssistantActions(content: String): ParsedAssistantActions {
        var clean = content
        val trace = StringBuilder("待确认动作\n")
        val writes = mutableListOf<WorkspaceWriteAction>()
        val deletes = mutableListOf<String>()
        val downloads = mutableListOf<WorkspaceDownloadAction>()
        val skills = mutableListOf<KimiSkill>()

        val writeRegex = Regex("""<workspace_write\s+([^>]+)>([\s\S]*?)</workspace_write>""")
        writeRegex.findAll(content).forEach { match ->
            val attrs = parseAttributes(match.groupValues[1])
            val path = attrs["path"].orEmpty()
            val body = match.groupValues[2].trim('\n', '\r')
            if (path.isNotBlank() && body.isNotBlank()) {
                writes += WorkspaceWriteAction(path, body)
                trace.append("写入/修改：$path\n")
            }
        }
        clean = writeRegex.replace(clean, "").trim()

        val deleteRegex = Regex("""<workspace_delete\s+([^>]*?)(?:/\s*>|>\s*</workspace_delete>)""")
        deleteRegex.findAll(content).forEach { match ->
            val path = parseAttributes(match.groupValues[1])["path"].orEmpty()
            if (path.isNotBlank()) {
                deletes += path
                trace.append("删除：$path\n")
            }
        }
        clean = deleteRegex.replace(clean, "").trim()

        val downloadRegex = Regex("""<workspace_download\s+([^>]*?)(?:/\s*>|>\s*</workspace_download>)""")
        downloadRegex.findAll(content).forEach { match ->
            val attrs = parseAttributes(match.groupValues[1])
            val url = attrs["url"].orEmpty()
            val path = attrs["path"].orEmpty()
            if (url.startsWith("http://") || url.startsWith("https://")) {
                val estimated = estimateDownloadSize(url)
                downloads += WorkspaceDownloadAction(url = url, path = path.ifBlank { url.substringAfterLast('/').ifBlank { "download.bin" } }, estimatedSizeBytes = estimated)
                trace.append("下载：$url -> ${path.ifBlank { "download.bin" }}（估算 ${formatBytes(estimated)}）\n")
            }
        }
        clean = downloadRegex.replace(clean, "").trim()

        val skillRegex = Regex("""<skill_install\s+([^>]+)>([\s\S]*?)</skill_install>""")
        skillRegex.findAll(content).forEach { match ->
            val attrs = parseAttributes(match.groupValues[1])
            val prompt = match.groupValues[2].trim()
            val name = attrs["name"].orEmpty().ifBlank { "自定义 Skill" }
            if (prompt.isNotBlank()) {
                val skill = KimiSkill(
                    id = name,
                    name = name,
                    description = attrs["description"].orEmpty().ifBlank { "模型申请安装的 Skill" },
                    keywords = attrs["keywords"].orEmpty()
                        .split(',', '，', ';', '；')
                        .map { it.trim() }
                        .filter { it.isNotBlank() },
                    systemPrompt = prompt,
                    sourceUrl = attrs["source_url"].orEmpty().ifBlank { attrs["source"].orEmpty() },
                    enabled = true,
                    builtIn = false
                )
                skills += skillStore.parseInstallText(json.encodeToString(skill), skill.sourceUrl)
                trace.append("安装 Skill：${skill.name}\n")
            }
        }
        clean = skillRegex.replace(clean, "").trim()

        return ParsedAssistantActions(
            cleanContent = clean,
            traceText = trace.toString().trim(),
            writes = writes,
            deletes = deletes,
            downloads = downloads,
            skills = skills
        )
    }

    private fun parseAttributes(raw: String): Map<String, String> =
        Regex("""([A-Za-z_][\w-]*)\s*=\s*["']([^"']*)["']""")
            .findAll(raw)
            .associate { it.groupValues[1] to it.groupValues[2] }

    private fun currentModelSearchLabels(state: ChatUiState = _uiState.value): List<String> {
        val option = state.availableModels.firstOrNull {
            it.provider == state.currentProvider && it.modelId == state.currentModel
        }
        val modelId = state.currentModel.trim()
        val provider = state.currentProvider.trim()
        val brand = runCatching { ModelBrandRegistry.resolve(modelId, provider = provider).displayName }
            .getOrDefault("")
            .trim()
        val display = option?.displayName.orEmpty().trim()
        val providerLabel = option?.providerLabel.orEmpty().ifBlank { provider }.trim()
        val shortModel = modelId.substringAfterLast('/').substringAfterLast(':').trim()
        val cleanDisplay = stripSearchProviderPrefix(display, provider, providerLabel, brand)
        return listOf(
            cleanDisplay,
            shortModel,
            modelId,
            listOf(brand, shortModel).filter { it.isNotBlank() && !shortModel.contains(it, ignoreCase = true) }.joinToString(" "),
            listOf(providerLabel, shortModel).filter { it.isNotBlank() && !shortModel.contains(it, ignoreCase = true) }.joinToString(" ")
        )
            .map { it.replace(Regex("""\s+"""), " ").trim() }
            .filter { it.length >= 2 }
            .distinctBy { it.lowercase(Locale.getDefault()) }
            .take(5)
    }

    private fun currentModelSearchLabel(): String =
        currentModelSearchLabels().firstOrNull().orEmpty().ifBlank { _uiState.value.currentModel.substringAfterLast('/') }

    private fun stripSearchProviderPrefix(raw: String, vararg prefixes: String): String {
        var result = raw.trim()
        prefixes
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase(Locale.getDefault()) }
            .forEach { prefix ->
                val patterns = listOf("$prefix · ", "$prefix - ", "$prefix: ", "$prefix / ", "$prefix ")
                patterns.firstOrNull { result.startsWith(it, ignoreCase = true) }?.let {
                    result = result.drop(it.length).trim()
                }
            }
        return result
    }

    private fun isClientAppQuestion(text: String): Boolean {
        val lower = text.lowercase(Locale.getDefault())
        return listOf("jemmy", "基米说", "基米說", "这个app", "这个应用", "本应用", "客户端").any { it in lower }
    }

    private fun mentionsCurrentModel(text: String): Boolean {
        val lower = text.lowercase(Locale.getDefault())
        return listOf("当前模型", "本模型", "这个模型", "你这个模型", "你和", "和你", "与你", "跟你", "you vs", "current model", "this model")
            .any { it in lower }
    }

    private fun sanitizeSearchQueryForQuestion(raw: String, originalQuestion: String): String {
        var clean = normalizeSearchQuery(raw)
        if (clean.isBlank()) return ""
        val modelLabel = currentModelSearchLabel()
        if (modelLabel.isNotBlank() && mentionsCurrentModel(originalQuestion)) {
            clean = clean
                .replace(Regex("""(?i)\b(current model|this model|you)\b"""), modelLabel)
                .replace("当前模型", modelLabel)
                .replace("这个模型", modelLabel)
                .replace("本模型", modelLabel)
                .replace(Regex("""(?<![\p{L}\p{N}])你(?![\p{L}\p{N}])"""), modelLabel)
        }
        if (!isClientAppQuestion(originalQuestion)) {
            clean = clean
                .replace(Regex("""(?i)\bjemmy\s+ai\b|\bjemmy\b"""), if (mentionsCurrentModel(originalQuestion)) modelLabel else " ")
                .replace(Regex("""基米说\s*App|基米说|基米說"""), if (mentionsCurrentModel(originalQuestion)) modelLabel else " ")
        }
        val normalized = normalizeSearchQuery(clean)
            .replace(Regex("""\s+"""), " ")
            .trim()
        return if (isLowSignalSearchQuery(normalized)) "" else normalized
    }

    private fun sanitizeSearchRequestForQuestion(request: SearchRequest, originalQuestion: String): SearchRequest? {
        val clean = sanitizeSearchQueryForQuestion(request.query, originalQuestion)
        if (clean.isBlank()) return null
        return request.copy(query = clean)
    }

    private fun normalizeComparisonTarget(raw: String): String {
        val clean = raw.trim()
        val lower = clean.lowercase(Locale.getDefault()).replace(" ", "")
        return when {
            lower.matches(Regex("""sonnet4(?:[.\-]?6)?""")) -> "Claude Sonnet 4.6"
            lower.contains("sonnet") && !lower.contains("claude") -> "Claude $clean"
            lower.matches(Regex("""gpt[-\s]?5.*""")) -> "GPT-5"
            lower.matches(Regex("""gpt[-\s]?4\.?1.*""")) -> "GPT-4.1"
            lower.contains("gemini") && !lower.contains("google") -> "Google $clean"
            lower.contains("grok") && !lower.contains("xai") -> "xAI $clean"
            lower.contains("deepseek") && !lower.contains("deepseek ") -> clean.replace("deepseek", "DeepSeek", ignoreCase = true)
            else -> clean
        }
    }

    private fun buildSearchPlanningSystemPrompt(
        service: String,
        maxQueries: Int,
        currentModelLabels: List<String>
    ): String {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val currentModelText = currentModelLabels.joinToString(" / ").ifBlank { "未知当前模型" }
        return """
            你是网页搜索规划器，只输出 JSON，不回答用户问题。
            日期：$today。搜索服务：$service。当前模型：$currentModelText。

            输出格式：
            {
              "should_search": true,
              "reason": "简短原因",
              "queries": [{"query": "精准关键词", "topic": "general", "purpose": "目的"}]
            }

            规则：
            - 不要把用户整句话当 query；query 最多 $maxQueries 条。
            - query 必须是可直接用于搜索引擎的关键词，去掉“搜索、介绍、帮我、请、回答、总结”等操作词。
            - 用户说“你/当前模型/这个模型”时指当前模型，不是 Jemmy/基米说客户端。
            - 除非用户明确询问客户端，否则 query 不要包含 Jemmy 或基米说。
            - 资料不足时继续给新 query；足够时 should_search=false。
            - 每条 query 4 到 90 个字符。
            - topic 只能是 general、news、finance，不确定就用 general。
        """.trimIndent()
    }

    private fun buildSearchPlanningUserPrompt(
        originalQuestion: String,
        round: Int,
        previousRequests: List<SearchRequest>,
        previousContexts: List<NetworkContext>,
        recentMessages: List<Message>,
        currentModelLabels: List<String>
    ): String = buildString {
        append("当前模型可搜索名称：")
        append(currentModelLabels.joinToString(" / ").ifBlank { "未知当前模型" })
        append("\n")
        val recentContext = buildSearchPlanningContext(recentMessages)
        if (recentContext.isNotBlank()) {
            append("最近对话上下文（只用于理解代词和省略对象，不要直接当事实）：\n")
            append(recentContext)
            append("\n\n")
        }
        append("用户问题：\n")
        append(originalQuestion.trim())
        append("\n\n")
        if (previousRequests.isEmpty()) {
            append("这是第 $round 轮搜索规划。请判断是否需要联网搜索，并规划精准查询。")
        } else {
            append("这是第 $round 轮搜索规划。前面已经搜索过：\n")
            previousRequests.forEachIndexed { index, request ->
                append("${index + 1}. ${request.query}\n")
            }
            append("\n已有来源摘要：\n")
            append(summarizeSearchContextsForPlanner(previousContexts))
            append("\n\n如果仍缺关键事实，继续规划新的精准查询；如果资料足够，返回 should_search=false。")
        }
    }

    private fun summarizeSearchContextsForPlanner(contexts: List<NetworkContext>): String {
        val lines = contexts.flatMap { context ->
            context.sources.take(3).map { source ->
                "- query=${context.query}; title=${source.title}; domain=${source.domain}; text=${source.text.take(180)}"
            }
        }
        return lines.take(18).joinToString("\n").ifBlank { "（暂无可用来源）" }
    }

    private fun parseSearchAgentPlan(raw: String): SearchAgentPlan? {
        val candidate = extractJsonCandidate(raw) ?: return null
        val element = runCatching { json.parseToJsonElement(candidate) }.getOrNull() ?: return null
        return when (element) {
            is JsonArray -> {
                val queries = element.mapNotNull { parseSearchRequestElement(it) }
                SearchAgentPlan(shouldSearch = queries.isNotEmpty(), queries = queries)
            }
            is JsonObject -> {
                val queryElements = listOf("queries", "searches", "next_queries", "items")
                    .asSequence()
                    .mapNotNull { key -> element[key] as? JsonArray }
                    .firstOrNull()
                    ?.mapNotNull { parseSearchRequestElement(it) }
                    .orEmpty()
                val singleQuery = parseSearchRequestElement(element)
                    ?.takeIf { queryElements.isEmpty() }
                    ?.let { listOf(it) }
                    .orEmpty()
                val queries = queryElements + singleQuery
                val rawShould = element["should_search"]?.jsonPrimitive?.contentOrNull
                    ?: element["need_search"]?.jsonPrimitive?.contentOrNull
                    ?: element["needs_search"]?.jsonPrimitive?.contentOrNull
                    ?: element["continue_search"]?.jsonPrimitive?.contentOrNull
                val should = rawShould?.lowercase(Locale.getDefault())?.let {
                    it !in setOf("false", "0", "no", "否", "不需要")
                } ?: queries.isNotEmpty()
                val reason = element["reason"]?.jsonPrimitive?.contentOrNull
                    ?: element["why"]?.jsonPrimitive?.contentOrNull
                    ?: ""
                SearchAgentPlan(shouldSearch = should, reason = reason, queries = queries)
            }
            else -> null
        }
    }

    private fun parseSearchRequestElement(element: JsonElement): SearchRequest? {
        val (query, topic, purpose) = when (element) {
            is JsonPrimitive -> Triple(element.contentOrNull.orEmpty(), "general", "")
            is JsonObject -> {
                val q = element["query"]?.jsonPrimitive?.contentOrNull
                    ?: element["q"]?.jsonPrimitive?.contentOrNull
                    ?: element["keywords"]?.jsonPrimitive?.contentOrNull
                    ?: element["keyword"]?.jsonPrimitive?.contentOrNull
                    ?: ""
                val topic = element["topic"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val purpose = element["purpose"]?.jsonPrimitive?.contentOrNull
                    ?: element["reason"]?.jsonPrimitive?.contentOrNull
                    ?: ""
                Triple(q, topic, purpose)
            }
            else -> Triple("", "general", "")
        }
        val cleanQuery = normalizeSearchQuery(query)
        if (cleanQuery.isBlank()) return null
        return SearchRequest(
            query = cleanQuery,
            topic = normalizeSearchTopic(topic),
            purpose = purpose.trim().take(120)
        )
    }

    private fun normalizeSearchAgentPlan(
        plan: SearchAgentPlan,
        originalQuestion: String,
        previousQueries: Set<String>,
        fallback: SearchAgentPlan
    ): SearchAgentPlan {
        val comparison = hasComparisonIntent(originalQuestion)
        val normalizedPrevious = previousQueries.map { normalizeSearchQueryKey(it) }.toSet()
        val queries = plan.queries
            .mapNotNull { request -> sanitizeSearchRequestForQuestion(request, originalQuestion) }
            .mapNotNull { request ->
                val clean = request.query
                if (clean.isBlank()) return@mapNotNull null
                val key = normalizeSearchQueryKey(clean)
                val wholeQuestion = comparison && looksLikeWholeQuestionQuery(clean, originalQuestion)
                if (key in normalizedPrevious || wholeQuestion) null else request.copy(query = clean)
            }
            .distinctBy { normalizeSearchQueryKey(it.query) }
            .take(6)
        val usedFallback = queries.isEmpty() && fallback.queries.isNotEmpty() && previousQueries.isEmpty()
        val finalQueries = if (usedFallback) {
            fallback.queries.take(6)
        } else {
            queries
        }
        return SearchAgentPlan(
            shouldSearch = (plan.shouldSearch || usedFallback || finalQueries.isNotEmpty()) && finalQueries.isNotEmpty(),
            reason = plan.reason.ifBlank { fallback.reason },
            queries = finalQueries
        )
    }

    private fun fallbackSearchAgentPlan(question: String, recentMessages: List<Message> = emptyList()): SearchAgentPlan {
        val explicit = explicitSearchQuery(question)
        val inferredSubject = inferSearchSubjectFromRecentMessages(recentMessages)
        val cleaned = when {
            !explicit.isNullOrBlank() -> explicit
            inferredSubject.isNotBlank() && questionLooksLikeFollowUpSearch(question) ->
                "$inferredSubject ${followUpSearchTerms(question)}".trim()
            else -> question.trim().replace("\\s+".toRegex(), " ")
        }
        val targets = extractComparisonTargets(question)
        val queries = if (targets.size >= 2) {
            buildList {
                targets.take(3).forEach { target ->
                    add(SearchRequest("$target official release capabilities context window", purpose = "查 $target 的官方信息、发布时间和能力边界"))
                    add(SearchRequest("$target benchmark pricing evaluation", purpose = "查 $target 的评测、价格和基准信息"))
                }
                add(SearchRequest("${targets.take(3).joinToString(" vs ")} benchmark comparison", purpose = "查横向对比和基准测试"))
            }
        } else {
            listOf(SearchRequest(sanitizeSearchQueryForQuestion(cleaned, question), purpose = "按用户显式搜索请求查询"))
        }
        val safeQueries = queries
            .mapNotNull { sanitizeSearchRequestForQuestion(it, question) }
            .distinctBy { normalizeSearchQueryKey(it.query) }
            .take(6)
        return SearchAgentPlan(
            shouldSearch = safeQueries.isNotEmpty(),
            reason = if (targets.size >= 2) "比较请求需要分别查询对象和横向资料。" else "用户显式要求联网查询。",
            queries = safeQueries
        )
    }

    private fun buildClientFollowUpSearchPlan(
        originalQuestion: String,
        previousRequests: List<SearchRequest>,
        previousContexts: List<NetworkContext>
    ): SearchAgentPlan {
        val previousKeys = previousRequests.map { normalizeSearchQueryKey(it.query) }.toSet()
        val targets = extractComparisonTargets(originalQuestion)
        val candidates = mutableListOf<SearchRequest>()

        if (targets.size >= 2) {
            targets.take(6).forEach { target ->
                val related = previousContexts.filter { context ->
                    textLooksRelatedToTarget(context.query, target) ||
                        context.sources.any { source ->
                            textLooksRelatedToTarget("${source.title} ${source.domain} ${source.text}", target)
                        }
                }
                val domains = related.flatMap { context ->
                    context.sources
                        .filter { source -> textLooksRelatedToTarget("${context.query} ${source.title} ${source.text}", target) }
                        .map { it.domain.lowercase(Locale.getDefault()) }
                }.distinct()
                val hasUseful = related.any { it.promptText.isNotBlank() || it.sources.isNotEmpty() }
                val needsCoverage = !hasUseful || domains.size < 2
                if (needsCoverage) {
                    followUpQueriesForTarget(target, originalQuestion).forEach { query ->
                        candidates += SearchRequest(query, purpose = "补足 $target 的来源覆盖")
                    }
                }
            }
        }

        if (previousContexts.isNotEmpty() && previousContexts.none { it.promptText.isNotBlank() }) {
            previousRequests.takeLast(3).forEach { request ->
                candidates += SearchRequest("${request.query} 详细 评测 参数", purpose = "前一轮无结果，换关键词补搜")
            }
        }

        val finalQueries = candidates
            .mapNotNull { sanitizeSearchRequestForQuestion(it, originalQuestion) }
            .filterNot { normalizeSearchQueryKey(it.query) in previousKeys }
            .distinctBy { normalizeSearchQueryKey(it.query) }
            .take(3)

        return SearchAgentPlan(
            shouldSearch = finalQueries.isNotEmpty(),
            reason = if (targets.size >= 2) "搜索覆盖不足，继续补齐每个对象的独立来源。" else "前一轮结果不足，换关键词补搜。",
            queries = finalQueries
        )
    }

    private fun buildClientFollowUpTrace(plan: SearchAgentPlan): String = buildString {
        append("思考过程\n")
        append(plan.reason.ifBlank { "检查搜索结果后，决定继续补搜。" })
        if (plan.queries.isNotEmpty()) {
            append("\n下一步搜索：\n")
            plan.queries.forEachIndexed { index, request ->
                append("${index + 1}. ${request.query}\n")
            }
        }
    }.trim()

    private fun buildPreAnswerAnalysisPreview(
        question: String,
        effort: ReasoningEffort,
        networkEnabled: Boolean
    ): String = buildString {
        append("先分析问题类型，判断是否需要搜索、读取网页或直接回答。")
        val targets = extractComparisonTargets(question)
        if (targets.isNotEmpty()) {
            append("\n可能需要核验的对象：")
            append(targets.take(4).joinToString(" / "))
        }
        append("\n联网：")
        append(if (networkEnabled) "开启，只有需要最新信息或具体来源时才搜索。" else "关闭。")
        append("\n思考深度：")
        append(
            when (effort) {
                ReasoningEffort.OFF -> "关闭，尽快进入回答。"
                ReasoningEffort.LOW -> "轻量，少量验证，优先速度。"
                ReasoningEffort.AUTO -> "自动，按问题复杂度调整。"
                ReasoningEffort.MEDIUM -> "中等，平衡速度和核验。"
                ReasoningEffort.HIGH -> "深度，更充分检查信息缺口。"
                ReasoningEffort.XHIGH -> "最强，允许多轮查证和复核。"
            }
        )
    }

    private fun buildSearchAnalysisPreview(question: String, effort: ReasoningEffort): String = buildString {
        val targets = extractComparisonTargets(question)
        append("先判断问题类型和需要核验的事实，再安排网页搜索。")
        if (targets.isNotEmpty()) {
            append("\n对比对象：")
            append(targets.take(4).joinToString(" / "))
        }
        append("\n搜索深度：")
        append(
            when (effort) {
                ReasoningEffort.OFF,
                ReasoningEffort.LOW -> "轻量"
                ReasoningEffort.AUTO -> "自动"
                ReasoningEffort.MEDIUM -> "标准"
                ReasoningEffort.HIGH -> "深度"
                ReasoningEffort.XHIGH -> "最强"
            }
        )
    }

    private fun buildSearchRoundReviewText(
        round: Int,
        contexts: List<NetworkContext>,
        nextPlan: SearchAgentPlan,
        reachedLimit: Boolean
    ): String = buildString {
        val sourceCount = contexts.sumOf { it.sources.size }
        val usableQueries = contexts.filter { it.sources.isNotEmpty() }.map { it.query.ifBlank { "网页搜索" } }
        val emptyQueries = contexts.filter { it.sources.isEmpty() }.map { it.query.ifBlank { "网页搜索" } }
        append("第 $round 轮已检查 ")
        append(sourceCount)
        append(" 个来源。")
        if (usableQueries.isNotEmpty()) {
            append("\n可用结果：")
            append(usableQueries.take(3).joinToString("；"))
        }
        if (emptyQueries.isNotEmpty()) {
            append("\n缺口：")
            append(emptyQueries.take(2).joinToString("；"))
        }
        when {
            reachedLimit -> append("\n已达到当前思考深度的搜索上限，开始整理回答。")
            nextPlan.queries.isNotEmpty() -> {
                append("\n还需要补充：")
                append(nextPlan.queries.take(3).joinToString("；") { it.query })
            }
            sourceCount > 0 -> append("\n信息基本够用，开始整理回答。")
            else -> append("\n没有拿到可用来源，停止继续搜索。")
        }
    }

    private fun NetworkContext.toSearchMessagePart(
        request: SearchRequest,
        createdAt: Long
    ): MessagePart.Search {
        val messageSources = sources.map { source ->
            MessageSource(
                id = source.id,
                title = source.title,
                url = source.url,
                domain = source.domain,
                text = source.text
            )
        }
        val status = when {
            messageSources.isNotEmpty() -> "共 ${messageSources.size} 条结果"
            traceText.contains("超时") -> "超时"
            traceText.contains("失败") -> "失败"
            traceText.contains("未找到") || traceText.contains("未取得") -> "未找到"
            else -> "完成"
        }
        return MessagePart.Search(
            query = query.ifBlank { request.query },
            status = status,
            content = buildString {
                append("服务：")
                append(service.ifBlank { searchServiceLabel(_uiState.value.searchServicePreset) })
                append("\n关键词：")
                append(query.ifBlank { request.query })
                if (messageSources.isNotEmpty()) {
                    append("\n命中：${messageSources.size} 个来源\n来源：\n")
                    messageSources.take(6).forEachIndexed { index, source ->
                        append("${index + 1}. [${source.id.ifBlank { "${index + 1}" }}] ${source.title.ifBlank { source.domain }}\n")
                        append("域名：${source.domain}\n")
                        append("URL：${source.url}\n")
                        if (source.text.isNotBlank()) {
                            append("摘要：${source.text.take(280)}\n")
                        }
                    }
                } else {
                    val compactTrace = traceText.lineSequence()
                        .filterNot { it.startsWith("搜索网页") }
                        .joinToString("\n")
                        .trim()
                    append("\n")
                    append(compactTrace.ifBlank { "没有拿到可用的网页来源。" }.take(700))
                }
            },
            sources = messageSources,
            createdAt = createdAt,
            finishedAt = System.currentTimeMillis()
        )
    }

    private fun followUpQueriesForTarget(target: String, question: String): List<String> {
        val normalized = normalizeComparisonTarget(target)
        val lowerQuestion = question.lowercase(Locale.getDefault())
        return when {
            looksLikeModelTarget(normalized) -> listOf(
                "$normalized benchmark evaluation coding reasoning",
                "$normalized official release capabilities context",
                "$normalized review comparison performance"
            )
            lowerQuestion.contains("手机") ||
                listOf("iphone", "小米", "红米", "华为", "荣耀", "三星", "vivo", "oppo", "一加").any {
                    normalized.contains(it, ignoreCase = true)
                } -> listOf(
                    "$normalized 规格 参数 官方",
                    "$normalized 评测 对比 续航 屏幕 相机",
                    "$normalized 价格 配置 详细参数"
                )
            else -> listOf(
                "$normalized 官方 信息",
                "$normalized 评测 对比",
                "$normalized 参数 数据"
            )
        }
    }

    private fun looksLikeModelTarget(target: String): Boolean {
        val lower = target.lowercase(Locale.getDefault())
        return listOf("gpt", "claude", "opus", "sonnet", "glm", "qwen", "fable", "deepseek", "gemini", "grok", "llama", "mistral")
            .any { it in lower }
    }

    private fun textLooksRelatedToTarget(text: String, target: String): Boolean {
        val haystack = normalizeSearchQueryKey(text)
        val targetKey = normalizeSearchQueryKey(target)
        if (targetKey.isBlank()) return false
        if (haystack.contains(targetKey)) return true
        val tokens = targetKey.split(' ').filter { it.length >= 2 }
        return tokens.isNotEmpty() && tokens.count { haystack.contains(it) } >= minOf(2, tokens.size)
    }

    private fun extractJsonCandidate(raw: String): String? {
        val fenced = Regex("""(?s)```(?:json)?\s*(.*?)```""", RegexOption.IGNORE_CASE)
            .find(raw)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
        if (!fenced.isNullOrBlank()) return fenced
        val trimmed = raw.trim()
        val objectStart = trimmed.indexOf('{')
        val objectEnd = trimmed.lastIndexOf('}')
        if (objectStart >= 0 && objectEnd > objectStart) return trimmed.substring(objectStart, objectEnd + 1)
        val arrayStart = trimmed.indexOf('[')
        val arrayEnd = trimmed.lastIndexOf(']')
        if (arrayStart >= 0 && arrayEnd > arrayStart) return trimmed.substring(arrayStart, arrayEnd + 1)
        return null
    }

    private fun normalizeSearchTopic(raw: String): String =
        raw.lowercase(Locale.getDefault()).takeIf { it in setOf("general", "news", "finance") } ?: "general"

    private fun normalizeSearchQuery(raw: String): String =
        stripSearchInstructionPreamble(
            raw.trim()
            .replace(Regex("""[\r\n\t]+"""), " ")
            .replace("\\s+".toRegex(), " ")
            .trim('"', '\'', '`', '“', '”', '‘', '’')
            .replace(Regex("""^(帮我|请|给我|麻烦)?\s*(搜一下|搜索一下|搜索|查一下|查下|联网查一下|上网查一下)\s*"""), "")
            .trim()
        )
            .take(140)

    private fun stripSearchInstructionPreamble(raw: String): String {
        var clean = raw.trim()
        val leadingAction = Regex(
            """^[，,。；;：:\s]*(?:并|再|然后|顺便)?\s*(?:帮我|给我|请|麻烦)?\s*(?:介绍一下|介绍下|介绍|讲讲|说说|说明一下|说明下|说明|分析一下|分析下|分析|总结一下|总结下|总结|概括一下|概括下|概括|整理一下|整理下|整理|回答一下|回答|告诉我|查询一下|查询下|查询|查找一下|查找|搜索一下|搜索下|搜索|搜一下|搜下|搜)\s*(?:一下|下)?\s*(?:关于|有关|一下)?\s*"""
        )
        repeat(2) {
            clean = clean.replace(leadingAction, "").trim()
        }
        clean = clean
            .replace(
                Regex("""\s*(?:并|然后|再|顺便)?\s*(?:介绍一下|介绍下|介绍|讲讲|说说|说明一下|说明下|说明|分析一下|分析下|分析|总结一下|总结下|总结|概括一下|概括下|概括|整理一下|整理下|整理|回答一下|回答|告诉我)\s*$"""),
                ""
            )
            .trim(' ', '，', ',', '。', '；', ';', '：', ':')
        return clean
    }

    private fun normalizeSearchQueryKey(raw: String): String =
        normalizeSearchQuery(raw)
            .lowercase(Locale.getDefault())
            .replace(Regex("""[^\p{L}\p{N}]+"""), " ")
            .replace("\\s+".toRegex(), " ")
            .trim()

    private fun isLowSignalSearchQuery(query: String): Boolean {
        val clean = normalizeSearchQuery(query)
            .replace(Regex("""[？?！!。.,，；;：:\s]+"""), "")
            .trim()
        if (clean.isBlank()) return true
        if (extractUrls(clean).isNotEmpty()) return false
        if (extractNamedComparisonTargets(clean).isNotEmpty()) return false
        if (Regex("""(?i)(gpt|claude|sonnet|opus|gemini|deepseek|qwen|glm|grok|llama|mistral|iphone|huawei|xiaomi|redmi|samsung|oneplus|openai|anthropic|google|xai)""").containsMatchIn(clean)) {
            return false
        }
        if (Regex("""[A-Za-z0-9]{2,}""").containsMatchIn(clean)) return false
        val stripped = clean
            .replace(Regex("""(我|你|他|她|它|这个|那个|这些|那些|这里|那里|刚才|上面|下面|前面|后面|记得|觉得|应该|是不是|是否|还没|没有|没|发布|出来|啊|呀|吧|呢|吗|么|的|了|哈|欸|诶)"""), "")
            .trim()
        return stripped.length < 2 && clean.length <= 12
    }

    private fun questionLooksLikeFollowUpSearch(question: String): Boolean {
        val lower = question.lowercase(Locale.getDefault())
        return listOf("发布", "还没", "最新", "现在", "目前", "价格", "官网", "来源", "引用", "release", "latest", "current", "source")
            .any { it in lower } && isLowSignalSearchQuery(question)
    }

    private fun followUpSearchTerms(question: String): String {
        val lower = question.lowercase(Locale.getDefault())
        return when {
            "发布" in lower || "release" in lower -> "official release date announcement"
            "价格" in lower || "price" in lower -> "price pricing official"
            "官网" in lower -> "official website"
            "来源" in lower || "引用" in lower || "source" in lower -> "official source"
            else -> normalizeSearchQuery(question)
        }
    }

    private fun inferSearchSubjectFromRecentMessages(messages: List<Message>): String {
        val recentText = messages
            .takeLast(6)
            .joinToString("\n") { message ->
                val role = if (message.role == MessageRole.USER) "用户" else "助手"
                "$role：${message.content.take(700)}"
            }
        val named = extractNamedComparisonTargets(recentText)
        if (named.isNotEmpty()) return named.take(3).joinToString(" ")
        val heading = Regex("""(?m)^#{1,3}\s*([^\n#]{2,60})""")
            .find(recentText)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            .orEmpty()
        if (heading.isNotBlank() && !isLowSignalSearchQuery(heading)) return heading
        val quoted = Regex("""[“「『]([^”」』]{2,60})[”」』]""")
            .findAll(recentText)
            .map { it.groupValues[1].trim() }
            .firstOrNull { !isLowSignalSearchQuery(it) }
            .orEmpty()
        return quoted
    }

    private fun buildSearchPlanningContext(messages: List<Message>): String =
        messages
            .takeLast(6)
            .filter { it.content.isNotBlank() }
            .joinToString("\n") { message ->
                val role = if (message.role == MessageRole.USER) "用户" else "助手"
                "$role：${message.content.replace(Regex("""\s+"""), " ").take(360)}"
            }
            .take(1_800)

    private fun looksLikeWholeQuestionQuery(query: String, question: String): Boolean {
        val q = normalizeSearchQueryKey(query)
        val original = normalizeSearchQueryKey(question)
        if (q.isBlank() || original.isBlank()) return false
        if (q == original) return true
        return q.length > 30 && original.contains(q)
    }

    private fun hasComparisonIntent(text: String): Boolean {
        val lower = text.lowercase(Locale.getDefault())
        return listOf("对比", "比较", "相比", "哪个更", "评测", "横评", "benchmark", "compare", "comparison", " vs ", " versus ")
            .any { it in lower }
    }

    private fun extractComparisonTargets(text: String): List<String> {
        val modelLabel = currentModelSearchLabel()
        val comparisonText = if (modelLabel.isNotBlank() && hasComparisonIntent(text)) {
            var value = text
                .replace(Regex("""(?i)\b(current model|this model|you)\b"""), modelLabel)
                .replace("当前模型", modelLabel)
                .replace("这个模型", modelLabel)
                .replace("本模型", modelLabel)
                .replace(Regex("""你(?=\s*(?:和|与|跟|及|以及|相比|对比|比较|vs|versus))"""), modelLabel)
            Regex("""(和|与|跟|及|以及|相比|对比|比较)\s*你""").findAll(value).forEach { match ->
                value = value.replace(match.value, "${match.groupValues[1]}$modelLabel")
            }
            value
        } else {
            text
        }
        val namedTargets = extractNamedComparisonTargets(comparisonText)
        val cleaned = comparisonText
            .replace(Regex("""^(帮我|请|给我|麻烦)?\s*(搜一下|搜索一下|搜索|查一下|查下|联网查一下|上网查一下)?\s*(对比|比较|评测|横评)?\s*"""), "")
            .replace(Regex("""(?i)\b(compare|comparison|search|web search|versus)\b"""), " ")
            .replace(Regex("""(哪个更好|谁更强|有什么区别|详细|一下|两个模型|这两个|模型)\s*"""), " ")
            .replace("\\s+".toRegex(), " ")
            .trim()
        val parts = cleaned
            .split(Regex("""(?i)\s+(?:vs|versus|and)\s+|和|与|跟|及|以及|相比|对比|比较|,|，|/|、"""))
            .map { it.trim(' ', ':', '：', ';', '；', '.', '。', '?', '？') }
            .filter { it.length in 2..60 }
            .filterNot { it in setOf("哪个", "区别", "优缺点", "价格", "性能", "参数", "你") }
            .map(::normalizeComparisonTarget)
        return (namedTargets + parts)
            .distinctBy { it.lowercase(Locale.getDefault()) }
            .take(8)
    }

    private fun extractNamedComparisonTargets(text: String): List<String> {
        val modelRegex = Regex(
            """(?i)\b(?:gpt|glm|qwen|deepseek|claude|opus|sonnet|fable|gemini|grok|llama|mistral)[-\s]?\d+(?:\.\d+)?(?:[-\s]?(?:max|plus|pro|flash|mini|turbo|code|thinking))?\b"""
        )
        val phoneRegex = Regex(
            """(?i)(?:iPhone|小米|红米|Redmi|华为|荣耀|三星|vivo|OPPO|一加|OnePlus)\s*[A-Za-z0-9]+(?:\s*(?:Pro|Max|Ultra|Plus))?"""
        )
        return (modelRegex.findAll(text).map { it.value } + phoneRegex.findAll(text).map { it.value })
            .map { it.replace(Regex("""\s+"""), " ").trim() }
            .map(::normalizeComparisonTarget)
            .filter { it.length in 2..60 }
            .distinctBy { it.lowercase(Locale.getDefault()) }
            .toList()
    }

    private fun shouldRunSearchAgent(text: String): Boolean {
        if (extractUrls(text).isNotEmpty()) return true
        if (explicitSearchQuery(text) != null) return true
        return looksLikeFactualIntroNeedingSearch(text) && textHasFreshnessOrSourceDemand(text)
    }

    private fun looksLikeFactualIntroNeedingSearch(text: String): Boolean {
        val raw = text.trim()
        if (raw.length !in 3..120) return false
        val lower = raw.lowercase(Locale.getDefault())
        if (listOf("你自己", "你是谁", "你能做什么", "这个app", "本应用", "jemmy", "基米说").any { it in lower }) {
            return false
        }
        val factualSignals = listOf(
            "介绍", "讲讲", "说说", "是谁", "什么是", "背景", "经历", "生平", "履历",
            "公司", "人物", "产品", "项目", "事件", "品牌", "创始人"
        )
        return factualSignals.any { it in lower }
    }

    private fun textHasFreshnessOrSourceDemand(text: String): Boolean {
        val lower = text.lowercase(Locale.getDefault())
        return listOf(
            "最新", "今天", "现在", "目前", "刚刚", "新闻", "发布", "价格", "官网", "网址",
            "来源", "引用", "数据", "榜单", "排名", "评测", "对比", "比较",
            "latest", "today", "current", "news", "release", "price", "source", "benchmark"
        ).any { it in lower }
    }

    private fun buildSearchPlanTrace(round: Int, reason: String, requests: List<SearchRequest>): String = buildString {
        append("搜索网页\n")
        append("状态：第 $round 轮搜索计划\n")
        append("服务：${searchServiceLabel(_uiState.value.searchServicePreset)}\n")
        if (reason.isNotBlank()) {
            append("原因：")
            append(reason.take(180))
            append("\n")
        }
        append("模型请求：\n")
        requests.forEachIndexed { index, request ->
            append("${index + 1}. ${request.query}\n")
        }
    }.trim()

    private fun searchFailureMessage(contexts: List<NetworkContext>, preset: SearchServicePreset): String {
        val failureSummary = contexts.joinToString("\n\n") { it.traceText }
            .lineSequence()
            .filter { line ->
                line.startsWith("失败记录") ||
                    line.startsWith("状态") ||
                    line.contains("无法") ||
                    line.contains("未配置") ||
                    line.contains("超时")
            }
            .distinct()
            .joinToString("\n")
            .take(220)
        return buildString {
            append("没有拿到可用的搜索结果。当前搜索服务是 ")
            append(searchServiceLabel(preset))
            append("。")
            if (failureSummary.isNotBlank()) {
                append("\n\n")
                append(failureSummary)
            }
            append("\n\n请检查手机网络/代理/DNS，或在设置里切换到当前网络可用的搜索服务。")
        }
    }

    private fun parseSearchRequests(content: String): List<SearchRequest> {
        if (content.isBlank()) return emptyList()
        val requests = mutableListOf<SearchRequest>()
        val xmlRegex = Regex("""<search_web\s+([^>]*?)(?:/\s*>|>\s*</search_web>)""", RegexOption.IGNORE_CASE)
        xmlRegex.findAll(content).forEach { match ->
            val attrs = parseAttributes(match.groupValues[1])
            val query = attrs["query"].orEmpty().ifBlank { attrs["q"].orEmpty() }.trim()
            if (query.isNotBlank()) requests += SearchRequest(query.take(160))
        }

        val fencedRegex = Regex("""(?s)```(?:tool|search|search_web)\s*(?:search_web\s*[:：]\s*)?(.+?)```""", RegexOption.IGNORE_CASE)
        fencedRegex.findAll(content).forEach { match ->
            val raw = match.groupValues[1].trim()
            val query = raw
                .lineSequence()
                .map { it.trim() }
                .firstOrNull { it.isNotBlank() && !it.startsWith("{") && !it.startsWith("[") }
                .orEmpty()
                .removePrefix("query:")
                .removePrefix("query：")
                .trim()
            if (query.isNotBlank() && query.length <= 180) requests += SearchRequest(query)
        }

        val plainRegex = Regex("""(?im)^\s*search_web\s*[:：]\s*(.+?)\s*$""")
        plainRegex.findAll(content).forEach { match ->
            val query = match.groupValues[1].trim().trim('"', '\'', '`')
            if (query.isNotBlank()) requests += SearchRequest(query.take(160))
        }

        return requests.distinctBy { it.query.lowercase() }
    }

    private fun buildSearchRequestsForRound(
        userText: String,
        assistantText: String,
        forceOriginal: Boolean
    ): List<SearchRequest> {
        val requests = parseSearchRequests(assistantText).toMutableList()
        val explicit = explicitSearchQuery(userText)
        if (forceOriginal && explicit != null && requests.none { it.query.equals(explicit, ignoreCase = true) }) {
            requests.add(0, SearchRequest(explicit))
        }
        return requests.distinctBy { it.query.lowercase() }
    }

    private fun explicitSearchQuery(text: String): String? {
        val raw = text.trim().replace("\\s+".toRegex(), " ")
        if (raw.length < 2) return null
        val lower = raw.lowercase()
        val wantsSearch = listOf(
            "搜", "搜索", "查一下", "查下", "联网", "上网", "最新", "新闻", "发布", "价格", "官网", "网址",
            "对比", "比较", "评测", "性能", "基准", "来源", "引用",
            "sonnet", "claude", "deepseek", "gpt", "gemini", "grok",
            "search", "web", "latest", "news", "today", "current", "compare", "benchmark", "vs"
        ).any { it in lower }
        if (!wantsSearch) return null
        val normalized = normalizeSearchQuery(raw)
            .replace(Regex("""^(帮我|请|给我|麻烦)?(搜一下|搜索一下|搜索|查一下|查下|联网查一下|上网查一下)\s*"""), "")
            .ifBlank { raw }
            .take(160)
        return normalized.takeIf { !isLowSignalSearchQuery(it) }
    }

    private fun stripSearchRequests(content: String): String {
        var cleaned = content
        cleaned = Regex("""<search_web\s+([^>]*?)(?:/\s*>|>\s*</search_web>)""", RegexOption.IGNORE_CASE)
            .replace(cleaned, "")
        cleaned = Regex("""(?s)```(?:tool|search|search_web)\s*(?:search_web\s*[:：]\s*)?.+?```""", RegexOption.IGNORE_CASE)
            .replace(cleaned) { match ->
                if ("search_web" in match.value.lowercase()) "" else match.value
            }
        cleaned = Regex("""(?im)^\s*search_web\s*[:：]\s*.+?\s*$""").replace(cleaned, "")
        return cleaned.trim()
    }

    private fun buildSearchToolResultPrompt(
        originalQuestion: String,
        requests: List<SearchRequest>,
        contexts: List<NetworkContext>,
        allowFollowUpSearch: Boolean = false
    ): String {
        val usable = contexts.filter { it.promptText.isNotBlank() }
        if (usable.isEmpty()) return ""
        return buildString {
            append("search_web 工具结果如下。\n")
            append("原始问题：")
            append(originalQuestion.trim())
            append("\n\n")
            requests.zip(contexts).forEachIndexed { index, (request, context) ->
                append("## 查询 ${index + 1}: ${request.query}\n")
                if (context.promptText.isBlank()) {
                    append("未取得可用来源。\n\n")
                } else {
                    append(context.promptText)
                    append("\n\n")
                }
            }
            append("请基于这些结果回答原始问题。要求：\n")
            if (allowFollowUpSearch) {
                append("1. 资料不足时可以继续请求精准搜索；否则直接回答。\n")
            } else {
                append("1. 不要再输出工具动作，直接回答。\n")
            }
            append("2. 使用来源时按 [citation,domain](source-id) 引用；不要写裸 citation 文本。\n")
            append("3. 用适合内容的 Markdown 结构；对比或数据适合表格时用标准 Markdown 表格。\n")
            append("4. 资料冲突或不足时说明不确定点。\n")
        }
    }

    private fun buildSearchFallbackAnswer(
        originalQuestion: String,
        contexts: List<NetworkContext>
    ): String {
        val usable = contexts.filter { it.sources.isNotEmpty() }
        if (usable.isEmpty()) return ""
        return buildString {
            append("我已经完成搜索，但当前模型没有生成可见正文。下面先给出客户端拿到的搜索结果，避免这次联网搜索变成空响应。\n\n")
            append("## 搜索结果\n\n")
            usable.forEachIndexed { contextIndex, context ->
                append("### ${context.query.ifBlank { "查询 ${contextIndex + 1}" }}\n\n")
                context.sources.take(6).forEachIndexed { index, source ->
                    append("${index + 1}. **${source.title.ifBlank { source.domain }}**\n")
                    append("   - 来源：${source.domain}\n")
                    append("   - 链接：${source.url}\n")
                    if (source.text.isNotBlank()) {
                        append("   - 摘要：${source.text.take(220)}")
                        if (source.text.length > 220) append("...")
                        append("\n")
                    }
                    append("   - 引用：[citation,${source.domain}](${source.id})\n\n")
                }
            }
            append("> 原始问题：")
            append(originalQuestion.trim())
            append("\n\n")
            append("这些是搜索来源摘要，不等同于最终评测结论。你可以继续让我基于这些来源做更细的对比。")
        }
    }

    private fun buildChatTools(enabledSkills: List<KimiSkill>): List<ChatTool> = buildList {
        if (_uiState.value.networkEnabled) {
            val effort = _uiState.value.reasoningEffort
            add(
                ChatTool(
                    function = ChatToolFunction(
                        name = "search_web",
                        description = """
                            Search the web for up-to-date or specific information.
                            Web search is optional: do not call it for stable knowledge, casual chat, translation, writing, math/code reasoning, or opinion questions.
                            Use this when the user asks for latest news, current facts, prices, schedules, versions, specific webpages, or when verification is needed.
                            Do not send the whole user request as the query. Generate focused keywords.
                            For comparison requests, search each object separately, then search comparison/benchmark/pricing/official docs if needed.
                            Current reasoning/search depth is ${effort.promptLabel()}; keep searches proportional to that depth.
                            Run multiple searches across rounds only until you have enough evidence. If snippets are not enough, call scrape_web on the most relevant URL.
                            Return result ids and cite them in the final answer using [citation,domain](id).
                        """.trimIndent(),
                        parameters = buildJsonObject {
                            put("type", "object")
                            put("properties", buildJsonObject {
                                put("query", buildJsonObject {
                                    put("type", "string")
                                    put("description", "Focused search query")
                                })
                                put("topic", buildJsonObject {
                                    put("type", "string")
                                    put("enum", buildJsonArray {
                                        add(JsonPrimitive("general"))
                                        add(JsonPrimitive("news"))
                                        add(JsonPrimitive("finance"))
                                    })
                                    put("description", "Optional topic hint for search providers that support it")
                                })
                            })
                            put("required", buildJsonArray { add(JsonPrimitive("query")) })
                        }
                    )
                )
            )
            add(
                ChatTool(
                    function = ChatToolFunction(
                        name = "scrape_web",
                        description = """
                            Scrape a URL for detailed page content.
                            Use this when the user gives a URL or search snippets are not enough.
                            Avoid using it for common questions unless the user asks or precise page content is needed.
                        """.trimIndent(),
                        parameters = buildJsonObject {
                            put("type", "object")
                            put("properties", buildJsonObject {
                                put("url", buildJsonObject {
                                    put("type", "string")
                                    put("description", "URL to scrape")
                                })
                            })
                            put("required", buildJsonArray { add(JsonPrimitive("url")) })
                        }
                    )
                )
            )
        }
        if (_uiState.value.enableModelMemoryTool) {
            add(
                ChatTool(
                    function = ChatToolFunction(
                        name = "memory_tool",
                        description = """
                            Store long-term user information across conversations.
                            Use action=create/edit/delete. Store stable preferences, preferred name, work notes, plans, and chat style. Do not store sensitive information such as religion, ethnicity, political views, sexual life, criminal records, or medical details unless the user explicitly asks and it is necessary.
                            Do not reveal memory contents unless the user asks.
                        """.trimIndent(),
                        parameters = buildJsonObject {
                            put("type", "object")
                            put("properties", buildJsonObject {
                                put("action", buildJsonObject {
                                    put("type", "string")
                                    put("enum", buildJsonArray {
                                        add(JsonPrimitive("create"))
                                        add(JsonPrimitive("edit"))
                                        add(JsonPrimitive("delete"))
                                    })
                                    put("description", "Operation to perform")
                                })
                                put("id", buildJsonObject {
                                    put("type", "integer")
                                    put("description", "Memory id for edit/delete")
                                })
                                put("content", buildJsonObject {
                                    put("type", "string")
                                    put("description", "Memory content for create/edit")
                                })
                            })
                            put("required", buildJsonArray { add(JsonPrimitive("action")) })
                        }
                    )
                )
            )
        }
        add(
            ChatTool(
                function = ChatToolFunction(
                    name = "get_time_info",
                    description = "Get the current local date, time, timezone, weekday and timestamp from the device.",
                    parameters = buildJsonObject {
                        put("type", "object")
                        put("properties", buildJsonObject {})
                    }
                )
            )
        )
        add(
            ChatTool(
                function = ChatToolFunction(
                    name = "clipboard_tool",
                    description = """
                        Read or write plain text from the device clipboard. Use action=read or write. Do not write unless the user explicitly requests it.
                    """.trimIndent(),
                    parameters = buildJsonObject {
                        put("type", "object")
                        put("properties", buildJsonObject {
                            put("action", buildJsonObject {
                                put("type", "string")
                                put("enum", buildJsonArray {
                                    add(JsonPrimitive("read"))
                                    add(JsonPrimitive("write"))
                                })
                            })
                            put("text", buildJsonObject {
                                put("type", "string")
                                put("description", "Text to write for action=write")
                            })
                        })
                        put("required", buildJsonArray { add(JsonPrimitive("action")) })
                    }
                )
            )
        )
        add(
            ChatTool(
                function = ChatToolFunction(
                    name = "text_to_speech",
                    description = "Speak text aloud using Android text-to-speech when the user asks for audio output.",
                    parameters = buildJsonObject {
                        put("type", "object")
                        put("properties", buildJsonObject {
                            put("text", buildJsonObject {
                                put("type", "string")
                                put("description", "Natural readable text without markdown")
                            })
                        })
                        put("required", buildJsonArray { add(JsonPrimitive("text")) })
                    }
                )
            )
        )
        add(
            ChatTool(
                function = ChatToolFunction(
                    name = "eval_javascript",
                    description = """
                        Execute small JavaScript snippets in the app's local WebView JavaScript engine.
                        Use it for calculations, JSON transformations, date/string logic, and compact deterministic code. No network, DOM inspection, file system, Node.js, or Android APIs are available.
                        The result is the value of the final expression or explicit return value.
                    """.trimIndent(),
                    parameters = buildJsonObject {
                        put("type", "object")
                        put("properties", buildJsonObject {
                            put("code", buildJsonObject {
                                put("type", "string")
                                put("description", "JavaScript code to execute")
                            })
                        })
                        put("required", buildJsonArray { add(JsonPrimitive("code")) })
                    }
                )
            )
        )
        if (enabledSkills.isNotEmpty()) {
            add(
                ChatTool(
                    function = ChatToolFunction(
                        name = "use_skill",
                        description = """
                            Load an enabled Jemmy Skill's full instructions when the user's request matches a specialized skill.
                            Use this before answering if a skill looks relevant but was not already injected.
                        """.trimIndent(),
                        parameters = buildJsonObject {
                            put("type", "object")
                            put("properties", buildJsonObject {
                                put("name", buildJsonObject {
                                    put("type", "string")
                                    put("description", "Skill name or id")
                                })
                            })
                            put("required", buildJsonArray { add(JsonPrimitive("name")) })
                        }
                    )
                )
            )
        }
        add(
            ChatTool(
                function = ChatToolFunction(
                    name = "ask_user",
                    description = """
                        Ask the user for clarification when you cannot safely continue without more information.
                        Prefer asking one concise question. This tool returns a placeholder because the app will show the question in chat.
                    """.trimIndent(),
                    parameters = buildJsonObject {
                        put("type", "object")
                        put("properties", buildJsonObject {
                            put("question", buildJsonObject {
                                put("type", "string")
                                put("description", "Question to ask the user")
                            })
                        })
                        put("required", buildJsonArray { add(JsonPrimitive("question")) })
                    }
                )
            )
        )
    }

    private suspend fun executeToolCall(call: ChatToolCall): ToolExecutionResult {
        val args = parseToolArguments(call.function.arguments)
        val payload = when (call.function.name) {
            "search_web" -> executeSearchTool(args)
            "scrape_web" -> executeScrapeTool(args)
            "memory_tool" -> executeMemoryTool(args)
            "get_time_info" -> executeTimeTool()
            "clipboard_tool" -> executeClipboardTool(args)
            "text_to_speech" -> executeTextToSpeechTool(args)
            "eval_javascript" -> executeJavascriptTool(args)
            "use_skill" -> executeUseSkillTool(args)
            "ask_user" -> executeAskUserTool(args)
            else -> {
                val body = buildJsonObject {
                    put("error", "Unknown tool: ${call.function.name}")
                }.toString()
                "" to body
            }
        }
        return ToolExecutionResult(
            message = ChatMessage(
                role = "tool",
                content = payload.second,
                toolCallId = call.id,
                name = call.function.name
            ),
            traceText = payload.first
        )
    }

    private fun parseToolArguments(arguments: String): Map<String, String> {
        val obj = runCatching { json.parseToJsonElement(arguments.ifBlank { "{}" }).jsonObject }.getOrNull()
            ?: return emptyMap()
        return obj.mapValues { (_, value) ->
            value.jsonPrimitive.contentOrNull ?: value.toString()
        }
    }

    private suspend fun executeSearchTool(args: Map<String, String>): Pair<String, String> {
        val query = args["query"].orEmpty().ifBlank { args["q"].orEmpty() }.trim()
        val topic = args["topic"].orEmpty().takeIf { it in setOf("general", "news", "finance") } ?: "general"
        if (query.isBlank()) {
            return "搜索网页\n状态：缺少 query" to buildJsonObject {
                put("error", "query is required")
                put("message", "搜索工具需要 query 参数。请根据用户问题生成精准搜索关键词后重试。")
            }.toString()
        }
        val context = withTimeoutOrNull(_uiState.value.reasoningEffort.searchToolTimeoutMs()) { fetchNetworkContext(query, _uiState.value, topic) }
            ?: NetworkContext(traceText = "搜索网页\n关键词：$query\n状态：超时，未取得可用来源。")
        val body = if (context.promptText.isBlank()) {
            buildJsonObject {
                put("error", "No usable search results")
                put("message", "当前选择的搜索服务没有返回可用结果。请尝试换一组更具体的关键词；如果仍失败，再告诉用户检查网络/代理或在设置中切换搜索服务。")
                put("query", query)
                put("service", searchServiceLabel(_uiState.value.searchServicePreset))
                put("trace", context.traceText)
            }.toString()
        } else {
            buildJsonObject {
                put("query", context.query.ifBlank { query })
                put("service", context.service)
                put("searched_at", context.searchedAt)
                put("answer", JsonNull)
                put("items", buildJsonArray {
                    context.sources.forEach { source ->
                        add(buildJsonObject {
                            put("id", source.id)
                            put("title", source.title)
                            put("url", source.url)
                            put("domain", source.domain)
                            put("text", source.text)
                        })
                    }
                })
                put("citation_format", "[citation,domain](id)")
                put("instruction", "Use item ids for citations. Example: [citation,example.com](s1_abcd). If results are insufficient, say what is missing.")
            }.toString()
        }
        return context.traceText to body
    }

    private fun executeScrapeTool(args: Map<String, String>): Pair<String, String> {
        val url = args["url"].orEmpty().trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return "读取网页\n状态：URL 无效" to """{"error":"valid url is required"}"""
        }
        val text = fetchPageText(url).take(12_000)
        val domain = webDomain(url)
        val body = buildJsonObject {
            put("url", url)
            put("domain", domain)
            put("title", domain)
            put("content", text)
            if (text.isBlank()) {
                put("message", "网页读取没有取得正文，可能是页面需要登录、启用了反爬、当前网络不可达，或页面主要内容由 JavaScript 动态生成。")
            }
        }.toString()
        val trace = buildString {
            append("浏览网页\n")
            append("1. [scrape_${Integer.toUnsignedString(url.hashCode(), 36).take(5)}] $domain\n")
            append("域名：$domain\n")
            append("URL：$url\n")
            if (text.isNotBlank()) append("摘要：${text.take(520).replace("\n", " ")}\n")
            append("状态：")
            append(if (text.isBlank()) "未读取到正文" else "已读取 ${text.length} 字符")
        }
        return trace to body
    }

    private suspend fun executeMemoryTool(args: Map<String, String>): Pair<String, String> {
        val action = args["action"].orEmpty()
        val id = args["id"]?.toLongOrNull()
        val content = args["content"].orEmpty().trim()
        val result = when (action) {
            "create" -> {
                require(content.isNotBlank()) { "content is required" }
                val key = "记忆 ${System.currentTimeMillis().toString().takeLast(6)}"
                val newId = memoryCardDao.upsert(
                    com.alloy.chat.core.database.entity.MemoryCardEntity(
                        key = key,
                        value = content,
                        groupName = "模型记忆",
                        isEnabled = true
                    )
                )
                buildJsonObject {
                    put("success", true)
                    put("id", newId)
                    put("content", content)
                }
            }
            "edit" -> {
                require(id != null) { "id is required" }
                require(content.isNotBlank()) { "content is required" }
                val old = memoryCardDao.getById(id)
                memoryCardDao.upsert(
                    (old ?: com.alloy.chat.core.database.entity.MemoryCardEntity(
                        id = id,
                        key = "记忆 $id",
                        value = content,
                        groupName = "模型记忆",
                        isEnabled = true
                    )).copy(
                        value = content,
                        isEnabled = true,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                buildJsonObject {
                    put("success", true)
                    put("id", id)
                    put("content", content)
                }
            }
            "delete" -> {
                require(id != null) { "id is required" }
                memoryCardDao.setEnabled(id, false)
                buildJsonObject {
                    put("success", true)
                    put("id", id)
                }
            }
            else -> buildJsonObject {
                put("error", "unknown action: $action")
            }
        }
        return "记忆\n动作：$action\n状态：${if (result["error"] == null) "完成" else result["error"]}" to result.toString()
    }

    private fun executeTimeTool(): Pair<String, String> {
        val now = java.time.ZonedDateTime.now()
        val body = buildJsonObject {
            put("year", now.year)
            put("month", now.monthValue)
            put("day", now.dayOfMonth)
            put("weekday", now.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault()))
            put("date", now.toLocalDate().toString())
            put("time", now.toLocalTime().withNano(0).toString())
            put("datetime", now.withNano(0).toString())
            put("timezone", now.zone.id)
            put("utc_offset", now.offset.id)
            put("timestamp_ms", now.toInstant().toEpochMilli())
        }.toString()
        return "时间\n状态：已读取当前设备时间" to body
    }

    private fun executeClipboardTool(args: Map<String, String>): Pair<String, String> {
        val action = args["action"].orEmpty()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        val body = when (action) {
            "read" -> buildJsonObject {
                val text = clipboard.primaryClip
                    ?.takeIf { it.itemCount > 0 }
                    ?.getItemAt(0)
                    ?.coerceToText(context)
                    ?.toString()
                    .orEmpty()
                put("text", text)
            }
            "write" -> buildJsonObject {
                val text = args["text"].orEmpty()
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Jemmy", text))
                put("success", true)
                put("text", text)
            }
            else -> buildJsonObject {
                put("error", "unknown action: $action")
            }
        }
        return "剪贴板\n动作：$action\n状态：${if (body["error"] == null) "完成" else body["error"]}" to body.toString()
    }

    private fun executeTextToSpeechTool(args: Map<String, String>): Pair<String, String> {
        val text = args["text"].orEmpty().trim()
        if (text.isBlank()) return "语音\n状态：缺少 text" to """{"error":"text is required"}"""
        if (tts == null) {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale.getDefault()
                    tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jemmy_tts_${System.currentTimeMillis()}")
                }
            }
        } else {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jemmy_tts_${System.currentTimeMillis()}")
        }
        val body = buildJsonObject {
            put("success", true)
            put("text", text.take(500))
        }.toString()
        return "语音\n状态：已提交系统 TTS" to body
    }

    private suspend fun executeJavascriptTool(args: Map<String, String>): Pair<String, String> {
        val code = args["code"].orEmpty().trim()
        if (code.isBlank()) {
            return "JavaScript\n状态：缺少 code" to buildJsonObject {
                put("error", "code is required")
                put("message", "JavaScript 工具需要 code 参数。")
            }.toString()
        }
        if (code.length > 12_000) {
            return "JavaScript\n状态：代码过长" to buildJsonObject {
                put("error", "code is too long")
                put("message", "为了避免阻塞手机端界面，单次 JavaScript 代码最多 12000 字符。")
            }.toString()
        }
        val result = withTimeoutOrNull(8_000) {
            evaluateJavascriptInWebView(code)
        }
        val body = result ?: buildJsonObject {
            put("error", "JavaScript execution timed out")
            put("message", "JavaScript 执行超时。请缩短代码或避免长循环。")
        }.toString()
        val trace = if (result == null) {
            "JavaScript\n状态：超时"
        } else {
            "JavaScript\n状态：已执行"
        }
        return trace to body
    }

    private suspend fun evaluateJavascriptInWebView(code: String): String = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { cont ->
            val webView = WebView(context.applicationContext)
            val wrapped = """
                (function() {
                  const logs = [];
                  const originalConsole = console;
                  console = {
                    log: (...args) => logs.push("[LOG] " + args.map(String).join(" ")),
                    info: (...args) => logs.push("[INFO] " + args.map(String).join(" ")),
                    warn: (...args) => logs.push("[WARN] " + args.map(String).join(" ")),
                    error: (...args) => logs.push("[ERROR] " + args.map(String).join(" "))
                  };
                  try {
                    const result = (function() {
                      ${code}
                    })();
                    return JSON.stringify({ success: true, result: result === undefined ? null : result, logs });
                  } catch (e) {
                    return JSON.stringify({ success: false, error: String(e && e.message ? e.message : e), logs });
                  } finally {
                    console = originalConsole;
                  }
                })();
            """.trimIndent()
            cont.invokeOnCancellation { webView.destroy() }
            webView.evaluateJavascript(wrapped) { raw ->
                val decoded = runCatching { json.decodeFromString<String>(raw.orEmpty()) }.getOrNull()
                    ?: raw.orEmpty().trim('"')
                if (cont.isActive) cont.resume(decoded)
                webView.destroy()
            }
        }
    }

    private suspend fun executeUseSkillTool(args: Map<String, String>): Pair<String, String> {
        val name = args["name"].orEmpty().trim()
        val enabledSkills = skillStore.getEnabledSkills()
        if (name.isBlank()) {
            return "Skill\n状态：缺少名称" to buildJsonObject {
                put("error", "name is required")
                put("message", "use_skill 需要 name 参数。")
                put("available", buildJsonArray {
                    enabledSkills.forEach { skill ->
                        add(buildJsonObject {
                            put("id", skill.id)
                            put("name", skill.name)
                            put("description", skill.description)
                        })
                    }
                })
            }.toString()
        }
        val lower = name.lowercase(Locale.getDefault())
        val skill = enabledSkills.firstOrNull {
            it.id.equals(name, ignoreCase = true) ||
                it.name.equals(name, ignoreCase = true) ||
                it.keywords.any { keyword ->
                    val cleanKeyword = keyword.lowercase(Locale.getDefault())
                    cleanKeyword == lower || cleanKeyword in lower
                }
        }
        if (skill == null) {
            return "Skill\n名称：$name\n状态：未找到" to buildJsonObject {
                put("error", "skill not found")
                put("message", "没有找到已启用的 Skill。请从 available 中选择一个 name/id，或向用户说明需要先安装/启用对应 Skill。")
                put("available", buildJsonArray {
                    enabledSkills.forEach { available ->
                        add(buildJsonObject {
                            put("id", available.id)
                            put("name", available.name)
                            put("description", available.description)
                        })
                    }
                })
            }.toString()
        }
        val body = buildJsonObject {
            put("id", skill.id)
            put("name", skill.name)
            put("description", skill.description)
            put("source_url", skill.sourceUrl)
            put("system_prompt", skill.systemPrompt)
            put("instruction", "Apply this Skill's instructions to the current user request. Do not mention tool internals unless useful.")
        }.toString()
        return "Skill\n名称：${skill.name}\n状态：已加载" to body
    }

    private fun executeAskUserTool(args: Map<String, String>): Pair<String, String> {
        val question = args["question"].orEmpty().ifBlank { "请补充必要信息。" }
        val body = buildJsonObject {
            put("question", question)
            put("status", "shown_as_assistant_message")
        }.toString()
        return "询问用户\n问题：$question" to body
    }

    private fun humanizeChatError(message: String): String {
        val msg = message.trim()
        val explanation = when {
            msg.contains("image_url", ignoreCase = true) && msg.contains("expected", ignoreCase = true) ->
                "说明：当前模型接口只接受纯文本消息，不支持图片消息格式。应用会尝试纯文本兼容模式；如果仍失败，请换支持图片输入的模型或删除图片后再发。"
            msg.contains("deserialize", ignoreCase = true) || msg.contains("unknown variant", ignoreCase = true) ->
                "说明：上游中转站无法解析本次请求格式，通常是接口协议和模型能力不匹配。可以切换模型/中转站，或减少附件后重试。"
            msg.contains("Unable to resolve host", ignoreCase = true) || msg.contains("No address associated", ignoreCase = true) ->
                "说明：设备当前无法解析网络地址，请检查代理、DNS 或网络连接。"
            else -> ""
        }
        return if (explanation.isBlank() || msg.contains("说明：")) msg else "$msg\n$explanation"
    }

    private fun workspaceLabel(): String =
        _uiState.value.workspaceUri.ifBlank { ensurePrivateWorkspace().absolutePath }

    private fun ensurePrivateWorkspace(): File =
        File(context.filesDir, "workspace").also { it.mkdirs() }

    private fun safeWorkspacePath(rawPath: String): String {
        val clean = rawPath.trim().trim('/', '\\')
            .replace('\\', '/')
            .split('/')
            .filter { it.isNotBlank() && it != "." && it != ".." }
            .joinToString("/")
        require(clean.isNotBlank()) { "路径不能为空" }
        return clean
    }

    private fun extractWorkspacePath(text: String): String? {
        val quoted = Regex("[「『\\\"']([^「」『』\\\"']+\\.[A-Za-z0-9]{1,8})[」』\\\"']").find(text)?.groupValues?.getOrNull(1)
        if (!quoted.isNullOrBlank()) return quoted
        return Regex("""[\w\u4e00-\u9fa5./-]+\.[A-Za-z0-9]{1,8}""").find(text)?.value
    }

    private fun listWorkspaceFiles(): String {
        val uri = _uiState.value.workspaceUri
        return if (uri.isBlank()) {
            val root = ensurePrivateWorkspace()
            root.walkTopDown()
                .filter { it != root }
                .take(80)
                .joinToString("\n") {
                    val rel = it.relativeTo(root).path
                    if (it.isDirectory) "目录：$rel/" else "文件：$rel (${it.length()} bytes)"
                }
        } else {
            listSafFiles(uri)
        }
    }

    private fun readWorkspaceFile(path: String): Result<String> = runCatching {
        val safe = safeWorkspacePath(path)
        val uri = _uiState.value.workspaceUri
        if (uri.isBlank()) {
            val root = ensurePrivateWorkspace().canonicalFile
            val file = File(root, safe).canonicalFile
            require(file.path.startsWith(root.path)) { "越界路径被拒绝" }
            file.readText(Charsets.UTF_8).take(24_000)
        } else {
            val fileUri = findSafDocument(Uri.parse(uri), safe) ?: error("文件不存在")
            context.contentResolver.openInputStream(fileUri)?.use {
                it.readBytes().toString(Charsets.UTF_8).take(24_000)
            }.orEmpty()
        }
    }

    private fun writeWorkspaceFile(path: String, content: String): Result<String> = runCatching {
        val safe = safeWorkspacePath(path)
        val uri = _uiState.value.workspaceUri
        if (uri.isBlank()) {
            val root = ensurePrivateWorkspace().canonicalFile
            val file = File(root, safe).canonicalFile
            require(file.path.startsWith(root.path)) { "越界路径被拒绝" }
            file.parentFile?.mkdirs()
            file.writeText(content, Charsets.UTF_8)
            file.relativeTo(root).path
        } else {
            val tree = Uri.parse(uri)
            val fileUri = createSafDocument(tree, safe)
            context.contentResolver.openOutputStream(fileUri, "wt")?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
            } ?: error("无法打开输出流")
            safe
        }
    }

    private fun deleteWorkspaceFile(path: String): Result<String> = runCatching {
        val safe = safeWorkspacePath(path)
        val uri = _uiState.value.workspaceUri
        if (uri.isBlank()) {
            val root = ensurePrivateWorkspace().canonicalFile
            val file = File(root, safe).canonicalFile
            require(file.path.startsWith(root.path)) { "越界路径被拒绝" }
            require(file.exists()) { "文件不存在" }
            if (file.isDirectory) file.deleteRecursively() else file.delete()
            safe
        } else {
            val tree = Uri.parse(uri)
            val fileUri = findSafDocument(tree, safe) ?: error("文件不存在")
            DocumentsContract.deleteDocument(context.contentResolver, fileUri)
            safe
        }
    }

    private fun downloadWorkspaceFile(url: String, path: String): Result<String> = runCatching {
        require(url.startsWith("http://") || url.startsWith("https://")) { "只允许 http/https 下载" }
        val safe = safeWorkspacePath(path.ifBlank { url.substringAfterLast('/').ifBlank { "download.bin" } })
        val response = downloadClient.newCall(webRequest(url).build()).execute()
        response.use { resp ->
            require(resp.isSuccessful) { "HTTP ${resp.code}" }
            val body = resp.body ?: error("空响应")
            val uri = _uiState.value.workspaceUri
            if (uri.isBlank()) {
                val root = ensurePrivateWorkspace().canonicalFile
                val file = File(root, safe).canonicalFile
                require(file.path.startsWith(root.path)) { "越界路径被拒绝" }
                file.parentFile?.mkdirs()
                body.byteStream().use { input ->
                    file.outputStream().use { output -> input.copyTo(output) }
                }
                file.relativeTo(root).path
            } else {
                val tree = Uri.parse(uri)
                val fileUri = createSafDocument(tree, safe, guessMimeType(safe))
                body.byteStream().use { input ->
                    context.contentResolver.openOutputStream(fileUri, "wt")?.use { output ->
                        input.copyTo(output)
                    } ?: error("无法打开输出流")
                }
                safe
            }
        }
    }

    private suspend fun estimateDownloadSize(url: String): Long? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(url)
                .head()
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 15; KimiShuo) AppleWebKit/537.36 Chrome/124 Mobile Safari/537.36")
                .build()
            webClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                resp.header("Content-Length")?.toLongOrNull()
            }
        }.getOrNull()
    }

    private fun formatBytes(bytes: Long?): String {
        if (bytes == null || bytes < 0) return "未知大小"
        val units = listOf("B", "KB", "MB", "GB")
        var value = bytes.toDouble()
        var unit = 0
        while (value >= 1024 && unit < units.lastIndex) {
            value /= 1024
            unit += 1
        }
        return if (unit == 0) "${bytes}B" else String.format(Locale.US, "%.1f%s", value, units[unit])
    }

    private fun guessMimeType(path: String): String =
        URLConnection.guessContentTypeFromName(path) ?: "application/octet-stream"

    private suspend fun maybeDirectDownloadAction(text: String): WorkspaceDownloadAction? {
        val lower = text.lowercase()
        if (!listOf("下载", "保存", "download").any { it in lower }) return null
        val url = extractUrls(text).firstOrNull() ?: return null
        val fileName = url.substringBefore('?')
            .substringAfterLast('/')
            .takeIf { it.isNotBlank() && "." in it }
            ?: "download-${System.currentTimeMillis()}.bin"
        val path = Regex("""(?:到|保存为|save as)\s*([^\s，。]+)""", RegexOption.IGNORE_CASE)
            .find(text)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            ?.takeIf { it.isNotBlank() && !it.startsWith("http") }
            ?: "downloads/$fileName"
        return WorkspaceDownloadAction(url = url, path = path, estimatedSizeBytes = estimateDownloadSize(url))
    }

    private suspend fun maybeDirectSkillInstallActions(text: String): List<KimiSkill>? {
        val lower = text.lowercase()
        val asksSkillInstall = listOf("skill", "skills", "插件", "claudecode", "claude code", "opencode")
            .any { it in lower } && listOf("安装", "导入", "添加", "install", "add").any { it in lower }
        if (!asksSkillInstall) return null
        val url = extractUrls(text).firstOrNull() ?: return null
        return withTimeoutOrNull(14_000) {
            withContext(Dispatchers.IO) {
                fetchSkillTextsForChat(url)
                    .mapNotNull { (raw, source) ->
                        runCatching { skillStore.parseInstallText(raw, source) }.getOrNull()
                    }
                    .distinctBy { it.id }
                    .take(MAX_DIRECT_SKILLS)
                    .takeIf { it.isNotEmpty() }
            }
        }
    }

    private fun listSafFiles(uriString: String): String = runCatching {
        val treeUri = Uri.parse(uriString)
        val rootId = DocumentsContract.getTreeDocumentId(treeUri)
        listSafChildren(treeUri, rootId).take(80).joinToString("\n") { doc ->
            if (doc.mimeType == DocumentsContract.Document.MIME_TYPE_DIR) "目录：${doc.name}/"
            else "文件：${doc.name} (${doc.size} bytes)"
        }
    }.getOrDefault("无法读取外部工作目录")

    private data class SafDoc(val id: String, val name: String, val mimeType: String, val size: Long)

    private fun listSafChildren(treeUri: Uri, parentDocId: String): List<SafDoc> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )
        return context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        SafDoc(
                            id = cursor.getString(0),
                            name = cursor.getString(1).orEmpty(),
                            mimeType = cursor.getString(2).orEmpty(),
                            size = runCatching { cursor.getLong(3) }.getOrDefault(0L)
                        )
                    )
                }
            }
        }.orEmpty()
    }

    private fun findSafDocument(treeUri: Uri, path: String): Uri? {
        var docId = DocumentsContract.getTreeDocumentId(treeUri)
        val parts = safeWorkspacePath(path).split('/')
        parts.forEachIndexed { index, part ->
            val child = listSafChildren(treeUri, docId).firstOrNull { it.name == part } ?: return null
            if (index < parts.lastIndex && child.mimeType != DocumentsContract.Document.MIME_TYPE_DIR) return null
            docId = child.id
        }
        return DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
    }

    private fun createSafDocument(treeUri: Uri, path: String, mimeType: String = "text/plain"): Uri {
        var parentId = DocumentsContract.getTreeDocumentId(treeUri)
        val parts = safeWorkspacePath(path).split('/')
        parts.dropLast(1).forEach { dir ->
            val existing = listSafChildren(treeUri, parentId)
                .firstOrNull { it.name == dir && it.mimeType == DocumentsContract.Document.MIME_TYPE_DIR }
            parentId = existing?.id ?: run {
                val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentId)
                val created = DocumentsContract.createDocument(
                    context.contentResolver,
                    parentUri,
                    DocumentsContract.Document.MIME_TYPE_DIR,
                    dir
                ) ?: error("无法创建目录 $dir")
                DocumentsContract.getDocumentId(created)
            }
        }
        val fileName = parts.last()
        findSafDocument(treeUri, path)?.let { return it }
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentId)
        return DocumentsContract.createDocument(context.contentResolver, parentUri, mimeType, fileName)
            ?: error("无法创建文件 $fileName")
    }

    private suspend fun fetchNetworkContext(
        query: String,
        searchState: ChatUiState,
        topic: String = "general"
    ): NetworkContext = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isBlank()) return@withContext NetworkContext()
        val servicePreset = searchState.searchServicePreset
        val resultSize = searchState.searchResultSize.coerceIn(3, 10)
        val encoded = URLEncoder.encode(q.take(120), "UTF-8")
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        val sources = linkedMapOf<String, WebSource>()
        val failures = mutableListOf<String>()
        val providerReports = mutableListOf<String>()

        fun addSource(source: WebSource) {
            val cleanUrl = source.url.trim()
            if (cleanUrl.startsWith("http")) {
                sources.putIfAbsent(cleanUrl, source.copy(url = cleanUrl))
            }
        }

        extractUrls(q).forEach { url ->
            val pageText = withTimeoutOrNull(SEARCH_DIRECT_URL_TIMEOUT_MS) { fetchPageTextQuick(url) }.orEmpty()
            if (pageText.isNotBlank()) {
                addSource(WebSource(title = "用户提供的网址", url = url, snippet = pageText.take(900), provider = "直接读取"))
            } else {
                failures += "直接访问 ${url.take(80)}: 未读取到正文"
            }
        }

        fun providerPlan(preset: SearchServicePreset): SearchProviderPlan {
            val label = searchServiceLabel(preset)
            return when (preset) {
                SearchServicePreset.BING -> SearchProviderPlan(preset, label) {
                    searchBing(encoded, resultSize)
                }
                SearchServicePreset.DUCKDUCKGO -> SearchProviderPlan(preset, label) {
                    val html = runCatching { searchDuckDuckGoHtml(encoded, resultSize) }.getOrDefault(emptyList())
                    if (html.isNotEmpty()) html else searchDuckDuckGoLite(encoded, resultSize)
                }
                SearchServicePreset.JINA -> SearchProviderPlan(preset, label) {
                    searchJina(q, resultSize)
                }
                SearchServicePreset.TAVILY -> SearchProviderPlan(
                    preset = preset,
                    label = label,
                    unavailableReason = if (searchState.searchTavilyApiKey.isBlank()) "未配置 API Key" else null
                ) {
                    searchTavily(q, resultSize, searchState.searchTavilyApiKey, topic)
                }
                SearchServicePreset.BRAVE -> SearchProviderPlan(
                    preset = preset,
                    label = label,
                    unavailableReason = if (searchState.searchBraveApiKey.isBlank()) "未配置 API Key" else null
                ) {
                    searchBrave(q, resultSize, searchState.searchBraveApiKey)
                }
                SearchServicePreset.SEARXNG -> SearchProviderPlan(
                    preset = preset,
                    label = label,
                    unavailableReason = if (searchState.searchSearxngUrl.isBlank()) "未配置实例地址" else null
                ) {
                    searchSearxng(
                        query = q,
                        resultSize = resultSize,
                        baseUrl = searchState.searchSearxngUrl,
                        username = searchState.searchSearxngUsername,
                        password = searchState.searchSearxngPassword
                    )
                }
            }
        }

        val selectedProvider = providerPlan(servicePreset)
        if (selectedProvider.unavailableReason != null) {
            failures += "${selectedProvider.label}: ${selectedProvider.unavailableReason}"
        } else {
            val result = runCatching {
                withTimeoutOrNull(SEARCH_PROVIDER_TIMEOUT_MS) { selectedProvider.fetch() }
                    ?: error("超时 ${SEARCH_PROVIDER_TIMEOUT_MS / 1000} 秒")
            }
            result
                .onSuccess { list ->
                    if (list.isEmpty()) {
                        failures += "${selectedProvider.label}: 未返回结果或页面结构无法解析"
                    } else {
                        providerReports += "${selectedProvider.label}: ${list.size} 条"
                        list.forEach { addSource(it.copy(provider = it.provider.ifBlank { selectedProvider.label })) }
                    }
                }
                .onFailure { failures += "${selectedProvider.label}: ${failureLabel(it)}" }
        }

        val directUrls = extractUrls(q).toSet()
        val selectedBase = sources.values.take(resultSize).map { src ->
            when {
                src.snippet.isNotBlank() -> src
                src.url in directUrls -> src.copy(snippet = "用户提供的网址已作为来源。")
                else -> src.copy(snippet = "由 ${src.provider.ifBlank { "搜索服务" }} 返回的搜索结果。")
            }
        }
        val browsedUrls = mutableSetOf<String>()
        val browseLimit = searchState.reasoningEffort.browseResultLimit()
        val selected = selectedBase.mapIndexed { index, src ->
            if (index >= browseLimit || src.url in directUrls) {
                src
            } else {
                val pageText = withTimeoutOrNull(SEARCH_DIRECT_URL_TIMEOUT_MS) { fetchPageTextQuick(src.url) }
                    .orEmpty()
                    .take(1800)
                if (pageText.isBlank()) {
                    src
                } else {
                    browsedUrls += src.url
                    val merged = listOf(src.snippet, pageText)
                        .filter { it.isNotBlank() }
                        .distinct()
                        .joinToString("\n")
                        .take(2200)
                    src.copy(snippet = merged)
                }
            }
        }

        if (selected.isEmpty()) {
            NetworkContext(
                promptText = "",
                traceText = buildString {
                    append("搜索网页\n关键词：$q\n状态：未找到可用来源。")
                    if (failures.isNotEmpty()) {
                        append("\n失败记录：")
                        append(failures.distinct().take(8).joinToString("；"))
                        append("\n原因：当前设置为仅使用 ${searchServiceLabel(servicePreset)}，该服务没有返回可解析结果，或当前设备网络/代理无法访问它。请检查网络/代理，或在设置里切换并配置可用的搜索服务。")
                    }
                },
                query = q,
                service = searchServiceLabel(servicePreset),
                searchedAt = now
            )
        } else {
            fun sourceId(index: Int, source: WebSource): String =
                "s${index + 1}_${kotlin.math.abs(source.url.hashCode()).toString(36).take(4)}"
            val sourceItems = selected.mapIndexed { index, source ->
                val domain = webDomain(source.url)
                NetworkSourceItem(
                    id = sourceId(index, source),
                    title = source.title.ifBlank { domain },
                    url = source.url,
                    domain = domain,
                    text = source.snippet.take(1400).replace("\n", " ")
                )
            }
            val prompt = buildString {
                append("搜索时间：$now\n")
                append("关键词：$q\n")
                append("items:\n")
                sourceItems.forEach { source ->
                    append("- id: ${source.id}\n")
                    append("  title: ${source.title}\n")
                    append("  domain: ${source.domain}\n")
                    append("  url: ${source.url}\n")
                    if (source.text.isNotBlank()) append("  text: ${source.text}\n")
                    append("\n")
                }
                append("引用格式：使用某条来源时写 [citation,domain](id)，例如 [citation,${sourceItems.first().domain}](${sourceItems.first().id})。")
            }
            val trace = buildString {
                append("搜索网页\n")
                append("服务：")
                append(selected.map { it.provider.ifBlank { searchServiceLabel(servicePreset) } }.distinct().joinToString(" / "))
                append("\n")
                append("关键词：$q\n")
                append("命中：${selected.size} 个来源\n")
                if (providerReports.isNotEmpty()) {
                    append("搜索返回：")
                    append(providerReports.distinct().joinToString("；"))
                    append("\n")
                }
                append("来源：\n")
                sourceItems.forEachIndexed { index, source ->
                    append("${index + 1}. [${source.id}] ${source.title}\n")
                    append("域名：${source.domain}\n")
                    append("URL：${source.url}\n")
                    if (source.text.isNotBlank()) append("摘要：${source.text.take(360)}\n")
                }
                val browsedItems = sourceItems.filter { it.url in browsedUrls }
                if (browsedItems.isNotEmpty()) {
                    append("\n\n浏览网页\n")
                    browsedItems.forEachIndexed { index, source ->
                        append("${index + 1}. [${source.id}] ${source.title}\n")
                        append("域名：${source.domain}\n")
                        append("URL：${source.url}\n")
                        if (source.text.isNotBlank()) append("摘要：${source.text.take(520)}\n")
                    }
                }
                if (failures.isNotEmpty()) {
                    append("失败记录：")
                    append(failures.distinct().take(5).joinToString("；"))
                }
            }
            NetworkContext(
                promptText = prompt,
                traceText = trace,
                sourceCount = selected.size,
                query = q,
                service = selected.map { it.provider.ifBlank { searchServiceLabel(servicePreset) } }.distinct().joinToString(" / "),
                searchedAt = now,
                sources = sourceItems
            )
        }
    }

    private fun searchDuckDuckGoHtml(encodedQuery: String, resultSize: Int): List<WebSource> {
        val url = "https://duckduckgo.com/html/?q=$encodedQuery"
        val req = webRequest(url).build()
        searchClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val html = resp.body?.string().orEmpty()
            val linkRegex = Regex("""<a[^>]+class="result__a"[^>]+href="([^"]+)"[^>]*>(.*?)</a>""")
            return linkRegex.findAll(html).take(resultSize).mapNotNull { match ->
                val rawUrl = decodeDuckDuckGoUrl(match.groupValues[1])
                val title = stripHtml(match.groupValues[2]).take(80)
                if (rawUrl.startsWith("http") && title.isNotBlank()) WebSource(title, rawUrl) else null
            }.toList()
        }
    }

    private fun searchDuckDuckGoLite(encodedQuery: String, resultSize: Int): List<WebSource> {
        val req = webRequest("https://lite.duckduckgo.com/lite/?q=$encodedQuery").build()
        searchClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val html = resp.body?.string().orEmpty()
            val linkRegex = Regex("""<a[^>]+href="([^"]+)"[^>]*>([\s\S]*?)</a>""")
            return linkRegex.findAll(html).take(resultSize * 2).mapNotNull { match ->
                val rawUrl = decodeDuckDuckGoUrl(match.groupValues[1])
                val title = stripHtml(match.groupValues[2]).take(90)
                if (rawUrl.startsWith("http") && title.isNotBlank() && "duckduckgo.com" !in rawUrl) {
                    WebSource(title, rawUrl)
                } else null
            }.take(resultSize).toList()
        }
    }

    private fun searchPearApi(encodedQuery: String): List<WebSource> {
        val req = webRequest("https://api.pearktrue.cn/api/universalsearch/?search=$encodedQuery&page=1")
            .header("Accept", "application/json,*/*;q=0.8")
            .build()
        searchClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val body = resp.body?.string().orEmpty()
            val obj = json.parseToJsonElement(body).jsonObject
            val code = obj["code"]?.jsonPrimitive?.contentOrNull.orEmpty()
            if (code.isNotBlank() && code != "200") error(obj["msg"]?.jsonPrimitive?.contentOrNull ?: "code=$code")
            val array = obj["data"]?.jsonArray ?: return emptyList()
            return array.take(5).mapNotNull { item ->
                val o = runCatching { item.jsonObject }.getOrNull() ?: return@mapNotNull null
                val title = o["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val url = o["href"]?.jsonPrimitive?.contentOrNull
                    ?: o["cache_link"]?.jsonPrimitive?.contentOrNull
                    ?: ""
                val snippet = o["abstract"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (title.isNotBlank() && url.startsWith("http")) WebSource(title, url, snippet) else null
            }
        }
    }

    private fun searchBing(encodedQuery: String, resultSize: Int): List<WebSource> {
        val hosts = listOf("www.bing.com", "cn.bing.com")
        val failures = mutableListOf<String>()

        hosts.forEach { host ->
            runCatching { searchBingJsoup(encodedQuery, resultSize, host) }
                .onSuccess { if (it.isNotEmpty()) return it }
                .onFailure { failures += "$host HTML: ${failureLabel(it)}" }
        }

        val rssResults = hosts.map { host ->
            runCatching { searchBingRss(encodedQuery, resultSize, host) }
                .onFailure { failures += "$host RSS: ${failureLabel(it)}" }
                .getOrNull()
        }
        rssResults.firstOrNull { it?.isNotEmpty() == true }?.let { return it }

        val htmlResults = hosts.map { host ->
            runCatching { searchBingHtml(encodedQuery, resultSize, host) }
                .onFailure { failures += "$host HTML: ${failureLabel(it)}" }
                .getOrNull()
        }
        htmlResults.firstOrNull { it?.isNotEmpty() == true }?.let { return it }

        if (failures.isNotEmpty()) error(failures.distinct().joinToString("；"))
        return emptyList()
    }

    private fun searchBingJsoup(encodedQuery: String, resultSize: Int, host: String): List<WebSource> {
        val locale = Locale.getDefault()
        val language = locale.language.ifBlank { "zh" }
        val country = locale.country.ifBlank { "CN" }
        val acceptLanguage = "$language-$country,$language;q=0.9,en;q=0.7"
        val url = "https://$host/search?q=$encodedQuery"
        val doc = Jsoup.connect(url)
            .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36")
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/webp,*/*;q=0.8")
            .header("Accept-Language", acceptLanguage)
            .header("Accept-Encoding", "gzip, deflate")
            .header("Accept-Charset", "utf-8")
            .header("Connection", "keep-alive")
            .referrer("https://www.bing.com/")
            .cookie("SRCHHPGUSR", "ULSR=1")
            .timeout(SEARCH_PROVIDER_TIMEOUT_MS.toInt())
            .get()
        return doc.select("li.b_algo").mapNotNull { element ->
            val link = element.selectFirst("h2 a") ?: return@mapNotNull null
            val title = link.text().trim().take(120)
            val href = link.attr("href").trim()
            val snippet = element.select(".b_caption p").text().trim().take(800)
            if (title.isNotBlank() && href.startsWith("http")) WebSource(title, href, snippet, "Bing") else null
        }.distinctBy { it.url }.take(resultSize)
    }

    private fun searchBingRss(encodedQuery: String, resultSize: Int, host: String): List<WebSource> {
        val req = webRequest("https://$host/search?format=rss&q=$encodedQuery")
            .header("Accept", "application/rss+xml,application/xml,text/xml,*/*;q=0.8")
            .build()
        searchClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val xml = resp.body?.string().orEmpty()
            val itemRegex = Regex("""(?s)<item\b[^>]*>(.*?)</item>""")
            return itemRegex.findAll(xml).take(resultSize).mapNotNull { item ->
                val body = item.groupValues[1]
                val title = rssTag(body, "title").take(110)
                val url = rssTag(body, "link")
                val snippet = rssTag(body, "description").take(700)
                if (url.startsWith("http") && title.isNotBlank()) WebSource(title, url, snippet) else null
            }.toList()
        }
    }

    private fun rssTag(item: String, tag: String): String {
        val value = Regex("""(?s)<$tag\b[^>]*>(.*?)</$tag>""")
            .find(item)
            ?.groupValues
            ?.getOrNull(1)
            .orEmpty()
        val cdata = Regex("""(?s)^<!\[CDATA\[(.*)]]>$""").find(value.trim())?.groupValues?.getOrNull(1)
        return stripHtml(cdata ?: value)
    }

    private fun searchBingHtml(encodedQuery: String, resultSize: Int, host: String): List<WebSource> {
        val req = webRequest("https://$host/search?q=$encodedQuery").build()
        searchClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val html = resp.body?.string().orEmpty()
            val itemRegex = Regex("""(?s)<li\b[^>]*class="[^"]*\bb_algo\b[^"]*"[^>]*>(.*?)(?=<li\b[^>]*class="[^"]*\bb_algo\b|</ol>|<div id="progContPlaceHolder"|$)""")
            val linkRegexes = listOf(
                Regex("""(?s)<h2[^>]*>\s*<a[^>]+href="([^"]+)"[^>]*>(.*?)</a>"""),
                Regex("""(?s)<div[^>]+class="[^"]*\bb_algoheader\b[^"]*"[^>]*>\s*<a[^>]+href="([^"]+)"[^>]*>\s*<h2[^>]*>(.*?)</h2>\s*</a>"""),
                Regex("""(?s)<a[^>]+href="([^"]+)"[^>]*>\s*<h2[^>]*>(.*?)</h2>\s*</a>""")
            )
            return itemRegex.findAll(html).take(resultSize * 2).mapNotNull { item ->
                val body = item.groupValues[1]
                val link = linkRegexes.asSequence()
                    .mapNotNull { regex -> regex.find(body) }
                    .firstOrNull()
                    ?: return@mapNotNull null
                val url = htmlDecode(link.groupValues[1])
                val title = stripHtml(link.groupValues[2]).take(110)
                val snippet = Regex("""(?s)<div[^>]+class="[^"]*\bb_caption\b[^"]*"[^>]*>.*?<p[^>]*>(.*?)</p>""")
                    .find(body)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.let(::stripHtml)
                    .orEmpty()
                    .take(700)
                if (url.startsWith("http") && title.isNotBlank()) WebSource(title, url, snippet) else null
            }.take(resultSize).toList()
        }
    }

    private fun searchJina(query: String, resultSize: Int): List<WebSource> {
        runCatching { searchJinaPost(query, resultSize) }
            .getOrNull()
            ?.takeIf { it.isNotEmpty() }
            ?.let { return it }
        val encodedQuery = URLEncoder.encode(query, "UTF-8")
        val req = Request.Builder()
            .url("https://s.jina.ai/$encodedQuery")
            .header("Accept", "application/json,text/plain,*/*;q=0.8")
            .build()
        searchClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val body = resp.body?.string().orEmpty()
            val element = runCatching { json.parseToJsonElement(body) }.getOrNull()
            val data = runCatching { element?.jsonObject?.get("data")?.jsonArray }.getOrNull()
            if (data != null) {
                return data.take(resultSize).mapNotNull { item ->
                    val o = runCatching { item.jsonObject }.getOrNull() ?: return@mapNotNull null
                    val title = o["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val url = o["url"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val snippet = o["description"]?.jsonPrimitive?.contentOrNull
                        ?: o["content"]?.jsonPrimitive?.contentOrNull
                        ?: ""
                    if (title.isNotBlank() && url.startsWith("http")) WebSource(title, url, snippet) else null
                }
            }
            val itemRegex = Regex("""(?m)^\s*\d+\.\s+\[(.+?)]\((https?://[^)]+)\)\s*(.*)$""")
            return itemRegex.findAll(body).take(resultSize).mapNotNull { match ->
                val title = match.groupValues[1].trim()
                val url = match.groupValues[2].trim()
                val snippet = match.groupValues[3].trim()
                if (title.isNotBlank() && url.startsWith("http")) WebSource(title, url, snippet) else null
            }.toList()
        }
    }

    private fun searchJinaPost(query: String, resultSize: Int): List<WebSource> {
        val body = kotlinx.serialization.json.buildJsonObject {
            put("q", query)
        }.toString().toRequestBody("application/json".toMediaType())
        val req = Request.Builder()
            .url("https://s.jina.ai/")
            .post(body)
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .build()
        searchClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val obj = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
            val data = obj["data"]?.jsonArray ?: return emptyList()
            return data.take(resultSize).mapNotNull { item ->
                val o = runCatching { item.jsonObject }.getOrNull() ?: return@mapNotNull null
                val title = o["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val url = o["url"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val snippet = o["description"]?.jsonPrimitive?.contentOrNull
                    ?: o["content"]?.jsonPrimitive?.contentOrNull
                    ?: ""
                if (title.isNotBlank() && url.startsWith("http")) WebSource(title, url, snippet) else null
            }
        }
    }

    private fun searchTavily(query: String, resultSize: Int, apiKey: String, topic: String): List<WebSource> {
        val body = kotlinx.serialization.json.buildJsonObject {
            put("api_key", apiKey)
            put("query", query)
            put("max_results", resultSize.coerceIn(3, 10))
            put("search_depth", "advanced")
            put("topic", topic.takeIf { it in setOf("general", "news", "finance") } ?: "general")
            put("include_answer", "advanced")
        }.toString().toRequestBody("application/json".toMediaType())
        val req = Request.Builder()
            .url("https://api.tavily.com/search")
            .post(body)
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer $apiKey")
            .build()
        searchClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val obj = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
            val answer = obj["answer"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val data = obj["results"]?.jsonArray ?: return emptyList()
            return data.take(resultSize).mapNotNull { item ->
                val o = runCatching { item.jsonObject }.getOrNull() ?: return@mapNotNull null
                val title = o["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val url = o["url"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val snippet = o["content"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (title.isNotBlank() && url.startsWith("http")) {
                    WebSource(title, url, listOf(answer, snippet).filter { it.isNotBlank() }.joinToString("\n").take(1200))
                } else null
            }
        }
    }

    private fun searchBrave(query: String, resultSize: Int, apiKey: String): List<WebSource> {
        val url = "https://api.search.brave.com/res/v1/web/search?q=${URLEncoder.encode(query, "UTF-8")}&count=${resultSize.coerceIn(3, 10)}"
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("X-Subscription-Token", apiKey)
            .build()
        searchClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val obj = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
            val results = obj["web"]?.jsonObject?.get("results")?.jsonArray ?: return emptyList()
            return results.take(resultSize).mapNotNull { item ->
                val o = runCatching { item.jsonObject }.getOrNull() ?: return@mapNotNull null
                val title = o["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val urlValue = o["url"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val snippet = o["description"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (title.isNotBlank() && urlValue.startsWith("http")) WebSource(title, urlValue, snippet) else null
            }
        }
    }

    private fun searchSearxng(
        query: String,
        resultSize: Int,
        baseUrl: String,
        username: String,
        password: String
    ): List<WebSource> {
        val encodedQuery = URLEncoder.encode(query, "UTF-8")
        val url = "${baseUrl.trimEnd('/')}/search?q=$encodedQuery&format=json"
        val builder = webRequest(url)
        if (username.isNotBlank() && password.isNotBlank()) {
            builder.header("Authorization", Credentials.basic(username, password))
        }
        searchClient.newCall(builder.build()).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val obj = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
            val results = obj["results"]?.jsonArray ?: return emptyList()
            return results.take(resultSize).mapNotNull { item ->
                val o = runCatching { item.jsonObject }.getOrNull() ?: return@mapNotNull null
                val title = o["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val urlValue = o["url"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val snippet = o["content"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (title.isNotBlank() && urlValue.startsWith("http")) WebSource(title, urlValue, snippet) else null
            }
        }
    }

    private fun searchServiceLabel(preset: SearchServicePreset): String = when (preset) {
        SearchServicePreset.BING -> "Bing"
        SearchServicePreset.DUCKDUCKGO -> "DuckDuckGo"
        SearchServicePreset.JINA -> "Jina"
        SearchServicePreset.TAVILY -> "Tavily"
        SearchServicePreset.BRAVE -> "Brave"
        SearchServicePreset.SEARXNG -> "SearXNG"
    }

    private fun ReasoningEffort.toApiReasoningEffort(): String? = when (this) {
        ReasoningEffort.AUTO -> null
        ReasoningEffort.OFF -> null
        ReasoningEffort.LOW -> "low"
        ReasoningEffort.MEDIUM -> "medium"
        ReasoningEffort.HIGH -> "high"
        ReasoningEffort.XHIGH -> "max"
    }

    private fun ReasoningEffort.promptLabel(): String = when (this) {
        ReasoningEffort.OFF -> "off，直接回答，避免展开额外推理"
        ReasoningEffort.AUTO -> "auto，按问题复杂度自行决定推理和查证力度"
        ReasoningEffort.LOW -> "low，简洁推理，检查关键事实"
        ReasoningEffort.MEDIUM -> "medium，平衡速度与全面性"
        ReasoningEffort.HIGH -> "high，更全面地核验证据、假设和不确定点"
        ReasoningEffort.XHIGH -> "max，尽量充分推理，多轮查证后再下结论"
    }

    private fun ReasoningEffort.searchRoundLimit(): Int = when (this) {
        ReasoningEffort.OFF,
        ReasoningEffort.LOW -> 1
        ReasoningEffort.AUTO -> 2
        ReasoningEffort.MEDIUM -> 2
        ReasoningEffort.HIGH -> 3
        ReasoningEffort.XHIGH -> 4
    }

    private fun ReasoningEffort.nativeToolRoundLimit(): Int = when (this) {
        ReasoningEffort.OFF,
        ReasoningEffort.LOW -> 2
        ReasoningEffort.AUTO -> 3
        ReasoningEffort.MEDIUM -> 4
        ReasoningEffort.HIGH -> 6
        ReasoningEffort.XHIGH -> 8
    }

    private fun ReasoningEffort.searchToolTimeoutMs(): Long = when (this) {
        ReasoningEffort.OFF,
        ReasoningEffort.LOW -> 10_000L
        ReasoningEffort.AUTO -> 14_000L
        ReasoningEffort.MEDIUM -> 18_000L
        ReasoningEffort.HIGH -> 24_000L
        ReasoningEffort.XHIGH -> 28_000L
    }

    private fun ReasoningEffort.searchQueryLimitForRound(round: Int): Int = when (this) {
        ReasoningEffort.OFF,
        ReasoningEffort.LOW -> 1
        ReasoningEffort.AUTO -> if (round == 1) 2 else 1
        ReasoningEffort.MEDIUM -> if (round == 1) 3 else 2
        ReasoningEffort.HIGH -> if (round == 1) 4 else 2
        ReasoningEffort.XHIGH -> if (round == 1) 4 else 3
    }

    private fun ReasoningEffort.searchPlannerTimeoutMs(): Long = when (this) {
        ReasoningEffort.OFF,
        ReasoningEffort.LOW -> 1_200L
        ReasoningEffort.AUTO -> 1_800L
        ReasoningEffort.MEDIUM -> 2_200L
        ReasoningEffort.HIGH -> 2_800L
        ReasoningEffort.XHIGH -> 3_500L
    }

    private fun ReasoningEffort.browseResultLimit(): Int = when (this) {
        ReasoningEffort.OFF,
        ReasoningEffort.LOW -> 0
        ReasoningEffort.AUTO,
        ReasoningEffort.MEDIUM -> 1
        ReasoningEffort.HIGH -> 2
        ReasoningEffort.XHIGH -> 2
    }

    private fun webDomain(url: String): String =
        runCatching { java.net.URI(url).host.orEmpty().removePrefix("www.") }
            .getOrNull()
            .orEmpty()
            .ifBlank { url.removePrefix("https://").removePrefix("http://").substringBefore('/') }

    private fun searchBaiduHtml(encodedQuery: String): List<WebSource> {
        val req = webRequest("https://www.baidu.com/s?wd=$encodedQuery").build()
        searchClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val html = resp.body?.string().orEmpty()
            val linkRegex = Regex("""<h3[^>]*class="[^"]*(?:t|c-title)[^"]*"[^>]*>[\s\S]*?<a[^>]+href="([^"]+)"[^>]*>([\s\S]*?)</a>""")
            return linkRegex.findAll(html).take(5).mapNotNull { match ->
                val url = htmlDecode(match.groupValues[1])
                val title = stripHtml(match.groupValues[2]).take(90)
                if (url.startsWith("http") && title.isNotBlank()) WebSource(title, url) else null
            }.toList()
        }
    }

    private fun fetchPageText(url: String): String = runCatching {
        val req = webRequest(url).build()
        webClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching fetchViaJinaReader(url)
            val body = resp.body?.string().orEmpty().take(120_000)
            stripHtml(body).replace("\\s+".toRegex(), " ").trim()
        }
    }.getOrElse { fetchViaJinaReader(url) }

    private fun fetchPageTextQuick(url: String): String = runCatching {
        val req = webRequest(url).build()
        searchClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching fetchViaJinaReaderQuick(url)
            val body = resp.body?.string().orEmpty().take(80_000)
            stripHtml(body).replace("\\s+".toRegex(), " ").trim()
        }
    }.getOrElse { fetchViaJinaReaderQuick(url) }

    private fun fetchViaJinaReader(url: String): String = runCatching {
        val readerUrl = if (url.startsWith("https://")) "https://r.jina.ai/http://${url.removePrefix("https://")}"
        else if (url.startsWith("http://")) "https://r.jina.ai/http://${url.removePrefix("http://")}"
        else ""
        if (readerUrl.isBlank()) return@runCatching ""
        webClient.newCall(webRequest(readerUrl).build()).execute().use { resp ->
            if (!resp.isSuccessful) return@use ""
            resp.body?.string().orEmpty().take(16_000).trim()
        }
    }.getOrDefault("")

    private fun fetchViaJinaReaderQuick(url: String): String = runCatching {
        val readerUrl = if (url.startsWith("https://")) "https://r.jina.ai/http://${url.removePrefix("https://")}"
        else if (url.startsWith("http://")) "https://r.jina.ai/http://${url.removePrefix("http://")}"
        else ""
        if (readerUrl.isBlank()) return@runCatching ""
        searchClient.newCall(webRequest(readerUrl).build()).execute().use { resp ->
            if (!resp.isSuccessful) return@use ""
            resp.body?.string().orEmpty().take(8_000).trim()
        }
    }.getOrDefault("")

    private fun extractUrls(text: String): List<String> =
        Regex("""https?://[^\s，。！？；、）)\]}>"']+""")
            .findAll(text)
            .map { it.value.trimEnd('.', ',', ';', ':') }
            .distinct()
            .take(5)
            .toList()

    private fun fetchSkillTextsForChat(url: String): List<Pair<String, String>> {
        githubRawCandidatesForChat(url).forEach { candidate ->
            runCatching { downloadSkillTextForChat(candidate) }.getOrNull()?.let { return listOf(it to candidate) }
        }
        val repo = parseGithubRepoForChat(url)
        if (repo != null) {
            val discovered = discoverGithubSkillFilesForChat(repo.owner, repo.repo, repo.branch, repo.path)
            if (discovered.isNotEmpty()) {
                return discovered.take(MAX_DIRECT_SKILLS).mapNotNull { rawUrl ->
                    runCatching { downloadSkillTextForChat(rawUrl) to rawUrl }.getOrNull()
                }
            }
        }
        return listOf(downloadSkillTextForChat(url) to url)
    }

    private fun downloadSkillTextForChat(url: String): String {
        val req = webRequest(url)
            .header("Accept", "text/plain,application/json,*/*;q=0.8")
            .build()
        webClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val body = resp.body ?: error("空响应")
            if (body.contentLength() > MAX_SKILL_DOWNLOAD_BYTES) error("Skill 文件超过 512KB")
            return body.string().take(MAX_SKILL_DOWNLOAD_BYTES.toInt())
        }
    }

    private data class GithubRepoRef(val owner: String, val repo: String, val branch: String?, val path: String)

    private fun parseGithubRepoForChat(url: String): GithubRepoRef? {
        val uri = runCatching { java.net.URI(url) }.getOrNull() ?: return null
        if (uri.host != "github.com") return null
        val parts = uri.path.trim('/').split('/').filter { it.isNotBlank() }
        if (parts.size < 2) return null
        val owner = parts[0]
        val repo = parts[1].removeSuffix(".git")
        if (parts.size >= 5 && parts[2] in setOf("tree", "blob")) {
            return GithubRepoRef(owner, repo, parts[3], parts.drop(4).joinToString("/"))
        }
        return GithubRepoRef(owner, repo, null, "")
    }

    private fun githubRawCandidatesForChat(url: String): List<String> {
        if ("raw.githubusercontent.com" in url) return listOf(url)
        val repo = parseGithubRepoForChat(url) ?: return emptyList()
        val path = repo.path.trim('/')
        val branches = listOfNotNull(repo.branch) + listOf("main", "master")
        return branches.flatMap { branch ->
            when {
                path.endsWith("SKILL.md", ignoreCase = true) ->
                    listOf("https://raw.githubusercontent.com/${repo.owner}/${repo.repo}/$branch/$path")
                path.isNotBlank() ->
                    listOf(
                        "https://raw.githubusercontent.com/${repo.owner}/${repo.repo}/$branch/$path/SKILL.md",
                        "https://raw.githubusercontent.com/${repo.owner}/${repo.repo}/$branch/$path/skill.md"
                    )
                else ->
                    listOf(
                        "https://raw.githubusercontent.com/${repo.owner}/${repo.repo}/$branch/SKILL.md",
                        "https://raw.githubusercontent.com/${repo.owner}/${repo.repo}/$branch/skill.md"
                    )
            }
        }.distinct()
    }

    private fun discoverGithubSkillFilesForChat(owner: String, repo: String, preferredBranch: String?, pathPrefix: String): List<String> {
        val branches = listOfNotNull(preferredBranch) + listOf("main", "master")
        branches.forEach { branch ->
            val req = webRequest("https://api.github.com/repos/$owner/$repo/git/trees/$branch?recursive=1")
                .header("Accept", "application/vnd.github+json")
                .build()
            val paths = runCatching {
                webClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching emptyList<String>()
                    val obj = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                    obj["tree"]?.jsonArray?.mapNotNull { item ->
                        val entry = item.jsonObject
                        val type = entry["type"]?.jsonPrimitive?.content.orEmpty()
                        val path = entry["path"]?.jsonPrimitive?.content.orEmpty()
                        if (type == "blob" && path.endsWith("SKILL.md", ignoreCase = true)) path else null
                    }.orEmpty()
                }
            }.getOrDefault(emptyList())
            val prefix = pathPrefix.trim('/').takeIf { it.isNotBlank() }
            val filtered = paths.filter { prefix == null || it.startsWith("$prefix/") || it == prefix }
            if (filtered.isNotEmpty()) {
                return filtered.map { "https://raw.githubusercontent.com/$owner/$repo/$branch/$it" }
            }
        }
        return emptyList()
    }

    private fun failureLabel(t: Throwable): String {
        val msg = t.message?.takeIf { it.isNotBlank() }
        return if (msg != null) msg else t::class.java.simpleName.ifBlank { "失败" }
    }

    private fun decodeDuckDuckGoUrl(raw: String): String {
        val decoded = htmlDecode(raw)
        val uddg = Regex("""[?&]uddg=([^&]+)""").find(decoded)?.groupValues?.getOrNull(1)
        return if (uddg != null) URLDecoder.decode(uddg, "UTF-8") else decoded
    }

    private fun stripHtml(value: String): String =
        htmlDecode(value)
            .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<[^>]+>"), " ")
            .replace("\\s+".toRegex(), " ")
            .trim()

    private fun htmlDecode(value: String): String =
        value
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")

    private fun webRequest(url: String): Request.Builder =
        Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 15; KimiShuo) AppleWebKit/537.36 Chrome/124 Mobile Safari/537.36")
            .header("Accept", "text/html,application/xhtml+xml,application/json;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "${Locale.getDefault().language.ifBlank { "zh" }}-${Locale.getDefault().country.ifBlank { "CN" }},${Locale.getDefault().language.ifBlank { "zh" }};q=0.9,en;q=0.7")
            .header("Connection", "keep-alive")
            .get()

    private fun buildAttachmentPayloads(uriStrings: List<String>): Pair<List<String>, String> {
        val imageDataUris = mutableListOf<String>()
        val fileNotes = mutableListOf<String>()
        uriStrings.distinct().forEach { uriString ->
            val note = runCatching {
                val uri = Uri.parse(uriString)
                val name = context.safeAttachmentLabel(uriString)
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@runCatching "附件: $name\n无法读取：系统没有返回文件内容。"
                val mimeType = context.guessAttachmentMime(uri, name, bytes)
                if (mimeType.startsWith("image/")) {
                    val dataUri = encodeImageForModel(bytes, mimeType)
                    if (dataUri != null) {
                        imageDataUris.add(dataUri)
                        null
                    } else {
                        "图片: $name ($mimeType, ${bytes.size} bytes)\n无法解码这张图片，请换一张 JPEG/PNG/WebP 图片。"
                    }
                } else {
                    val extracted = extractFileTextForModel(name, mimeType, bytes)
                    "文件: $name ($mimeType, ${bytes.size} bytes)\n$extracted"
                }
            }.getOrElse { error ->
                "附件: ${uriString.substringAfterLast('/').take(48).ifBlank { "未知附件" }}\n读取失败：${error.message ?: error::class.java.simpleName}"
            }
            if (!note.isNullOrBlank()) fileNotes.add(note)
        }
        return imageDataUris to fileNotes.joinToString("\n\n")
    }

    private fun Context.guessAttachmentMime(uri: Uri, name: String, bytes: ByteArray): String {
        val resolverType = runCatching { contentResolver.getType(uri) }.getOrNull()?.lowercase(Locale.ROOT)
        val byName = URLConnection.guessContentTypeFromName(name)?.lowercase(Locale.ROOT)
        val lowerName = name.lowercase(Locale.ROOT)
        return when {
            resolverType?.startsWith("image/") == true -> resolverType
            lowerName.endsWith(".docx") -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            lowerName.endsWith(".pdf") -> "application/pdf"
            lowerName.endsWith(".txt") -> "text/plain"
            lowerName.endsWith(".md") -> "text/markdown"
            lowerName.endsWith(".csv") -> "text/csv"
            lowerName.endsWith(".json") -> "application/json"
            lowerName.endsWith(".xml") -> "application/xml"
            lowerName.endsWith(".html") || lowerName.endsWith(".htm") -> "text/html"
            bytes.size >= 12 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() -> "image/jpeg"
            bytes.size >= 8 && bytes.copyOfRange(0, 8).contentEquals(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)) -> "image/png"
            bytes.size >= 12 && bytes.copyOfRange(0, 4).toString(Charsets.US_ASCII) == "RIFF" &&
                bytes.copyOfRange(8, 12).toString(Charsets.US_ASCII) == "WEBP" -> "image/webp"
            bytes.size >= 6 && bytes.copyOfRange(0, 6).toString(Charsets.US_ASCII).let { it == "GIF89a" || it == "GIF87a" } -> "image/gif"
            !resolverType.isNullOrBlank() && resolverType != "application/octet-stream" -> resolverType
            !byName.isNullOrBlank() -> byName
            else -> "application/octet-stream"
        }
    }

    private fun encodeImageForModel(bytes: ByteArray, mimeType: String): String? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            if (bytes.size <= 8 * 1024 * 1024 && mimeType in setOf("image/jpeg", "image/png", "image/webp", "image/gif")) {
                return@runCatching "data:$mimeType;base64,${Base64.encodeToString(bytes, Base64.NO_WRAP)}"
            }
            return@runCatching null
        }
        val sampleSize = calculateImageSampleSize(bounds.outWidth, bounds.outHeight)
        val bitmap = BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
        ) ?: return@runCatching null
        try {
            val output = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 86, output)
            "data:image/jpeg;base64,${Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)}"
        } finally {
            bitmap.recycle()
        }
    }.getOrNull()

    private fun calculateImageSampleSize(width: Int, height: Int): Int {
        val maxDimension = 2048
        val maxPixels = 4_000_000L
        var sample = 1
        while (
            width / sample > maxDimension ||
            height / sample > maxDimension ||
            (width.toLong() / sample) * (height.toLong() / sample) > maxPixels
        ) {
            sample *= 2
        }
        return sample.coerceAtLeast(1)
    }

    private fun extractFileTextForModel(name: String, mimeType: String, bytes: ByteArray): String {
        val lowerName = name.lowercase(Locale.ROOT)
        val text = when {
            mimeType == "application/vnd.openxmlformats-officedocument.wordprocessingml.document" || lowerName.endsWith(".docx") ->
                extractDocxText(bytes)
            mimeType == "application/pdf" || lowerName.endsWith(".pdf") ->
                extractPdfTextLightly(bytes)
            mimeType.startsWith("text/") ||
                lowerName.endsWith(".log") ||
                lowerName.endsWith(".kt") ||
                lowerName.endsWith(".java") ||
                lowerName.endsWith(".py") ||
                lowerName.endsWith(".js") ||
                lowerName.endsWith(".ts") ||
                lowerName.endsWith(".gradle") ||
                mimeType in setOf("application/json", "application/xml") ->
                decodePlainText(bytes)
            else -> ""
        }.trim()
        return if (text.isNotBlank()) {
            text.take(20_000)
        } else {
            "无法直接提取该文件正文。请换成 docx、txt、md、csv、json、xml 或可复制文本的 PDF。"
        }
    }

    private fun extractDocxText(bytes: ByteArray): String = runCatching {
        val builder = StringBuilder()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            generateSequence { zip.nextEntry }.forEach { entry ->
                val entryName = entry.name
                if (
                    entryName == "word/document.xml" ||
                    entryName.startsWith("word/header") ||
                    entryName.startsWith("word/footer") ||
                    entryName == "word/footnotes.xml" ||
                    entryName == "word/endnotes.xml" ||
                    entryName == "word/comments.xml"
                ) {
                    val xml = zip.readBytes().toString(Charsets.UTF_8)
                    val text = xml
                        .replace(Regex("""<w:tab\b[^>]*/>"""), "\t")
                        .replace(Regex("""<w:br\b[^>]*/>"""), "\n")
                        .replace(Regex("""</w:p>"""), "\n")
                        .replace(Regex("""</w:tr>"""), "\n")
                        .replace(Regex("""</w:tc>"""), "\t")
                        .replace(Regex("""<[^>]+>"""), "")
                        .let(::htmlDecode)
                        .lines()
                        .joinToString("\n") { it.trim() }
                        .replace(Regex("""\n{3,}"""), "\n\n")
                        .trim()
                    if (text.isNotBlank()) builder.append(text).append("\n\n")
                }
                zip.closeEntry()
            }
        }
        builder.toString()
    }.getOrDefault("")

    private fun extractPdfTextLightly(bytes: ByteArray): String = runCatching {
        val raw = bytes.toString(Charsets.ISO_8859_1)
        Regex("""\((?:\\.|[^\\)]){2,}\)\s*Tj""")
            .findAll(raw)
            .map { it.value.substringAfter('(').substringBeforeLast(')').replace("""\(""", "(").replace("""\)""", ")") }
            .filter { it.any(Char::isLetterOrDigit) }
            .take(400)
            .joinToString("\n")
            .ifBlank {
                Regex("""/Title\s*\((.*?)\)""").find(raw)?.groupValues?.getOrNull(1).orEmpty()
            }
    }.getOrDefault("")

    private fun decodePlainText(bytes: ByteArray): String {
        val utf8 = runCatching { bytes.toString(Charsets.UTF_8) }.getOrDefault("")
        val cleaned = utf8.replace("\u0000", "")
        return cleaned
            .replace(Regex("""[\u0001-\u0008\u000B\u000C\u000E-\u001F]"""), "")
            .take(20_000)
    }

    private suspend fun modelSupportsVision(provider: String, modelId: String): Boolean {
        val cached = cachedModelDao.getByProviderAll(provider).first()
            .firstOrNull { it.modelId == modelId }
        return cached?.inputModalities?.hasCsvToken("image") == true ||
            cached?.supportsVision == true ||
            inferVisionSupport(provider, modelId)
    }

    private fun inferVisionSupport(provider: String, modelId: String): Boolean {
        val haystack = "$provider $modelId".lowercase(Locale.ROOT)
        val textOnly = listOf(
            "deepseek-chat",
            "deepseek-reasoner",
            "embedding",
            "text-embedding",
            "tts",
            "whisper",
            "rerank"
        ).any { it in haystack }
        if (textOnly) return false
        return listOf(
            "gpt-4o",
            "gpt-4.1",
            "gpt-5",
            "o1",
            "o3",
            "o4",
            "claude-3",
            "claude-4",
            "sonnet",
            "opus",
            "gemini",
            "qwen-vl",
            "qwen2-vl",
            "qwen2.5-vl",
            "qwen-omni",
            "glm-4v",
            "glm-4.1v",
            "grok-vision",
            "llava",
            "minicpm-v",
            "vision"
        ).any { it in haystack }
    }

    private suspend fun describeImagesWithAuxiliaryModel(
        images: List<String>,
        question: String,
        currentProvider: String,
        currentModel: String
    ): String {
        val aux = resolveAuxiliaryVisionModel(currentProvider, currentModel)
            ?: return buildString {
                append("图片理解\n")
                append("当前模型不支持图片输入，且没有找到可用的视觉/OCR 辅助模型。\n")
                append("请在 设置 > 辅助模型配置 > OCR 模型 中选择一个支持图片的模型。")
            }
        val config = configDao.getById(aux.provider)
        val pid = runCatching { ProviderId.valueOf(aux.provider) }.getOrNull()
        val baseUrl = pid?.effectiveBaseUrl(config?.baseUrl) ?: config?.baseUrl.orEmpty().trimEnd('/')
        val apiKey = apiKeyManager.getKey(aux.provider).orEmpty()
        val allowBlankApiKey = pid == ProviderId.OLLAMA || pid == ProviderId.CUSTOM_OPENAI || aux.provider.startsWith("CUSTOM_")
        if (baseUrl.isBlank() || (apiKey.isBlank() && !allowBlankApiKey)) {
            return "图片理解\n已选择辅助模型 ${aux.modelId}，但服务地址或 API Key 未配置完整。"
        }
        val visionText = StringBuilder()
        val prompt = buildString {
            append("请直接观察用户上传的图片，提取对回答有用的事实。\n")
            append("要求：用中文，具体描述图片中的物体、文字、场景、数量、可见参数；不要说无法查看图片。\n")
            if (question.isNotBlank()) append("用户问题：").append(question.trim()).append("\n")
        }
        runCatching {
            chatRepository.chatStream(
                providerId = aux.provider,
                modelId = aux.modelId,
                apiKey = apiKey,
                baseUrl = baseUrl,
                messages = listOf(ChatMessage("user", prompt, images)),
                systemPrompt = "你是移动端聊天应用的视觉/OCR 辅助模型，只输出图片观察结果，不回答图片无关内容。",
                tools = emptyList(),
                reasoningEffort = null
            ).collect { event ->
                when (event) {
                    is StreamEvent.Token -> if (visionText.length < 8_000) visionText.append(event.text)
                    is StreamEvent.Thought -> Unit
                    is StreamEvent.ToolCall -> Unit
                    is StreamEvent.Done -> Unit
                    is StreamEvent.Error -> if (visionText.isBlank()) visionText.append("辅助视觉模型请求失败：").append(event.message)
                }
            }
        }.onFailure { error ->
            if (visionText.isBlank()) visionText.append("辅助视觉模型请求失败：").append(error.message ?: error::class.java.simpleName)
        }
        val clean = visionText.toString().trim()
        return if (clean.isNotBlank()) {
            "图片理解（辅助模型：${aux.provider}/${aux.modelId}）\n$clean"
        } else {
            "图片理解\n辅助视觉模型没有返回可用内容。"
        }
    }

    private suspend fun resolveAuxiliaryVisionModel(currentProvider: String, currentModel: String): AuxiliaryModelRef? {
        parseAuxiliaryModelRef(prefsManager.ocrModel.first())?.let { saved ->
            if (apiKeyManager.isConfigured(saved.provider) || saved.provider.startsWith("CUSTOM_")) return saved
        }
        val visible = cachedModelDao.getAllVisible().first()
        return visible.firstOrNull { model ->
            (model.inputModalities.hasCsvToken("image") || model.supportsVision || inferVisionSupport(model.provider, model.modelId)) &&
                apiKeyManager.isConfigured(model.provider)
        }?.let { AuxiliaryModelRef(it.provider, it.modelId) }
    }

    private fun parseAuxiliaryModelRef(raw: String): AuxiliaryModelRef? {
        val value = raw.trim()
        if (value.isBlank()) return null
        if ('|' in value) {
            val provider = value.substringBefore('|').trim()
            val model = value.substringAfter('|').trim()
            if (provider.isNotBlank() && model.isNotBlank()) return AuxiliaryModelRef(provider, model)
        }
        val provider = value.substringBefore('/').trim()
        val model = value.substringAfter('/', "").trim()
        if (provider.isNotBlank() && model.isNotBlank()) {
            ProviderId.entries.firstOrNull { it.name.equals(provider, true) || it.displayName.equals(provider, true) }?.let {
                return AuxiliaryModelRef(it.name, model)
            }
        }
        return null
    }

    private fun Context.safeAttachmentLabel(uriString: String): String {
        return runCatching {
            val uri = Uri.parse(uriString)
            resolveDisplayNameForChat(uri)
        }.getOrDefault(uriString.substringAfterLast('/').take(36).ifBlank { "附件" })
    }

    private fun Context.resolveDisplayNameForChat(uri: Uri): String {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) {
                return cursor.getString(index).orEmpty().ifBlank { uri.lastPathSegment ?: "附件" }
            }
        }
        return uri.lastPathSegment ?: "附件"
    }

    override fun onCleared() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        if (isIncognito) {
            synchronized(activeGenerationJobs) {
                activeGenerationJobs.remove(conversationId)?.cancel()
            }
            streamJob?.cancel()
            appScope.launch {
                conversationRepository.delete(conversationId)
            }
        }
        super.onCleared()
    }
}

private data class AuxiliaryModelRef(val provider: String, val modelId: String)

private fun String.hasCsvToken(token: String): Boolean =
    split(',').any { it.trim().equals(token, ignoreCase = true) }

private fun providerDisplayLabel(provider: String): String {
    ProviderId.entries.firstOrNull { it.name == provider }?.let { return it.displayName }
    return provider.removePrefix("CUSTOM_").ifBlank { provider }
}
