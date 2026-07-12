package com.alloy.chat.feature.chat

import android.graphics.Typeface
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import ru.noties.jlatexmath.JLatexMathDrawable

/**
 * 改进的 Markdown 渲染组件
 * 支持:
 * - 完整的 GitHub Flavored Markdown
 * - LaTeX 数学公式 (行内 $...$ 和块级 $$...$$)
 * - 代码高亮
 * - 表格
 */
@Composable
fun EnhancedMarkdownText(
    content: String,
    modifier: Modifier = Modifier,
    enableLatex: Boolean = true
) {
    val colorScheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    // 预处理: 提取 LaTeX 公式
    val processedContent = remember(content, enableLatex) {
        if (enableLatex) {
            processLatexContent(content)
        } else {
            LatexProcessResult(content, emptyMap())
        }
    }

    Column(modifier = modifier) {
        if (processedContent.latexBlocks.isEmpty()) {
            // 没有 LaTeX，直接渲染 Markdown
            Markdown(
                content = processedContent.text,
                colors = markdownColor(
                    text = colorScheme.onSurface,
                    codeText = colorScheme.onSecondaryContainer,
                    codeBackground = colorScheme.secondaryContainer.copy(alpha = 0.3f),
                    linkText = colorScheme.primary,
                    dividerColor = colorScheme.outlineVariant
                ),
                typography = markdownTypography(
                    h1 = typography.headlineLarge,
                    h2 = typography.headlineMedium,
                    h3 = typography.headlineSmall,
                    h4 = typography.titleLarge,
                    h5 = typography.titleMedium,
                    h6 = typography.titleSmall,
                    text = typography.bodyLarge,
                    code = typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    quote = typography.bodyMedium.copy(fontStyle = FontStyle.Italic)
                )
            )
        } else {
            // 有 LaTeX，需要混合渲染
            RenderMarkdownWithLatex(
                processedContent = processedContent,
                colorScheme = colorScheme,
                typography = typography
            )
        }
    }
}

private data class LatexProcessResult(
    val text: String,
    val latexBlocks: Map<String, String>
)

/**
 * 预处理内容，提取 LaTeX 公式并用占位符替换
 */
private fun processLatexContent(content: String): LatexProcessResult {
    val latexBlocks = mutableMapOf<String, String>()
    var processedText = content
    var counter = 0

    // 处理块级公式 $$...$$
    val blockLatexRegex = Regex("""\$\$(.+?)\$\$""", RegexOption.DOT_MATCHES_ALL)
    processedText = blockLatexRegex.replace(processedText) { matchResult ->
        val latex = matchResult.groupValues[1].trim()
        val placeholder = "<<<LATEX_BLOCK_${counter}>>>"
        latexBlocks[placeholder] = latex
        counter++
        "\n$placeholder\n"
    }

    // 处理行内公式 $...$
    val inlineLatexRegex = Regex("""\$(.+?)\$""")
    processedText = inlineLatexRegex.replace(processedText) { matchResult ->
        val latex = matchResult.groupValues[1].trim()
        val placeholder = "<<<LATEX_INLINE_${counter}>>>"
        latexBlocks[placeholder] = latex
        counter++
        placeholder
    }

    return LatexProcessResult(processedText, latexBlocks)
}

@Composable
private fun RenderMarkdownWithLatex(
    processedContent: LatexProcessResult,
    colorScheme: androidx.compose.material3.ColorScheme,
    typography: androidx.compose.material3.Typography
) {
    // 分割文本，找出 LaTeX 占位符
    val segments = remember(processedContent) {
        parseSegments(processedContent.text, processedContent.latexBlocks)
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        segments.forEach { segment ->
            when (segment) {
                is ContentSegment.MarkdownSegment -> {
                    Markdown(
                        content = segment.text,
                        colors = markdownColor(
                            text = colorScheme.onSurface,
                            codeText = colorScheme.onSecondaryContainer,
                            codeBackground = colorScheme.secondaryContainer.copy(alpha = 0.3f),
                            linkText = colorScheme.primary,
                            dividerColor = colorScheme.outlineVariant
                        ),
                        typography = markdownTypography(
                            h1 = typography.headlineLarge,
                            h2 = typography.headlineMedium,
                            h3 = typography.headlineSmall,
                            h4 = typography.titleLarge,
                            h5 = typography.titleMedium,
                            h6 = typography.titleSmall,
                            text = typography.bodyLarge,
                            code = typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                            quote = typography.bodyMedium.copy(fontStyle = FontStyle.Italic)
                        )
                    )
                }
                is ContentSegment.LatexInline -> {
                    LatexInlineFormula(latex = segment.latex)
                }
                is ContentSegment.LatexBlock -> {
                    LatexBlockFormula(latex = segment.latex)
                }
            }
        }
    }
}

private sealed interface ContentSegment {
    data class MarkdownSegment(val text: String) : ContentSegment
    data class LatexInline(val latex: String) : ContentSegment
    data class LatexBlock(val latex: String) : ContentSegment
}

private fun parseSegments(text: String, latexBlocks: Map<String, String>): List<ContentSegment> {
    val segments = mutableListOf<ContentSegment>()
    var currentText = StringBuilder()

    // 构建所有占位符的正则表达式
    val placeholderRegex = Regex("<<<LATEX_(BLOCK|INLINE)_\\d+>>>")
    val matches = placeholderRegex.findAll(text).toList()

    var lastIndex = 0
    matches.forEach { match ->
        // 添加占位符之前的文本
        if (match.range.first > lastIndex) {
            val beforeText = text.substring(lastIndex, match.range.first)
            if (beforeText.isNotBlank()) {
                currentText.append(beforeText)
            }
        }

        // 刷新当前累积的 Markdown 文本
        if (currentText.isNotEmpty()) {
            segments.add(ContentSegment.MarkdownSegment(currentText.toString()))
            currentText = StringBuilder()
        }

        // 添加 LaTeX 段
        val placeholder = match.value
        val latex = latexBlocks[placeholder] ?: ""
        if (placeholder.contains("BLOCK")) {
            segments.add(ContentSegment.LatexBlock(latex))
        } else {
            segments.add(ContentSegment.LatexInline(latex))
        }

        lastIndex = match.range.last + 1
    }

    // 添加剩余文本
    if (lastIndex < text.length) {
        val remaining = text.substring(lastIndex)
        if (remaining.isNotBlank()) {
            currentText.append(remaining)
        }
    }
    if (currentText.isNotEmpty()) {
        segments.add(ContentSegment.MarkdownSegment(currentText.toString()))
    }

    return segments
}

@Composable
private fun LatexInlineFormula(latex: String) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val density = LocalDensity.current

    Text(
        text = "",
        modifier = Modifier.drawBehind {
            val drawable = JLatexMathDrawable.builder(latex)
                .textSize(with(density) { 16.sp.toPx() })
                .color(textColor.toArgb())
                .background(android.graphics.Color.TRANSPARENT)
                .align(JLatexMathDrawable.ALIGN_LEFT)
                .build()

            drawable.setBounds(0, 0, drawable.intrinsicWidth, drawable.intrinsicHeight)
            drawable.draw(drawContext.canvas.nativeCanvas)
        }
    )
}

@Composable
private fun LatexBlockFormula(latex: String) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val backgroundColor = MaterialTheme.colorScheme.surfaceVariant
    val density = LocalDensity.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor.copy(alpha = 0.3f))
            .padding(16.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .drawBehind {
                    val drawable = JLatexMathDrawable.builder(latex)
                        .textSize(with(density) { 18.sp.toPx() })
                        .color(textColor.toArgb())
                        .background(android.graphics.Color.TRANSPARENT)
                        .align(JLatexMathDrawable.ALIGN_CENTER)
                        .build()

                    val left = (size.width - drawable.intrinsicWidth) / 2f
                    val top = 0f

                    drawContext.canvas.nativeCanvas.save()
                    drawContext.canvas.nativeCanvas.translate(left, top)
                    drawable.setBounds(0, 0, drawable.intrinsicWidth, drawable.intrinsicHeight)
                    drawable.draw(drawContext.canvas.nativeCanvas)
                    drawContext.canvas.nativeCanvas.restore()
                }
        ) {
            // 占位符确保高度
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
            )
        }
    }
}
