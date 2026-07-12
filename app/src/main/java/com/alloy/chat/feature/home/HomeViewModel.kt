package com.alloy.chat.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alloy.chat.core.database.dao.CachedModelDao
import com.alloy.chat.core.database.dao.ProviderConfigDao
import com.alloy.chat.core.datastore.PreferencesManager
import com.alloy.chat.core.datastore.ReasoningEffort
import com.alloy.chat.domain.model.ProviderId
import com.alloy.chat.domain.repository.ConversationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.*
import javax.inject.Inject

data class HomeUiState(
    val greeting: String = getTimeGreeting(),
    val userName: String = "",
    val quickModels: List<QuickModelOption> = emptyList(),
    val selectedModel: QuickModelOption? = null,
    val networkEnabled: Boolean = true,
    val reasoningEffort: ReasoningEffort = ReasoningEffort.OFF
)

data class QuickModelOption(
    val provider: String,
    val modelId: String,
    val displayName: String,
    val providerLabel: String
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val providerConfigDao: ProviderConfigDao,
    private val cachedModelDao: CachedModelDao,
    private val prefsManager: PreferencesManager,
    private val conversationRepository: ConversationRepository
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        observeQuickModels()
    }

    private fun observeQuickModels() {
        viewModelScope.launch {
            val prefsFlow = combine(
                prefsManager.defaultProvider,
                prefsManager.defaultModel,
                prefsManager.showSearch,
                prefsManager.reasoningEffort,
                prefsManager.userName
            ) { defaultProvider, defaultModel, networkEnabled, reasoningEffort, userName ->
                HomePrefs(defaultProvider, defaultModel, networkEnabled, reasoningEffort, userName)
            }
            combine(
                providerConfigDao.getAll(),
                cachedModelDao.getAllVisible(),
                prefsFlow
            ) { configs, visibleModels, prefs ->
                val enabledProviders = configs.filter { it.isEnabled }.map { it.provider }.toSet()
                val providerLabels = configs.associate { it.provider to providerDisplayLabel(it.provider) }
                val models = mutableListOf<QuickModelOption>()
                visibleModels
                    .filter { it.provider in enabledProviders }
                    .forEach { entity ->
                        val display = if (entity.detectedBrand.isNotBlank() && entity.detectedBrand != "unknown") {
                            entity.displayName
                        } else {
                            entity.displayName
                        }
                        models.add(
                            QuickModelOption(
                                provider = entity.provider,
                                modelId = entity.modelId,
                                displayName = display,
                                providerLabel = providerLabels[entity.provider] ?: providerDisplayLabel(entity.provider)
                            )
                        )
                    }
                val distinct = models.distinctBy { "${it.provider}:${it.modelId}" }
                val preferred = distinct.firstOrNull {
                    it.provider == prefs.defaultProvider && it.modelId == prefs.defaultModel
                }
                val firstPage = distinct.take(24)
                val quick = if (preferred != null && firstPage.none { it.provider == preferred.provider && it.modelId == preferred.modelId }) {
                    (listOf(preferred) + firstPage).distinctBy { "${it.provider}:${it.modelId}" }.take(24)
                } else {
                    firstPage
                }
                HomeModelSnapshot(quick, prefs.defaultProvider to prefs.defaultModel, prefs.networkEnabled, prefs.reasoningEffort, prefs.userName)
            }.collect { snapshot ->
                val selected = _state.value.selectedModel
                val preferredModel = snapshot.models.firstOrNull {
                    it.provider == snapshot.preferred.first && it.modelId == snapshot.preferred.second
                }
                val retainedModel = selected?.takeIf { old ->
                    snapshot.models.any { it.provider == old.provider && it.modelId == old.modelId }
                }
                _state.value = _state.value.copy(
                    quickModels = snapshot.models,
                    selectedModel = preferredModel ?: retainedModel ?: snapshot.models.firstOrNull(),
                    networkEnabled = snapshot.networkEnabled,
                    reasoningEffort = snapshot.reasoningEffort,
                    greeting = getTimeGreeting(),
                    userName = snapshot.userName
                )
            }
        }
    }

    fun selectModel(provider: String, modelId: String) {
        val selected = _state.value.quickModels.firstOrNull {
            it.provider == provider && it.modelId == modelId
        }
        if (selected != null) {
            _state.value = _state.value.copy(selectedModel = selected)
            viewModelScope.launch {
                prefsManager.setDefaultProvider(provider)
                prefsManager.setDefaultModel(modelId)
            }
        }
    }

    fun toggleNetworkEnabled() {
        viewModelScope.launch {
            prefsManager.setShowSearch(!_state.value.networkEnabled)
        }
    }

    fun setReasoningEffort(value: ReasoningEffort) {
        viewModelScope.launch {
            prefsManager.setReasoningEffort(value)
        }
    }

}

private data class HomeModelSnapshot(
    val models: List<QuickModelOption>,
    val preferred: Pair<String, String>,
    val networkEnabled: Boolean,
    val reasoningEffort: ReasoningEffort,
    val userName: String
)

private data class HomePrefs(
    val defaultProvider: String,
    val defaultModel: String,
    val networkEnabled: Boolean,
    val reasoningEffort: ReasoningEffort,
    val userName: String
)

private fun providerDisplayLabel(provider: String): String {
    ProviderId.entries.firstOrNull { it.name == provider }?.let { return it.displayName }
    return provider.removePrefix("CUSTOM_").ifBlank { provider }
}

fun getTimeGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..10 -> "早上好"
        in 11..17 -> "中午好"
        else -> "晚上好"
    }
}
