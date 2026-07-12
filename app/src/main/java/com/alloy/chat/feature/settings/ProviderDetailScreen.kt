package com.alloy.chat.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.alloy.chat.core.brand.BrandIcon
import com.alloy.chat.core.brand.ModelBrandRegistry
import com.alloy.chat.ui.components.JemmySwitch
import com.alloy.chat.ui.liquid.LiquidCircleButtonContainer
import com.alloy.chat.ui.liquid.LiquidGlassCard
import com.alloy.chat.ui.liquid.LiquidGlassScene
import com.alloy.chat.ui.liquid.LiquidPill
import com.alloy.chat.ui.liquid.LiquidSectionTitle
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.*

@Composable
fun ProviderDetailScreen(
    providerId: String?,
    onBack: () -> Unit,
    viewModel: ProviderSettingsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(providerId) {
        if (providerId != null) viewModel.load(providerId) else viewModel.loadNewCustom()
    }

    val pageTitle = if (state.isCustom && state.providerName.isBlank()) "自定义提供商" else state.providerName.ifBlank { providerId ?: "" }

    LiquidGlassScene {
        Scaffold(containerColor = Color.Transparent) { padding ->
            LazyColumn(
                modifier = Modifier
                    .padding(padding)
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LiquidCircleButtonContainer(modifier = Modifier.clickable(onClick = onBack)) {
                            Icon(HugeIcons.ArrowLeft01, "返回", modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        LiquidSectionTitle(
                            title = pageTitle,
                            caption = "连接信息、模型列表与能力管理"
                        )
                        Spacer(Modifier.weight(1f))
                        LiquidCircleButtonContainer(
                            size = 38.dp,
                            onClick = { viewModel.save(onBack) }
                        ) {
                            Icon(HugeIcons.Tick01, "保存", modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }

                item {
                    LiquidGlassCard(
                        shape = RoundedCornerShape(26.dp),
                        accentColor = Color.Transparent
                    ) {
                        if (state.isCustom) {
                            OutlinedTextField(
                                value = state.providerName,
                                onValueChange = { viewModel.updateProviderName(it) },
                                label = { Text("提供商名称") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                        OutlinedTextField(
                            value = state.apiKey,
                            onValueChange = { viewModel.updateApiKey(it) },
                            label = { Text("API Key") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            visualTransformation = if (state.apiKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { viewModel.toggleApiKeyVisible() }) {
                                    Icon(
                                        if (state.apiKeyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        "切换可见"
                                    )
                                }
                            }
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = state.baseUrl,
                            onValueChange = { viewModel.updateBaseUrl(it) },
                            label = { Text("Base URL") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = { viewModel.fetchModels() },
                            enabled = !state.isFetchingModels,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (state.isFetchingModels) "获取中..." else "拉取模型")
                        }
                        state.testResult?.let { result ->
                            Spacer(Modifier.height(10.dp))
                            val (color, text) = if (result.startsWith("success")) {
                                MaterialTheme.colorScheme.onSurfaceVariant to result.removePrefix("success: ").removePrefix("success")
                            } else {
                                MaterialTheme.colorScheme.error to "失败: ${result.removePrefix("failed: ")}"
                            }
                            Text(text, color = color, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                if (state.models.isNotEmpty()) {
                    item {
                        LiquidSectionTitle(
                            title = "可用模型 (${state.models.size})",
                            caption = "固定、隐藏等管理逻辑保留"
                        )
                    }
                    items(state.models) { model ->
                        val brand = ModelBrandRegistry.resolve(model.modelId, provider = state.providerId)
                        LiquidGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            accentColor = Color.Transparent,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Column(Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    BrandIcon(brand = brand, size = 34.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(model.displayName, fontWeight = FontWeight.Medium)
                                        Text(model.modelId, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            "上下文: ${model.contextWindow}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { viewModel.toggleModelPinned(model.modelId, !model.isPinned) }) {
                                        Icon(
                                            imageVector = HugeIcons.Pin,
                                            contentDescription = "置顶",
                                            tint = if (model.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    JemmySwitch(
                                        checked = !model.isHidden,
                                        onCheckedChange = { enabled -> viewModel.toggleModelHidden(model.modelId, !enabled) }
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                ModelCapabilityEditor(
                                    model = model,
                                    isProbing = model.modelId in state.probingModelIds,
                                    probeStatus = state.modelProbeStatus[model.modelId],
                                    onService = { viewModel.updateModelServiceType(model.modelId, it) },
                                    onInput = { viewModel.toggleModelInput(model.modelId, it) },
                                    onOutput = { viewModel.toggleModelOutput(model.modelId, it) },
                                    onAbility = { viewModel.toggleModelAbility(model.modelId, it) },
                                    onInfer = { viewModel.inferModelCapabilities(model.modelId) },
                                    onProbe = { viewModel.probeModelCapabilities(model.modelId) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelCapabilityEditor(
    model: com.alloy.chat.core.database.entity.CachedModelEntity,
    isProbing: Boolean,
    probeStatus: String?,
    onService: (String) -> Unit,
    onInput: (String) -> Unit,
    onOutput: (String) -> Unit,
    onAbility: (String) -> Unit,
    onInfer: () -> Unit,
    onProbe: () -> Unit
) {
    var resultExpanded by remember(model.modelId) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CapabilityGroup("类型") {
            listOf(
                "chat" to "聊天",
                "image_generation" to "图像",
                "embedding" to "向量",
                "rerank" to "重排",
                "tts" to "TTS",
                "stt" to "STT",
                "realtime" to "Realtime"
            ).forEach { (value, label) ->
                CapabilityPill(
                    label = label,
                    selected = model.serviceType == value || (value == "image_generation" && model.serviceType == "image"),
                    onClick = { onService(value) }
                )
            }
        }
        CapabilityGroup("输入") {
            CapabilityPill("文字", selected = model.inputModalities.hasCsvToken("text"), onClick = { onInput("text") })
            CapabilityPill("图片", selected = model.inputModalities.hasCsvToken("image"), onClick = { onInput("image") })
            CapabilityPill("音频", selected = model.inputModalities.hasCsvToken("audio"), onClick = { onInput("audio") })
            CapabilityPill("视频", selected = model.inputModalities.hasCsvToken("video"), onClick = { onInput("video") })
            CapabilityPill("文件", selected = model.inputModalities.hasCsvToken("file"), onClick = { onInput("file") })
        }
        CapabilityGroup("输出") {
            CapabilityPill("文字", selected = model.outputModalities.hasCsvToken("text"), onClick = { onOutput("text") })
            CapabilityPill("图片", selected = model.outputModalities.hasCsvToken("image"), onClick = { onOutput("image") })
            CapabilityPill("音频", selected = model.outputModalities.hasCsvToken("audio"), onClick = { onOutput("audio") })
        }
        CapabilityGroup("能力") {
            CapabilityPill("工具", selected = model.abilities.hasCsvToken("tool"), onClick = { onAbility("tool") })
            CapabilityPill("推理", selected = model.abilities.hasCsvToken("reasoning"), onClick = { onAbility("reasoning") })
            CapabilityPill("结构化", selected = model.abilities.hasCsvToken("json"), onClick = { onAbility("json") })
            CapabilityPill("网页搜索", selected = model.abilities.hasCsvToken("web_search"), onClick = { onAbility("web_search") })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            CapabilityPill("自动识别", selected = false, onClick = onInfer)
            CapabilityPill(if (isProbing) "测试中" else "低成本测试", selected = isProbing, onClick = onProbe)
            if (isProbing) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            }
            Box {
                IconButton(
                    modifier = Modifier.size(30.dp),
                    onClick = { resultExpanded = true }
                ) {
                    Icon(
                        HugeIcons.MoreVertical,
                        contentDescription = "测试结果",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = resultExpanded,
                    onDismissRequest = { resultExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                probeStatus ?: "还没有测试结果。点击“自动识别”会按名称推断，点击“低成本测试”会尝试真实接口。",
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        onClick = { resultExpanded = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun CapabilityGroup(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun CapabilityPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    LiquidPill(
        modifier = Modifier.clickable(onClick = onClick),
        accentColor = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent,
        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 5.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun String.hasCsvToken(token: String): Boolean =
    split(',').any { it.trim().equals(token, ignoreCase = true) }
