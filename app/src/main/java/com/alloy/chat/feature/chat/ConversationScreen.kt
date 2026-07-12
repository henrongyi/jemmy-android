package com.alloy.chat.feature.chat

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.Uri
import android.os.SystemClock
import android.provider.OpenableColumns
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.TextUnit
import androidx.core.content.FileProvider
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.alloy.chat.domain.model.Message
import com.alloy.chat.domain.model.MessagePart
import com.alloy.chat.domain.model.MessageSource
import com.alloy.chat.domain.model.MessageRole
import com.alloy.chat.R
import com.alloy.chat.core.brand.BrandIcon
import com.alloy.chat.core.brand.ModelBrand
import com.alloy.chat.core.brand.ModelBrandRegistry
import com.alloy.chat.core.datastore.ChatFontPreset
import com.alloy.chat.core.datastore.ReasoningEffort
import com.alloy.chat.ui.components.DraftAttachmentStrip
import com.alloy.chat.ui.components.JemmySwitch
import com.alloy.chat.ui.components.shimmer
import com.alloy.chat.ui.liquid.LiquidCircleButtonContainer
import com.alloy.chat.ui.liquid.LiquidGlassCard
import com.alloy.chat.ui.liquid.LiquidGlassScene
import com.alloy.chat.ui.liquid.LiquidPill
import com.alloy.chat.util.cacheAttachmentForChat
import com.alloy.chat.util.resolveChatAttachmentMime
import com.alloy.chat.util.resolveChatAttachmentName
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.*
import ru.noties.jlatexmath.JLatexMathDrawable
import java.io.File
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

private const val ChatBottomAnchorKey = "chat-bottom-anchor"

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
    var attachmentMenuExpanded by remember { mutableStateOf(false) }
    var cameraOutputUri by remember { mutableStateOf<Uri?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var modelSearchQuery by remember { mutableStateOf("") }
    var currentMatchPos by remember { mutableStateOf(0) }
    var inputFocused by remember { mutableStateOf(false) }
    var selectingMessage by remember { mutableStateOf<Message?>(null) }
    var editingMessage by remember { mutableStateOf<Message?>(null) }
    var editingDraft by remember { mutableStateOf("") }
    var pendingDeleteMessage by remember { mutableStateOf<Message?>(null) }
    val searchFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    val swipeThreshold = with(density) { 136.dp.toPx() }
    val inputBottomPadding by animateDpAsState(
        targetValue = when {
            editingMessage != null -> 244.dp
            state.draftAttachments.isNotEmpty() -> 292.dp
            inputFocused -> 238.dp
            else -> 216.dp
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.82f),
        label = "inputBottomPadding"
    )
    val emptyStateOffset by animateDpAsState(
        targetValue = if (imeVisible) (-72).dp else 18.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "emptyStateOffset"
    )
    val currentBrand = ModelBrandRegistry.resolve(state.currentModel, provider = state.currentProvider)
    val accentColor = MaterialTheme.colorScheme.primary
    val matchedMessageIndexes = remember(state.messages, searchQuery) {
        if (searchQuery.isBlank()) emptyList()
        else state.messages.mapIndexedNotNull { idx, msg ->
            if (msg.content.contains(searchQuery, true) || msg.reasoning.contains(searchQuery, true)) idx else null
        }
    }
    val chatFontFamily = rememberChatFontFamily(state.chatFontPreset, state.customChatFontUri)
    val jumpLineThresholdPx = with(density) { 168.dp.roundToPx() }
    val nearBottomThresholdPx = with(density) { 84.dp.roundToPx() }
    val distanceToBottomPx by remember {
        derivedStateOf { listState.distanceToBottomPx() }
    }
    val shouldShowJumpToBottom by remember {
        derivedStateOf {
            state.messages.isNotEmpty() && distanceToBottomPx > jumpLineThresholdPx
        }
    }
    var showJumpToBottom by remember { mutableStateOf(false) }
    val isNearBottom by remember {
        derivedStateOf {
            state.messages.isEmpty() || distanceToBottomPx <= nearBottomThresholdPx
        }
    }
    var autoFollowGeneration by remember { mutableStateOf(false) }
    var userPinnedAwayFromBottom by remember { mutableStateOf(false) }
    var scrollSessionStartDistancePx by remember { mutableIntStateOf(0) }
    var restoredScrollPosition by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.saveScrollPosition(
                listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset
            )
        }
    }

    LaunchedEffect(state.messages.size) {
        if (!restoredScrollPosition && state.messages.isNotEmpty()) {
            restoredScrollPosition = true
            val (index, offset) = viewModel.initialScrollPosition()
            if (index > 0 || offset > 0) {
                listState.scrollToItem(index.coerceAtMost(state.messages.size), offset)
            }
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

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            scrollSessionStartDistancePx = distanceToBottomPx
            showJumpToBottom = false
        } else if (shouldShowJumpToBottom && distanceToBottomPx - scrollSessionStartDistancePx > with(density) { 48.dp.roundToPx() }) {
            showJumpToBottom = true
            delay(4_000)
            if (!listState.isScrollInProgress) showJumpToBottom = false
        }
    }

    LaunchedEffect(shouldShowJumpToBottom, listState.isScrollInProgress) {
        if (!shouldShowJumpToBottom) {
            showJumpToBottom = false
        }
    }

    LaunchedEffect(listState.isScrollInProgress, isNearBottom, distanceToBottomPx) {
        if (isNearBottom) {
            autoFollowGeneration = !state.isStreaming
            userPinnedAwayFromBottom = false
        } else if (listState.isScrollInProgress) {
            autoFollowGeneration = false
            userPinnedAwayFromBottom = true
        }
    }
    LaunchedEffect(state.isStreaming) {
        if (state.isStreaming) {
            autoFollowGeneration = false
        } else if (isNearBottom) {
            autoFollowGeneration = false
            userPinnedAwayFromBottom = false
        }
    }
    val lastMessage = state.messages.lastOrNull()
    LaunchedEffect(state.messages.size, lastMessage?.id) {
        if (
            state.messages.isNotEmpty() &&
            !state.isStreaming &&
            autoFollowGeneration &&
            !userPinnedAwayFromBottom &&
            !listState.isScrollInProgress
        ) {
            delay(40)
            listState.animateScrollToItem(state.messages.size)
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
    LaunchedEffect(editingMessage?.id) {
        val editing = editingMessage ?: return@LaunchedEffect
        editingDraft = editing.content
        val index = state.messages.indexOfFirst { it.id == editing.id }
        if (index >= 0) {
            delay(60)
            listState.animateScrollToItem(index)
        }
    }
    LaunchedEffect(state.messages.isEmpty()) {
        if (state.messages.isEmpty()) {
            searching = false
            searchQuery = ""
            currentMatchPos = 0
        }
    }
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        val cached = uris.mapNotNull { uri ->
            runCatching { context.cacheAttachmentForChat(uri) }
                .onFailure { error ->
                    Toast.makeText(context, "附件读取失败：${error.message ?: "无法打开文件"}", Toast.LENGTH_SHORT).show()
                }
                .getOrNull()
        }
        if (cached.isNotEmpty()) {
            viewModel.setDraftAttachments((state.draftAttachments + cached).distinct())
        }
    }
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        val cached = uris.mapNotNull { uri ->
            runCatching { context.cacheAttachmentForChat(uri) }
                .onFailure { error ->
                    Toast.makeText(context, "附件读取失败：${error.message ?: "无法打开文件"}", Toast.LENGTH_SHORT).show()
                }
                .getOrNull()
        }
        if (cached.isNotEmpty()) {
            viewModel.setDraftAttachments((state.draftAttachments + cached).distinct())
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = cameraOutputUri
        if (success && uri != null) {
            val cached = runCatching { context.cacheAttachmentForChat(uri) }
                .onFailure { error ->
                    Toast.makeText(context, "照片读取失败：${error.message ?: "无法打开文件"}", Toast.LENGTH_SHORT).show()
                }
                .getOrNull()
            if (cached != null) {
                viewModel.setDraftAttachments((state.draftAttachments + cached).distinct())
            }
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

    LiquidGlassScene {
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier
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
                            Icon(HugeIcons.Cancel01, "关闭", modifier = Modifier.size(14.dp))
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
                    color = MaterialTheme.colorScheme.surfaceVariant,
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
                                Text("写入/修改", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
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
                                Text("下载", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                            }
                            state.pendingWorkspaceDownloads.forEach { preview ->
                                Text(
                                    text = "• ${preview.path}  ${formatSizeLabel(preview.estimatedSizeBytes)}\n  ${preview.url}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (state.pendingSkillInstalls.isNotEmpty()) {
                                Text("安装 Skills", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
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

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 20.dp,
                            top = if (state.messages.isEmpty()) 4.dp else if (searching) 136.dp else 104.dp,
                            end = 20.dp,
                            bottom = inputBottomPadding
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                    if (state.messages.isEmpty()) {
                        item {
                            Spacer(Modifier.height(134.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .offset(y = emptyStateOffset),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                BrandIcon(brand = currentBrand, size = 70.dp)
                                Spacer(Modifier.height(18.dp))
                                Text(
                                    "随便问点什么",
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 22.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.54f)
                                )
                            }
                        }
                    }
                    val editingId = editingMessage?.id
                    val editingIndex = editingId?.let { id -> state.messages.indexOfFirst { it.id == id } } ?: -1
                    val editingReplyId = if (editingIndex >= 0) {
                        state.messages.getOrNull(editingIndex + 1)
                            ?.takeIf { it.role == MessageRole.ASSISTANT }
                            ?.id
                    } else {
                        null
                    }
                    itemsIndexed(state.messages, key = { _, item -> item.id }) { index, msg ->
                        val hit = searchQuery.isNotBlank() &&
                            (msg.content.contains(searchQuery, ignoreCase = true) || msg.reasoning.contains(searchQuery, ignoreCase = true))
                        when {
                            msg.id == editingId -> {
                                EditInsertionMarker()
                            }
                            msg.id == editingReplyId -> {
                                Spacer(Modifier.height(0.dp))
                            }
                            else -> {
                                MessageBubble(
                                    message = msg,
                                    onImageClick = { previewImageUri = it },
                                    onRegenerate = { viewModel.regenerateFromMessage(msg.id) },
                                    onDelete = if (!state.isStreaming && msg.role == MessageRole.USER) {
                                        { pendingDeleteMessage = msg }
                                    } else {
                                        null
                                    },
                                    onUserSelectText = { selectingMessage = msg },
                                    onUserEdit = { editingMessage = msg },
                                    highlighted = hit,
                                    accentColor = accentColor,
                                    showReasoning = state.showReasoning,
                                    showSearchTrace = state.showSearchTrace,
                                    enableLatex = state.enableLatex,
                                    enableMessageGenerationHapticEffect = state.enableMessageGenerationHapticEffect,
                                    chatFontPreset = state.chatFontPreset,
                                    chatFontSizePercent = state.chatFontSizePercent,
                                    customChatFontUri = state.customChatFontUri,
                                    inputFocusedForReasoning = inputFocused,
                                    activePrompt = state.isStreaming &&
                                        msg.role == MessageRole.USER &&
                                        state.messages.getOrNull(index + 1)?.role == MessageRole.ASSISTANT &&
                                        state.messages.getOrNull(index + 1)?.isStreaming == true
                                )
                            }
                        }
                    }
                    if (state.messages.isNotEmpty()) {
                        item(key = ChatBottomAnchorKey) {
                            Spacer(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                            )
                        }
                    }
                }
                    ChatScrollOverlays(
                        showJumpToBottom = showJumpToBottom,
                        listState = listState,
                        bottomAnchorIndex = state.messages.size,
                        bottomPadding = inputBottomPadding,
                        coroutineScope = coroutineScope,
                        onJumpToBottom = {
                            autoFollowGeneration = true
                            userPinnedAwayFromBottom = false
                            showJumpToBottom = false
                        }
                    )
            }
        }
            if (editingMessage == null) {
                Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                    if (state.messages.isEmpty()) {
                        Spacer(Modifier.height(2.dp))
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp)
                            .drawBehind {
                                if (state.isIncognito) {
                                    drawRoundRect(
                                        color = Color(0xFF8F8F8F).copy(alpha = 0.48f),
                                        style = Stroke(
                                            width = 1.35.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(11.dp.toPx(), 8.dp.toPx()), 0f)
                                        ),
                                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(30.dp.toPx(), 30.dp.toPx())
                                    )
                                }
                            }
                            .animateContentSize(tween(220, easing = FastOutSlowInEasing)),
                        shape = RoundedCornerShape(if (inputFocused) 28.dp else 30.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                        shadowElevation = if (inputFocused) 2.dp else 1.dp,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    ) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 7.dp)) {
                            DraftAttachmentStrip(
                                attachments = state.draftAttachments,
                                onRemove = { uri -> viewModel.setDraftAttachments(state.draftAttachments - uri) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                thumbnailSize = 66.dp,
                                onImageClick = { previewImageUri = it }
                            )
                            TextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateContentSize(tween(220, easing = FastOutSlowInEasing))
                                    .onFocusChanged { inputFocused = it.isFocused },
                                placeholder = { Text(if (state.isIncognito) "当前处于无痕对话" else "随便问点什么") },
                                enabled = !state.isStreaming,
                                maxLines = 4,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = chatFontFamily,
                                    fontSize = scaledSp(16f, state.chatFontSizePercent),
                                    lineHeight = scaledSp(22f, state.chatFontSizePercent),
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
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
                                LiquidCircleButtonContainer(
                                    modifier = Modifier.padding(start = 1.dp),
                                    size = 38.dp,
                                    flat = true,
                                    enabled = !state.isStreaming,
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
                                    onClick = { showModelPicker = true }
                                ) {
                                    BrandIcon(currentBrand, size = 25.dp)
                                }
                                Spacer(Modifier.width(6.dp))
                                ReasoningEffortButton(
                                    effort = state.reasoningEffort,
                                    focused = inputFocused,
                                    onClick = {
                                        val next = if (state.reasoningEffort == ReasoningEffort.HIGH) ReasoningEffort.OFF else ReasoningEffort.HIGH
                                        viewModel.setReasoningEffort(next)
                                    }
                                )
                                Spacer(Modifier.weight(1f))
                                if (state.isStreaming) {
                                    LiquidCircleButtonContainer(
                                        modifier = Modifier.padding(end = 2.dp),
                                        size = 38.dp,
                                        accentColor = MaterialTheme.colorScheme.primary,
                                        onClick = { viewModel.stopStreaming() }
                                    ) {
                                        Icon(HugeIcons.Stop, "停止", tint = MaterialTheme.colorScheme.onPrimary)
                                    }
                                } else {
                                    val canSend = (inputText.isNotBlank() || state.draftAttachments.isNotEmpty()) && !state.isStreaming
                                    LiquidCircleButtonContainer(
                                        modifier = Modifier.padding(end = 2.dp),
                                        size = 38.dp,
                                        accentColor = if (canSend) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                                        enabled = canSend,
                                        onClick = {
                                            if (canSend && viewModel.sendMessage(inputText, state.draftAttachments)) {
                                                autoFollowGeneration = true
                                                userPinnedAwayFromBottom = false
                                                showJumpToBottom = false
                                                inputText = ""
                                                viewModel.setDraftAttachments(emptyList())
                                                keyboardController?.hide()
                                                focusManager.clearFocus(force = true)
                                            }
                                        }
                                    ) {
                                        Icon(
                                            HugeIcons.ArrowUp02,
                                            "发送",
                                            modifier = Modifier.size(19.dp),
                                            tint = if (canSend) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.34f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val message = editingMessage
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (editingDraft.trim() == message?.content.orEmpty().trim()) {
                                editingMessage = null
                            }
                        }
                )
                ChatEditOverlay(
                    message = message,
                    draft = editingDraft,
                    onDraftChange = { editingDraft = it },
                    currentBrand = currentBrand,
                    reasoningEffort = state.reasoningEffort,
                    chatFontPreset = state.chatFontPreset,
                    chatFontSizePercent = state.chatFontSizePercent,
                    customChatFontUri = state.customChatFontUri,
                    onDismiss = {
                        if (editingDraft.trim() == message?.content.orEmpty().trim()) {
                            editingMessage = null
                        }
                    },
                    onCancel = { editingMessage = null },
                    onReasoningClick = {
                        val next = if (state.reasoningEffort == ReasoningEffort.HIGH) ReasoningEffort.OFF else ReasoningEffort.HIGH
                        viewModel.setReasoningEffort(next)
                    },
                    onSubmit = {
                        val clean = editingDraft.trim()
                        val current = message
                        if (clean.isNotBlank() && current != null) {
                            editingMessage = null
                            viewModel.editMessageAndRegenerate(current.id, clean, current.attachments)
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .imePadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
            FloatingChatTopBar(
                searching = searching,
                hasMessages = state.messages.isNotEmpty(),
                searchQuery = searchQuery,
                onSearchQueryChange = {
                    searchQuery = it
                    currentMatchPos = 0
                },
                matchedCount = matchedMessageIndexes.size,
                currentMatchPos = currentMatchPos,
                searchFocusRequester = searchFocusRequester,
                onOpenHistory = onOpenHistory,
                onStartSearch = { searching = true },
                onStopSearch = {
                    searching = false
                    searchQuery = ""
                    currentMatchPos = 0
                },
                onNewConversation = onNewConversation,
                conversationTitle = state.conversationTitle,
                isPinned = state.conversationPinned,
                isIncognito = state.isIncognito,
                uploadedFiles = state.uploadedFiles,
                onTogglePin = { viewModel.toggleConversationPinned() },
                onPrevMatch = {
                    if (matchedMessageIndexes.isNotEmpty()) {
                        currentMatchPos = if (currentMatchPos == 0) matchedMessageIndexes.lastIndex else currentMatchPos - 1
                    }
                },
                onNextMatch = {
                    if (matchedMessageIndexes.isNotEmpty()) {
                        currentMatchPos = (currentMatchPos + 1) % matchedMessageIndexes.size
                    }
                }
            )
        }
    }

    if (attachmentMenuExpanded) {
        AddToChatSheet(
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
        ModelPickerSheet(
            models = state.availableModels.filter { it.provider.isNotBlank() },
            currentProvider = state.currentProvider,
            currentModel = state.currentModel,
            query = modelSearchQuery,
            onQueryChange = { modelSearchQuery = it },
            onDismiss = { showModelPicker = false; modelSearchQuery = "" },
            onSelect = { model ->
                viewModel.switchModel(model.provider, model.modelId)
                showModelPicker = false
                modelSearchQuery = ""
            }
        )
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
                    Icon(HugeIcons.Cancel01, "关闭", tint = androidx.compose.ui.graphics.Color.White)
                }
            }
        }
    }

    selectingMessage?.let { message ->
        SelectMessageTextDialog(
            message = message,
            chatFontPreset = state.chatFontPreset,
            chatFontSizePercent = state.chatFontSizePercent,
            customChatFontUri = state.customChatFontUri,
            onDismiss = { selectingMessage = null }
        )
    }

    pendingDeleteMessage?.let { message ->
        val pendingDeleteIndex = state.messages.indexOfFirst { it.id == message.id }
        ConfirmDeleteMessageDialog(
            message = message,
            replyWillBeDeleted = pendingDeleteIndex >= 0 &&
                state.messages.getOrNull(pendingDeleteIndex + 1)?.role == MessageRole.ASSISTANT,
            onDismiss = { pendingDeleteMessage = null },
            onConfirm = {
                val currentMessages = state.messages
                val deleteIndex = currentMessages.indexOfFirst { it.id == message.id }
                if (deleteIndex < 0) {
                    pendingDeleteMessage = null
                    return@ConfirmDeleteMessageDialog
                }
                val deleteCount = if (currentMessages.getOrNull(deleteIndex + 1)?.role == MessageRole.ASSISTANT) 2 else 1
                val deletesWholeConversation = currentMessages.size <= deleteCount
                val nextExists = deleteIndex >= 0 && deleteIndex + deleteCount < currentMessages.size
                val targetIndex = if (nextExists) {
                    deleteIndex
                } else {
                    (currentMessages.size - deleteCount).coerceAtLeast(0)
                }
                pendingDeleteMessage = null
                if (deletesWholeConversation) {
                    viewModel.deleteConversation()
                    onBack()
                } else {
                    viewModel.deleteUserMessageWithReply(message.id)
                    coroutineScope.launch {
                        delay(190)
                        if (nextExists) {
                            listState.animateScrollToItem(targetIndex)
                        } else {
                            listState.animateScrollToItem(state.messages.size.coerceAtLeast(0))
                        }
                    }
                }
            }
        )
    }
}

@Composable
private fun BoxScope.ChatScrollOverlays(
    showJumpToBottom: Boolean,
    listState: LazyListState,
    bottomAnchorIndex: Int,
    bottomPadding: Dp,
    coroutineScope: kotlinx.coroutines.CoroutineScope,
    onJumpToBottom: () -> Unit
) {
    Box(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .height(122.dp)
            .background(
                Brush.verticalGradient(
                    0f to MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
                    0.62f to MaterialTheme.colorScheme.background.copy(alpha = 0.52f),
                    1f to Color.Transparent
                )
            )
    )
    Box(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(198.dp)
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.55f to MaterialTheme.colorScheme.background.copy(alpha = 0.58f),
                    1f to MaterialTheme.colorScheme.background.copy(alpha = 0.95f)
                )
            )
    )
    AnimatedVisibility(
        visible = showJumpToBottom,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = bottomPadding - 44.dp),
        enter = fadeIn(tween(150)) + expandVertically(tween(150), expandFrom = Alignment.CenterVertically),
        exit = fadeOut(tween(120)) + shrinkVertically(tween(120), shrinkTowards = Alignment.CenterVertically)
    ) {
        Surface(
            modifier = Modifier.size(44.dp),
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            shadowElevation = 1.dp,
            tonalElevation = 0.dp,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.36f)),
            onClick = {
                if (!listState.isScrollInProgress) {
                    onJumpToBottom()
                    coroutineScope.launch {
                        listState.animateScrollToItem(bottomAnchorIndex.coerceAtLeast(0))
                    }
                }
            }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    HugeIcons.ArrowDown01,
                    "回到底部",
                    modifier = Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

private fun LazyListState.distanceToBottomPx(): Int {
    val layout = layoutInfo
    val visibleItems = layout.visibleItemsInfo
    if (visibleItems.isEmpty() || layout.totalItemsCount == 0) return 0
    val viewportEnd = layout.viewportEndOffset
    val bottomAnchor = visibleItems.lastOrNull { it.key == ChatBottomAnchorKey }
    if (bottomAnchor != null) {
        return (bottomAnchor.offset + bottomAnchor.size - viewportEnd).coerceAtLeast(0)
    }
    val lastVisible = visibleItems.last()
    val remainingItems = (layout.totalItemsCount - 1 - lastVisible.index).coerceAtLeast(0)
    val averageVisibleSize = visibleItems.map { it.size }.average().toInt().coerceAtLeast(1)
    val visibleOverflow = (lastVisible.offset + lastVisible.size - viewportEnd).coerceAtLeast(0)
    return remainingItems * averageVisibleSize + visibleOverflow
}

@Composable
private fun EditInsertionMarker() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.54f))
                .padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = HugeIcons.Idea01,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                "将从此处回答",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f)
            )
        }
    }
}

@Composable
private fun ChatEditOverlay(
    message: Message?,
    draft: String,
    onDraftChange: (String) -> Unit,
    currentBrand: ModelBrand,
    reasoningEffort: ReasoningEffort,
    chatFontPreset: ChatFontPreset,
    chatFontSizePercent: Int,
    customChatFontUri: String,
    onDismiss: () -> Unit,
    onCancel: () -> Unit,
    onReasoningClick: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val current = message ?: return
    val fontFamily = rememberChatFontFamily(chatFontPreset, customChatFontUri)
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember(current.id) { FocusRequester() }
    var focused by remember(current.id) { mutableStateOf(false) }
    val unchanged = draft.trim() == current.content.trim()
    LaunchedEffect(current.id) {
        delay(120)
        focusRequester.requestFocus()
        keyboardController?.show()
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            shape = RoundedCornerShape(if (focused) 28.dp else 30.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            shadowElevation = if (focused) 2.dp else 1.dp,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 7.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 3.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "修改输入",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    IconButton(
                        onClick = {
                            keyboardController?.hide()
                            onCancel()
                        },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(HugeIcons.Cancel01, "取消编辑", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                TextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 46.dp, max = 150.dp)
                        .focusRequester(focusRequester)
                        .onFocusChanged { focused = it.isFocused }
                        .animateContentSize(tween(220, easing = FastOutSlowInEasing)),
                    placeholder = { Text(current.content.ifBlank { "修改这条输入" }) },
                    minLines = 1,
                    maxLines = 5,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = fontFamily,
                        fontSize = scaledSp(16f, chatFontSizePercent),
                        lineHeight = scaledSp(22f, chatFontSizePercent),
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidCircleButtonContainer(
                        modifier = Modifier.padding(start = 1.dp),
                        size = 38.dp,
                        flat = true,
                        enabled = false,
                        onClick = {}
                    ) {
                        Icon(
                            HugeIcons.Add01,
                            "添加附件",
                            modifier = Modifier.size(24.dp),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.34f)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    LiquidCircleButtonContainer(size = 38.dp, flat = true, enabled = false, onClick = {}) {
                        BrandIcon(currentBrand, size = 25.dp, modifier = Modifier.graphicsLayer { alpha = 0.42f })
                    }
                    Spacer(Modifier.width(6.dp))
                    ReasoningEffortButton(
                        effort = reasoningEffort,
                        focused = focused,
                        onClick = onReasoningClick
                    )
                    Spacer(Modifier.weight(1f))
                    val canSubmit = draft.trim().isNotBlank() && !unchanged
                    LiquidCircleButtonContainer(
                        modifier = Modifier.padding(end = 2.dp),
                        size = 38.dp,
                        accentColor = if (canSubmit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                        enabled = canSubmit,
                        onClick = {
                            if (canSubmit) {
                                keyboardController?.hide()
                                onSubmit()
                            }
                        }
                    ) {
                        Icon(
                            HugeIcons.ArrowUp02,
                            "发送",
                            modifier = Modifier.size(19.dp),
                            tint = if (canSubmit) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.34f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun SelectMessageTextDialog(
    message: Message,
    chatFontPreset: ChatFontPreset,
    chatFontSizePercent: Int,
    customChatFontUri: String,
    onDismiss: () -> Unit
) {
    val fontFamily = rememberChatFontFamily(chatFontPreset, customChatFontUri)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        scrimColor = Color.Black.copy(alpha = 0.20f),
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .navigationBarsPadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(horizontal = 22.dp, vertical = 8.dp)
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                LiquidCircleButtonContainer(
                    modifier = Modifier.align(Alignment.CenterStart),
                    size = 42.dp,
                    onClick = onDismiss
                ) {
                    Icon(HugeIcons.Cancel01, "关闭", modifier = Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurface)
                }
                Text(
                    "选择文本",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.height(22.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
            ) {
                SelectionContainer {
                    Text(
                        message.content,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = fontFamily,
                            fontSize = scaledSp(17f, chatFontSizePercent),
                            lineHeight = scaledSp(28f, chatFontSizePercent),
                            fontWeight = FontWeight.Normal
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun EditMessageDialog(
    message: Message,
    chatFontPreset: ChatFontPreset,
    chatFontSizePercent: Int,
    customChatFontUri: String,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var text by remember(message.id) { mutableStateOf(message.content) }
    val fontFamily = rememberChatFontFamily(chatFontPreset, customChatFontUri)
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(120)
        focusRequester.requestFocus()
        keyboardController?.show()
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        scrimColor = Color.Black.copy(alpha = 0.20f),
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 18.dp, vertical = 8.dp)
        ) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        LiquidCircleButtonContainer(
                            modifier = Modifier.align(Alignment.CenterStart),
                            size = 42.dp,
                            onClick = onDismiss
                        ) {
                            Icon(HugeIcons.Cancel01, "关闭", modifier = Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurface)
                        }
                        Text(
                            "编辑消息",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(Modifier.height(34.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 3.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            HugeIcons.InformationCircle,
                            null,
                            modifier = Modifier.size(21.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "编辑此消息将从此处重新启动对话。",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = scaledSp(15.5f, chatFontSizePercent),
                                fontWeight = FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        shadowElevation = 1.dp,
                        tonalElevation = 0.dp,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f))
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(HugeIcons.Add01, null, modifier = Modifier.size(28.dp), tint = MaterialTheme.colorScheme.onSurface)
                            TextField(
                                value = text,
                                onValueChange = { text = it },
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(focusRequester),
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = fontFamily,
                                    fontSize = scaledSp(17f, chatFontSizePercent),
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    disabledContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    disabledIndicatorColor = Color.Transparent
                                )
                            )
                            val canSubmit = text.trim().isNotBlank()
                            LiquidCircleButtonContainer(
                                size = 38.dp,
                                accentColor = if (canSubmit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                                enabled = canSubmit,
                                onClick = {
                                    if (canSubmit) {
                                        keyboardController?.hide()
                                        onSubmit(text)
                                    }
                                }
                            ) {
                                Icon(
                                    HugeIcons.ArrowUp02,
                                    "发送",
                                    modifier = Modifier.size(21.dp),
                                    tint = if (canSubmit) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.32f)
                                )
                            }
                        }
                    }
        }
    }
}

@Composable
private fun ConfirmDeleteMessageDialog(
    message: Message,
    replyWillBeDeleted: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
        tonalElevation = 0.dp,
        icon = {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    HugeIcons.Delete01,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        },
        title = {
            Text(
                "删除这条消息？",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (replyWillBeDeleted) {
                        "会同时删除它紧跟着的模型回复。这个操作不能撤销。"
                    } else {
                        "这个操作不能撤销。"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (message.content.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                        tonalElevation = 0.dp
                    ) {
                        Text(
                            message.content.trim().replace("\\s+".toRegex(), " ").take(120),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            FilledTonalButton(
                onClick = onConfirm,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
            ) {
                Text("删除")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

@Composable
private fun BoxScope.FloatingChatTopBar(
    searching: Boolean,
    hasMessages: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    matchedCount: Int,
    currentMatchPos: Int,
    searchFocusRequester: FocusRequester,
    onOpenHistory: () -> Unit,
    onStartSearch: () -> Unit,
    onStopSearch: () -> Unit,
    onNewConversation: () -> Unit,
    conversationTitle: String,
    isPinned: Boolean,
    isIncognito: Boolean,
    uploadedFiles: List<ChatAttachmentInfo>,
    onTogglePin: () -> Unit,
    onPrevMatch: () -> Unit,
    onNextMatch: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiquidCircleButtonContainer(
                size = 38.dp,
                onClick = onOpenHistory
            ) {
                Icon(
                    HugeIcons.Menu03,
                    contentDescription = "历史",
                    modifier = Modifier.size(21.dp),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            if (isIncognito && !searching) {
                Spacer(Modifier.width(9.dp))
                Icon(
                    HugeIcons.Incognito,
                    "无痕对话",
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.76f)
                )
            }
            if (searching && hasMessages) {
                Spacer(Modifier.width(10.dp))
                LiquidPill(
                    modifier = Modifier.weight(1f),
                    accentColor = Color.Transparent,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = { Text("搜索对话") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(searchFocusRequester),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                disabledContainerColor = Color.Transparent,
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                cursorColor = MaterialTheme.colorScheme.onSurface
                            )
                        )
                        Text(
                            text = if (matchedCount == 0) "0" else "${currentMatchPos + 1}/$matchedCount",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        IconButton(onClick = onStopSearch, modifier = Modifier.size(34.dp)) {
                            Icon(HugeIcons.Cancel01, "退出搜索", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            } else {
                Spacer(Modifier.weight(1f))
                if (hasMessages) {
                    Surface(
                        modifier = Modifier.height(42.dp),
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        tonalElevation = 0.dp,
                        shadowElevation = 1.dp,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.18f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onNewConversation,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    HugeIcons.Edit01,
                                    contentDescription = "新建对话",
                                    modifier = Modifier.size(22.dp),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { menuExpanded = true },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        HugeIcons.MoreVertical,
                                        contentDescription = "当前聊天操作",
                                        modifier = Modifier.size(24.dp),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                ChatTopMoreMenu(
                                    expanded = menuExpanded,
                                    title = conversationTitle,
                                    isPinned = isPinned,
                                    isIncognito = isIncognito,
                                    uploadedFiles = uploadedFiles,
                                    onDismiss = { menuExpanded = false },
                                    onSearch = {
                                        menuExpanded = false
                                        onStartSearch()
                                    },
                                    onTogglePin = {
                                        menuExpanded = false
                                        onTogglePin()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
        if (searching && hasMessages) {
            Spacer(Modifier.height(10.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                LiquidPill(
                    accentColor = Color.Transparent,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onPrevMatch,
                            enabled = matchedCount > 0,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(HugeIcons.ArrowUp01, "上一个", modifier = Modifier.size(19.dp))
                        }
                        IconButton(
                            onClick = onNextMatch,
                            enabled = matchedCount > 0,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(HugeIcons.ArrowDown01, "下一个", modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatTopMoreMenu(
    expanded: Boolean,
    title: String,
    isPinned: Boolean,
    isIncognito: Boolean,
    uploadedFiles: List<ChatAttachmentInfo>,
    onDismiss: () -> Unit,
    onSearch: () -> Unit,
    onTogglePin: () -> Unit
) {
    var showFiles by remember { mutableStateOf(false) }
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(Modifier.width(260.dp).padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                title.ifBlank { "新对话" },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                "当前聊天",
                modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!showFiles) {
                TopMenuAction(HugeIcons.Search01, "搜索当前聊天", onSearch)
                if (!isIncognito) {
                    TopMenuAction(HugeIcons.Pin, if (isPinned) "取消置顶" else "置顶", onTogglePin)
                }
                TopMenuAction(HugeIcons.FileAttachment, "已上传文件 ${uploadedFiles.size}") {
                    showFiles = true
                }
            } else {
                TopMenuAction(HugeIcons.File02, "返回操作", onClick = { showFiles = false })
                Spacer(Modifier.height(4.dp))
                if (uploadedFiles.isEmpty()) {
                    Text(
                        "当前聊天没有上传文件",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    uploadedFiles.forEach { file ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(HugeIcons.FileAttachment, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(9.dp))
                            Text(
                                file.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopMenuAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModelPickerSheet(
    models: List<ModelOption>,
    currentProvider: String,
    currentModel: String,
    query: String,
    onQueryChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSelect: (ModelOption) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var providerFilter by remember { mutableStateOf<String?>(null) }
    val providers = remember(models) { models.map { it.provider to it.providerLabel }.distinctBy { it.first } }
    val filteredModels = models.filter {
        val brand = ModelBrandRegistry.resolve(it.modelId, provider = it.provider)
        val modelName = cleanChatModelName(it)
        val queryMatched =
        query.isBlank() ||
            modelName.contains(query, true) ||
            it.modelId.contains(query, true) ||
            it.provider.contains(query, true) ||
            it.providerLabel.contains(query, true) ||
            brand.displayName.contains(query, true)
        val providerMatched = providerFilter == null || it.provider == providerFilter
        queryMatched && providerMatched
    }
    val groupedModels = providers.mapNotNull { (provider, label) ->
        val providerModels = filteredModels.filter { it.provider == provider }
        if (providerModels.isEmpty()) null else label to providerModels
    }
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
                .padding(start = 28.dp, end = 28.dp, bottom = 24.dp)
        ) {
            SheetHeader(title = "选择模型", onDismiss = onDismiss)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = {
                    Icon(HugeIcons.Search01, null, modifier = Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                placeholder = { Text("输入模型名称搜索") },
                singleLine = true,
                shape = RoundedCornerShape(24.dp)
            )
            Spacer(Modifier.height(14.dp))
            when {
                models.isEmpty() -> Text(
                    "暂无可用模型，请先到设置中配置 API 提供商并拉取模型列表",
                    modifier = Modifier.padding(vertical = 24.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                filteredModels.isEmpty() -> Text(
                    "没有匹配的模型",
                    modifier = Modifier.padding(vertical = 24.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                else -> LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 330.dp, max = 560.dp)
                ) {
                    groupedModels.forEach { (providerLabel, providerModels) ->
                        item {
                            ProviderHeader(providerLabel)
                        }
                        items(providerModels) { model ->
                            val selected = model.provider == currentProvider && model.modelId == currentModel
                            ModelOptionRow(model = model, selected = selected, onClick = { onSelect(model) })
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
private fun ModelOptionRow(
    model: ModelOption,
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
                cleanChatModelName(model),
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

private fun cleanChatModelName(model: ModelOption): String {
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddToChatSheet(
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

@Composable
private fun ReasoningEffortButton(
    effort: ReasoningEffort,
    focused: Boolean,
    onClick: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "reasoningButtonGlow")
    val glow by transition.animateFloat(
        initialValue = 0.62f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "reasoningButtonGlowAlpha"
    )
    val active = effort == ReasoningEffort.HIGH
    val containerColor = if (active) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f)
    }
    Surface(
        modifier = Modifier
            .height(40.dp)
            .width(104.dp),
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(
            0.7.dp,
            if (active) MaterialTheme.colorScheme.primary.copy(alpha = if (focused) 0.34f * glow else 0.32f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.36f)
        ),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp),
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
                    fontStyle = FontStyle.Normal,
                    fontSize = 13.sp,
                    lineHeight = 16.sp
                ),
                color = when {
                    active -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }.copy(alpha = if (focused && active) glow else 1f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReasoningEffortSheet(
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
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "思考深度",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                "影响模型推理参数和联网搜索轮数",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            options.forEach { effort ->
                val selected = current == effort
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(effort) },
                    shape = RoundedCornerShape(20.dp),
                    color = if (selected && effort == ReasoningEffort.XHIGH) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    else if (selected) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                    border = BorderStroke(
                        0.7.dp,
                        if (selected && effort == ReasoningEffort.XHIGH) MaterialTheme.colorScheme.primary.copy(alpha = 0.34f)
                        else if (selected) MaterialTheme.colorScheme.outline.copy(alpha = 0.26f)
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            HugeIcons.Idea01,
                            null,
                            modifier = Modifier.size(if (effort == ReasoningEffort.XHIGH) 23.dp else 21.dp),
                            tint = if (effort == ReasoningEffort.XHIGH) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(13.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                reasoningEffortLabel(effort),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontStyle = if (effort == ReasoningEffort.XHIGH) FontStyle.Italic else FontStyle.Normal
                                ),
                                color = if (effort == ReasoningEffort.XHIGH) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                reasoningEffortDescription(effort),
                                modifier = Modifier.padding(top = 2.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (selected) {
                            Icon(
                                HugeIcons.Tick01,
                                null,
                                modifier = Modifier.size(21.dp),
                                tint = if (effort == ReasoningEffort.XHIGH) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

private fun reasoningEffortLabel(effort: ReasoningEffort): String = when (effort) {
    ReasoningEffort.OFF -> "off"
    ReasoningEffort.AUTO -> "auto"
    ReasoningEffort.LOW -> "low"
    ReasoningEffort.MEDIUM -> "medium"
    ReasoningEffort.HIGH -> "high"
    ReasoningEffort.XHIGH -> "max"
}

private fun reasoningEffortDescription(effort: ReasoningEffort): String = when (effort) {
    ReasoningEffort.OFF -> "关闭额外推理参数"
    ReasoningEffort.AUTO -> "自动判断需要的搜索和推理强度"
    ReasoningEffort.LOW -> "轻量推理，一轮搜索"
    ReasoningEffort.MEDIUM -> "标准推理，最多两轮搜索"
    ReasoningEffort.HIGH -> "更充分推理，最多三轮搜索"
    ReasoningEffort.XHIGH -> "最高强度，最多四轮搜索"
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MessageBubble(
    message: Message,
    onImageClick: (String) -> Unit = {},
    onRegenerate: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onUserSelectText: (() -> Unit)? = null,
    onUserEdit: (() -> Unit)? = null,
    highlighted: Boolean = false,
    accentColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
    showReasoning: Boolean = true,
    showSearchTrace: Boolean = true,
    enableLatex: Boolean = true,
    enableMessageGenerationHapticEffect: Boolean = false,
    chatFontPreset: ChatFontPreset = ChatFontPreset.SANS,
    chatFontSizePercent: Int = 100,
    customChatFontUri: String = "",
    inputFocusedForReasoning: Boolean = false,
    activePrompt: Boolean = false
) {
    val isUser = message.role == MessageRole.USER
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val chatFont = rememberChatFontFamily(chatFontPreset, customChatFontUri)
    var userMenuExpanded by remember(message.id) { mutableStateOf(false) }
    val messageInteraction = remember { MutableInteractionSource() }
    val bodyStyle = MaterialTheme.typography.bodyMedium.copy(
        fontFamily = chatFont,
        fontSize = scaledSp(15.2f, chatFontSizePercent),
        lineHeight = scaledSp(22.8f, chatFontSizePercent),
        fontWeight = FontWeight.Normal
    )

    fun copyMessage() {
        val text = buildString {
            if (message.content.isNotBlank()) append(message.content)
            if ((showReasoning || showSearchTrace) && message.reasoning.isNotBlank()) {
                if (isNotBlank()) append("\n\n")
                append(message.reasoning)
            }
        }.ifBlank { " " }
        clipboard.setText(AnnotatedString(text))
        Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
    ) {
        if (isUser) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.End
            ) {
                Box {
                    Surface(
                        modifier = Modifier
                            .widthIn(min = 0.dp, max = 304.dp)
                            .combinedClickable(
                                interactionSource = messageInteraction,
                                indication = null,
                                onClick = {},
                                onLongClick = { userMenuExpanded = true }
                            ),
                        shape = RoundedCornerShape(18.dp),
                        color = if (highlighted) accentColor.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        border = BorderStroke(0.35.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.14f))
                    ) {
                        Column(Modifier.padding(horizontal = 11.dp, vertical = 8.dp)) {
                            if (message.content.isNotBlank()) {
                                Text(
                                    text = message.content,
                                    modifier = if (activePrompt) Modifier.shimmer() else Modifier,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    style = bodyStyle
                                )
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
                        }
                    }
                    UserMessageMenu(
                        expanded = userMenuExpanded,
                        onDismiss = { userMenuExpanded = false },
                        onCopy = {
                            userMenuExpanded = false
                            copyMessage()
                        },
                        onSelectText = {
                            userMenuExpanded = false
                            onUserSelectText?.invoke()
                        },
                        onEdit = {
                            userMenuExpanded = false
                            onUserEdit?.invoke()
                        },
                        onDelete = {
                            userMenuExpanded = false
                            onDelete?.invoke()
                        },
                        canEdit = onUserEdit != null,
                        canDelete = onDelete != null
                    )
                }
            }
        } else {
            val assistantBrand = remember(message.modelId, message.modelProvider) {
                ModelBrandRegistry.resolve(message.modelId.orEmpty(), provider = message.modelProvider.orEmpty())
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 2.dp)
                    .then(
                        if (highlighted) Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(accentColor.copy(alpha = 0.08f))
                            .padding(10.dp)
                        else Modifier
                    )
                    .widthIn(max = 338.dp)
            ) {
                val hasStructuredThinking = message.parts.any {
                    it is MessagePart.Reasoning || it is MessagePart.Search || it is MessagePart.Tool
                }
                if (hasStructuredThinking) {
                    MessagePartsReasoningPanel(
                        parts = message.parts,
                        isStreaming = message.isStreaming,
                        showThought = showReasoning,
                        showSearchTrace = showSearchTrace,
                        fontFamily = chatFont,
                        fontSizePercent = chatFontSizePercent,
                        inputFocused = inputFocusedForReasoning,
                        brand = assistantBrand
                    )
                } else if (message.reasoning.isNotBlank() || (showReasoning && message.isStreaming)) {
                    ReasoningPanel(
                        reasoning = message.reasoning,
                        isStreaming = message.isStreaming,
                        showThought = showReasoning,
                        showSearchTrace = showSearchTrace,
                        fontFamily = chatFont,
                        fontSizePercent = chatFontSizePercent,
                        inputFocused = inputFocusedForReasoning,
                        brand = assistantBrand
                    )
                }
                val renderedContent = rememberStreamingTypewriterContent(
                    messageId = message.id,
                    content = message.content,
                    isStreaming = message.isStreaming,
                    enableHaptic = enableMessageGenerationHapticEffect
                )
                AnimatedVisibility(
                    visible = renderedContent.isNotBlank(),
                    enter = fadeIn(tween(160, easing = FastOutSlowInEasing)),
                    exit = fadeOut(tween(90))
                ) {
                    RichMessageText(
                        markdown = renderedContent,
                        textColor = MaterialTheme.colorScheme.onSurface,
                        fontFamily = chatFont,
                        fontSizePercent = chatFontSizePercent,
                        enableLatex = enableLatex
                    )
                }
                if (message.isStreaming && message.content.isBlank()) {
                    BreathingReplyIndicator(brand = assistantBrand)
                }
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
                if (!message.isStreaming && (message.content.isNotBlank() || message.reasoning.isNotBlank())) {
                    AssistantMetaRow(
                        message = message,
                        onCopy = { copyMessage() },
                        onRegenerate = onRegenerate
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberStreamingTypewriterContent(
    messageId: Long,
    content: String,
    isStreaming: Boolean,
    enableHaptic: Boolean
): String {
    val hapticFeedback = LocalHapticFeedback.current
    val latestContent by rememberUpdatedState(content)
    var visibleLength by remember(messageId) { mutableStateOf(if (isStreaming) 0 else content.length) }
    var lastHapticAt by remember(messageId) { mutableLongStateOf(0L) }

    LaunchedEffect(messageId, isStreaming) {
        if (!isStreaming) {
            visibleLength = latestContent.length
            return@LaunchedEffect
        }
        while (true) {
            val target = latestContent.length
            if (visibleLength > target) visibleLength = target
            if (visibleLength < target) {
                val remaining = target - visibleLength
                val step = when {
                    remaining > 360 -> 18
                    remaining > 160 -> 10
                    remaining > 48 -> 6
                    else -> 2
                }
                visibleLength = (visibleLength + step).coerceAtMost(target)
                if (enableHaptic) {
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastHapticAt >= 55L) {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        lastHapticAt = now
                    }
                }
                delay(18)
            } else {
                delay(28)
            }
        }
    }

    LaunchedEffect(messageId, content, isStreaming) {
        if (!isStreaming) {
            visibleLength = content.length
        } else if (content.length < visibleLength) {
            visibleLength = content.length
        }
    }

    return content.take(visibleLength.coerceIn(0, content.length))
}

@Composable
private fun UserMessageMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onSelectText: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    canEdit: Boolean,
    canDelete: Boolean
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.99f),
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 5.dp,
        tonalElevation = 0.dp
    ) {
        Column(Modifier.width(212.dp).padding(horizontal = 8.dp, vertical = 8.dp)) {
            UserMenuAction(HugeIcons.Copy01, "复制", onCopy)
            UserMenuAction(HugeIcons.TextSelection, "选择文本", onSelectText)
            UserMenuAction(HugeIcons.Edit01, "编辑消息", onEdit, enabled = canEdit)
            UserMenuAction(HugeIcons.Delete01, "删除", onDelete, enabled = canDelete, destructive = true)
        }
    }
}

@Composable
private fun UserMenuAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    destructive: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 9.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            null,
            modifier = Modifier.size(19.dp),
            tint = when {
                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                destructive -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onSurface
            }
        )
        Spacer(Modifier.width(15.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = when {
                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                destructive -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onSurface
            }
        )
    }
}

@Composable
private fun AssistantMetaRow(
    message: Message,
    onCopy: () -> Unit,
    onRegenerate: (() -> Unit)?
) {
    val brand = remember(message.modelId, message.modelProvider) {
        ModelBrandRegistry.resolve(message.modelId.orEmpty(), provider = message.modelProvider.orEmpty())
    }
    var infoExpanded by remember(message.id) { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .padding(top = 5.dp)
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            SmallMessageIconAction(HugeIcons.MoreVertical, "消息信息", onClick = { infoExpanded = true })
            AssistantInfoDropdown(
                expanded = infoExpanded,
                message = message,
                brand = brand,
                onDismiss = { infoExpanded = false }
            )
        }
        SmallMessageIconAction(HugeIcons.Copy01, "复制", onCopy)
        SmallMessageIconAction(HugeIcons.Refresh03, "重新生成", onRegenerate ?: {}, enabled = onRegenerate != null)
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun SmallMessageIconAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .padding(end = 6.dp)
            .size(width = 30.dp, height = 24.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        val tint = if (enabled) {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.26f)
        }
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(17.dp),
            tint = tint
        )
    }
}

@Composable
private fun AssistantInfoDropdown(
    expanded: Boolean,
    message: Message,
    brand: ModelBrand,
    onDismiss: () -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.99f),
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 5.dp,
        tonalElevation = 0.dp
    ) {
        Column(Modifier.width(252.dp).padding(horizontal = 13.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandIcon(brand = brand, size = 24.dp)
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        message.modelId.orEmpty().substringAfterLast('/').ifBlank { brand.displayName },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        brand.displayName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            AssistantInfoLine("时间", formatMessageDateTime(message.createdAt))
            AssistantInfoLine("用时", assistantElapsedLabel(message))
            AssistantInfoLine("供应商", message.modelProvider.orEmpty().ifBlank { "未知" })
            AssistantInfoLine("模型", message.modelId.orEmpty().ifBlank { "未知" })
        }
    }
}

@Composable
private fun AssistantInfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            label,
            modifier = Modifier.width(48.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
        )
        Text(
            value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)
        )
    }
}

private fun formatMessageDateTime(timestamp: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(timestamp))

private fun assistantElapsedLabel(message: Message): String {
    val partTimes = message.parts.flatMap { part ->
        when (part) {
            is MessagePart.Text -> listOf(part.createdAt)
            is MessagePart.Reasoning -> listOfNotNull(part.createdAt, part.finishedAt)
            is MessagePart.Search -> listOfNotNull(part.createdAt, part.finishedAt)
            is MessagePart.Tool -> listOfNotNull(part.createdAt, part.finishedAt)
            is MessagePart.Attachment -> listOf(part.createdAt)
        }
    }
    val end = partTimes.maxOrNull() ?: message.createdAt
    val durationMs = (end - message.createdAt).coerceAtLeast(0L)
    return formatDurationMs(durationMs)
}

private fun formatDurationMs(durationMs: Long): String {
    val seconds = durationMs / 1000f
    return when {
        seconds < 1f -> "${durationMs.coerceAtLeast(1L)} ms"
        seconds < 60f -> "${String.format(Locale.US, "%.1f", seconds)} 秒"
        else -> {
            val minutes = (seconds / 60).toInt()
            val rest = (seconds % 60).toInt()
            "${minutes} 分 ${rest} 秒"
        }
    }
}

@Composable
private fun BreathingReplyIndicator(brand: ModelBrand) {
    val transition = rememberInfiniteTransition(label = "replyBreathing")
    var phrase by remember { mutableStateOf(WAITING_PHRASES.random()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2_000)
            phrase = WAITING_PHRASES.random()
        }
    }
    val scale by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(920, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "replyBreathingScale"
    )
    Row(
        modifier = Modifier.padding(top = 9.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BrandIcon(
            brand = brand,
            size = 22.dp,
            modifier = Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
        )
        Spacer(Modifier.width(9.dp))
        Text(
            phrase,
            modifier = Modifier.shimmer(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
        )
    }
}

@Composable
private fun SmallMessageAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    destructive: Boolean = false
) {
    Box(
        modifier = Modifier
            .padding(end = 4.dp)
            .size(31.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription,
            modifier = Modifier.size(if (destructive) 15.5.dp else 15.dp),
            tint = when {
                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.26f)
                destructive -> MaterialTheme.colorScheme.error.copy(alpha = 0.9f)
                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f)
            }
        )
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
    val fileName = remember(uriStr) { context.resolveChatAttachmentName(uri) }
    val mimeType = remember(uriStr, fileName) { context.resolveChatAttachmentMime(uri, fileName) }
    if (mimeType.startsWith("image/")) {
        LiquidGlassCard(
            modifier = Modifier.clickable { onClick() },
            shape = RoundedCornerShape(18.dp),
            accentColor = Color.Transparent,
            contentPadding = PaddingValues(0.dp)
        ) {
            AsyncImage(
                model = uriStr,
                contentDescription = null,
                modifier = Modifier.size(size)
            )
        }
    } else {
        LiquidPill(
            modifier = Modifier
                .widthIn(min = size, max = 220.dp)
                .clickable { onClick() },
            accentColor = Color.Transparent,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(HugeIcons.File02, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    fileName,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium
                )
            }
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
private fun MessagePartsReasoningPanel(
    parts: List<MessagePart>,
    isStreaming: Boolean,
    showThought: Boolean,
    showSearchTrace: Boolean,
    fontFamily: FontFamily,
    fontSizePercent: Int,
    inputFocused: Boolean = false,
    brand: ModelBrand
) {
    val allSteps = remember(parts, isStreaming) { buildThoughtTimelineSteps(parts, isStreaming) }
    val steps = allSteps.filter { step ->
        when (step.kind) {
            ThoughtStepKind.THINK -> showThought
            ThoughtStepKind.SEARCH, ThoughtStepKind.BROWSE -> showSearchTrace
            ThoughtStepKind.TOOL -> showThought || showSearchTrace
        }
    }
    if (steps.isEmpty()) return
    var showProcessSheet by remember { mutableStateOf(false) }
    var selectedSource by remember { mutableStateOf<ParsedSource?>(null) }
    ThoughtProcessEntryRow(
        steps = steps,
        isStreaming = isStreaming,
        fontFamily = fontFamily,
        fontSizePercent = fontSizePercent,
        inputFocused = inputFocused,
        onClick = { showProcessSheet = true }
    )
    if (showProcessSheet) {
        ThoughtProcessSheet(
            steps = steps,
            brand = brand,
            fontFamily = fontFamily,
            fontSizePercent = fontSizePercent,
            onSourceClick = { selectedSource = it },
            onDismiss = { showProcessSheet = false }
        )
    }
    selectedSource?.let { source ->
        SourceDetailSheet(
            source = source,
            onDismiss = { selectedSource = null }
        )
    }
}

@Composable
fun ReasoningPanel(
    reasoning: String,
    isStreaming: Boolean,
    showThought: Boolean,
    showSearchTrace: Boolean,
    fontFamily: FontFamily,
    fontSizePercent: Int,
    inputFocused: Boolean = false,
    brand: ModelBrand
) {
    val allSteps = remember(reasoning, isStreaming) { buildThoughtTimelineSteps(reasoning, isStreaming) }
    val steps = allSteps.filter { step ->
        when (step.kind) {
            ThoughtStepKind.THINK -> showThought
            ThoughtStepKind.SEARCH, ThoughtStepKind.BROWSE -> showSearchTrace
            ThoughtStepKind.TOOL -> showThought || showSearchTrace
        }
    }
    if (steps.isEmpty()) return
    var showProcessSheet by remember { mutableStateOf(false) }
    var selectedSource by remember { mutableStateOf<ParsedSource?>(null) }
    ThoughtProcessEntryRow(
        steps = steps,
        isStreaming = isStreaming,
        fontFamily = fontFamily,
        fontSizePercent = fontSizePercent,
        inputFocused = inputFocused,
        onClick = { showProcessSheet = true }
    )
    if (showProcessSheet) {
        ThoughtProcessSheet(
            steps = steps,
            brand = brand,
            fontFamily = fontFamily,
            fontSizePercent = fontSizePercent,
            onSourceClick = { selectedSource = it },
            onDismiss = { showProcessSheet = false }
        )
    }
    selectedSource?.let { source ->
        SourceDetailSheet(
            source = source,
            onDismiss = { selectedSource = null }
        )
    }
}

@Composable
private fun ThoughtProcessEntryRow(
    steps: List<ThoughtTimelineStep>,
    isStreaming: Boolean,
    fontFamily: FontFamily,
    fontSizePercent: Int,
    inputFocused: Boolean,
    onClick: () -> Unit
) {
    val active = isStreaming || steps.any { it.active }
    val searchLikeCount = steps.count { it.kind == ThoughtStepKind.SEARCH || it.kind == ThoughtStepKind.BROWSE }
    val activeStep = steps.lastOrNull { it.active } ?: steps.lastOrNull()
    var activeWord by remember(active, activeStep?.kind) {
        mutableStateOf(
            if (activeStep?.kind in setOf(ThoughtStepKind.SEARCH, ThoughtStepKind.BROWSE)) {
                SEARCH_ACTIVE_WORDS.random()
            } else {
                THINKING_ACTIVE_WORDS.random()
            }
        )
    }
    LaunchedEffect(active, activeStep?.kind) {
        while (active) {
            delay(2_000)
            activeWord = if (activeStep?.kind in setOf(ThoughtStepKind.SEARCH, ThoughtStepKind.BROWSE)) {
                SEARCH_ACTIVE_WORDS.random()
            } else {
                THINKING_ACTIVE_WORDS.random()
            }
        }
    }
    val transition = rememberInfiniteTransition(label = "thoughtEntryPulse")
    val pulse by transition.animateFloat(
        initialValue = 0.42f,
        targetValue = 0.98f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "thoughtEntryPulseAlpha"
    )
    val tint = MaterialTheme.colorScheme.primary.copy(alpha = if (active) pulse else 0.72f)
    val label = when {
        active && activeStep?.kind in setOf(ThoughtStepKind.SEARCH, ThoughtStepKind.BROWSE) ->
            activeWord
        active -> activeWord
        searchLikeCount > 0 -> "思考 · 搜索"
        else -> "思考"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 7.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (activeStep?.kind in setOf(ThoughtStepKind.SEARCH, ThoughtStepKind.BROWSE) || (!active && searchLikeCount > 0)) {
            Icon(
                HugeIcons.Search01,
                null,
                modifier = Modifier.size(15.dp),
                tint = tint
            )
        } else {
            Box(
                modifier = Modifier
                    .size(if (active) (4.5f + pulse * 2.2f).dp else 5.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(tint)
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            label,
            modifier = if (active) Modifier.shimmer() else Modifier,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = fontFamily,
                fontSize = scaledSp(14.1f, fontSizePercent),
                lineHeight = scaledSp(18.4f, fontSizePercent),
                fontWeight = FontWeight.Medium
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                alpha = if (active) 0.62f + pulse * 0.28f else 0.82f
            )
        )
        Spacer(Modifier.width(3.dp))
        Icon(
            HugeIcons.ArrowRight01,
            null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.52f)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThoughtProcessSheet(
    steps: List<ThoughtTimelineStep>,
    brand: ModelBrand,
    fontFamily: FontFamily,
    fontSizePercent: Int,
    onSourceClick: (ParsedSource) -> Unit,
    onDismiss: () -> Unit
) {
    val active = steps.any { it.active }
    var page by remember(steps) { mutableStateOf(if (active) 1 else 0) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.78f)
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BrandIcon(brand = brand, size = 26.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    if (page == 0) "概要" else "完整记录",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                    Icon(
                        HugeIcons.Cancel01,
                        null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = page == 0,
                    onClick = { page = 0 },
                    label = { Text("概要") },
                    shape = RoundedCornerShape(999.dp)
                )
                FilterChip(
                    selected = page == 1,
                    onClick = { page = 1 },
                    label = { Text("完整记录") },
                    shape = RoundedCornerShape(999.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (page == 0) {
                    ThoughtSummaryContent(
                        steps = steps,
                        fontFamily = fontFamily,
                        fontSizePercent = fontSizePercent,
                        onSourceClick = onSourceClick
                    )
                } else {
                    ThoughtFullContent(
                        steps = steps,
                        fontFamily = fontFamily,
                        fontSizePercent = fontSizePercent,
                        onSourceClick = onSourceClick
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun ThoughtSummaryContent(
    steps: List<ThoughtTimelineStep>,
    fontFamily: FontFamily,
    fontSizePercent: Int,
    onSourceClick: (ParsedSource) -> Unit
) {
    val summaryLines = remember(steps) { buildThoughtSummaryLines(steps) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        summaryLines.forEach { line ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .size(4.5.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.76f))
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    line,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = fontFamily,
                        fontSize = scaledSp(14.4f, fontSizePercent),
                        lineHeight = scaledSp(21.5f, fontSizePercent)
                    ),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)
                )
            }
        }
        val sources = remember(steps) { steps.flatMap { it.sources }.distinctBy { it.url }.take(6) }
        if (sources.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(
                "Sources",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = fontFamily,
                    fontSize = scaledSp(13.2f, fontSizePercent),
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
            )
            sources.forEach { source ->
                SourcePreviewCard(
                    source = source,
                    fontFamily = fontFamily,
                    fontSizePercent = fontSizePercent,
                    onClick = { onSourceClick(source) }
                )
            }
        }
    }
}

@Composable
private fun ThoughtFullContent(
    steps: List<ThoughtTimelineStep>,
    fontFamily: FontFamily,
    fontSizePercent: Int,
    onSourceClick: (ParsedSource) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
        steps.forEachIndexed { index, step ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ThoughtStepMiniIcon(step = step)
                    Spacer(Modifier.width(9.dp))
                    Text(
                        step.title,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = fontFamily,
                            fontSize = scaledSp(14.7f, fontSizePercent),
                            lineHeight = scaledSp(20.2f, fontSizePercent),
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (step.detail.isNotBlank()) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            step.detail,
                            maxLines = 1,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = fontFamily,
                                fontSize = scaledSp(11.5f, fontSizePercent)
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f)
                        )
                    }
                }
                if (step.content.isNotBlank()) {
                    SelectionContainer {
                        Text(
                            step.content.trim(),
                            modifier = Modifier.padding(start = 27.dp),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = fontFamily,
                                fontSize = scaledSp(13.7f, fontSizePercent),
                                lineHeight = scaledSp(20.7f, fontSizePercent)
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.88f)
                        )
                    }
                } else if (step.active) {
                    Text(
                        "正在等待模型返回思考内容；收到后会实时追加。",
                        modifier = Modifier.padding(start = 27.dp),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = fontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f)
                    )
                }
                step.sources.take(8).forEach { source ->
                    SourcePreviewCard(
                        source = source,
                        fontFamily = fontFamily,
                        fontSizePercent = fontSizePercent,
                        modifier = Modifier.padding(start = 27.dp),
                        expandedText = true,
                        onClick = { onSourceClick(source) }
                    )
                }
                if (index != steps.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 27.dp, top = 2.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ThoughtStepMiniIcon(step: ThoughtTimelineStep) {
    val color = MaterialTheme.colorScheme.primary.copy(alpha = if (step.active) 0.86f else 0.68f)
    Box(
        modifier = Modifier.size(18.dp),
        contentAlignment = Alignment.Center
    ) {
        when (step.kind) {
            ThoughtStepKind.THINK -> Box(
                modifier = Modifier
                    .size(5.5.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(color)
            )
            ThoughtStepKind.SEARCH -> Icon(HugeIcons.Search01, null, modifier = Modifier.size(15.dp), tint = color)
            ThoughtStepKind.BROWSE -> Icon(HugeIcons.LanguageCircle, null, modifier = Modifier.size(15.dp), tint = color)
            ThoughtStepKind.TOOL -> Icon(HugeIcons.Idea01, null, modifier = Modifier.size(14.dp), tint = color)
        }
    }
}

@Composable
private fun SourcePreviewCard(
    source: ParsedSource,
    fontFamily: FontFamily,
    fontSizePercent: Int,
    modifier: Modifier = Modifier,
    expandedText: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.64f)),
                contentAlignment = Alignment.Center
            ) {
                SourceIcon(domain = source.domain, fontFamily = fontFamily, modifier = Modifier.size(27.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    source.title.ifBlank { source.domain.ifBlank { source.url } },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = fontFamily,
                        fontSize = scaledSp(13.5f, fontSizePercent),
                        lineHeight = scaledSp(18.5f, fontSizePercent),
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)
                )
                Text(
                    listOf(source.domain.takeIf { it.isNotBlank() }, source.url.takeIf { it.isNotBlank() })
                        .filterNotNull()
                        .joinToString(" · ")
                        .ifBlank { source.url.ifBlank { source.domain } },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = fontFamily,
                        fontSize = scaledSp(11.4f, fontSizePercent)
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                )
                if (source.text.isNotBlank()) {
                    Text(
                        source.text,
                        maxLines = if (expandedText) 7 else 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = fontFamily,
                            fontSize = scaledSp(12.2f, fontSizePercent),
                            lineHeight = scaledSp(17f, fontSizePercent)
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f)
                    )
                }
            }
        }
    }
}

private fun buildThoughtSummaryLines(steps: List<ThoughtTimelineStep>): List<String> =
    steps.mapNotNull { step ->
        when (step.kind) {
            ThoughtStepKind.THINK -> {
                val line = firstMeaningfulThoughtLine(step.content)
                when {
                    line.isNotBlank() -> line
                    step.active -> "正在分析问题。"
                    step.title.isNotBlank() -> step.title
                    else -> null
                }
            }
            ThoughtStepKind.SEARCH -> buildString {
                append(step.title.replace("搜索网页：", "搜索："))
                val sourceCount = step.sources.size
                when {
                    sourceCount > 0 -> append("，找到 $sourceCount 个来源。")
                    step.detail.isNotBlank() -> append("，${step.detail}。")
                    step.active -> append("，正在检索。")
                }
            }
            ThoughtStepKind.BROWSE -> buildString {
                append(step.title.ifBlank { "阅读网页" })
                if (step.sources.isNotEmpty()) append("，记录了 ${step.sources.size} 个来源。")
            }
            ThoughtStepKind.TOOL -> step.title.ifBlank { "使用工具" }
        }?.compactStepTitle(110)
    }.ifEmpty { listOf("正在整理回答。") }

private fun firstMeaningfulThoughtLine(content: String): String =
    content
        .lineSequence()
        .map { it.trim().trimStart('-', '•', '*', '·', ' ', '\t') }
        .firstOrNull { line ->
            line.isNotBlank() &&
                !line.startsWith("服务：") &&
                !line.startsWith("关键词：") &&
                !line.startsWith("状态：")
        }
        .orEmpty()

private enum class ThoughtStepKind { THINK, SEARCH, BROWSE, TOOL }

private val THINKING_ACTIVE_WORDS = listOf(
    "思考中", "思索中", "考虑中", "斟酌中", "沉思中", "寻思中", "思量中", "凝思中",
    "琢磨中", "推敲中", "揣摩中", "酝酿中", "整理中", "判断中", "分析中", "权衡中",
    "复核中", "审视中", "校验中", "梳理中", "构思中", "筹思中", "参详中", "忖度中",
    "寻绎中", "沉吟中", "默想中", "静思中", "细想中", "盘算中", "拿捏中", "想一想",
    "想想中", "捋一捋", "理一理", "看一看", "判一判", "顾问中", "问策中", "谋定中",
    "思辨中", "考量中", "详察中", "推演中", "验算中", "比对中", "揆度中", "审题中",
    "参酌中", "凝神中", "深想中", "略作思量", "忖思中", "冥思中", "详思中", "审度中",
    "筹划中", "推求中", "掂量中", "较量中", "反思中", "回看中", "琢句中", "打腹稿",
    "拟答案", "寻章中", "酌句中", "取舍中", "研判中", "琢磨答案", "沉潜中", "凝虑中",
    "静候片刻", "且容思之", "容我斟酌", "稍作推敲", "且待片刻", "细细思量",
    "正在参详", "正在揣度", "正在推求", "正在琢句", "正在审题", "正在取舍"
)

private val SEARCH_ACTIVE_WORDS = listOf(
    "搜索中", "检索中", "查找中", "搜寻中", "查询中", "查证中", "核验中", "寻源中",
    "联网中", "搜罗中", "翻检中", "查阅中", "取证中", "找来源", "觅资料", "探查中",
    "巡检中", "溯源中", "找线索", "筛来源", "读网页", "看结果", "核来源", "查网页",
    "寻证中", "验来源", "搜资料", "翻资料", "寻网页", "查官网", "看来源", "读来源",
    "补检中", "复搜中", "细查中", "寻据中", "找证据", "查发布时间", "核日期", "筛网页",
    "比来源", "查原文", "阅网页", "探来源", "找官网", "读摘要", "查记录", "核事实"
)

private val WAITING_PHRASES = listOf(
    "心急吃不了热豆腐", "桥豆麻袋", "马上就好", "我捋一下", "稍等片刻", "容我看看",
    "先别急", "正在整理", "让我想想", "这就来", "稍作推敲", "且待片刻",
    "我在琢磨", "正在过一遍", "马上开口", "正在打腹稿", "先看清楚", "慢工出细活",
    "等我掂量下", "让我审一审", "正在排顺序", "正在校准", "正在归纳", "正在取舍",
    "我来判断", "先核一下", "正在组织语言", "答案在路上", "让我理清楚", "马上整理好",
    "别催别催", "马上", "且容思之", "容我斟酌", "小火慢炖", "再看一眼",
    "我先过筛", "正在对齐上下文", "正在补细节", "正在看重点", "让我抓重点", "正在压缩信息",
    "我在核对", "先稳住", "马上收束", "正在收口", "正在铺答案", "这一步很快",
    "正在接近答案", "让我再确认", "先把脉络顺好", "正在梳理脉络", "正在分层", "正在判轻重",
    "我在筛选", "先拎主线", "正在找主线", "马上给你", "正在定稿", "快好了",
    "让我定一定", "正在想措辞", "再给我两秒", "正在复核", "正在验算", "正在比对",
    "正在抽丝剥茧", "先看事实", "正在看上下文", "正在择要", "我来收拾一下", "正在收拾材料",
    "正在避坑", "先排除误差", "正在校验口径", "马上落笔", "正在开头", "正在想结构",
    "先把话说准", "正在把话说准", "正在找准角度", "马上成型", "正在成型", "正在落点",
    "给我一瞬", "且慢且慢", "稍安勿躁", "我再瞄一眼", "正在看有没有遗漏", "正在补缺口",
    "先对一下表", "正在对表", "马上讲清楚", "正在挑重点", "我在压缩废话", "正在去噪",
    "马上不绕弯", "正在准备正文", "正文快来了", "先让我确认边界", "正在确认边界", "马上回答"
)

private data class ThoughtTimelineStep(
    val kind: ThoughtStepKind,
    val title: String,
    val detail: String = "",
    val content: String = "",
    val sources: List<ParsedSource> = emptyList(),
    val active: Boolean = false,
    val previewLines: Int = 4
)

private fun buildThoughtTimelineSteps(reasoning: String, isStreaming: Boolean): List<ThoughtTimelineStep> {
    if (reasoning.isBlank()) {
        return if (isStreaming) {
            listOf(ThoughtTimelineStep(ThoughtStepKind.THINK, "正在思考", active = true))
        } else {
            emptyList()
        }
    }
    val steps = mutableListOf<ThoughtTimelineStep>()
    val blocks = cleanThoughtTimelineBlocks(reasoning)

    fun appendThought(rawBody: String, active: Boolean) {
        val body = cleanThoughtText(rawBody)
        if (body.isBlank() && !active) return
        steps += ThoughtTimelineStep(
            kind = ThoughtStepKind.THINK,
            title = if (active) "思考中" else "思考",
            detail = if (active) {
                if (body.isNotBlank()) "${body.length} 字" else ""
            } else {
                "${estimateBlockSeconds(body)} 秒"
            },
            content = body,
            active = active,
            previewLines = 5
        )
    }

    blocks.forEachIndexed { index, block ->
        val active = isStreaming && index == blocks.lastIndex
        when {
            block.startsWith("思考过程") || block.startsWith("正在思考") -> {
                appendThought(block, active)
            }
            block.startsWith("搜索网页") && (block.contains("模型请求") || block.contains("搜索计划")) -> {
                val queries = parseSearchSteps(block)
                if (queries.isEmpty()) {
                    steps += ThoughtTimelineStep(
                        kind = ThoughtStepKind.SEARCH,
                        title = "搜索",
                        content = block.removePrefix("搜索网页").trim(),
                        active = active,
                        previewLines = 3
                    )
                } else {
                    queries.forEachIndexed { queryIndex, query ->
                        steps += ThoughtTimelineStep(
                            kind = ThoughtStepKind.SEARCH,
                            title = "搜索：$query",
                            detail = "计划",
                            content = block.removePrefix("搜索网页").trim(),
                            active = active && queryIndex == queries.lastIndex,
                            previewLines = 3
                        )
                    }
                }
            }
            block.startsWith("搜索网页") -> {
                val sources = parseNetworkSources(block)
                val query = parseSearchSteps(block).firstOrNull()
                    ?: block.lines().firstOrNull { it.startsWith("关键词：") }?.removePrefix("关键词：")?.trim()
                    ?: "网页搜索"
                val status = block.lines().firstOrNull { it.startsWith("状态：") }
                    ?.removePrefix("状态：")
                    ?.trim()
                    .orEmpty()
                steps += ThoughtTimelineStep(
                    kind = ThoughtStepKind.SEARCH,
                    title = "搜索：$query",
                    detail = if (sources.isNotEmpty()) "共 ${sources.size} 条结果" else status.take(12),
                    content = block.removePrefix("搜索网页").trim(),
                    sources = sources.take(6),
                    active = active,
                    previewLines = 3
                )
            }
            block.startsWith("浏览网页") || block.startsWith("读取网页") -> {
                val sources = parseNetworkSources(block)
                steps += ThoughtTimelineStep(
                    kind = ThoughtStepKind.BROWSE,
                    title = if (sources.size <= 1) "查看网页" else "查看 ${sources.size} 个页面",
                    detail = sources.firstOrNull()?.domain.orEmpty(),
                    content = block.substringAfter('\n', "").trim(),
                    sources = sources.take(6),
                    active = active,
                    previewLines = 3
                )
            }
            block.startsWith("工具调用") ||
                block.startsWith("询问用户") ||
                block.startsWith("直接下载") ||
                block.startsWith("直接安装") ||
                block.startsWith("确认执行动作") -> {
                steps += buildToolTimelineStep(block, active)
            }
            else -> {
                appendThought(block, active)
            }
        }
    }
    if (isStreaming && steps.none { it.active }) {
        steps += ThoughtTimelineStep(ThoughtStepKind.THINK, "正在思考", active = true)
    }
    return steps.ifEmpty {
        listOf(ThoughtTimelineStep(ThoughtStepKind.THINK, if (isStreaming) "思考中" else "思考", content = reasoning.trim(), active = isStreaming))
    }
}

private fun buildThoughtTimelineSteps(parts: List<MessagePart>, isStreaming: Boolean): List<ThoughtTimelineStep> {
    val steps = parts.mapNotNull { part ->
        when (part) {
            is MessagePart.Reasoning -> {
                val body = cleanThoughtText(part.text)
                val active = part.finishedAt == null
                if (body.isBlank() && !active) return@mapNotNull null
	                ThoughtTimelineStep(
	                    kind = ThoughtStepKind.THINK,
	                    title = when {
	                        active && part.title.isNotBlank() -> part.title
	                        active -> "思考中"
	                        part.title.isNotBlank() -> part.title
	                        else -> "思考"
	                    },
                    detail = if (active && body.isNotBlank()) "${body.length} 字" else messagePartDurationLabel(part.createdAt, part.finishedAt),
                    content = body,
                    active = active,
                    previewLines = 5
                )
            }
            is MessagePart.Search -> {
                val sources = part.sources.mapIndexed { index, source -> source.toParsedSource(index) }
                val query = part.query.ifBlank { "网页搜索" }
                val browse = query.startsWith("浏览网页") ||
                    query.startsWith("读取网页") ||
                    part.content.startsWith("URL：") ||
                    part.content.startsWith("URL:")
                val active = part.finishedAt == null
                ThoughtTimelineStep(
                    kind = if (browse) ThoughtStepKind.BROWSE else ThoughtStepKind.SEARCH,
                    title = if (browse) {
                        "查看网页${sources.firstOrNull()?.domain?.takeIf { it.isNotBlank() }?.let { "：$it" }.orEmpty()}"
                    } else {
                        "搜索：${query.compactStepTitle()}"
                    },
                    detail = when {
                        sources.isNotEmpty() -> "共 ${sources.size} 条结果"
                        part.status.isNotBlank() -> part.status.take(12)
                        active -> "进行中"
                        else -> messagePartDurationLabel(part.createdAt, part.finishedAt)
                    },
                    content = part.content.ifBlank { part.status },
                    sources = sources.take(6),
                    active = active,
                    previewLines = 3
                )
            }
            is MessagePart.Tool -> {
                val active = part.finishedAt == null
                val title = when {
                    part.title.startsWith("询问用户") -> part.title
                    part.title.startsWith("直接下载") -> "准备下载"
                    part.title.startsWith("直接安装") -> "准备安装 Skill"
                    part.title.startsWith("确认执行动作") -> "执行已确认动作"
                    part.title.startsWith("工作目录") -> "读取工作目录"
                    part.title.startsWith("Skill") -> part.title
                    part.name.isNotBlank() -> "使用工具：${toolDisplayName(part.name)}"
                    part.title.isNotBlank() -> part.title
                    else -> "使用工具"
                }
                ThoughtTimelineStep(
                    kind = ThoughtStepKind.TOOL,
                    title = title,
                    detail = when {
                        part.status.isNotBlank() -> part.status.take(12)
                        active -> "进行中"
                        else -> messagePartDurationLabel(part.createdAt, part.finishedAt)
                    },
                    content = listOf(part.input, part.output).filter { it.isNotBlank() }.joinToString("\n\n"),
                    active = active,
                    previewLines = 3
                )
            }
            is MessagePart.Text,
            is MessagePart.Attachment -> null
        }
    }.filterNot { isHiddenProtocolTrace(it.content) || isHiddenProtocolTrace(it.title) }
    return steps.ifEmpty {
        if (isStreaming) listOf(ThoughtTimelineStep(ThoughtStepKind.THINK, "思考中", active = true)) else emptyList()
    }
}

private fun MessageSource.toParsedSource(index: Int): ParsedSource =
    ParsedSource(
        id = id.ifBlank { "${index + 1}" },
        title = title.ifBlank { domain.ifBlank { url } },
        url = url,
        domain = domain.ifBlank { urlDomain(url) },
        text = text
    )

private fun messagePartDurationLabel(startedAt: Long, finishedAt: Long?): String {
    val durationMs = ((finishedAt ?: System.currentTimeMillis()) - startedAt).coerceAtLeast(0L)
    val seconds = (durationMs / 1000f).coerceAtLeast(0.1f)
    return if (seconds < 10f) {
        "${String.format(java.util.Locale.US, "%.1f", seconds)} 秒"
    } else {
        "${seconds.toInt()} 秒"
    }
}

private fun String.compactStepTitle(maxLength: Int = 42): String {
    val clean = replace(Regex("""\s+"""), " ").trim()
    return if (clean.length <= maxLength) clean else clean.take(maxLength - 1) + "…"
}

private fun cleanThoughtTimelineBlocks(reasoning: String): List<String> =
    reasoning
        .split(Regex("""\n{2,}"""))
        .mapNotNull { raw ->
            val block = raw.trim()
            when {
                block.isBlank() -> null
                isHiddenProtocolTrace(block) -> null
                else -> block
            }
        }

private fun isHiddenProtocolTrace(block: String): Boolean {
    val lower = block.lowercase()
    return block.startsWith("工具协议") ||
        block.startsWith("Tool protocol", ignoreCase = true) ||
        "openai tools" in lower ||
        "不接受 openai tools" in lower ||
        "compatible search" in lower
}

private fun cleanThoughtText(text: String): String =
    text.trim()
        .removePrefix("思考过程")
        .removePrefix("正在思考")
        .trim()
        .trimStart('：', ':')
        .trim()

private fun buildToolTimelineStep(block: String, active: Boolean): ThoughtTimelineStep {
    val name = block.lines()
        .firstOrNull { it.startsWith("名称：") || it.startsWith("工具：") }
        ?.substringAfter('：')
        ?.trim()
        .orEmpty()
    val question = block.lines()
        .firstOrNull { it.startsWith("问题：") }
        ?.removePrefix("问题：")
        ?.trim()
        .orEmpty()
    val title = when {
        block.startsWith("询问用户") -> "询问用户${question.takeIf { it.isNotBlank() }?.let { "：$it" }.orEmpty()}"
        block.startsWith("直接下载") -> "准备下载"
        block.startsWith("直接安装") -> "准备安装 Skill"
        block.startsWith("确认执行动作") -> "执行已确认动作"
        name.isNotBlank() -> "使用工具：${toolDisplayName(name)}"
        else -> "使用工具"
    }
    val status = block.lines()
        .firstOrNull { it.startsWith("状态：") }
        ?.removePrefix("状态：")
        ?.trim()
        .orEmpty()
    return ThoughtTimelineStep(
        kind = ThoughtStepKind.TOOL,
        title = title,
        detail = status.take(12),
        content = block.substringAfter('\n', "").trim(),
        active = active,
        previewLines = 3
    )
}

private fun toolDisplayName(name: String): String = when (name) {
    "search_web" -> "搜索网页"
    "scrape_web" -> "读取网页"
    "memory_tool" -> "记忆"
    "get_time_info" -> "时间"
    "clipboard_tool" -> "剪贴板"
    "text_to_speech" -> "朗读"
    "eval_javascript" -> "JavaScript"
    "use_skill" -> "Skill"
    "ask_user" -> "询问用户"
    else -> name
}

private fun estimateBlockSeconds(text: String): String {
    val value = (text.length / 140f).coerceAtLeast(0.3f).coerceAtMost(12f)
    return String.format(java.util.Locale.US, "%.1f", value)
}

private fun estimateThinkingSeconds(reasoning: String, isStreaming: Boolean): Int {
    val blocks = cleanThoughtTimelineBlocks(reasoning)
    val thoughtChars = blocks
        .filterNot { it.startsWith("搜索网页") || it.startsWith("浏览网页") || it.startsWith("读取网页") || it.startsWith("工具调用") }
        .sumOf { cleanThoughtText(it).length }
    val base = ((thoughtChars + 179) / 180).coerceAtLeast(if (isStreaming) 1 else 0)
    val searchBonus = blocks.flatMap { parseSearchSteps(it) }.distinctBy { it.lowercase() }.size
    return (base + searchBonus).coerceIn(0, 99)
}

@Composable
private fun ThoughtChainCollapseRow(
    expanded: Boolean,
    hiddenStepCount: Int,
    fontFamily: FontFamily,
    fontSizePercent: Int,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.width(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (expanded) HugeIcons.ArrowUp01 else HugeIcons.ArrowDown01,
                null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.84f)
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            if (expanded) "收起" else "再显示 $hiddenStepCount 步",
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = fontFamily,
                fontSize = scaledSp(14.2f, fontSizePercent),
                fontWeight = FontWeight.SemiBold
            ),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)
        )
    }
}

@Composable
private fun ThoughtTimeline(
    steps: List<ThoughtTimelineStep>,
    fontFamily: FontFamily,
    fontSizePercent: Int,
    inputFocused: Boolean,
    onSourceClick: (ParsedSource) -> Unit
) {
    val lineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                if (steps.size > 1) {
                    val x = 12.dp.toPx()
                    val top = 20.dp.toPx()
                    val bottom = (size.height - 20.dp.toPx()).coerceAtLeast(top)
                    drawLine(
                        color = lineColor,
                        start = Offset(x, top),
                        end = Offset(x, bottom),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }
    ) {
        Column {
            steps.forEachIndexed { index, step ->
                ThoughtTimelineRow(
                    step = step,
                    isLast = index == steps.lastIndex,
                    fontFamily = fontFamily,
                    fontSizePercent = fontSizePercent,
                    inputFocused = inputFocused,
                    onSourceClick = onSourceClick
                )
            }
        }
    }
}

@Composable
private fun ThoughtTimelineRow(
    step: ThoughtTimelineStep,
    isLast: Boolean,
    fontFamily: FontFamily,
    fontSizePercent: Int,
    inputFocused: Boolean,
    onSourceClick: (ParsedSource) -> Unit
) {
    var expanded by remember(step.title, step.content, step.sources) {
        mutableStateOf(step.kind in setOf(ThoughtStepKind.SEARCH, ThoughtStepKind.BROWSE) && step.sources.isNotEmpty())
    }
    val canShowContent = step.content.isNotBlank() || step.sources.isNotEmpty()
    val previewReasoning = step.kind == ThoughtStepKind.THINK && step.active && step.content.isNotBlank() && !expanded
    val contentVisible = expanded || previewReasoning
    val pulse = rememberInfiniteTransition(label = "thoughtStepPulse")
    val alpha by pulse.animateFloat(
        initialValue = 0.44f,
        targetValue = 0.96f,
        animationSpec = infiniteRepeatable(tween(860, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "thoughtStepAlpha"
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(enabled = canShowContent) { expanded = !expanded }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StepIconSlot(step = step, activeAlpha = alpha)
            Spacer(Modifier.width(8.dp))
            Text(
                step.title,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = fontFamily,
                    fontSize = scaledSp(14.4f, fontSizePercent),
                    lineHeight = scaledSp(19.8f, fontSizePercent),
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                    alpha = if (step.active && inputFocused) 0.7f + alpha * 0.25f else 0.9f
                )
            )
            if (step.detail.isNotBlank() && step.sources.isEmpty()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    step.detail,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = fontFamily,
                        fontSize = scaledSp(11.8f, fontSizePercent)
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f)
                )
            }
            if (canShowContent) {
                Spacer(Modifier.width(5.dp))
                Icon(
                    if (expanded) HugeIcons.ArrowUp01 else HugeIcons.ArrowDown01,
                    null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f)
                )
            }
        }
        AnimatedVisibility(
            visible = contentVisible,
            enter = expandVertically(tween(180, easing = FastOutSlowInEasing)) + fadeIn(tween(120)),
            exit = shrinkVertically(tween(130, easing = FastOutSlowInEasing)) + fadeOut(tween(90))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 32.dp, top = 2.dp, bottom = 8.dp)
            ) {
                when {
                    step.sources.isNotEmpty() -> SearchStepSummary(
                        sources = step.sources,
                        fontFamily = fontFamily,
                        fontSizePercent = fontSizePercent,
                        onSourceClick = onSourceClick
                    )
                    step.content.isNotBlank() -> ReasoningStepContent(
                        content = step.content,
                        preview = previewReasoning,
                        fontFamily = fontFamily,
                        fontSizePercent = fontSizePercent
                    )
                }
            }
        }
    }
}

@Composable
private fun StepIconSlot(
    step: ThoughtTimelineStep,
    activeAlpha: Float
) {
    Box(
        modifier = Modifier.width(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.dp, MaterialTheme.colorScheme.surface.copy(alpha = 0.75f), RoundedCornerShape(999.dp)),
            contentAlignment = Alignment.Center
        ) {
            when (step.kind) {
                ThoughtStepKind.THINK -> Box(
                    modifier = Modifier
                        .size(if (step.active) (8f + activeAlpha * 4f).dp else 8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = if (step.active) activeAlpha else 0.7f))
                )
                ThoughtStepKind.SEARCH -> Icon(HugeIcons.Search01, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f))
                ThoughtStepKind.BROWSE -> Icon(HugeIcons.LanguageCircle, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f))
                ThoughtStepKind.TOOL -> Icon(HugeIcons.Idea01, null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f))
            }
        }
    }
}

@Composable
private fun SearchStepSummary(
    sources: List<ParsedSource>,
    fontFamily: FontFamily,
    fontSizePercent: Int,
    onSourceClick: (ParsedSource) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.42f))
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SourceIconPile(
                sources = sources.take(5),
                fontFamily = fontFamily,
                onSourceClick = onSourceClick
            )
            Spacer(Modifier.width(10.dp))
            Text(
                "共 ${sources.size} 条结果",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = fontFamily,
                    fontSize = scaledSp(13.2f, fontSizePercent),
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)
            )
        }
        sources.firstOrNull()?.let { first ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSourceClick(first) }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SourceIcon(first.domain, fontFamily, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    first.title.ifBlank { first.domain },
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = fontFamily,
                        fontSize = scaledSp(12.3f, fontSizePercent)
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f)
                )
            }
        }
    }
}

@Composable
private fun ReasoningStepContent(
    content: String,
    preview: Boolean,
    fontFamily: FontFamily,
    fontSizePercent: Int
) {
    val scrollState = rememberScrollState()
    LaunchedEffect(content, preview) {
        if (preview) {
            delay(40)
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.40f),
        tonalElevation = 0.dp
    ) {
        val contentModifier = Modifier
            .fillMaxWidth()
            .let { modifier ->
                if (preview) {
                    modifier
                        .graphicsLayer { alpha = 0.99f }
                        .drawWithCache {
                            val fadePx = 34.dp.toPx()
                            val safeHeight = size.height.coerceAtLeast(1f)
                            val brush = Brush.verticalGradient(
                                startY = 0f,
                                endY = safeHeight,
                                colorStops = arrayOf(
                                    0.0f to Color.Transparent,
                                    (fadePx / safeHeight).coerceIn(0f, 1f) to Color.Black,
                                    (1f - fadePx / safeHeight).coerceIn(0f, 1f) to Color.Black,
                                    1.0f to Color.Transparent
                                )
                            )
                            onDrawWithContent {
                                drawContent()
                                drawRect(
                                    brush = brush,
                                    size = Size(size.width, safeHeight),
                                    blendMode = BlendMode.DstIn
                                )
                            }
                        }
                        .heightIn(max = 100.dp)
                        .verticalScroll(scrollState)
                } else {
                    modifier
                }
            }
        SelectionContainer {
            Text(
                content.trim(),
                modifier = contentModifier.padding(horizontal = 10.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = fontFamily,
                    fontSize = scaledSp(13.6f, fontSizePercent),
                    lineHeight = scaledSp(20.5f, fontSizePercent)
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.84f)
            )
        }
    }
}

@Composable
private fun CompactSourceList(
    sources: List<ParsedSource>,
    fontFamily: FontFamily,
    fontSizePercent: Int,
    onSourceClick: (ParsedSource) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        sources.take(6).forEach { source ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.42f))
                    .clickable { onSourceClick(source) }
                    .padding(horizontal = 9.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SourceIcon(domain = source.domain, fontFamily = fontFamily, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        source.title.ifBlank { source.domain },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = fontFamily,
                            fontSize = scaledSp(12.8f, fontSizePercent),
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f)
                    )
                    Text(
                        source.domain,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = fontFamily,
                            fontSize = scaledSp(11.2f, fontSizePercent)
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SourceDetailSheet(
    source: ParsedSource,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.82f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SourceIcon(source.domain, FontFamily.SansSerif, Modifier.size(32.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        source.title.ifBlank { source.domain },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        source.domain,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (source.text.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.44f)
                ) {
                    SelectionContainer {
                        Text(
                            source.text,
                            modifier = Modifier.padding(14.dp),
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
                        )
                    }
                }
            }
            Text(
                source.url,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(source.url))) } },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("用浏览器打开")
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ThinkingFlowBlock(
    title: String,
    subtitle: String?,
    content: String,
    expandedInitially: Boolean,
    fontFamily: FontFamily,
    fontSizePercent: Int,
    isNetwork: Boolean = false,
    isActive: Boolean = false
) {
    var expanded by remember(content, expandedInitially) { mutableStateOf(expandedInitially) }
    val headerSources = remember(content, isNetwork) {
        if (isNetwork) parseNetworkSources(content).take(4) else emptyList()
    }
    val pulse = rememberInfiniteTransition(label = "thinkingPulse")
    val activeAlpha by pulse.animateFloat(
        initialValue = 0.46f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(820, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "thinkingPulseAlpha"
    )
    val activeScale by pulse.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(820, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "thinkingPulseScale"
    )
    val lineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.18f)
    val dotColor = MaterialTheme.colorScheme.primary.copy(alpha = if (isActive) activeAlpha else 0.62f)
    val panelColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
    val shortContent = content.length < 90 && content.lines().size <= 3
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 9.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(panelColor)
            .clickable(enabled = content.isNotBlank()) { expanded = !expanded }
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Box(
            modifier = Modifier
                .width(18.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 13.dp)
                    .width(1.dp)
                    .height(
                        when {
                            expanded && content.isNotBlank() && shortContent -> 34.dp
                            expanded && content.isNotBlank() -> 64.dp
                            else -> 28.dp
                        }
                    )
                    .background(lineColor, RoundedCornerShape(999.dp))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .size((if (isActive) 8.5f * activeScale else 8f).dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(dotColor)
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = fontFamily,
                        fontSize = scaledSp(15.2f, fontSizePercent),
                        lineHeight = scaledSp(20f, fontSizePercent),
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.92f)
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = fontFamily,
                            fontSize = scaledSp(12.4f, fontSizePercent)
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f)
                    )
                    Spacer(Modifier.width(4.dp))
                }
                if (headerSources.isNotEmpty()) {
                    SourceIconPile(sources = headerSources, fontFamily = fontFamily)
                    Spacer(Modifier.width(5.dp))
                }
                if (content.isNotBlank()) {
                    Icon(
                        if (expanded) HugeIcons.ArrowUp01 else HugeIcons.ArrowDown01,
                        null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f)
                    )
                }
            }
            AnimatedVisibility(
                visible = expanded && content.isNotBlank(),
                enter = expandVertically(animationSpec = tween(220, easing = FastOutSlowInEasing)) + fadeIn(tween(140)),
                exit = shrinkVertically(animationSpec = tween(160, easing = FastOutSlowInEasing)) + fadeOut(tween(100))
            ) {
                Column(Modifier.padding(top = 8.dp)) {
                    if (isNetwork) {
                        NetworkSourceList(content, fontFamily, fontSizePercent)
                    } else {
                        SelectionContainer {
                            MarkdownInlineText(
                                text = content.trim(),
                                textColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.88f),
                                fontFamily = fontFamily,
                                fontSizePercent = fontSizePercent,
                                baseFontSizeSp = 14.2f,
                                lineHeightSp = 22f
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NetworkSourceList(content: String, fontFamily: FontFamily, fontSizePercent: Int) {
    val context = LocalContext.current
    val sources = remember(content) { parseNetworkSources(content) }
    val queries = remember(content) { parseSearchSteps(content) }
    val service = remember(content) {
        content.lines().firstOrNull { it.startsWith("服务：") }?.removePrefix("服务：")?.trim().orEmpty()
    }
    val hitCount = remember(content) {
        Regex("""命中：\s*(\d+)""").find(content)?.groupValues?.getOrNull(1).orEmpty()
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (service.isNotBlank() || hitCount.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.54f))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    HugeIcons.LanguageCircle,
                    null,
                    modifier = Modifier.size(15.dp),
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.76f)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    listOf(
                        service.takeIf { it.isNotBlank() },
                        hitCount.takeIf { it.isNotBlank() }?.let { "$it 个来源" }
                    ).filterNotNull().joinToString(" · "),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = fontFamily,
                        fontSize = scaledSp(13.4f, fontSizePercent),
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f)
                )
            }
        }
        queries.take(4).forEachIndexed { index, query ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(if (index == 0) 7.5.dp else 7.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = if (index == 0) 0.62f else 0.44f))
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    "搜索网页：$query",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = fontFamily,
                        fontSize = scaledSp(13.8f, fontSizePercent),
                        lineHeight = scaledSp(18.5f, fontSizePercent),
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.86f)
                )
            }
        }
        if (sources.isEmpty()) {
            SelectionContainer {
                Text(
                    content.trim()
                        .lineSequence()
                        .filterNot { line -> queries.any { query -> line.contains(query) && line.contains("搜索网页") } }
                        .joinToString("\n")
                        .trim()
                        .ifBlank { "没有拿到可用的网页来源。" },
                    style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = fontFamily,
                            fontSize = scaledSp(14f, fontSizePercent),
                            lineHeight = scaledSp(21f, fontSizePercent)
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.86f)
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.48f))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SourceIconPile(sources = sources.take(5), fontFamily = fontFamily)
                Spacer(Modifier.width(9.dp))
                Text(
                    sources.firstOrNull()?.title?.ifBlank { sources.firstOrNull()?.domain.orEmpty() }.orEmpty(),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = fontFamily,
                        fontSize = scaledSp(13.8f, fontSizePercent),
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
                )
                if (sources.size > 1) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "+${sources.size - 1}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = fontFamily,
                            fontSize = scaledSp(11.6f, fontSizePercent),
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                    )
                }
            }
            sources.take(3).forEach { source ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(source.url)))
                            }
                        }
                        .padding(horizontal = 3.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SourceIcon(domain = source.domain, fontFamily = fontFamily, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        source.title.ifBlank { source.domain },
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = fontFamily,
                            fontSize = scaledSp(12.8f, fontSizePercent),
                            lineHeight = scaledSp(17f, fontSizePercent)
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SourceIconPile(
    sources: List<ParsedSource>,
    fontFamily: FontFamily,
    onSourceClick: ((ParsedSource) -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .width((22 + (sources.size.coerceAtLeast(1) - 1) * 13).dp)
            .height(24.dp)
    ) {
        sources.forEachIndexed { index, source ->
            SourceIcon(
                domain = source.domain,
                fontFamily = fontFamily,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = (index * 13).dp)
                    .then(if (onSourceClick != null) Modifier.clickable { onSourceClick(source) } else Modifier)
                    .size(22.dp)
            )
        }
    }
}

@Composable
private fun SourceIcon(domain: String, fontFamily: FontFamily, modifier: Modifier = Modifier) {
    val cleanDomain = remember(domain) {
        domain.lowercase()
            .removePrefix("www.")
            .replace(Regex("""[^a-z0-9.-]"""), "")
            .ifBlank { "web" }
    }
    val seed = kotlin.math.abs(domain.hashCode())
    val colors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.error,
        MaterialTheme.colorScheme.onSurfaceVariant
    )
    val color = colors[seed % colors.size]
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.16f))
            .border(0.8.dp, MaterialTheme.colorScheme.background.copy(alpha = 0.72f), RoundedCornerShape(999.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = cleanDomain.firstOrNull()?.uppercaseChar()?.toString() ?: "W",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = color,
            fontFamily = fontFamily
        )
        val faviconUrl = remember(cleanDomain) {
            "https://icons.duckduckgo.com/ip3/$cleanDomain.ico"
        }
        AsyncImage(
            model = faviconUrl,
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        )
    }
}

@Composable
fun MarkdownText(
    markdown: String,
    textColor: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified
) {
    RichMessageText(
        markdown = markdown,
        textColor = textColor,
        fontFamily = FontFamily.SansSerif,
        fontSizePercent = 100,
        enableLatex = true
    )
}

@Composable
fun RichMessageText(
    markdown: String,
    textColor: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified,
    fontFamily: FontFamily,
    fontSizePercent: Int,
    enableLatex: Boolean
) {
    if (markdown.isBlank()) return
    val normalizedMarkdown = remember(markdown) { normalizeMarkdownForChat(markdown) }
    val bodyColor = if (textColor != androidx.compose.ui.graphics.Color.Unspecified) {
        textColor
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val richBlocks = remember(normalizedMarkdown) { splitRichBlocks(normalizedMarkdown) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        richBlocks.forEach { block ->
            when (block) {
                is RichBlock.Code -> CodeBlockCard(
                    language = block.language,
                    code = block.code,
                    fontSizePercent = fontSizePercent
                )
                is RichBlock.Math -> MathBlock(
                    latex = block.latex,
                    enableLatex = enableLatex,
                    fontSizePercent = fontSizePercent
                )
                is RichBlock.Table -> MarkdownTableBlock(
                    rows = block.rows,
                    fontFamily = fontFamily,
                    fontSizePercent = fontSizePercent
                )
                is RichBlock.Markdown -> SmartMarkdownBlock(
                    text = block.text,
                    textColor = bodyColor,
                    fontFamily = fontFamily,
                    fontSizePercent = fontSizePercent
                )
            }
        }
        UrlChips(normalizedMarkdown)
    }
}

@Composable
private fun SmartMarkdownBlock(
    text: String,
    textColor: Color,
    fontFamily: FontFamily,
    fontSizePercent: Int
) {
    val chunks = remember(text) { splitMarkdownChunks(text) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        chunks.forEach { chunk ->
            when (chunk) {
                is MarkdownChunk.Heading -> MarkdownInlineText(
                    text = chunk.text,
                    textColor = textColor,
                    fontFamily = fontFamily,
                    fontSizePercent = fontSizePercent,
                    baseFontSizeSp = when (chunk.level) {
                        1 -> 20f
                        2 -> 18.4f
                        else -> 16.8f
                    },
                    lineHeightSp = when (chunk.level) {
                        1 -> 27f
                        2 -> 25f
                        else -> 23f
                    },
                    fontWeight = FontWeight.SemiBold
                )
                is MarkdownChunk.Task -> Row(
                    modifier = Modifier.padding(start = (chunk.level * 16).dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .size(17.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(
                                if (chunk.checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                else Color.Transparent
                            )
                            .border(
                                1.1.dp,
                                if (chunk.checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)
                                else textColor.copy(alpha = 0.42f),
                                RoundedCornerShape(5.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (chunk.checked) {
                            Icon(
                                HugeIcons.Tick01,
                                null,
                                modifier = Modifier.size(13.dp),
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.82f)
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    SelectionContainer {
                        MarkdownInlineText(chunk.text, textColor, fontFamily, fontSizePercent)
                    }
                }
                is MarkdownChunk.Bullet -> Row(
                    modifier = Modifier.padding(start = (chunk.level * 16).dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .width(17.dp)
                            .padding(top = 9.dp),
                        contentAlignment = Alignment.TopStart
                    ) {
                        Box(
                            modifier = Modifier
                                .size(4.5.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(textColor.copy(alpha = 0.86f))
                        )
                    }
                    SelectionContainer {
                        MarkdownInlineText(chunk.text, textColor, fontFamily, fontSizePercent)
                    }
                }
                is MarkdownChunk.Numbered -> Row(
                    modifier = Modifier.padding(start = (chunk.level * 16).dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        "${chunk.number}.",
                        modifier = Modifier.width(30.dp),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = fontFamily,
                            fontSize = scaledSp(16.6f, fontSizePercent),
                            lineHeight = scaledSp(25.5f, fontSizePercent),
                            fontWeight = FontWeight.Medium
                        ),
                        color = textColor
                    )
                    SelectionContainer {
                        MarkdownInlineText(chunk.text, textColor, fontFamily, fontSizePercent)
                    }
                }
                is MarkdownChunk.Quote -> Row(
                    modifier = Modifier.padding(start = ((chunk.level - 1).coerceAtLeast(0) * 14).dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 3.dp)
                            .width(4.dp)
                            .heightIn(min = 34.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.34f))
                    )
                    Spacer(Modifier.width(12.dp))
                    SelectionContainer {
                        MarkdownInlineText(
                            chunk.text,
                            textColor.copy(alpha = 0.88f),
                            fontFamily,
                            fontSizePercent
                        )
                    }
                }
                is MarkdownChunk.Image -> AsyncImage(
                    model = chunk.url,
                    contentDescription = chunk.alt.ifBlank { null },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .clip(RoundedCornerShape(14.dp)),
                    contentScale = ContentScale.Fit
                )
                is MarkdownChunk.Paragraph -> SelectionContainer {
                    MarkdownInlineText(chunk.text, textColor, fontFamily, fontSizePercent)
                }
                MarkdownChunk.Divider -> HorizontalDivider(
                    modifier = Modifier.padding(vertical = 3.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
                )
            }
        }
    }
}

@Composable
private fun MarkdownInlineText(
    text: String,
    textColor: Color,
    fontFamily: FontFamily,
    fontSizePercent: Int,
    modifier: Modifier = Modifier.fillMaxWidth(),
    baseFontSizeSp: Float = 16.9f,
    lineHeightSp: Float = 27.2f,
    fontWeight: FontWeight = FontWeight.Normal,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip
) {
    val linkColor = MaterialTheme.colorScheme.primary
    val inlineText = remember(text, textColor, linkColor) {
        buildInlineMarkdownText(
            text = normalizeInlineMarkdown(text),
            textColor = textColor,
            linkColor = linkColor
        )
    }
    Text(
        text = inlineText,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium.copy(
            color = textColor,
            fontFamily = fontFamily,
            fontSize = scaledSp(baseFontSizeSp, fontSizePercent),
            lineHeight = scaledSp(lineHeightSp, fontSizePercent),
            fontWeight = fontWeight
        ),
        maxLines = maxLines,
        overflow = overflow
    )
}

private fun buildInlineMarkdownText(
    text: String,
    textColor: Color,
    linkColor: Color
): AnnotatedString = buildAnnotatedString {
    var index = 0

    fun appendUntil(nextIndex: Int) {
        if (nextIndex > index) append(text.substring(index, nextIndex))
        index = nextIndex
    }

    while (index < text.length) {
        val nextMarkers = listOf("***", "___", "**", "__", "~~", "`", "http://", "https://", "![", "[", "^", "~", "*", "_")
            .mapNotNull { marker ->
                val found = text.indexOf(marker, startIndex = index)
                if (found >= 0) found to marker else null
            }
        val nextMarker = nextMarkers.minByOrNull { it.first }
        if (nextMarker == null) {
            append(text.substring(index))
            index = text.length
            continue
        }
        val (markerIndex, marker) = nextMarker
        appendUntil(markerIndex)
        when (marker) {
            "***", "___" -> {
                val close = text.indexOf(marker, startIndex = index + 3)
                if (close > index + 3) {
                    withStyle(
                        SpanStyle(
                            fontWeight = FontWeight.SemiBold,
                            fontStyle = FontStyle.Italic,
                            color = textColor
                        )
                    ) {
                        append(text.substring(index + 3, close))
                    }
                    index = close + 3
                } else {
                    val end = text.indexOf('\n', startIndex = index + marker.length).let { if (it >= 0) it else text.length }
                    if (end > index + marker.length) {
                        withStyle(
                            SpanStyle(
                                fontWeight = FontWeight.SemiBold,
                                fontStyle = FontStyle.Italic,
                                color = textColor
                            )
                        ) {
                            append(trimUnmatchedInlineFallback(text.substring(index + marker.length, end), marker))
                        }
                        index = end
                    } else {
                        index += marker.length
                    }
                }
            }
            "**", "__" -> {
                val close = text.indexOf(marker, startIndex = index + 2)
                if (close > index + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = textColor)) {
                        append(text.substring(index + 2, close))
                    }
                    index = close + 2
                } else {
                    val end = text.indexOf('\n', startIndex = index + marker.length).let { if (it >= 0) it else text.length }
                    if (end > index + marker.length) {
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = textColor)) {
                            append(trimUnmatchedInlineFallback(text.substring(index + marker.length, end), marker))
                        }
                        index = end
                    } else {
                        index += marker.length
                    }
                }
            }
            "~~" -> {
                val close = text.indexOf(marker, startIndex = index + 2)
                if (close > index + 2) {
                    withStyle(
                        SpanStyle(
                            textDecoration = TextDecoration.LineThrough,
                            color = textColor.copy(alpha = 0.74f)
                        )
                    ) {
                        append(text.substring(index + 2, close))
                    }
                    index = close + 2
                } else {
                    append(marker)
                    index += marker.length
                }
            }
            "`" -> {
                val close = text.indexOf('`', startIndex = index + 1)
                if (close > index + 1) {
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            color = textColor,
                            background = textColor.copy(alpha = 0.08f)
                        )
                    ) {
                        append(text.substring(index + 1, close))
                    }
                    index = close + 1
                } else {
                    append('`')
                    index += 1
                }
            }
            "http://", "https://" -> {
                val end = text.indexOfAny(
                    charArrayOf(' ', '\n', '\t', '，', '。', '、', '）', ')', ']', '】'),
                    startIndex = index + marker.length
                ).let { if (it >= 0) it else text.length }
                val url = text.substring(index, end).trimEnd('.', ',', ';', ':')
                if (url.length > marker.length) {
                    withStyle(
                        SpanStyle(
                            color = linkColor,
                            textDecoration = TextDecoration.Underline,
                            fontWeight = FontWeight.Medium
                        )
                    ) {
                        append(url)
                    }
                    index += url.length
                } else {
                    append(marker)
                    index += marker.length
                }
            }
            "![" -> {
                val closeLabel = text.indexOf("](", startIndex = index + 2)
                val closeUrl = if (closeLabel >= 0) text.indexOf(')', startIndex = closeLabel + 2) else -1
                if (closeLabel > index + 2 && closeUrl > closeLabel + 2) {
                    val alt = text.substring(index + 2, closeLabel).trim().ifBlank { "图片" }
                    withStyle(
                        SpanStyle(
                            color = linkColor,
                            fontWeight = FontWeight.Medium
                        )
                    ) {
                        append("[$alt]")
                    }
                    index = closeUrl + 1
                } else {
                    append("![")
                    index += 2
                }
            }
            "[" -> {
                val closeLabel = text.indexOf("](", startIndex = index + 1)
                val closeUrl = if (closeLabel >= 0) text.indexOf(')', startIndex = closeLabel + 2) else -1
                if (closeLabel > index + 1 && closeUrl > closeLabel + 2) {
                    withStyle(
                        SpanStyle(
                            color = linkColor,
                            textDecoration = TextDecoration.Underline,
                            fontWeight = FontWeight.Medium
                        )
                    ) {
                        append(text.substring(index + 1, closeLabel))
                    }
                    index = closeUrl + 1
                } else {
                    append('[')
                    index += 1
                }
            }
            "^" -> {
                val close = text.indexOf('^', startIndex = index + 1)
                if (close > index + 1) {
                    withStyle(
                        SpanStyle(
                            baselineShift = BaselineShift.Superscript,
                            color = textColor
                        )
                    ) {
                        append(text.substring(index + 1, close))
                    }
                    index = close + 1
                } else {
                    append('^')
                    index += 1
                }
            }
            "~" -> {
                val close = text.indexOf('~', startIndex = index + 1)
                val isStrikeMarker = index + 1 < text.length && text[index + 1] == '~'
                if (!isStrikeMarker && close > index + 1) {
                    withStyle(
                        SpanStyle(
                            baselineShift = BaselineShift.Subscript,
                            color = textColor
                        )
                    ) {
                        append(text.substring(index + 1, close))
                    }
                    index = close + 1
                } else {
                    append('~')
                    index += 1
                }
            }
            "*", "_" -> {
                val isDoubleMarker = index + 1 < text.length && text[index + 1].toString() == marker
                val isMarkdownWordMarker = marker == "_" &&
                    index > 0 &&
                    index + 1 < text.length &&
                    text[index - 1].isLetterOrDigit() &&
                    text[index + 1].isLetterOrDigit()
                val close = if (!isDoubleMarker && !isMarkdownWordMarker) {
                    text.indexOf(marker, startIndex = index + 1)
                } else {
                    -1
                }
                if (close > index + 1) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = textColor)) {
                        append(text.substring(index + 1, close))
                    }
                    index = close + 1
                } else {
                    if (shouldDropUnmatchedMarkdownMarker(text, index, marker)) {
                        index += marker.length
                    } else {
                        append(marker)
                        index += marker.length
                    }
                }
            }
        }
    }
}

private fun shouldDropUnmatchedMarkdownMarker(text: String, index: Int, marker: String): Boolean {
    if (marker != "*") return false
    val previous = text.getOrNull(index - 1)
    val next = text.getOrNull(index + 1)
    if (previous == null && next == null) return true
    return (previous == null || previous.isWhitespace() || previous in listOf('。', '，', '、', '：', ':', '；', ';', '！', '!', '？', '?', ')', '）', '。')) &&
        (next == null || next.isWhitespace() || next in listOf('。', '，', '、', '：', ':', '；', ';', '！', '!', '？', '?', '）', ')'))
}

private fun trimUnmatchedInlineFallback(value: String, marker: String): String {
    val markerChars = marker.toSet()
    return value.trimEnd().trimEnd { it in markerChars || it.isWhitespace() }
}

@Composable
private fun MarkdownTableBlock(
    rows: List<List<String>>,
    fontFamily: FontFamily,
    fontSizePercent: Int
) {
    if (rows.isEmpty()) return
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val columnCount = rows.maxOfOrNull { it.size } ?: return
    val normalizedRows = remember(rows) {
        rows.map { row -> row + List((columnCount - row.size).coerceAtLeast(0)) { "" } }
    }
    val tableText = remember(normalizedRows) {
        normalizedRows.joinToString("\n") { row -> row.joinToString("\t") }
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.035f),
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.035f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "表格",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = fontFamily,
                        fontSize = scaledSp(12.4f, fontSizePercent),
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                )
                IconButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(tableText))
                        Toast.makeText(context, "已复制表格", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        HugeIcons.Copy01,
                        contentDescription = "复制表格",
                        modifier = Modifier.size(17.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f)
                    )
                }
            }
            HorizontalMarkdownTable(
                rows = normalizedRows,
                fontFamily = fontFamily,
                fontSizePercent = fontSizePercent,
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
            )
        }
    }
}

@Composable
private fun HorizontalMarkdownTable(
    rows: List<List<String>>,
    fontFamily: FontFamily,
    fontSizePercent: Int,
    modifier: Modifier = Modifier,
    cellPadding: Dp = 8.dp,
    columnMinWidth: Dp = 104.dp,
    columnMaxWidth: Dp = 210.dp
) {
    val scroll = rememberScrollState()
    val outline = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.58f)
    val headerBackground = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.055f)
    val zebraBackground = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.025f)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .border(0.55.dp, outline, RoundedCornerShape(12.dp))
            .horizontalScroll(scroll)
    ) {
        SubcomposeLayout { constraints ->
            val rowCount = rows.size
            val columnCount = rows.maxOfOrNull { it.size } ?: 0
            if (rowCount == 0 || columnCount == 0) return@SubcomposeLayout layout(0, 0) {}

            val infinity = Constraints.Infinity
            fun columnMinWidthPx(column: Int): Int =
                when {
                    columnCount >= 3 && column == 0 -> 88.dp.roundToPx()
                    columnCount >= 5 -> 122.dp.roundToPx()
                    else -> columnMinWidth.roundToPx()
                }
            fun columnMaxWidthPx(column: Int): Int =
                when {
                    columnCount >= 3 && column == 0 -> 150.dp.roundToPx()
                    columnCount >= 5 -> 184.dp.roundToPx()
                    else -> columnMaxWidth.roundToPx()
                }
            val colWidths = IntArray(columnCount) { columnMinWidthPx(it) }
            val firstPass = arrayOfNulls<Placeable>(rowCount * columnCount)

            fun cellConstraints(column: Int, minHeight: Int = 0): Constraints =
                Constraints(
                    minWidth = 0,
                    maxWidth = columnMaxWidthPx(column),
                    minHeight = minHeight.coerceAtLeast(0),
                    maxHeight = infinity
                )

            for (r in 0 until rowCount) {
                for (c in 0 until columnCount) {
                    val placeable = subcompose("table_cell_measure_${r}_$c") {
                        MarkdownTableCell(
                            text = rows[r].getOrNull(c).orEmpty(),
                            rowIndex = r,
                            fontFamily = fontFamily,
                            fontSizePercent = fontSizePercent,
                            padding = cellPadding,
                            borderColor = outline,
                            headerBackground = headerBackground,
                            zebraBackground = zebraBackground
                        )
                    }.first().measure(cellConstraints(c))
                    firstPass[r * columnCount + c] = placeable
                    colWidths[c] = max(
                        colWidths[c],
                        placeable.width.coerceIn(columnMinWidthPx(c), columnMaxWidthPx(c))
                    )
                }
            }

            val rowHeights = IntArray(rowCount) { r ->
                var rowHeight = 0
                for (c in 0 until columnCount) {
                    rowHeight = max(rowHeight, firstPass[r * columnCount + c]?.height ?: 0)
                }
                rowHeight
            }

            val finalCells = Array(rowCount * columnCount) { i ->
                val r = i / columnCount
                val c = i % columnCount
                subcompose("table_cell_final_${r}_$c") {
                    MarkdownTableCell(
                        text = rows[r].getOrNull(c).orEmpty(),
                        rowIndex = r,
                        fontFamily = fontFamily,
                        fontSizePercent = fontSizePercent,
                        padding = cellPadding,
                        borderColor = outline,
                        headerBackground = headerBackground,
                        zebraBackground = zebraBackground
                    )
                }.first().measure(
                    Constraints(
                        minWidth = colWidths[c],
                        maxWidth = colWidths[c],
                        minHeight = rowHeights[r],
                        maxHeight = infinity
                    )
                )
            }

            val tableWidth = colWidths.sum()
            val tableHeight = rowHeights.sum()
            val finalWidth = tableWidth.coerceAtLeast(constraints.minWidth)
            val finalHeight = tableHeight.coerceIn(constraints.minHeight, constraints.maxHeight)

            layout(finalWidth, finalHeight) {
                var y = 0
                for (r in 0 until rowCount) {
                    var x = 0
                    for (c in 0 until columnCount) {
                        finalCells[r * columnCount + c].placeRelative(x, y)
                        x += colWidths[c]
                    }
                    y += rowHeights[r]
                }
            }
        }
    }
}

@Composable
private fun MarkdownTableCell(
    text: String,
    rowIndex: Int,
    fontFamily: FontFamily,
    fontSizePercent: Int,
    padding: Dp,
    borderColor: Color,
    headerBackground: Color,
    zebraBackground: Color
) {
    val backgroundColor = when {
        rowIndex == 0 -> headerBackground
        rowIndex % 2 == 0 -> zebraBackground
        else -> Color.Transparent
    }
    Box(
        modifier = Modifier
            .then(if (backgroundColor != Color.Transparent) Modifier.background(backgroundColor) else Modifier)
            .border(0.45.dp, borderColor)
            .padding(padding),
        contentAlignment = Alignment.CenterStart
    ) {
        SelectionContainer {
            MarkdownInlineText(
                text = text,
                textColor = if (rowIndex == 0) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
                },
                fontFamily = fontFamily,
                fontSizePercent = fontSizePercent,
                baseFontSizeSp = if (rowIndex == 0) 13.6f else 13.2f,
                lineHeightSp = 19f,
                fontWeight = if (rowIndex == 0) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = Int.MAX_VALUE,
                overflow = TextOverflow.Clip
            )
        }
    }
}

@Composable
private fun CodeBlockCard(
    language: String,
    code: String,
    fontSizePercent: Int
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val horizontalScroll = rememberScrollState()
    var expanded by remember(code) { mutableStateOf(code.lines().size <= 18) }
    val lines = remember(code, expanded) {
        if (expanded) code else code.lines().take(18).joinToString("\n")
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.045f),
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.045f))
                    .padding(horizontal = 11.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    language.ifBlank { "code" },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                IconButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(code))
                        Toast.makeText(context, "已复制代码", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        HugeIcons.Copy01,
                        contentDescription = "复制代码",
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f)
                    )
                }
            }
            Text(
                text = lines,
                modifier = Modifier
                    .horizontalScroll(horizontalScroll)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = scaledSp(13.5f, fontSizePercent),
                    lineHeight = scaledSp(20f, fontSizePercent)
                ),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f)
            )
            if (!expanded && code.lines().size > 18) {
                TextButton(
                    onClick = { expanded = true },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                ) {
                    Text("展开 ${code.lines().size - 18} 行", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun MathBlock(
    latex: String,
    enableLatex: Boolean,
    fontSizePercent: Int
) {
    Surface(
        shape = RoundedCornerShape(15.dp),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.035f),
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (enableLatex) {
                LatexFormula(
                    latex = latex,
                    fontSize = scaledSp(17f, fontSizePercent),
                    color = MaterialTheme.colorScheme.onSurface
                )
            } else {
                Text(
                    latex,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = scaledSp(14f, fontSizePercent)
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun LatexFormula(
    latex: String,
    fontSize: TextUnit,
    color: Color
) {
    val density = LocalDensity.current
    val cleanLatex = remember(latex) { stripLatexDelimiters(latex) }
    val drawable = remember(cleanLatex, fontSize, color) {
        runCatching {
            with(density) {
                JLatexMathDrawable.builder(cleanLatex)
                    .textSize(fontSize.toPx())
                    .color(color.toArgb())
                    .padding(0)
                    .align(JLatexMathDrawable.ALIGN_LEFT)
                    .build()
            }
        }.getOrNull()
    }
    if (drawable == null || drawable.bounds.width() <= 0 || drawable.bounds.height() <= 0) {
        Text(
            latex,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = fontSize
            ),
            color = color
        )
    } else {
        with(density) {
            Canvas(
                modifier = Modifier.size(
                    width = drawable.bounds.width().toDp(),
                    height = drawable.bounds.height().toDp()
                )
            ) {
                drawable.draw(drawContext.canvas.nativeCanvas)
            }
        }
    }
}

@Composable
private fun UrlChips(text: String) {
    val urls = remember(text) { urlRegex.findAll(text).map { it.value.trimEnd('.', ',', ')', '，', '。') }.distinct().take(4).toList() }
    if (urls.isEmpty()) return
    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        items(urls) { url ->
            val domain = remember(url) { urlDomain(url) }
            LiquidPill(
                accentColor = Color.Transparent,
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(HugeIcons.LanguageCircle, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(5.dp))
                    Text(
                        domain,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private sealed class RichBlock {
    data class Markdown(val text: String) : RichBlock()
    data class Code(val language: String, val code: String) : RichBlock()
    data class Math(val latex: String) : RichBlock()
    data class Table(val rows: List<List<String>>) : RichBlock()
}

private sealed class MarkdownChunk {
    data class Heading(val level: Int, val text: String) : MarkdownChunk()
    data class Task(val checked: Boolean, val text: String, val level: Int = 0) : MarkdownChunk()
    data class Bullet(val text: String, val level: Int = 0) : MarkdownChunk()
    data class Numbered(val number: String, val text: String, val level: Int = 0) : MarkdownChunk()
    data class Quote(val text: String, val level: Int = 1) : MarkdownChunk()
    data class Image(val alt: String, val url: String) : MarkdownChunk()
    data class Paragraph(val text: String) : MarkdownChunk()
    data object Divider : MarkdownChunk()
}

private fun normalizeMarkdownForChat(text: String): String {
    var normalized = text
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .trim()
    if (normalized.isBlank()) return normalized

    val codeBlocks = mutableListOf<String>()
    val codeFenceRegex = Regex("""(?s)```[\s\S]*?```""")
    normalized = codeFenceRegex.replace(normalized) { match ->
        codeBlocks.add(normalizeCodeFenceBlock(match.value))
        "\u0000CODE_BLOCK_${codeBlocks.size - 1}\u0000"
    }
    val openFenceRegex = Regex("""(?s)```([A-Za-z0-9_+\-.#]*)\n?(.*)\z""")
    val openFence = openFenceRegex.find(normalized)
    if (openFence != null && normalized.indexOf("```", openFence.range.first + 3) < 0) {
        val prefix = normalized.substring(0, openFence.range.first)
        val lang = openFence.groupValues.getOrNull(1).orEmpty()
        val code = openFence.groupValues.getOrNull(2).orEmpty()
        codeBlocks.add(normalizeCodeFenceBlock("```$lang\n$code```"))
        normalized = prefix + "\u0000CODE_BLOCK_${codeBlocks.size - 1}\u0000"
    }
    normalized = normalizeHtmlLikeMarkdown(normalized)

    val knownFenceLanguages = listOf(
        "python", "py", "kotlin", "java", "javascript", "js", "typescript", "ts",
        "bash", "sh", "shell", "json", "xml", "html", "css", "sql", "swift",
        "go", "rust", "cpp", "c", "csharp", "cs", "dart", "yaml", "yml"
    ).joinToString("|")

    normalized = normalized
        .replace(Regex("""\[\s*citation\s*,\s*([^\]]+)]\(([^)]*)\)""", RegexOption.IGNORE_CASE)) { match ->
            "（${cleanCitationLabel(match.groupValues[1])}）"
        }
        .replace(Regex("""(?i)\bcitation\s*,\s*([A-Za-z0-9_.-]+)\b""")) { match ->
            "（${cleanCitationLabel(match.groupValues[1])}）"
        }
        .replace(Regex("""(?m)^\s*\[\^([^\]]+)]:\s*(.+)$""")) { match ->
            "> [${match.groupValues[1]}] ${match.groupValues[2].trim()}"
        }
        .replace(Regex("""([^\n])(?=```(?:$knownFenceLanguages)?\b)""", RegexOption.IGNORE_CASE), "$1\n")
        .replace(Regex("""```($knownFenceLanguages)(?=[A-Za-z_#>])""", RegexOption.IGNORE_CASE), "```$1\n")
        .replace(Regex("""([\u4e00-\u9fff）)])\s*(?=#{1,6}\s*(?:一级|二级|三级|四级|五级|六级|Markdown|标题|测试))"""), "$1\n")
        .replace(Regex("""([。！？!?；;:：])\s*(?=#{1,6}\s*\S)"""), "$1\n")
        .replace(Regex("""([^\n])(?=#{2,6}\s*\S)"""), "$1\n")
        .replace(Regex("""([。！？!?；;:：])\s*(?=>[^\s>])"""), "$1\n")
        .replace(Regex("""([\u4e00-\u9fff）)])(?=>[\u4e00-\u9fff])"""), "$1\n")
        .replace(Regex("""(?<=[\u4e00-\u9fff）)])(?=\d+[.)、]\s*\S)"""), "\n")
        .replace(Regex("""\[\^([^\]]+)]"""), "[$1]")

    normalized = normalized.lines().flatMap { rawLine ->
        expandCompactMarkdownLine(rawLine)
    }.joinToString("\n") { rawLine ->
        val line = rawLine.trimEnd()
        val trimmed = line.trimStart()
        val leading = line.take(line.length - trimmed.length)
        when {
            trimmed.matches(Regex("""^[-*_]{3,}\s*$""")) -> line
            trimmed.matches(Regex("""^#{1,6}\s*$""")) -> ""
            trimmed.matches(Regex("""^[-*+•]\s*$""")) -> ""
            trimmed.matches(Regex("""^\[\d+]:?\s*$""")) -> ""
            else -> {
                Regex("""^(#{1,6})([^\s#].*)$""").matchEntire(trimmed)?.let { match ->
                    return@joinToString "$leading${match.groupValues[1]} ${match.groupValues[2].trimStart()}"
                }
                Regex("""^(\[\d+])[:：]?\s*(.+)$""").matchEntire(trimmed)?.let { match ->
                    return@joinToString "$leading> ${match.groupValues[1]} ${match.groupValues[2].trimStart()}"
                }
                Regex("""^(>{1,6})([^\s>].*)$""").matchEntire(trimmed)?.let { match ->
                    return@joinToString "$leading${match.groupValues[1]} ${match.groupValues[2].trimStart()}"
                }
                Regex("""^([-*+•])\s*\[([ xX])]\s*(.*)$""").matchEntire(trimmed)?.let { match ->
                    val body = match.groupValues[3].trimStart()
                    return@joinToString "$leading${match.groupValues[1]} [${match.groupValues[2]}] $body".trimEnd()
                }
                Regex("""^([-*+•])([^\s].*)$""").matchEntire(trimmed)?.let { match ->
                    return@joinToString "$leading${match.groupValues[1]} ${match.groupValues[2].trimStart()}"
                }
                Regex("""^(\d+[.)、])([^\s].*)$""").matchEntire(trimmed)?.let { match ->
                    return@joinToString "$leading${match.groupValues[1]} ${match.groupValues[2].trimStart()}"
                }
                line
            }
        }
    }

    codeBlocks.forEachIndexed { index, block ->
        normalized = normalized.replace("\u0000CODE_BLOCK_$index\u0000", block)
    }

    return normalized
        .replace(Regex("""\n{3,}"""), "\n\n")
        .trim()
}

private fun normalizeCodeFenceBlock(block: String): String {
    val match = Regex("""(?s)^```([^\n`]*)\n?([\s\S]*?)```$""").matchEntire(block.trim())
        ?: return block
    val info = match.groupValues[1].trim()
    var body = match.groupValues[2]
    var language = info
    val knownLanguage = knownMarkdownFenceLanguages()
        .sortedByDescending { it.length }
        .firstOrNull { lang ->
            info.equals(lang, ignoreCase = true) ||
                (info.startsWith(lang, ignoreCase = true) &&
                    info.length > lang.length &&
                    info[lang.length].isLetter())
        }
    if (knownLanguage != null) {
        language = knownLanguage
        val gluedPrefix = info.drop(knownLanguage.length).trimStart()
        if (gluedPrefix.isNotBlank()) {
            body = gluedPrefix + body
        }
    } else if (info.contains(' ')) {
        val firstWord = info.substringBefore(' ').trim()
        val rest = info.substringAfter(' ', "").trimStart()
        if (firstWord.matches(Regex("""[A-Za-z0-9_+\-.#]+"""))) {
            language = firstWord
            if (rest.isNotBlank()) body = rest + "\n" + body
        }
    }
    return "```$language\n${body.trimStart('\n')}```"
}

private fun expandCompactMarkdownLine(rawLine: String): List<String> {
    val line = rawLine.trimEnd()
    val trimmed = line.trim()
    if (trimmed.isBlank()) return listOf(line)

    Regex("""^(#{1,6}\s*[^|]{1,36}?)\s*(\|.+)$""").matchEntire(trimmed)?.let { match ->
        return listOf(match.groupValues[1].trim(), match.groupValues[2].trim())
    }

    Regex("""^(#{1,6})\s*(.{2,18}?)(这是|这里|以下|包含|可以|用于)(.+)$""").matchEntire(trimmed)?.let { match ->
        return listOf(
            "${match.groupValues[1]} ${match.groupValues[2].trim()}",
            match.groupValues[3] + match.groupValues[4]
        )
    }

    Regex("""^(#{1,6})\s*(.{1,36}?(?:列表|清单|步骤|流程|任务|测试))\s*(\d+[.)、]\s*.+)$""").matchEntire(trimmed)?.let { match ->
        return listOf(
            "${match.groupValues[1]} ${match.groupValues[2].trim()}",
            match.groupValues[3].trimStart()
        )
    }

    Regex("""^(.+?)([-*_]{3,})$""").matchEntire(trimmed)?.let { match ->
        val label = match.groupValues[1].trim()
        val rule = match.groupValues[2]
        if (label.isNotBlank() && label.length <= 18 && rule.length >= 3 && rule.toSet().size == 1) {
            return listOf(label, rule)
        }
    }

    Regex("""^(.{1,24}?(?:无序列表|列表|清单|事项))\s*((?:[-*+]\s*[^-*+]+){2,})$""").matchEntire(trimmed)?.let { match ->
        val items = Regex("""[-*+]\s*([^-*+]+)""").findAll(match.groupValues[2])
            .map { "- ${it.groupValues[1].trim()}" }
            .filter { it.length > 2 }
            .toList()
        if (items.size >= 2) return listOf(match.groupValues[1].trim()) + items
    }

    Regex("""^(.{1,24}?(?:有序列表|步骤|流程))\s*((?:\d+[.)、]\s*[^\d]+){2,})$""").matchEntire(trimmed)?.let { match ->
        val items = splitCompactOrderedItems(match.groupValues[2])
        if (items.size >= 2) return listOf(match.groupValues[1].trim()) + items
    }

    val orderedMarkerRegex = Regex("""\d+[.)、]\s*\S""")
    val orderedLineRegex = Regex("""^\d+[.)、]\s*""")
    val firstOrderedMarker = orderedMarkerRegex.find(trimmed)
    val startsWithOrderedMarker = orderedLineRegex.find(trimmed)?.range?.first == 0
    if (!startsWithOrderedMarker && firstOrderedMarker != null && orderedMarkerRegex.findAll(trimmed).count() >= 2) {
        val prefix = trimmed.take(firstOrderedMarker.range.first).trim()
        val orderedPart = trimmed.drop(firstOrderedMarker.range.first).trimStart()
        val items = splitCompactOrderedItems(orderedPart)
        if (items.size >= 2) return if (prefix.isBlank()) items else listOf(prefix) + items
    }

    if (startsWithOrderedMarker && orderedMarkerRegex.findAll(trimmed).count() >= 2) {
        val items = splitCompactOrderedItems(trimmed)
        if (items.size >= 2) return items
    }

    Regex("""^(.{1,24}?任务列表)\s*((?:[-*+]?\s*\[[ xX]]\s*[^-\[]+){2,})$""").matchEntire(trimmed)?.let { match ->
        val items = Regex("""[-*+]?\s*(\[[ xX]])\s*([^-\[]+)""").findAll(match.groupValues[2])
            .map { "- ${it.groupValues[1]} ${it.groupValues[2].trim()}" }
            .filter { it.length > 6 }
            .toList()
        if (items.size >= 2) return listOf(match.groupValues[1].trim()) + items
    }

    return listOf(line)
}

private fun splitCompactOrderedItems(text: String): List<String> {
    val markerRegex = Regex("""(?<![\w.-])(\d+[.)、])\s*""")
    val matches = markerRegex.findAll(text).toList()
    if (matches.size < 2) return emptyList()
    return matches.mapIndexedNotNull { index, match ->
        val start = match.range.last + 1
        val end = matches.getOrNull(index + 1)?.range?.first ?: text.length
        val body = text.substring(start, end).trim()
        if (body.isBlank()) null else "${match.groupValues[1]} $body"
    }
}

private fun knownMarkdownFenceLanguages(): List<String> = listOf(
    "python", "py", "kotlin", "java", "javascript", "js", "typescript", "ts",
    "bash", "sh", "shell", "json", "xml", "html", "css", "sql", "swift",
    "go", "rust", "cpp", "c", "csharp", "cs", "dart", "yaml", "yml"
)

private fun cleanCitationLabel(label: String): String =
    label.trim()
        .removePrefix("citation,")
        .removePrefix("Citation,")
        .removePrefix("CITATION,")
        .replace(Regex("""\s+"""), " ")
        .ifBlank { "来源" }

private fun normalizeHtmlLikeMarkdown(text: String): String =
    decodeMarkdownHtmlEntities(text)
        .replace(Regex("""(?i)<br\s*/?>"""), "\n")
        .replace(Regex("""(?is)<h([1-6])\b[^>]*>(.*?)</h\1>""")) { match ->
            "\n${"#".repeat(match.groupValues[1].toIntOrNull()?.coerceIn(1, 6) ?: 3)} ${match.groupValues[2].trim()}\n"
        }
        .replace(Regex("""(?is)<li\b[^>]*>"""), "\n- ")
        .replace(Regex("""(?is)</li\s*>"""), "\n")
        .replace(Regex("""(?is)</?(ul|ol)\b[^>]*>"""), "\n")
        .replace(Regex("""(?is)<blockquote\b[^>]*>"""), "\n> ")
        .replace(Regex("""(?is)</blockquote\s*>"""), "\n")
        .replace(Regex("""(?is)<strong\b[^>]*>(.*?)</strong>""")) { match -> "**${match.groupValues[1].trim()}**" }
        .replace(Regex("""(?is)<b\b[^>]*>(.*?)</b>""")) { match -> "**${match.groupValues[1].trim()}**" }
        .replace(Regex("""(?is)<em\b[^>]*>(.*?)</em>""")) { match -> "*${match.groupValues[1].trim()}*" }
        .replace(Regex("""(?is)<i\b[^>]*>(.*?)</i>""")) { match -> "*${match.groupValues[1].trim()}*" }
        .replace(Regex("""(?is)<code\b[^>]*>(.*?)</code>""")) { match -> "`${match.groupValues[1].trim()}`" }
        .replace(Regex("""(?is)<del\b[^>]*>(.*?)</del>""")) { match -> "~~${match.groupValues[1].trim()}~~" }
        .replace(Regex("""(?is)<s\b[^>]*>(.*?)</s>""")) { match -> "~~${match.groupValues[1].trim()}~~" }
        .replace(Regex("""(?is)<a\b[^>]*href=["']([^"']+)["'][^>]*>(.*?)</a>""")) { match ->
            "[${match.groupValues[2].trim()}](${match.groupValues[1].trim()})"
        }
        .replace(Regex("""(?is)</(div|section|article|header|footer)\s*>"""), "\n")
        .replace(Regex("""(?is)<(div|section|article|header|footer)\b[^>]*>"""), "\n")
        .replace(Regex("""(?is)</p\s*>"""), "\n\n")
        .replace(Regex("""(?is)<p\b[^>]*>"""), "")
        .replace(Regex("""(?is)<[^>]+>"""), "")

private fun decodeMarkdownHtmlEntities(text: String): String =
    text
        .replace("&lt;", "<", ignoreCase = true)
        .replace("&gt;", ">", ignoreCase = true)
        .replace("&quot;", "\"", ignoreCase = true)
        .replace("&#39;", "'")
        .replace("&apos;", "'", ignoreCase = true)
        .replace("&nbsp;", " ", ignoreCase = true)
        .replace("&amp;", "&", ignoreCase = true)
        .replace(Regex("""&#x([0-9a-fA-F]+);""")) { match ->
            match.groupValues[1].toIntOrNull(16)
                ?.takeIf { it in 0..0x10FFFF }
                ?.let { String(Character.toChars(it)) }
                ?: match.value
        }
        .replace(Regex("""&#(\d+);""")) { match ->
            match.groupValues[1].toIntOrNull()
                ?.takeIf { it in 0..0x10FFFF }
                ?.let { String(Character.toChars(it)) }
                ?: match.value
        }

private fun splitRichBlocks(text: String): List<RichBlock> {
    val blocks = mutableListOf<RichBlock>()
    val regex = Regex("""(?s)(```([A-Za-z0-9_+\-.#]*)\n?(.*?)```|\$\$(.*?)\$\$|\\\[(.*?)\\\])""")
    var last = 0
    regex.findAll(text).forEach { match ->
        if (match.range.first > last) {
            text.substring(last, match.range.first).trim().takeIf { it.isNotBlank() }?.let {
                blocks += splitMarkdownAndTables(it)
            }
        }
        val language = match.groupValues.getOrNull(2).orEmpty()
        val code = match.groupValues.getOrNull(3).orEmpty()
        val mathDollar = match.groupValues.getOrNull(4).orEmpty()
        val mathBracket = match.groupValues.getOrNull(5).orEmpty()
        blocks += if (code.isNotEmpty() || match.value.startsWith("```")) {
            RichBlock.Code(language, code.trimEnd())
        } else {
            RichBlock.Math((mathDollar.ifBlank { mathBracket }).trim())
        }
        last = match.range.last + 1
    }
    if (last < text.length) {
        val tail = text.substring(last)
        val openFence = Regex("""(?s)```([A-Za-z0-9_+\-.#]*)\n?(.*)\z""").find(tail)
        if (openFence != null && tail.indexOf("```", openFence.range.first + 3) < 0) {
            tail.substring(0, openFence.range.first).trim().takeIf { it.isNotBlank() }?.let {
                blocks += splitMarkdownAndTables(it)
            }
            blocks += RichBlock.Code(
                language = openFence.groupValues.getOrNull(1).orEmpty(),
                code = openFence.groupValues.getOrNull(2).orEmpty().trimEnd()
            )
        } else {
            tail.trim().takeIf { it.isNotBlank() }?.let {
                blocks += splitMarkdownAndTables(it)
            }
        }
    }
    return blocks.ifEmpty { listOf(RichBlock.Markdown(text)) }
}

private fun splitMarkdownAndTables(text: String): List<RichBlock> {
    val result = mutableListOf<RichBlock>()
    val pending = mutableListOf<String>()
    val lines = text.lines()
    var index = 0
    fun flushPending() {
        val chunk = pending.joinToString("\n").trim()
        if (chunk.isNotBlank()) result += RichBlock.Markdown(chunk)
        pending.clear()
    }
    while (index < lines.size) {
        val line = lines[index]
        val next = lines.getOrNull(index + 1)
        if (isTableBlockStart(line, next)) {
            flushPending()
            val tableLines = mutableListOf(line)
            if (next != null && looksLikeTableLine(next)) tableLines += next
            index += tableLines.size
            while (index < lines.size && looksLikeTableLine(lines[index])) {
                tableLines += lines[index]
                index += 1
            }
            parseMarkdownTable(tableLines)?.let { result += RichBlock.Table(it) }
                ?: run { pending += tableLines }
        } else {
            pending += line
            index += 1
        }
    }
    flushPending()
    return result
}

private fun isTableHeader(line: String, next: String?): Boolean {
    if (!line.trim().startsWith("|") || !line.contains("|")) return false
    val cleanNext = next?.trim() ?: return false
    return cleanNext.startsWith("|") && splitMarkdownTableRow(cleanNext)
        .all { cell -> cell.trim().matches(Regex(""":?-{3,}:?""")) }
}

private fun looksLikeTableLine(line: String?): Boolean {
    val clean = line?.trim().orEmpty()
    if (!clean.contains("|")) return false
    val cells = splitMarkdownTableRow(clean)
    return cells.size >= 2 && cells.count { it.isNotBlank() } >= 2
}

private fun isTableBlockStart(line: String, next: String?): Boolean {
    if (!looksLikeTableLine(line)) return false
    if (isTableHeader(line, next)) return true
    return looksLikeTableLine(next)
}

private fun parseMarkdownTable(lines: List<String>): List<List<String>>? {
    if (lines.size < 2) return null
    val rows = lines
        .filterNot { raw ->
            splitMarkdownTableRow(raw)
                .all { cell -> cell.trim().matches(Regex(""":?-{3,}:?""")) }
        }
        .map { line ->
            splitMarkdownTableRow(line).map { it.trim() }
        }
        .filter { it.any { cell -> cell.isNotBlank() } }
    val maxColumns = rows.maxOfOrNull { it.size } ?: return null
    val normalized = rows.map { row -> row + List((maxColumns - row.size).coerceAtLeast(0)) { "" } }
    return normalized.takeIf { it.size >= 2 && maxColumns >= 2 }
}

private fun splitMarkdownTableRow(line: String): List<String> {
    val clean = line.trim().removePrefix("|").removeSuffix("|")
    val cells = mutableListOf<String>()
    val current = StringBuilder()
    var escaped = false
    clean.forEach { ch ->
        when {
            escaped -> {
                current.append(ch)
                escaped = false
            }
            ch == '\\' -> escaped = true
            ch == '|' -> {
                cells += current.toString()
                current.clear()
            }
            else -> current.append(ch)
        }
    }
    if (escaped) current.append('\\')
    cells += current.toString()
    return cells
}

private fun splitMarkdownChunks(text: String): List<MarkdownChunk> {
    val chunks = mutableListOf<MarkdownChunk>()
    val paragraph = StringBuilder()
    fun flushParagraph() {
        val value = paragraph.toString().trim()
        if (value.isNotBlank()) chunks += MarkdownChunk.Paragraph(value)
        paragraph.clear()
    }
    normalizeMarkdownBlockForChunks(text).lines().forEach { rawLine ->
        val trimmedEnd = rawLine.trimEnd()
        var leadingSpaces = 0
        for (ch in trimmedEnd) {
            when (ch) {
                ' ' -> leadingSpaces += 1
                '\t' -> leadingSpaces += 4
                else -> break
            }
        }
        val listLevel = (leadingSpaces / 2).coerceIn(0, 4)
        val line = trimmedEnd.trim()
        if (line.isBlank()) {
            flushParagraph()
            return@forEach
        }
        val heading = Regex("""^(#{1,6})\s*(.+)$""").matchEntire(line)
        val numbered = Regex("""^(\d+)[.)、]\s*(.+)$""").matchEntire(line)
            ?: Regex("""^([一二三四五六七八九十]+)[、.]\s*(.+)$""").matchEntire(line)
        val task = Regex("""^[-*•]\s*(?:\[([ xX])]|([☑☒☐]))\s*(.+)$""").matchEntire(line)
        val bullet = Regex("""^[-*•]\s*(.+)$""").matchEntire(line)
        val quote = parseQuoteLine(line)
        val image = Regex("""^!\[([^]]*)]\(([^)]+)\)\s*$""").matchEntire(line)
        when {
            isMarkdownDivider(line) -> {
                flushParagraph()
                chunks += MarkdownChunk.Divider
            }
            image != null -> {
                flushParagraph()
                chunks += MarkdownChunk.Image(
                    alt = image.groupValues[1].trim(),
                    url = image.groupValues[2].trim().trim('<', '>')
                )
            }
            heading != null -> {
                flushParagraph()
                chunks += MarkdownChunk.Heading(heading.groupValues[1].length, heading.groupValues[2].trim())
            }
            numbered != null -> {
                flushParagraph()
                chunks += MarkdownChunk.Numbered(numbered.groupValues[1], numbered.groupValues[2].trim(), listLevel)
            }
            task != null -> {
                flushParagraph()
                chunks += MarkdownChunk.Task(
                    checked = task.groupValues[1].equals("x", ignoreCase = true) || task.groupValues[2] == "☑",
                    text = task.groupValues[3].trim(),
                    level = listLevel
                )
            }
            bullet != null -> {
                flushParagraph()
                chunks += MarkdownChunk.Bullet(bullet.groupValues[1].trim(), listLevel)
            }
            quote != null -> {
                flushParagraph()
                chunks += MarkdownChunk.Quote(quote.text, quote.level)
            }
            else -> {
                if (paragraph.isNotBlank()) paragraph.append("\n")
                paragraph.append(rawLine.trimEnd())
            }
        }
    }
    flushParagraph()
    return chunks.ifEmpty { listOf(MarkdownChunk.Paragraph(text)) }
}

private fun normalizeMarkdownBlockForChunks(text: String): String =
    text.lines().flatMap { rawLine ->
        val line = rawLine.trimEnd()
        val compactBullets = Regex("""^(.{2,24}?)(-\s*[^-]+)(-\s*[^-]+)+$""").matchEntire(line)
        if (compactBullets != null && !line.trimStart().startsWith("-")) {
            val title = compactBullets.groupValues[1].trim()
            val rest = line.removePrefix(compactBullets.groupValues[1])
            val items = Regex("""-\s*([^-]+)""").findAll(rest)
                .map { "- ${it.groupValues[1].trim()}" }
                .filter { it.length > 2 }
                .toList()
            if (items.size >= 2) listOf(title) + items else listOf(line)
        } else {
            listOf(line)
        }
    }.joinToString("\n")

private data class ParsedQuoteLine(val level: Int, val text: String)

private fun parseQuoteLine(line: String): ParsedQuoteLine? {
    var index = 0
    var level = 0
    while (index < line.length) {
        while (index < line.length && line[index].isWhitespace()) index += 1
        if (index < line.length && line[index] == '>') {
            level += 1
            index += 1
        } else {
            break
        }
    }
    val body = line.drop(index).trim()
    return if (level > 0 && body.isNotBlank()) ParsedQuoteLine(level, body) else null
}

private fun isMarkdownDivider(line: String): Boolean {
    val clean = line.replace(" ", "").replace("\t", "")
    return clean.length >= 3 && clean.all { it == '-' || it == '*' || it == '_' } && clean.toSet().size == 1
}

private fun normalizeInlineMarkdown(text: String): String {
    return decodeMarkdownHtmlEntities(text)
        .replace(Regex("""\[\s*citation\s*,\s*([^\]]+)]\(([^)]*)\)""", RegexOption.IGNORE_CASE)) { match ->
            "（${cleanCitationLabel(match.groupValues[1])}）"
        }
        .replace(Regex("""(?i)\bcitation\s*,\s*([A-Za-z0-9_.-]+)\b""")) { match ->
            "（${cleanCitationLabel(match.groupValues[1])}）"
        }
}

private fun splitReasoningParts(reasoning: String): Pair<String, String> {
    if (reasoning.isBlank()) return "" to ""
    val markers = listOf("\n\n思考过程\n", "思考过程\n", "\n\n正在思考\n", "正在思考\n")
    val markerMatch = markers
        .mapNotNull { marker -> reasoning.indexOf(marker).takeIf { it >= 0 }?.let { it to marker } }
        .minByOrNull { it.first }
    return if (markerMatch != null) {
        val (markerIndex, marker) = markerMatch
        val beforeThought = reasoning.substring(0, markerIndex).trim()
        val afterMarker = reasoning.substring(markerIndex + marker.length).trim()
        val lateSearchIndex = listOf("\n\n搜索网页\n", "\n搜索网页\n", "\n\n搜索网页", "\n搜索网页")
            .mapNotNull { token -> afterMarker.indexOf(token).takeIf { it >= 0 } }
            .minOrNull()
        if (lateSearchIndex != null) {
            val thought = afterMarker.substring(0, lateSearchIndex).trim()
            val web = listOf(beforeThought, afterMarker.substring(lateSearchIndex).trim())
                .filter { it.isNotBlank() }
                .joinToString("\n\n")
            web to thought
        } else {
            beforeThought to afterMarker
        }
    } else {
        val networkLines = reasoning.lineSequence()
            .takeWhile { line ->
                    line.startsWith("搜索") ||
                    line.startsWith("读取网页") ||
                    line.startsWith("工具调用") ||
                    line.startsWith("JavaScript") ||
                    line.startsWith("剪贴板") ||
                    line.startsWith("语音") ||
                    line.startsWith("时间") ||
                    line.startsWith("记忆") ||
                    line.startsWith("服务") ||
                    line.startsWith("来源") ||
                    line.startsWith("关键词") ||
                    line.startsWith("域名") ||
                    line.startsWith("摘要") ||
                    line.startsWith("URL") ||
                    line.startsWith("名称") ||
                    line.startsWith("参数") ||
                    line.startsWith("模型请求") ||
                    line.startsWith("命中") ||
                    line.startsWith("查询") ||
                    line.startsWith("未取得") ||
                    line.startsWith("已搜索") ||
                    line.startsWith("备用") ||
                    line.startsWith("失败") ||
                    line.startsWith("状态") ||
                    line.startsWith("原因") ||
                    line.matches(Regex("""\d+\..*""")) ||
                    line.startsWith("http://") ||
                    line.startsWith("https://") ||
                    line.isBlank()
            }
            .joinToString("\n")
            .trim()
        if (networkLines.isNotBlank() && networkLines.length < reasoning.length) {
            networkLines to reasoning.removePrefix(networkLines).trim()
        } else if (reasoning.contains("搜索\n") || reasoning.contains("关键词：") || reasoning.contains("读取网页\n") || reasoning.contains("http")) {
            reasoning to ""
        } else {
            "" to reasoning
        }
    }
}

private data class ParsedSource(
    val id: String,
    val title: String,
    val url: String,
    val domain: String,
    val text: String
)

private fun parseNetworkSources(content: String): List<ParsedSource> {
    val lines = content.lines()
    val sources = mutableListOf<ParsedSource>()
    val numbered = Regex("""^\s*(\d+)\.\s*(?:\[([^\]]+)])?\s*(.+?)\s*$""")
    var index = 0
    while (index < lines.size) {
        val header = numbered.matchEntire(lines[index])
        if (header == null) {
            index += 1
            continue
        }
        var cursor = index + 1
        var url = ""
        var domain = ""
        val summary = StringBuilder()
        while (cursor < lines.size && numbered.matchEntire(lines[cursor]) == null) {
            val line = lines[cursor].trim()
            when {
                line.startsWith("URL：") -> url = line.removePrefix("URL：").trim()
                line.startsWith("URL:") -> url = line.removePrefix("URL:").trim()
                line.startsWith("域名：") -> domain = line.removePrefix("域名：").trim()
                line.startsWith("域名:") -> domain = line.removePrefix("域名:").trim()
                line.startsWith("摘要：") -> summary.append(line.removePrefix("摘要：").trim())
                line.startsWith("摘要:") -> summary.append(line.removePrefix("摘要:").trim())
                url.isBlank() -> {
                    urlRegex.find(line)?.value?.trim()?.let { url = it }
                }
                summary.isNotBlank() && line.isNotBlank() && !line.startsWith("备用失败") -> {
                    summary.append(' ')
                    summary.append(line)
                }
            }
            cursor += 1
        }
        if (url.startsWith("http")) {
            sources += ParsedSource(
                id = header.groupValues.getOrNull(2).orEmpty().ifBlank { header.groupValues[1] },
                title = header.groupValues.getOrNull(3).orEmpty().trim(),
                url = url.trim(),
                domain = domain.ifBlank { urlDomain(url) },
                text = summary.toString().trim()
            )
        }
        index = cursor
    }
    if (sources.isNotEmpty()) return sources.distinctBy { it.url }.take(10)

    lines.forEachIndexed { lineIndex, line ->
        val url = urlRegex.find(line)?.value?.trim() ?: return@forEachIndexed
        val title = lines.getOrNull(lineIndex - 1)
            ?.replace(Regex("""^\d+\.\s*"""), "")
            ?.takeIf { it.isNotBlank() && !it.startsWith("关键词") && !it.startsWith("URL") }
            .orEmpty()
        sources += ParsedSource(
            id = "${sources.size + 1}",
            title = title,
            url = url,
            domain = urlDomain(url),
            text = lines.getOrNull(lineIndex + 1).orEmpty().takeIf { !it.startsWith("http") }.orEmpty()
        )
    }
    return sources.distinctBy { it.url }.take(10)
}

private fun searchStepLabel(content: String): String {
    val steps = parseSearchSteps(content).size
    val count = urlRegex.findAll(content).map { it.value }.distinct().count()
    return when {
        steps > 0 -> "$steps 次搜索"
        count > 0 -> "$count 个来源"
        else -> ""
    }
}

private fun parseSearchSteps(content: String): List<String> {
    val direct = Regex("""搜索网页\s*[:：]\s*(.+)""")
        .findAll(content)
        .map { it.groupValues[1].trim() }
        .filter { it.isNotBlank() && !it.startsWith("http") }
        .toList()
    val requestBlock = content.lines()
        .dropWhile { !it.startsWith("模型请求") }
        .drop(1)
        .takeWhile { it.isBlank() || it.matches(Regex("""\d+\..*""")) }
        .mapNotNull { line ->
            line.replace(Regex("""^\d+\.\s*"""), "").trim().takeIf { it.isNotBlank() }
        }
    val keyword = content.lines()
        .mapNotNull { line ->
            line.removePrefix("关键词：").takeIf { it.length != line.length }?.trim()
        }
    return (direct + requestBlock + keyword)
        .map { it.take(90) }
        .distinctBy { it.lowercase() }
        .take(6)
}

private val urlRegex = Regex("""https?://[^\s)\]，。]+""")

private fun urlDomain(url: String): String =
    runCatching { URI(url).host.orEmpty().removePrefix("www.") }
        .getOrNull()
        .orEmpty()
        .ifBlank { url.removePrefix("https://").removePrefix("http://").substringBefore('/') }

private fun stripLatexDelimiters(latex: String): String {
    val trimmed = latex.trim()
    return when {
        trimmed.startsWith("$$") && trimmed.endsWith("$$") -> trimmed.removePrefix("$$").removeSuffix("$$").trim()
        trimmed.startsWith("\\[") && trimmed.endsWith("\\]") -> trimmed.removePrefix("\\[").removeSuffix("\\]").trim()
        trimmed.startsWith("\\(") && trimmed.endsWith("\\)") -> trimmed.removePrefix("\\(").removeSuffix("\\)").trim()
        trimmed.startsWith("$") && trimmed.endsWith("$") && trimmed.length > 1 -> trimmed.removePrefix("$").removeSuffix("$").trim()
        else -> trimmed
    }
}

@Composable
internal fun rememberChatFontFamily(
    preset: ChatFontPreset,
    customChatFontUri: String
): FontFamily {
    val context = LocalContext.current
    val custom = remember(customChatFontUri) {
        if (customChatFontUri.isBlank()) null else runCatching {
            val uri = Uri.parse(customChatFontUri)
            context.contentResolver.openInputStream(uri)?.use { input ->
                val file = File(context.cacheDir, "chat_font_${customChatFontUri.hashCode()}.font")
                file.outputStream().use { output -> input.copyTo(output) }
                FontFamily(Typeface.createFromFile(file))
            }
        }.getOrNull()
    }
    if (custom != null) return custom
    return when (preset) {
        ChatFontPreset.SERIF -> FontFamily.Serif
        ChatFontPreset.MONO -> FontFamily.Monospace
        ChatFontPreset.ROUNDED -> FontFamily(Typeface.create("sans-serif-rounded", Typeface.NORMAL))
        ChatFontPreset.SANS -> FontFamily.SansSerif
    }
}

internal fun scaledSp(base: Float, percent: Int) = (base * percent.coerceIn(80, 130) / 100f).sp

@androidx.compose.ui.tooling.preview.Preview(
    showBackground = true,
    device = "id:pixel_7",
    name = "MessageBubble - Assistant"
)
@Composable
private fun MessageBubbleAssistantPreview() {
    com.alloy.chat.ui.theme.AlloyTheme {
        MessageBubble(
            message = Message(
                id = 1,
                conversationId = 0,
                role = MessageRole.ASSISTANT,
                content = "## Hello\n\nThis is a **markdown** response with:\n\n- Bullet points\n- `Code` snippets\n\n| Name | Value |\n| ---- | ----- |\n| A    | 1     |\n| B    | 2     |\n\n```kotlin\nfun main() = println(\"Hi\")\n```",
                reasoning = "思考过程示例：用户说你好,我回复问候。"
            )
        )
    }
}

@androidx.compose.ui.tooling.preview.Preview(
    showBackground = true,
    device = "id:pixel_7",
    name = "MessageBubble - User"
)
@Composable
private fun MessageBubbleUserPreview() {
    com.alloy.chat.ui.theme.AlloyTheme {
        MessageBubble(
            message = Message(
                id = 2,
                conversationId = 0,
                role = MessageRole.USER,
                content = "你好，请帮我写一个 Kotlin 函数"
            )
        )
    }
}

@androidx.compose.ui.tooling.preview.Preview(
    showBackground = true,
    device = "id:pixel_7",
    name = "MarkdownText"
)
@Composable
private fun MarkdownTextPreview() {
    com.alloy.chat.ui.theme.AlloyTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            MarkdownText(
                markdown = """# 标题

这是一段 **粗体** 和 *斜体* 文本。

- 列表项 1
- 列表项 2

| 列 1 | 列 2 |
| ---- | ---- |
| A    | B    |

```kotlin
fun greet(n: String) = "Hello, ${'$'}n!"
```

> 引用文本
"""
            )
        }
    }
}
