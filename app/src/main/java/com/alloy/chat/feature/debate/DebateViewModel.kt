package com.alloy.chat.feature.debate

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alloy.chat.core.security.ApiKeyManager
import com.alloy.chat.core.database.dao.*
import com.alloy.chat.core.database.entity.*
import com.alloy.chat.domain.model.*
import com.alloy.chat.ai.providers.ProviderRegistry
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class DebateStance(val label: String) {
    AFFIRMATIVE("正方"), NEGATIVE("反方"), NEUTRAL("自由"), MODERATOR("裁判")
}

enum class DebateMode { QUICK, DEEP }

data class ParticipantConfig(
    val provider: String, val modelId: String,
    val stance: DebateStance = DebateStance.NEUTRAL
)

data class ParticipantResult(
    val config: ParticipantConfig,
    val content: String = "",
    val isStreaming: Boolean = false,
    val isComplete: Boolean = false
)

data class DebateUiState(
    val topic: String = "",
    val participants: List<ParticipantConfig> = listOf(
        ParticipantConfig("DEEPSEEK", "deepseek-chat", DebateStance.AFFIRMATIVE),
        ParticipantConfig("OPENAI", "gpt-4o", DebateStance.NEGATIVE)
    ),
    val moderator: ParticipantConfig? = ParticipantConfig("DEEPSEEK", "deepseek-chat", DebateStance.MODERATOR),
    val mode: DebateMode = DebateMode.QUICK,
    val maxRounds: Int = 3,
    val isConfiguring: Boolean = true,

    val currentRound: Int = 0,
    val results: Map<Int, List<ParticipantResult>> = emptyMap(),
    val moderatorResult: String = "",
    val isRunning: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class DebateViewModel @Inject constructor(
    private val providerRegistry: ProviderRegistry,
    private val configDao: ProviderConfigDao,
    private val apiKeyManager: ApiKeyManager,
    private val cachedModelDao: CachedModelDao,
    private val messageDao: MessageDao,
    private val debateDao: DebateDao,
    private val participantDao: DebateParticipantDao
) : ViewModel() {

    private val _uiState = MutableStateFlow(DebateUiState())
    val uiState: StateFlow<DebateUiState> = _uiState.asStateFlow()

    fun setTopic(topic: String) { _uiState.update { it.copy(topic = topic) } }
    fun setMode(mode: DebateMode) { _uiState.update { it.copy(mode = mode) } }
    fun setMaxRounds(rounds: Int) { _uiState.update { it.copy(maxRounds = rounds) } }

    fun addParticipant(provider: String, modelId: String, stance: DebateStance) {
        _uiState.update { s ->
            s.copy(participants = s.participants + ParticipantConfig(provider, modelId, stance))
        }
    }

    fun removeParticipant(index: Int) {
        _uiState.update { s ->
            s.copy(participants = s.participants.filterIndexed { i, _ -> i != index })
        }
    }

    fun setModerator(provider: String, modelId: String) {
        _uiState.update { s -> s.copy(moderator = ParticipantConfig(provider, modelId, DebateStance.MODERATOR)) }
    }

    fun resetConfig() {
        _uiState.update { it.copy(isConfiguring = true, isRunning = false, results = emptyMap(), moderatorResult = "", currentRound = 0, error = null) }
    }

    fun startDebate() {
        val state = _uiState.value
        _uiState.update { it.copy(isRunning = true, isConfiguring = false, currentRound = 1, error = null) }

        viewModelScope.launch {
            when (state.mode) {
                DebateMode.QUICK -> runQuickMode(state)
                DebateMode.DEEP -> runDeepMode(state)
            }
        }
    }

    private suspend fun runQuickMode(state: DebateUiState) {
        val results = mutableMapOf<Int, List<ParticipantResult>>()
        val roundResults = mutableListOf<ParticipantResult>()

        state.participants.forEach { p ->
            val result = ParticipantResult(config = p, isStreaming = true)
            roundResults.add(result)
            _uiState.update { it.copy(results = mapOf(1 to roundResults.toList())) }

            val apiKey = apiKeyManager.getKey(p.provider) ?: ""
            val cfg = configDao.getById(p.provider)
            val baseUrl = cfg?.baseUrl?.ifBlank {
                runCatching { ProviderId.valueOf(p.provider) }.getOrNull()?.defaultBaseUrl ?: ""
            } ?: runCatching { ProviderId.valueOf(p.provider) }.getOrNull()?.defaultBaseUrl ?: ""

            val pid = runCatching { ProviderId.valueOf(p.provider) }.getOrNull() ?: return@forEach
            val provider = providerRegistry.get(pid)
            val request = ChatRequest(
                model = p.modelId,
                messages = listOf(ChatMessage("user", state.topic)),
                temperature = 0.7f
            )

            var fullContent = ""
            provider.chatStream(request, apiKey, baseUrl).collect { event ->
                when (event) {
                    is StreamEvent.Token -> {
                        fullContent += event.text
                        val idx = roundResults.indexOfFirst { it.config == p }
                        if (idx >= 0) {
                            roundResults[idx] = roundResults[idx].copy(content = fullContent, isStreaming = true)
                            _uiState.update { it.copy(results = mapOf(1 to roundResults.toList())) }
                        }
                    }
                    is StreamEvent.Done -> {
                        val idx = roundResults.indexOfFirst { it.config == p }
                        if (idx >= 0) {
                            roundResults[idx] = roundResults[idx].copy(isStreaming = false, isComplete = true)
                            _uiState.update { it.copy(results = mapOf(1 to roundResults.toList())) }
                        }
                    }
                    is StreamEvent.Error -> {
                        val idx = roundResults.indexOfFirst { it.config == p }
                        if (idx >= 0) {
                            roundResults[idx] = roundResults[idx].copy(content = fullContent + "\n\u26A0\ufe0f ${event.message}", isStreaming = false, isComplete = true)
                            _uiState.update { it.copy(results = mapOf(1 to roundResults.toList())) }
                        }
                    }
                    is StreamEvent.Thought, is StreamEvent.ToolCall -> {}
                }
            }
        }

        _uiState.update { it.copy(isRunning = false, currentRound = 0) }
    }

    private suspend fun runDeepMode(state: DebateUiState) {
        val allRounds = mutableMapOf<Int, List<ParticipantResult>>()
        var history = listOf<Message>()

        for (round in 1..state.maxRounds) {
            _uiState.update { it.copy(currentRound = round) }
            val roundResults = mutableListOf<ParticipantResult>()
            allRounds[round] = roundResults

            val roundPrompt = when (round) {
                1 -> "这是第一轮。请发表你的开题立论。"
                state.maxRounds -> "这是最后一轮。请做总结陈词。"
                else -> "这是第${round}轮。请针对对方的论点进行反驳。"
            }

            state.participants.forEach { p ->
                val result = ParticipantResult(config = p, isStreaming = true)
                roundResults.add(result)
                _uiState.update { it.copy(results = allRounds.toMap()) }

                val stancePrompt = when (p.stance) {
                    DebateStance.AFFIRMATIVE -> "你的立场：正方。坚定支持「${state.topic}」。"
                    DebateStance.NEGATIVE -> "你的立场：反方。坚决反对「${state.topic}」。"
                    DebateStance.NEUTRAL -> "你的立场：自由。给出独特视角。"
                    else -> ""
                }

                val historyText = history.joinToString("\n") { msg ->
                    "[${msg.modelProvider ?: msg.role}] ${msg.content}"
                }

                val apiKey = apiKeyManager.getKey(p.provider) ?: ""
                val cfg = configDao.getById(p.provider)
                val baseUrl = cfg?.baseUrl?.ifBlank {
                    runCatching { ProviderId.valueOf(p.provider) }.getOrNull()?.defaultBaseUrl ?: ""
                } ?: runCatching { ProviderId.valueOf(p.provider) }.getOrNull()?.defaultBaseUrl ?: ""

                val pid = runCatching { ProviderId.valueOf(p.provider) }.getOrNull() ?: return@forEach
                val provider = providerRegistry.get(pid)
                val messages = mutableListOf(ChatMessage("system", "$stancePrompt\n$roundPrompt"))
                if (historyText.isNotBlank()) {
                    messages.add(ChatMessage("user", "前几轮的辩论记录：\n$historyText\n\n请发表你的观点。"))
                } else {
                    messages.add(ChatMessage("user", state.topic))
                }

                val request = ChatRequest(model = p.modelId, messages = messages)

                var fullContent = ""
                provider.chatStream(request, apiKey, baseUrl).collect { event ->
                    when (event) {
                        is StreamEvent.Token -> {
                            fullContent += event.text
                            val idx = roundResults.indexOfFirst { it.config == p }
                            if (idx >= 0) {
                                roundResults[idx] = roundResults[idx].copy(content = fullContent, isStreaming = true)
                                _uiState.update { it.copy(results = allRounds.toMap()) }
                            }
                        }
                        is StreamEvent.Done -> {
                            val idx = roundResults.indexOfFirst { it.config == p }
                            if (idx >= 0) {
                                roundResults[idx] = roundResults[idx].copy(isStreaming = false, isComplete = true)
                                _uiState.update { it.copy(results = allRounds.toMap()) }
                            }
                        }
                        is StreamEvent.Error -> {
                            val idx = roundResults.indexOfFirst { it.config == p }
                            if (idx >= 0) {
                                roundResults[idx] = roundResults[idx].copy(content = fullContent + "\n\u26A0\ufe0f ${event.message}", isStreaming = false, isComplete = true)
                                _uiState.update { it.copy(results = allRounds.toMap()) }
                            }
                        }
                        is StreamEvent.Thought, is StreamEvent.ToolCall -> {}
                    }
                }

                history = history + Message(
                    id = 0,
                    conversationId = 0,
                    role = MessageRole.ASSISTANT,
                    content = "[${p.stance.label}] $fullContent",
                    modelProvider = p.provider,
                    modelId = p.modelId
                )
            }

            val mod = state.moderator
            if (mod != null) {
                val judgePrompt = "你是辩论裁判。请综合评估本轮表现。\n\n" +
                    roundResults.joinToString("\n\n") { "[${it.config.stance.label} / ${it.config.modelId}] ${it.content}" } +
                    "\n\n请给出你的评判。"

                val apiKey = apiKeyManager.getKey(mod.provider) ?: ""
                val cfg = configDao.getById(mod.provider)
                val baseUrl = cfg?.baseUrl?.ifBlank {
                    runCatching { ProviderId.valueOf(mod.provider) }.getOrNull()?.defaultBaseUrl ?: ""
                } ?: runCatching { ProviderId.valueOf(mod.provider) }.getOrNull()?.defaultBaseUrl ?: ""

                val modPid = runCatching { ProviderId.valueOf(mod.provider) }.getOrNull()
                if (modPid != null) {
                    val provider = providerRegistry.get(modPid)
                    val request = ChatRequest(
                        model = mod.modelId,
                        messages = listOf(ChatMessage("user", judgePrompt))
                    )

                    var judgeContent = ""
                    provider.chatStream(request, apiKey, baseUrl).collect { event ->
                        when (event) {
                            is StreamEvent.Token -> {
                                judgeContent += event.text
                                _uiState.update { it.copy(moderatorResult = judgeContent) }
                            }
                            is StreamEvent.Done -> {
                                _uiState.update { it.copy(moderatorResult = judgeContent) }
                            }
                            is StreamEvent.Error -> {
                                judgeContent += "\n\u26A0\ufe0f ${event.message}"
                                _uiState.update { it.copy(moderatorResult = judgeContent) }
                            }
                            is StreamEvent.Thought, is StreamEvent.ToolCall -> {}
                        }
                    }
                }
            }
        }

        _uiState.update { it.copy(isRunning = false, currentRound = 0) }
    }
}
