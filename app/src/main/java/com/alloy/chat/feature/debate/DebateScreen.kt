package com.alloy.chat.feature.debate

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebateScreen(viewModel: DebateViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsState()

    if (state.isConfiguring) {
        DebateConfigScreen(viewModel, state)
    } else {
        DebateSessionScreen(viewModel, state)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebateConfigScreen(viewModel: DebateViewModel, state: DebateUiState) {
    Scaffold(topBar = { TopAppBar(title = { Text("AI 辩论") }) }) { padding ->
        LazyColumn(Modifier.padding(padding).padding(horizontal = 16.dp)) {
            item {
                OutlinedTextField(
                    state.topic, { viewModel.setTopic(it) },
                    label = { Text("辩论主题") },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("例：Python 和 Rust 谁更适合系统编程？") }
                )
            }

            item { Spacer(Modifier.height(16.dp)); Text("辩论模式", style = MaterialTheme.typography.titleSmall) }
            item {
                Row {
                    FilterChip(state.mode == DebateMode.QUICK, { viewModel.setMode(DebateMode.QUICK) },
                        label = { Text("快速对比") }, modifier = Modifier.padding(end = 8.dp))
                    FilterChip(state.mode == DebateMode.DEEP, { viewModel.setMode(DebateMode.DEEP) },
                        label = { Text("深度辩论") })
                }
            }

            if (state.mode == DebateMode.DEEP) {
                item {
                    Spacer(Modifier.height(8.dp))
                    Text("辩论轮次: ${state.maxRounds}", style = MaterialTheme.typography.bodyMedium)
                    Slider(value = state.maxRounds.toFloat(), onValueChange = { viewModel.setMaxRounds(it.toInt()) },
                        valueRange = 1f..5f, steps = 3)
                }
            }

            item { Spacer(Modifier.height(16.dp)); Text("参与者", style = MaterialTheme.typography.titleSmall) }
            itemsIndexed(state.participants) { index, p ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${p.stance.label}: ${p.modelId}", Modifier.weight(1f))
                        IconButton(onClick = { viewModel.removeParticipant(index) }) {
                            Icon(Icons.Default.Close, "移除")
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = { viewModel.addParticipant("DEEPSEEK", "deepseek-chat", DebateStance.NEUTRAL) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("+ 添加参与者") }
            }

            if (state.mode == DebateMode.DEEP) {
                item { Spacer(Modifier.height(16.dp)); Text("裁判", style = MaterialTheme.typography.titleSmall) }
                item {
                    Text(state.moderator?.modelId ?: "未设置",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            item {
                Spacer(Modifier.height(16.dp))
                val estTokens = state.participants.size * state.maxRounds * 500L
                val cost = "%.4f".format(estTokens * 0.000002.toDouble())
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )) {
                    Text(
                        "预估消耗: ~$estTokens tokens · 约 \$$cost",
                        Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            item {
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { viewModel.startDebate() },
                    enabled = state.topic.isNotBlank() && state.participants.size >= 2,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("开始辩论") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebateSessionScreen(viewModel: DebateViewModel, state: DebateUiState) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("辩论: ${state.topic.take(20)}...") },
                actions = {
                    if (state.mode == DebateMode.DEEP && state.isRunning) {
                        Text("第${state.currentRound}/${state.maxRounds}轮",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(end = 16.dp))
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(Modifier.padding(padding)) {
            state.results.forEach { (round, participants) ->
                item {
                    if (state.mode == DebateMode.DEEP) {
                        Text("第 $round 轮", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(16.dp, 8.dp))
                    }
                }
                items(participants.size) { idx ->
                    val r = participants[idx]
                    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(r.config.stance.label, Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall)
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(r.config.modelId, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(r.content.ifBlank { "等待回复..." },
                                style = MaterialTheme.typography.bodyMedium)
                            if (r.isStreaming && !r.isComplete) {
                                Spacer(Modifier.height(4.dp))
                                LinearProgressIndicator(Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }

            if (state.moderatorResult.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(16.dp))
                    Card(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text("裁判评判", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Spacer(Modifier.height(8.dp))
                            Text(state.moderatorResult)
                        }
                    }
                }
            }

            if (!state.isRunning && state.results.isNotEmpty()) {
                item {
                    Button(
                        onClick = { viewModel.resetConfig() },
                        modifier = Modifier.fillMaxWidth().padding(16.dp)
                    ) { Text("重新辩论") }
                }
            }
        }
    }
}
