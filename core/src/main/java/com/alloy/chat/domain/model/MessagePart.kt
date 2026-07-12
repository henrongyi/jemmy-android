package com.alloy.chat.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
sealed class MessagePart {
    abstract val createdAt: Long

    @Serializable
    @SerialName("text")
    data class Text(
        val text: String,
        override val createdAt: Long = System.currentTimeMillis()
    ) : MessagePart()

    @Serializable
    @SerialName("reasoning")
    data class Reasoning(
        val text: String,
        val title: String = "",
        override val createdAt: Long = System.currentTimeMillis(),
        val finishedAt: Long? = System.currentTimeMillis()
    ) : MessagePart()

    @Serializable
    @SerialName("search")
    data class Search(
        val query: String,
        val status: String = "",
        val content: String = "",
        val sources: List<MessageSource> = emptyList(),
        override val createdAt: Long = System.currentTimeMillis(),
        val finishedAt: Long? = System.currentTimeMillis()
    ) : MessagePart()

    @Serializable
    @SerialName("tool")
    data class Tool(
        val name: String,
        val title: String = "",
        val input: String = "",
        val output: String = "",
        val status: String = "",
        override val createdAt: Long = System.currentTimeMillis(),
        val finishedAt: Long? = System.currentTimeMillis()
    ) : MessagePart()

    @Serializable
    @SerialName("attachment")
    data class Attachment(
        val uri: String,
        val label: String = "",
        override val createdAt: Long = System.currentTimeMillis()
    ) : MessagePart()
}

@Serializable
data class MessageSource(
    val id: String = "",
    val title: String = "",
    val url: String = "",
    val domain: String = "",
    val text: String = ""
)

object MessagePartJson {
    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "type"
    }

    fun encode(parts: List<MessagePart>): String = json.encodeToString(parts)

    fun decode(value: String): List<MessagePart> =
        runCatching { json.decodeFromString<List<MessagePart>>(value) }.getOrDefault(emptyList())
}

fun fallbackMessageParts(
    content: String,
    reasoning: String,
    attachments: List<String>,
    isStreaming: Boolean = false
): List<MessagePart> = buildList {
    val now = System.currentTimeMillis()
    parseReasoningParts(reasoning, isStreaming, now).forEach(::add)
    if (content.isNotBlank()) {
        add(MessagePart.Text(content, createdAt = now))
    }
    attachments.forEach { uri ->
        add(MessagePart.Attachment(uri = uri, createdAt = now))
    }
}

private fun parseReasoningParts(reasoning: String, isStreaming: Boolean, now: Long): List<MessagePart> {
    if (reasoning.isBlank()) return emptyList()
    return reasoning
        .split(Regex("""\n{2,}"""))
        .mapNotNull { raw ->
            val block = raw.trim()
            if (block.isBlank()) return@mapNotNull null
            val finishedAt = if (isStreaming) null else now
            when {
                block.startsWith("搜索网页") -> {
                    val query = block.lines()
                        .firstOrNull { it.startsWith("关键词：") }
                        ?.removePrefix("关键词：")
                        ?.trim()
                        .orEmpty()
                    val status = block.lines()
                        .firstOrNull { it.startsWith("状态：") }
                        ?.removePrefix("状态：")
                        ?.trim()
                        .orEmpty()
                    MessagePart.Search(
                        query = query.ifBlank { "网页搜索" },
                        status = status,
                        content = block.removePrefix("搜索网页").trim(),
                        sources = parseMessageSources(block),
                        createdAt = now,
                        finishedAt = finishedAt
                    )
                }
                block.startsWith("浏览网页") || block.startsWith("读取网页") -> {
                    MessagePart.Search(
                        query = "浏览网页",
                        status = block.lines().firstOrNull().orEmpty(),
                        content = block.substringAfter('\n', "").trim(),
                        sources = parseMessageSources(block),
                        createdAt = now,
                        finishedAt = finishedAt
                    )
                }
                block.startsWith("工具调用") ||
                    block.startsWith("询问用户") ||
                    block.startsWith("直接下载") ||
                    block.startsWith("直接安装") ||
                    block.startsWith("确认执行动作") ||
                    block.startsWith("工作目录") ||
                    block.startsWith("Skill") -> {
                    val name = block.lines()
                        .firstOrNull { it.startsWith("名称：") || it.startsWith("工具：") }
                        ?.substringAfter('：')
                        ?.trim()
                        .orEmpty()
                    val status = block.lines()
                        .firstOrNull { it.startsWith("状态：") }
                        ?.removePrefix("状态：")
                        ?.trim()
                        .orEmpty()
                    MessagePart.Tool(
                        name = name.ifBlank { block.lineSequence().firstOrNull().orEmpty().ifBlank { "tool" } },
                        title = block.lineSequence().firstOrNull().orEmpty(),
                        output = block.substringAfter('\n', "").trim(),
                        status = status,
                        createdAt = now,
                        finishedAt = finishedAt
                    )
                }
                else -> MessagePart.Reasoning(
                    text = block
                        .removePrefix("思考过程")
                        .removePrefix("正在思考")
                        .trim()
                        .trimStart('：', ':')
                        .trim(),
                    createdAt = now,
                    finishedAt = finishedAt
                )
            }
        }
}

private fun parseMessageSources(text: String): List<MessageSource> {
    val sourceRegex = Regex("""\[(\d+)]\s*(.+?)\s*-\s*(https?://\S+)""")
    val urlRegex = Regex("""https?://[^\s)）]+""")
    val explicit = sourceRegex.findAll(text).map { match ->
        val url = match.groupValues[3].trimEnd('.', ',', '，', '。')
        MessageSource(
            id = match.groupValues[1],
            title = match.groupValues[2].trim(),
            url = url,
            domain = urlDomainOrBlank(url)
        )
    }.toList()
    if (explicit.isNotEmpty()) return explicit
    return urlRegex.findAll(text)
        .mapIndexed { index, match ->
            val url = match.value.trimEnd('.', ',', '，', '。')
            MessageSource(
                id = (index + 1).toString(),
                title = urlDomainOrBlank(url).ifBlank { url },
                url = url,
                domain = urlDomainOrBlank(url)
            )
        }
        .distinctBy { it.url }
        .take(8)
        .toList()
}

private fun urlDomainOrBlank(url: String): String =
    runCatching {
        java.net.URI(url).host.orEmpty().removePrefix("www.")
    }.getOrDefault("")
