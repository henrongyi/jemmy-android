package com.alloy.chat.feature.chat

import com.alloy.chat.domain.model.MessagePart
import com.alloy.chat.domain.model.MessageSource

internal class ChatGenerationSession(
    initialReasoning: String = "",
    private val startedAt: Long = System.currentTimeMillis()
) {
    val contentBuilder = StringBuilder()
    val reasoningBuilder = StringBuilder(initialReasoning)
    var responseFinalized: Boolean = false

    private val parts = mutableListOf<MessagePart>()
    private var openReasoningIndex: Int? = null

    init {
        initialReasoning
            .split(Regex("""\n{2,}"""))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .forEach { appendTrace(it, finished = true) }
    }

    fun appendToken(text: String) {
        finishOpenReasoning()
        if (text.isBlank()) return
        val last = parts.lastOrNull()
        if (last is MessagePart.Text) {
            parts[parts.lastIndex] = last.copy(text = last.text + text)
        } else {
            parts += MessagePart.Text(text = text)
        }
        contentBuilder.append(text)
    }

    fun appendThought(text: String) {
        if (text.isBlank()) return
        if (reasoningBuilder.isNotBlank() && openReasoningIndex == null) {
            reasoningBuilder.append("\n\n")
        }
        if (openReasoningIndex == null) {
            reasoningBuilder.append("思考过程\n")
            parts += MessagePart.Reasoning(text = "", createdAt = System.currentTimeMillis(), finishedAt = null)
            openReasoningIndex = parts.lastIndex
        }
        reasoningBuilder.append(text)
        val index = openReasoningIndex ?: return
        val current = parts[index] as? MessagePart.Reasoning ?: return
        parts[index] = current.copy(text = current.text + text, finishedAt = null)
    }

    fun appendTrace(trace: String, finished: Boolean = true) {
        val clean = trace.trim()
        if (clean.isBlank()) return
        finishOpenReasoning()
        if (reasoningBuilder.isNotBlank()) reasoningBuilder.append("\n\n")
        reasoningBuilder.append(clean)
        parts += traceToPart(clean, finished)
    }

    fun appendStructuredPart(part: MessagePart): Int {
        finishOpenReasoning()
        parts += part
        return parts.lastIndex
    }

    fun updateStructuredPart(index: Int, updater: (MessagePart) -> MessagePart) {
        if (index !in parts.indices) return
        parts[index] = updater(parts[index])
    }

    fun resetVisibleContent() {
        contentBuilder.clear()
        parts.removeAll { it is MessagePart.Text }
    }

    fun parts(isStreaming: Boolean): List<MessagePart> {
        val normalized = parts.filterNot { it is MessagePart.Text }.map { part ->
            if (!isStreaming && part is MessagePart.Reasoning && part.finishedAt == null) {
                part.copy(finishedAt = System.currentTimeMillis())
            } else {
                part
            }
        }.toMutableList()
        if (contentBuilder.isNotBlank()) {
            normalized += MessagePart.Text(contentBuilder.toString())
        }
        return normalized.ifEmpty {
            buildList {
                if (reasoningBuilder.isNotBlank()) add(MessagePart.Reasoning(reasoningBuilder.toString()))
                if (contentBuilder.isNotBlank()) add(MessagePart.Text(contentBuilder.toString()))
            }
        }
    }

    private fun finishOpenReasoning() {
        val index = openReasoningIndex ?: return
        val current = parts.getOrNull(index) as? MessagePart.Reasoning ?: return
        if (current.finishedAt == null) {
            parts[index] = current.copy(finishedAt = System.currentTimeMillis())
        }
        openReasoningIndex = null
    }

    private fun traceToPart(trace: String, finished: Boolean): MessagePart {
        val now = System.currentTimeMillis()
        val finishedAt = if (finished) now else null
        val firstLine = trace.lineSequence().firstOrNull().orEmpty()
        return when {
            trace.startsWith("搜索网页") -> {
                MessagePart.Search(
                    query = trace.lines()
                        .firstOrNull { it.startsWith("关键词：") }
                        ?.removePrefix("关键词：")
                        ?.trim()
                        .ifBlankOrNull() ?: firstLine.removePrefix("搜索网页").trim().ifBlank { "网页搜索" },
                    status = trace.lines()
                        .firstOrNull { it.startsWith("状态：") }
                        ?.removePrefix("状态：")
                        ?.trim()
                        .orEmpty(),
                    content = trace.removePrefix("搜索网页").trim(),
                    sources = parseSources(trace),
                    createdAt = now,
                    finishedAt = finishedAt
                )
            }
            trace.startsWith("浏览网页") || trace.startsWith("读取网页") -> {
                MessagePart.Search(
                    query = firstLine,
                    status = firstLine,
                    content = trace.substringAfter('\n', "").trim(),
                    sources = parseSources(trace),
                    createdAt = now,
                    finishedAt = finishedAt
                )
            }
            trace.startsWith("工具调用") ||
                trace.startsWith("询问用户") ||
                trace.startsWith("直接下载") ||
                trace.startsWith("直接安装") ||
                trace.startsWith("确认执行动作") ||
                trace.startsWith("工作目录") ||
                trace.startsWith("Skill") -> {
                val name = trace.lines()
                    .firstOrNull { it.startsWith("名称：") || it.startsWith("工具：") }
                    ?.substringAfter('：')
                    ?.trim()
                    .ifBlankOrNull() ?: firstLine.ifBlank { "tool" }
                MessagePart.Tool(
                    name = name,
                    title = firstLine,
                    input = trace.lines()
                        .firstOrNull { it.startsWith("参数：") }
                        ?.removePrefix("参数：")
                        ?.trim()
                        .orEmpty(),
                    output = trace.substringAfter('\n', "").trim(),
                    status = trace.lines()
                        .firstOrNull { it.startsWith("状态：") }
                        ?.removePrefix("状态：")
                        ?.trim()
                        .orEmpty(),
                    createdAt = now,
                    finishedAt = finishedAt
                )
            }
            else -> MessagePart.Reasoning(
                text = trace
                    .removePrefix("思考过程")
                    .removePrefix("正在思考")
                    .trim()
                    .trimStart('：', ':')
                    .trim(),
                createdAt = now.coerceAtLeast(startedAt),
                finishedAt = finishedAt
            )
        }
    }

    private fun parseSources(trace: String): List<MessageSource> {
        val sourceRegex = Regex("""\[(\d+)]\s*(.+?)\s*-\s*(https?://\S+)""")
        val sources = sourceRegex.findAll(trace).map { match ->
            val url = match.groupValues[3].trimEnd('.', ',', '，', '。')
            MessageSource(
                id = match.groupValues[1],
                title = match.groupValues[2].trim(),
                url = url,
                domain = runCatching { java.net.URI(url).host.orEmpty().removePrefix("www.") }.getOrDefault("")
            )
        }.toList()
        return sources
    }
}

private fun String?.ifBlankOrNull(): String? = this?.takeIf { it.isNotBlank() }
