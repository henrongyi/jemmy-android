package com.alloy.chat.feature.conversation

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.alloy.chat.domain.model.Conversation
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ConversationListScreen(
    onConversationClick: (Long) -> Unit,
    onMenuClick: () -> Unit,
    viewModel: ConversationListViewModel = hiltViewModel()
) {
    val conversations by viewModel.conversations.collectAsState()
    var deleteTarget by remember { mutableStateOf<Conversation?>(null) }
    var showImportMenu by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val jsonPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.importFromJson(it) }
    }
    val mdPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.importFromMarkdown(it) }
    }
    val textPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.importFromText(it) }
    }

    LaunchedEffect(Unit) {
        launch {
            viewModel.newConversationId.collect { id -> onConversationClick(id) }
        }
        launch {
            viewModel.importResult.collect { convId ->
                if (convId == null) {
                    Toast.makeText(context, "导入失败", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "对话已还原", Toast.LENGTH_SHORT).show()
                    onConversationClick(convId)
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("基米说") },
                navigationIcon = {
                    IconButton(onClick = onMenuClick, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Menu, "菜单", modifier = Modifier.size(24.dp))
                    }
                },
                actions = {
                    IconButton(onClick = { showImportMenu = true }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.FileOpen, "导入", modifier = Modifier.size(24.dp))
                    }
                    DropdownMenu(expanded = showImportMenu, onDismissRequest = { showImportMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("导入 JSON") },
                            onClick = { showImportMenu = false; jsonPicker.launch(arrayOf("application/json", "*/*")) }
                        )
                        DropdownMenuItem(
                            text = { Text("导入 Markdown") },
                            onClick = { showImportMenu = false; mdPicker.launch(arrayOf("text/markdown", "text/*", "*/*")) }
                        )
                        DropdownMenuItem(
                            text = { Text("导入文本") },
                            onClick = { showImportMenu = false; textPicker.launch(arrayOf("text/plain", "*/*")) }
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { viewModel.createNew() }, containerColor = MaterialTheme.colorScheme.primary) {
                Icon(Icons.Default.Edit, "新对话", tint = MaterialTheme.colorScheme.onPrimary)
            }
        }
    ) { padding ->
        if (conversations.isEmpty()) {
            // 问候页
            Column(
                Modifier.padding(padding).fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("🤖", fontSize = 48.sp)
                Spacer(Modifier.height(16.dp))
                Text("基米说", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold))
                Spacer(Modifier.height(8.dp))
                Text("AI 多模型助手", style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("连接多个大模型，获得可靠答案", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(32.dp))
                Text("点击右下角开始对话", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary)
            }
        } else {
            LazyColumn(Modifier.padding(padding)) {
                items(conversations, key = { it.id }) { conv ->
                    Surface(
                        modifier = Modifier.combinedClickable(
                            onClick = { onConversationClick(conv.id) },
                            onLongClick = { deleteTarget = conv }
                        )
                    ) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth()) {
                            Text(
                                text = conv.title.ifBlank { "新对话" },
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (conv.modelProvider != null) {
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        tonalElevation = 0.dp
                                    ) {
                                        Text(
                                            conv.modelProvider!!,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                                Text(
                                    text = formatDate(conv.updatedAt),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }

    deleteTarget?.let { conv ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("删除对话") },
            text = { Text("确定删除「${conv.title.ifBlank { "新对话" }}」？\n此操作不可恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(conv.id)
                    deleteTarget = null
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("取消") }
            }
        )
    }
}

fun formatDate(timestamp: Long): String {
    val sdf = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
    return sdf.format(Date(timestamp))
}
