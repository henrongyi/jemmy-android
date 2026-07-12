package com.alloy.chat.feature.conversation

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.alloy.chat.domain.model.Conversation
import com.alloy.chat.feature.settings.SettingsViewModel
import com.alloy.chat.ui.liquid.LiquidCircleButtonContainer
import com.alloy.chat.ui.liquid.LiquidPill
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ConversationHistoryScreen(
    onBack: () -> Unit,
    onMenuClick: (() -> Unit)? = null,
    onSettingsClick: (() -> Unit)? = null,
    onConversationClick: (Long) -> Unit,
    onNewConversation: (() -> Unit)? = null,
    viewModel: ConversationListViewModel = hiltViewModel(),
    settingsViewModel: SettingsViewModel = hiltViewModel()
) {
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val selectedIds by viewModel.selectedIds.collectAsStateWithLifecycle()
    val manageMode by viewModel.manageMode.collectAsStateWithLifecycle()
    val userName by settingsViewModel.userName.collectAsStateWithLifecycle()
    val userAvatarUri by settingsViewModel.userAvatarUri.collectAsStateWithLifecycle()
    var deleteTarget by remember { mutableStateOf<Conversation?>(null) }
    var renameTarget by remember { mutableStateOf<Conversation?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var confirmDeleteSelected by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val density = LocalDensity.current
    val swipeThreshold = with(density) { 96.dp.toPx() }
    val panelInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.14f))
            .clickable(onClick = onBack),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .width(336.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.background)
                .pointerInput(Unit) {
                    var dragTotal = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dragTotal = 0f },
                        onDragCancel = { dragTotal = 0f },
                        onDragEnd = {
                            if (dragTotal < -swipeThreshold) onBack()
                            dragTotal = 0f
                        },
                        onHorizontalDrag = { _, dragAmount -> dragTotal += dragAmount }
                    )
                }
                .clickable(
                    interactionSource = panelInteraction,
                    indication = null,
                    onClick = {}
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 144.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (conversations.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 56.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                if (searchQuery.isBlank()) "还没有聊天记录" else "没有找到聊天记录",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f)
                            )
                            Text(
                                if (searchQuery.isBlank()) "新建对话后会显示在这里" else "换个关键词试试",
                                modifier = Modifier.padding(top = 6.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                items(conversations, key = { it.id }) { conv ->
                    ConversationRecordRow(
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(140, easing = FastOutSlowInEasing),
                            fadeOutSpec = tween(160, easing = FastOutSlowInEasing),
                            placementSpec = tween(260, easing = FastOutSlowInEasing)
                        ),
                        conversation = conv,
                        selected = conv.id in selectedIds,
                        manageMode = manageMode,
                        onClick = {
                            if (manageMode) {
                                viewModel.toggleSelect(conv.id)
                            } else {
                                onConversationClick(conv.id)
                            }
                        },
                        onLongClick = {
                        },
                        onRename = {
                            renameDraft = conv.title.ifBlank { "未命名" }
                            renameTarget = conv
                        },
                        onTogglePin = { viewModel.setPinned(conv.id, !conv.isPinned) },
                        onDelete = { deleteTarget = conv }
                    )
                }
            }

            HistoryEdgeFade(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(154.dp),
                top = true
            )
            HistoryEdgeFade(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(118.dp),
                top = false
            )

            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = 14.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    UserHeader(
                        name = userName,
                        avatarUri = userAvatarUri,
                        modifier = Modifier.weight(1f),
                        onClick = { onSettingsClick?.invoke() }
                    )
                    LiquidCircleButtonContainer(
                        size = 38.dp,
                        onClick = onBack
                    ) {
                        Icon(HugeIcons.ArrowLeft01, "返回", modifier = Modifier.size(19.dp))
                    }
                }
                Spacer(Modifier.height(16.dp))
                HistorySearchField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        viewModel.setSearch(it)
                    }
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidPill(
                    onClick = { onSettingsClick?.invoke() },
                    contentPadding = PaddingValues(horizontal = 13.dp, vertical = 12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(HugeIcons.Settings03, "设置", modifier = Modifier.size(21.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(
                            "设置",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                if (manageMode) {
                    Spacer(Modifier.width(10.dp))
                    SelectionBar(
                        selectedCount = selectedIds.size,
                        onDone = { viewModel.toggleManageMode() },
                        onDelete = { if (selectedIds.isNotEmpty()) confirmDeleteSelected = true },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }

    if (confirmDeleteSelected) {
        AlertDialog(
            onDismissRequest = { confirmDeleteSelected = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("删除对话") },
            text = { Text("确定删除选中的 ${selectedIds.size} 个对话？") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteSelected()
                    confirmDeleteSelected = false
                }) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteSelected = false }) { Text("取消") } }
        )
    }

    deleteTarget?.let { conv ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("删除对话") },
            text = { Text("确定删除「${conv.title.ifBlank { "未命名" }}」？") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(conv.id)
                    deleteTarget = null
                }) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("取消") } }
        )
    }

    renameTarget?.let { conv ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text("重命名对话") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it.take(80) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.24f),
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.rename(conv.id, renameDraft)
                    renameTarget = null
                }) { Text("保存", color = MaterialTheme.colorScheme.onSurface) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("取消", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        )
    }
}

@Composable
private fun UserHeader(
    name: String,
    avatarUri: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UserAvatar(name = name, avatarUri = avatarUri, size = 48.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                name.ifBlank { "设置你的称呼" },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                if (name.isBlank()) "让模型知道怎么称呼你" else "点击编辑个人资料",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun UserAvatar(
    name: String,
    avatarUri: String,
    size: androidx.compose.ui.unit.Dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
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
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun HistorySearchField(
    value: String,
    onValueChange: (String) -> Unit
) {
    LiquidPill(
        modifier = Modifier.fillMaxWidth(),
        accentColor = Color.Black.copy(alpha = 0.012f),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                HugeIcons.Search01,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f)) {
                if (value.isBlank()) {
                    Text(
                        "搜索历史记录",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (value.isNotBlank()) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    HugeIcons.Cancel01,
                    contentDescription = "清除搜索",
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { onValueChange("") },
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun HistoryEdgeFade(
    modifier: Modifier,
    top: Boolean
) {
    val background = MaterialTheme.colorScheme.background
    val colors = if (top) {
        listOf(
            background.copy(alpha = 0.94f),
            background.copy(alpha = 0.76f),
            background.copy(alpha = 0.28f),
            Color.Transparent
        )
    } else {
        listOf(
            Color.Transparent,
            background.copy(alpha = 0.34f),
            background.copy(alpha = 0.78f),
            background.copy(alpha = 0.96f)
        )
    }
    Box(modifier = modifier.background(Brush.verticalGradient(colors)))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationRecordRow(
    modifier: Modifier = Modifier,
    conversation: Conversation,
    selected: Boolean,
    manageMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onRename: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    val bg = if (selected) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f) else Color.Transparent
    var menuExpanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(bg)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = {
                        onLongClick()
                        menuExpanded = true
                    }
                )
                .padding(horizontal = 10.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (manageMode) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = { onClick() },
                    modifier = Modifier.padding(end = 10.dp)
                )
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        conversation.title.ifBlank { "未命名" },
                        modifier = Modifier.weight(1f, fill = false),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (conversation.isPinned) {
                        Spacer(Modifier.width(6.dp))
                        Icon(HugeIcons.Pin, "置顶", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text(
                    formatHistoryDate(conversation.updatedAt),
                    modifier = Modifier.padding(top = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                HugeIcons.MoreVertical,
                contentDescription = "更多",
                modifier = Modifier
                    .size(28.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { menuExpanded = true }
                    )
                    .padding(4.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.99f),
            shape = RoundedCornerShape(18.dp),
            shadowElevation = 5.dp,
            tonalElevation = 0.dp
        ) {
            Column(Modifier.width(210.dp).padding(horizontal = 8.dp, vertical = 8.dp)) {
                InlineConversationAction(HugeIcons.Edit01, "重命名") {
                    menuExpanded = false
                    onRename()
                }
                InlineConversationAction(
                    HugeIcons.Pin,
                    if (conversation.isPinned) "取消置顶" else "置顶"
                ) {
                    menuExpanded = false
                    onTogglePin()
                }
                InlineConversationAction(HugeIcons.Delete01, "删除", danger = true) {
                    menuExpanded = false
                    onDelete()
                }
            }
        }
    }
}

@Composable
private fun InlineConversationAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            icon,
            null,
            modifier = Modifier.size(18.dp),
            tint = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SelectionBar(
    selectedCount: Int,
    onDone: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidPill(
        modifier = modifier.fillMaxWidth(),
        accentColor = Color.Black.copy(alpha = 0.02f),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "已选择 $selectedCount",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge
            )
            LiquidCircleButtonContainer(
                modifier = Modifier.clickable(onClick = onDelete),
                size = 38.dp,
                accentColor = MaterialTheme.colorScheme.error.copy(alpha = 0.08f)
            ) {
                Icon(HugeIcons.Delete01, "删除", modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(8.dp))
            LiquidCircleButtonContainer(
                modifier = Modifier.clickable(onClick = onDone),
                size = 38.dp,
                accentColor = Color.Black.copy(alpha = 0.018f)
            ) {
                Icon(HugeIcons.Tick01, "完成", modifier = Modifier.size(19.dp))
            }
        }
    }
}

fun formatHistoryDate(timestamp: Long): String {
    val sdf = SimpleDateFormat("yyyy年M月d日", Locale.getDefault())
    return sdf.format(Date(timestamp))
}
