package com.alloy.chat.feature.chat

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.alloy.chat.ui.components.table.DataTable
import com.alloy.chat.ui.components.table.TableData
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/**
 * 改进的 Markdown 渲染 - 支持表格、化学符号等
 */
@Composable
fun AdvancedMarkdownText(
    content: String,
    modifier: Modifier = Modifier,
    enableLatex: Boolean = true
) {
    val processedContent = remember(content) {
        preprocessMarkdown(content)
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (processedContent.hasTables) {
            // 有表格，需要混合渲染
            processedContent.blocks.forEach { block ->
                when (block) {
                    is MarkdownBlock.TableBlock -> {
                        DataTable(data = block.data)
                    }
                    is MarkdownBlock.TextBlock -> {
                        EnhancedMarkdownText(
                            content = block.text,
                            enableLatex = enableLatex
                        )
                    }
                }
            }
        } else {
            // 没有表格，直接使用原渲染器
            EnhancedMarkdownText(
                content = content,
                enableLatex = enableLatex
            )
        }
    }
}

private data class ProcessedMarkdown(
    val hasTables: Boolean,
    val blocks: List<MarkdownBlock>
)

private sealed class MarkdownBlock {
    data class TableBlock(val data: TableData) : MarkdownBlock()
    data class TextBlock(val text: String) : MarkdownBlock()
}

private fun preprocessMarkdown(content: String): ProcessedMarkdown {
    val tableRegex = Regex(
        """\|(.+)\|[\r\n]+\|([:\-\s|]+)\|[\r\n]+((?:\|.+\|[\r\n]*)+)""",
        RegexOption.MULTILINE
    )

    val tables = tableRegex.findAll(content).toList()
    if (tables.isEmpty()) {
        return ProcessedMarkdown(false, emptyList())
    }

    val blocks = mutableListOf<MarkdownBlock>()
    var lastEnd = 0

    tables.forEach { match ->
        // 添加表格前的文本
        if (match.range.first > lastEnd) {
            val text = content.substring(lastEnd, match.range.first).trim()
            if (text.isNotEmpty()) {
                blocks.add(MarkdownBlock.TextBlock(text))
            }
        }

        // 解析表格
        val headerLine = match.groupValues[1]
        val alignLine = match.groupValues[2]
        val dataLines = match.groupValues[3]

        val headers = headerLine.split("|")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val alignments = alignLine.split("|")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { align ->
                when {
                    align.startsWith(":") && align.endsWith(":") -> TextAlign.Center
                    align.endsWith(":") -> TextAlign.End
                    else -> TextAlign.Start
                }
            }

        val rows = dataLines.trim().split("\n")
            .map { line ->
                line.split("|")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
            }
            .filter { it.isNotEmpty() }

        blocks.add(MarkdownBlock.TableBlock(
            TableData(headers, rows, alignments)
        ))

        lastEnd = match.range.last + 1
    }

    // 添加最后的文本
    if (lastEnd < content.length) {
        val text = content.substring(lastEnd).trim()
        if (text.isNotEmpty()) {
            blocks.add(MarkdownBlock.TextBlock(text))
        }
    }

    return ProcessedMarkdown(true, blocks)
}

/**
 * 处理化学符号和特殊字符
 */
fun String.processChemicalSymbols(): String {
    var result = this

    // HTML 实体映射
    val entities = mapOf(
        "&alpha;" to "α", "&beta;" to "β", "&gamma;" to "γ",
        "&delta;" to "δ", "&epsilon;" to "ε", "&theta;" to "θ",
        "&lambda;" to "λ", "&mu;" to "μ", "&pi;" to "π",
        "&sigma;" to "σ", "&omega;" to "ω",
        "&deg;" to "°", "&plusmn;" to "±", "&times;" to "×",
        "&divide;" to "÷", "&ne;" to "≠", "&le;" to "≤",
        "&ge;" to "≥", "&infin;" to "∞", "&sum;" to "Σ",
        "&Delta;" to "Δ", "&Omega;" to "Ω"
    )

    entities.forEach { (entity, char) ->
        result = result.replace(entity, char)
    }

    return result
}
