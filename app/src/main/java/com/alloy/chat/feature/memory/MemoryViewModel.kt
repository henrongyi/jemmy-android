package com.alloy.chat.feature.memory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alloy.chat.core.database.dao.MemoryCardDao
import com.alloy.chat.core.database.entity.MemoryCardEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MemoryViewModel @Inject constructor(
    private val memoryCardDao: MemoryCardDao
) : ViewModel() {

    val cards: StateFlow<List<MemoryCardEntity>> = memoryCardDao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun saveCard(key: String, value: String, groupName: String? = null) {
        viewModelScope.launch {
            memoryCardDao.upsert(MemoryCardEntity(key = key, value = value, groupName = groupName))
        }
    }

    fun toggleEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch { memoryCardDao.setEnabled(id, enabled) }
    }

    fun deleteCard(card: MemoryCardEntity) {
        viewModelScope.launch { memoryCardDao.delete(card) }
    }
}
