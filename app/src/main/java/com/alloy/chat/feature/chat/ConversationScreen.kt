package com.alloy.chat.feature.chat

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.alloy.chat.domain.model.Message
import com.alloy.chat.domain.model.MessageRole
import com.alloy.chat.R
import com.alloy.chat.core.brand.BrandIcon
import com.alloy.chat.core.brand.ModelBrandRegistry
import io.noties.markwon.Markwon
import kotlinx.coroutines.delay
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationScreen(
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenConversation: (Long) -> Unit,
    onNewConversation: () -> Unit,
    viewModel: ChatViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
    var showModelPicker by remember { mutableStateOf(false) }
    var inputText by remember { mutableStateOf("") }
    var previewImageUri by remember { mutableStateOf<String?>(null) }
    var showAttachmentPicker by remember { mutableStateOf(false) }
    var attachmentMenuExpanded by remember { mutableStateOf(false) }
    var cameraOutputUri by remember { mutableStateOf<Uri?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var modelSearchQuery by remember { mutableStateOf("") }
    var currentMatchPos by remember { mutableStateOf(0) }
    var inputFocused by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    val swipeThreshold = with(density) { 136.dp.toPx() }
    val emptyStateOffset by animateDpAsState(
        targetValue = if (imeVisible) (-72).dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "emptyStateOffset"
    )
    val currentBrand = ModelBrandRegistry.resolve(state.currentModel, provider = state.currentProvider)
    val accentColor = currentBrand.color
    val currentModelOption = state.availableModels.firstOrNull {
        it.provider == state.currentProvider && it.modelId == state.currentModel
    }
    val modelTitle = remember(state.currentModel, currentModelOption?.displayName) {
        (currentModelOption?.displayName?.substringAfter("·")?.trim()
            ?: state.currentModel.substringAfterLast("/").ifBlank { "选择模型" })
            .take(18)
    }
    val matchedMessageIndexes = remember(state.messages, searchQuery) {
        if (searchQuery.isBlank()) emptyList()
        else state.messages.mapIndexedNotNull { idx, msg ->
            if (msg.content.contains(searchQuery, true) || msg.reasoning.contains(searchQuery, true)) idx else null
        }
    }

    // 自动消费 pendingInput
    LaunchedEffect(state.pendingInput) {
        val pending = viewModel.consumePendingInput()
        if (!pending.isNullOrBlank()) {
            inputText = pending
            // 不自动发送，让用户看到预填充的文字，可以编辑后再发送
        }
    }

    val lastMessage = state.messages.lastOrNull()
    LaunchedEffect(state.messages.size, lastMessage?.id, state.isStreaming) {
        if (state.messages.isNotEmpty()) {
            if (state.isStreaming) {
                listState.scrollToItem(state.messages.size - 1)
            } else {
                delay(40)
                listState.animateScrollToItem(state.messages.size - 1)
            }
        }
    }
    LaunchedEffect(searchQuery, currentMatchPos, matchedMessageIndexes) {
        if (searching && matchedMessageIndexes.isNotEmpty()) {
            val idx = matchedMessageIndexes[currentMatchPos.coerceIn(0, matchedMessageIndexes.lastIndex)]
            listState.animateScrollToItem(idx)
        }
    }
    LaunchedEffect(searching) {
        if (searching) {
            searchFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        viewModel.setDraftAttachments((state.draftAttachments + uris.map { it.toString() }).distinct())
    }
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        viewModel.setDraftAttachments((state.draftAttachments + uris.map { it.toString() }).distinct())
    }
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = cameraOutputUri
        if (success && uri != null) {
            viewModel.setDraftAttachments((state.draftAttachments + uri.toString()).distinct())
        }
    }
    fun launchCameraCapture() {
        runCatching {
            val uri = context.createCameraImageUri()
            cameraOutputUri = uri
            cameraLauncher.launch(uri)
        }.onFailure { error ->
            Toast.makeText(
                context,
                "无法打开相机：${error.message ?: "请检查系统相机权限"}",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            Toast.makeText(context, "需要相机权限才能拍照", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                    actionIconContentColor = MaterialTheme.colorScheme.onBackground
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onOpenHistory,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Menu, "历史", modifier = Modifier.size(24.dp))
                    }
                },
                title = {
                    if (searching) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = {
                                    searchQuery = it
                                    currentMatchPos = 0
                                },
                                placeholder = { Text("搜索对话") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(searchFocusRequester)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (matchedMessageIndexes.isEmpty()) "0" else "${currentMatchPos + 1}/${matchedMessageIndexes.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "提问",
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Spacer(Modifier.height(6.dp))
                                Box(
                                    Modifier
                                        .width(28.dp)
                                        .height(4.dp)
                                        .background(
                                            MaterialTheme.colorScheme.onBackground.copy(alpha = 0.28f),
                                            RoundedCornerShape(99.dp)
                                        )
                                )
                            }
                        }
                    }
                },
                actions = {
                    if (searching) {
                        IconButton(
                            onClick = {
                                if (matchedMessageIndexes.isNotEmpty()) {
                                    currentMatchPos = if (currentMatchPos == 0) matchedMessageIndexes.lastIndex else currentMatchPos - 1
                                }
                            },
                            enabled = matchedMessageIndexes.isNotEmpty(),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.KeyboardArrowUp, "上一个", modifier = Modifier.size(24.dp))
                        }
                        IconButton(
                            onClick = {
                                if (matchedMessageIndexes.isNotEmpty()) {
                                    currentMatchPos = (currentMatchPos + 1) % matchedMessageIndexes.size
                                }
                            },
                            enabled = matchedMessageIndexes.isNotEmpty(),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.KeyboardArrowDown, "下一个", modifier = Modifier.size(24.dp))
                        }
                        IconButton(
                            onClick = {
                                searching = false
                                searchQuery = ""
                                currentMatchPos = 0
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Close, "退出搜索", modifier = Modifier.size(24.dp))
                        }
                    } else {
                        IconButton(
                            onClick = { viewModel.toggleReasoningEnabled() },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                if (state.showReasoning) "关闭思考显示" else "开启思考显示",
                                modifier = Modifier.size(23.dp),
                                tint = if (state.showReasoning) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { searching = true },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Search, "搜索对话", modifier = Modifier.size(24.dp))
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .pointerInput(state.isStreaming) {
                    var dragTotal = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dragTotal = 0f },
                        onDragCancel = { dragTotal = 0f },
                        onDragEnd = {
                            if (dragTotal > swipeThreshold && !state.isStreaming) {
                                onOpenHistory()
                            }
                            dragTotal = 0f
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            dragTotal += dragAmount
                        }
                    )
                }
        ) {
            if (searching) {
                Text(
                    text = if (searchQuery.isBlank()) "输入关键词搜索"
                    else if (matchedMessageIndexes.isEmpty()) "没有匹配结果"
                    else "匹配 ${matchedMessageIndexes.size} 条（${currentMatchPos + 1}/${matchedMessageIndexes.size}）",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = if (state.networkEnabled) "联网已开启" else "联网已关闭",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            val errorText = state.error
            AnimatedVisibility(
                visible = errorText != null,
                enter = expandVertically(animationSpec = tween(260, easing = FastOutSlowInEasing)),
                exit = shrinkVertically(animationSpec = tween(200, easing = FastOutSlowInEasing))
            ) {
                errorText?.let { error ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { viewModel.clearError() }
                ) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(error, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
                        IconButton(onClick = { viewModel.clearError() }, modifier = Modifier.size(20.dp)) {
                            Icon(Icons.Default.Close, "关闭", modifier = Modifier.size(14.dp))
                        }
                    }
                }
                }
            }

            if (
                state.pendingWorkspaceWrites.isNotEmpty() ||
                state.pendingWorkspaceDeletes.isNotEmpty() ||
                state.pendingWorkspaceDownloads.isNotEmpty() ||
                state.pendingSkillInstalls.isNotEmpty()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(18.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Text(
                            text = state.workspaceWriteNotice.ifBlank { "检测到需要确认的动作。" },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (state.pendingWorkspaceWrites.isNotEmpty()) {
                                Text("写入/修改", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            state.pendingWorkspaceWrites.forEach { preview ->
                                Text(
                                    text = "• ${preview.path}  ${preview.preview}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (state.pendingWorkspaceDeletes.isNotEmpty()) {
                                Text("删除", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                            }
                            state.pendingWorkspaceDeletes.forEach { preview ->
                                Text(
                                    text = "• ${preview.path}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (state.pendingWorkspaceDownloads.isNotEmpty()) {
                                Text("下载", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            state.pendingWorkspaceDownloads.forEach { preview ->
                                Text(
                                    text = "• ${preview.path}  ${formatSizeLabel(preview.estimatedSizeBytes)}\n  ${preview.url}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (state.pendingSkillInstalls.isNotEmpty()) {
                                Text("安装 Skills", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            state.pendingSkillInstalls.forEach { preview ->
                                Text(
                                    text = "• ${preview.name}: ${preview.description}\n  ${preview.promptPreview}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { viewModel.cancelWorkspaceWrites() }) {
                                Text("取消")
                            }
                            Spacer(Modifier.width(8.dp))
                            FilledTonalButton(onClick = { viewModel.confirmPendingActions() }) {
                                Text("确认执行")
                            }
                        }
                    }
                }
            }

                Box(modifier = Modifier.weight(1f)) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                    if (state.messages.isEmpty()) {
                        item {
                            Spacer(Modifier.height(138.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .offset(y = emptyStateOffset),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                BrandIcon(brand = currentBrand, size = 96.dp)
                                Spacer(Modifier.height(26.dp))
                                Text(
                                    "随便问点什么",
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 24.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.54f)
                                )
                            }
                        }
                    }
                    items(state.messages) { msg ->
                        val hit = searchQuery.isNotBlank() &&
                            (msg.content.contains(searchQuery, ignoreCase = true) || msg.reasoning.contains(searchQuery, ignoreCase = true))
                        MessageBubble(
                            message = msg,
                            onImageClick = { previewImageUri = it },
                            highlighted = hit,
                            accentColor = accentColor,
                            showReasoning = state.showReasoning
                        )
                    }
                    item { Spacer(Modifier.height(58.dp)) }
                }
                NetworkFloatingButton(
                    enabled = state.networkEnabled,
                    onClick = { viewModel.toggleNetworkEnabled() },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 14.dp, bottom = 10.dp)
                )
            }

            Surface(color = MaterialTheme.colorScheme.background) {
                Column(
                    Modifier
                        .imePadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    if (state.messages.isEmpty()) {
                        Spacer(Modifier.height(2.dp))
                    }

                    // 附件预览
                    if (state.draftAttachments.isNotEmpty()) {
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(state.draftAttachments) { uriStr ->
                                Box {
                                    AttachmentThumbnail(
                                        uriStr = uriStr,
                                        size = 64.dp,
                                        onClick = { previewImageUri = uriStr }
                                    )
                                    IconButton(
                                        onClick = {
                                            viewModel.setDraftAttachments(state.draftAttachments - uriStr)
                                        },
                                        modifier = Modifier.size(20.dp).align(Alignment.TopEnd)
                                    ) {
                                        Icon(Icons.Default.Close, "移除", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = attachmentMenuExpanded,
                        enter = expandVertically(
                            expandFrom = Alignment.Bottom,
                            animationSpec = tween(220, easing = FastOutSlowInEasing)
                        ),
                        exit = shrinkVertically(
                            shrinkTowards = Alignment.Bottom,
                            animationSpec = tween(180, easing = FastOutSlowInEasing)
                        )
                    ) {
                        AttachmentQuickBar(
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
                            },
                            modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp)
                        )
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(if (inputFocused) 26.dp else 30.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = if (inputFocused) 4.dp else 1.dp,
                        border = BorderStroke(
                            1.dp,
                            if (inputFocused) MaterialTheme.colorScheme.primary.copy(alpha = 0.34f)
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            TextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateContentSize(tween(220, easing = FastOutSlowInEasing))
                                    .onFocusChanged { inputFocused = it.isFocused },
                                placeholder = { Text("随便问点什么") },
                                enabled = !state.isStreaming,
                                maxLines = 4,
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                                    unfocusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                                    disabledContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                                    focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                                    unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                                    disabledIndicatorColor = androidx.compose.ui.graphics.Color.Transparent
                                )
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val addRotation by animateFloatAsState(
                                    targetValue = if (attachmentMenuExpanded) 45f else 0f,
                                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                                    label = "addRotation"
                                )
                                IconButton(
                                    onClick = { attachmentMenuExpanded = !attachmentMenuExpanded },
                                    enabled = !state.isStreaming,
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Add,
                                        "添加附件",
                                        modifier = Modifier
                                            .size(25.dp)
                                            .rotate(addRotation)
                                    )
                                }
                                Surface(
                                    modifier = Modifier
                                        .clickable { showModelPicker = true }
                                        .padding(start = 2.dp),
                                    shape = RoundedCornerShape(99.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.68f)
                                ) {
                                    Row(
                                        modifier = Modifier.height(38.dp).padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        BrandIcon(currentBrand, size = 20.dp)
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            modelTitle,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Icon(Icons.Default.KeyboardArrowDown, null, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Spacer(Modifier.weight(1f))
                                if (state.isStreaming) {
                                    FilledIconButton(onClick = { viewModel.stopStreaming() }, modifier = Modifier.size(44.dp)) {
                                        Icon(Icons.Default.Stop, "停止")
                                    }
                                } else {
                                    val canSend = (inputText.isNotBlank() || state.draftAttachments.isNotEmpty()) && !state.isStreaming
                                    FilledIconButton(
                                        onClick = {
                                            if (canSend && viewModel.sendMessage(inputText, state.draftAttachments)) {
                                                inputText = ""
                                                viewModel.setDraftAttachments(emptyList())
                                                keyboardController?.hide()
                                                focusManager.clearFocus(force = true)
                                            }
                                        },
                                        enabled = canSend,
                                        modifier = Modifier.size(42.dp),
                                        colors = IconButtonDefaults.filledIconButtonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Send, "发送")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 模型选择器弹窗
    if (showModelPicker) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val realModels = state.availableModels.filter { it.provider.isNotBlank() }
        val groupedModels = realModels
            .filter {
                modelSearchQuery.isBlank() ||
                    it.displayName.contains(modelSearchQuery, true) ||
                    it.modelId.contains(modelSearchQuery, true) ||
                    it.provider.contains(modelSearchQuery, true)
            }
            .groupBy { it.provider }
            .toSortedMap()
        ModalBottomSheet(
            onDismissRequest = { showModelPicker = false; modelSearchQuery = "" },
            sheetState = sheetState,
            dragHandle = { BottomSheetDefaults.DragHandle() },
            containerColor = MaterialTheme.colorScheme.surface,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
        ) {
            Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
            ) {
                Text(
                    "选择模型",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = modelSearchQuery,
                    onValueChange = { modelSearchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("搜索模型或提供商") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp)
                )
                Spacer(Modifier.height(12.dp))
                if (realModels.isEmpty()) {
                    Text(
                        "暂无可用模型，请先到设置中配置 API 提供商并拉取模型列表",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 500.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        if (groupedModels.isEmpty()) {
                            item {
                                Text(
                                    "没有匹配的模型",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 20.dp)
                                )
                            }
                        } else {
                            groupedModels.forEach { (provider, models) ->
                                item {
                                    Text(
                                        provider,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                                    )
                                }
                                items(models) { model ->
                                    val isSelected = model.provider == state.currentProvider && model.modelId == state.currentModel
                                    val brand = ModelBrandRegistry.resolve(model.modelId, provider = model.provider)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                viewModel.switchModel(model.provider, model.modelId)
                                                showModelPicker = false
                                                modelSearchQuery = ""
                                            }
                                            .padding(horizontal = 2.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        BrandIcon(brand = brand, size = 32.dp)
                                        Spacer(Modifier.width(14.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                model.displayName,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                model.modelId,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (isSelected) {
                                            Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                TextButton(
                    onClick = { showModelPicker = false; modelSearchQuery = "" },
                    modifier = Modifier.align(Alignment.End)
                ) { Text("关闭") }
            }
        }
    }

    if (showAttachmentPicker) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAttachmentPicker = false },
                sheetState = sheetState,
                dragHandle = { BottomSheetDefaults.DragHandle() },
                containerColor = MaterialTheme.colorScheme.surface,
                contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
            ) {
                Text(
                    "添加内容",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(14.dp))
                AttachmentOptionRow(
                    icon = Icons.Default.Image,
                    title = "选择图片",
                    subtitle = "作为视觉输入发送给支持图片的模型",
                    onClick = {
                        showAttachmentPicker = false
                        imagePicker.launch("image/*")
                    }
                )
                AttachmentOptionRow(
                    icon = Icons.Default.InsertDriveFile,
                    title = "选择文件",
                    subtitle = "文本会摘录，其他格式会带文件信息",
                    onClick = {
                        showAttachmentPicker = false
                        filePicker.launch(arrayOf("*/*"))
                    }
                )
                TextButton(
                    onClick = { showAttachmentPicker = false },
                    modifier = Modifier.align(Alignment.End)
                ) { Text("关闭") }
            }
        }
    }

    // 图片全屏预览
    previewImageUri?.let { uri ->
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { previewImageUri = null },
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = true
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.9f))
                    .clickable { previewImageUri = null },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = uri,
                    contentDescription = null,
                    modifier = Modifier.fillMaxWidth()
                )
                IconButton(
                    onClick = { previewImageUri = null },
                    modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
                ) {
                    Icon(Icons.Default.Close, "关闭", tint = androidx.compose.ui.graphics.Color.White)
                }
            }
        }
    }
}

@Composable
private fun PromptChip(
    icon: @Composable () -> Unit,
    text: String,
    active: Boolean = false,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier
            .height(if (compact) 42.dp else 52.dp)
            .clickable(enabled = onClick != null) { onClick?.invoke() },
        shape = RoundedCornerShape(28.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (compact) 14.dp else 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            icon()
            Text(
                text,
                style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
private fun AttachmentOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AttachmentQuickBar(
    onFile: () -> Unit,
    onCamera: () -> Unit,
    onImage: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AttachmentQuickAction(Icons.Default.InsertDriveFile, "文件", onFile)
            AttachmentQuickAction(Icons.Default.PhotoCamera, "相机", onCamera)
            AttachmentQuickAction(Icons.Default.Image, "图片", onImage)
        }
    }
}

@Composable
private fun AttachmentQuickAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.58f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(icon, null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun NetworkFloatingButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(99.dp),
        color = if (enabled) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.88f),
        shadowElevation = 3.dp,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Icon(
            Icons.Default.Language,
            contentDescription = if (enabled) "联网已开" else "联网关闭",
            tint = if (enabled) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier
                .size(44.dp)
                .padding(11.dp)
        )
    }
}

private fun Context.createCameraImageUri(): Uri {
    val dir = File(cacheDir, "camera").also { it.mkdirs() }
    val file = File(dir, "kimi_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
}

private fun formatSizeLabel(bytes: Long?): String {
    if (bytes == null || bytes < 0) return "未知大小"
    val units = listOf("B", "KB", "MB", "GB")
    var value = bytes.toDouble()
    var unit = 0
    while (value >= 1024 && unit < units.lastIndex) {
        value /= 1024
        unit += 1
    }
    return if (unit == 0) "${bytes}B" else String.format(java.util.Locale.US, "%.1f%s", value, units[unit])
}

@Composable
fun MessageBubble(
    message: Message,
    onImageClick: (String) -> Unit = {},
    highlighted: Boolean = false,
    accentColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
    showReasoning: Boolean = true
) {
    val isUser = message.role == MessageRole.USER
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    fun copyMessage() {
        val text = buildString {
            if (message.content.isNotBlank()) append(message.content)
            if (showReasoning && message.reasoning.isNotBlank()) {
                if (isNotBlank()) append("\n\n")
                append(message.reasoning)
            }
        }.ifBlank { " " }
        clipboard.setText(AnnotatedString(text))
        Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
    }

    // 闪烁光标动画
    val infiniteTransition = rememberInfiniteTransition()
    val cursorAlpha by infiniteTransition.animateFloat(
        initialValue = 1f, targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(500), RepeatMode.Reverse)
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        if (isUser) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.64f),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.widthIn(max = 280.dp),
                border = if (highlighted) BorderStroke(1.dp, accentColor) else null
            ) {
                Column(Modifier.padding(horizontal = 13.dp, vertical = 10.dp)) {
                    if (message.content.isNotBlank()) {
                        SelectionContainer {
                            Text(
                                text = message.content,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    if (message.attachments.isNotEmpty()) {
                        if (message.content.isNotBlank()) Spacer(Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            message.attachments.forEach { uriStr ->
                                AttachmentThumbnail(
                                    uriStr = uriStr,
                                    size = 96.dp,
                                    onClick = { onImageClick(uriStr) }
                                )
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { copyMessage() }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                            Text("复制", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .widthIn(max = 336.dp)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .then(
                        if (highlighted) Modifier.background(
                            color = accentColor.copy(alpha = 0.07f),
                            shape = RoundedCornerShape(16.dp)
                        ) else Modifier
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                if (showReasoning && (message.reasoning.isNotBlank() || message.isStreaming)) {
                    val isWebTrace = message.reasoning.startsWith("联网检索")
                    ReasoningPanel(
                        reasoning = message.reasoning,
                        isStreaming = message.isStreaming,
                        expandedInitially = message.reasoning.isNotBlank() && message.reasoning.length < 200 && !isWebTrace
                    )
                }
                MarkdownText(message.content, MaterialTheme.colorScheme.onSurface)
                if (message.attachments.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        message.attachments.forEach { uriStr ->
                            AttachmentThumbnail(
                                uriStr = uriStr,
                                size = 96.dp,
                                onClick = { onImageClick(uriStr) }
                            )
                        }
                    }
                }
                if (message.isStreaming) {
                    Text("\u258C", color = accentColor.copy(alpha = cursorAlpha))
                }
                if (!message.isStreaming && (message.content.isNotBlank() || message.reasoning.isNotBlank())) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { copyMessage() }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                            Text("复制", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachmentThumbnail(
    uriStr: String,
    size: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val uri = remember(uriStr) { Uri.parse(uriStr) }
    val mimeType = remember(uriStr) { context.contentResolver.getType(uri).orEmpty() }
    val fileName = remember(uriStr) { context.resolveDisplayName(uri) }
    if (mimeType.startsWith("image/")) {
        AsyncImage(
            model = uriStr,
            contentDescription = null,
            modifier = Modifier
                .size(size)
                .clickable { onClick() }
        )
    } else {
        Row(
            modifier = Modifier
                .widthIn(min = size, max = 220.dp)
                .clickable { onClick() }
                .padding(vertical = 6.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.InsertDriveFile, null, tint = MaterialTheme.colorScheme.primary)
            Text(
                fileName,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

private fun Context.resolveDisplayName(uri: Uri): String {
    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (index >= 0 && cursor.moveToFirst()) {
            return cursor.getString(index).orEmpty().ifBlank { uri.lastPathSegment ?: "file" }
        }
    }
    return uri.lastPathSegment ?: "file"
}

@Composable
fun ReasoningPanel(reasoning: String, isStreaming: Boolean, expandedInitially: Boolean) {
    var expanded by remember { mutableStateOf(expandedInitially) }
    val hasContent = reasoning.isNotBlank()
    val isWebTrace = reasoning.startsWith("联网检索")

    Surface(
        color = if (isWebTrace) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.padding(bottom = if (isWebTrace) 6.dp else 8.dp)
    ) {
        Column(Modifier.padding(horizontal = if (isWebTrace) 10.dp else 12.dp, vertical = if (isWebTrace) 6.dp else 8.dp)) {
            Row(
                modifier = Modifier.clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isStreaming && !hasContent) {
                    val infiniteTransition = rememberInfiniteTransition()
                    val dotCount by infiniteTransition.animateValue(
                        initialValue = 0,
                        targetValue = 3,
                        typeConverter = Int.VectorConverter,
                        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Restart)
                    )
                    Text(
                        "思考中${".".repeat(dotCount + 1)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    if (isWebTrace) {
                        Icon(
                            Icons.Default.Language,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        when {
                            isWebTrace && expanded -> "收起联网来源"
                            isWebTrace -> "查看联网来源"
                            expanded -> "收起思考过程"
                            else -> "展开思考过程"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (hasContent && !isWebTrace) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${reasoning.length} 字",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            AnimatedVisibility(
                visible = expanded && hasContent,
                enter = expandVertically(animationSpec = tween(260, easing = FastOutSlowInEasing)),
                exit = shrinkVertically(animationSpec = tween(200, easing = FastOutSlowInEasing))
            ) {
                Column {
                Spacer(Modifier.height(6.dp))
                SelectionContainer {
                    Text(
                        text = reasoning,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            lineHeight = 18.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                    )
                }
                }
            }
        }
    }
}

@Composable
fun MarkdownText(
    markdown: String,
    textColor: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified
) {
    val context = LocalContext.current
    val markwon = remember(context) { Markwon.create(context) }
    val argbColor = if (textColor != androidx.compose.ui.graphics.Color.Unspecified) textColor.toArgb() else null
    AndroidView(
        factory = { ctx ->
            android.widget.TextView(ctx).apply {
                setTextIsSelectable(true)
                ResourcesCompat.getFont(ctx, R.font.noto_sans_cjk_sc_regular)?.let { typeface = it }
                textSize = 15f
                setLineSpacing(2f, 1.08f)
                argbColor?.let { setTextColor(it) }
            }
        },
        update = { textView ->
            if (textView.tag != markdown) {
                markwon.setMarkdown(textView, markdown)
                textView.tag = markdown
            }
            argbColor?.let { textView.setTextColor(it) }
        },
        modifier = Modifier.fillMaxWidth()
    )
}
