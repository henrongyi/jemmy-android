package com.alloy.chat.feature.debate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.alloy.chat.ui.liquid.LiquidGlassCard
import com.alloy.chat.ui.liquid.LiquidGlassScene
import com.alloy.chat.ui.liquid.LiquidSectionTitle

@Composable
fun DebateScreen(viewModel: DebateViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsState()
    if (state.isConfiguring) DebateConfigScreen(viewModel, state) else DebateSessionScreen(viewModel, state)
}

@Composable
fun DebateConfigScreen(viewModel: DebateViewModel, state: DebateUiState) {
    LiquidGlassScene {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { LiquidSectionTitle(title = "AI 辩论", caption = "对抗逻辑保留，界面回到统一的清淡层级") }
            item {
                LiquidGlassCard(shape = RoundedCornerShape(24.dp), accentColor = Color.Black.copy(alpha = 0.015f)) {
                    OutlinedTextField(
                        state.topic,
                        { viewModel.setTopic(it) },
                        label = { Text("辩论主题") },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("例：Python 和 Rust 谁更适合系统编程？") }
                    )
                }
            }
            item {
                LiquidGlassCard(shape = RoundedCornerShape(24.dp), accentColor = Color.Black.copy(alpha = 0.015f)) {
                    Text("辩论模式", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(10.dp))
                    Row {
                        FilterChip(state.mode == DebateMode.QUICK, { viewModel.setMode(DebateMode.QUICK) }, label = { Text("快速对比") }, modifier = Modifier.padding(end = 8.dp))
                        FilterChip(state.mode == DebateMode.DEEP, { viewModel.setMode(DebateMode.DEEP) }, label = { Text("深度辩论") })
                    }
                    if (state.mode == DebateMode.DEEP) {
                        Spacer(Modifier.height(12.dp))
                        Text("辩论轮次: ${state.maxRounds}", style = MaterialTheme.typography.bodyMedium)
                        Slider(value = state.maxRounds.toFloat(), onValueChange = { viewModel.setMaxRounds(it.toInt()) }, valueRange = 1f..5f, steps = 3)
                    }
                }
            }
            item { Text("参与者", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            itemsIndexed(state.participants) { index, p ->
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    accentColor = Color.Black.copy(alpha = 0.015f),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${p.stance.label}: ${p.modelId}", Modifier.weight(1f))
                        IconButton(onClick = { viewModel.removeParticipant(index) }) {
                            Icon(Icons.Default.Close, "移除")
                        }
                    }
                }
            }
            item {
                OutlinedButton(onClick = { viewModel.addParticipant("DEEPSEEK", "deepseek-chat", DebateStance.NEUTRAL) }, modifier = Modifier.fillMaxWidth()) {
                    Text("+ 添加参与者")
                }
            }
            item {
                LiquidGlassCard(shape = RoundedCornerShape(22.dp), accentColor = Color.Black.copy(alpha = 0.015f)) {
                    val estTokens = state.participants.size * state.maxRounds * 500L
                    val cost = "%.4f".format(estTokens * 0.000002.toDouble())
                    Text("预估消耗: ~$estTokens tokens · 约 \$$cost", style = MaterialTheme.typography.bodySmall)
                }
            }
            item {
                Button(
                    onClick = { viewModel.startDebate() },
                    enabled = state.topic.isNotBlank() && state.participants.size >= 2,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("开始辩论") }
            }
        }
    }
}

@Composable
fun DebateSessionScreen(viewModel: DebateViewModel, state: DebateUiState) {
    LiquidGlassScene {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                LiquidSectionTitle(
                    title = "辩论: ${state.topic.take(20)}",
                    caption = if (state.mode == DebateMode.DEEP && state.isRunning) "第${state.currentRound}/${state.maxRounds}轮" else null
                )
            }
            state.results.forEach { (round, participants) ->
                item {
                    if (state.mode == DebateMode.DEEP) {
                        Text("第 $round 轮", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    }
                }
                itemsIndexed(participants) { _, r ->
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        accentColor = Color.Black.copy(alpha = 0.015f),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = RoundedCornerShape(4.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                                Text(r.config.stance.label, Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall)
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(r.config.modelId, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(r.content.ifBlank { "等待回复..." }, style = MaterialTheme.typography.bodyMedium)
                        if (r.isStreaming && !r.isComplete) {
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                    }
                }
            }
            if (state.moderatorResult.isNotEmpty()) {
                item {
                    LiquidGlassCard(shape = RoundedCornerShape(22.dp), accentColor = Color.Black.copy(alpha = 0.02f)) {
                        Text("裁判评判", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Spacer(Modifier.height(8.dp))
                        Text(state.moderatorResult)
                    }
                }
            }
            if (!state.isRunning && state.results.isNotEmpty()) {
                item {
                    Button(onClick = { viewModel.resetConfig() }, modifier = Modifier.fillMaxWidth()) { Text("重新辩论") }
                }
            }
        }
    }
}
