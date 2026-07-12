package com.alloy.chat.feature.assistant

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alloy.chat.domain.model.Assistant
import com.alloy.chat.domain.model.AssistantRepository
import com.alloy.chat.domain.model.AssistantRepositoryImpl
import com.alloy.chat.ui.components.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * 助手列表 ViewModel
 */
class AssistantListViewModel(
    private val repository: AssistantRepository = AssistantRepositoryImpl()
) : ViewModel() {

    private val _assistants = MutableStateFlow<List<Assistant>>(emptyList())
    val assistants: StateFlow<List<Assistant>> = _assistants

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    init {
        loadAssistants()
    }

    fun loadAssistants() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                _assistants.value = repository.getAllAssistants()
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun createAssistant(assistant: Assistant) {
        viewModelScope.launch {
            repository.createAssistant(assistant)
            loadAssistants()
        }
    }

    fun updateAssistant(assistant: Assistant) {
        viewModelScope.launch {
            repository.updateAssistant(assistant)
            loadAssistants()
        }
    }

    fun deleteAssistant(id: String) {
        viewModelScope.launch {
            repository.deleteAssistant(id)
            loadAssistants()
        }
    }

    fun setDefaultAssistant(id: String) {
        viewModelScope.launch {
            repository.setDefaultAssistant(id)
            loadAssistants()
        }
    }
}

/**
 * 助手列表屏幕
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantListScreen(
    viewModel: AssistantListViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
    onNavigateBack: () -> Unit,
    onAssistantClick: (String) -> Unit
) {
    val assistants by viewModel.assistants.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()

    var showCreateDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("助手管理") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { showCreateDialog = true }) {
                        Icon(Icons.Default.Add, "新建助手")
                    }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                isLoading -> LoadingIndicator()
                assistants.isEmpty() -> EmptyState(
                    message = "暂无助手",
                    icon = { Icon(Icons.Default.Person, null) }
                )
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(assistants) { assistant ->
                            AssistantCard(
                                assistant = assistant,
                                onClick = { onAssistantClick(assistant.id) },
                                onSetDefault = { viewModel.setDefaultAssistant(assistant.id) },
                                onDelete = { showDeleteConfirm = assistant.id }
                            )
                        }
                    }
                }
            }
        }
    }

    // 创建助手对话框
    if (showCreateDialog) {
        CreateAssistantDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name, description ->
                viewModel.createAssistant(
                    Assistant(
                        id = java.util.UUID.randomUUID().toString(),
                        name = name,
                        description = description
                    )
                )
                showCreateDialog = false
            }
        )
    }

    // 删除确认
    showDeleteConfirm?.let { id ->
        ConfirmDialog(
            title = "删除助手",
            message = "确定要删除这个助手吗？",
            onConfirm = {
                viewModel.deleteAssistant(id)
                showDeleteConfirm = null
            },
            onDismiss = { showDeleteConfirm = null }
        )
    }
}

/**
 * 助手卡片
 */
@Composable
private fun AssistantCard(
    assistant: Assistant,
    onClick: () -> Unit,
    onSetDefault: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = assistant.name,
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (assistant.isDefault) {
                            Badge("默认", MaterialTheme.colorScheme.primary)
                        }
                        if (assistant.isPinned) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = "置顶",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    if (assistant.description.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = assistant.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!assistant.isDefault) {
                        IconButton(onClick = onSetDefault, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.Check, "设为默认", Modifier.size(20.dp))
                        }
                    }
                    if (assistant.id != "default") {
                        IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.Delete, "删除", Modifier.size(20.dp))
                        }
                    }
                }
            }

            if (assistant.tags.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                TagGroup(tags = assistant.tags)
            }

            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "温度: ${assistant.temperature}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (assistant.enableTools) {
                    Text(
                        text = "🔧 工具",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                if (assistant.enableSearch) {
                    Text(
                        text = "🔍 搜索",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

/**
 * 创建助手对话框
 */
@Composable
private fun CreateAssistantDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, description: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新建助手") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("名称") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("描述（可选）") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onCreate(name, description) },
                enabled = name.isNotBlank()
            ) {
                Text("创建")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}
