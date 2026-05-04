package com.alloy.chat.feature.chat

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Base64
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.qualifiers.ApplicationContext
import com.alloy.chat.core.database.dao.CachedModelDao
import com.alloy.chat.core.database.dao.MemoryCardDao
import com.alloy.chat.core.database.dao.ProviderConfigDao
import com.alloy.chat.core.brand.ModelBrandRegistry
import com.alloy.chat.core.datastore.PreferencesManager
import com.alloy.chat.core.security.ApiKeyManager
import com.alloy.chat.core.skills.KimiSkillRegistry
import com.alloy.chat.core.skills.SkillStore
import com.alloy.chat.core.skills.KimiSkill
import com.alloy.chat.data.remote.provider.ProviderRegistry
import com.alloy.chat.domain.model.*
import com.alloy.chat.domain.repository.ChatRepository
import com.alloy.chat.domain.repository.ConversationRepository
import com.alloy.chat.feature.export.ExportEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder
import java.net.URLConnection
import java.nio.charset.Charset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Inject

data class ModelOption(val provider: String, val modelId: String, val displayName: String)
data class NetworkContext(val promptText: String = "", val traceText: String = "")
private data class NetworkPlan(val shouldSearch: Boolean, val queries: List<String>, val reason: String)
private data class WorkspaceContext(val promptText: String = "", val traceText: String = "")
data class WorkspaceWritePreview(val path: String, val preview: String)
data class WorkspaceDeletePreview(val path: String)
data class WorkspaceDownloadPreview(val url: String, val path: String, val estimatedSizeBytes: Long? = null)
data class SkillInstallPreview(val name: String, val description: String, val sourceUrl: String, val promptPreview: String)
private data class WebSource(val title: String, val url: String, val snippet: String = "")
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
    val showReasoning: Boolean = true,
    val globalInstruction: String = "",
    val workspaceUri: String = "",
    val pendingWorkspaceWrites: List<WorkspaceWritePreview> = emptyList(),
    val pendingWorkspaceDeletes: List<WorkspaceDeletePreview> = emptyList(),
    val pendingWorkspaceDownloads: List<WorkspaceDownloadPreview> = emptyList(),
    val pendingSkillInstalls: List<SkillInstallPreview> = emptyList(),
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

    private val conversationId: Long = savedStateHandle.get<Long>("conversationId") ?: error("conversationId required")
    private val initialText: String? = savedStateHandle.get<String>("initialText")
    private val navProvider: String? = savedStateHandle.get<String>("provider")
    private val navModelId: String? = savedStateHandle.get<String>("modelId")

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
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .callTimeout(6, TimeUnit.SECONDS)
        .build()
    private val downloadClient: OkHttpClient = client.newBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .build()

    init {
        viewModelScope.launch {
            launch {
                prefsManager.showSearch.collect { enabled ->
                    _uiState.update { it.copy(networkEnabled = enabled) }
                }
            }
            launch {
                prefsManager.showReasoning.collect { enabled ->
                    _uiState.update { it.copy(showReasoning = enabled) }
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
                    _uiState.update { it.copy(messages = msgs) }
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

            // 3. 首次触发模型同步
            loadModelsForProviderSuspending(provider)

            // 4. 处理 initialText
            if (!initialText.isNullOrBlank()) {
                val current = _uiState.value
                if (current.currentProvider.isNotBlank() && current.currentModel.isNotBlank()) {
                    // 延迟一帧确保 UI 已准备好
                    delay(200)
                    val sent = sendMessage(initialText)
                    // 如果发送失败（如 apiKey 为空），保留到 pendingInput 让用户手动重试
                    if (!sent) {
                        _uiState.update { it.copy(pendingInput = initialText) }
                    }
                } else {
                    _uiState.update { it.copy(pendingInput = initialText) }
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
        val allModels = visibleModels
            .filter { it.provider in enabledProviders }
            .map {
                val brand = ModelBrandRegistry.getBrand(it.detectedBrand)
                val label = if (brand.brandId != "unknown" && it.detectedBrand.isNotBlank()) {
                    "${brand.shortName} · ${it.displayName.substringAfterLast("·").trim().takeIf { s -> s.isNotBlank() } ?: it.displayName}"
                } else it.displayName
                ModelOption(it.provider, it.modelId, label)
            }
            .distinctBy { "${it.provider}:${it.modelId}" }

        val finalModels = if (allModels.isEmpty()) {
            listOf(ModelOption("", "", "请先在设置中配置 API 提供商"))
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

    fun sendMessage(content: String, attachments: List<String> = emptyList()): Boolean {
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

        streamJob?.cancel()
        val requestId = activeRequestId + 1
        activeRequestId = requestId

        streamJob = viewModelScope.launch {
            val config = configDao.getById(state.currentProvider)
            val pid = runCatching { ProviderId.valueOf(state.currentProvider) }.getOrNull()
            val baseUrl = pid?.effectiveBaseUrl(config?.baseUrl)
                ?: config?.baseUrl.orEmpty().trimEnd('/')
            if (baseUrl.isBlank()) {
                _uiState.update { it.copy(error = "无法获取 ${state.currentProvider} 的 API 地址") }
                return@launch
            }

            fun buildAttachmentPayloads(uriStrings: List<String>): Pair<List<String>, String> {
                val imageDataUris = mutableListOf<String>()
                val fileNotes = mutableListOf<String>()
                uriStrings.forEach { uriStr ->
                    runCatching {
                        val uri = Uri.parse(uriStr)
                        val mimeType = context.contentResolver.getType(uri) ?: "application/octet-stream"
                        val name = uri.lastPathSegment ?: "file"
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            val bytes = stream.readBytes()
                            if (mimeType.startsWith("image/")) {
                                val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                                imageDataUris.add("data:$mimeType;base64,$base64")
                            } else {
                                val text = runCatching {
                                    String(bytes.copyOfRange(0, minOf(bytes.size, 16000)), Charset.forName("UTF-8"))
                                }.getOrDefault("")
                                val preview = text.replace("\u0000", "").take(4000)
                                fileNotes.add("文件: $name ($mimeType, ${bytes.size} bytes)\n$preview")
                            }
                        }
                    }
                }
                return imageDataUris to fileNotes.joinToString("\n\n")
            }

            val previousMessages = _uiState.value.messages
            val userMsg = Message(
                conversationId = conversationId, role = MessageRole.USER,
                content = content, modelProvider = state.currentProvider, modelId = state.currentModel,
                attachments = attachments
            )
            conversationRepository.insertMessage(userMsg)

            // 自动生成对话标题（首次发送时）
            val conv = conversationRepository.getById(conversationId)
            if (conv != null && (conv.title.isBlank() || conv.title == "新对话")) {
                val newTitle = content.trim().replace("\\s+".toRegex(), " ").take(24)
                    .let { if (content.length > 24) "$it..." else it }
                conversationRepository.updateTitle(conversationId, newTitle)
            }

            // 先落库用户消息和 AI 占位消息，联网/附件处理较慢时 UI 也能立即反馈。
            conversationRepository.updateTimestamp(conversationId)
            val assistantId = conversationRepository.insertMessage(
                Message(
                    conversationId = conversationId, role = MessageRole.ASSISTANT,
                    content = "",
                    reasoning = "",
                    isStreaming = true,
                    modelProvider = state.currentProvider, modelId = state.currentModel
                )
            )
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
                    pendingWorkspaceAssistantReasoning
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
                    pendingWorkspaceAssistantReasoning
                )
                publishPendingActions()
                _uiState.update { it.copy(isStreaming = false) }
                currentAssistantMessageId = null
                return@launch
            }

            val (_, fileNoteText) = buildAttachmentPayloads(attachments)
            val enabledSkills = skillStore.getEnabledSkills()
            val activeSkill = KimiSkillRegistry.resolve(content, enabledSkills)
            val workspaceContext = runCatching { buildWorkspaceContext(content) }
                .getOrElse { WorkspaceContext(traceText = "工作目录\n状态：准备失败：${it.message ?: "未知错误"}") }
            val networkPlan = if (_uiState.value.networkEnabled) {
                runCatching {
                    decideNetworkPlan(content, state.currentProvider, state.currentModel, apiKey, baseUrl)
                }.getOrElse {
                    localNetworkPlan(content).copy(reason = "模型联网规划失败，已使用客户端规则：${it.message ?: "未知错误"}")
                }
            } else {
                NetworkPlan(false, emptyList(), "联网开关已关闭。")
            }
            val networkContext = if (networkPlan.shouldSearch) {
                val query = networkPlan.queries.joinToString(" ").ifBlank { content }
                withTimeoutOrNull(22_000) {
                    runCatching {
                        val fetched = fetchNetworkContext(query)
                        fetched.copy(
                            traceText = buildString {
                                append("联网决策：")
                                append(networkPlan.reason.ifBlank { "模型判断需要联网。" })
                                append("\n")
                                if (networkPlan.queries.isNotEmpty()) {
                                    append("查询词：")
                                    append(networkPlan.queries.joinToString(" | "))
                                    append("\n")
                                }
                                append(fetched.traceText)
                            }
                        )
                    }.getOrElse {
                        NetworkContext(traceText = "联网检索\n查询：$query\n状态：检索失败：${it.message ?: "未知错误"}")
                    }
                } ?: NetworkContext(traceText = "联网检索\n查询：$query\n状态：超时，已跳过联网资料，继续回答。")
            } else {
                NetworkContext(
                    traceText = if (networkPlan.reason.isNotBlank() && networkPlan.reason != "联网开关已关闭。") {
                        "联网决策：未联网\n原因：${networkPlan.reason}"
                    } else ""
                )
            }
            if (!isActiveRequest()) {
                conversationRepository.deleteMessage(assistantId)
                return@launch
            }
            val finalUserContent = buildString {
                append(content)
                if (fileNoteText.isNotBlank()) {
                    append("\n\n[用户附加文件内容摘录]\n")
                    append(fileNoteText)
                }
                if (workspaceContext.promptText.isNotBlank()) {
                    append("\n\n[基米说工作目录上下文]\n")
                    append(workspaceContext.promptText)
                }
                if (networkContext.promptText.isNotBlank()) {
                    append("\n\n[联网检索结果]\n")
                    append(networkContext.promptText)
                }
            }
            val skillTrace = activeSkill?.let { "Skill\n已启用：${it.name}\n${it.description}" }.orEmpty()
            val initialReasoning = listOf(skillTrace, networkContext.traceText, workspaceContext.traceText)
                .filter { it.isNotBlank() }
                .joinToString("\n\n")
            if (initialReasoning.isNotBlank()) {
                conversationRepository.updateMessageContent(assistantId, "", initialReasoning)
            }

            val memoryCards = memoryCardDao.getEnabled().first()
            val systemPrompt = buildString {
                append("当前客户端正在调用的模型标识：provider=${state.currentProvider}, model=${state.currentModel}。\n")
                append("当用户询问当前模型名称、编号、模型身份或上游模型时，请如实回答这个客户端收到的模型标识；如果不知道真实上游内部编号，请明确说明不知道，不要拒绝或装作无法回答。\n\n")
                append("你运行在基米说 App 中，具备受限工作目录能力。客户端会把用户选择的工作目录或 App 私有工作目录限制为唯一可读写范围。\n")
                append("当用户明确要求创建或修改文件时，你可以在最终回答末尾输出动作块：<workspace_write path=\"相对路径/文件名.txt\">文件完整内容</workspace_write>。\n")
                append("当用户明确要求删除工作目录内文件时，你可以输出：<workspace_delete path=\"相对路径/文件名.txt\"/>。\n")
                append("当用户明确要求下载网络文件到工作目录时，你可以输出：<workspace_download url=\"https://...\" path=\"相对路径/文件名.ext\"/>。客户端会先估算大小并要求用户确认，确认前不得声称已下载。\n")
                append("重要：不要说“我不能访问 GitHub / 不能下载 / 没有 HTTP 客户端”。基米说客户端会替你执行联网搜索、网页读取、GitHub 访问、URL 下载和 Skill 安装确认。你只需要给出准确 URL 或动作块；信息不足时先要求用户提供仓库/URL。\n")
                append("如果用户要求安装 Claude Code / opencode / agent skills 风格的 SKILL.md，你可以建议用户在设置-Skills 用 GitHub 仓库/目录/文件 URL 安装；如果你已经知道具体 SKILL.md 内容，也可以输出 skill_install 动作块申请安装。\n")
                append("不要尝试访问工作目录以外的路径，不要请求 shell 权限；读取和列出文件时，客户端会把可用内容放入“基米说工作目录上下文”。\n\n")
                append("基米说支持手机端 Skills。当前已启用 Skills：\n")
                append(KimiSkillRegistry.summary(enabledSkills).ifBlank { "（无）" })
                append("\n\n")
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
                if (memoryCards.isNotEmpty()) {
                    append("以下是你应该记住的用户信息：\n")
                    append(memoryCards.joinToString("\n") { "${it.key}: ${it.value}" })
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
                return ChatMessage(msg.role.name.lowercase(), contentWithFiles, images)
            }

            val (currentImages, _) = buildAttachmentPayloads(attachments)
            val history = previousMessages.filter { it.content.isNotBlank() && !it.isStreaming }
                .map { messageToChatMessage(it) } + ChatMessage("user", finalUserContent, currentImages)

            val contentBuilder = StringBuilder()
            val reasoningBuilder = StringBuilder(initialReasoning)
            var workspaceWritesApplied = false

            try {
                chatRepository.chatStream(
                    providerId = state.currentProvider, modelId = state.currentModel,
                    apiKey = apiKey, baseUrl = baseUrl,
                    messages = history, systemPrompt = systemPrompt
                ).collect { event ->
                    if (!isActiveRequest()) return@collect
                    when (event) {
                        is StreamEvent.Token -> {
                            contentBuilder.append(event.text)
                            conversationRepository.updateMessageContent(assistantId, contentBuilder.toString(), reasoningBuilder.toString())
                        }
                        is StreamEvent.Thought -> {
                            reasoningBuilder.append(event.text)
                            conversationRepository.updateMessageContent(assistantId, contentBuilder.toString(), reasoningBuilder.toString())
                        }
                        is StreamEvent.Done -> {
                            if (!workspaceWritesApplied) {
                                val (cleanContent, trace) = applyAssistantActionsFromResponse(contentBuilder.toString(), assistantId)
                                contentBuilder.clear()
                                contentBuilder.append(cleanContent)
                                if (trace.isNotBlank()) {
                                    if (reasoningBuilder.isNotBlank()) reasoningBuilder.append("\n\n")
                                    reasoningBuilder.append(trace)
                                }
                                workspaceWritesApplied = true
                            }
                            conversationRepository.finalizeStreaming(assistantId, contentBuilder.toString(), reasoningBuilder.toString())
                            if (hasPendingActions()) {
                                pendingWorkspaceAssistantId = assistantId
                                pendingWorkspaceAssistantContent = contentBuilder.toString()
                                pendingWorkspaceAssistantReasoning = reasoningBuilder.toString()
                                publishPendingActions()
                            } else {
                                clearPendingWorkspaceWrites()
                            }
                            _uiState.update { it.copy(isStreaming = false) }
                        }
                        is StreamEvent.Error -> {
                            val errContent = if (contentBuilder.isNotEmpty()) {
                                "${contentBuilder}\n\n\u26A0\ufe0f ${event.message}"
                            } else {
                                "请求失败：${event.message}"
                            }
                            conversationRepository.finalizeStreaming(assistantId, errContent, reasoningBuilder.toString())
                            _uiState.update { it.copy(isStreaming = false, error = event.message) }
                        }
                    }
                }
                if (_uiState.value.isStreaming && isActiveRequest()) {
                    if (!workspaceWritesApplied) {
                        val (cleanContent, trace) = applyAssistantActionsFromResponse(contentBuilder.toString(), assistantId)
                        contentBuilder.clear()
                        contentBuilder.append(cleanContent)
                        if (trace.isNotBlank()) {
                            if (reasoningBuilder.isNotBlank()) reasoningBuilder.append("\n\n")
                            reasoningBuilder.append(trace)
                        }
                        workspaceWritesApplied = true
                    }
                    conversationRepository.finalizeStreaming(assistantId, contentBuilder.toString(), reasoningBuilder.toString())
                    if (hasPendingActions()) {
                        pendingWorkspaceAssistantId = assistantId
                        pendingWorkspaceAssistantContent = contentBuilder.toString()
                        pendingWorkspaceAssistantReasoning = reasoningBuilder.toString()
                        publishPendingActions()
                    } else {
                        clearPendingWorkspaceWrites()
                    }
                    _uiState.update { it.copy(isStreaming = false) }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                if (!isActiveRequest()) {
                    conversationRepository.deleteMessage(assistantId)
                    clearPendingWorkspaceWrites()
                    _uiState.update { it.copy(isStreaming = false) }
                    return@launch
                }
                conversationRepository.finalizeStreaming(assistantId, contentBuilder.toString(), reasoningBuilder.toString())
                _uiState.update { it.copy(isStreaming = false) }
            } catch (e: Exception) {
                if (!isActiveRequest()) {
                    conversationRepository.deleteMessage(assistantId)
                    clearPendingWorkspaceWrites()
                    _uiState.update { it.copy(isStreaming = false) }
                    return@launch
                }
                val errContent = if (contentBuilder.isNotEmpty()) {
                    "${contentBuilder}\n\n\u26A0\ufe0f ${e.message}"
                } else {
                    "请求失败：${e.message ?: "未知错误"}"
                }
                conversationRepository.finalizeStreaming(assistantId, errContent, reasoningBuilder.toString())
                _uiState.update { it.copy(isStreaming = false, error = e.message ?: "请求失败") }
            } finally {
                if (currentAssistantMessageId == assistantId) {
                    currentAssistantMessageId = null
                }
            }
        }
        return true
    }

    fun stopStreaming() {
        val assistantId = currentAssistantMessageId
        activeRequestId += 1
        currentAssistantMessageId = null
        streamJob?.cancel()
        streamJob = null
        clearPendingWorkspaceWrites()
        _uiState.update { it.copy(isStreaming = false, streamingContent = "", error = null) }
        assistantId?.let { id ->
            viewModelScope.launch { conversationRepository.deleteMessage(id) }
        }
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
            conversationRepository.updateMessageContent(assistantId, pendingWorkspaceAssistantContent, updatedReasoning)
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

    fun deleteMessage(messageId: Long) {
        viewModelScope.launch { conversationRepository.deleteMessage(messageId) }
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

    private suspend fun decideNetworkPlan(
        userText: String,
        providerId: String,
        modelId: String,
        apiKey: String,
        baseUrl: String
    ): NetworkPlan {
        val localPlan = localNetworkPlan(userText)
        if (userText.trim().length < 3) return NetworkPlan(false, emptyList(), "问题太短。")
        if (!localPlan.shouldSearch) return localPlan

        val plannerSystem = """
            你是基米说的联网决策器。判断回答用户问题是否需要实时互联网。
            需要联网的情况：用户明确说上网/搜索/查一下/最新/今天/价格/开源时间/新闻/网页链接/实时资料，或你的知识可能过期。
            不需要联网的情况：普通闲聊、写作、翻译、代码解释、常识性问题。
            只输出 JSON，不要解释，格式：
            {"search":true,"queries":["短搜索词1","短搜索词2"],"reason":"一句话原因"}
        """.trimIndent()

        val plannedText = withTimeoutOrNull(8_000) {
            val out = StringBuilder()
            chatRepository.chatStream(
                providerId = providerId,
                modelId = modelId,
                apiKey = apiKey,
                baseUrl = baseUrl,
                messages = listOf(ChatMessage("user", userText.take(600))),
                systemPrompt = plannerSystem
            ).collect { event ->
                when (event) {
                    is StreamEvent.Token -> out.append(event.text)
                    is StreamEvent.Error -> throw IllegalStateException(event.message)
                    else -> Unit
                }
            }
            out.toString()
        }

        val modelPlan = parseNetworkPlan(plannedText.orEmpty())
        return when {
            localPlan.shouldSearch && modelPlan?.shouldSearch != true -> localPlan.copy(
                reason = "用户问题包含显式联网意图，客户端规则覆盖模型规划。"
            )
            modelPlan != null -> modelPlan
            else -> localPlan.copy(
                reason = if (localPlan.shouldSearch) localPlan.reason else "模型联网规划超时或不可用，客户端判断无需联网。"
            )
        }
    }

    private fun localNetworkPlan(text: String): NetworkPlan {
        val q = text.trim()
        val lower = q.lowercase()
        val explicitRealtime = listOf(
            "上网", "联网", "搜索", "搜一下", "查一下", "最新", "今天", "昨天",
            "什么时候", "开源", "新闻", "价格", "官网", "网页", "http://", "https://",
            "github", "release", "current", "latest", "today", "现在", "仓库", "repo"
        ).any { it in lower }
        val skillOrDownloadNeedsWeb = listOf(
            "skill", "skills", "插件", "claudecode", "claude code", "opencode", "下载", "安装"
        ).any { it in lower } && listOf(
            "http://", "https://", "github", "仓库", "repo", "搜索", "搜一下", "查一下"
        ).any { it in lower }
        val need = explicitRealtime || skillOrDownloadNeedsWeb
        return if (need) {
            NetworkPlan(true, listOf(q.take(80)), "问题包含实时/网页/搜索意图。")
        } else {
            NetworkPlan(false, emptyList(), "未发现明确联网意图。")
        }
    }

    private fun parseNetworkPlan(raw: String): NetworkPlan? {
        val jsonText = Regex("""\{[\s\S]*\}""").find(raw)?.value ?: return null
        val obj = runCatching { json.parseToJsonElement(jsonText).jsonObject }.getOrNull() ?: return null
        val search = runCatching { obj["search"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() }.getOrNull() ?: false
        val queries = runCatching {
            obj["queries"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull?.trim() }
        }.getOrNull().orEmpty().filter { it.isNotBlank() }.take(3)
        val reason = obj["reason"]?.jsonPrimitive?.contentOrNull.orEmpty()
        return NetworkPlan(search, queries, reason)
    }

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

    private suspend fun fetchNetworkContext(query: String): NetworkContext = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.length < 3) return@withContext NetworkContext(traceText = "联网已开启，但问题太短，未执行检索。")
        val encoded = URLEncoder.encode(q.take(120), "UTF-8")
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        val sources = linkedMapOf<String, WebSource>()
        val failures = mutableListOf<String>()

        fun addSource(source: WebSource) {
            val cleanUrl = source.url.trim()
            if (cleanUrl.startsWith("http")) {
                sources.putIfAbsent(cleanUrl, source.copy(url = cleanUrl))
            }
        }

        extractUrls(q).forEach { url ->
            val pageText = fetchPageText(url)
            if (pageText.isNotBlank()) {
                addSource(WebSource(title = "用户提供的网址", url = url, snippet = pageText.take(700)))
            } else {
                failures += "直接访问 ${url.take(80)}: 未读取到正文"
            }
        }

        runCatching {
            val instantUrl = "https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1"
            val req = webRequest(instantUrl).build()
            webClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body?.string().orEmpty()
                val obj = json.parseToJsonElement(body).jsonObject
                val abstract = runCatching { obj["AbstractText"]?.jsonPrimitive?.content }.getOrNull().orEmpty().trim()
                val abstractUrl = runCatching { obj["AbstractURL"]?.jsonPrimitive?.content }.getOrNull().orEmpty().trim()
                if (abstract.isNotBlank()) {
                    val title = runCatching { obj["Heading"]?.jsonPrimitive?.content }.getOrNull().orEmpty().ifBlank { "DuckDuckGo 摘要" }
                    val url = abstractUrl.ifBlank { "https://duckduckgo.com/?q=$encoded" }
                    addSource(WebSource(title = title, url = url, snippet = abstract))
                }
                obj["RelatedTopics"]?.jsonArray?.take(5)?.forEach { item ->
                    val o = runCatching { item.jsonObject }.getOrNull() ?: return@forEach
                    val text = runCatching { o["Text"]?.jsonPrimitive?.content }.getOrNull().orEmpty()
                    val firstUrl = runCatching { o["FirstURL"]?.jsonPrimitive?.content }.getOrNull().orEmpty()
                    if (text.isNotBlank() && firstUrl.startsWith("http")) {
                        addSource(WebSource(
                            title = text.substringBefore(" - ").take(64).ifBlank { "DuckDuckGo 结果" },
                            url = firstUrl,
                            snippet = text.take(260)
                        ))
                    }
                }
            }
        }.onFailure { failures += "DuckDuckGo Instant: ${failureLabel(it)}" }

        runCatching { searchDuckDuckGoHtml(encoded) }
            .onSuccess { it.forEach(::addSource) }
            .onFailure { failures += "DuckDuckGo HTML: ${failureLabel(it)}" }

        runCatching { searchDuckDuckGoLite(encoded) }
            .onSuccess { it.forEach(::addSource) }
            .onFailure { failures += "DuckDuckGo Lite: ${failureLabel(it)}" }

        runCatching { searchBingHtml(encoded) }
            .onSuccess { it.forEach(::addSource) }
            .onFailure { failures += "Bing: ${failureLabel(it)}" }

        runCatching { searchBaiduHtml(encoded) }
            .onSuccess { it.forEach(::addSource) }
            .onFailure { failures += "Baidu: ${failureLabel(it)}" }

        val directUrls = extractUrls(q).toSet()
        val selected = sources.values.take(4).mapIndexed { index, src ->
            val shouldReadPage = index < 2 || src.url in directUrls
            val pageText = if (shouldReadPage) fetchPageText(src.url) else ""
            when {
                pageText.isNotBlank() -> src.copy(
                    snippet = buildString {
                        if (src.snippet.isNotBlank()) {
                            append("搜索摘要：")
                            append(src.snippet.take(260))
                            append("\n")
                        }
                        append("页面正文摘录：")
                        append(pageText.take(900))
                    }
                )
                src.snippet.isNotBlank() -> src
                else -> {
                    failures += "读取 ${src.url.take(80)}: 未读取到正文"
                    src
                }
            }
        }

        if (selected.isEmpty()) {
            NetworkContext(
                promptText = "",
                traceText = buildString {
                    append("联网检索\n查询：$q\n状态：未检索到可用来源。\n")
                    if (failures.isNotEmpty()) append("失败记录：\n${failures.joinToString("\n")}")
                }
            )
        } else {
            val prompt = buildString {
                append("检索时间：$now\n")
                append("查询：$q\n")
                selected.forEachIndexed { index, source ->
                    append("${index + 1}. ${source.title}\n")
                    append("URL: ${source.url}\n")
                    if (source.snippet.isNotBlank()) append("摘要: ${source.snippet}\n")
                    append("\n")
                }
                append("请基于以上联网资料回答；如果资料不足，请明确说明。不要声称自己无法联网，因为客户端已经替你完成了检索和网页读取。")
            }
            val trace = buildString {
                append("联网检索\n")
                append("查询：$q\n")
                append("已搜索并读取网页来源：\n")
                selected.forEachIndexed { index, source ->
                    append("${index + 1}. ${source.title}\n${source.url}\n")
                }
                if (failures.isNotEmpty()) {
                    append("备用引擎失败记录：\n")
                    append(failures.joinToString("\n"))
                }
            }
            NetworkContext(prompt, trace)
        }
    }

    private fun searchDuckDuckGoHtml(encodedQuery: String): List<WebSource> {
        val url = "https://duckduckgo.com/html/?q=$encodedQuery"
        val req = webRequest(url).build()
        webClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val html = resp.body?.string().orEmpty()
            val linkRegex = Regex("""<a[^>]+class="result__a"[^>]+href="([^"]+)"[^>]*>(.*?)</a>""")
            return linkRegex.findAll(html).take(5).mapNotNull { match ->
                val rawUrl = decodeDuckDuckGoUrl(match.groupValues[1])
                val title = stripHtml(match.groupValues[2]).take(80)
                if (rawUrl.startsWith("http") && title.isNotBlank()) WebSource(title, rawUrl) else null
            }.toList()
        }
    }

    private fun searchDuckDuckGoLite(encodedQuery: String): List<WebSource> {
        val req = webRequest("https://lite.duckduckgo.com/lite/?q=$encodedQuery").build()
        webClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val html = resp.body?.string().orEmpty()
            val linkRegex = Regex("""<a[^>]+href="([^"]+)"[^>]*>([\s\S]*?)</a>""")
            return linkRegex.findAll(html).take(12).mapNotNull { match ->
                val rawUrl = decodeDuckDuckGoUrl(match.groupValues[1])
                val title = stripHtml(match.groupValues[2]).take(90)
                if (rawUrl.startsWith("http") && title.isNotBlank() && "duckduckgo.com" !in rawUrl) {
                    WebSource(title, rawUrl)
                } else null
            }.take(5).toList()
        }
    }

    private fun searchPearApi(encodedQuery: String): List<WebSource> {
        val req = webRequest("https://api.pearktrue.cn/api/universalsearch/?search=$encodedQuery&page=1")
            .header("Accept", "application/json,*/*;q=0.8")
            .build()
        webClient.newCall(req).execute().use { resp ->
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

    private fun searchBingHtml(encodedQuery: String): List<WebSource> {
        val req = webRequest("https://www.bing.com/search?q=$encodedQuery").build()
        webClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val html = resp.body?.string().orEmpty()
            val itemRegex = Regex("""<li class="b_algo"[\s\S]*?<h2[^>]*>\s*<a[^>]+href="([^"]+)"[^>]*>([\s\S]*?)</a>[\s\S]*?(?:<p[^>]*>([\s\S]*?)</p>)?""")
            return itemRegex.findAll(html).take(5).mapNotNull { match ->
                val url = htmlDecode(match.groupValues[1])
                val title = stripHtml(match.groupValues[2]).take(90)
                val snippet = stripHtml(match.groupValues.getOrNull(3).orEmpty()).take(260)
                if (url.startsWith("http") && title.isNotBlank()) WebSource(title, url, snippet) else null
            }.toList()
        }
    }

    private fun searchBaiduHtml(encodedQuery: String): List<WebSource> {
        val req = webRequest("https://www.baidu.com/s?wd=$encodedQuery").build()
        webClient.newCall(req).execute().use { resp ->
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
            .get()
}
