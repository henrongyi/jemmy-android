package com.alloy.chat.feature.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.alloy.chat.core.brand.BrandIcon
import com.alloy.chat.core.brand.ModelBrandRegistry

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProviderDetailScreen(
    providerId: String?,
    onBack: () -> Unit,
    viewModel: ProviderSettingsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(providerId) {
        if (providerId != null) {
            viewModel.load(providerId)
        } else {
            viewModel.loadNewCustom()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.isCustom && state.providerName.isBlank()) "自定义提供商" else state.providerName.ifBlank { providerId ?: "" }) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回", modifier = Modifier.size(24.dp))
                    }
                },
                actions = {
                    TextButton(onClick = {
                        viewModel.save()
                        onBack()
                    }) { Text("保存") }
                }
            )
        }
    ) { padding ->
        LazyColumn(Modifier.padding(padding).padding(horizontal = 16.dp)) {
            item {
                if (state.isCustom) {
                    OutlinedTextField(
                        value = state.providerName,
                        onValueChange = { viewModel.updateProviderName(it) },
                        label = { Text("提供商名称") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(Modifier.height(8.dp))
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
                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = state.baseUrl,
                    onValueChange = { viewModel.updateBaseUrl(it) },
                    label = { Text("Base URL") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = true
                )
                Spacer(Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { viewModel.testConnection() },
                        enabled = state.baseUrl.isNotBlank() && !state.isTesting,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (state.isTesting) "测试中..." else "测试连接")
                    }
                    OutlinedButton(
                        onClick = { viewModel.fetchModels() },
                        enabled = !state.isFetchingModels,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (state.isFetchingModels) "获取中..." else "拉取模型")
                    }
                }

                state.testResult?.let { result ->
                    Spacer(Modifier.height(8.dp))
                    val (color, text) = if (result.startsWith("success"))
                        MaterialTheme.colorScheme.primary to result.removePrefix("success: ").removePrefix("success")
                    else
                        MaterialTheme.colorScheme.error to "失败: ${result.removePrefix("failed: ")}"
                    Text(text, color = color, style = MaterialTheme.typography.bodySmall)
                }
            }

            if (state.models.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(16.dp))
                    Text("可用模型 (${state.models.size})", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                }
                items(state.models) { model ->
                    val brand = ModelBrandRegistry.resolve(model.modelId, provider = state.providerId)
                    ListItem(
                        headlineContent = { Text(model.displayName) },
                        supportingContent = {
                            Column {
                                Text(model.modelId, style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("上下文: ${model.contextWindow}")
                                    if (model.supportsVision) Text("视觉")
                                }
                            }
                        },
                        leadingContent = { BrandIcon(brand = brand, size = 32.dp) },
                        trailingContent = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = {
                                    viewModel.toggleModelPinned(model.modelId, !model.isPinned)
                                }) {
                                    Icon(
                                        imageVector = if (model.isPinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                                        contentDescription = "置顶"
                                    )
                                }
                                Switch(
                                    checked = !model.isHidden,
                                    onCheckedChange = { enabled ->
                                        viewModel.toggleModelHidden(model.modelId, !enabled)
                                    }
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}
