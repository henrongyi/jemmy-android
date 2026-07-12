package com.alloy.chat.core.utils

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * 流式工具 - 用于优化 UI 更新
 */
object FlowUtils {
    /**
     * 防抖 - 在指定时间内只发射最后一个值
     */
    fun <T> debounce(delayMillis: Long): (Flow<T>) -> Flow<T> = { upstream ->
        flow {
            var lastValue: T? = null
            var lastTime = 0L

            upstream.collect { value ->
                lastValue = value
                val currentTime = System.currentTimeMillis()
                lastTime = currentTime

                delay(delayMillis)

                if (currentTime == lastTime) {
                    lastValue?.let { emit(it) }
                }
            }
        }
    }

    /**
     * 节流 - 在指定时间内只发射第一个值
     */
    fun <T> throttleFirst(windowMillis: Long): (Flow<T>) -> Flow<T> = { upstream ->
        flow {
            var lastEmitTime = 0L

            upstream.collect { value ->
                val currentTime = System.currentTimeMillis()
                if (currentTime - lastEmitTime >= windowMillis) {
                    emit(value)
                    lastEmitTime = currentTime
                }
            }
        }
    }

    /**
     * 流式追加 - 模拟打字效果
     */
    fun typewriterEffect(text: String, delayPerChar: Long = 10): Flow<String> = flow {
        val sb = StringBuilder()
        text.forEach { char ->
            sb.append(char)
            emit(sb.toString())
            delay(delayPerChar)
        }
    }

    /**
     * 分块发射 - 将大文本分块流式发送
     */
    fun chunkText(text: String, chunkSize: Int = 50, delayMillis: Long = 50): Flow<String> = flow {
        val chunks = text.chunked(chunkSize)
        chunks.forEach { chunk ->
            emit(chunk)
            delay(delayMillis)
        }
    }
}

/**
 * 字符串扩展 - 实用工具
 */
object StringUtils {
    /**
     * 智能截断 - 按单词边界截断
     */
    fun truncate(text: String, maxLength: Int, ellipsis: String = "..."): String {
        if (text.length <= maxLength) return text

        val truncated = text.take(maxLength - ellipsis.length)
        val lastSpace = truncated.lastIndexOf(' ')

        return if (lastSpace > 0) {
            truncated.take(lastSpace) + ellipsis
        } else {
            truncated + ellipsis
        }
    }

    /**
     * 高亮关键词
     */
    fun highlightKeywords(text: String, keywords: List<String>, tag: String = "**"): String {
        var result = text
        keywords.forEach { keyword ->
            val regex = Regex("($keyword)", RegexOption.IGNORE_CASE)
            result = result.replace(regex, "$tag$1$tag")
        }
        return result
    }

    /**
     * 移除 Markdown 标记
     */
    fun stripMarkdown(text: String): String {
        return text
            .replace(Regex("\\*\\*(.+?)\\*\\*"), "$1") // 粗体
            .replace(Regex("\\*(.+?)\\*"), "$1") // 斜体
            .replace(Regex("__(.+?)__"), "$1") // 粗体
            .replace(Regex("_(.+?)_"), "$1") // 斜体
            .replace(Regex("~~(.+?)~~"), "$1") // 删除线
            .replace(Regex("`(.+?)`"), "$1") // 行内代码
            .replace(Regex("\\[(.+?)\\]\\(.+?\\)"), "$1") // 链接
            .replace(Regex("^#+\\s+"), "") // 标题
    }

    /**
     * 计算相似度（简化版 Levenshtein 距离）
     */
    fun similarity(s1: String, s2: String): Float {
        val longer = if (s1.length > s2.length) s1 else s2
        val shorter = if (s1.length > s2.length) s2 else s1

        if (longer.isEmpty()) return 1.0f

        val editDistance = levenshteinDistance(longer, shorter)
        return (longer.length - editDistance).toFloat() / longer.length
    }

    private fun levenshteinDistance(s1: String, s2: String): Int {
        val costs = IntArray(s2.length + 1) { it }

        for (i in 1..s1.length) {
            var lastValue = i
            for (j in 1..s2.length) {
                val newValue = if (s1[i - 1] == s2[j - 1]) {
                    costs[j - 1]
                } else {
                    minOf(costs[j - 1], costs[j], lastValue) + 1
                }
                costs[j - 1] = lastValue
                lastValue = newValue
            }
            costs[s2.length] = lastValue
        }

        return costs[s2.length]
    }
}

/**
 * 时间工具
 */
object TimeUtils {
    /**
     * 格式化耗时
     */
    fun formatDuration(milliseconds: Long): String {
        val seconds = milliseconds / 1000
        val minutes = seconds / 60
        val hours = minutes / 60

        return when {
            hours > 0 -> "${hours}h ${minutes % 60}m"
            minutes > 0 -> "${minutes}m ${seconds % 60}s"
            else -> "${seconds}s"
        }
    }

    /**
     * 格式化相对时间
     */
    fun formatRelativeTime(timestamp: Long): String {
        val now = System.currentTimeMillis()
        val diff = now - timestamp

        return when {
            diff < 60_000 -> "刚刚"
            diff < 3600_000 -> "${diff / 60_000} 分钟前"
            diff < 86400_000 -> "${diff / 3600_000} 小时前"
            diff < 604800_000 -> "${diff / 86400_000} 天前"
            else -> "${diff / 604800_000} 周前"
        }
    }
}
