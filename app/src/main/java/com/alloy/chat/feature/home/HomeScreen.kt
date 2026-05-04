package com.alloy.chat.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alloy.chat.core.brand.BrandIcon
import com.alloy.chat.core.brand.ModelBrandRegistry

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onMenuClick: () -> Unit,
    onSendMessage: (String, String?, String?) -> Unit,
    onModelSelect: (String, String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var inputText by remember { mutableStateOf("") }
    var showModelPicker by remember { mutableStateOf(false) }
    val keyboardController = LocalSoftwareKeyboardController.current

    val curModel = state.selectedModel ?: state.quickModels.firstOrNull()
    val curBrand = curModel?.let { ModelBrandRegistry.resolve(it.modelId, provider = it.provider) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        TopAppBar(
            colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                titleContentColor = MaterialTheme.colorScheme.onBackground,
                navigationIconContentColor = MaterialTheme.colorScheme.onBackground
            ),
            title = {
                if (curModel != null) {
                    TextButton(onClick = { showModelPicker = true }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (curBrand != null) {
                                BrandIcon(brand = curBrand, size = 22.dp)
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(curModel.displayName.take(24), color = MaterialTheme.colorScheme.onBackground)
                        }
                    }
                } else {
                    Text("基米说", color = MaterialTheme.colorScheme.onBackground)
                }
            },
            navigationIcon = {
                IconButton(onClick = onMenuClick, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Menu, "菜单", tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(24.dp))
                }
            }
        )

        Spacer(Modifier.height(36.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (curBrand != null) {
                BrandIcon(brand = curBrand, size = 54.dp)
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = when (state.greeting) {
                    "早上好" -> "How can I help you this morning?"
                    "晚上好" -> "How can I help you this evening?"
                    else -> "How can I help you today?"
                },
                style = MaterialTheme.typography.headlineLarge.copy(
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Medium
                ),
                modifier = Modifier.padding(horizontal = 32.dp)
            )
        }

        Spacer(Modifier.weight(1f))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
                .navigationBarsPadding(),
            shape = RoundedCornerShape(34.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Chat with 基米说…") },
                    maxLines = 4,
                    shape = RoundedCornerShape(22.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        if (inputText.isNotBlank()) {
                            onSendMessage(inputText, curModel?.provider, curModel?.modelId)
                            inputText = ""
                            keyboardController?.hide()
                        }
                    })
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    IconButton(
                        onClick = {
                            if (inputText.isNotBlank()) {
                                onSendMessage(inputText, curModel?.provider, curModel?.modelId)
                                inputText = ""
                                keyboardController?.hide()
                            }
                        },
                        enabled = inputText.isNotBlank()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, "发送", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }

    if (showModelPicker) {
        val realModels = state.quickModels.filter { it.provider.isNotBlank() }
        AlertDialog(
            onDismissRequest = { showModelPicker = false },
            title = { Text("选择模型") },
            text = {
                if (realModels.isEmpty()) {
                    Text("暂无可用模型")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                        items(realModels) { model ->
                            val brand = ModelBrandRegistry.resolve(model.modelId, provider = model.provider)
                            ListItem(
                                headlineContent = { Text(model.displayName, fontWeight = FontWeight.Medium) },
                                supportingContent = { Text(brand.displayName) },
                                leadingContent = { BrandIcon(brand = brand, size = 28.dp) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.selectModel(model.provider, model.modelId)
                                        onModelSelect(model.provider, model.modelId)
                                        showModelPicker = false
                                    }
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showModelPicker = false }) { Text("关闭") } }
        )
    }
}
