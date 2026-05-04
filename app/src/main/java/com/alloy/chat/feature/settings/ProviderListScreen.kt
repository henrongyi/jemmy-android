package com.alloy.chat.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.alloy.chat.domain.model.ProviderId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProviderListScreen(
    onBack: () -> Unit,
    onProviderClick: (String) -> Unit,
    onAddCustom: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val providers by viewModel.providers.collectAsState()
    val customProviders by viewModel.customProviders.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("API 提供商") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回", modifier = Modifier.size(24.dp))
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(Modifier.padding(padding)) {
            item { Text("内置", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(16.dp, 16.dp, 16.dp, 4.dp), color = MaterialTheme.colorScheme.primary) }
            items(providers.filter { !it.isCustom }) { p ->
                ListItem(
                    headlineContent = { Text(p.provider.displayName) },
                    supportingContent = { Text(if (p.isConfigured) p.baseUrl.take(50) else "未配置") },
                    modifier = Modifier.clickable { onProviderClick(p.provider.name) }
                )
            }

            item { Text("自定义", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(16.dp, 16.dp, 16.dp, 4.dp), color = MaterialTheme.colorScheme.primary) }
            items(providers.filter { it.isCustom }) { p ->
                ListItem(
                    headlineContent = { Text(p.provider.displayName) },
                    supportingContent = { Text(if (p.isConfigured) "已配置" else "未配置") },
                    modifier = Modifier.clickable { onProviderClick(p.provider.name) }
                )
            }
            items(customProviders) { p ->
                ListItem(
                    headlineContent = { Text(p.displayName) },
                    supportingContent = { Text(if (p.isConfigured) p.baseUrl.take(50) else "未配置") },
                    modifier = Modifier.clickable { onProviderClick(p.providerId) }
                )
            }
            item {
                TextButton(
                    onClick = onAddCustom,
                    modifier = Modifier.fillMaxWidth().padding(16.dp)
                ) {
                    Icon(Icons.Default.Add, null)
                    Spacer(Modifier.width(8.dp))
                    Text("添加自定义提供商")
                }
            }
        }
    }
}
