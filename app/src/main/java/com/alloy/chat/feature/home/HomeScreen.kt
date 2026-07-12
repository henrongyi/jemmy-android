package com.alloy.chat.feature.home

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alloy.chat.core.brand.BrandIcon
import com.alloy.chat.core.brand.ModelBrand
import com.alloy.chat.core.brand.ModelBrandRegistry
import com.alloy.chat.core.datastore.ReasoningEffort
import com.alloy.chat.ui.components.DraftAttachmentStrip
import com.alloy.chat.ui.components.JemmySwitch
import com.alloy.chat.ui.liquid.LiquidCircleButtonContainer
import com.alloy.chat.ui.liquid.LiquidGlassScene
import com.alloy.chat.ui.liquid.LiquidPill
import com.alloy.chat.ui.liquid.softGlow
import com.alloy.chat.util.cacheAttachmentForChat
import java.io.File
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onMenuClick: () -> Unit,
    onSendMessage: (String, String?, String?, List<String>, Boolean) -> Unit,
    onModelSelect: (String, String) -> Unit,
    onOpenConversation: (Long) -> Unit,
    onOpenProviders: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var inputText by remember { mutableStateOf("") }
    var showModelPicker by remember { mutableStateOf(false) }
    var attachmentMenuExpanded by remember { mutableStateOf(false) }
    var draftAttachments by remember { mutableStateOf<List<String>>(emptyList()) }
    var cameraOutputUri by remember { mutableStateOf<Uri?>(null) }
    var incognitoMode by rememberSaveable { mutableStateOf(false) }
    val keyboardController = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0

    val curModel = state.selectedModel ?: state.quickModels.firstOrNull()
    val curBrand = curModel?.let { ModelBrandRegistry.resolve(it.modelId, provider = it.provider) }
        ?: ModelBrandRegistry.resolve("gpt", provider = "openai")
    val emptyStateOffset by animateDpAsState(
        targetValue = if (imeVisible) (-72).dp else 14.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "homeEmptyOffset"
    )
    // 一层淡淡的光晕(学 ChatGPT),聚焦时略微抬升
    val inputShadow by animateDpAsState(
        targetValue = if (imeVisible) 14.dp else 9.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.85f),
        label = "homeInputShadow"
    )

    fun sendCurrent() {
        if (inputText.isBlank() && draftAttachments.isEmpty()) return
        if (curModel?.provider.isNullOrBlank() || curModel?.modelId.isNullOrBlank()) {
            Toast.makeText(context, "请先添加供应商并选择模型", Toast.LENGTH_SHORT).show()
            onOpenProviders()
            return
        }
        onSendMessage(inputText, curModel?.provider, curModel?.modelId, draftAttachments, incognitoMode)
        inputText = ""
        draftAttachments = emptyList()
        attachmentMenuExpanded = false
        keyboardController?.hide()
    }

    fun appendAttachments(uris: List<Uri>) {
        val cached = uris.mapNotNull { uri ->
            runCatching { context.cacheAttachmentForChat(uri) }
                .onFailure { error ->
                    Toast.makeText(context, "附件读取失败：${error.message ?: "无法打开文件"}", Toast.LENGTH_SHORT).show()
                }
                .getOrNull()
        }
        if (cached.isNotEmpty()) {
            draftAttachments = (draftAttachments + cached).distinct()
        }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        appendAttachments(uris)
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        appendAttachments(uris)
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val uri = cameraOutputUri
        if (success && uri != null) appendAttachments(listOf(uri))
    }
    fun launchCameraCapture() {
        runCatching {
            val uri = context.createHomeCameraImageUri()
            cameraOutputUri = uri
            cameraLauncher.launch(uri)
        }.onFailure { error ->
            Toast.makeText(context, "无法打开相机：${error.message ?: "请检查系统相机权限"}", Toast.LENGTH_SHORT).show()
        }
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchCameraCapture() else Toast.makeText(context, "需要相机权限才能拍照", Toast.LENGTH_SHORT).show()
    }

    LiquidGlassScene(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                LiquidCircleButtonContainer(
                    size = 38.dp,
                    onClick = onMenuClick
                ) {
                    Icon(HugeIcons.Menu03, "菜单", modifier = Modifier.size(21.dp), tint = MaterialTheme.colorScheme.onSurface)
                }
                Spacer(Modifier.weight(1f))
                HomeIncognitoToggleButton(
                    incognito = incognitoMode,
                    onClick = { incognitoMode = !incognitoMode }
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.offset(y = emptyStateOffset),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HomeIncognitoIdentity(
                        brand = curBrand,
                        incognito = incognitoMode,
                        greeting = "${state.greeting}，${state.userName.ifBlank { "Henry" }}",
                        onModelClick = {
                            if (state.quickModels.isEmpty()) onOpenProviders() else showModelPicker = true
                        }
                    )
                }
            }

            Box(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            if (incognitoMode) {
                                val strokeWidth = 1.4.dp.toPx()
                                drawRoundRect(
                                    color = Color(0xFF9D9D9D).copy(alpha = 0.46f),
                                    style = Stroke(
                                        width = strokeWidth,
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12.dp.toPx(), 8.dp.toPx()), 0f)
                                    ),
                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(30.dp.toPx(), 30.dp.toPx())
                                )
                            }
                        }
                        .animateContentSize(tween(220, easing = FastOutSlowInEasing))
                        .softGlow(RoundedCornerShape(30.dp), elevation = inputShadow, glowAlpha = 0.04f),
                    shape = RoundedCornerShape(30.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                ) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 7.dp)) {
                        DraftAttachmentStrip(
                            attachments = draftAttachments,
                            onRemove = { uri -> draftAttachments = draftAttachments - uri },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            thumbnailSize = 68.dp
                        )
                        TextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                AnimatedContent(
                                    targetState = incognitoMode,
                                    transitionSpec = {
                                        fadeIn(tween(180, easing = FastOutSlowInEasing)) togetherWith
                                            fadeOut(tween(140, easing = FastOutSlowInEasing))
                                    },
                                    label = "homeInputPlaceholder"
                                ) { hidden ->
                                    Text(if (hidden) "当前处于无痕对话" else "随便问点什么")
                                }
                            },
                            maxLines = 4,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                disabledContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            )
                        )
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            LiquidCircleButtonContainer(
                                size = 38.dp,
                                flat = true,
                                onClick = { attachmentMenuExpanded = true }
                            ) {
                                Icon(
                                    HugeIcons.Add01,
                                    "添加附件",
                                    modifier = Modifier.size(24.dp),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            LiquidCircleButtonContainer(
                                size = 38.dp,
                                flat = true,
                                onClick = {
                                    if (state.quickModels.isEmpty()) onOpenProviders() else showModelPicker = true
                                }
                            ) {
                                BrandIcon(curBrand, size = 25.dp)
                            }
                            Spacer(Modifier.width(6.dp))
                            HomeReasoningButton(
                                effort = state.reasoningEffort,
                                onClick = {
                                    val next = if (state.reasoningEffort == ReasoningEffort.HIGH) ReasoningEffort.OFF else ReasoningEffort.HIGH
                                    viewModel.setReasoningEffort(next)
                                }
                            )
                            Spacer(Modifier.weight(1f))
                            val canSend = inputText.isNotBlank() || draftAttachments.isNotEmpty()
                            LiquidCircleButtonContainer(
                                size = 42.dp,
                                enabled = canSend,
                                accentColor = if (canSend) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                                onClick = { sendCurrent() }
                            ) {
                                Icon(
                                    HugeIcons.ArrowUp02,
                                    "发送",
                                    modifier = Modifier.size(19.dp),
                                    tint = if (canSend) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.34f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (attachmentMenuExpanded) {
        HomeAddToChatSheet(
            webSearchEnabled = state.networkEnabled,
            onDismiss = { attachmentMenuExpanded = false },
            onToggleWebSearch = { viewModel.toggleNetworkEnabled() },
            onFile = {
                attachmentMenuExpanded = false
                filePicker.launch(arrayOf("*/*"))
            },
            onCamera = {
                attachmentMenuExpanded = false
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                    launchCameraCapture()
                } else {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onImage = {
                attachmentMenuExpanded = false
                imagePicker.launch("image/*")
            }
        )
    }

    if (showModelPicker) {
        HomeModelPickerSheet(
            models = state.quickModels.filter { it.provider.isNotBlank() },
            selected = state.selectedModel,
            onDismissRequest = { showModelPicker = false },
            onSelect = { model ->
                viewModel.selectModel(model.provider, model.modelId)
                onModelSelect(model.provider, model.modelId)
                showModelPicker = false
            }
        )
    }

}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeModelPickerSheet(
    models: List<QuickModelOption>,
    selected: QuickModelOption?,
    onDismissRequest: () -> Unit,
    onSelect: (QuickModelOption) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var providerFilter by remember { mutableStateOf<String?>(null) }
    val providers = remember(models) { models.map { it.provider to it.providerLabel }.distinctBy { it.first } }
    val filteredModels = models.filter { model ->
        val brand = ModelBrandRegistry.resolve(model.modelId, provider = model.provider)
        val modelName = cleanHomeModelName(model)
        val queryMatched = query.isBlank() ||
            modelName.contains(query, true) ||
            model.modelId.contains(query, true) ||
            model.provider.contains(query, true) ||
            model.providerLabel.contains(query, true) ||
            brand.displayName.contains(query, true)
        val providerMatched = providerFilter == null || model.provider == providerFilter
        queryMatched && providerMatched
    }
    val groupedModels = providers.mapNotNull { (provider, label) ->
        val providerModels = filteredModels.filter { it.provider == provider }
        if (providerModels.isEmpty()) null else label to providerModels
    }
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)) },
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 28.dp, end = 28.dp, bottom = 24.dp)
        ) {
            SheetHeader(title = "选择模型", onDismiss = onDismissRequest)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = {
                    Icon(HugeIcons.Search01, null, modifier = Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                placeholder = { Text("输入模型名称搜索") },
                singleLine = true,
                shape = RoundedCornerShape(24.dp)
            )
            Spacer(Modifier.height(14.dp))
            if (models.isEmpty()) {
                Text(
                    "暂无可用模型",
                    modifier = Modifier.padding(vertical = 24.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 330.dp, max = 560.dp)
                ) {
                    groupedModels.forEach { (providerLabel, providerModels) ->
                        item {
                            ProviderHeader(providerLabel)
                        }
                        items(providerModels) { model ->
                            val isSelected = selected?.provider == model.provider && selected.modelId == model.modelId
                            HomeModelOptionRow(
                                model = model,
                                selected = isSelected,
                                onClick = { onSelect(model) }
                            )
                        }
                    }
                }
            }
            if (providers.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        ProviderChip(
                            label = "全部",
                            selected = providerFilter == null,
                            onClick = { providerFilter = null }
                        )
                    }
                    items(providers) { (provider, label) ->
                        ProviderChip(
                            label = label,
                            selected = providerFilter == provider,
                            onClick = { providerFilter = provider }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeReasoningButton(
    effort: ReasoningEffort,
    onClick: () -> Unit
) {
    val active = effort == ReasoningEffort.HIGH
    Surface(
        modifier = Modifier
            .height(40.dp)
            .width(104.dp),
        shape = RoundedCornerShape(999.dp),
        color = if (active) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f)
        },
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(
            0.7.dp,
            if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.36f)
        ),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(40.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                HugeIcons.Idea01,
                null,
                modifier = Modifier.size(16.dp),
                tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "深度思考",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontStyle = FontStyle.Normal
                ),
                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeReasoningSheet(
    current: ReasoningEffort,
    onDismiss: () -> Unit,
    onSelect: (ReasoningEffort) -> Unit
) {
    val options = listOf(
        ReasoningEffort.AUTO,
        ReasoningEffort.LOW,
        ReasoningEffort.MEDIUM,
        ReasoningEffort.HIGH,
        ReasoningEffort.XHIGH
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text(
                "思考深度",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                "影响模型推理强度和联网补搜预算",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            options.forEach { effort ->
                val selected = current == effort
                val isMax = effort == ReasoningEffort.XHIGH
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(effort) },
                    shape = RoundedCornerShape(18.dp),
                    color = when {
                        isMax && selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)
                        selected -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f)
                    },
                    border = BorderStroke(
                        0.7.dp,
                        when {
                            isMax && selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.34f)
                            selected -> MaterialTheme.colorScheme.outline.copy(alpha = 0.24f)
                            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            HugeIcons.Idea01,
                            null,
                            modifier = Modifier.size(20.dp),
                            tint = if (isMax) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            homeReasoningLabel(effort),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontStyle = if (isMax) FontStyle.Italic else FontStyle.Normal
                            ),
                            color = if (isMax) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                        if (selected) {
                            Icon(HugeIcons.Tick01, null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

private fun homeReasoningLabel(effort: ReasoningEffort): String = when (effort) {
    ReasoningEffort.OFF -> "off"
    ReasoningEffort.AUTO -> "auto"
    ReasoningEffort.LOW -> "low"
    ReasoningEffort.MEDIUM -> "medium"
    ReasoningEffort.HIGH -> "high"
    ReasoningEffort.XHIGH -> "max"
}

@Composable
private fun HomeModelOptionRow(
    model: QuickModelOption,
    selected: Boolean,
    onClick: () -> Unit
) {
    val brand = ModelBrandRegistry.resolve(model.modelId, provider = model.provider)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BrandIcon(brand = brand, size = 32.dp)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                cleanHomeModelName(model),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                model.providerLabel,
                modifier = Modifier.padding(top = 2.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.82f) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (selected) {
            Icon(HugeIcons.Tick01, null, modifier = Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun ProviderHeader(label: String) {
    Text(
        label,
        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun ProviderChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f))
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun cleanHomeModelName(model: QuickModelOption): String {
    val raw = model.displayName.ifBlank { model.modelId }.trim()
    val brand = ModelBrandRegistry.resolve(model.modelId, provider = model.provider)
    return stripProviderPrefix(raw, model.provider, brand.displayName).ifBlank { model.modelId }
}

private fun stripProviderPrefix(raw: String, provider: String, brandName: String): String {
    val prefixes = listOf(provider, brandName).filter { it.isNotBlank() }.distinct()
    for (prefix in prefixes) {
        val patterns = listOf("$prefix · ", "$prefix - ", "$prefix: ", "$prefix / ")
        for (pattern in patterns) {
            if (raw.startsWith(pattern, ignoreCase = true)) return raw.drop(pattern.length).trim()
        }
    }
    return raw
}

@Composable
private fun HomeIncognitoToggleButton(
    incognito: Boolean,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (incognito) 1.04f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.78f),
        label = "homeIncognitoTopScale"
    )
    LiquidCircleButtonContainer(
        modifier = Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        size = 38.dp,
        onClick = onClick
    ) {
        AnimatedContent(
            targetState = incognito,
            transitionSpec = {
                fadeIn(tween(170, easing = FastOutSlowInEasing)) togetherWith
                    fadeOut(tween(130, easing = FastOutSlowInEasing))
            },
            label = "homeIncognitoTopIcon"
        ) { hidden ->
            Icon(
                imageVector = if (hidden) HugeIcons.Cancel01 else HugeIcons.Incognito,
                contentDescription = if (hidden) "退出无痕对话" else "进入无痕对话",
                modifier = Modifier.size(if (hidden) 23.dp else 21.dp),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun HomeIncognitoIdentity(
    brand: ModelBrand,
    incognito: Boolean,
    greeting: String,
    onModelClick: () -> Unit
) {
    AnimatedContent(
        targetState = incognito,
        transitionSpec = {
            val direction = if (targetState) 1 else -1
            (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                slideInVertically(tween(220, easing = FastOutSlowInEasing)) { direction * it / 10 }) togetherWith
                (fadeOut(tween(160, easing = FastOutSlowInEasing)) +
                    slideOutVertically(tween(160, easing = FastOutSlowInEasing)) { -direction * it / 10 }) using SizeTransform(clip = false)
        },
        label = "homeIncognitoCenter"
    ) { hidden ->
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                modifier = Modifier
                    .size(86.dp)
                    .clip(CircleShape)
                    .then(if (hidden) Modifier else Modifier.clickable(onClick = onModelClick)),
                shape = CircleShape,
                color = Color.Transparent,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                if (hidden) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            HugeIcons.Incognito,
                            contentDescription = "无痕对话",
                            modifier = Modifier.size(58.dp),
                            tint = Color.Black
                        )
                    }
                } else {
                    Box(contentAlignment = Alignment.Center) {
                        BrandIcon(brand, size = 86.dp)
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = if (hidden) "无痕对话" else greeting,
                modifier = Modifier.fillMaxWidth(0.86f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f)
            )
            if (hidden) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "对话不会保存，也不会出现在历史记录里",
                    modifier = Modifier.fillMaxWidth(0.82f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.46f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeAddToChatSheet(
    webSearchEnabled: Boolean,
    onDismiss: () -> Unit,
    onToggleWebSearch: () -> Unit,
    onFile: () -> Unit,
    onCamera: () -> Unit,
    onImage: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)) },
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 28.dp, end = 28.dp, bottom = 28.dp)
        ) {
            SheetHeader(title = "添加到聊天", onDismiss = onDismiss)
            Spacer(Modifier.height(26.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AddToChatTile(HugeIcons.Camera01, "相机", onCamera, Modifier.weight(1f))
                AddToChatTile(HugeIcons.Image02, "图片", onImage, Modifier.weight(1f))
                AddToChatTile(HugeIcons.File02, "文件", onFile, Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            AddToChatSwitchRow(
                icon = HugeIcons.LanguageCircle,
                title = "联网搜索",
                checked = webSearchEnabled,
                onClick = onToggleWebSearch
            )
        }
    }
}

@Composable
private fun SheetHeader(
    title: String,
    onDismiss: () -> Unit
) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Icon(
            HugeIcons.Cancel01,
            contentDescription = "关闭",
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(31.dp)
                .clickable(onClick = onDismiss),
            tint = MaterialTheme.colorScheme.onSurface
        )
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun AddToChatTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(124.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.46f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), RoundedCornerShape(999.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, modifier = Modifier.size(26.dp), tint = MaterialTheme.colorScheme.onSurface)
            }
            Spacer(Modifier.height(11.dp))
            Text(label, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun AddToChatSwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    checked: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.46f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), RoundedCornerShape(999.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, modifier = Modifier.size(26.dp), tint = MaterialTheme.colorScheme.onSurface)
            }
            Spacer(Modifier.width(16.dp))
            Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
            JemmySwitch(checked = checked, onCheckedChange = { onClick() })
        }
    }
}

private fun Context.createHomeCameraImageUri(): Uri {
    val dir = File(cacheDir, "camera").also { it.mkdirs() }
    val file = File(dir, "jemmy_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
}
