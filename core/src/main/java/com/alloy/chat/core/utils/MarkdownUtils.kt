package com.alloy.chat.core.utils

/**
 * Markdown 工具函数
 */

/**
 * 从思考内容中提取标题
 * 规则：查找最后一个加粗文本 **...**
 */
fun String.extractThinkingTitle(): String? {
    val boldPattern = Regex("^\\*\\*(.+?)\\*\\*$")
    return lines()
        .reversed()
        .firstNotNullOfOrNull { line ->
            boldPattern.find(line.trim())?.groupValues?.get(1)?.trim()
        }
}

/**
 * 从思考内容中提取摘要
 * 如果没有标题，返回前 50 个字符
 */
fun String.extractThinkingSummary(maxLength: Int = 50): String {
    val title = extractThinkingTitle()
    if (title != null) return title

    val firstLine = lines().firstOrNull { it.trim().isNotBlank() } ?: return ""
    return if (firstLine.length > maxLength) {
        firstLine.take(maxLength) + "..."
    } else {
        firstLine
    }
}
