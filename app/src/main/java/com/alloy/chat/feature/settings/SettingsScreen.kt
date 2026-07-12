package com.alloy.chat.feature.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.alloy.chat.BuildConfig
import com.alloy.chat.R
import com.alloy.chat.core.brand.BrandIcon
import com.alloy.chat.core.brand.ModelBrandRegistry
import com.alloy.chat.core.database.entity.CachedModelEntity
import com.alloy.chat.core.datastore.ChatFontPreset
import com.alloy.chat.core.datastore.ReasoningEffort
import com.alloy.chat.core.datastore.SearchServicePreset
import com.alloy.chat.core.datastore.ThemeMode
import com.alloy.chat.core.datastore.ThemePalette
import com.alloy.chat.domain.model.ProviderId
import com.alloy.chat.ui.components.JemmySwitch
import com.alloy.chat.ui.liquid.LiquidCircleButtonContainer
import com.alloy.chat.ui.liquid.LiquidGlassCard
import com.alloy.chat.ui.liquid.LiquidGlassScene
import com.alloy.chat.ui.liquid.LiquidPill
import com.alloy.chat.ui.liquid.softGlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.UUID
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.*

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenProviders: () -> Unit,
    onOpenSkills: () -> Unit = {},
    onOpenAppearance: () -> Unit = {},
    onOpenGeneral: () -> Unit = {},
    onOpenSearchSettings: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onOpenGlobalInstruction: () -> Unit = {},
    onOpenAuxiliaryModels: () -> Unit = {},
    onOpenMcp: () -> Unit = {},
    onOpenVoice: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val searchServicePreset by viewModel.searchServicePreset.collectAsState()
    val searchResultSize by viewModel.searchResultSize.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val themePalette by viewModel.themePalette.collectAsState()
    val userName by viewModel.userName.collectAsState()
    val userAvatarUri by viewModel.userAvatarUri.collectAsState()
    val context = LocalContext.current
    val workspaceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        viewModel.setWorkspaceUri(uri.toString())
    }
    LiquidGlassScene {
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 18.dp, top = 88.dp, end = 18.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    ProfileCard(
                        name = userName,
                        avatarUri = userAvatarUri,
                        onClick = onOpenProfile
                    )
                }
                item {
                    SettingsSection("账号") {
                        SettingsRow(HugeIcons.User, "个人资料", null, onClick = onOpenProfile)
                        SettingsDivider()
                        SettingsRow(HugeIcons.Lock, "隐私", null, onClick = onOpenPrivacy)
                    }
                }

                item {
                    SettingsSection("外观") {
                        AppearanceModeRow(themeMode) { viewModel.setThemeMode(it) }
                        SettingsDivider()
                        SettingsRow(
                            HugeIcons.PaintBrush02,
                            "强调色",
                            themePalette.label(),
                            onClick = onOpenAppearance
                        )
                    }
                }

                item {
                    SettingsSection("通用") {
                        SettingsRow(
                            HugeIcons.SlidersHorizontal,
                            "常规",
                            "聊天显示、字体",
                            onClick = onOpenGeneral
                        )
                        SettingsDivider()
                        SettingsRow(
                            HugeIcons.LanguageCircle,
                            "搜索服务",
                            "${searchServicePreset.label()} · $searchResultSize 条",
                            onClick = onOpenSearchSettings
                        )
                    }
                }

                item {
                    SettingsSection("模型与数据") {
                        SettingsRow(HugeIcons.Key01, "API 提供商", null, onOpenProviders)
                        SettingsDivider()
                        SettingsRow(HugeIcons.AiSetting, "辅助模型配置", "视觉、图像、语音、标题", onOpenAuxiliaryModels)
                        SettingsDivider()
                        SettingsRow(HugeIcons.CloudServer, "MCP 服务器", "工具服务器配置", onOpenMcp)
                        SettingsDivider()
                        SettingsRow(HugeIcons.AiVoice, "语音服务", "TTS / Realtime 模型接口", onOpenVoice)
                        SettingsDivider()
                        SettingsRow(HugeIcons.Puzzle, "Skills", null, onOpenSkills)
                        SettingsDivider()
                        SettingsRow(HugeIcons.FolderOpen, "工作目录", null) { workspaceLauncher.launch(null) }
                        SettingsDivider()
                        SettingsRow(HugeIcons.InformationCircle, "关于", "Jemmy ${BuildConfig.VERSION_NAME}", onClick = onOpenAbout)
                    }
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
            SettingsTopOverlay(title = null, onBack = onBack)
        }
    }
}
// __SETTINGS_PAGES_PLACEHOLDER__

@Composable
fun ProfileSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val userName by viewModel.userName.collectAsState()
    val userAvatarUri by viewModel.userAvatarUri.collectAsState()
    var draftUserName by remember(userName) { mutableStateOf(userName) }
    var draftUserAvatarUri by remember(userAvatarUri) { mutableStateOf(userAvatarUri) }
    val context = LocalContext.current
    val avatarLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        draftUserAvatarUri = uri.toString()
    }
    val dirty = draftUserName != userName || draftUserAvatarUri != userAvatarUri
    SettingsSubPage(
        title = "个人资料",
        onBack = onBack,
        action = {
            CheckConfirmButton(
                enabled = dirty,
                onClick = {
                    viewModel.setUserProfile(draftUserName, draftUserAvatarUri)
                    onBack()
                }
            )
        }
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(modifier = Modifier.clickable { avatarLauncher.launch("image/*") }) {
                    UserAvatar(
                        name = draftUserName,
                        avatarUri = draftUserAvatarUri,
                        size = 96.dp
                    )
                    // 右下角铅笔编辑徽标
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            HugeIcons.Edit01,
                            "更换头像",
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.surface
                        )
                    }
                }
            }
        }
        item {
            SettingsSection("称呼") {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    FilledTextField(
                        value = draftUserName,
                        onValueChange = { draftUserName = it.take(40) },
                        placeholder = "例如:Henry",
                        singleLine = true
                    )
                    Text(
                        "本地资料,仅用于对话称呼,不会上传。",
                        modifier = Modifier.padding(top = 10.dp, start = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun GlobalInstructionSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val globalInstruction by viewModel.globalInstruction.collectAsState()
    var draft by remember(globalInstruction) { mutableStateOf(globalInstruction) }
    val dirty = draft != globalInstruction
    SettingsSubPage(
        title = "全局指令",
        onBack = onBack,
        action = {
            CheckConfirmButton(
                enabled = dirty,
                onClick = {
                    viewModel.setGlobalInstruction(draft)
                    onBack()
                }
            )
        }
    ) {
        item {
            SettingsSection("指令") {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    FilledTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = "例如:始终用中文回答;先给结论;不知道就说不知道。",
                        minLines = 6,
                        maxLines = 14
                    )
                    Text(
                        "会附加到每次对话的系统提示,影响模型的整体风格。",
                        modifier = Modifier.padding(top = 10.dp, start = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun AuxiliaryModelSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val titleModel by viewModel.titleModel.collectAsState()
    val translationModel by viewModel.translationModel.collectAsState()
    val ocrModel by viewModel.ocrModel.collectAsState()
    val compressionModel by viewModel.compressionModel.collectAsState()
    val imageGenerationModel by viewModel.imageGenerationModel.collectAsState()
    val ttsModel by viewModel.ttsModel.collectAsState()
    val sttModel by viewModel.sttModel.collectAsState()
    val realtimeModel by viewModel.realtimeModel.collectAsState()
    val visibleModels by viewModel.visibleModels.collectAsState()
    var titleDraft by remember(titleModel) { mutableStateOf(titleModel) }
    var translationDraft by remember(translationModel) { mutableStateOf(translationModel) }
    var ocrDraft by remember(ocrModel) { mutableStateOf(ocrModel) }
    var compressionDraft by remember(compressionModel) { mutableStateOf(compressionModel) }
    var imageGenerationDraft by remember(imageGenerationModel) { mutableStateOf(imageGenerationModel) }
    var ttsDraft by remember(ttsModel) { mutableStateOf(ttsModel) }
    var sttDraft by remember(sttModel) { mutableStateOf(sttModel) }
    var realtimeDraft by remember(realtimeModel) { mutableStateOf(realtimeModel) }
    var pickingSlot by remember { mutableStateOf<AuxiliaryModelSlot?>(null) }
    val dirty = titleDraft != titleModel ||
        translationDraft != translationModel ||
        ocrDraft != ocrModel ||
        compressionDraft != compressionModel ||
        imageGenerationDraft != imageGenerationModel ||
        ttsDraft != ttsModel ||
        sttDraft != sttModel ||
        realtimeDraft != realtimeModel
    SettingsSubPage(
        title = "辅助模型配置",
        onBack = onBack,
        action = {
            CheckConfirmButton(
                enabled = dirty,
                onClick = {
                    viewModel.setAuxiliaryModelConfig(
                        titleDraft,
                        translationDraft,
                        ocrDraft,
                        compressionDraft,
                        imageGenerationDraft,
                        ttsDraft,
                        sttDraft,
                        realtimeDraft
                    )
                    onBack()
                }
            )
        }
    ) {
        item {
            SettingsSection("工作方式") {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "主聊天模型能原生处理的内容会直接交给主模型；缺能力时才调用这里的辅助模型。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "例如 DeepSeek 这类文本模型收到图片时，先由视觉/OCR 模型读取图片和文字，再把观察结果作为上下文交给当前聊天模型回答。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item {
            SettingsSection("当前模型缺能力时使用") {
                AuxiliaryModelSelectRow(
                    "视觉 / OCR 辅助模型",
                    "图片转文字观察结果，再交给主聊天模型",
                    ocrDraft,
                    visibleModels
                ) { pickingSlot = AuxiliaryModelSlot.OCR }
                SettingsDivider()
                AuxiliaryModelSelectRow(
                    "图像生成辅助模型",
                    "仅用于文生图或图片输出任务",
                    imageGenerationDraft,
                    visibleModels
                ) { pickingSlot = AuxiliaryModelSlot.IMAGE_GENERATION }
                SettingsDivider()
                AuxiliaryModelSelectRow(
                    "TTS 语音合成模型",
                    "文本转语音",
                    ttsDraft,
                    visibleModels
                ) { pickingSlot = AuxiliaryModelSlot.TTS }
                SettingsDivider()
                AuxiliaryModelSelectRow(
                    "STT 语音识别模型",
                    "音频转文字",
                    sttDraft,
                    visibleModels
                ) { pickingSlot = AuxiliaryModelSlot.STT }
                SettingsDivider()
                AuxiliaryModelSelectRow(
                    "Realtime 实时语音模型",
                    "实时语音输入输出",
                    realtimeDraft,
                    visibleModels
                ) { pickingSlot = AuxiliaryModelSlot.REALTIME }
            }
        }
        item {
            SettingsSection("文字任务") {
                AuxiliaryModelSelectRow("标题总结模型", "聊天标题与摘要生成", titleDraft, visibleModels) { pickingSlot = AuxiliaryModelSlot.TITLE }
                SettingsDivider()
                AuxiliaryModelSelectRow("翻译模型", "文本翻译任务", translationDraft, visibleModels) { pickingSlot = AuxiliaryModelSlot.TRANSLATION }
                SettingsDivider()
                AuxiliaryModelSelectRow("上下文压缩模型", "长对话压缩与整理", compressionDraft, visibleModels) { pickingSlot = AuxiliaryModelSlot.COMPRESSION }
            }
        }
    }
    pickingSlot?.let { slot ->
        val candidateModels = remember(slot, visibleModels) {
            visibleModels.filterForAuxiliarySlot(slot)
        }
        AuxiliaryModelPickerSheet(
            title = slot.title,
            models = candidateModels,
            selectedKey = when (slot) {
                AuxiliaryModelSlot.TITLE -> titleDraft
                AuxiliaryModelSlot.TRANSLATION -> translationDraft
                AuxiliaryModelSlot.OCR -> ocrDraft
                AuxiliaryModelSlot.COMPRESSION -> compressionDraft
                AuxiliaryModelSlot.IMAGE_GENERATION -> imageGenerationDraft
                AuxiliaryModelSlot.TTS -> ttsDraft
                AuxiliaryModelSlot.STT -> sttDraft
                AuxiliaryModelSlot.REALTIME -> realtimeDraft
            },
            onDismiss = { pickingSlot = null },
            onSelect = { model ->
                val key = model.auxiliaryKey()
                when (slot) {
                    AuxiliaryModelSlot.TITLE -> titleDraft = key
                    AuxiliaryModelSlot.TRANSLATION -> translationDraft = key
                    AuxiliaryModelSlot.OCR -> ocrDraft = key
                    AuxiliaryModelSlot.COMPRESSION -> compressionDraft = key
                    AuxiliaryModelSlot.IMAGE_GENERATION -> imageGenerationDraft = key
                    AuxiliaryModelSlot.TTS -> ttsDraft = key
                    AuxiliaryModelSlot.STT -> sttDraft = key
                    AuxiliaryModelSlot.REALTIME -> realtimeDraft = key
                }
                pickingSlot = null
            }
        )
    }
}

@Composable
private fun AuxiliaryModelSelectRow(
    label: String,
    description: String,
    value: String,
    models: List<CachedModelEntity>,
    onClick: () -> Unit
) {
    val selected = remember(value, models) { models.firstOrNull { it.auxiliaryKey() == value } }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selected != null) {
            BrandIcon(
                ModelBrandRegistry.resolve(selected.modelId, provider = selected.provider),
                size = 32.dp
            )
        } else {
            Icon(HugeIcons.AiSetting, null, modifier = Modifier.size(31.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                description,
                modifier = Modifier.padding(top = 2.dp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                selected?.let { "${it.displayName.ifBlank { it.modelId }} · ${settingsProviderLabel(it.provider)}" } ?: "点击选择已有模型",
                modifier = Modifier.padding(top = 3.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(HugeIcons.ArrowRight01, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AuxiliaryModelField(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit
) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(8.dp))
        FilledTextField(value = value, onValueChange = onValueChange, placeholder = placeholder, singleLine = true)
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun AuxiliaryModelPickerSheet(
    title: String,
    models: List<CachedModelEntity>,
    selectedKey: String,
    onDismiss: () -> Unit,
    onSelect: (CachedModelEntity) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(12.dp))
            if (models.isEmpty()) {
                Text(
                    "还没有可选择的模型。先到模型供应商里拉取模型列表。",
                    modifier = Modifier.padding(vertical = 28.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier.height(460.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(models, key = { "${it.provider}:${it.modelId}" }) { model ->
                        val selected = model.auxiliaryKey() == selectedKey
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
                                )
                                .clickable { onSelect(model) }
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BrandIcon(ModelBrandRegistry.resolve(model.modelId, provider = model.provider), size = 31.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    model.displayName.ifBlank { model.modelId },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    settingsProviderLabel(model.provider),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(HugeIcons.Tick01, null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun McpServerSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val mcpServersJson by viewModel.mcpServersJson.collectAsState()
    var servers by remember(mcpServersJson) { mutableStateOf(parseMcpServers(mcpServersJson)) }
    var editing by remember { mutableStateOf<McpServerConfigUi?>(null) }
    var draggingId by remember { mutableStateOf<String?>(null) }

    fun persist(next: List<McpServerConfigUi>) {
        servers = next
        viewModel.setMcpServersJson(encodeMcpServers(next))
    }

    editing?.let { server ->
        McpServerEditor(
            initial = server,
            onDismiss = { editing = null },
            onSave = { saved ->
                val next = if (servers.any { it.id == saved.id }) {
                    servers.map { if (it.id == saved.id) saved else it }
                } else {
                    servers + saved
                }
                persist(next)
                editing = null
            }
        )
        return
    }

    SettingsSubPage(
        title = "MCP 服务器",
        onBack = onBack,
        action = {
            FloatingIconButton(
                icon = HugeIcons.Add01,
                contentDescription = "新增 MCP",
                onClick = { editing = McpServerConfigUi(id = UUID.randomUUID().toString()) }
            )
        }
    ) {
        if (servers.isEmpty()) {
            item { Spacer(Modifier.height(8.dp)) }
        } else {
            items(servers, key = { it.id }) { server ->
                McpServerRow(
                    server = server,
                    dragging = draggingId == server.id,
                    onEdit = { editing = server },
                    onToggle = {
                        persist(servers.map { if (it.id == server.id) it.copy(enabled = !it.enabled) else it })
                    },
                    onDragStart = { draggingId = server.id },
                    onDragEnd = { draggingId = null; viewModel.setMcpServersJson(encodeMcpServers(servers)) },
                    onDrag = { dy ->
                        val currentIndex = servers.indexOfFirst { it.id == server.id }
                        if (currentIndex < 0) return@McpServerRow
                        val target = when {
                            dy > 36f -> (currentIndex + 1).coerceAtMost(servers.lastIndex)
                            dy < -36f -> (currentIndex - 1).coerceAtLeast(0)
                            else -> currentIndex
                        }
                        if (target != currentIndex) {
                            servers = servers.toMutableList().also { list ->
                                val item = list.removeAt(currentIndex)
                                list.add(target, item)
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun McpServerRow(
    server: McpServerConfigUi,
    dragging: Boolean,
    onEdit: () -> Unit,
    onToggle: () -> Unit,
    onDragStart: () -> Unit,
    onDragEnd: () -> Unit,
    onDrag: (Float) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = if (dragging) 0.72f else 1f },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                HugeIcons.Menu03,
                "拖动排序",
                modifier = Modifier
                    .size(20.dp)
                    .pointerInput(server.id) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { onDragStart() },
                            onDragEnd = onDragEnd,
                            onDragCancel = onDragEnd,
                            onDrag = { change, dragAmount ->
                                change.consume()
                                onDrag(dragAmount.y)
                            }
                        )
                    },
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
            )
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    server.name.ifBlank { "未命名 MCP" },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    mcpServerSubtitle(server),
                    modifier = Modifier.padding(top = 2.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                modifier = Modifier.clickable(onClick = onToggle),
                shape = RoundedCornerShape(999.dp),
                color = if (server.enabled) Color(0xFF007AFF) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.86f),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Text(
                    if (server.enabled) "应用中" else "未应用",
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (server.enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                HugeIcons.Edit01,
                "编辑",
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onEdit)
                    .padding(7.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun mcpServerSubtitle(server: McpServerConfigUi): String {
    val target = when (server.transport.lowercase()) {
        "stdio" -> server.command.ifBlank { server.commandOrUrl }
        else -> server.url.ifBlank { server.commandOrUrl }
    }.ifBlank { "未配置" }
    return "${server.transport.ifBlank { "stdio" }} · $target"
}

@Composable
private fun McpServerEditor(
    initial: McpServerConfigUi,
    onDismiss: () -> Unit,
    onSave: (McpServerConfigUi) -> Unit
) {
    var draft by remember(initial) { mutableStateOf(initial.normalizedMcpDraft()) }
    var confirmCancel by remember { mutableStateOf(false) }
    var mode by remember(initial.id) { mutableStateOf("manual") }
    var jsonDraft by remember(initial.id) { mutableStateOf("") }
    var jsonError by remember(initial.id) { mutableStateOf<String?>(null) }
    val dirty = draft != initial.normalizedMcpDraft()
    fun requestCancel() {
        if (dirty) confirmCancel = true else onDismiss()
    }
    SettingsSubPage(
        title = if (initial.name.isBlank()) "新建 MCP" else "编辑 MCP",
        onBack = ::requestCancel,
        action = {
            CheckConfirmButton(
                enabled = draft.name.isNotBlank(),
                onClick = { onSave(draft) }
            )
        }
    ) {
        item {
            SettingsSection("方式") {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CapabilityModePill("手动配置", mode == "manual") { mode = "manual" }
                    CapabilityModePill("粘贴 JSON", mode == "json") { mode = "json" }
                }
            }
        }
        if (mode == "json") {
            item {
                SettingsSection("导入配置") {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text(
                            "支持 Claude / MCP 常见格式，例如 {\"mcpServers\":{\"filesystem\":{\"command\":\"npx\",\"args\":[...]}}}。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        FilledTextField(
                            value = jsonDraft,
                            onValueChange = {
                                jsonDraft = it
                                jsonError = null
                            },
                            placeholder = "粘贴 MCP JSON 配置",
                            minLines = 7,
                            maxLines = 14
                        )
                        jsonError?.let {
                            Text(
                                it,
                                modifier = Modifier.padding(top = 8.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        LiquidPill(
                            modifier = Modifier.clickable {
                                parseMcpServerFromJson(jsonDraft, draft)
                                    .onSuccess {
                                        draft = it
                                        jsonError = null
                                        mode = "manual"
                                    }
                                    .onFailure { jsonError = it.message ?: "JSON 解析失败" }
                            },
                            accentColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        ) {
                            Text("从 JSON 读取", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
        item {
            SettingsSection("服务器") {
                AuxiliaryModelField("名称", draft.name, "例如 filesystem") { draft = draft.copy(name = it) }
                SettingsDivider()
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text("传输方式", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("stdio", "streamable-http", "sse").forEach { transport ->
                            CapabilityModePill(
                                label = when (transport) {
                                    "streamable-http" -> "HTTP"
                                    "sse" -> "SSE"
                                    else -> "stdio"
                                },
                                selected = draft.transport == transport,
                                onClick = { draft = draft.copy(transport = transport) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (draft.transport == "stdio") {
                            "本地 MCP：客户端启动一个子进程，通过 stdin/stdout 传 JSON-RPC。"
                        } else {
                            "远程 MCP：通过 URL 建立 Streamable HTTP / SSE 连接，可附加请求头或鉴权。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SettingsDivider()
                if (draft.transport == "stdio") {
                    AuxiliaryModelField("命令", draft.command.ifBlank { draft.commandOrUrl }, "npx / uvx / python / node") {
                        draft = draft.copy(command = it, commandOrUrl = it)
                    }
                    SettingsDivider()
                    AuxiliaryModelField("参数", draft.args, "-y @modelcontextprotocol/server-filesystem /storage/emulated/0/Documents") { draft = draft.copy(args = it) }
                    SettingsDivider()
                    AuxiliaryModelField("工作目录（可选）", draft.workingDirectory, "/storage/emulated/0/JemmyChat") { draft = draft.copy(workingDirectory = it) }
                    SettingsDivider()
                    AuxiliaryModelField("环境变量 JSON（可选）", draft.envJson, """{"API_KEY":"..."}""") { draft = draft.copy(envJson = it) }
                } else {
                    AuxiliaryModelField("URL", draft.url.ifBlank { draft.commandOrUrl }, "https://example.com/mcp") {
                        draft = draft.copy(url = it, commandOrUrl = it)
                    }
                    SettingsDivider()
                    AuxiliaryModelField("请求头 JSON（可选）", draft.headersJson, """{"Authorization":"Bearer ..."}""") { draft = draft.copy(headersJson = it) }
                }
            }
        }
    }
    if (confirmCancel) {
        AlertDialog(
            onDismissRequest = { confirmCancel = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("确认取消吗") },
            text = { Text("当前修改还没有保存。") },
            confirmButton = { NeutralTextButton(onClick = { confirmCancel = false; onDismiss() }) { Text("确定") } },
            dismissButton = { NeutralTextButton(onClick = { confirmCancel = false }) { Text("继续编辑") } }
        )
    }
}

@Composable
private fun CapabilityModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f))
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun McpServerConfigUi.normalizedMcpDraft(): McpServerConfigUi {
    val normalizedTransport = transport.ifBlank { "stdio" }.lowercase()
    val migratedCommand = command.ifBlank { if (normalizedTransport == "stdio") commandOrUrl else "" }
    val migratedUrl = url.ifBlank { if (normalizedTransport != "stdio") commandOrUrl else "" }
    return copy(
        transport = normalizedTransport,
        command = migratedCommand,
        url = migratedUrl,
        commandOrUrl = if (normalizedTransport == "stdio") migratedCommand else migratedUrl
    )
}

private fun parseMcpServerFromJson(raw: String, fallback: McpServerConfigUi): Result<McpServerConfigUi> = runCatching {
    val root = settingsJson.parseToJsonElement(raw).jsonObject
    val wrapped = root["mcpServers"]?.jsonObject?.entries?.firstOrNull()
    val serverObject = (wrapped?.value ?: root).jsonObject
    val inferredName = wrapped?.key
        ?: serverObject.stringValue("name")
        ?: fallback.name
    val command = serverObject.stringValue("command").orEmpty()
    val url = serverObject.stringValue("url")
        ?: serverObject.stringValue("endpoint")
        ?: serverObject.stringValue("serverUrl")
        ?: ""
    val transport = serverObject.stringValue("transport")
        ?: when {
            command.isNotBlank() -> "stdio"
            url.isNotBlank() -> "streamable-http"
            else -> fallback.transport.ifBlank { "stdio" }
        }
    fallback.copy(
        name = inferredName.ifBlank { "MCP Server" },
        transport = transport.lowercase(),
        command = command,
        url = url,
        commandOrUrl = if (command.isNotBlank()) command else url,
        args = serverObject.argsValue().ifBlank { fallback.args },
        envJson = serverObject["env"]?.toString().orEmpty().ifBlank { fallback.envJson },
        headersJson = (serverObject["headers"] ?: serverObject["requestHeaders"])?.toString().orEmpty().ifBlank { fallback.headersJson },
        workingDirectory = serverObject.stringValue("cwd")
            ?: serverObject.stringValue("workingDirectory")
            ?: fallback.workingDirectory
    )
}

private fun JsonObject.stringValue(key: String): String? =
    this[key]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotBlank() }

private fun JsonObject.argsValue(): String {
    val args = this["args"] ?: return ""
    return runCatching {
        args.jsonArray.joinToString(" ") { it.jsonPrimitive.contentOrNull.orEmpty() }
    }.getOrElse {
        args.jsonPrimitive.contentOrNull.orEmpty()
    }.trim()
}

@Composable
fun VoiceServiceSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val voiceServicesJson by viewModel.voiceServicesJson.collectAsState()
    val visibleModels by viewModel.visibleModels.collectAsState()
    var services by remember(voiceServicesJson) { mutableStateOf(parseVoiceServices(voiceServicesJson)) }
    var editing by remember { mutableStateOf<VoiceServiceConfigUi?>(null) }

    fun persist(next: List<VoiceServiceConfigUi>) {
        services = next
        viewModel.setVoiceServicesJson(encodeVoiceServices(next))
    }

    editing?.let { service ->
        VoiceServiceEditor(
            initial = service,
            models = visibleModels.filterForVoiceService(),
            onDismiss = { editing = null },
            onSave = { saved ->
                val next = if (services.any { it.id == saved.id }) {
                    services.map { if (it.id == saved.id) saved else it }
                } else {
                    services + saved
                }
                persist(next)
                editing = null
            }
        )
    }

    SettingsSubPage(
        title = "语音服务",
        onBack = onBack,
        action = {
            FloatingIconButton(
                icon = HugeIcons.Add01,
                contentDescription = "新增语音服务",
                onClick = { editing = VoiceServiceConfigUi(id = UUID.randomUUID().toString(), enabled = false) }
            )
        }
    ) {
        item {
            val active = services.firstOrNull { it.enabled }
            SettingsSection("当前启用") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(HugeIcons.AiVoice, null, modifier = Modifier.size(28.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            active?.name?.ifBlank { "未命名语音服务" } ?: "未选择语音服务",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            active?.let { "点击下方服务右侧“应用”切换" } ?: "添加服务后在下方选择启用",
                            modifier = Modifier.padding(top = 3.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        if (services.isNotEmpty()) {
            item {
                Text(
                    "已添加",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(services, key = { it.id }) { service ->
                VoiceServiceRow(
                    service = service,
                    models = visibleModels,
                    onEdit = { editing = service },
                    onToggle = {
                        persist(
                            services.map {
                                when {
                                    it.id == service.id -> it.copy(enabled = !it.enabled)
                                    !service.enabled -> it.copy(enabled = false)
                                    else -> it
                                }
                            }
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun VoiceServiceRow(
    service: VoiceServiceConfigUi,
    models: List<CachedModelEntity>,
    onEdit: () -> Unit,
    onToggle: () -> Unit
) {
    val model = remember(service.modelKey, models) { models.firstOrNull { it.auxiliaryKey() == service.modelKey } }
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(22.dp),
        accentColor = Color.Transparent,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(HugeIcons.Menu03, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.56f))
            Spacer(Modifier.width(12.dp))
            if (model != null) {
                BrandIcon(ModelBrandRegistry.resolve(model.modelId, provider = model.provider), size = 32.dp)
            } else {
                Icon(HugeIcons.AiVoice, null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(service.name.ifBlank { "未命名语音服务" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                Text(
                    model?.let { "${it.displayName.ifBlank { it.modelId }} · ${settingsProviderLabel(it.provider)}" } ?: "未选择模型",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            LiquidPill(
                modifier = Modifier.clickable(onClick = onToggle),
                accentColor = if (service.enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    if (service.enabled) "应用中" else "应用",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (service.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(HugeIcons.Edit01, "编辑", modifier = Modifier.size(21.dp).clickable(onClick = onEdit), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun VoiceServiceEditor(
    initial: VoiceServiceConfigUi,
    models: List<CachedModelEntity>,
    onDismiss: () -> Unit,
    onSave: (VoiceServiceConfigUi) -> Unit
) {
    var draft by remember(initial) { mutableStateOf(initial) }
    var picking by remember { mutableStateOf(false) }
    var confirmCancel by remember { mutableStateOf(false) }
    val dirty = draft != initial
    if (confirmCancel) {
        AlertDialog(
            onDismissRequest = { confirmCancel = false },
            title = { Text("确认取消吗") },
            text = { Text("当前语音服务还没有保存。") },
            confirmButton = { TextButton(onClick = { confirmCancel = false; onDismiss() }) { Text("确定") } },
            dismissButton = { TextButton(onClick = { confirmCancel = false }) { Text("继续编辑") } }
        )
    }
    if (picking) {
        AuxiliaryModelPickerSheet(
            title = "选择语音模型",
            models = models,
            selectedKey = draft.modelKey,
            onDismiss = { picking = false },
            onSelect = {
                draft = draft.copy(modelKey = it.auxiliaryKey())
                picking = false
            }
        )
    }
    ModalBottomSheet(
        onDismissRequest = { if (dirty) confirmCancel = true else onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    HugeIcons.Cancel01,
                    "取消",
                    modifier = Modifier
                        .size(30.dp)
                        .clickable { if (dirty) confirmCancel = true else onDismiss() }
                        .padding(4.dp),
                    tint = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.weight(1f))
                Text(
                    if (initial.name.isBlank()) "新建语音服务" else "编辑语音服务",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.weight(1f))
                CheckConfirmButton(
                    enabled = draft.name.isNotBlank() && draft.modelKey.isNotBlank(),
                    onClick = { onSave(draft) }
                )
            }
            Spacer(Modifier.height(16.dp))
            SettingsSection("配置") {
                AuxiliaryModelField("名称", draft.name, "例如 OpenAI TTS") { draft = draft.copy(name = it) }
                SettingsDivider()
                VoiceModelSelectRow("模型", draft.modelKey, models, onClick = { picking = true })
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun VoiceModelSelectRow(
    label: String,
    value: String,
    models: List<CachedModelEntity>,
    onClick: () -> Unit
) {
    val selected = remember(value, models) { models.firstOrNull { it.auxiliaryKey() == value } }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selected != null) {
            BrandIcon(ModelBrandRegistry.resolve(selected.modelId, provider = selected.provider), size = 32.dp)
        } else {
            Icon(HugeIcons.AiVoice, null, modifier = Modifier.size(31.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            Text(
                selected?.let { "${it.displayName.ifBlank { it.modelId }} · ${settingsProviderLabel(it.provider)}" } ?: "点击选择 TTS / Realtime 模型",
                modifier = Modifier.padding(top = 3.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(HugeIcons.ArrowRight01, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private enum class AuxiliaryModelSlot(val title: String) {
    TITLE("选择标题总结模型"),
    TRANSLATION("选择翻译模型"),
    OCR("选择 OCR 模型"),
    COMPRESSION("选择上下文压缩模型"),
    IMAGE_GENERATION("选择图像生成模型"),
    TTS("选择 TTS 语音合成模型"),
    STT("选择 STT 语音识别模型"),
    REALTIME("选择 Realtime 实时模型")
}

private fun CachedModelEntity.auxiliaryKey(): String = "$provider|$modelId"

private fun List<CachedModelEntity>.filterForAuxiliarySlot(slot: AuxiliaryModelSlot): List<CachedModelEntity> =
    filter { model ->
        when (slot) {
            AuxiliaryModelSlot.OCR -> model.serviceType == "chat" &&
                (model.inputModalities.hasSettingsToken("image") || model.supportsVision) &&
                model.outputModalities.hasSettingsToken("text")
            AuxiliaryModelSlot.IMAGE_GENERATION -> model.serviceType in setOf("image_generation", "image") &&
                model.inputModalities.hasSettingsToken("text") &&
                model.outputModalities.hasSettingsToken("image")
            AuxiliaryModelSlot.TTS -> model.serviceType == "tts" &&
                model.inputModalities.hasSettingsToken("text") &&
                model.outputModalities.hasSettingsToken("audio")
            AuxiliaryModelSlot.STT -> model.serviceType == "stt" &&
                model.inputModalities.hasSettingsToken("audio") &&
                model.outputModalities.hasSettingsToken("text")
            AuxiliaryModelSlot.REALTIME -> model.serviceType == "realtime"
            AuxiliaryModelSlot.TITLE,
            AuxiliaryModelSlot.TRANSLATION,
            AuxiliaryModelSlot.COMPRESSION -> model.serviceType == "chat" &&
                model.inputModalities.hasSettingsToken("text") &&
                model.outputModalities.hasSettingsToken("text")
        }
    }

private fun String.hasSettingsToken(token: String): Boolean =
    split(',').any { it.trim().equals(token, ignoreCase = true) }

private fun settingsProviderLabel(provider: String): String =
    ProviderId.entries.firstOrNull { it.name == provider }?.displayName
        ?: provider.removePrefix("CUSTOM_").replace('_', ' ').trim().ifBlank { provider }

@Serializable
private data class VoiceServiceConfigUi(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val modelKey: String = "",
    val enabled: Boolean = true
)

private fun List<CachedModelEntity>.filterForVoiceService(): List<CachedModelEntity> =
    filter { model -> model.serviceType in setOf("tts", "stt", "realtime") }

private fun parseVoiceServices(raw: String): List<VoiceServiceConfigUi> =
    runCatching {
        if (raw.isBlank()) emptyList() else settingsJson.decodeFromString<List<VoiceServiceConfigUi>>(raw)
    }.getOrDefault(emptyList())

private fun encodeVoiceServices(services: List<VoiceServiceConfigUi>): String =
    settingsJson.encodeToString(services)

@Serializable
private data class McpServerConfigUi(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val transport: String = "stdio",
    val commandOrUrl: String = "",
    val args: String = "",
    val command: String = "",
    val url: String = "",
    val envJson: String = "",
    val headersJson: String = "",
    val workingDirectory: String = "",
    val enabled: Boolean = true
)

private val settingsJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

private fun parseMcpServers(raw: String): List<McpServerConfigUi> =
    runCatching {
        if (raw.isBlank()) emptyList() else settingsJson.decodeFromString<List<McpServerConfigUi>>(raw)
    }.getOrDefault(emptyList())

private fun encodeMcpServers(servers: List<McpServerConfigUi>): String =
    settingsJson.encodeToString(servers)

@Composable
fun PrivacySettingsScreen(onBack: () -> Unit) {
    SettingsSubPage(title = "隐私", onBack = onBack) {
        item {
            SettingsSection("本地优先") {
                Column(
                    Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PrivacyParagraph("Jemmy 当前没有账号系统,不采集手机号、邮箱、通讯录、定位或广告标识。")
                    PrivacyParagraph("API Key、对话、设置、模型缓存和工作目录配置保存在本机。")
                    PrivacyParagraph("发送消息时,内容会请求你选择的模型提供商;开启联网时,客户端会访问搜索和网页读取服务。")
                    PrivacyParagraph("附件、图片和工作目录写入只会在你主动确认后参与请求或保存。")
                }
            }
        }
    }
}

@Composable
private fun PrivacyParagraph(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface
    )
}

@Composable
fun AboutSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    SettingsSubPage(title = "关于", onBack = onBack) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_jemmy_preview),
                    contentDescription = null,
                    modifier = Modifier.size(96.dp)
                )
                Text("基米说", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleLarge)
                Text("版本 ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            SettingsSection("简介") {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Text(
                        "面向多模型 API、中转站、搜索服务和本地工作目录的移动端 AI 助手。",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        item {
            SettingsSection("链接") {
                SettingsRow(HugeIcons.InformationCircle, "GitHub", "github.com/henrongyi") {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/henrongyi")))
                    }
                }
            }
        }
    }
}



@Composable
fun AppearanceSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val themePalette by viewModel.themePalette.collectAsState()
    SettingsSubPage(title = "强调色", onBack = onBack) {
        item {
            SettingsSection("颜色") {
                AccentChoiceRow(themePalette) { viewModel.setThemePalette(it) }
            }
        }
    }
}

@Composable
fun GeneralSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val chatFontPreset by viewModel.chatFontPreset.collectAsState()
    val chatFontSizePercent by viewModel.chatFontSizePercent.collectAsState()
    val customChatFontUri by viewModel.customChatFontUri.collectAsState()
    val reasoningEffort by viewModel.reasoningEffort.collectAsState()
    val showSearchTrace by viewModel.showSearchTrace.collectAsState()
    val enableMessageGenerationHapticEffect by viewModel.enableMessageGenerationHapticEffect.collectAsState()
    val enableModelMemoryTool by viewModel.enableModelMemoryTool.collectAsState()
    val globalInstruction by viewModel.globalInstruction.collectAsState()
    var globalInstructionDraft by remember(globalInstruction) { mutableStateOf(globalInstruction) }
    val context = LocalContext.current
    val fontLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        viewModel.setCustomChatFontUri(uri.toString())
    }
    SettingsSubPage(title = "常规", onBack = onBack) {
        item {
            SettingsSection("聊天显示") {
                ChatFontRow(chatFontPreset) { viewModel.setChatFontPreset(it) }
                SettingsDivider()
                CustomChatFontRow(
                    uri = customChatFontUri,
                    onPick = { fontLauncher.launch(arrayOf("font/*", "application/octet-stream", "application/x-font-ttf", "application/x-font-otf")) },
                    onClear = { viewModel.setCustomChatFontUri("") }
                )
                SettingsDivider()
                ChatFontSizeRow(chatFontSizePercent) { viewModel.setChatFontSizePercent(it) }
                SettingsDivider()
                ReasoningEffortRow(reasoningEffort) { enabled ->
                    viewModel.setReasoningEffort(if (enabled) ReasoningEffort.HIGH else ReasoningEffort.OFF)
                }
                SettingsDivider()
                SettingsSwitchRow(
                    HugeIcons.LanguageCircle,
                    "显示网页搜索",
                    null,
                    checked = showSearchTrace,
                    onCheckedChange = { viewModel.setFeature("searchTrace", it) }
                )
                SettingsDivider()
                SettingsSwitchRow(
                    HugeIcons.AiVoice,
                    "消息生成振动",
                    "模型输出文字时提供轻微触觉反馈",
                    checked = enableMessageGenerationHapticEffect,
                    onCheckedChange = { viewModel.setFeature("messageGenerationHaptic", it) }
                )
            }
        }
        item {
            SettingsSection("模型能力") {
                SettingsSwitchRow(
                    HugeIcons.AiSetting,
                    "模型维护记忆",
                    "允许模型创建、更新和停用本机记忆",
                    checked = enableModelMemoryTool,
                    onCheckedChange = { viewModel.setFeature("modelMemoryTool", it) }
                )
            }
        }
        item {
            SettingsSection("长期指令") {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    FilledTextField(
                        value = globalInstructionDraft,
                        onValueChange = {
                            globalInstructionDraft = it
                            viewModel.setGlobalInstruction(it)
                        },
                        placeholder = "例如:始终用中文回答;先给结论;不知道就说不知道。",
                        minLines = 4,
                        maxLines = 10
                    )
                    Text(
                        "会附加到每次对话的系统提示，替代原来的全局指令和提示词注入入口。",
                        modifier = Modifier.padding(top = 10.dp, start = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun SearchSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val searchServicePreset by viewModel.searchServicePreset.collectAsState()
    val searchResultSize by viewModel.searchResultSize.collectAsState()
    val searchTavilyApiKey by viewModel.searchTavilyApiKey.collectAsState()
    val searchBraveApiKey by viewModel.searchBraveApiKey.collectAsState()
    val searchSearxngUrl by viewModel.searchSearxngUrl.collectAsState()
    val searchSearxngUsername by viewModel.searchSearxngUsername.collectAsState()
    val searchSearxngPassword by viewModel.searchSearxngPassword.collectAsState()
    val searchServicesJson by viewModel.searchServicesJson.collectAsState()
    var services by remember(searchServicesJson, searchServicePreset, searchTavilyApiKey, searchBraveApiKey, searchSearxngUrl, searchSearxngUsername, searchSearxngPassword) {
        mutableStateOf(
            seedSearchServices(
                raw = searchServicesJson,
                selected = searchServicePreset,
                tavilyKey = searchTavilyApiKey,
                braveKey = searchBraveApiKey,
                searxngUrl = searchSearxngUrl,
                searxngUsername = searchSearxngUsername,
                searxngPassword = searchSearxngPassword
            )
        )
    }
    var editing by remember { mutableStateOf<SearchServiceConfigUi?>(null) }

    fun persist(next: List<SearchServiceConfigUi>, applyEnabled: Boolean = true) {
        val normalized = next.ifEmpty { listOf(defaultBingSearchService()) }
        services = normalized
        viewModel.setSearchServicesJson(encodeSearchServices(normalized))
        if (applyEnabled) {
            normalized.firstOrNull { it.enabled }?.let { applySearchServiceConfig(it, viewModel) }
        }
    }

    SettingsSubPage(
        title = "搜索服务",
        onBack = onBack,
        action = {
            FloatingIconButton(
                icon = HugeIcons.Add01,
                contentDescription = "新增搜索服务",
                onClick = { editing = SearchServiceConfigUi(id = UUID.randomUUID().toString(), preset = SearchServicePreset.BING.name) }
            )
        }
    ) {
        items(services, key = { it.id }) { service ->
            SearchServiceConfigRow(
                service = service,
                selected = service.enabled,
                onApply = {
                    val next = services.map { it.copy(enabled = it.id == service.id) }
                    persist(next)
                },
                onEdit = { editing = service }
            )
        }
        item {
            SettingsSection("通用") {
                SearchResultSizeRow(searchResultSize) { viewModel.setSearchResultSize(it) }
            }
        }
    }

    editing?.let { service ->
        SearchServiceEditorSheet(
            initial = service,
            canDelete = services.size > 1 && service.id != defaultBingSearchService().id,
            onDismiss = { editing = null },
            onDelete = {
                val remaining = services.filterNot { it.id == service.id }
                val next = if (service.enabled && remaining.none { it.enabled }) {
                    remaining.mapIndexed { index, item -> item.copy(enabled = index == 0) }
                } else {
                    remaining
                }
                persist(next)
                editing = null
            },
            onSave = { saved ->
                val clean = saved.copy(name = saved.name.ifBlank { saved.presetEnum().label() })
                val next = if (services.any { it.id == clean.id }) {
                    services.map { if (it.id == clean.id) clean else it }
                } else {
                    services.map { it.copy(enabled = false) } + clean.copy(enabled = true)
                }
                persist(next)
                editing = null
            }
        )
    }
}

@Serializable
private data class SearchServiceConfigUi(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val preset: String = SearchServicePreset.BING.name,
    val apiKey: String = "",
    val baseUrl: String = "",
    val username: String = "",
    val password: String = "",
    val enabled: Boolean = false
)

@Composable
private fun SearchServiceConfigRow(
    service: SearchServiceConfigUi,
    selected: Boolean,
    onApply: () -> Unit,
    onEdit: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                HugeIcons.LanguageCircle,
                null,
                modifier = Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    service.name.ifBlank { service.presetEnum().label() },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    service.searchSubtitle(),
                    modifier = Modifier.padding(top = 2.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                modifier = Modifier.clickable(onClick = onApply),
                shape = RoundedCornerShape(999.dp),
                color = if (selected) Color(0xFF007AFF) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.86f),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Text(
                    if (selected) "应用中" else "应用",
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                HugeIcons.Edit01,
                "编辑",
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onEdit)
                    .padding(7.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchServiceEditorSheet(
    initial: SearchServiceConfigUi,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onSave: (SearchServiceConfigUi) -> Unit
) {
    var draft by remember(initial) { mutableStateOf(initial) }
    val preset = draft.presetEnum()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 22.dp, end = 22.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                if (initial.name.isBlank() && initial.id !in listOf(defaultBingSearchService().id)) "新增搜索服务" else "编辑搜索服务",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SearchServicePreset.entries) { item ->
                    val selected = preset == item
                    Surface(
                        modifier = Modifier.clickable {
                            val oldLabel = preset.label()
                            draft = draft.copy(
                                preset = item.name,
                                name = if (draft.name.isBlank() || draft.name == oldLabel) item.label() else draft.name
                            )
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.68f),
                        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f))
                    ) {
                        Text(
                            item.label(),
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            FilledTextField(
                value = draft.name,
                onValueChange = { draft = draft.copy(name = it.take(48)) },
                placeholder = preset.label(),
                singleLine = true
            )
            when (preset) {
                SearchServicePreset.TAVILY,
                SearchServicePreset.BRAVE -> {
                    FilledTextField(
                        value = draft.apiKey,
                        onValueChange = { draft = draft.copy(apiKey = it) },
                        placeholder = "API Key",
                        singleLine = true
                    )
                }
                SearchServicePreset.SEARXNG -> {
                    FilledTextField(
                        value = draft.baseUrl,
                        onValueChange = { draft = draft.copy(baseUrl = it) },
                        placeholder = "https://searx.example.com",
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilledTextField(
                            value = draft.username,
                            onValueChange = { draft = draft.copy(username = it) },
                            placeholder = "用户名（可选）",
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTextField(
                            value = draft.password,
                            onValueChange = { draft = draft.copy(password = it) },
                            placeholder = "密码（可选）",
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                SearchServicePreset.BING,
                SearchServicePreset.DUCKDUCKGO,
                SearchServicePreset.JINA -> {
                    Text(
                        "${preset.label()} 不需要 API Key。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canDelete) {
                    NeutralTextButton(onClick = onDelete) { Text("删除", color = MaterialTheme.colorScheme.error) }
                }
                Spacer(Modifier.weight(1f))
                NeutralTextButton(onClick = onDismiss) { Text("取消") }
                Spacer(Modifier.width(8.dp))
                Surface(
                    modifier = Modifier.clickable { onSave(draft) },
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFF007AFF)
                ) {
                    Text(
                        "保存",
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White
                    )
                }
            }
        }
    }
}

private fun seedSearchServices(
    raw: String,
    selected: SearchServicePreset,
    tavilyKey: String,
    braveKey: String,
    searxngUrl: String,
    searxngUsername: String,
    searxngPassword: String
): List<SearchServiceConfigUi> {
    val parsed = parseSearchServices(raw)
    if (parsed.isNotEmpty()) {
        val enabledCount = parsed.count { it.enabled }
        return when {
            enabledCount == 1 -> parsed
            else -> parsed.mapIndexed { index, item ->
                item.copy(enabled = item.presetEnum() == selected || (index == 0 && parsed.none { it.presetEnum() == selected }))
            }
        }
    }
    val default = defaultBingSearchService().copy(enabled = selected == SearchServicePreset.BING)
    val legacy = when (selected) {
        SearchServicePreset.BING -> null
        SearchServicePreset.TAVILY -> SearchServiceConfigUi(
            id = "legacy-tavily",
            name = "Tavily",
            preset = selected.name,
            apiKey = tavilyKey,
            enabled = true
        )
        SearchServicePreset.BRAVE -> SearchServiceConfigUi(
            id = "legacy-brave",
            name = "Brave",
            preset = selected.name,
            apiKey = braveKey,
            enabled = true
        )
        SearchServicePreset.SEARXNG -> SearchServiceConfigUi(
            id = "legacy-searxng",
            name = "SearXNG",
            preset = selected.name,
            baseUrl = searxngUrl,
            username = searxngUsername,
            password = searxngPassword,
            enabled = true
        )
        else -> SearchServiceConfigUi(
            id = "legacy-${selected.name.lowercase()}",
            name = selected.label(),
            preset = selected.name,
            enabled = true
        )
    }
    return listOfNotNull(legacy, default)
}

private fun defaultBingSearchService() = SearchServiceConfigUi(
    id = "builtin-bing",
    name = "Bing",
    preset = SearchServicePreset.BING.name,
    enabled = true
)

private fun parseSearchServices(raw: String): List<SearchServiceConfigUi> =
    runCatching {
        if (raw.isBlank()) emptyList() else settingsJson.decodeFromString<List<SearchServiceConfigUi>>(raw)
    }.getOrDefault(emptyList())

private fun encodeSearchServices(services: List<SearchServiceConfigUi>): String =
    settingsJson.encodeToString(services)

private fun SearchServiceConfigUi.presetEnum(): SearchServicePreset =
    runCatching { SearchServicePreset.valueOf(preset) }.getOrDefault(SearchServicePreset.BING)

private fun SearchServiceConfigUi.searchSubtitle(): String = when (presetEnum()) {
    SearchServicePreset.TAVILY,
    SearchServicePreset.BRAVE -> if (apiKey.isBlank()) "${presetEnum().label()} · 未配置 API Key" else "${presetEnum().label()} · 已配置 API Key"
    SearchServicePreset.SEARXNG -> if (baseUrl.isBlank()) "SearXNG · 未配置实例地址" else "SearXNG · $baseUrl"
    SearchServicePreset.BING -> "Bing · 默认本地网页搜索"
    SearchServicePreset.DUCKDUCKGO -> "DuckDuckGo · 无 Key 搜索"
    SearchServicePreset.JINA -> "Jina · 无 Key 搜索和网页读取"
}

private fun applySearchServiceConfig(service: SearchServiceConfigUi, viewModel: SettingsViewModel) {
    when (service.presetEnum()) {
        SearchServicePreset.TAVILY -> viewModel.setSearchTavilyApiKey(service.apiKey)
        SearchServicePreset.BRAVE -> viewModel.setSearchBraveApiKey(service.apiKey)
        SearchServicePreset.SEARXNG -> {
            viewModel.setSearchSearxngUrl(service.baseUrl)
            viewModel.setSearchSearxngAuth(service.username, service.password)
        }
        else -> Unit
    }
    viewModel.setSearchServicePreset(service.presetEnum())
}

@Composable
private fun SettingsSubPage(
    title: String,
    onBack: () -> Unit,
    action: (@Composable () -> Unit)? = null,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit
) {
    LiquidGlassScene {
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 18.dp, top = 88.dp, end = 18.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content
            )
            SettingsTopOverlay(
                title = title,
                onBack = onBack,
                action = action
            )
        }
    }
}

@Composable
private fun SearchCredentialDialogs(
    showTavilyDialog: Boolean,
    showBraveDialog: Boolean,
    showSearxngDialog: Boolean,
    draftTavilyApiKey: String,
    onDraftTavilyApiKeyChange: (String) -> Unit,
    draftBraveApiKey: String,
    onDraftBraveApiKeyChange: (String) -> Unit,
    draftSearxngUrl: String,
    onDraftSearxngUrlChange: (String) -> Unit,
    draftSearxngUsername: String,
    onDraftSearxngUsernameChange: (String) -> Unit,
    draftSearxngPassword: String,
    onDraftSearxngPasswordChange: (String) -> Unit,
    onDismissTavily: () -> Unit,
    onDismissBrave: () -> Unit,
    onDismissSearxng: () -> Unit,
    onSaveTavily: () -> Unit,
    onSaveBrave: () -> Unit,
    onSaveSearxng: () -> Unit
) {
    if (showTavilyDialog) {
        AlertDialog(
            onDismissRequest = onDismissTavily,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Tavily 搜索") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("用于 Tavily 搜索服务。留空时 Tavily 不可用；聊天只会使用当前选中的搜索服务。")
                    OutlinedTextField(
                        value = draftTavilyApiKey,
                        onValueChange = onDraftTavilyApiKeyChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("API Key") },
                        colors = neutralTextFieldColors()
                    )
                }
            },
            confirmButton = { NeutralTextButton(onClick = onSaveTavily) { Text("保存") } },
            dismissButton = { NeutralTextButton(onClick = onDismissTavily) { Text("取消") } }
        )
    }
    if (showBraveDialog) {
        AlertDialog(
            onDismissRequest = onDismissBrave,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Brave Search") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("需要 Brave Search API Key。留空时 Brave 不可用；聊天只会使用当前选中的搜索服务。")
                    OutlinedTextField(
                        value = draftBraveApiKey,
                        onValueChange = onDraftBraveApiKeyChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("API Key") },
                        colors = neutralTextFieldColors()
                    )
                }
            },
            confirmButton = { NeutralTextButton(onClick = onSaveBrave) { Text("保存") } },
            dismissButton = { NeutralTextButton(onClick = onDismissBrave) { Text("取消") } }
        )
    }
    if (showSearxngDialog) {
        AlertDialog(
            onDismissRequest = onDismissSearxng,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("SearXNG") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("填写自己的 SearXNG 实例地址。用户名和密码可选。")
                    OutlinedTextField(
                        value = draftSearxngUrl,
                        onValueChange = onDraftSearxngUrlChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("实例地址") },
                        placeholder = { Text("https://searx.example.com") },
                        colors = neutralTextFieldColors()
                    )
                    OutlinedTextField(
                        value = draftSearxngUsername,
                        onValueChange = onDraftSearxngUsernameChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("用户名（可选）") },
                        colors = neutralTextFieldColors()
                    )
                    OutlinedTextField(
                        value = draftSearxngPassword,
                        onValueChange = onDraftSearxngPasswordChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("密码（可选）") },
                        colors = neutralTextFieldColors()
                    )
                }
            },
            confirmButton = { NeutralTextButton(onClick = onSaveSearxng) { Text("保存") } },
            dismissButton = { NeutralTextButton(onClick = onDismissSearxng) { Text("取消") } }
        )
    }
}

@Composable
private fun SettingsTopOverlay(
    title: String?,
    onBack: () -> Unit,
    action: (@Composable () -> Unit)? = null
) {
    val topFade = listOf(
        MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
        MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
        MaterialTheme.colorScheme.background.copy(alpha = 0.34f),
        MaterialTheme.colorScheme.background.copy(alpha = 0f)
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp)
            .background(Brush.verticalGradient(topFade))
            .statusBarsPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        FloatingIconButton(
            icon = HugeIcons.ArrowLeft01,
            contentDescription = "返回",
            onClick = onBack,
            modifier = Modifier.align(Alignment.CenterStart)
        )
        if (!title.isNullOrBlank()) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.94f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (action != null) {
            Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                action()
            }
        }
    }
}

@Composable
private fun neutralTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
    disabledContainerColor = MaterialTheme.colorScheme.surface,
    focusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.24f),
    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f),
    focusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    cursorColor = MaterialTheme.colorScheme.onSurface
)

/** ChatGPT 风格:浅灰填充、圆角、无边框的输入框 */
@Composable
private fun FilledTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 8
) {
    val fillColor = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    }
    androidx.compose.material3.TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)),
        placeholder = { Text(placeholder, color = MaterialTheme.colorScheme.onSurfaceVariant) },
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        shape = RoundedCornerShape(16.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = fillColor,
            unfocusedContainerColor = fillColor,
            disabledContainerColor = fillColor,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            cursorColor = MaterialTheme.colorScheme.onSurface,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
        )
    )
}

@Composable
private fun NeutralTextButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
            contentColor = MaterialTheme.colorScheme.onSurface,
            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.36f)
        ),
        content = content
    )
}

@Composable
private fun FloatingIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    LiquidCircleButtonContainer(
        modifier = modifier.softGlow(CircleShape, elevation = 5.dp, glowAlpha = 0.035f),
        size = 36.dp,
        enabled = enabled,
        onClick = onClick
    ) {
        Icon(icon, contentDescription, modifier = Modifier.size(19.dp), tint = tint)
    }
}

@Composable
private fun CheckConfirmButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (enabled) {
        MaterialTheme.colorScheme.surface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.34f)
    }
    LiquidCircleButtonContainer(
        modifier = modifier,
        size = 36.dp,
        accentColor = if (enabled) MaterialTheme.colorScheme.onSurface else Color.Transparent,
        enabled = enabled,
        onClick = onClick
    ) {
        Icon(HugeIcons.Tick01, "保存", modifier = Modifier.size(19.dp), tint = tint)
    }
}

@Composable
private fun ProfileCard(
    name: String,
    avatarUri: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(name = name, avatarUri = avatarUri, size = 58.dp)
            Spacer(Modifier.width(15.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    name.ifBlank { "设置你的称呼" },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    if (name.isBlank()) "让模型知道怎么称呼你" else "本地资料，仅用于对话称呼",
                    modifier = Modifier.padding(top = 2.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun UserAvatar(
    name: String,
    avatarUri: String,
    size: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center
    ) {
        if (avatarUri.isNotBlank()) {
            AsyncImage(
                model = avatarUri,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Text(
                name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "你",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(
            title,
            modifier = Modifier.padding(start = 4.dp, bottom = 1.dp),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.86f),
            fontWeight = FontWeight.Normal
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: () -> Unit
) {
    RowSurface(onClick = onClick) {
        SettingsIcon(icon)
        Column(Modifier.weight(1f).padding(start = 17.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    modifier = Modifier.padding(top = 3.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    RowSurface(onClick = { onCheckedChange(!checked) }) {
        SettingsIcon(icon)
        Column(Modifier.weight(1f).padding(start = 17.dp, end = 10.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    modifier = Modifier.padding(top = 3.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        JemmySwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ReasoningEffortRow(
    selected: ReasoningEffort,
    onCheckedChange: (Boolean) -> Unit
) {
    val checked = selected == ReasoningEffort.HIGH
    RowSurface(onClick = { onCheckedChange(!checked) }) {
        SettingsIcon(HugeIcons.Idea01)
        Column(Modifier.weight(1f).padding(start = 17.dp)) {
            Text(
                "深度思考",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                if (checked) "开启真实 reasoning / thinking 参数" else "普通快速回答",
                modifier = Modifier.padding(top = 3.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        JemmySwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AppearanceModeRow(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    RowSurface(onClick = { expanded = true }) {
        SettingsIcon(HugeIcons.PaintBrush02)
        Column(Modifier.weight(1f).padding(start = 17.dp)) {
            Text(
                "外观",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                selected.label(),
                modifier = Modifier.padding(top = 3.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(selected.label(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Icon(HugeIcons.ArrowDown01, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp)
            ) {
                listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK).forEach { mode ->
                    DropdownMenuItem(
                        text = { Text(mode.label(), color = MaterialTheme.colorScheme.onSurface) },
                        onClick = {
                            onSelect(mode)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun AccentChoiceRow(
    selected: ThemePalette,
    onSelect: (ThemePalette) -> Unit
) {
    RowSurface(onClick = {}) {
        SettingsIcon(HugeIcons.PaintBrush02)
        Column(Modifier.weight(1f).padding(start = 17.dp)) {
            Text(
                "强调色",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                "自动生成背景、分隔和按钮颜色",
                modifier = Modifier.padding(top = 3.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AccentOption("自动", Color(0xFF9AA0A6), selected == ThemePalette.MATERIAL) {
                    onSelect(ThemePalette.MATERIAL)
                }
                listOf(
                    ThemePalette.NEUTRAL to Color(0xFF111111),
                    ThemePalette.BLUE to Color(0xFF2563EB),
                    ThemePalette.GREEN to Color(0xFF147A4B),
                    ThemePalette.ORANGE to Color(0xFFC45F1B),
                    ThemePalette.RED to Color(0xFFC92A2A)
                ).forEach { (palette, color) ->
                    AccentDot(color, selected == palette) { onSelect(palette) }
                }
            }
        }
    }
}

@Composable
private fun ChatFontRow(
    selected: ChatFontPreset,
    onSelect: (ChatFontPreset) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    RowSurface(onClick = { expanded = true }) {
        SettingsIcon(HugeIcons.Text)
        Column(Modifier.weight(1f).padding(start = 17.dp)) {
            Text(
                "聊天字体",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                selected.label(),
                modifier = Modifier.padding(top = 3.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(selected.label(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Icon(HugeIcons.ArrowDown01, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp)
            ) {
                listOf(ChatFontPreset.SANS, ChatFontPreset.SERIF, ChatFontPreset.MONO, ChatFontPreset.ROUNDED).forEach { preset ->
                    DropdownMenuItem(
                        text = { Text(preset.label(), color = MaterialTheme.colorScheme.onSurface) },
                        onClick = {
                            onSelect(preset)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomChatFontRow(
    uri: String,
    onPick: () -> Unit,
    onClear: () -> Unit
) {
    RowSurface(onClick = onPick) {
        SettingsIcon(HugeIcons.Text)
        Column(Modifier.weight(1f).padding(start = 17.dp, end = 10.dp)) {
            Text(
                "自定义聊天字体",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                if (uri.isBlank()) "使用上方字体预设" else Uri.decode(uri.substringAfterLast('/')).takeLast(42),
                modifier = Modifier.padding(top = 3.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (uri.isNotBlank()) {
            TextButton(onClick = onClear) {
                Text("清除")
            }
        }
    }
}

@Composable
private fun SearchServiceRow(
    selected: SearchServicePreset,
    onSelect: (SearchServicePreset) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    RowSurface(onClick = { expanded = true }) {
        SettingsIcon(HugeIcons.LanguageCircle)
        Column(Modifier.weight(1f).padding(start = 17.dp)) {
            Text(
                "搜索服务",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                selected.label(),
                modifier = Modifier.padding(top = 3.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(selected.label(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Icon(HugeIcons.ArrowDown01, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp)
            ) {
                SearchServicePreset.entries.forEach { preset ->
                    DropdownMenuItem(
                        text = { Text(preset.label(), color = MaterialTheme.colorScheme.onSurface) },
                        onClick = {
                            onSelect(preset)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchServiceConfigRows(
    selected: SearchServicePreset,
    tavilyConfigured: Boolean,
    braveConfigured: Boolean,
    searxngUrl: String,
    onOpenTavily: () -> Unit,
    onOpenBrave: () -> Unit,
    onOpenSearxng: () -> Unit
) {
    when (selected) {
        SearchServicePreset.TAVILY -> SettingsRow(
            HugeIcons.LanguageCircle,
            "Tavily 配置",
            if (tavilyConfigured) "已配置 API Key" else "未配置 API Key，Tavily 不可用",
            onOpenTavily
        )
        SearchServicePreset.BRAVE -> SettingsRow(
            HugeIcons.LanguageCircle,
            "Brave 配置",
            if (braveConfigured) "已配置 API Key" else "未配置 API Key，Brave 不可用",
            onOpenBrave
        )
        SearchServicePreset.SEARXNG -> SettingsRow(
            HugeIcons.LanguageCircle,
            "SearXNG 配置",
            if (searxngUrl.isBlank()) "未配置实例地址，将回退到无 Key 搜索" else searxngUrl,
            onOpenSearxng
        )
        SearchServicePreset.BING -> SettingsRow(
            HugeIcons.LanguageCircle,
            "Bing 本地搜索",
            "不需要 API Key，使用公开网页结果",
            onClick = {}
        )
        SearchServicePreset.DUCKDUCKGO -> SettingsRow(
            HugeIcons.LanguageCircle,
            "DuckDuckGo 本地搜索",
            "不需要 API Key，使用 HTML/Lite 结果",
            onClick = {}
        )
        SearchServicePreset.JINA -> SettingsRow(
            HugeIcons.LanguageCircle,
            "Jina Search",
            "不需要 API Key，适合作为搜索和网页读取兜底",
            onClick = {}
        )
    }
}

@Composable
private fun SearchResultSizeRow(
    count: Int,
    onChange: (Int) -> Unit
) {
    RowSurface(onClick = {}) {
        SettingsIcon(HugeIcons.LanguageCircle)
        Column(Modifier.weight(1f).padding(start = 17.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "搜索结果数量",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text("$count", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Slider(
                value = count.toFloat(),
                onValueChange = { onChange(it.toInt()) },
                valueRange = 3f..10f,
                steps = 6,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun ChatFontSizeRow(
    percent: Int,
    onChange: (Int) -> Unit
) {
    RowSurface(onClick = {}) {
        SettingsIcon(HugeIcons.Text)
        Column(Modifier.weight(1f).padding(start = 17.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "聊天字体大小",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text("$percent%", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Slider(
                value = percent.toFloat(),
                onValueChange = { onChange(it.toInt()) },
                valueRange = 80f..130f,
                steps = 9,
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(
                "影响对话正文、思考内容和代码块字号。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AccentOption(
    label: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(10.dp).background(color, CircleShape))
            Spacer(Modifier.width(6.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun AccentDot(
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.size(31.dp).clickable(onClick = onClick),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.size(18.dp).background(color, CircleShape))
        }
    }
}

@Composable
private fun RowSurface(
    onClick: () -> Unit,
    content: @Composable RowScope.() -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

@Composable
private fun SettingsDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.82f))
    )
}

@Composable
private fun SettingsIcon(icon: ImageVector) {
    Icon(
        icon,
        contentDescription = null,
        modifier = Modifier.size(21.dp),
        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.80f)
    )
}

private fun ThemeMode.label(): String = when (this) {
    ThemeMode.SYSTEM -> "跟随系统"
    ThemeMode.LIGHT -> "浅色"
    ThemeMode.DARK -> "深色"
}

private fun ThemePalette.label(): String = when (this) {
    ThemePalette.MATERIAL -> "Material 自动取色"
    ThemePalette.NEUTRAL -> "中性"
    ThemePalette.BLUE -> "蓝色"
    ThemePalette.GREEN -> "绿色"
    ThemePalette.ORANGE -> "橙色"
    ThemePalette.RED -> "红色"
}

private fun ChatFontPreset.label(): String = when (this) {
    ChatFontPreset.SANS -> "系统"
    ChatFontPreset.SERIF -> "衬线"
    ChatFontPreset.MONO -> "等宽"
    ChatFontPreset.ROUNDED -> "圆润"
}

private fun ReasoningEffort.label(): String = when (this) {
    ReasoningEffort.OFF -> "关闭"
    ReasoningEffort.AUTO -> "自动"
    ReasoningEffort.LOW -> "轻量"
    ReasoningEffort.MEDIUM -> "中等"
    ReasoningEffort.HIGH -> "深度"
    ReasoningEffort.XHIGH -> "最强"
}

private fun SearchServicePreset.label(): String = when (this) {
    SearchServicePreset.BING -> "Bing"
    SearchServicePreset.DUCKDUCKGO -> "DuckDuckGo"
    SearchServicePreset.JINA -> "Jina"
    SearchServicePreset.TAVILY -> "Tavily"
    SearchServicePreset.BRAVE -> "Brave"
    SearchServicePreset.SEARXNG -> "SearXNG"
}
