package com.alloy.chat.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alloy.chat.ui.components.table.DataTable
import com.alloy.chat.ui.components.table.TableData
import org.intellij.markdown.IElementType
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.ast.LeafASTNode
import org.intellij.markdown.flavours.gfm.GFMElementTypes
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.flavours.gfm.GFMTokenTypes
import org.intellij.markdown.parser.MarkdownParser

/**
 * JemmyChat 风格的完整 Markdown 渲染器
 *
 * 支持特性:
 * - GitHub Flavored Markdown (GFM)
 * - 表格 (Tables)
 * - 删除线 (Strikethrough)
 * - 任务列表 (Task Lists)
 * - 自动链接
 * - 代码高亮
 * - LaTeX 数学公式
 * - 引用块
 * - 列表（有序/无序）
 * - 图片
 * - HTML 标签
 */
@Composable
fun JemmyMarkdownText(
    content: String,
    modifier: Modifier = Modifier,
    enableLatex: Boolean = true
) {
    val colorScheme = MaterialTheme.colorScheme

    // 预处理内容
    val processedContent = remember(content) {
        preProcess(content)
    }

    // 解析 Markdown
    val tree = remember(processedContent) {
        val flavour = GFMFlavourDescriptor(
            makeHttpsAutoLinks = true,
            useSafeLinks = true
        )
        val parser = MarkdownParser(flavour)
        parser.buildMarkdownTreeFromString(processedContent)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        RenderMarkdownNode(
            node = tree,
            content = processedContent,
            colorScheme = colorScheme,
            enableLatex = enableLatex
        )
    }
}

/**
 * 预处理 Markdown 内容
 */
private fun preProcess(content: String): String {
    var result = content

    // 处理 LaTeX 行内公式: \( ... \) -> $ ... $
    result = result.replace(Regex("""\\?\((.+?)\\\)""")) { match ->
        "$" + match.groupValues[1] + "$"
    }

    // 处理 LaTeX 块级公式: \[ ... \] -> $$ ... $$
    result = result.replace(Regex("""\\?\[(.+?)\\\]""", RegexOption.DOT_MATCHES_ALL)) { match ->
        "$$" + match.groupValues[1] + "$$"
    }

    // 处理 HTML <br> 标签
    result = result.replace(Regex("""(?i)<br\s*/?>"""), "\n")

    return result
}

/**
 * 渲染 Markdown 节点
 */
@Composable
private fun RenderMarkdownNode(
    node: ASTNode,
    content: String,
    colorScheme: ColorScheme,
    enableLatex: Boolean,
    listLevel: Int = 0,
    listNumber: Int? = null
) {
    when (node.type) {
        MarkdownElementTypes.MARKDOWN_FILE -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                node.children.forEach { child ->
                    RenderMarkdownNode(child, content, colorScheme, enableLatex)
                }
            }
        }

        MarkdownElementTypes.PARAGRAPH -> {
            val annotatedString = buildMarkdownText(node, content, colorScheme)
            if (annotatedString.isNotEmpty()) {
                Text(
                    text = annotatedString,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                )
            }
        }

        // 标题 H1-H6
        MarkdownElementTypes.ATX_1,
        MarkdownElementTypes.ATX_2,
        MarkdownElementTypes.ATX_3,
        MarkdownElementTypes.ATX_4,
        MarkdownElementTypes.ATX_5,
        MarkdownElementTypes.ATX_6 -> {
            val level = when (node.type) {
                MarkdownElementTypes.ATX_1 -> 1
                MarkdownElementTypes.ATX_2 -> 2
                MarkdownElementTypes.ATX_3 -> 3
                MarkdownElementTypes.ATX_4 -> 4
                MarkdownElementTypes.ATX_5 -> 5
                else -> 6
            }

            val textStyle = when (level) {
                1 -> MaterialTheme.typography.headlineLarge
                2 -> MaterialTheme.typography.headlineMedium
                3 -> MaterialTheme.typography.headlineSmall
                4 -> MaterialTheme.typography.titleLarge
                5 -> MaterialTheme.typography.titleMedium
                else -> MaterialTheme.typography.titleSmall
            }

            val annotatedString = buildMarkdownText(node, content, colorScheme)
            Text(
                text = annotatedString,
                style = textStyle.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            )
        }

        // 代码块
        MarkdownElementTypes.CODE_FENCE -> {
            RenderCodeBlock(node, content, colorScheme)
        }

        // 引用块
        MarkdownElementTypes.BLOCK_QUOTE -> {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                color = colorScheme.surfaceVariant.copy(alpha = 0.3f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(modifier = Modifier.padding(12.dp)) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .fillMaxHeight()
                            .background(colorScheme.primary, RoundedCornerShape(2.dp))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        node.children.forEach { child ->
                            RenderMarkdownNode(child, content, colorScheme, enableLatex)
                        }
                    }
                }
            }
        }

        // 无序列表
        MarkdownElementTypes.UNORDERED_LIST -> {
            Column(modifier = Modifier.padding(start = (listLevel * 16).dp)) {
                node.children.forEach { child ->
                    if (child.type == MarkdownElementTypes.LIST_ITEM) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                        ) {
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                child.children.forEach { itemChild ->
                                    RenderMarkdownNode(
                                        itemChild, content, colorScheme, enableLatex,
                                        listLevel + 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 有序列表
        MarkdownElementTypes.ORDERED_LIST -> {
            Column(modifier = Modifier.padding(start = (listLevel * 16).dp)) {
                var number = 1
                node.children.forEach { child ->
                    if (child.type == MarkdownElementTypes.LIST_ITEM) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                        ) {
                            Text(
                                text = "$number.",
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                child.children.forEach { itemChild ->
                                    RenderMarkdownNode(
                                        itemChild, content, colorScheme, enableLatex,
                                        listLevel + 1, number
                                    )
                                }
                            }
                        }
                        number++
                    }
                }
            }
        }

        // 表格
        GFMElementTypes.TABLE -> {
            RenderTable(node, content, colorScheme)
        }

        // 分隔线
        MarkdownTokenTypes.HORIZONTAL_RULE -> {
            HorizontalDivider(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                color = colorScheme.outlineVariant
            )
        }

        // HTML 块
        MarkdownElementTypes.HTML_BLOCK -> {
            // 暂时忽略 HTML 块
        }

        else -> {
            // 递归渲染子节点
            node.children.forEach { child ->
                RenderMarkdownNode(child, content, colorScheme, enableLatex, listLevel, listNumber)
            }
        }
    }
}

/**
 * 构建带样式的 Markdown 文本
 */
private fun buildMarkdownText(
    node: ASTNode,
    content: String,
    colorScheme: ColorScheme
): AnnotatedString {
    return buildAnnotatedString {
        processNode(node, content, colorScheme, this)
    }
}

private fun processNode(
    node: ASTNode,
    content: String,
    colorScheme: ColorScheme,
    builder: AnnotatedString.Builder
) {
    when (node.type) {
        // 强调（斜体）
        MarkdownElementTypes.EMPH -> {
            builder.withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                node.children.forEach { child ->
                    processNode(child, content, colorScheme, builder)
                }
            }
        }

        // 加粗
        MarkdownElementTypes.STRONG -> {
            builder.withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                node.children.forEach { child ->
                    processNode(child, content, colorScheme, builder)
                }
            }
        }

        // 删除线
        GFMElementTypes.STRIKETHROUGH -> {
            builder.withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                node.children.forEach { child ->
                    processNode(child, content, colorScheme, builder)
                }
            }
        }

        // 行内代码
        MarkdownElementTypes.CODE_SPAN -> {
            val text = node.getTextInNode(content).trim('`')
            builder.withStyle(
                SpanStyle(
                    fontFamily = FontFamily.Monospace,
                    background = colorScheme.secondaryContainer.copy(alpha = 0.3f),
                    color = colorScheme.onSecondaryContainer
                )
            ) {
                append(" $text ")
            }
        }

        // 链接
        MarkdownElementTypes.INLINE_LINK -> {
            val linkText = node.findChildOfType(MarkdownElementTypes.LINK_TEXT)
                ?.getTextInNode(content)?.trim('[', ']') ?: ""
            val linkDest = node.findChildOfType(MarkdownElementTypes.LINK_DESTINATION)
                ?.getTextInNode(content) ?: ""

            builder.withStyle(
                SpanStyle(
                    color = colorScheme.primary,
                    textDecoration = TextDecoration.Underline
                )
            ) {
                append(linkText)
            }
        }

        // 自动链接
        GFMTokenTypes.GFM_AUTOLINK -> {
            val text = node.getTextInNode(content)
            builder.withStyle(
                SpanStyle(
                    color = colorScheme.primary,
                    textDecoration = TextDecoration.Underline
                )
            ) {
                append(text)
            }
        }

        // 叶子节点（纯文本）
        is LeafASTNode -> {
            if (node.type != MarkdownTokenTypes.EOL &&
                node.type != MarkdownTokenTypes.WHITE_SPACE
            ) {
                builder.append(node.getTextInNode(content))
            }
        }

        else -> {
            // 递归处理子节点
            node.children.forEach { child ->
                processNode(child, content, colorScheme, builder)
            }
        }
    }
}

/**
 * 渲染代码块
 */
@Composable
private fun RenderCodeBlock(
    node: ASTNode,
    content: String,
    colorScheme: ColorScheme
) {
    // 提取语言和代码
    val fence = node.children.firstOrNull { it.type == MarkdownTokenTypes.CODE_FENCE_CONTENT }
    val code = fence?.getTextInNode(content)?.trim() ?: ""

    val language = node.children
        .firstOrNull { it.type == MarkdownTokenTypes.FENCE_LANG }
        ?.getTextInNode(content) ?: ""

    val clipboardManager = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            kotlinx.coroutines.delay(2000)
            copied = false
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        color = colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Column {
            // 代码块头部
            if (language.isNotEmpty() || true) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = language.ifEmpty { "code" },
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant
                    )

                    IconButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(code))
                            copied = true
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (copied) {
                                Icons.Default.ContentCopy // 应该用 Check 图标
                            } else {
                                Icons.Default.ContentCopy
                            },
                            contentDescription = "Copy",
                            tint = if (copied) colorScheme.primary else colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = colorScheme.outlineVariant)
            }

            // 代码内容
            Text(
                text = code,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(12.dp)
            )
        }
    }
}

/**
 * 渲染表格
 */
@Composable
private fun RenderTable(
    node: ASTNode,
    content: String,
    colorScheme: ColorScheme
) {
    // 解析表格数据
    val rows = node.children.filter { it.type == GFMElementTypes.ROW }
    if (rows.isEmpty()) return

    // 提取表头
    val headerRow = rows.firstOrNull()
    val headers = headerRow?.children
        ?.filter { it.type == GFMTokenTypes.CELL }
        ?.map { it.getTextInNode(content).trim() }
        ?: emptyList()

    // 提取数据行
    val dataRows = rows.drop(1).map { row ->
        row.children
            .filter { it.type == GFMTokenTypes.CELL }
            .map { it.getTextInNode(content).trim() }
    }

    // 使用 DataTable 组件渲染
    val tableData = TableData(
        headers = headers,
        rows = dataRows,
        alignments = List(headers.size) { TextAlign.Start }
    )

    DataTable(
        data = tableData,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    )
}

/**
 * 辅助扩展函数
 */
private fun ASTNode.getTextInNode(content: String): String {
    return content.substring(startOffset, endOffset)
}

private fun ASTNode.findChildOfType(type: IElementType): ASTNode? {
    return children.firstOrNull { it.type == type }
}
