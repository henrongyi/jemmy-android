package com.alloy.chat.feature.memory

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.alloy.chat.ui.components.JemmySwitch
import com.alloy.chat.ui.liquid.LiquidCircleButtonContainer
import com.alloy.chat.ui.liquid.LiquidGlassCard
import com.alloy.chat.ui.liquid.LiquidGlassScene
import com.alloy.chat.ui.liquid.LiquidSectionTitle

@Composable
fun MemoryScreen(viewModel: MemoryViewModel = hiltViewModel()) {
    val cards by viewModel.cards.collectAsState()
    var showDialog by remember { mutableStateOf(false) }

    LiquidGlassScene {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { LiquidSectionTitle(title = "记忆", caption = "把长期偏好和事实保持在干净的表面里") }
                items(cards, key = { it.id }) { card ->
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        accentColor = Color.Black.copy(alpha = 0.015f),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(card.key, style = MaterialTheme.typography.titleMedium)
                                Text(card.value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                card.groupName?.takeIf { it.isNotBlank() }?.let {
                                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            JemmySwitch(checked = card.isEnabled, onCheckedChange = { viewModel.toggleEnabled(card.id, it) })
                            IconButton(onClick = { viewModel.deleteCard(card) }) {
                                Icon(Icons.Default.Delete, "删除", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
            LiquidCircleButtonContainer(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .clickable { showDialog = true },
                size = 56.dp,
                accentColor = Color.Black.copy(alpha = 0.9f)
            ) {
                Icon(Icons.Default.Add, "添加记忆", tint = Color.White)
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
                    OutlinedTextField(value, { value = it }, label = { Text("值") }, maxLines = 3)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(group, { group = it }, label = { Text("分组（可选）") }, singleLine = true)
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
