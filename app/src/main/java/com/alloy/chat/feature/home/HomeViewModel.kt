package com.alloy.chat.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alloy.chat.core.brand.ModelBrandRegistry
import com.alloy.chat.core.database.dao.CachedModelDao
import com.alloy.chat.core.database.dao.ProviderConfigDao
import com.alloy.chat.core.datastore.PreferencesManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.*
import javax.inject.Inject

data class HomeUiState(
    val greeting: String = getTimeGreeting(),
    val quickModels: List<QuickModelOption> = emptyList(),
    val selectedModel: QuickModelOption? = null
)

data class QuickModelOption(
    val provider: String, val modelId: String, val displayName: String
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val providerConfigDao: ProviderConfigDao,
    private val cachedModelDao: CachedModelDao,
    private val prefsManager: PreferencesManager
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        observeQuickModels()
    }

    private fun observeQuickModels() {
        viewModelScope.launch {
            combine(
                providerConfigDao.getAll(),
                cachedModelDao.getAllVisible(),
                prefsManager.defaultProvider,
                prefsManager.defaultModel
            ) { configs, visibleModels, defaultProvider, defaultModel ->
                val enabledProviders = configs.filter { it.isEnabled }.map { it.provider }.toSet()
                val models = mutableListOf<QuickModelOption>()
                visibleModels
                    .filter { it.provider in enabledProviders }
                    .forEach { entity ->
                        val brand = ModelBrandRegistry.getBrand(entity.detectedBrand)
                        val display = if (entity.detectedBrand.isNotBlank() && entity.detectedBrand != "unknown") {
                            entity.displayName
                        } else {
                            entity.displayName
                        }
                        models.add(QuickModelOption(entity.provider, entity.modelId, display))
                    }
                val distinct = models.distinctBy { "${it.provider}:${it.modelId}" }
                val preferred = distinct.firstOrNull {
                    it.provider == defaultProvider && it.modelId == defaultModel
                }
                val firstPage = distinct.take(24)
                val quick = if (preferred != null && firstPage.none { it.provider == preferred.provider && it.modelId == preferred.modelId }) {
                    (listOf(preferred) + firstPage).distinctBy { "${it.provider}:${it.modelId}" }.take(24)
                } else {
                    firstPage
                }
                quick to (defaultProvider to defaultModel)
            }.collect { (models, preferred) ->
                val selected = _state.value.selectedModel
                val preferredModel = models.firstOrNull {
                    it.provider == preferred.first && it.modelId == preferred.second
                }
                val retainedModel = selected?.takeIf { old ->
                    models.any { it.provider == old.provider && it.modelId == old.modelId }
                }
                _state.value = _state.value.copy(
                    quickModels = models,
                    selectedModel = preferredModel ?: retainedModel ?: models.firstOrNull()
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
}

fun getTimeGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..8 -> "早上好"
        in 9..11 -> "上午好"
        in 12..13 -> "中午好"
        in 14..17 -> "下午好"
        in 18..21 -> "晚上好"
        else -> "夜深了"
    }
}
