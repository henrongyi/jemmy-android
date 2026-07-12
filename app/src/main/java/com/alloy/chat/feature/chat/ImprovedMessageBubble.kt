package com.alloy.chat.feature.chat

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.alloy.chat.core.brand.BrandIcon
import com.alloy.chat.core.brand.ModelBrandRegistry
import com.alloy.chat.core.datastore.ChatFontPreset
import com.alloy.chat.domain.model.Message
import com.alloy.chat.domain.model.MessagePart
import com.alloy.chat.domain.model.MessageRole
import com.alloy.chat.ui.liquid.LiquidGlassCard
import com.alloy.chat.ui.liquid.LiquidPill

/**
 * 改进的消息气泡组件
 * - 使用 MessagePartGrouping 分组渲染
 * - 使用 ChainOfThoughtCard 显示思考过程
 * - 使用 EnhancedMarkdownText 渲染 Markdown
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ImprovedMessageBubble(
    message: Message,
    onImageClick: (String) -> Unit = {},
    onRegenerate: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onUserSelectText: (() -> Unit)? = null,
    onUserEdit: (() -> Unit)? = null,
    highlighted: Boolean = false,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    showReasoning: Boolean = true,
    showSearchTrace: Boolean = true,
    enableLatex: Boolean = true,
    chatFontPreset: ChatFontPreset = ChatFontPreset.SANS,
    chatFontSizePercent: Int = 100,
    customChatFontUri: String = "",
    inputFocusedForReasoning: Boolean = false
) {
    val isUser = message.role == MessageRole.USER
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val chatFont = rememberChatFontFamily(chatFontPreset, customChatFontUri)
    var userMenuExpanded by remember(message.id) { mutableStateOf(false) }
    val bodyStyle = MaterialTheme.typography.bodyMedium.copy(
        fontFamily = chatFont,
        fontSize = scaledSp(15.2f, chatFontSizePercent),
        lineHeight = scaledSp(22.8f, chatFontSizePercent),
        fontWeight = FontWeight.Normal
    )

    fun copyMessage() {
        val text = buildString {
            // 收集所有文本内容
            message.parts.forEach { part ->
                when (part) {
                    is MessagePart.Text -> {
                        if (isNotBlank()) append("\n\n")
                        append(part.text)
                    }
                    is MessagePart.Reasoning -> {
                        if (isNotBlank()) append("\n\n")
                        append("[思考] ${part.text}")
                    }
                    is MessagePart.Search -> {
                        if (isNotBlank()) append("\n\n")
                        append("[搜索] ${part.query}")
                        if (part.content.isNotBlank()) {
                            append("\n${part.content}")
                        }
                    }
                    is MessagePart.Tool -> {
                        if (isNotBlank()) append("\n\n")
                        append("[工具] ${part.name}")
                        if (part.output.isNotBlank()) {
                            append("\n${part.output}")
                        }
                    }
                    else -> {}
                }
            }
            // 兼容旧格式
            if (isEmpty() && message.content.isNotBlank()) {
                append(message.content)
            }
        }.ifBlank { message.content }

        clipboard.setText(AnnotatedString(text))
        Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
    ) {
        if (isUser) {
            // 用户消息
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.End
            ) {
                Box {
                    Surface(
                        modifier = Modifier
                            .widthIn(min = 0.dp, max = 304.dp)
                            .combinedClickable(
                                onClick = {},
                                onLongClick = { userMenuExpanded = true }
                            ),
                        shape = RoundedCornerShape(18.dp),
                        color = if (highlighted) accentColor.copy(alpha = 0.12f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                        tonalElevation = 0.dp,
                        shadowElevation = 2.dp,
                        border = BorderStroke(
                            0.35.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.14f)
                        )
                    ) {
                        Column(Modifier.padding(horizontal = 11.dp, vertical = 8.dp)) {
                            // 渲染用户消息内容
                            val textParts = message.parts.filterIsInstance<MessagePart.Text>()
                            if (textParts.isNotEmpty()) {
                                textParts.forEach { part ->
                                    Text(
                                        text = part.text,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        style = bodyStyle
                                    )
                                }
                            } else if (message.content.isNotBlank()) {
                                // 兼容旧格式
                                Text(
                                    text = message.content,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    style = bodyStyle
                                )
                            }

                            // 附件
                            if (message.attachments.isNotEmpty()) {
                                if (message.content.isNotBlank() || textParts.isNotEmpty()) {
                                    Spacer(Modifier.height(8.dp))
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    message.attachments.forEach { uriStr ->
                                        SimpleAttachmentThumbnail(
                                            uriStr = uriStr,
                                            size = 96.dp,
                                            onClick = { onImageClick(uriStr) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    UserMessageMenuDropdown(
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
            // 助手消息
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
                // 使用新的分组渲染机制
                val groupedParts = remember(message.parts) {
                    message.parts.groupMessageParts()
                }

                groupedParts.forEach { block ->
                    when (block) {
                        is MessagePartBlock.ThinkingBlock -> {
                            // 渲染每个思考步骤
                            block.steps.forEach { step ->
                                when (step) {
                                    is ThinkingStep.ReasoningStep -> {
                                        if (showReasoning) {
                                            ImprovedReasoningCard(
                                                reasoning = step.reasoning,
                                                modifier = Modifier.padding(bottom = 8.dp),
                                                showContentWhileGenerating = true,
                                                autoCloseWhenFinished = false
                                            )
                                        }
                                    }
                                    is ThinkingStep.SearchStep -> {
                                        if (showSearchTrace) {
                                            ImprovedSearchCard(
                                                search = step.search,
                                                modifier = Modifier.padding(bottom = 8.dp)
                                            )
                                        }
                                    }
                                    is ThinkingStep.ToolStep -> {
                                        // 保留原来的工具卡片渲染（可以后续改进）
                                        // 这里可以复用 ChainOfThoughtCard 中的 ToolStepCard
                                    }
                                }
                            }
                        }

                        is MessagePartBlock.ContentBlock -> {
                            when (val part = block.part) {
                                is MessagePart.Text -> {
                                    // 使用高级 Markdown 渲染（支持表格）
                                    if (part.text.isNotBlank()) {
                                        SelectionContainer {
                                            AdvancedMarkdownText(
                                                content = part.text.processChemicalSymbols(),
                                                enableLatex = enableLatex
                                            )
                                        }
                                    }
                                }

                                is MessagePart.Attachment -> {
                                    Spacer(Modifier.height(8.dp))
                                    SimpleAttachmentThumbnail(
                                        uriStr = part.uri,
                                        size = 96.dp,
                                        onClick = { onImageClick(part.uri) }
                                    )
                                }

                                else -> {
                                    // 其他类型暂时不处理
                                }
                            }
                        }
                    }
                }

                // 兼容旧格式：如果 parts 为空，使用 content 和 reasoning
                if (message.parts.isEmpty()) {
                    if (showReasoning && message.reasoning.isNotBlank()) {
                        // 简单显示推理内容（旧格式兼容）
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text(
                                    text = "思考过程",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = message.reasoning,
                                    style = bodyStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (message.content.isNotBlank()) {
                        AnimatedVisibility(
                            visible = message.content.isNotBlank(),
                            enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                                    expandVertically(animationSpec = tween(220, easing = FastOutSlowInEasing)),
                            exit = fadeOut(tween(90))
                        ) {
                            SelectionContainer {
                                EnhancedMarkdownText(
                                    content = message.content,
                                    enableLatex = enableLatex
                                )
                            }
                        }
                    }

                    if (message.attachments.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            message.attachments.forEach { uriStr ->
                                SimpleAttachmentThumbnail(
                                    uriStr = uriStr,
                                    size = 96.dp,
                                    onClick = { onImageClick(uriStr) }
                                )
                            }
                        }
                    }
                }

                // 底部操作栏
                if (!message.isStreaming && (message.content.isNotBlank() || message.parts.isNotEmpty())) {
                    AssistantActionRow(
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
private fun UserMessageMenuDropdown(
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
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 10.dp,
        tonalElevation = 0.dp
    ) {
        Column(Modifier.width(220.dp).padding(horizontal = 12.dp, vertical = 10.dp)) {
            MenuActionItem(Icons.Default.ContentCopy, "复制", onCopy)
            MenuActionItem(Icons.AutoMirrored.Filled.InsertDriveFile, "选择文本", onSelectText)
            MenuActionItem(Icons.Default.Edit, "编辑消息", onEdit, enabled = canEdit)
            MenuActionItem(
                Icons.Default.Delete,
                "删除",
                onDelete,
                enabled = canDelete,
                destructive = true
            )
        }
    }
}

@Composable
private fun MenuActionItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    destructive: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            null,
            modifier = Modifier.size(24.dp),
            tint = when {
                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                destructive -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onSurface
            }
        )
        Spacer(Modifier.width(15.dp))
        Text(
            label,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = when {
                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                destructive -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onSurface
            }
        )
    }
}

@Composable
private fun AssistantActionRow(
    message: Message,
    onCopy: () -> Unit,
    onRegenerate: (() -> Unit)?
) {
    val brand = remember(message.modelId, message.modelProvider) {
        ModelBrandRegistry.resolve(
            message.modelId.orEmpty(),
            provider = message.modelProvider.orEmpty()
        )
    }
    val modelLabel = message.modelId.orEmpty().substringAfterLast('/').ifBlank { brand.displayName }

    Row(
        modifier = Modifier
            .padding(top = 5.dp)
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SmallActionButton(Icons.Default.ContentCopy, "复制", onCopy)
        SmallActionButton(
            Icons.Default.Refresh,
            "重新生成",
            onRegenerate ?: {},
            enabled = onRegenerate != null
        )
        Spacer(Modifier.weight(1f))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f))
                .padding(start = 5.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BrandIcon(brand = brand, size = 16.dp)
            Spacer(Modifier.width(5.dp))
            Text(
                modelLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
            )
        }
    }
}

@Composable
private fun SmallActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true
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
            modifier = Modifier.size(15.dp),
            tint = if (enabled)
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f)
            else
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.26f)
        )
    }
}

@Composable
private fun SimpleAttachmentThumbnail(
    uriStr: String,
    size: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit
) {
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
}
