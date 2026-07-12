package com.alloy.chat.feature.conversation

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alloy.chat.domain.model.Conversation
import com.alloy.chat.domain.repository.ConversationRepository
import com.alloy.chat.core.datastore.PreferencesManager
import com.alloy.chat.feature.export.ImportEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ConversationListViewModel @Inject constructor(
    private val conversationRepository: ConversationRepository,
    private val importEngine: ImportEngine,
    private val prefsManager: PreferencesManager
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _newConversationId = MutableSharedFlow<Long>(replay = 1)
    val newConversationId: SharedFlow<Long> = _newConversationId.asSharedFlow()

    private val _importResult = MutableSharedFlow<Long?>()
    val importResult: SharedFlow<Long?> = _importResult.asSharedFlow()
    private val _selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedIds: StateFlow<Set<Long>> = _selectedIds.asStateFlow()
    private val _manageMode = MutableStateFlow(false)
    val manageMode: StateFlow<Boolean> = _manageMode.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val conversations: StateFlow<List<Conversation>> = _searchQuery
        .flatMapLatest { query ->
            if (query.isBlank()) conversationRepository.getAllConversations()
            else conversationRepository.searchConversations(query)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun createNew() = createWithText(null)

    suspend fun createNewSuspending(): Long {
        val conv = conversationWithDefaultModel()
        return conversationRepository.create(conv)
    }

    suspend fun createNewWithModelSuspending(provider: String, modelId: String): Long {
        val conv = Conversation(
            id = 0,
            title = "",
            modelProvider = provider,
            modelId = modelId
        )
        prefsManager.setDefaultProvider(provider)
        prefsManager.setDefaultModel(modelId)
        return conversationRepository.create(conv)
    }

    fun createWithText(initialText: String?) {
        viewModelScope.launch {
            val conv = conversationWithDefaultModel()
            val newId = conversationRepository.create(conv)
            _newConversationId.emit(newId)
        }
    }

    fun createNewWithModel(provider: String, modelId: String) {
        viewModelScope.launch {
            val conv = Conversation(
                id = 0,
                title = "",
                modelProvider = provider,
                modelId = modelId
            )
            prefsManager.setDefaultProvider(provider)
            prefsManager.setDefaultModel(modelId)
            val newId = conversationRepository.create(conv)
            _newConversationId.emit(newId)
        }
    }

    private suspend fun conversationWithDefaultModel(): Conversation {
        val provider = prefsManager.defaultProvider.first().takeIf { it.isNotBlank() }
        val modelId = prefsManager.defaultModel.first().takeIf { it.isNotBlank() }
        return Conversation(modelProvider = provider, modelId = modelId)
    }

    fun setSearch(query: String) { _searchQuery.value = query }
    fun toggleManageMode() {
        _manageMode.update { !it }
        if (!_manageMode.value) _selectedIds.value = emptySet()
    }
    fun toggleSelect(id: Long) {
        _selectedIds.update { prev -> if (id in prev) prev - id else prev + id }
    }
    fun clearSelection() { _selectedIds.value = emptySet() }

    fun importFromJson(uri: Uri) {
        viewModelScope.launch {
            importEngine.importFromJson(uri)
                .onSuccess { _importResult.emit(it) }
                .onFailure { _importResult.emit(null) }
        }
    }

    fun importFromMarkdown(uri: Uri) {
        viewModelScope.launch {
            importEngine.importFromMarkdown(uri)
                .onSuccess { _importResult.emit(it) }
                .onFailure { _importResult.emit(null) }
        }
    }

    fun importFromText(uri: Uri) {
        viewModelScope.launch {
            importEngine.importFromText(uri)
                .onSuccess { _importResult.emit(it) }
                .onFailure { _importResult.emit(null) }
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch { conversationRepository.delete(id) }
    }

    fun rename(id: Long, title: String) {
        val clean = title.trim().take(80)
        if (clean.isBlank()) return
        viewModelScope.launch { conversationRepository.updateTitle(id, clean) }
    }

    fun setPinned(id: Long, pinned: Boolean) {
        viewModelScope.launch { conversationRepository.setPinned(id, pinned) }
    }

    fun deleteSelected() {
        viewModelScope.launch {
            val ids = _selectedIds.value.toList()
            if (ids.isNotEmpty()) conversationRepository.deleteByIds(ids)
            _selectedIds.value = emptySet()
        }
    }

    fun moveSelectedToFolder(folderName: String) {
        viewModelScope.launch {
            val clean = folderName.trim()
            _selectedIds.value.forEach { id ->
                conversationRepository.updateFolder(id, clean)
            }
            _selectedIds.value = emptySet()
        }
    }

    fun reorderConversation(id: Long, moveUp: Boolean) {
        viewModelScope.launch {
            val list = conversations.value
            val index = list.indexOfFirst { it.id == id }
            if (index == -1) return@launch
            val target = if (moveUp) index - 1 else index + 1
            if (target !in list.indices) return@launch
            // Simple update timestamps to trigger reorder
            conversationRepository.updateTimestamp(list[index].id)
            conversationRepository.updateTimestamp(list[target].id)
        }
    }
}
