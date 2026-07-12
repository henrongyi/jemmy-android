package com.alloy.chat.utils

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast

/**
 * 剪贴板工具
 */
object ClipboardUtils {
    /**
     * 复制文本到剪贴板
     */
    fun copyToClipboard(context: Context, text: String, label: String = "text") {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(label, text)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(context, "已复制到剪贴板", Toast.LENGTH_SHORT).show()
    }

    /**
     * 从剪贴板获取文本
     */
    fun getFromClipboard(context: Context): String? {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        return clipboard.primaryClip?.getItemAt(0)?.text?.toString()
    }

    /**
     * 检查剪贴板是否有内容
     */
    fun hasClipboardContent(context: Context): Boolean {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        return clipboard.hasPrimaryClip()
    }
}

/**
 * 文件大小格式化
 */
object FileSizeFormatter {
    fun format(bytes: Long): String {
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> "${bytes / 1024} KB"
            bytes < 1024 * 1024 * 1024 -> "${bytes / (1024 * 1024)} MB"
            else -> "${bytes / (1024 * 1024 * 1024)} GB"
        }
    }
}

/**
 * Token 计数器（简化版）
 */
object TokenCounter {
    /**
     * 估算文本的 token 数量
     * 简化算法：英文约 4 字符 = 1 token，中文约 1.5 字符 = 1 token
     */
    fun estimate(text: String): Int {
        val chineseChars = text.count { it.code > 0x4E00 && it.code < 0x9FA5 }
        val otherChars = text.length - chineseChars
        return (chineseChars * 1.5 + otherChars * 0.25).toInt()
    }

    /**
     * 格式化 token 数量
     */
    fun format(tokens: Int): String {
        return when {
            tokens < 1000 -> "$tokens tokens"
            tokens < 1000000 -> "${tokens / 1000}K tokens"
            else -> "${tokens / 1000000}M tokens"
        }
    }
}

/**
 * 日期时间格式化
 */
object DateTimeFormatter {
    /**
     * 格式化为相对时间
     */
    fun formatRelative(timestamp: Long): String {
        val now = System.currentTimeMillis()
        val diff = now - timestamp

        return when {
            diff < 60_000 -> "刚刚"
            diff < 3600_000 -> "${diff / 60_000} 分钟前"
            diff < 86400_000 -> "${diff / 3600_000} 小时前"
            diff < 604800_000 -> "${diff / 86400_000} 天前"
            diff < 2592000_000 -> "${diff / 604800_000} 周前"
            else -> "${diff / 2592000_000} 月前"
        }
    }

    /**
     * 格式化为具体时间
     */
    fun formatFull(timestamp: Long): String {
        val date = java.util.Date(timestamp)
        val format = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault())
        return format.format(date)
    }
}

/**
 * 颜色工具
 */
object ColorUtils {
    /**
     * 从角色名生成颜色（用于头像背景）
     */
    fun fromString(str: String): androidx.compose.ui.graphics.Color {
        val hash = str.hashCode()
        val r = (hash and 0xFF0000 shr 16) / 255f
        val g = (hash and 0x00FF00 shr 8) / 255f
        val b = (hash and 0x0000FF) / 255f
        return androidx.compose.ui.graphics.Color(r, g, b, 0.7f)
    }
}
