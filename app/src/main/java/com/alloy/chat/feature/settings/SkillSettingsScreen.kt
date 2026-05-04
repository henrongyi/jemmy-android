package com.alloy.chat.feature.settings

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alloy.chat.core.skills.KimiSkill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkillSettingsScreen(
    onBack: () -> Unit,
    viewModel: SkillSettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var urlDialog by remember { mutableStateOf(false) }
    var editingSkill by remember { mutableStateOf<KimiSkill?>(null) }
    var newSkillDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<KimiSkill?>(null) }
    val context = LocalContext.current
    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        val text = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.readBytes().toString(Charsets.UTF_8).take(512 * 1024)
            }.orEmpty()
        }.getOrDefault("")
        viewModel.installFromText(text, context.skillDisplayName(uri))
    }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearMessage()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Skills", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回", modifier = Modifier.size(24.dp))
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("手机端 Skills 管理", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "兼容 Claude Code / opencode / agentskills 风格的 SKILL.md。可直接填 GitHub 仓库、目录、SKILL.md 或 raw URL；安装、启停、删除都在本机完成，模型申请新增 Skill 时也要你确认。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(onClick = { newSkillDialog = true }, label = { Text("新建") }, leadingIcon = {
                                Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                            })
                            AssistChip(onClick = { urlDialog = true }, label = { Text("URL 安装") }, leadingIcon = {
                                Icon(Icons.Default.Download, null, modifier = Modifier.size(18.dp))
                            })
                            AssistChip(onClick = { fileLauncher.launch(arrayOf("application/json", "text/*", "text/markdown", "*/*")) }, label = { Text("文件安装") }, leadingIcon = {
                                Icon(Icons.Default.FolderOpen, null, modifier = Modifier.size(18.dp))
                            })
                        }
                    }
                }
            }
            items(state.skills, key = { it.id }) { skill ->
                SkillRow(
                    skill = skill,
                    onToggle = { viewModel.setEnabled(skill.id, it) },
                    onEdit = { if (!skill.builtIn) editingSkill = skill },
                    onDelete = { if (!skill.builtIn) deleteTarget = skill }
                )
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }

    if (urlDialog) {
        SkillUrlDialog(
            installing = state.installing,
            onDismiss = { urlDialog = false },
            onConfirm = {
                viewModel.installFromUrl(it)
                urlDialog = false
            }
        )
    }

    if (newSkillDialog) {
        SkillEditDialog(
            skill = null,
            onDismiss = { newSkillDialog = false },
            onSave = { name, description, keywords, prompt ->
                viewModel.saveManual(name, description, keywords, prompt)
                newSkillDialog = false
            }
        )
    }

    editingSkill?.let { skill ->
        SkillEditDialog(
            skill = skill,
            onDismiss = { editingSkill = null },
            onSave = { name, description, keywords, prompt ->
                viewModel.saveManual(name, description, keywords, prompt, skill.id)
                editingSkill = null
            }
        )
    }

    deleteTarget?.let { skill ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("删除 Skill") },
            text = { Text("确定删除「${skill.name}」？删除后模型不会再看到这个 Skill。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.remove(skill.id)
                    deleteTarget = null
                }) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("取消") } }
        )
    }
}

@Composable
private fun SkillRow(
    skill: KimiSkill,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Extension, null, modifier = Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(skill.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (skill.builtIn) "内置 Skill" else "自定义 Skill",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = skill.enabled, onCheckedChange = onToggle)
            }
            if (skill.description.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(skill.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (skill.keywords.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    skill.keywords.joinToString(" / "),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (!skill.builtIn) {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("编辑")
                    }
                    TextButton(onClick = onDelete) {
                        Icon(Icons.Default.DeleteOutline, null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("删除")
                    }
                }
            }
        }
    }
}

@Composable
private fun SkillUrlDialog(
    installing: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var url by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("从 URL 安装 Skill") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("支持 GitHub 仓库/目录/SKILL.md/raw URL，也支持 JSON、Markdown、纯文本 Skill。单文件上限 512KB。")
                OutlinedTextField(value = url, onValueChange = { url = it }, singleLine = true, label = { Text("GitHub 或 SKILL.md URL") })
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(url) }, enabled = !installing && url.isNotBlank()) {
                Text(if (installing) "安装中" else "安装")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun SkillEditDialog(
    skill: KimiSkill?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var name by remember(skill?.id) { mutableStateOf(skill?.name.orEmpty()) }
    var description by remember(skill?.id) { mutableStateOf(skill?.description.orEmpty()) }
    var keywords by remember(skill?.id) { mutableStateOf(skill?.keywords?.joinToString(", ").orEmpty()) }
    var prompt by remember(skill?.id) { mutableStateOf(skill?.systemPrompt.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (skill == null) "新建 Skill" else "编辑 Skill") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, label = { Text("名称") })
                OutlinedTextField(value = description, onValueChange = { description = it }, maxLines = 2, label = { Text("说明") })
                OutlinedTextField(value = keywords, onValueChange = { keywords = it }, singleLine = true, label = { Text("触发词，用逗号分隔") })
                OutlinedTextField(value = prompt, onValueChange = { prompt = it }, minLines = 6, maxLines = 10, label = { Text("Skill 指令") })
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, description, keywords, prompt) }, enabled = name.isNotBlank() && prompt.isNotBlank()) {
                Text("保存")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

private fun android.content.Context.skillDisplayName(uri: Uri): String {
    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (index >= 0 && cursor.moveToFirst()) return cursor.getString(index).orEmpty()
    }
    return uri.lastPathSegment ?: uri.toString()
}
