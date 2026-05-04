package com.alloy.chat.feature.memory

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoryScreen(viewModel: MemoryViewModel = hiltViewModel()) {
    val cards by viewModel.cards.collectAsState()
    var showDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("记忆") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showDialog = true }) {
                Icon(Icons.Default.Add, "添加记忆")
            }
        }
    ) { padding ->
        LazyColumn(Modifier.padding(padding)) {
            items(cards, key = { it.id }) { card ->
                Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(card.key, style = MaterialTheme.typography.titleSmall)
                            Text(card.value, style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (card.groupName != null) {
                                Text(card.groupName, style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Switch(
                            checked = card.isEnabled,
                            onCheckedChange = { viewModel.toggleEnabled(card.id, it) }
                        )
                        IconButton(onClick = { viewModel.deleteCard(card) }) {
                            Icon(Icons.Default.Delete, "删除", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        var key by remember { mutableStateOf("") }
        var value by remember { mutableStateOf("") }
        var group by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("添加记忆") },
            text = {
                Column {
                    OutlinedTextField(key, { key = it }, label = { Text("键") }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value, { value = it }, label = { Text("值") },
                        maxLines = 3)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(group, { group = it }, label = { Text("分组（可选）") },
                        singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.saveCard(key, value, group.ifBlank { null })
                    showDialog = false
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("取消") } }
        )
    }
}
